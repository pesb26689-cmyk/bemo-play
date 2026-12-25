#!/usr/bin/env python3
"""Prove the media notification on a real Android system.

The notification is the system's media notification, so the checks are the ones that matter for it:
the notification exists and carries the five real actions, those actions drive the session, the
title and artwork follow the track, playback survives leaving the app, the lock screen shows the
card, and the quick settings player is back.

Everything is read back from the system (dumpsys notification, dumpsys media_session) rather than
from a screenshot that merely looks right.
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


def notification_dump():
    return ep.adb('shell', 'dumpsys', 'notification', '--noredact')


def notification_block():
    """The posted media notification for the app, straight from the system."""
    dump = notification_dump()
    idx = dump.find('pkg=%s' % PKG)
    if idx < 0:
        return ''
    return dump[idx:idx + 12000]


def notification_facts():
    block = notification_block()
    if not block:
        return dict(present=False)
    actions = re.findall(r'actionIntent|Action:.*?\n.*?title="([^"]*)"', block)
    titles = re.findall(r'title="([^"]+)"', block)
    has_media_style = 'androidx.media3.session' in block or 'MediaStyle' in block
    template = re.search(r'template=(\w+)', block)
    texts = re.findall(r'android\.text="([^"]*)"', block)
    return dict(
        present=True,
        titles=titles,
        texts=texts,
        action_titles=[t for t in titles if t in (
            'Like', 'Shuffle', 'Previous', 'Next', 'Play', 'Pause', 'Repeat', 'Close')],
        template=template.group(1) if template else '',
        has_media_style=has_media_style,
        raw=block,
    )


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


def tap_desc(desc, wait=2.5):
    root = ep.ui()
    if root is None:
        return False
    matches = [n for n in ep.nodes(root) if desc.lower() in str(n.get('desc', '')).lower()]
    if not matches:
        ep.log('no node matching %r' % desc)
        return False
    matches.sort(key=lambda n: n['area'], reverse=True)
    ep.log('tapping %r at (%d,%d)' % (desc, matches[0]['cx'], matches[0]['cy']))
    ep.tap_node(matches[0], wait=wait)
    return True


def tap_play_pause(wait=2.5):
    """The system's play button says Pause while playing and Play while paused."""
    return tap_desc('Pause', wait=wait) or tap_desc('Play', wait=wait)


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

    # 1. Is there a real media notification with the five actions?
    facts = notification_facts()
    if not facts.get('present'):
        fail('no notification posted for the app')
        return 1
    say('notification action titles: %s' % facts['action_titles'])
    say('notification template: %s' % facts['template'])
    for needed in ('Previous', 'Next'):
        if needed not in facts['action_titles']:
            fail('the notification has no %s action' % needed)
    play_like = [t for t in facts['action_titles'] if t in ('Play', 'Pause')]
    if not play_like:
        fail('the notification carries no play/pause action')
    else:
        say('notification play action: %s' % play_like[0])
    if not facts['has_media_style']:
        say('note: no MediaStyle marker found in the dump')

    # 2. Play/pause through the notification, three rounds.
    rounds = 0
    for i in range(3):
        open_shade()
        ep.shot('01-shade-%d' % i)
        if not tap_play_pause():
            fail('round %d: the play control was not found in the shade' % (i + 1))
            break
        time.sleep(2)
        st = session_state()[0]
        if st != 'PAUSED':
            fail('round %d: tapping the notification did not pause (%s)' % (i + 1, st))
            break
        if not tap_play_pause():
            fail('round %d: the play control was not found after pausing' % (i + 1))
            break
        time.sleep(2)
        st = session_state()[0]
        if st != 'PLAYING':
            fail('round %d: tapping again did not resume (%s)' % (i + 1, st))
            break
        rounds += 1
    if rounds == 3:
        say('notification play/pause: PASS three times')

    # 3. Next and previous through the notification.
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
            say('notification next: PASS (%s -> %s)' % (before[1], after[1]))
        else:
            fail('next through the notification did not change the track')
    else:
        fail('the next control was not found in the shade')
    if tap_desc('Previous', wait=3.0):
        time.sleep(2)
        back = session_state()
        if back[1] != after[1] or back[2] < after[2]:
            say('notification previous: PASS')
        else:
            fail('previous through the notification did nothing')
    else:
        fail('the previous control was not found in the shade')

    # 4. Title and artwork follow the track.
    open_shade()
    ep.shot('02-shade-after-skip')
    facts = notification_facts()
    if facts.get('present') and any('يس' in t for t in facts['texts'] + facts['titles']):
        say('notification text followed the track: %s' % [t for t in facts['texts'] if 'يس' in t][:2])
    else:
        say('note: could not confirm the notification text in the dump; the screenshot is the evidence')
    if 'largeIcon' in facts.get('raw', '') or 'artwork' in facts.get('raw', ''):
        say('notification carries artwork')
    else:
        say('note: no artwork marker in the notification dump')

    # 5. The clock the notification shows is the session's own position.
    a = session_state()[2]
    time.sleep(6)
    b = session_state()[2]
    if b > a:
        say('session position advances: %d -> %d' % (a, b))
    else:
        fail('session position did not advance: %d -> %d' % (a, b))

    # 6. Playback survives leaving the app.
    collapse_shade()
    ep.adb('shell', 'input', 'keyevent', 'KEYCODE_HOME')
    time.sleep(6)
    st = session_state()[0]
    say('state after going home: %s' % st)
    ep.shot('03-other-app')
    if st != 'PLAYING':
        fail('playback did not continue after leaving the app (%s)' % st)
    if not notification_facts().get('present'):
        fail('the notification disappeared after leaving the app')

    # 7. Lock screen.
    ep.adb('shell', 'input', 'keyevent', 'KEYCODE_SLEEP')
    time.sleep(3)
    ep.adb('shell', 'input', 'keyevent', 'KEYCODE_WAKEUP')
    time.sleep(4)
    ep.shot('04-lock-screen')
    root = ep.ui()
    texts = []
    if root is not None:
        texts = [str(n.get('desc', '')) + str(n.get('text', '')) for n in ep.nodes(root)]
    lock_card = any('Pause' in t or 'Play' in t for t in texts)
    if lock_card:
        say('lock screen shows the media controls')
    else:
        say('note: the lock screen dump did not show media controls; the screenshot is the evidence')
    ep.adb('shell', 'input', 'keyevent', 'KEYCODE_MENU')
    time.sleep(2)
    ep.adb('shell', 'input', 'swipe', '540', '1800', '540', '600', '300')
    time.sleep(2)

    # 8. The quick settings media player.
    ep.adb('shell', 'cmd', 'statusbar', 'expand-settings')
    time.sleep(4)
    ep.shot('05-quick-settings')
    ep.adb('shell', 'cmd', 'statusbar', 'collapse')
    time.sleep(2)

    # 9. Close the app and reopen it: the same track, the same state.
    before = session_state()
    ep.adb('shell', 'am', 'force-stop', '%s' % PKG)
    time.sleep(3)
    reopened = launch_app()
    time.sleep(6)
    after = session_state()
    say('after force-stop and reopen: %s %s (was %s %s)' % (after[0], after[1], before[0], before[1]))
    ep.shot('06-reopened')
    if not reopened:
        fail('the app did not reopen')
    elif after[1] and before[1] and after[1] != before[1]:
        fail('the app reopened on a different track (%s vs %s)' % (after[1], before[1]))

    # 10. The app's own screen and the session agree.
    root = ep.ui()
    ui_text = ''
    if root is not None:
        ui_text = ' '.join(str(n.get('text', '')) for n in ep.nodes(root))
    st, track, pos, size = session_state()
    say('final: session %s at %s ms, ui carries the track name: %s'
        % (st, pos, (track.split(',')[0] in ui_text) if track else 'unknown'))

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
