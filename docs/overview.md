# Overview

Tele is an Android TV client in `app/` that browses Telegram media through TDLib and hands video playback to MPVTube. It runs on TV boxes with a Leanback interface and has no test suite.

## What the app does

A user enters their own Telegram API credentials, signs in, and chooses Saved Messages or another chat. The app shows a grid of video items from that chat. Selecting an item forwards the message to `@StreamVaultProBot`, reads a playback URL from the reply, and opens MPVTube with that URL.

Selection and display live in Tele, which also hands the playback URL to the player. TDLib handles login, chat storage, and media files, while MPVTube plays the video. That split explains why the app carries native Telegram libraries without decoding or playback code.

Tele is a browser and a launcher. It does not send messages or edit chats, and it caches no video files.

## Main flows

### Sign in

[TgLibClient](architecture.md) receives TDLib updates. `TelegramAuthManager` walks the authorization states and exposes one `AuthUiState`. `AuthFragment` renders the current step. `MainActivity` shows the auth fragment first and swaps to `BrowseFragment` only after authorization succeeds.

### Browse

`MediaViewModel` owns a single `MediaUiState`. The sidebar rows come from four cross-chat searches intersected with chat order. The grid starts with four searches inside the selected chat and grows through paged history. Thumbnails are downloaded from TDLib file IDs and cached on disk.

### Play

`BrowseFragment` calls the repository to forward the selected message to the bot. A handler waits for a direct reply, extracts the URL, and starts an `ACTION_VIEW` intent aimed at `com.mpvtube.MainActivity`. A 30-second timer cancels a stalled request.

## Current state

Version code 3 and version name 0.1 are the literal values in `app/build.gradle.kts`. The published stable release is v0.1. The [release doc](release.md) describes how a new version ships. Native libraries make up about 75 percent of the debug APK; the measured sizes live in [native TDLib](native-tdlib.md).
