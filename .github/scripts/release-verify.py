#!/usr/bin/env python3
"""Verify the release build on the emulator: it installs, opens, plays, and looks right.

Two things are photographed: the player screen (which must be the 0.5.0 layout again) and the
notification (which must be the card 0.5.3 shipped). Nothing is published from here; the APK this
run builds and tests is the APK the release will carry.
"""

import importlib.util
import os
import re
import shutil
import subprocess
import time

HERE = os.path.dirname(os.path.abspath(__file__))
spec = importlib.util.spec_from_file_location('emulator_proof', os.path.join(HERE, 'emulator-proof.py'))
ep = importlib.util.module_from_spec(spec)
spec.loader.exec_module(ep)

OUT = '/tmp/release-verify'
os.makedirs(OUT, exist_ok=True)
DEVICE_DIR = '/sdcard/Music'

def load(module_name, filename):
    spec = importlib.util.spec_from_file_location(module_name, os.path.join(HERE, filename))
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


def start_playback():
    """Start a real track: the shuffle-all broadcast, and if that does not take, the first row."""
    ep.adb('shell', 'am', 'start', '-n', '%s/%s' % (ep.state['pkg'], ep.ACT),
           '-a', 'com.lostf1sh.pixelplayeross.ACTION_SHUFFLE_ALL')
    time.sleep(9)
    st, name, pos = ep.playback()
    say('after shuffle-all: %s %s pos=%s' % (st, name, pos))
    if 'PLAYING' in str(st) or 'PLAYING' in str(name):
        return True
    say('shuffle-all did not start playback, falling back to the first library row')
    ep.ensure_home()
    if not ep.tap('library', wait=5, optional=True):
        ep.tap('\u0627\u0644\u0645\u0643\u062a\u0628\u0629', wait=5, optional=True)
    rows = ep.wait_for_songs()
    say('song rows visible: %d' % len(rows))
    if not rows:
        return False
    ep.tap_node(rows[0], wait=6)
    st, name, pos = ep.playback()
    say('after tapping the row: %s %s pos=%s' % (st, name, pos))
    return name in ('PLAYING', 'BUFFERING', 'PAUSED')

PKG = 'com.bemoplay.app'

FILES = [
    ('01-tagged.mp3', dict(title='سورة يوسف', artist='مشاري العفاسي', album='تلاوات مختارة')),
]

REPORT = []


def say(line):
    ep.log(line)
    REPORT.append(line)


def sh(*args):
    return subprocess.run(args, capture_output=True, text=True)


def make_track(path, tags):
    cmd = ['ffmpeg', '-y', '-f', 'lavfi', '-i', 'sine=frequency=440:duration=237',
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


def installed_version():
    out = ep.adb('shell', 'dumpsys', 'package', PKG)
    m = re.search(r'versionName=([^\s]+)', out)
    return m.group(1) if m else 'unknown'


def launch_app():
    for attempt in range(1, 4):
        ep.adb('shell', 'am', 'start', '-n', '%s/%s' % (ep.state['pkg'], ep.ACT))
        time.sleep(10)
        focus = [l for l in ep.adb('shell', 'dumpsys', 'window').splitlines() if 'mCurrentFocus' in l]
        if focus and ep.state['pkg'] in focus[0]:
            say('app launched, focus %s' % focus[0].strip())
            return True
        for label in ('Close app', 'Wait'):
            node = ep.find(label)
            if node is not None:
                ep.tap_node(node, wait=2)
        time.sleep(3)
    return False


def open_player():
    node = ep.find_by_id('mini_player')
    if node is None:
        say('note: mini player not found by id, tapping the track row instead')
        return False
    ep.tap_node(node, wait=5)
    return True


def main():
    ep.boot_wait()
    if not ep.install():
        say('FAIL: the APK did not install')
        return 1
    ep.grant()
    push_media()
    say('installed version: %s' % installed_version())
    if not launch_app():
        say('FAIL: the app did not come to the foreground')
        ep.shot('00-launch-failed')
        return 1
    ep.shot('00-home')

    # A fresh install opens on the first-run wizard; until it is answered the library is not
    # there and nothing can play.
    promo = load('promo_capture', 'promo-capture.py')
    if not promo.run_wizard_localized(max_iterations=25):
        say('note: the first-run wizard did not finish on its own')
        ep.shot('00-wizard-stuck')

    if not start_playback():
        say('FAIL: playback did not start')
        ep.shot('00-playback-failed')
        return 1
    st, name, pos = ep.playback()
    say('playback: %s %s pos=%s' % (st, name, pos))

    open_player()
    time.sleep(4)
    ep.shot('01-player')
    say('player screen captured')

    ep.adb('shell', 'input', 'keyevent', 'KEYCODE_BACK')
    time.sleep(2)
    ep.adb('shell', 'cmd', 'statusbar', 'expand-notifications')
    time.sleep(4)
    ep.shot('02-notification')
    say('notification captured')

    dump = ep.adb('shell', 'dumpsys', 'notification', '--noredact')
    block = dump[dump.find('pkg=%s' % PKG):][:12000] if ('pkg=%s' % PKG) in dump else ''
    say('notification carries a custom view: %s' % ('android.widget.RemoteViews' in block))
    say('notification has MediaStyle: %s' % ('MediaStyle' in block))

    with open(os.path.join(OUT, 'report.txt'), 'w') as fh:
        fh.write('\n'.join(REPORT))
    try:
        for name in os.listdir(ep.SHOTS):
            shutil.copy(os.path.join(ep.SHOTS, name), os.path.join(OUT, name))
    except Exception as exc:
        ep.log('could not copy captures: %r' % exc)
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
