#!/bin/bash
set -x
PKG=com.bemoplay.app.debug
ACT=com.lostf1sh.pixelplayeross.MainActivity
SHOTS=/tmp/shots
mkdir -p $SHOTS

shot() { adb exec-out screencap -p > "$SHOTS/$1.png"; }

# a real playable file so the library has something to scan
python3 - <<'PY'
import wave, struct, math
w = wave.open('/tmp/tone.wav', 'w')
w.setnchannels(1); w.setsampwidth(2); w.setframerate(44100)
for i in range(44100 * 8):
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
sleep 12
shot 01-launch

# tap whatever the setup wizard asks for: find a node by text and tap its centre
tap_text() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
  BOUNDS=$(python3 - "$1" <<'PY'
import sys, re, xml.etree.ElementTree as ET
want = sys.argv[1].lower()
try:
    root = ET.parse('/tmp/ui.xml').getroot()
except Exception:
    sys.exit(0)
for n in root.iter('node'):
    t = (n.get('text') or '').lower()
    d = (n.get('content-desc') or '').lower()
    if want in t or want in d:
        b = n.get('bounds') or ''
        m = re.match(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]', b)
        if m:
            x1, y1, x2, y2 = map(int, m.groups())
            print(f"{(x1+x2)//2} {(y1+y2)//2}")
            break
PY
)
  if [ -n "$BOUNDS" ]; then adb shell input tap $BOUNDS; sleep 3; return 0; fi
  return 1
}

for label in "Allow" "Continue" "Next" "Get started" "Skip" "Done" "Grant" "Enable"; do
  tap_text "$label" || true
done
sleep 4
shot 02-after-permissions

for label in "Continue" "Next" "Skip" "Done" "Finish" "Start listening" "Start"; do
  tap_text "$label" || true
done
sleep 6
shot 03-after-setup

# walk the main tabs
adb shell input tap 540 2250 ; sleep 3; shot 04-home
adb shell input tap 900 2250 ; sleep 3; shot 05-search
adb shell input tap 350 2250 ; sleep 3; shot 06-library

# open the first library row, which starts playback
adb shell input tap 540 700 ; sleep 6; shot 07-playing

# send the app to the background and check playback survives
adb shell input keyevent KEYCODE_HOME
sleep 6
shot 08-backgrounded
adb shell dumpsys media_session | head -60 > $SHOTS/09-media-session.txt
adb shell dumpsys notification --noredact | grep -A4 bemoplay > $SHOTS/10-notification.txt || true
adb shell dumpsys audio | grep -i "player state\|state:started" | head -10 > $SHOTS/11-audio.txt || true

# lock screen
adb shell input keyevent KEYCODE_POWER
sleep 3
shot 12-lockscreen
adb shell input keyevent KEYCODE_POWER
sleep 2

# About and Settings, for the visual set
adb shell am start -n $PKG/$ACT
sleep 4
tap_text "Settings" || true
sleep 4
shot 13-settings
tap_text "About" || true
sleep 4
shot 14-about

echo "=== evidence files"
ls -la $SHOTS
