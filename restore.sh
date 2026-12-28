#!/usr/bin/env bash
# Recolle les morceaux et extrait dans ~/.gradle (GRADLE_USER_HOME si défini). Puis : ./gradlew --offline build
set -e
cd "$(dirname "$0")"
sha256sum -c SHA256SUMS
DEST="${GRADLE_USER_HOME:-$HOME/.gradle}"
mkdir -p "$DEST" /tmp/hxh-restore
cat gradle-home.tar.gz.part* | tar -C /tmp/hxh-restore -xzf -
cp -a /tmp/hxh-restore/.gradle/. "$DEST/"
rm -rf /tmp/hxh-restore
echo "Cache copié dans $DEST. Lance maintenant : ./gradlew --offline runClient"
