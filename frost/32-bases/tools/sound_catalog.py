#!/usr/bin/env python3
"""Offline audition of FrostBases' own non-musical mechanical sound resources."""
import argparse
import html
import json
from pathlib import Path
from zipfile import ZipFile

SERIES=("standard","despicable","phineas")
LABELS=("Северная экспедиция","КБ «Банан»","Инаторы")

def build(jar,out):
    out.mkdir(parents=True,exist_ok=True)
    audio=out/"preview"
    with ZipFile(jar) as source:
        prefix="assets/frostbases/"
        sound=json.loads(source.read(prefix+"sounds.json"))
        lang=json.loads(source.read(prefix+"lang/ru_ru.json"))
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
                           "gain":chosen.get("volume",1) if isinstance(chosen,dict) else 1}
        assert len(cues)==54 and all(all(s in x for s in SERIES) for x in cues.values())
    rows=[]
    for key,v in cues.items():
        label=html.escape(v["label"]);key=html.escape(key)
        btn="".join(f'<button data-clip="{html.escape(v[s]["clip"])}" data-rate="{v[s]["pitch"]}" data-gain="{v[s]["gain"]}" data-label="{html.escape(n)} · {label}">{html.escape(n)}</button>' for s,n in zip(SERIES,LABELS))
        rows.append(f'<article data-filter="{label.lower()} {key}"><div><h2>{label}</h2><code>{key}.ogg</code></div><div class="buttons">{btn}</div></article>')
    content=HEAD+"\n".join(rows)+TAIL
    (out/"Soundboard.html").write_text(content,"utf-8")
    print(len(cues),"cues /",len(list(audio.rglob("*.ogg"))),"original files")

HEAD='''<!doctype html><html lang="ru"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"><title>Звуковой цех · FROST WAR</title><style>
:root{color-scheme:dark;--bg:#0d191b;--panel:#172c30;--fg:#f8efd9;--dim:#b3cbc5;--mint:#9ae1c9;--line:#355455}*{box-sizing:border-box}body{margin:0;background:var(--bg);color:var(--fg);font:16px/1.45 "Segoe UI",sans-serif}main{max-width:1050px;margin:auto;padding:28px 30px 60px}h1{font:normal clamp(38px,5vw,58px)/1.1 Georgia,serif;margin:12px 0}h2{font-size:16px;margin:0}p{color:var(--dim)}small,code{color:var(--mint)}.toolbar{position:sticky;top:0;background:var(--bg);padding:12px 0;z-index:2;border-bottom:1px solid var(--line);display:grid;grid-template-columns:1fr 1fr;gap:12px}input,button{padding:9px 12px;border:1px solid var(--line);font:inherit;background:#203b3d;color:inherit;border-radius:4px}button{cursor:pointer}button:hover,button[aria-pressed=true]{border-color:var(--mint);background:#28554b}.buttons{display:flex;flex-wrap:wrap;gap:7px;justify-content:flex-end}article{display:flex;align-items:center;justify-content:space-between;gap:14px;padding:12px 15px;background:var(--panel);margin:7px 0;border-radius:6px;border:1px solid var(--line)}article[hidden]{display:none}audio{width:100%;height:38px}a{color:var(--mint)}:focus-visible{outline:2px solid #ffc889;outline-offset:3px}@media(max-width:720px){main{padding:16px}.toolbar{grid-template-columns:1fr}article{display:block}.buttons{justify-content:flex-start;margin-top:8px}}
</style></head><body><main><small>FROST WAR / ЗВУКОВОЙ ЦЕХ</small><h1>Как звучит оборудование.</h1><p>Это оригинальные механические эффекты из игрового JAR, не цитаты мультфильмов. Сравни три серии. Каталог учитывает скорость/высоту и относительную громкость событий (общий уровень снижен, чтобы не перегружать браузер). Если позже захочешь заменить отдельное событие предоставленным тобой фрагментом, используй имя под звуком в папке clips. <a href="README.md">Инструкция</a>.</p><div class="toolbar"><input id="filter" placeholder="Поиск: тревога, камера, мотор…" aria-label="Поиск события"><div><audio id="player" controls preload="none"></audio><small id="now">Выбери серию</small></div></div><section>'''
TAIL='''</section></main><script>const rows=[...document.querySelectorAll('article')],p=document.querySelector('#player'),status=document.querySelector('#now');let active=null;document.querySelector('#filter').addEventListener('input',e=>{const q=e.target.value.trim().toLowerCase();rows.forEach(x=>x.hidden=!x.dataset.filter.includes(q))});document.querySelectorAll('[data-clip]').forEach(b=>b.addEventListener('click',()=>{if(active)active.setAttribute('aria-pressed','false');active=b;b.setAttribute('aria-pressed','true');p.src=b.dataset.clip;p.preservesPitch=false;p.defaultPlaybackRate=Number(b.dataset.rate);p.playbackRate=p.defaultPlaybackRate;p.volume=Math.min(1,Number(b.dataset.gain)/1.45);status.textContent=b.dataset.label;p.play().catch(()=>{status.textContent='Нажми Play в плеере: '+b.dataset.label})}));</script></body></html>'''
if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument("jar",type=Path);parser.add_argument("out",type=Path);opt=parser.parse_args();build(opt.jar,opt.out)
