# /// script
# requires-python = ">=3.11"
# ///

"""Deep audit of the bundled TDLib native libraries."""

from __future__ import annotations

import argparse
import hashlib
import os
import re
import subprocess
import sys
from pathlib import Path

DEFAULT_REPO = Path("/home/syndicate/Code/Tele")
ABIS = ("arm64-v8a", "armeabi-v7a")
LIBS = ("libtdjni.so", "libsslx.so", "libcryptox.so", "libc++_shared.so")
JNI_METHODS = (
    "createNativeClient",
    "nativeClientSend",
    "nativeClientReceive",
    "nativeClientExecute",
    "nativeClientSetLogMessageHandler",
)
MANIFEST = "scripts/jni.sha256"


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


def die(message: str) -> None:
    print(f"error: {message}", file=sys.stderr)
    raise SystemExit(1)


def sh(*args: object) -> str:
    result = subprocess.run([str(a) for a in args], capture_output=True, text=True)
    return result.stdout if result.returncode == 0 else ""


def strings(data: bytes, minimum: int = 5) -> list[str]:
    return [m.decode("ascii") for m in re.findall(rb"[\x20-\x7e]{%d,}" % minimum, data)]


def dyn(path: Path) -> tuple[set[str], set[str]]:
    out = sh("nm", "-D", path)
    defined: set[str] = set()
    undefined: set[str] = set()
    for line in out.splitlines():
        fields = line.split()
        if not fields:
            continue
        if fields[0] == "U":
            undefined.add(fields[-1].split("@")[0])
        elif len(fields) >= 3:
            defined.add(fields[-1].split("@")[0])
    return defined, undefined


def needed(path: Path) -> set[str]:
    return set(re.findall(r"Shared library: \[([^\]]+)\]", sh("readelf", "-dW", path)))


def soname(path: Path) -> str:
    match = re.search(r"Library soname: \[([^\]]+)\]", sh("readelf", "-dW", path))
    return match.group(1) if match else ""


def alignments(path: Path) -> set[int]:
    values = set()
    for line in sh("readelf", "-lW", path).splitlines():
        if line.strip().startswith("LOAD"):
            token = line.split()[-1]
            if token.startswith("0x"):
                values.add(int(token, 16))
    return values


def sha256(path: Path) -> str:
    return hashlib.sha256(path.read_bytes()).hexdigest()


def audit(root: Path, abis: tuple[str, ...] = ABIS) -> bool:
    ok = True
    for abi in abis:
        folder = root / "app/src/main/jniLibs" / abi
        print(f"[{abi}]")
        present = {p.name: p for p in folder.glob("*.so")} if folder.is_dir() else {}
        for name in LIBS:
            if name not in present:
                ok = False
                print(f"  FAIL  {name}: missing")
        if not present:
            continue

        defs: set[str] = set()
        for name, path in present.items():
            data = path.read_bytes()
            if not data.startswith(b"\x7fELF"):
                ok = False
                print(f"  FAIL  {name}: not ELF")
                continue
            defined, _ = dyn(path)
            defs |= defined
            align = alignments(path)
            minimum = 0x4000 if abi == "arm64-v8a" else 0x1000
            label = "16 KB" if minimum == 0x4000 else "4 KB"
            desc = sh("file", "-b", path).split(",")[0]
            print(f"  {name:20} {len(data) / 1048576:5.1f} MB  {desc}")
            print(f"    soname={soname(path) or '-'}  needed={','.join(sorted(needed(path))) or '-'}")
            print(f"    align={','.join(hex(a) for a in sorted(align)) or '-'}  defined={len(defined)}")
            if align and min(align) < minimum:
                ok = False
                print(f"    FAIL  LOAD alignment below {label}")

        tdjni = present.get("libtdjni.so")
        if tdjni:
            _, undefined = dyn(tdjni)
            critical = {s for s in undefined - defs if s.startswith("_Z") or "OPENSSL_" in s}
            if critical:
                ok = False
                print(f"  FAIL  unresolved bundled symbols ({len(critical)}): {', '.join(sorted(critical)[:5])}")
            else:
                print(f"  PASS  all C++/OpenSSL symbols resolved by bundled libs")
            text = "\n".join(strings(tdjni.read_bytes()))
            missing = [m for m in JNI_METHODS if m not in text]
            if missing:
                ok = False
                print(f"  FAIL  missing JNI methods: {', '.join(missing)}")
            versions = sorted(set(re.findall(r"1\.8\.\d+", text)))
            print(f"  info  TDLib {', '.join(versions) or '?'}  JNI_OnLoad {'yes' if 'JNI_OnLoad' in text or 'JNI_OnLoad' in sh('nm', '-D', tdjni) else 'no'}")
        else:
            ok = False
    return ok


def cmd_audit(args: argparse.Namespace) -> None:
    abis = tuple(args.abi) if args.abi else ABIS
    if not audit(repo(), abis):
        raise SystemExit(1)


def cmd_manifest(args: argparse.Namespace) -> None:
    root = repo()
    lines = []
    for abi in ABIS:
        for name in LIBS:
            path = root / "app/src/main/jniLibs" / abi / name
            if path.is_file():
                lines.append(f"{sha256(path)}  app/src/main/jniLibs/{abi}/{name}")
    output = "\n".join(lines) + "\n"
    if args.output:
        Path(args.output).write_text(output)
        print(f"wrote {args.output} ({len(lines)} entries)")
    else:
        print(output, end="")


def cmd_verify(args: argparse.Namespace) -> None:
    root = repo()
    manifest = Path(args.manifest)
    if not manifest.is_absolute():
        manifest = root / manifest
    if not manifest.is_file():
        die(f"manifest not found: {manifest}")
    ok = True
    for line in manifest.read_text().splitlines():
        expected, rel = line.split(maxsplit=1)
        path = root / rel.strip()
        if not path.is_file():
            ok = False
            print(f"FAIL  missing {rel.strip()}")
            continue
        actual = sha256(path)
        state = "PASS" if actual == expected else "FAIL"
        if state == "FAIL":
            ok = False
        print(f"{state}  {rel.strip()}")
    if not ok:
        raise SystemExit(1)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    sub = parser.add_subparsers(dest="command", required=True)

    p = sub.add_parser("audit", help="inspect ELF headers, deps, symbols and alignment")
    p.add_argument("--abi", choices=ABIS, action="append", help="repeat to select ABIs")
    p.set_defaults(func=cmd_audit)

    p = sub.add_parser("manifest", help="print or write sha256 checksums")
    p.add_argument("-o", "--output")
    p.set_defaults(func=cmd_manifest)

    p = sub.add_parser("verify", help="compare files against a checksum manifest")
    p.add_argument("manifest", nargs="?", default=MANIFEST)
    p.set_defaults(func=cmd_verify)

    args = parser.parse_args()
    args.func(args)


if __name__ == "__main__":
    main()
