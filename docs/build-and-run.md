# Build and run

The debug build succeeded in this workspace on 2026-12-02 at commit 05f36ce. Steps marked Verified were executed here. Steps marked Device need a connected TV. Steps marked CI describe the release workflow and were not run in this workspace.

## Prerequisites

| Item | Value | Check |
|---|---|---|
| JDK | 21 at `/usr/lib/jvm/java-21-openjdk` | `/usr/lib/jvm/java-21-openjdk/bin/java -version` |
| Gradle | 9.9.3 through the wrapper | `./gradlew --version` |
| System SDK | `/opt/android-sdk`, platform 37 installed | `echo $ANDROID_HOME` |
| Personal SDK | `~/.android-sdk`, NDK r28.2 | `ls ~/.android-sdk/ndk` |
| Signing | `~/.keys/release.jks` and `~/.keys/.password` | `uv run scripts/dev.py keystore` |

The system JDK is 27. Gradle uses 21 through `org.gradle.java.home` in `gradle.properties`. Builds were verified on both 21 and 27 with AGP 9.5.3; the old JDK 26 `jlink` failure was fixed in AGP 9.2.

## Debug build

Verified command:

```bash
./gradlew :app:assembleDebug --console=plain
```

The task succeeded on the last run. A cold build on the current toolchain took 2 minutes 26 seconds; incremental runs take seconds with a warm cache. Three files appear in `app/build/outputs/apk/debug/`.

| Variant | File | File bytes | Uncompressed bytes | Native bytes | Native share |
|---|---|---:|---:|---:|---:|
| arm64-v8a | `app-arm64-v8a-debug.apk` | 25,458,040 | 33,809,634 | 19,621,520 | 58.0 percent |
| armeabi-v7a | `app-armeabi-v7a-debug.apk` | 24,659,056 | 33,029,254 | 18,841,124 | 57.0 percent |
| Universal | `app-universal-debug.apk` | 44,320,146 | 52,651,562 | 38,462,644 | 73.1 percent |

File bytes are the APK on disk. Uncompressed bytes are the sum of ZIP entry sizes after extraction. The two per-ABI files contain one native set each; the universal file contains both.

## Verification commands

Verified commands, in this order:

```bash
uv run scripts/jni.py audit
uv run scripts/lint.py
uv run scripts/dev.py size
```

`jni audit` checks the ELF headers, dependencies, symbols, JNI method names, and segment alignment for both ABIs. `lint` runs ktlint 1.8.0 on the Kotlin source. `dev size` reports APK composition. All three passed on 2026-12-02.

## Install to a TV

Device step. Connect the TV first, then install the debug APK:

```bash
adb connect <tv-ip>
adb install -r app/build/outputs/apk/debug/app-arm64-v8a-debug.apk
```

Use `app-armeabi-v7a-debug.apk` on a 32-bit TV or `app-universal-debug.apk` when the ABI is unknown. The install command was not run here because no device was attached. `uv run scripts/dev.py devices` lists connected devices before the install.

## Release build

Verified. The signed release build succeeded in 46 seconds in this workspace. The runner uses the same task with its own JDK path:

```bash
./gradlew :app:assembleRelease --console=plain
./gradlew assembleRelease -Dorg.gradle.java.home="$JAVA_HOME"
```

| Variant | File | File bytes | Native bytes |
|---|---|---:|---:|
| arm64-v8a | `app-arm64-v8a-release.apk` | 24,084,010 | 19,621,520 |
| armeabi-v7a | `app-armeabi-v7a-release.apk` | 23,285,020 | 18,841,124 |
| Universal | `app-universal-release.apk` | 42,946,459 | 38,462,644 |

`apksigner verify --print-certs` passed on the universal file. Its SHA-256 certificate digest is `b0117401ec1d5937323e64c37adf5790a5f21ca2aaea27450c8b03d0c19a4276`, which matches the fingerprint in [configuration](configuration.md).

## CI build workflow

`.github/workflows/build.yml` runs on every branch push. Tag pushes belong to the release workflow and do not trigger this one.

The build job checks out the repo, installs JDK 21, runs the JVM and Python unit tests, assembles the debug APKs, then tries to decode `RELEASE_KEYSTORE_BASE64`. When that secret exists, it also assembles the signed release APKs. When the secret is missing, it logs a notice and skips that step. All APKs are uploaded as a run artifact named `Tele-ci-<sha>` with seven-day retention. The step summary states what was built and that no GitHub release was created.

There is no `gh release` command in this workflow. A normal push cannot publish anything.

## Troubleshooting

Symptom: the build fails with a `jlink` error. Cause: Gradle is using a JDK older than the plugin supports, or an AGP version before 9.2 on JDK 26. Fix: set `org.gradle.java.home` to the JDK 21 path or pass `-Dorg.gradle.java.home="$JAVA_HOME"` on the command line.

Symptom: manifest merger reports that namespace `androidx.vectordrawable` is used in multiple libraries. Cause: older Glide versions pulled conflicting vectordrawable artifacts. Fix: Glide is pinned to 5.0.10. Do not downgrade it.

Symptom: AGP reports that it cannot strip four native libraries. Cause: the bundled OpenSSL and libc++ libraries are already stripped with `llvm-strip --strip-unneeded`. Fix: none needed. The message is expected.
