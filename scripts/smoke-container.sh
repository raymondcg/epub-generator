#!/usr/bin/env bash
set -euo pipefail

IMAGE_TAG="${1:-epub-generator:smoke}"
CONTAINER_NAME="epub-generator-smoke-$$"
NETWORK_NAME="epub-generator-smoke-$$"
POSTGRES_NAME="epub-generator-postgres-$$"
SMOKE_DB_PASSWORD="SYNTHESIZED-smoke-db"
HOST_PORT="${SMOKE_HOST_PORT:-18080}"
BASE_URL="http://127.0.0.1:${HOST_PORT}"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "${SCRIPT_DIR}/.." && pwd)"
BOOK_JSON="${REPO_ROOT}/epub-generator/src/test/resources/generator/ancientgodlymonarch.json"
COVER_JPG="${REPO_ROOT}/epub-generator/src/test/resources/generator/ancientgodlymonarch.jpg"
EPUB_OUT="$(mktemp)"
REPORT_OUT="$(mktemp)"

if command -v podman >/dev/null 2>&1 && ! command -v docker >/dev/null 2>&1; then
  RUNTIME=(podman)
elif command -v docker >/dev/null 2>&1; then
  RUNTIME=(docker)
else
  echo "Neither docker nor podman found on PATH" >&2
  exit 1
fi

cleanup() {
  "${RUNTIME[@]}" rm -f "${CONTAINER_NAME}" >/dev/null 2>&1 || true
  "${RUNTIME[@]}" rm -f "${POSTGRES_NAME}" >/dev/null 2>&1 || true
  "${RUNTIME[@]}" network rm "${NETWORK_NAME}" >/dev/null 2>&1 || true
  rm -f "${EPUB_OUT}" "${REPORT_OUT}" "${SQL_FILE:-}"
}
trap cleanup EXIT

BOOK_ID="$(python -c 'import json,sys; print(json.load(open(sys.argv[1]))["id"])' "${BOOK_JSON}")"
SQL_FILE="$(mktemp)"

echo "Creating network ${NETWORK_NAME}"
"${RUNTIME[@]}" network create "${NETWORK_NAME}" >/dev/null

echo "Starting postgres as ${POSTGRES_NAME}"
"${RUNTIME[@]}" run -d --name "${POSTGRES_NAME}" --network "${NETWORK_NAME}" \
  -e POSTGRES_USER=epub \
  -e POSTGRES_PASSWORD="${SMOKE_DB_PASSWORD}" \
  -e POSTGRES_DB=epub \
  postgres:16-alpine >/dev/null

echo "Waiting for postgres..."
pg_ready=0
for _ in $(seq 1 30); do
  if "${RUNTIME[@]}" exec "${POSTGRES_NAME}" pg_isready -U epub -d epub >/dev/null 2>&1; then
    pg_ready=1
    break
  fi
  sleep 2
done
if [[ "${pg_ready}" != "1" ]]; then
  echo "Postgres did not become ready in time" >&2
  "${RUNTIME[@]}" logs "${POSTGRES_NAME}" >&2 || true
  exit 1
fi

python - "${BOOK_JSON}" "${BOOK_ID}" "${SQL_FILE}" <<'PY'
import json, sys
src, book_id, dest = sys.argv[1:]
payload = json.dumps(json.load(open(src)), separators=(",", ":")).replace("'", "''")
book = book_id.replace("'", "''")
sql = (
    "CREATE TABLE generate_snapshots ("
    "id bigserial PRIMARY KEY, book_id text NOT NULL, snapshot_key text NOT NULL UNIQUE, "
    "payload jsonb NOT NULL DEFAULT '{}'::jsonb, expires_at timestamptz, "
    "created_at timestamptz NOT NULL DEFAULT now());\n"
    f"INSERT INTO generate_snapshots (book_id, snapshot_key, payload) "
    f"VALUES ('{book}', '{book}', '{payload}'::jsonb);\n"
)
open(dest, "w", encoding="utf-8", newline="\n").write(sql)
PY

echo "Seeding snapshot ${BOOK_ID}"
"${RUNTIME[@]}" exec -i "${POSTGRES_NAME}" psql -v ON_ERROR_STOP=1 -U epub -d epub <"${SQL_FILE}"


echo "Starting ${IMAGE_TAG} as ${CONTAINER_NAME} on port ${HOST_PORT}"
"${RUNTIME[@]}" run -d --name "${CONTAINER_NAME}" --network "${NETWORK_NAME}" -p "${HOST_PORT}:8080" \
  -e DB_HOST="${POSTGRES_NAME}" \
  -e DB_PORT=5432 \
  -e DB_NAME=epub \
  -e DB_USERNAME=epub \
  -e DB_PASSWORD="${SMOKE_DB_PASSWORD}" \
  -e EPUB_STACK_SCHEMA_VERSION=1.10.0 \
  "${IMAGE_TAG}" >/dev/null

echo "Waiting for service..."
ready=0
for _ in $(seq 1 60); do
  if curl -sf "${BASE_URL}/api/v1/epub/reports" >/dev/null; then
    ready=1
    break
  fi
  sleep 2
done

if [[ "${ready}" != "1" ]]; then
  echo "Service did not become ready in time" >&2
  "${RUNTIME[@]}" logs "${CONTAINER_NAME}" >&2 || true
  exit 1
fi

HTTP_CODE="$(curl -sS -o "${EPUB_OUT}" -w "%{http_code}" \
  -F "bookId=${BOOK_ID}" \
  -F "cover=@${COVER_JPG};type=image/jpeg" \
  "${BASE_URL}/api/v1/epub")"

if [[ "${HTTP_CODE}" != "200" ]]; then
  echo "POST /api/v1/epub failed with HTTP ${HTTP_CODE}" >&2
  cat "${EPUB_OUT}" >&2 || true
  exit 1
fi

python -c 'import sys,zipfile; data=open(sys.argv[1],"rb").read(); z=zipfile.ZipFile(sys.argv[1]); names=z.namelist(); assert data[:2]==b"PK" and len(data)>100; assert any(n.startswith("OEBPS/chapter_") and n.endswith(".xhtml") for n in names), names; assert "OEBPS/content.xhtml" not in names, names' "${EPUB_OUT}"

HTTP_CODE="$(curl -sS -o "${REPORT_OUT}" -w "%{http_code}" \
  "${BASE_URL}/api/v1/epub/reports?bookId=${BOOK_ID}")"
if [[ "${HTTP_CODE}" != "200" ]]; then
  echo "GET report by bookId failed with HTTP ${HTTP_CODE}" >&2
  cat "${REPORT_OUT}" >&2 || true
  exit 1
fi

python -c 'import json,sys; report=json.load(open(sys.argv[1])); assert report.get("bookId")==sys.argv[2], report; print("report ok", report.get("bookId"))' \
  "${REPORT_OUT}" "${BOOK_ID}"

HTTP_CODE="$(curl -sS -o "${REPORT_OUT}" -w "%{http_code}" "${BASE_URL}/api/v1/epub/reports")"
if [[ "${HTTP_CODE}" != "200" ]]; then
  echo "GET all reports failed with HTTP ${HTTP_CODE}" >&2
  exit 1
fi

python -c 'import json,sys; data=json.load(open(sys.argv[1])); assert isinstance(data, list), data; print("all reports", len(data))' \
  "${REPORT_OUT}"

echo "Smoke test passed for ${IMAGE_TAG}"
