#!/usr/bin/env bash
# Build KS MPL and refresh the committed release/ artifacts + hashes.
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../../../.." && pwd)"
cd "$REPO_ROOT"

export ANDROID_HOME="${ANDROID_HOME:-/usr/local/lib/android/sdk}"
AAPT2="$ANDROID_HOME/build-tools/36.0.0/aapt2"

# Read versionName from app/build.gradle.kts (fallback 1.0.0).
VERSION="$(grep -oE 'versionName *= *"[^"]+"' app/build.gradle.kts | head -1 | sed -E 's/.*"([^"]+)".*/\1/')"
VERSION="${VERSION:-1.0.0}"
echo "== version: $VERSION =="

echo "== build debug + release =="
./gradlew --no-daemon :app:assembleDebug :app:assembleRelease

echo "== copy to release/ =="
mkdir -p release
cp app/build/outputs/apk/debug/app-debug.apk "release/KS-MPL-v${VERSION}.apk"
cp app/build/outputs/apk/release/app-release-unsigned.apk "release/KS-MPL-v${VERSION}-release-unsigned.apk"

echo "== hashes =="
sha256sum "release/KS-MPL-v${VERSION}.apk" "release/KS-MPL-v${VERSION}-release-unsigned.apk"

echo "== badging sanity =="
if [ -x "$AAPT2" ]; then
  "$AAPT2" dump badging "release/KS-MPL-v${VERSION}.apk" 2>/dev/null \
    | grep -E "package:|application-label:|application-isGame|minSdkVersion|targetSdkVersion" || true
  perms="$("$AAPT2" dump badging "release/KS-MPL-v${VERSION}.apk" 2>/dev/null | grep -c 'uses-permission' || true)"
  echo "uses-permission count: ${perms:-0} (must be 0)"
fi

echo
echo "Done. Update docs/verification.md §3 with the new SHA-256 values, then commit release/ + docs."