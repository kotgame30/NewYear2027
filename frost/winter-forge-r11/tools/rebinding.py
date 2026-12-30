"""Package the verified rare-book update for existing stage 3–5 installations."""
from build import src,release,eye,pack,out,js,sha,write
from deploy import audit,book_tests,guard,bindings,paths,tested
from pathlib import Path
import hashlib,io,json,os,tempfile,zipfile

def make():
    guard(release in ('11','13'),'Unsupported version')
    meta=audit()
    guard(js(out/'verified.json')==meta,'Run verify.py')
    tests=book_tests(meta)
    if release=='13':tested(meta)
    key=paths[0]
    guard(meta['installed'][pack]==bindings[paths[1]],'Unexpected gun pack change')
    target=src/'release'/'Rebinding'
    target.mkdir(exist_ok=True)
    spec=target/('FrostWar-R'+release+'-Rebinding.zip')
    old=src/'release'/'Bindings'/('FrostWar-R'+release+'-Bindings.zip')
    with zipfile.ZipFile(old) as z:
        oldjar=z.read(key)
    guard(hashlib.sha256(oldjar).hexdigest()==bindings[key],key)
    with zipfile.ZipFile(io.BytesIO(oldjar)) as a,zipfile.ZipFile(out/eye) as b:
        original=set(a.namelist())
        added={f'data/frosteye/{folder}/codex_{k}.json'
               for folder in ('recipe','advancement/recipes/misc')
               for k in ('unyielding','berserker','trace_hunter','assault')}
        guard(set(b.namelist())==original|added and not original&added,'Unexpected files')
        diff={k for k in original if a.read(k)!=b.read(k)}
        guard(diff=={'fw/aware/Bindings$Leaf.class'},diff)
    checks={'release':'R'+release,'before':bindings,'after':{key:meta['installed'][eye],paths[1]:meta['installed'][pack]},
            'tests':tests,'changed':sorted(diff),'added':sorted(added),'removed':[]}
    text=f"""Северная кузница · Сборка редких книг · R{release}

Для отдельной копии R{release} с установленными моделями книг этапа 3. Сверь исходные версии в checks.json.
Останови сервер и закрой игру. Сохрани копии мира с данными игроков и старого FrostEye вне папок mods.
Замени только {key} на обеих сторонах. Сверь SHA-256 по checks.json и запусти сервер и игру.
Мод совместим с уже найденными фрагментами. Карта мастерских поставляется отдельно.

Сложи фрагменты I, II и III одной книги в три разные ячейки крафта. Порядок любой.
Подходит сетка в инвентаре или верстак. Дополнительные материалы не нужны.
Забери книгу. Её можно передать или прочитать по ПКМ, чтобы открыть специализацию и чертёж.
Для ковки по-прежнему нужны материалы и освоенные навыки.

Проверка для оператора на примере «Следопыта»
/frostspec fragment 7 1
/frostspec fragment 7 2
/frostspec fragment 7 3
"""
    with tempfile.TemporaryDirectory(dir=target,prefix='package-') as tmp:
        dest=Path(tmp)/spec.name
        with zipfile.ZipFile(dest,'x') as z:
            write(z,'README.txt',text.encode('utf-8-sig'))
            write(z,'checks.json',json.dumps(checks,indent=2).encode())
            z.write(out/eye,key)
        with zipfile.ZipFile(dest) as z:
            guard(z.testzip() is None and hashlib.sha256(z.read(key)).hexdigest()==checks['after'][key],spec)
        os.replace(dest,spec)
    print(spec.name,sha(spec))
if __name__=='__main__':make()
