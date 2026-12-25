# Changelog

All notable changes to Bemo Play are documented here.

## 0.5.4

### Player card

- The card is his picture, not an imitation of it: a rendered plate carries the glass note, the flowing ribbons, the equalizer and the lit cyan-to-magenta rim, and the title, artist, seek row and five controls are drawn live on top of it.
- The layout is built from the card's own width, so it fills the player the same way at any screen size: nothing is squeezed, nothing is clipped at the edges and the emblem never runs into the text.
- The title is read from the file's tags and is large enough to read at a glance; the artist sits under it in the same right-aligned block as the picture.
- The seek bar can be dragged and tapped, and the elapsed time follows the thumb while you drag.
- Play, previous, next, favourite and shuffle all work from the card, and shuffle lights up when it is on.

### Notification

- The media notification carries the same rendered card, laid out wide for the shade.
- The system's decorated header is gone, so the card is not boxed inside a second frame.

## 0.5.3

### About

- The licenses and attribution screen is gone: its row in About, its entry in the settings search and the screen itself were removed, so the interface no longer lists package names, versions, fonts or bundled data. The licence text and the third-party notices stay in the source repository, where the licence requires them.
- This build also carries the player card and notification work listed under 0.5.2, which was never published as its own release.

### Search

- Searching by words works again. A library whose search index was never created, or never filled, made every search come back empty: the index query failed and took the plain substring search down with it. The index is now created and filled when the app opens, and the substring search answers on its own even when the index cannot.
- Arabic words, fragments of words, a word from the middle of a title, the artist name and two words in either order all find the track.

## 0.5.2

### Player

- The player card is drawn to the design he sent: one rounded card with a cyan-to-magenta glowing edge over a deep blue field, the note emblem on the left, the title and artist stacked and right-aligned, the progress bar with a round thumb and the elapsed and total times at its ends, and five controls with the play in a glowing circle in the middle.

### Notifications

- The media notification shows the title and artist read from the file's tags, and falls back to the decoded file name, so a name with underscores no longer appears raw and "Unknown Artist" no longer appears at all.
- One play control: the duplicate play/pause action in the notification's action row is gone, so System UI's own play button is the only one.

## 0.4.0

### Interface

- New Bemo Play identity: obsidian background with a subtle gradient, glass cards, neon accents and the pink-to-lavender-to-pale-blue DAILY MIX banner.
- Home rebuilt around the reference layout: top bar with search, cloud and settings, the greeting row, the Your Mix card with its glow and shuffle action, the filter chips, the Discover card and the DAILY MIX banner.
- Normal type scale across Home, with the Your Mix area taking a proportionate share of the screen.
- Home content stays clear of the floating bottom bar.
- Full Arabic and right-to-left support across the rebuilt screens.

### Library and playback

- Track titles and artists are read from the files' tags; when a tag is missing the decoded file name is used, so Arabic names show as Arabic instead of percent-encoded text.
- Artist pictures can be set per artist and are kept wherever that artist appears.

### App

- Signed with the project release key, so updates install over the previous version.
- Visible surface carries only Bemo Play and بلال محمد; the licence and the original notices stay in the source, where the licence requires them.
