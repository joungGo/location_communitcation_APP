#!/usr/bin/env bash
# PostToolUse(Edit|Write): format + ktlint the edited Kotlin file with Spotless.
# Exit 2 sends the failure back to Claude so it fixes it; exit 0 lets the edit stand.
set -uo pipefail

root="${CLAUDE_PROJECT_DIR:-$(git rev-parse --show-toplevel)}"
file="$(jq -r '.tool_input.file_path // empty' 2>/dev/null)"

case "$file" in
  *.kt | *.kts) ;;
  *) exit 0 ;;
esac

case "$file" in
  "$root"/server/*) module="server" ;;
  "$root"/android/*) module="android" ;;
  *) exit 0 ;;
esac

if [ "$module" = "android" ] && [ -z "${ANDROID_HOME:-}${ANDROID_SDK_ROOT:-}" ] && [ ! -f "$root/android/local.properties" ]; then
  echo "lint-file: Android SDK not found, skipped ktlint for $file" >&2
  exit 0
fi

if ! out="$(cd "$root/$module" && ./gradlew -q spotlessApply -PspotlessIdeHook="$file" 2>&1)"; then
  {
    echo "ktlint failed for $file. Fix these and save again:"
    summary="$(echo "$out" | grep -E '^> |\(standard:' | head -40)"
    echo "${summary:-$(echo "$out" | tail -40)}"
  } >&2
  exit 2
fi
exit 0
