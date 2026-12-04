# requirements-md

| | |
| --- | --- |
| **Phase** | Context / Contracts |
| **Writes to** | repo-root `REQUIREMENTS.md` |

Create and incrementally maintain the repo-root `REQUIREMENTS.md` system of record for implemented behavior (schemas, CLIs, dashboard rules, privacy, recreate checklist). Skill files stay short invoke/workflow contracts; this skill keeps the SoT accurate and versioned.

## When to Use

- **Missing or stale:** `REQUIREMENTS.md` is absent or far behind the codebase.
- **After behavior changes:** tabs/panels, collect contracts, schemas, CLIs, privacy, agent/skill routing, visual tokens, or recreate checklist changed.
- **Pre-PR gate:** verify `REQUIREMENTS.md` still matches the PR diff before shipping.

## When Not to Use

- Test-only, formatting-only, `AGENTS.md`/`README`-only, or single-file bugfixes that do not change implemented contracts.
- You just want to read contracts → open `REQUIREMENTS.md` (and `.cursor/rules/requirements.mdc`) directly.

## Why It Helps

- **Single SoT:** agents plan against documented implementation, not guessed intent.
- **Atomic hygiene:** Version + Appendix B stay aligned with the change that altered behavior.
- **Thin skills:** prevents `.cursor/skills/**` from growing a second requirements copy.
- **Fewer hallucinations:** documents actual contracts present in `src/` and `config/`.

## Sample Prompts

- `@requirements-md` Update `REQUIREMENTS.md` for the behavior I just changed.
- `@requirements-md` Verify `REQUIREMENTS.md` matches the current PR diff.
- `@requirements-md` `REQUIREMENTS.md` is missing / stale — rebuild from the codebase.

## How It Fits

- **Always-apply rule:** `.cursor/rules/requirements.mdc` ([`../../rules/requirements.mdc`](../../rules/requirements.mdc)) requires read-before / update-after.
- **Product skills** point into `REQUIREMENTS.md`; this skill owns keeping that file current.
- **Domain terms** stay in `.cursor/rules/glossary.mdc` ([`../../rules/glossary.mdc`](../../rules/glossary.mdc) when present).
- `AGENTS.md` stays the workspace index / setup companion — update it only for structure, skill index, or setup changes (see `@agents-md`).
- Keep `REQUIREMENTS.md` updates atomic with the motivating behavior change — never as a standalone end-of-session docs commit.

## Recommendations

- Use a medium-thinking model or better for best results.
- Update only affected sections; bump Version and append Appendix B on every content change.
- Prefer `REQUIREMENTS.md` over skill `SPEC.md` / `references/**` when they disagree, then shrink the skill back to a pointer.
