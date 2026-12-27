"""Build the independent Duty 17 datapack for an unused copy of the postal yard.
Never run commands on the campaign. No global advancements, inventory inspection,
scheduled commands, chunk tickets, synthetic alarms or replacement for the FE grid.
"""
import json

def _js(obj):
    return json.dumps(obj, separators=(',', ':'), ensure_ascii=False)


def _book(title, author, pages):
    leaves = []
    for heading, body in pages:
        leaves.append(_js([{'text': heading+'\n\n', 'bold': True, 'color': 'dark_aqua'},
                           {'text': body, 'bold': False, 'color': 'black'}]))
    return _js({'title': title, 'author': author, 'pages': leaves})


def _sign(x, y, z, lines, face='south', ink='white', wood='dark_oak', update=False):
    assert len(lines) <= 4
    rows = (list(lines) + [''] * 4)[:4]
    txt = ','.join("'"+_js({'text': s})+"'" for s in rows)
    # setblock is a no-op on a sign with the same block state. Edit the
    # existing board's text explicitly, including on each job transition.
    verb = (f'data merge block {x} {y} {z} ' if update or z >= 188 else
            f'setblock {x} {y} {z} minecraft:{wood}_wall_sign[facing={face}]')
    return verb + f'{{is_waxed:1b,front_text:{{messages:[{txt}],color:"{ink}",has_glowing_text:1b}}}}'


def _brief():
    return _book('Смена 17', 'Путевая служба', [
        ('СМЕНА 17', 'На перевале погас маяк. Один путь везёт провод. По другому снова катается наш лис.\n\nВерни лиса первым.'),
        ('ДВА ВЫЗОВА', 'Кнопка слева. Пустой рукой открой экран справа. Включи «По сигналу».\n\nДождись двух звонков. Не спеши с возвратом.'),
        ('ОДИН КАДР', 'Бумага уже во второй руке. Хочешь приложить снимок к отчёту? Нажми «Снять кадр» до возврата.\n\nМожно оставить снимок себе.'),
        ('РАЗЪЕЗД', 'Верни лиса кнопкой его пути. На соседнем пути обойди упор слева, открой дверь. Достань провод из вагонетки за ней.'),
        ('ОТСЕЧКА', 'Там же потяни рычаг. Дверь закроется, лампа над щитком погаснет.\n\nТеперь верни пустой состав его кнопкой.'),
        ('ВОЗВРАТ', 'Отправил груз обратно? Верни обе вагонетки и повтори вызов. Содержимое то же.\n\nНазвания путей над кнопками.'),
        ('РЕЗЕРВ', 'Напротив экрана бочка для снимка. Положи его туда до ремонта, если решил сдать.\n\nПоставь провод на медный пол между приборами.'),
        ('ПИСЬМО', 'Когда загорится лампа, читай ответ на кафедре. Если его нет, сверься с табличкой над ней.\n\nКиркой можно забрать провод.')
    ])


def _counter():
    # The north alcove is part of the teaching copy. The rails and installed
    # optomechanical controls of the ordinary postal yard remain untouched.
    lines = [
        'fill 82 59 181 88 60 185 minecraft:polished_tuff',
        'fill 82 61 181 88 69 185 minecraft:air',
        'fill 82 60 181 88 60 185 minecraft:spruce_planks',
        'fill 82 61 181 88 64 181 minecraft:dark_oak_planks',
        'fill 82 65 181 88 65 185 minecraft:deepslate_tiles',
        'fill 82 66 181 88 66 185 minecraft:snow',
        'fill 82 64 182 88 64 182 minecraft:stripped_spruce_log[axis=x]',
        'fill 82 64 185 88 64 185 minecraft:stripped_spruce_log[axis=x]',
        'fill 82 60 185 88 60 185 minecraft:polished_deepslate',
        'setblock 85 60 185 minecraft:waxed_chiseled_copper',
        'setblock 84 60 182 minecraft:waxed_chiseled_copper',
        'setblock 84 61 181 minecraft:orange_terracotta',
        'setblock 84 62 181 minecraft:waxed_cut_copper',
        'fill 85 61 180 85 62 180 minecraft:dark_oak_planks',
        'setblock 86 61 182 minecraft:barrel[facing=south]',
        'setblock 87 61 182 minecraft:lectern[facing=south]',
        'setblock 86 62 181 minecraft:waxed_oxidized_copper',
        'setblock 87 62 181 minecraft:polished_deepslate',
        'setblock 83 62 181 minecraft:waxed_cut_copper',
        'setblock 85 64 183 minecraft:ochre_froglight',
    ]
    for x in (82, 88):
        for z in (181, 185):
            lines += [f'fill {x} 61 {z} {x} 65 {z} minecraft:stripped_dark_oak_log',
                      f'setblock {x} 61 {z} minecraft:polished_deepslate']
        lines += [f'fill {x} 61 182 {x} 61 184 minecraft:spruce_planks',
                  f'fill {x} 62 182 {x} 63 184 minecraft:light_blue_stained_glass_pane',
                  f'fill {x} 64 182 {x} 64 184 minecraft:stripped_spruce_log[axis=z]']
    for x in (83, 87):
        lines += [f'setblock {x} 64 184 minecraft:stripped_dark_oak_log',
                  f'setblock {x} 63 184 minecraft:lantern[hanging=true]']
    for x, y, z, shape in [(83, 61, 182, 'cell[facing=south]{fe:38000,enabled:1b}'),
                            (85, 61, 182, 'cable'), (85, 61, 181, 'cable'), (85, 62, 181, 'cable'),
                            (85, 62, 182, 'lamp[facing=south]{enabled:1b}')]:
        lines += [f'setblock {x} {y} {z} frostbases:{shape}',
                  f'data modify block {x} {y} {z} owner set from entity @s UUID']
    lines += [
        _sign(83, 62, 182, ['НОЧНАЯ', 'СМЕНА · 17', '◇', 'Резерв'], ink='yellow'),
        _sign(84, 62, 182, ['ПРОВОД', 'на медь', '↓'], ink='yellow'),
        _sign(86, 62, 182, ['ДЛЯ КАДРА', 'По желанию', 'до ремонта', '↓']),
        _sign(87, 62, 182, ['Письмо', 'после смены', '↓'], ink='yellow'),
        _sign(87, 63, 188, ['1  ВЫЗОВ', 'два пути', 'одна кнопка', '↓'], 'north', 'yellow'),
        _sign(86, 63, 188, ['2  СЛУШАЙ', 'два звонка', 'смотри', 'по очереди'], 'north'),
        _sign(85, 63, 188, ['СМЕНА · 17', 'Первым', 'верни лиса', 'Книга в 9'], 'north', 'yellow'),
        _sign(84, 63, 188, ['3  ЭКРАН', '«По сигналу»', 'пустой рукой', '↓'], 'north'),
        _sign(81, 62, 190, ['МЕДНЫЙ', 'Возврат', 'вагонетки', '↓'], 'north', 'yellow'),
        _sign(89, 62, 190, ['МОРСКОЙ', 'Возврат', 'вагонетки', '↓'], 'north', 'aqua'),
    ]
    for x in (81, 89):
        lines += [
            f'setblock {x} 65 192 minecraft:chain[axis=y]',
            f'setblock {x} 64 192 minecraft:lantern[hanging=true]',
            _sign(x-1, 62, 190, ['ОКНО', 'за углом', 'слева', '←'], 'north'),
            _sign(x+2, 63, 192, ['ОКНО', 'Забери груз', 'Рычагом', 'погаси свет'], 'east', 'white')]
    return lines


def _finish(clean, filed):
    name = 'Первым классом' if clean else 'Лишний круг'
    note = ('Первым вернулся Пломбир. Наконец-то нашёлся дежурный, который отличает хвост от почтового ящика.' if clean else
            'Первым приехал сундук. Пломбир успел ещё немного покататься. За второй рейс муфты ворчали, но выдержали.')
    photo = ('Кадр из бочки принят. Приложим его к сменному журналу. Что снято, придётся объяснить механику самому.' if filed else
             'Снимок мне не достался. Если он у тебя, на рынке ищут свидетелей ночных рейсов. Обещали целый пирог.')
    book = _book('Рейс 17', 'Северный разъезд', [
        (name.upper(), note),
        ('ОТЧЁТ', photo),
        ('ОТВЕТ', 'Свет снова виден с перевала. Ремонт принят. У Пломбира теперь пожизненный проездной.\n\nВ следующий раз пусть хотя бы купит билет.')
    ])
    item = '{id:"minecraft:written_book",count:1,components:{"minecraft:written_book_content":' + book + '}}'
    return [
        'scoreboard players set #done duty17 1',
        'tag @s add duty17_done',
        'execute if block 87 61 182 minecraft:lectern[has_book=false] run setblock 87 61 182 '
        'minecraft:lectern[facing=south,has_book=true]{Book:'+item+',Page:0}',
        _sign(87, 62, 182, ['ОТВЕТ', 'на кафедре', '↓'], ink='yellow', update=True),
        _sign(85, 63, 188, ['СМЕНА · 17', 'Завершена', 'Ответ сзади', 'на кафедре'], 'north', 'yellow'),
        'playsound minecraft:block.bell.use block @s 85 62 182 0.6 1',
        'title @s times 10 54 16',
        'title @s subtitle {"text":"На кафедре тебя ждёт письмо","color":"white"}',
        'title @s title '+_js({'text':name,'color':'gold'}),
    ]


def _setup(draw):
    # The only random choice is the initial placement of two existing carts.
    # No replacement supply, auxiliary locomotion, fake sensor events or re-roll.
    assert draw in (None, 0, 1)
    pick = ('execute store result score #draw duty17 run random value 0..1' if draw is None else
            f'scoreboard players set #draw duty17 {draw}')
    wagon = '@e[type=minecraft:minecart,tag=duty17_fox,distance=..27,limit=1]'
    van = '@e[type=minecraft:chest_minecart,tag=duty17_van,distance=..27,limit=1]'
    return [
        'tag @s add duty17_ready',
        *_counter(),
        pick,
        'execute positioned 89.5 61 202.5 run tag @e[type=minecraft:minecart,distance=..1.5,limit=1] add duty17_fox',
        'execute positioned 81.5 61 202.5 run tag @e[type=minecraft:chest_minecart,distance=..1.5,limit=1] add duty17_van',
        f'execute if score #draw duty17 matches 1 run tp {wagon} 81.5 61.08 202.5',
        f'execute if score #draw duty17 matches 1 run tp {van} 89.5 61.08 202.5',
        f'item replace entity {van} container.0 with frostbases:cable 1',
        f'item replace entity {van} container.1 with minecraft:honey_bottle 1',
        f'item replace entity {van} container.2 with minecraft:air',
        f'item replace entity {van} container.3 with minecraft:air',
        f'execute at {wagon} run summon minecraft:fox ~ ~0.3 ~ '
        '{Type:"snow",Sitting:1b,Rotation:[-64.0f,0.0f],Tags:["duty17_fur"],PersistenceRequired:1b,Invulnerable:1b,NoAI:1b,Silent:1b}',
        f'ride @e[type=minecraft:fox,tag=duty17_fur,distance=..27,limit=1] mount {wagon}',
        'scoreboard players set #first duty17 0',
        'scoreboard players set #fur duty17 0',
        'scoreboard players set #van duty17 0',
        'scoreboard players set #memo duty17 -1',
        'scoreboard players set #pulse duty17 0',
        'scoreboard players set #done duty17 0',
        'title @s times 8 50 14',
        'title @s subtitle {"text":"Наряд в слоте 9","color":"white"}',
        'title @s title {"text":"Ночной разъезд","color":"gold"}',
    ]


def _readings():
    # Physical positions of the two assigned wagons are sufficient. Know nothing
    # about cargo contents, camera images, players' paths or other inventories.
    lines = ['scoreboard players set #pulse duty17 0']
    for label, kind, tag in [('fur', 'minecart', 'fox'), ('van', 'chest_minecart', 'van')]:
        def train(z):
            return f'@e[type=minecraft:{kind},tag=duty17_{tag},x=80,y=60,z={z},dx=10,dy=3,dz=2,limit=1]'
        lines += [
            f'execute if entity {train(191)} run scoreboard players set #{label} duty17 1',
            f'scoreboard players set #{label}Back duty17 0',
            f'execute if score #{label} duty17 matches 1 if entity {train(201)} run scoreboard players set #{label}Back duty17 1',
        ]
    lines += [
        'execute if score #first duty17 matches 0 if score #furBack duty17 matches 1 run scoreboard players set #first duty17 1',
        'execute if score #first duty17 matches 0 if score #vanBack duty17 matches 1 run scoreboard players set #first duty17 2',
        'scoreboard players set #cut duty17 0',
    ]
    for draw, x in enumerate([82, 90]):
        lines += [f'execute if score #draw duty17 matches {draw} if block {x} 61 192 frostbases:lock[open=false] '
                  f'if block {x} 63 194 frostbases:lamp[lit=false] if block {x} 62 193 frostbases:escape{{post:{{tripped:1b}}}} '
                  'run scoreboard players set #cut duty17 1']
    lines += [
        'scoreboard players set #lit duty17 0',
        'execute if block 84 61 182 frostbases:cable if block 85 62 182 frostbases:lamp[lit=true] run scoreboard players set #lit duty17 1',
        'scoreboard players set #stage duty17 0',
        'execute if score #fur duty17 matches 1 run scoreboard players set #stage duty17 1',
        'execute if score #van duty17 matches 1 run scoreboard players set #stage duty17 1',
        'execute if score #van duty17 matches 1 if score #fur duty17 matches 1 run scoreboard players set #stage duty17 2',
        'execute if score #stage duty17 matches 2 if score #furBack duty17 matches 1 run scoreboard players set #stage duty17 3',
        'execute if score #stage duty17 matches 2.. if score #vanBack duty17 matches 1 if score #lit duty17 matches 0 run scoreboard players set #stage duty17 4',
        'execute if score #stage duty17 matches 2.. if score #cut duty17 matches 1 run scoreboard players set #stage duty17 5',
        'execute if score #stage duty17 matches 5 if score #furBack duty17 matches 1 if score #vanBack duty17 matches 1 run scoreboard players set #stage duty17 6',
        'execute if score #stage duty17 matches 2.. if score #cut duty17 matches 0 if score #lit duty17 matches 1 run scoreboard players set #stage duty17 7',
        'execute if score #stage duty17 matches 6 if score #lit duty17 matches 1 unless block 87 61 182 minecraft:lectern[has_book=false] run scoreboard players set #stage duty17 8',
        'execute unless score #memo duty17 = #stage duty17 run function duty:signs',
        'execute if score #stage duty17 matches 6 if score #lit duty17 matches 1 run function duty:result',
    ]
    return lines


def functions(draw=None):
    """Return UTF-8 mcfunctions under data/. Replace the template tick and
    welcome functions in an unplayed singleplayer copy only. draw is for QA."""
    data = {}

    def add(name, lines):
        data[name + '.mcfunction'] = '\n'.join(lines)+'\n'

    add('playground/function/welcome', [
        'tag @s add frostbases_playground',
        'gamemode survival @s',
        'spawnpoint @s 85 61 186 0',
        'tp @s 85.5 61 185.5 0 2',
        'scoreboard objectives add duty17 dummy',
        'item replace entity @s weapon.offhand with minecraft:paper',
        'item replace entity @s hotbar.5 with minecraft:copper_ingot',
        'item replace entity @s hotbar.6 with minecraft:iron_pickaxe',
        'item replace entity @s hotbar.8 with minecraft:written_book[minecraft:written_book_content='+_brief()+']',
    ])
    # The global first-kit tag belongs to this copy only. No command acts
    # outside the prebuilt station. Unloaded chunks are never requested.
    add('playground/function/tick', [
        'execute as @a[tag=!frostbases_playground,limit=1] unless entity @a[tag=frostbases_playground] at @s run function playground:welcome',
        'execute as @a[tag=frostbases_playground,tag=!duty17_ready,limit=1] at @s positioned 85.5 61 186 if entity @s[distance=..8] '
        'if loaded 83 61 181 if loaded 89 61 202 if loaded 81 61 202 '
        'if block 84 62 189 frostbases:viewer if block 85 62 189 frostbases:patrol '
        'positioned 81.5 61 202.5 if entity @e[type=minecraft:chest_minecart,distance=..1.5,limit=1] '
        'positioned 89.5 61 202.5 if entity @e[type=minecraft:minecart,distance=..1.5,limit=1] '
        'positioned 85.5 61 186 run function duty:setup',
        'execute as @a[tag=duty17_ready,tag=!duty17_done,limit=1] at @s positioned 85.5 61 192 if entity @s[distance=..22] '
        'if loaded 83 61 181 if loaded 89 61 202 run function duty:clock',
    ])
    add('duty/function/setup', _setup(draw))
    add('duty/function/clock', [
        'scoreboard players add #pulse duty17 1',
        'execute if score #pulse duty17 matches 6.. run function duty:readings',
    ])
    add('duty/function/readings', _readings())
    stages = [
        ['ЖДУ ВЫЗОВ', 'Кнопка', 'и экран', 'напротив'],
        ['ПЕРВЫЙ', 'Дождись', 'второго'],
        ['ОБА ЗДЕСЬ', 'Верни лиса', 'его кнопкой'],
        ['ЗА ГРУЗОМ', 'Забери провод', 'Потяни рычаг', 'у окна'],
        ['ПРОВОД', 'Нет провода?', 'Верни обоих', 'Повтори вызов'],
        ['ВОЗВРАТ', 'Обе машины', 'назад своими', 'кнопками'],
        ['МАЯК', 'Кадр в бочку?', 'Затем провод', 'на медь'],
        ['ОТСЕЧКА', 'Потяни рычаг', 'у грузовой', 'двери'],
        ['ДЛЯ ПИСЬМА', 'Освободи', 'кафедру', '↓'],
    ]
    add('duty/function/signs',
        [f'execute if score #stage duty17 matches {i} run '+_sign(87, 62, 182, status, ink='yellow', update=True)
         for i, status in enumerate(stages)] + ['scoreboard players operation #memo duty17 = #stage duty17'])
    result = [
        'scoreboard players set #file duty17 0',
        'execute if items block 86 61 182 container.* frostbases:impression run scoreboard players set #file duty17 1',
    ]
    for first in (1, 2):
        for filed in (0, 1):
            ident = f'end_{first}_{filed}'
            result += [f'execute if score #first duty17 matches {first} if score #file duty17 matches {filed} run function duty:{ident}']
            add('duty/function/'+ident, _finish(first == 1, filed == 1))
    add('duty/function/result', result)
    return data
