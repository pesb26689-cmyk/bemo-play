#!/usr/bin/env python3
"""Long-run stability pass for Bemo Play on an emulator.

The point of this script is numbers, not impressions. It plays continuously in the background for
about 45 minutes, switches tracks and queues repeatedly, turns the screen off and back on, drives
the media notification, and returns to the app after the long gap. Resident memory is sampled every
three minutes so the report can show the peak, the end value and the trend, and crash/ANR counts
come from logcat's event buffer and the activity exit-info dump rather than from watching the UI.

It reuses the driving helpers from emulator-proof.py so every tap still comes from a uiautomator
dump instead of a guessed coordinate.
"""

import importlib.util
import math
import os
import pathlib
import re
import struct
import subprocess
import sys
import time

HERE = pathlib.Path(__file__).resolve().parent
_spec = importlib.util.spec_from_file_location('ep', HERE / 'emulator-proof.py')
ep = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(ep)

STAB = os.path.join(ep.SHOTS, 'stability')
os.makedirs(STAB, exist_ok=True)

T0 = time.time()
SAMPLES = []
SWITCH_LOG = []
LOG = []
LOGCAT = {'proc': None, 'file': None, 'path': None}

SAMPLE_EVERY = 180          # seconds between memory samples
BG_MINUTES = 45             # continuous background playback target
VERDICT_GROWTH_MB = 30.0    # end minus baseline above this is reported as a leak trend
VERDICT_SLOPE_MB_H = 6.0    # regression slope above this is reported as slow drift


def log(msg):
    ep.log(msg)
    LOG.append(str(msg))


def save_stab(name, text):
    path = os.path.join(STAB, name)
    with open(path, 'w') as fh:
        fh.write(text)
    log('saved stability/%s (%d chars)' % (name, len(text)))
    return path


# ---------------------------------------------------------------------------- fixtures

def make_track(path, title, seconds, rate=8000, freq=330):
    """A long, cheap-to-decode mono WAV with a real title so library rows are distinguishable."""
    period_len = max(1, rate // freq)
    period = [int(6000 * math.sin(2 * math.pi * freq * i / rate)) for i in range(period_len)]
    block = struct.pack('<%dh' % len(period), *period)
    data = block * (rate * seconds // period_len)
    info = b'INFO'
    for cid, val in ((b'INAM', title), (b'IART', 'Bemo Play')):
        raw = val.encode('utf-8') + b'\x00'
        info += cid + struct.pack('<I', len(raw)) + raw
    if len(info) % 2:
        info += b'\x00'
    lst = b'LIST' + struct.pack('<I', len(info)) + info
    riff = 4 + 24 + len(data) + len(lst)
    with open(path, 'wb') as fh:
        fh.write(b'RIFF' + struct.pack('<I', riff) + b'WAVE')
        fh.write(b'fmt ' + struct.pack('<IHHIIHH', 16, 1, 1, rate, rate * 2, 2, 16))
        fh.write(b'data' + struct.pack('<I', len(data)) + data)
        fh.write(lst)
    log('track %-22s %d s  %.1f MB' % (title, seconds, os.path.getsize(path) / 1e6))


def build_tracks():
    tracks = []
    for i in range(1, 5):
        local = '/tmp/BemoStability%d.wav' % i
        make_track(local, 'Bemo Stability %d' % i, 180)
        tracks.append((local, '/sdcard/Music/BemoStability%d.wav' % i))
    local = '/tmp/BemoStabilityLong.wav'
    make_track(local, 'Bemo Stability Long', BG_MINUTES * 60 + 900)
    tracks.append((local, '/sdcard/Music/BemoStabilityLong.wav'))
    return tracks


# ---------------------------------------------------------------------------- measurement

def meminfo(tag):
    raw = ep.adb('shell', 'dumpsys', 'meminfo', ep.state['pkg'])
    save_stab('%s-meminfo.txt' % tag, raw)
    m = re.search(r'TOTAL PSS:\s+(\d+)', raw) or re.search(r'^\s*TOTAL\s+(\d+)', raw, re.M)
    pss = round(int(m.group(1)) / 1024.0, 1) if m else None
    return pss


def sample(tag):
    text, name, pos = ep.playback()
    pss = meminfo(tag)
    entry = {'t': round((time.time() - T0) / 60.0, 1), 'pss': pss, 'state': name,
             'pos': pos, 'tag': tag}
    SAMPLES.append(entry)
    log('sample %-10s t=%5.1f min  pss=%6s MB  state=%-10s position=%s'
        % (tag, entry['t'], pss, name, pos))
    return entry


def playing(entry):
    return entry['state'] in ('PLAYING', 'BUFFERING')


def exit_info():
    return ep.adb('shell', 'dumpsys', 'activity', 'exit-info', ep.state['pkg'])


def start_logcat():
    ep.adb('logcat', '-c')
    path = os.path.join(STAB, 'logcat.txt')
    fh = open(path, 'w')
    proc = subprocess.Popen(['adb', 'logcat', '-v', 'threadtime'],
                            stdout=fh, stderr=subprocess.STDOUT)
    LOGCAT.update(proc=proc, file=fh, path=path)
    log('logcat capture started -> stability/logcat.txt')


def stop_logcat():
    proc, fh = LOGCAT['proc'], LOGCAT['file']
    if proc is not None:
        proc.terminate()
        try:
            proc.wait(timeout=20)
        except Exception:
            proc.kill()
        LOGCAT['proc'] = None
    if fh is not None:
        fh.close()
        LOGCAT['file'] = None
        log('logcat capture stopped')


def crash_counts():
    """Crashes and ANRs for our package, from the event buffer and the captured logcat."""
    events = ep.adb('logcat', '-d', '-b', 'events')
    pkg = re.escape(ep.state['pkg'])
    anr = len(re.findall(r'am_anr:.*%s' % pkg, events))
    crash = len(re.findall(r'am_crash:.*%s' % pkg, events))
    save_stab('events-buffer.txt', events[-200000:])
    text = ''
    if LOGCAT['path'] and os.path.exists(LOGCAT['path']):
        with open(LOGCAT['path'], errors='replace') as fh:
            text = fh.read()
    fatal = len(re.findall(r'FATAL EXCEPTION', text))
    anr_in = len(re.findall(r'ANR in %s' % pkg, text))
    java_crash = len(re.findall(r'E AndroidRuntime', text))
    info = exit_info()
    save_stab('exit-info.txt', info)
    reasons = re.findall(r'reason=(\d+)', info)
    return {'am_anr': anr, 'am_crash': crash, 'fatal_exception': fatal,
            'anr_in': anr_in, 'androidruntime_errors': java_crash,
            'exit_info_lines': len(info.splitlines()),
            'exit_reasons': ','.join(sorted(set(reasons))) if reasons else 'none',
            'logcat_bytes': len(text)}


def linreg(xs, ys):
    n = len(xs)
    if n < 2:
        return 0.0
    mx, my = sum(xs) / n, sum(ys) / n
    den = sum((x - mx) ** 2 for x in xs)
    if den == 0:
        return 0.0
    return sum((x - mx) * (y - my) for x, y in zip(xs, ys)) / den


# ---------------------------------------------------------------------------- driving

def media_key(code, wait=1.6):
    ep.adb('shell', 'input', 'keyevent', code)
    time.sleep(wait)


def wait_playing(timeout=20):
    deadline = time.time() + timeout
    while time.time() < deadline:
        name, pos = ep.playback()[1:]
        if name in ('PLAYING', 'BUFFERING'):
            return name, pos
        time.sleep(2)
    return None, None


def start_app_and_wizard():
    ep.adb('shell', 'am', 'start', '-n', '%s/%s' % (ep.state['pkg'], ep.ACT))
    time.sleep(14)
    ep.shot('01-welcome')
    for i in range(40):
        ep.dismiss_dialogs()
        step = ep.wizard_step()
        if step is None and ep.has('library'):
            log('wizard finished after %d iterations' % i)
            return True
        if ep.has('finish'):
            ep.tap('finish', wait=3)
        else:
            ep.tap_xy(ep.state['w'] * 0.875, ep.state['h'] * 0.877, wait=3)
    log('WARN: wizard did not report completion')
    return False


def open_library_and_play():
    ep.tap('library', wait=5)
    node = ep.find('cloud') or ep.find('dataset') or ep.find('phone android')
    if node is not None:
        for _ in range(2):
            ep.tap_xy(node['cx'], node['cy'], wait=3)
            node = ep.find('cloud') or ep.find('dataset') or ep.find('phone android')
    rows = ep.wait_for_songs(40)
    log('library rows visible: %d' % len(rows))
    ep.shot('02-library')
    if not rows:
        return 0
    ep.tap_xy(rows[0]['cx'], rows[0]['cy'], wait=5)
    name, pos = wait_playing()
    log('playback started: state=%s position=%s' % (name, pos))
    return len(rows)


def switch_cycles(count=30):
    """Media-button track changes: the same path a headset or car button takes."""
    ok = 0
    for i in range(1, count + 1):
        media_key('KEYCODE_MEDIA_NEXT' if i % 2 else 'KEYCODE_MEDIA_PREVIOUS')
        name, pos = ep.playback()[1:]
        SWITCH_LOG.append((i, name, pos))
        if name in ('PLAYING', 'BUFFERING'):
            ok += 1
        else:
            log('FAIL switch %d left the session in state %s' % (i, name))
        if i % 10 == 0:
            sample('switch-%02d' % i)
    log('track switches: %d attempted, %d still playing' % (count, ok))
    return ok


def queue_changes():
    """Re-queue from the library a few times, which is a different path than next/previous."""
    done = 0
    for attempt in range(6):
        ep.tap('library', wait=4)
        rows = ep.wait_for_songs(20)
        if len(rows) < 2:
            break
        target = rows[min(attempt + 1, len(rows) - 1)]
        ep.tap_xy(target['cx'], target['cy'], wait=4)
        name, pos = wait_playing(10)
        if name in ('PLAYING', 'BUFFERING'):
            done += 1
        else:
            log('FAIL re-queue attempt %d left state %s' % (attempt + 1, name))
    log('queue changes from the library: %d of 6' % done)
    ep.shot('03-after-queue-changes')
    return done


def background_minutes(minutes, tag_prefix):
    """Sit in the background, sampling memory, and prove the position keeps moving."""
    end = time.time() + minutes * 60
    n = 0
    last = None
    while time.time() < end:
        time.sleep(min(SAMPLE_EVERY, max(5, end - time.time())))
        n += 1
        entry = sample('%s-%02d' % (tag_prefix, n))
        if last is not None and playing(entry) and playing(last):
            if entry['pos'] is not None and last['pos'] is not None:
                if entry['pos'] <= last['pos']:
                    log('WARN position did not advance between %s and %s (%s -> %s)'
                        % (last['tag'], entry['tag'], last['pos'], entry['pos']))
        last = entry
    return n


def screen_off_window(minutes):
    log('turning the screen off for %d minutes during playback' % minutes)
    ep.adb('shell', 'input', 'keyevent', 'KEYCODE_SLEEP')
    time.sleep(3)
    n = background_minutes(minutes, 'screenoff')
    ep.adb('shell', 'input', 'keyevent', 'KEYCODE_WAKEUP')
    time.sleep(4)
    name, pos = ep.playback()[1:]
    log('after the screen-off window: state=%s position=%s' % (name, pos))
    ep.shot('04-after-screen-off')
    return n, name


def notification_interaction():
    """Pause and resume from the media notification, which is its own code path."""
    ep.adb('shell', 'cmd', 'statusbar', 'expand-notifications')
    time.sleep(4)
    root = ep.ui(tries=5)
    save_stab('notification-dump.xml',
              ep.ET.tostring(root, encoding='unicode') if root is not None else 'no dump')
    before = ep.playback()[1]
    node = None
    for label in ('pause', 'play'):
        node = ep.find(label, root=root)
        if node is not None:
            break
    if node is None:
        log('FAIL no pause/play action found in the notification')
        ep.adb('shell', 'cmd', 'statusbar', 'collapse')
        return False
    ep.tap_node(node, wait=4)
    mid = ep.playback()[1]
    ep.shot('05-notification-action')
    ep.adb('shell', 'cmd', 'statusbar', 'collapse')
    time.sleep(2)
    if mid == 'PAUSED':
        media_key('KEYCODE_MEDIA_PLAY', wait=4)
    elif mid is None:
        log('WARN notification action left the session unreadable')
    after = ep.playback()[1]
    log('notification action: state %s -> %s -> %s' % (before, mid, after))
    return mid in ('PAUSED', 'PLAYING')


def return_to_app():
    out = ep.adb('shell', 'am', 'start', '-W', '-n', '%s/%s' % (ep.state['pkg'], ep.ACT))
    save_stab('return-am-start.txt', out)
    total = re.search(r'TotalTime:\s*(\d+)', out)
    wait = re.search(r'WaitTime:\s*(\d+)', out)
    log('cold-ish return to the app: TotalTime=%sms WaitTime=%sms'
        % (total.group(1) if total else '?', wait.group(1) if wait else '?'))
    time.sleep(6)
    ep.shot('06-return-home')
    rendered = ep.find('library') is not None or ep.find('home') is not None
    log('app rendered after the long gap: %s' % rendered)
    entry = sample('return')
    return (int(total.group(1)) if total else None), rendered, entry


# ---------------------------------------------------------------------------- report

def report(crashes, switches_ok, queues_ok, notif_ok, return_ms, rendered, rows_count):
    vals = [s for s in SAMPLES if s['pss'] is not None]
    bg = [s for s in vals if s['tag'].startswith(('bg', 'screenoff'))]
    base = bg[0] if bg else (vals[0] if vals else None)
    peak = max(vals, key=lambda s: s['pss']) if vals else None
    end = vals[-1] if vals else None
    slope_h = linreg([s['t'] for s in vals], [s['pss'] for s in vals]) * 60.0 if len(vals) > 2 else 0.0
    growth = round(end['pss'] - base['pss'], 1) if base and end else None
    every_playing = all(playing(s) for s in bg) if bg else False
    bg_span = round(bg[-1]['t'] - bg[0]['t'], 1) if len(bg) > 1 else 0.0
    elapsed = round((time.time() - T0) / 60.0, 1)

    lines = []
    lines.append('Bemo Play stability pass')
    lines.append('package=%s build=%s' % (ep.state['pkg'], ep.state['build']))
    lines.append('')
    lines.append('Continuous background playback: %.1f minutes between the first and last '
                 'background sample (%d samples)' % (bg_span, len(bg)))
    lines.append('Memory samples: %d in total, taken every %d s' % (len(vals), SAMPLE_EVERY))
    lines.append('')
    lines.append('%-6s %-12s %10s %-10s %10s' % ('t/min', 'tag', 'PSS/MB', 'state', 'position'))
    for s in SAMPLES:
        lines.append('%-6.1f %-12s %10s %-10s %10s'
                     % (s['t'], s['tag'], s['pss'], s['state'], s['pos']))
    lines.append('')
    lines.append('Baseline PSS (first background sample): %s MB' % (base['pss'] if base else '?'))
    lines.append('Peak PSS: %s MB at t=%s min' % (peak['pss'], peak['t']) if peak else 'Peak PSS: ?')
    lines.append('End PSS: %s MB at t=%s min' % (end['pss'], end['t']) if end else 'End PSS: ?')
    lines.append('Growth from baseline to end: %s MB' % growth)
    lines.append('Least-squares trend over all samples: %+.2f MB/hour' % slope_h)
    steady = bg[3:] if len(bg) > 4 else bg
    if steady:
        vals_steady = [s['pss'] for s in steady]
        lines.append('Steady state after the first three background samples: %s MB, range %.1f MB '
                     'over %.1f minutes (%d samples)'
                     % (round(sum(vals_steady) / len(vals_steady), 1),
                        max(vals_steady) - min(vals_steady),
                        round(steady[-1]['t'] - steady[0]['t'], 1), len(steady)))
    lines.append('')
    lines.append('Playback state was PLAYING or BUFFERING in every background sample: %s'
                 % every_playing)
    lines.append('Track switches: %d of 30 stayed playing' % switches_ok)
    lines.append('Queue changes from the library: %d of 6' % queues_ok)
    lines.append('Library rows visible: %d' % rows_count)
    lines.append('Media-notification pause/play action: %s' % ('worked' if notif_ok else 'FAILED'))
    lines.append('Return to the app after the long gap: TotalTime=%sms, rendered=%s'
                 % (return_ms, rendered))
    lines.append('')
    lines.append('Crash and ANR counts for %s' % ep.state['pkg'])
    for k, v in crashes.items():
        lines.append('  %-22s %s' % (k, v))
    lines.append('')

    reasons = []
    if crashes['am_crash'] or crashes['am_anr'] or crashes['fatal_exception'] or crashes['anr_in']:
        reasons.append('a crash or ANR was recorded')
    if not every_playing:
        reasons.append('playback state was not PLAYING in every background sample')
    if switches_ok < 30:
        reasons.append('%d track switches did not stay playing' % (30 - switches_ok))
    if not notif_ok:
        reasons.append('the media notification action did not work')
    if not rendered:
        reasons.append('the app did not render after the long gap')
    if growth is not None and growth > VERDICT_GROWTH_MB:
        reasons.append('memory grew %s MB from baseline (limit %s MB)' % (growth, VERDICT_GROWTH_MB))
    # Only growth is a defect. Memory that falls over the run is the allocator settling, not a leak.
    if slope_h > VERDICT_SLOPE_MB_H:
        reasons.append('trend %+.2f MB/hour is above the %s MB/hour growth limit'
                       % (slope_h, VERDICT_SLOPE_MB_H))
    verdict = 'PASS' if not reasons else 'FAIL'
    lines.append('VERDICT: %s' % verdict)
    for r in reasons:
        lines.append('  - %s' % r)
    lines.append('')
    lines.append('What this run does not prove: the emulator has no audio output, so playback was '
                 'measured through the media session, not by listening; one ABI and one Android '
                 'version (34) were exercised; the run lasted %.0f minutes, not a multi-hour soak; '
                 'the screen-off window uses the emulator doze, not a real device doze profile.'
                 % elapsed)
    text = '\n'.join(lines) + '\n'
    save_stab('stability-report.txt', text)
    log('RESULT stability verdict=%s peak_pss=%s end_pss=%s growth=%s trend_mb_h=%.2f '
        'crashes=%d anrs=%d switches_ok=%d queues_ok=%d notif=%s return_ms=%s bg_span=%.1f'
        % (verdict, peak['pss'] if peak else '?', end['pss'] if end else '?', growth, slope_h,
           crashes['am_crash'], crashes['am_anr'], switches_ok, queues_ok, notif_ok, return_ms,
           bg_span))
    return verdict


# ---------------------------------------------------------------------------- main

def main():
    tracks = build_tracks()
    ep.boot_wait()
    m = re.search(r'(\d+)x(\d+)', ep.adb('shell', 'wm', 'size'))
    if m:
        ep.state['w'], ep.state['h'] = int(m.group(1)), int(m.group(2))
    log('screen %dx%d' % (ep.state['w'], ep.state['h']))

    for local, device in tracks:
        ep.adb('push', local, device)
        ep.adb('shell', 'am', 'broadcast', '-a', 'android.intent.action.MEDIA_SCANNER_SCAN_FILE',
               '-d', 'file://' + device)
    log('%d tracks pushed; rebooting so the boot media scan indexes them' % len(tracks))
    ep.adb('reboot')
    time.sleep(10)
    ep.boot_wait()
    ep.save('00-mediastore.txt', ep.adb('shell', 'content', 'query', '--uri',
                                       'content://media/external/audio/media', '--projection',
                                       '_display_name:title:artist'))

    if not ep.install():
        log('FAIL: no APK could be installed')
        return 1
    log('installed build=%s package=%s' % (ep.state['build'], ep.state['pkg']))
    ep.grant()

    start_logcat()
    start_app_and_wizard()
    rows_count = open_library_and_play()
    if rows_count == 0:
        log('FAIL: the library listed no tracks, so playback could not start')
        stop_logcat()
        return 1

    time.sleep(60)
    sample('warmup')

    switches_ok = switch_cycles(30)
    queues_ok = queue_changes()

    ep.adb('shell', 'input', 'keyevent', 'KEYCODE_HOME')
    time.sleep(6)
    name, pos = ep.playback()[1:]
    log('background playback: state=%s position=%s' % (name, pos))
    ep.shot('00-background')

    background_minutes(12, 'bg')
    off_samples, off_state = screen_off_window(9)
    notif_ok = notification_interaction()
    background_minutes(BG_MINUTES - 12 - 9, 'bg')

    return_ms, rendered, entry = return_to_app()

    crashes = crash_counts()
    stop_logcat()
    verdict = report(crashes, switches_ok, queues_ok, notif_ok, return_ms, rendered, rows_count)
    return 0 if verdict == 'PASS' else 2


if __name__ == '__main__':
    try:
        rc = main()
    except Exception as exc:  # keep whatever evidence exists
        log('EXCEPTION %r' % exc)
        rc = 1
    finally:
        try:
            stop_logcat()
        except Exception:
            pass
        ep.save('00-summary.txt', '\n'.join(ep.summary) + '\n')
    sys.exit(rc)
