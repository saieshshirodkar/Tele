# Constraints

These are the limits and quirks a developer will hit. Each item states the observed behavior and links to the document that owns the detail.

## Platform limits

- Emulators cannot load the app. The bundle has no x86 or x86_64 libraries, so `System.loadLibrary` fails there. The [native doc](native-tdlib.md) lists the two supported ABIs.
- MPVTube requires API 24 while Tele declares `minSdk 23`. Playback therefore fails on API 23 devices even though Tele installs.
- Arm64 native libraries use 16 KB alignment and armv7 uses 4 KB. Any replacement bundle must preserve those values.

## Build and release

R8 minification and resource shrinking are enabled in `app/build.gradle.kts`, with a package-wide keep for `org.drinkless.tdlib` (JNI registration) and full keeps for the two serialized cache models in `app/proguard-rules.pro`. Release APKs dropped by about 3.1 MB per split after enabling both. A device smoke test (login, grid, thumbnails, fast link, delete) is still required before trusting an optimized build on hardware. The measured sizes are in [build and run](build-and-run.md).

Ktlint is a local helper and runs through `scripts/lint.py`. CI has no lint step. The vendored Leanback fork needs its own verification checklist before any swap or edit; see the [fork doc](leanback-fork.md).

`local.properties` holds signing keys. Adding Telegram API keys there compiles them into `BuildConfig` and into the uploaded APK. The [configuration doc](configuration.md) lists every key and the credential precedence.

An old keystore blob remains in commit `d1dffe5` under the name `release.keystore.b64`. The key was rotated, so the blob cannot sign current updates. Rewriting history to remove it was not attempted.

AGP prints an "unable to strip" message for four native libraries. Those libraries are already stripped, and the message is expected.

## R8 status and plan

R8 is disabled in the release build. `app/build.gradle.kts` sets `isMinifyEnabled = false` and configures no resource shrinking, so the universal release file is 42,946,459 bytes.

Android guidance is to enable code and resource optimization for the final release build. From AGP 9.3 the preferred form is `optimization { enable = true }` in the release build type, with keep rules in `src/main/keepRules/*.keep`. The legacy `isMinifyEnabled` and `isShrinkResources` pair still works. Optimized resource shrinking is automatic from AGP 9.0, and full mode has been the default since AGP 8.0, so `android.enableR8.fullMode=false` must stay absent. Sources: [enable app optimization](https://developer.android.com/topic/performance/app-optimization/enable-app-optimization) and [add keep rules](https://developer.android.com/topic/performance/app-optimization/add-keep-rules).

TDLib needs explicit rules. The default Android rule `-keepclasseswithmembernames` preserves native method names only for classes that survive shrinking. TDLib registers methods through `RegisterNatives` and constructs `TdApi` objects from JNI. A package-wide `-keep class org.drinkless.tdlib.** { *; }` with `-dontwarn org.drinkless.tdlib.**` is the safer starting point, and the `tdlib-android` AAR ships those rules in its [setup guidance](https://tdlib-android.vercel.app/setup). AGP 9.1 repackages classes by default, which makes keeping the `org.drinkless.tdlib` package important for JNI class lookups.

Keep rules should stay targeted. Android recommends `keepclassmembers` over a bare `keep` and treats package-wide rules as a temporary step while enabling optimization. The `org.drinkless.tdlib` package is one JNI boundary, so keeping that package is narrower than a global `-keep class ** { *; }`. A global rule would disable shrinking across the app and hide real gaps.

Debug stays unminified so stack traces remain readable. Store `mapping.txt` from each optimized release in a private artifact store and never commit it; release stack traces need that file for retracing. A device smoke test of login, grid, thumbnails, fast link, and delete is required before shipping an optimized build. Sources: [troubleshoot optimization](https://developer.android.com/topic/performance/app-optimization/troubleshoot-the-optimization) and [keep rules](https://developer.android.com/topic/performance/app-optimization/add-keep-rules).

The leanback fork declares no consumer rules, and `app/proguard-rules.pro` is still the template. Enabling R8 without a device test risks missing JNI entry points or removed update classes. This is a planned change, not part of the current build.

## Behavior quirks

Saved Messages is pinned to the first sidebar row even when it has no videos. The mapper skips photo messages, so only video, video note, video document, and animation items reach the grid.

TDLib result handlers run off the main thread. State changes go through `MutableStateFlow` and the UI collects them with `repeatOnLifecycle`. Toast messages created in callbacks are marshalled to the UI thread before display.

The fast-link request accepts only a direct reply from the bot to the forwarded message. An unrelated bot message containing a URL cannot satisfy the request.

## Open work

JVM unit tests cover the mapper, paging helpers, fast-link parser, cache key handling, credential encoding, and duration formatting. The ViewModels, repository orchestration, TDLib sources, and cache persistence have no tests yet. There is no instrumented test source set, because the bundle ships no x86 native libraries for an emulator to load.
