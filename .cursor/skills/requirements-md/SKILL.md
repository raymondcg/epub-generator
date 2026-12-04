---
name: requirements-md
description: >-
  Owns creation and incremental maintenance of the repo-root REQUIREMENTS.md
  system of record for implemented behavior. Invoke (1) when REQUIREMENTS.md is
  missing or stale after a large gap from the codebase, (2) immediately after any
  change that alters dashboard tabs/panels, collect contracts, snapshot or tracker
  schemas, roster/audit rules, DQ checks, CLI flags/exits/outputs, privacy
  constraints, agent/skill routing, visual tokens, or recreate checklist, and (3)
  as a pre-PR gate to verify REQUIREMENTS.md matches the PR diff. Skip for
  test-only, formatting-only, AGENTS/README-only, or single-file bugfixes that do
  not change implemented contracts. Updates commit atomically with the motivating
  behavior change — never as a standalone docs commit. Preserves user-added notes;
  updates only sections affected by the change. Bumps Version and appends Appendix
  B on every content change.
metadata:
  version: "1.0.0"
---

# REQUIREMENTS.md Setup & Maintenance Guide

## Overview

`REQUIREMENTS.md` at the repository root is the **system of record** for what this project implements (schemas, CLIs, dashboard rules, privacy, recreate checklist). Skill files (`SKILL.md`, `SPEC.md`, `references/*`) are short invoke/workflow contracts only — they must not become a second requirements copy. Domain terminology lives in `.cursor/rules/glossary.mdc` ([`../../rules/glossary.mdc`](../../rules/glossary.mdc) when present). Always-apply governance: `.cursor/rules/requirements.mdc` ([`../../rules/requirements.mdc`](../../rules/requirements.mdc)).

## Purpose

- **Authoritative contracts:** document implemented behavior so agents plan against reality, not intentions.
- **Atomic hygiene:** keep Version + Appendix B aligned with the same change that altered behavior.
- **Thin skills:** prevent skill files from re-expanding into a parallel SoT.
- **Accuracy:** minimize hallucinations by stating what the code and configs actually do.

## When to Create REQUIREMENTS.md

### For New Projects

Create after the first implemented feature that establishes product contracts (schemas, CLIs, outputs).

### For Existing Codebases

If missing, create immediately from a codebase scan before further behavior work. Prefer reconstructing from `src/`, `config/`, and existing skills rather than inventing planned features.

## File Location

**IMPORTANT:** `REQUIREMENTS.md` must live at the **root** of the project directory.

```
<repo>/
├── REQUIREMENTS.md   ← place it here (root level)
├── AGENTS.md
├── src/
├── config/
└── .cursor/
```

## When to Update

- **After behavior changes:** tabs/panels, collect contracts, snapshot/tracker schemas, roster/audit rules, DQ checks, CLI flags/exits/outputs, privacy, agent/skill routing, visual tokens, recreate checklist — update affected sections and bump **Last verified against codebase** only when content was checked against code.
- **Pre-PR gate:** verify the file matches the PR diff and codebase; re-verify affected sections.
- **Stale recovery:** large gap between doc and codebase.

## When to Skip

- Test-only, formatting-only, `AGENTS.md`/`README`-only edits that do not change implemented contracts.
- Single-file bugfixes that do not alter behavior, schemas, CLIs, outputs, privacy, or agent contracts.
- Pure glossary term additions that do not change product contracts (update `glossary.mdc` only).

## Update Process

**Important:** Always follow [Best Practices](#best-practices) and [Verification](#verification).

1. **Read** the relevant numbered sections (and the motivating diff/code) before editing.
2. **Edit** only sections affected by the change. Do **not** overwrite user-added notes or open-decision records unless the change resolves them. Keep unchanged sections.
3. **Bump Version** in the header (minor for content patches) and BLUF of the change.
4. **Append** a short note under Appendix B (version history) with date and summary of the change.
5. **Thin-pointer skills:** if a skill's invoke/workflow summary must mention the change, keep it a pointer into `REQUIREMENTS.md`; do not paste full contracts into `SKILL.md` / `SPEC.md` / `references/*`.
6. **Glossary:** new recurring domain terms → `.cursor/rules/glossary.mdc`; not a glossary fork here.
7. **AGENTS.md:** update only for structure / skill index / setup changes (see `@agents-md` patterns if present).
8. **Commit atomically** with the motivating behavior change — not as a standalone end-of-session docs commit.

## Section Map

Use the existing numbered outline. Do **not** paste the full document into this skill.

| Section | Covers |
| --- | --- |
| Header | Project, Version, Status, Last verified |
| §1 Purpose and scope | In/out of scope, success criteria |
| §2 Project context | Users, leadership, defaults, data classes |
| §3 Layout and stack | Paths, env roots, file naming, gitignore |
| §4 Architecture | Modes, regen, data flow |
| §5 Non-negotiables | Hard product constraints |
| §6 Configuration contracts | YAML / workbook contracts |
| §7 Data model and I/O | Tracker YAML, snapshots, inputs |
| §8–12 Product surfaces | CoS dashboard, roster, FAST, AI, Git |
| §13 Data quality audit | Profiles, checks, index CLI |
| §14 Agent and skill contracts | Skills, route table, agent |
| §15 CLI reference | Core CLIs and libraries |
| §16–17 Visual / quality | Tokens, recreate/regen acceptance |
| §18–21 Limitations / decisions | Glossary pointer, open decisions, files |
| §22 Maintenance rules | Read-before / update-after rules; recreate checklist commands |
| Appendix A | Supporting material |
| Appendix B | Version history |

### Header fields to maintain on content change

- **Version** — always bump when body changes.
- **Last verified against codebase** — only when sections were checked against code.
- **Status** — remains `Living document — what is implemented`.

## Verification

Before finishing:

1. **READ** the edited sections. **CHECK** no empty placeholders, no `TODO` markers for implemented contracts, no invented metrics/paths.
2. **CHECK** "**Version**" header matches the newest Appendix B entry.
3. **CHECK** `SKILL.md` / `SPEC.md` / `references/*` remain thin pointers (no second full requirements copy under `.cursor/skills/**`).
4. **CHECK** new domain terms landed in `glossary.mdc` when introduced.
5. **CHECK** every behavior/schema/CLI/privacy/agent-contract change has a matching section edit + Appendix B note.
6. **Pre-PR:** diff vs `REQUIREMENTS.md` — **FIX** discrepancies before proceeding.

## Best Practices

### DO

- Be factual; document **actual** implementation.
- Update only affected sections.
- Bump Version and append Appendix B in the same change.
- Prefer `REQUIREMENTS.md` over skill files when they disagree; then fix the skill pointer.
- Keep open decisions in §20 until resolved; then move resolved items into implemented sections.

### DON'T

- Document planned features as if implemented.
- Reintroduce a full requirements copy under `.cursor/skills/**`.
- Fork glossary into `REQUIREMENTS.md` or `AGENTS.md`.
- Rewrite the entire file for a small change.
- Leave Version / Appendix B out of sync.
- Invent CLIs, paths, or schema fields not present in the repo.

## Sample Prompts

- `@requirements-md` Update `REQUIREMENTS.md` for the behavior I just changed.
- `@requirements-md` Verify `REQUIREMENTS.md` matches the current PR diff.
- `@requirements-md` `REQUIREMENTS.md` is missing / stale — rebuild from the codebase.

## Integration With Workflows

### Pre-Task

Read relevant `REQUIREMENTS.md` sections before planning or implementing changes to behavior, schemas, CLIs, outputs, privacy, or agent contracts.

### Post-Task

Invoke this skill (or apply its process) after any in-scope behavior change, and as a pre-PR gate.

## Troubleshooting

### REQUIREMENTS.md Does Not Exist

1. Create it at repo root.
2. Scan `src/`, `config/`, `.cursor/skills/`, and outputs contracts.
3. Fill §§1–22 + Appendices from **implemented** state only.
4. Set Version `1.0` (or continue the project's series) and seed Appendix B.
5. Run Verification before proceeding.

### Skill Files Disagree With REQUIREMENTS

Prefer `REQUIREMENTS.md`. Shrink the skill file back to an invoke/workflow pointer into the correct section(s).
