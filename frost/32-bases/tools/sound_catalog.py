#!/usr/bin/env python3
"""Offline audition of FrostBases' own non-musical mechanical sound resources."""
import argparse
import html
import json
from pathlib import Path
from zipfile import ZipFile
from prepare_audio_pack import CUES, STAGE, LOOPS

SERIES=("standard","despicable","phineas")
LABELS=("НИИ «Мороз»","Лаборатория Грю","Мастерская Фуфелшмертца")

TRIGGERS={
    "beacons":"Во время первой видимой учебной проверки рупора Грю дождись паузы после обычного сигнала. В настоящей тревоге реплика пропускается",
    "cheer":"Силовой накопитель или батарейный шкаф на глазах доходит до полной шкалы. Шанс отклика 3%",
    "scan":"Открытый сканер Грю после успешного допуска к двери, люку или затвору. Шанс отклика 3%",
    "laundry":"Прищепка сзади на сейфе Грю. Присядь и нажми по ней с двумя свободными руками",
    "puff":"Муляж Грю во время ручной пробы пружины",
    "bulb":"Первый видимый разгон генератора Грю с настоящей нагрузкой",
    "freeze":"«Метель» Грю начинает рабочий выброс",
    "panic":"Начался настоящий отсчёт на «Последней печати» Грю",
    "hat":"Кнопка-муляж на ядре Фуфелшмертца. В выехавшем ящике появляется шляпа",
    "revenge":"После ручного выключения работавшего двигателя Фуфелшмертца",
    "welcome":"Хозяин открывает домашнюю панель зарегистрированного ядра Фуфелшмертца",
}

def build(jar,out):
    out.mkdir(parents=True,exist_ok=True)
    audio=out/"preview"
    with ZipFile(jar) as source:
        prefix="assets/frostbases/"
        sound=json.loads(source.read(prefix+"sounds.json"))
        lang=json.loads(source.read(prefix+"lang/ru_ru.json"))
        credits="\n\n".join(source.read(prefix+f"sounds/foley/{group}/credits.txt").decode("utf-8-sig").strip()
                              for group in ("mechanics","industrial"))
        cues={}
        for name,value in sound.items():
            parts=name.split(".")
            if len(parts)!=3 or parts[0]!="device" or parts[1] not in SERIES:continue
            _,series,cue=parts
            chosen=value["sounds"][0]
            path=chosen["name"] if isinstance(chosen,dict) else chosen
            assert path.startswith("frostbases:")
            path=path.split(":",1)[1]+".ogg"
            assert all(part not in ("", ".", "..") for part in path.split("/"))
            dest=audio/path
            dest.parent.mkdir(parents=True,exist_ok=True)
            data=source.read(prefix+"sounds/"+path)
            if not dest.exists() or dest.read_bytes()!=data:dest.write_bytes(data)
            entry=cues.setdefault(cue,{"label":lang.get(value.get("subtitle"),cue)})
            entry[series]={"clip":"preview/"+path,"pitch":chosen.get("pitch",1) if isinstance(chosen,dict) else 1,
                           "gain":chosen.get("volume",1) if isinstance(chosen,dict) else 1,
                           "reach":chosen.get("attenuation_distance",16) if isinstance(chosen,dict) else 16}
        common=[key for key,v in cues.items() if all(s in v for s in SERIES)]
        assert set(common)==set(CUES) and set(cues)-set(common)==set(TRIGGERS)
        common=list(CUES)
    rows=[]
    for key in common+[k for k in cues if k not in common]:
        v=cues[key]
        label=html.escape(v["label"]);key=html.escape(key)
        one=key in TRIGGERS
        why=html.escape(TRIGGERS.get(key,""))
        path=key+".ogg"
        cycle="Цикл" if key in LOOPS else ""
        helptext=f"<small>{cycle}</small>" if cycle else ""
        if one:
            series,=[s for s in SERIES if s in v]
            slot=series+"/"+key
            path="clips/"+slot+".ogg"
            helptext=f'<p>{why}</p><small>До {STAGE[slot]} с</small>'
        btn=""
        for s,n in zip(SERIES,LABELS):
            if s not in v:continue
            clip=v[s]
            limit=STAGE.get(s+"/"+key,6 if key in LOOPS else 10)
            target=s+"/"+key if s!="standard" else ""
            btn+=(f'<button type="button" data-clip="{html.escape(clip["clip"])}" data-rate="{clip["pitch"]}" '
                  f'data-gain="{clip["gain"]}" data-label="{html.escape(n)} · {label}" data-limit="{limit}" '
                  f'data-slot="{target}" data-loop="{int(key in LOOPS)}" data-reach="{clip["reach"]}" '
                  f'aria-pressed="false">{html.escape(n)}</button>')
        rows.append(f'<article data-filter="{label} {key} {why} {cycle}" data-group="{"stage" if one else "gear"}">'
                    f'<div><h2>{label}</h2><code>{path}</code>{helptext}</div><div class="buttons">{btn}</div></article>')
    content=Path(__file__).with_name("soundboard.html").read_text("utf8").replace("<!-- ENTRIES -->","\n".join(rows))
    content=content.replace("<!-- CREDITS -->",html.escape(credits))
    (out/"Soundboard.html").write_text(content,"utf-8")
    print(len(cues),"cues /",len(list(audio.rglob("*.ogg"))),"original files")

if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument("jar",type=Path);parser.add_argument("out",type=Path);opt=parser.parse_args();build(opt.jar,opt.out)
