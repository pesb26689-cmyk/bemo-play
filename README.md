<p align="center">
  <img src="assets/banner.png" alt="Bemo Play" width="100%"/>
</p>

<p align="center">
  <img src="assets/icon.png" alt="Bemo Play icon" width="112"/>
</p>

<h1 align="center">Bemo Play</h1>

<p align="center">
  مشغّل موسيقى أندرويد محلي أولًا · A local-first Android music player
</p>

<p align="center">
  تطوير <strong>بلال محمد</strong> · Developed by <strong>Belal Mohamed</strong>
</p>

<p align="center">
  <a href="https://github.com/pesb26689-cmyk/bemo-play/releases/latest"><img src="https://img.shields.io/github/v/release/pesb26689-cmyk/bemo-play?style=for-the-badge&label=version&color=8B5CF6" alt="Version"></a>
  <a href="https://github.com/pesb26689-cmyk/bemo-play/releases"><img src="https://img.shields.io/github/downloads/pesb26689-cmyk/bemo-play/bemo-play.apk/total?style=for-the-badge&label=downloads&color=FF57D2" alt="Downloads"></a>
  <img src="https://img.shields.io/badge/Android-11%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android 11+">
  <img src="https://img.shields.io/badge/License-GPLv3-blue?style=for-the-badge" alt="GPLv3">
  <img src="https://img.shields.io/badge/Languages-العربية%20%7C%20English-57D8FF?style=for-the-badge" alt="Arabic and English">
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android-11%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android 11+">
  <img src="https://img.shields.io/badge/License-GPLv3-blue?style=for-the-badge" alt="GPLv3">
</p>

<p align="center">
  <img src="assets/screenshots/home-en.jpg" alt="Home in English" width="19%"/>
  <img src="assets/screenshots/player-en.jpg" alt="Now playing" width="19%"/>
  <img src="assets/screenshots/library-en.jpg" alt="Library" width="19%"/>
  <img src="assets/screenshots/settings-en.jpg" alt="Settings" width="19%"/>
  <img src="assets/screenshots/about-en.jpg" alt="About" width="19%"/>
</p>

<p align="center">
  <img src="assets/screenshots/home-ar.jpg" alt="الرئيسية" width="19%"/>
  <img src="assets/screenshots/library-ar.jpg" alt="المكتبة" width="19%"/>
  <img src="assets/screenshots/settings-ar.jpg" alt="الإعدادات" width="19%"/>
  <img src="assets/screenshots/about-ar.jpg" alt="حول التطبيق" width="19%"/>
</p>

---

## العربية

### ما هو التطبيق

بيمو بلاي (Bemo Play) مشغّل موسيقى لأندرويد يشتغل على ملفاتك المحلية أولًا. يفتح مكتبتك من الجهاز، يشغّل الصوت بدون إنترنت، ويدعم مصادرك المستضافة ذاتيًا إذا حبيت. التطبيق مجاني، بدون إعلانات، وبدون حساب.

### أهم المزايا

| المجال | ما يقدمه
| --- | --- |
| التشغيل | محرك Media3، دعم FFmpeg، انتقال سلس بين المقاطع، تداخل صوتي، قائمة انتظار، تكرار عشوائي، مؤقت نوم، تشغيل ملفات خارجية
| المكتبة | فحص محلي لملفات MP3 وFLAC وAAC وOGG وWAV وM4A، تصنيف حسب الألبومات والفنانين والأنواع والمجلدات، المفضلة، قوائم التشغيل، الإحصاءات، تعديل البيانات الوصفية
| الاستضافة الذاتية | تسجيل ومزامنة Navidrome/Subsonic وJellyfin، بث مباشر، أغلفة، وتنزيلات خاصة بالتطبيق للاستماع دون إنترنت
| الكلمات | كلمات مدمجة، ملفات `.lrc` محلية، استيراد وتحرير، بحث اختياري عبر LRCLIB
| الصور | أغلفة محلية، استخراج ألوان الغلاف، صور فنانين مع إمكانية اختيار صورة خاصة لكل فنان
| الواجهة | Jetpack Compose، تصميم داكن بهوية بيمو بلاي، ودعم كامل للعربية والاتجاه من اليمين إلى اليسار
| النسخ الاحتياطي | الإعدادات وقوائم التشغيل والمفضلة والكلمات والإحصاءات وحالة التطبيق

### التركيب

1. نزّل أحدث ملف `app-release.apk` من صفحة الإصدارات في هذا المستودع.
2. افتح الملف على الجهاز، وإذا ظهر تحذير من أندرويد اسمح بالتثبيت من هذا المصدر.
3. ثبّت وافتح التطبيق، واتبع خطوات الإعداد الأولى للسماح بقراءة الصوت من الجهاز.

التحديثات تُثبّت فوق النسخة السابقة بدون حذف البيانات، لأن كل الإصدارات موقّعة بنفس مفتاح الإصدار.

---

## English

**Bemo Play is developed by Belal Mohamed (بلال محمد).**

### What it is

Bemo Play is an Android music player that puts your own files first. It opens the library on your device, plays offline, and can connect to a self-hosted music server if you run one. No ads, no account, no subscription.

### Features

| Area | Highlights |
| --- | --- |
| Playback | Media3 playback engine, FFmpeg support, gapless playback, crossfade, custom transitions, queue controls, shuffle, repeat, sleep timer, external file playback |
| Library | Local scanning for MP3, FLAC, AAC, OGG, WAV and M4A, albums, artists, genres, folders, favourites, playlists, listening stats, metadata editing |
| Self-hosted | Navidrome/Subsonic and Jellyfin sign-in, sync, streaming, artwork and app-private offline downloads |
| Lyrics | Embedded lyrics, local `.lrc` files, import and editing, optional LRCLIB lookup |
| Artwork | Local artwork, album-art palette extraction, artist pictures, including your own picture for any artist |
| Interface | Jetpack Compose, the Bemo Play dark identity, full Arabic and right-to-left support |
| Backup | Settings, playlists, favourites, lyrics, stats and app state |

### Install

1. Download the latest `app-release.apk` from this repository's releases.
2. Open it on the phone, and allow installing from this source if Android asks.
3. Install, open, and follow the first-run setup so the app can read audio from the device.

Updates install over the previous version without losing your data, because every build is signed with the same release key.

---

## Build and release

The project is built with Gradle and JDK 21. Everything the maintainer needs is in GitHub Actions, so a build never depends on one machine.

### On GitHub (the normal path)

| Workflow | What it does |
| --- | --- |
| `Baseline Build` | Runs the unit tests and builds the debug APK on every push to `main`. |
| `Emulator proof` | Builds the signed release APK, installs that exact file on an Android 14 emulator, drives the app through first-run setup, playback, Library, the player, Settings and About, repeats the pass in Arabic and at 200% font scale, captures screenshots and the crash and ANR buffers, and uploads both the evidence and the APK as artifacts. |

The release APK is signed with the project's release key, which lives in the repository secrets as `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` and `ANDROID_KEY_PASSWORD`. If those secrets are absent the workflow falls back to a throwaway key so a proof build still runs.

### Locally

```bash
git clone https://github.com/pesb26689-cmyk/bemo-play.git
cd bemo-play

# Debug build
JAVA_HOME=/usr/lib/jvm/java-21-openjdk ./gradlew :app:assembleDebug -Pbemo.enableAbiSplits=false

# Release build, signed with your own keystore
JAVA_HOME=/usr/lib/jvm/java-21-openjdk ./gradlew :app:assembleRelease -Pbemo.enableAbiSplits=false \
  -Pandroid.injected.signing.store.file=/path/to/release.jks \
  -Pandroid.injected.signing.store.password=YOUR_STORE_PASSWORD \
  -Pandroid.injected.signing.key.alias=YOUR_ALIAS \
  -Pandroid.injected.signing.key.password=YOUR_KEY_PASSWORD
```

The APK lands in `app/build/outputs/apk/release/app-release.apk`. The application id is `com.bemoplay.app`.

---

## Licence

Bemo Play is free software under the GNU General Public License, version 3.

It is a fork of an open-source Android music player released under the same licence. The original copyright notices, the licence text and the attribution required by the licence are kept in the source files and in the `LICENSE` file of this repository. They are part of the source, not of the app's interface.

Bemo Play is distributed in the hope that it will be useful, but without any warranty, without even the implied warranty of merchantability or fitness for a particular purpose. See the licence text for the full terms.
