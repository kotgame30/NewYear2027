"""Game-ready mono mechanical audio. Normal resource builds use the committed OGG.
To repeat the CC0 edit, pass --mechanics and --industrial (the two effect directories)
and --ffmpeg with libvorbis. No recursive search or reference to any other sound pack.
Each resulting master and source has a content hash in foley/provenance.tsv.
"""
import argparse
import csv
import hashlib
import json
from pathlib import Path
import subprocess

from night_acoustics import BANK
from prepare_audio_pack import CUES, RANGE, SERIES, STAGE, STYLE, vorbis_info

ART=Path(__file__).resolve().parents[1]/"resources/assets/frostbases"
FOLEY=ART/"sounds/foley"
SERIES_ALL=("standard",)+SERIES
SUBTITLES={
    "burst_follow":("Очередь «Трещотки»","Ratchet fires"),
    "safe_dial":("Щёлкает деление диска","Dial clicks one step"),
    "safe_unlock":("Отходят ригели","Locking pins draw back"),
    "safe_close":("Тяжёлая дверца захлопывается","Heavy door closes"),
    "shelf_slide":("Скользит деревянная панель","Wooden panel slides"),
    "door_stop":("Створка упирается в раму","Door hits its stop"),
    "seal_stop":("Тяжёлая створка встаёт на упор","Heavy gate hits its stop"),
    "breaker_cut":("Размыкается рубильник","Breaker trips"),
    "crt_on":("Прогревается экран","Screen warms up"),
    "crt_off":("Гаснет экран","Screen shuts down"),
    "tuner":("Приёмник меняет частоту","Receiver changes frequency"),
    "air_work":("Гудит вентилятор","Fan whirrs"),
    "transformer":("Гудит обмотка","Coil hums"),
    "bleed":("С шипением падает давление","Pressure hisses out"),
    "core_blast":("Грохот взрыва и обвала","Blast and crashing debris"),
    "flow_start":("В трубу хлынула вода","Water surges into a pipe"),
    "drain_start":("Забулькал слив","Drain gurgles"),
    "freeze_shot_1":("Вылетает снежок","Snowball launches"),
    "freeze_shot_2":("Вылетает снежок","Snowball launches"),
    "freeze_shot_3":("Вылетает снежок","Snowball launches"),
    "freeze_hit":("Разбивается снежок","Snowball bursts"),
    "trap_catch":("Срывается защёлка","Catch snaps loose"),
    "trap_floor":("Распахивается настил","Floor panels drop"),
    "trap_lift":("Поднимается настил","Floor panels lift"),
    "trap_compress":("Сжимается пружина","Spring compresses"),
    "trap_ram":("Толкатель бьёт в упор","Ram hits its stop"),
    "trap_retract":("Втягивается шток","Rod retracts"),
    "trap_gate_warn":("Срывается стопор","Retaining pawl releases"),
    "trap_gate":("Опускается решётка","Grate drops"),
    "trap_gate_stop":("Решётка ударяет о пол","Grate hits the floor"),
    "trap_winch":("Трещит лебёдка","Winch rattles"),
    "trap_paint":("Фыркает сопло","Nozzle sputters"),
    "trap_splat":("Шлёпается краска","Paint splatters"),
    "trap_spikes":("Выдвигаются шипы","Spikes extend"),
}
SUBTITLES.update({
    "open":("Створка открывается","Door opens"),
    "close":("Створка закрывается","Door closes"),
    "evacuation":("Сигнал эвакуации","Evacuation alarm"),
})

# Original slot IDs remain the point of substitution. A mechanical variant is
# a direct resource, never an alias to another user-replaceable event.
# The field events sit among the base signals. Never infer the public
# recording list from a numeric slice of the enum.
HARDWARE=set(CUES[:CUES.index("aim")])-(set(BANK)-{"watch_alarm","line_fault","line_live","reload","reserve","latch"})
EXTRA=set("""freeze_shot_1 freeze_shot_2 freeze_shot_3 freeze_hit turret_servo turret_fire
    safe_dial safe_unlock safe_close shelf_slide gas_loop flood_loop core_blast""".split())
TRAPS={k for k in CUES if k.startswith("trap_")} - {"trap_gate_stop"}
NII={
    "reserve":"nii_relay", "safe_dial":"nii_step", "crt_on":"nii_crt_on",
    "crt_off":"nii_crt_off", "tuner":"nii_tuner", "paper_print":"nii_print",
    "safe_unlock":"nii_vault", "seal":"nii_hatch", "seal_stop":"nii_hatch_stop",
    "bleed":"nii_bleed", "engine_start":"nii_starter", "engine_work":"nii_diesel",
    "air_work":"nii_fan", "transformer":"nii_transformer", "watch_alarm":"nii_horn",
    "crank":"nii_crank", "breaker_cut":"nii_breaker",
}
COMMON={
    "aim":"turret_servo","fire":"turret_fire","breaker_cut":"contact",
    "crt_on":"on","crt_off":"off","tuner":"radio_lock","air_work":"gas_loop",
    "bleed":"bleed","sluice_fill":"flood_loop","flow_start":"flow_start",
    "drain_start":"drain_start","door_stop":"door_stop","seal_stop":"seal_stop",
    "trap_gate_stop":"trap_gate_stop",
}
# Relative trims apply only to replacement takes with a lower/higher original
# mastering level. The two themed packs keep their historical override slots.
NII_GAIN={"reserve":1.5,"tuner":1.32,"paper_print":1.42,"engine_start":1.16,"crank":1.18}


def voice(series,key):
    if series=="standard" and key in NII:return NII[key]
    if key in COMMON:return COMMON[key]
    if key in HARDWARE or key in TRAPS or key in EXTRA:return key
    return None

def stem(series,key):
    # Contact-specific masters win over older synthetic stand-ins. Keep the
    # short feeder, cooling and rail sounds for actions without their own take.
    if key in {"burst","burst_follow"}:return "foley/turret_fire"
    if key=="watch_answer" and series=="standard":return "foley/nii_horn"
    if key in BANK and key not in {"aim","safe_unlock","safe_close","line_fault","line_live"}:
        if key=="watch_alarm" and series!="phineas":pass
        elif key=="reserve" and series=="standard":pass
        else:return "field/"+series+"/"+key
    take=voice(series,key)
    return "foley/"+take if take else "engineering/"+series+"/"+key

def entries():
    for series in SERIES_ALL:
        for key in CUES:
            yield series,key
    for slot in STAGE:yield tuple(slot.split("/"))

def takes():
    return {voice(s,k) for s,k in entries()}-{None}

def digest(data):
    return hashlib.sha256(data).hexdigest()

def validate(data,name):
    info=vorbis_info(data)
    if not info or info[0]!=1 or info[1]>6:
        raise ValueError(f"{name} must be a complete short mono Vorbis file")
    return info[1]

def manifest():
    result={}
    for s,k in entries():
        path=stem(s,k)
        validate((ART/"sounds"/(path+".ogg")).read_bytes(),path)
        sample={"name":"frostbases:"+path,"attenuation_distance":RANGE.get(k,16)}
        if k in STYLE and not (s=="standard" and k in {"crt_on","crt_off","tuner"}):
            sample.update(pitch=STYLE[k][0],volume=STYLE[k][1])
        trim=NII_GAIN.get(k,1) if s=="standard" else 1
        if trim!=1:sample["volume"]=round(sample.get("volume",1)*trim,4)
        result["device."+s+"."+k]={"subtitle":"subtitles.frostbases."+k,"sounds":[sample]}
    return result

def install():
    data=manifest()
    (ART/"sounds.json").write_text(json.dumps(data,ensure_ascii=False,indent=2)+"\n",
                                encoding="utf8",newline="\n")

# Times are in seconds. A separate, authoritative contact event carries every
# stop. The descending grate's attack starts at .32 s and can never be heard
# from the travelling part. Trim the safe to its fifteen-tick lid animation.
CUTS={
    "open":("open",.048,.304),
    "close":("close",0,.392),
    "door_stop":("close",.404,1.103),
    "seal":("seal",0,.60),
    "seal_stop":("seal",.622,1.269),
    "nii_hatch":("nii_hatch",.017,.617),
    "nii_hatch_stop":("nii_hatch",.652,1.55),
    "shelf_slide":("shelf_slide",.019,.669),
    "safe_unlock":("safe_unlock",.205,1.081),
    "safe_close":("safe_close",0,.749),
    "nii_vault":("nii_vault",.218,1.16),
    "trap_gate":("trap_gate",0,.31),
    "trap_gate_stop":("trap_gate",.316,1.3),
    "flow_start":("sluice_fill",.025,.48),
    "drain_start":("sluice_return",0,.59),
    "sluice_return":("sluice_return",.11,1.58),
    "bleed":("mist_prime",.19,.845),
}

def source(name):
    if name in HARDWARE:return "mechanics","ogg/"+name+".ogg"
    if name in EXTRA:return "mechanics","extra/ogg/"+name+".ogg"
    if name in TRAPS or name in NII.values():return "industrial","ogg/"+name+".ogg"
    raise KeyError(name)

def edit(codec,name,data,bolt=None):
    if name not in CUTS:return data
    # The captured recording stays unmodified. Only split/retimed takes
    # pass through the codec, at mono 48 kHz and fixed deterministic settings.
    import numpy as np
    rate=48000
    def run(options,content):
        return subprocess.run([codec,"-nostdin","-v","error",*options],
            input=content,stdout=subprocess.PIPE,check=True,timeout=60).stdout
    def part(raw,start,end):
        decoded=run(["-i","pipe:0","-ar",str(rate),"-f","f32le","pipe:1"],raw)
        return np.frombuffer(decoded,"<f4")[round(start*rate):round(end*rate)].copy()
    def edge(y,attack=.005,release=.028):
        a,b=round(rate*attack),round(rate*release)
        y[:a]*=np.linspace(0,1,a)
        y[-b:]*=np.linspace(1,0,b)
        return y
    def gap(seconds):return np.zeros(round(rate*seconds),dtype="<f4")
    _,start,end=CUTS[name]
    x=part(data,start,end)
    if name=="sluice_return":
        # Overlap the two ends. The new wrap is the untouched interior of the take.
        n=round(.18*rate)
        p=np.linspace(0,np.pi/2,n)
        x=np.concatenate((x[n:-n],x[-n:]*np.cos(p)+x[:n]*np.sin(p)))
    else:
        edge(x)
        if name=="open":
            # 2 ticks for the reader, then 6 for the bolt and the moving leaf.
            x=np.concatenate((gap(.044),x*.84))
            tooth=edge(part(bolt,.115,.209),.002,.021)
            x[:len(tooth)]+=tooth*.74
        if name=="safe_close":x=np.concatenate((gap(.315),x))
        if name=="flow_start":x=np.concatenate((gap(.11),x))
        if name=="bleed":x*=.71
    x*=min(1,.83/max(float(np.max(np.abs(x))),1e-8))
    return run(["-f","f32le","-ar",str(rate),"-ac","1","-i","pipe:0",
        "-map_metadata","-1","-c:a","libvorbis","-q:a","5","-fflags","+bitexact",
        "-flags:a","+bitexact","-f","ogg","pipe:1"],x.astype("<f4").tobytes())

def import_foley(mechanics,industrial,codec):
    folders={"mechanics":mechanics,"industrial":industrial}
    def read(key):
        folder,path=source(key)
        data=(folders[folder]/path).read_bytes()
        validate(data,key)
        return folder+"/"+path,data
    rows=[]
    imported={}
    for name in sorted(takes()):
        original=CUTS[name][0] if name in CUTS else name
        path,raw=read(original)
        paths=[path]
        hashes=[digest(raw)]
        extra=None
        if name=="open":
            file,extra=read("latch")
            paths.append(file)
            hashes.append(digest(extra))
        data=edit(codec,name,raw,extra)
        duration=validate(data,name)
        imported[name+".ogg"]=data
        rows.append((name+".ogg",",".join(paths),",".join(hashes),digest(data),f"{duration:.5f}"))
    for folder,root in folders.items():
        credits=(root/"credits.txt").read_text("utf8")
        if "CC0" not in credits:raise ValueError("Missing CC0 information")
        # Only the two public collections belong in the resource tree.
        credits=credits.partition(" These credits do not apply to ")[0].rstrip()+"\n"
        imported[folder+"/credits.txt"]=credits.encode("utf8")
        imported[folder+"/sources.tsv"]=(root/"sources.tsv").read_bytes()
    for path,data in imported.items():
        dest=FOLEY/path
        dest.parent.mkdir(parents=True,exist_ok=True)
        if not dest.is_file() or dest.read_bytes()!=data:dest.write_bytes(data)
    with (FOLEY/"provenance.tsv").open("w",encoding="utf8",newline="") as stream:
        writer=csv.writer(stream,delimiter="\t",lineterminator="\n")
        writer.writerow(("file","inputs","sha256_inputs","sha256_output","seconds"))
        writer.writerows(rows)

def check():
    saved=json.loads((ART/"sounds.json").read_text("utf8"))
    if saved!=manifest():raise ValueError("Outdated sound manifest")
    with (FOLEY/"provenance.tsv").open(encoding="utf8") as stream:
        proof={row["file"]:row for row in csv.DictReader(stream,delimiter="\t")}
    if set(proof)!={name+".ogg" for name in takes()}:raise ValueError("Incomplete CC0 inventory")
    for path,row in proof.items():
        if digest((FOLEY/path).read_bytes())!=row["sha256_output"]:
            raise ValueError("Master changed: "+path)
    files={stem(s,k)+".ogg" for s,k in entries()}
    # Inactive alternate masters remain reproducible and may be compared
    # without affecting the active manifest. No arbitrary extra OGG paths.
    files|={"foley/"+name for name in proof}
    files|={"field/"+s+"/"+k+".ogg" for s in SERIES_ALL for k in BANK}
    files|={"engineering/"+s+"/"+k+".ogg" for s,k in entries() if (k not in BANK or k in {"empty_feed","burst","cool"}) and k!="burst_follow" and not voice(s,k)}
    actual={p.relative_to(ART/"sounds").as_posix() for p in (ART/"sounds").rglob("*.ogg")}
    if files!=actual:raise ValueError(f"Unmatched packaged sounds: {sorted(files^actual)}")
    print(f"{len(saved)} events / {len(files)} mono OGG / {len(proof)} CC0 masters")

if __name__=="__main__":
    cli=argparse.ArgumentParser(description=__doc__)
    cli.add_argument("--mechanics",type=Path)
    cli.add_argument("--industrial",type=Path)
    cli.add_argument("--ffmpeg",default="ffmpeg")
    cli.add_argument("--check",action="store_true")
    args=cli.parse_args()
    if args.mechanics or args.industrial:
        if not args.mechanics or not args.industrial:cli.error("Pass both CC0 effect folders")
        import_foley(args.mechanics,args.industrial,args.ffmpeg)
    if args.check:check()
    else:install()
