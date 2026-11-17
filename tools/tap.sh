#!/usr/bin/env bash
# Usage: tools/tap.sh "<text or content-desc>"  → taps the first matching on-screen element (via uiautomator dump).
export MSYS_NO_PATHCONV=1
ADB=${ADB:-/c/adb/adb.exe}
"$ADB" shell uiautomator dump /sdcard/wd_ui.xml >/dev/null 2>&1
xml=$("$ADB" shell cat /sdcard/wd_ui.xml)
b=$(printf '%s' "$xml" | node -e '
let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{
  const q=process.argv[1];
  const re=/<node [^>]*?(?:text|content-desc)="([^"]*)"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"/g;
  for(const m of s.matchAll(/<node [^>]*>/g)){
    const n=m[0];const t=(n.match(/ text="([^"]*)"/)||[])[1]||"";const d=(n.match(/content-desc="([^"]*)"/)||[])[1]||"";
    if(t.includes(q)||d.includes(q)){const b=n.match(/bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"/);
      console.log(((+b[1]+ +b[3])>>1)+" "+((+b[2]+ +b[4])>>1));return;}
  }
  process.exit(1);
});' "$1") || { echo "not found: $1"; exit 1; }
"$ADB" shell input tap $b
echo "tapped '$1' at $b"
