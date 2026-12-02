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
| Gradle modules | 3 | `grep -c '^include(' settings.gradle.kts` |
| Release workflow jobs | 3 | `rg -n '^  (check-tag\|build\|release):$' .github/workflows/release.yml` |
| Python helpers | 6 | `find scripts -maxdepth 1 -name '*.py' \| wc -l` |
| Man pages | 2 | `find scripts -name '*.1' \| wc -l` |
| Debug APK bytes | 51,625,923 | `uv run scripts/apk.py analyze` |
| Native bytes in APK | 38,462,644 | `unzip -l app/build/outputs/apk/debug/app-debug.apk \| awk` |
| Native share | 74.5 percent | Derived from the two byte counts |

Version code 3 and version name 0.1 come from `app/build.gradle.kts`. The signing fingerprint was checked with `keytool` and matched the expected value recorded in [configuration](configuration.md).

## Document status

Every document in this tree is drafted. Review by a second reader has not happened, so no document is marked reviewed. A self-review does not count as a second reader.

| Document | Status |
|---|---|
| README, overview, architecture | Drafted |
| Build and run, configuration, native TDLib | Drafted |
| Developer tools, release, constraints | Drafted |
| Coverage | Drafted |

## Verification performed

| Claim | Check | Result |
|---|---|---|
| Debug build succeeds | `./gradlew :app:assembleDebug --console=plain` | Pass, 45 seconds |
| Native bundle is consistent | `uv run scripts/jni.py audit` | Pass for both ABIs |
| Kotlin style is clean | `uv run scripts/lint.py` | Pass, ktlint 1.8.0 |
| Workflow parses as YAML | Python YAML parser run with `uv run --with pyyaml` | Three jobs, tag filter `v*` |
| Signing keystore is intact | `keytool -list` with the password from `~/.keys/.password` | One `tele` entry, expected fingerprint |
| Secrets stay out of APKs | ZIP entry scan and dex string scan | No sensitive files or secret strings |

## Unknowns

No device install or playback test was performed, because no TV was attached. The release workflow was not run end to end; only its local preflight steps were executed. Live Telegram API verification was not performed, and both Telegram keys are absent from `local.properties`. There are no tests to run.
