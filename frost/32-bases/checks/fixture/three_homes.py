"""One-time layout on a clean, flat snow template, separate from the old workshops.
World coordinates relative to the north square. Only the unsigned, common
building is made by the placement function. The shelter is built in survival
by the private fixture player after registration (see PowerTrial).
No reset loop, target marks, forced chunks, or access to a campaign save.
"""
import json
from pathlib import Path
import workshop
import ranges
from ranges import N,B,I
import frontier
import night_range

X=144
cmd=workshop.commands
shell={}
def put(x,y,z,block):
    ranges.put(X+x,y,z,block)
def fill(x,y,z,a,b,c,block):
    assert x<=a and y<=b and z<=c and (a-x+1)*(b-y+1)*(c-z+1)<=32768
    ranges.fill(X+x,y,z,X+a,b,c,block)
def sign(x,y,z,rows,side='north',color='white'):
    workshop.note(X+x,y,z,rows,side,color)
    # Aiming a tool at a tutorial placard must not open the sign editor.
    assert '{front_text:' in cmd[-1]
    cmd[-1]=cmd[-1].replace('{front_text:', '{is_waxed:1b,front_text:',1)
def crate(x,y,z,goods,side='north'):
    rows=[]
    for i,good in enumerate(goods):
        name,n=good if type(good)==tuple else (good,1)
        if ':' not in name:name='minecraft:'+name
        rows.append('{Slot:'+str(i)+'b,id:"'+name+'",count:'+str(n)+'}')
    put(x,y,z,'barrel[facing='+side+']{Items:['+','.join(rows)+']}')
def kit(x,y,z,t,s=N,face='north',charge=0,**kw):
    frontier.device(X+x,y,z,t,s,face,charge,**kw)
def post(x,y,z,t,s=N,face='north',**kw):
    night_range.station(X+x,y,z,t,s,face,**kw)
    if t in ('sequencer','trip','escape','dispatch'):
        liner('stripped_spruce_log' if x<0 else 'waxed_cut_copper' if t=='sequencer' else 'polished_blackstone_bricks')
def liner(mat):
    assert cmd[-1].startswith('setblock ') and ']{owner:' in cmd[-1]
    cmd[-1]=cmd[-1].replace(']{owner:',',lined=true]{wallPaid:1b,lining:"minecraft:'+mat+'",owner:')
def cable(x,y,z,s=N):
    ranges.cable(X+x,y,z,s)
    if y<60:return
    if x<-10:
        mat=('spruce_planks' if y==60 else 'stripped_spruce_log' if z<=5 else 'dark_oak_planks')
    elif x>8:
        mat=('polished_andesite' if y==60 and 16<=x<=18 else 'smooth_quartz' if y==60 else
             'waxed_cut_copper' if y>=64 or z<9 else 'polished_blackstone_bricks')
    else:
        mat='polished_deepslate' if z<=10 else 'polished_andesite' if x in (-1,0) else 'smooth_stone'
    liner(mat)
def run(x,z,a,c,s=N,y=59):
    assert x==a or z==c
    for i in range(min(x,a),max(x,a)+1):
        for j in range(min(z,c),max(z,c)+1):cable(i,y,j,s)
def riser(x,z,y=61,s=N):
    for k in range(60,y):cable(x,k,z,s)
def place(x,y,z,material,face="north"):
    assert -9<=x<=9 and 8<=z<=22 and 61<=y<=69
    assert (x,y,z) not in shell,(x,y,z,shell.get((x,y,z)),material)
    shell[x,y,z]=(material,face)
def rim(x,y,z,a,c,material):
    fill(x,y,z,a,y,z,material)
    fill(x,y,c,a,y,c,material)
    fill(x,y,z,x,y,c,material)
    fill(a,y,z,a,y,c,material)
def courtyard():
    fill(-37,57,-12,33,59,32,'stone')
    fill(-37,60,-12,33,60,32,'snow_block')
    for x,a in [(-37,-6),(-5,33)]:fill(x,61,-12,a,77,32,'air')
    for x,z,h in ((-10,15,12),(-11,9,10),(-30,-6,9),(9,14,9),(9,21,11),
        (-17,19,12),(21,-4,10),(28,8,11),(27,20,13),(11,-8,7),(6,-9,10),
        (13,-6,11),(-29,-11,8),(-34,3,12),(-8,24,11),(-14,28,8),(3,26,10)):
        ranges.pine(X+x,z,h)
    # The central path leads to all three doors.
    for x,z,a,c in ((-5,-3,4,10),(-24,-2,20,1),(-25,0,-21,4),(14,0,18,4),
                    (28,0,30,31),(6,30,29,32),(5,30,7,37),(18,-1,29,1)):
        fill(x,60,z,a,60,c,'gravel')
        if a-x>c-z:fill(x,60,z+1,a,60,c-1,'coarse_dirt')
        else:fill(x+1,60,z,a-1,60,c,'coarse_dirt')
    for i in range(-20,17,3):put(i,60,0,'spruce_log[axis=x]')
    fill(-2,60,0,1,60,9,'polished_tuff')
    for i in (0,3,6,9):
        fill(-2,60,i,1,60,i,'polished_andesite')
    for x in (-7,6):
        for z in (-3,5):
            # The west glazing occupies this bay. Building a lamp here
            # before its wall dropped it into the player's empty hand.
            if (x,z)==(6,5):continue
            put(x,61,z,'polished_blackstone')
            fill(x,62,z,x,63,z,'spruce_fence')
            put(x,64,z,'lantern')
    for x,z in ((7,2),(-9,2),(-31,5),(-15,1),(24,2),(27,17),(24,29),(12,29)):
        fill(x,61,z,x,62,z,'stripped_spruce_log')
        put(x,63,z,'lantern')
    for x,rows in ((-9,['Укрытие','полевой связи','за елями','→']), (7,['Лаборатория','и пасека','←','за трубами'])):
        sign(x,62,1,rows,color='yellow')
    for z in (5,8):
        fill(-8,61,z,-8,62,z,'tuff_bricks')
        put(-8,63,z,'snow')
    # Let players read all three destinations without a book or a command.
    for x,label,way in ((-4,'Книжная лавка','Вправо →'),(3,'Лаборатория','← Влево')):
        put(x,61,3,'polished_tuff')
        put(x,62,3,'spruce_fence')
        put(x,63,3,'lantern')
        sign(x,62,2,[label,way,'','Прямо • Бункер'],color='yellow')
    # A free working surface off the path. Only ordinary recipe outputs.
    fill(-16,61,3,-10,66,8,'air')
    fill(-16,60,3,-10,60,8,'polished_tuff')
    fill(-15,60,4,-11,60,7,'spruce_planks')
    fill(-16,61,8,-10,61,8,'stripped_spruce_log[axis=x]')
    for x in (-16,-10):
        fill(x,61,8,x,64,8,'spruce_log')
        put(x,65,8,'lantern')
    fill(-15,64,8,-11,64,8,'stripped_dark_oak_log[axis=x]')
    fill(-15,64,7,-11,64,7,'waxed_cut_copper_slab')
    put(-13,61,8,'barrel[facing=north]')
    put(-12,61,8,'crafting_table')
    put(-14,61,8,'anvil[facing=east]')
    put(-13,62,8,'chiseled_tuff_bricks')
    put(-15,62,8,'spruce_planks')
    sign(-15,62,7,['Спрячь кабель','Возьми ключ','Выбери блок','из рюкзака'],color='white')
    sign(-13,62,7,['Попробуй сам','В бочке детали','Поставь динамо','провод и лампу'],color='yellow')
    for x in (-15,-11):put(x,63,8,'lantern[hanging=true]')
    # A short approach to the observation ridge, outside the registered volume.
    fill(-4,60,-10,3,60,-4,'polished_tuff')
    for j in range(3):
        fill(-3,61,-10,2,61+j,-5-j,'stone_bricks')
        fill(-3,61+j,-5-j,2,61+j,-5-j,'stone_brick_stairs[facing=north]')
    fill(-3,63,-10,2,63,-8,'spruce_planks')
    for x in (-3,2):
        fill(x,64,-10,x,64,-8,'spruce_fence')
        put(x,65,-8,'lantern')
    fill(-2,64,-10,1,64,-10,'spruce_fence')
    for x in (-4,3):
        fill(x,61,-5,x,62,-5,'stripped_spruce_log')
        put(x,63,-5,'lantern')
    sign(3,62,-4,["При обвале","отойди сюда","↑","Обзорная"],"south","yellow")

def build_bay():
    # A quiet place to take a diagram apart and wire it differently.
    # No controller, assigned channel, quest or automatic refills.
    def box(x,title,contents):
        assert len(contents)<=27
        named=[(k if ':' in k or not k.startswith('@') else 'frostbases:'+k[1:],qty)
              for k,qty in ((row if isinstance(row,tuple) else (row,1)) for row in contents)]
        crate(x,61,37,named,'south')
        put(x,62,37,'spruce_planks')
        sign(x,62,38,title,'south','white')
    fill(4,59,35,32,59,53,'stone')
    fill(4,60,35,32,60,53,'polished_tuff')
    fill(5,60,36,31,60,52,'smooth_stone')
    fill(5,60,33,7,60,41,'coarse_dirt')
    # A copper overhang is separate from the open work floor.
    for x in (9,14,19,24,29):
        fill(x,61,36,x,65,36,'stripped_spruce_log')
        fill(x,61,40,x,64,40,'spruce_log')
        fill(x,64,36,x,64,40,'spruce_log[axis=z]')
        put(x,65,40,'lantern')
    fill(9,65,36,29,65,39,'oxidized_cut_copper')
    for x in (11,16,21,26):put(x,64,39,'lantern[hanging=true]')
    fill(9,66,36,29,66,39,'snow_block')
    fill(9,65,35,29,65,35,'waxed_cut_copper_stairs[facing=south]')
    fill(9,63,37,29,63,37,'stripped_dark_oak_log[axis=x]')
    fill(9,61,37,29,62,37,'dark_oak_planks')
    box(11,['КЛАДКА','Для проводов','и ниш',''],[
        ('spruce_planks',64),('stone_bricks',64),('polished_tuff',64),('glass',32),
        ('waxed_cut_copper',16),('stripped_spruce_log',16),('bookshelf',20),('cobblestone',32),
        ('redstone',32),('repeater',8),('lever',8),('stone_pressure_plate',6),('comparator',4),
        'iron_axe','iron_pickaxe','iron_shovel','crafting_table','@spanner','@tester','@cutters',('@masonry',16),('@concrete',16),('@steel',16),('@composite',8)])
    box(13,['ТОК','Кабель','и приборы',''],[
        '@crank','@generator','@solar','@wind','@cell','@battery','@inlet','@charger',
        ('@cable',48),('@lamp',12),('@meter',3),('@distributor',2),('coal',32),
        '@pack','@pack','@pack','@pack','@drill','@fabricator'])
    box(16,['ПРОХОД','В настройках','ищи «Петли»',''],[
        '@lock','@shutter','@hatch','@secret','@remote','@bell','@trip','@call',
        'feather','item_frame','spruce_door','spruce_trapdoor','@pass','@pass','@escape','@sequencer','@lock_probe'])
    box(18,['ДОЗОР','Передатчик','и радиомодули',''],[
        '@patrol','@viewer','@dispatch','@watch','@beam','@geophone','@horn','@periscope','@lens',
        '@lens','@sentry','@snare','@moth','@notices','@finder','@aerial','@aerial',('@radio',6),
        ('snowball',16),('string',16),('paper',24),'@mark','@mark'])
    box(21,['ВОДА','Труба сверху','Выход к чаше',''],[
        '@sluice','@booster','@booster','@cistern','@cistern','@diffuser',
        ('@mist_dose',8),('@resin_dose',8),('@frost_dose',8),
        'water_bucket','water_bucket',('bucket',3),'create:mechanical_pump',
        ('create:fluid_pipe',24),('create:shaft',12),'create:hand_crank','create:wrench',
        'create:cogwheel','create:large_cogwheel','create:item_drain','create:fluid_tank'])
    box(23,['ЦЕХ','К станку','и прессу',''],[
        ('iron_ingot',32),('copper_ingot',32),('redstone',32),('gold_nugget',16),('amethyst_shard',16),
        ('brick',24),('glass',16),('create:copper_sheet',16),('create:brass_sheet',12),
        ('@winding',12),('@board',8),('@optic',8),('@servo',4),('@driver',4),
        ('@substrate',12),'@shredder','writable_book','@repair_kit','@repair_kit',
        ('hopper',6),('create:chute',6),('barrel',6),('chest',6)])
    put(26,61,37,'crafting_table')
    put(28,61,37,'stonecutter[facing=south]')
    put(25,61,37,'anvil[facing=east]')
    sign(27,62,38,['ВЕРСТАК','Рецепты','деталей','в поиске'],'south','yellow')
    # Three mount samples, away from the free building wall.
    # All are deliberately unpowered; their brackets respond to the supporting block.
    fill(23,61,46,23,64,46,'stripped_spruce_log')
    post(23,62,45,'lens',N,'north')
    post(26,61,45,'lens',B,'north')
    fill(30,61,45,30,64,45,'stripped_spruce_log')
    put(29,64,45,'stripped_spruce_log[axis=x]')
    post(29,63,45,'lens',I,'north')
    # A finite working sample: bare, wood, stone, steel in the same live line.
    # This is outside the registered bunker and safe to take apart.
    kit(10,61,46,'cell',N,'north',charge=72000)
    ranges.cable(X+11,61,46,N)
    for x,mat in ((12,'minecraft:spruce_planks'),(13,'minecraft:stone_bricks'),(14,'frostbases:steel')):
        ranges.cable(X+x,61,46,N)
        cmd[-1]=cmd[-1].replace(']{owner:',',lined=true]{wallPaid:1b,lining:"'+mat+'",owner:')
    kit(15,61,46,'lamp',N,'east')
    put(12,61,47,'polished_tuff')
    sign(12,62,47,['Кабельная линия','Голый · дерево','Камень · сталь','Ключ: стойкость'],'north','yellow')
    # One real wall with a 2x2 opening. No installed mechanisms or reserved space.
    for x in (4,32):
        for z in (36,44,52):
            fill(x,61,z,x,62,z,'spruce_fence')
            put(x,63,z,'lantern')
    for x in range(10,31,5):
        for z in range(42,53,5):
            put(x,60,z,'chiseled_tuff_bricks')
    for x,a in [(9,13),(16,19)]:
        fill(x,61,49,a,63,49,'stone_bricks')
        fill(x,61,48,x,63,48,'polished_tuff')
        fill(x,64,48,x,64,49,'spruce_slab')
    fill(9,63,49,19,63,49,'stripped_spruce_log[axis=x]')
    fill(9,64,49,19,64,49,'dark_oak_slab')
    fill(14,60,49,15,60,49,'waxed_cut_copper')
    sign(12,62,48,['Проём 2 × 2','Шлюз','из бочки','или свой'],'north','yellow')
    sign(9,62,41,['СВОЙ ПРОЕКТ','Здесь можно','всё разобрать','и собрать'],'south','yellow')
    put(24,62,29,'stripped_spruce_log')
    sign(24,62,30,['МОНТАЖ','и детали →','За углом','под навесом'],'south','yellow')
    sign(24,62,28,['МОНТАЖ','Своя схема','↓ Под навесом','за пасекой'],'north','yellow')
    for x,z,h in ((-6,32,10),(0,40,9),(1,47,13),(7,56,11),(18,58,14),(33,56,9),(36,43,12)):
        ranges.pine(X+x,z,h)

def skyline():
    # The test terrain is a snowy flat world. A low tree line keeps each building readable.
    for x,z,h in ((-26,-13,13),(-17,-18,11),(-8,-18,14),(2,-19,10),(11,-21,14),(23,-17,9),(35,-14,12),
                  (-38,-5,9),(-40,10,12),(-33,23,11),(-25,31,14),(-16,37,10),
                  (37,-2,10),(39,10,13),(34,21,10),(37,30,12)):
        ranges.pine(X+x,z,h)
    for x,z,a,c in ((-40,-22,-12,-15),(-9,-25,19,-18),(16,-23,41,-16),(-47,-9,-39,19),
                     (-36,25,-25,34),(-25,32,-13,43),(38,13,45,38),(34,34,43,40)):
        for dy in range(4):
            fill(x+dy,61+dy,z+dy,a-dy,61+dy,c-dy,'snow_block')
    for x,z,h in ((-27,-21,10),(-23,-20,12),(-11,-22,11),(6,-21,12),(30,-21,10),(-43,2,12),
                  (41,21,10),(-31,29,12)):
        # Trunks run down into the snow bank.
        ranges.pine(X+x,z,h+3)

def bunker():
    # Utility gallery under the tiled floor is pre-existing and shared.
    # Keep branches and snow layers out of the signed survival footprint.
    fill(-7,61,9,7,72,20,'air')
    fill(-8,59,9,7,60,21,'polished_deepslate')
    fill(-6,60,11,6,60,19,'smooth_stone')
    fill(-1,60,10,0,60,19,'polished_andesite')
    for z in (10,12,14,17,19):run(-6,z,6,z)
    run(-6,10,-6,19)
    for x,z in ((0,10),(0,14),(1,10),(-5,17),(-1,18),(-4,12),(5,12),(-6,14),
                (-4,14),(3,12),(3,17),(-6,19),(5,19),(0,19),(-3,10)):
        riser(x,z)
    run(-1,17,-1,18)
    # Two accessible inspection tiles above the buried network.
    # Their only extra purpose is to teach the owner the physical joint.
    for x in (3,4):
        cable(x,60,19)
        cmd[-1]=cmd[-1].replace('minecraft:smooth_stone','minecraft:polished_andesite')
    for x,z in ((-2,17),(-2,14),(4,14),(-5,10),(3,10)):
        put(x,60,z,'light_blue_stained_glass')
    # The strip lighting, signposts and service risers under the floor
    # are part of the old yard. Do not leave hanging lanterns after collapse.
    for x,z in ((-5,18),(5,18),(-4,15),(3,15),(0,12),(4,11),(-5,11)):
        put(x,60,z,'sea_lantern')
    for x in (-6,-3,3,6):fill(x,61,20,x,63,20,'chiseled_tuff_bricks')
    for x in (-6,5):
        fill(x,61,8,x,62,8,'polished_tuff')
        put(x,63,8,'lantern')
    fill(6,61,11,6,62,11,'chiseled_tuff_bricks')
    # Burst seams run up over the two pressure doors.
    for y in range(61,66):
        for x in range(-7,8):
            for z in range(10,21):
                if z not in (10,20) and x not in (-7,7):continue
                if z==20 and x in (-6,-3,3,6) and y<=63:continue
                if z==10:
                    if y<63 and x in (-1,0):continue
                    if x==1 and y==61:continue
                    if x==-3 and y<64:continue
                pier=x in (-7,-6,-2,1,5,7) if z in (10,20) else z in (10,11,14,17,19,20)
                mat='polished_deepslate' if y==61 or y==65 else 'stone_bricks'
                if pier:mat='@concrete' if y<65 else 'polished_deepslate'
                elif y in (62,63):mat='@armour_glass'
                if y==64:mat='oxidized_cut_copper' if not pier else 'polished_tuff'
                if z==10 and x in (-1,0) and y==63:mat='yellow_concrete'
                place(x,y,z,mat)
    for x in (-6,5):
        for y in range(61,65):
            place(x,y,9,'@steel' if y in (61,63) else 'chiseled_tuff_bricks')
        place(x,65,9,'polished_deepslate')
    for x in (-2,1):
        for y in range(61,65):
            place(x,y,9,'yellow_concrete' if y==63 else 'polished_deepslate')
        place(x,65,9,'deepslate_bricks')
        for z in (11,12,13,14):
            for y in range(61,65):
                place(x,y,z,'@armour_glass' if y in (62,63) and z!=14 else '@masonry')
    for y in range(61,65):
        place(-1,y,14,'@steel' if y<63 else 'polished_deepslate')
        if y>=63:place(0,y,14,'polished_deepslate')
    # Daylight shares the actual cable with the reserve and the stove.
    riser(-6,12)
    for y in range(61,66):place(-6,y,12,'@cable_standard')
    # Flat, heavy double band, with a lowered central cap.
    for y in (66,67):
        for z in range(9 if y==66 else 11,21 if y==66 else 20):
            for x in range(-7 if y==66 else -5,8 if y==66 else 6):
                if y==67 and -4<x<4 and 11<z<19:continue
                mat='polished_deepslate' if y==66 else 'polished_tuff'
                if y==66 and z!=9 and x in (-4,0,4):mat='@armour_glass'
                if y==66 and x==-6 and z in (12,13):mat='@cable_standard'
                if y==66 and z==9 and x in (-7,7):continue
                if y==66 and z==9 and x not in (-6,-2,1,5):continue
                place(x,y,z,mat)
    for z in (12,13):place(-6,67,z,'@solar_standard')
    # Compressed front lintel above the blast door, skylights, vent caps.
    for x in (-5,-4,-3,-1,0,2,3,4):
        place(x,66,9,'oxidized_cut_copper' if x in (-1,0) else 'deepslate_bricks')
    for x in (-6,5):
        place(x,67,9,'lantern')
    for j in (0,1):
        for y in range(67,69+j):
            place(-3+2*j,y,18,'stone_bricks' if y==67 else 'polished_deepslate')
    # One physical circuit. A charged battery carries the alarm if the fuel runs out.
    place(0,61,10,'@shutter_standard')
    place(0,61,14,'@lock_standard')
    place(1,61,10,'@trip_standard','west')
    place(-3,61,10,'@cable_standard')
    place(-3,62,10,'@cable_standard')
    place(-3,63,10,'@cable_standard')
    place(-3,63,9,'@horn_standard')
    place(-6,61,19,'@battery_standard')
    place(-3,61,17,'@generator_standard')
    # The motor and meter use rear sockets. The floor alone cannot feed them.
    for x in (-3,-2,-1):place(x,61,18,'@cable_standard')
    place(-1,61,17,'@meter_standard')
    place(-5,61,17,'@lamp_standard','up')
    place(-4,61,12,'@lamp_standard','up')
    place(-6,61,14,'@patrol_standard','south')
    place(-4,61,14,'@cable_standard')
    place(-4,62,14,'@viewer_standard','south')
    place(3,61,12,'@lamp_standard','up')
    place(5,61,12,'@last_seal_standard','south')
    place(5,61,19,'@lamp_standard','up')
    place(0,61,19,'@cable_standard')
    place(0,62,19,'@cable_standard')
    place(0,63,19,'@lens_standard')
    # Rug goes only where it will not block a gate or hide the live contact.
    for x in (-5,-4,-3,-2,2,3,4,5):place(x,61,16,'blue_carpet')
    for z in (11,14,17):
        for x in (-7,7):place(x,67,z,'lantern')

def mill():
    # An open machine bay opposite the laboratory. The two sides are one
    # ordinary FE circuit. The New Age motor actually turns the press and mixer.
    fill(9,58,-12,31,60,-2,'polished_tuff')
    fill(9,61,-12,31,76,-2,'air')
    fill(10,60,-11,30,60,-3,'smooth_stone')
    fill(10,61,-11,20,61,-5,'polished_andesite')
    fill(11,61,-10,19,61,-6,'andesite')
    for x in range(10,21):put(x,61,-4,'polished_andesite_stairs[facing=north]')
    for z in range(-10,-4):put(21,61,z,'polished_andesite_stairs[facing=west]')
    for x in range(12,21):
        for z in (-3,-2):put(x,60,z,'gravel')
    for x in range(22,29):
        for z in (-3,-2):put(x,60,z,'coarse_dirt')
    fill(10,61,-11,30,66,-11,'deepslate_bricks')
    for x in (10,16,22,30):
        if x!=30:
            fill(x+1,63,-11,x+4,65,-11,'orange_stained_glass')
            put(x+2,66,-11,'sea_lantern')
    for x in (10,21,30):
        for z in (-11,-3):
            fill(x,61,z,x,67,z,'polished_blackstone_bricks')
            for y in (61,66):put(x,y,z,'waxed_cut_copper')
            put(x,68,z,'dark_oak_slab')
        fill(x,66,-10,x,66,-4,'stripped_dark_oak_log[axis=z]')
    fill(11,66,-3,20,66,-3,'stripped_dark_oak_log[axis=x]')
    fill(22,66,-3,29,66,-3,'stripped_dark_oak_log[axis=x]')
    fill(10,67,-11,30,67,-3,'waxed_cut_copper')
    for x in (13,18,24,28):fill(x,67,-9,x+1,67,-5,'glass')
    for x in range(10,31):put(x,67,-2,'waxed_cut_copper_stairs[facing=north]')
    for x in (12,16,20,23,27,29):
        put(x,66,-5,'chain')
        put(x,65,-5,'lantern[hanging=true]')
    for x in (10,30):
        for z in (-9,-6):
            fill(x,62,z,x,65,z,'stripped_dark_oak_log')
            put(x,66,z,'waxed_cut_copper')
    sign(21,63,-2,['МАСТЕРСКАЯ','Пресс • Чаша','Платы • Зажим','Вход с дороги'],'south','yellow')
    sign(10,63,-2,['ОТ ПРЕССА','К ПЛАТЕ','Детали внизу','под мотором'],'south','white')
    sign(30,62,-2,['ЗАРЯДКА','Положи прибор','Забери','пустой рукой'],'south','yellow')
    run(12,-9,28,-9,B)
    run(12,-9,12,-8,B)
    # The rear FE terminal feeds New Age. The right-angle step-up drives
    # the small mixer from the shaft passing through the press.
    for y in range(60,64):cable(12,y,-8,B)
    kit(12,64,-8,'inlet',B,'west',extra='export:1b,tap:3,enabled:1b')
    put(13,64,-8,'create_new_age:basic_motor[facing=east]')
    put(14,64,-8,'create:shaft[axis=x]')
    put(15,64,-8,'create:mechanical_press[facing=east]')
    put(16,64,-8,'create:shaft[axis=x]')
    put(17,64,-8,'create:gearbox[axis=z]')
    put(17,65,-8,'create:large_cogwheel[axis=y]')
    put(18,65,-7,'create:mechanical_mixer')
    put(15,62,-8,'create:basin')
    # A *filled* burner is installed from the Create item in survival, after
    # this function. The player supplies one piece of fuel for the hot recipe.
    put(18,63,-7,'create:basin')
    crate(13,62,-8,[('brick',12),('create:copper_sheet',12),('redstone',16),('gold_nugget',12),
                        ('create:iron_sheet',4),'create:wrench','create:goggles'],'south')
    put(13,63,-8,'chiseled_tuff_bricks')
    sign(13,63,-7,['В ПРЕСС','Кирпич, медь','листом,','красная пыль'],'south','white')
    crate(20,62,-7,[('copper_ingot',8),('create:zinc_ingot',8),('coal',16),('create:wheat_flour',6),
              ('paper',6),('charcoal',6),'water_bucket','water_bucket','create:honey_bucket',
              ('spruce_log',6),('spruce_sapling',6),('snowball',4),('ice',4)],'south')
    put(20,63,-7,'chiseled_tuff_bricks')
    sign(20,63,-6,['В СМЕСИТЕЛЬ','Медь и цинк','Дай уголь','ифриту'],'south','yellow')
    for x in (15,18):put(x,61,-6,'yellow_concrete')
    fill(11,61,-10,11,66,-10,'oxidized_cut_copper')
    run(11,-10,11,-9,B)
    run(11,-9,12,-9,B)
    for y in range(60,68):cable(11,y,-10,B)
    run(11,-10,15,-10,B,67)
    for x in range(11,16):kit(x,68,-10,'solar',B,'south')
    riser(28,-9,61,B)
    cable(28,61,-9,B)
    kit(29,61,-9,'battery',B,'south',charge=411000)
    cable(28,62,-9,B)
    riser(26,-9,61,B)
    cable(26,61,-9,B)
    kit(26,61,-8,'generator',B,'south',primed=False)
    kit(28,62,-8,'charger',B,'south')
    put(28,61,-8,'waxed_cut_copper')
    put(27,61,-7,'crafting_table')
    crate(29,61,-7,['frostbases:pack','frostbases:drill','frostbases:tester','frostbases:spanner',
                      ('coal',16),'frostbases:finder','frostbases:aerial','frostbases:radio'],'south')
    # The brake never touches the charging circuit. Input is normally
    # stopped by the lever on top of the adjacent insulated column.
    for y in range(60,64):cable(24,y,-9,B)
    cable(24,63,-8,B)
    put(24,61,-7,'barrel[facing=south]')
    put(24,62,-7,'create:chute')
    kit(24,63,-7,'fabricator',B,'south',extra='workshop:{jig:"LOGIC",auto:1b}')
    put(24,64,-7,'hopper[facing=down]{Items:[{Slot:0b,id:"frostbases:substrate",count:2},{Slot:1b,id:"minecraft:redstone",count:2},{Slot:2b,id:"minecraft:gold_nugget",count:2}]}')
    fill(23,61,-7,23,62,-7,'waxed_cut_copper')
    put(23,63,-7,'lever[face=floor,facing=south,powered=true]')
    sign(23,62,-6,['Потяни рычаг','над табличкой','Подожди плату','в нижней бочке'],'south','yellow')
    put(25,61,-7,'polished_blackstone')
    put(25,62,-7,'chiseled_tuff_bricks')
    crate(25,63,-7,[('frostbases:substrate',8),('redstone',8),('gold_nugget',8),
             ('frostbases:board',4),('frostbases:winding',6),('frostbases:optic',4),
             ('create:electron_tube',4),('create:precision_mechanism',2),
             ('create:brass_sheet',8)],'south')
    sign(25,62,-6,['В ВОРОНКУ','Подложка','Красная пыль','Самородок'],'south','white')
    # The reserve lamp extinguishes when the battery runs dry.
    put(30,61,-9,'comparator[facing=west]')
    put(31,61,-9,'redstone_lamp')
    sign(31,61,-8,['Есть запас','пока горит','эта лампа',''],'south')


def laboratory():
    # Built as a communal annex. Only the test area, not the boiler shop,
    # needs to be inside the registered plot. Its FE supply is independent.
    fill(9,59,2,26,60,17,'polished_deepslate')
    fill(10,60,3,25,60,16,'smooth_quartz')
    fill(10,60,4,10,60,13,'oxidized_cut_copper')
    fill(16,60,1,18,60,15,'polished_andesite')
    for z in (4,8,11,13,16):
        for x in (10,24):
            fill(x,61,z,x,65,z,'stripped_warped_stem')
            put(x,65,z,'waxed_cut_copper')
    for x in (10,15,19,24):
        fill(x,61,3,x,65,3,'polished_blackstone')
        fill(x,61,16,x,65,16,'polished_blackstone')
        put(x,65,3,'waxed_cut_copper')
    for x,a in ((11,14),(20,23)):
        fill(x,61,3,a,61,3,'dark_prismarine')
        fill(x,62,3,a,64,3,'light_blue_stained_glass')
    for x in (10,24):
        put(x,61,2,'chiseled_tuff_bricks')
        put(x,63,2,'end_rod[facing=up]')
        put(x,62,2,'polished_blackstone')
    for x in (11,14,20,23):
        put(x,61,2,'light_blue_glazed_terracotta[facing=west]')
        put(x,62,2,'potted_warped_fungus' if x in (11,23) else 'potted_crimson_fungus')
    fill(10,64,3,24,64,3,'oxidized_cut_copper')
    for x in (16,18):
        put(x,64,3,'sea_lantern')
    for z in (4,7,10,14):
        fill(24,62,z,24,64,z+1,'cyan_stained_glass')
    # Close all bays between the pillars. The covered service walk on
    # the west remains connected to the inside of the workshop.
    fill(24,61,4,24,61,15,'dark_prismarine')
    for z in (6,9,12,13):
        fill(24,62,z,24,64,z,'polished_blackstone')
    fill(10,61,11,10,64,15,'polished_blackstone')
    fill(10,62,12,10,63,14,'cyan_stained_glass')
    fill(10,61,16,24,64,16,'gray_concrete')
    fill(11,62,16,23,63,16,'light_blue_stained_glass')
    # A broken, stepped factory roof, skylight ridges and two brass stacks.
    fill(10,65,3,24,65,16,'purple_terracotta')
    rim(9,65,2,25,17,'waxed_cut_copper_slab')
    for x in (12,17,22):
        fill(x-1,65,5,x+1,65,14,'glass')
        fill(x,66,5,x,66,14,'cyan_stained_glass')
        for z in (4,15):
            fill(x-1,66,z,x+1,66,z,'waxed_cut_copper_slab')
    for x,h in ((21,71),(23,69)):
        fill(x,66,13,x,h,13,'polished_blackstone_bricks')
        for y in range(66,h+1,2):put(x,y,13,'waxed_cut_copper')
        put(x,h+1,13,'campfire[lit=true]')
        for a,b in ((1,0),(-1,0),(0,1),(0,-1)):
            put(x+a,h+1,13+b,'iron_trapdoor[half=top]')
    for x in (12,17,22):
        for z in (4,14):
            put(x,64,z,'sea_lantern')
    # A two-wide glazed viewing walk wraps the south and west sides of
    # a clear 5 x 4 x 3 basin. Keep the fourth course empty for breathing.
    fill(6,61,3,15,64,8,'air')
    fill(8,61,9,10,64,10,'air')
    fill(6,60,3,10,60,8,'smooth_quartz')
    fill(8,60,9,10,60,10,'smooth_quartz')
    fill(6,65,3,10,65,8,'oxidized_cut_copper')
    fill(8,65,9,10,65,10,'oxidized_cut_copper')
    fill(7,65,4,8,65,7,'glass')
    for y,m in ((61,'dark_prismarine'),(62,'cyan_stained_glass'),(63,'cyan_stained_glass'),(64,'waxed_cut_copper')):
        fill(6,y,3,8,y,3,m)
        fill(6,y,3,6,y,8,m)
        fill(6,y,8,7,y,8,m)
        fill(8,y,10,10,y,10,m)
    for x,z in ((6,3),(6,8),(7,8),(8,10)):
        fill(x,61,z,x,64,z,'polished_blackstone')
        put(x,64,z,'sea_lantern')
    # The inside corner at x=8,z=9 must stay open in both directions.
    fill(9,60,3,15,60,8,'dark_prismarine')
    for y in (61,62,63):rim(9,y,3,15,8,'glass')
    rim(9,64,3,15,8,'waxed_cut_copper')
    for x in (9,15):
        for z in (3,8):
            if (x,z)!=(9,8):fill(x,61,z,x,63,z,'oxidized_cut_copper')
            put(x,64,z,'sea_lantern')
    fill(9,61,6,9,62,6,'air')
    put(9,61,6,'warped_door[facing=west,half=lower,hinge=left]')
    put(9,62,6,'warped_door[facing=west,half=upper,hinge=left]')
    for x in (10,12,14):
        for z in (4,7):put(x,60,z,'sea_lantern')
    # The valve mouth is flush with the basin. Enclose its upper courses.
    run(13,8,13,10,I)
    run(13,10,23,10,I)
    run(15,9,15,10,I)
    run(17,10,17,12,I)
    run(17,12,23,12,I)
    run(18,10,18,12,I)
    run(19,5,19,12,I)
    run(16,4,19,4,I)
    run(21,9,21,10,I)
    run(23,10,23,14,I)
    run(16,12,16,15,I);run(16,12,17,12,I)
    for x,z,y in ((13,8,61),(15,9,62),(15,10,62),(17,12,61),(18,12,62),(16,15,63),
                  (19,5,62),(19,7,62),(21,9,62),(23,12,61),(23,14,62)):
        riser(x,z,y,I)
    # A pulse fills from both vessels. Returning the water is a separate
    # decision at the valve. The access door is a sill, never a drain.
    run(11,9,11,10,I)
    riser(11,9,61,I)
    post(11,61,9,'booster',I,'south',line=3,zone='"Напор"')
    post(12,61,9,'cistern',I,'south',line=3,tank=54000,intake='1b',zone='"Резерв"')
    post(12,61,8,'cistern',I,'west',line=3,zone='"Бак"')
    post(13,61,8,'sluice',I,line=3,mode=1,tank=18000,levels=3,zone='"Шлюз"')
    put(13,62,8,'waxed_cut_copper')
    put(12,62,9,'create:mechanical_pump[facing=down]')
    put(12,63,9,'create:item_drain')
    put(11,62,9,'create:cogwheel[axis=y]')
    put(11,63,9,'create:hand_crank[facing=up]')
    put(13,61,9,'lever[face=floor,facing=north]')
    sign(13,62,9,['Потяни рычаг','чтобы залить','Заднее колесо','возвращает воду'],'south','yellow')
    sign(8,63,6,['ШЛЮЗ','Можно пройти','Вода останется','в отсеке'],'west','white')
    fill(8,60,9,10,60,9,'cyan_concrete')
    fill(8,60,6,8,60,8,'cyan_concrete')
    put(8,61,8,'waxed_cut_copper_stairs[facing=north]')
    # Beam and interlock. Owner may cross; an explicit test dummy can trip the broad mode.
    post(15,62,9,'beam',I,'east',zone='"Коридор"')
    liner('oxidized_cut_copper')
    put(19,61,9,'polished_blackstone');put(19,62,9,'amethyst_block')
    for x in (16,17,18):put(x,60,9,'yellow_concrete')
    # No command timers. The owner can change or separate every channel.
    for x in (15,16,18,19):
        # The lever sits on a lined riser. Keep the 61-level signal cable.
        fill(x,62 if x==18 else 61,12,x,64,12,'polished_blackstone_bricks')
    fill(16,63,12,18,63,12,'waxed_cut_copper')
    fill(17,63,12,17,64,12,'purple_terracotta')
    kit(17,61,12,'lock',I,skin=1)
    post(18,62,12,'escape',I,mode=1,seconds=4)
    post(15,62,10,'diffuser',I,'east',mode=2,stock=9,zone='"Янтарь"')
    # The vial kind is part of the node, not its public appearance tag.
    cmd[-1]=cmd[-1].replace('post:{','brew:2,packets:9,post:{')
    put(14,62,10,'waxed_cut_copper')
    riser(16,14,65,I)
    cable(16,64,13,I)
    cable(17,64,13,I)
    post(17,64,12,'lens',I,'north',pitch=4,zone='"Коридор"')
    post(16,63,15,'horn',I)
    post(19,62,7,'patrol',I,'west',zone='"Коридор"')
    post(19,62,5,'viewer',I,'west')
    riser(16,4,62,I)
    post(16,62,4,'diffuser',N,'south',line=5,stock=6,mode=0,zone='"Дым"')
    cmd[-1]=cmd[-1].replace('post:{','brew:4,packets:6,post:{')
    put(16,63,4,'oxidized_cut_copper')
    sign(16,63,5,['БЕЛЫЙ ДЫМ','Колесо справа','Выпуск • Стоп','Отойди к лучу'],'south','white')
    for z in (5,7):
        put(19,63,z,'waxed_cut_copper')
    sign(18,63,7,['ПОСТ ОХРАНЫ','ПКМ по корпусу','Затем «Связи»','Экран рядом'],'west','white')
    fill(15,61,3,15,63,3,'polished_blackstone')
    sign(15,62,2,['02  ЛАБОРАТОРИЯ','Дым у входа','Рычаг у воды','Пасека в конце'],color='yellow')
    # The lab stays usable after a long visit elsewhere. Three collectors run
    # the idle load, with a battery and a real furnace for peaks and outages.
    run(19,4,19,5,I)
    riser(19,4,67,I)
    run(19,4,21,4,I,66)
    for x in (19,20,21):kit(x,67,4,'solar',I,'north')
    # A PUBLIC shop door, using Create's own moving leaf. The two pressure
    # plates are diagonal to it. Only the relay next to it supplies the pulse.
    # No special access, code, lock override or commands in the installed world.
    run(18,3,18,4,I);run(18,4,19,4,I)
    riser(18,3,61,I)
    post(18,61,3,'sequencer',I,'west',line=7,mode=5,seconds=3,zone='"Крыльцо"')
    fill(16,61,3,16,62,3,'glass')
    for height,half in ((61,'lower'),(62,'upper')):
        put(17,height,3,f'create:brass_door[half={half},facing=north,hinge=left]')
    put(18,62,3,'waxed_cut_copper')
    fill(16,63,3,18,63,3,'polished_blackstone')
    put(17,63,3,'sea_lantern')
    for z in (2,4):
        put(18,60,z,'yellow_terracotta')
        put(18,61,z,'polished_blackstone_pressure_plate')
    sign(18,62,2,['ВХОД','↓ Жми плиту','Реле удержит','дверь 3 с'],'north','yellow')
    sign(18,62,4,['ВЫХОД','↓ Жми плиту','Реле в режиме','«Продление»'],'south','white')
    sign(19,62,2,['Жёлтая черта','Свои проходят','Манекен: бочка','у запасов'])
    sign(16,62,11,['После тревоги','убери манекен','подними рычаг','у двери'],color='white')
    put(15,63,6,'stripped_warped_stem')
    put(15,64,6,'stripped_warped_stem')
    sign(16,62,6,['К БАССЕЙНУ','За жёлтой','чертой иди','по синему'],'east','yellow')
    for x in (12,13,14):put(x,60,10,'cyan_concrete')
    fill(11,60,10,14,60,10,'cyan_concrete')
    fill(11,60,9,12,60,9,'cyan_concrete')
    # Create's hand-driven pump. Feed a real drain above it. Set down the
    # bucket on the drain, then turn the crank. The full surface is reachable.
    post(21,62,9,'diffuser',B,line=4,mode=0,zone='"Мерник"')
    cmd[-1]=cmd[-1].replace('post:{','pipe:1b,post:{').replace('on:1b','on:0b')
    put(21,63,9,'create:mechanical_pump[facing=down]')
    put(21,64,9,'create:item_drain')
    put(22,61,9,'polished_blackstone')
    put(22,62,9,'waxed_cut_copper')
    put(22,63,9,'create:cogwheel[axis=y]')
    put(22,64,9,'create:hand_crank[facing=up]')
    crate(23,62,9,['create:wrench',('glass_bottle',3)])
    # Leave an unprocessed potion in the barrel. The drain, hand crank,
    # pump, open intake and meter have to do the work in the world.
    potions=','.join('{Slot:'+str(i)+'b,id:"minecraft:potion",count:1,components:{"minecraft:potion_contents":{potion:"minecraft:slowness"}}}' for i in range(3,8))
    cmd[-1]=cmd[-1].replace('{Items:[','{Items:['+potions+',')
    put(23,61,9,'polished_blackstone')
    put(23,63,9,'purple_terracotta')
    sign(23,63,8,['1. Зелье в слив','2. Крути ручку','до 3 порций','3. Колба снизу'])
    put(22,65,9,'glass')
    put(21,65,9,'glass')
    for x in (20,21,22):put(x,61,7,'waxed_cut_copper_stairs[facing=south]')
    fill(20,61,8,22,61,8,'cut_copper')
    kit(21,61,12,'generator',I,primed=False)
    cable(22,61,12,I)
    riser(22,12,61,I)
    kit(23,61,12,'battery',B,charge=416000)
    post(23,62,14,'diffuser',N,'west',stock=6,line=6,zone='"Иней"')
    cmd[-1]=cmd[-1].replace('post:{','brew:1,packets:6,post:{')
    for x in (12,14):
        put(x,61,14,'polished_blackstone')
        put(x,62,14,'brewing_stand' if x==12 else 'water_cauldron[level=3]')
    for z in (11,13,15):
        put(11,61,z,'waxed_cut_copper')
        put(11,62,z,'glass')
        put(11,63,z,'end_rod[facing=up]')
    crate(13,61,14,[('frostbases:resin_dose',6),('frostbases:mist_dose',6),('frostbases:frost_dose',6),('snow_block',16),'frostbases:cutters','water_bucket','water_bucket',('bucket',3),'frostbases:spanner',('coal',12),('armor_stand',3)])
    sign(13,62,14,['ЗАПАСЫ','Манекен','Поставь на','жёлтый луч'],'south','white')
    for x in (12,14):put(x,61,15,'crafting_table')
    put(22,62,16,'polished_blackstone')
    sign(22,62,15,['Ток с крыши','Ночью батарея','Дай уголь','если темно'],'north')

def apiary():
    # The owner works from the back of each hive. Their open fronts face
    # a completely sealed, naturally lit flower room, so a visitor cannot
    # accidentally let the bees out or step into either of the two fires.
    fill(11,60,17,23,60,25,'spruce_planks')
    fill(11,61,17,23,68,25,'air')
    fill(12,60,20,22,60,24,'grass_block')
    fill(12,60,18,23,60,18,'birch_planks')
    fill(17,60,16,17,60,18,'yellow_terracotta')
    fill(17,61,16,17,62,16,'air')
    put(17,63,16,'stripped_spruce_log[axis=x]')
    sign(17,63,15,['ПАСЕКА','За аркой','Заправки','из леса и улья'],color='yellow')
    for z in (17,18,19,20,21,22,23,24,25):
        for x in (11,23):
            fill(x,61,z,x,64,z,'light_blue_stained_glass')
    for y in range(61,65):
        fill(11,y,25,23,y,25,'glass')
        fill(11,y,19,23,y,19,'glass')
    for x in (11,23):
        fill(x,61,17,x,61,25,'waxed_cut_copper')
        for z in (17,19,22,25):fill(x,61,z,x,64,z,'stripped_spruce_log')
    for z in (19,25):
        fill(12,61,z,22,61,z,'stripped_spruce_log[axis=x]')
        for x in (13,21):fill(x,61,z,x,64,z,'stripped_spruce_log')
        fill(11,64,z,23,64,z,'stripped_spruce_log[axis=x]')
    # Copper ribs, a low roof over the service aisle, a lantern skylight
    # above the greenhouse and no unsealed corners in the slope.
    fill(11,65,17,23,65,25,'waxed_cut_copper')
    fill(12,65,20,22,65,24,'glass')
    for x in (12,17,22):
        fill(x,65,17,x,65,25,'stripped_spruce_log[axis=z]')
        fill(x,66,19,x,66,25,'waxed_cut_copper_slab')
    for x in (11,23):fill(x,65,17,x,65,25,'oxidized_cut_copper')
    for x in (14,20):
        put(x,65,18,'ochre_froglight')
        put(x,64,22,'lantern[hanging=true]')
        put(x,60,23,'ochre_froglight')
    for x in (15,19):
        # The fire is directly below a solid hive. The front is always clear.
        put(x,60,19,'campfire[lit=true]')
        put(x,61,19,'beehive[facing=south,honey_level=5]')
        put(x,60,18,'honeycomb_block')
        put(x,62,19,'stripped_spruce_log[axis=x]')
    sign(15,62,18,['↓ Возьми мёд','Пустой пузырёк','по улью','Костёр внизу'],color='yellow')
    sign(19,62,18,['↓ Второй улей','Мёд в чашу','Выйдет вдвое','больше смолы'],color='yellow')
    for x in (12,22):
        for z in (20,21,23,24):
            put(x,61,z,'flowering_azalea_leaves[persistent=true]')
    for i,(x,z) in enumerate(((13,20),(14,22),(13,23),(15,24),(16,22),(16,20),(17,24),(17,21),
                               (18,23),(19,22),(20,20),(20,22),(21,21),(21,24),(14,24))):
        put(x,61,z,('dandelion','poppy','cornflower','oxeye_daisy','orange_tulip')[i%5])
    for i,(x,z) in enumerate(((15,21),(19,21),(17,23))):
        cmd.append(f'summon minecraft:bee {X+x+.5} {62.5+i*.3} {z+.5} {{PersistenceRequired:1b}}')
    # One accessible supply bench. Nothing refills by command.
    crate(12,61,17,[('glass_bottle',12),'shears',('spruce_log',12),('spruce_sapling',6),
                  ('charcoal',12),('snowball',16),('ice',16),('create:wheat_flour',6),('paper',8),'water_bucket',
                  ('frostbases:mist_dose',4),('frostbases:resin_dose',4)],'south')
    put(13,61,17,'crafting_table')
    put(12,62,17,'stripped_spruce_log')
    sign(12,62,18,['↓ Для дыма','Уголь из дров','Мука, бумага','Горячая чаша'],'south','white')
    put(13,62,16,'stripped_spruce_log')
    sign(13,62,17,['Для смолы','Бревно ели','Саженец, вода','Или мёд'],'south','white')
    for x in (21,22):
        put(x,61,17,'spruce_planks')
        put(x,62,17,'potted_dandelion' if x==21 else 'lantern')
    for half,y in (('lower',61),('upper',62)):
        put(23,y,18,f'spruce_door[half={half},facing=east,hinge=left]')
    fill(24,60,18,29,60,18,'gravel')
    fill(24,61,18,29,63,18,'air')
    put(23,63,18,'stripped_spruce_log')
    sign(24,63,18,['ПАСЕКА','Мёд и смола','',''],'east','yellow')
    sign(28,62,17,['ПАСЕКА','Тропа','к ульям →'],'east','yellow')


def lodge():
    # A homely timber bookshop. A working wall, not a second map menu.
    x,z,a,c=-29,4,-17,15
    fill(x-1,59,z-1,a+1,60,c+1,'stone_bricks')
    fill(x,60,z,a,60,c,'spruce_planks')
    for y in range(61,65):rim(x,y,z,a,c,'spruce_planks')
    for col in (x,x+4,a-4,a):
        for row in (4,15):
            fill(col,61,row,col,65,row,'spruce_log')
            put(col,61,row,'stone_bricks')
    for col in (x,a):
        fill(col,61,9,col,65,9,'spruce_log')
        fill(col,65,z,col,65,c,'stripped_dark_oak_log[axis=z]')
        fill(col,62,6,col,63,7,'light_gray_stained_glass')
    for row in (4,9,15):
        fill(x,65,row,a,65,row,'stripped_dark_oak_log[axis=x]')
    for i in range(7):
        for col,face in ((x-1+i,'east'),(a+1-i,'west')):
            fill(col,65+i,3,col,65+i,16,'dark_oak_stairs[facing='+face+']')
            if i>=1:fill(col,64+i,4,col,64+i,15,'stripped_spruce_log[axis=z]')
            if i>0:
                for j in (4,15):fill(x+i,65+i,j,a-i,65+i,j,'spruce_planks')
    fill(-23,71,3,-23,71,16,'dark_oak_log[axis=z]')
    fill(-23,72,3,-23,72,16,'snow')
    for j in (4,15):
        fill(-24,66,j,-22,68,j,'yellow_stained_glass')
        fill(-23,66,j,-23,69,j,'spruce_log')
    fill(-19,61,13,-19,69,13,'bricks')
    put(-19,70,13,'campfire[lit=true]')
    for col in (-27,-19):
        fill(col-1,62,4,col+1,63,4,'light_gray_stained_glass')
        fill(col-1,61,3,col+1,61,3,'spruce_trapdoor[half=top]')
        for dx in (-1,1):put(col+dx,62,3,'potted_fern')
    fill(-23,61,4,-23,62,4,'air')
    for col in (-25,-21):
        fill(col,61,2,col,63,2,'stripped_spruce_log')
        put(col,63,3,'lantern[hanging=true]')
        put(col,61,2,'stone_bricks')
    fill(-25,64,2,-21,64,4,'dark_oak_slab')
    for i in (-26,-20):
        put(i,64,10,'lantern[hanging=true]')
        put(i,65,10,'spruce_log[axis=x]')
    # Whole first room has a clear emergency route.
    fill(-28,61,9,-18,61,9,'dark_oak_planks')
    fill(-28,62,9,-18,64,9,'bookshelf')
    for col in (-28,-26,-20,-18):
        fill(col,61,9,col,64,9,'spruce_log')
    fill(-24,61,5,-22,61,8,'red_carpet')
    fill(-28,61,6,-27,61,7,'dark_oak_stairs[facing=east]')
    put(-28,61,8,'crafting_table')
    put(-28,62,8,'lantern')
    put(-19,61,7,'cartography_table')
    put(-19,62,7,'potted_azalea_bush')
    put(-18,61,7,'smithing_table')
    crate(-18,61,8,['feather','glow_item_frame','golden_sword','spyglass',('paper',12),'frostbases:mark','frostbases:mark'])
    for col in (-26,-20):
        put(col,65,6,'spruce_log[axis=x]')
        put(col,65,12,'spruce_log[axis=x]')
        put(col,64,6,'chain')
        put(col,63,6,'lantern[hanging=true]')
        put(col,64,12,'lantern[hanging=true]')
    sign(-26,62,8,['Поверни перо','в рамке рядом','Полка откроет','тайную комнату'],color='yellow')
    put(-25,63,9,'gold_block')
    kit(-23,61,9,'secret',N,skin=5,
        extra='door:{lower:"minecraft:dark_oak_planks",upper:"minecraft:bookshelf",pull:[I;250922,200417,-29113,845628],angle:1,picture:"minecraft:feather"}')
    cmd.append('summon minecraft:glow_item_frame 119.5 62.5 8.96875 {Pos:[119.5d,62.5d,8.96875d],TileX:119,TileY:62,TileZ:8,Facing:2b,Item:{id:"minecraft:feather",count:1},ItemRotation:0b,UUID:[I;250922,200417,-29113,845628]}')
    run(-28,14,-20,14)
    run(-28,4,-28,14)
    run(-28,4,-21,4)
    run(-21,2,-21,4)
    for col,row,y in ((-28,14,61),(-25,14,62),(-23,14,62),(-21,14,62),(-28,5,64),(-21,2,64)):
        riser(col,row,y)
    # A pair of autonomous units on the road, commissioned from inventory
    # after registration. No buried feeder. Target the actual local dispatch.
    for x in (-14,-13):
        fill(x,61,3,x,63,3,'stripped_spruce_log')
        put(x,64,3,'dark_oak_slab')
    post(-14,62,2,'watch',N,line=6,mode=1,zone='"Дорога"')
    post(-13,63,2,'lens',N,line=6,pitch=3,angle=4,zone='"Дорога"')
    sign(-13,62,2,['КАМЕРА','Без проводов','Батарея + радио','Ключ: открыть'],color='yellow')
    crate(-16,61,3,['frostbases:tuner','frostbases:tuner','frostbases:tuner'])
    sign(-16,62,3,['ОБХОД','Модуль в бочке','ПКМ по кнопке','Три импульса'],color='yellow')
    # A concealed watch on the porch. Three sources share a screen, the
    # named contact selects just the front one when "On call" is enabled.
    put(-23,61,4,'spruce_door[facing=north,half=lower,hinge=left]')
    put(-23,62,4,'spruce_door[facing=north,half=upper,hinge=left]')
    # The sensor on the inside of the frame looks along the door.
    cable(-25,60,4)
    cable(-25,61,4)
    cable(-25,62,4)
    put(-24,61,4,'stripped_spruce_log')
    put(-24,62,4,'air')
    post(-24,62,4,'trip',N,'east',line=6,zone='"Крыльцо"')
    sign(-25,62,1,['03  ПЕРЕПЛЁТ','Маячок в трубе','Тронь перо','←  Вход'],color='yellow')
    # The cable now ends inside the existing porch pillar; the lens bolts to its east face.
    post(-20,63,2,'periscope',N,'east',line=6,pitch=2,drive=0,angle=3,zone='"Крыльцо"')
    post(-27,63,5,'lens',N,'east',line=6,pitch=2,angle=4,zone='"Прилавок"')
    kit(-28,61,14,'battery',N,charge=419000)
    run(-25,14,-25,17);run(-25,17,-24,17)
    for x in (-25,-24):
        riser(x,17)
        kit(x,61,17,'solar',N,'south')
    post(-25,62,14,'patrol',N,line=6,mode=2,zone='"Лавка"')
    post(-23,62,14,'viewer',N,line=6)
    post(-21,62,14,'dispatch',N,line=6,zone='"Лавка"')
    cmd[-1]=cmd[-1].replace('post:{','aerial:1b,post:{')
    for col in (-26,-24,-22):
        put(col,61,14,'dark_oak_planks')
        put(col,62,14,'spruce_slab')
    fill(-26,64,14,-20,64,14,'spruce_log[axis=x]')
    sign(-23,64,13,['Открой экран','Выбери камеру','Для фото возьми','лист бумаги'])
    for col in (-26,-20):put(col,63,14,'lantern[hanging=true]')
    # A short hands-on counter-surveillance bench, read left to right.
    for z in (10,12):
        put(-27,61,z,'bookshelf')
        put(-27,62,z,'stripped_spruce_log')
        put(-27,63,z,'spruce_slab')
    fill(-18,61,10,-18,61,13,'dark_oak_planks')
    for row in (10,12):
        put(-18,62,row,'barrel[facing=west]')
        put(-18,63,row,'bookshelf')
    run(-20,14,-20,11)
    run(-20,11,-18,11)
    riser(-18,11,62)
    kit(-18,62,11,'shredder',N,'west')
    crate(-18,62,10,['writable_book','writable_book',('paper',8),'ink_sac','feather','book'],'west')
    put(-18,63,11,'spruce_planks')
    sign(-19,63,11,['УНИЧТОЖИТЕЛЬ','Подпиши книгу','Выбери её','в резаке'],'west','yellow')
    riser(-20,13,61)
    kit(-20,61,13,'charger',N,'north')
    for i in (0,1,2):put(-23+i,61,12,'cyan_carpet')
    crate(-27,61,11,[('paper',16),'frostbases:moth','frostbases:finder','frostbases:mark','frostbases:cutters','frostbases:aerial','frostbases:spanner','frostbases:pack'],'east')
    put(-27,62,11,'spruce_planks')
    # The owner marks a spyglass in the real inventory during preparation.
    sign(-26,62,12,['1  ПРОВЕРЬ','Возьми трубу','На приёмнике','выбери «Вещи»'],'east','white')
    sign(-26,62,11,['2. В «Вещах»','проверь всё','Выбери трубу','Сними маячок'],'east','yellow')
    sign(-26,62,10,['3  ПРИМАНКА','Брось маячок','Отойди. Жми','«Слушать»'],'east','white')
    put(-26,60,11,'honeycomb_block')
    put(-27,63,11,'lantern')
    sign(-26,61,12,['Села метка?', 'Возьми новую','ПКМ, выбери','свою вещь'],'east','white')
    sign(-21,64,13,['В приёмнике','выбери «Пост»','Нажми «Опрос»','Увидишь заряд'])


def pocket():
    # One book, starting with a map of the local test square. The same
    # craftable journal follows on the next page. Links are save-local only.
    root=Path(__file__).resolve().parents[2]
    base=json.loads((root/'resources/data/frostbases/recipe/mechanics_journal.json').read_bytes())
    field=base['result']['components']['minecraft:written_book_content']
    def route(text,command):
        return dict(text=text+'\n',underlined=True,color='#245b69',clickEvent=dict(action='run_command',value='/'+command))
    def tab(text,key):
        return dict(text=text+'\n',underlined=True,color='dark_red',clickEvent=dict(action='change_page',value=key))
    def title(text):
        return dict(text=text+'\n\n',bold=True,color='#833629')
    def shift(entry):
        if type(entry)==dict and 'clickEvent' in entry and entry['clickEvent']['action']=='change_page':
            link=entry['clickEvent']
            link['value']=str(int(link['value'])+len(start))
        return entry
    def page(row):
        return json.dumps(row,ensure_ascii=False,separators=(',',':'))
    def plaza():
        return route('На площадь','tp @s 143.31 63 -6.69 4 4')
    start={
        'home': ['',title('ДВОР 13'),tab('Пробраться','enter'),tab('Собрать своё','build'),tab('Эвакуация','exit'),
         '\n',tab('Книга механика','manual'),'F7 — подробный справочник\n\n',
         tab('Другие улицы','extra'),plaza(),route('Сменить роль','tag @s add frostbases_flip')],
        'enter': ['',title('Пробраться'),
         'За дверью пост. Возьми щит. Войди сам, закрой дверь. ПКМ жетоном из слота 8, убери его. Зайди снова.\n\n',
         route('К проходной','tp @s 138.53 61 -1.32 0 7'),tab('‹ Домой','home')],
        'build': ['',title('Собрать своё'),
         'На поляне бери всё из одной бочки. Начни с двери. Поставь концевик над ней, соедини со звонком.\n\n',
         route('За деталями','tp @s 140.6 61 41.15 180 9'),tab('Как сделать плату','plate'),tab('‹ Домой','home')],
        'exit': ['',title('Эвакуация'),
         'Подрыв разрушит этот дом. Для пробы создай свежий двор. В бочке у пульта лежит кассета. Успей выйти!\n\n',
         route('К бункеру','tp @s 144.44 61 6.05 0 2'),tab('Вода и выход','water'),tab('‹ Домой','home')],
        'extra': ['',title('Другие улицы'),
         tab('Две лаборатории','labs'),tab('Заказ и покупка','market'),tab('Тайная полка','shelf'),
         route('К жёлтому лучу','tp @s 161.45 61 1.15 0 4'),
         route('На радиопост','tp @s 130.7 61 -1.3 0 -7'),
         route('К пасеке','tp @s 161.5 61 16.3 0 8'),
         route('К пломбе','tp @s 169.5 61 50.3 0 0'),tab('‹ Домой','home')],
        'plate': ['',title('Первая плата'),
         'У знака «Стопор» потяни рычаг. Проследи путь сырья до бочки. В ней через минуту будут платы.\n\n',
         route('К конвейеру','tp @s 162.5 61 -1.7 180 -4'),tab('‹ Домой','home')],
        'water': ['',title('Водяной зал'),
         'Спустись по светлым ступеням вдоль цеха. У щита проверь ручную дверь. До подачи воды найди сухой выход.\n\n',
         route('К ступеням','tp @s 136.5 61 16.25 0 26'),tab('‹ Домой','home')],
        'labs': ['',title('Две лаборатории'),
         'В западном цехе запусти мотор. Справа осмотри кнопку под часами. Осмотри обе машины сзади.\n\n',
         route('В машинный ряд','tp @s 132.5 61 -15.44 180 -9'),tab('‹ Домой','home')],
        'market': ['',title('Заказ и покупка'),
         'Прочти доску. Возьми снежки из бочки. Перед уходом проверь топор приёмником из слота 5.\n\n',
         route('К прилавку','tp @s 149.4 61 -1.84 0 4'),tab('‹ Домой','home')],
        'shelf': ['',title('Тайная полка'),
         'Поверни перо у книжника. За стеной возьми трубу. На приёмнике открой «Вещи» и проверь покупку.\n\n',
         route('К книжнику','tp @s 121.5 61 0.2 0 1'),tab('‹ Домой','home')],
    }
    page_of={key:i+1 for i,key in enumerate(start)}
    page_of['manual']=len(start)+1
    chapters=dict(enter="#yardenter",build="#yardbuild",exit="#yardexit",water="#water",
                  labs="#yardlabs",market="#yardshop",shelf="#beacon",plate="#feed")
    for route_id,row in start.items():
        row[1]['insertion']='fb.'+chapters.get(route_id,'#yard')
        for part in row:
            link=part.get('clickEvent',{}) if isinstance(part,dict) else {}
            if link.get('action')=='change_page':
                link['value']=str(page_of[link['value']])
    field['pages']=[page(x) for x in start.values()]+[page([shift(part) for part in json.loads(text)]) for text in field['pages']]
    assert len(field['pages'])<=100
    field['title']='Двор 13'
    return 'minecraft:written_book[minecraft:written_book_content='+json.dumps(field,ensure_ascii=False,separators=(',',':'))+']'

def welcome():
    rows=['tag @s add frostbases_playground','gamemode survival @s','spawnpoint @s 144 61 -2 0',
          'tp @s 144.0 61 -2.35 0 -3']
    for slot,item in enumerate(['minecraft:air','frostbases:spanner','minecraft:coal 8','frostbases:cutters',
          'frostbases:finder[minecraft:custom_data={fe:1600,capacity:1600,band:2}]','frostbases:tester','minecraft:bread 8',
          'frostbases:pass[minecraft:custom_data={yard_badge:1b},minecraft:custom_model_data=81,minecraft:custom_name=\'{"text":"Жетон · Хозяин","color":"gold","italic":false}\']',pocket()]):
        rows.append(f'item replace entity @s hotbar.{slot} with '+item)
    for slot,item in enumerate(['minecraft:water_bucket','frostbases:mist_dose 4','minecraft:paper 8','frostbases:aerial',
        'frostbases:pack[minecraft:custom_data={fe:72000,capacity:72000}]','frostbases:repair_kit 3','minecraft:writable_book',
        'frostbases:builders_chalk','frostbases:radio','minecraft:iron_pickaxe']):
        rows.append(f'item replace entity @s inventory.{slot} with '+item)
    return rows

def finishing():
    sign(-6,62,7,['01  БУНКЕР','Шлюз','нажми','на створку'],color='yellow')
    sign(5,62,7,['Крыша и запас','Уголь в топку','Пуск рычагом','под шкалой'])
    # A lit line leads back to the lock even during evacuation.
    sign(6,63,19,['СЕЙФ','Он уже','привязан'])
    sign(3,63,19,['ЯДРО','Доступ','и аварийное','питание'])
    sign(-3,63,19,['МОТОР','Уголь в топку','Рычаг внизу','ПКМ: авторежим'])
    sign(-6,63,19,['БАТАРЕЯ','Днём от крыши','ПКМ: резерв','25% или 50%'])
    sign(6,62,12,['← ПУЛЬТ','Кассета','в бочке','Выбегай!'],'south','yellow')
    crate(6,61,14,['frostbases:cassette',('frostbases:repair_kit',4),'frostbases:builders_chalk','frostbases:pass','frostbases:tester','frostbases:spanner',('coal',12),'frostbases:lock_probe'],'west')
    put(6,62,14,'lantern')


def first_hideout():
    # A real, repeatable first-day installation. The spruce jambs are solid.
    # A surface contact above the entry and an indoor gong share a timber duct.
    fill(20,59,54,30,59,62,'stone')
    fill(20,60,54,30,60,62,'snow_block')
    fill(20,61,54,30,70,62,'air')
    fill(22,60,55,28,60,61,'spruce_planks')
    fill(23,60,54,27,60,54,'spruce_log[axis=x]')
    fill(24,60,52,26,60,53,'polished_tuff')
    for x in (22,28):
        fill(x,61,56,x,63,60,'spruce_planks')
        for z in (55,61):
            put(x,61,z,'stone_bricks')
            fill(x,62,z,x,64,z,'spruce_log')
        for z in (57,58):
            put(x,62,z,'glass')
        fill(x,64,54,x,64,62,'dark_oak_log[axis=z]')
    for z in (55,61):
        fill(23,61,z,27,63,z,'spruce_planks')
        for x in (24,26):
            fill(x,61,z,x,62,z,'stripped_spruce_log')
        fill(23,63,z,27,63,z,'stripped_dark_oak_log[axis=x]')
    fill(23,63,55,27,63,55,'dark_oak_planks')
    # A timber gable with deep eaves. No rear access gap, even in the roof.
    for i in range(4):
        y=64+i
        for z in (55,61):
            fill(23+i//2,y,z,27-i//2,y,z,'spruce_planks')
        for x,side in ((21+i,'east'),(29-i,'west')):
            fill(x,y,54,x,y,62,f'dark_oak_stairs[facing={side}]')
            fill(x+1 if side=='east' else x-1,y,54,x+1 if side=='east' else x-1,y,62,'spruce_log[axis=z]')
            if i>=1:
                fill(x,y+1,55,x,y+1,61,'snow_block')
    fill(25,68,54,25,68,62,'dark_oak_slab[type=top]')
    fill(25,69,55,25,69,61,'snow[layers=3]')
    for x in (23,27):
        fill(x,64,54,x,64,62,'stripped_dark_oak_log[axis=z]')
        put(x,63,54,'lantern[hanging=true]')
    fill(24,64,54,26,64,54,'stripped_dark_oak_log[axis=x]')
    fill(23,64,58,27,64,58,'dark_oak_log[axis=x]')
    put(25,63,58,'lantern[hanging=true]')
    put(25,65,55,'orange_stained_glass')
    put(25,65,56,'shroomlight')
    for half,y in (('lower',61),('upper',62)):
        put(25,y,55,'spruce_door[half='+half+',facing=north,hinge=left]')
    for x in range(25,28):
        ranges.cable(X+x,63,55,N)
        liner('dark_oak_planks')
    # Both backs are attached to a complete beam. Only the cable is lined.
    night_range.station(X+25,63,56,'trip',N,'south',mode=0,zone='"Тайник"')
    night_range.station(X+27,63,56,'bell',N,'south',mode=0,zone='"Тайник"')
    put(25,61,60,'chest[facing=north]')
    put(24,61,60,'crafting_table')
    put(23,61,59,'spruce_stairs[facing=west]')
    put(23,61,60,'bookshelf')
    put(23,62,60,'lantern')
    put(27,61,60,'furnace[facing=north]')
    put(27,62,60,'flower_pot')
    fill(25,61,57,25,61,59,'red_carpet')
    # Put the two supply boxes on the porch, not in holes in the front wall.
    crate(21,61,54,[('frostbases:mechanical_seal',4),('frostbases:cable',12),'frostbases:trip','frostbases:bell','frostbases:decoy_lens','spruce_trapdoor','paper','string','iron_nugget'],'up')
    fill(21,61,55,21,63,55,'stripped_spruce_log')
    sign(21,62,54,['ПЛОМБЫ','Закрой дверь','Shift + ПКМ','по створке'],'north','white')
    fill(29,61,55,29,63,55,'stripped_spruce_log')
    sign(29,62,54,['МУЛЯЖИ','Три серии','Пол • Стена','Потолок'],'north','yellow')
    sign(27,62,54,['СМЕНА РОЛИ','ПКМ жетоном','в слоте 8','Убери жетон'],'north','yellow')
    sign(24,62,60,['НАД ДВЕРЬЮ','Концевик','и звонок','ПКМ по чаше'],'north','white')
    # Dummy kits with the same finish components as normal equipment kits.
    put(29,61,54,'barrel[facing=up]{Items:[{Slot:0b,id:"frostbases:decoy_lens",count:1,components:{"minecraft:block_state":{series:"standard"},"minecraft:custom_model_data":1}},{Slot:1b,id:"frostbases:decoy_lens",count:1,components:{"minecraft:block_state":{series:"despicable"},"minecraft:custom_model_data":2}},{Slot:2b,id:"frostbases:decoy_lens",count:1,components:{"minecraft:block_state":{series:"phineas"},"minecraft:custom_model_data":3}}]}')
    crate(26,61,60,[('iron_ingot',2),('copper_ingot',8),('snow_block',4),('string',2),'paper',('stick',2),('spruce_planks',2),'stone','glass'],'north')
    sign(26,62,60,['СОБЕРИ САМ','Сырьё в бочке','Верстак справа','R - рецепт'],'north','yellow')


def install(world,owner,variant=False):
    import three_homes as h
    import street13
    assert world.name=='SoloQA' and (world/'DISPOSABLE-COPY').is_file()
    folder=world/'datapacks/first-kit/data/playground/function'
    assert len(owner)==4 and (folder/'welcome.mcfunction').is_file()
    workshop.identity=','.join(str(int(v)) for v in owner)
    cmd.clear()
    shell.clear()
    courtyard()
    laboratory()
    mill()
    apiary()
    build_bay()
    first_hideout()
    skyline()
    lodge()
    bunker()
    street13.plan(h)
    if variant:(world/'EAST-BAY').touch()
    fill(7,61,9,7,65,9,'polished_blackstone')
    sign(8,62,9,['К ШЛЮЗУ →','за поворотом','бирюзовая','дверь'],'east','white')
    # Pure physical service. These one-shot functions are left out of the released save.
    assert len(cmd)<9000 and all(row.split()[0] in ('setblock','fill','summon') for row in cmd)
    (folder/'common.mcfunction').write_text('\n'.join(cmd)+'\n','utf8')
    cmd.clear()
    finishing()
    street13.yard(h,variant)
    (folder/'finishing.mcfunction').write_text('\n'.join(cmd)+'\n','utf8')
    (folder/'tools.mcfunction').write_text('\n'.join(street13.welcome(h))+'\n','utf8')
    # Place layers from the bottom. Roof order grows from the supported edge.
    lines=[]
    for (x,y,z),(material,side) in sorted(shell.items(),key=lambda r:(r[0][1],r[1][0].startswith('@horn'),r[0][2],r[0][0])):
        lines.append(f'{X+x} {y} {z} {side} {material}')
    (world/'shelter.plan').write_text('\n'.join(lines)+'\n','ascii')
    print('Personal site:',len(lines),'blocks. One local save, three shelters.')
