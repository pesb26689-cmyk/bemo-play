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


def start_playback():
    """Start playback through the app's own shuffle-all action, which needs no list tap at all."""
    ep.adb('shell', 'am', 'start', '-n', '%s/%s' % (ep.state['pkg'], ep.ACT),
           '-a', 'com.lostf1sh.pixelplayeross.ACTION_SHUFFLE_ALL')
    time.sleep(8)
    state, name, pos = ep.playback()
    ep.log('after shuffle-all: %s %s pos=%s' % (state, name, pos))
    return 'PLAYING' in str(state) or 'PLAYING' in str(name)


def play_row(rows, index):
    row = rows[min(index, len(rows) - 1)]
    ep.tap_node(row, wait=6)
    state, name, pos = ep.playback()
    ep.log('playback: %s %s' % (state, name))
    return name


def focus_is_app():
    focus = [l for l in ep.adb('shell', 'dumpsys', 'window').splitlines() if 'mCurrentFocus' in l]
    return bool(focus) and ep.state['pkg'] in focus[0]


def ensure_app():
    """Get back to the app without touching anything outside it."""
    for _ in range(4):
        if focus_is_app():
            return True
        ep.adb('shell', 'input', 'keyevent', 'KEYCODE_BACK')
        time.sleep(1)
    return launch_app()


def sheet_is_open():
    """The sheet is open when its own test tag is in the tree and the tab bar is covered."""
    root = ep.ui()
    if root is None:
        return False
    if not ep.has_id('player_sheet', root):
        return False
    labels = {'home', 'search', 'library', 'الرئيسية', 'بحث', 'المكتبة'}
    texts = {str(n.get('text', '')).strip().lower() for n in ep.nodes(root)}
    return not (texts & labels)


def open_player(title):
    """Tap the mini player, which sits just above the bottom bar and shows the track title."""
    if not focus_is_app():
        return False
    node = ep.find_by_id('mini_player')
    if node is None:
        ep.log('FAIL: no node with resource id mini_player')
        return False
    ep.tap_node(node, wait=5)
    ep.log('tapped the mini player by resource id')
    return True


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
            if not ensure_app():
                ep.log('FAIL: left the app')
                break
            rows = open_library()
            if not rows:
                break
        title = FILES[index][1].get('title') or FILES[index][0].replace('_', ' ')
        if not start_playback():
            ep.log('shuffle-all did not start playback, falling back to tapping the first row')
            play_row(rows, index)
            ep.adb('logcat', '-d', '-b', 'crash')
            crash = ep.adb('logcat', '-d', '-b', 'crash')
            full = ep.adb('logcat', '-d', '-v', 'time')
            with open(os.path.join(OUT, 'logcat.txt'), 'w') as fh:
                fh.write(full)
            mine = '\n'.join(l for l in full.splitlines()
                             if 'bemoplay' in l or 'pixelplayeross' in l or 'FATAL' in l
                             or 'AndroidRuntime' in l or 'MediaSessionService' in l
                             or 'RemoteViews' in l)
            with open(os.path.join(OUT, 'logcat-app.txt'), 'w') as fh:
                fh.write(mine)
            if 'FATAL' in crash:
                ep.log('CRASH WHILE STARTING PLAYBACK:\n%s' % crash[-2500:])
                with open(os.path.join(OUT, 'crash.txt'), 'w') as fh:
                    fh.write(crash[-6000:])
        time.sleep(3)
        ep.shot('01-playing-%s' % tag)
        if open_player(title):
            time.sleep(4)
            if not sheet_is_open():
                ep.log('sheet did not open on the tap, dragging it up')
                ep.adb('shell', 'input', 'swipe', str(ep.state['w'] // 2), str(int(ep.state['h'] * 0.90)),
                       str(ep.state['w'] // 2), str(int(ep.state['h'] * 0.35)), '300')
                time.sleep(3)
            opened = sheet_is_open() and focus_is_app()
            ep.log('player sheet open: %s' % opened)
            if not opened:
                ep.shot('02-player-sheet-failed-%s' % tag)
                ep.log('FAIL: the player sheet did not open')
                break
            ep.shot('02-player-card-%s' % tag)
            time.sleep(3)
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
