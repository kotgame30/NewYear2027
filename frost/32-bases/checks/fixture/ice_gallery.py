"""Lower water gallery and the emergency route through the old shelter.

All positions are relative to three_homes.X. Only plan() adds witnessed
blocks to the owner's construction. The gallery belongs to the terrain
and stays in the world when the signed building comes down.
"""


def plan(h):
    # The workshop now borders the north face. Turn the original signed horn
    # towards the hall, with the same live cable riser behind it at z10.
    horn=h.shell.pop((-3,63,9))
    assert horn==('@horn_standard','north'),horn
    assert h.shell[-3,63,10][0]=='@cable_standard'
    h.place(-3,63,11,horn[0],'south')
    # The upper gate leaf is placed by the door item itself.
    for pos,material in (((4,61,10),'polished_deepslate'),((4,62,10),'@armour_glass'),
                         ((3,61,10),'polished_deepslate')):
        old=h.shell.pop(pos)
        assert old==(material,'north'),(pos,old)
    assert h.shell[3,61,12]==('@lamp_standard','up')
    for z in (11,10):
        h.cable(3,60,z)
        h.place(3,61,z,'@lamp_standard','up')
    h.place(4,61,10,'@hatch_standard')
    # A solid jamb hides the recessed light from outside, without covering
    # either of the two standing positions the alarm circuit will check.
    for y,material in enumerate(('@steel','chiseled_tuff_bricks','yellow_concrete',
                                 'polished_deepslate','polished_deepslate'),61):
        h.place(3,y,9,material)
    h.place(4,63,9,'yellow_concrete')
    h.place(4,64,9,'polished_deepslate')


def door(h,x,y,z,side):
    for i,half in enumerate(('lower','upper')):
        h.put(x,y+i,z,f'warped_door[facing={side},half={half},hinge=left]')


def wire(h,x,y,z,lining='polished_tuff'):
    h.cable(x,y,z)
    h.liner(lining)


def gallery(h):
    # Feet on y51. Four pilasters in an eight-by-eight wet room displace
    # four buckets on every course. Keep lights and coloured marks flush.
    h.fill(-8,49,10,7,57,30,'deepslate_bricks')
    h.fill(-7,50,11,6,50,29,'polished_andesite')
    h.fill(-7,51,11,6,55,29,'air')
    for y in range(51,56):
        h.rim(-4,y,12,5,21,'polished_deepslate' if y in (51,55) else 'tuff_bricks')
    h.fill(-3,50,13,4,50,20,'polished_tuff')
    h.rim(-3,50,13,4,20,'cyan_terracotta')
    for x in (-2,3):
        for z in (15,18):
            h.fill(x,51,z,x,55,z,'deepslate_tiles')
            h.put(x,52,z,'yellow_concrete')
            h.put(x,53,z,'waxed_cut_copper')
            h.put(x,54,z,'sea_lantern')
            h.put(x,55,z,'chiseled_tuff_bricks')
            h.put(x,50,z,'sea_lantern')
    for x in (-3,1):
        h.fill(x,52,12,x+2,54,12,'light_blue_stained_glass')
    for z in (13,17):
        h.fill(5,52,z,5,54,z+2,'light_blue_stained_glass')
    h.fill(-4,52,13,-4,54,15,'glass')
    h.fill(-3,52,21,1,54,21,'glass')
    for x in (-3,0,4):
        h.fill(x,56,12,x,56,21,'waxed_oxidized_cut_copper')
    for z in (13,16,20):
        h.fill(-4,56,z,5,56,z,'polished_tuff')
        h.put(0,56,z,'sea_lantern')
    # Flush opening and one-block sill. No slab within the measured floor.
    door(h,-4,51,16,'west')
    h.put(3,51,21,'yellow_concrete')
    door(h,3,52,21,'south')
    h.put(3,51,22,'polished_tuff_stairs[facing=north]')
    h.put(3,54,21,'sea_lantern')
    h.put(-4,53,16,'sea_lantern')
    h.put(-4,52,15,'tuff_bricks')
    h.sign(-5,52,15,['НИЖНИЙ ВХОД','Уровень пола','Вода за дверью'],'west','yellow')
    h.sign(4,53,22,['ВЕРХНИЙ ВХОД','Порог в блок','За дверью','водяной зал'],'south','yellow')

    # A dry walk all the way around the wet room, with a cabinet for
    # maintenance. There is a free working surface under the north window.
    for x,z in ((-6,13),(-6,17),(-7,21),(-3,11),(2,11),(6,13),(6,18)):
        h.put(x,54,z,'sea_lantern')
        h.put(x,55,z,'chain')
    h.fill(-7,51,11,-6,51,11,'waxed_cut_copper')
    h.put(-7,52,11,'lantern')
    h.put(-6,51,13,'spruce_stairs[facing=south]')
    h.fill(-8,52,12,-8,53,16,'polished_tuff')
    for z in (12,16,20):
        h.fill(-8,51,z,-8,54,z,'chiseled_tuff_bricks')
    h.crate(-7,51,15,['frostbases:cutters',('frostbases:repair_kit',2),
                      'frostbases:spanner','frostbases:tester'],'east')
    h.put(-7,52,15,'lantern')
    # The drain wheel faces south. A player can stand directly behind it.
    h.post(0,51,21,'sluice',face='north',line=6,levels=2,tank=96000,zone='"Галерея"')
    h.post(-1,51,21,'cistern',face='south',line=6,tank=56000,zone='"Запас"')
    h.post(1,51,21,'booster',face='south',line=6,zone='"Подъём"')
    h.put(-2,52,21,'tuff_bricks')
    h.sign(-2,52,22,['ВОДЯНОЙ ЗАЛ','Проверь объём','Слив воды','с этой стороны'],'south')


def ventilation(h):
    # The low manway opens by hand. A branch above the waterline can
    # continue to breathe even when the lower grille is under water.
    def port(x,y,z,face):
        h.post(x,y,z,'grille',face=face,line=6)
    def pipe(x,y,z,*sides):
        shape=','.join(d+'=true' for d in sides)
        h.put(x,y,z,'frostbases:duct[series=standard,'+shape+']{owner:[I;'+
              h.workshop.identity+'],post:{on:1b,line:6}}')
    # The still reads its mixture and sealed packets on the block entity.
    # Only the remaining portion count belongs to its station settings.
    h.kit(-6,51,18,'diffuser',face='east',
          extra='brew:4,packets:2,post:{line:6,mode:0,stock:2,on:1b,t:2,zone:"Туман"}')
    h.post(-5,51,21,'damper',face='south',line=6,mode=0)
    port(-5,51,22,'south')
    port(-4,51,18,'east')
    port(-4,54,19,'east')
    pipe(-5,51,18,'east','west','south')
    pipe(-5,51,19,'north','south','up')
    pipe(-5,51,20,'north','south')
    for y in (52,53):
        pipe(-5,y,19,'up','down')
    pipe(-5,54,19,'down','east','south')
    h.fill(-5,55,18,-5,55,21,'waxed_cut_copper')
    h.put(-5,52,22,'waxed_cut_copper')
    h.sign(-5,52,23,['СЕРВИС','Открой створку','Пригнись','у решётки'],'south')
    h.sign(-7,52,19,['ДЫМ →','Две порции','Вытяжка','у щитка'],'east')

    # A fourth mouth serves the workbench. Its short elbow and the long
    # upper run to the wet room share one reversible fan and one filter.
    for z in range(20,23):
        pipe(-5,54,z,'north','south')
    pipe(-5,54,23,'north','east')
    for x in range(-4,-1):
        pipe(x,54,23,'west','east')
    pipe(-1,54,23,'west','south')
    pipe(-1,54,24,'north','south')
    pipe(-1,54,25,'north','down')
    pipe(-1,53,25,'up','down','north')
    port(-1,53,24,'north')
    pipe(-1,52,25,'up','east')
    h.post(0,52,25,'blower',face='west',line=6,mode=0,zone='"Вытяжка"',
           air='{mix:4,cells:96,sealed:2,filter:384,recover:1b,quota:1}')


def workshop(h):
    # Each machine really holds its parts. Both initially preserve stored
    # power. Choosing one on the machine opens its claim on the batteries.
    # The distributor's upper contact is the only feed to all three loads.
    h.put(1,51,25,'waxed_cut_copper')
    for x in (1,2):
        for y in (52,53):
            wire(h,x,y,26,'waxed_cut_copper')
    h.kit(1,52,25,'fabricator',face='north',extra='workshop:{keepReserve:1b,jig:"LOGIC",'
          'bin0:{id:"frostbases:substrate",count:16},bin1:{id:"minecraft:redstone",count:16},'
          'bin2:{id:"minecraft:gold_nugget",count:16}}')
    h.kit(1,53,25,'charger',face='north',
          extra='workshop:{keepReserve:1b,bin0:{id:"frostbases:pack",count:1}}')
    h.kit(2,53,25,'lamp',face='north')
    h.fill(0,53,26,0,54,26,'polished_tuff')
    h.fill(1,54,26,3,54,26,'waxed_cut_copper')
    # The first notice is on the plinth. The others sit on the casing,
    # where the work lamp and charger cannot hide their bottom lines.
    h.put(0,53,25,'waxed_cut_copper')
    h.put(3,53,25,'yellow_concrete')
    h.sign(1,51,24,['1 · ПУСК ↑','Shift + ПКМ','Включи режим','«С резервом»'],'north','yellow')
    h.sign(0,53,24,['2 · ДЫМ','Тяга внизу','Shift + ПКМ','«Подача»'],'north')
    h.sign(3,53,24,['3 · СТОП','Потяни рычаг','Цех замрёт','Дым уйдёт'],'north','yellow')
    h.sign(2,52,25,['ВОЗВРАТ','Взведи рычаг','Центр щитка','«Верхняя» ↓'],'north')
    h.put(-3,52,25,'chiseled_tuff_bricks')
    h.sign(-3,52,24,['ДВА СТАНКА','Выбери один','Пайка внизу','Заряд сверху'],'north')
    # A real, parked coal engine can refill a depleted line. Its own
    # starter is accessible from the dry edge of the spring.
    wire(h,0,51,25,'waxed_cut_copper')
    h.kit(-1,51,25,'generator',face='west',primed=False,
          extra='enabled:0b,fuel:{id:"minecraft:coal",count:6}')


def refuge(h):
    # The lintel, approach and first turn are wired to a separate battery.
    # The crank faces the landing and is still reachable in a total outage.
    h.kit(4,53,27,'battery',face='east',charge=392000)
    h.kit(4,53,26,'lamp',face='north')
    h.kit(4,53,28,'crank',face='east')
    # The hand dynamo averages 3.2 FE/t. Drop both overhead lights
    # together to keep the 2 FE/t lintel lit and recharge even from empty.
    h.put(3,51,27,'chiseled_tuff_bricks')
    h.put(3,52,27,'waxed_cut_copper')
    h.kit(3,53,27,'distributor',face='south')
    h.sign(3,52,28,['ОДНА ЛАМПА','Средний вниз','Свет у двери','Крути динамо'],'south','yellow')
    for y in (54,55):
        wire(h,3,y,27,'yellow_concrete')
    wire(h,4,55,27,'yellow_concrete')
    for z in range(23,29):
        wire(h,5,55,z,'yellow_concrete')
    for z in (23,28):
        h.kit(5,54,z,'lamp',face='down')
    h.sign(5,52,25,['К ЛЕСТНИЦЕ','→','Дверь без тока'],'north')
    h.sign(4,52,29,['СВЕТ ВЫХОДА','Своя батарея','Щиток сзади','Динамо ↑'],'north','yellow')


def controls(h):
    # One main circuit, independent of the old shelter. The cut is above
    # the distributor. It must not be bypassed by a second adjacent cable.
    for z in range(18,25):
        wire(h,-6,50,z)
    for x in range(-5,4):
        wire(h,x,50,24,'yellow_concrete' if x in (-5,-2,1) else 'polished_tuff')
    for x in (0,1):
        for z in range(21,24):
            wire(h,x,50,z)
    for x,z in ((3,25),(3,26),(2,27),(2,28),(1,28),(0,28)):
        wire(h,x,50,z)
    for z in (25,26,27):
        wire(h,0,50,z)
    # The main feeder goes under the dry floor. The hatch works by hand.
    h.fill(2,51,26,6,55,26,'polished_tuff')
    h.fill(2,51,27,2,55,29,'tuff_bricks')
    h.fill(3,53,26,5,53,26,'yellow_concrete')
    h.kit(4,51,26,'hatch',face='north')
    h.post(3,51,26,'escape',face='north',line=6,mode=3,seconds=2,zone='"Промывка"')
    h.kit(2,51,26,'distributor',face='north')
    wire(h,2,51,27)
    for x in (-5,0,5):
        h.fill(x,55,22,x,55,29,'polished_deepslate')
    for x,z in ((-5,27),(0,27)):
        h.put(x,54,z,'lantern[hanging=true]')
    workshop(h)
    refuge(h)
    h.kit(1,51,28,'battery',face='north',charge=405000)
    h.kit(0,51,28,'battery',face='north',charge=405000)
    # Dry refuge. The two-by-two spring is real and is not connected
    # to the meter. Refilling takes actual buckets carried by the player.
    h.fill(-5,50,26,-2,50,29,'waxed_weathered_cut_copper')
    h.fill(-4,49,27,-3,49,28,'sea_lantern')
    h.fill(-4,50,27,-3,50,28,'water')
    h.crate(-2,51,29,[('bucket',3),'frostbases:pack',('frostbases:air_filter',3),
                      ('frostbases:mist_dose',4),('bread',4)],'north')
    h.put(-1,51,29,'crafting_table')
    h.put(-2,52,29,'lantern')
    h.crate(-6,51,28,['shield','frostbases:respirator','frostbases:air_filter',
                      'frostbases:repair_kit',('baked_potato',4)],'south')
    for x,z in ((4,24),(4,25),(4,26),(4,27),(5,27),(6,27)):
        h.put(x,50,z,'yellow_concrete')
    h.fill(-4,51,25,-3,51,25,'polished_deepslate_slab[type=top]')
    h.put(-4,52,25,'lantern')


def slope(h):
    # The existing trunks stay rooted. A descending edge of tuff below the
    # lookout gives way to white drifts on the west and a visible walk up.
    for x in range(-8,7):
        for z in range(21,31):
            if (x,z) in ((-8,24),(3,26)) or x>=4 and z>=27:
                continue
            height=min(6,z-20,31-z+1,8-max(0,abs(x+3)-1)*2)
            if x>0:
                height=min(height,6-x,30-z)
            if x>=2 and z<=23:
                height=0
            if height<1:
                continue
            if height>1:
                h.fill(x,61,z,x,59+height,z,'tuff' if (3*x+z)%4 else 'andesite')
            h.put(x,60+height,z,'snow_block')
            if height<6:
                h.put(x,61+height,z,'snow[layers='+str(1+(2*x+z)%4)+']')
    h.fill(-5,62,26,-2,65,29,'tuff_bricks')
    # Four more steps rise past the treetops. Keep glass and lamps out
    # of the central stroke of the roof at normal player eye height.
    h.fill(-6,67,25,-2,74,29,'air')
    h.fill(-5,66,26,-2,66,29,'spruce_planks')
    for x in (-6,-2):
        for z in (26,29):
            h.fill(x,64,z,x,70 if x==-6 or z==26 else 67,z,'stripped_spruce_log')
    h.fill(-6,69,26,-2,69,27,'spruce_log[axis=x]')
    h.fill(-6,70,26,-2,70,27,'spruce_planks')
    h.fill(-6,65,28,-6,69,28,'stripped_spruce_log')
    h.put(-6,70,28,'spruce_stairs[facing=north]')
    for x in range(-5,-2):
        y=64-x
        h.fill(x,66,28,x,y-1,28,'tuff_bricks')
        h.put(x,y,28,'spruce_stairs[facing=west]')
        h.put(x,y,29,'stripped_spruce_log')
        h.put(x,y+1,29,'spruce_fence')
    for x in (-6,-2):
        h.put(x,71,26,'spruce_fence')
        h.put(x,72,26,'lantern')
    for x in (-5,-4,-3):
        h.put(x,71,26,'spruce_slab')
    h.fill(-6,70,29,-6,71,29,'spruce_fence')
    h.fill(-7,66,28,-7,70,28,'stripped_spruce_log')
    h.put(-7,71,28,'spruce_fence')
    h.put(-5,71,29,'lantern')
    h.put(-2,71,27,'spruce_fence')
    h.crate(-6,71,27,['spyglass'],'east')
    h.put(3,61,29,'polished_tuff_stairs[facing=north]')
    for x in range(-2,4):
        top=64-x
        if top>61:
            h.fill(x,61,28,x,top-1,28,'tuff_bricks')
        h.put(x,top,28,'polished_tuff' if x==3 else 'polished_tuff_stairs[facing=west]')
        if top<67:
            h.fill(x,top+1,28,x,min(top+3,67),28,'air')
    h.fill(3,62,29,3,64,29,'air')
    h.fill(3,61,30,3,63,30,'air')
    h.put(3,60,30,'gravel')


def descent(h):
    # Two runs with a lit landing. The first three blocks are just west
    # of the old wall. The longer flight turns inside the gallery shell.
    h.fill(-8,56,21,-7,57,21,'polished_tuff')
    h.fill(-8,58,21,-7,60,21,'air')
    # Carry the drift on a real stone lintel across the turn.
    h.put(-7,61,21,'chiseled_tuff_bricks')
    for i in range(3):
        y,z=60-i,18+i
        h.fill(-8,y+1,z,-8,y+3,z,'air')
        h.put(-8,y,z,'polished_tuff_stairs[facing=north]')
    h.put(-8,57,21,'sea_lantern')
    h.fill(-8,58,22,-8,60,22,'tuff_bricks')
    h.fill(-8,58,23,-8,60,23,'polished_tuff')
    h.sign(-8,59,21,['ВОДЯНОЙ ЗАЛ','Вниз по свету','Щит у входа'],'north','yellow')
    h.fill(-6,51,22,-6,57,27,'tuff_bricks')
    # A two-high dry service shortcut fits under the head of the stairs.
    h.fill(-6,51,22,-6,52,23,'air')
    h.put(-6,53,22,'sea_lantern')
    h.fill(-6,53,24,-6,55,26,'light_blue_stained_glass')
    h.sign(-5,52,26,['КОНЧИЛСЯ ТОК','Мотор у воды','Щёлкни рычаг','Уголь внутри'],'east')
    for i in range(7):
        y,z=57-i,22+i
        if y>51:
            h.fill(-7,51,z,-7,y-1,z,'polished_deepslate')
        h.fill(-7,y+1,z,-7,y+3,z,'air')
        h.put(-7,y+4,z,'polished_tuff')
        h.put(-7,y,z,'polished_tuff_stairs[facing=north]')
        if i%3==0:
            h.put(-8,y+1,z,'sea_lantern')
    h.put(-7,54,29,'sea_lantern')
    h.put(-7,55,29,'tuff_bricks')
    h.sign(-6,52,28,['СУХОЙ ПОСТ','Щит и маска','в бочке','Возьми запас'],'south')


def egress(h):
    # The street hatch is on a different level from the emergency door.
    # A full standing block north of it lets a climber step off the ladder.
    h.fill(4,61,27,7,63,29,'tuff_bricks')
    h.fill(4,64,27,7,64,30,'polished_deepslate')
    h.fill(4,65,27,7,65,30,'snow')
    h.fill(6,61,28,6,63,29,'air')
    h.fill(6,61,30,6,63,30,'air')
    for x in (5,7):
        h.fill(x,61,30,x,63,30,'chiseled_tuff_bricks')
        h.put(x,61,30,'waxed_cut_copper')
    h.put(6,63,30,'yellow_concrete')
    h.put(6,63,29,'sea_lantern')
    h.put(6,60,29,'polished_tuff')
    h.put(6,60,30,'polished_tuff')
    door(h,6,61,30,'south')
    h.fill(6,51,28,6,60,28,'air')
    h.fill(7,51,28,7,61,28,'polished_deepslate')
    for y in (52,56,60):
        h.put(7,y,28,'sea_lantern')
    h.fill(6,51,28,6,61,28,'ladder[facing=west]')
    h.fill(4,61,29,4,62,29,'waxed_cut_copper')
    h.sign(4,62,30,['НА СКЛОН','Смотровая','←'],'south','yellow')
    h.sign(5,62,30,['СУХОЙ СПУСК','К галерее','→'],'south')
    h.sign(5,52,29,['ВЫХОД','По скобам','←'],'north')


def install(h):
    # The unregistered stone jamb at x6 stays with the wayfinding sign.
    h.sign(5,62,11,['← ВЫХОД','Иди к лампам','Ручная дверь'],'west','yellow')
    gallery(h)
    ventilation(h)
    controls(h)
    slope(h)
    descent(h)
    egress(h)
