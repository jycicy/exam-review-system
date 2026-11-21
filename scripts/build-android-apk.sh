#!/usr/bin/env bash
# 生成学生端 debug APK。签名是 Android 调试证书，只用于毕设演示，不能上架。
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
export ANDROID_HOME="${ANDROID_HOME:-/opt/android-sdk}"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"

cd "$ROOT/frontend"
npm run build
npx cap sync android
cd android
printf 'sdk.dir=%s\n' "$ANDROID_HOME" > local.properties
chmod +x ./gradlew
./gradlew assembleDebug --no-daemon

APK="app/build/outputs/apk/debug/app-debug.apk"
cp "$APK" "$ROOT/exam-review-student-debug.apk"
echo "APK $ROOT/exam-review-student-debug.apk"
sha256sum "$ROOT/exam-review-student-debug.apk"
