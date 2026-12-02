# Leanback fork survey

A read-only inventory of `leanback-1.0.0/`, the vendored SmartTube fork of AndroidX Leanback. [Leanback fork](leanback-fork.md) owns the verification checklist and the replacement procedure; this document holds the detail behind those checks. All claims here are **Measured** from the tree at commit `e03d90f` unless labeled otherwise. Commands used were `find`, `wc`, `rg`, and direct reads of the Java and resource files. Nothing was changed in the fork.

## Scope

| Surface | Count | Command |
|---|---:|---|
| Java sources | 225 | `find leanback-1.0.0/src/main/java -name '*.java' \| wc -l` |
| Java lines | 69,425 | `find leanback-1.0.0/src/main/java -name '*.java' -print0 \| xargs -0 cat \| wc -l` |
| Resource files | 286 | `find leanback-1.0.0/src/main/res -type f \| wc -l` |
| Gradle modules | 2 | `rg -c '^include(' settings.gradle.kts` |

`settings.gradle.kts` includes only `:app` and `:leanback-1.0.0`. The app depends on the fork with `implementation(project(":leanback-1.0.0"))`; the version catalog has no `androidx.leanback:leanback` entry.

## Module setup

Base path: `leanback-1.0.0/`.

- `build.gradle.kts` applies `libs.plugins.android.library`, sets `namespace = "androidx.leanback"`, `compileSdk = 37`, `minSdk = 23`, and Java 11 source and target compatibility.
- Dependencies: `androidx.annotation`, `androidx.core`, `androidx.recyclerview`, `androidx.media`, `androidx.interpolator`, `androidx.fragment`, `androidx.activity`. There is no Kotlin plugin, no test dependency, and no consumer ProGuard rules.
- `gradle.properties` sets `android.builtInKotlin=false`.
- `src/main/AndroidManifest.xml` is an empty `<manifest>` tag. The fork adds no permissions or components; only the app manifest matters.

## Source inventory

Base path for every entry below: `leanback-1.0.0/src/main/java/`.

### androidx.leanback (1)

`package-info`, package documentation.

### androidx.leanback.animation (2)

`LogAccelerateInterpolator`, accelerating log interpolator. `LogDecelerateInterpolator`, decelerating log interpolator.

### androidx.leanback.app (43)

`BackgroundFragment`, fragment owning a background view. `BackgroundManager`, window and activity background drawable. `BaseFragment`, `BaseRowFragment`, `BaseRowSupportFragment`, `BaseSupportFragment`, internal bases for the platform and support fragment families. `BrandedFragment`, `BrandedSupportFragment`, branding and title header; `BrandedSupportFragment` owns `setTitle(CharSequence)`. `BrowseFragment`, platform browse UI. `BrowseSupportFragment`, support browse UI with sidebar rows and the app's superclass. `DetailsBackgroundVideoHelper`, internal details video coordination. `DetailsFragment`, `DetailsSupportFragment`, details UI. `DetailsFragmentBackgroundController`, `DetailsSupportFragmentBackgroundController`, details parallax and video controllers. `ErrorFragment`, `ErrorSupportFragment`, error screens. `FragmentUtil`, fragment shim. `GuidedStepFragment`, `GuidedStepSupportFragment`, `GuidedStepRootLayout`, guided-step flow. `HeadersFragment`, `HeadersSupportFragment`, sidebar. `ListRowDataAdapter`, bridges a row adapter to the headers adapter. `OnboardingFragment`, `OnboardingSupportFragment`, onboarding flow. `package-info`, docs. `PermissionHelper`, speech permission helper. `PlaybackFragment`, `PlaybackSupportFragment`, playback UI; the support variant carries a touch-layout patch. `PlaybackFragmentGlueHost`, `PlaybackSupportFragmentGlueHost`, glue hosts. `ProgressBarManager`, overlay progress bar. `RowsFragment`, `RowsSupportFragment`, rows UI; the support variant exposes `getVerticalGridView()`. `SearchFragment`, `SearchSupportFragment`, search UI. `VideoFragment`, `VideoSupportFragment`, SurfaceView playback fragments. `VideoFragmentGlueHost`, `VideoSupportFragmentGlueHost`, SurfaceHolder glue hosts. `VerticalGridFragment`, `VerticalGridSupportFragment`, vertical grid UI.

### androidx.leanback.database (1)

`CursorMapper`, maps the current `Cursor` row to an object.

### androidx.leanback.graphics (6)

`BoundsRule`, view-bounds update rules. `ColorFilterCache`, caches color filters by color and alpha. `ColorFilterDimmer`, dims through a color filter. `ColorOverlayDimmer`, dims a color and alpha for `Paint`. `CompositeDrawable`, multi-child drawable. `FitWidthBitmapDrawable`, width-fitting clipped bitmap.

### androidx.leanback.media (12)

`MediaControllerAdapter`, adapter over `MediaControllerCompat`. `MediaControllerGlue`, glue over `MediaControllerCompat`. `MediaPlayerAdapter`, `PlayerAdapter` over `MediaPlayer`. `MediaPlayerGlue`, playback glue with `MediaPlayer`. `PlaybackBannerControlGlue`, compact controls. `PlaybackBaseControlGlue`, `PlaybackControlGlue`, control glue bases. `PlaybackGlue`, binds a player to the host lifecycle. `PlaybackGlueHost`, host interface. `PlaybackTransportControlGlue`, transport controls. `PlayerAdapter`, abstract player. `SurfaceHolderGlueHost`, host exposing a `SurfaceHolder`.

### androidx.leanback.system (1)

`Settings`, global leanback preferences and runtime flags.

### androidx.leanback.transition (11)

`CustomChangeBounds`, `ChangeBounds` extension. `FadeAndShortSlide`, combined fade and slide. `LeanbackTransitionHelper`, loads transitions. `ParallaxTransition`, parallax during transitions. `Scale`, scale transition. `SlideKitkat`, API 19 slide. `SlideNoPropagation`, slide without propagation delays. `TransitionEpicenterCallback`, `TransitionHelper`, `TransitionListener`, `TranslationAnimationCreator`, transition helpers and callbacks.

### androidx.leanback.util (2)

`MathUtil`, math helpers. `StateMachine`, internal state machine.

### androidx.leanback.widget (141)

`AbstractDetailsDescriptionPresenter`, `AbstractMediaItemPresenter`, `AbstractMediaListHeaderPresenter`, presenters for details and media rows. `Action`, action model. `ActionPresenterSelector`, `ClassPresenterSelector`, `ControlButtonPresenterSelector`, `SinglePresenterSelector`, `PresenterSelector`, presenter selection. `ArrayObjectAdapter`, `CursorObjectAdapter`, `ObjectAdapter`, `SparseArrayObjectAdapter`, `ListRowDataAdapter` adapters. `BackgroundHelper`, `ForegroundHelper`, `RoundedRectHelper`, `RoundedRectHelperApi21`, `ShadowHelper`, `ShadowHelperApi21`, `StaticShadowHelper`, `ShadowOverlayHelper`, helper families for backgrounds, rounded corners, and shadows. `BaseCardView`, `ImageCardView`, `VideoSurfaceView`, `NonOverlappingFrameLayout`, `NonOverlappingLinearLayout`, `NonOverlappingLinearLayoutWithForeground`, `NonOverlappingRelativeLayout`, `NonOverlappingView`, `ScaleFrameLayout`, `BrowseFrameLayout`, `BrowseRowsFrameLayout`, view primitives. `BaseGridView`, `HorizontalGridView`, `VerticalGridView`, `Grid`, `GridLayoutManager`, `StaggeredGrid`, `StaggeredGridDefault`, grid model and RecyclerView layers. `BaseOnItemViewClickedListener`, `BaseOnItemViewSelectedListener`, `OnItemViewClickedListener`, `OnItemViewSelectedListener`, `OnActionClickedListener`, `OnChildLaidOutListener`, `OnChildSelectedListener`, `OnChildViewHolderSelectedListener`, callbacks. `BrowseRowsFrameLayout` is listed once above. `ControlBar`, `ControlBarPresenter`, action button bar. `DetailsOverviewLogoPresenter`, `DetailsOverviewRow`, `DetailsOverviewRowPresenter`, `DetailsOverviewSharedElementHelper`, `FullWidthDetailsOverviewRowPresenter`, `FullWidthDetailsOverviewSharedElementHelper`, `DetailsParallax`, `DetailsParallaxDrawable`, details row rendering. `DiffCallback`, item and content comparison. `DividerPresenter`, `DividerRow`, `SectionRow`, `InvisibleRowPresenter`, `PageRow`, `Row`, `ListRow`, `ListRowView`, `RowContainerView`, `RowPresenter`, `ListRowPresenter`, `HeaderItem`, `RowHeaderPresenter`, `RowHeaderView`, `SingleRow`, row models and renderers. `FacetProvider`, `FacetProviderAdapter`, `ItemAlignment`, `ItemAlignmentFacet`, `ItemAlignmentFacetHelper`, focus and alignment facets. `FocusHighlight`, `FocusHighlightHandler`, `FocusHighlightHelper`, `PersistentFocusWrapper`, focus behavior. `GuidanceStylingRelativeLayout`, `GuidanceStylist`, `GuidedAction`, `GuidedActionAdapter`, `GuidedActionAdapterGroup`, `GuidedActionAutofillSupport`, `GuidedActionDiffCallback`, `GuidedActionEditText`, `GuidedActionItemContainer`, `GuidedActionsRelativeLayout`, `GuidedActionsStylist`, `GuidedDatePickerAction`, guided-step views. `HeaderItem` and `ListRow` are listed above. `ItemBridgeAdapter`, `ItemBridgeAdapterShadowOverlayWrapper`, `Presenter`, `PresenterSwitcher`, `ViewHolderTask`, `ViewsStateBundle`, binding infrastructure. `MediaItemActionPresenter`, `MediaNowPlayingView`, `MediaRowFocusView`, `PlaybackControlsPresenter`, `PlaybackControlsRow`, `PlaybackControlsRowPresenter`, `PlaybackControlsRowView`, `PlaybackRowPresenter`, `PlaybackSeekDataProvider`, `PlaybackSeekUi`, `PlaybackTransportRowPresenter`, `PlaybackTransportRowView`, `ThumbsBar`, media playback widgets. `PagingIndicator`, `ResizingTextView`, `SearchBar`, `SearchEditText`, `SearchOrbView`, `SeekBar`, `SpeechOrbView`, `SpeechRecognitionCallback`, `StreamingTextView`, search and speech widgets. `TitleHelper`, `TitleView`, `TitleViewAdapter`, title overlay. `Parallax`, `ParallaxEffect`, `ParallaxTarget`, `RecyclerViewParallax`, parallax controllers. `Util`, `Visibility`, `WindowAlignment`, `ImeKeyMonitor`, `CheckableImageView`, `HorizontalHoverCardSwitcher`, `ListRowHoverCardView`, `SparseArrayObjectAdapter`, `FacetProviderAdapter`, miscellaneous helpers. `package-info`, docs.

`androidx.leanback.widget.picker` (5): `DatePicker`, `TimePicker`, `Picker`, `PickerColumn`, `PickerUtility`.

The app imports a small subset: `BrowseSupportFragment`, `ArrayObjectAdapter`, `DiffCallback`, `HeaderItem`, `ImageCardView`, `ItemBridgeAdapter`, `ListRow`, `ListRowPresenter`, both item-view listeners, `Presenter`, and `VerticalGridView`.

## API contracts the app relies on

All paths are relative to `leanback-1.0.0/src/main/java/`.

- `widget/DiffCallback.java`: abstract `areItemsTheSame(oldItem, newItem)` and `areContentsTheSame(oldItem, newItem)`. `getChangePayload` defaults to null. The app's two anonymous instances use `messageId` and `chatId` for identity and data-class equality for contents; neither overrides the payload method.
- `widget/ArrayObjectAdapter.java:240`, `setItems(List, DiffCallback)`: with a non-null callback it copies current items into `mOldItems`, runs `DiffUtil.calculateDiff` synchronously on the calling thread, replaces `mItems`, and dispatches range callbacks through `ObjectAdapter`. A null callback clears, adds all, and calls `notifyChanged()`. `isImmediateNotifySupported()` returns true. `ObjectAdapter.java:232` carries a `MOD:` change that removed `final` from `notifyItemRangeChanged(int,int)` and other notify methods, so subclass overrides exist in this fork only.
- `widget/ListRowPresenter.java:63`: `ViewHolder` extends `RowPresenter.ViewHolder` extends `Presenter.ViewHolder`. It is not a `RecyclerView.ViewHolder`. It owns `final HorizontalGridView mGridView` and exposes `getGridView()` at `:95`; `RowPresenter.ViewHolder` supplies `mRow` at `:148`, and `Presenter.ViewHolder` supplies `public final View view`. Kotlin's `listRowViewHolder.gridView` maps to `getGridView()`.
- `widget/ItemBridgeAdapter.java:101`: `ViewHolder` extends `RecyclerView.ViewHolder` and implements `FacetProvider`. `getViewHolder()` at `:118` returns the `Presenter.ViewHolder`. The correct unwrap chain in `BrowseFragment.focusMediaGrid` is `rowsGrid.findViewHolderForAdapterPosition(0)` → cast to `ItemBridgeAdapter.ViewHolder` → `getViewHolder()` → cast to `ListRowPresenter.ViewHolder` → `getGridView()`. A direct cast from the RecyclerView holder to `ListRowPresenter.ViewHolder` fails at runtime.
- `widget/Presenter.java:78`: `ViewHolder` implements `FacetProvider` and holds `public final View view` plus `getFacet` and `setFacet`. `Presenter` also implements `FacetProvider`. Abstract methods are `onCreateViewHolder(ViewGroup)`, `onBindViewHolder(ViewHolder,Object)`, and `onUnbindViewHolder(ViewHolder)`; the payload overload and attach and detach hooks are optional. Both app presenters return `Presenter.ViewHolder(cardView)`; `ImageCardView` declares no nested holder.
- `app/BrowseSupportFragment.java`: `setAdapter(ObjectAdapter)` at `:848` requires every item to be a `Row`, updates the wrapper, headers, and rows adapters, and returns early before the view exists. `setTitle(CharSequence)` is inherited from `BrandedSupportFragment.java:223`, which is why the app's bold `SpannableString` works. `HEADERS_ENABLED`, `HIDDEN`, and `DISABLED` are constants at `:697-703`; `setHeadersState` at `:1757` validates the range. `startHeadersTransition(false)` at `:980` is a no-op during a running transition or when already in the target state, and throws when headers are disabled. `isShowingHeaders()` at `:1000` reads `mShowingHeaders`. `getRowsSupportFragment()` at `:927` returns the current fragment only when it is a `RowsSupportFragment`, in which case `RowsSupportFragment.getVerticalGridView()` supplies the grid. Click and select listeners at `:910` and `:956` propagate into the rows adapter.
- `widget/VerticalGridView.java:41` extends `BaseGridView`, which extends `RecyclerView` at `widget/BaseGridView.java:39`. The app uses inherited `setSelectedPosition` at `:676`, `getSelectedPosition` at `:784`, `scrollToPosition` at `:1159`, `findViewHolderForAdapterPosition`, `getLayoutManager()`, `invalidate()`, and `requestFocus()`.
- `widget/ImageCardView.java:119` extends `BaseCardView`. The app uses `setMainImageDimensions`, `setTitleText`, `setContentText`, `setInfoAreaBackgroundColor`, `getMainImageView()` at `:297`, and the `mainImage` setter.
- `widget/HeaderItem.java:22` offers `(long,String)` and `(String)` constructors plus `getId()`, `getName()`, and description accessors. `widget/ListRow.java:20` extends `Row` with `(HeaderItem,ObjectAdapter)`, `(long,HeaderItem,ObjectAdapter)`, `(ObjectAdapter)`, and `getAdapter()`.
- Both `OnItemViewClickedListener` and `OnItemViewSelectedListener` extend their `BaseOnItemView*` counterparts parameterized on `Row`. The single abstract method takes `(Presenter.ViewHolder itemViewHolder, Object item, RowPresenter.ViewHolder rowViewHolder, Row row)`, which matches the app's four-parameter lambdas. Selection also fires on row change while focus stays in the headers, and `item` is null for an empty `ListRow`.

## Local changes

`rg -n 'MOD:'` finds 11 files: ten Java files and one resource file. `docs/leanback-fork.md` calls out ten files because it counts Java only. Paths below are relative to `leanback-1.0.0/src/main/`.

| File | Markers | Change |
|---|---|---|
| `java/androidx/leanback/app/BrowseSupportFragment.java` | `:1303` | Sidebar dock click calls `startHeadersTransitionInternal(true)`; touch support |
| `java/androidx/leanback/app/PlaybackSupportFragment.java` | `:724` | Calls `getVerticalGridView().fixTouchLayout()` on animation end to reset touch-mode position |
| `java/androidx/leanback/widget/BaseGridView.java` | `:1012`, `:1029`, `:1038` | Forces `FOCUS_SCROLL_ALIGNED` in `dispatchKeyEvent`; new public `fixTouchLayout()`; `dispatchTouchEvent` switches focus-scroll mode, skips the first touch, and excludes click UP |
| `java/androidx/leanback/widget/FocusHighlightHelper.java` | `:247` | Header focus zoom disabled; upstream `false` call commented out |
| `java/androidx/leanback/widget/GridLayoutManager.java` | 13 markers: `:1054-1057`, `:1449`, `:1616`, `:2233`, `:2283`, `:2308`, `:2332`, `:2450`, `:2477`, `:3298`, `:3308` | Overscroll fix and portrait-only horizontal scroll; portrait detection in `onMeasure`; NPE guard for null `mState`; broad try/catch around layout and scroll for Amazon, Ugoos, Asus tablet, Droidlogic, and Eltex Android 9 devices; wrap-around focus disabled in dialogs |
| `java/androidx/leanback/widget/ListRowPresenter.java` | `:266`, `:295`, `:580` | Single-tap video-open listener left commented out; `onUnbind` clears the touch listener; expanded-row top padding no longer varies with selection |
| `java/androidx/leanback/widget/ObjectAdapter.java` | `:232` | `final` removed from notify methods |
| `java/androidx/leanback/widget/RowHeaderPresenter.java` | `:157` | Null-safe header title via `setText(name)` and visibility based on `name != null`; upstream unconditional call commented out |
| `java/androidx/leanback/widget/SearchBar.java` | `:530`, `:620`, `:759` | Default search hint prefix hidden; no `IllegalStateException` when `RECORD_AUDIO` is unavailable; `SecurityException` from `SpeechRecognizer.startListening` swallowed with `printStackTrace()` |
| `java/androidx/leanback/widget/VerticalGridPresenter.java` | `:64`, `:92` | Single-tap touch listener commented out; `onUnbind` clears the touch listener |
| `res/values/values.xml` | `:1634` | `Widget.Leanback.PlaybackControlsButtonStyle` sets `android:focusableInTouchMode=false`; upstream `true` commented out |

`rg -n 'com.liskovsoft|Helpers|describedBy|sharedutils' leanback-1.0.0/src/main/java` returns no lines. `GuidedActionAdapter.java` has no `Helpers` import and no `describedBy` call; no `sharedutils/` directory exists. This confirms the cleanup described in [Leanback fork](leanback-fork.md).

## Resources

All 286 files live under `leanback-1.0.0/src/main/res/`.

| Folder group | Files |
|---|---:|
| `layout/` | 60 |
| `drawable-xhdpi-v4/` | 38 |
| `animator/` | 21 |
| `transition-v21/` | 18 |
| `drawable/`, `drawable-hdpi-v4/`, `drawable-mdpi-v4/`, `drawable-xxhdpi-v4/` | 10 / 9 / 9 / 9 |
| `animator-v21/` | 8 |
| `drawable-v21/` | 5 |
| `raw/` | 4 |
| `anim/` | 2 |
| `transition-v19/` | 2 |
| `values/values.xml` | 1 file, 620 named resources |
| `values-*/` | 90 folders: 85 locales plus `values-v18`, `-v19`, `-v21`, `-v22`, `-ldrtl-v17` |

Locales match the standard AndroidX Leanback set, from `af` through `zu`, including `b+sr+Latn`, `en-rXC`, and region variants such as `en-rAU`, `en-rCA`, `en-rGB`, `en-rIN`, `es-rUS`, `fr-rCA`, `pt-rBR`, `pt-rPT`, `zh-rCN`, `zh-rHK`, and `zh-rTW`.

Of the 60 layouts, 59 use the `lb_` prefix (`lb_browse_fragment.xml`, `lb_rows_fragment.xml`, `lb_list_row.xml`, `lb_image_card_view.xml`, `lb_headers_fragment.xml`, `lb_row_header.xml`, `lb_browse_title.xml`, `lb_title_view.xml`, and others). The exception is `layout/video_surface_fragment.xml`. Drawables, animators, transitions, and raw OGG voice prompts all use `lb_` names. The touch-mode style item at `values/values.xml:1634` is the only clearly custom resource change; the rest looks upstream.

`Theme.Leanback` is defined at `values/values.xml:1064`, parent `Theme.LeanbackBase` at `:1222`, whose parent is `android:Theme.Holo.NoActionBar`. Variants include `.Browse` at `:1145`, `.VerticalGrid` at `:1220`, `.Details`, `.GuidedStep`, and `.Onboarding`. `TextAppearance.Leanback.Title` is at `:1057`, under `TextAppearance.Leanback` at `:965`, which chains to `android:TextAppearance.Holo`. The app inherits `Theme.Leanback` for both styles in `app/src/main/res/values/themes.xml` and uses `TextAppearance.Leanback.Title` at `app/src/main/res/layout/fragment_auth.xml:15`.

## Hazards and quirks

- Fork-only APIs: `BaseGridView.fixTouchLayout()` and non-final `ObjectAdapter.notifyItemRangeChanged`. Neither exists upstream. A Maven swap breaks the fork's own `PlaybackSupportFragment` internals and any subclass overrides. App code stays on upstream-stable surfaces.
- Roughly 162 `@RestrictTo` annotations appear across `BaseGridView`, `GuidedActionAdapter`, the transition package, `Settings`, `util`, and `media`. Kotlin still compiles; Android Lint would flag external use.
- No reflection is used: no `Class.forName`, `getDeclaredMethod`, `setAccessible`, or `java.lang.reflect`. Version gating is plain `Build.VERSION.SDK_INT` checks at API 19, 21, 23, 24, and 28; `minSdk 23` covers all of them.
- `GridLayoutManager` catches `IndexOutOfBoundsException`, `NullPointerException`, `IllegalArgumentException`, `IllegalStateException`, `InflateException`, and `UnsupportedOperationException` in six places, printing stack traces and returning zero or partial results. Layout corruption can be silent; the catches are vendor workarounds.
- Known bug comments: `graphics/ColorFilterDimmer.java:98`, `transition/FadeAndShortSlide.java:41,230,261` (b/23718734, b/25375640), `widget/GuidedActionEditText.java:40` (b/26990627), `widget/HorizontalGridView.java:295`, `widget/Grid.java:149`, `widget/GridLayoutManager.java:590,1432,2812,3730`, `media/PlaybackControlGlue.java:425`, `widget/SearchOrbView.java:353`, `widget/ResizingTextView.java:80`, and `widget/GuidedActionAdapter.java:487`.
- The `SearchBar` speech path is degraded by design. Missing `RECORD_AUDIO` no longer throws, and recognizer `SecurityException` is swallowed. The app does not use `SearchSupportFragment`, so this has no runtime effect here.
- Upstream Leanback 1.0.0 assumes minSdk 21. This module declares 23, matching the app. Compile 37 and target 36 come from the app module.

Before changing or replacing the fork, run the checklist in [Leanback fork](leanback-fork.md). The compiled behavior, not the package name, decides whether a swap works.
