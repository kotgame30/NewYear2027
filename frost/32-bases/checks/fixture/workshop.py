"""Generate fixture functions only. No server access or writing to an existing world.
Run the assembly once, in a disposable flat Minecraft 1.21.1 save with floor at Y=60.
Use the UUID of that local test player as the owner of the showcase hardware.
"""
from pathlib import Path
import struct
import uuid
import json

identity=''
series=("standard","despicable","phineas")
types=("generator","battery","cable","distributor","meter","lamp")
commands=[]
def put(x,y,z,block):
    commands.append(f'setblock {x} {y} {z} '+('' if block.startswith('frostbases:') else 'minecraft:')+block)
def fill(x,y,z,X,Y,Z,block):
    commands.append(f'fill {x} {y} {z} {X} {Y} {Z} minecraft:{block}')
def note(x,y,z,rows,dir='north',color='yellow'):
    lines=rows+['']*(4-len(rows))
    content=','.join("'"+json.dumps({"text":s},ensure_ascii=False)+"'" for s in lines)
    put(x,y,z,f'dark_oak_wall_sign[facing={dir}]'+'{front_text:{has_glowing_text:1b,color:"'+color+'",messages:['+content+']}}')
def cabinet(x,y,z,kind,finish,face='north',charge=0,fuel=6):
    info=['owner:[I;'+identity+']']
    if kind=='generator': info+=['enabled:1b','fuel:{id:"minecraft:coal",count:'+str(fuel)+'}']
    if kind=='battery':info+=['fe:'+str(charge)]
    put(x,y,z,f'frostbases:{kind}[series={finish},facing={face}]'+'{'+','.join(info)+'}')
    if kind=='generator':put(x-1,y,z,'frostbases:power_foot[facing=north,assembled=false]')
    if kind=='battery':put(x,y+1,z,'frostbases:power_foot[facing=north,assembled=true]')
def wire(x,y,z,s):
    band = 32 if (x,y,z) in [(73,62,69),(84,62,86),(72,62,86),(60,62,86)] else 0
    put(x,y,z,f'frostbases:cable[series={s}]'+'{owner:[I;'+identity+'],sleeves:'+str(band)+'}')
def wires(coords,s):
    for p in coords: wire(*p,s)
def standing_lantern(x,y,z):
    put(x,y,z,'polished_tuff_wall')
    put(x,y+1,z,'lantern')
def lowwall(x,y,z,X,Z):
    fill(x,y,z,X,y,Z,'deepslate_bricks')
    fill(x,y+1,z,X,y+1,Z,'polished_tuff_slab')
def wood_beam(x,y,z,h):
    fill(x,y,z,x,y+h,z,'stripped_spruce_log')
    put(x,y,z,'polished_deepslate')
    put(x,y+h,z,'dark_oak_log')
def girder(x1,x2,y,z):
    fill(x1,y,z,x2,y,z,'dark_oak_log[axis=x]')
    for x in (x1+1,x2-1):
        put(x,y-1,z,'stripped_dark_oak_log[axis=x]')
def pine(x,z,h):
    for j in range(2,h+2):
        r=min(3,(h+2-j)//2+j%2)
        fill(x-r,61+j,z-r,x+r,61+j,z+r,'spruce_leaves[persistent=true]')
        if r==3:
            for a in (-1,1):
                for b in (-1,1):put(x+a*r,61+j,z+b*r,'air')
    fill(x,61,z,x,60+h,z,'spruce_log')
    put(x,62+h,z,'snow_block')
def workbench(x,z):
    put(x,61,z,'crafting_table')
    ingredients=["iron_ingot","copper_ingot","redstone","green_wool","yellow_wool","purple_wool",
                 "smooth_stone","chest","glass","furnace","lever","coal","charcoal","coal_block",
                 "shears","spruce_door","spruce_planks","stone_bricks","iron_pickaxe","redstone_lamp"]
    loot=','.join('{Slot:'+str(i)+'b,id:"minecraft:'+item+'",count:'+str(1 if item in ('shears','iron_pickaxe') else 48)+'}' for i,item in enumerate(ingredients))
    put(x,61,z+1,'barrel[facing=up]{Items:['+loot+']}')
    put(x,61,z-1,'barrel[facing=up]{Items:['+loot+']}')
def room():
    # Snowline works. A strip of skylights, recessed service walk, brass-capped roof beams.
    fill(61,60,58,81,60,75,'deepslate_tiles')
    fill(62,60,59,80,60,74,'polished_andesite')
    for x in (64,70,76):
        fill(x,60,60,x,60,73,'stone_bricks')
    for z in (60,66,72):
        fill(62,60,z,80,60,z,'polished_tuff')
    for z in (58,75):
        fill(61,61,z,81,66,z,'stone_bricks')
        fill(62,63,z,80,65,z,'glass')
        fill(62,62,z,80,62,z,'stripped_spruce_log[axis=x]')
        fill(61,61,z,81,61,z,'polished_deepslate')
        for x in (61,65,68,72,77,81):
            wood_beam(x,61,z,5)
    for x in (61,81):
        fill(x,61,59,x,66,74,'stone_bricks')
        fill(x,63,59,x,65,74,'glass')
        fill(x,61,59,x,61,74,'deepslate_bricks')
        fill(x,62,59,x,62,74,'stripped_spruce_log[axis=z]')
        for z in (58,62,67,72,75):
            wood_beam(x,61,z,5)
        fill(x,66,58,x,66,75,'dark_oak_log[axis=z]')
    fill(60,67,57,82,67,76,'waxed_oxidized_cut_copper')
    for x in (64,68,72,76):
        fill(x,67,59,x+2,67,74,'glass')
        fill(x,67,58,x+2,67,58,'waxed_exposed_cut_copper')
    for z in (58,62,67,72,75):
        girder(61,81,66,z)
        fill(61,67,z,81,67,z,'waxed_weathered_cut_copper')
    for x in (62,80):
        for z in (62,72):
            put(x,64,z,'lantern[hanging=true]')
    # Doors are hand-operated. The line can be completely severed without trapping anyone.
    for z in (58,75):
        fill(69,61,z,71,64,z,'air')
        fill(69,64,z,71,64,z,'stripped_dark_oak_log[axis=x]')
        for x in (69,71):fill(x,61,z,x,63,z,'stripped_spruce_log')
        fill(70,63,z,70,63,z,'dark_oak_planks')
        put(70,61,z,'spruce_door[facing=south,half=lower,hinge=left]')
        put(70,62,z,'spruce_door[facing=south,half=upper,hinge=left]')
    for x in (61,81):
        fill(x,61,63,x,64,65,'air')
        fill(x,64,63,x,64,65,'stripped_dark_oak_log[axis=z]')
    note(70,63,74,["ЦЕХ","Три серии","↓"],"north")
    note(70,63,59,["ВЫХОД","Вручную"],"south",'white')
    # Three lines of warm warning inlays, remnant snow only outside.
    fill(64,60,68,78,60,71,'polished_deepslate')
    fill(65,60,69,77,60,70,'smooth_stone')
    for x in range(64,79):
        put(x,60,67,'yellow_terracotta' if x%2==0 else 'deepslate_tiles')
    for x in (64,78):
        fill(x,61,70,x,65,70,'polished_basalt[axis=y]')
        fill(x,62,70,x,63,70,'waxed_exposed_cut_copper')
        put(x,65,69,'stripped_spruce_log[axis=z]')
        put(x,64,69,'lantern[hanging=true]')
    girder(64,78,65,70)
    for x in (65,77):
        for y in (61,62):
            put(x,y,71,'barrel[facing=north]')
        put(x,63,71,'flower_pot')
    # One physical circuit. Rear feed goes around the panel so each contact is independent.
    a,b,c=series
    cabinet(67,61,69,'generator',a)
    wire(68,61,69,a);wire(69,61,69,b)
    cabinet(70,61,69,'battery',b,charge=153360)
    wires([(71,61,69),(71,61,70),(71,61,71)],c)
    wires([(x,61,71) for x in (72,73,74)]+[(74,61,70)],a)
    cabinet(74,61,69,'distributor',c)
    wires([(73,61,69),(73,62,69)],b)
    cabinet(73,62,68,'meter',a)
    wires([(75,61,69),(76,61,69),(76,62,69),(76,63,69)],b)
    cabinet(76,63,68,'lamp',c)
    wires([(74,y,69) for y in range(62,65)],c)
    wires([(x,64,69) for x in range(68,74)],a)
    cabinet(68,64,68,'lamp',a)
    cabinet(72,64,68,'lamp',b)
    # A quiet packing desk and a side exit to a clear work pad.
    workbench(63,61);workbench(79,61)
    for x in (63,79):
        for z in (60,62):
            put(x,60,z,'smooth_stone')
    for x in (62,80):
        for z in (69,73):
            put(x,61,z,'blast_furnace[facing='+('east' if x==62 else 'west')+']')
            fill(x,62,z,x,65,z,'polished_basalt[axis=y]')
            put(x,63,z,'waxed_cut_copper')
    for x in (65,76):
        fill(x,66,60,x,66,73,'stripped_spruce_log[axis=z]')
    # Overhead pipe chase.
    for x in (63,79):
        fill(x,65,59,x,65,74,'waxed_exposed_cut_copper_slab[type=top]')
    # A separate, flat building floor. No demo hardware occupies player space.
    fill(39,60,55,60,60,74,'deepslate_bricks')
    fill(40,60,56,59,60,73,'smooth_stone')
    for x in (40,46,52,58):
        fill(x,60,56,x,60,73,'polished_andesite')
    for z in (57,63,69,73):
        fill(40,60,z,59,60,z,'polished_andesite')
    for x in (39,59):
        for z in (55,74): standing_lantern(x,61,z)
    workbench(58,60)
    fill(82,60,56,101,60,74,'stone_bricks')
    fill(83,60,57,100,60,73,'smooth_stone')
    workbench(84,60)
def gallery():
    fill(68,60,76,72,60,80,'stone_bricks')
    fill(52,60,79,88,60,93,'deepslate_bricks')
    fill(53,60,80,87,60,92,'polished_andesite')
    for z in [80,87,91]:
        fill(53,60,z,87,60,z,'polished_tuff')
    for x in (52,64,76,88):
        fill(x,60,79,x,60,93,'polished_deepslate')
        wood_beam(x,61,89,4)
        put(x,65,88,'stripped_spruce_log[axis=z]')
        put(x,64,88,'lantern[hanging=true]')
        put(x,66,89,'snow_block')
        standing_lantern(x,61,79)
    for center,style,tint,sign in zip((82,70,58),series,('green','yellow','purple'),('ЭКСПЕДИЦИЯ','КБ БАНАН','ИНАТОРЫ')):
        z=86
        fill(center-4,60,85,center+5,60,88,'polished_deepslate')
        fill(center-3,60,86,center+4,60,86,'smooth_stone')
        fill(center-4,60,84,center+5,60,84,tint+'_terracotta')
        for side in (-4,5):
            put(center+side,60,84,'ochre_froglight')
            put(center+side,60,81,tint+'_terracotta')
        for side in (-5,5):
            put(center+side,61,89,'barrel[facing=north]')
            put(center+side,62,89,'potted_spruce_sapling')
        lowwall(center-5,61,93,center+5,93)
        # Shared anchor positions for a fair comparison. Viewers can walk right around each rig.
        cabinet(center-2,61,z,'generator',style)
        wire(center-1,61,z,style)
        cabinet(center,61,z,'battery',style,charge=185600)
        wires([(center+1,61,z),(center+1,61,z+1),(center+1,61,z+2),(center+2,61,z+2),
               (center+3,61,z+2),(center+3,61,z+1)],style)
        cabinet(center+3,61,z,'distributor',style)
        wires([(center+2,61,z),(center+2,62,z)],style)
        cabinet(center+2,62,z-1,'meter',style)
        wires([(center+3,62,z),(center+3,63,z)],style)
        cabinet(center+3,63,z-1,'lamp',style)
        wires([(center+4,61,z)],style)
        cabinet(center+4,61,z-1,'lamp',style)
        put(center-5,61,z+2,'stripped_spruce_log')
        put(center-5,62,z+2,'lantern')
        note(center-5,61,z+1,["",sign,"• • •"],color='white')
        # Glass and timber screens between bays and equipment above the snow.
        for side in (-5,5):
            wood_beam(center+side,61,92,3)
            put(center+side,65,92,'snow_block')
        fill(center-4,62,93,center+4,62,93,'stripped_spruce_log[axis=x]')
        fill(center-4,63,93,center+4,64,93,'light_gray_stained_glass')
        fill(center-4,65,93,center+4,65,93,'dark_oak_log[axis=x]')
        # Cores and vaults kept independent from the wiring. None registered.
        x=center
        for offset,kind in ((1,'core'),(-1,'vault')):
            put(x+offset,61,96,f'frostbases:{kind}[assembled=true,series={style},facing=north]{{installer:[I;{identity}]}}')
        for xx,y,piece in [(x+1,62,'head'),(x-1,62,'upper'),(x-2,61,'side'),(x-2,62,'corner')]:
            put(xx,y,96,f'frostbases:frame[facing=north,piece={piece}]')
        fill(x-3,60,94,x+3,60,97,'polished_andesite')
        fill(x-1,61,93,x+1,62,93,'air')
    for x,z,h in [(42,80,10),(47,85,7),(48,91,9),(48,97,8),(55,101,9),(62,103,7),(66,101,9),(72,104,11),(77,101,9),
                  (80,104,8),(86,102,12),(90,99,10),(93,92,9),(94,83,10),(99,80,8),(101,86,9),(104,70,10),
                  (105,61,10),(102,51,7),(95,49,10),(89,51,7),(105,56,8),(46,78,8),(53,76,8),(89,76,6),
                  (82,53,9),(78,50,12),(74,52,7),(63,51,9),(58,48,9),(52,50,8),(45,47,10),
                  (38,50,7),(35,57,9),(34,64,8),(35,71,7)]:
        pine(x,z,h)
    for z in (53,57,78):
        for x in (67,73):standing_lantern(x,61,z)
    fill(69,60,50,71,60,57,'stone_bricks')

def instructions():
    pages=[
        ' МАШИННЫЙ ЦЕХ\n\nПеред вами сеть из трёх серий.\n\nОткройте двигатель по ПКМ. Нажмите «Стоп». Лампы останутся гореть от батареи.\n\nНа пульте виден запас времени.',
        ' ПЕРВАЯ ЛИНИЯ\n\nПоставьте генератор. Оставьте справа свободный блок.\n\nК левой стенке прицепите кабель. На его конец поставьте фонарь. Гнездо окажется на кабеле.',
        ' ЗАПУСК\n\nПКМ по генератору. Перенесите уголь в топку и нажмите «Пуск».\n\nПодойдут и угольный блок, и древесный уголь. Без нагрузки топливо сохранится.',
        ' РЕЗЕРВ\n\nОставьте над батареей место для второй секции. Гнёзда внизу, по бокам и сзади у основания.\n\n«Отключить» бережёт заряд. Ток через шину всё ещё проходит.',
        ' РАЗВИЛКА\n\nЩит смотрит на вас. Общий вход сзади. Рубильники ведут влево, вверх и вправо.\n\nВетка выключена, а лампа горит? Ищите второй путь тока.',
        ' ИЗОЛЯЦИЯ\n\nПКМ ножницами по перемычке разъединит соседние кабели.\n\nДля соединения нажмите ещё раз на край полосатой муфты со стороны разрыва.',
        ' ПУЛЬТ\n\nПодведите провод к задней стенке пульта. Здесь видны выработка, расход и запас энергии на свет.\n\nПКМ пустой рукой по кабелю покажет состояние линии.',
        ' МАСТЕРСКАЯ\n\nЗа дальней дверью три стенда. По бокам свободные площадки.\n\nВ бочках у верстаков есть материалы. Чтобы поставить блок вплотную к прибору, зажмите Shift.'
    ]
    content=','.join("'"+json.dumps({"text":s},ensure_ascii=False).replace('\\','\\\\')+"'" for s in pages)
    return 'minecraft:written_book[minecraft:written_book_content={title:"Машинный цех",author:"Frost War",pages:['+content+']}]'

def kit():
    def hardware(kind,style):
        return f'frostbases:{kind}[minecraft:block_state={{series:"{style}"}},minecraft:custom_model_data={series.index(style)+1}]'+(' 64' if kind=='cable' else '')
    commands=['tag @s add frostbases_playground','gamemode creative @s','tp @s 71.75 61 62.65 2 0','spawnpoint @s 71 61 63 0']
    for i,kind in enumerate(types):
        commands.append(f'item replace entity @s hotbar.{i} with '+hardware(kind,series[(0,1,0,2,0,1)[i]]))
    commands+=['item replace entity @s hotbar.6 with minecraft:coal 32',
               'item replace entity @s hotbar.7 with minecraft:iron_pickaxe',
               'item replace entity @s hotbar.8 with '+instructions()]
    for row,style in enumerate(series):
        for col,kind in enumerate(types+("core","vault")):
            commands.append(f'item replace entity @s inventory.{9*row+col} with '+hardware(kind,style))
        commands.append(f'item replace entity @s inventory.{9*row+8} with minecraft:'+('iron_ingot 18','shears','coal_block 4')[row])
    commands+=['tellraw @s {"text":"Машинный цех  ·  ПКМ по прибору. В девятом слоте есть путеводитель.","color":"gold"}',
               'tellraw @s {"text":"За дверью у станков — три стенда. По бокам — площадки для сборки.","color":"aqua"}']
    return commands


def generate(directory, player, layout='workshop'):
    global identity
    identity=','.join(map(str,struct.unpack('>iiii',uuid.UUID(player).bytes)))
    directory.mkdir(parents=True,exist_ok=False)
    commands.clear()
    if layout=='workshop':
        room()
        gallery()
        welcome=kit()
    else:
        import frontier
        import ranges
        industrial=layout=='create'
        frontier.build(complete=True,industrial=industrial)
        welcome=ranges.fieldpack(industrial)

    def emit(path, body):
        file=directory/path
        file.parent.mkdir(parents=True,exist_ok=True)
        if isinstance(body,dict):
            body=json.dumps(body,ensure_ascii=False)
        file.write_text(body+'\n',encoding='utf-8')
    for folder in ('site','first-kit'):
        emit(folder+'/pack.mcmeta',{'pack':{'pack_format':48,'description':'FrostBases local workshop '+folder}})
    emit('site/data/site/function/assemble.mcfunction','\n'.join(commands))
    emit('first-kit/data/minecraft/tags/function/tick.json',{'values':['playground:tick']})
    emit('first-kit/data/playground/function/tick.mcfunction',
         'execute as @a[tag=!frostbases_playground] at @s run function playground:welcome')
    emit('first-kit/data/playground/function/welcome.mcfunction','\n'.join(welcome))
    print('Workshop fixture',len(commands),'commands')


if __name__=='__main__':
    import argparse
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('new_output_directory',type=Path)
    parser.add_argument('test_player_uuid')
    parser.add_argument('--layout',choices=('workshop','range','create'),default='workshop',
                        help='Legacy workshop, three shelters, or the same with a Create / New Age rig')
    options=parser.parse_args()
    # Both layout modules import the workshop command buffer. Always use that same instance.
    from workshop import generate as generate_packs
    generate_packs(options.new_output_directory,options.test_player_uuid,options.layout)
