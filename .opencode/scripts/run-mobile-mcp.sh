#!/usr/bin/env bash
# Launch the project-pinned Mobile Next mobile-mcp server for OpenCode.
# Ensures adb, emulator, and avdmanager from ANDROID_HOME are on PATH even
# when OpenCode is started from a shell that does not source the Android env.
set -euo pipefail

SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [[ -n "$SDK" && -d "$SDK" ]]; then
  for dir in "$SDK/platform-tools" "$SDK/emulator" "$SDK/cmdline-tools/latest/bin"; do
    if [[ -d "$dir" && ":$PATH:" != *":$dir:"* ]]; then
      PATH="$dir:$PATH"
    fi
  done
  export ANDROID_HOME="$SDK"
  export ANDROID_SDK_ROOT="${ANDROID_SDK_ROOT:-$SDK}"
  export PATH
fi

exec npx --yes @mobilenext/mobile-mcp@1.0.24 "$@"
