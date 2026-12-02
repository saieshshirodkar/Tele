# /// script
# requires-python = ">=3.11"
# ///

"""Generate release notes in the format used by .github/workflows/release.yml."""

from __future__ import annotations

import argparse
import os
import re
import subprocess
import sys
from pathlib import Path

DEFAULT_REPO = Path("/home/syndicate/Code/Tele")


def die(message: str) -> None:
    print(f"error: {message}", file=sys.stderr)
    raise SystemExit(1)


def repo() -> Path:
    env = os.getenv("TELE_REPO")
    if env:
        candidate = Path(env).expanduser().resolve()
        if (candidate / ".github/workflows/release.yml").is_file():
            return candidate
        die(f"TELE_REPO has no release workflow: {candidate}")
    cwd = Path.cwd().resolve()
    for candidate in (cwd, *cwd.parents):
        if (candidate / ".github/workflows/release.yml").is_file():
            return candidate
    if (DEFAULT_REPO / ".github/workflows/release.yml").is_file():
        return DEFAULT_REPO
    die("repo not found; set TELE_REPO")


def version_name(root: Path) -> str:
    text = (root / "app/build.gradle.kts").read_text()
    match = re.search(r'^\s*versionName\s*=\s*"([^"]+)"', text, re.M)
    if not match:
        die("could not parse literal versionName from app/build.gradle.kts")
    return match.group(1)


def install_guide(version: str) -> list[str]:
    return [
        "## Which APK to install",
        "",
        f"Install `Tele-v{version}-arm64-v8a.apk` on 64-bit Android TV boxes.",
        "Most TVs from 2016 onward use this ABI.",
        "",
        f"Install `Tele-v{version}-armeabi-v7a.apk` on older 32-bit Android TV boxes.",
        "",
        f"Install `Tele-v{version}.apk` if you do not know the device ABI.",
        "This universal file carries both sets of native libraries and is the largest download.",
        "",
        "All three files install the same app version. The native libraries are the only difference.",
    ]


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--count", type=int, default=10)
    parser.add_argument("--actor", default=os.getenv("GITHUB_TRIGGERING_ACTOR"))
    parser.add_argument("--output")
    args = parser.parse_args()

    root = repo()
    log = subprocess.run(
        ["git", "log", f"-{args.count}", "--pretty=format:%s", "--no-merges"],
        cwd=root,
        capture_output=True,
        text=True,
    )
    if log.returncode:
        die(log.stderr.strip())
    subjects = [line.strip() for line in log.stdout.splitlines() if line.strip()]
    version = version_name(root)
    lines: list[str] = []
    if args.actor:
        lines += [f"Released by @{args.actor}", ""]
    lines += [f"- {subject}" for subject in subjects] or ["- release"]
    lines += ["", *install_guide(version)]
    output = "\n".join(lines) + "\n"
    if args.output:
        Path(args.output).write_text(output)
        print(f"wrote {args.output}")
    else:
        print(output, end="")


if __name__ == "__main__":
    main()
