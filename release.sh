#!/usr/bin/env bash
set -euo pipefail

# Build release APK + SHA-256 checksum & tag untuk GitHub Release (byzdennx/anime-in-app)
NEW_VERSION="${1:-}"
./bump-version.sh "$NEW_VERSION"

VERSION_NAME=$(grep -E 'versionName\s*=\s*"[^"]+"' app/build.gradle.kts | head -n1 | sed -E 's/.*"([^"]+)".*/\1/')
TAG="v${VERSION_NAME}"

gradle assembleRelease

APK_SRC=$(find app/build/outputs/apk/release -name "*.apk" | head -n1)
mkdir -p dist
cp "$APK_SRC" "dist/app-release.apk"
(cd dist && sha256sum app-release.apk > app-release.apk.sha256)

echo "Built dist/app-release.apk and dist/app-release.apk.sha256 for ${TAG}"
echo "Next steps: git add app/build.gradle.kts && git commit -m 'release: ${TAG}' && git tag ${TAG} && git push origin main --tags"
