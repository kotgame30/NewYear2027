from audit import *
import base64

folder=Path(__file__).resolve().parents[1]
output=folder/'release/Workshops'
names={'forge':'Кузница','herbs':'Дом алхимика','rifle':'Оружейная мастерская','hunt':'Хижина охотника'}
def publish(job,viewer):
    source=work/(job+'.zip')
    test=work.parent/'tests'/viewer
    with zipfile.ZipFile(source)as z:
        places=json.loads(z.read('places.json'))
    offers=all('loot'in p for p in places)
    assert offers==any('loot'in p for p in places)
    zipname=output/('Frost1211-WorkshopLoot.zip' if offers else 'Frost1211-Workshops.zip')
    images=test/'screenshots'
    output.mkdir(exist_ok=True,parents=True)
    (output/'shots').mkdir(exist_ok=True)
    log=(test/'console.txt').read_text('utf8','replace')
    assert 'RIME DONE' in log and 'AssertionError' not in log
    if offers:
        pickup=work.parent/'tests/BooksChestDemo'
        client=(pickup/'console.txt').read_text('utf8','replace')
        assert 'RIME DONE'in client and 'LOOT PASS book picked up, read and blueprint opened'in client and 'LOOT PASS leaf picked up and cannot unlock chapter'in client
        for shot in ('chest-book.png','chest-leaf.png'):
            shutil.copyfile(pickup/'screenshots'/shot,output/'shots'/shot)
        spoils=['# Содержимое мастерских · Frost1211','',
                '[Карта с поиском](Journal.html) · [Входы и команды](Locations.md) · [Книга в игре](shots/chest-book.png) · [Фрагмент в игре](shots/chest-leaf.png)','',
                'В каждой мастерской одна необычная книга и один фрагмент редкой. Они лежат в разных сундуках. В «Лисьей пади» и «Инее на стекле» книгу ищи в погребе. Координаты в таблице указывают на сами сундуки.','',
                '| № | Мастерская | Необычная книга | X Y Z | Фрагмент | X Y Z |',
                '|---:|---|---|---|---|---|']
        sets={}
        for p in places:
            book,leaf=sorted(p['loot'],key=lambda item:item['part'])
            name=book['title'].split(' · ')[1]
            def coords(item):return ' '.join(map(str,item['pos']))
            spoils.append(f"| {p['id']} | {p['name']} | {name} | `{coords(book)}` | {leaf['title']} | `{coords(leaf)}` |")
            sets.setdefault(leaf['title'].split(' · ')[1],{})[leaf['part']]=p['name']
        spoils+=['','## Где лежат три части каждой редкой книги','','| Книга | I | II | III |','|---|---|---|---|']
        for name,part in sorted(sets.items()):
            spoils.append(f'| {name} | {part[1]} | {part[2]} | {part[3]} |')
        spoils+=['','Добыча общая для игроков одного мира. После обыска сундуки не пополняются. Для каждой необычной книги есть три экземпляра, для каждой редкой — один комплект фрагментов. С этапа 6 сложи I, II и III одной книги в три ячейки крафта в любом порядке.']
        (output/'Loot.md').write_text('\n'.join(spoils)+'\n','utf8')
    table=['# Заброшенные мастерские · Frost1211','',
       f'[Карта и фотографии](Journal.html) · [Обновление карты]({zipname.name})','',
       'Команды переносят оператора к входу. У каждой мастерской два сундука с небольшими запасами по ремеслу. В № 5 и № 7 второй сундук находится в погребе. '+('[Список книг и фрагментов по сундукам](Loot.md)'if offers else 'На этом этапе книги и фрагменты в сундуках не появляются.'),'',
       '| № | Место | Ремесло | Ко входу |','|---:|---|---|---|']
    for info in places:
        i=info['id']
        for k in ([0,1,2,4]if i in (5,7)else[0,1,2]):
            shot=images/f'hut-{i*10+k}.png'
            assert 'RIME HEARTH '+str(i*10+k)+' at ' in log
            if i in (8,9) and k==1:
                extra=work.parent/'tests'/('HearthForge'if i==8 else 'HearthReturn')
                if (extra/'screenshots'/shot.name).is_file():
                    shot=extra/'screenshots'/shot.name
            assert shot.stat().st_size>50000
            shutil.copyfile(shot,output/'shots'/shot.name)
        cmd='/tp @s '+' '.join(str(v)for v in info['arrival'])
        table.append(f"| {i} | [{info['name']}](shots/hut-{i*10}.png) | {names[info['kind']]} | `{cmd}` |")
    (output/'Locations.md').write_text('\n'.join(table)+'\n','utf8')
    (output/'places.json').write_text(json.dumps(places,indent=2,ensure_ascii=False)+'\n','utf8')
    page=(folder/'workshops/journal.html').read_text('utf8')
    encoded=base64.b64encode((work/'terrain.bin').read_bytes()).decode()
    page=page.replace('/*SITES*/',json.dumps(places,ensure_ascii=False)).replace('/*HEIGHTS*/',encoded)
    (output/'Journal.html').write_text(page,'utf8')
    note="""Для этапа 5 нужна сборка с FrostEye, где уже зарегистрированы все книги и 12 фрагментов.
Обновление включает постройки и содержимое сундуков. Подходит для исходных участков или неизменённых мастерских этапа 4.
Книга и фрагмент находятся в разных сундуках каждой мастерской. После обыска они не появляются заново.
"""if offers else ''
    with zipfile.ZipFile(zipname,'w',compression=zipfile.ZIP_DEFLATED)as bundle:
        bundle.write(source,'places.zip')
        bundle.write(folder/'workshops/apply.py','apply.py')
        bundle.write(output/'places.json','places.json')
        bundle.writestr('README.txt',f"""Frost1211 · Двенадцать заброшенных мастерских
{note}Пакет предназначен только для совпадающих участков зимней карты размером 5500 × 5500. В папку mods его класть не нужно.
При установке на другую копию останови игру и сервер. Сохрани мир целиком с данными персонажей.
Распакуй архив вне мира. Для применения нужен Python 3.10 или новее. Из папки с apply.py выполни
python apply.py check "ПУТЬ_К_ПАПКЕ_МИРА"
python apply.py install "ПУТЬ_К_ПАПКЕ_МИРА"

Вместо ПУТЬ_К_ПАПКЕ_МИРА укажи каталог с level.dat и папкой region. Вытеснение уже исследованного участка запрещено проверкой хеша. Если участок изменился, установщик остановится без перезаписи. Другие карты, включая SnowQA, не подходят.
Повторно устанавливать после игры не нужно. Программа сохраняет исходные файлы в HearthBackups рядом с папкой мира. Восстановление файлов после игры может отменить и другие постройки в тех же регионах. Для полного отката используй свою копию мира.
places.json содержит точные позиции сундуков. Не публикуй его игрокам, если нужны секреты.
""".encode('utf-8-sig'))
    with zipfile.ZipFile(zipname)as z:
        assert z.testzip()is None and z.read('places.zip')==source.read_bytes()
    (output/'SHA256SUMS.txt').write_text(''.join(digest(p.read_bytes())+'  '+p.relative_to(output).as_posix()+'\n'
       for p in sorted(output.rglob('*'))if p.is_file()and p.name!='SHA256SUMS.txt'),'utf8')
    print(output,len(list((output/'shots').glob('*.png'))),'screens',digest(zipname.read_bytes()))
if __name__=='__main__':publish(*sys.argv[1:])
