# Developer tools

`scripts/` holds Python helpers and man pages. Every helper uses the standard library and runs through `uv`, so no Python packages are installed. This document owns their commands. The build and verification results from running them live in [build and run](build-and-run.md).

## Helpers

| Script | Purpose | Typical command |
|---|---|---|
| `dev.py` | Build, install, inspect, version, preflight | `uv run scripts/dev.py size` |
| `jni.py` | Native audit and checksums | `uv run scripts/jni.py audit` |
| `fetch_tdlib.py` | Download and verify a TDLib bundle | `uv run scripts/fetch_tdlib.py --commit main --apply` |
| `apk.py` | APK composition and before/after diff | `uv run scripts/apk.py diff release debug` |
| `lint.py` | Local ktlint check and formatting | `uv run scripts/lint.py --fix` |
| `release_notes.py` | Release notes in the workflow format | `uv run scripts/release_notes.py --count 10` |

`dev.py` exposes 13 subcommands: `build`, `install`, `size`, `native`, `tdlib-check`, `version`, `bump`, `keystore`, `release-check`, `deps`, `logcat`, `devices`, and `strip-libs`. Run `uv run scripts/dev.py --help` for the full flag list.

`jni.py` has three subcommands. `audit` prints the native checks, `manifest` writes SHA-256 checksums with `-o`, and `verify` compares the current files against a manifest.

`fetch_tdlib.py` stages into `/tmp/opencode/tdlib-fetch`. It installs into the repository only with `--apply`. See [native TDLib](native-tdlib.md) for the verification sequence.

`apk.py analyze` breaks an APK into native, dex, resources, assets, and other bytes. `apk.py diff OLD NEW` accepts either file paths or variant names and prints per-group deltas plus the largest entry changes.

`lint.py` pins ktlint 1.8.0 and caches the binary in `~/.cache/tele-tools`. Flags are `--fix` for formatting, `--all` to include `.kts` files, `--update` to redownload, and `--show-version`. Ktlint stays local and is not part of CI.

`release_notes.py` prints the "Released by" header and the last ten commit subjects by default. `--count`, `--actor`, and `--output` change that output without changing its format.

## Man pages

`scripts/dev.1` covers `dev.py`. `scripts/tools.1` covers the other five helpers. Read them with `man ./scripts/dev.1` and `man ./scripts/tools.1`, or render them with `groff -man -Tascii`.

## Environment overrides

| Variable | Used by | Effect |
|---|---|---|
| `TELE_REPO` | all helpers | Repository location when the current directory is outside it |
| `NDK` | `fetch_tdlib.py`, `strip-libs` | NDK root containing `llvm-strip` |
| `TELE_TOOLS_DIR` | `lint.py` | Cache directory for the pinned ktlint binary |
| `GITHUB_TRIGGERING_ACTOR` | `release_notes.py` | Actor named in the notes header |

Helpers exit with status 1 on a failed check or a failed command. That makes them usable as preflight gates in a shell sequence.
