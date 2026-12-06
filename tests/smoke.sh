#!/usr/bin/env bash
set -euo pipefail
adb install -r out/app-debug.apk
adb shell am start -n com.finmate.personal.v14/com.finmate.personal.MainActivity
sleep 3
python3 tests/smoke_ui.py
