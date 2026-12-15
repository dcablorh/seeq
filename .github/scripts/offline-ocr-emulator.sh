#!/usr/bin/env bash
set -euo pipefail

adb shell cmd connectivity airplane-mode enable
adb shell svc wifi disable
adb shell svc data disable
test "$(adb shell settings get global airplane_mode_on | tr -d '\r')" = 1

adb install app/build/outputs/apk/debug/app-debug.apk
adb install app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk

run_test() {
  local class="$1" output
  output=$(adb shell am instrument -w -r -e class "$class" com.example.locallens.offlinereview.test/androidx.test.runner.AndroidJUnitRunner)
  printf '%s\n' "$output"
  grep -Eq 'OK \(1 test\)' <<< "$output"
}

status=0
run_test com.example.locallens.data.OcrIndexDeviceTest || status=1
run_test com.example.locallens.index.OfflineOcrSmokeTest || status=1
exit "$status"
