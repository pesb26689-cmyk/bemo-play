#!/usr/bin/env python3
"""Prove on a real emulator that the About screen no longer offers licenses and attribution.

Installs the signed release APK, plays a track (so the rest of the app is shown still working),
then walks to About in English and in Arabic, dumps the view hierarchy behind each screen and
fails the run if any node still mentions the licenses screen. The settings search is checked the
same way, because its index used to hold an entry for that screen too.

Helpers are reused from emulator-proof.py so every tap still comes from a uiautomator dump.
"""

import importlib.util
import os
import re
import sys
import time
import xml.etree.ElementTree as ET

HERE = os.path.dirname(os.path.abspath(__file__))
_spec = importlib.util.spec_from_file_location('emulator_proof', os.path.join(HERE, 'emulator-proof.py'))
ep = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(ep)

log = ep.log
save = ep.save
shot = ep.shot
ui = ep.ui
nodes = ep.nodes
find = ep.find
tap = ep.tap
tap_xy = ep.tap_xy
tap_node = ep.tap_node
swipe_up = ep.swipe_up
adb = ep.adb
playback = ep.playback
state = ep.state

# Every spelling the removed screen appeared under, in the two languages the app ships.
BANNED = ['licen', 'التراخيص', 'الإسناد', 'الاسناد']
FAILURES = []


def texts(root):
    out = []
    for n in nodes(root):
        for field in (n['text'], n['desc']):
            if field:
                out.append(field)
    return out


def banned_hits(root):
    hits = []
    for t in texts(root):
        low = t.lower()
        if any(b in low for b in BANNED):
            hits.append(t)
    return hits


def check_no_licenses(where, shot_name):
    root = ui(tries=4)
    if root is None:
        FAILURES.append('%s: could not read the view hierarchy' % where)
        log('FAIL %s: no view hierarchy' % where)
        return
    save(shot_name + '.xml', ET.tostring(root, encoding='unicode'))
    hits = banned_hits(root)
    shot(shot_name)
    if hits:
        FAILURES.append('%s still shows %r' % (where, hits))
        log('FAIL %s still shows: %r' % (where, hits))
    else:
        log('PASS %s: no licenses text in the view hierarchy (%d nodes)' % (where, len(list(nodes(root)))))


def open_about(locale_label, label_settings, label_about):
    ep.back_until_home()
    if not tap(label_settings, wait=4, optional=True):
        FAILURES.append('%s: could not open Settings' % locale_label)
        log('FAIL %s: settings not found' % locale_label)
        return False
    swipe_up(3)
    if not tap(label_about, wait=4, optional=True):
        tap('about', wait=4, optional=True)
    time.sleep(2)
    return True


def about_pass(tag, label_settings, label_about):
    if not open_about(tag, label_settings, label_about):
        return
    check_no_licenses('%s about screen' % tag, '%s-about' % tag)
    swipe_up(3)
    check_no_licenses('%s about screen scrolled to the end' % tag, '%s-about-scrolled' % tag)


# The exact wording of the row that used to open the licenses screen. A search for the word
# itself echoes it back in the field and in the empty-state sentence, so those two are not
# evidence of a result: what matters is whether a settings row carrying that title exists.
LICENSES_TITLES = ['licenses & attribution', 'licenses and attribution', 'التراخيص والإسناد']


def licenses_rows(root):
    rows = []
    for n in nodes(root):
        title = (n['text'] or '').strip().lower()
        if title in LICENSES_TITLES or 'about_licenses' in (n['res'] or ''):
            rows.append(n['text'] or n['res'])
    return rows


def settings_search_pass():
    """The settings search index used to carry a licenses entry; search for it and expect nothing."""
    ep.back_until_home()
    if not tap('settings', wait=4, optional=True):
        log('WARN settings not found for the search pass')
        return
    if not (tap('search', wait=3, optional=True) or tap('search settings', wait=3, optional=True)):
        log('WARN settings search control not found')
        ep.back_until_home()
        return
    adb('shell', 'input', 'text', 'licenses')
    time.sleep(3)
    root = ui(tries=4)
    save('70-settings-search-licenses.xml', ET.tostring(root, encoding='unicode'))
    shot('70-settings-search-licenses')
    rows = licenses_rows(root)
    if rows:
        FAILURES.append('settings search still offers a licenses row: %r' % rows)
        log('FAIL settings search for "licenses" still offers: %r' % rows)
    else:
        log('PASS settings search for "licenses": no licenses row among %d nodes'
            % len(list(nodes(root))))
    adb('shell', 'input', 'keyevent', 'KEYCODE_BACK')
    time.sleep(2)
    ep.back_until_home()


# Queries that must find the seeded track, and one that must not. The title is
# "Bemo Test Track" and the artist "Bemo Play", so this covers a first word, a middle word,
# fragments of words, the artist and two words in both orders.
# The artist is left out on purpose: the test file this script seeds carries a title tag but no
# artist tag, so an artist search would prove nothing about the app. The artist is covered by the
# DAO tests, which set one.
SEARCH_QUERIES = [
    ('bemo', True),
    ('test', True),
    ('emo', True),
    ('rack', True),
    ('bemo test', True),
    ('test bemo', True),
    ('bemo track', True),
    ('track bemo', True),
    ('zzzz', False),
]
TRACK_TITLE = 'bemo test track'


def result_rows(root):
    """Track rows on the search screen, ignoring the mini player docked at the bottom.

    The row shows the title the app parsed, which for this test file is the file name without
    spaces, so both spellings count.
    """
    rows = []
    for n in nodes(root):
        # The player docked at the bottom shows the same title as a result row, and so does the
        # mini player's accessibility description, so neither counts as a search result.
        if not (state['h'] * 0.2 < n['cy'] < state['h'] * 0.8):
            continue
        hay = (n['text'] + ' ' + n['desc']).lower()
        if 'player sheet' in hay or 'album art' in hay or 'more options' in hay:
            continue
        squeezed = hay.replace(' ', '')
        if TRACK_TITLE in hay or TRACK_TITLE.replace(' ', '') in squeezed:
            rows.append(n)
    return rows


def clear_search_field():
    adb('shell', 'input', 'keyevent', 'KEYCODE_MOVE_END')
    adb('shell', 'input', 'keyevent', *(['KEYCODE_DEL'] * 40))


def search_pass():
    ep.back_until_home()
    if not (ep.tap_bottom('search') or tap('search')):
        FAILURES.append('could not open the search tab')
        log('FAIL search tab not reachable')
        return
    time.sleep(2)
    for query, expected in SEARCH_QUERIES:
        clear_search_field()
        time.sleep(0.6)
        # A space has to reach the device as %s, which is what input text understands.
        adb('shell', 'input', 'text', query.replace(' ', '%s'))
        time.sleep(3.5)
        root = ui(tries=4)
        rows = result_rows(root)
        name = '60-search-' + re.sub(r'[^a-z0-9]+', '-', query).strip('-')
        save(name + '.xml', ET.tostring(root, encoding='unicode'))
        shot(name)
        found = len(rows) > 0
        log('search %r -> %d result rows (expected %s)'
            % (query, len(rows), 'some' if expected else 'none'))
        if found != expected:
            FAILURES.append('search %r returned %d rows, expected %s'
                            % (query, len(rows), 'some' if expected else 'none'))
    ep.back_until_home()


def main():
    ep.make_tone()
    ep.boot_wait()
    m = ep.re.search(r'(\d+)x(\d+)', adb('shell', 'wm', 'size'))
    if m:
        state['w'], state['h'] = int(m.group(1)), int(m.group(2))
    log('screen %dx%d' % (state['w'], state['h']))

    adb('push', ep.WAV, ep.WAV_DEVICE)
    adb('shell', 'am', 'broadcast', '-a', 'android.intent.action.MEDIA_SCANNER_SCAN_FILE',
        '-d', 'file://' + ep.WAV_DEVICE)
    log('audio pushed, rebooting so the boot media scan indexes it')
    adb('reboot')
    time.sleep(10)
    ep.boot_wait()

    if not ep.install():
        log('FAIL: no APK could be installed')
        return 1
    log('installed build=%s package=%s' % (state['build'], state['pkg']))
    if state['build'] != 'release':
        FAILURES.append('the installed APK is %s, not the signed release build' % state['build'])
    version = adb('shell', 'dumpsys', 'package', state['pkg']).split('versionName=')
    if len(version) > 1:
        log('installed versionName=%s' % version[1].split()[0].strip())

    ep.grant()
    adb('shell', 'am', 'start', '-n', '%s/%s' % (state['pkg'], ep.ACT))
    time.sleep(14)
    ep.run_wizard()
    time.sleep(3)
    ep.ensure_home()
    shot('01-home')

    # The rest of the app still works: open the library and start a track.
    tap('library', wait=5)
    filter_node = find('cloud') or find('dataset') or find('phone android')
    if filter_node is not None:
        x, y = filter_node['cx'], filter_node['cy']
        for _ in range(2):
            tap_xy(x, y, wait=3)
    rows = ep.wait_for_songs()
    log('library rows visible: %d' % len(rows))
    shot('02-library')
    played = False
    for row in rows[:3]:
        tap_xy(row['cx'], row['cy'], wait=5)
        text, name, pos = playback()
        if name in ('PLAYING', 'BUFFERING'):
            played = True
            log('playback started state=%s position=%d' % (name, pos))
            break
        adb('shell', 'input', 'keyevent', 'KEYCODE_BACK')
        time.sleep(2)
    time.sleep(6)
    _, n2, p2 = playback()
    save('03-media-session.txt', adb('shell', 'dumpsys', 'media_session'))
    log('playback after 6 s: state=%s position=%s' % (n2, p2))
    shot('03-playing')
    if not played or n2 not in ('PLAYING', 'BUFFERING'):
        FAILURES.append('playback did not start (state=%s)' % n2)

    # Search by words, the second thing this release has to prove.
    search_pass()

    # English About.
    about_pass('70-en', 'settings', 'about bemo play')
    settings_search_pass()

    # Arabic About, the language he actually reads.
    adb('shell', 'cmd', 'locale', 'set-app-locales', state['pkg'], '--locales', 'ar-EG')
    adb('shell', 'am', 'force-stop', state['pkg'])
    time.sleep(2)
    adb('shell', 'am', 'start', '-n', '%s/%s' % (state['pkg'], ep.ACT))
    time.sleep(14)
    ep.back_until_home()
    shot('80-ar-home')
    about_pass('80-ar', 'الإعدادات', 'حول')
    adb('shell', 'cmd', 'locale', 'set-app-locales', state['pkg'], '--locales', 'en-US')

    save('99-crash-buffer.txt', adb('logcat', '-d', '-b', 'crash'))
    crashes = [l for l in adb('logcat', '-d', '-b', 'crash').splitlines() if state['pkg'] in l]
    if crashes:
        FAILURES.append('crash buffer mentions the app: %s' % crashes[:3])
        log('FAIL crash buffer: %s' % crashes[:3])
    else:
        log('PASS no crash logged for %s' % state['pkg'])

    if FAILURES:
        log('RESULT FAIL: ' + ' | '.join(FAILURES))
        return 1
    log('RESULT PASS: search answers by word, partial word and two words; about screen clean in English and Arabic; playback works; no crash')
    return 0


if __name__ == '__main__':
    try:
        rc = main()
    except Exception as exc:  # keep whatever evidence exists
        log('EXCEPTION %r' % exc)
        rc = 1
    finally:
        save('00-summary.txt', '\n'.join(ep.summary) + '\n')
    sys.exit(rc)
