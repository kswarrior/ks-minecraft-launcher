#!/usr/bin/env bash
# Install KS MPL, launch it, and capture the in-process host log lines.
# Usage: emulator-check.sh [path-to-debug-apk]
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../../../.." && pwd)"
cd "$REPO_ROOT"

export ANDROID_HOME="${ANDROID_HOME:-/usr/local/lib/android/sdk}"
export PATH="$PATH:$ANDROID_HOME/platform-tools"

APK="${1:-app/build/outputs/apk/debug/app-debug.apk}"

echo "== devices =="
adb devices

echo "== install $APK =="
adb install -r "$APK"

echo "== launch KS MPL =="
adb logcat -c
adb shell am force-stop com.ks.andriod.mcpe.launcher
adb shell am start -W -n com.ks.andriod.mcpe.launcher/.MainActivity

echo
echo "== home UI texts =="
adb shell uiautomator dump /sdcard/ks_home.xml >/dev/null 2>&1 || true
adb shell cat /sdcard/ks_home.xml 2>/dev/null | grep -o 'text="[^"]*"' | sort -u || true

echo
echo "== in-process host log (tap LAUNCH MINECRAFT, then re-run: adb logcat -s KSMplRuntime:V MinecraftRichStub:V AndroidRuntime:E) =="
adb logcat -d -s KSMplRuntime:V MinecraftRichStub:V AndroidRuntime:E 2>/dev/null | tail -30 || true

echo
echo "== UnsatisfiedLinkError count (expect 0) =="
adb logcat -d 2>/dev/null | grep -c 'UnsatisfiedLinkError' || true