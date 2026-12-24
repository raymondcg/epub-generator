# REQUIREMENTS — epub-generator

**Version:** 1.25.0   
**Last verified against codebase:** 2026-12-24

## BLUF

Generator builds one EPUB per request from a Postgres `generate_snapshots` row plus caller-supplied cover bytes. It does not mount bookdb, does not read `books` or `chapters`, and does not use Redis. Startup requires `EPUB_STACK_SCHEMA_VERSION=1.10.0`. Volume `0` is kept (not rewritten to `1`). Volume splitting and chapter cleanup belong to the orchestrator. A missing snapshot is 404, including temp-style ids (`__v`, `__gen`, `__vN_pK`) with no canonical-book fallback. Null optional book metadata (`translator`, `editor`, `subject`, `description`) is treated as empty string so FreeMarker does not 500. Blank chapter titles become `Chapter {sequence}`. After zip, in-memory chapter bodies and FreeMarker zip-map strings are cleared before EpubCheck; the HTTP result keeps slim `EpubCheckReportDto` counts (not `CustomReport`/`MasterReport`). Default packaging (`EPUB_GENERATOR_CONTENT_LAYOUT=per-chapter`) emits one `chapter_{volume}_{sequence}.xhtml` per chapter. Override `EPUB_GENERATOR_CONTENT_LAYOUT=single` to put every chapter in one `OEBPS/content.xhtml` document (`<section>` per chapter with id `chapter_{volume}_{sequence}`); OPF/TOC/nav hrefs then point at that file. Prose is XML-escaped/`<p>`-wrapped. Outermost `<table>` islands, including nested tables, are XHTML-normalized and list-repaired so `ul`/`ol` children are `li`. Reports are stored and looked up under the raw snapshot/request id. Preface includes last-read link (from `currentChapter`, including `(stubbed)` matches) and chapter progress counts.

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

- Default `EPUB_GENERATOR_CONTENT_LAYOUT=per-chapter`: one XHTML file per chapter (`OEBPS/chapter_{volume}_{sequence}.xhtml`); OPF/TOC/nav/preface hrefs use those files. Blank or missing layout values use `per-chapter`.
- Override `EPUB_GENERATOR_CONTENT_LAYOUT=single`: one spine document `OEBPS/content.xhtml` holds every included chapter as a `<section>` with id `chapter_{volume}_{sequence}`. OPF manifest/spine list a single `content` item. TOC hrefs are `content.xhtml#chapter_…`; landmarks Begin Reading points at `content.xhtml`. Preface last-read href is `content.xhtml#chapter_{volume}_{sequence}`. Unknown layout values refuse startup.
- Headings / TOC entries use **`${chapter.title}` only** (no sequence prefix). Null or blank titles become `Chapter {sequence}` so nav anchors stay non-empty. The content document `<title>` is the book/window title.
- Anchors / TOC fragment ids: `chapter_${volumeSequence}_${chapterSequence}` (defaults `1` / index when missing). Volume and sequence are rendered with FreeMarker computer number format (no locale grouping) so values ≥ 1000 stay NCName-safe (`chapter_2_1001`, never `chapter_2_1,001`).
- Body: prose is XML-escaped and wrapped in `<p>`. Outermost `<table>…</table>` islands, including nested tables, are normalized to XHTML (`<br />` / `<hr />`, named entities such as `&nbsp;` to numeric, illegal XML characters stripped) and lifted out of `<p>` when needed. Inside those islands, `ul`/`ol` children that are not `li` are repaired: nested lists move into a neighbouring `li` (or a new `li`), and other illegal children wrap in `li`. Titles and rendered bodies strip XML-illegal characters as a last defense.
- Reports are stored and fetched with the raw snapshot/request id, including apostrophes. `PathTokens.safeToken` is used only for ZIP, cover, and Content-Disposition paths.
- JSON: `chapterSequence` with `@JsonAlias("chapterNumber")`; `volumeSequence`, `update`, `contentHash`, `sourceUnavailable`, book `currentChapter` accepted.
- Preface (`preface_001.xhtml`): last chapter read (matches original or `(stubbed)` titles; otherwise `(not in this EPUB)` / not set) plus counts (total, with body, flagged update, source-unavailable-without-kept-body).
- Preface/OPF/cover templates use FreeMarker defaults (`!""`) for optional author/translator/editor/subject/description.

## Persistence

- Read-only `SELECT` of `generate_snapshots.payload` by `snapshot_key`.
- Datasource from `DB_*`. `ddl-auto` is `none`. Liquibase is disabled.
- `EPUB_STACK_SCHEMA_VERSION` must be `1.10.0` or the process refuses to start.
- Reports remain in-memory (`epub.report-store`, default `max-entries` 400 and TTL `PT1H`) as slim DTOs (counts + messages), not full EpubCheck report graphs. Capacity covers a full-catalog generate so the orchestrator can fetch messages immediately after each volume.

## Logging

Jar ships `log4j2.xml` with `monitorInterval="300"` and ISO-8601 `%d{yyyy-MM-dd'T'HH:mm:ss.SSSXXX}`. Compose may override via `LOGGING_CONFIG=file:/application/config/log4j2.xml`. EpubCheck INFO/USAGE maps to INFO; WARNING maps to WARN; ERROR/FATAL map to ERROR; WARN/ERROR lines include `createdAt=`. Missing or negative volume is rewritten to `1` with WARN. OPF/XHTML metadata strings strip XML-illegal characters. Generator start/created/valid/complete lines stay INFO. DEBUG/TRACE method flow is AOP (`LoggingAspect`). Generator does not persist `workflow_issues`; the orchestrator records generate issues after the generator response.

## Health

Actuator exposes `/actuator/health` (probes enabled) and `/actuator/prometheus` (Micrometer JVM/GC/memory meters plus generator phase timers). Compose healthchecks probe health with `curl` in the image; Prometheus scrapes the prometheus endpoint. `http.server.requests` publishes percentile histograms with `maximum-expected-value` `10m`. `epub.generator.duration` tags `phase=snapshot|render|epubcheck|total` and uses histogram `maximumExpectedValue` of 10 minutes. The existing `Complete in {} ms` INFO log stays.

## Appendix B — history

- **1.25.0 (2026-12-24):** Strip XML-illegal characters from OPF/XHTML metadata; EpubCheck INFO/USAGE log at INFO; WARN when rewriting a missing or negative volume.
- **1.24.0 (2026-12-24):** Default `EPUB_GENERATOR_CONTENT_LAYOUT` is `per-chapter`; `single` remains an explicit override. Null optional OPF metadata omits empty DC elements so EpubCheck stays clean.
- **1.23.0 (2026-12-24):** Stack schema pin `1.10.0` (aligned with Liquibase through `016-load-backup-timestamps`).
- **1.22.0 (2026-12-24):** Stack schema pin `1.9.0`. ISO-8601 logs; EpubCheck WARNING is WARN and ERROR/FATAL is ERROR; AOP DEBUG/TRACE.
- **1.21.0 (2026-12-24):** Stack schema pin `1.8.0` (aligned with Liquibase through `014-chapter-intentionally-blank`). Rendering still uses snapshot body text; orchestrator injects `intentionally blank` before the snapshot write.
- **1.20.0 (2026-12-23):** Table islands keep nested tables intact and repair illegal `ul`/`ol` nesting so EpubCheck accepts Royal Road list markup.
- **1.19.0 (2026-12-23):** Restore the pre-1.11 single `content.xhtml` package shape as the default, with `EPUB_GENERATOR_CONTENT_LAYOUT=per-chapter` override. Keep post-split rendering (escaped/wrapped prose, table islands, blank-title fallback), preface last-read/progress, NCName `?c` sequences, volume `0`, illegal XML strip, raw snapshot report keys, and phase timers. Raise generator and HTTP histogram maxima so p95 is not clipped at 30s.
- **1.18.0 (2026-12-23):** Emit generator snapshot/render/EpubCheck/total timers to Prometheus; enable HTTP percentile histograms. Existing `Complete in {} ms` log stays.
- **1.17.0 (2026-12-23):** Blank chapter titles fall back to `Chapter {sequence}`; table islands are XHTML-normalized; illegal XML characters are stripped; EpubCheck reports are keyed by the raw snapshot id; report-store default raised to 400 entries / 1 hour.
- **1.16.0 (2026-12-22):** Stack schema pin `1.7.0` (aligned with Liquibase through `013-chapter-toc-pattern`); keep chapter volume `0` instead of rewriting it to `1`.
- **1.15.1 (2026-12-19):** FreeMarker computer number format for chapter volume/sequence in OPF/TOC/XHTML ids and hrefs (fixes EpubCheck RSC-005 when sequence ≥ 1000).
- **1.15.0 (2026-12-18):** Stack schema pin `1.6.0` (aligned with Liquibase through `012-toc-match-tracking`).
- **1.14.0 (2026-12-18):** Stack schema pin `1.5.0` (aligned with Liquibase through `011-drop-import-state`).
- **1.13.0 (2026-12-18):** Stack schema pin `1.4.0` (aligned with Liquibase through `009-drop-pending-host`).
- **1.12.0 (2026-12-16):** Escape/wrap prose around table islands; last-read matches `(stubbed)` titles; drop always-zero without-body preface line; remove unused `content.ftl`.
- **1.11.0 (2026-12-16):** One XHTML per chapter; unescaped table HTML; preface last-read + progress counts; accept `currentChapter` / `sourceUnavailable`.
- **1.10.0 (2026-12-16):** Stack schema pin `1.3.0` (aligned with Liquibase through `008-chapter-updated`).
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
