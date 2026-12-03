#!/usr/bin/env bash
# Chuẩn bị game: vá bytecode + tách tài nguyên từ JAR gốc.
# Dùng: bash tools/prepare.sh   (chạy ở thư mục gốc repo)
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
JAR="$ROOT/game_goc/TheGioiRong_320x240.jar"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
mkdir -p "$TMP/x" "$TMP/cls" "$TMP/out"
(cd "$TMP/x" && unzip -q "$JAR")
# lớp .class -> vá
(cd "$TMP/x" && find . -name '*.class' -exec cp --parents {} "$TMP/cls/" \;)
python3 -I "$ROOT/tools/patch_classes.py" "$TMP/cls" "$TMP/out"
rm -f "$ROOT/app/libs/game.jar"
mkdir -p "$ROOT/app/libs"
(cd "$TMP/out" && zip -q -r -X "$ROOT/app/libs/game.jar" .)
# tài nguyên -> assets/game
rm -rf "$ROOT/app/src/main/assets/game"
mkdir -p "$ROOT/app/src/main/assets/game"
(cd "$TMP/x" && find . -type f ! -name '*.class' ! -path './META-INF/*' ! -name 'tm.txt' -exec cp --parents {} "$ROOT/app/src/main/assets/game/" \;)
python3 -I "$ROOT/tools/brand.py" "$ROOT/app/src/main/assets/game" "$ROOT/tools/font/Poppins-Bold.ttf"
echo "Xong: app/libs/game.jar + app/src/main/assets/game"
