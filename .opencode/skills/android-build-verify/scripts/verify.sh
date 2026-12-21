#!/usr/bin/env bash
# Build, test, and lint KS MPL, then print a concise pass/fail summary.
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../../../.." && pwd)"
cd "$REPO_ROOT"

export ANDROID_HOME="${ANDROID_HOME:-/usr/local/lib/android/sdk}"
AAPT2="$ANDROID_HOME/build-tools/36.0.0/aapt2"

echo "== gradle: test + assemble + lint =="
./gradlew --no-daemon :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease :app:lintDebug

echo
echo "== unit test summary =="
for f in app/build/test-results/testDebugUnitTest/*.xml; do
  [ -e "$f" ] || continue
  printf '%s: ' "$(basename "$f")"
  grep -o 'tests="[0-9]*" skipped="[0-9]*" failures="[0-9]*" errors="[0-9]*"' "$f" | head -1
done

echo
echo "== lint summary =="
grep -E '^[0-9]+ errors?, [0-9]+ warnings?' app/build/reports/lint-results-debug.txt || true

echo
echo "== APK badging (debug) =="
if [ -x "$AAPT2" ]; then
  "$AAPT2" dump badging app/build/outputs/apk/debug/app-debug.apk 2>/dev/null \
    | grep -E "package:|application-label:|launchable-activity:|application-isGame|minSdkVersion|targetSdkVersion" || true
  perms="$("$AAPT2" dump badging app/build/outputs/apk/debug/app-debug.apk 2>/dev/null | grep -c 'uses-permission' || true)"
  echo "uses-permission count: ${perms:-0} (must be 0)"
else
  echo "aapt2 not found at $AAPT2; skipping badging"
fi

echo
echo "== artifact hashes =="
sha256sum app/build/outputs/apk/debug/app-debug.apk app/build/outputs/apk/release/app-release-unsigned.apk 2>/dev/null || true