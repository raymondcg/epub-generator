# REQUIREMENTS — epub-generator

**Version:** 1.9.0  
**Last verified against codebase:** 2026-12-09

## BLUF

Generator builds one EPUB per request from a Postgres `generate_snapshots` row plus caller-supplied cover bytes. It does not mount bookdb, does not read `books` or `chapters`, and does not use Redis. Startup requires `EPUB_STACK_SCHEMA_VERSION=1.2.0`. Volume splitting and chapter cleanup belong to the orchestrator. A missing snapshot is 404, including temp-style ids (`__v`, `__gen`, `__vN_pK`) with no canonical-book fallback. Null optional book metadata (`translator`, `editor`, `subject`, `description`, chapter titles) is treated as empty string so FreeMarker does not 500. After zip, in-memory chapter bodies and FreeMarker zip-map strings are cleared before EpubCheck; the HTTP result keeps slim `EpubCheckReportDto` counts (not `CustomReport`/`MasterReport`).

## Generate API

`POST /api/v1/epub` (`multipart/form-data`)

| Part | Required | Notes |
|------|----------|-------|
| `bookId` | yes | `generate_snapshots.snapshot_key`. Missing snapshot → 404. |
| `cover` | yes | JPEG/PNG bytes |

- **200:** `application/epub+zip` + `X-EpubCheck-*` headers  
- **400:** missing parts / bad cover  
- **404:** generate snapshot not found  
- **413:** multipart too large  
- **500:** unexpected generation failure; body `error` is the exception message when available  

## Chapter rendering

- Headings / TOC entries use **`${chapter.title}` only** (no sequence prefix); null title → empty.
- Anchors: `chapter_${volumeSequence}_${chapterSequence}` (defaults `1` / `0` when missing).
- JSON: `chapterSequence` with `@JsonAlias("chapterNumber")`; `volumeSequence`, `update`, `contentHash` accepted on chapter objects.
- Preface/OPF/cover templates use FreeMarker defaults (`!""`) for optional author/translator/editor/subject/description.

## Persistence

- Read-only `SELECT` of `generate_snapshots.payload` by `snapshot_key`.
- Datasource from `DB_*`. `ddl-auto` is `none`. Liquibase is disabled.
- `EPUB_STACK_SCHEMA_VERSION` must be `1.2.0` or the process refuses to start.
- Reports remain in-memory (`epub.report-store`) as slim DTOs (counts + messages), not full EpubCheck report graphs.

## Logging

Jar ships `log4j2.xml` with `monitorInterval="300"`. Compose may override via `LOGGING_CONFIG=file:/application/config/log4j2.xml`.

## Health

Actuator exposes `/actuator/health` (probes enabled) and `/actuator/prometheus` (Micrometer JVM/GC/memory meters). Compose healthchecks probe health with `curl` in the image; Prometheus scrapes the prometheus endpoint.

## Appendix B — history

- **1.9.0 (2026-12-09):** Expose `/actuator/prometheus` via `micrometer-registry-prometheus` for JVM/GC metrics.
- **1.8.0 (2026-12-09):** Spring Boot Actuator health endpoint for compose healthchecks; image installs `curl`.
- **1.7.0 (2026-12-09):** `EPUB_STACK_SCHEMA_VERSION=1.2.0` refuses startup on a mismatch.
- **1.6.0 (2026-12-09):** Clear zip maps and chapter bodies after zip before EpubCheck; `GenerationResult` carries `EpubCheckReportDto` instead of pinning `CustomReport`.
- **1.5.1 (2026-12-08):** Null-safe FreeMarker for optional metadata (fixes 500 when `translator`/etc. are null in the snapshot). Generation 500 responses include the failure message.
- **1.5.0 (2026-12-08):** `EPUB_STACK_SCHEMA_VERSION=1.1.0` refuses startup on a mismatch.
- **1.4.0 (2026-12-08):** Load the generate snapshot from Postgres by id. Temp-style ids fail closed when the snapshot is missing. Redis book reads removed.
- **1.3.0 (2026-12-06):** Log4j `monitorInterval=300` + compose `LOGGING_CONFIG` config mount.
- **1.2.0 (2026-12-05):** Title-only FreeMarker headings; anchors use volume+chapter sequence; chapter model renamed from `chapterNumber`.
- **1.1.0 (2026-12-05):** Replaced multipart `book` JSON with `bookId` + Redis load; cover remains API parameter.
- **1.0.0:** Multipart book JSON + cover generate API.
