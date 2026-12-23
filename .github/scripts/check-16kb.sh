#!/usr/bin/env bash
# Google Play refuses an update whose 64-bit native libraries do not run on 16 KB memory pages.
# Usage: ANDROID_HOME=<sdk> .github/scripts/check-16kb.sh <apk>...
set -euo pipefail

: "${ANDROID_HOME:?set it to the Android SDK}"
: "${1:?give at least one APK}"

zipalign=$(printf '%s\n' "$ANDROID_HOME"/build-tools/*/zipalign | sort -V | tail -n 1)
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
failed=0

for apk in "$@"; do
  if ! "$zipalign" -c -P 16 4 "$apk"; then
    echo "$apk: zipalign found an entry that is not aligned"
    failed=1
  fi

  rm -rf "$work/lib"
  # unzip exits with 11 when the APK has no such library.
  unzip -q "$apk" 'lib/arm64-v8a/*' 'lib/x86_64/*' -d "$work" 2>/dev/null || [ $? -eq 11 ]
  while IFS= read -r library; do
    # objdump prints the alignment of each segment as a power of two, for example 2**14.
    if ! objdump -p "$library" | awk '$1 == "LOAD" { n++; sub(/.*\*\*/, ""); if ($0 < 14) bad = 1 } END { exit !n || bad }'; then
      echo "$apk: ${library#"$work"/} is not built for 16 KB pages"
      failed=1
    fi
  done < <(find "$work" -name '*.so')
done

[ "$failed" -eq 0 ] && echo "All 64-bit libraries are aligned to 16 KB."
exit "$failed"
