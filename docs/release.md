# Release

A pushed tag matching `v*` is the only release trigger. A normal branch push runs `.github/workflows/build.yml`, which builds APKs and uploads them as a run artifact. It never creates a GitHub release. This document owns the release procedure and its rollback.

The local preflight steps below were run in this workspace on 2026-12-02. The GitHub workflow was not run end to end here, so the CI steps are marked accordingly.

## Legend

Verified means the command ran locally. Git means the command changes the remote repository. CI means the workflow performs the step on a runner.

## Preflight

Verified steps, in order:

1. Edit `app/build.gradle.kts` so `versionCode` increases and `versionName` holds the new version. Keep both as plain literals.
2. Run `uv run scripts/lint.py`.
3. Run `uv run scripts/jni.py audit`.
4. Run `./gradlew :app:assembleDebug --console=plain`.
5. Run `uv run scripts/dev.py version` and confirm that the version output matches the intended tag.

A version bump while the tree is dirty ships the dirty changes when the tag is pushed. Commit only reviewed work.

## Tag and push

Git steps. For version 0.2 with code 4:

```bash
git add -A && git commit -m "bump to 0.2"
git tag v0.2
git push origin main
git push origin v0.2
```

The tag name must equal `v` plus `versionName`. `check-tag` parses the literal version lines and fails the run when, for example, `v0.2` is pushed while `versionName` is still `0.1`, so no build or release is published. Do not reuse an existing tag name. Pushing a corrected tag requires deleting the old remote tag first, which can leave a release pointing at a removed ref.

## Workflow jobs

CI steps. `.github/workflows/release.yml` runs three jobs:

| Job | Work |
|---|---|
| `check-tag` | Parses the literal version lines and requires the tag to match `versionName` |
| `build` | Decodes the keystore secret, builds three signed APKs, and uploads them as `Tele-<version>` |
| `release` | Checks out with full history, names the three assets, generates notes, and creates the release with `--latest` |

Assets are `Tele-v<version>.apk` for the universal build, `Tele-v<version>-arm64-v8a.apk`, and `Tele-v<version>-armeabi-v7a.apk`. `scripts/release_notes.py` writes the actor header, ten commit subjects, and the install guide from the version in `app/build.gradle.kts`. The release job calls that script so local and CI notes use one format.

The release job uses `fetch-depth: 0`, so the notes list ten commits instead of one. The runner uses `-Dorg.gradle.java.home="$JAVA_HOME"` because the local JDK path in `gradle.properties` does not exist there.

## Verify the release

CI step. Check that the GitHub release exists with the new tag and three assets with the names above. Confirm the notes contain the ten commit subjects and the "Which APK to install" section. Download the universal asset and confirm the app version matches the tag.

## Rollback

There is no automatic rollback. If a release is wrong, delete the GitHub release first, then delete the remote tag with `git push --delete origin v<version>`. The build artifacts remain in the workflow run. A corrected release needs a new tag name, because a reused tag can leave cached workflow state and external clients pointing at the old checksums. State the reason in the new release notes.

Do not delete a tag while the release still references it. That breaks download links for anyone who already received the asset.
