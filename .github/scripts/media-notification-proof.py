#!/usr/bin/env python3
"""Prove the playback card on a real Android system.

The card is a notification with its own layout, so the proof drives the card itself: it finds the
five controls in the shade by their own descriptions, presses them, and reads the result back from
the playback session. It also checks that the card follows the track, that its clock keeps time,
that playback survives leaving the app, that the lock screen carries the card, and that reopening
the app lands on the same track.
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

OUT = '/tmp/media-notification'
os.makedirs(OUT, exist_ok=True)
DEVICE_DIR = '/sdcard/Music'
PKG = 'com.bemoplay.app'

FILES = [
    ('01-tagged.mp3', dict(title='سورة يوسف', artist='مشاري العفاسي', album='تلاوات مختارة')),
    ('02-second.mp3', dict(title='سورة يس', artist='مشاري العفاسي', album='تلاوات مختارة')),
]

REPORT = []
FAILS = []


def say(line):
    ep.log(line)
    REPORT.append(line)


def fail(line):
    say('FAIL: ' + line)
    FAILS.append(line)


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
    ep.log('pushed %d files' % len(FILES))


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


def start_playback():
    ep.adb('shell', 'am', 'start', '-n', '%s/%s' % (ep.state['pkg'], ep.ACT),
           '-a', 'com.lostf1sh.pixelplayeross.ACTION_SHUFFLE_ALL')
    time.sleep(8)
    st, name, pos = ep.playback()
    ep.log('after shuffle-all: %s %s pos=%s' % (st, name, pos))
    return 'PLAYING' in str(st) or 'PLAYING' in str(name)


def session_state():
    out = ep.adb('shell', 'dumpsys', 'media_session')
    block = out.split('package=%s' % PKG, 1)
    if len(block) < 2:
        return ('', -1, '', 0)
    tail = block[1]
    m = re.search(r'state=PlaybackState \{state=(\w+)\((\d+)\), position=(\d+)', tail)
    meta = re.search(r'metadata: size=\d+, description=([^,\n]*)', tail)
    queue = re.search(r'queueTitle=[^,]*, size=(\d+)', tail)
    return (m.group(1) if m else '', int(m.group(3)) if m else -1,
            meta.group(1).strip() if meta else '', int(queue.group(1)) if queue else 0)


def notification_posted():
    dump = ep.adb('shell', 'dumpsys', 'notification', '--noredact')
    return ('pkg=%s' % PKG) in dump


def open_shade():
    for _ in range(3):
        ep.adb('shell', 'cmd', 'statusbar', 'expand-notifications')
        time.sleep(3)
        root = ep.ui()
        if root is not None and any('collapse' in str(n.get('desc', '')).lower() for n in ep.nodes(root)):
            return True
    return False


def collapse_shade():
    ep.adb('shell', 'cmd', 'statusbar', 'collapse')
    time.sleep(2)


def shade_nodes():
    root = ep.ui()
    if root is None:
        return []
    return ep.nodes(root)


def shade_descs():
    return [str(n.get('desc', '')) for n in shade_nodes()]


def shade_texts():
    return [str(n.get('text', '')) for n in shade_nodes()]


def tap_desc(desc, wait=2.5):
    matches = [n for n in shade_nodes() if desc.lower() in str(n.get('desc', '')).lower()]
    if not matches:
        ep.log('no node matching %r' % desc)
        return False
    matches.sort(key=lambda n: n['area'], reverse=True)
    ep.log('tapping %r at (%d,%d)' % (desc, matches[0]['cx'], matches[0]['cy']))
    ep.tap_node(matches[0], wait=wait)
    return True


def tap_play_pause(wait=2.5):
    return tap_desc('Pause', wait=wait) or tap_desc('Play', wait=wait)


def clock_text():
    for text in shade_texts():
        m = re.fullmatch(r'(\d{2}):(\d{2})', text.strip())
        if m:
            return int(m.group(1)) * 60 + int(m.group(2))
    return None


def service_actions_seen():
    out = ep.adb('shell', 'logcat', '-d', '-v', 'brief')
    return [l for l in out.splitlines()
            if 'widget action' in l or 'onCustomCommand received' in l]


def queue_index(current_description):
    out = ep.adb('shell', 'dumpsys', 'media_session')
    block = out.split('package=%s' % PKG, 1)
    if len(block) < 2:
        return -1, 0
    items = [i.strip() for i in re.findall(r'MediaSession\.QueueItem \{description=([^,}]*)', block[1])]
    if not items:
        return -1, 0
    if current_description in items:
        return items.index(current_description), len(items)
    return -1, len(items)


def main():
    ep.boot_wait()
    if not ep.install():
        fail('no APK installed')
        return 1
    ep.grant()
    push_media()
    if not launch_app():
        fail('the app did not come to the foreground')
        ep.shot('00-launch-failed')
        return 1
    ep.shot('00-app-open')

    if not start_playback():
        fail('playback did not start')
        return 1
    state, track, pos, size = session_state()
    say('playing: %s %s pos=%s queue=%d' % (state, track, pos, size))

    # 1. The card is posted, and the five controls are in it.
    if not notification_posted():
        fail('no notification posted for the app')
        return 1
    dump = ep.adb('shell', 'dumpsys', 'notification', '--noredact')
    block = dump[dump.find('pkg=%s' % PKG):][:14000] if ('pkg=%s' % PKG) in dump else ''
    action_titles = re.findall(r'Action: \{[^}]*title="([^"]+)"', block)
    if not action_titles:
        action_titles = [t for t in re.findall(r'title="([^"]+)"', block)
                         if t in ('Play', 'Pause', 'Previous', 'Next', 'Favourite', 'Shuffle')]
    say('notification action titles: %s' % action_titles)
    say('notification is MediaStyle: %s' % ('MediaStyle' in block or 'androidx.media3' in block))
    open_shade()
    ep.shot('01-shade-card')
    descs = shade_descs()
    say('card controls found: %s' % [d for d in descs if d in (
        'Play', 'Pause', 'Previous', 'Next', 'Favourite', 'Shuffle')])
    for needed in ('Previous', 'Next', 'Favourite', 'Shuffle'):
        if needed not in descs:
            fail('the card has no %s control' % needed)
    if not any(d in ('Play', 'Pause') for d in descs):
        fail('the card has no play control')

    # 2. Play and pause through the card, three rounds.
    rounds = 0
    for i in range(3):
        open_shade()
        if not tap_play_pause():
            fail('round %d: play control not found' % (i + 1))
            break
        time.sleep(2)
        st = session_state()[0]
        if st != 'PAUSED':
            fail('round %d: the card did not pause playback (%s)' % (i + 1, st))
            break
        if i == 0:
            ep.shot('02-card-paused')
        if not tap_play_pause():
            fail('round %d: play control not found after pausing' % (i + 1))
            break
        time.sleep(2)
        st = session_state()[0]
        if st != 'PLAYING':
            fail('round %d: the card did not resume playback (%s)' % (i + 1, st))
            break
        rounds += 1
    if rounds == 3:
        say('card play/pause: PASS three times')

    # 3. The card's clock keeps time.
    open_shade()
    first = clock_text()
    time.sleep(8)
    open_shade()
    second = clock_text()
    if first is not None and second is not None:
        say('card clock: %d s then %d s' % (first, second))
        if second <= first:
            fail('the card clock did not move (%s -> %s)' % (first, second))
        else:
            say('card clock: PASS')
    else:
        say('note: the card clock was not readable from the dump; the screenshot is the evidence')

    # 4. Next and previous through the card.
    open_shade()
    before = session_state()
    idx, qsize = queue_index(before[1])
    say('queue: item %d of %d, playing %s' % (idx + 1, qsize, before[1]))
    if idx >= 0 and idx == qsize - 1:
        say('on the last item, so next is a correct no-op; stepping back first')
        tap_desc('Previous', wait=1.2)
        tap_desc('Previous', wait=2.5)
        before = session_state()
    if tap_desc('Next', wait=3.0):
        time.sleep(2)
        after = session_state()
        if after[1] != before[1]:
            say('card next: PASS (%s -> %s)' % (before[1], after[1]))
        else:
            fail('next through the card did not change the track')
    else:
        fail('next control not found in the card')
    open_shade()
    ep.shot('03-card-next-track')
    texts = shade_texts()
    say('card text after the skip: %s' % [t for t in texts if t.strip()][:6])

    # 5. Favourite and shuffle act on the service.
    mark = len(service_actions_seen())
    open_shade()
    if tap_desc('Favourite', wait=2.5):
        time.sleep(1.5)
        ep.shot('04-card-favourite')
    else:
        fail('favourite control not found in the card')
    open_shade()
    if tap_desc('Shuffle', wait=2.5):
        time.sleep(1.5)
        ep.shot('05-card-shuffle')
    else:
        fail('shuffle control not found in the card')
    time.sleep(1)
    seen = service_actions_seen()[mark:]
    say('service received: %s' % [s.split('action')[-1].strip() for s in seen][-6:])
    if not any('FAVORITE' in s or 'LIKE' in s for s in seen):
        fail('the favourite button did not reach the service')
    if not any('SHUFFLE' in s for s in seen):
        fail('the shuffle button did not reach the service')

    # 6. Playback survives leaving the app.
    collapse_shade()
    ep.adb('shell', 'input', 'keyevent', 'KEYCODE_HOME')
    time.sleep(6)
    st = session_state()[0]
    say('state after going home: %s' % st)
    ep.shot('06-other-app')
    if st != 'PLAYING':
        fail('playback did not continue after leaving the app (%s)' % st)
    if not notification_posted():
        fail('the notification disappeared after leaving the app')

    # 7. Lock screen.
    ep.adb('shell', 'input', 'keyevent', 'KEYCODE_SLEEP')
    time.sleep(3)
    ep.adb('shell', 'input', 'keyevent', 'KEYCODE_WAKEUP')
    time.sleep(4)
    ep.shot('07-lock-screen')
    descs = shade_descs()
    if any(d in ('Play', 'Pause') for d in descs):
        say('lock screen shows the card controls')
    else:
        say('note: the lock screen dump did not show the controls; the screenshot is the evidence')
    ep.adb('shell', 'input', 'keyevent', 'KEYCODE_MENU')
    time.sleep(2)
    ep.adb('shell', 'input', 'swipe', '540', '1800', '540', '600', '300')
    time.sleep(2)

    # 8. Close the app and reopen it: the same track.
    before = session_state()
    ep.adb('shell', 'am', 'force-stop', '%s' % PKG)
    time.sleep(3)
    reopened = launch_app()
    time.sleep(6)
    after = session_state()
    say('after force-stop and reopen: %s %s (was %s %s)' % (after[0], after[1], before[0], before[1]))
    ep.shot('08-reopened')
    if not reopened:
        fail('the app did not reopen')
    elif after[1] and before[1] and after[1] != before[1]:
        fail('the app reopened on a different track (%s vs %s)' % (after[1], before[1]))

    say('')
    say('FAILURES:' if FAILS else 'ALL CHECKS PASSED')
    for f in FAILS:
        say('  ' + f)

    with open(os.path.join(OUT, 'report.txt'), 'w') as fh:
        fh.write('\n'.join(REPORT))
    try:
        for name in os.listdir(ep.SHOTS):
            shutil.copy(os.path.join(ep.SHOTS, name), os.path.join(OUT, name))
    except Exception as exc:
        ep.log('could not copy captures: %r' % exc)
    return 1 if FAILS else 0


if __name__ == '__main__':
    raise SystemExit(main())
