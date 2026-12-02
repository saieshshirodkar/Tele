# /// script
# requires-python = ">=3.11"
# ///

"""Fetch a TGX TDLib JNI bundle, verify it, and optionally install it."""

from __future__ import annotations

import argparse
import os
import re
import shutil
import struct
import subprocess
import sys
import urllib.request
import zlib
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import jni  # noqa: E402

RAW = "https://raw.githubusercontent.com/TGX-Android/tdlib/{ref}/{path}"
MEDIA = "https://media.githubusercontent.com/media/TGX-Android/tdlib/{ref}/{path}"
JAVA = ("TdApi.java", "Client.java")
NDK_REPO = "https://dl.google.com/android/repository/android-ndk-r{major}-linux.zip"


def die(message: str) -> None:
    print(f"error: {message}", file=sys.stderr)
    raise SystemExit(1)


def fetch(url: str, path: Path, *, lfs: bool = True) -> Path:
    path.parent.mkdir(parents=True, exist_ok=True)
    if path.is_file() and path.stat().st_size > 200:
        return path
    with urllib.request.urlopen(url, timeout=120) as response:
        data = response.read()
    if lfs and data.startswith(b"version https://git-lfs.github.com/spec/v1"):
        media = url.replace("https://raw.githubusercontent.com/", "https://media.githubusercontent.com/")
        with urllib.request.urlopen(media, timeout=180) as response:
            data = response.read()
    if len(data) < 200:
        die(f"download too small from {url}")
    path.write_bytes(data)
    return path


def range_get(url: str, start: int, end: int) -> bytes:
    request = urllib.request.Request(url, headers={"Range": f"bytes={start}-{end}"})
    with urllib.request.urlopen(request, timeout=90) as response:
        data = response.read()
    if len(data) != end - start + 1:
        die(f"short range response from {url}")
    return data


def libcxx_from_ndk(url: str, suffix: str, dest: Path) -> None:
    if dest.is_file() and dest.stat().st_size > 200:
        return
    request = urllib.request.Request(url, method="HEAD")
    with urllib.request.urlopen(request, timeout=60) as response:
        size = int(response.headers["Content-Length"])
    tail = range_get(url, size - 65536, size - 1)
    idx = tail.rfind(b"PK\x05\x06")
    if idx < 0:
        die("no ZIP end-of-central-directory in NDK archive")
    _, _, _, _, _, cd_size, cd_offset, _ = struct.unpack("<IHHHHIIH", tail[idx:idx + 22])
    central = range_get(url, cd_offset, cd_offset + cd_size - 1)
    pos = 0
    found = None
    while pos < len(central):
        if central[pos:pos + 4] != b"PK\x01\x02":
            break
        fields = struct.unpack("<IHHHHHHIIIHHHHHII", central[pos:pos + 46])
        method, comp_size, uncomp_size = fields[4], fields[8], fields[9]
        name_len, extra_len, comment_len = fields[10], fields[11], fields[12]
        name = central[pos + 46:pos + 46 + name_len].decode("utf-8", "replace")
        if name.endswith("libc++_shared.so") and suffix in name:
            found = (method, comp_size, uncomp_size, fields[16])
            break
        pos += 46 + name_len + extra_len + comment_len
    if not found:
        die(f"libc++_shared.so for {suffix} not found in {url}")
    method, comp_size, uncomp_size, local_offset = found
    header = range_get(url, local_offset, local_offset + 29)
    lh_name_len, lh_extra_len = struct.unpack("<HH", header[26:30])
    data_start = local_offset + 30 + lh_name_len + lh_extra_len
    blob = range_get(url, data_start, data_start + comp_size - 1)
    if method == 8:
        blob = zlib.decompress(blob, -15)
    if len(blob) != uncomp_size:
        die("libc++_shared.so size mismatch after decompression")
    dest.write_bytes(blob)


def strip_libs(root: Path) -> None:
    ndk = Path(os.getenv("NDK", Path.home() / ".android-sdk/ndk/28.2.13676358"))
    strip = ndk / "toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-strip"
    if not strip.is_file():
        die(f"llvm-strip not found at {strip}; set NDK")
    for abi in jni.ABIS:
        for name in ("libsslx.so", "libcryptox.so", "libc++_shared.so"):
            path = root / "app/src/main/jniLibs" / abi / name
            if path.is_file():
                subprocess.run([strip, "--strip-unneeded", path], check=True)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--commit", default="main", help="TGX ref (tag, branch or commit)")
    parser.add_argument("--ndk", default="30.0.16248370", help="NDK version directory in TGX")
    parser.add_argument("--android", type=int, default=23, help="Android API level directory in TGX")
    parser.add_argument("--out", default="/tmp/opencode/tdlib-fetch")
    parser.add_argument("--apply", action="store_true", help="copy into this repo after verification")
    parser.add_argument("--no-strip", action="store_true")
    args = parser.parse_args()

    ref = args.commit
    stage = Path(args.out).expanduser().resolve()
    root = stage / "stage"
    (root / "app/src/main/java/org/drinkless/tdlib").mkdir(parents=True, exist_ok=True)

    version_url = RAW.format(ref=ref, path="version.txt")
    with urllib.request.urlopen(version_url, timeout=60) as response:
        upstream_commit = response.read().decode().strip()
    print(f"TGX {ref} -> TDLib source {upstream_commit[:12]}")

    for name in JAVA:
        url = RAW.format(ref=ref, path=f"src/main/java/org/drinkless/tdlib/{name}")
        fetch(url, root / "app/src/main/java/org/drinkless/tdlib" / name)

    tdapi = (root / "app/src/main/java/org/drinkless/tdlib/TdApi.java").read_text()
    match = re.search(r'GIT_COMMIT_HASH\s*=\s*"([0-9a-f]+)"', tdapi)
    if not match or match.group(1) != upstream_commit:
        die("TdApi.java commit does not match TGX version.txt")
    print("PASS  Java bindings match TGX source commit")

    major = args.ndk.split(".")[0]
    for abi in jni.ABIS:
        folder = root / "app/src/main/jniLibs" / abi
        folder.mkdir(parents=True, exist_ok=True)
        so_path = f"src/main/libs/{args.ndk}/android-{args.android}/{abi}/libtdjni.so"
        fetch(RAW.format(ref=ref, path=so_path), folder / "libtdjni.so")
        for name in ("libsslx.so", "libcryptox.so"):
            path = f"openssl/{args.ndk}/android-{args.android}/{abi}/lib/{name}"
            fetch(RAW.format(ref=ref, path=path), folder / name)
        suffix = "aarch64-linux-android/" if abi == "arm64-v8a" else "arm-linux-androideabi/"
        libcxx_from_ndk(NDK_REPO.format(major=major), suffix, folder / "libc++_shared.so")
        print(f"fetched {abi}")

    if not args.no_strip:
        strip_libs(root)
    if not jni.audit(root):
        die("verification failed; nothing installed")

    text = "\n".join(jni.strings((root / "app/src/main/jniLibs/arm64-v8a/libtdjni.so").read_bytes()))
    versions = sorted(set(re.findall(r"1\.8\.\d+", text)))
    print(f"PASS  TDLib version {', '.join(versions) or '?'}")

    if not args.apply:
        print(f"staged in {stage}; re-run with --apply to install")
        return
    try:
        repo_root = Path(os.getenv("TELE_REPO", "/home/syndicate/Code/Tele")).resolve()
        shutil.copytree(
            root / "app/src/main/jniLibs",
            repo_root / "app/src/main/jniLibs",
            dirs_exist_ok=True,
        )
        for name in JAVA:
            shutil.copy2(
                root / "app/src/main/java/org/drinkless/tdlib" / name,
                repo_root / "app/src/main/java/org/drinkless/tdlib" / name,
            )
    except OSError as exc:
        die(f"install failed: {exc}")
    print(f"installed into {repo_root}; run uv run scripts/jni.py audit")


if __name__ == "__main__":
    main()
