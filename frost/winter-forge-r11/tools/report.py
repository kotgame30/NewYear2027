"""Verify the delivered private archives, compare captured frames, and write a reproducible Russian report."""
from build import *
import numpy as np
from PIL import Image
folder=src/'release'
tests=stage/'tests'
bowjob=os.environ.get('WINTER_BOW_FILM','ArcheryProof03')
fulljob=os.environ.get('WINTER_FULL_FILM','Foundry05')
def read(p):return p.read_text('utf8',errors='replace')
def decimal(n):return ('%.2f'%n).replace('.',',')
def load_release(v):
    tag='Nock'+v
    b=stage/('build'+(''if v=='11'else v))
    receipt=js(b/'verified.json')
    assert receipt['installed']==js(b/'build.json')['installed']
    runs=js(tests/(tag+'Matrix')/'checks.json')
    assert runs['assets']==receipt['installed'] and len(runs['tests'])==runs['expected'] and not runs['failures']
    total=sum(runs['tests'].values())
    with zipfile.ZipFile(folder/('FrostWar-R'+v+'-WinterForge.zip')) as z:
        info=json.loads(z.read('checks.json'))
        assert info['installed']==receipt['installed'] and info['server_checks']==total
        assert info['network_checks']==164
        assert (folder/'Памятка.md').read_bytes()==z.read('Памятка.md')
        for k in ('mods/'+eye,'tacz/'+pack):
            h=info['installed'][Path(k).name]
            assert sha(b/Path(k).name)==h
            with z.open(k)as f:assert hashlib.file_digest(f,'sha256').hexdigest()==h
            if v=='13':
                for side in ['client','server']:assert sha(lab/side/k)==h
    assert 'TOTAL pass=164 fail=0'in read(tests/('NockPair'+v)/'summary.txt')
    return receipt,total
def proof(job,release_files):
    d=tests/job
    info=js(d/'input.json')
    assert info['installed'] and info['assets']==release_files
    log=read(d/'console.txt')
    assert 'RIME DONE'in log and '/FATAL]'not in log
    return d
def video(job,filename,n,release_files):
    d=proof(job,release_files)
    x=js(d/'edit/cuts.json')
    assert (x['W'],x['H'],x['FPS'])==(1920,1080,30)
    assert x['sound'] and len(x['cuts'])==n
    assert sha(folder/filename)==sha(d/filename)
    frames=[[float(x)for x in row.split(',')]for row in read(d/'frames.csv').splitlines()]
    frameset=[]
    for c in x['cuts']:
        t=[r[4]for r in frames if r[1]==c['id'] and c['first']-.00001<=r[4]<=c['first']+c['seconds']/c['slow']]
        assert len(t)>=c['frames']-1
        frameset.append(max(y-x for x,y in zip(t,t[1:])))
    print(job,'worst frame gap',round(max(frameset),3))
    assert max(frameset)<.105,frameset
    return x
def spaces(assets):
    lines=[]
    for j in ('NockSight','NockLeft','NockWide'):
        data=js(tests/j/'space.json')
        assert data['kit']==assets
        m=data['masks']
        rows=[v for k,v in m.items()if k.startswith('idle-')]
        assert len(rows)==22 and len(m)==(289 if j=='NockSight' else 65)
        assert all(v['cross']==0 and v['distance']>10 for v in rows)
        v=m['idle-20']
        gap=min(q['distance'] for k,q in m.items()if k.startswith('pose-20-')and int(k[8:])>=20)
        assert gap>2
        lines.append(f"| {v['width']} × {v['height']} | {decimal(v['pct'])}% | {decimal(m['idle-18']['pct'])}% | {decimal(max(q['pct'] for q in rows))}% | {decimal(gap)}% |")
    optic=tests/'NockOptics'
    o=js(optic/'space.json')
    assert o['kit']==assets and len(o['masks'])==30
    def silhouette(i,k):
        with Image.open(optic/'screenshots'/f'aim-{i}-{k}.png')as im:
            return (np.asarray(im.convert('RGB'))==[0,255,0]).all(2)
    for i in [2,10,21,5,20]:
        small,medium,big=[o['masks'][f'id-{i}-{k}']['pct']for k in range(1,4)]
        assert small<medium<big
        if i not in (20,5):
            for k in (2,3):assert np.array_equal(silhouette(i,1),silhouette(i,k))
    return '\n'.join(lines)
def main():
    a,n=load_release('11');b,m=load_release('13')
    assert a['models']==b['models'] and a['guns']==b['guns'] and a['installed'][pack]==b['installed'][pack]
    assert 'TOTAL pass=85 fail=0'in read(tests/'LivePairNock/summary.txt')
    assets=b['installed']
    for name in ['NockGrip','NockGallery']:
        path=proof(name,assets)
        assert len(list((path/'screenshots').glob('*.png')))==(28 if name=='NockGrip' else 118)
    for x in ('LiveNock','LivePairNock/server','LivePairNock/player','LivePairNock/witness'):
        r=js(tests/x/'input.json')
        assert r['installed']and r['assets']==assets
    for p in (folder/'screens').glob('*.png'):
        assert any((tests/j/'screenshots'/p.name).is_file() and sha(tests/j/'screenshots'/p.name)==sha(p)for j in ['NockGallery','NockGrip'])
    qa=js(stage/'guide-qa.json')
    assert qa['clips']==146 and len(qa['views'])==21 and not qa['errors']
    coverage=spaces(assets)
    movie=video(fulljob,'FrostWar-WinterForge.mp4',22,assets)
    arrow=video(bowjob,'FrostWar-Constellation.mp4',3,assets)
    assert {c['id'] for c in movie['cuts']}==set(range(22))
    assert all(c['id']==20 for c in arrow['cuts'])
    hashes=folder/'SHA256SUMS.txt'
    content=''.join(sha(f)+'  '+f.relative_to(folder).as_posix()+'\n' for f in sorted(folder.rglob('*'))if f.is_file()and f!=hashes)
    hashes.write_text(content,'utf8',newline='\n')
    doc=f"""# Проверка Северной кузницы

30 декабря 2026 года. Minecraft 1.21.1, NeoForge 21.1.268, Java 21.

## Что установлено

В TracksLab на клиенте и на сервере оставлена сезонная R13 с компасом. В отдельном архиве R11 сохранена исходная «Долгая ночь». Версии проверены на изолированных профилях. Тестовые миры и копии настроек хранились отдельно. Основной мир и личные настройки оставлены без изменений. При установке изменялись только FrostEye и пакет оружия TaCZ.

| Выпуск | Успешные проверки сервера | С двумя игроками | Архив |
| --- | ---: | ---: | --- |
| R11 | {n} | 164 | [R11](../release/FrostWar-R11-WinterForge.zip) |
| R13 | {m} | 164 | [R13](../release/FrostWar-R13-WinterForge.zip) |

В каждой строке проверены ковка, отмена, сохранение, повторный вход, замена предмета, пробуждение и боевые свойства. Общие сценарии двух выпусков пересекаются. На R13 дополнительно проверены ковка и пробуждение для каждой из 21 специализации, а также сброс навыков. Сетевая проверка подключала два клиента на локальном адресе. Копии уже установленного сервера и клиентов прошли ещё 85 проверок прежнего снаряжения.

Сравнены файлы внутри ZIP, контрольные суммы установленных файлов обеих сторон и содержимое сборок. [Контрольные суммы релиза](../release/SHA256SUMS.txt).

## Что видит игрок

В отдельном тесте мир и интерфейс заменены сплошным фоном. Доля кадра включает руки, перчатки и оружие. В трёх центральных столбцах приведена доля кадра в покое при среднем размере. Последняя колонка показывает минимальное расстояние от центра прицела до силуэта натянутого лука, включая стрелу и обе руки, в процентах от высоты кадра.

| Окно | Лук | Коса | Максимум среди 22 предметов | Зазор при натяжении |
| --- | ---: | ---: | ---: | ---: |
{coverage}

Проверены 16∶9, режим левши на 4∶3 и широкое окно с полем зрения 100°. Все 22 предмета в покое оставили свободной область вокруг прицела. Взмах клинка может пересекать центр во время удара. В режиме прицеливания контур каждого из трёх новых огнестрелов совпадает на всех размерах. Это проверялось по маске без учёта освещения.

Клиент с установленными файлами снял 118 основных кадров. Ещё 28 охватывают лук с тотемом, щитом, мечом и зеркальный хват со стрелами. Проверены обе ячейки инвентаря от начала движения до конца выстрела. Справочник проверен на шести размерах окна, в нём {qa['clips']} игровых кадров и {qa['poses']} проверенных сочетаний состояний 3D-моделей.

Оба видеоролика записаны из игры на тестовой площадке. Для показа приёмов заранее размещены противники и подготовлены заряды. Использованы игровые звуки и смена ракурсов. В отдельных сценах время замедлено. В обзорном ролике {movie['total']} кадров, в демонстрации лука {arrow['total']}. Оба файла декодированы от начала до конца.

## Ограничения

Результаты относятся к указанным версиям и проверенным режимам. Модификации камеры и сторонние наборы анимаций за пределами TracksLab не проверялись. В журналах копии остаются прежние сообщения Antique Atlas о текстурах шести биомов и загрузчика о записи modid:example. При закрытии одиночной тестовой сцены после записи обзорного ролика Minecraft зарегистрировал закрытие локального канала. Оба сетевых сценария с двумя участниками завершились успешно. Доступ к внешним службам в тестах был отключён, включая запрос Blueprint за наградами.

## Локальные отчёты

- [Сервер R11](D:/NewYear2027-ForgeLab/R11/tests/Nock11Matrix/checks.json) и [сервер R13](D:/NewYear2027-ForgeLab/R11/tests/Nock13Matrix/checks.json)
- [Бой R11](D:/NewYear2027-ForgeLab/R11/tests/NockPair11/summary.txt) и [бой R13](D:/NewYear2027-ForgeLab/R11/tests/NockPair13/summary.txt)
- [Снаряжение после установки](D:/NewYear2027-ForgeLab/R11/tests/LivePairNock/summary.txt)
- [Измерения при 1280 × 720](D:/NewYear2027-ForgeLab/R11/tests/NockSight/space.json) и [проверка оптики](D:/NewYear2027-ForgeLab/R11/tests/NockOptics/space.json)
- [Результат установки](E:/NewYear2027/RelicLab/winter-forge/backups/20261230T101907Z-efbfb5da/complete.json)
"""
    (src/'docs'/'Проверка.md').write_text(doc,'utf8',newline='\n')
    print('Release files ok',n,m,qa['clips'])
if __name__=='__main__':main()
