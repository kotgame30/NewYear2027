"""Build the player guide from the prices paid on a disposable R13 dedicated server."""
import re, json, hashlib, tempfile
from deploy11 import *
from build import js

mat={'redstone':'Редстоуновая пыль','copper_ingot':'Медный слиток','lapis_lazuli':'Лазурит',
     'glass_bottle':'Пузырёк','oak_planks':'Дубовые доски','bone':'Кость','coal':'Уголь',
     'gold_ingot':'Золотой слиток','ender_pearl':'Эндер-жемчуг','bricks':'Кирпичи',
     'snow_block':'Блок снега','blaze_powder':'Огненный порошок','bone_block':'Костный блок',
     'glowstone_dust':'Светопыль','string':'Нить','tinted_glass':'Тонированное стекло'}
records=re.compile(r'BAL11 WEAPON (\d+) (\w+) material=(\d+)/(\d+)/(\d+)\*(\w+) wake=(\d+)/(\d+)/(\d+) gate=(\d+) skills (\d+)/(\d+) ranks points=(\d+)/(\d+)')

def guide(text):
    with zipfile.ZipFile(work/eye) as z:
        specs=json.loads(z.read('assets/frosteye/chapters.json'))
        plans=json.loads(z.read('assets/frosteye/forge/plans.json'))
    rows=records.findall(text)
    assert len(rows)==len(plans)==len(specs)==21
    kinds=[('uncommon','Необычные'),('rare','Редкие'),('epic','Эпические'),('legendary','Легендарные')]
    doc="""# Северная кузница · R13
[Как изменились приёмы и урон оружия](Оружие.md) · [Частота встреч и тактика против странников](Странники.md)

## Как выковать оружие

Прочитай книгу и изучи нужное количество **разных навыков** своей специализации. Два ранга одного навыка дают один шаг к ковке. Вне боя с пустой основной рукой нажми **Shift + ПКМ** по кузнечному столу. Оставь место в инвентаре, для парных клинков нужны два места. Выбери чертёж и оставайся у стола две секунды. Команда `/frostforge 6` откроет чертёж Берсерка для просмотра.

## Как пробудить оружие

Для пробуждения считаются **суммарные ранги** этой же специализации. Первый ранг каждого навыка уже входит в сумму. Возьми своё оружие, для парного нужны оба клинка. Подойди к тому же столу и выбери «Пробудить». При сбросе навыков клеймо остаётся. Повторно платить за пробуждение не придётся, когда снова наберёшь нужное число навыков и рангов.

| Редкость | Навыки для ковки | Железо и аметист | Ранги для пробуждения | Алмазы, золото и аметист |
| --- | ---: | --- | ---: | --- |
| Необычная | 2 | 6 и 1 | 4 | 1, 2 и 1 |
| Редкая | 2 | 8 и 2 | 5 | 1, 4 и 2 |
| Эпическая | 3 | 10 и 3 | 6 | 2, 4 и 3 |
| Легендарная | 3 | 12 и 4 | 7 | 2, 6 и 4 |

У Охотника на магов короткая ветка. Для «Молчания» нужны 2 навыка и 5 рангов. Железо и золото считаются в слитках, аметист — в осколках. При ковке добавь особый материал из таблицы ниже. Повторная ковка потерянного оружия стоит столько же, сколько первая.

## Все 21 чертёж

В колонках навыков и рангов первое число показывает порог, второе — размер всей ветки. Последняя колонка показывает **пример вложений** очков при прокачке с нуля с учётом обязательных навыков. Первое число относится к ковке, второе к пробуждению. Другой порядок развития может изменить сумму. Кузнечный стол очков не списывает.
"""
    for level,(kind,title) in enumerate(kinds):
        doc+='\n### '+title+'\n\n| № | Специализация | Оружие | Особый материал | Навыки | Ранги | Очки |\n| ---: | --- | --- | --- | ---: | ---: | ---: |\n'
        for b,p,row in zip(specs,plans,rows,strict=True):
            i,key,ir,sh,count,extra,di,am,go,gate,req,full,first,last=row
            assert int(i)==b['number']==p['id'] and p['key']==key and int(count)==p['count'] and extra==p['extra']
            if b['kind']!=kind:continue
            assert list(map(int,(ir,sh,di,go,am)))==[[6,1,1,2,1],[8,2,1,4,2],[10,3,2,4,3],[12,4,2,6,4]][level]
            assert int(full)==sum(len(n['cost']) for n in b['nodes'])
            assert int(gate)==(2 if level<2 or i=='3' else 3) and int(req)==min(int(full),level+4)
            doc+=f"| {i} | {b['name']} | {p['name']} | {mat[extra]} × {count} | {gate} / {len(b['nodes'])} | {req} / {full} | {first} → {last} |\n"
    doc+="""
## Пример из игры

Для «Багровой оттепели» изучи любые два доступных навыка Берсерка, принеси 8 железных слитков, 2 осколка аметиста и 8 единиц редстоуновой пыли. Для пробуждения доведи сумму рангов до пяти, принеси секиру, 1 алмаз, 4 золотых слитка и 2 осколка аметиста.

[Чертёж в Атласе](atlas.png) · [Условия в кузнице](forge.png)
"""
    return doc
def publish(server,client,duel,counter,*extra):
    files=candidate()
    check(files)
    receipt=js(work/'build.json')
    for f,h in receipt['sources'].items():assert sha(src/f)==h,f
    evidence={}
    for name in (server,duel,counter,*extra,client):
        assert re.fullmatch('[a-zA-Z0-9_]+',name)
        folder=work/'runs'/name
        info=js(folder/'info.json')
        checked=info['files' if name==client else 'candidates']
        assert all(checked[n]==v for n,v in files.items())
        text=(folder/'console.txt').read_text('utf8','replace')
        assert '/FATAL]' not in text and 'BAL11 FAIL' not in text and 'WANDER FAIL' not in text and 'ATLAS9 FAIL' not in text
        assert 'All dimensions are saved' in text or name==client
        if name==server:
            assert 'BAL11 WALK DONE' in text and 'BAL11 POWER DONE' in text and 'BAL11 FORGE DONE' in text
            assert text.count('BAL11 BOSS ')==8 and text.count('BAL11 TIMER ')==8
            manual=guide(text)
        elif name==client:assert 'ATLAS9 DONE' in text and 'ATLAS9 SHOT forge' in text
        else:
            assert 'WANDER END ' in text and 'WANDER MISS' not in text
            if name in extra:
                assert 'WANDER NATURAL ' in text or text.count('WANDER MANY ')==8
                if 'WANDER NATURAL ' in text:assert 'natural spawn on campaign' in text and 'walked ' in text
        evidence[name]=[s for s in text.splitlines() if s.startswith(('BAL11 ','WANDER ','ATLAS9 PASS ','ATLAS9 DONE'))]
    dest=src/'release/Balance11'
    assert dest.resolve()==dest and not dest.exists()
    with tempfile.TemporaryDirectory(dir=dest.parent,prefix='balance-') as d:
        path=Path(d)
        (path/'Кузница.md').write_text(manual,'utf8')
        for f in ('Странники.md','Оружие.md'):shutil.copyfile(src/'balance11'/f,path/f)
        for k,title in [('weapon','atlas'),('forge','forge')]:
            shutil.copyfile(work/'runs'/client/'screenshots'/(k+'.png'),path/(title+'.png'))
        record(path/'checks.json',{'base':old,'installed':files,'changed':receipt['changes'],'tests':evidence,'unchangedWorldFiles':1027})
        patch=path/'FrostWar-R13-Balance11.zip'
        with zipfile.ZipFile(patch,'x',zipfile.ZIP_STORED) as z:
            for n in files:z.write(work/n,'mods/'+n)
            for pattern in ('*.md','*.png'):
                for f in path.glob(pattern):z.write(f,'docs/'+f.name)
            z.writestr('SHA256SUMS.txt',''.join(f'{v}  mods/{n}\n'for n,v in files.items()))
        with zipfile.ZipFile(patch) as z:
            assert not z.testzip()
            for n,v in files.items():
                with z.open('mods/'+n) as s:assert hashlib.file_digest(s,'sha256').hexdigest()==v
        sums=''.join(f'{sha(f)}  {f.name}\n' for f in sorted(path.iterdir()))
        (path/'SHA256SUMS.txt').write_text(sums,'utf8')
        dest.mkdir()
        for f in path.iterdir():
            copy_verified(f,dest/f.name,sha(f))
        print(dest,sha(patch))
if __name__=='__main__':publish(*sys.argv[1:])
