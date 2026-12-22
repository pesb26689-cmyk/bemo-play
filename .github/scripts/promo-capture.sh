#!/bin/bash
# Thin wrapper: the shot list and the driving logic live in promo-capture.py.
set -x
adb start-server
python3 .github/scripts/promo-capture.py
rc=$?
echo "=== promo files"
ls -la /tmp/promo
exit $rc
