---
name: pr-cleanup
description: Watch OPEN feature-branch PRs and checks (read-only) until all checks pass and the user merges them in the GitHub web portal, then switch to main, pull, and delete local/remote feature branches. Print the status table early and refresh it as each repo updates. Use when the user asks to watch ship PRs, clean up after merge, switch back to main, or delete feature branches.
---

# PR cleanup

Watch associated PRs and Actions (read-only) until **all checks pass** (or there are no Actions) and the **user** has merged them in the GitHub web portal, then sync `main` and delete feature branches locally and on the remote. Print the status table **early** and keep it live as each repo updates. Do **not** run this as part of `commit-pr` unless the user separately invokes this skill.

This skill never merges, approves, or closes PRs — viewing and polling only.

## Sequence

1. **Auth** — before calling `gh`, ensure `GH_TOKEN` is set (see **GitHub auth** below).
2. **Scope** — for each git repo in the workspace (or those the user named): default candidate = the **current branch** if it is not `main`. Do **not** auto-include every local `feat/*` `fix/*` `chore/*` `docs/*` branch. Include additional matching locals only when the user names them or asks to clean all merged locals. Do **not** filter with `git branch --merged origin/main` (squash merges leave tips that are not ancestors of `main`).
3. **Look up PRs (read-only)** — for each candidate, find the associated PR via `gh pr view` / `gh pr list --head` (OPEN, MERGED, or CLOSED). Never change PR state.
4. **Working tree** — if the working tree is dirty, STOP that repo (do not discard uncommitted work). Do this **before** the watch loop. Repo-level STOP also applies later if `main` sync fails.
5. **Print status table early** — as soon as candidates and associated PRs are identified, print the full Repo | SHA | PR | Checks | Status table **before** any wait/sleep. Prefer filling Checks/Status for each row as soon as that repo’s `gh` calls return; use temporary placeholders only for cells not fetched yet.
6. **Status table + watch loop** — classify each row into wait / ready / skip (see **Wait, ready, skip**). Poll until the **wait set is empty**. While refreshing, update **one repo at a time** (or as each repo’s poll returns), then **reprint the full table** so the user sees progressive updates. For associated PRs: (1) checks gate until Checks=`pass` or `—`; (2) merge gate until Status=`MERGED`; (3) if Status is already `MERGED` but Checks is still `fail`/`pending`, **keep waiting** until Checks=`pass` or `—` (or timeout). Do not end the wait on merge alone. Skip check-wait when Checks is `—`.
7. **Sync main** — `git fetch origin main` → `git checkout main` → `git pull --ff-only origin main`.
8. **Delete branches** — only for **ready** branches as classified: Status `MERGED` **and** Checks=`pass`|`—`, **or** `NO_PR` **and** tip is ancestor of `origin/main`. Never delete because of ancestor alone when an associated PR exists with Checks=`fail`/`pending`. Never delete skip-set or wait-set branches.
   - local: try `git branch -d <branch>` first. If Git rejects with “not fully merged” **and** the MERGED-PR gate already passed (typical after squash-merge), use `git branch -D <branch>`. Do not use `-D` without a passed gate.
   - remote: `git push origin --delete <branch>` when `origin/<branch>` exists
9. **Output** — final status table plus per repo: now on `main` at SHA; branches deleted (local/remote); branches skipped with reason; any STOPPED repos with reason.

## Status table

Required **early** (before waiting), while waiting, and at the end:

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
  - `NO_PR` — no associated PR

## Wait, ready, skip

Classify each table row every poll:

| Set | When | Action |
| --- | --- | --- |
| **Wait** | Status `OPEN`; or Checks `pending` / `fail` while Status is not `CLOSED` (including MERGED-with-fail/pending); or Checks not yet `pass`/`—` on a PR that has Actions | Keep polling; do not delete yet |
| **Ready** | Status `MERGED` **and** Checks is `pass` or `—`; **or** `NO_PR` **and** tip is ancestor of `origin/main` | Eligible to delete after wait set is empty |
| **Skip** | Status `CLOSED` (unmerged), or `NO_PR` **without** ancestor of `origin/main` | Do **not** wait on it; do **not** delete; leave in table with reason |

Proceed to sync/delete when the **wait set is empty** (every row is ready or skipped). Clean **only** ready branches. Skipped rows must not block cleanup of ready ones.

`OPEN` means **wait for the user** — not skip, and not merge from this skill. Checks must be `pass` or `—` before a MERGED row is ready; do **not** treat merge-of-fail as success.

## Watch / poll

```bash
gh pr view <n> --json state,mergedAt,url,headRefOid,headRefName
gh pr checks <n>   # empty / no checks → Checks column is — ; not a failure
```

- **Print the table early** (Sequence step 5) before the first sleep.
- Poll every ~30s (cap ~60 attempts / ~30m unless the user asks to keep waiting).
- Each poll: refresh **one repo at a time** (or as each returns), then reprint the **full** table with updated SHA/Checks/Status; reclassify wait / ready / skip.
- **Checks gate** — for rows with Actions, wait until Checks=`pass`. On Checks=`fail`, keep that row in the wait set until checks recover to `pass` (user pushes a fix / re-runs) or Status becomes `CLOSED` (then skip). Do **not** proceed because the user merged a failing PR.
- **Merge gate** — after Checks=`pass` or `—`, keep polling until Status=`MERGED` (user merges in the portal). Merge does **not** end the wait if Checks is still `fail`/`pending`.
- **No-Actions repos** (`Checks` = `—`): ignore checks for wait/fail logic; only Status drives wait vs ready (`OPEN` → wait, `MERGED` → ready).
- **Ready requires** Status=`MERGED` **and** Checks=`pass`|`—` (or `NO_PR` + ancestor). MERGED with Checks=`fail` or `pending` stays in the wait set until checks pass — never treat merge-of-fail as done.
- On timeout with a non-empty wait set: STOP, leave the last table, delete nothing from the wait set (ready branches may still be cleaned only if the user asks to proceed with partial cleanup; default is do not delete while any wait row remains).
- Missing Actions is never a failure.

## Gate checks (before delete)

```bash
gh pr list --head <branch> --state merged --json number,url,state,mergedAt
git fetch origin main
git merge-base --is-ancestor <branch> origin/main
```

Delete only when the row is **ready**:
- Associated MERGED PR → require Checks=`pass` or `—`. Ancestor-of-`origin/main` alone is **not** enough (squash-merge would otherwise bypass a failing Checks column).
- `NO_PR` only → `merge-base --is-ancestor` against `origin/main` is enough.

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
- Use `git branch -D` unless the ready gate already passed (MERGED + Checks=`pass`|`—`, or NO_PR + ancestor-of-`origin/main`)
- Proceed on a dirty working tree for that repo
- Treat missing Actions / empty `gh pr checks` as a failure
- Treat Checks=`fail` as ready — wait until Checks=`pass` or Status=`CLOSED`
- Mark MERGED+fail or MERGED+pending as ready (including via ancestor-of-`main` after squash)
- Use ancestor-of-`origin/main` alone to delete a branch that has an associated PR with Checks=`fail`/`pending`
- Let `CLOSED` or non-ancestor `NO_PR` rows block cleanup of ready (MERGED + pass/`—`) branches
- Auto-scope every local feat/fix/chore/docs branch unless the user asks
- Delay the first status table until after the wait loop starts
- End the wait loop on Status=`MERGED` while Checks is still `fail`/`pending`

**ALWAYS**

- Default scope to the current non-`main` branch only
- Check dirty working tree **before** starting the watch loop
- Print the Repo | SHA | PR | Checks | Status table **early**, then refresh/reprint when any project row changes (prefer per-repo updates)
- Watch/poll read-only; keep waiting until Checks=`pass` or `—` **and** (for associated PRs) Status=`MERGED` — merge alone is not enough when checks failed or are still pending
- Wait only on the wait set; skip CLOSED / non-ancestor NO_PR; delete only ready branches
- Prefer `git branch -d` first; fall back to `-D` only when `-d` fails after a passed MERGED-PR ready gate (squash-merge)
- Confirm ready classification before deleting: MERGED + Checks=`pass`|`—`, or NO_PR + ancestor-of-`origin/main`
- Show `—` in Checks when a repo has no Actions; continue without failing
- Sync `main` with `--ff-only` before reporting done
- Report skipped branches and stopped repos with a clear reason

## Errors

| Symptom | Action |
| --- | --- |
| Candidate PR is `OPEN` | Wait set — refresh table; do not merge; do not delete yet |
| Checks=`pending` | Wait set — do not delete yet (even if already MERGED) |
| Checks=`fail` | Wait set — show `fail`; wait until Checks=`pass` or Status=`CLOSED`; do not treat merge-of-fail as ready |
| Checks empty / no Actions | Checks=`—`; do not fail; classify by PR Status only |
| Status=`MERGED` and Checks=`pass` or `—` | Ready set — eligible to delete when wait set empty |
| Status=`MERGED` and Checks=`fail` or `pending` | Wait set — do not delete until checks pass (or timeout STOP) |
| Status=`CLOSED` (unmerged) | Skip set — do not wait; do not delete; do not block other rows |
| `NO_PR` and not ancestor of `origin/main` | Skip set — do not wait; do not delete; do not block other rows |
| `NO_PR` and ancestor of `origin/main` | Ready set — eligible to delete when wait set empty |
| Dirty working tree | STOP that repo before watch — do not discard work |
| `git pull --ff-only` fails | STOP — resolve divergence on `main` before deleting branches |
| `git branch -d` fails after MERGED gate | Use `git branch -D` (squash-merge); do not ask again |
| Watch timeout with non-empty wait set | STOP — leave last table; do not delete wait-set branches |
| `gh` not authenticated | Map launcher token: `export GH_TOKEN="${GH_TOKEN:-$GITHUB_PAT}"`; else `gh auth login` |
| Remote branch already gone | Skip remote delete; still delete local if present |
| No candidate feature branches | Report nothing to clean; leave repo on `main` after sync if already there |
