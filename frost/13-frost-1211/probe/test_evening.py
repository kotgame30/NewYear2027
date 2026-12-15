"""Synthetic fixtures. Run from the stage directory with python -B probe/test_evening.py."""
from copy import deepcopy
from pathlib import Path
import tempfile
import unittest
import uuid
import json
import nbtlib as nbt

from evening import TICKS_PER_HOUR, snapshot, change, markdown


class Evening(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.player = str(uuid.uuid4())
        self.person = "PrivateTester"
        self.secret = "PrivateCustomOutcome"
        self.site = "wild-654321"
        self.token = str(uuid.uuid4())
        (self.root / "stats").mkdir()
        (self.root / "lucky-sites.tsv").write_text("header\n"+"x\n"*288, encoding="utf-8")

    def record(self, n):
        journal = nbt.File({
            "format": nbt.Int(1),
            "winterStats": nbt.Compound({self.player:nbt.Compound({
                "name":nbt.String(self.person), "BLOCKS":nbt.Long(n), "COINS":nbt.Long(2*n)})}),
            "used":nbt.Compound({self.site:nbt.Byte(1)} if n else {}),
            "wild":nbt.Compound({"654321":nbt.String(self.token)} if n else {}),
            "luckyOutcomes":nbt.Compound({self.secret:nbt.Int(n)})
        })
        journal.save(self.root / "lucky-integrated.nbt", gzipped=True)
        stats = {"minecraft:custom":{"minecraft:play_time":TICKS_PER_HOUR*n, "minecraft:sprint_one_cm":12100*n},
                 "minecraft:mined":{"minecraft:deepslate_iron_ore":3*n,"minecraft:dirt":500,
                                    "minecraft:ancient_debris":n,"luckygroundwork:lucky_block":2*n},
                 "minecraft:crafted":{"minecraft:oak_planks":4*n,"luckygroundwork:field_atlas":n}}
        (self.root/"stats"/(self.player+".json")).write_text(json.dumps({"stats":stats}),encoding="utf-8")
        return snapshot(self.root)

    def test_interval_and_privacy(self):
        a,b = self.record(1),self.record(2)
        session = change(b,a)
        self.assertEqual(len(session.wild),0)
        self.assertEqual(session.players[uuid.UUID(self.player)]["blocks"],1)
        report = markdown(session,True)
        self.assertIn("| 1 | 60,0 | 121 | 1 | 1,0 | 4 | 5 | 1 | 2 | 0 |",report)
        self.assertIn("Другие строки — 1",report)
        self.assertIn("2 разрушений",report)
        for hidden in [self.person,self.token,self.player,self.secret,"654321"]:
            self.assertNotIn(hidden,report)

    def test_invalid_pair(self):
        a,b = self.record(1),self.record(2)
        self.assertRaises(ValueError,change,a,b)
        for field in ("players","retired","wild","outcomes"):
            other=deepcopy(b)
            getattr(other,field).clear()
            self.assertRaises(ValueError,change,other,a)
        b.manifest=b"other map"
        self.assertRaises(ValueError,change,b,a)

    def test_signal_is_an_attempt(self):
        a,b = self.record(1),self.record(3)
        a.outcomes.clear()
        b.outcomes.clear()
        a.outcomes["signal"]=1
        b.outcomes["signal"]=3
        report=markdown(change(b,a),True)
        self.assertIn("Перекличка (попытки) — 2",report)
        self.assertIn("в сохранении не различаются",report)
        self.assertNotIn("Другие строки",report)

    def test_short_session_and_legacy_counts(self):
        session=self.record(1)
        session.outcomes.clear()
        session.players[uuid.UUID(self.player)]["ticks"]=1200
        report=markdown(session,False)
        self.assertIn("| 1 | 1,0 | 121 | 1 | — |",report)
        self.assertIn("с 0.8.1",report)


if __name__=="__main__":
    unittest.main()
