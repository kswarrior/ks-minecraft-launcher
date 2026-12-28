#!/usr/bin/env bash
# Launch the project-pinned Android MCP server (@us-all/android-mcp) for OpenCode.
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

# dotenv v17 prints a decorative banner to stdout, which corrupts MCP stdio.
export DOTENV_CONFIG_QUIET=true
exec npx --yes @us-all/android-mcp@1.14.4 "$@"
