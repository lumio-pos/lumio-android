#!/usr/bin/env bash
# A tester finds the pull request of a build by its version code, and the changelog is made of titles.
# Usage: TITLE=<title> BRANCH=<head branch> TARGET=<base branch> .github/scripts/check-pr.sh <base commit>
set -euo pipefail

: "${TITLE:?set it to the title of the pull request}"
: "${BRANCH:?set it to the head branch of the pull request}"
: "${TARGET:?set it to the branch the pull request goes into}"
base=${1:?give the commit the pull request merges into}

failed=0
fail() {
  echo "$1"
  failed=1
}

finish() {
  [ "$failed" -eq 0 ] && echo "The pull request follows the rules."
  exit "$failed"
}

# An epic branch gives its own line a new number with every merge of develop, so only the lines on develop count.
if [[ $TARGET == develop ]] && git show "$base:CHANGELOG.md" | grep '^- ' | grep -vxFf <(git show HEAD:CHANGELOG.md); then
  fail "CHANGELOG.md lost the lines above, which are on develop."
fi

# A back-merge has no issue id and no build of its own, and its commits are on main for good.
# /release names the second branch.
if [[ $BRANCH == main || $BRANCH =~ ^chore/merge-v[0-9]+\.[0-9]+\.[0-9]+$ ]]; then
  finish
fi

# A merge of develop into an epic branch brings commits that are in develop for good, so they do not count.
messages=$(git log --format=%B HEAD --not "$base" origin/develop)
if grep -iE '^co-authored-by:|generated with \[?claude|noreply@anthropic|🤖' <<<"$messages"; then
  fail "A commit message has the attribution above. CONTRIBUTING.md, \"No AI attribution\", forbids it."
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

# A build comes from develop, so only a pull request into develop takes a number and a line.
if [[ $TARGET == epic/* ]]; then
  finish
fi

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

finish
