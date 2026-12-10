# Coverage

Counts were taken on 2026-12-02 at commit 05f36ce against committed state. Commands are printed so the numbers can be reproduced. Counts drift when code changes; documents stay still until the behavior they describe changes.

## Inventory

| Surface | Count | Command |
|---|---:|---|
| Tracked files | 611 | `git ls-files \| wc -l` |
| Kotlin source files | 31 | `find app/src/main/java/com/saiesh/tele -name '*.kt' \| wc -l` |
| Kotlin lines | 3,089 | `find app/src/main/java/com/saiesh/tele -name '*.kt' -print0 \| xargs -0 cat \| wc -l` |
| Generated Java bindings | 2 | `find app/src/main/java/org/drinkless/tdlib -name '*.java' \| wc -l` |
| Native libraries | 8 | `find app/src/main/jniLibs -name '*.so' \| wc -l` |
| Layout files | 5 | `find app/src/main/res/layout -name '*.xml' \| wc -l` |
| Gradle modules | 2 | `grep -c '^include(' settings.gradle.kts` |
| Release workflow jobs | 3 | `rg -n '^  (check-tag\|build\|release):$' .github/workflows/release.yml` |
| Python helpers | 6 | `find scripts -maxdepth 1 -name '*.py' \| wc -l` |
| Man pages | 2 | `find scripts -name '*.1' \| wc -l` |
| Documents | 11 at 05f36ce; 12 with the fork survey, 13 with future plans | `find docs -name '*.md' \| wc -l` |
| Workflow files | 2 | `find .github/workflows -name '*.yml' \| wc -l` |
| Gradle wrapper | 9.9.3 | `rg distributionUrl gradle/wrapper/gradle-wrapper.properties` |
| AGP | 9.5.3 | `rg 'agp =' gradle/libs.versions.toml` |
| Kotlin Gradle plugin | 2.5.0 | `rg '^kotlin =' gradle/libs.versions.toml` |
| SDK levels | compile 37, target 36, min 23 | `rg 'compileSdk\|targetSdk\|minSdk' app/build.gradle.kts` |
| APK variants | 3 | `find app/build/outputs/apk/debug -name '*.apk' \| wc -l` |
| Universal file bytes | 44,320,146 | `stat -c %s app/build/outputs/apk/debug/app-universal-debug.apk` |
| Universal uncompressed bytes | 52,651,562 | `uv run scripts/apk.py analyze app/build/outputs/apk/debug/app-universal-debug.apk` |
| Universal native bytes | 38,462,644 | Same command, native row |
| arm64 file bytes | 25,458,040 | `stat -c %s app/build/outputs/apk/debug/app-arm64-v8a-debug.apk` |
| arm64 native bytes | 19,621,520 | `uv run scripts/apk.py analyze app/build/outputs/apk/debug/app-arm64-v8a-debug.apk` |
| armeabi file bytes | 24,659,056 | `stat -c %s app/build/outputs/apk/debug/app-armeabi-v7a-debug.apk` |
| armeabi native bytes | 18,841,124 | `uv run scripts/apk.py analyze app/build/outputs/apk/debug/app-armeabi-v7a-debug.apk` |

Correction: the 51,625,923-byte figure first recorded for the debug APK was the sum of uncompressed ZIP entries, not the APK file size. It is now labeled Universal uncompressed bytes. The universal file is 44,320,146 bytes on disk.

Version code 3 and version name 0.1 come from `app/build.gradle.kts`. The signing fingerprint was checked with `keytool` and matched the expected value recorded in [configuration](configuration.md).

## Document status

Every document in this tree is drafted. Review by a second reader has not happened, so no document is marked reviewed. A self-review does not count as a second reader.

| Document | Status |
|---|---|
| README, overview, architecture | Drafted |
| Leanback fork, build and run, configuration | Drafted |
| Fork survey | Drafted |
| Native TDLib, developer tools, release | Drafted |
| Constraints, coverage | Drafted |
| Future plans | Drafted |

## Verification performed

| Claim | Check | Result |
|---|---|---|
| Debug build succeeds | `./gradlew :app:assembleDebug --console=plain` | Pass, three APKs produced |
| Native bundle is consistent | `uv run scripts/jni.py audit` | Pass for both ABIs |
| Kotlin style is clean | `uv run scripts/lint.py` | Pass, ktlint 1.8.0 |
| Workflow parses as YAML | Python YAML parser run with `uv run --with pyyaml` | Three jobs, tag filter `v*` |
| Signing keystore is intact | `keytool -list` with the password from `~/.keys/.password` | One `tele` entry, expected fingerprint |
| Secrets stay out of APKs | ZIP entry scan and dex string scan | No sensitive files or secret strings |
| Release build and signature | `./gradlew :app:assembleRelease`, then `apksigner verify --print-certs` | Pass, three signed APKs, expected digest |
| Tag guard | Workflow `check-tag` shell snippet with `v0.1` and `v0.2` | Pass for 0.1, fail for 0.2 |
| Workflow syntax | `actionlint .github/workflows/release.yml` | Pass, zero findings |

## Unknowns

No device install or playback test was performed, because no TV was attached. The release workflow was not run end to end; the release build and signature were verified locally. Live Telegram API verification was not performed, and Telegram credentials are never read from the build: they are entered in-app and stored encrypted on device. JVM and Python unit tests run locally and in CI.
