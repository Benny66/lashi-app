#!/usr/bin/env bash
# 一条命令跑完：构建 + 单测 + 静态断言；任一步失败即非 0 退出。
# 用法：bash scripts/smoke.sh
set -uo pipefail

JAVA_HOME="${JAVA_HOME:-/Applications/Android Studio.app/Contents/jbr/Contents/Home}"
ANDROID_HOME="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
export JAVA_HOME ANDROID_HOME

cd "$(dirname "$0")/.." || exit 1
ROOT="$(pwd)"

fail() {
  echo "SMOKE FAIL: $*" >&2
  exit 1
}

echo "== [1/3] ./gradlew :app:assembleDebug =="
./gradlew :app:assembleDebug --console=plain || fail "assembleDebug 失败"

echo "== [2/3] ./gradlew testDebugUnitTest =="
./gradlew testDebugUnitTest --console=plain || fail "testDebugUnitTest 失败"

echo "== [3/3] 静态断言 =="
python3 scripts/smoke_static.py || fail "静态断言失败"

echo "SMOKE OK ($ROOT)"
