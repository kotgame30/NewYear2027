"""Small offline regression fixtures. No campaign files are needed."""
import io
from unittest.mock import patch
from pathlib import Path
import tempfile
import unittest
from zipfile import ZipFile, ZipInfo

import pair_release as p


def zip_bytes(entries):
    data = io.BytesIO()
    with ZipFile(data, "w") as archive:
        for name, blob in entries:
            archive.writestr(name, blob)
    data.seek(0)
    return data


class PairTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)

    def test_receipt_keeps_lucky_first(self):
        inputs = {"LuckyGroundwork.jar": "a" * 64, p.OLD: p.OLD_SHA}
        text = p.sums(inputs)
        self.assertEqual(list(p.parse_sums(text)), list(inputs))
        with self.assertRaises(ValueError):
            p.parse_sums(text + text.upper())
        with self.assertRaises(ValueError):
            p.parse_sums(text.replace(p.OLD_SHA.encode(), b"broken"))

    def test_wrong_original_stops_before_output(self):
        for name in p.PINS:
            (self.root / name).write_bytes(b"not the official archive")
        with self.assertRaisesRegex(ValueError, "original archive"):
            p.source_paths(self.root)
        (self.root / p.SUMS).write_bytes(p.sums({"foo.jar": "0" * 64}))
        with self.assertRaisesRegex(ValueError, "receipt"):
            p.source_paths(self.root)

    def test_overlay_is_deterministic_and_exclusive(self):
        changes = {p.OLD: (p.NEW, b"rc")}
        raw = zip_bytes([("LuckyGroundwork.jar", b"first"), (p.OLD, b"old"), ("data/keep", b"unchanged")])
        with ZipFile(raw) as z:
            one, two = self.root / "1.zip", self.root / "2.zip"
            p.overlay(z, one, changes)
            p.overlay(z, two, changes)
            self.assertEqual(p.file_hash(one), p.file_hash(two))
            with self.assertRaises(FileExistsError):
                p.overlay(z, one, changes)
            with ZipFile(one) as result:
                p.verify_overlay(z, result, changes)
                self.assertEqual(result.namelist(), ["LuckyGroundwork.jar", p.NEW, "data/keep"])
            tampered = zip_bytes([("LuckyGroundwork.jar", b"first"), (p.NEW, b"rc"), ("data/keep", b"changed")])
            with ZipFile(tampered) as result, self.assertRaisesRegex(ValueError, "data/keep"):
                p.verify_overlay(z, result, changes)

    def test_unsafe_duplicate_and_oversize_zip(self):
        link = ZipInfo("link")
        link.external_attr = 0o120777 << 16
        examples = [[("Mods/a.jar", b""), ("mods/A.jar", b"")],
                    [("../outside", b"")], [("x//y", b"")], [("C:/tmp", b"")],
                    [("NUL.txt", b"")], [(link, b"target")], [("name", b"01234")]]
        for entries in examples:
            with self.subTest(entries=entries), ZipFile(zip_bytes(entries)) as z, self.assertRaises(ValueError):
                p.safe_zip(z, 4)

    def test_wrappers_keep_bom_and_rules(self):
        old = f"'{p.OLD}'".encode()
        new = f"'{p.NEW}'".encode()
        script = b"\xef\xbb\xbf" + old + b"\r\nsecure-profile=true\r\n"
        self.assertEqual(p.replace_once(script, old, new), script.replace(old, new))
        for value in (b"", old + old):
            with self.assertRaises(ValueError):
                p.replace_once(value, old, new)

    def test_locks_with_forged_hash_or_duplicate(self):
        lock = [{"file": "create-1.21.1-6.0.10.jar" if i == 0 else f"{i}.jar",
                 "version": "6.0.10+mc1.21.1", "url": "https://invalid.invalid/", "size": i,
                 "sha512": "a" * 128, "sha1": "a" * 40} for i in range(10)]
        files = [{"path": "mods/" + d["file"], "hashes": {k: d[k] for k in ("sha512", "sha1")},
                  "env": {"client": "required", "server": "required"}, "fileSize": d["size"],
                  "downloads": [d["url"]]} for d in lock]
        index = {"formatVersion": 1, "game": "minecraft", "dependencies": p.GAME, "files": files}
        self.assertEqual(len(p.locked_files(index, lock)), 10)
        files[-1]["hashes"]["sha512"] = "0" * 128
        with self.assertRaises(ValueError):
            p.locked_files(index, lock)
        lock[-1], files[-1] = lock[1], files[1]
        with self.assertRaises(ValueError):
            p.locked_files(index, lock)

    def test_wrong_game_jar_and_test_fixtures(self):
        path = self.root / p.NEW
        path.write_bytes(zip_bytes([("shelterchecks/Scenario.class", b"")]).getvalue())
        with self.assertRaises(ValueError):
            p.candidate(path)
        proper = ["frostbases/FrostBases.class", "frostbases/Combat.class", "frostbases/AirBlock.class",
                  "frostbases.mixins.json", "META-INF/neoforge.mods.toml"]
        for extra in ("smoke/Smoke.class", "data/secrets.dat", "assets/bad.jar", "shelterchecks/Proof.class"):
            path.write_bytes(zip_bytes([(n, b"") for n in proper + [extra]]).getvalue())
            with self.assertRaisesRegex(ValueError, "Unexpected content"):
                p.candidate(path)

    def test_credits_and_unapproved_track(self):
        required = ["frostbases/FrostBases.class", "frostbases/Combat.class", "frostbases/AirBlock.class",
                    "frostbases.mixins.json", "META-INF/neoforge.mods.toml"]
        path = self.root / p.NEW
        path.write_bytes(zip_bytes([(n, b"") for n in required]).getvalue())
        with self.assertRaisesRegex(ValueError, "attribution"):
            p.candidate(path)
        # 165 files with the right extension and count are insufficient.
        records = required + sorted(p.CREDITS) + ["assets/frostbases/sounds.json"] + [
            f"assets/frostbases/sounds/{i}.ogg" for i in range(165)]
        path.write_bytes(zip_bytes([(n, b"example") for n in records]).getvalue())
        with self.assertRaisesRegex(ValueError, "reviewed public sounds"):
            p.candidate(path)

    def test_installed_extra_jar_wrong_cache_or_resources(self):
        guest = self.root / "client"
        server = self.root / "server"
        for game in (guest, server):
            (game / "mods").mkdir(parents=True)
        (guest / "resourcepacks").mkdir()
        (guest / "resourcepacks" / p.PIXEL).write_bytes(b"wrong")
        with self.assertRaisesRegex(ValueError, "BlueWatch"):
            p.installed(guest, server, {}, {})
        path = guest / "mods" / "a.jar"
        path.write_bytes(b"wrong")
        with self.assertRaisesRegex(ValueError, "JAR mismatch"):
            p.verify_cache(path.parent, {path.name: {"size": 5, "sha512": "0" * 128}})
        self.assertFalse((server / "mods" / "a.jar").exists())
        with patch.object(p, "PIXEL_SHA", p.sha(b"wrong")):
            (guest / "options.txt").write_text('resourcePacks:["file/BlueWatch-Pixel.zip","mod_resources"]')
            with self.assertRaisesRegex(ValueError, "Enable BlueWatch"):
                p.installed(guest, server, {}, {})
            (guest / "options.txt").write_text('resourcePacks:["mod_resources","file/BlueWatch-Pixel.zip"]')
            with self.assertRaisesRegex(ValueError, "24 game JARs"):
                p.installed(guest, server, {}, {})


if __name__ == "__main__":
    unittest.main()
