#!/usr/bin/env bash
# Ambil python/ffmpeg arm64 dari AAR; yt-dlp dari rilis resmi terbaru GitHub.
set -euo pipefail
V=0.18.1
B=https://repo1.maven.org/maven2/io/github/junkfood02/youtubedl-android
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
T="$(mktemp -d)"; trap 'rm -rf "$T"' EXIT
curl -sfL -o "$T/lib.aar" "$B/library/$V/library-$V.aar"
curl -sfL -o "$T/ff.aar" "$B/ffmpeg/$V/ffmpeg-$V.aar"

# Ambil URL binary dan checksum dari satu metadata rilis agar keduanya selalu cocok.
read -r YTDLP_VERSION YTDLP_URL SUMS_URL < <(curl -sfL https://api.github.com/repos/yt-dlp/yt-dlp/releases/latest | python3 -c '
import json, sys
release = json.load(sys.stdin)
assets = {asset["name"]: asset["browser_download_url"] for asset in release["assets"]}
print(release["tag_name"], assets["yt-dlp"], assets["SHA2-256SUMS"])
')
curl -sfL -o "$T/yt-dlp" "$YTDLP_URL"
curl -sfL -o "$T/SHA2-256SUMS" "$SUMS_URL"
YTDLP_SUM=$(awk '$2 == "yt-dlp" { print $1; exit }' "$T/SHA2-256SUMS")
[[ -n "$YTDLP_SUM" ]] || { echo "Checksum yt-dlp tidak ditemukan ($YTDLP_VERSION)"; exit 1; }
printf '%s  %s\n' "$YTDLP_SUM" "$T/yt-dlp" | shasum -a 256 -c -

J="$ROOT/app/src/main/jniLibs/arm64-v8a"; A="$ROOT/app/src/main/assets"
mkdir -p "$J" "$A"
unzip -qoj "$T/lib.aar" 'jni/arm64-v8a/*' -d "$J"
unzip -qoj "$T/ff.aar" 'jni/arm64-v8a/*' -d "$J"
install -m 0644 "$T/yt-dlp" "$A/yt-dlp"
echo "yt-dlp bawaan: $YTDLP_VERSION"
ls -la "$J" "$A"
