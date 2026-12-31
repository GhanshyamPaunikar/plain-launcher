#!/bin/bash
# Turns each section of images.html into a PNG. Needs ffmpeg and a Chromium: CHROME=/path/to/chrome ./docs/make.sh
set -euo pipefail
cd "$(dirname "$0")"
shot() { # name width height scale. This Chromium saves the picture but may not quit, so stop it once the file is there.
  rm -f "$1.png"; local dir; dir=$(mktemp -d)
  "$CHROME" --headless --hide-scrollbars --default-background-color=00000000 --force-device-scale-factor="$4" --user-data-dir="$dir" \
    --window-size="$2,$(($3 + 160))" --screenshot="$PWD/$1.png" "file://$PWD/images.html#$1" >/dev/null 2>&1 & local pid=$!
  for _ in $(seq 100); do [ -s "$1.png" ] && break; sleep 0.2; done
  sleep 0.6; kill $pid 2>/dev/null || true; wait $pid 2>/dev/null || true
  [ -s "$1.png" ] || { echo "no picture: $1"; return; }
  # The window's own frame eats some height, so it is opened taller and trimmed here.
  ffmpeg -v error -y -i "$1.png" -vf "crop=iw:$3*$4:0:0" "$dir/out.png" && mv "$dir/out.png" "$1.png"
}
shot banner 1600 800 1.5 & shot colour 1600 820 1.5 & shot slider 1600 540 1.5 & shot way-out 1600 440 1.5 & wait
for s in home apps limit strict; do shot $s 435 892 2 & done; wait
