# /// script
# requires-python = ">=3.11"
# ///

"""Generate release notes in the format used by .github/workflows/release.yml."""

from __future__ import annotations

import argparse
import os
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
    lines = []
    if args.actor:
        lines += [f"Released by @{args.actor}", ""]
    lines += [f"- {subject}" for subject in subjects] or ["- release"]
    output = "\n".join(lines) + "\n"
    if args.output:
        Path(args.output).write_text(output)
        print(f"wrote {args.output}")
    else:
        print(output, end="")


if __name__ == "__main__":
    main()
