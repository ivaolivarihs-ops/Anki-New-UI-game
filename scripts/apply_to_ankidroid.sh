#!/usr/bin/env bash
set -euo pipefail

if [ $# -lt 1 ]; then
  echo "Usage: $0 /path/to/Anki-Android"
  exit 1
fi

TARGET_REPO="$1"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

if [ ! -f "$TARGET_REPO/settings.gradle.kts" ]; then
  echo "Error: $TARGET_REPO does not look like an Anki-Android repository."
  exit 1
fi

mkdir -p "$TARGET_REPO/AnkiDroid/src/main/java/com/ichi2/anki/dragonui"
mkdir -p "$TARGET_REPO/.github/workflows"

cp -v "$SCRIPT_DIR/AnkiDroid/src/main/java/com/ichi2/anki/dragonui/"*.kt \
  "$TARGET_REPO/AnkiDroid/src/main/java/com/ichi2/anki/dragonui/"
cp -v "$SCRIPT_DIR/.github/workflows/build-dragon-apk.yml" \
  "$TARGET_REPO/.github/workflows/"

echo "Applied Dragon UI Kotlin/Compose files and GitHub Actions APK workflow to $TARGET_REPO"
