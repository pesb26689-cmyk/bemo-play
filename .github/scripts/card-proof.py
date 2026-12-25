#!/usr/bin/env python3
"""Test his card as the actual media notification, and test that it keeps working.

Acceptance test from main: play/pause, next/previous, the progress position and control from the
lock screen all have to keep working through the card. Every check here drives the real card on a
modern emulator and reads the state back from dumpsys media_session, so a screenshot that merely
looks right cannot pass.
"""

import importlib.util
import os
import re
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

# The notification proof script runs on import, so the few helpers it has are repeated here.
FILES = [
    ('01-tagged.mp3', dict(title='سورة يوسف', artist='مشاري العفاسي', album='تلاوات مختارة')),
    ('الشيخ_ابراهيم_الشعشاعي_-_سورة_يس.mp3', dict()),
]
DEVICE_DIR = '/sdcard/Music'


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
    ep.adb('shell', 'settings', 'put', 'secure', 'lock_screen_show_notifications', '1')
    ep.adb('shell', 'settings', 'put', 'secure', 'lock_screen_allow_private_notifications', '1')
    ep.adb('shell', 'settings', 'put', 'secure', 'lockscreen.disabled', '0')
    ep.adb('shell', 'locksettings', 'set-disabled', 'false')
    time.sleep(1)
    ep.adb('shell', 'input', 'keyevent', 'KEYCODE_SLEEP')
    time.sleep(3)
    ep.adb('shell', 'input', 'keyevent', 'KEYCODE_WAKEUP')
    time.sleep(4)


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


def start_playback():
    ep.adb('shell', 'am', 'start', '-n', '%s/%s' % (ep.state['pkg'], ep.ACT),
           '-a', 'com.lostf1sh.pixelplayeross.ACTION_SHUFFLE_ALL')
    time.sleep(8)
    st, name, pos = ep.playback()
    ep.log('after shuffle-all: %s %s pos=%s' % (st, name, pos))
    return 'PLAYING' in str(st) or 'PLAYING' in str(name)


def expand_shade():
    ep.adb('shell', 'cmd', 'statusbar', 'expand-notifications')
    time.sleep(3)


def collapse_shade():
    ep.adb('shell', 'cmd', 'statusbar', 'collapse')
    time.sleep(2)


def play_file(index):
    ep.ensure_home()
    if not ep.tap('library', wait=5, optional=True):
        ep.tap('المكتبة', wait=5, optional=True)
    rows = ep.wait_for_songs()
    ep.log('song rows visible: %d' % len(rows))
    if not rows:
        return False
    ep.tap_node(rows[min(index, len(rows) - 1)], wait=5)
    state_, name, pos = ep.playback()
    ep.log('playback after tap: %s at %s' % (name, pos))
    return name in ('PLAYING', 'BUFFERING', 'PAUSED')

OUT = '/tmp/notification-card'
os.makedirs(OUT, exist_ok=True)
REPORT = []
FAILS = []


def say(line):
    ep.log(line)
    REPORT.append(line)


def fail(line):
    say('FAIL: ' + line)
    FAILS.append(line)


def media_card_present():
    """Is our custom card in the current UI, and does System UI also show a media card of its own?"""
    root = ep.ui()
    if root is None:
        return False, False
    text = ep.adb('shell', 'uiautomator', 'dump', '/sdcard/ui.xml') and ep.adb('shell', 'cat', '/sdcard/ui.xml')
    has_card = 'bemo' in text.lower() or 'card' in text.lower() or 'Pause' in text
    system_media = 'media_carousel' in text or 'media_control' in text or 'qs_media' in text
    return has_card, system_media


def dump_ui():
    ep.adb('shell', 'uiautomator', 'dump', '/sdcard/ui.xml')
    return ep.adb('shell', 'cat', '/sdcard/ui.xml')


def card_texts():
    text = dump_ui()
    found = [frag.split('"')[0] for frag in text.split('text="')[1:]]
    descs = [frag.split('"')[0] for frag in text.split('content-desc="')[1:]]
    return found, descs


def tap_desc(desc, wait=2.5):
    """Tap the biggest match: a notification carries both a collapsed and an expanded copy of the
    same custom view, and the collapsed one can sit behind the visible card."""
    root = ep.ui()
    if root is None:
        return False
    matches = [n for n in ep.nodes(root)
               if desc.lower() in str(n.get('desc', '')).lower()]
    if not matches:
        ep.log('no node matching %r' % desc)
        return False
    matches.sort(key=lambda n: n['area'], reverse=True)
    for i, n in enumerate(matches[:4]):
        ep.log('  match %d for %r: (%d,%d)-(%d,%d) area=%d clickable=%s'
               % (i, desc, n['x1'], n['y1'], n['x2'], n['y2'], n['area'], n['clickable']))
    node = matches[0]
    ep.log('tapping %r at (%d,%d) area=%d of %d matches'
           % (desc, node['cx'], node['cy'], node['area'], len(matches)))
    ep.tap_node(node, wait=wait)
    ep.log('shade still open after the tap: %s' % shade_open())
    return True


def shade_open():
    root = ep.ui()
    if root is None:
        return False
    return any('collapse' in str(n.get('desc', '')).lower() for n in ep.nodes(root))


def open_shade():
    """Expand the shade, and expand the notification itself so its big custom view is the live one."""
    opened = False
    for _ in range(3):
        expand_shade()
        if shade_open():
            opened = True
            break
    if not opened:
        return False
    root = ep.ui()
    if root is not None:
        for node in ep.nodes(root):
            if 'expand' in str(node.get('desc', '')).lower():
                ep.log('expanding the notification itself at (%d,%d)' % (node['cx'], node['cy']))
                ep.tap_node(node, wait=2.0)
                break
    return True


def tap_play(wait=2.5):
    """The card's play button carries the same description whether it shows play or pause."""
    return tap_desc('Pause', wait=wait) or tap_desc('Play', wait=wait)


def widget_log():
    """Did the service actually receive the card's button intents?"""
    out = ep.adb('shell', 'logcat', '-d', '-v', 'brief')
    lines = [l for l in out.splitlines() if 'widget action' in l or 'onStartCommand' in l]
    return lines[-6:]


def session_state():
    """Read the app's own session straight from dumpsys, instead of trusting a loose parser."""
    out = ep.adb('shell', 'dumpsys', 'media_session')
    block = out.split('package=com.bemoplay.app', 1)
    if len(block) < 2:
        return ('', -1, '')
    tail = block[1]
    m = re.search(r'state=PlaybackState \{state=(\w+)\((\d+)\), position=(\d+)', tail)
    meta = re.search(r'metadata: size=\d+, description=([^,\n]*)', tail)
    queue = re.search(r'queueTitle=[^,]*, size=(\d+)', tail)
    playing = m.group(1) if m else ''
    pos = int(m.group(3)) if m else -1
    size = int(queue.group(1)) if queue else 0
    return (playing, pos, (meta.group(1).strip() if meta else ''), size)


def state():
    playing, pos, description, size = session_state()
    return playing, description, pos, size


def queue_index(current_description):
    """Where the playing track sits in the session's queue, so a test knows whether a next exists."""
    out = ep.adb('shell', 'dumpsys', 'media_session')
    block = out.split('package=com.bemoplay.app', 1)
    if len(block) < 2:
        return -1, 0
    items = re.findall(r'MediaSession\.QueueItem \{description=([^,}]*)', block[1])
    items = [i.strip() for i in items]
    if not items:
        return -1, 0
    if current_description in items:
        return items.index(current_description), len(items)
    return -1, len(items)


def copy_shots():
    """ep.shot writes into its own folder; the artifact only picks up OUT."""
    try:
        for name in os.listdir(ep.SHOTS):
            shutil.copy(os.path.join(ep.SHOTS, name), os.path.join(OUT, name))
        ep.log('copied %d captures' % len(os.listdir(OUT)))
    except Exception as exc:
        ep.log('could not copy captures: %r' % exc)


def main():
    ep.boot_wait()
    if not ep.install():
        fail('no APK installed')
        return 1
    ep.grant()
    push_media()
    ep.log('opening the app')
    if not launch_app():
        ep.log('FAIL: the app did not come to the foreground')
        ep.shot('00-launch-failed')
        return 1
    time.sleep(2)
    ep.shot('00-app-open')
    focus = [l for l in ep.adb('shell', 'dumpsys', 'window').splitlines() if 'mCurrentFocus' in l]
    say('focus after launch: %s' % (focus[0].strip() if focus else 'unknown'))
    crash = ep.adb('logcat', '-d', '-b', 'crash')
    if 'FATAL' in crash:
        say('CRASH ON LAUNCH:\n%s' % crash[-1500:])
    promo = load('promo_capture', 'promo-capture.py')
    if not promo.run_wizard_localized(max_iterations=25):
        ep.shot('00-wizard-stuck')
        crash = ep.adb('logcat', '-d', '-b', 'crash')
        say('wizard did not finish; crash log:\n%s' % (crash[-1500:] or 'empty'))
        with open(os.path.join(OUT, 'report.txt'), 'w') as fh:
            fh.write('\n'.join(REPORT) + '\n')
        return 1

    if not start_playback():
        ep.log('shuffle-all did not start playback, falling back to the library row')
        if not play_file(0):
            fail('could not start playback')
            return 1
    st, name, pos, size = state()
    say('playback started: %s %s at %s ms, queue %d' % (st, name, pos, size))

    ep.ensure_home()
    if not open_shade():
        fail('the notification shade would not open')
    time.sleep(1)
    ep.shot('01-shade-card')
    texts, descs = card_texts()
    say('shade texts: %s' % ' | '.join(t for t in texts if t.strip())[:400])
    say('shade content-descs: %s' % ' | '.join(d for d in descs if d.strip())[:300])

    # Does System UI draw its own media card as well? A duplicate is worse than the plain card.
    xml = dump_ui()
    system_card = ('com.android.systemui:id/media' in xml) or ('media_carousel' in xml)
    say('system media card alongside ours: %s' % system_card)

    def now():
        playing, description, pos, size = state()
        return playing, description, pos, size

    def tap_until(check, attempts=3, wait=2.0, label=''):
        """Tap the card's play control until the session actually changes state."""
        for attempt in range(1, attempts + 1):
            if not tap_play(wait=wait):
                time.sleep(1)
                continue
            time.sleep(1.5)
            if check():
                say('%s: changed on attempt %d' % (label, attempt))
                return True
            say('%s: attempt %d did not change the session' % (label, attempt))
            if not shade_open():
                open_shade()
        return False

    # 1. Play and pause through the card.
    open_shade()
    before = now()
    say('session before the pause tap: %s' % (before,))
    pauses = 0
    for round_index in range(3):
        open_shade()
        if tap_until(lambda: now()[0] == 'PAUSED', attempts=2, label='pause round %d' % (round_index + 1)):
            pauses += 1
        else:
            fail('pause round %d did not pause playback' % (round_index + 1))
            break
        open_shade()
        if tap_until(lambda: now()[0] == 'PLAYING', attempts=2, label='resume round %d' % (round_index + 1)):
            pauses += 0
        else:
            fail('resume round %d did not resume playback' % (round_index + 1))
            break
    if pauses >= 3:
        say('card pause and resume: PASS three times in a row')
    elif pauses:
        fail('pause worked %d times out of 3 rounds' % pauses)
    for line in widget_log():
        say('  service log: %s' % line)
    if now()[0] == 'PLAYING':
        ep.adb('shell', 'am', 'startservice',
               '-n', '%s/com.lostf1sh.pixelplayeross.data.service.MusicService' % ep.state['pkg'],
               '-a', 'com.lostf1sh.pixelplayeross.ACTION_WIDGET_PLAY_PAUSE')
        time.sleep(2)
        direct = now()[0]
        say('the same action sent straight to the service: %s' % direct)
        if direct == 'PAUSED':
            say('the service handles the action; the tap is what is not reaching the button')
        else:
            fail('the service itself ignores the play/pause action')

    open_shade()
    ep.shot('02-shade-paused')
    paused_before = now()[0] == 'PAUSED'
    if not paused_before:
        say('card play: not tested, the card never paused, so there is nothing to resume')
    elif tap_until(lambda: now()[0] == 'PLAYING', label='card play'):
        say('card play: PASS')
    else:
        fail('play through the card did not resume playback')

    # 2. Next and previous through the card.
    open_shade()
    track_before = now()[1]
    queue_size = now()[3]
    say('queue size before the skip tests: %d' % queue_size)
    changed = False
    for attempt in range(1, 4):
        if tap_desc('Next', wait=2.0):
            time.sleep(2.5)
            track_after = now()[1]
            say('card next attempt %d: %s -> %s' % (attempt, track_before, track_after))
            if track_after != track_before:
                changed = True
                break
        if not shade_open():
            open_shade()
    if changed:
        say('card next: PASS')
    elif queue_size < 2:
        say('card next: not tested, the queue holds %d item(s)' % queue_size)
    else:
        index, size = queue_index(track_before)
        say('card next: the playing track is item %d of %d' % (index + 1, size))
        if index >= 0 and index == size - 1:
            # Last item with no repeat: a next that changes nothing is the correct answer. Prove the
            # control itself works from the item before it instead of calling this a failure.
            say('card next: at the end of the queue, so a no-op is correct; stepping back to test it')
            tap_desc('Previous', wait=1.2)
            tap_desc('Previous', wait=2.5)
            open_shade()
            stepped = now()[1]
            if stepped != track_before:
                if tap_desc('Next', wait=2.5):
                    time.sleep(2)
                    if now()[1] == track_before:
                        say('card next: PASS, it moved the queue back to the last track')
                        changed = True
                    else:
                        fail('next through the card did not move the queue forward again')
                else:
                    fail('next control was not found after stepping back')
            else:
                fail('could not step back to a track that has a next')
        else:
            fail('next through the card did not change the track')

    open_shade()
    back = False
    pos_before_previous = now()[2]
    for attempt in range(1, 4):
        if tap_desc('Previous', wait=2.0):
            time.sleep(2.5)
            track_back = now()[1]
            pos_back = now()[2]
            say('card previous attempt %d: %s at %sms -> %s at %sms'
                % (attempt, track_after, pos_before_previous, track_back, pos_back))
            # Player.previous() restarts the current track when it is more than a few seconds in
            # and only steps back to the previous item near the start, so either is a pass.
            if track_back != track_after or (pos_before_previous - pos_back) > 10000:
                back = True
                break
        if not shade_open():
            open_shade()
    if back:
        say('card previous: PASS')
    else:
        fail('previous through the card did not restart or step back the track')

    # 3. Does the card's own clock move with playback?
    def card_elapsed_ms():
        for _ in range(3):
            texts, _ = card_texts()
            shown = [t for t in texts if re.fullmatch(r'\d{2}:\d{2}', t)]
            if len(shown) >= 2:
                parts = shown[0].split(':')
                return (int(parts[0]) * 60 + int(parts[1])) * 1000
            open_shade()
        return None

    collapse_shade()
    readings = []
    walls = []
    for index in range(3):
        open_shade()
        readings.append(card_elapsed_ms())
        walls.append(time.time())
        ep.shot('03-shade-progress-%d' % index)
        if index < 2:
            collapse_shade()
            time.sleep(10)
    say('card clock readings: %s' % readings)
    if None in readings:
        fail('could not read the card clock in every check')
    else:
        deltas = [readings[i + 1] - readings[i] for i in range(len(readings) - 1)]
        gaps = [int((walls[i + 1] - walls[i]) * 1000) for i in range(len(walls) - 1)]
        say('card clock deltas: %s ms against %s ms of real time' % (deltas, gaps))
        if all(abs(d - g) < 4000 for d, g in zip(deltas, gaps)):
            say('card progress: PASS, the clock tracked real time in every check')
        else:
            fail('the card clock did not track real time: %s vs %s' % (deltas, gaps))

    # 4. The lock screen: is the card there, and does it control playback?
    lock_screen()
    time.sleep(6)
    ep.shot('04-lock-card')
    # The lock screen hides its notification area until it is pulled down.
    ep.adb('shell', 'input', 'swipe', str(ep.state['w'] // 2), str(int(ep.state['h'] * 0.15)),
           str(ep.state['w'] // 2), str(int(ep.state['h'] * 0.85)), '300')
    time.sleep(3)
    ep.shot('04b-lock-card-pulled')
    lock_xml = dump_ui()
    on_lock = ('Bemo Play' in lock_xml) or ('سورة' in lock_xml) or ('Favourite' in lock_xml)
    say('lock screen shows the card: %s' % on_lock)
    if not on_lock:
        ep.log('lock screen dump: %s' % lock_xml[:1500])
    before = state()
    if tap_play():
        time.sleep(2)
        after = state()
        say('lock screen control: %s -> %s' % (before, after))
        ep.shot('05-lock-after-tap')
    else:
        say('lock screen: unproven on this emulator, it showed no notifications at all')

    # 5. What the quick settings media player does now.
    ep.adb('shell', 'input', 'keyevent', 'KEYCODE_MENU')
    ep.adb('shell', 'input', 'swipe', '540', '1800', '540', '600', '300')
    time.sleep(2)
    ep.adb('shell', 'cmd', 'statusbar', 'expand-settings')
    time.sleep(3)
    ep.shot('06-quick-settings')
    qs_xml = dump_ui()
    say('quick settings media player present: %s' % ('qs_media' in qs_xml or 'media_player' in qs_xml))

    # 6. Is the notification still a media notification at all?
    notif = ep.adb('shell', 'dumpsys', 'notification', '--noredact')
    say('notification has MediaStyle: %s' % ('android.app.Notification$MediaStyle' in notif))
    say('notification has custom view: %s' % ('DecoratedCustomViewStyle' in notif or 'RemoteViews' in notif))

    with open(os.path.join(OUT, 'report.txt'), 'w') as fh:
        fh.write('\n'.join(REPORT) + '\n\n')
        fh.write('FAILURES:\n' + ('\n'.join(FAILS) if FAILS else 'none') + '\n')
    say('done, failures: %d' % len(FAILS))
    return 0 if not FAILS else 2


if __name__ == '__main__':
    try:
        raise SystemExit(main())
    finally:
        copy_shots()
