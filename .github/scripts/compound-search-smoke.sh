#!/usr/bin/env bash
set -euo pipefail
bash .github/scripts/offline-ocr-emulator.sh
output=$(adb shell am instrument -w -r -e class com.example.locallens.search.CompoundSearchDeviceTest com.example.locallens.offlinereview.test/androidx.test.runner.AndroidJUnitRunner)
printf '%s\n' "$output"
grep -Eq 'OK \(1 test\)' <<< "$output"
