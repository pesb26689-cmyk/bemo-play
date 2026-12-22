#!/bin/bash
# Thin wrapper: the long-run driving logic lives in stability.py.
set -x
adb start-server
python3 .github/scripts/stability.py
rc=$?
echo "=== stability script exit $rc"
ls -la /tmp/shots /tmp/shots/stability 2>&1 | head -60
