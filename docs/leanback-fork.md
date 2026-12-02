# Leanback fork

`leanback-1.0.0/` is a vendored SmartTube fork of AndroidX Leanback. It supplies the `androidx.leanback` classes the app compiles against and the `Theme.Leanback` styles the app inherits. This document owns how to verify that fork before changing it or replacing it.

A class-by-class inventory, the API contracts the app uses, local changes, and the resource breakdown live in the [fork survey](leanback-fork-survey.md).

## What it supplies

The module contains 225 Java files, about 69,400 lines, and 286 resource files. `app/build.gradle.kts` depends on it with `implementation(project(":leanback-1.0.0"))`. The Maven `androidx.leanback:leanback:1.2.0` entry is absent from the version catalog.

App code imports `BrowseSupportFragment`, `ArrayObjectAdapter`, `DiffCallback`, `HeaderItem`, `ImageCardView`, `ItemBridgeAdapter`, `ListRow`, `ListRowPresenter`, both item-view listeners, and `Presenter` from this module. `themes.xml` inherits `Theme.Leanback` for both the main theme and the context-menu theme.

## Verification checklist

Run these from the repository root before changing the fork:

```bash
rg -n 'implementation\(project\(":leanback-1.0.0"\)\)' app/build.gradle.kts
rg -I -o '^import androidx\.leanback[A-Za-z0-9_.]*' app/src/main/java --glob '*.kt' | sort -u
rg -n 'Theme.Leanback' app/src/main/res/values/themes.xml
./gradlew :leanback-1.0.0:compileDebugJavaWithJavac
./gradlew :app:assembleDebug
```

Expected results: the project dependency is present, the import list matches the one above, both theme styles inherit from the fork, and both Gradle tasks succeed.

To find local changes the fork carries beyond upstream:

```bash
rg -n 'com\.liskovsoft' leanback-1.0.0/src/main/java
rg -n 'MOD:' leanback-1.0.0/src/main/java | head -30
```

The first command returns no lines now. The second shows ten Java files and one resource file with inline modification markers left in the fork; the [survey](leanback-fork-survey.md) lists each one.

## Quirks found during verification

`Presenter.ViewHolder` in this fork implements `FacetProvider`; it does not extend `RecyclerView.ViewHolder`. A `RecyclerView.ViewHolder` returned by `VerticalGridView.findViewHolderForAdapterPosition` cannot be cast to `ListRowPresenter.ViewHolder`. The app previously made that cast in `BrowseFragment.focusMediaGrid`, so the focus call never ran. The current code unwraps the bridge holder with `ItemBridgeAdapter.ViewHolder.getViewHolder()` before casting to `ListRowPresenter.ViewHolder`.

The fork previously called `Helpers.describedBy(v, R.id.guidance_title)` from `GuidedActionAdapter`. That helper passed an ID resource to `Context.getString`, which expects a string resource ID, so a GuidedStep screen would have thrown `Resources$NotFoundException`. No app code references `GuidedActionAdapter` or `GuidedStep`. The call, its import, and the `sharedutils/` module that hosted the helper have been removed. The build now has two modules, and `rg -n 'com.liskovsoft' leanback-1.0.0/src/main/java` returns nothing.

## Replacing the fork

Swapping to `androidx.leanback:leanback:1.2.0` means rechecking the import list, the two theme parents, the row and card resources, and the `ItemBridgeAdapter` unwrap in `BrowseFragment`. Run both assemble tasks and a device smoke test of the sidebar, grid, focus, and dialogs before keeping the change. The compiled behavior, not the package name, decides whether the swap works.
