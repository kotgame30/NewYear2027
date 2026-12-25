#!/usr/bin/env python3
"""Build a private FrostBases sound pack from local, user-provided clips only."""

import argparse
import json
import math
import shutil
import subprocess
import tempfile
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED

SERIES = ("despicable", "phineas")
CUES = ("access_granted", "access_denied", "sensor_trip", "alarm", "power_lost",
        "install", "open", "close", "breached", "on", "off",
        "engine_start", "engine_work", "engine_stop", "contact", "fuel", "reserve", "low", "load_lost",
        "crank", "rotor", "latch", "seal", "link", "drill", "split",
        "watch_alarm", "contact_bell", "quiet_tap", "drill_call", "line_fault", "line_live",
        "black_out", "trip_ready", "trip_warning", "reload", "mist_prime", "interference",
        "escape_trip", "evacuation", "paper_pin", "paper_print",
        "sluice_fill", "sluice_return", "valve", "solder", "charged", "paper_cut", "cartridge",
        "radio_lock", "plume_smoke", "plume_resin", "plume_frost", "plume_weak")


RANGE={"watch_alarm":23,"contact_bell":13,"quiet_tap":5,"drill_call":12,"line_fault":10,"line_live":9,"black_out":9,"trip_ready":8,"trip_warning":12,"reload":9,"mist_prime":10,"interference":8,"escape_trip":14,"evacuation":24,"paper_pin":7,"paper_print":6,
    "sluice_fill":13,"sluice_return":12,"valve":10,"solder":7,"charged":7,"paper_cut":9,
    "cartridge":8,"radio_lock":6,"plume_smoke":11,"plume_resin":11,"plume_frost":11,"plume_weak":11}

# Sound-level modifiers match the stock manifest for both humorous series.
# Retaining these keeps their relative audibility and warning character even
# when the source file changes. The test checks the table against resources.
STYLE={"watch_alarm":(1.14,1.26),"contact_bell":(1.39,1.04),"quiet_tap":(.79,.65),
    "drill_call":(1.33,.93),"line_fault":(.75,1),"line_live":(1.17,.92),
    "black_out":(1.18,.88),"trip_ready":(1.17,.93),"trip_warning":(.73,1.3),
    "reload":(1.22,.91),"interference":(.68,.74),"escape_trip":(.74,1.09),
    "evacuation":(.7,1.45),"paper_pin":(1.31,.83),"paper_print":(1.32,.79)}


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
LOOPS={"engine_work","sluice_fill","sluice_return"}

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
    allowed={f"{series}/{cue}" for series in SERIES for cue in CUES}
    if set(chosen)-allowed:raise ValueError(f"Unknown cue(s): {', '.join(sorted(set(chosen)-allowed))}")
    for key in sorted(allowed):
        series,cue=key.split("/")
        direct=[root/series/(cue+ext) for ext in MEDIA if (root/series/(cue+ext)).exists()]
        if len(direct)>1 or (direct and key in chosen):
            raise ValueError(f"Several sources for {key}; keep exactly one.")
        limit=6.0 if cue in LOOPS else 10.0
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
