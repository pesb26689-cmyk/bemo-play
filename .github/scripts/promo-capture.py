#!/usr/bin/env python3
"""Record one continuous take of Bemo Play on an emulator, for the promo video.

The driving logic and every uiautomator helper come from emulator-proof.py, so a tap is resolved
from a dump rather than a guessed coordinate. This script only adds three things: a small library
whose every track has a real name, an album and cover art; a slow, deliberate sequence; and the
screen recording itself.
"""

import importlib.util
import os
import subprocess
import sys
import time

HERE = os.path.dirname(os.path.abspath(__file__))
spec = importlib.util.spec_from_file_location('emulator_proof', os.path.join(HERE, 'emulator-proof.py'))
ep = importlib.util.module_from_spec(spec)
spec.loader.exec_module(ep)

PROMO = '/tmp/promo'
os.makedirs(PROMO, exist_ok=True)
VIDEO = PROMO + '/bemo-play-promo.mp4'
DEVICE_DIR = '/sdcard/Music'

# Demo library. The names are generic on purpose: they read like a real reciter library without
# putting a real person's name on a generated tone.
LIBRARY = [
    # file, title, artist, album, cover, tone frequency
    ('01-fatiha.mp3', 'سورة الفاتحة (Al-Fatiha)', 'نور الهدى', 'الجزء الأول', 'cover1', 392),
    ('02-ikhlas.mp3', 'سورة الإخلاص', 'نور الهدى', 'الجزء الأول', 'cover1', 440),
    ('03-rahman.mp3', 'سورة الرحمن', 'ضياء الرحمن', 'تلاوات مختارة', 'cover2', 494),
    ('04-mulk.mp3', 'سورة الملك', 'ضياء الرحمن', 'تلاوات مختارة', 'cover2', 523),
]


def sh(*args, **kwargs):
    return subprocess.run(args, capture_output=True, text=True, **kwargs)


def make_cover(name, c0, c1):
    path = '/tmp/%s.jpg' % name
    r = sh('ffmpeg', '-y', '-f', 'lavfi',
           '-i', 'gradients=s=1000x1000:c0=%s:c1=%s:x0=0:y0=0:x1=1000:y1=1000' % (c0, c1),
           '-frames:v', '1', path)
    if r.returncode != 0 or not os.path.exists(path):
        ep.log('gradient cover failed, using a flat one: %s' % r.stderr.strip()[-200:])
        sh('ffmpeg', '-y', '-f', 'lavfi', '-i', 'color=c=%s:s=1000x1000' % c0,
           '-frames:v', '1', path)
    return path


# The words of the surah, timed so the player highlights a line while it plays.
FATIHA_LRC = """[00:00.00]بِسْمِ اللَّهِ الرَّحْمَنِ الرَّحِيمِ
[00:18.00]الْحَمْدُ لِلَّهِ رَبِّ الْعَالَمِينَ
[00:40.00]الرَّحْمَنِ الرَّحِيمِ
[01:02.00]مَالِكِ يَوْمِ الدِّينِ
[01:24.00]إِيَّاكَ نَعْبُدُ وَإِيَّاكَ نَسْتَعِينُ
[01:48.00]اهْدِنَا الصِّرَاطَ الْمُسْتَقِيمَ
[02:14.00]صِرَاطَ الَّذِينَ أَنْعَمْتَ عَلَيْهِمْ
[02:40.00]غَيْرِ الْمَغْضُوبِ عَلَيْهِمْ وَلَا الضَّالِّينَ
"""


def make_track(path, title, artist, album, cover, lyrics=None):
    r = sh('ffmpeg', '-y',
           '-f', 'lavfi', '-i', 'sine=frequency=440:duration=240',
           '-i', cover,
           '-map', '0:a', '-map', '1:v',
           '-c:a', 'libmp3lame', '-b:a', '128k', '-c:v', 'mjpeg', '-disposition:v', 'attached_pic',
           '-id3v2_version', '3',
           '-metadata', 'title=%s' % title,
           '-metadata', 'artist=%s' % artist,
           '-metadata', 'album=%s' % album,
           '-metadata:s:v', 'title=Album cover',
           '-metadata:s:v', 'comment=Cover (front)',
           *(['-metadata', 'lyrics=%s' % lyrics] if lyrics else []),
           path)
    if r.returncode != 0:
        raise SystemExit('ffmpeg failed for %s: %s' % (path, r.stderr.strip()[-400:]))


def prepare_library():
    covers = {
        'cover1': make_cover('cover1', '0x2A1B4E', '0x6C3BF4'),
        'cover2': make_cover('cover2', '0x0F2A3D', '0x1FB6C9'),
    }
    ep.adb('shell', 'mkdir', '-p', DEVICE_DIR)
    for filename, title, artist, album, cover, freq in LIBRARY:
        local = '/tmp/%s' % filename
        lyrics = FATIHA_LRC if filename.startswith('01-') else None
        make_track(local, title, artist, album, covers[cover], lyrics=lyrics)
        if lyrics:
            lrc = '/tmp/%s.lrc' % os.path.splitext(filename)[0]
            with open(lrc, 'w', encoding='utf-8') as fh:
                fh.write(lyrics)
            ep.adb('push', lrc, '%s/%s.lrc' % (DEVICE_DIR, os.path.splitext(filename)[0]))
            ep.log('pushed lyrics sidecar for %s' % filename)
        ep.adb('push', local, '%s/%s' % (DEVICE_DIR, filename))
        ep.adb('shell', 'am', 'broadcast', '-a',
               'android.intent.action.MEDIA_SCANNER_SCAN_FILE',
               '-d', 'file://%s/%s' % (DEVICE_DIR, filename))
        ep.log('pushed %s (%s / %s)' % (filename, artist, title))


def start_recording():
    ep.adb('shell', 'svc', 'power', 'stayon', 'true')
    ep.adb('shell', 'rm', '-f', '/sdcard/promo.mp4')
    proc = subprocess.Popen(
        ['adb', 'shell', 'screenrecord', '--size', '1080x2400', '--bit-rate', '8000000',
         '--time-limit', '180', '/sdcard/promo.mp4'],
        stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    time.sleep(3)
    return proc


def stop_recording(proc):
    ep.adb('shell', 'sh', '-c', 'kill -INT $(pidof screenrecord)')
    try:
        proc.wait(timeout=40)
    except subprocess.TimeoutExpired:
        proc.kill()
    time.sleep(2)
    out = ep.adb('pull', '/sdcard/promo.mp4', VIDEO)
    ep.log('pull recording: %s' % out.strip()[-120:])
    size = os.path.getsize(VIDEO) if os.path.exists(VIDEO) else 0
    ep.log('recording is %d bytes at %s' % (size, VIDEO))
    for name in sorted(os.listdir(ep.SHOTS)):
        if name.startswith('p0') and name.endswith('.png'):
            subprocess.run(['cp', os.path.join(ep.SHOTS, name), os.path.join(PROMO, name)])
    check_capture()
    return size


def check_capture():
    """A headless emulator can hand screenrecord a frozen surface; say so in the log if it did."""
    if not os.path.exists(VIDEO):
        ep.log('CAPTURE: no file')
        return
    probe = subprocess.run(['ffprobe', '-v', 'error', '-show_entries', 'format=duration',
                            '-of', 'default=noprint_wrappers=1:nokey=1', VIDEO],
                           capture_output=True, text=True)
    ep.log('CAPTURE duration: %s' % probe.stdout.strip())
    hashes = []
    for at in ('2', '20', '40'):
        out = '/tmp/promo/frame-%s.png' % at
        subprocess.run(['ffmpeg', '-v', 'error', '-y', '-ss', at, '-i', VIDEO,
                        '-frames:v', '1', out], capture_output=True, text=True)
        if os.path.exists(out):
            with open(out, 'rb') as fh:
                hashes.append('%s:%d' % (at, hash(fh.read()) & 0xffffffff))
    ep.log('CAPTURE frame fingerprints: %s' % ' '.join(hashes))
    if len(set(h.split(':')[1] for h in hashes)) <= 1:
        ep.log('CAPTURE WARNING: frames are identical, the capture is likely frozen')


def ensure_app():
    """Never let a stray BACK leave the take: if the app is not in front, bring it back."""
    out = ep.adb('shell', 'dumpsys', 'window')
    if ep.state['pkg'] and ep.state['pkg'] in out and 'mCurrentFocus' in out:
        focus = [l for l in out.splitlines() if 'mCurrentFocus' in l]
        if focus and ep.state['pkg'] in focus[0]:
            return True
    ep.log('WARN: app is not in front, relaunching it')
    ep.adb('shell', 'am', 'start', '-n', '%s/%s' % (ep.state['pkg'], ep.ACT))
    time.sleep(6)
    return False


def home():
    """Back to Home whatever the UI language is."""
    return ep.tap_bottom('الرئيسية') or ep.tap_bottom('home')


def any_tap(candidates, wait, why, optional=True):
    """Tap the first label that exists on screen, English or Arabic."""
    for label in candidates:
        if ep.tap(label, wait=wait, optional=True):
            ep.log('%s -> tapped %r' % (why, label))
            return True
    ep.log('%s -> nothing tappable among %r' % (why, candidates))
    return False


def set_arabic_locale():
    """The promo is for an Arabic audience, so the app has to be in its Arabic UI."""
    ep.adb('root')
    time.sleep(3)
    ep.adb('shell', 'setprop', 'persist.sys.locale', 'ar-EG')
    ep.adb('shell', 'setprop', 'persist.sys.language', 'ar')
    ep.adb('shell', 'setprop', 'persist.sys.country', 'EG')
    ep.log('locale set to %s' % ep.adb('shell', 'getprop', 'persist.sys.locale').strip())


def run_wizard_localized(max_iterations=60):
    """The setup flow, driven by its Arabic and English labels, with a positional fallback."""
    # The step counter ("الخطوة 7 من 11" / "Step 7 of 11") is the only reliable signal that the
    # wizard is still up: some wizard steps mention the library, so its label alone is not enough.
    step_labels = ['الخطوة', 'step ']
    done_labels = ['المكتبة', 'الرئيسية', 'library', 'home']
    for i in range(max_iterations):
        ep.dismiss_dialogs()
        if any(ep.has(l) for l in step_labels):
            pass
        elif any(ep.has(l) for l in done_labels):
            ep.log('wizard finished after %d iterations' % i)
            return True
        for labels, why in (
            (['إنهاء', 'finish'], 'finish'),
            (['التالي', 'next'], 'next'),
            (['تخطي', 'skip'], 'skip'),
            (['هيا بنا', "let's go", 'ابدأ', 'start', 'get started'], 'start'),
        ):
            if any(ep.has(l) for l in labels):
                any_tap(labels, 3, 'wizard %s' % why)
                break
        else:
            root = ep.ui()
            bottom = [n for n in ep.nodes(root)
                      if n['clickable'] and n['cy'] > ep.state['h'] * 0.72
                      and n['area'] > 3000]
            if bottom:
                ep.tap_node(max(bottom, key=lambda n: n['cy']), wait=3)
                ep.log('wizard: tapped the bottom action at y=%d' % bottom[-1]['cy'])
            else:
                ep.log('wizard: nothing to tap, waiting')
                time.sleep(2)
    ep.log('WARN: wizard did not report completion')
    return False


def pause(seconds, why):
    ep.log('hold %.1fs (%s)' % (seconds, why))
    time.sleep(seconds)


def slow_tap(want, wait, why, optional=False):
    ok = ep.tap(want, wait=wait, optional=optional)
    ep.log('%s -> %r' % (why, ok))
    return ok


def prepare_app_state():
    """Everything that must already be true before the camera rolls.

    The library has to be on the on-device source and fully indexed, and the artists list has to be
    free of placeholder names, so none of that setup appears in the take.
    """
    ep.tap('library', wait=5)
    filter_node = ep.find('cloud') or ep.find('dataset') or ep.find('phone android')
    if filter_node is not None:
        x, y = filter_node['cx'], filter_node['cy']
        for i in range(2):
            ep.tap_xy(x, y, wait=3)
            after = ep.find('cloud') or ep.find('dataset') or ep.find('phone android')
            ep.log('storage filter tap %d -> %s' % (i + 1, (after or {}).get('desc') or 'unknown'))
    rows = ep.wait_for_songs()
    ep.log('library rows visible before recording: %d' % len(rows))

    ep.tap('artists', wait=4)
    time.sleep(3)
    root = ep.ui()
    texts = [(n['text'] + ' ' + n['desc']).strip() for n in ep.nodes(root)] if root is not None else []
    dirty = [t for t in texts if 'unknown' in t.lower() or '<unknown>' in t.lower()]
    ep.log('artist list entries: %s' % ' | '.join(t for t in texts if t)[:400])
    ep.log('placeholder names on screen: %d' % len(dirty))
    ep.shot('p00-artists-before-recording')
    # Type the query once, before recording, then leave the app on Home.
    ep.tap('library', wait=4) if ep.tap('library', wait=4, optional=True) else ep.tap('المكتبة', wait=4, optional=True)
    if any_tap(['بحث', 'search'], 4, 'search field (pre-roll)'):
        ep.adb('shell', 'input', 'text', 'fatiha')
        time.sleep(3)
        ep.shot('p00-search-prepared')
        ep.adb('shell', 'input', 'keyevent', 'KEYCODE_BACK')
        time.sleep(2)
        ensure_app()
    home()
    time.sleep(3)


def record_sequence():
    """The shot list, in one take. Every pause is deliberate so the result does not flicker."""
    home()
    pause(3, 'home, library already loaded')
    ep.shot('p01-home')

    ep.tap_bottom('المكتبة', wait=3) or ep.tap_bottom('library', wait=3)
    pause(1.5, 'library tab settled')
    ep.shot('p02-library')

    # Sorting: the sheet lists the ways the library can be organised.
    if any_tap(['ترتيب', 'sort'], 3, 'sort sheet'):
        pause(3, 'sort sheet open')
        ep.shot('p02a-sort-sheet')
        ep.adb('shell', 'input', 'keyevent', 'KEYCODE_BACK')
        time.sleep(2)

    # Search: a query typed slowly, then the result.
    if any_tap(['بحث', 'search'], 4, 'search field'):
        pause(1.5, 'search field focused')
        ep.adb('shell', 'input', 'text', 'fatiha')
        pause(3, 'query typed')
        ep.shot('p02b-search-results')
        ep.adb('shell', 'input', 'keyevent', 'KEYCODE_BACK')
        time.sleep(2)
        ep.adb('shell', 'input', 'keyevent', 'KEYCODE_BACK')
        time.sleep(2)
        ep.tap_bottom('library', wait=3)

    any_tap(['الفنانون', 'artists'], 3, 'artists tab')
    pause(2, 'artist list settled')
    ep.shot('p03-artists')

    root = ep.ui()
    names = [n for n in ep.nodes(root)
             if n['clickable'] and n['area'] > 20000 and n['text'].strip()]
    target = None
    for name in names:
        if 'نور' in name['text'] or 'ضياء' in name['text']:
            target = name
            break
    if target is None:
        ep.log('WARN: no artist row found, tapping the first large row')
        rows = [n for n in names if ep.state['h'] * 0.2 < n['cy'] < ep.state['h'] * 0.8]
        target = rows[0] if rows else None
    if target is not None:
        ep.tap_node(target, wait=5)
        ep.log('opened artist %r' % target['text'])
    pause(3, 'artist page settled')
    ep.shot('p04-artist')

    ep.swipe_up(1)
    pause(2, 'artist page scrolled once, slowly')
    ep.shot('p05-artist-scrolled')

    rows = ep.wait_for_songs(timeout=20)
    if rows:
        ep.tap_node(rows[0], wait=5)
        ep.log('played %r' % (rows[0]['text'] or rows[0]['desc']))
    else:
        ep.log('WARN: no song row to play')
    pause(2, 'playback started')
    mini = ep.find('bemotesttrack') or ep.find('fatiha') or ep.find('الفاتحة')
    if mini is not None:
        ep.tap_node(mini, wait=5)
        ep.log('opened the full player')
    pause(2, 'player settled')
    if any_tap(['الكلمات', 'lyrics'], 4, 'lyrics'):
        pause(5, 'lyrics visible while the track plays')
    ep.shot('p06-playing')
    ep.adb('shell', 'input', 'keyevent', 'KEYCODE_BACK')
    time.sleep(2)
    ensure_app()

    home()
    pause(1.5, 'home with the mini player')
    any_tap(['الإعدادات', 'settings'], 5, 'settings')
    pause(2, 'settings opened')
    ep.shot('p07-settings')

    if not any_tap(['المظهر', 'appearance'], 5, 'appearance category'):
        ep.log('WARN: appearance not reachable, staying on settings')
    pause(2, 'appearance settled')
    ep.shot('p08-appearance')

    any_tap(['مظهر التطبيق', 'app theme'], 4, 'app theme row')
    pause(2, 'theme options settled')
    ep.shot('p09-theme-options')

    if not any_tap(['المظهر الفاتح', 'light theme'], 5, 'switch to light theme'):
        any_tap(['المظهر الداكن', 'dark theme'], 5, 'switch to dark theme')
    pause(4, 'new theme visible')
    ep.shot('p10-theme-switched')


def main():
    ep.boot_wait()
    set_arabic_locale()
    prepare_library()
    ep.log('rebooting so the boot media scan indexes the library')
    ep.adb('reboot')
    time.sleep(5)
    ep.boot_wait()

    if not ep.install():
        ep.log('FAILED: could not install an APK')
        return 1
    ep.grant()
    ep.adb('shell', 'am', 'start', '-n', '%s/%s' % (ep.state['pkg'], ep.ACT))
    time.sleep(12)
    run_wizard_localized()
    for _ in range(30):
        if not (ep.has('الخطوة') or ep.has('step ')):
            break
        ep.log('still in the setup flow, waiting')
        time.sleep(3)
    ep.dismiss_dialogs()
    home()
    pause(6, 'library settles after the wizard')
    prepare_app_state()

    proc = start_recording()
    try:
        record_sequence()
    finally:
        size = stop_recording(proc)
    if size <= 0:
        ep.log('FAILED: no recording produced')
        return 1
    return 0


if __name__ == '__main__':
    try:
        sys.exit(main())
    except Exception as exc:
        ep.log('EXCEPTION %r' % exc)
        sys.exit(1)
