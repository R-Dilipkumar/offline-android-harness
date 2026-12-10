#!/usr/bin/env bash
set -eu
export MSYS_NO_PATHCONV=1

adb="${ADB:-$(command -v adb || echo "${LOCALAPPDATA:-}/Android/Sdk/platform-tools/adb.exe")}"
device="${DEVICE:-emulator-5554}"
package="io.github.rdilipkumar.companion"
request="$1"
wait_seconds="${2:-600}"

quoted="'${request//\'/\'\\\'\'}'"
"$adb" -s "$device" logcat -c
if [ "${BEHIND:-0}" = "1" ]; then
  ready_by=$((SECONDS + 60))
  until "$adb" -s "$device" shell pidof "$package" > /dev/null; do
    if [ "$SECONDS" -ge "$ready_by" ]; then
      echo "The app isn't running, so the request can't be sent behind other apps. Is screen control on?" >&2
      exit 1
    fi
    "$adb" -s "$device" shell sleep 2
  done
  "$adb" -s "$device" shell sleep 3
  "$adb" -s "$device" shell am broadcast -a "$package.TEST" -p "$package" --es prompt "$quoted" > /dev/null
else
  "$adb" -s "$device" shell am start -n "$package/.MainActivity" --es debug_prompt "$quoted" > /dev/null
fi
deadline=$((SECONDS + wait_seconds))
until "$adb" -s "$device" logcat -d -s Companion:* AndroidRuntime:E | grep -q -E "Reply done|FATAL"; do
  if [ "$SECONDS" -ge "$deadline" ]; then
    echo "No answer within $wait_seconds s for: $request" >&2
    exit 1
  fi
  "$adb" -s "$device" shell sleep 3
done
echo "== $request"
"$adb" -s "$device" logcat -d -v time -s Companion:* ActivityTaskManager:E | grep -E "Tool |Reply done|Error|blocked" | cut -c19-240
echo "-- on screen: $("$adb" -s "$device" shell dumpsys activity activities | grep -m 1 topResumedActivity | grep -o '[a-z0-9.]*/[A-Za-z0-9.]*')"
