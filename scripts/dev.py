# /// script
# requires-python = ">=3.11"
# ///

from __future__ import annotations

import argparse
import os
import re
import subprocess
import sys
import tomllib
import zipfile
from pathlib import Path

DEFAULT_REPO = Path("/home/syndicate/Code/Tele")
BUILD_FILE = "app/build.gradle.kts"
JNI_DIR = Path("app/src/main/jniLibs")
TDLIB_JAVA = Path("app/src/main/java/org/drinkless/tdlib")
ABIS = ("arm64-v8a", "armeabi-v7a")
NATIVE_LIBS = ("libtdjni.so", "libsslx.so", "libcryptox.so", "libc++_shared.so")
JNI_METHODS = (
    "createNativeClient",
    "nativeClientSend",
    "nativeClientReceive",
    "nativeClientExecute",
    "nativeClientSetLogMessageHandler",
)


def die(message: str) -> None:
    print(f"error: {message}", file=sys.stderr)
    raise SystemExit(1)


def repo() -> Path:
    env = os.getenv("TELE_REPO")
    if env:
        candidate = Path(env).expanduser().resolve()
        if (candidate / BUILD_FILE).is_file():
            return candidate
        die(f"TELE_REPO does not contain {BUILD_FILE}: {candidate}")
    cwd = Path.cwd().resolve()
    for candidate in (cwd, *cwd.parents):
        if (candidate / BUILD_FILE).is_file() and (candidate / "settings.gradle.kts").is_file():
            return candidate
    if (DEFAULT_REPO / BUILD_FILE).is_file():
        return DEFAULT_REPO
    die("repo not found; set TELE_REPO")


def run(cmd, *, cwd=None, check=True) -> subprocess.CompletedProcess[str]:
    args = [str(x) for x in cmd]
    result = subprocess.run(args, cwd=cwd, capture_output=True, text=True)
    if check and result.returncode:
        print(result.stdout, end="")
        print(result.stderr, end="", file=sys.stderr)
        die(f"command failed ({result.returncode}): {' '.join(args)}")
    return result


def mb(n: int) -> str:
    return f"{n / 1024 / 1024:.1f} MB"


def version_info(root: Path) -> tuple[int, str]:
    text = (root / BUILD_FILE).read_text()
    code = re.search(r"^\s*versionCode\s*=\s*(\d+)", text, re.M)
    name = re.search(r'^\s*versionName\s*=\s*"([^"]+)"', text, re.M)
    if not code or not name:
        die("could not parse literal versionCode/versionName from build.gradle.kts")
    return int(code.group(1)), name.group(1)


def previous_version(root: Path) -> str | None:
    result = run(["git", "show", f"HEAD^:{BUILD_FILE}"], cwd=root, check=False)
    if result.returncode:
        return None
    match = re.search(r'^\s*versionName\s*=\s*"([^"]+)"', result.stdout, re.M)
    return match.group(1) if match else None


def find_apk(root: Path, variant: str) -> Path:
    folder = root / "app/build/outputs/apk" / variant
    apks = sorted(folder.glob("*.apk"), key=lambda p: p.stat().st_mtime, reverse=True)
    if not apks:
        die(f"no APK in {folder}; run build {variant} first")
    return apks[0]


def printable_strings(data: bytes, minimum: int = 5) -> list[str]:
    return [m.decode("ascii") for m in re.findall(rb"[\x20-\x7e]{%d,}" % minimum, data)]


def elf_deps(path: Path) -> set[str]:
    out = run(["readelf", "-dW", path], check=False).stdout
    return set(re.findall(r"Shared library: \[([^\]]+)\]", out))


def elf_alignments(path: Path) -> set[int]:
    out = run(["readelf", "-lW", path], check=False).stdout
    values = set()
    for line in out.splitlines():
        if not line.strip().startswith("LOAD"):
            continue
        token = line.split()[-1]
        if token.startswith("0x"):
            values.add(int(token, 16))
    return values


def check_native(root: Path, *, online: bool = False) -> bool:
    ok = True
    commit = ""
    tdapi = root / TDLIB_JAVA / "TdApi.java"
    match = re.search(r'GIT_COMMIT_HASH\s*=\s*"([0-9a-f]+)"', tdapi.read_text())
    if match:
        commit = match.group(1)
    else:
        ok = False
        print("FAIL  TdApi.java has no GIT_COMMIT_HASH")

    if online and commit:
        import urllib.request

        try:
            url = "https://raw.githubusercontent.com/TGX-Android/tdlib/main/version.txt"
            with urllib.request.urlopen(url, timeout=20) as response:
                upstream = response.read().decode().strip()
            if upstream == commit:
                print(f"PASS  Java bindings match TGX upstream ({commit[:10]})")
            else:
                ok = False
                print(f"FAIL  bindings {commit[:10]} != TGX upstream {upstream[:10]}")
        except Exception as exc:
            ok = False
            print(f"FAIL  could not reach TGX version.txt: {exc}")

    for abi in ABIS:
        folder = root / JNI_DIR / abi
        names = sorted(p.name for p in folder.glob("*.so")) if folder.is_dir() else []
        missing = [name for name in NATIVE_LIBS if name not in names]
        extra = [name for name in names if name not in NATIVE_LIBS]
        print(f"[{abi}] {len(names)} libs")
        if missing:
            ok = False
            print(f"  FAIL  missing: {', '.join(missing)}")
        if extra:
            print(f"  note  extra: {', '.join(extra)}")

        blobs: dict[str, bytes] = {}
        for name in names:
            path = folder / name
            data = path.read_bytes()
            blobs[name] = data
            if not data.startswith(b"\x7fELF"):
                ok = False
                print(f"  FAIL  {name}: not an ELF file")
                continue
            needed = elf_deps(path)
            align = elf_alignments(path)
            issues = []
            if name == "libtdjni.so":
                required = {n for n in NATIVE_LIBS if n != "libtdjni.so"}
                absent = required - needed
                if absent:
                    issues.append(f"missing DT_NEEDED {', '.join(sorted(absent))}")
                text = "\n".join(printable_strings(data))
                absent_jni = [m for m in JNI_METHODS if m not in text]
                if absent_jni:
                    issues.append(f"missing JNI methods {', '.join(absent_jni)}")
                versions = set(re.findall(r"1\.8\.\d+", text))
                print(f"  info  TDLib versions in binary: {', '.join(sorted(versions)) or 'none'}")
            min_align = 0x4000 if abi == "arm64-v8a" else 0x1000
            if align and min(align) < min_align:
                expected = "16 KB" if abi == "arm64-v8a" else "4 KB"
                issues.append(f"LOAD alignment {[hex(a) for a in sorted(align)]} is below {expected}")
            if issues:
                ok = False
                for issue in issues:
                    print(f"  FAIL  {name}: {issue}")
            else:
                print(f"  PASS  {name}: deps ok, align {', '.join(hex(a) for a in sorted(align)) or '?'}")
    return ok


def cmd_build(args: argparse.Namespace) -> None:
    root = repo()
    task = "assembleRelease" if args.variant == "release" else "assembleDebug"
    run(["./gradlew", f":app:{task}", "--console=plain"], cwd=root)
    apk = find_apk(root, args.variant)
    print(f"APK: {apk} ({mb(apk.stat().st_size)})")


def cmd_install(args: argparse.Namespace) -> None:
    root = repo()
    apk = find_apk(root, args.variant)
    cmd = ["adb"]
    if args.device:
        cmd += ["-s", args.device]
    cmd += ["install", "-r", apk]
    run(cmd, cwd=root)
    print(f"installed {apk.name}")


def cmd_size(args: argparse.Namespace) -> None:
    apk = find_apk(repo(), args.variant)
    groups: dict[str, int] = {}
    abi_sizes: dict[str, int] = {}
    entries: list[tuple[int, str]] = []
    with zipfile.ZipFile(apk) as archive:
        for info in archive.infolist():
            if info.is_dir():
                continue
            name = info.filename
            entries.append((info.file_size, name))
            if name.startswith("lib/"):
                key = "native"
                abi = name.split("/")[1] if len(name.split("/")) > 1 else "?"
                abi_sizes[abi] = abi_sizes.get(abi, 0) + info.file_size
            elif name.endswith(".dex"):
                key = "dex"
            elif name.startswith("res/"):
                key = "res"
            elif name.startswith("assets/"):
                key = "assets"
            else:
                key = "other"
            groups[key] = groups.get(key, 0) + info.file_size
        total = sum(groups.values())
    print(f"{apk}  total {mb(total)}")
    for key, size in sorted(groups.items(), key=lambda pair: -pair[1]):
        print(f"  {key:8} {mb(size):>10}  {size * 100 / total:5.1f}%")
    for abi, size in sorted(abi_sizes.items()):
        print(f"    {abi:14} {mb(size)}")
    print("largest entries:")
    for size, name in sorted(entries, reverse=True)[:10]:
        print(f"  {mb(size):>10}  {name}")


def cmd_native(args: argparse.Namespace) -> None:
    if not check_native(repo(), online=args.online):
        raise SystemExit(1)


def cmd_version(args: argparse.Namespace) -> None:
    root = repo()
    code, name = version_info(root)
    old = previous_version(root)
    print(f"versionCode = {code}")
    print(f"versionName = {name}")
    if old is None:
        print("release trigger: unknown (no HEAD^)")
    elif old == name:
        print("release trigger: no (versionName unchanged since HEAD^)")
    else:
        print(f"release trigger: yes ({old} -> {name})")


def cmd_bump(args: argparse.Namespace) -> None:
    root = repo()
    code, name = version_info(root)
    new_code = args.code if args.code is not None else code + 1
    if new_code <= code:
        die(f"versionCode must increase (currently {code})")
    if args.version == name:
        die(f"versionName is already {name}")
    path = root / BUILD_FILE
    text = path.read_text()
    text = re.sub(r"(?m)^(\s*versionCode\s*=\s*)\d+", rf"\g<1>{new_code}", text, count=1)
    text = re.sub(
        r'(?m)^(\s*versionName\s*=\s*")[^"]+(")',
        lambda m: m.group(1) + args.version + m.group(2),
        text,
        count=1,
    )
    path.write_text(text)
    print(f"versionCode = {new_code}")
    print(f'versionName = "{args.version}"')
    print(f"next: git add -A && git commit -m 'bump to {args.version}' && git push origin main")


def cmd_keystore(args: argparse.Namespace) -> None:
    home = Path.home()
    keystore = home / ".keys/release.jks"
    password_file = home / ".keys/.password"
    if not keystore.is_file() or not password_file.is_file():
        die("keystore or password file missing")
    password = password_file.read_text().strip()
    result = run(
        ["keytool", "-list", "-keystore", keystore, "-storepass", password],
        check=False,
    )
    if result.returncode:
        print(result.stderr, end="", file=sys.stderr)
        die("keystore failed to open")
    for line in result.stdout.splitlines():
        if "SHA256" in line:
            print(line.strip())
    print(f"CI secret: base64 -w0 {keystore} | tr -d ' \\n\\r\\t'")


def cmd_release_check(args: argparse.Namespace) -> None:
    root = repo()
    ok = True
    status = run(["git", "status", "--porcelain"], cwd=root).stdout.strip()
    if status:
        ok = False
        print("FAIL  working tree is dirty")
        print("\n".join("      " + line for line in status.splitlines()[:12]))
    else:
        print("PASS  working tree clean")

    code, name = version_info(root)
    old = previous_version(root)
    if old == name:
        print(f"WARN  versionName {name} unchanged; a pushed tag v{name} would still match check-tag")
    else:
        print(f"PASS  versionName {old} -> {name} (code {code})")

    local = root / "local.properties"
    text = local.read_text() if local.is_file() else ""
    missing = [k for k in ("RELEASE_STORE_FILE", "RELEASE_STORE_PASSWORD", "RELEASE_KEY_ALIAS", "RELEASE_KEY_PASSWORD") if f"{k}=" not in text]
    if missing:
        ok = False
        print(f"FAIL  local.properties missing: {', '.join(missing)}")
    else:
        print("PASS  signing properties present")

    if not check_native(root):
        ok = False
    if not ok:
        raise SystemExit(1)
    print("release preflight OK")


def cmd_deps(args: argparse.Namespace) -> None:
    root = repo()
    catalog = tomllib.loads((root / "gradle/libs.versions.toml").read_text())
    libraries = catalog.get("libraries", {})
    source = "\n".join(
        path.read_text()
        for path in (root / "app/src/main/java").rglob("*.kt")
    )
    prefixes = {
        "androidx-core-ktx": "androidx.core",
        "androidx-appcompat": "androidx.appcompat",
        "androidx-activity-ktx": "androidx.activity",
        "androidx-fragment-ktx": "androidx.fragment",
        "androidx-lifecycle-runtime-ktx": "androidx.lifecycle",
        "androidx-lifecycle-viewmodel-ktx": "androidx.lifecycle",
        "kotlinx-coroutines-android": "kotlinx.coroutines",
        "androidx-recyclerview": "androidx.recyclerview",
        "androidx-leanback": "androidx.leanback",
        "glide": "com.bumptech.glide",
    }
    print("catalog libraries (heuristic import check):")
    for key, spec in sorted(libraries.items()):
        artifact = spec.get("group", "") + ":" + spec.get("name", "")
        prefix = prefixes.get(key)
        if key == "androidx-recyclerview":
            state = "used (grid supertype)"
        elif prefix is None:
            state = "test-only / not wired"
        else:
            state = "used" if prefix in source else "UNUSED"
        print(f"  {state:22} {key:34} {artifact}")


def cmd_logcat(args: argparse.Namespace) -> None:
    cmd = ["adb"]
    if args.device:
        cmd += ["-s", args.device]
    if args.clear:
        run(cmd + ["logcat", "-c"])
    tags = ["Tele:D", "TdLibClient:D", "TelegramAuthManager:D", "AndroidRuntime:E"]
    run(cmd + ["logcat", "-s", *tags])


def cmd_devices(args: argparse.Namespace) -> None:
    print(run(["adb", "devices", "-l"]).stdout, end="")


def cmd_strip_libs(args: argparse.Namespace) -> None:
    root = repo()
    ndk = Path(os.getenv("NDK", Path.home() / ".android-sdk/ndk/28.2.13676358"))
    strip = ndk / "toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-strip"
    if not strip.is_file():
        die(f"llvm-strip not found at {strip}; set NDK")
    targets = [name for name in NATIVE_LIBS if name != "libtdjni.so"]
    for abi in ABIS:
        for name in targets:
            path = root / JNI_DIR / abi / name
            if not path.is_file():
                continue
            before = path.stat().st_size
            if not args.dry_run:
                run([strip, "--strip-unneeded", path])
            after = path.stat().st_size
            mode = "would strip" if args.dry_run else "stripped"
            print(f"{mode:11} {abi}/{name:20} {mb(before)} -> {mb(after)}")


def main() -> None:
    parser = argparse.ArgumentParser(description="Tele dev helpers (uv run dev.py <command>)")
    sub = parser.add_subparsers(dest="command", required=True)

    p = sub.add_parser("build", help="assemble a variant")
    p.add_argument("variant", nargs="?", default="debug", choices=("debug", "release"))
    p.set_defaults(func=cmd_build)

    p = sub.add_parser("install", help="adb install -r the newest APK")
    p.add_argument("variant", nargs="?", default="debug", choices=("debug", "release"))
    p.add_argument("--device")
    p.set_defaults(func=cmd_install)

    p = sub.add_parser("size", help="APK composition and native share")
    p.add_argument("variant", nargs="?", default="debug", choices=("debug", "release"))
    p.set_defaults(func=cmd_size)

    p = sub.add_parser("native", help="verify jniLibs and TDLib bindings")
    p.add_argument("--online", action="store_true", help="compare bindings to TGX upstream")
    p.set_defaults(func=cmd_native)

    p = sub.add_parser("tdlib-check", help="alias for native --online")
    p.set_defaults(func=cmd_native, online=True)

    p = sub.add_parser("version", help="show version and release trigger")
    p.set_defaults(func=cmd_version)

    p = sub.add_parser("bump", help="edit literal version lines")
    p.add_argument("version")
    p.add_argument("--code", type=int)
    p.set_defaults(func=cmd_bump)

    p = sub.add_parser("keystore", help="verify release keystore and print CI secret command")
    p.set_defaults(func=cmd_keystore)

    p = sub.add_parser("release-check", help="read-only release preflight")
    p.set_defaults(func=cmd_release_check)

    p = sub.add_parser("deps", help="catalog dependencies and heuristic usage")
    p.set_defaults(func=cmd_deps)

    p = sub.add_parser("logcat", help="filtered logcat for Tele tags")
    p.add_argument("--device")
    p.add_argument("--clear", action="store_true")
    p.set_defaults(func=cmd_logcat)

    sub.add_parser("devices", help="adb devices -l").set_defaults(func=cmd_devices)

    p = sub.add_parser("strip-libs", help="strip OpenSSL and libc++ natives")
    p.add_argument("--dry-run", action="store_true")
    p.set_defaults(func=cmd_strip_libs)

    args = parser.parse_args()
    args.func(args)


if __name__ == "__main__":
    main()
