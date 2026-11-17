#!/usr/bin/env bash
# Usage: tools/shot.sh <name>   → docs/screenshots/<name>.png (captured on the connected device)
export MSYS_NO_PATHCONV=1
ADB=${ADB:-/c/adb/adb.exe}
"$ADB" shell screencap -p /sdcard/wd_shot.png && "$ADB" pull /sdcard/wd_shot.png "docs/screenshots/$1.png" >/dev/null && "$ADB" shell rm /sdcard/wd_shot.png
echo "docs/screenshots/$1.png"
