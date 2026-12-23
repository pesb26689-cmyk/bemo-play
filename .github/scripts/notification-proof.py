#!/usr/bin/env python3
"""Prove the playback notification on the lock screen, for a tagged file and an untagged one.

The driving helpers come from emulator-proof.py. Two files are pushed: one whose tags carry the
artist and title, and one whose tags are empty and whose file name carries everything, which is the
case that used to reach the lock screen as a raw name with Unknown Artist under it.
"""

import importlib.util
import os
import subprocess
import time

HERE = os.path.dirname(os.path.abspath(__file__))
spec = importlib.util.spec_from_file_location('emulator_proof', os.path.join(HERE, 'emulator-proof.py'))
ep = importlib.util.module_from_spec(spec)
spec.loader.exec_module(ep)

# The setup wizard is driven by the same routine the promo capture uses, which handles both
# languages and treats the step counter as the only sign setup is still running.
promo_spec = importlib.util.spec_from_file_location('promo_capture', os.path.join(HERE, 'promo-capture.py'))
promo = importlib.util.module_from_spec(promo_spec)
promo_spec.loader.exec_module(promo)

OUT = '/tmp/notification'
os.makedirs(OUT, exist_ok=True)
DEVICE_DIR = '/sdcard/Music'

# 1: tags present. 2: no tags at all, the name carries the artist and the title.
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


def lock_screen():
    """Sleep and wake the device so the lock screen, not the app, is what the camera sees.

    Without this the emulator wakes straight back into the app and the capture is useless, so a
    swipe lock screen is switched on first.
    """
    ep.adb('shell', 'settings', 'put', 'secure', 'lockscreen.disabled', '0')
    ep.adb('shell', 'locksettings', 'set-disabled', 'false')
    time.sleep(1)
    ep.adb('shell', 'input', 'keyevent', 'KEYCODE_SLEEP')
    time.sleep(3)
    ep.adb('shell', 'input', 'keyevent', 'KEYCODE_WAKEUP')
    time.sleep(4)
    focus = [l for l in ep.adb('shell', 'dumpsys', 'window').splitlines() if 'mCurrentFocus' in l]
    ep.log('after wake, focus: %s' % (focus[0].strip() if focus else 'unknown'))


def expand_shade():
    ep.adb('shell', 'cmd', 'statusbar', 'expand-notifications')
    time.sleep(3)


def collapse_shade():
    ep.adb('shell', 'cmd', 'statusbar', 'collapse')
    time.sleep(2)


def play_file(index):
    """Open the library, tap the song at the given position, and confirm playback started."""
    ep.ensure_home()
    ep.tap('library', wait=5) if ep.tap('library', wait=5, optional=True) else ep.tap('المكتبة', wait=5, optional=True)
    rows = ep.wait_for_songs()
    ep.log('song rows visible: %d' % len(rows))
    if not rows:
        return False
    row = rows[min(index, len(rows) - 1)]
    ep.tap_node(row, wait=5)
    state, name, pos = ep.playback()
    ep.log('playback after tap: %s at %s' % (name, pos))
    return name in ('PLAYING', 'BUFFERING', 'PAUSED')


def capture(tag):
    lock_screen()
    ep.shot('%s-lock-collapsed' % tag)
    # Unlock so the next pass can drive the app again.
    ep.adb('shell', 'input', 'keyevent', 'KEYCODE_MENU')
    ep.adb('shell', 'input', 'swipe', '540', '1800', '540', '600', '300')
    time.sleep(2)
    ep.adb('shell', 'cmd', 'statusbar', 'expand-notifications')
    time.sleep(3)
    ep.shot('%s-lock-expanded' % tag)
    ep.adb('shell', 'cmd', 'statusbar', 'collapse')
    time.sleep(2)


def main():
    ep.boot_wait()
    push_media()
    ep.adb('reboot')
    time.sleep(5)
    ep.boot_wait()

    if not ep.install():
        ep.log('FAILED: no APK installed')
        return 1
    # The promo module loads its own handle on the same helpers; give it the installed package.
    promo.ep.state.update(ep.state)
    ep.grant()
    ep.adb('shell', 'am', 'start', '-n', '%s/%s' % (ep.state['pkg'], ep.ACT))
    time.sleep(12)
    promo.run_wizard_localized()
    for _ in range(20):
        if not (ep.has('الخطوة') or ep.has('step ')):
            break
        time.sleep(3)
    ep.dismiss_dialogs()
    ep.ensure_home()

    if play_file(0):
        capture('tagged')
    else:
        ep.log('WARN: could not start the tagged file')

    ep.ensure_home()
    if play_file(1):
        capture('untagged')
    else:
        ep.log('WARN: could not start the untagged file')

    for name in sorted(os.listdir(ep.SHOTS)):
        if 'lock-' in name:
            sh('cp', os.path.join(ep.SHOTS, name), os.path.join(OUT, name))
    ep.log('captured: %s' % ', '.join(sorted(os.listdir(OUT))))
    return 0


if __name__ == '__main__':
    try:
        raise SystemExit(main())
    except Exception as exc:
        ep.log('EXCEPTION %r' % exc)
        raise SystemExit(1)
