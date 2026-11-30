#!/bin/sh
# Unpacks decompiled Minecraft sources into build/mc-src/{common,client} (once) and prints the folder.
# Grep there to read vanilla code before writing a hook, e.g.:  grep -rn "void fallOn" build/mc-src/common
set -e
cd "$(dirname "$0")/.."
OUT=build/mc-src
if [ -d "$OUT/common/net" ] && [ -d "$OUT/client/net" ]; then echo "$OUT"; exit 0; fi
find_jar() { find .gradle/loom-cache/minecraftMaven -name "minecraft-$1-*-sources.jar" 2>/dev/null | head -1; }
if [ -z "$(find_jar common)" ] || [ -z "$(find_jar clientOnly)" ]; then
  ./gradlew genSources -q --console=plain >/dev/null
fi
mkdir -p "$OUT/common" "$OUT/client"
unzip -q -o "$(find_jar common)" -d "$OUT/common"
unzip -q -o "$(find_jar clientOnly)" -d "$OUT/client"
echo "$OUT"
