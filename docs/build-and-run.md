# Build and run

The debug build succeeded in this workspace on 2026-12-02 at commit 05f36ce. Steps marked Verified were executed here. Steps marked Device need a connected TV. Steps marked CI describe the release workflow and were not run in this workspace.

## Prerequisites

| Item | Value | Check |
|---|---|---|
| JDK | 21 at `/usr/lib/jvm/java-21-openjdk` | `/usr/lib/jvm/java-21-openjdk/bin/java -version` |
| Gradle | 9.1.0 through the wrapper | `./gradlew --version` |
| System SDK | `/opt/android-sdk` | `echo $ANDROID_HOME` |
| Personal SDK | `~/.android-sdk`, NDK r28.2 | `ls ~/.android-sdk/ndk` |
| Signing | `~/.keys/release.jks` and `~/.keys/.password` | `uv run scripts/dev.py keystore` |

The system JDK is 26. Gradle uses 21 through `org.gradle.java.home` in `gradle.properties`. A build on 26 fails during AGP 9's `jlink` step.

## Debug build

Verified command:

```bash
./gradlew :app:assembleDebug --console=plain
```

The task succeeded in 45 seconds on the last run. The APK is `app/build/outputs/apk/debug/app-debug.apk`. Measured size is 51,625,923 bytes with 38,462,644 bytes of native libraries, or 74.5 percent of the file.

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
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The install command was not run here because no device was attached. `uv run scripts/dev.py devices` lists connected devices before the install.

## Release build

CI step. The workflow builds the signed release APK on the runner:

```bash
./gradlew assembleRelease -Dorg.gradle.java.home="$JAVA_HOME"
```

This command was not run locally after the TDLib upgrade. Run it before tagging a release.

## Troubleshooting

Symptom: the build fails with a `jlink` error. Cause: Gradle is using JDK 26. Fix: set `org.gradle.java.home` to the JDK 21 path or pass `-Dorg.gradle.java.home="$JAVA_HOME"` on the command line.

Symptom: manifest merger reports that namespace `androidx.vectordrawable` is used in multiple libraries. Cause: Glide 4.11 pulled version 1.0.0 of both vectordrawable artifacts. Fix: Glide is pinned to 4.16.0, which uses version 1.1.0. Do not restore the old Glide version.

Symptom: AGP reports that it cannot strip four native libraries. Cause: the bundled OpenSSL and libc++ libraries are already stripped with `llvm-strip --strip-unneeded`. Fix: none needed. The message is expected.
