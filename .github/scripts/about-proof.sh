#!/bin/bash
# Thin wrapper: the driving logic lives in about-proof.py so every tap comes from a
# uiautomator dump instead of a guessed coordinate.
set -x
adb start-server
python3 .github/scripts/about-proof.py
rc=$?
echo "=== evidence"
ls -la /tmp/shots
exit $rc
