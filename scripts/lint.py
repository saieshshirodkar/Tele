# /// script
# requires-python = ">=3.11"
# ///

"""Local-only Kotlin linting with a pinned ktlint binary."""

from __future__ import annotations

import argparse
import os
import subprocess
import sys
import urllib.request
from pathlib import Path

KTLINT_VERSION = "1.8.0"
KTLINT_URL = f"https://github.com/ktlint/ktlint/releases/download/{KTLINT_VERSION}/ktlint"
DEFAULT_PATTERNS = ("app/src/main/java/**/*.kt",)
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


def binary_path() -> Path:
    folder = Path(os.getenv("TELE_TOOLS_DIR", Path.home() / ".cache/tele-tools"))
    return folder / f"ktlint-{KTLINT_VERSION}"


def ensure_binary(update: bool) -> Path:
    path = binary_path()
    if path.is_file() and not update:
        return path
    path.parent.mkdir(parents=True, exist_ok=True)
    try:
        with urllib.request.urlopen(KTLINT_URL, timeout=120) as response:
            data = response.read()
    except OSError as exc:
        die(f"could not download ktlint {KTLINT_VERSION}: {exc}")
    if len(data) < 1000:
        die("ktlint download too small; check the release URL")
    path.write_bytes(data)
    path.chmod(0o755)
    return path


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("patterns", nargs="*", help="ktlint globs; default app/src/main/java/**/*.kt")
    parser.add_argument("--fix", action="store_true", help="format files in place")
    parser.add_argument("--all", action="store_true", help="also lint build scripts (*.kts)")
    parser.add_argument("--update", action="store_true", help="redownload the pinned binary")
    parser.add_argument("--show-version", action="store_true")
    args = parser.parse_args()

    ktlint = ensure_binary(args.update)
    if args.show_version:
        subprocess.run([ktlint, "--version"], check=True)
        return

    patterns = list(args.patterns) or list(DEFAULT_PATTERNS)
    if args.all:
        patterns += ["*.kts", "**/*.kts"]
    command = [str(ktlint), *patterns]
    if args.fix:
        command.append("--format")
    result = subprocess.run(command, cwd=repo())
    raise SystemExit(result.returncode)


if __name__ == "__main__":
    main()
