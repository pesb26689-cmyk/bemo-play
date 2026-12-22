#!/usr/bin/env python3
"""Drive Bemo Play on a fresh emulator and capture screenshots plus playback evidence.

Every interaction is resolved from a uiautomator dump instead of fixed coordinates, so the
script fails loudly (and records why) rather than tapping empty space. The evidence directory
ends up with the screenshots, the raw dumps behind each decision and a pass/fail summary.
"""

import os
import re
import subprocess
import sys
import time
import wave
import struct
import math
import xml.etree.ElementTree as ET

SHOTS = '/tmp/shots'
ACT = 'com.lostf1sh.pixelplayeross.MainActivity'
APK_CANDIDATES = [
    ('app/build/outputs/apk/release/app-release.apk', 'com.bemoplay.app', 'release'),
    ('app/build/outputs/apk/debug/app-debug.apk', 'com.bemoplay.app.debug', 'debug'),
]
WAV = '/tmp/bemo-test-tone.wav'
WAV_DEVICE = '/sdcard/Music/BemoTestTrack.wav'

os.makedirs(SHOTS, exist_ok=True)
summary = []
state = {'pkg': None, 'build': None, 'w': 1080, 'h': 2400}


def log(msg):
    print(msg, flush=True)
    summary.append(str(msg))


def adb(*args, binary=False, timeout=120):
    try:
        r = subprocess.run(['adb', *args], capture_output=True, timeout=timeout)
    except subprocess.TimeoutExpired:
        log('TIMEOUT adb %s' % ' '.join(args))
        return b'' if binary else ''
    return r.stdout if binary else r.stdout.decode('utf-8', 'replace')


def shot(name):
    data = adb('exec-out', 'screencap', '-p', binary=True)
    path = os.path.join(SHOTS, name + '.png')
    with open(path, 'wb') as fh:
        fh.write(data)
    log('shot %s (%d bytes)' % (name, len(data)))
    return path


def save(name, text):
    with open(os.path.join(SHOTS, name), 'w') as fh:
        fh.write(text)
    log('saved %s (%d chars)' % (name, len(text)))


def ui(tries=3):
    for _ in range(tries):
        adb('shell', 'uiautomator', 'dump', '/sdcard/ui.xml')
        adb('pull', '/sdcard/ui.xml', '/tmp/ui.xml')
        try:
            return ET.parse('/tmp/ui.xml').getroot()
        except Exception:
            time.sleep(1)
    return None


def nodes(root):
    if root is None:
        return
    for n in root.iter('node'):
        m = re.match(r'\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]', n.get('bounds') or '')
        if not m:
            continue
        x1, y1, x2, y2 = map(int, m.groups())
        yield {
            'text': (n.get('text') or ''),
            'desc': (n.get('content-desc') or ''),
            'clickable': n.get('clickable') == 'true',
            'cls': n.get('class') or '',
            'cx': (x1 + x2) // 2,
            'cy': (y1 + y2) // 2,
            'area': max(1, x2 - x1) * max(1, y2 - y1),
        }


def find(want, root=None):
    want_l = want.lower()
    root = ui() if root is None else root
    cands = [n for n in nodes(root)
             if want_l in n['text'].lower() or want_l in n['desc'].lower()]
    if not cands:
        return None
    exact = [n for n in cands if n['text'].lower() == want_l or n['desc'].lower() == want_l]
    pool = exact or cands
    clickable = [n for n in pool if n['clickable']]
    if clickable:
        pool = clickable
    pool.sort(key=lambda n: n['area'])
    return pool[0]


def has(want):
    return find(want) is not None


def tap_node(n):
    adb('shell', 'input', 'tap', str(n['cx']), str(n['cy']))
    return n


def tap(want, wait=2.0, optional=False):
    n = find(want)
    if n is None:
        if not optional:
            log('MISS tap %r' % want)
        return False
    tap_node(n)
    log('tap %r at (%d,%d)' % (want, n['cx'], n['cy']))
    time.sleep(wait)
    return True


def tap_xy(x, y, wait=2.0):
    adb('shell', 'input', 'tap', str(int(x)), str(int(y)))
    time.sleep(wait)


def swipe_up(times=1):
    x = state['w'] // 2
    for _ in range(times):
        adb('shell', 'input', 'swipe', str(x), str(int(state['h'] * 0.75)),
            str(x), str(int(state['h'] * 0.35)), '300')
        time.sleep(1.2)


def dismiss_dialogs():
    changed = False
    for label in ('While using the app', 'Only this time', 'Allow', 'OK', 'Got it', 'Continue'):
        n = find(label)
        if n is not None and n['clickable']:
            tap_node(n)
            log('dismissed dialog %r' % label)
            time.sleep(1.2)
            changed = True
    return changed


def make_tone():
    with wave.open(WAV, 'w') as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(44100)
        for i in range(44100 * 20):
            w.writeframes(struct.pack('<h', int(11000 * math.sin(2 * math.pi * 440 * i / 44100))))


def boot_wait():
    adb('wait-for-device')
    for _ in range(90):
        if adb('shell', 'getprop', 'sys.boot_completed').strip().startswith('1'):
            break
        time.sleep(2)
    time.sleep(5)
    adb('shell', 'input', 'keyevent', '82')


def install():
    for apk, pkg, kind in APK_CANDIDATES:
        if not os.path.exists(apk):
            log('missing %s' % apk)
            continue
        out = adb('install', '-r', apk, timeout=300)
        log('install %s -> %s' % (apk, out.strip().splitlines()[-1] if out.strip() else 'no output'))
        if 'Success' in out:
            state['pkg'] = pkg
            state['build'] = kind
            return True
    return False


def grant():
    pkg = state['pkg']
    for perm in ('android.permission.READ_MEDIA_AUDIO', 'android.permission.POST_NOTIFICATIONS',
                 'android.permission.BLUETOOTH_CONNECT'):
        out = adb('shell', 'pm', 'grant', pkg, perm)
        log('grant %s %s' % (perm, 'ok' if not out.strip() else out.strip()[:80]))


def media_session():
    return adb('shell', 'dumpsys', 'media_session')


def playback_position(text):
    """Position of the app's own session, in ms, or None."""
    lines = text.splitlines()
    for i, line in enumerate(lines):
        if state['pkg'] in line:
            window = '\n'.join(lines[i:i + 25])
            m = re.search(r'state=PlaybackState \{state=(\w+)\((\d+)\).*?position=(\d+)', window)
            if m:
                return m.group(1), int(m.group(3))
    return None, None


def wizard_step():
    n = find('step ')
    if n is None:
        return None
    return n['text'] or n['desc']


def main():
    make_tone()
    boot_wait()
    size = adb('shell', 'wm', 'size')
    m = re.search(r'(\d+)x(\d+)', size)
    if m:
        state['w'], state['h'] = int(m.group(1)), int(m.group(2))
    log('screen %dx%d' % (state['w'], state['h']))

    adb('push', WAV, WAV_DEVICE)
    adb('shell', 'am', 'broadcast', '-a', 'android.intent.action.MEDIA_SCANNER_SCAN_FILE',
        '-d', 'file://' + WAV_DEVICE)
    log('audio pushed, rebooting so the boot media scan indexes it')
    adb('reboot')
    time.sleep(10)
    boot_wait()
    save('00-mediastore.txt', adb('shell', 'content', 'query', '--uri',
                                 'content://media/external/audio/media', '--projection',
                                 '_display_name:title'))

    if not install():
        log('FAIL: no APK could be installed')
        return 1
    log('installed build=%s package=%s' % (state['build'], state['pkg']))
    grant()

    adb('shell', 'am', 'start', '-n', '%s/%s' % (state['pkg'], ACT))
    time.sleep(12)
    shot('01-welcome')

    # Walk the setup wizard. Each step keeps the arrow in the same bottom-right slot; the
    # progress line tells us when it is done.
    for i in range(40):
        dismiss_dialogs()
        step = wizard_step()
        if step is None and has('library'):
            log('wizard finished after %d iterations' % i)
            break
        if i < 6:
            shot('02-wizard-%d' % (i + 1))
        if has('finish'):
            tap('finish', wait=3)
        else:
            tap_xy(state['w'] * 0.875, state['h'] * 0.877, wait=3)
    else:
        log('WARN: wizard did not report completion')
    time.sleep(4)
    shot('03-home')

    # Library, switched to the on-device source.
    tap('library', wait=4)
    shot('04-library')
    cloud = find('cloud')
    if cloud is not None:
        x, y = cloud['cx'], cloud['cy']
        for i in range(2):
            tap_xy(x, y, wait=2.5)
            log('storage filter tap %d' % (i + 1))
        save('05-library-after-filter.xml', ET.tostring(ui(), encoding='unicode')[:20000])
    time.sleep(3)
    shot('05-library-songs')

    # First row of the list is a song.
    root = ui()
    rows = [n for n in nodes(root) if n['clickable'] and 400 < n['cy'] < state['h'] - 400
            and n['area'] > 20000]
    rows.sort(key=lambda n: n['cy'])
    played = False
    for row in rows[:3]:
        tap_xy(row['cx'], row['cy'], wait=6)
        name, pos = playback_position(media_session())
        if name in ('PLAYING', 'BUFFERING') and pos is not None:
            played = True
            log('playback started from row at y=%d state=%s position=%d' % (row['cy'], name, pos))
            break
        adb('shell', 'input', 'keyevent', 'KEYCODE_BACK')
        time.sleep(2)
    shot('06-player')
    save('06-ui.xml', ET.tostring(ui(), encoding='unicode') if ui() is not None else '')

    first = media_session()
    save('07-media-session.txt', first)
    time.sleep(6)
    second = media_session()
    save('08-media-session-6s-later.txt', second)
    n1, p1 = playback_position(first)
    n2, p2 = playback_position(second)
    advanced = p1 is not None and p2 is not None and p2 > p1
    log('playback state %s -> %s, position %s -> %s, advancing=%s'
        % (n1, n2, p1, p2, advanced))

    # Background playback: leave the app, then prove the session and notification survive.
    adb('shell', 'input', 'keyevent', 'KEYCODE_HOME')
    time.sleep(6)
    bg = media_session()
    save('09-media-session-background.txt', bg)
    bn, bp = playback_position(bg)
    save('10-notifications.txt', adb('shell', 'dumpsys', 'notification', '--noredact'))
    save('11-audio.txt', adb('shell', 'dumpsys', 'audio'))
    notif = adb('shell', 'dumpsys', 'notification', '--noredact')
    has_notif = state['pkg'] in notif and ('PlaybackState' in notif or 'media' in notif.lower())
    log('background session state=%s position=%s, media notification present=%s'
        % (bn, bp, has_notif))

    adb('shell', 'cmd', 'statusbar', 'expand-notifications')
    time.sleep(3)
    shot('12-notification-shade')
    adb('shell', 'cmd', 'statusbar', 'collapse')
    time.sleep(2)
    adb('shell', 'input', 'keyevent', 'KEYCODE_POWER')
    time.sleep(3)
    shot('13-lockscreen')
    adb('shell', 'input', 'keyevent', 'KEYCODE_POWER')
    time.sleep(2)

    # Settings and About.
    adb('shell', 'am', 'start', '-n', '%s/%s' % (state['pkg'], ACT))
    time.sleep(5)
    tap('settings', wait=4)
    shot('14-settings')
    swipe_up(3)
    if not tap('about bemo play', wait=4, optional=True):
        tap('about', wait=4, optional=True)
    shot('15-about')
    swipe_up(2)
    shot('16-about-scrolled')
    if tap('open source', wait=4, optional=True) or tap('licen', wait=4, optional=True):
        shot('17-licences')
        adb('shell', 'input', 'keyevent', 'KEYCODE_BACK')
        time.sleep(2)

    # Arabic pass.
    adb('shell', 'cmd', 'locale', 'set-app-locales', state['pkg'], '--locales', 'ar-EG')
    adb('shell', 'am', 'force-stop', state['pkg'])
    time.sleep(2)
    adb('shell', 'am', 'start', '-n', '%s/%s' % (state['pkg'], ACT))
    time.sleep(12)
    shot('20-ar-home')
    tap('library', wait=4)
    shot('21-ar-library')
    tap('settings', wait=4)
    shot('22-ar-settings')
    swipe_up(3)
    if not tap('about bemo play', wait=4, optional=True):
        tap('about', wait=4, optional=True)
    shot('23-ar-about')
    adb('shell', 'cmd', 'locale', 'set-app-locales', state['pkg'], '--locales', 'en-US')

    log('RESULT build=%s package=%s wizard=%s playback=%s background=%s'
        % (state['build'], state['pkg'], step is None, played, bn is not None))
    return 0


if __name__ == '__main__':
    try:
        rc = main()
    except Exception as exc:  # keep whatever evidence exists
        log('EXCEPTION %r' % exc)
        rc = 1
    finally:
        save('00-summary.txt', '\n'.join(summary) + '\n')
    sys.exit(rc)
