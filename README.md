# NetSky

the living room, rewired.

[![version 1.7.19](https://img.shields.io/badge/version-1.7.19-5CE1FF?style=flat-square)](https://github.com/damianraine/netsky/releases/download/continuous/netsky.apk)
[![download netsky.apk](https://img.shields.io/badge/download-netsky.apk-F2C14E?style=flat-square)](https://github.com/damianraine/netsky/releases/download/continuous/netsky.apk)
[![license Apache-2.0](https://img.shields.io/badge/license-Apache--2.0-F6F3EA?style=flat-square)](LICENSE)
[![Android 6.0+](https://img.shields.io/badge/Android-6.0%2B-7DFFB3?style=flat-square)](#requirements)
[![Kotlin 2.4](https://img.shields.io/badge/Kotlin-2.4-9AABC0?style=flat-square)](#build-it-yourself)

A Fire TV and Android TV app for the servers you already run. Jellyfin, Emby, or Plex for the shelves. TVHeadend for the guide. A retro surf built out of your own libraries. No account with us, and no posters of ours.

Not affiliated with Netflix, Sky, Amazon, Jellyfin, Emby, Plex, or TVHeadend. Those names belong to their owners.

## Download

The installable build is published by GitHub Actions. It is not stored in git.

**[Download netsky.apk](https://github.com/damianraine/netsky/releases/download/continuous/netsky.apk)**

That address stays put. Every push to `main` rebuilds the file and replaces it on the prerelease tag `continuous`. A tag such as `v1.7.19` also publishes a numbered release, marked latest, with the same asset name.

The APK is signed with the public sideload key in `app/netsky-sideload.jks` (password `netsky-sideload`). It is not an Amazon Appstore signature. Builds before 1.7.1 used a new key each time, and a phone copy signed with a different key cannot be updated in place. Android then says the app cannot be installed. NetSky opens uninstall when the signatures do not match. Uninstall once, then install this file. Later updates install over the top. If the link answers 404, the workflow is still running.

Sideload it if you want. There is no warranty, and nobody has checked it on your television. It might not connect, it might look wrong, and a later build might behave differently. See [No warranty](#no-warranty).

```bash
adb connect <fire-tv>
adb install -r netsky.apk
```

## Requirements

| | |
| --- | --- |
| Device | Fire TV, Android TV, or an Android phone. The app is landscape. `minSdk` 23 (Android 6.0). |
| On demand | A Jellyfin server you can reach. Sign-in is username and password. The token stays in the Android keystore. |
| Live | TVHeadend, usually on port 9981. The usual login is HTTP Digest, which is what NetSky sends. Basic is accepted too. |
| Both at once | The setup screen keeps Jellyfin and TVHeadend side by side. Sign in to either or both, then come in. |
| Preview | No server required. The titles in preview are fiction, and the cards are type, not downloaded art. |

On first boot, with nothing saved, you pick Jellyfin, Emby, Plex, or live TV, then sign in. One library server at a time. Signing into another replaces it. Live TV stays. NetSky still listens for Jellyfin's `"who is JellyfinServer?"` hello and knocks on the local /24 for Jellyfin and TVHeadend. Emby and Plex are typed, or Plex can be left blank so it uses the server on that account. A text field does not open the keyboard until you tap it. **Done, hide keyboard** puts it away. A phone that already has NetSky signed with a different key cannot update in place. The app says so and opens uninstall. After that one uninstall, later updates install over the top.

## What you can do

**Home.** A black billboard, then rows of posters. Continue Watching, Next Up, and the other headings are titles, not buttons. A TV episode on Continue Watching or Next Up shows the **series poster**, with the episode name underneath (`S2 E4 · The Bell`). Films keep their own poster. Next Up opens that episode's season straight away. The seasons stay on the device, so the next visit does not wait on the server. The holly, garland, bauble, and snowflake sit in their own strip. Home, Movies, Shows, and the rest of the menu are on the bar underneath, so the leaves do not cover the words. Moving along a row moves one poster at a time. Settings has three looks, Cinema, Harbour, and Ember, and the home rows can be moved up and down. A show that still has episodes shows a progress bar, not a badge over the poster. Christmas uses the show poster, not a frame from an episode. If Jellyfin or Emby has a theme song, or an audio file in the folder, it plays on the title page before you press Play. Leaving a live channel returns you to that channel on the guide.

**Shows and Movies.** Each has an A to Z rail down the side, and the genres for that kind of title live on the page. Open a letter, or a genre, and skim.

**My List.** Favourites from the library server, plus anything saved on the device.

**Search.** Its own page. It is not a box sitting on Home.

**A title.** Resume, play from the start, mark watched or unwatched, favourite, go to the series, and the episodes of a show. On a phone the synopsis sits under the picture, across the width of the screen, instead of a few faded lines. Download a copy of your own file for later, and cancel it if you change your mind. Settings can browse to a folder, or you can type a path. Blank means the app's private storage. When NetSky opens it asks the saved servers. If they do not answer, you can try again or go offline. Offline shows the films and episodes already on the device, in Movies and Shows rows, and they play without the server. If nothing has been signed in, it asks you to connect to a server.

**Playback.** Tap the picture, or press up, and a bar comes up: play, pause, skip back, skip on, audio, subtitles, speed, and Stats. Stats lists the stream and every audio and video track, including ones this television cannot decode. The bar leaves on its own. It does not sit on the film. Left and right, while the bar is hidden, skip ten seconds, and another press in the same moment jumps further. If Jellyfin has marked an intro, recap, or credits, a skip button appears for that stretch. When an episode finishes and you do not press anything, the next episode starts. Progress is reported back to Jellyfin.

**Live.** A now-and-next guide for the last 2 hours and the next 18 hours. A longer copy was crashing the television, so the week is not kept in memory. TVHeadend first for channels, programmes, and icons. A free XMLTV file you supply can fill gaps. A free logo folder you host is last. If the sign-in fails, the card says why: bad password, no API access, nothing listening, or the address could not be found. The stream address is left alone. AC-3 plays on the television. MPEG Layer II, which this stick cannot decode, is decoded in the app on Android 8 and newer. The picture is left alone.

**Surf.** Themed channels built from your library — Comedy first, then seasonal Xmas Movies and Xmas TV, decades, genres, kids stations, and Friends. Reset Surf clears the saved lineup and builds a fresh guide from the current library. Open a channel to play it; while Surf is playing you can pause or change channel, but not seek or skip — it behaves like live TV. Each channel has a 12-hour guide with start times, and the gold line moves through it. When the 12 hours are up the order is shuffled and the guide starts again. Open a listing and that channel keeps playing into the next one. Settings has Reset Surf, which throws the saved channels away and loads the library again. Xmas stations follow the same season as home. Halloween and Bonfire Night come and go with their own fortnight.

**Seasons.** From 15 October through 5 November the house is Halloween, and Bonfire Night burns across that same stretch, with an ember look on 1–5 November. Christmas starts the morning after Bonfire Night, 6 November, and stays through Twelfth Night, 6 January. Those shelves only hold the matching shows and films. A title you finish this year steps off the shelf until next year.

## Pictures

Posters, backdrops, and title logos come from **your Jellyfin, Emby, or Plex server**. Channel icons and programme stills come from **TVHeadend**, then from a free XMLTV file you supply, then from a free logo folder you host. If none of those answer, you get the title and nothing else.

NetSky does not call a poster catalogue, and it does not ship broadcaster logos. The [picons](https://github.com/picons/picons) collection is GPL-3 and is not included. Point the logo setting at a copy you are allowed to use.

The full rules are in [docs/pictures.md](docs/pictures.md).

## What stays on the device

Passwords and the library token are stored in the Android keystore when you ask NetSky to remember them. They are not written into logs. `allowBackup` is off. Clearing the saved servers forgets them. A download is a file in the folder you chose, or in the app's private storage.

## Build it yourself

JDK 21, the Android SDK, and the wrapper in this repo.

```bash
./gradlew :core:test :app:assembleRelease
```

The release APK is `app/build/outputs/apk/release/netsky.apk`. `compileSdk` is 37 (the installed platform is `android-37.2`). `targetSdk` is 36. Kotlin 2.4.

GitHub Actions runs that on every push and pull request. Pushes to `main`, and tags named `v*`, also publish `netsky.apk`. Pull requests only upload an Actions artifact.

## Versions

| | |
| --- | --- |
| App | 1.7.20 (versionCode 29) locally; continuous builds on `main` use an auto `versionCode` from commit count / run number and `versionName` `1.7.(versionCode - 9)` in the release notes |
| Sideload URL | [continuous/netsky.apk](https://github.com/damianraine/netsky/releases/download/continuous/netsky.apk) |
| Numbered releases | Tag `v*` on `main`. The asset name is still `netsky.apk`. |

## No warranty

NetSky is offered as it is. There is no warranty of any kind, express or implied, including any warranty that it works, that it will keep working, that it is fit for a particular television, or that it will not lose your place in a film.

It is a side project that talks to Jellyfin and TVHeadend on a network the author does not control. Your servers, your passwords, your files, your remote. If it fails to sign in, plays the wrong thing, or does something surprising, that is on the software, and the remedy is to uninstall it.

The continuous APK is whatever `main` last built. It is not a finished product, it is not tested on every Fire TV, and it is signed with a CI debug key rather than a shop signature. Do not install it if you need something you can rely on.

The legal wording is the warranty disclaimer in the [Apache-2.0 licence](LICENSE).

## Licence

Code is [Apache-2.0](LICENSE). Third-party logo packs stay under their own licences. MPEG Layer II audio is decoded with FFmpeg, shipped as `libffmpegJNI.so` under LGPL-2.1-or-later. The library is `io.put:media3-ffmpeg-decoder`. It is not mixed into the Apache code.

Not affiliated with Netflix, Sky, Amazon, Jellyfin, or TVHeadend.
