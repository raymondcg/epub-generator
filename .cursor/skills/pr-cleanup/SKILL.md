---
name: pr-cleanup
description: After merged PRs, switch to main, pull, and delete local/remote feature branches. Use when the user asks to clean up after merged PRs, switch back to main, delete feature branches, or finish a multi-repo ship once PRs are completed.
---

# PR cleanup

Post-merge hygiene: confirm feature-branch PRs are **MERGED**, sync `main`, and delete the feature branch locally and on the remote. Do **not** run this as part of `commit-pr` unless the user separately invokes this skill.

## Sequence

1. **Auth** — before calling `gh`, ensure `GH_TOKEN` is set (see **GitHub auth** below).
2. **Scope** — for each git repo in the workspace (or those the user named): identify candidate feature branches — the current branch if it is not `main`, plus any local branches matching `feat/*`, `fix/*`, `chore/*`, or `docs/*`. Do **not** filter with `git branch --merged origin/main` (squash merges leave tips that are not ancestors of `main`). Decide safety per candidate in the gate step.
3. **Gate** — for each candidate branch independently:
   - **Safe to clean** when an associated PR has `state == MERGED`, **or** the branch tip is already an ancestor of `origin/main`.
   - If the PR is still `OPEN`, or neither condition holds: **skip that branch** (report reason) and continue with other candidates. Do **not** STOP the whole repo for one unsafe candidate.
4. **Working tree** — if the working tree is dirty, STOP that repo (do not discard uncommitted work). Repo-level STOP also applies if `main` sync fails.
5. **Sync main** — `git fetch origin main` → `git checkout main` → `git pull --ff-only origin main`.
6. **Delete branches** — for each branch that passed the gate:
   - local: try `git branch -d <branch>` first. If Git rejects with “not fully merged” **and** the MERGED-PR gate already passed (typical after squash-merge), use `git branch -D <branch>`. Do not use `-D` without a passed gate.
   - remote: `git push origin --delete <branch>` when `origin/<branch>` exists
7. **Output** — per repo: now on `main` at SHA; branches deleted (local/remote); branches skipped with reason; any STOPPED repos with reason.

## Gate checks

```bash
gh pr list --head <branch> --state merged --json number,url,state,mergedAt
git fetch origin main
git merge-base --is-ancestor <branch> origin/main
```

Treat the branch as safe to delete only when a MERGED PR exists for that head **or** `merge-base --is-ancestor` succeeds against `origin/main`.

## GitHub auth

Same mapping as `commit-pr`. The `gh` CLI reads **GH_TOKEN**, but secure-app-launcher injects the PAT as **GITHUB_PAT**. Map it before running any `gh` command.

macOS/Linux (zsh/bash):

```bash
export GH_TOKEN="${GH_TOKEN:-$GITHUB_PAT}"
gh auth status
```

Windows (PowerShell):

```powershell
$env:GH_TOKEN = if ($env:GH_TOKEN) { $env:GH_TOKEN } else { $env:GITHUB_PAT }
gh auth status
```

If neither `GH_TOKEN` nor `GITHUB_PAT` is set, `gh auth status` fails — either authenticate interactively (`gh auth login`) or relaunch Cursor via secure-app-launcher with `GITHUB_PAT` in the vault.

## Hard rules

**NEVER**

- Delete `main`
- Run cleanup as part of `commit-pr` unless the user separately invokes this skill
- Force-delete remote branches that still have an OPEN PR
- `git clean` / discard uncommitted files
- Use `git branch -D` unless the gate already passed (MERGED PR or ancestor-of-`origin/main`)
- Proceed on a dirty working tree for that repo

**ALWAYS**

- Prefer `git branch -d` first; fall back to `-D` only when `-d` fails after a passed MERGED-PR gate (squash-merge)
- Confirm MERGED PR or ancestor-of-`origin/main` before deleting
- Skip unsafe candidates per branch; continue cleaning other safe branches in the same repo
- Sync `main` with `--ff-only` before reporting done
- Report skipped branches and stopped repos with a clear reason

## Errors

| Symptom | Action |
| --- | --- |
| Candidate PR is `OPEN` | Skip that branch — do not delete it; continue other candidates; report the PR URL |
| Branch not ancestor of `origin/main` and no MERGED PR | Skip that branch — do not delete it; continue other candidates |
| Dirty working tree | STOP that repo — do not discard work |
| `git pull --ff-only` fails | STOP — resolve divergence on `main` before deleting branches |
| `git branch -d` fails after MERGED gate | Use `git branch -D` (squash-merge); do not ask again |
| `gh` not authenticated | Map launcher token: `export GH_TOKEN="${GH_TOKEN:-$GITHUB_PAT}"`; else `gh auth login` |
| Remote branch already gone | Skip remote delete; still delete local if present |
| No candidate feature branches | Report nothing to clean; leave repo on `main` after sync if already there |
