#!/usr/bin/env bash
# A tester finds the pull request of a build by its version code, and the changelog is made of titles.
# Usage: TITLE=<title> BRANCH=<head branch> .github/scripts/check-pr.sh <base commit>
set -euo pipefail

: "${TITLE:?set it to the title of the pull request}"
: "${BRANCH:?set it to the head branch of the pull request}"
base=${1:?give the commit the pull request merges into}

# A back-merge has no issue id and no change of its own. /release names the second branch.
if [[ $BRANCH == main || $BRANCH =~ ^chore/merge-v[0-9]+\.[0-9]+\.[0-9]+$ ]]; then
  echo "A back-merge is not checked."
  exit 0
fi

failed=0
fail() {
  echo "$1"
  failed=1
}

version_code() {
  git show "$1:app-owner/build.gradle.kts" | sed -nE 's/^ *versionCode = ([0-9]+)$/\1/p'
}

old=$(version_code "$base")
new=$(version_code HEAD)
expected=$((old + 1))
if [[ $new != "$expected" ]]; then
  fail "versionCode is $new and has to be $expected, one more than on develop."
fi

newest=$(git show HEAD:CHANGELOG.md | awk '/^- / && !found++')
if [[ $newest != "- $expected $TITLE" ]]; then
  fail "The newest line of CHANGELOG.md is '$newest' and has to be '- $expected $TITLE'."
fi

format='^(feat|fix|refactor|perf|test|docs|build|ci|chore): [^[:upper:][:space:]](.*[^.[:space:]])? LUM-[0-9]+$'
if [[ ! $TITLE =~ $format ]]; then
  fail "The title does not follow 'type: description LUM-n' as CONTRIBUTING.md, \"Commits\", describes it."
fi
if ((${#TITLE} > 72)); then
  fail "The title has ${#TITLE} characters. 72 is the limit."
fi

id=${TITLE##* }
if [[ ${BRANCH#*/} != "$id"-* ]]; then
  fail "The title ends with '$id', which is not the issue id in the branch name '$BRANCH'."
fi

if git log --format=%B "$base..HEAD" | grep -iE '^co-authored-by:|generated with \[?claude|noreply@anthropic|🤖'; then
  fail "A commit message has the attribution above. CONTRIBUTING.md, \"No AI attribution\", forbids it."
fi

[ "$failed" -eq 0 ] && echo "The pull request follows the rules."
exit "$failed"
