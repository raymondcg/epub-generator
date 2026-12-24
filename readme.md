# EPUB Generator

Spring Boot HTTP service that builds a single EPUB in memory from a Postgres generate snapshot id and a cover image multipart, validates it with EpubCheck, and keeps the latest validation report per book id. Chapter bodies default to one XHTML file per chapter (`EPUB_GENERATOR_CONTENT_LAYOUT=per-chapter`); set `single` to emit one `OEBPS/content.xhtml` document. Canonical book persistence belongs to the orchestrator; this service **reads** `generate_snapshots` by `snapshot_key` and does not fall back to a canonical book.

## Build

Requires JDK 25+.

```bash
mvn --batch-mode --errors --fail-at-end --show-version clean install
```

Runnable fat JAR: `epub-generator/target/epub-generator-exec.jar`.

## Run (JAR)

```bash
java -jar epub-generator/target/epub-generator-exec.jar
```

Listens on port `8080`. Logs go to the console.

## Configuration

Defaults live in `epub-generator/src/main/resources/application.yml`:

```yaml
app:
  stack:
    schema-version: ${EPUB_STACK_SCHEMA_VERSION:}   # must be 1.10.0
  postgres:
    host: ${DB_HOST:}
    port: ${DB_PORT:5432}
    name: ${DB_NAME:epub}
    username: ${DB_USERNAME:}
    password: ${DB_PASSWORD:}

spring:
  servlet:
    multipart:
      max-file-size: 50MB      # max size per multipart part (cover)
      max-request-size: 55MB   # max size of the whole multipart request

epub:
  report-store:
    max-entries: 400           # in-memory EpubCheck reports; oldest evicted when exceeded
  generator:
    content-layout: ${EPUB_GENERATOR_CONTENT_LAYOUT:per-chapter}   # per-chapter | single
```

Override via Spring external config or env (e.g. `DB_HOST`, `DB_USERNAME`, `DB_PASSWORD`, `EPUB_STACK_SCHEMA_VERSION`, `SPRING_SERVLET_MULTIPART_MAX_FILE_SIZE`, `EPUB_REPORT_STORE_MAX_ENTRIES`, `EPUB_GENERATOR_CONTENT_LAYOUT`). Default layout is `per-chapter` (one XHTML file per chapter). Set `EPUB_GENERATOR_CONTENT_LAYOUT=single` to emit one `content.xhtml`. Blank database settings or a schema version other than `1.10.0` refuse startup. There is no Redis.

## Run (Podman)

```bash
podman build -t epub-generator .
podman run --rm -p 8080:8080 epub-generator
```

### Container smoke test

After building an image locally:

```bash
podman build -t epub-generator:smoke .
bash scripts/smoke-container.sh epub-generator:smoke
```

The script starts the container, calls both APIs with the sample book fixtures under `epub-generator/src/test/resources/generator/`, and tears the container down. CI runs the same smoke check before multi-arch push (Docker Hub).

## APIs

### `POST /api/v1/epub`

Generate one EPUB. Multipart form:

| Part | Content type | Description |
|------|--------------|-------------|
| `bookId` | text | `generate_snapshots.snapshot_key` written by the orchestrator (`{id}__gen`, `{id}__vN`, or `{id}__vN_pK`) |
| `cover` | `image/jpeg` or `image/png` | Cover image bytes |

**Success:** `200` with body `application/epub+zip` and `Content-Disposition: attachment; filename="<normalized-title>.epub"`. Also stores/replaces the EpubCheck report for `book.id`.

**Errors:** `400` for missing parts or unsupported cover type; `404` if the generate snapshot is missing (`Generate snapshot not found`); `413` if upload exceeds configured max sizes; `500` for unexpected generation failures.

```bash
curl -sS -o out.epub -w "%{http_code}\n" \
  -F "bookId=ancientgodlymonarch" \
  -F "cover=@cover.jpg;type=image/jpeg" \
  http://localhost:8080/api/v1/epub
```

### `GET /api/v1/epub/reports`

| Query | Behavior |
|-------|----------|
| (none) | `200` JSON array of all in-memory reports |
| `bookId=<id>` | `200` single report JSON, or `404` if unknown |

```bash
curl -sS "http://localhost:8080/api/v1/epub/reports"
curl -sS "http://localhost:8080/api/v1/epub/reports?bookId=ancientgodlymonarch"
```

Reports are in-memory only (lost on restart). Only the latest report per raw snapshot/request id is kept, including ids with apostrophes. The store is capped by `epub.report-store.max-entries` (default 400; oldest entries evicted) with TTL `PT1H`.

## Book JSON structure

Request `book` part maps to `Book` / `Chapter`:

```json
{
  "id": "ancientgodlymonarch",
  "uid": "optional-uuid",
  "title": "Ancient Godly Monarch",
  "author": "Author Name",
  "translator": "Translator",
  "editor": "Editor",
  "publisher": "Publisher",
  "subject": "Fantasy",
  "description": "Blurb",
  "crawldate": "2024-01-15",
  "lastUpdated": "2024-01-15",
  "chapters": [
    {
      "id": "ch1",
      "volumeSequence": 1,
      "chapterSequence": 1,
      "chapterTitle": "Chapter One",
      "body": "Chapter text with newlines.",
      "url": "https://example.com/chapter/1"
    }
  ]
}
```

| Field | Notes |
|-------|--------|
| `id` | Required for API; used as report key and cover entry name `{id}.jpg` or `{id}.png` |
| `title` | Used for EPUB filename (`title` lowercased, spaces removed) |
| `crawldate` / `lastUpdated` | `YYYY-MM-DD` |
| `chapters[].body` | Chapter text; XML-escaped in the EPUB (`?html`); newlines become paragraph breaks. Empty/null bodies are skipped |
| `chapters[].chapterSequence` / `volumeSequence` | Sort/anchor ids; headings use `chapterTitle` only |
| `chapters[].chapterTitle` | Rendered as the chapter heading (no sequence prefix) |

Volume splitting is not performed here; callers should send one volume per request.

## Report JSON structure

```json
{
  "bookId": "ancientgodlymonarch",
  "epubName": "ancientgodlymonarch",
  "fatalErrorCount": 0,
  "errorCount": 0,
  "warningCount": 0,
  "messages": [
    "ERROR(RSC-005): ancientgodlymonarch/OEBPS/content.opf(1,1): example"
  ]
}
```

`messages` contains FATAL / ERROR / WARNING strings collected during EpubCheck.
