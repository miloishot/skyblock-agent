#!/usr/bin/env bash
set -u
OUT=/mnt/c/Users/USER/OneDrive/Documents/deepseek-harness/default-workspace/docs/verification/videos
YT=/home/kw/.local/bin/yt-dlp
for id in 82eA5N99Yro 9Mm8mTmMXhI bhkTvVuCTJo DT0CftYSKUE _kyyeeEf1ME; do
  out="$OUT/$id.mp4"
  if [ -s "$out" ]; then echo "SKIP $id already downloaded"; continue; fi
  echo "=== downloading $id ==="
  "$YT" -S res:720 --no-progress -o "$OUT/$id.%(ext)s" "https://www.youtube.com/watch?v=$id" || echo "FAILED $id"
done
ls -lh "$OUT"