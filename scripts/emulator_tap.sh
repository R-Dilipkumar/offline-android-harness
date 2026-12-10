#!/usr/bin/env bash
set -eu
export MSYS_NO_PATHCONV=1

adb="${ADB:-$(command -v adb || echo "${LOCALAPPDATA:-}/Android/Sdk/platform-tools/adb.exe")}"
device="${DEVICE:-emulator-5554}"
wanted="$1"

find_center='
import re, sys, html
xml = sys.stdin.read()
for node in re.findall(r"<node [^>]*>", xml):
    attrs = dict(re.findall(r"([\w-]+)=\"([^\"]*)\"", node))
    label = html.unescape(attrs.get("text") or attrs.get("content-desc") or "")
    if label == sys.argv[1]:
        x1, y1, x2, y2 = map(int, re.findall(r"\d+", attrs["bounds"]))
        print((x1 + x2) // 2, (y1 + y2) // 2)
        break
'

"$adb" -s "$device" shell uiautomator dump /sdcard/screen.xml > /dev/null
bounds="$("$adb" -s "$device" exec-out cat /sdcard/screen.xml | python -I -c "$find_center" "$wanted")"
if [ -z "$bounds" ]; then
  echo "Not on screen: $wanted" >&2
  exit 1
fi
"$adb" -s "$device" shell input tap $bounds
echo "tapped \"$wanted\" at $bounds"
