#!/usr/bin/env bash
# Start of every session: bring the local `dev` up to date with GitHub's `dev`.
# Never throws work away: with uncommitted changes or commits that are not on
# GitHub yet, it changes nothing and prints a warning for Claude to pass on.
cd "${CLAUDE_PROJECT_DIR:-.}" || exit 0
git rev-parse --git-dir >/dev/null 2>&1 || exit 0

warn() { echo "SYNC-DEV WARNING (tell the owner): $*"; exit 0; }

ok=
for wait in 0 2 4 8; do
  sleep "$wait"
  heads=$(git ls-remote --heads origin 2>/dev/null) && { ok=1; break; }
done
[ -n "$ok" ] || warn "could not reach GitHub; the local copy may be old."
grep -q 'refs/heads/dev$' <<<"$heads" ||
  warn "GitHub has no 'dev' branch yet. Create it from main and push it."
# Explicit targets: cloud clones may be set up to track only one branch.
git fetch -q origin +refs/heads/dev:refs/remotes/origin/dev 2>/dev/null ||
  warn "could not fetch dev from GitHub; the local copy may be old."
git fetch -q origin +refs/heads/main:refs/remotes/origin/main 2>/dev/null

known=$(git rev-parse -q --verify origin/dev; git rev-parse -q --verify origin/main)
branch=$(git branch --show-current)
if [ -n "$(git status --porcelain --untracked-files=no)" ]; then
  warn "uncommitted changes on '${branch:-detached}'; dev was NOT updated."
fi
for b in dev "$branch"; do
  [ -n "$b" ] && git rev-parse -q --verify "refs/heads/$b" >/dev/null || continue
  # Commits that are already on main are not lost work.
  extra=$(git rev-list --count "$b" --not $known)
  [ "$extra" -eq 0 ] ||
    warn "local '$b' has $extra commit(s) not on GitHub's dev; dev was NOT updated. Merge them into dev."
done

git checkout -q -B dev origin/dev || warn "could not switch to dev."
echo "sync-dev: on dev at $(git log -1 --format='%h %s') (same as GitHub)."

# The owner merged a pull request since the last session: dev can catch up.
if git rev-parse -q --verify origin/main >/dev/null &&
  [ "$(git rev-parse origin/dev)" != "$(git rev-parse origin/main)" ] &&
  git merge-base --is-ancestor origin/dev origin/main; then
  echo "SYNC-DEV: main was merged and is ahead of dev. Run: git merge --ff-only origin/main && git push origin dev"
fi
exit 0
