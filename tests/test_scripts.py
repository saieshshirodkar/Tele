import argparse
import io
import os
import sys
import tempfile
import unittest
from contextlib import redirect_stdout
from pathlib import Path
from unittest.mock import patch

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "scripts"))

import dev
import jni
import release_notes


def write_build(root: Path, code: int = 3, name: str = "0.1") -> Path:
    (root / "app").mkdir(parents=True, exist_ok=True)
    path = root / "app/build.gradle.kts"
    path.write_text(f'android {{\n    versionCode = {code}\n    versionName = "{name}"\n}}\n')
    return path


class DevTest(unittest.TestCase):
    def test_version_info_and_bump(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            write_build(root)
            self.assertEqual(dev.version_info(root), (3, "0.1"))
            with patch.dict(os.environ, {"TELE_REPO": str(root)}), redirect_stdout(io.StringIO()):
                dev.cmd_bump(argparse.Namespace(version="0.2", code=4))
            text = (root / "app/build.gradle.kts").read_text()
            self.assertIn("versionCode = 4", text)
            self.assertIn('versionName = "0.2"', text)

    def test_bump_rejects_lower_code(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            write_build(root)
            with (
                patch.dict(os.environ, {"TELE_REPO": str(root)}),
                self.assertRaises(SystemExit),
                redirect_stdout(io.StringIO()),
            ):
                dev.cmd_bump(argparse.Namespace(version="0.2", code=2))


class JniTest(unittest.TestCase):
    def test_committed_manifest_verifies(self):
        with patch.dict(os.environ, {"TELE_REPO": str(ROOT)}), redirect_stdout(io.StringIO()):
            jni.cmd_verify(argparse.Namespace(manifest=str(ROOT / "scripts/jni.sha256")))

    def test_bad_hash_fails(self):
        with tempfile.NamedTemporaryFile("w", suffix=".sha256", delete=False) as handle:
            handle.write("0000000000000000000000000000000000000000000000000000000000000000  app/src/main/jniLibs/arm64-v8a/libtdjni.so\n")
            path = Path(handle.name)
        try:
            with (
                patch.dict(os.environ, {"TELE_REPO": str(ROOT)}),
                self.assertRaises(SystemExit) as caught,
                redirect_stdout(io.StringIO()),
            ):
                jni.cmd_verify(argparse.Namespace(manifest=str(path)))
            self.assertEqual(caught.exception.code, 1)
        finally:
            path.unlink()


class ReleaseNotesTest(unittest.TestCase):
    def test_guide_names_all_apks(self):
        text = "\n".join(release_notes.install_guide("0.2"))
        self.assertIn("Tele-v0.2.apk", text)
        self.assertIn("Tele-v0.2-arm64-v8a.apk", text)
        self.assertIn("Tele-v0.2-armeabi-v7a.apk", text)

    def test_version_name(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            write_build(root)
            self.assertEqual(release_notes.version_name(root), "0.1")


if __name__ == "__main__":
    unittest.main()
