#!/bin/bash
# Thin wrapper: the custom card proof lives in card-proof.py.
set -x
adb start-server
python3 .github/scripts/card-proof.py
rc=$?
echo "=== captures"
ls -la /tmp/notification-card
exit $rc
