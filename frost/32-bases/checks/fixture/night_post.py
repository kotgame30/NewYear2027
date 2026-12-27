"""A small, buildable postal siding. No ticking commands / reset loop.
A single vanilla button sends the two carts via independent in-world delay relays.
Both bumpers use ordinary unpowered launch rails for requesting a return trip."""
from workshop import commands, note
from frontier import device
from ranges import put, fill, cable, N,B,I


def depot():
    from night_range import station
    fill(76,58,186,94,60,205,'polished_tuff')
    fill(76,61,186,94,75,205,'air')
    fill(77,60,186,93,60,204,'spruce_planks')
    for x in (76,94):
        fill(x,61,187,x,63,204,'deepslate_bricks')
    for x in range(77,95,4):
        for z in (187,198,204):
            fill(x,61,z,x,65,z,'stripped_spruce_log')
            put(x,61,z,'polished_deepslate')
    for z in (187,198,204):
        fill(76,65,z,94,65,z,'stripped_dark_oak_log[axis=x]')
        for x in (79,83,87,91):
            put(x,64,z,'lantern[hanging=true]')
    fill(76,66,186,94,66,204,'deepslate_tile_slab')
    fill(77,66,187,93,66,203,'deepslate_tiles')
    fill(77,67,187,93,67,203,'snow')
    for x in (80,88):
        fill(x,66,190,x+2,66,203,'light_blue_stained_glass')
        fill(x,67,190,x+2,67,203,'air')
    fill(76,61,204,94,64,204,'dark_oak_planks')
    # Keep both central walking aisles unobstructed.
    for x in (81,85,89):fill(x,61,187,x,64,187,'air')
    # Blue and amber share only the monitoring harness. Each service exit,
    # its hand isolation lever and its lamp run from their own battery.
    for x in range(78,92):cable(x,59,189)
    for x,seconds,finish,title,material in [
            (89,2,N,'Морской','waxed_oxidized_copper'),
            (81,12,B,'Медный','waxed_cut_copper')]:
        # Backing stops. Solid blocks allow a parked cart to start from rest.
        fill(x-1,61,191,x+1,63,191,material)
        fill(x-1,64,191,x+1,64,191,'dark_oak_slab')
        fill(x,61,203,x,63,203,material)
        for z in range(192,203):
            put(x,60,z,'redstone_block' if z==197 else 'polished_deepslate')
        for z in range(192,203):
            put(x,61,z,('powered_rail' if z in (192,197,202) else 'rail')+'[shape=north_south]')
        put(x,61,190,'stone_button[face=wall,facing=north]')
        note(x,62,190,[title.upper(),'Возврат','порожняка','↓'],'north','white')
        put(x,63,190,'soul_wall_torch[facing=north]')
        for z in range(189,203):cable(x-1,59,z)
        # Timers see the same start contact but cannot feed it back.
        cable(x-1,60,202)
        station(x-1,61,202,'sequencer',finish,'east',line=6,mode=4,seconds=seconds,zone='"Рейс"')
        for z in (192,195):
            for col in range(x-3,x-1):cable(col,59,z)
        for y in range(60,62):cable(x-3,y,192)
        station(x-3,62,192,'lens',finish,'east',pitch=3,zone='"'+title+'"')
        put(x-3,63,192,'polished_blackstone_slab[type=top]')
        cable(x-2,60,195)
        station(x-2,61,195,'beam',finish,'east',mode=3,zone='"'+title+'"')
        put(x-2,62,195,'redstone_lamp')
        put(x+2,61,195,'polished_andesite')
        for z in (193,194,196,199,200,201):
            put(x-1,61,z,'dark_oak_fence')
        for z in range(192,197):cable(x+1,60,z,finish)
        # Slide towards the buffer, keeping the pull handle physically reachable.
        device(x+1,61,192,'lock',finish,'west',skin=4)
        put(x+1,63,192,material)
        note(x+2,63,192,[title.upper(),'приём','через дверь'],'east','white')
        # A local hand lever is mechanical. No power wire is needed.
        put(x+1,61,193,'polished_deepslate')
        station(x+1,62,193,'escape',finish,'east',line=4,zone='"Отсечка"')
        put(x+1,61,194,'polished_deepslate')
        device(x+1,62,194,'distributor',finish,'east')
        device(x+1,63,194,'lamp',finish,'up')
        # Raise this feeder behind the reflector. Even an insulated wire
        # between the lens and polished andesite interrupts the beam.
        for y in range(60,63):cable(x+2,y,196,finish)
        cable(x+2,62,195,finish)
        cable(x+1,62,195,finish)
        device(x+1,61,196,'battery',finish,'east',388000)
        for z in range(197,203):
            put(x+1,61,z,material if z%2 else 'polished_deepslate')
        for z in (192,193,194):put(x+3,60,z,material)
        # This is an ordinary empty wagon followed by a single, finite parcel.
        # The owner may exchange carts and contents by hand between rounds.
        cargo='{Items:[{Slot:0b,id:"minecraft:honey_bottle",count:2},{Slot:1b,id:"minecraft:paper",count:3},{Slot:2b,id:"minecraft:quartz",count:1},{Slot:3b,id:"minecraft:bone",count:1}]}'
        item,tag=('minecart','{}') if seconds==2 else ('chest_minecart',cargo)
        commands.append(f'summon minecraft:{item} {x}.5 61.08 202.5 '+tag)
    # A strong button on a support raises the trapdoor immediately behind it.
    # Only a physical transition of the contact starts the timer group.
    for x in range(83,88):
        put(x,61,189,'polished_deepslate')
        put(x,63,189,'stripped_spruce_log[axis=x]')
        for y in range(60,63):cable(x,y,190)
        cable(x,59,190)
    device(83,61,189,'battery',N,'north',422000)
    cable(83,60,189)
    station(84,62,189,'viewer',N,zone='"Перегон"')
    station(85,62,189,'patrol',N,zone='"Путевой"')
    station(86,62,189,'horn',N,zone='"Маяк"')
    put(87,62,189,'waxed_cut_copper')
    put(87,62,190,'oak_trapdoor[facing=north,half=bottom]')
    put(87,62,188,'stone_button[face=wall,facing=north]')
    cable(87,59,191)
    for y in (60,61):cable(87,y,191)
    station(87,62,191,'trip',N,'north',line=6,zone='"Выпуск"')
    note(87,63,188,['1  ОТПРАВЬ','две вагонетки','одной кнопкой','↓'],'north','yellow')
    note(84,63,188,['2  УСПЕЙ','По сигналу','жди оба пути','↓'],'north','white')
    note(85,63,188,['ПОЧТОВЫЙ','ПЕРЕГОН','пустую назад','груз забери'],'north','yellow')
    note(86,63,188,['Сбоку от пути','окно выдачи','запри отсек','рычагом'],'north','white')
    for x in (81,89):
        for z in (187,188,189):put(x,60,z,'waxed_cut_copper' if x==81 else 'waxed_oxidized_copper')
    for x in (83,87):
        put(x,64,189,'chain')
        put(x,65,189,'stripped_dark_oak_log[axis=x]')
    for x in (80,88):
        note(x,62,190,['ОКНО','выдача','слева','←'],'north','white')
    put(85,65,189,'ochre_froglight')
    for x in (78,92):
        put(x,61,188,'potted_fern')


def guide(title,link):
    return [
        ["",title("ПОЧТОВЫЙ РЕЙС"),link("К перегону","tp @s 85.5 61 186.15 0 2"),
         "Нажмите кнопку. На экране выберите «По сигналу». Ждите второй вызов.\n\nЧто пришло на каждом пути?"],
        ["",title("ДВА ПУТИ"),link("К перегону","tp @s 85.5 61 186.15 0 2"),
         "Верните пустую кнопкой пути. За дверью сбоку возьмите груз. Рычаг закроет дверь.\n\nВерните вторую для повтора."],
    ]
