#!/usr/bin/env bash
set -euo pipefail

# Bump versionCode & versionName di app/build.gradle.kts (Anime-in by EpannXD)
GRADLE_FILE="app/build.gradle.kts"
NEW_VERSION="${1:-}"

CURRENT_CODE=$(grep -E 'versionCode\s*=\s*[0-9]+' "$GRADLE_FILE" | head -n1 | grep -oE '[0-9]+')
CURRENT_NAME=$(grep -E 'versionName\s*=\s*"[^"]+"' "$GRADLE_FILE" | head -n1 | sed -E 's/.*"([^"]+)".*/\1/')

NEXT_CODE=$((CURRENT_CODE + 1))

if [[ -z "$NEW_VERSION" ]]; then
  IFS='.' read -r MAJOR MINOR PATCH <<< "${CURRENT_NAME}"
  PATCH=${PATCH:-0}
  NEXT_NAME="${MAJOR}.${MINOR}.$((PATCH + 1))"
else
  NEXT_NAME="${NEW_VERSION#v}"
fi

sed -i -E "s/versionCode = ${CURRENT_CODE}/versionCode = ${NEXT_CODE}/" "$GRADLE_FILE"
sed -i -E "s/versionName = \"${CURRENT_NAME}\"/versionName = \"${NEXT_NAME}\"/" "$GRADLE_FILE"

echo "Bumped Anime-in: v${CURRENT_NAME} (${CURRENT_CODE}) -> v${NEXT_NAME} (${NEXT_CODE})"
