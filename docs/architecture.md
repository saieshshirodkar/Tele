# Architecture

`app/src/main/java/com/saiesh/tele/` holds 31 Kotlin files across four layers. This document names the layers and the rules that connect them. Flow details that a reader can verify in code stay out of the prose; the [overview](overview.md) gives the short version.

## Layers

| Layer | Path | Owns |
|---|---|---|
| App | `app/` | `TeleApp`, `MainActivity`, manifest entry points |
| Domain | `domain/` | Immutable models and the `TeleRepository` interface |
| Data | `data/` | TDLib sources, mapping, repository implementation, credential store |
| Core | `core/` | TDLib client singleton, auth state machine, disk cache |
| Presentation | `presentation/` | Fragments, view models, Leanback presenters, dialogs |

The Leanback UI comes from the local `leanback-1.0.0/` module. Two Gradle modules build in total. Verification commands and fork quirks live in the [Leanback fork doc](leanback-fork.md).

## Startup and ownership

`TeleApp` loads `libtdjni.so` and initializes `TeleCache` before any activity runs. `MainActivity` mounts `AuthFragment` at launch, observes the activity-scoped `AuthViewModel`, and replaces it with `BrowseFragment` once the auth step becomes authorized. Both fragments use the activity-scoped auth view model, so one `TelegramAuthManager` handles the TDLib state machine.

`MediaViewModel` is activity-scoped through `BrowseFragment`. It owns `MediaUiState` and all grid and sidebar updates. The repository and its four native source objects live inside that view model and shut down with it.

## Threading and state

TDLib calls result handlers off the main thread. Every repository callback mutates a `MutableStateFlow` through `update`, and the UI collects that flow with `repeatOnLifecycle` on the main thread. Toast messages created from callbacks are marshalled to the UI thread and guarded by `isAdded`.

Two generation counters prevent stale results. `loadGeneration` invalidates grid responses when the user switches chats. `sidebarGeneration` invalidates sidebar responses when a refresh supersedes an older one. Load-more responses use the `isLoadingMore` flag as a third guard.

## Data paths

Sidebar rows come from four cross-chat searches covering video, video note, animation, and document filters. The repository intersects those chat IDs with `GetChats` order, pins Saved Messages first, and resolves titles from `TeleCache` or `GetChat`. Title writes are batched into one cache file update.

For the grid, four `SearchChatMessages` calls load the first page. Later pages call `GetChatHistory` with `onlyLocal=true`, so scrolling does not trigger network requests. The mapper turns video, video note, video document, and animation messages into `MediaItem` values and filters everything else out.

Playback forwards one message to the bot and waits for a direct reply to the forwarded message. A bot message that merely contains a URL cannot satisfy the request. `extractFastLink` reads the "Download Link" line first, then falls back to a generic URL match.

Delete operations filter on both chat ID and message ID. New-message deduplication, load-more deduplication, and update-driven removal use the same pair.

## Cache and credentials

`TeleCache` uses Java serialization under `context.cacheDir`, with writes done through a temp file and rename so a kill mid-write cannot truncate the previous cache. It stores sidebar rows, per-chat media pages, chat titles (kept in memory after first read), the Saved Messages chat ID, and the user ID. Media cache files older than seven days are removed at startup and rejected on read.

`ApiCredentialsStore` keeps API ID and hash in plaintext `SharedPreferences`. `TelegramAuthManager` prefers those stored values and falls back to `BuildConfig` fields. The [configuration doc](configuration.md) lists every key and the [constraints doc](constraints.md) explains why credentials must stay out of `local.properties`.

## Native boundary

`org.drinkless.tdlib` holds generated Java bindings outside the app package. They must come from the same TDLib commit as the bundled `.so` files. JNI methods are registered through `JNI_OnLoad`, so exported `Java_org_drinkless_*` symbols are absent by design. The [native doc](native-tdlib.md) owns versions, file layout, and verification.
