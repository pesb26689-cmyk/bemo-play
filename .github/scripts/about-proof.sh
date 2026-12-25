#!/bin/bash
# Thin wrapper: the driving logic lives in about-proof.py so every tap comes from a
# uiautomator dump instead of a guessed coordinate.
set -x
adb start-server
python3 .github/scripts/about-proof.py
rc=$?
echo "=== evidence"
ls -la /tmp/shots

# The interface pass above types Latin words, which is what an IME can send through adb. Arabic
# words and the case of a search index that never got filled are covered at the DAO level, on the
# same emulator, so both halves of "search by words" are proven in one run.
./gradlew --no-daemon --stacktrace :app:connectedDebugAndroidTest \
  "-Pandroid.testInstrumentationRunnerArguments.class=com.lostf1sh.pixelplayeross.data.database.MusicDaoTest#searchByWordsFindsMiddlePartialMultiWordAndArabic,com.lostf1sh.pixelplayeross.data.database.MusicDaoTest#searchStillAnswersWhenTheSearchIndexIsEmptyOrMissing"
test_rc=$?
echo "dao test exit=$test_rc"

if [ $rc -ne 0 ]; then exit $rc; fi
exit $test_rc
