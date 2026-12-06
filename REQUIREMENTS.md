# REQUIREMENTS — epub-generator

**Version:** 1.3.0  
**Last verified against codebase:** 2026-12-06

## BLUF

Generator builds one EPUB per request from Redis book JSON + caller-supplied cover bytes. It does not mount bookdb and does not persist canonical books. Volume splitting and chapter cleanup belong to the orchestrator.

## Generate API

`POST /api/v1/epub` (`multipart/form-data`)

| Part | Required | Notes |
|------|----------|-------|
| `bookId` | yes | Lookup `book:temp:{id}` then `book:{id}` |
| `cover` | yes | JPEG/PNG bytes |

- **200:** `application/epub+zip` + `X-EpubCheck-*` headers  
- **400:** missing parts / bad cover  
- **404:** book id not in Redis  
- **413:** multipart too large  

## Chapter rendering

- Headings / TOC entries use **`${chapter.title}` only** (no sequence prefix).
- Anchors: `chapter_${volumeSequence}_${chapterSequence}` (defaults `1` / `0` when missing).
- JSON: `chapterSequence` with `@JsonAlias("chapterNumber")`; `volumeSequence`, `update`, `contentHash` accepted on chapter objects.

## Redis

- Read-only for book JSON.
- Reports remain in-memory (`epub.report-store`).

## Logging

Jar ships `log4j2.xml` with `monitorInterval="300"`. Compose may override via `LOGGING_CONFIG=file:/application/config/log4j2.xml`.

## Appendix B — history

- **1.3.0 (2026-12-06):** Log4j `monitorInterval=300` + compose `LOGGING_CONFIG` config mount.
- **1.2.0 (2026-12-05):** Title-only FreeMarker headings; anchors use volume+chapter sequence; chapter model renamed from `chapterNumber`.
- **1.1.0 (2026-12-05):** Replaced multipart `book` JSON with `bookId` + Redis load; cover remains API parameter.
- **1.0.0:** Multipart book JSON + cover generate API.
