# Configuration

`local.properties` is signing-only. This document lists every key the build reads, where it comes from, and what it changes. Credential handling and CI secrets live here because they are configuration, not behavior.

## local.properties

The file is gitignored, untracked, and absent from both APKs. The build reads it from the repository root.

| Key | Example | Default | Effect |
|---|---|---|---|
| `RELEASE_STORE_FILE` | `/home/syndicate/.keys/release.jks` | empty | Absolute path to the signing keystore |
| `RELEASE_STORE_PASSWORD` | from `~/.keys/.password` | empty | Keystore password |
| `RELEASE_KEY_ALIAS` | `tele` | empty | Signing key alias |
| `RELEASE_KEY_PASSWORD` | from `~/.keys/.password` | empty | Signing key password |
| `TELEGRAM_API_ID` | numeric string | empty | Fallback API ID compiled into `BuildConfig` |
| `TELEGRAM_API_HASH` | 32 hex characters | empty | Fallback API hash compiled into `BuildConfig` |

The signing keys are present in this workspace. Both Telegram keys are absent, so the generated `BuildConfig` fields are empty strings. Gradle bakes any value placed in those two keys into the APK. Keep the file for signing only and let users enter credentials in the app.

Keystore verification prints the fingerprint without exposing the password:

```bash
keytool -list -keystore ~/.keys/release.jks \
  -storepass "$(cat ~/.keys/.password)"
```

Expected result: one `tele` entry with SHA-256 `B0:11:74:01:EC:1D:59:37:32:3E:64:C3:7A:DF:57:90:A5:F2:1C:A2:AA:EA:27:45:0C:8B:03:D0:C1:9A:42:76`.

## Gradle properties

`gradle.properties` sets the build environment.

| Property | Value | Effect |
|---|---|---|
| `org.gradle.java.home` | `/usr/lib/jvm/java-21-openjdk` | Pins JDK 21 locally |
| `org.gradle.jvmargs` | `-Xmx6g`, 1g metaspace, UTF-8 | Gradle daemon heap |
| `kotlin.daemon.jvmargs` | `-Xmx3g`, 512m metaspace | Kotlin compiler daemon heap |
| `org.gradle.parallel` | true | Parallel module execution |
| `org.gradle.caching` | true | Build cache |
| `org.gradle.configuration-cache` | true | Reuse configuration results |
| `android.useAndroidX` | true | AndroidX packages |
| `android.nonTransitiveRClass` | true | Per-module R classes |

CI overrides `org.gradle.java.home` with `-Dorg.gradle.java.home="$JAVA_HOME"` because the runner path differs.

## Version and SDK values

`app/build.gradle.kts` holds `versionCode = 3` and `versionName = "0.1"` as plain literals. The release workflow parses both with a regex and requires the pushed tag to match `versionName`. See [release](release.md) for the bump procedure.

`compileSdk` is 37, `targetSdk` is 36, and `minSdk` is 23. The higher compile SDK comes from Glide 5.0.10 and core 1.19.1, which require API 37 at compile time. It does not change the device floor. Native ABIs are `armeabi-v7a` and `arm64-v8a`, selected by the ABI split rule.

Toolchain versions live in `gradle/libs.versions.toml`: AGP 9.5.3 and Kotlin Gradle plugin 2.4.20 declared on the root buildscript classpath. The wrapper uses Gradle 9.6.0. AGP 9.5 bundles Kotlin 2.2 by default, so the explicit KGP version keeps the compiler aligned with the 2.4 stdlib pulled by current AndroidX libraries.

Non-version configuration values are resolved in this order: `local.properties`, a `-P` project property, then an environment variable. `versionCode` and `versionName` stay literal for the release workflow.

## Credentials at runtime

`ApiCredentialsStore` keeps the API ID and hash in plaintext `SharedPreferences` under the name `telegram_api_credentials`. `TelegramAuthManager` uses those stored values first and falls back to `BuildConfig`. A user therefore does not need values in `local.properties` to sign in.

## CI secrets

The release workflow reads four repository secrets: `RELEASE_KEYSTORE_BASE64`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, and `RELEASE_KEY_PASSWORD`. Regenerate the base64 value after any keystore change:

```bash
base64 -w0 ~/.keys/release.jks | tr -d ' \n\r\t'
```

The output must contain no whitespace. GitHub preserves trailing spaces and `base64 -d` rejects them.
