---
name: upgrade-java
description: >-
  Upgrade Maven/Spring Boot Java projects to the latest Java LTS and latest
  Spring Boot, bump Maven plugins and third-party deps, fix compile/test
  fallout, verify the build. Use when the user asks to
  upgrade Java, upgrade Spring Boot, bump to a Java LTS, or modernize Maven
  dependencies on a Spring Boot project.
disable-model-invocation: true
---

# Upgrade Java

Upgrade a Maven/Spring Boot project to the current Java LTS and latest Spring Boot. Stop after Bugbot findings. Do **not** commit, push, or open a PR unless the user asks separately.

## Progress checklist

```
- [ ] 1. Branch
- [ ] 2. Resolve target versions
- [ ] 3. Bump POMs
- [ ] 4. Fix fallout
- [ ] 5. Verify build
```

## 1. Branch

From a clean default-branch HEAD, create:

`upgrade/java{N}-spring-boot-{X.Y}`

Example: `upgrade/java25-spring-boot-4.2`

## 2. Resolve target versions

Look up current releases (do not hardcode stale versions):

| Target | Source |
|--------|--------|
| Java | Latest **LTS** (Oracle roadmap / OpenJDK) |
| Spring Boot | Latest **stable** GA (spring.io / Maven Central) |
| Maven plugins | Latest Central: compiler, resources, surefire, failsafe, formatter |
| Third-party deps | Latest Central for anything the project pins outside the Boot BOM |

Confirm the chosen Spring Boot line supports the target Java LTS before bumping.

## 3. Bump POMs

Update every relevant `pom.xml` (root, BOM, modules):

- Set `java.version` and prefer `maven.compiler.release` (drop legacy `source`/`target`/`compilerVersion` when possible).
- Set Spring Boot version; keep importing `spring-boot-dependencies` and aligning `spring-boot-maven-plugin`.
- Bump pinned third-party deps to latest Central.
- Drop unused version overrides so Boot’s BOM owns Jackson, JUnit, FreeMarker, Log4j, commons-lang3, etc. when safe.
- Ensure test-only artifacts (`spring-boot-starter-test`, JUnit, `spring-test`) use `scope=test`; remove redundant test deps covered by the starter.
- On Boot 4+, use technology-specific starters when modular auto-config requires them.

## 4. Fix fallout

Compile early and fix until green:

- API renames / removals in upgraded libraries.
- Stricter validators or schema rules that break tests (update call sites, templates, or fixtures as needed).
- Hardcoded FreeMarker `Version("…")` → classpath `Configuration.VERSION_*` matching Boot-managed FreeMarker.
- `javax` → `jakarta` only if the app still has those imports.
- Temporarily add `spring-boot-properties-migrator` if property renames appear; remove after verifying.
- No unrelated feature work—only what the upgrade needs to compile and pass tests.

## 5. Verify build

Run on the target JDK:

```bash
mvn --batch-mode --errors --fail-at-end --show-version clean install
```

Confirm the expected artifact still builds (e.g. fat JAR / main module). Update README only if build/run Java requirements changed.

## Done when

- Upgrade branch exists with POM + necessary code fixes.
- `mvn clean install` succeeds on the target JDK.

## Out of scope

- Git commit, push, or PR
- Feature work unrelated to the upgrade
