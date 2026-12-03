#!/usr/bin/env bash
set -euo pipefail

# Syncs Android assets (JSON configs, layered maps, audio, fonts, atlases) into iOS Resources
# and records SHA-256 checksums for byte-for-byte parity verification.

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
IOS_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
ANDROID_ASSETS="$IOS_DIR/../android/assets"
RES_DIR="$IOS_DIR/StickClashArena/Resources"

mkdir -p "$RES_DIR/config" "$RES_DIR/maps" "$RES_DIR/audio" "$RES_DIR/fonts" "$RES_DIR/atlases"

cp -f "$ANDROID_ASSETS/config/"*.json "$RES_DIR/config/"
cp -Rf "$ANDROID_ASSETS/maps/"* "$RES_DIR/maps/"
cp -f "$ANDROID_ASSETS/audio/"* "$RES_DIR/audio/"
cp -f "$ANDROID_ASSETS/fonts/"* "$RES_DIR/fonts/"
cp -f "$ANDROID_ASSETS/atlases/"* "$RES_DIR/atlases/"

(cd "$RES_DIR/config" && shasum -a 256 *.json > "$RES_DIR/config_checksums.sha256")
echo "Synced Android assets -> $RES_DIR and generated config_checksums.sha256"
