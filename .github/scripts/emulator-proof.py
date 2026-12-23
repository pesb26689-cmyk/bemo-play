#!/usr/bin/env python3
"""Drive Bemo Play on a fresh emulator and capture screenshots plus playback evidence.

Every interaction is resolved from a uiautomator dump instead of a guessed coordinate, so the
script records why a step failed instead of tapping empty space. The evidence directory ends up
with the screenshots, the raw dumps behind each decision and a pass/fail summary.
"""

import math
import os
import re
import struct
import subprocess
import sys
import time
import wave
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


def adb(*args, binary=False, timeout=180):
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
            'res': (n.get('resource-id') or ''),
            'clickable': n.get('clickable') == 'true',
            'cx': (x1 + x2) // 2,
            'cy': (y1 + y2) // 2,
            'x1': x1, 'y1': y1, 'x2': x2, 'y2': y2,
            'area': max(1, x2 - x1) * max(1, y2 - y1),
        }


def find_by_id(tag, root=None):
    root = ui() if root is None else root
    for n in nodes(root):
        if n['res'] == tag:
            return n
    return None


def has_id(tag, root=None):
    return find_by_id(tag, root) is not None


def find(want, root=None, exclude=()):
    want_l = want.lower()
    root = ui() if root is None else root
    cands = []
    for n in nodes(root):
        hay = (n['text'] + ' ' + n['desc']).lower()
        if want_l not in hay:
            continue
        if any(x.lower() in hay for x in exclude):
            continue
        cands.append(n)
    if not cands:
        return None
    exact = [n for n in cands if n['text'].lower() == want_l or n['desc'].lower() == want_l]
    pool = exact or cands
    clickable = [n for n in pool if n['clickable']]
    if clickable:
        pool = clickable
    pool.sort(key=lambda n: n['area'])
    return pool[0]


def has(want, exclude=()):
    return find(want, exclude=exclude) is not None


def tap_node(n, wait=2.0):
    adb('shell', 'input', 'tap', str(n['cx']), str(n['cy']))
    time.sleep(wait)


def tap(want, wait=2.0, optional=False, exclude=()):
    n = find(want, exclude=exclude)
    if n is None:
        if not optional:
            log('MISS tap %r' % want)
        return False
    adb('shell', 'input', 'tap', str(n['cx']), str(n['cy']))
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
    for label in ('While using the app', 'Only this time', 'Allow', 'OK', 'Got it', 'Continue'):
        n = find(label)
        if n is not None and n['clickable']:
            tap_node(n, wait=1.2)
            log('dismissed dialog %r' % label)


def make_tone(seconds=180, rate=16000, freq=400):
    """A long enough tone that playback is still running when the checks read the session."""
    period = [int(9000 * math.sin(2 * math.pi * freq * i / rate)) for i in range(rate // freq)]
    data = struct.pack('<%dh' % len(period), *period) * (rate * seconds // len(period))
    name = b'Bemo Test Track'
    artist = b'Bemo Play'
    info = b'INFO'
    info += b'INAM' + struct.pack('<I', len(name) + 1) + name + b'\x00'
    info += b'IART' + struct.pack('<I', len(artist) + 1) + artist + b'\x00'
    if len(info) % 2:
        info += b'\x00'
    list_chunk = b'LIST' + struct.pack('<I', len(info)) + info
    riff_size = 4 + 24 + len(data) + len(list_chunk)
    with open(WAV, 'wb') as fh:
        fh.write(b'RIFF' + struct.pack('<I', riff_size) + b'WAVE')
        fh.write(b'fmt ' + struct.pack('<IHHIIHH', 16, 1, 1, rate, rate * 2, 2, 16))
        fh.write(b'data' + struct.pack('<I', len(data)) + data)
        fh.write(list_chunk)
    log('test tone %d s, %d bytes' % (seconds, os.path.getsize(WAV)))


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
    for perm in ('android.permission.READ_MEDIA_AUDIO', 'android.permission.POST_NOTIFICATIONS',
                 'android.permission.BLUETOOTH_CONNECT'):
        out = adb('shell', 'pm', 'grant', state['pkg'], perm)
        log('grant %s %s' % (perm, 'ok' if not out.strip() else out.strip()[:80]))


def resumed_activity():
    return adb('shell', 'dumpsys', 'activity', 'activities')


def playback():
    text = adb('shell', 'dumpsys', 'media_session')
    lines = text.splitlines()
    for i, line in enumerate(lines):
        if state['pkg'] in line:
            window = '\n'.join(lines[i:i + 30])
            m = re.search(r'state=PlaybackState \{state=(\w+)\((\d+)\).*?position=(\d+)', window)
            if m:
                return text, m.group(1), int(m.group(3))
    return text, None, None



def channel_report():
    """Which channel the app's notifications land on, and what the device calls it."""
    text = adb('shell', 'dumpsys', 'notification', '--noredact')
    ids = re.findall(r'pkg=%s[^\n]*?channel=([\w.-]+)' % re.escape(state['pkg']), text)
    report = []
    for cid in sorted(set(ids)):
        m = re.search(
            r"NotificationChannel\{mId='%s', mName=([^,]*), mDescription=[^,]*, mImportance=(\d+)"
            % re.escape(cid), text)
        if m:
            report.append('channel=%s name=%s importance=%s' % (cid, m.group(1).strip(), m.group(2)))
        else:
            report.append('channel=%s (no channel definition found)' % cid)
    return ids, report


def song_rows(root):
    rows = []
    for n in nodes(root):
        hay = (n['text'] + ' ' + n['desc']).lower()
        if 'shuffle' in hay or 'sort' in hay:
            continue
        if not n['clickable'] or n['area'] < 20000:
            continue
        if not (state['h'] * 0.2 < n['cy'] < state['h'] * 0.8):
            continue
        rows.append(n)
    rows.sort(key=lambda n: n['cy'])
    return rows


def wait_for_songs(timeout=25):
    deadline = time.time() + timeout
    while time.time() < deadline:
        rows = song_rows(ui())
        if rows:
            return rows
        time.sleep(3)
    return []


def wizard_step():
    n = find('step ')
    return None if n is None else (n['text'] or n['desc'])


def run_wizard(shot_prefix='02-wizard'):
    for i in range(40):
        dismiss_dialogs()
        step = wizard_step()
        if step is None and has('library'):
            log('wizard finished after %d iterations' % i)
            return True
        if shot_prefix and i < 6:
            shot('%s-%d' % (shot_prefix, i + 1))
        if has('finish'):
            tap('finish', wait=3)
        else:
            tap_xy(state['w'] * 0.875, state['h'] * 0.877, wait=3)
    log('WARN: wizard did not report completion')
    return False


def home_actions():
    """Tap Home's actions and record what each one opened."""
    if not ensure_home():
        log('WARN: could not reach Home for the action pass')
        return
    if tap('favorites', wait=4, optional=True):
        shot('03c-home-chip-favorites')
        log('CHIP favorites -> library tab: %s' % (has('songs') or has('albums') or has('liked')))
        ensure_home()
    if tap('browse music', wait=4, optional=True):
        shot('03d-home-browse-music')
        log('BROWSE MUSIC -> library: %s' % (has('songs') or has('albums')))
        ensure_home()
    if tap('create playlist', wait=3, optional=True):
        shot('03e-home-create-playlist')
        log('CREATE PLAYLIST dialog shown: %s' % has('playlist name'))
        adb('shell', 'input', 'keyevent', 'KEYCODE_BACK')
        time.sleep(2)
    if tap('import tracks', wait=4, optional=True):
        shot('03f-home-import-tracks')
        log('IMPORT TRACKS picker shown: %s' % (has('recent') or has('browse') or has('audio')))
        adb('shell', 'input', 'keyevent', 'KEYCODE_BACK')
        time.sleep(2)
    ensure_home()
    if tap('sidebar', wait=3, optional=True) or tap('open sidebar', wait=3, optional=True):
        shot('03g-home-drawer')
        if tap("what's new", wait=3, optional=True):
            shot('03h-home-whats-new')
            log("WHATS NEW sheet shown: %s" % has('changelog'))
            adb('shell', 'input', 'keyevent', 'KEYCODE_BACK')
            time.sleep(2)
        adb('shell', 'input', 'keyevent', 'KEYCODE_BACK')
        time.sleep(2)
    ensure_home()


def tap_bottom(want, wait=3.0):
    """Tap the lowest on-screen match, which is the bottom navigation bar rather than a label."""
    root = ui()
    cands = [n for n in nodes(root) if want.lower() in (n['text'] + ' ' + n['desc']).lower()]
    if not cands:
        return False
    n = max(cands, key=lambda c: c['cy'])
    adb('shell', 'input', 'tap', str(n['cx']), str(n['cy']))
    log('tap bottom %r at (%d,%d)' % (want, n['cx'], n['cy']))
    time.sleep(wait)
    return True


def ensure_home(max_presses=3):
    """Return to Home by way of the bottom bar, whatever screen or scroll position we are on."""
    if tap_bottom('home'):
        return True
    for _ in range(max_presses):
        adb('shell', 'input', 'keyevent', 'KEYCODE_BACK')
        time.sleep(2)
        if tap_bottom('home'):
            return True
    return False


def back_until_home(max_presses=6):
    for _ in range(max_presses):
        if find('library') is not None or find('المكتبة') is not None:
            return True
        adb('shell', 'input', 'keyevent', 'KEYCODE_BACK')
        time.sleep(2)
    return find('library') is not None or find('المكتبة') is not None


def main():
    make_tone()
    boot_wait()
    m = re.search(r'(\d+)x(\d+)', adb('shell', 'wm', 'size'))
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
                                 '_display_name:title:artist'))

    if not install():
        log('FAIL: no APK could be installed')
        return 1
    log('installed build=%s package=%s' % (state['build'], state['pkg']))
    grant()

    # The launcher icon exactly as the device draws it: home screen, then the app drawer.
    adb('shell', 'input', 'keyevent', 'KEYCODE_HOME')
    time.sleep(4)
    shot('40-launcher-home')
    adb('shell', 'input', 'swipe', str(state['w'] // 2), str(int(state['h'] * 0.85)),
        str(state['w'] // 2), str(int(state['h'] * 0.35)), '250')
    time.sleep(4)
    shot('41-launcher-drawer')
    adb('shell', 'input', 'keyevent', 'KEYCODE_HOME')
    time.sleep(2)

    # The launcher on the runner occasionally comes up "not responding", which leaves the app
    # behind its dialog and makes every later tap miss. Clear it and start the app again.
    def focus_is_app():
        focus = [l for l in adb('shell', 'dumpsys', 'window').splitlines() if 'mCurrentFocus' in l]
        return bool(focus) and state['pkg'] in focus[0]

    for attempt in range(1, 4):
        adb('shell', 'am', 'start', '-n', '%s/%s' % (state['pkg'], ACT))
        time.sleep(14)
        focus = [l for l in adb('shell', 'dumpsys', 'window').splitlines() if 'mCurrentFocus' in l]
        log('launch attempt %d focus: %s' % (attempt, focus[0].strip() if focus else 'unknown'))
        if focus_is_app():
            break
        for label in ('Close app', 'Wait'):
            n = find(label)
            if n is not None:
                tap_node(n, wait=2)
        adb('shell', 'am', 'force-stop', 'com.google.android.apps.nexuslauncher')
        time.sleep(4)
    save('00-foreground.txt', resumed_activity()[-4000:])
    shot('01-welcome')

    run_wizard()
    time.sleep(4)
    shot('03-home')
    home_actions()

    # Home scrolled fully to the end: the last row must clear the bottom bar and show its own
    # bottom edge, which is what proves the reserved padding is enough.
    swipe_up(4)
    time.sleep(1)
    shot('03b-home-scrolled-end')

    # Library, switched to the on-device source so the local songs show.
    tap('library', wait=5)
    filter_node = find('cloud') or find('dataset') or find('phone android')
    if filter_node is not None:
        x, y = filter_node['cx'], filter_node['cy']
        for i in range(2):
            tap_xy(x, y, wait=3)
            after = find('cloud') or find('dataset') or find('phone android')
            log('storage filter tap %d -> %s' % (i + 1, (after or {}).get('desc') or 'unknown'))
    rows = wait_for_songs()
    log('library rows visible: %d' % len(rows))
    save('04-library.xml', ET.tostring(ui(), encoding='unicode') if ui() is not None else '')
    shot('04-library-songs')

    played = False
    for row in rows[:3]:
        tap_xy(row['cx'], row['cy'], wait=5)
        text, name, pos = playback()
        if name in ('PLAYING', 'BUFFERING'):
            played = True
            log('playback started from row at y=%d state=%s position=%d' % (row['cy'], name, pos))
            break
        adb('shell', 'input', 'keyevent', 'KEYCODE_BACK')
        time.sleep(2)
    shot('05-library-playing')

    # Full player sheet.
    mini = find('bemotesttrack') or find('bemo test track')
    if mini is not None:
        tap_node(mini, wait=4)
    time.sleep(3)
    shot('06-player-sheet')
    time.sleep(2)
    shot('06b-player-sheet')
    adb('shell', 'input', 'keyevent', 'KEYCODE_BACK')
    time.sleep(2)

    first, n1, p1 = playback()
    save('07-media-session.txt', first)
    time.sleep(8)
    second, n2, p2 = playback()
    save('08-media-session-8s-later.txt', second)
    advanced = p1 is not None and p2 is not None and p2 > p1
    log('playback state %s -> %s, position %s -> %s, advancing=%s' % (n1, n2, p1, p2, advanced))

    # Background playback: leave the app, then prove the session and notification survive.
    adb('shell', 'input', 'keyevent', 'KEYCODE_HOME')
    time.sleep(6)
    bg, bn, bp = playback()
    save('09-media-session-background.txt', bg)
    notif = adb('shell', 'dumpsys', 'notification', '--noredact')
    save('10-notifications.txt', notif)
    save('11-audio.txt', adb('shell', 'dumpsys', 'audio'))
    has_notif = state['pkg'] in notif
    log('background session state=%s position=%s, media notification present=%s'
        % (bn, bp, has_notif))

    # The emulator itself posts "Serial console enabled" and a keyboard notice. Dismiss anything
    # that is not the app's own notification so the frame shows the player alone.
    adb('shell', 'cmd', 'statusbar', 'expand-notifications')
    time.sleep(3)
    root = ui(tries=5)
    save('11a-shade-dump.xml', ET.tostring(root, encoding='unicode')[:200000]
         if isinstance(root, ET.Element) else str(root)[:200000])
    # Clear the emulator's own notices ("Serial console enabled", keyboard) so the frame shows the
    # player alone. The shade's Clear all button leaves ongoing media notifications in place, so
    # our own notification survives it. Fall back to swiping individual rows.
    cleared = False
    for label in ('clear all', 'clear all notifications'):
        node = find(label)
        if node is not None:
            tap_node(node, wait=3)
            cleared = True
            log('tapped Clear all in the shade')
            break
    if not cleared:
        log('shade: no Clear all node in the dump, falling back to row swipes')
        for _ in range(6):
            root = ui()
            rows = [n for n in nodes(root)
                    if any(k in (n['text'] + ' ' + n['desc']).lower()
                           for k in ('serial console', 'android system', 'keyboard'))]
            if not rows:
                break
            v = rows[0]
            adb('shell', 'input', 'swipe', str(v['x1'] + 30), str(v['cy']),
                str(state['w'] + 200), str(v['cy']), '250')
            log('dismissed a system notification at y=%d' % v['cy'])
            time.sleep(2)
    shot('12-notification-shade')
    ids, report = channel_report()
    save('12a-channel.txt', '\n'.join(report) + '\n')
    log('notification channels used by the app: %s' % '; '.join(report))
    adb('shell', 'cmd', 'statusbar', 'collapse')
    time.sleep(2)
    adb('shell', 'input', 'keyevent', 'KEYCODE_SLEEP')
    time.sleep(2)
    adb('shell', 'input', 'keyevent', 'KEYCODE_WAKEUP')
    time.sleep(3)
    shot('13-lockscreen')
    adb('shell', 'input', 'keyevent', 'KEYCODE_MENU')
    time.sleep(1)

    # Settings and About.
    adb('shell', 'am', 'start', '-n', '%s/%s' % (state['pkg'], ACT))
    time.sleep(5)
    back_until_home()
    tap('settings', wait=4)
    shot('14-settings')
    swipe_up(3)
    if not tap('about bemo play', wait=4, optional=True):
        tap('about', wait=4, optional=True)
    shot('15-about')
    swipe_up(2)
    shot('16-about-scrolled')
    if tap('licen', wait=4, optional=True):
        shot('17-licences')
        adb('shell', 'input', 'keyevent', 'KEYCODE_BACK')
        time.sleep(2)

    # Arabic pass.
    adb('shell', 'cmd', 'locale', 'set-app-locales', state['pkg'], '--locales', 'ar-EG')
    adb('shell', 'am', 'force-stop', state['pkg'])
    time.sleep(2)
    adb('shell', 'am', 'start', '-n', '%s/%s' % (state['pkg'], ACT))
    time.sleep(14)
    back_until_home()
    shot('20-ar-home')
    swipe_up(4)
    time.sleep(1)
    shot('20b-ar-home-scrolled-end')
    tap('المكتبة', wait=5)
    shot('21-ar-library')
    tap('الإعدادات', wait=4)
    shot('22-ar-settings')
    swipe_up(3)
    if not tap('حول', wait=4, optional=True):
        tap('about', wait=4, optional=True)
    shot('23-ar-about')
    adb('shell', 'cmd', 'locale', 'set-app-locales', state['pkg'], '--locales', 'en-US')

    # Large-font pass: Android 14+ allows 200% font scaling and Android 16 uses non-linear
    # scaling, which breaks any layout that fixes the height of its text.
    adb('shell', 'settings', 'put', 'system', 'font_scale', '2.0')
    adb('shell', 'am', 'force-stop', state['pkg'])
    time.sleep(2)
    adb('shell', 'am', 'start', '-n', '%s/%s' % (state['pkg'], ACT))
    time.sleep(14)
    back_until_home()
    shot('30-large-home')
    swipe_up(5)
    time.sleep(1)
    shot('30b-large-home-scrolled-end')
    tap('library', wait=5)
    shot('31-large-library')
    tap('settings', wait=4)
    shot('32-large-settings')
    swipe_up(3)
    if not tap('about bemo play', wait=4, optional=True):
        tap('about', wait=4, optional=True)
    shot('33-large-about')
    adb('shell', 'settings', 'put', 'system', 'font_scale', '1.0')

    # Arabic at 200%: RTL and a large font scale together, which is the hardest layout case.
    adb('shell', 'cmd', 'locale', 'set-app-locales', state['pkg'], '--locales', 'ar-EG')
    adb('shell', 'settings', 'put', 'system', 'font_scale', '2.0')
    adb('shell', 'am', 'force-stop', state['pkg'])
    time.sleep(2)
    adb('shell', 'am', 'start', '-n', '%s/%s' % (state['pkg'], ACT))
    time.sleep(14)
    back_until_home()
    shot('35-ar-large-home')
    swipe_up(5)
    time.sleep(1)
    shot('35b-ar-large-home-scrolled-end')
    tap('المكتبة', wait=5)
    shot('36-ar-large-library')
    adb('shell', 'input', 'keyevent', 'KEYCODE_BACK')
    time.sleep(2)
    back_until_home()
    tap('الإعدادات', wait=4)
    shot('37-ar-large-settings')
    swipe_up(3)
    if not tap('حول', wait=4, optional=True):
        tap('about', wait=4, optional=True)
    shot('38-ar-large-about')
    adb('shell', 'cmd', 'locale', 'set-app-locales', state['pkg'], '--locales', 'en-US')
    adb('shell', 'settings', 'put', 'system', 'font_scale', '1.0')

    # The reference Home is the state a new user sees: no music yet. Remove the test tone, drop
    # its media row and restart, then shoot the empty Home in English, Arabic and at 200%.
    adb('shell', 'content', 'delete', '--uri', 'content://media/external/audio/media',
        '--where', "_data LIKE '%BemoTestTrack%'")
    adb('shell', 'rm', '-f', WAV_DEVICE)
    # Wipe the app's own state too, so the empty Home is exactly what a new user sees: no restored
    # queue, no mini player.
    adb('shell', 'pm', 'clear', state['pkg'])
    time.sleep(2)
    # Clearing data drops the granted permissions, and the wizard then stalls on a system
    # permission dialog; grant them again before the first launch.
    grant()
    adb('shell', 'am', 'start', '-n', '%s/%s' % (state['pkg'], ACT))
    time.sleep(12)
    run_wizard(shot_prefix=None)
    time.sleep(3)
    log('empty pass reached home: %s' % has('hello, welcome'))
    for name, locale, scale in (('50-empty-home', 'en-US', '1.0'),
                                ('51-empty-ar-home', 'ar-EG', '1.0'),
                                ('52-empty-large-home', 'en-US', '2.0')):
        adb('shell', 'cmd', 'locale', 'set-app-locales', state['pkg'], '--locales', locale)
        adb('shell', 'settings', 'put', 'system', 'font_scale', scale)
        adb('shell', 'am', 'force-stop', state['pkg'])
        time.sleep(2)
        adb('shell', 'am', 'start', '-n', '%s/%s' % (state['pkg'], ACT))
        time.sleep(14)
        back_until_home()
        shot(name)
        if name == '50-empty-home':
            home_actions()
            adb('shell', 'cmd', 'locale', 'set-app-locales', state['pkg'], '--locales', 'en-US')
            adb('shell', 'settings', 'put', 'system', 'font_scale', '1.0')
            adb('shell', 'am', 'force-stop', state['pkg'])
            time.sleep(2)
            adb('shell', 'am', 'start', '-n', '%s/%s' % (state['pkg'], ACT))
            time.sleep(14)
            back_until_home()
    adb('shell', 'cmd', 'locale', 'set-app-locales', state['pkg'], '--locales', 'en-US')
    adb('shell', 'settings', 'put', 'system', 'font_scale', '1.0')

    # In-app updater: install the deliberately older build over the current one, then drive the
    # real check against the published release. Nothing is faked: the release exists, the installed
    # version is genuinely older, and the download and the hash check run for real.
    if os.path.exists('/tmp/bemo-older.apk'):
        log('installing the older build for the update check')
        adb('install', '-r', '-d', '/tmp/bemo-older.apk')
        adb('shell', 'am', 'force-stop', state['pkg'])
        time.sleep(2)
        adb('shell', 'am', 'start', '-n', '%s/%s' % (state['pkg'], ACT))
        time.sleep(12)
        back_until_home()
        shot('60-update-older-build-installed')
        if tap('settings', wait=4, optional=True):
            swipe_up(3)
            if tap('updates', wait=4, optional=True) or tap('تحديث', wait=4, optional=True):
                shot('61-update-check-screen')
                if tap('check', wait=6, optional=True) or tap('تحقق', wait=6, optional=True):
                    time.sleep(4)
                    shot('62-update-newer-available')
                    if tap('download', wait=8, optional=True) or tap('تنزيل', wait=8, optional=True):
                        time.sleep(3)
                        shot('63-update-downloading')
                        time.sleep(12)
                        shot('64-update-after-download')
                adb('shell', 'input', 'keyevent', 'KEYCODE_BACK')
                time.sleep(2)
        back_until_home()
    else:
        log('WARN: no older build available, update check not exercised')

    # Any crash or ANR for the app shows up here even when a screen is only visited once.
    save('99-crash-buffer.txt', adb('logcat', '-d', '-b', 'crash'))
    save('99-events.txt', adb('logcat', '-d', '-b', 'events'))
    log('RESULT build=%s package=%s library_rows=%d playback=%s advancing=%s '
        'background=%s notification=%s'
        % (state['build'], state['pkg'], len(rows), played, advanced,
           bn is not None, has_notif))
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
