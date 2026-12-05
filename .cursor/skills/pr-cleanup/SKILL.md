---
name: pr-cleanup
description: Watch feature-branch PRs and checks (read-only), wait until the user has merged them in the GitHub web portal, then switch to main, pull, and delete local/remote feature branches. Use when the user asks to clean up after merged PRs, switch back to main, delete feature branches, or finish a multi-repo ship once PRs are completed.
---

# PR cleanup

Watch associated PRs and Actions (read-only), wait until the **user** has merged them in the GitHub web portal, then sync `main` and delete feature branches locally and on the remote. Do **not** run this as part of `commit-pr` unless the user separately invokes this skill.

This skill never merges, approves, or closes PRs — viewing and polling only.

## Sequence

1. **Auth** — before calling `gh`, ensure `GH_TOKEN` is set (see **GitHub auth** below).
2. **Scope** — for each git repo in the workspace (or those the user named): identify candidate feature branches — the current branch if it is not `main`, plus any local branches matching `feat/*`, `fix/*`, `chore/*`, or `docs/*`. Do **not** filter with `git branch --merged origin/main` (squash merges leave tips that are not ancestors of `main`).
3. **Look up PRs (read-only)** — for each candidate, find the associated PR via `gh pr view` / `gh pr list --head` (OPEN or MERGED). Never change PR state.
4. **Status table + watch loop** — build and refresh the status table (below) until every associated PR is **MERGED** (user completed it in the portal) and no related Actions are still running. Skip check-wait when Checks is `—`.
5. **Working tree** — if the working tree is dirty, STOP that repo (do not discard uncommitted work). Repo-level STOP also applies if `main` sync fails.
6. **Sync main** — `git fetch origin main` → `git checkout main` → `git pull --ff-only origin main`.
7. **Delete branches** — for each branch that is MERGED (or tip is already an ancestor of `origin/main`):
   - local: try `git branch -d <branch>` first. If Git rejects with “not fully merged” **and** the MERGED-PR gate already passed (typical after squash-merge), use `git branch -D <branch>`. Do not use `-D` without a passed gate.
   - remote: `git push origin --delete <branch>` when `origin/<branch>` exists
8. **Output** — final status table plus per repo: now on `main` at SHA; branches deleted (local/remote); branches skipped with reason; any STOPPED repos with reason.

## Status table

Required while waiting and at the end:

| Repo | SHA | PR | Checks | Status |
| --- | --- | --- | --- | --- |
| epub-crawler | `964aeb5` | #11 | `pending` / `pass` / `fail` / `—` | `OPEN` / `MERGED` / `CLOSED` / `NO_PR` |

- **SHA** — PR head SHA (`gh pr view --json headRefOid`) or short local tip.
- **PR** — number + URL when present; otherwise `—`.
- **Checks** — from `gh pr checks` for that PR:
  - `pending` — any check/run queued, in progress, or pending
  - `pass` — checks exist and all settled successfully
  - `fail` — any check/run failed or cancelled
  - `—` (emdash) — **no Actions or check runs** (`gh pr checks` empty / no workflows). Non-blocking: do **not** fail the skill, do **not** wait on checks, do **not** derive Status from checks.
- **Status** (PR lifecycle only; user merges in the web portal):
  - `OPEN` — PR open
  - `MERGED` — PR merged
  - `CLOSED` — closed unmerged
  - `NO_PR` — no associated PR (only clean if ancestor of `origin/main`)

## Watch / poll

```bash
gh pr view <n> --json state,mergedAt,url,headRefOid,headRefName
gh pr checks <n>   # empty / no checks → Checks column is — ; not a failure
```

- Poll every ~30s (cap ~60 attempts / ~30m unless the user asks to keep waiting).
- Each poll: reprint the full table with updated Checks + Status.
- **Do not** proceed to delete while any row Status is `OPEN`, or Checks is `pending`, or Checks is `fail` on a still-open PR.
- **No-Actions repos** (`Checks` = `—`): ignore checks for wait/fail logic; only wait on Status → `MERGED`.
- Proceed when every associated row is `MERGED` (or `NO_PR` + already ancestor of `origin/main`) and no row has Checks=`pending`.
- On timeout with unfinished rows: STOP, leave the last table, do not delete those branches.
- If Checks=`fail`, show it clearly and keep waiting until the user merges or closes the PR in the portal (do not treat failure as success). Missing Actions is never a failure.
- If Status=`CLOSED` (unmerged): STOP cleanup for that branch — do not wait forever; do not delete.

`OPEN` means **wait for the user** — not skip, and not merge from this skill.

## Gate checks (before delete)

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

- Merge, approve, close, or otherwise change PR state (`gh pr merge`, review requests, etc.) — the user merges only in the GitHub web portal
- Delete `main`
- Run cleanup as part of `commit-pr` unless the user separately invokes this skill
- Force-delete remote branches that still have an OPEN PR
- `git clean` / discard uncommitted files
- Use `git branch -D` unless the gate already passed (MERGED PR or ancestor-of-`origin/main`)
- Proceed on a dirty working tree for that repo
- Treat missing Actions / empty `gh pr checks` as a failure

**ALWAYS**

- Watch/poll read-only; refresh the Repo | SHA | PR | Checks | Status table
- Wait for the user to merge in the portal before deleting
- Prefer `git branch -d` first; fall back to `-D` only when `-d` fails after a passed MERGED-PR gate (squash-merge)
- Confirm MERGED PR or ancestor-of-`origin/main` before deleting
- Show `—` in Checks when a repo has no Actions; continue without failing
- Sync `main` with `--ff-only` before reporting done
- Report skipped branches and stopped repos with a clear reason

## Errors

| Symptom | Action |
| --- | --- |
| Candidate PR is `OPEN` | Wait — refresh table; do not merge; do not delete yet |
| Checks=`pending` | Wait — do not delete yet |
| Checks=`fail` on OPEN PR | Show `fail`; keep waiting for user merge/close in the portal |
| Checks empty / no Actions | Checks=`—`; do not fail; wait on PR Status only |
| Status=`CLOSED` (unmerged) | STOP that branch — do not delete |
| Branch not ancestor of `origin/main` and no MERGED PR | Skip that branch — do not delete |
| Dirty working tree | STOP that repo — do not discard work |
| `git pull --ff-only` fails | STOP — resolve divergence on `main` before deleting branches |
| `git branch -d` fails after MERGED gate | Use `git branch -D` (squash-merge); do not ask again |
| Watch timeout | STOP — leave last table; do not delete unfinished branches |
| `gh` not authenticated | Map launcher token: `export GH_TOKEN="${GH_TOKEN:-$GITHUB_PAT}"`; else `gh auth login` |
| Remote branch already gone | Skip remote delete; still delete local if present |
| No candidate feature branches | Report nothing to clean; leave repo on `main` after sync if already there |
