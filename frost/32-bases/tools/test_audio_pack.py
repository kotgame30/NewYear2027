#!/usr/bin/env python3
"""Verify optional local sound packaging using only generated test signals."""
import argparse
import hashlib
import json
import math
from html.parser import HTMLParser
from pathlib import Path
import shutil
import struct
import subprocess
import sys
import tempfile
import unittest
import wave
from zipfile import ZipFile

import prepare_audio_pack as pack
import sound_catalog

TOOLS=Path(__file__).resolve().parent
RESOURCES=TOOLS.parent/"resources/assets/frostbases"
FFMPEG=None
JAR=None


def beep(path,seconds=1.5,frequency=800,channels=2):
    rate=24000
    samples=[]
    for i in range(round(rate*seconds)):
        t=i/rate
        envelope=min(1,t*100,(seconds-t)*100)
        hz=frequency(t) if callable(frequency) else frequency
        n=round(3000*envelope*math.sin(2*math.pi*hz*t))
        samples.extend([n]*channels)
    with wave.open(str(path),"wb") as w:
        w.setnchannels(channels);w.setsampwidth(2);w.setframerate(rate)
        w.writeframes(struct.pack(f"<{len(samples)}h",*samples))


class Buttons(HTMLParser):
    def __init__(self):super().__init__();self.buttons=[]
    def handle_starttag(self,tag,attrs):
        if tag=="button":self.buttons.append(dict(attrs))


class AudioPack(unittest.TestCase):
    def setUp(self):
        self.tmp=tempfile.TemporaryDirectory(prefix="frost-audio-test-")
        self.addCleanup(self.tmp.cleanup)
        self.root=Path(self.tmp.name)
        self.clips=self.root/"clips"
        for series in pack.SERIES:(self.clips/series).mkdir(parents=True)

    def cli(self,name="test.zip",expect=True,extra=()):
        out=self.root/name
        cmd=[sys.executable,"-I","-B",str(TOOLS/"prepare_audio_pack.py"),str(self.clips),str(out)]
        if FFMPEG:cmd += ["--ffmpeg",str(FFMPEG)]
        result=subprocess.run(cmd+list(extra),capture_output=True,timeout=90)
        report=(result.stdout+result.stderr).decode("utf8",errors="replace")
        if expect:self.assertEqual(result.returncode,0,report)
        else:
            self.assertNotEqual(result.returncode,0,report);self.assertFalse(out.exists())
        return out,report

    def manifest(self,spec):
        (self.clips/"clips.json").write_text(json.dumps(spec),"utf8")

    def test_registered_device_events_and_masters(self):
        import re
        import nii_cues
        nii_cues.check()
        table=nii_cues.manifest()
        enum=(TOOLS.parent/"src/frostbases/EquipmentSeries.java").read_text("utf8")
        body=enum.split("enum Signal {",1)[1].split(";",1)[0]
        rows=re.findall(r'([A-Z_0-9]+)\("([a-z0-9_]+)"(?:,\s*(\d+))?\)',body)
        self.assertEqual(tuple(k for _,k,_ in rows),pack.CUES)
        self.assertEqual(len(table),len(pack.CUES)*3+len(pack.STAGE))
        for series in nii_cues.SERIES_ALL:
            self.assertEqual(nii_cues.stem(series,"aim"),"foley/turret_servo")
            self.assertEqual(nii_cues.stem(series,"burst"),"foley/turret_fire")
            self.assertTrue(nii_cues.stem(series,"rail_shot").startswith("field/"))
        for _,name,distance in rows:
            samples=[table[f"device.{s}.{name}"]["sounds"][0] for s in nii_cues.SERIES_ALL]
            self.assertEqual({s["attenuation_distance"] for s in samples},{int(distance or 16)},name)
            if name.startswith("trap_") or name in {"access_denied","evacuation","contact_bell","core_blast"}:
                self.assertEqual(samples[0],samples[1],name)
                self.assertEqual(samples[1],samples[2],name)
        def duration(cue):
            file=RESOURCES/"sounds"/(nii_cues.stem("standard",cue)+".ogg")
            return pack.vorbis_info(file.read_bytes())[1]
        self.assertAlmostEqual(duration("contact_bell"),1.96,delta=.01)
        self.assertLess(duration("evacuation"),.5)
        self.assertLess(duration("trap_gate"),.32)
        self.assertGreater(duration("trap_gate_stop"),.9)
        self.assertLess(duration("open"),.32)
        self.assertLess(duration("close"),.4)
        self.assertLessEqual(duration("seal"),.61)
        self.assertLessEqual(duration("shelf_slide"),.66)
        self.assertEqual(pack.LOOPS,{"engine_work","sluice_fill","sluice_return","air_work","transformer"})

    def test_metadata_matches_all_stock_events(self):
        stock=json.loads((RESOURCES/"sounds.json").read_text("utf8"))
        languages=[json.loads(path.read_text("utf8")) for path in (RESOURCES/"lang").glob("*.json")]
        self.assertEqual(len(stock),len(pack.CUES)*3+len(pack.STAGE))
        self.assertEqual(len(pack.CUES),122)
        self.assertEqual(len(pack.CUES),len(set(pack.CUES)))
        self.assertEqual(len(pack.STYLE),17)
        self.assertNotIn("contact_bell",pack.STYLE)
        for series in pack.SERIES:
            bell=stock[f"device.{series}.contact_bell"]["sounds"]
            self.assertEqual(bell,[dict(name="frostbases:foley/contact_bell",attenuation_distance=20)])
            for cue in pack.CUES+tuple(key.split("/")[1] for key in pack.STAGE if key.startswith(series+"/")):
                key=f"device.{series}.{cue}"
                row=pack.sound_entry(f"{series}/{cue}")
                original=stock[key]
                self.assertEqual(row["subtitle"],original["subtitle"],key)
                self.assertTrue(all(row["subtitle"] in language for language in languages),key)
                self.assertEqual({k:v for k,v in row["sounds"][0].items() if k!="name"},
                                 {k:v for k,v in original["sounds"][0].items() if k!="name"},key)
                self.assertTrue(row["replace"])
        self.assertEqual(len({stock[f"device.despicable.{c}"]["subtitle"] for c in ("alarm","watch_alarm","drill_call")}),3)

    def test_empty_pack(self):
        out,_=self.cli()
        with ZipFile(out) as z:
            self.assertEqual(set(z.namelist()),{"pack.mcmeta","assets/frostbases/sounds.json"})
            self.assertEqual(json.loads(z.read("assets/frostbases/sounds.json")),{})
        before=out.read_bytes()
        _,report=self.cli(expect=False,name="other.zip",extra=("--invalid-option",))
        self.assertIn("unrecognized arguments",report)
        result=subprocess.run([sys.executable,"-I","-B",str(TOOLS/"prepare_audio_pack.py"),str(self.clips),str(out)],capture_output=True,timeout=30)
        self.assertNotEqual(result.returncode,0);self.assertEqual(out.read_bytes(),before)

    def test_converted_direct_and_bounded_alarms_are_independent(self):
        if not FFMPEG:self.skipTest("local FFmpeg not specified")
        direct=self.clips/"despicable/alarm.wav";beep(direct,1.0,800)
        raw=self.clips/"phineas/source.wav"
        # Distinguish the requested center interval from the beginning/tail.
        beep(raw,2.0,lambda t: 1200 if .25<=t<=1.0 else 600)
        original={x:hashlib.sha256(x.read_bytes()).digest() for x in (direct,raw)}
        self.manifest({"phineas/drill_call":{"file":"phineas/source.wav","start":.3,"end":.9}})
        out,_=self.cli()
        prefix="assets/frostbases/"
        with ZipFile(out) as z:
            m=json.loads(z.read(prefix+"sounds.json"))
            self.assertEqual(set(m),{"device.despicable.alarm","device.phineas.drill_call"})
            self.assertEqual(set(z.namelist()),{"pack.mcmeta",prefix+"sounds.json",prefix+"sounds/local/despicable/alarm.ogg",prefix+"sounds/local/phineas/drill_call.ogg"})
            for path,duration in (("despicable/alarm",1.0),("phineas/drill_call",.6)):
                key="device."+path.replace("/",".");audio=z.read(prefix+f"sounds/local/{path}.ogg")
                channels,length=pack.vorbis_info(audio)
                self.assertEqual(channels,1);self.assertAlmostEqual(length,duration,delta=.035)
                self.assertEqual(m[key],pack.sound_entry(path))
                if path.endswith("alarm"):
                    (self.clips/"despicable/watch_alarm.ogg").write_bytes(audio)
                    self.assertIsNone(pack.vorbis_info(audio[:-12]))
                else:
                    # Confirm FFmpeg can decode the generated file and the
                    # selection is the actual 1200 Hz band, not just 0.6s long.
                    result=subprocess.run([str(FFMPEG),"-nostdin","-hide_banner","-loglevel","error",
                        "-f","ogg","-i","pipe:0","-ac","1","-ar","24000","-f","s16le","pipe:1"],
                        input=audio,capture_output=True,check=True,timeout=30)
                    decoded=struct.unpack(f"<{len(result.stdout)//2}h",result.stdout)
                    window=decoded[240:1200]
                    crossings=sum(a<=0<b for a,b in zip(window,window[1:]))
                    self.assertAlmostEqual(crossings*24000/len(window),1200,delta=75)
            self.assertNotIn("device.despicable.watch_alarm",m)
        # Raw mono Vorbis gets carried through byte-for-byte; only the selected
        # watch_alarm mapping is added, and neutral-pitch keeps gain/range.
        outro,_=self.cli("neutral.zip",extra=("--neutral-pitch",))
        with ZipFile(outro) as z:
            m=json.loads(z.read(prefix+"sounds.json"))
            self.assertEqual(len(m),3)
            sample=m["device.despicable.watch_alarm"]["sounds"][0]
            self.assertEqual(sample["pitch"],1);self.assertEqual(sample["volume"],1);self.assertEqual(sample["attenuation_distance"],32)
            self.assertEqual(m["device.despicable.watch_alarm"]["subtitle"],"subtitles.frostbases.watch_alarm")
            self.assertEqual(z.read(prefix+"sounds/local/despicable/watch_alarm.ogg"),(self.clips/"despicable/watch_alarm.ogg").read_bytes())
        self.assertEqual(original,{x:hashlib.sha256(x.read_bytes()).digest() for x in (direct,raw)})

    def test_missing_duplicate_and_unsafe_selections_fail(self):
        self.manifest({"despicable/missing":{"file":"source.wav","start":0,"end":1}})
        _,report=self.cli(expect=False);self.assertIn("Unknown cue",report)
        outside=self.root/"outside.wav";beep(outside)
        self.manifest({"despicable/alarm":{"file":"../outside.wav","start":0,"end":1}})
        _,report=self.cli(expect=False);self.assertIn("Not a local clip",report)
        (self.clips/"clips.json").write_text('{"despicable/alarm":{},"despicable/alarm":{}}',"utf8")
        _,report=self.cli(expect=False);self.assertIn("Duplicate JSON key",report)
        (self.clips/"clips.json").unlink()
        beep(self.clips/"despicable/alarm.wav")
        self.manifest({"despicable/alarm":{"file":"despicable/alarm.wav","start":0,"end":1}})
        _,report=self.cli(expect=False);self.assertIn("Several sources",report)

    def test_audio_length_limits_and_missing_tail_fail(self):
        if not FFMPEG:self.skipTest("local FFmpeg not specified")
        beep(self.clips/"phineas/source.wav",.5)
        self.manifest({"phineas/drill_call":{"file":"phineas/source.wav","start":.25,"end":1.25}})
        _,report=self.cli(expect=False);self.assertIn("extends beyond",report)
        self.manifest({"phineas/engine_work":{"file":"phineas/source.wav","start":0,"end":6.1}})
        _,report=self.cli(expect=False);self.assertIn("up to 6 seconds",report)
        (self.clips/"clips.json").unlink();beep(self.clips/"phineas/engine_work.wav",6.5)
        _,report=self.cli(expect=False);self.assertIn("select a shorter clip",report)

    def test_soundboard_uses_event_modifiers(self):
        if not JAR:self.skipTest("stock JAR not specified")
        out=self.root/"soundboard";sound_catalog.build(JAR,out)
        parser=Buttons();page=(out/"Soundboard.html").read_text("utf8");parser.feed(page)
        self.assertEqual(len(parser.buttons),len(pack.CUES)*3+len(pack.STAGE))
        stock=json.loads((RESOURCES/"sounds.json").read_text("utf8"))
        for i,cue in enumerate(pack.CUES):
            for j,series in enumerate(sound_catalog.SERIES):
                b=parser.buttons[i*3+j];source=stock[f"device.{series}.{cue}"]["sounds"][0]
                self.assertEqual(b["data-clip"],"preview/"+source["name"].split(":",1)[1]+".ogg")
                self.assertEqual(float(b["data-rate"]),source.get("pitch",1))
                self.assertEqual(float(b["data-gain"]),source.get("volume",1))
                self.assertEqual(int(b["data-reach"]),source.get("attenuation_distance",16))
                self.assertEqual(int(b["data-loop"]),int(cue in pack.LOOPS))
        reactions=parser.buttons[len(pack.CUES)*3:]
        self.assertEqual({b["data-slot"]:int(b["data-limit"]) for b in reactions},pack.STAGE)
        self.assertEqual(len(reactions),len(pack.STAGE))
        for button in reactions:
            series,cue=button["data-slot"].split("/")
            key=f"device.{series}.{cue}"
            self.assertEqual(button["data-clip"],"preview/"+stock[key]["sounds"][0]["name"].split(":",1)[1]+".ogg")
            self.assertIn(sound_catalog.TRIGGERS[cue],page)
            self.assertIn(f"clips/{series}/{cue}.ogg",page)
        self.assertIn("preservesPitch=false",page)
        self.assertIn("https://creativecommons.org/publicdomain/zero/1.0/",page)
        self.assertIn("rubberduck",page)
        self.assertIn("Kenney",page)
        paths={s["name"] for event in stock.values() for s in event["sounds"]}
        self.assertEqual(len(list((out/"preview").rglob("*.ogg"))),len(paths))


if __name__=="__main__":
    cli=argparse.ArgumentParser(description=__doc__)
    cli.add_argument("--ffmpeg",type=Path,help="local FFmpeg executable")
    cli.add_argument("--jar",type=Path,help="stock FrostBases JAR for soundboard check")
    options=cli.parse_args()
    FFMPEG=options.ffmpeg or shutil.which("ffmpeg");JAR=options.jar
    if FFMPEG and not Path(FFMPEG).is_file():cli.error("FFmpeg executable not found")
    unittest.main(argv=[sys.argv[0],"-v"])
