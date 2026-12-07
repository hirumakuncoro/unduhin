#!/usr/bin/env bash
# Ambil python/ffmpeg arm64 + yt-dlp bawaan dari AAR prebuilt youtubedl-android (hanya sebagai sumber binary).
set -euo pipefail
V=0.18.1
B=https://repo1.maven.org/maven2/io/github/junkfood02/youtubedl-android
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
T="$(mktemp -d)"; trap 'rm -rf "$T"' EXIT
curl -sfL -o "$T/lib.aar" "$B/library/$V/library-$V.aar"
curl -sfL -o "$T/ff.aar" "$B/ffmpeg/$V/ffmpeg-$V.aar"
J="$ROOT/app/src/main/jniLibs/arm64-v8a"; A="$ROOT/app/src/main/assets"
mkdir -p "$J" "$A"
unzip -qoj "$T/lib.aar" 'jni/arm64-v8a/*' -d "$J"
unzip -qoj "$T/ff.aar" 'jni/arm64-v8a/*' -d "$J"
unzip -qoj "$T/lib.aar" 'res/raw/ytdlp' -d "$A" && mv "$A/ytdlp" "$A/yt-dlp"
ls -la "$J" "$A"
