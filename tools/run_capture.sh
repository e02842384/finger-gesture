#!/bin/bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
python3 tools/capture.py || true
adb logcat -d -s WF:* AndroidRuntime:E > captures/logcat.txt 2>&1 || true
