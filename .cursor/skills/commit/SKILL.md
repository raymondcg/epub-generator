---
name: commit
description: Stage changes, create conventional commits, push the feature branch, and create or update a GitHub PR to main via gh CLI. Use when the user wants to commit work, ship a branch, or open a PR for current changes.
---

# Commit & PR

Ship current work: ensure the default base is `main`, auto-create a feature branch when needed, commit (with Bugbot fixes), push normally, and always create or update a PR to `main`. Squash happens only on PR merge to `main` — never rewrite or force-push the feature branch for squash.

## Sequence

1. **Base branch** — confirm the repo default base is `main` (`git symbolic-ref refs/remotes/origin/HEAD` or `gh repo view --json defaultBranchRef -q .defaultBranchRef.name`). STOP if it is `master` (or anything other than `main`); tell the user the skill requires `main`.
2. **Review** — `git status`, `git diff`, `git branch --show-current`. Classify the working state:
   - **Dirty** — uncommitted changes to ship.
   - **Clean + ahead of `main`** — commits already on the feature branch; skip commit, but still run the MERGED/CLOSED branch gate (step 4) before Bugbot → push → PR.
   - **Clean + not ahead** — STOP (nothing to commit or PR).
   On a feature branch (dirty or clean+ahead), check `gh pr view --json state` early: if the branch’s PR is **MERGED** or **CLOSED**, the plan must use a **new** branch from `origin/main` (do not push more onto the completed-PR branch).
3. **Plan** — group related files; draft conventional commit message(s) when dirty; present plan (and the intended feature-branch name if currently on `main`, or the **new** branch name if the current branch’s PR is MERGED/CLOSED); wait for explicit approval. Do **not** create or switch branches until the plan is approved.
4. **Branch** — after plan approval only: if on `main`, create and check out a feature branch from the approved plan title (kebab-case; prefer `feat/...`, use `fix/...` for clear bug fixes). If already on a feature branch, check whether that branch already has a **MERGED** or **CLOSED** PR (`gh pr view --json state`); if so, cut a **new** branch from `origin/main`, cherry-pick only the unmerged commit(s), and continue on that new branch — never push more onto the completed-PR branch. Otherwise keep the current feature branch. Never commit on `main`. If the user abandons the plan after a branch was created in this run and the branch has no commits, check out `main` and delete the unused local branch.
5. **Bugbot** — review the work that will land in the PR:
   - Dirty working tree → `Diff: uncommitted changes`
   - Clean tree, branch ahead of `main` → `Diff: branch changes`
   Follow the `review-bugbot` skill (Task/`bugbot` subagent when available; otherwise in-place). Present findings in the compact Severity / Location / Finding table.
6. **Select fixes** — if Bugbot reported **one or more** findings, ask which to fix and wait for an explicit choice (including "none" / skip). If there are **zero** findings (or no diff to review), skip this step and continue.
7. **Apply fixes** — perform only the selected fixes; leave unselected findings alone. Do not re-run Bugbot unless the user asks. Include these edits in the upcoming commit (and thus the PR). Do not re-approve the commit message unless the user changes it.
8. **Commit** — only when the tree is dirty (or became dirty from Bugbot fixes). Stage specific files (original plan + Bugbot fix files; never `git add -A` / `git add .`); commit with approved message. Keep feature-branch history as committed — do **not** soft-reset, squash locally, or rewrite history before push. If the tree is clean and the branch is already ahead of `main`, skip commit.
   - **Attribution check (required after every new commit, before push):** run `git log -1 --format=%B`. If the message contains `Co-authored-by: Cursor` / `cursoragent@cursor.com` / `Made-with: Cursor` / `Generated with Cursor`, strip those trailers with a **local** `git commit --amend` of that just-created, **unpushed** commit only (same tree, message otherwise unchanged). Do not amend commits that are already on the remote. Prefer keeping Cursor Settings → Source Control / Git & PRs → Attribution (Commit + PR) off, and `~/.cursor/cli-config.json` → `attribution.attributeCommitsToAgent` / `attributePRsToAgent` = `false`, so injection does not happen.
9. **Push** — `git push origin <branch>` (or `-u origin <branch>` on first push). Never `--force` / `--force-with-lease` for squash.
10. **Auth** — before calling `gh`, use keyring/`gh auth` + HTTPS git (see **GitHub auth** below). Do **not** map `GITHUB_PAT` into `GH_TOKEN`.
11. **PR** — always create or update a PR to `main` (see **Open or update PR** below). Ensure squash is the only allowed merge method (see **Squash-only merge**).
12. **Output** — commit SHA(s) (if any) and PR URL. **Recommend** invoking `@cleanup-commit` only after a **successful** PR open/update (a PR URL was reported). If `gh pr create` / PR update fails, report the failure and **do not** recommend `@cleanup-commit`. Do **not** run `@cleanup-commit` automatically as part of this skill.

## Open or update PR

**Always check PR state first** (do this before assuming an existing PR can be reused):

```bash
gh pr view --json url,state,mergedAt,closedAt,headRefName
```

| `state` | Action |
| --- | --- |
| no PR / `gh` errors with not found | Create a **new** PR (below) |
| `OPEN` | Reuse it — push already updates the branch; optionally `gh pr edit` title/body. Report the existing URL |
| `MERGED` or `CLOSED` | **Do not** edit or “update” that PR. Treat it as gone. Cut a **new** feature branch from `origin/main`, cherry-pick only the new unmerged commit(s), push, and `gh pr create` a **new** PR |

### Why MERGED/CLOSED must not be reused

`gh pr view` still resolves the old PR for the branch name after squash-merge. Editing its title/body or reporting its URL does **not** put new commits into review — the PR stays completed and `main` never sees the new work. Always open a fresh PR from a new branch in that case.

### New branch after a completed PR

```bash
git fetch origin main
git checkout -b feat/<new-slug> origin/main
git cherry-pick <sha-of-new-commit(s)>
git push -u origin HEAD
gh pr create --base main --title "<title>" --body "<body>"
```

Prefer a new slug (do not recycle the merged branch name). Include only commits that are not already on `origin/main`.

### New PR

```bash
gh pr create --base main --title "<title>" --body "<body>"
```

### Existing OPEN PR

If an **OPEN** PR for this branch already exists, do **not** open a duplicate. The normal push already updates it. Report the existing URL:

```bash
gh pr view --json url,state -q .url
```

Optional: refresh title/body with `gh pr edit` when the summary materially changed — **only when `state` is `OPEN`**.

## Squash-only merge

Squash is the **only** merge path onto `main`. Do **not** squash on the feature branch and do **not** force-push to achieve a single commit.

Before changing settings, read the current merge policy:

```bash
gh api "repos/{owner}/{repo}" --jq "{allow_squash_merge,allow_merge_commit,allow_rebase_merge}"
```

If squash is already the only enabled method, skip the PATCH. If merge commit or rebase is still enabled, tell the user the skill wants squash-only and ask before applying:

```bash
gh api "repos/{owner}/{repo}" -X PATCH \
  -f allow_squash_merge=true \
  -f allow_merge_commit=false \
  -f allow_rebase_merge=false
```

Resolve `{owner}/{repo}` from `gh repo view --json nameWithOwner -q .nameWithOwner`. If the API call fails for permissions, warn the user that merge commits/rebase may still be enabled and that merges to `main` must use squash. Never PATCH merge settings without either confirming they already match or getting user confirmation.

## GitHub auth

Prefer **HTTPS for git** and **keyring auth for `gh` API** (`gh auth setup-git` / Git Credential Manager). Do **not** export `GITHUB_PAT` (or ansible `.env` PATs) into `GH_TOKEN` — that overrides keyring.

1. Remotes should be HTTPS (`https://github.com/OWNER/REPO.git`), not `git@github.com:...`.
2. `gh config set git_protocol https`
3. Before `gh` calls, clear env overrides so keyring wins:

macOS/Linux (zsh/bash):

```bash
unset GH_TOKEN GITHUB_PAT
gh auth status
# expect: Logged in … (keyring), Git operations protocol: https
```

Windows (PowerShell):

```powershell
Remove-Item Env:GH_TOKEN -ErrorAction SilentlyContinue
Remove-Item Env:GITHUB_PAT -ErrorAction SilentlyContinue
gh auth status
# expect: Logged in … (keyring), Git operations protocol: https
```

If `gh auth status` fails with no keyring login, run `gh auth login -h github.com -p https -w` once (keyring + HTTPS). `GITHUB_PAT` remains for Pi/ansible container git only — never for local `gh` / `git push`.

## Hard rules

**NEVER**

- Commit on `main`
- Proceed when the default base is `master` (or anything other than `main`)
- `git add -A` / `git add .`
- `--no-verify`, `--no-gpg-sign`, `--force` / `-f` / `--force-with-lease`, `--amend` on pushed commits
- Soft-reset or locally squash the feature branch to fake a single commit
- Ask whether to open a PR — always create or update
- Add AI attribution (`Co-Authored-By`, `Generated with...`, `Made-with: Cursor`) — Cursor may still inject `Co-authored-by: Cursor <cursoragent@cursor.com>` after `git commit`; strip it per the Commit attribution check before push
- Skip the approval step for the commit/ship plan
- Create a feature branch before the plan is approved
- Ask for Bugbot fix selection when there are zero findings
- Unconditionally PATCH repo merge settings without a read-first check / user confirmation
- Run `git commit` when the working tree is clean (use push/PR-only path instead)

**ALWAYS**

- Conventional commit: `type(scope): description` — types: `feat` `fix` `docs` `style` `refactor` `perf` `test` `chore` `ci` `build`
- Imperative mood, lowercase start, no trailing period
- Title ≤ 50 chars (description ≤ 72)
- Stage specific paths only
- When Bugbot reports findings, wait for the user to choose which to fix (or skip) before committing; stage those fix files with the planned changes so they land in the same commit and PR
- Review with `Diff: uncommitted changes` when dirty, `Diff: branch changes` when clean and ahead of `main`
- Auto-create a `feat/...` or `fix/...` branch from plan titles when on `main` (only after plan approval)
- Target PRs at `main`; ensure squash is the only enabled merge method (read first; confirm before changing)
- Create a new PR or update the existing **OPEN** one for the branch; if the branch’s PR is MERGED/CLOSED, open a **new** PR from a new branch (never reuse the completed PR)
- After a successful PR open/update (URL reported), recommend invoking `@cleanup-commit` to watch until the user merges in the portal, then clean up; if PR create fails, do not recommend `@cleanup-commit`; never run cleanup automatically as part of `commit`
- On clean+ahead (and dirty) feature branches, run the MERGED/CLOSED gate before Bugbot/push; never push more commits onto a completed-PR branch

## PR body template

```markdown
## Summary
<1-3 bullet points>

## Changes
- <change>

## Testing
- [ ] <check>
```

Include breaking changes and related issues when applicable. No AI attribution.

## Errors

| Symptom | Action |
| --- | --- |
| Default base is `master` (not `main`) | STOP — skill requires `main` |
| On `main` with work to ship | After plan approval: `git checkout -b feat/<slug-from-plans>` (or `fix/...`) then continue |
| Plan abandoned after unused branch create | `git checkout main` and delete the unused local branch |
| Clean tree and not ahead of `main` | Stop — nothing to commit or PR |
| Clean tree but ahead of `main` | Skip commit; still MERGED/CLOSED gate; if completed PR, new branch + cherry-pick; then Bugbot; push; open/update PR |
| `gh pr create` fails | Report error; do not recommend `@cleanup-commit` |
| `gh` missing | `brew install gh` or install GitHub CLI |
| `gh` not authenticated | Unset `GH_TOKEN`/`GITHUB_PAT`, then `gh auth login -h github.com -p https -w` (keyring). Do not map ansible `GITHUB_PAT` into `GH_TOKEN` |
| Squash-only API fails | Warn user; still create/update PR; merges to `main` must use squash |
| Branch PR is `MERGED` or `CLOSED` | Do not `gh pr edit` / report that URL as the ship target. New branch from `origin/main` + cherry-pick new commits + `gh pr create` |
| `gh pr view` succeeds but `state` ≠ `OPEN` | Same as MERGED/CLOSED — completed PRs are not updatable for new work |
