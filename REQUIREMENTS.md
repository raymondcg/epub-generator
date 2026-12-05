# REQUIREMENTS — epub-generator

**Version:** 1.1.0  
**Last verified against codebase:** 2026-12-05

## BLUF

Generator builds one EPUB per request from Redis book JSON + caller-supplied cover bytes. It does not mount bookdb and does not persist canonical books.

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

## Redis

- Read-only for book JSON.
- Reports remain in-memory (`epub.report-store`).

## Appendix B — history

- **1.1.0 (2026-12-05):** Replaced multipart `book` JSON with `bookId` + Redis load; cover remains API parameter.
- **1.0.0:** Multipart book JSON + cover generate API.
