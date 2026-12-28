"""Two working shops on the north spur of the disposable winter yard.

Local x is relative to the square, as in three_homes. All devices are ordinary
placed blocks. Nothing here ticks, makes a claim, resets supplies or runs again.
"""
import json
import ranges
import street13
import workshop
from ranges import B, I

WEST=-23
EAST=-3
BACK=-34
FRONT=-19
SILVER="polished_andesite"
IRON="iron_block"
RIM="polished_deepslate"
VIOLET="purple_terracotta"
BRONZE="waxed_cut_copper"
GREEN="waxed_oxidized_cut_copper"
WHITE="smooth_quartz"


def sign(h,x,y,z,side,head,*lines,tone="white"):
    # Leave some space for wider Cyrillic glyphs on a vanilla wall sign.
    assert len(lines)<=3 and max(map(len,[head,*lines]))<=15,(head,lines)
    h.sign(x,y,z,[head,*lines],side,tone)


def road(h):
    p,f=h.put,h.fill
    f(-30,57,-36,4,59,-14,"stone")
    f(-30,60,-36,4,60,-14,"snow_block")
    f(-30,61,-36,4,80,-14,"air")
    # The existing three-wide plank road meets two shorter walks.
    f(-12,60,-34,-10,60,-14,"spruce_planks")
    f(-15,60,-34,-11,60,-18,"polished_tuff")
    f(-24,60,-17,-2,60,-15,"spruce_planks")
    for x in (WEST,EAST):
        f(x-2,60,-18,x+2,60,-17,"stripped_spruce_log[axis=x]")
        for dx in (-4,4):
            p(x+dx,61,-18,"snow[layers=2]")
        for dx in (-5,5):
            p(x+dx,61,-15,RIM)
            p(x+dx,62,-15,"lantern")
    for x in range(-23,-2,4):f(x,60,-17,x,60,-15,"stripped_spruce_log[axis=z]")
    # Outside the sightline of either ground-level door.
    for z in (-32,-28,-20):
        f(-14,60,z,-12,60,z,"tuff_bricks")
        for x in (-15,-11):
            p(x,61,z,RIM)
            p(x,62,z,"lantern")
    for x,z,d in ((-27,-14,2),(-29,-16,3),(-17,-18,2),(-14,-14,1),(-7,-14,2),
                  (1,-18,3),(3,-15,2),(4,-17,4),(-26,-35,2),(-18,-35,4),(1,-35,2)):
        p(x,61,z,"snow[layers="+str(d)+"]")


def floor(h,x,skin,band):
    p,f=h.put,h.fill
    f(x-7,60,BACK,x+7,60,FRONT,RIM)
    f(x-6,60,BACK+1,x+6,60,FRONT-1,skin)
    for dx in (-5,5):
        f(x+dx,60,-32,x+dx,60,-21,band)
    for z in (-31,-27,-23,-20):
        f(x-5,60,z,x+5,60,z,band)
        for dx in (-5,5):p(x+dx,60,z,"chiseled_tuff_bricks")
    for z in (-29,-25):
        f(x-3,60,z,x+2,60,z,"smooth_stone")
    for dx in (-2,2):
        f(x+dx,60,-21,x+dx,60,FRONT,"polished_blackstone")
        for z in (-21,-19):p(x+dx,60,z,"ochre_froglight")


def arch(h):
    """Cold rolled-steel hangar. Five stepped frames carry a light roof."""
    p,f=h.put,h.fill
    x=WEST
    floor(h,x,"smooth_stone",SILVER)
    for signum in (-1,1):
        a=x+7*signum
        f(a,61,BACK,a,65,FRONT,SILVER)
        f(a,62,BACK+1,a,64,FRONT-1,"light_blue_stained_glass")
        for z in (BACK,-30,-26,-22,FRONT):
            f(a,61,z,a,65,z,RIM)
            p(a,64,z,"yellow_terracotta")
        # Continuous metal ribs and transparent clerestory bays between them.
        for off,base,top in ((7,65,65),(6,65,66),(5,66,67),(4,67,68),(3,68,69)):
            a=x+off*signum
            f(a,base,BACK,a,top,FRONT,"light_gray_concrete")
            if off==4:f(a,base,-33,a,top,-20,"glass")
            for z in (BACK,-30,-26,-22,FRONT):
                f(a,base,z,a,top,z,SILVER)
                if off==5:p(a,base-1,z,"sea_lantern")
            if off in (6,3):f(a,top+1,BACK,a,top+1,FRONT,"snow")
    f(x-2,69,BACK,x+2,69,FRONT,IRON)
    f(x-1,69,BACK+1,x+1,69,FRONT-1,"glass")
    for z in (BACK,-30,-26,-22,FRONT):
        f(x-2,69,z,x+2,69,z,SILVER)
        f(x-2,68,z,x+2,68,z,"polished_andesite_slab[type=top]")
        for dx in (-2,2):
            p(x+dx,68,z,IRON)
            p(x+dx,67,z,"lantern[hanging=true]")
    f(x-6,61,BACK,x+6,65,BACK,SILVER)
    f(x-5,62,BACK,x+5,64,BACK,"light_blue_stained_glass")
    for a in (x-3,x,x+3):f(a,61,BACK,a,65,BACK,RIM)
    for z in (BACK,FRONT):
        for off,y in ((5,66),(4,67),(3,68)):
            f(x-off,y,z,x+off,y,z,"light_gray_concrete")
        f(x-6,65,z,x+6,65,z,RIM)
    for a in (x-6,x+3):
        f(a,61,FRONT,a+3,64,FRONT,IRON)
        f(a+1,62,FRONT,a+2,63,FRONT,"light_blue_stained_glass")
        f(a,64,-18,a+3,64,-18,"polished_andesite_stairs[facing=north]")
        f(a,61,-18,a+3,61,-18,"polished_andesite_slab")
    f(x-2,64,FRONT,x+2,64,FRONT,"yellow_terracotta")
    for dx in (-2,2):
        f(x+dx,61,FRONT,x+dx,63,FRONT,RIM)
        p(x+dx,64,FRONT,"ochre_froglight")
    # A dimensional enamel badge. Its cut-out is open to the lit background.
    glyph=("..###..",".##.##.","##..###","#..####","##...##",".##.##.","..###..")
    for row,line in enumerate(glyph):
        y=70-row
        w=1 if row in (0,6) else 2 if row in (1,5) else 3
        f(x-w,y,-19,x+w,y,-19,IRON)
        for i,k in enumerate(line):
            if k=="#":p(x+i-3,y,-18,"black_concrete")
    p(x-1,67,-19,"sea_lantern")
    f(x-1,71,-19,x+1,71,-18,"snow")
    # Service opening on the east jamb. Only the manual hatch occupies it.
    f(-16,61,-26,-16,62,-26,"air")
    h.kit(-16,61,-26,"hatch",B,"east")
    p(-16,63,-26,"ochre_froglight")
    sign(h,-15,63,-26,"east","ПРОХОДНАЯ","Открой люк","и следи","за сканером",tone="yellow")
    sign(h,x-3,62,-18,"south","ЦЕХ ГРЮ","Пуск мотора","Рычаг внизу",tone="yellow")
    sign(h,x+3,62,-18,"south","Сменная","бригада","Обойди сейф")


def company(h):
    """Two lines of illuminated enamel type bolted just ahead of the lintel.
    The lettering is static. No marker, interaction box or command is needed."""
    p,f=h.put,h.fill
    # The middle of the opening is -3.5, half a block west of the tower axis.
    f(-8,65,-18,0,66,-18,"purple_concrete")
    f(-8,67,-18,0,67,-18,"waxed_oxidized_cut_copper_slab")
    for a,d in ((-9,1),(1,-1)):
        f(a,64,-18,a,66,-18,BRONZE)
        p(a,65,-18,"verdant_froglight")
        p(a,67,-18,"waxed_cut_copper_slab")
        p(a+d,67,-18,BRONZE)
        for i in (1,2):p(a+i*d,64,-18,GREEN)
        for y in (64,66):p(a,y,-17,"polished_blackstone_button[face=wall,facing=south]")
    # A south-facing panel at z=-18 ends at -17. Leave 1/32 of a block
    # between paint and boards. Fixed UUIDs prevent duplicate lettering.
    for no,(label,colour,y,sx,sy) in enumerate((
            ("ФУФЕЛШМЕРТЦ","#80ffe1",65.95,3.98,3.98),
            ("ПАКОСТИНКОРПОРЕЙТЕД","#affff0",65.04,2.77,3.24))):
        text=json.dumps(dict(text=label,color=colour,bold=no==0),ensure_ascii=False,separators=(',',':'))
        h.cmd.append(f"summon minecraft:text_display {h.X-3.5} {y} -16.96875 "+
            "{UUID:[I;874205,397611,-250187,"+str(19022+no)+"],"+
            "billboard:fixed,alignment:center,background:0,line_width:200,"+
            "brightness:{sky:14,block:14},width:9f,height:1.2f,"+
            "transformation:{translation:[0f,0f,0f],left_rotation:[0f,0f,0f,1f],"+
            "right_rotation:[0f,0f,0f,1f],scale:["+str(sx)+"f,"+str(sy)+"f,1f]},"+
            "text:'"+text+"'}")


def tower(h):
    """An offset upper storey and a flared, eccentric illuminated crown."""
    p,f=h.put,h.fill
    x=EAST
    floor(h,x,WHITE,"waxed_exposed_cut_copper")
    for a in (-10,4):
        f(a,61,BACK,a,66,FRONT,VIOLET)
        f(a,62,-33,a,64,-20,"purple_stained_glass")
        f(a,65,-33,a,65,-20,GREEN)
        for z in (BACK,-31,-27,-23,FRONT):
            f(a,61,z,a,65,z,WHITE)
            p(a,65,z,BRONZE)
    for z in (BACK,FRONT):
        f(-9,61,z,3,65,z,"quartz_bricks")
        f(-8,62,z,2,64,z,"pink_stained_glass")
        for a in (-9,-6,-2,3):
            f(a,61,z,a,66,z,"chiseled_quartz_block")
            p(a,65,z,BRONZE)
        f(-10,65,z,4,65,z,VIOLET)
    f(-5,61,FRONT,-3,64,FRONT,"air")
    f(-6,64,-18,-2,65,-18,RIM)
    f(-5,64,-18,-3,64,-18,"pearlescent_froglight")
    for a in (-6,-2):
        f(a,61,-18,a,63,-18,"quartz_pillar")
        p(a,63,-18,BRONZE)
    f(-10,66,BACK,4,66,FRONT,"purpur_block")
    for z in (-32,-28,-24,-20):
        f(-9,65,z,3,65,z,"purpur_slab[type=top]")
        for a in (-8,-3,2):
            p(a,65,z,"pearlescent_froglight")
            p(a,64,z,"end_rod[facing=down]")
    for a in (-8,2):
        f(a,66,-33,a+1,66,-20,"glass")
    # A brass frame around the tall office above the glazed machine hall.
    f(-6,67,-30,0,71,-22,VIOLET)
    f(-5,67,-29,-1,70,-23,"air")
    for z in (-30,-22):
        f(-5,67,z,-1,70,z,"black_stained_glass")
        f(-5,68,z,-1,68,z,GREEN)
        for a in (-6,0):f(a,67,z,a,71,z,BRONZE)
    for a in (-6,0):
        f(a,68,-29,a,70,-23,"purple_stained_glass")
        f(a,68,-29,a,68,-23,GREEN)
    f(-4,70,-27,-2,70,-26,"pearlescent_froglight")
    # Rounded overhang, shifted in two steps towards the open road.
    for y,w,r,b,c in ((71,4,5,-25,VIOLET),(72,5,6,-25,"purpur_block"),
                       (73,6,6,-25,GREEN),(74,6,6,-25,"lime_terracotta"),
                       (75,5,6,-25,VIOLET),(76,4,5,-25,"purple_concrete"),
                       (77,2,3,-25,VIOLET)):
        f(x-w,y,b-r+2,x+w,y,b+r-2,c)
        f(x-w+1,y,b-r+1,x+w-1,y,b+r-1,c)
        f(x-w+2,y,b-r,x+w-2,y,b+r,c)
    for a in (-7,-5,-3,-1,1):
        p(a,73,-20 if a in (-7,1) else -19,"verdant_froglight")
    f(-5,78,-26,-1,78,-24,"snow")
    for a in (-5,-2):
        f(a,77,-25,a,78,-25,BRONZE)
        p(a,79,-25,"lightning_rod[facing=up]")
    # Exterior condenser and a high second pipe give the skyline a clear right side.
    for a,z,y in ((2,-22,70),(3,-24,71)):
        f(a,67,z,a,y,z,"waxed_weathered_copper")
        p(a,y,z,BRONZE)
        p(a,y+1,z,"lightning_rod[facing=up]")
    f(-10,61,-24,-10,62,-24,"air")
    h.kit(-10,61,-24,"hatch",I,"west")
    p(-10,63,-24,"pearlescent_froglight")
    sign(h,-9,62,-18,"south","ФУФЕЛШМЕРТЦ","ПАКОСТ-","ИНКОРПОРЕЙТЕД",tone="aqua")
    sign(h,3,62,-18,"south","ЖМИ НА КРЕСТ","Пустой рукой","Это муляж",tone="yellow")
    company(h)


def bus(h,s,start,stop,risers):
    """Rear bus at y59 with vertical leads and short branches.
    A physical wire replaces each floor tile at a feed-through only once.
    """
    laid={(x,59,-29) for x in range(start,stop+1)}
    for x,z,y in risers:
        assert start<=x<=stop
        laid.update((x,59,j) for j in range(min(-29,z),max(-29,z)+1))
        laid.update((x,j,z) for j in range(60,y+1))
    for x,y,z in sorted(laid,key=lambda q:q[1]):
        if y==59:ranges.cable(h.X+x,y,z,s)
        else:
            skin=("polished_andesite" if s==B else WHITE) if y==60 else (SILVER if s==B else BRONZE)
            street13.wall_wire(h,x,y,z,s,skin)


def display(h,x,s):
    # Unregistered housings for inspection. No base IDs, personal items or
    # real vault claims. The free-standing display backs face the entrance.
    ranges.shelter(h.X+x+1,61,-25,s)
    ranges.shelter(h.X+x-1,61,-25,s,True)
    for dx in (-2,-1,1):
        h.put(x+dx,60,-25,"polished_tuff" if s==B else "purpur_pillar")
    for dx in (-3,2):
        h.put(x+dx,60,-25,"sea_lantern" if s==B else "pearlescent_froglight")


def crew(h):
    p,f=h.put,h.fill
    bus(h,B,-29,-18,((-28,-29,61),(-24,-29,60),(-22,-29,60),(-19,-29,60),
                     (-29,-22,62),(-19,-25,60),(-22,-33,62),(-18,-33,62)))
    coal='fuel:{id:"minecraft:coal",count:6}'
    h.kit(-27,61,-29,"generator",B,"south",primed=False,extra=coal)
    h.kit(-24,61,-29,"battery",B,"south",charge=235000)
    h.kit(-22,61,-29,"cell",B,"south",charge=41000)
    # The demonstrator has no cartridge, attack, selected target or fake
    # permission. Its hand release will only work after receiving real FE.
    street13.station(h,-19,61,-29,"dummy","south",B,4,mountVersion=1,
                      mountBy="[I;"+workshop.identity+"]",zone='"Обеденный пост"')
    display(h,WEST,B)
    # The lever and the horn share a wall. It contacts the horn directly
    # without placing any test block in front of the carriage or its button.
    f(-29,61,-21,-29,63,-21,SILVER)
    p(-29,63,-22,IRON)
    street13.station(h,-28,62,-22,"horn","east",B,1,zone='"Сигнальная"')
    p(-28,62,-21,"lever[face=wall,facing=east]")
    sign(h,-28,63,-21,"east","БИ-ДО","Дай сигнал","рычагом",tone="yellow")
    p(-29,64,-21,"ochre_froglight")
    # Clean extraction only. Both the rear mask and side lever are in reach.
    street13.station(h,-19,61,-25,"blower","south",B,3,0,
                     air="{filter:1400,recover:1b,quota:1}",zone='"Обдув"')
    street13.station(h,-19,61,-24,"duct","north",B)
    street13.station(h,-19,61,-23,"damper","south",B)
    street13.station(h,-19,61,-22,"grille","south",B)
    f(-17,61,-23,-17,62,-23,RIM)
    p(-17,63,-23,"lantern")
    sign(h,-18,62,-23,"west","ВЫТЯЖКА","Прикрой","заслонку",tone="aqua")
    p(-17,61,-29,RIM)
    p(-17,62,-29,"light_gray_concrete")
    sign(h,-17,62,-28,"south","МАКЕТ","Нажми корпус","«Проверить»",tone="yellow")
    # Lighting and a single refill box, clear of the service side.
    street13.bench_box(h,-29,61,-27,[("coal",12),"frostbases:tester","frostbases:spanner",
         "frostbases:air_filter","frostbases:respirator",("@cable",4),"@lamp"],"east",B)
    p(-29,62,-27,"lantern")
    p(-29,61,-28,"crafting_table")
    p(-29,61,-29,"polished_andesite")
    p(-29,61,-30,"polished_tuff")
    p(-29,62,-30,"polished_tuff")
    sign(h,-28,62,-30,"east","МОТОР","Уголь в топку","Рычаг внизу")
    for a in (-28,-26):
        f(a,61,-33,a,62,-33,"bookshelf")
    p(-27,61,-33,"cartography_table")
    p(-27,62,-33,"lantern")
    assembly(h)


def assembly(h):
    """One rack of consumables, one actual soldering head, a real collection bin.
    A powered lever stops the bench on arrival, including on a later save.
    """
    p,f=h.put,h.fill
    for x in (-24,-20):
        f(x,61,-33,x,64,-33,RIM)
        p(x,62,-33,"yellow_terracotta")
        p(x,64,-32,"ochre_froglight")
        p(x,63,-32,"iron_bars")
    f(-24,65,-32,-20,65,-32,"polished_andesite_slab")
    for x in (-23,-21):
        f(x,61,-33,x,63,-33,SILVER)
        p(x,64,-33,IRON)
        p(x,64,-32,"iron_bars")
    sign(h,-23,63,-32,"south","ПЛАТЫ","Сырьё сверху","Готовые внизу",tone="yellow")
    sign(h,-21,63,-32,"south","РЫЧАГ","Вверх — пуск","Вниз — пауза")
    # Release the redstone brake for 24 jobs. Each solder cycle uses a
    # substrate, a dust and a nugget. The hopper below takes out three boards.
    p(-21,62,-32,"lever[face=wall,facing=south,powered=true]")
    h.crate(-23,61,-32,[],"south")
    p(-22,61,-32,"hopper[facing=west]")
    # Keep both bulk materials in the jig. The hopper replenishes the gold
    # contact one at a time, so it cannot starve the other two slots.
    jig=('workshop:{jig:"LOGIC",auto:1b,bin0:{id:"frostbases:substrate",count:24},'
         'bin1:{id:"minecraft:redstone",count:24},bin2:{id:"minecraft:gold_nugget",count:2}}')
    h.kit(-22,62,-32,"fabricator",B,"south",extra=jig)
    p(-22,63,-32,"hopper[facing=down]")
    h.crate(-22,64,-32,[("gold_nugget",22)],"south")
    # Keep the placard off the electrician's shoulder even at arm's length.
    sign(h,-24,62,-32,"south","ВЫДАЧА →","Бананы тут","не паять",tone="aqua")
    # A separate dock for the portable pack, never siphoning a part off the line.
    h.crate(-18,61,-32,["frostbases:pack"],"south")
    h.kit(-18,62,-32,"charger",B,"south")
    f(-17,61,-33,-17,63,-33,RIM)
    p(-17,63,-32,"ochre_froglight")
    sign(h,-17,62,-32,"south","ЗАРЯДКА","Батарейка","в ящике")


def laboratory(h):
    p,f=h.put,h.fill
    bus(h,I,-9,3,((-8,-29,61),(-4,-29,60),(-1,-29,61),
                  (-7,-22,60),(-9,-21,62),(1,-24,60),(2,-21,61),
                  (-8,-32,61),(-7,-32,61),(3,-32,62),(3,-31,62)))
    coal='fuel:{id:"minecraft:coal",count:6}'
    h.kit(-7,61,-29,"turbo",I,"south",primed=False,extra=coal)
    h.kit(-4,61,-29,"bank",I,"south",charge=506000)
    h.kit(0,61,-29,"generator",I,"south",primed=False,extra=coal)
    display(h,EAST,I)
    # A portable source, a hand crank and a small wall fitting, each carrying
    # a different optional reaction. The lamp draws from the actual bank.
    h.kit(-7,61,-22,"cell",I,"south",charge=38000)
    h.kit(-8,62,-21,"lamp",I,"east")
    h.kit(1,61,-24,"crank",I,"west")
    f(3,61,-21,3,63,-21,BRONZE)
    h.kit(2,62,-21,"inlet",I,"west",extra="tap:2,enabled:1b")
    sign(h,2,63,-21,"west","КРЕСТИК","Вот теперь","точно нажми",tone="aqua")
    street13.bench_box(h,3,61,-27,[("coal",12),"frostbases:tester","frostbases:spanner",
           ("@cable",4),"@lamp","@meter","@call"],"west",I)
    p(3,62,-27,"lantern")
    f(3,61,-29,3,62,-29,VIOLET)
    sign(h,3,62,-28,"south","МОТОР","Пуск справа","Крест слева",tone="aqua")
    drinks(h)
    f(-9,61,-27,-9,62,-27,VIOLET)
    sign(h,-8,62,-27,"east","ЯДРО","Смотри","на шторку","после отсчёта",tone="aqua")


def drinks(h):
    """A frosted counter with an independent, manual-only snow nozzle.
    The mixing tray is below the discharge, clear of the plume and viewfinder.
    """
    p,f=h.put,h.fill
    # The physical camera looks along the counter. Only the matching local
    # monitor can request its view through the ordinary station protocol.
    f(-9,61,-33,-6,63,-33,VIOLET)
    for x in (-9,-6):
        f(x,61,-32,x,62,-32,GREEN)
        p(x,63,-32,"verdant_froglight")
    street13.station(h,-8,62,-32,"viewer","south",I,5,zone='"Дегустация"')
    h.kit(-7,62,-32,"dispatch",I,"south",
          extra='aerial:1b,post:{line:5,mode:0,stock:0,on:1b,t:2,zone:"Стойка"}')
    sign(h,-8,63,-32,"south","КАМЕРА","Кто взял лёд?",tone="aqua")
    sign(h,-7,63,-32,"south","АНТЕННА","Ищет алиби")
    street13.station(h,3,63,-31,"periscope","west",I,5,0,
                     angle=5,pitch=3,drive=0,zone='"Над стойкой"')
    # Copper rails, the recipe shelf and two cooling coils share a low bench.
    f(-5,61,-33,3,61,-33,VIOLET)
    f(3,62,-33,3,63,-33,BRONZE)
    f(-5,61,-32,2,61,-32,"waxed_cut_copper")
    f(-5,64,-33,2,64,-33,"waxed_cut_copper_slab[type=top]")
    for x in (-5,-2,2):
        p(x,62,-33,GREEN)
        p(x,63,-33,BRONZE)
        p(x,64,-33,"pearlescent_froglight")
    for x in (-4,0):
        f(x,62,-33,x,63,-33,"cyan_stained_glass")
        p(x,64,-32,BRONZE)
        p(x,63,-32,"end_rod[facing=down]")
    p(-5,61,-32,"crafting_table")
    p(-5,62,-32,"potted_allium")
    p(-4,62,-32,"lantern")
    # Water and ordinary slowness potions can be removed and used normally.
    bottles=','.join('{Slot:'+str(i)+'b,id:"minecraft:potion",count:1,'+
                     'components:{"minecraft:potion_contents":{potion:"minecraft:'+v+'"}}}'
                     for i,v in enumerate(("slowness","water","slowness")))
    p(-3,62,-32,"brewing_stand[has_bottle_0=true,has_bottle_1=true,has_bottle_2=true]{Items:["+bottles+"]}")
    h.crate(-2,61,-32,[("frostbases:mist_dose",3),("glass_bottle",3),("honey_bottle",2)],"south")
    sign(h,-2,62,-32,"south","БАР СО ЛЬДОМ","Лёд бесплатный","Стакан свой",tone="aqua")
    p(-1,61,-32,"water_cauldron[level=3]")
    f(0,61,-32,1,61,-32,"packed_ice")
    h.kit(2,62,-32,"diffuser",I,"west",
          extra='brew:1,post:{line:6,mode:0,stock:6,on:1b,t:2,zone:"Со льдом"}')
    sign(h,2,63,-32,"south","ИНЕЙ","Правое колесо","Пуск вручную",tone="yellow")


def install(h):
    begin=len(h.cmd)
    road(h)
    arch(h)
    tower(h)
    crew(h)
    laboratory(h)
    for row in h.cmd[begin:]:
        cmd=row.split()
        if cmd[0]=="summon":
            assert cmd[1]=="minecraft:text_display" and float(cmd[2])==h.X-3.5
            assert 65<=float(cmd[3])<=66 and float(cmd[4])==-16.96875
            continue
        assert cmd[0] in ("setblock","fill")
        for i in ((1,4) if cmd[0]=="fill" else (1,)):
            x,y,z=map(int,cmd[i:i+3])
            assert -30<=x-h.X<=4 and 57<=y<=80 and -36<=z<=-14,row
