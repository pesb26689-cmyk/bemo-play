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


COVER = '/tmp/track-cover.png'
DURATION = 237


def make_cover(path):
    """A square cover of its own, so the shot shows the track's artwork and not the app's fallback."""
    font = '/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf'
    text = ('drawtext=fontfile=%s:text=BEMO:fontcolor=white:fontsize=260:x=(w-tw)/2:y=(h-th)/2'
            % font) if os.path.exists(font) else 'null'
    r = sh('ffmpeg', '-y', '-f', 'lavfi', '-i', 'color=c=0x7B2FD6:s=1024x1024:d=1',
           '-vf', text, '-frames:v', '1', path)
    if r.returncode != 0:
        raise SystemExit('cover generation failed: %s' % r.stderr[-400:])

FILES = [
    ('01-tagged.mp3', dict(title='سورة يوسف', artist='مشاري العفاسي', album='تلاوات مختارة')),
]


TITLE = FILES[0][1]['title']


def sh(*args):
    return subprocess.run(args, capture_output=True, text=True)


def shade_ready(title, tries=10):
    """Wait until the shade has finished opening and the card is drawn in it."""
    for attempt in range(tries):
        time.sleep(2)
        root = ep.ui()
        if root is None:
            continue
        for node in ep.nodes(root):
            hay = (str(node.get('text', '')) + ' ' + str(node.get('desc', '')))
            if title in hay:
                ep.log('card drawn in the shade after %d s' % (2 * (attempt + 1)))
                return True
    return False


def make_track(path, tags):
    # A real track: real length, and real cover art attached, so the notification shows the
    # artwork and the elapsed/total times that a listener would actually see.
    cover_jpg = '/tmp/track-cover.jpg'
    if not os.path.exists(COVER):
        make_cover(COVER)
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
    if not shade_ready(TITLE):
        ep.log('note: the card did not show up in the shade dump; capturing anyway')
        ep.shot('00-shade-not-ready')
    ep.shot('01-card-in-shade')

    # The expanded form: the chevron in the notification header. Media cards usually open
    # expanded, so this may find nothing, which is itself the answer.
    root = ep.ui()
    tapped = False
    if root is not None:
        for node in ep.nodes(root):
            desc = str(node.get('desc', '')).lower()
            if ('expand' in desc or 'collapse' in desc) and 'shade' not in desc and 'settings' not in desc:
                ep.log('tapping the header chevron (%s) at (%d,%d)' % (desc, node['cx'], node['cy']))
                ep.tap_node(node, wait=3)
                tapped = True
                break
    if not tapped:
        ep.log('note: no chevron found; the card is already in its expanded form')
    ep.shot('02-card-expanded')

    # What the player looks like once the card is tapped through to the app.
    ep.adb('shell', 'input', 'keyevent', 'KEYCODE_BACK')
    time.sleep(2)
    ep.adb('shell', 'cmd', 'statusbar', 'collapse')
    time.sleep(2)
    ep.adb('shell', 'input', 'keyevent', 'KEYCODE_SLEEP')
    time.sleep(3)
    ep.adb('shell', 'input', 'keyevent', 'KEYCODE_WAKEUP')
    time.sleep(4)
    ep.shot('03-lock-screen')

    dump = ep.adb('shell', 'dumpsys', 'notification', '--noredact')
    start = dump.find('pkg=%s' % ep.state['pkg'])
    with open(os.path.join(OUT, 'notification-dump.txt'), 'w') as fh:
        fh.write(dump[start:start + 8000] if start >= 0 else 'no notification for the package')
    with open(os.path.join(OUT, 'media-session.txt'), 'w') as fh:
        fh.write(ep.adb('shell', 'dumpsys', 'media_session'))

    try:
        for name in os.listdir(ep.SHOTS):
            shutil.copy(os.path.join(ep.SHOTS, name), os.path.join(OUT, name))
    except Exception as exc:
        ep.log('could not copy captures: %r' % exc)
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
