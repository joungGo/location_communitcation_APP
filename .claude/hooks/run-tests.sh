#!/usr/bin/env bash
# Stop: before Claude finishes, run lint + tests for each module with uncommitted changes.
# Exit 2 sends the failure back to Claude so it keeps fixing. After 3 blocks in a row
# in one session it lets Claude stop, so a failure it cannot fix does not loop forever.
set -uo pipefail

root="${CLAUDE_PROJECT_DIR:-$(git rev-parse --show-toplevel)}"
input="$(cat)"
session="$(echo "$input" | jq -r '.session_id // "unknown"' 2>/dev/null)"
active="$(echo "$input" | jq -r '.stop_hook_active // false' 2>/dev/null)"
counter="${TMPDIR:-/tmp}/locomm-stop-hook-$session"

[ "$active" = "true" ] || rm -f "$counter"
count="$(cat "$counter" 2>/dev/null || echo 0)"
if [ "$count" -ge 3 ]; then
  rm -f "$counter"
  echo "run-tests: still failing after 3 attempts; report the failure to the user." >&2
  exit 0
fi

changed="$(cd "$root" && git status --porcelain --untracked-files=all | awk '{print $NF}')"
fail=""

run() { # module, gradle tasks...
  local module="$1"; shift
  local out
  if ! out="$(cd "$root/$module" && ./gradlew -q "$@" 2>&1)"; then
    fail+=$'\n'"[$module] ./gradlew $*"$'\n'"$(echo "$out" | tail -60)"
  fi
}

if echo "$changed" | grep -q '^server/'; then
  run server check
fi

if echo "$changed" | grep -q '^android/'; then
  if [ -n "${ANDROID_HOME:-}${ANDROID_SDK_ROOT:-}" ] || [ -f "$root/android/local.properties" ]; then
    run android spotlessCheck testDebugUnitTest
  else
    echo "run-tests: Android SDK not found, skipped android tests (CI still runs them)." >&2
  fi
fi

if [ -n "$fail" ]; then
  echo $((count + 1)) > "$counter"
  echo "Tests or lint failed. Fix them before finishing:$fail" >&2
  exit 2
fi
rm -f "$counter"
exit 0
