#!/usr/bin/env python3
"""Build a private FrostBases sound pack from local, user-provided clips only."""
STAGE={"despicable/beacons":4,"despicable/cheer":3,"despicable/scan":3,"despicable/laundry":10,"despicable/puff":3,"despicable/bulb":3,"despicable/freeze":3,"despicable/panic":3,"phineas/hat":5,"phineas/revenge":4,"phineas/welcome":8}

import argparse
import json
import math
import shutil
import subprocess
import tempfile
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED

SERIES = ("despicable", "phineas")
CUES = (
    "access_granted", "access_denied", "sensor_trip", "alarm", "power_lost", "install",
    "open", "close", "breached", "on", "off", "engine_start",
    "engine_work", "engine_stop", "contact", "fuel", "reserve", "low",
    "load_lost", "crank", "rotor", "latch", "seal", "link",
    "drill", "split", "watch_alarm", "watch_answer", "grate_pull", "pressure_lock",
    "noose_draw", "ram_hit", "grate_free", "ink_step", "watch_clear", "filter_rest",
    "contact_bell", "quiet_tap", "drill_call", "line_fault", "line_live", "black_out",
    "trip_ready", "trip_warning", "reload", "mist_prime", "interference", "escape_trip",
    "evacuation", "paper_pin", "paper_print", "sluice_fill", "sluice_return", "valve",
    "solder", "charged", "paper_cut", "cartridge", "radio_lock", "plume_smoke",
    "plume_resin", "plume_frost", "plume_weak", "aim", "fix", "fire",
    "burst", "burst_follow", "shield", "impact", "empty_feed", "cool", "gust",
    "air_change", "air_hiss", "air_scrape", "air_flap", "footfall", "spring",
    "canopy", "final_call", "settle", "pawl", "safe_dial", "safe_unlock",
    "safe_close", "shelf_slide", "door_stop", "seal_stop", "breaker_cut", "crt_on",
    "crt_off", "tuner", "air_work", "transformer", "bleed", "core_blast",
    "flow_start", "drain_start", "freeze_shot_1", "freeze_shot_2", "freeze_shot_3", "freeze_hit",
    "trap_catch", "trap_floor", "trap_lift", "trap_compress", "trap_ram", "trap_retract",
    "trap_gate_warn", "trap_gate", "trap_gate_stop", "trap_winch", "trap_paint", "trap_splat",
    "trap_spikes", "jet_valve", "jet_burst", "rail_charge", "rail_shot", "air_reverse",
    "air_stop",
)

RANGE = {
    "watch_alarm":32, "watch_answer":32, "grate_pull":10, "pressure_lock":13,
    "noose_draw":12, "ram_hit":12, "grate_free":12, "ink_step":5, "watch_clear":18, "filter_rest":10,
    "contact_bell":20, "quiet_tap":5, "drill_call":12, "line_fault":10, "line_live":9, "black_out":9,
    "trip_ready":8, "trip_warning":12, "reload":9, "mist_prime":10, "interference":8, "escape_trip":14,
    "evacuation":24, "paper_pin":7, "paper_print":6, "sluice_fill":13, "sluice_return":12, "valve":10,
    "solder":7, "charged":7, "paper_cut":9, "cartridge":8, "radio_lock":6, "plume_smoke":11,
    "plume_resin":11, "plume_frost":11, "plume_weak":11, "aim":17, "fix":18, "fire":23,
    "burst":19, "burst_follow":19, "shield":15, "impact":14, "empty_feed":10, "cool":11, "gust":13,
    "air_change":12, "air_hiss":9, "air_scrape":8, "air_flap":11, "footfall":12, "spring":8,
    "canopy":8, "final_call":21, "settle":22, "pawl":9, "safe_dial":5,
    "crt_on":7,
    "crt_off":7, "tuner":6, "air_work":12, "transformer":7, "bleed":10, "core_blast":29,
    "flow_start":13, "drain_start":12, "freeze_hit":14,
    "trap_catch":11, "trap_floor":13, "trap_lift":11, "trap_compress":12, "trap_ram":14, "trap_retract":11,
    "trap_gate_warn":13, "trap_gate":14, "trap_gate_stop":14, "trap_winch":12, "trap_paint":13, "trap_splat":12,
    "trap_spikes":12, "jet_valve":15, "rail_charge":26, "rail_shot":29, "air_reverse":12,
    "air_stop":8,
}
RANGE.update({"beacons":6,"cheer":6,"scan":6,"laundry":5,"puff":7,"bulb":7,"freeze":8,"panic":7,"hat":7,"revenge":7,"welcome":8})

# Sound-level modifiers match the stock manifest for both humorous series.
# Retaining these keeps their relative audibility and warning character even
# when the source file changes. The test checks the table against resources.
# These dedicated recordings are already cut to their mechanical phases.
# The neutral-pitch CLI flag remains accepted for existing callers.
STYLE={"watch_alarm":(1,1),"quiet_tap":(1,.72),
    "drill_call":(1,1),"line_fault":(1,1),"line_live":(1,1),
    "black_out":(1,.93),"trip_ready":(1,.95),"trip_warning":(1,1.17),
    "reload":(1,1),"interference":(1,.96),"escape_trip":(1,1.1),
    "evacuation":(1,1.31),"paper_pin":(1,.82),"paper_print":(1,.89),
    "crt_on":(1,.7),"crt_off":(1,.78),"tuner":(1,.96)}


def sound_entry(key, neutral_pitch=False):
    _,cue=key.split("/")
    sample=dict(name=f"frostbases:local/{key}",attenuation_distance=RANGE.get(cue,16))
    if cue in STYLE:
        pitch,volume=STYLE[cue]
        sample.update(pitch=1 if neutral_pitch else pitch,volume=volume)
    return {"replace":True,"subtitle":f"subtitles.frostbases.{cue}","sounds":[sample]}


# Direct clips can use any of these local media containers. A manifest can select
# explicitly bounded audio intervals from a local file, without modifying it.
MEDIA=(".ogg",".wav",".mp3",".m4a",".flac",".opus",".aac",".mp4",".mkv",".webm")
LOOPS={"engine_work","sluice_fill","sluice_return","air_work","transformer"}

def vorbis_info(data):
    ident=data[:64].find(b"\x01vorbis")
    if not data.startswith(b"OggS") or ident<0 or len(data)<ident+16:
        return None
    rate=int.from_bytes(data[ident+12:ident+16],"little")
    channels=data[ident+11]
    offset=0; samples=0; serial=None; eos=False
    while offset<len(data):
        if data[offset:offset+4]!=b"OggS" or offset+27>len(data):return None
        flags=data[offset+5]
        if data[offset+4]!=0 or eos or (offset==0 and not flags&2):return None
        eos=bool(flags&4)
        size=data[offset+26]; stop=offset+27+size
        if stop>len(data):return None
        stream=int.from_bytes(data[offset+14:offset+18],"little")
        if serial is None:serial=stream
        if serial!=stream:return None # deliberately exclude chained streams
        granule=int.from_bytes(data[offset+6:offset+14],"little",signed=True)
        samples=max(samples,granule)
        offset=stop+sum(data[offset+27:stop])
    if offset!=len(data) or not eos or rate<8000 or samples<=0:return None
    return channels,samples/rate

def clip_path(root, filename):
    if not isinstance(filename,str) or not filename or Path(filename).is_absolute():
        raise ValueError("Clip file must be a relative local filename.")
    clip=(root/filename).resolve()
    if not clip.is_relative_to(root.resolve()) or clip.suffix.lower() not in MEDIA or not clip.is_file():
        raise ValueError(f"Not a local clip inside {root}: {filename}")
    return clip

def unique_object(pairs):
    result={}
    for key,value in pairs:
        if key in result:raise ValueError(f"Duplicate JSON key: {key}")
        result[key]=value
    return result


def clips_for(root):
    manifest=root/"clips.json"
    chosen=json.loads(manifest.read_text("utf-8-sig"),object_pairs_hook=unique_object) if manifest.exists() else {}
    if not isinstance(chosen,dict):raise ValueError("clips.json must be an object.")
    allowed={f"{series}/{cue}" for series in SERIES for cue in CUES} | set(STAGE)
    if set(chosen)-allowed:raise ValueError(f"Unknown cue(s): {', '.join(sorted(set(chosen)-allowed))}")
    for key in sorted(allowed):
        series,cue=key.split("/")
        direct=[root/series/(cue+ext) for ext in MEDIA if (root/series/(cue+ext)).exists()]
        if len(direct)>1 or (direct and key in chosen):
            raise ValueError(f"Several sources for {key}; keep exactly one.")
        limit=STAGE.get(key,6.0 if cue in LOOPS else 10.0)
        if key in chosen:
            spec=chosen[key]
            if not isinstance(spec,dict) or set(spec)!={"file","start","end"}:
                raise ValueError(f"{key}: use {{file,start,end}} (seconds).")
            start,end=spec["start"],spec["end"]
            if (type(start) not in (int,float) or type(end) not in (int,float)
                or not math.isfinite(start) or not math.isfinite(end) or not 0<=start<end
                or end-start>limit):raise ValueError(f"{key}: select an interval up to {limit:g} seconds.")
            yield key,clip_path(root,spec["file"]),float(start),float(end)-float(start),limit
        elif direct:
            yield key,clip_path(root,str(direct[0].relative_to(root))),None,None,limit

def convert(clip,key,start,length,limit,ffmpeg,tmp):
    if clip.suffix.lower()==".ogg" and start is None and clip.stat().st_size<=4_000_000:
        data=clip.read_bytes();info=vorbis_info(data)
        if info and info[0]==1 and info[1]<=limit+.05:return data
    if not ffmpeg:raise ValueError(f"{key}: conversion requires local FFmpeg; use --ffmpeg PATH or a mono Ogg Vorbis clip.")
    target=tmp/(key.replace("/","-")+".ogg")
    cmd=[str(ffmpeg),"-nostdin","-hide_banner","-loglevel","error","-protocol_whitelist","file,pipe"]
    if start is not None:cmd += ["-ss",str(start)]
    cmd += ["-i",str(clip),"-map","0:a:0","-vn","-t",str(length if length is not None else limit+.5),
            "-ac","1","-ar","24000","-c:a","libvorbis","-q:a","4",str(target)]
    subprocess.run(cmd,check=True,timeout=60)
    data=target.read_bytes();info=vorbis_info(data)
    if not info or info[0]!=1 or info[1]>limit+.05:
        raise ValueError(f"{key}: select a shorter clip, up to {limit:g} seconds (use clips.json).")
    if length is not None and abs(info[1]-length)>.05:
        raise ValueError(f"{key}: the requested interval extends beyond the available audio.")
    return data

def main():
    cli=argparse.ArgumentParser(description=__doc__)
    cli.add_argument("clips",type=Path,help="Local clip folder; optional clips.json for cut intervals")
    cli.add_argument("output",type=Path,help="New resource-pack ZIP")
    cli.add_argument("--ffmpeg",type=Path,help="Existing local FFmpeg executable (never downloaded)")
    cli.add_argument("--neutral-pitch",action="store_true",help="Keep supplied clip pitch (still retain stock volume and range)")
    options=cli.parse_args()
    if not options.clips.is_dir():cli.error("The clips folder must exist.")
    if options.output.exists():cli.error("Output already exists; choose a different ZIP.")
    ffmpeg=options.ffmpeg or shutil.which("ffmpeg")
    if ffmpeg and not Path(ffmpeg).is_file():cli.error("FFmpeg executable not found.")
    sounds={};files={}
    try:
        with tempfile.TemporaryDirectory(prefix="frostbases-audio-") as folder:
            for name,clip,start,length,limit in clips_for(options.clips.resolve()):
                series,cue=name.split("/")
                data=convert(clip,name,start,length,limit,ffmpeg,Path(folder))
                sounds[f"device.{series}.{cue}"]=sound_entry(name,options.neutral_pitch)
                files[f"assets/frostbases/sounds/local/{name}.ogg"]=data
        with ZipFile(options.output,"x",ZIP_DEFLATED) as output:
            output.writestr("pack.mcmeta",json.dumps({"pack":{"pack_format":34,"description":"FrostBases - local equipment sounds"}}))
            output.writestr("assets/frostbases/sounds.json",json.dumps(sounds,indent=2))
            for target,data in files.items():output.writestr(target,data)
    except (ValueError,OSError,subprocess.SubprocessError) as error:cli.error(str(error))
    print(f"{options.output} ({len(files)} optional sound overrides)")

if __name__=="__main__":
    main()
