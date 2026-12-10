# Overview

Tele is an Android TV client in `app/` that browses Telegram media through TDLib and hands video playback to MPVTube. It runs on TV boxes with a Leanback interface. JVM unit tests cover the mapper, paging, and parsing logic; nothing runs on a device in CI.

## What the app does

A user enters their own Telegram API credentials, signs in, and chooses Saved Messages or another chat. The app shows a grid of video items from that chat. Selecting an item forwards the message to `@reaperfiletolinkbot`, reads a playback URL from the reply, and opens MPVTube with that URL.

Selection and display live in Tele, which also hands the playback URL to the player. TDLib handles login, chat storage, and media files, while MPVTube plays the video. That split explains why the app carries native Telegram libraries without decoding or playback code.

Tele is a browser and a launcher. It does not send messages or edit chats, and it caches no video files.

## Main flows

### Sign in

[TdLibClient](architecture.md) receives TDLib updates. `TelegramAuthManager` walks the authorization states and exposes one `AuthUiState`. `AuthFragment` renders the current step. `MainActivity` shows the auth fragment first and swaps to `BrowseFragment` only after authorization succeeds.

### Browse

`MediaViewModel` owns a single `MediaUiState`. The sidebar rows come from four cross-chat searches intersected with chat order. The grid starts with four searches inside the selected chat and grows through paged history. Thumbnails are downloaded from TDLib file IDs and cached on disk.

### Play

`BrowseFragment` calls the repository to forward the selected message to the bot. A handler waits for a direct reply, extracts the URL, and starts an `ACTION_VIEW` intent aimed at `com.mpvtube.MainActivity`. A 30-second timer cancels a stalled request.

## Supported devices

Tele installs on Android 6.0 Marshmallow, API 23. Both Gradle modules declare `minSdk = 23`, and both native libraries are built for Android 23.

Playback needs MPVTube, which the project notes record as `minSdk 24`, Android 7.0 Nougat. Browsing works on API 23, while the full browse and play flow works from API 24 onward. The player source was not inspected here, so that floor comes from the notes rather than a build check.

Only ARM devices are supported. Use the `arm64-v8a` APK on 64-bit boxes and the `armeabi-v7a` APK on older 32-bit boxes. x86 emulators cannot load the native libraries. See [native TDLib](native-tdlib.md) for the file layout.

## Current state

Version code 3 and version name 0.1 are the literal values in `app/build.gradle.kts`. The published stable release is v0.1. The [release doc](release.md) describes how a new version ships. Native libraries make up about 75 percent of the debug APK; the measured sizes live in [native TDLib](native-tdlib.md).
