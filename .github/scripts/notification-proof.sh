#!/bin/bash
# Thin wrapper: the lock-screen proof lives in notification-proof.py.
set -x
adb start-server
python3 .github/scripts/notification-proof.py
rc=$?
echo "=== captures"
ls -la /tmp/notification
exit $rc
