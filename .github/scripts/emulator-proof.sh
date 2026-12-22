#!/bin/bash
# Thin wrapper: the driving logic lives in emulator-proof.py so every tap comes from a
# uiautomator dump instead of a guessed coordinate.
set -x
adb start-server
python3 .github/scripts/emulator-proof.py
echo "=== evidence"
ls -la /tmp/shots
