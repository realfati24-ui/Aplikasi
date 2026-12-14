#!/usr/bin/env bash
# Mengubah satu video menjadi HLS multi-kualitas (360p/480p/720p/1080p) dengan ffmpeg.
# Pemakaian:  ./scripts/make-hls.sh episode1.mp4 hasil/ep1
# Unggah folder hasil ke hosting video Anda, lalu pakai  .../ep1/master.m3u8  di Admin Dashboard.
# Hanya untuk video yang Anda miliki atau berhak distribusikan.
set -euo pipefail
in="${1:?input video}"; out="${2:?folder output}"
mkdir -p "$out"
ffmpeg -y -i "$in" \
  -filter_complex "[0:v]split=4[a][b][c][d];[a]scale=-2:360[v0];[b]scale=-2:480[v1];[c]scale=-2:720[v2];[d]scale=-2:1080[v3]" \
  -map "[v0]" -map 0:a:0 -map "[v1]" -map 0:a:0 -map "[v2]" -map 0:a:0 -map "[v3]" -map 0:a:0 \
  -c:v libx264 -preset veryfast -g 48 -sc_threshold 0 -c:a aac -b:a 128k \
  -b:v:0 600k -b:v:1 1000k -b:v:2 2500k -b:v:3 5000k \
  -f hls -hls_time 6 -hls_playlist_type vod \
  -hls_segment_filename "$out/v%v_%03d.ts" -master_pl_name master.m3u8 \
  -var_stream_map "v:0,a:0 v:1,a:1 v:2,a:2 v:3,a:3" "$out/v%v.m3u8"
echo "Selesai: $out/master.m3u8"
