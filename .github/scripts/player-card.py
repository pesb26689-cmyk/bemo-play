#!/usr/bin/env python3
"""Screenshot the player card inside the app, for a tagged file and for an untagged one.

The card is drawn by the app, so this run does not depend on any notification behaviour: it plays a
file, opens the full player sheet, and captures it.
"""

import importlib.util
import os
import shutil
import subprocess
import time

HERE = os.path.dirname(os.path.abspath(__file__))


def load(name, filename):
    spec = importlib.util.spec_from_file_location(name, os.path.join(HERE, filename))
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


ep = load('emulator_proof', 'emulator-proof.py')

OUT = '/tmp/player-card'
os.makedirs(OUT, exist_ok=True)
DEVICE_DIR = '/sdcard/Music'
FILES = [
    ('01-tagged.mp3', dict(title='سورة يوسف', artist='مشاري العفاسي', album='تلاوات مختارة')),
    ('الشيخ_ابراهيم_الشعشاعي_-_سورة_يس.mp3', dict()),
]


def sh(*args):
    return subprocess.run(args, capture_output=True, text=True)


def make_track(path, tags):
    cmd = ['ffmpeg', '-y', '-f', 'lavfi', '-i', 'sine=frequency=440:duration=200',
           '-c:a', 'libmp3lame', '-b:a', '128k']
    for key, value in tags.items():
        cmd += ['-metadata', '%s=%s' % (key, value)]
    cmd.append(path)
    r = sh(*cmd)
    if r.returncode != 0:
        raise SystemExit('ffmpeg failed: %s' % r.stderr[-400:])


def push_media():
    ep.adb('shell', 'mkdir', '-p', DEVICE_DIR)
    for name, tags in FILES:
        local = '/tmp/%s' % name
        make_track(local, tags)
        ep.adb('push', local, '%s/%s' % (DEVICE_DIR, name))
        ep.adb('shell', 'am', 'broadcast', '-a',
               'android.intent.action.MEDIA_SCANNER_SCAN_FILE',
               '-d', 'file://%s/%s' % (DEVICE_DIR, name))
        ep.log('pushed %s tags=%s' % (name, tags or 'none'))


def launch_app():
    for attempt in range(1, 4):
        ep.adb('shell', 'am', 'start', '-n', '%s/%s' % (ep.state['pkg'], ep.ACT))
        time.sleep(12)
        focus = [l for l in ep.adb('shell', 'dumpsys', 'window').splitlines() if 'mCurrentFocus' in l]
        ep.log('launch attempt %d focus: %s' % (attempt, focus[0].strip() if focus else 'unknown'))
        if focus and ep.state['pkg'] in focus[0]:
            return True
        for label in ('Close app', 'Wait'):
            node = ep.find(label)
            if node is not None:
                ep.tap_node(node, wait=2)
        ep.adb('shell', 'am', 'force-stop', 'com.google.android.apps.nexuslauncher')
        time.sleep(4)
    return False


def open_library():
    if not ep.tap('library', wait=5, optional=True):
        ep.tap('المكتبة', wait=5, optional=True)
    return ep.wait_for_songs()


def play_row(rows, index):
    row = rows[min(index, len(rows) - 1)]
    ep.tap_node(row, wait=6)
    state, name, pos = ep.playback()
    ep.log('playback: %s %s' % (state, name))
    return name


def open_player():
    """Tap the mini player to open the full sheet, using the track title it shows."""
    state, name, pos = ep.playback()
    root = ep.ui()
    candidates = [n for n in ep.nodes(root)
                  if n['clickable'] and n['cy'] > ep.state['h'] * 0.78 and n['area'] > 8000]
    if candidates:
        ep.tap_node(max(candidates, key=lambda n: n['area']), wait=5)
        ep.log('tapped the mini player area')
        return True
    ep.log('no mini player found')
    return False


def main():
    ep.boot_wait()
    if not ep.install():
        ep.log('FAIL: no APK installed')
        return 1
    ep.grant()
    push_media()
    if not launch_app():
        ep.shot('00-launch-failed')
        return 1

    promo = load('promo_capture', 'promo-capture.py')
    if not promo.run_wizard_localized(max_iterations=15):
        ep.shot('00-wizard-stuck')
        ep.log('FAIL: setup did not finish')
        return 1

    rows = open_library()
    ep.log('rows: %d' % len(rows))
    if not rows:
        ep.shot('00-no-library')
        return 1

    for index, tag in ((0, 'tagged'), (1, 'untagged')):
        if index:
            ep.ensure_home()
            ep.adb('shell', 'am', 'start', '-n', '%s/%s' % (ep.state['pkg'], ep.ACT))
            time.sleep(4)
            rows = open_library()
            if not rows:
                break
        play_row(rows, index)
        time.sleep(3)
        ep.shot('01-playing-%s' % tag)
        if open_player():
            time.sleep(4)
            ep.shot('02-player-card-%s' % tag)
            time.sleep(2)
            ep.shot('03-player-card-%s-settled' % tag)
            ep.adb('shell', 'input', 'keyevent', 'KEYCODE_BACK')
            time.sleep(2)
        ep.adb('shell', 'input', 'keyevent', 'KEYCODE_BACK')
        time.sleep(2)

    for name in os.listdir(ep.SHOTS):
        shutil.copy(os.path.join(ep.SHOTS, name), os.path.join(OUT, name))
    ep.log('copied %d captures' % len(os.listdir(OUT)))
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
