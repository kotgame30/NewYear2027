"""Only the FrostEye delta for an existing WinterForge installation. No game files are written."""
from deploy import audit,book_tests,guard,shelves,paths,tested
from pathlib import Path
from build import src,release,eye,pack,out,js,sha,write
import tempfile,hashlib,zipfile,json,os

def make():
    guard(release in ('11','13'),'Unsupported WinterForge version')
    meta=audit()
    guard(js(out/'verified.json')==meta,'Run verify.py')
    suites=book_tests(meta)
    if release=='13':tested(meta)
    key=paths[0]
    target=src/'release'/'Bindings'
    target.mkdir(exist_ok=True)
    spec=target/('FrostWar-R'+release+'-Bindings.zip')
    guard(meta['installed'][pack]==shelves[paths[1]],'Unexpected gun pack change')
    old=src/'release'/'BookAccess'/('FrostWar-R'+release+'-BookAccess.zip')
    with zipfile.ZipFile(old) as z:
        guard(hashlib.sha256(z.read(key)).hexdigest()==shelves[key],key)
        with zipfile.ZipFile(z.open(key)) as a,zipfile.ZipFile(out/eye) as b:
            original=set(a.namelist())
            ids=[p.split('/')[-1][:-5] for p in b.namelist()
                 if p.startswith(('assets/frosteye/models/item/codex_', 'assets/frosteye/models/item/fragment_'))]
            guard(len(ids)==33,'Missing registered items')
            added={'fw/aware/'+k+'.class' for k in ('Bindings','Bindings$Volume','Bindings$Leaf',
                                                     'LegacyCovers','LegacyCovers$1','LegacyCovers$2')}
            for i in ids:
                added.update({'assets/frosteye/models/item/'+i+'.json','assets/frosteye/textures/item/'+i+'.png'})
            guard(set(b.namelist())==original|added and not original&added,'Unexpected files')
            diff={k for k in original if a.read(k)!=b.read(k)}
            guard(diff=={'assets/frosteye/lang/ru_ru.json','assets/frosteye/lang/en_us.json',
                         'fw/aware/Codex.class','fw/aware/NorthArms.class'},diff)
    checks={'release':'R'+release,'before':shelves,'after':{key:meta['installed'][eye],paths[1]:meta['installed'][pack]},
            'tests':suites,'changed':sorted(diff),'added':sorted(added),'removed':[]}
    text=f"""Северная кузница · Книги и фрагменты · R{release}

Архив для FrostWar-R{release}-BookAccess. Сверь исходные версии в checks.json.
Останови сервер и закрой игру. Сохрани копии мира, данных игроков и старого FrostEye за пределами mods.
Замени только {key} на обеих сторонах. Сверь SHA-256 по checks.json и запусти сервер и игру.
В реестре появятся 33 новых предмета. При откате после запуска восстанови и старый FrostEye на обеих
сторонах, и копию мира с игроками, сделанную до обновления.

В творческом режиме открой вкладку «Тайные книги». В ней 21 книга и 12 фрагментов.
Оператор может выдать себе книгу командой /frostspec book <1…21>.
ПКМ по книге открывает специализацию и чертёж оружия. Дубликат можно передать.
Для ковки нужны материалы и минимум половина разных навыков ветки. Условия есть в Атласе.
Ранее выданные книги получили обложки и сохранили свои свойства.

Команда /frostspec fragment <номер книги> <номер части> выдаёт один фрагмент.
5 — Несгибаемый, 6 — Берсерк, 7 — Следопыт, 10 — Штурмовик. Номера частей от 1 до 3.
Пример для второй части книги Следопыта — /frostspec fragment 7 2
Фрагменты нельзя прочитать по одному. Сборка книг и выпадение добычи пока не подключены.
"""
    with tempfile.TemporaryDirectory(dir=target,prefix='package-') as tmp:
        dest=Path(tmp)/spec.name
        with zipfile.ZipFile(dest,'w',compression=zipfile.ZIP_STORED) as z:
            write(z,'README.txt',text.encode('utf-8-sig'))
            write(z,'checks.json',json.dumps(checks,indent=2).encode())
            z.write(out/eye,key)
        with zipfile.ZipFile(dest) as z:
            guard(z.testzip() is None and hashlib.sha256(z.read(key)).hexdigest()==checks['after'][key],spec)
        os.replace(dest,spec)
    print(spec.name,sha(spec))
if __name__=='__main__':make()
