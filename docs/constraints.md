# Constraints

These are the limits and quirks a developer will hit. Each item states the observed behavior and links to the document that owns the detail.

## Platform limits

- Emulators cannot load the app. The bundle has no x86 or x86_64 libraries, so `System.loadLibrary` fails there. The [native doc](native-tdlib.md) lists the two supported ABIs.
- MPVTube requires API 24 while Tele declares `minSdk 23`. Playback therefore fails on API 23 devices even though Tele installs.
- Arm64 native libraries use 16 KB alignment and armv7 uses 4 KB. Any replacement bundle must preserve those values.

## Build and release

R8 and resource shrinking are disabled in `app/build.gradle.kts`. Enabling them requires keep rules for `org.drinkless.tdlib` and a device test, so the current APK stays large. The measured sizes are in [build and run](build-and-run.md).

Ktlint is a local helper and runs through `scripts/lint.py`. CI has no lint step.

`local.properties` holds signing keys. Adding Telegram API keys there compiles them into `BuildConfig` and into the uploaded APK. The [configuration doc](configuration.md) lists every key and the credential precedence.

An old keystore blob remains in commit `d1dffe5` under the name `release.keystore.b64`. The key was rotated, so the blob cannot sign current updates. Rewriting history to remove it was not attempted.

AGP prints an "unable to strip" message for four native libraries. Those libraries are already stripped, and the message is expected.

## Behavior quirks

Saved Messages is pinned to the first sidebar row even when it has no videos. The mapper can produce photo items, while the grid filters them to video types. That matches the partial photo support described in the project README.

TDLib result handlers run off the main thread. State changes go through `MutableStateFlow` and the UI collects them with `repeatOnLifecycle`. Toast messages created in callbacks are marshalled to the UI thread before display.

The fast-link request accepts only a direct reply from the bot to the forwarded message. An unrelated bot message containing a URL cannot satisfy the request.

## Open work

No test suite exists. Test dependencies were removed from the version catalog because no module wired them. Adding tests means wiring dependencies and writing the first suite.
