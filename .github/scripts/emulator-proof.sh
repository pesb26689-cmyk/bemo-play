#!/bin/bash
set -x
PKG=com.bemoplay.app.debug
ACT=com.lostf1sh.pixelplayeross.MainActivity
SHOTS=/tmp/shots
mkdir -p $SHOTS

shot() { adb exec-out screencap -p > "$SHOTS/$1.png"; }

dump() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
}

# tap the centre of the first node whose text or content description contains $1
tap_text() {
  dump
  B=$(python3 - "$1" <<'PY'
import sys, re, xml.etree.ElementTree as ET
want = sys.argv[1].lower()
try:
    root = ET.parse('/tmp/ui.xml').getroot()
except Exception:
    sys.exit(0)
best = None
for n in root.iter('node'):
    t = (n.get('text') or '').lower()
    d = (n.get('content-desc') or '').lower()
    if want in t or want in d:
        m = re.match(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]', n.get('bounds') or '')
        if m:
            x1, y1, x2, y2 = map(int, m.groups())
            best = f"{(x1+x2)//2} {(y1+y2)//2}"
            break
print(best or "")
PY
)
  if [ -n "$B" ]; then adb shell input tap $B; sleep 2; return 0; fi
  return 1
}

python3 - <<'PY'
import wave, struct, math
w = wave.open('/tmp/tone.wav', 'w')
w.setnchannels(1); w.setsampwidth(2); w.setframerate(44100)
for i in range(44100 * 20):
    w.writeframes(struct.pack('<h', int(12000 * math.sin(2 * math.pi * 440 * i / 44100))))
w.close()
PY
adb push /tmp/tone.wav /sdcard/Music/bemo-test-tone.wav
adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/Music/bemo-test-tone.wav || true

adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell pm grant $PKG android.permission.READ_MEDIA_AUDIO || true
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS || true
adb shell pm grant $PKG android.permission.BLUETOOTH_CONNECT || true
adb shell am start -n $PKG/$ACT
sleep 10
shot 01-welcome

# walk the 11 setup steps: dismiss any permission dialog, then advance with the arrow
for i in $(seq 1 16); do
  tap_text "While using the app" || true
  tap_text "Allow" || true
  tap_text "OK" || true
  adb shell input tap 955 2100
  sleep 3
  if [ $i -le 4 ]; then shot "02-wizard-$i"; fi
done
sleep 5
shot 03-home

# library tab
adb shell input tap 900 2250
sleep 4
shot 04-library
tap_text "Songs" || true
sleep 3
shot 05-library-songs

# start playback from the first row
adb shell input tap 540 760
sleep 8
shot 06-player
dump; cp /tmp/ui.xml $SHOTS/06-ui.xml || true

# background playback evidence
adb shell input keyevent KEYCODE_HOME
sleep 8
adb shell dumpsys media_session > $SHOTS/07-media-session.txt
adb shell dumpsys notification --noredact > $SHOTS/08-notifications.txt
adb shell dumpsys audio > $SHOTS/09-audio.txt
adb shell cmd statusbar expand-notifications
sleep 3
shot 10-shade
adb shell cmd statusbar collapse
sleep 2

# lock screen
adb shell input keyevent KEYCODE_POWER
sleep 3
shot 11-lockscreen
adb shell input keyevent KEYCODE_POWER
sleep 2

# settings and about
adb shell am start -n $PKG/$ACT
sleep 4
tap_text "Settings" || true
sleep 4
shot 12-settings
tap_text "About" || true
sleep 4
shot 13-about

# Arabic pass
adb shell cmd locale set-app-locales $PKG --locales ar-EG || true
adb shell am force-stop $PKG
adb shell am start -n $PKG/$ACT
sleep 10
shot 20-ar-home
tap_text "Settings" || true
sleep 4
shot 21-ar-settings
tap_text "About" || true
sleep 4
shot 22-ar-about
adb shell cmd locale set-app-locales $PKG --locales en-US || true

echo "=== evidence"
ls -la $SHOTS
