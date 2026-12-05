# Docs

This tree describes Tele as it exists at the commit recorded in [coverage](coverage.md). It covers the app, its build, its native dependencies, the developer tools, and the release path.

Start with [overview](overview.md) for the product and [build and run](build-and-run.md) for commands. Agents can start with [coverage](coverage.md), then follow the anchors in each document.

## Reading this tree

Each document owns one subject. When two documents appear to state the same fact, the document whose subject contains that fact owns it; the other document links there. Counts and commands live in the ledger, so prose does not carry numbers that drift.

Confidence labels follow a fixed meaning:

- **Measured**: reproduced with a command named in the coverage ledger.
- **Sourced**: traced to a primary source named where the claim appears.
- **Estimated**: judgment with its dependency stated beside it.

A claim without a label is Measured when it came from the repository at HEAD or Sourced when it names an external source.

## Documents

| Document | Purpose |
|---|---|
| [Overview](overview.md) | What the app does, its boundaries, and its main flows |
| [Architecture](architecture.md) | Layers, ownership, threading, and the rules the code follows |
| [Leanback fork](leanback-fork.md) | Vendored UI library, verification checklist, and known quirks |
| [Fork survey](leanback-fork-survey.md) | Class inventory, API contracts, local changes, and resources in the vendored fork |
| [Future plans](future-plans.md) | Considered Compose for TV migration, triggers, and staged plan |
| [Build and run](build-and-run.md) | Commands run locally, their results, and the device steps |
| [Configuration](configuration.md) | Every config key, its source, and its effect |
| [Native TDLib](native-tdlib.md) | Bundled binaries, provenance, and verification |
| [Developer tools](dev-tools.md) | Helper scripts and man pages |
| [Release](release.md) | Tag-triggered release procedure and rollback |
| [Constraints](constraints.md) | Known limits and quirks |
| [Coverage](coverage.md) | Counts, commands, dates, and document status |

## Maintenance

Update the owning document in the same change that alters the behavior it describes. A new subject becomes a new document with one line added here. Link to a fact instead of copying it into a second document.
