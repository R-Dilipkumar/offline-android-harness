#!/usr/bin/env bash
set -eu
export MSYS_NO_PATHCONV=1

adb="${ADB:-C:/Users/rdili/AppData/Local/Android/Sdk/platform-tools/adb.exe}"
device="${DEVICE:-emulator-5554}"
package="io.github.rdilipkumar.companion"
request="$1"
wait_seconds="${2:-600}"

quoted="'${request//\'/\'\\\'\'}'"
"$adb" -s "$device" logcat -c
"$adb" -s "$device" shell am start -n "$package/.MainActivity" --es debug_prompt "$quoted" > /dev/null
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
