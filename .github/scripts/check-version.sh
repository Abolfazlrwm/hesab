#!/usr/bin/env bash
# A pushed tag is never moved, so version mistakes have to show up in the pull request.
set -euo pipefail

build=app/build.gradle.kts
version_code='s/^ *versionCode = \([0-9]*\)$/\1/p'
name="$(sed -n 's/^ *versionName = "\(.*\)"$/\1/p' "$build")"
code="$(sed -n "$version_code" "$build")"
previous="$(git describe --tags --abbrev=0 --match 'v*' --exclude "v$name")"
expected=$(($(git show "$previous:$build" | sed -n "$version_code") + 1))

fail() {
  echo "::error file=$1::$2"
  exit 1
}

if [ "${GITHUB_REF_TYPE:-}" = tag ] && [ "$GITHUB_REF_NAME" != "v$name" ]; then
  fail "$build" "The tag is $GITHUB_REF_NAME, but versionName is $name"
fi
if [ "$code" != "$expected" ]; then
  fail "$build" "versionCode is $code. The release after $previous needs $expected"
fi
if ! grep -qF "## [$name] - " CHANGELOG.md; then
  fail CHANGELOG.md "There is no section for $name"
fi
for locale in fa en-US; do
  notes="fastlane/metadata/android/$locale/changelogs/$code.txt"
  if [ ! -s "$notes" ]; then
    fail "$notes" "There are no store notes for version code $code"
  fi
done
echo "$name ($code) follows $previous"
