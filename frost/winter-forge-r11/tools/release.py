"""Build the two private TracksLab updates separately, validating the bytes inside each archive."""
from build import *
from deploy import paths,batch,pair,tested
from verify import audit,guard,matrix
def evidence(meta):
    tested(meta)
    checks=matrix(batch)
    post=[]
    if release=='13':
        for name in ['LiveNock','NockGallery','NockGrip','LivePairNock/server','LivePairNock/player','LivePairNock/witness']:
            t=stage/'tests'/name
            rec=js(t/'input.json')
            guard(rec['installed'] and rec['assets']==meta['installed'] and rec['mode'].startswith('post'),name)
            if name in ('NockGallery','NockGrip'):
                guard(len(list((t/'screenshots').glob('*.png')))==(118 if name=='NockGallery' else 28),name)
                guard('RIME DONE'in(t/'console.txt').read_text('utf8','replace'),name)
            post.append(name)
        guard('TOTAL pass=85 fail=0'in(stage/'tests/LivePairNock/summary.txt').read_text('utf8'),'Live mirror')
    return dict(release='R'+release,server_checks=checks,server_suite=batch,
                network_checks=164,network_suite=pair,post_install=post,regression_checks=85 if post else 0,
                installed=meta['installed'],expected_base=meta['base'],earlier_gunpack=cfg.get('priorPack'),totals=meta['totals'])
def guide():
    if release=='11':
        scope='Для исходной «Долгой ночи» R11 с 40 реликвиями. Если уже установлены сезоны или компас, оставь эту версию в архиве.'
        prior='Пакет frostwar_winterforge.zip в исходной R11 отсутствует.'
    elif release=='13':
        scope='Для сезонной R13 с компасом и первой версией Северной кузницы. В этой версии сохранены сезонный прогресс и компас.'
        prior='Замени существующий пакет frostwar_winterforge.zip с тем же именем.'
    else:raise ValueError('This delivery targets R11 and R13')
    return f"""FROST WAR   /   Северная кузница   /   R{release}
Minecraft 1.21.1   ·   NeoForge 21.1.268   ·   Java 21

{scope}
Это обновление существующей сборки TracksLab. Выбери одну версию для клиента и сервера.
Файл checks.json содержит контрольные суммы исходных модов и проверенных файлов.
При расхождении исходных версий не замещай более новые моды.

1. Полностью закрой игру и останови сервер. Сохрани резервную копию мира и заменяемых файлов вне папок mods и tacz.
2. В корне клиентской папки и в корне серверной папки обнови по два файла.

   {paths[0]}
   {paths[1]}

   {prior}
   Внутренний ZIP оставь запакованным. Папку tacz_default_gun, другие моды и настройки сохрани.
3. Проверь совпадение обеих сторон по SHA256SUMS.txt. Перезапусти сервер и Minecraft.
4. Открой /frostforge 20. Для настройки размера используй кнопки «−» и «+» над списком оружия.
   Для изготовления нажми Shift + ПКМ по кузнечному столу пустой основной рукой.

Откат выполняй при закрытой игре на обеих сторонах. Верни исходные файлы и версию мира до установки,
если обновление успело сохранить новые предметы. Удаление их регистраций может привести к утрате предметов.
"""
def make():
    guard(release in ('11','13'),'Unsupported edition')
    meta=audit()
    receipt=evidence(meta)
    target=src/'release'
    target.mkdir(exist_ok=True)
    kit={k:meta['installed'][Path(k).name]for k in paths}
    notes={'README.txt':('\ufeff'+guide()).encode('utf-8'),'Памятка.md':(target/'Памятка.md').read_bytes(),
           'checks.json':(json.dumps(receipt,indent=2,ensure_ascii=False,sort_keys=True)+'\n').encode()}
    notes['SHA256SUMS.txt']=''.join(h+'  '+k+'\n' for k,h in kit.items()).encode('utf-8')
    dest=target/('FrostWar-R'+release+'-WinterForge.zip')
    with tempfile.TemporaryDirectory(dir=target,prefix='test-R'+release+'-')as tmp:
        zpath=Path(tmp)/dest.name
        with zipfile.ZipFile(zpath,'x')as z:
            for k,raw in notes.items():write(z,k,raw)
            for k in kit:
                stamp=zipfile.ZipInfo(k,(2026,12,30,0,0,0))
                stamp.create_system=0;stamp.external_attr=32
                with (out/Path(k).name).open('rb') as f,z.open(stamp,'w') as stream:
                    shutil.copyfileobj(f,stream,2**20)
        with zipfile.ZipFile(zpath)as z:
            guard(sorted(z.namelist())==sorted([*kit,*notes]),z.namelist())
            for k,raw in notes.items():guard(raw==z.read(k),k)
            for k,digest in kit.items():
                with z.open(k)as file:guard(hashlib.file_digest(file,'sha256').hexdigest()==digest,k)
        if dest.exists() and sha(dest)!=sha(zpath):
            preserved=stage/'solstice'/src.name/'release'/dest.name
            guard(preserved.is_file() and sha(preserved)==sha(dest),'Retain previous distribution '+dest.name)
            os.replace(zpath,dest)
        elif not dest.exists():zpath.rename(dest)
    print(dest,sha(dest))
if __name__=='__main__':make()
