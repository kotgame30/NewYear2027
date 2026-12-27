"""The outpost is a throwaway workshop wing. All coordinates are local to the synthetic flat save."""
import workshop
from frontier import device
from ranges import put, fill, cable, N,B,I, note, road, pine

def station(x,y,z,kind,finish=N,face='north',line=0,mode=0,stock=0,seconds=2,**more):
    fields=dict(line=line,mode=mode,stock=stock,on="1b",t=seconds,**more)
    data="post:{"+",".join(k+":"+str(v) for k,v in fields.items())+"}"
    device(x,y,z,kind,finish,face,extra=data)

def shed(x,z,X,Z):
    fill(x-1,59,z-1,X+1,60,Z+1,'polished_tuff')
    fill(x,61,z,X,69,Z,'air')
    fill(x,60,z,X,60,Z,'spruce_planks')
    for col in (x,X):
        for row in (z,Z):
            fill(col,61,row,col,66,row,'stripped_spruce_log')
            put(col,61,row,'polished_andesite')
    for col in (x,X):
        fill(col,65,z,col,65,Z,'dark_oak_log[axis=z]')
    for row in (z,Z):
        fill(x,65,row,X,65,row,'stripped_spruce_log[axis=x]')
        for col in (x+1,X-1):
            put(col,64,row,'lantern[hanging=true]')
    for i in range(3):
        fill(x-1+i,66+i,z-1,X+1-i,66+i,Z+1,'deepslate_tile_slab')
        fill(x+i,66+i,z,X-i,66+i,Z,'spruce_planks')
    fill(x+2,69,z,X-2,69,Z,'snow')
    for i in range(x+2,X-1,4):
        fill(i,65,z+2,i,65,Z-1,'stripped_spruce_log[axis=z]')
        put(i,64,z+2,'lantern[hanging=true]')

def arena():
    shed(139,41,160,54)
    fill(139,61,44,139,64,53,'spruce_planks')
    fill(160,61,44,160,64,53,'spruce_planks')
    fill(140,61,52,159,64,52,'dark_oak_planks')
    fill(140,61,51,149,61,51,'stone_bricks')
    for x in (140,144,148,152,156,159):
        fill(x,61,52,x,64,52,'stripped_spruce_log')
        put(x,64,51,'soul_wall_torch[facing=north]')
    fill(151,60,43,151,60,50,'chiseled_tuff_bricks')
    fill(155,60,43,157,60,50,'polished_tuff')
    for x in (154,158):
        fill(x,61,44,x,63,51,'stone_bricks')
        fill(x,62,45,x,62,49,'glass')
        fill(x,64,44,x,64,51,'dark_oak_slab')
    for z in (44,48,50):
        put(156,60,z,'chiseled_tuff_bricks')
    station(151,61,46,'snare',B,mode=3,stock=2)
    station(156,62,51,'sentry',I,mode=3,stock=4)
    for x in range(143,157):cable(x,60,51)
    for x in (145,156):cable(x,61,51)
    device(143,61,51,'battery',N,'north',422000)
    station(145,62,51,'sequencer',N,mode=2)
    for x in (144,146):
        put(x,62,51,'lever[face=wall,facing=north]')
    put(145,61,50,'stone_bricks')
    put(145,62,50,'redstone_wire')
    # Keep both input handles visible from the path.
    fill(142,61,49,145,61,49,'stripped_spruce_log[axis=x]')
    put(142,62,49,'redstone_lamp')
    for x in range(143,146):put(x,62,49,'redstone_wire')
    # A separate, deliberately low cell. The upper spur is shed, the side lamp stays on.
    device(140,62,46,'cell',B,'north',2900)
    cable(140,61,46)
    cable(140,61,47)
    cable(141,61,47)
    station(141,62,47,'sequencer',B,mode=7)
    device(141,62,46,'distributor',B)
    cable(141,63,46)
    device(142,63,46,'lamp',B,'east')
    device(142,62,46,'lamp',B,'east')
    fill(140,60,46,142,60,47,'polished_tuff')
    fill(141,61,46,142,61,46,'polished_deepslate')
    note(141,64,51,['02  РЕЗЕРВ','заряд мал','снят верх'],'north','white')
    note(145,64,51,['ДВА РЫЧАГА','И · ИЛИ','таймер'],'north','white')
    note(151,64,51,['ПЕТЛЯ','манекен','нить'],'north','white')
    note(156,63,51,['ЗАХВАТ','манекен','снежки'],'north','white')
    road(139,37,158,40)
    for x in (142,150,156):
        road(x-1,39,x+1,41)
    # The road itself is the control. Two physical plates, one ordinary lamp and
    # a visible spread of dust. Inputs approach the relay from opposite sides.
    fill(143,60,37,149,60,42,'polished_tuff')
    fill(143,61,37,149,64,41,'air')
    for x in (143,149):
        fill(x,61,40,x,64,40,'stripped_spruce_log')
        put(x,61,40,'polished_andesite')
    fill(143,64,40,149,64,40,'stripped_dark_oak_log[axis=x]')
    fill(143,65,40,149,65,40,'deepslate_tile_slab')
    for x in (144,148):
        put(x,63,40,'lantern[hanging=true]')
        put(x,60,38,'chiseled_tuff_bricks')
        put(x,61,38,'stone_pressure_plate')
        for z in range(39,42):put(x,61,z,'redstone_wire')
    for x in (145,147):put(x,61,41,'redstone_wire')
    fill(145,60,38,147,60,38,'spruce_planks')
    note(149,63,39,['А  ·  ВХОД','Идите к Б','Вдоль плит'],'north','white')
    note(143,63,39,['Б  ·  ВЫХОД','Обратно','без огня'],'north','white')
    note(146,64,39,['ПРОХОДНАЯ','А   →   Б','Часы меняют','направление'],'north')
    cable(146,60,41)
    cable(146,60,42)
    device(146,61,42,'battery',N,'north',422000)
    station(146,61,41,'sequencer',N,mode=9,zone='"Проходная"')
    for z in (39,40):put(146,60,z,'redstone_lamp')
    put(146,61,39,'redstone_wire')
    put(146,61,40,'redstone_wire')
    put(145,61,42,'barrel[facing=up]{Items:[{Slot:0b,id:"minecraft:clock",count:1},{Slot:1b,id:"frostbases:bell",count:1},{Slot:2b,id:"minecraft:redstone",count:12}]}')

def honeyworks():
    # The pump, item drain and crank are unmodified Create blocks. Nothing primes the pipe.
    put(103,64,51,'air')
    put(103,63,51,'create:mechanical_pump[facing=down]')
    put(103,64,51,'create:item_drain')
    put(104,62,51,'waxed_cut_copper')
    put(104,63,51,'create:cogwheel[axis=y]')
    put(104,64,51,'create:hand_crank[facing=up]')
    put(105,62,51,'barrel[facing=north]{Items:[{Slot:0b,id:"create:honey_bucket",count:1},{Slot:1b,id:"minecraft:bucket",count:1},{Slot:2b,id:"create:wrench",count:1}]}')
    put(102,64,51,'dark_oak_planks')
    put(105,63,51,'dark_oak_planks')
    note(102,64,50,['ЯНТАРЬ','1. Мёд в слив','2. Вход колбы','3. Крутите'],'north','white')
    note(105,63,50,['ПОДАЧА','ведро в бочке','смена режима','снимет взвод'],'north')


def stillroom():
    shed(93,41,113,54)
    road(92,37,120,40)
    for x in (93,113):
        fill(x,61,44,x,64,53,'bricks')
        fill(x,62,46,x,63,51,'light_blue_stained_glass')
    fill(94,61,52,112,64,52,'dark_oak_planks')
    fill(94,61,51,112,61,51,'polished_granite')
    for x in (96,101,106,111):
        fill(x,61,52,x,64,52,'stripped_spruce_log')
        put(x,64,51,'lantern[hanging=true]')
    for x in range(97,111):cable(x,60,51)
    device(97,61,51,'battery',N,'north',422000)
    for x,s,title,flavour in [(99,N,'ИНЕЙ','замедление'),(103,B,'ЯНТАРЬ','мёд'),(107,I,'ПЕЛЕНА','ночное зрение'),(110,N,'ХРУПКОСТЬ','слабость')]:
        cable(x,61,51)
        station(x,62,51,'diffuser',s)
        note(x,64,51,[title,flavour,'пустая рука','выпуск / стоп'],'north','white')
    for x in (95,96,98):
        put(x,62,51,'brewing_stand' if x!=96 else 'water_cauldron[level=3]')
    fill(101,61,45,101,64,50,'stone_bricks')
    fill(101,62,45,101,63,50,'light_blue_stained_glass')
    fill(97,61,45,97,64,50,'stone_bricks')
    fill(97,62,45,97,63,50,'light_blue_stained_glass')
    for x in (98,100):
        fill(x,61,47,x,63,47,'stone_bricks')
    put(99,63,47,'stone_bricks')
    put(99,61,47,'spruce_door[half=lower,facing=north]')
    put(99,62,47,'spruce_door[half=upper,facing=north]')
    put(99,60,46,'chiseled_tuff_bricks')
    note(100,62,46,['03  КОЛБА','закройте','дверь за','собой'],'north','white')
    # Supply bar, only in the synthetic world.
    potions=['slowness','night_vision','weakness']
    vials=['{Slot:'+str(3*i+j)+'b,id:"minecraft:potion",count:1,components:{"minecraft:potion_contents":{potion:"minecraft:'+v+'"}}}' for i,v in enumerate(potions) for j in range(3)]
    vials.append('{Slot:10b,id:"minecraft:honey_bottle",count:12}')
    put(95,61,49,'barrel[facing=up]{Items:['+','.join(vials)+']}')
    put(95,61,48,'crafting_table')
    fill(94,61,50,96,61,50,'spruce_trapdoor[half=top]')
    put(94,62,50,'potted_fern')
    put(96,62,50,'candle[candles=3,lit=true]')
    for z in (44,48,50):put(112,61,z,'azalea')

def evacuation():
    shed(70,41,89,54)
    road(71,37,93,40)
    for x in (70,89):
        fill(x,61,44,x,64,53,'deepslate_bricks')
        fill(x,62,46,x,63,51,'iron_bars')
    fill(71,61,51,88,64,51,'waxed_oxidized_cut_copper')
    for x in (72,75,80,85,88):
        fill(x,61,51,x,64,51,'polished_tuff')
        put(x,64,50,'soul_wall_torch[facing=north]')
    for x in range(73,80):cable(x,60,51)
    device(73,61,51,'battery',N,'north',422000)
    device(76,61,51,'lock',N,extra='door:{reverse:1b}')
    cable(77,61,51)
    station(77,62,51,'escape')
    device(78,62,51,'distributor',N)
    cable(78,62,52)
    cable(78,61,52)
    cable(78,60,52)
    device(78,63,51,'lamp',I,'up')
    device(79,62,51,'lamp',N,'east')
    note(77,64,50,['04  ВЫХОД','рычаг у двери','сбросит верх','↓'],'north','white')
    note(79,64,50,['РЕЗЕРВ','верните ток','на щитке'],'north')
    # A clock indexes the stop on the installed door. Keep practice kits
    # outside the opening so the player can lay out a second threshold.
    put(74,61,50,'barrel[facing=north]{Items:[{Slot:0b,id:"minecraft:clock",count:1},{Slot:1b,id:"frostbases:lock",count:1},{Slot:2b,id:"frostbases:hatch",count:1},{Slot:3b,id:"frostbases:shutter",count:1},{Slot:4b,id:"frostbases:secret",count:1}]}')
    note(74,62,50,['ЧАСЫ','по закрытой','двери','сменят ход'],'north','yellow')
    # A single ordinary dispenser, one water bucket. No new fluid rules.
    fill(83,60,43,88,61,47,'polished_deepslate')
    fill(84,61,44,87,61,46,'air')
    for x in (84,85,86,87):
        for z in (43,47):put(x,61,z,'light_blue_stained_glass')
    put(83,61,45,'dispenser[facing=east]{Items:[{Slot:0b,id:"minecraft:water_bucket",count:1}]}')
    put(83,62,45,'stone_button[face=floor,facing=north]')
    put(83,61,47,'polished_deepslate')
    put(83,62,47,'polished_deepslate')
    note(83,62,48,['БУХТА','два нажатия','наполнить','и слить'],'south','white')
    for x in (82,84,86):
        put(x,61,50,'spruce_planks')
        note(x,62,50,['ПРЕСС','книга автора','+ осколок','аметиста'] if x==82 else ['ДЕРЖИТЕ','оригинал','в руке до','подтверждения'] if x==84 else ['ОТМЕНА','смените слот','или отойдите'],'north','white')
    for x in (73,79):put(x,60,48,'chiseled_tuff_bricks')

def foreman():
    # A two-minute repair at the vacant lot. No ticking commands, forced power
    # or secret switches. The builder's cache is behind a normal electric door.
    fill(28,60,35,34,60,41,'spruce_planks')
    fill(29,61,35,32,64,41,'dark_oak_planks')
    fill(30,61,36,31,63,40,'spruce_planks')
    for z in (35,41):
        fill(32,61,z,32,64,z,'stripped_spruce_log')
        put(32,61,z,'polished_tuff')
    for z in range(35,42):
        put(32,64,z,'dark_oak_log[axis=z]')
    # Keep the southern eave clear of the owner-built roof at the adjoining plot.
    fill(28,65,35,33,65,41,'deepslate_tiles')
    fill(29,66,35,32,66,41,'snow')
    fill(33,64,35,33,64,41,'spruce_slab[type=top]')
    fill(30,66,36,31,66,40,'spruce_slab')
    fill(31,67,36,31,67,40,'dark_oak_trapdoor[half=bottom]')
    for z in (35,41):put(33,63,z,'lantern[hanging=true]')
    for z in (36,40):put(32,63,z,'waxed_oxidized_cut_copper')
    # One missing section, below the dynamo, marked on the ground.
    put(32,60,40,'waxed_cut_copper')
    put(32,61,40,'air')
    device(32,62,40,'crank',N,'east')
    for z in range(36,41):cable(31,60,z)
    for z in (36,40):cable(31,61,z)
    cable(31,62,36)
    cable(32,60,38)
    device(32,62,36,'lamp',N,'east')
    device(32,61,38,'lock',N,'east',skin=2)
    def chest(x,z,rows):
        stack=[]
        for i,(name,count) in enumerate(rows):
            item=name if ':' in name else 'frostbases:'+name
            store=',components:{"minecraft:custom_data":{remaining_fe:70000}}' if name=='battery' else ''
            stack.append('{Slot:'+str(i)+'b,id:"'+item+'",count:'+str(count)+store+'}')
        put(x,61,z,'barrel[facing=east]{Items:['+','.join(stack)+']}')
    chest(32,37,[('cable',1),('minecraft:copper_ingot',2),('minecraft:shears',1),('minecraft:iron_pickaxe',1)])
    chest(31,38,[('core',1),('vault',1),('battery',1),('cable',12),('last_seal',1),('builders_chalk',1),
        ('minecraft:ender_eye',6),('minecraft:iron_ingot',6),('minecraft:emerald',3),
        ('minecraft:spruce_planks',32),('minecraft:bricks',16),('minecraft:glass',12),('minecraft:oak_door',1),
        ('trip',1),('bell',1),('lamp',1),('minecraft:redstone',4),('minecraft:lantern',2)])
    note(33,62,37,['1  ПРОВОД','забери внизу','поставь','над медью'],'east','white')
    note(33,62,39,['2  ДИНАМО','8 секунд','держи ПКМ','без предмета'],'east','white')
    note(33,63,38,['БУДКА МАСТЕРА','3  Открой дверь','бочка внутри','первый дом'],'east')
    note(33,61,36,['Нужно время?','Выключи','лампу','над табличкой'],'east','white')
    note(33,61,39,['На участке','сначала ядро','затем сейф','и постройка'],'east','white')
    for x in range(34,40):
        put(x,60,38,'spruce_planks')
    fill(33,60,36,33,60,40,'dark_oak_planks')
    # First registration uses the same full-size anchors as the furnished house.
    for x,z in [(39,51),(36,51),(35,51),(41,48),(42,49)]:
        put(x,60,z,'chiseled_tuff_bricks')
    for x in (40,41):put(x,60,49,'waxed_cut_copper')

def estate():
    # The neighboring work on this lot predates registration. It is never a demolition target.
    fill(27,59,35,59,60,56,'stone')
    fill(27,61,35,59,75,56,'air')
    fill(27,60,35,59,60,56,'grass_block')
    fill(31,60,42,46,60,54,'spruce_planks')
    fill(32,60,43,45,60,53,'polished_tuff')
    fill(39,60,38,41,60,44,'stone_bricks')
    for x in (29,48):
        fill(x,61,42,x,63,42,'stripped_spruce_log')
        put(x,64,42,'lantern')
    for x in (28,55):pine(x,50,8)
    pine(49,36,7)
    foreman()
    road(38,35,71,37)
    for z in range(43,51):
        put(51,61,z,'cobblestone_wall')
    for z in (43,50):put(51,62,z,'lantern')
    fill(51,61,52,53,64,54,'stone_bricks')
    put(51,63,52,'glass')
    for x in (37,45):
        fill(x,61,40,x,62,40,'stripped_spruce_log')
    note(37,62,39,['05  УЧАСТОК','Будка мастера','ремонт →','забери набор'],'north','white')
    note(45,62,39,['ОТМЕНА','до нуля','ПКМ по печати','пустой рукой'],'north','white')
    put(46,61,40,'barrel[facing=up]{Items:[{Slot:0b,id:"minecraft:ender_eye",count:14},{Slot:1b,id:"frostbases:builders_chalk",count:1},{Slot:2b,id:"minecraft:iron_ingot",count:24}]}')

def market():
    # Synthetic adverts belong to fictitious local exhibit roles. There is no global feed.
    fill(58,59,39,68,60,48,'polished_tuff')
    fill(58,61,39,68,71,48,'air')
    fill(59,60,40,67,60,47,'spruce_planks')
    for x in (59,67):
        for z in (40,47):
            fill(x,61,z,x,65,z,'stripped_spruce_log')
    for z in (40,47):fill(59,65,z,67,65,z,'dark_oak_log[axis=x]')
    fill(58,66,39,68,66,48,'deepslate_tile_slab')
    fill(59,66,40,67,66,47,'spruce_planks')
    fill(60,67,41,66,67,46,'snow')
    fill(60,61,47,66,64,47,'spruce_planks')
    for x in (60,66):
        fill(x,61,46,x,64,46,'stripped_dark_oak_log')
        put(x,65,41,'spruce_planks')
        put(x,64,41,'lantern[hanging=true]')
    for x in (61,65):put(x,64,46,'lantern[hanging=true]')
    put(61,61,46,'crafting_table')
    put(65,61,46,'anvil[facing=east]')
    put(66,61,43,'barrel[facing=up]{Items:[{Slot:0b,id:"minecraft:paper",count:48},{Slot:1b,id:"minecraft:experience_bottle",count:16}]}')
    notes='[{author:[I;7,18,123,4],kind:1,body:"Проверю рубежи. Оплата медью.",by:"Мастер",expires:108000L},{author:[I;7,18,123,5],kind:2,body:"Куплю копию плана руин. Встреча у стойки.",by:"",expires:108000L}]'
    station(63,62,46,'notices',N,notices=notes)
    station(60,62,45,'notices',B)
    station(66,62,45,'notices',I)
    note(63,64,46,['06  АРТЕЛЬ','имя на листе','ПКМ по доске'],'north','white')
    for x in (62,64):put(x,61,46,'barrel[facing=north]')
    put(62,62,46,'potted_cornflower')
    put(64,62,46,'candle[candles=2,lit=true]')
    road(62,37,64,40)

def homesteads():
    """Three small networks in the existing furnished bases. Nothing on a timer or command loop."""
    # The scout cabin has a mechanical loop under its raised floor. Even the
    # hand crank at the other end of the room is on a different physical circuit.
    station(25,62,154,'trip',N,'east',zone='"Крыльцо"')
    put(25,62,153,'spruce_planks')
    put(25,63,153,'lantern')
    for x in range(22,26):cable(x,60,156)
    for z in range(154,156):cable(25,60,z)
    cable(25,61,154)
    cable(22,60,155)
    cable(22,61,155)
    cable(22,62,155)
    station(22,62,156,'bell',N,'south',zone='"В сенях"')
    fill(21,63,155,22,63,155,'spruce_slab[type=top]')
    put(21,63,156,'spruce_slab[type=top]')
    put(21,64,156,'potted_fern')
    put(22,64,155,'lantern')
    put(23,62,155,'crafting_table')
    # A quiet, secondary way out. Keep the hot flue to its right.
    fill(28,62,164,31,64,164,'spruce_planks')
    fill(30,62,162,30,63,163,'air')
    device(30,62,164,'secret',N,'south',skin=5,
           extra='door:{lower:"minecraft:spruce_planks",upper:"minecraft:spruce_planks"}')
    fill(29,61,165,31,61,165,'mossy_stone_bricks')
    for x in (29,30,31):put(x,61,166,'stone_brick_stairs[facing=north]')
    put(21,62,155,'barrel[facing=south]{Items:[{Slot:0b,id:"minecraft:map",count:2},{Slot:1b,id:"minecraft:compass",count:1},{Slot:2b,id:"minecraft:shears",count:1}]}')
    # The mountain workshop watches the approach, using its roof solar and rotor
    # circuit. Follow the copper inlay to the instrument bench.
    for z in range(155,170):cable(80,59,z,I)
    for y in range(60,62):cable(80,y,169,I)
    for x in range(74,81):cable(x,59,159,I)
    for y in range(60,62):cable(74,y,159,I)
    put(83,63,159,'polished_andesite')
    for x in range(75,83):put(x,60,159,'chiseled_tuff_bricks')
    # Place the beam at torso height. The upper block stays as a lintel.
    put(74,63,159,'polished_deepslate_slab')
    station(74,62,159,'beam',I,'east',line=2,zone='"Галерея"')
    put(83,62,159,'amethyst_block')
    put(83,61,159,'polished_blackstone')
    for y in range(60,65):cable(80,y,155,I)
    station(80,64,154,'periscope',N,'north',line=2,zone='"Ущелье"',angle=3,pitch=2)
    # A visible timber bridge, a pedestrian dummy and a loaded handcart give the
    # player something concrete to aim at. Both flanks remain traversable.
    for z in range(141,152):
        mid=76+(z-141)//4
        fill(mid-1,60,z,mid+1,60,z,'spruce_planks')
        if z%4==1:
            for x in (mid-2,mid+2):
                fill(x,60,z,x,61,z,'stripped_spruce_log')
                put(x,62,z,'lantern')
    for x in (72,83):
        fill(x,61,144,x,64,144,'stripped_spruce_log')
        put(x,65,144,'snow')
        for z in (142,146):
            fill(x,60,z,x,61,z,'cobblestone_wall')
    for x in (75,76):put(x,61,147,'barrel[facing=up]')
    put(75,62,147,'red_carpet')
    put(76,62,147,'red_carpet')
    for x in (73,82):
        for y in (61,62,63,64):
            r=1 if y<64 else 0
            fill(x-r,y,141-r,x+r,y,141+r,'spruce_leaves[persistent=true]')
        fill(x,61,141,x,63,141,'spruce_log')
        put(x,65,141,'snow')
    workshop.commands.append('summon minecraft:armor_stand 78.45 61 147.45 {NoGravity:1b,ShowArms:1b,Rotation:[-10f,0f],ArmorItems:[{},{},{id:"minecraft:leather_chestplate",count:1},{}]}')
    put(80,63,154,'stone_brick_stairs[facing=south,half=top]')
    for x in (80,81,82):
        cable(x,59,167,I)
        for y in range(60,63):cable(x,y,167,I)
        put(x,61,166,'polished_deepslate')
        put(x,63,167,'dark_oak_planks')
    fill(80,65,166,82,65,166,'stripped_dark_oak_log[axis=x]')
    put(82,64,166,'chain')
    put(81,64,166,'soul_lantern')
    for x in (80,82):put(x,64,167,'chiseled_polished_blackstone')
    station(81,62,166,'patrol',I,line=2,mode=2,zone='"Тихая смена"')
    station(82,62,166,'viewer',I,line=2,zone='"Мастерская"')
    station(80,62,166,'dispatch',I,line=2,zone='"Галерея"')
    for x in (80,81,82):
        put(x,63,166,'dark_oak_slab[type=top]')
    put(80,64,166,'chain')
    put(83,61,165,'barrel[facing=north]{Items:[{Slot:0b,id:"minecraft:copper_ingot",count:8},{Slot:1b,id:"minecraft:redstone",count:8},{Slot:2b,id:"frostbases:moth",count:2},{Slot:3b,id:"minecraft:shears",count:1}]}')
    put(83,62,165,'potted_red_mushroom')
    # Bank room. Two warning sectors, a cold store monitored separately, and
    # two rear circuits: a shed-able lamp and an independent blue pilot.
    for z,line,zone in ((151,1,"Крыльцо"),(162,3,"Внутри")):
        cable(142,60,z,B)
        cable(142,61,z,B)
        station(142,62,z,'trip',B,'west',line=line,zone='"'+zone+'"')
    for x in (142,143,144,145):
        for y in range(60,63):cable(x,y,157,B)
        put(x,61,156,'waxed_cut_copper')
        put(x,63,156,'waxed_cut_copper_slab[type=top]')
    station(142,62,156,'patrol',B,line=1,zone='"Шлюз"')
    station(143,62,156,'horn',B,line=1)
    station(144,62,156,'patrol',N,line=3,mode=2,zone='"Склад"')
    station(145,62,156,'dispatch',N,line=3,zone='"Задняя линия"')
    for x in (142,145):
        put(x,64,156,'chain')
        put(x,65,156,'polished_blackstone')
    for x in (143,144):put(x,64,156,'lantern')
    for x in (146,148):
        put(x,61,156,'polished_deepslate')
        put(x,63,156,'polished_blackstone_slab[type=top]')
    cable(142,63,157,B)
    station(142,63,158,'sentry',B,'south',line=3,mode=3,stock=4,zone='"Калитка"')
    put(143,61,161,'barrel[facing=up]{Items:[{Slot:0b,id:"minecraft:snowball",count:16},{Slot:1b,id:"minecraft:armor_stand",count:4},{Slot:2b,id:"minecraft:string",count:8}]}')
    # Real hardware beside the rear exit. The only bridge is the battery line.
    for z in range(167,173):cable(143,59,z,B)
    for x in range(141,144):cable(x,59,166,B)
    for x in (144,145):cable(x,59,172,B)
    for y in range(60,63):cable(144,y,172,B)
    for y in range(60,63):cable(145,y,172,B)
    device(144,62,171,'distributor',B)
    station(145,62,171,'escape',B,line=3,zone='"Технический"')
    device(144,63,171,'lamp',B,'up')
    device(145,63,172,'lamp',N,'up')
    fill(144,64,172,145,64,172,'polished_deepslate_slab')
    for x in (144,145):put(x,61,171,'polished_deepslate')
    note(145,64,170,["ОТСЕЧКА","слева дверь","щиток справа"],'north','white')

def outpost():
    import night_post
    homesteads()
    night_post.depot()
    market()
    estate()
    evacuation()
    stillroom()
    arena()
    x,z,X,Z=120,41,134,54
    shed(x,z,X,Z)
    fill(120,61,44,120,64,53,'stone_bricks')
    fill(134,61,44,134,64,53,'stone_bricks')
    fill(121,61,51,129,64,51,'dark_oak_planks')
    fill(121,63,51,129,63,51,'stripped_dark_oak_log[axis=x]')
    fill(121,61,54,133,64,54,'spruce_planks')
    fill(123,62,54,128,63,54,'glass')
    fill(122,61,50,128,61,50,'polished_deepslate')
    fill(121,64,50,129,64,50,'stripped_spruce_log[axis=x]')
    for i in (122,125,129): put(i,63,50,'lantern[hanging=true]')
    for a in range(121,129):cable(a,60,50)
    for a in range(47,51):cable(121,60,a)
    for a in (122,126):cable(a,61,50)
    for a in (124,128):
        cable(a,61,50)
        cable(a,62,50)
    device(121,61,50,'battery',N,'north',422000)
    cable(121,61,47)
    station(121,62,47,'beam',N,'east',zone='"У ворот"')
    fill(132,61,47,132,64,47,'polished_andesite')
    put(132,62,47,'amethyst_block')
    for i in range(122,132):
        put(i,60,47,'chiseled_tuff_bricks' if i%2 else 'polished_tuff')
    station(122,62,50,'geophone',I)
    station(124,63,50,'horn',B)
    for y in range(60,64):cable(123,y,51)
    station(123,63,50,'dispatch',I,zone='"Караул"')
    cable(125,61,50)
    station(125,62,50,'viewer',I)
    for y in range(60,64):cable(120,y,48)
    station(121,63,48,'periscope',N,'east',zone='"У ворот"',pitch=3)
    # Two independent shutters. A sustained side signal steers the lens.
    for z,side,outer in ((47,'north',46),(49,'south',50)):
        put(120,63,z,'glass')
        put(120,62,z,'stripped_spruce_log')
        put(121,64,z,'spruce_slab[type=top]')
        put(121,63,outer,'waxed_oxidized_copper_trapdoor[facing='+side+',half=top,open=false]')
        station(121,63,z,'trip',N,side,line=6,mode=3,zone='"Ставни"')
    put(121,62,46,'stripped_spruce_log')
    put(121,61,46,'polished_tuff')
    put(121,64,46,'stripped_spruce_log')
    note(121,62,49,['СТАВНИ','ПКМ по люку','режим «Входы»'],'east','white')
    station(126,62,50,'patrol',N,zone='"Главный вход"')
    station(128,63,50,'watch',N,mode=1)
    device(127,62,50,'call',I)
    fill(129,61,50,129,64,50,'stripped_spruce_log')
    fill(131,61,50,133,64,50,'spruce_planks')
    put(130,61,50,'spruce_door[half=lower,facing=north]')
    put(130,62,50,'spruce_door[half=upper,facing=north]')
    fill(130,63,50,130,64,50,'spruce_planks')
    for y in range(60,65):cable(129,y,50)
    cable(130,64,50)
    station(130,64,49,'lens',B,'north',zone='"Крыльцо"',pitch=2)
    # Keep a solid sill under the two door halves.
    for x in (129,130,131):cable(x,59,50)
    for y in (60,61):cable(131,y,50)
    station(131,62,50,'trip',N,'west',zone='"Крыльцо"')
    station(131,62,51,'bell',B,'south')
    note(130,63,49,['ЗАПАСНОЙ','ВХОД','без питания'],'north','white')
    put(123,62,50,'spruce_planks')
    put(127,63,50,'spruce_planks')
    note(123,62,49,['УДАР ПО СТЕНЕ','шум выдаст','подкоп'],'north')
    note(127,63,49,['КНОПКА','для учений'],'north','white')
    note(126,64,49,['01  КАРАУЛ','ПКМ · журнал','экран →'],'north')
    note(132,63,46,['ОТРАЖАТЕЛЬ','пересеките','световую нить'],'north')
    # A kit wall frees a whole inventory row for handiwork, trades and empty bottles.
    tools=['frostbases:mark','frostbases:moth','minecraft:clock','minecraft:redstone','minecraft:name_tag',
           'minecraft:amethyst_shard','minecraft:lapis_lazuli','minecraft:paper','minecraft:writable_book']
    stock=['frostbases:'+v for v in ('hatch','secret','lock','shutter','remote','battery','bank','turbo','cable')]
    parts=['frostbases:'+v for v in ('trip','bell','beam','sequencer','lens','viewer','dispatch','geophone','sentry')]
    for x,label,kits in ((131,'РАЗВЕДКА',tools),(132,'ДЕТАЛИ',parts),(133,'ПРИВОДЫ',stock)):
        items=[]
        for i,k in enumerate(kits):
            amount=8 if k in ('minecraft:redstone','frostbases:cable','minecraft:paper') else 1
            if k in ('frostbases:mark','frostbases:moth','frostbases:trip'):amount=2
            items.append('{Slot:'+str(i)+'b,id:"'+k+'",count:'+str(amount)+'}')
        put(x,61,44,'barrel[facing=north]{Items:['+','.join(items)+']}')
        put(x,62,44,'stripped_spruce_log[axis=x]')
        note(x,62,43,[label,'↓'],'north','white')
        put(x,63,44,'spruce_slab')
    put(131,64,44,'chain')
    put(133,64,44,'chain')
    put(132,64,44,'lantern[hanging=true]')
    put(132,65,44,'stripped_spruce_log')
    put(131,65,44,'stripped_spruce_log')
    put(133,65,44,'stripped_spruce_log')
    fill(120,61,38,134,60+1,40,'air')
    road(125,37,129,41)
    for i in (117,137):pine(i,41,7)
    for i in range(122,132,2): put(i,60,44,'dark_oak_planks')

def guide(title,link):
    import night_post
    return [
        ["",title("НОЧНАЯ СМЕНА"),
         link("01  Караул","tp @s 126.5 61 44.1 0 2"),
         link("02  Снегомёт","tp @s 146.48 61 46.32 12 3"),
         link("03  Колбы","tp @s 104.48 61 46.32 12 3"),
         link("04  Эвакуация","tp @s 77.5 61 47.32 0 3"),
         link("05  Участок","tp @s 40.5 61 39.95 0 1"),
         link("06  Рынок","tp @s 63.5 61 42.64 0 0"),
         link("07  Зимовье","tp @s 26.5 62 151.36 0 3"),
         link("08  В скале","tp @s 79.5 61 162.28 -20 2"),
         link("09  Бункер","tp @s 141.5 61 153.5 -29 3"),
         link("10  Перегон","tp @s 85.5 61 186.15 0 2"),
         "Дальше — задания"],
        ["",title("ТРИ УБЕЖИЩА"),
         "В зимовье звонок работает даже без тока. В скале ищите эфир в режиме «Свой пост».\n\nВ бункере откройте шлюз, а затем внутреннюю дверь. Сверьте журналы."],
        ["",title("НОЧНОЙ КАРАУЛ"),link("К посту охраны","tp @s 126.5 61 44.1 0 2"),
         "Пройдите до пульта. Откройте журнал.\n\nЗайдите через деревянную дверь. За ней звонок без питания.\n\n",link("Во двор","tp @s 114 61 89 90 2")],
        ["",title("ВЫЗОВ НА ПОСТ"),link("К двери","tp @s 130.4 61 48.4 0 1"),
         "Откройте дверь. За 10 с нажмите «По сигналу» на экране.\n\nНазовите датчик и камеру одинаково биркой.\n",link("К монитору","tp @s 125.5 61 48.08 0 2")],
        ["",title("ДВЕ СТАВНИ"),link("К видеопосту","tp @s 125.5 61 48.08 0 2"),
         "Внизу справа выберите «Входы». Откройте медный люк у объектива и вернитесь к экрану.\n\nКогда открыты оба, камера смотрит прямо."],
        ["",title("ПОТЕРЯННЫЙ ГРУЗ"),link("К стойке","tp @s 131.5 61 41.79 0 7"),
         "Метка — в руку, кирка — в другую. ПКМ. Бросьте кирку.\n\nНа индикаторе Shift + ПКМ до «Метка 1». Держите ПКМ, ищите сигнал."],
        ["",title("ПРОХОДНАЯ"),link("К плитам","tp @s 146.5 61 34.28 0 4"),
         "Пройдите слева направо по двум плитам. Лампа вспыхнет. Обратно — тихо.\n\nРазверните реле часами из бочки за лампой."],
        ["",title("ДВА РЫЧАГА"),link("К схеме и рубежу","tp @s 146.48 61 46.32 12 3"),
         "Включите оба рычага. Шаговое реле можно перенастроить.\n\nМанекен на плите или в каменном проходе покажет, как сработает оборона."],
        ["",title("ЧЕТЫРЕ КОЛБЫ"),link("К варочной стойке","tp @s 104.48 61 46.32 12 3"),
         "В бочке у котла есть зелья. Залейте рукой. ПКМ на рабочей колбе запускает выпуск. Ещё раз — стоп.\n\nЗаденет и своих! За дверью безопаснее."],
        ["",title("ХОД СТВОРКИ"),link("К двери","tp @s 76.9 61 47.39 3 2"),
         "В бочке часы. Наведите их на закрытую дверь. Скроется рычаг?\n\nПКМ сменит ход. Уберите часы и проверьте проход."],
        ["",title("ПОСЛЕДНИЙ ВЫХОД"),link("К рубильнику","tp @s 77.5 61 47.32 0 3"),
         "Откройте дверь и потяните рычаг. Верхняя лампа погаснет. Слева горит резерв.\n\nУ бассейна нажмите на кнопку. Второе нажатие сливает воду."],
        ["",title("БУДКА МАСТЕРА"),link("К будке","tp @s 37.85 61 38.5 90 -2"),
         "Справа провод. Верните его под ручку. Крутите 8 секунд. За дверью набор.\n\nМало тока? Выключите лампу."],
        ["",title("ПЕРВЫЙ ДОМ"),link("К фундаменту","tp @s 40.5 61 41 0 7"),
         "Если дом ещё пуст, закрепите ядро и сейф. Стройте после регистрации.\n\nПечать подключают к батарее сзади или снизу."],
        ["",title("ПОСЛЕДНЯЯ ПЕЧАТЬ"),link("К участку","tp @s 40.5 61 39.95 0 1"),
         "Проверьте смету с оком. Плата сгорит! Пока идёт отсчёт, отмена пустой рукой.\n\nОбщее стройте с мелом во второй руке."],
        ["",title("ОБЪЯВЛЕНИЯ"),link("К стойке заказов","tp @s 63.5 61 42.64 0 0"),
         "Переименуйте бумагу на наковальне. Возьмите её и откройте доску. Подпись по желанию.\n\nТовар и оплату передайте лично. Два объявления для примера."],
        ["",title("ПЕРВЫЙ РУБЕЖ"),"Медь покажет зону. Пыль сменит линию. Бирка даст имя.\n\nНа одном кабеле и номере работают датчик и сирена. Добавьте пульт для журнала и режимов."]
    ] + night_post.guide(title,link)
