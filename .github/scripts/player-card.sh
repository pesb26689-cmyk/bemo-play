#!/bin/bash
# Thin wrapper: the in-app player card shots live in player-card.py.
set -x
adb start-server
python3 .github/scripts/player-card.py
rc=$?
echo "=== captures"
ls -la /tmp/player-card
exit $rc
