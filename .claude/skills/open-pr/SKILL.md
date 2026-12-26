---
name: open-pr
description: 'Opens a pull request into develop or an epic branch in the uniform format, after the gates pass. Use when the work on a branch is done and someone says "open a PR", "buat PR", "bikin pull request" or asks to send the branch for review.'
argument-hint: '[optional: what the change does, for the title]'
---

# Open a pull request

The format and the gates are in `CONTRIBUTING.md`, "Pull requests" and "Before a pull request". These are the steps. `<base>` is the branch the pull request goes into, found as `.claude/rules/git-workflow.md` says.

1. **Check the branch.** `git branch --show-current` is a work branch as `CONTRIBUTING.md`, "Branches" names it, with an issue id `LUM-n`. On `develop`, `main` or a release branch, stop and say so. On an epic branch, read "Epic branches" below first. With no id in the name, stop and ask for it. Never invent an id. `git status --short` is empty, or ask what to commit.
2. **Update.** `git fetch origin`, then `git push --dry-run --force-with-lease --force-if-includes origin HEAD`. When it is rejected, the push would drop commits from GitHub: stop and name them with `git log --format='%h %an: %s' HEAD..origin/$(git branch --show-current)`. Otherwise `git rebase origin/<base>`. Resolve conflicts, or stop and report them.
3. **Run the gates**, steps 1 to 5 of "Before a pull request". Its step 4 is the instruction to commit the fixes the gates make. Do not open the pull request while one fails.
4. **Check the commits.** Every subject in `git log --format=%s origin/<base>..HEAD` follows `CONTRIBUTING.md`, "Commits", and ends with `LUM-n`, the id in the branch name. The attribution check in `.claude/rules/git-workflow.md` prints nothing. Fix with a rebase of this branch only.
5. **Title.** The commit format, ending with the id in the branch name. One commit: its subject. Several: one subject for the whole change.
6. **Body.** Copy `.github/pull_request_template.md` to a file outside the repository and fill every section. Delete Notes when empty. Tick a checklist item only when it is true.
7. **Push and open.** `git push --force-with-lease --force-if-includes -u origin HEAD`. When it is rejected, go back to step 2. Then `gh pr create --base <base> --title '<title>' --body-file <file>`.
8. **Record library changes.** For each library change in the pull request that has no row yet in the YouTrack article LUM-A-52, add one with the pull request URL. Keep the rows that are there. When you cannot write to the article, say so in the report.
9. **Report** the pull request URL. Do not merge it. The owner merges.

## Epic branches

Two pull requests of `CONTRIBUTING.md`, "Epic branches", differ from the steps above.

The epic branch into `develop`, with `develop` as `<base>`:

- Step 2: `git pull --ff-only`, no rebase. When `git log --oneline HEAD..origin/develop` prints a commit, bring the epic branch up to date first, as below.
- Step 3: a fix goes in through a work branch and a pull request into the epic branch.
- Step 4: a subject ends with the id of the epic or of a sub-issue, then the `(#N)` GitHub adds. Report what is wrong, attribution included, and do not rewrite it.
- Step 7: do not push.

`develop` into the epic branch, with the epic branch as `<base>` and the id of the epic as `LUM-n`:

- Before step 1: `git fetch origin`, `git switch -c chore/LUM-n-merge-develop-<hash> origin/<base>`, then `git merge --no-ff origin/develop -m 'chore: merge develop into the epic branch LUM-n'`. `<hash>` is the short hash of `origin/develop`, because an epic can need this more than once.
- Step 2: no rebase. It would undo the merge.
- Step 3: gate 1 only.
- Step 4: add `--first-parent` to both logs to leave out the commits of `develop`.
