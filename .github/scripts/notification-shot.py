#!/usr/bin/env python3
"""Screenshots of the built playback notification, on a real Android system.

No checks, no test suite: start a real track, open the shade, photograph the notification expanded
and collapsed. This exists so the look can be judged before anything else runs.
"""

import importlib.util
import os
import shutil
import subprocess
import time

HERE = os.path.dirname(os.path.abspath(__file__))
spec = importlib.util.spec_from_file_location('emulator_proof', os.path.join(HERE, 'emulator-proof.py'))
ep = importlib.util.module_from_spec(spec)
spec.loader.exec_module(ep)

OUT = '/tmp/notification-shot'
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
    ep.log('after shuffle-all: %s %s pos=%s' % (st, name, pos))
    if 'PLAYING' in str(st) or 'PLAYING' in str(name):
        return True
    ep.log('shuffle-all did not start playback, falling back to the first library row')
    ep.ensure_home()
    if not ep.tap('library', wait=5, optional=True):
        ep.tap('\u0627\u0644\u0645\u0643\u062a\u0628\u0629', wait=5, optional=True)
    rows = ep.wait_for_songs()
    ep.log('song rows visible: %d' % len(rows))
    if not rows:
        return False
    ep.tap_node(rows[0], wait=6)
    st, name, pos = ep.playback()
    ep.log('after tapping the row: %s %s pos=%s' % (st, name, pos))
    return name in ('PLAYING', 'BUFFERING', 'PAUSED')


COVER = os.path.join(HERE, '..', 'assets', 'track-cover.png')
DURATION = 237

FILES = [
    ('01-tagged.mp3', dict(title='سورة يوسف', artist='مشاري العفاسي', album='تلاوات مختارة')),
]


def sh(*args):
    return subprocess.run(args, capture_output=True, text=True)


def make_track(path, tags):
    # A real track: real length, and real cover art attached, so the notification shows the
    # artwork and the elapsed/total times that a listener would actually see.
    cover_jpg = '/tmp/track-cover.jpg'
    r = sh('ffmpeg', '-y', '-i', COVER, '-q:v', '2', cover_jpg)
    if r.returncode != 0:
        raise SystemExit('ffmpeg cover conversion failed: %s' % r.stderr[-400:])
    cmd = ['ffmpeg', '-y', '-f', 'lavfi', '-i', 'sine=frequency=440:duration=%d' % DURATION,
           '-i', cover_jpg, '-map', '0:a', '-map', '1:v',
           '-c:a', 'libmp3lame', '-b:a', '128k', '-c:v', 'mjpeg',
           '-id3v2_version', '3',
           '-metadata:s:v', 'title=Album cover', '-metadata:s:v', 'comment=Cover (front)']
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


def launch_app():
    for attempt in range(1, 4):
        ep.adb('shell', 'am', 'start', '-n', '%s/%s' % (ep.state['pkg'], ep.ACT))
        time.sleep(10)
        focus = [l for l in ep.adb('shell', 'dumpsys', 'window').splitlines() if 'mCurrentFocus' in l]
        ep.log('launch attempt %d focus: %s' % (attempt, focus[0].strip() if focus else 'unknown'))
        if focus and ep.state['pkg'] in focus[0]:
            return True
        for label in ('Close app', 'Wait'):
            node = ep.find(label)
            if node is not None:
                ep.tap_node(node, wait=2)
        time.sleep(3)
    return False


def main():
    ep.boot_wait()
    if not ep.install():
        ep.log('FAIL: no APK installed')
        return 1
    ep.grant()
    push_media()
    if not launch_app():
        ep.log('FAIL: the app did not come to the foreground')
        ep.shot('00-launch-failed')
        return 1
    time.sleep(2)
    # A fresh install opens on the first-run wizard; until it is answered there is no library.
    promo = load('promo_capture', 'promo-capture.py')
    if not promo.run_wizard_localized(max_iterations=25):
        ep.log('note: the first-run wizard did not finish on its own')
        ep.shot('00-wizard-stuck')
    if not start_playback():
        ep.log('FAIL: playback did not start')
        ep.shot('00-playback-failed')
        return 1
    st, name, pos = ep.playback()
    ep.log('playing: %s %s pos=%s' % (st, name, pos))

    ep.adb('shell', 'cmd', 'statusbar', 'expand-notifications')
    time.sleep(4)
    ep.shot('01-notification-expanded')

    # collapse the notification itself, which is the chevron in its header
    root = ep.ui()
    tapped = False
    if root is not None:
        for node in ep.nodes(root):
            desc = str(node.get('desc', '')).lower()
            if 'collapse' in desc and 'shade' not in desc:
                ep.log('collapsing the notification at (%d,%d)' % (node['cx'], node['cy']))
                ep.tap_node(node, wait=2.5)
                tapped = True
                break
    if not tapped:
        ep.log('note: no chevron found to collapse the notification')
    ep.shot('02-notification-collapsed')

    try:
        for name in os.listdir(ep.SHOTS):
            shutil.copy(os.path.join(ep.SHOTS, name), os.path.join(OUT, name))
    except Exception as exc:
        ep.log('could not copy captures: %r' % exc)
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
