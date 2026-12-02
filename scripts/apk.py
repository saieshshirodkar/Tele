# /// script
# requires-python = ">=3.11"
# ///

"""APK composition analysis and before/after comparison."""

from __future__ import annotations

import argparse
import os
import sys
import zipfile
from pathlib import Path

DEFAULT_REPO = Path("/home/syndicate/Code/Tele")


def die(message: str) -> None:
    print(f"error: {message}", file=sys.stderr)
    raise SystemExit(1)


def repo() -> Path:
    env = os.getenv("TELE_REPO")
    if env:
        candidate = Path(env).expanduser().resolve()
        if (candidate / "app/build.gradle.kts").is_file():
            return candidate
        die(f"TELE_REPO has no app/build.gradle.kts: {candidate}")
    cwd = Path.cwd().resolve()
    for candidate in (cwd, *cwd.parents):
        if (candidate / "app/build.gradle.kts").is_file():
            return candidate
    if (DEFAULT_REPO / "app/build.gradle.kts").is_file():
        return DEFAULT_REPO
    die("repo not found; set TELE_REPO")


def resolve_apk(value: str | None, variant: str) -> Path:
    if value and value in ("debug", "release"):
        return resolve_apk(None, value)
    if value:
        path = Path(value).expanduser().resolve()
    else:
        folder = repo() / "app/build/outputs/apk" / variant
        apks = sorted(folder.glob("*.apk"), key=lambda p: p.stat().st_mtime, reverse=True)
        if not apks:
            die(f"no APK in {folder}; run build {variant} first")
        path = apks[0]
    if not path.is_file():
        die(f"APK not found: {path}")
    return path


def scan(path: Path) -> dict:
    groups: dict[str, int] = {}
    abis: dict[str, int] = {}
    entries: dict[str, int] = {}
    with zipfile.ZipFile(path) as archive:
        for info in archive.infolist():
            if info.is_dir():
                continue
            name = info.filename
            entries[name] = info.file_size
            if name.startswith("lib/"):
                key = "native"
                parts = name.split("/")
                if len(parts) > 1:
                    abis[parts[1]] = abis.get(parts[1], 0) + info.file_size
            elif name.endswith(".dex"):
                key = "dex"
            elif name.startswith("res/"):
                key = "res"
            elif name.startswith("assets/"):
                key = "assets"
            else:
                key = "other"
            groups[key] = groups.get(key, 0) + info.file_size
    return {"groups": groups, "abis": abis, "entries": entries, "total": sum(groups.values())}


def mb(n: int) -> str:
    return f"{n / 1048576:.1f} MB"


def analyze(data: dict) -> None:
    total = data["total"]
    print(f"total {mb(total)}")
    for key, size in sorted(data["groups"].items(), key=lambda p: -p[1]):
        print(f"  {key:8} {mb(size):>9}  {size * 100 / total:5.1f}%")
    for abi, size in sorted(data["abis"].items()):
        print(f"    {abi:14} {mb(size)}")
    print("largest entries:")
    for name, size in sorted(data["entries"].items(), key=lambda p: -p[1])[:10]:
        print(f"  {mb(size):>9}  {name}")


def cmd_analyze(args: argparse.Namespace) -> None:
    analyze(scan(resolve_apk(args.apk, args.variant)))


def cmd_diff(args: argparse.Namespace) -> None:
    old = scan(resolve_apk(args.old, args.variant))
    new = scan(resolve_apk(args.new, args.variant))
    delta = new["total"] - old["total"]
    print(f"total {mb(old['total'])} -> {mb(new['total'])} ({delta:+,} bytes)")
    keys = sorted(set(old["groups"]) | set(new["groups"]))
    for key in keys:
        a, b = old["groups"].get(key, 0), new["groups"].get(key, 0)
        if a != b:
            print(f"  {key:8} {mb(a):>9} -> {mb(b):>9}  ({b - a:+,})")
    abis = sorted(set(old["abis"]) | set(new["abis"]))
    for abi in abis:
        a, b = old["abis"].get(abi, 0), new["abis"].get(abi, 0)
        if a != b:
            print(f"  {abi:14} {mb(a)} -> {mb(b)}  ({b - a:+,})")
    changed = []
    for name in set(old["entries"]) | set(new["entries"]):
        a, b = old["entries"].get(name, 0), new["entries"].get(name, 0)
        if a != b:
            changed.append((abs(b - a), name, a, b))
    print("largest entry changes:")
    for _, name, a, b in sorted(changed, reverse=True)[:15]:
        state = "new" if a == 0 else "removed" if b == 0 else "changed"
        print(f"  {state:8} {mb(a):>9} -> {mb(b):>9}  {name}")


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    sub = parser.add_subparsers(dest="command", required=True)

    p = sub.add_parser("analyze", help="show APK composition")
    p.add_argument("apk", nargs="?")
    p.add_argument("variant", nargs="?", default="debug", choices=("debug", "release"))
    p.set_defaults(func=cmd_analyze)

    p = sub.add_parser("diff", help="compare two APKs")
    p.add_argument("old")
    p.add_argument("new")
    p.add_argument("variant", nargs="?", default="debug", choices=("debug", "release"))
    p.set_defaults(func=cmd_diff)

    args = parser.parse_args()
    args.func(args)


if __name__ == "__main__":
    main()
