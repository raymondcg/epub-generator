# AGENTS.md - Codebase Context for AI AGENTS

**NOTE FOR FUTURE AI AGENTS:**
- Read this file FIRST before starting any new task
- Use this context to write accurate task prompts, execution plans, and milestones
- Update this file after your task completes (incremental updates only for relevant changes)

## Last Updated
- **Date**: 2026-12-24T15:10:00Z
- **Task**: Bump stack schema pin to 1.8.0 for intentionallyBlank chapters
- **Developer**: AI Agent

## Description
Long-lived Spring Boot service that loads a generate snapshot from Postgres by `bookId` (`generate_snapshots.snapshot_key`), accepts a cover image multipart, builds and EpubCheck-validates a single EPUB in memory, and exposes the latest validation report per book id (FIFO + TTL slim DTO). After zip, chapter bodies and FreeMarker zip-map strings are cleared before EpubCheck; `GenerationResult` keeps `EpubCheckReportDto` counts, not `CustomReport`. Missing snapshots, including `__v` / `__gen` / `__vN_pK`, are 404 with no canonical-book fallback. FreeMarker defaults to **one `OEBPS/content.xhtml`** with a `<section>` per chapter (`chapter_{volume}_{sequence}` ids; title-only headings with `Chapter {sequence}` when blank; prose escaped/`<p>`-wrapped; outermost table islands, including nested tables, XHTML-normalized and list-repaired). `EPUB_GENERATOR_CONTENT_LAYOUT=per-chapter` restores one XHTML file per chapter. EpubCheck reports are stored under the raw snapshot id. Preface lists last-read (`currentChapter`, including `(stubbed)` matches) and chapter progress counts. POST `/api/v1/epub` returns EPUB bytes with `X-EpubCheck-*` headers. Canonical persistence and volume splitting belong to callers (orchestrator). Actuator exposes `/actuator/health` (compose healthchecks) and `/actuator/prometheus` (Micrometer JVM/GC plus `epub.generator.duration` phases snapshot/render/epubcheck/total; histogram max 10 minutes).

## Technology Stack
- Java 25, Maven multi-module
- Spring Boot 4.2.0 (`spring-boot-starter-web`, Actuator health + Prometheus, Spring Data JPA, PostgreSQL, Log4j2)
- FreeMarker EPUB templates, Jackson, Jsoup, EpubCheck 5.4.0
- Container: multi-stage Dockerfile (Maven Corretto 25 → Eclipse Temurin 25 JRE + curl)

## Project structure
```
epub-generator-build/          # root aggregator POM
  epub-generator-bom/          # dependency/plugin BOM (exec classifier fat JAR)
  epub-generator/              # Spring Boot app module
    src/main/java/.../web/     # REST controllers + exception advice
    src/main/java/.../book/    # generate snapshot reader
    src/main/java/.../generator/  # in-memory generate + report store
    src/main/resources/application.yml  # Postgres + multipart limits + report-store cap
    src/main/resources/templates/ # FreeMarker EPUB templates
  scripts/                     # container smoke test
  .github/workflows/           # Docker Hub build/push + smoke
```

## Dependency Files
- Root `pom.xml`, `epub-generator-bom/pom.xml`, `epub-generator/pom.xml`
- `Dockerfile`

## Local Development Setup

**Prerequisites:** JDK 25+, Maven 3.9+, Podman (or Docker) for image smoke

**Environment Setup:** Defaults in `epub-generator/src/main/resources/application.yml` (`DB_HOST`/`DB_PORT`/`DB_NAME`/`DB_USERNAME`/`DB_PASSWORD`, `EPUB_STACK_SCHEMA_VERSION` must be `1.8.0`, multipart limits, `epub.report-store.*`). The orchestrator must have written `generate_snapshots` for the requested id. Compose may mount `log4j2.xml` via `LOGGING_CONFIG` (`monitorInterval=300`). Compose heap is `-Xmx512m` with container limit `768m`. There is no Redis.

**Setup Commands:**
1. **Install / build:** `mvn --batch-mode --errors --fail-at-end --show-version clean install`
2. **Run tests:** included in `mvn clean install` (Surefire `*Test.java`)
3. **Start:** `java -jar epub-generator/target/epub-generator-exec.jar` (port 8080)
4. **Podman:** `podman build -t epub-generator .` then `podman run --rm -p 8080:8080 epub-generator`
5. **Smoke:** `bash scripts/smoke-container.sh epub-generator:smoke`

**Verification:**
- Unit/WebMvc tests under `epub-generator/src/test`
- `scripts/smoke-container.sh` hits `POST /api/v1/epub` and `GET /api/v1/epub/reports`
- API and JSON shapes: see `readme.md`

**Common Issues:**
- Use `epub-generator-exec.jar` (classifier `exec`), not the thin jar
- Multipart `bookId` + cover (JPEG/PNG) required; missing generate snapshot → 404
- Oversized uploads return HTTP 413; raise multipart limits in `application.yml` if needed

## Development workflow
- Default branch: `main`
- CI: `.github/workflows/docker-image.yml` — smoke build on PR/push, multi-arch push to Docker Hub on push to `main`
- Prefer small PRs; keep `AGENTS.md` aligned with structural/command changes
- **Pre-commit (required):** run `mvn --batch-mode --errors --fail-at-end --show-version clean install` from the repo root. `formatter-maven-plugin` is bound to the **`clean`** phase (`etc/eclipse/JavaCodeStyle.xml`); `install` alone does **not** format. Stage any intentional formatter diffs and include them in the commit so every commit shares the same formatting.
- **Line endings:** `.gitattributes` sets `* text=auto eol=lf` (LF in index and working tree). Do **not** discard dirty files that are only EOL noise.
- **EOL repair (when dirt comes from attributes/config drift):**
  1. Diagnose: `git config --show-origin --get-regexp "core\.(autocrlf|eol|safecrlf)"` and confirm `.gitattributes` still has `eol=lf`.
  2. Align the **local** repo (not system/global unless the user asks): `git config --local core.autocrlf false` so attributes win over Git-for-Windows defaults (`core.autocrlf=true` fights `eol=lf`). Unset a conflicting local `core.eol` if set.
  3. Renormalize and keep the result: `git add --renormalize .` then review with `git status` / `git diff --cached`. Commit the normalization (or fold it into the feature commit) — never `checkout`/`restore`/`reset` away EOL-only dirt as a “fix”.
