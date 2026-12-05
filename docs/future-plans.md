# Future plans

This file records a considered change, not a commitment. There is no date, owner, or estimate. Work starts only if a trigger in [Decision triggers](#decision-triggers) is met.

The subject is replacing the vendored Leanback UI with Compose for TV. TDLib, the data layer, and playback handoff stay out of scope.

## Why this is on the list

Leanback is deprecated. Its own release page says the artifact and its classes are deprecated and points to Compose for TV instead (Sourced: [Leanback releases](https://developer.android.com/jetpack/androidx/releases/leanback)). Official stable stopped at 1.2.0 in April 2025; `1.3.0-alpha02` appeared in June 2026. Tele does not use the official artifact. It carries a SmartTube 1.0.0 fork: about 225 Java files and 69.4k lines, with two Gradle modules (Measured: [fork survey](leanback-fork-survey.md)).

Compose for TV is stable and maintained. `androidx.tv:tv-material:1.1.0` and `androidx.tv:tv-foundation:1.0.0` shipped in May 2026, and core Compose 1.13 shipped in November 2026 (Sourced: [TV releases](https://developer.android.com/jetpack/androidx/releases/tv), [Compose November '26](https://developer.android.com/blog/posts/jetpack-compose-november-2026-release)).

Deprecation is not removal. The current build passes, so this is a planned consideration rather than an urgent fix.

## Side by side

| Area | Now: Leanback 1.0.0 fork | Compose for TV | Effect on Tele |
|---|---|---|---|
| Upstream | Deprecated; fork frozen at 1.0.0 | Stable 1.1.0 / 1.0.0, active releases | Benefit: maintained library instead of a fork |
| Source | ~225 Java files, ~69.4k lines, 5 XML layouts | Kotlin composables, no presenters | Could delete a whole module and most of that code |
| Modules | `:app` plus `:leanback-1.0.0` | One module | Simpler build; no fork checklist |
| Screen model | `BrowseSupportFragment`, `ArrayObjectAdapter`, `ListRowPresenter`, `DiffCallback` | `BrowseScreen` with `LazyColumn` / `LazyRow` | Much less boilerplate |
| State | `StateFlow` plus `repeatOnLifecycle` in fragments | `StateFlow` plus `collectAsStateWithLifecycle` | Small win; ViewModels can stay |
| D-pad focus | Focus, row memory, and pivot handled by Leanback | `FocusRequester`, `focusRestorer()`, `BringIntoViewSpec` | Main cost; must rebuild behavior |
| Lists | `GridLayoutManager`, `HorizontalGridView` | Standard lazy layouts with focus positioning since Foundation 1.7.0 | Similar recycling, less code |
| Pagination | Four searches, `GetChatHistory`, generation guards | Keep the ViewModel, or adopt Paging 3 | Data layer need not change |
| Images | Glide 5.0.10 with a custom rounded-corner transform | Coil `AsyncImage` is the official path | Add Coil, or keep Glide behind a small wrapper |
| Dialogs | Three `DialogFragment`s plus XML | Compose `Dialog` | Three layouts can go |
| Auth form | `EditText` plus `TextWatcher` | `TextFieldState`, `KeyboardActions`, `onPreviewKeyEvent` | TV text entry needs Back/Escape handling |
| Playback | `ACTION_VIEW` to `com.mpvtube.MainActivity` | Same intent; Media3 only for in-app playback | No change needed |
| Theming | XML themes and colors | `TvMaterialTheme` tokens with focus scale and glow | Delete XML styles |
| APK size | Native TDLib is ~38.5 MB of ~52.6 MB uncompressed (Measured: [coverage](coverage.md)) | Adds Compose libs, removes fork dex | Likely modest net change; measure before deciding |
| SDK | compile 37, target 36, min 23 | min 21 supported; BOM 2026.11.01 needs compileSdk 37.1 | One compileSdk bump |
| Toolchain | Kotlin 2.5.0, Gradle 9.9.3, AGP 9.5.3 | Kotlin 2.2+, Compose compiler plugin, BOM 2026.11.01 | Add plugin and BOM; rest already fits |
| Testing | 12 JVM tests and 6 Python tests, no UI tests | Semantics-first Compose UI tests and previews | More screen coverage; TV still needed for focus |

## What does not change

- TDLib sources, `TdLibClient`, and the auth state machine internals
- `TeleRepository`, its four data sources, `MediaMapper`, and `TeleCache`
- Credential storage, the file-link bot, and the MPVTube intent
- The release workflow and Python helper scripts

This is a UI-layer rewrite. Any plan that touches the data layer is a separate piece of work.

## Staged plan if approved

1. **Decision gate.** Capture the current APK with `uv run scripts/apk.py analyze` and run a D-pad smoke test on the TV. Without a baseline, there is no way to tell whether the rewrite helped.
2. **Foundation.** Add the Compose BOM, compiler plugin, `tv-material`, `tv-foundation`, and Coil. Move compileSdk to 37.1. Add `TvTheme.kt` and one shared media card. Keep Leanback screens running beside the new ones.
3. **Leaf screens.** Replace the auth screen and the three dialogs first. They have no outbound navigation and are easy to verify. Handle Back/Escape in the auth text fields so the remote does not exit the screen.
4. **Browse.** Replace `BrowseFragment` with `BrowseScreen`. Drop the adapters and presenters in favour of `LazyColumn` and `LazyRow`. Add `focusRestorer()` to rows and a `BringIntoViewSpec` if the current pivot needs matching. `MediaViewModel` and the repository stay.
5. **Playback.** Leave the MPVTube intent as it is. Add Media3 `PlayerSurface` only if Tele ever plays video itself.
6. **Cleanup.** Delete `leanback-1.0.0`, the XML layouts, themes, fragments, and presenters. Re-run lint, both test suites, the release build, the APK size comparison, and a full D-pad pass on the TV.

## Costs and risks

Focus is the largest risk. Leanback supplied behaviour that Compose requires you to declare, and a focus trap is easy to miss in code review. There is no x86 native library, so an emulator cannot load TDLib; the D-pad checks need a real TV.

The build changes are bounded: one compileSdk bump, one compiler plugin, a BOM, and an image-loading choice. APK size is unknown until measured; native libraries dominate the package, so deleting the fork may not move the total much.

No schedule is recorded here. A rewrite is only worth doing when the benefits below outweigh the focus testing time.

## Decision triggers

Revisit this plan when any of these happens:

- A TV feature Tele needs is blocked by Leanback or by the frozen fork.
- The fork needs a fix that upstream will not provide.
- Screen-level UI tests or previews become worth the setup cost.
- Compose for TV adds something Tele actually wants.

Do not migrate only because Leanback is deprecated. Deprecated code still builds and ships.

## Sources

- [Leanback release page](https://developer.android.com/jetpack/androidx/releases/leanback) — deprecation notice and version history
- [Compose for TV releases](https://developer.android.com/jetpack/androidx/releases/tv) — stable versions
- [Compose for TV guide](https://developer.android.com/training/tv/playback/compose) — setup, benefits, TV Material guidance
- [Migration guide](https://developer.android.com/training/tv/playback/leanback/migrate-to-compose) — fragment-by-fragment approach
- [Migration skill](https://developer.android.com/agents/skills/tv/leanback-to-compose-tv-migration/skill) — class mapping, focus handling, five phases
- [TV scrollable layouts](https://developer.android.com/training/tv/playback/compose/lists) — lazy layouts and `BringIntoViewSpec`
- [Compose November '26](https://developer.android.com/blog/posts/jetpack-compose-november-2026-release) — BOM 2026.11.01, Kotlin 2.2+, compileSdk 37.1
