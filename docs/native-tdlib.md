# Native TDLib

`app/src/main/jniLibs/` holds the Telegram native runtime. This document owns the file layout, version identity, and verification commands. The architecture doc explains how the Java bindings reach these libraries.

## Bundled files

Four files are required in each ABI folder. Removing any one causes an `UnsatisfiedLinkError` at startup.

| ABI | File | Bytes | Role |
|---|---|---:|---|
| `arm64-v8a` | `libtdjni.so` | 14,867,808 | TDLib JNI bridge |
| `arm64-v8a` | `libcryptox.so` | 2,821,304 | OpenSSL crypto, renamed |
| `arm64-v8a` | `libsslx.so` | 508,712 | OpenSSL SSL, renamed |
| `arm64-v8a` | `libc++_shared.so` | 1,423,696 | NDK C++ runtime |
| `armeabi-v7a` | `libtdjni.so` | 14,560,336 | TDLib JNI bridge |
| `armeabi-v7a` | `libcryptox.so` | 2,767,724 | OpenSSL crypto, renamed |
| `armeabi-v7a` | `libsslx.so` | 518,292 | OpenSSL SSL, renamed |
| `armeabi-v7a` | `libc++_shared.so` | 994,772 | NDK C++ runtime |

The universal debug APK carries 38,462,644 native bytes. The arm64 file carries 19,621,520 bytes and the armv7 file carries 18,841,124 bytes. The [build and run](build-and-run.md) table gives the APK file sizes and uncompressed totals for all three variants.

## Version identity

The binaries are TDLib 1.8.71 taken from `TGX-Android/tdlib` main at source commit `d18edaa`. The build used NDK r30 build 16248370 and OpenSSL 3 with `OPENSSL_3` symbol versions. `TdApi.java` and `Client.java` in `app/src/main/java/org/drinkless/tdlib/` carry the same source commit.

`libtdjni.so` declares `libc++_shared.so` as a dependency. The file came from the matching NDK r30 archive because the local NDK r28 copy lacks the `__hash_memory` symbol. OpenSSL and libc++ are stripped with `llvm-strip --strip-unneeded`. `libtdjni.so` exports `JNI_OnLoad` and registers native methods dynamically, so `Java_org_drinkless_*` symbols are absent by design.

## Alignment and ABIs

Arm64 LOAD segments are aligned to 0x4000, which is 16 KB. Armv7 segments are aligned to 0x1000, which matches 32-bit page sizes. There are no x86 or x86_64 binaries, so Android emulators cannot load the app. See [constraints](constraints.md) for the effect on testing.

## Verification

Run this command after any native change:

```bash
uv run scripts/jni.py audit
```

It checks ELF headers, sonames, dependency chains, unresolved C++ and OpenSSL symbols, the five JNI method names, the TDLib version string, and segment alignment. It passed for both ABIs on 2026-12-02. `uv run scripts/jni.py manifest -o /tmp/jni.sha256` writes checksums, and `uv run scripts/jni.py verify /tmp/jni.sha256` checks them.

## Upgrading the bundle

Use the fetch helper instead of copying files by hand:

```bash
uv run scripts/fetch_tdlib.py --commit main --apply
```

The helper downloads the Java bindings and three libraries per ABI, resolves Git LFS pointers, extracts libc++ from the NDK archive by range request, verifies the Java commit against TGX `version.txt`, runs the same audit, strips the dependency libraries, then copies the staged files into the repository. Without `--apply` it stops after verification and leaves the repository untouched. Pass `--ndk` and `--android` to select a different TGX build directory.
