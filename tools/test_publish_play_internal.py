# Copyright 2026 Max97k
# SPDX-License-Identifier: Apache-2.0

from __future__ import annotations

import hashlib
import io
import json
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
import urllib.error
import zipfile

sys.path.insert(0, str(Path(__file__).resolve().parent))
import publish_play_internal as ppi


SAMPLE_APP_GRADLE = """
android {
    defaultConfig {
        applicationId = "com.gpsspy.gpstracker"
        minSdk = 37
        targetSdk = 37
        versionCode = (project.findProperty("versionCode") as? String)?.toIntOrNull() ?: 199
        versionName = (project.findProperty("versionName") as? String) ?: "1.2.99"
    }
}
"""

SAMPLE_WEAR_GRADLE = """
android {
    defaultConfig {
        applicationId = "com.gpsspy.gpstracker"
        minSdk = 37
        targetSdk = 37
        versionCode = (project.findProperty("wearVersionCode") as? String)?.toIntOrNull() ?: 10199
        versionName = (project.findProperty("versionName") as? String) ?: "1.2.99"
    }
}
"""


class FakeResponse:
    def __init__(self, payload: dict[str, object] | None = None):
        self._raw = json.dumps(payload or {}).encode("utf-8")

    def read(self) -> bytes:
        return self._raw

    def __enter__(self) -> FakeResponse:
        return self

    def __exit__(self, exc_type, exc, tb) -> None:
        return None


class PublishPlayInternalTest(unittest.TestCase):
    def test_read_and_update_gradle_versions(self) -> None:
        cfg = ppi.read_gradle_app_config(SAMPLE_APP_GRADLE)
        self.assertEqual(cfg.application_id, "com.gpsspy.gpstracker")
        self.assertEqual(cfg.version_code, 199)
        self.assertEqual(cfg.version_name, "1.2.99")

        updated_app = ppi.update_gradle_version(SAMPLE_APP_GRADLE, 200, "1.3.0")
        cfg_updated = ppi.read_gradle_app_config(updated_app)
        self.assertEqual(cfg_updated.version_code, 200)
        self.assertEqual(cfg_updated.version_name, "1.3.0")

        updated_wear = ppi.update_gradle_version(SAMPLE_WEAR_GRADLE, 10200, "1.3.0")
        wear_cfg = ppi.read_gradle_app_config(updated_wear)
        self.assertEqual(wear_cfg.version_code, 10200)
        self.assertEqual(wear_cfg.version_name, "1.3.0")

    def test_verify_signed_aab(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            signed = Path(tmp) / "signed.aab"
            with zipfile.ZipFile(signed, "w") as zf:
                zf.writestr("META-INF/UPLOAD.RSA", b"sig")
                zf.writestr("base/manifest/AndroidManifest.xml", b"xml")
            self.assertGreater(ppi.verify_signed_aab(signed), 0)

            unsigned = Path(tmp) / "unsigned.aab"
            with zipfile.ZipFile(unsigned, "w") as zf:
                zf.writestr("base/manifest/AndroidManifest.xml", b"xml")
            with self.assertRaises(ppi.PlayPublishError):
                ppi.verify_signed_aab(unsigned)

    def test_format_play_release_notes_respects_limit(self) -> None:
        long_notes = "A" * 600
        formatted = ppi.format_play_release_notes(long_notes, "1.2.99")
        self.assertLessEqual(len(formatted), ppi.PLAY_RELEASE_NOTES_MAX_CHARS)
        self.assertIn("https://github.com/Max97k/GPSPY/releases/tag/v1.2.99", formatted)

    def test_publish_aab_to_play_commits_and_rolls_back_on_error(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            aab = Path(tmp) / "app-release.aab"
            aab.write_bytes(b"aab-bytes")
            calls: list[tuple[str, str]] = []

            def fake_urlopen(req, timeout=60):
                calls.append((req.get_method(), req.full_url))
                if req.full_url.endswith("/edits"):
                    return FakeResponse({"id": "edit-1"})
                if "bundles" in req.full_url:
                    return FakeResponse({"versionCode": 200})
                return FakeResponse({})

            res = ppi.publish_aab_to_play("com.gpsspy.gpstracker", aab, "tok", urlopen_fn=fake_urlopen)
            self.assertEqual(res["versionCode"], 200)
            self.assertTrue(any(m == "POST" and url.endswith(":commit") for m, url in calls))

            delete_calls: list[str] = []

            def failing_urlopen(req, timeout=60):
                if req.get_method() == "DELETE":
                    delete_calls.append(req.full_url)
                    return FakeResponse({})
                if req.full_url.endswith("/edits"):
                    return FakeResponse({"id": "edit-2"})
                raise urllib.error.HTTPError(
                    req.full_url,
                    400,
                    "Bad Request",
                    {},
                    io.BytesIO(b"draft app error"),
                )

            with self.assertRaises(ppi.PlayPublishError):
                ppi.publish_aab_to_play("com.gpsspy.gpstracker", aab, "tok", urlopen_fn=failing_urlopen)
            self.assertEqual(len(delete_calls), 1)

    def test_sync_github_release_creates_and_edits(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            apk = Path(tmp) / "app-release.apk"
            apk.write_bytes(b"apk")
            commands: list[list[str]] = []

            def fake_run(cmd, **kwargs):
                commands.append(cmd)
                if "view" in cmd:
                    return subprocess.CompletedProcess(cmd, 1, stdout="", stderr="not found")
                return subprocess.CompletedProcess(cmd, 0, stdout="", stderr="")

            url = ppi.sync_github_release(
                version_name="1.2.99",
                version_code=199,
                track="internal",
                notes="Initial notes",
                assets=[apk],
                run_fn=fake_run,
                which_fn=lambda name: "gh" if name == "gh" else None,
            )
            self.assertEqual(url, "https://github.com/Max97k/GPSPY/releases/tag/v1.2.99")
            self.assertEqual(commands[1][1:4], ["release", "create", "v1.2.99"])

    def test_verify_python_spdx_headers_and_compliance_staging(self) -> None:
        repo_root = Path(__file__).resolve().parent.parent
        self.assertGreaterEqual(ppi.verify_python_spdx_headers(repo_root), 2)

        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            sbom = root / "app-sbom.json"
            wear_sbom = root / "wear-sbom.json"
            lic = root / "app-artifacts.json"
            wear_lic = root / "wear-artifacts.json"
            lic.write_text(json.dumps([{"groupId": "androidx.core"}]), encoding="utf-8")
            wear_lic.write_text(json.dumps([{"groupId": "androidx.wear"}]), encoding="utf-8")

            valid_app = {
                "bomFormat": "CycloneDX",
                "specVersion": "1.6",
                "metadata": {
                    "component": {
                        "group": "com.max97k",
                        "name": "gpspy",
                        "version": "1.2.99",
                        "licenses": [{"license": {"id": "Apache-2.0"}}],
                    }
                },
                "components": [{"name": "core-ktx"}],
                "dependencies": [{"ref": "root", "dependsOn": []}],
            }
            valid_wear = json.loads(json.dumps(valid_app))
            valid_wear["metadata"]["component"]["name"] = "gpspy-wear"

            sbom.write_text(json.dumps(valid_app), encoding="utf-8")
            wear_sbom.write_text(json.dumps(valid_wear), encoding="utf-8")

            self.assertEqual(ppi.verify_sbom(sbom, "1.2.99", expected_name="gpspy")["version"], "1.2.99")
            self.assertEqual(ppi.verify_sbom(wear_sbom, "1.2.99", expected_name="gpspy-wear")["version"], "1.2.99")

            staged = ppi.stage_release_compliance_assets(
                staging_dir=root / "stage",
                version_name="1.2.99",
                sbom_path=sbom,
                licensee_path=lic,
                wear_sbom_path=wear_sbom,
                wear_licensee_path=wear_lic,
            )
            self.assertEqual(
                [p.name for p in staged],
                [
                    "gpspy-v1.2.99-sbom.cdx.json",
                    "gpspy-v1.2.99-licenses.json",
                    "gpspy-v1.2.99-wear-sbom.cdx.json",
                    "gpspy-v1.2.99-wear-licenses.json",
                    "gpspy-v1.2.99-SHA256SUMS.txt",
                ],
            )
            for line in staged[-1].read_text(encoding="utf-8").splitlines():
                digest, fname = line.split("  ", 1)
                self.assertEqual(digest, hashlib.sha256((root / "stage" / fname).read_bytes()).hexdigest())


if __name__ == "__main__":
    unittest.main()
