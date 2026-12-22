#!/usr/bin/env bash
# 一条命令打正式安装包：自动升版本 → 单测 → 构建 release → 验签 → 输出到 dist/
# 用法：bash scripts/package.sh [patch|minor|major]   默认 patch（1.0.1 → 1.0.2）
set -uo pipefail

JAVA_HOME="${JAVA_HOME:-/Applications/Android Studio.app/Contents/jbr/Contents/Home}"
ANDROID_HOME="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
export JAVA_HOME ANDROID_HOME
BUILD_TOOLS="$(ls -d "$ANDROID_HOME"/build-tools/* 2>/dev/null | sort -V | tail -1)"

cd "$(dirname "$0")/.." || exit 1
ROOT="$(pwd)"
GRADLE_FILE="$ROOT/app/build.gradle.kts"
BUMP="${1:-patch}"

[ -f "$ROOT/keystore.properties" ] || { echo "PACKAGE FAIL: 缺少 keystore.properties（签名文件）" >&2; exit 1; }
[ -f "$ROOT/keystore/lashi-release.jks" ] || { echo "PACKAGE FAIL: 缺少 keystore/lashi-release.jks" >&2; exit 1; }

cp "$GRADLE_FILE" /tmp/lashi-build.gradle.kts.bak
restore() { cp /tmp/lashi-build.gradle.kts.bak "$GRADLE_FILE"; }
trap 'if [ "${OK:-0}" != "1" ]; then restore; echo "已回滚 build.gradle.kts 的版本号"; fi' EXIT

# 1) 升版本
eval "$(python3 - "$GRADLE_FILE" "$BUMP" <<'PY'
import re, sys
path, bump = sys.argv[1], sys.argv[2]
s = open(path, encoding="utf-8").read()
code = int(re.search(r'versionCode\s*=\s*(\d+)', s).group(1))
name = re.search(r'versionName\s*=\s*"([\d.]+)"', s).group(1)
major, minor, patch = (list(map(int, name.split("."))) + [0, 0])[:3]
if bump == "major": major, minor, patch = major + 1, 0, 0
elif bump == "minor": minor, patch = minor + 1, 0
else: patch += 1
new_name = f"{major}.{minor}.{patch}"
s = re.sub(r'versionCode\s*=\s*\d+', f'versionCode = {code + 1}', s)
s = re.sub(r'versionName\s*=\s*"[\d.]+"', f'versionName = "{new_name}"', s)
open(path, "w", encoding="utf-8").write(s)
print(f"NEW_CODE={code + 1}\nNEW_NAME={new_name}")
PY
)"
echo "== 版本: v$NEW_NAME (versionCode $NEW_CODE) =="

echo "== [1/3] ./gradlew testDebugUnitTest =="
./gradlew testDebugUnitTest --console=plain || { echo "PACKAGE FAIL: 单测失败" >&2; exit 1; }

echo "== [2/3] ./gradlew :app:assembleRelease =="
./gradlew :app:assembleRelease --console=plain || { echo "PACKAGE FAIL: release 构建失败" >&2; exit 1; }

APK="$ROOT/app/build/outputs/apk/release/app-release.apk"
[ -f "$APK" ] || { echo "PACKAGE FAIL: 未找到 $APK" >&2; exit 1; }

echo "== [3/3] 验签 =="
"$BUILD_TOOLS/apksigner" verify --verbose "$APK" | grep -E "Verifies|v2 scheme|v3 scheme" || { echo "PACKAGE FAIL: 验签失败" >&2; exit 1; }

mkdir -p "$ROOT/dist"
OUT="$ROOT/dist/便便日记-v$NEW_NAME.apk"
cp "$APK" "$OUT"

OK=1
echo "PACKAGE OK"
echo "版本: v$NEW_NAME (versionCode $NEW_CODE)"
echo "安装包: $OUT"
echo "大小: $(du -h "$OUT" | awk '{print $1}')"
echo "SHA256: $(shasum -a 256 "$OUT" | awk '{print $1}')"
