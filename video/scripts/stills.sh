#!/usr/bin/env bash
# Renders review stills of every scene into out/stills/ (one browser session, all frames).
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p out/stills
FRAMES=${FRAMES:-"30 150 300 450 600 840"}
for f in $FRAMES; do
  npx remotion still WillDesignPromo "out/stills/frame-$f.png" --frame="$f" "$@" --log=error
done
