"""An empty flat world with equipment, benches and separated firing lanes.
No cloned buildings or inventories. Only the disposable single-player fixture
can run the installation steps. The distributable mod has no field commands.
"""
from pathlib import Path
import json
from textwrap import wrap

import workshop
import ranges
import three_homes as h
import street13 as street
from field14_catalog import (N,B,I, TWO,WALL,STATION, MATERIALS,gallery,
                             write_index, target)
from three_homes import put as p, fill as f, sign, kit, cmd

SKIN="smooth_stone"
LINE="polished_andesite"
STONE="polished_tuff"
DARK="polished_deepslate"
COPPER="waxed_cut_copper"
GREEN="waxed_oxidized_cut_copper"
LIT="sea_lantern"
STOPS=[]
HERE=Path(__file__).resolve().parent
INDEX=HERE.parent/'field14/resources/field14.tsv'


def stop(group,code,key,title,note,x,z,yaw=0,pitch=11,y=61):
    STOPS.append((group,code,key,title,note,x+.5,y,z+.5,yaw,pitch))


def wire(x,y,z,s=N,skin=None):
    ranges.cable(x+h.X,y,z,s)
    if skin:h.liner(skin)


def line(x,z,X,Z,s=N,y=60,skin=LINE):
    assert x==X or z==Z
    for i in range(min(x,X),max(x,X)+1):
        for j in range(min(z,Z),max(z,Z)+1):
            wire(i,y,j,s,skin)


def post(x,y,z,kind,s=N,side='north',channel=0,mode=0,enabled=True,**data):
    street.station(h,x,y,z,kind,side,s,channel,mode,**data)
    if not enabled:
        assert 'on:1b' in cmd[-1]
        cmd[-1]=cmd[-1].replace('on:1b','on:0b')
    if kind=='cut_gate':
        p(x,y+1,z,'frostbases:power_foot[facing='+side+',assembled=false,extension=2]')


def box(x,z,goods,s=N,face='up',y=61):
    street.bench_box(h,x,y,z,goods,face,s)


def card(x,z,lines,side='north',tone='white',mat=STONE):
    """Fixed sign at the edge, never in front of a handle or a shot."""
    dx,dz=dict(north=(0,-1),south=(0,1),east=(1,0),west=(-1,0))[side]
    assert len(lines)<=4
    p(x,61,z,mat)
    p(x,62,z,DARK)
    p(x,63,z,'polished_tuff_slab')
    sign(x+dx,62,z+dz,lines,side,tone)


def pad(x,z,X,Z,mat=SKIN,rim=LINE):
    f(x,60,z,X,60,Z,rim)
    f(x+1,60,z+1,X-1,60,Z-1,mat)
    for i in (x,X):
        for j in (z,Z):
            p(i,60,j,LIT)


def foundation():
    # Keep one large registered area, centred on the sole working shelter.
    # No claim, hidden command block, always-running motor or tick function
    # is required for comparing the other 180 pieces of equipment.
    f(-26,60,-26,26,60,26,STONE)
    f(-25,60,-25,25,60,25,SKIN)
    f(-25,60,-11,25,60,-11,LINE)
    f(-25,60,9,25,60,9,LINE)
    for a in (-26,26):
        for t in range(-24,25,6):
            p(a,60,t,LIT)
            p(t,60,a,LIT)
    # The green, amber and lilac inlays indicate the three comparison points.
    for a,b in ((-78,-26),(27,94)):
        f(-54,60,a,54,60,b,SKIN)
        for cx in (-33,-11,11,33):
            f(cx-1,60,a,cx+1,60,b,STONE)
            f(cx,60,a,cx,60,b,LINE)
            for z in range(a+3,b,8):p(cx,60,z,LIT)
    for i in (-1,1):
        f(min(i*54,i*29),60,-25,max(i*54,i*29),60,26,LINE)
    p(0,60,1,STONE)


def specimen(x,y,z,k,s):
    if k in ('core','vault'):
        ranges.shelter(x+h.X,y,z,s,k=='vault')
        return
    if k in WALL:
        f(x,61,z+1,x,y,z+1,STONE)
        p(x,y+1,z+1,'polished_tuff_slab')
    if k=='decoy_lens':
        p(x,y,z,'frostbases:decoy_lens[facing=north,series='+s+',mount=wall]')
    elif k in STATION:
        post(x,y,z,k,s,enabled=k in {'notices','escape','viewer','grille','duct','damper','bell','cistern'},
             **({'tank':48000} if k=='cistern' else {}))
    elif k in ('generator','turbo'):
        kit(x,y,z,k,s,primed=False,extra='fuel:{id:"minecraft:coal",count:6},enabled:0b')
    else:
        kit(x,y,z,k,s,charge={'battery':295000,'bank':810000,'cell':34000}.get(k,0))
        if k in ('lock','shutter'):
            wire(x,60,z,s,SKIN)
            wire(x,59,z,s)
            kit(x+1,59,z,'cell',s,charge=40000)


def displays():
    for group,code,kind,title,note,x,y,z in gallery():
        # A five-block deep empty viewing aisle, unobstructed access from
        # behind and room for both side panels of every two-wide model.
        f(x-8,60,z-1,x+8,60,z+1,LINE)
        for series,offset,trim,bright in MATERIALS:
            a=x+offset
            f(a-1,60,z-1,a+1,60,z+1,SKIN)
            f(a-1,60,z-1,a+1,60,z-1,trim)
            for j in (-1,1):p(a+j,60,z+1,bright)
            if kind in TWO:p(a-2,60,z-1,trim)
            p(a,60,z-3,trim)
            specimen(a,y,z,kind,series)
        p(x-8,60,z-1,LIT)
        p(x+8,60,z-1,LIT)
        # Separate captions, readable even with the navigation closed.
        words=wrap(title,14,break_long_words=False)
        card(x-8,z,[code]+words[:3],tone='white')
        if code.endswith('1'):
            card(x+8,z,[code[0]+'  ·  1–6']+wrap(group.upper(),13,break_long_words=False)+['↑ по ряду'],tone='light_blue')
    for s,x,col,br in MATERIALS:
        f(x-1,60,-27,x+1,60,-27,col)
    # Unobstructed first view at the actual eye height, even at small FOV.
    card(8,-38,["ПОЛЕ  15","F6 · выбор","В работе","у каждой серии"],'south','yellow')


def role_lanes():
    for i,(x,kind,s,title,hint) in enumerate((
        (18,'drop_floor',N,'Провальный настил','Беги по доскам. Внизу поверни направо к лестнице.'),
        (9,'shove',I,'Боковой толкатель','Пробеги по белой полосе. Поршень ударит поперёк пути.'),
        (0,'cut_gate',B,'Отсечная решётка','Пройди между стойками. Чтобы вернуться, обойди их сбоку.'),
        (-9,'paint_jet',N,'Красильная форсунка','Пересеки струю. Светлый квадрат с водой смоет краску.'),
        (-18,'tines',I,'Выдвижная гребёнка','Проверь порог на бегу. По краям оставлена безопасная полоса.'))):
        n='Л'+str(i+1)
        pad(x-3,-24,x+3,-12)
        for a in (x-1,x+1):
            f(a,60,-23,a,60,-13,STONE)
            for z in (-22,-19,-16,-13):p(a,60,z,COPPER)
        p(x,60,-21,GREEN)
        card(x+3,-21,[n,'На старт','F6 · повтор','Беги прямо'],'north','yellow')
        stop('Ловушки',n,'test_'+kind,title,hint+' В конце дорожки нажми кнопку, чтобы повторить.',x,-23,0,9)
        u=-17
        if kind=='drop_floor':
            f(x-2,55,u-3,x+3,59,u+2,STONE)
            f(x,56,u-2,x+2,59,u+1,'air')
            for j in (u-2,u-1,u,u+1):p(x,55,j,'slime_block')
            p(x+2,55,u,LIT)
            f(x+2,56,u-1,x+2,60,u-1,'air')
            f(x+2,56,u-1,x+2,60,u-1,'ladder[facing=west]')
            for j in (u-1,u):
                wire(x-1,60,j,s,STONE)
                post(x,60,j,kind,s,'east',enabled=False,lower='"minecraft:spruce_planks"',upper='"minecraft:spruce_planks"')
            wire(x-2,60,u,s,COPPER)
            kit(x-2,61,u,'battery',s,'north',390000)
            p(x,60,u-2,'spruce_planks')
            p(x,60,u+1,'spruce_planks')
        elif kind in ('paint_jet','shove'):
            kit(x-2,61,u,'battery',s,'north',380000)
            line(x-2,u,x-1,u,s,skin=COPPER)
            post(x-1,61,u,kind,s,'east',stock=8 if kind=='paint_jet' else 0,enabled=False,colour=14)
            if kind=='paint_jet':
                p(x+2,59,u+3,LIT)
                p(x+2,60,u+3,'water')
                card(x+3,u+4,['Вода','Смой краску'],'north','light_blue')
        else:
            line(x-2,u,x,u,s,skin=COPPER)
            kit(x-2,61,u,'battery',s,'north',380000)
            post(x,61,u,kind,s,enabled=False)
        box(x-3,-14,('frostbases:spanner','frostbases:cutters',('red_dye',8),'@cell','minecraft:bread'),s)


def range_lanes():
    for i,(x,kind,s,name,description) in enumerate((
        (18,'lancer',N,'Заслон','За стойкой жди одиночного выстрела. Сзади есть запас зарядов.'),
        (6,'ratchet',B,'Трещотка','Покажись на линии огня, затем вернись за укрытие.'),
        (-6,'squall',I,'Метель','Проверь, как далеко можно зайти навстречу потоку.'),
        (-18,'dummy',B,'Учебный макет','Для пробы подойди с тыла как хозяин. Сравни реакцию на нарушителя.'))):
        pad(x-5,10,x+5,24)
        for xx in (x-5,x+5):
            f(xx,61,11,xx,61,23,STONE)
            f(xx,62,11,xx,62,23,'light_gray_stained_glass')
            f(xx,63,11,xx,63,23,'polished_tuff_slab')
        # Backstop, offset walk-in slit and a protected service strip.
        f(x-4,61,10,x+4,62,10,STONE)
        f(x+2,61,10,x+3,62,10,'air')
        f(x+1,61,13,x+3,62,13,STONE)
        p(x+1,62,13,COPPER)
        f(x-3,61,16,x-2,61,16,STONE)
        f(x-4,60,14,x+4,60,14,COPPER)
        for j in range(12,21,2):
            for xx in (x-1,x+1):p(xx,60,j,'yellow_terracotta')
        n='Т'+str(i+1)
        card(x+4,12,[n,name,'Жетон · 8','К медной черте'],'north','yellow')
        stop('Тир',n,'gun_'+kind,name,'За щитом возьми жетон и смени роль. '+description,x+1,11,44,7)
        line(x-3,21,x,21,s,skin=GREEN)
        kit(x-3,61,21,'battery',s,'south',421000)
        post(x,61,21,kind,s,channel=2,mode=0 if kind=='dummy' else 2,enabled=False,stock=16)
        box(x+3,23,[('frostbases:round',16),'frostbases:tuner','frostbases:tester','frostbases:repair_kit',
                    'shield',('bread',12),'frostbases:spanner'],s)
        card(x-3,23,[n,'Подача','с тыла','Огонь ↑'],'south','white')
        stop('Обслуживание','М'+str(i+1),'rear_'+kind,name+' · тыл','Положи жетон. Подойди к задней панели с пустой рукой. В соседней бочке есть расходники.',x,23,180,24)


def registration():
    # Core, vault and owner are created by the survival fixture, never imported.
    pad(-7,-3,8,2)
    card(-6,0,['Пост 01','Ядро · сейф','Хозяин / гость','F6 · смена'],'north','yellow')
    p(0,60,1,STONE)
    box(-3,0,['frostbases:pass','frostbases:pass','frostbases:spanner','frostbases:finder',
              'frostbases:mark','frostbases:tester','frostbases:cutters','frostbases:lock_probe',('bread',12)])
    stop('Убежище','У1','base','Действующее ядро','Здесь ты хозяин. Открой ядро правой кнопкой, осмотри границы и права. Роль можно сменить в F6.',0,-3)
    stop('Убежище','У2','secure','Сейф с имуществом','В новом сейфе 40 монет и три алмаза. Отдай часть монет правой кнопкой или забери всю стопку левой. В режиме нарушителя возьми резонатор. Добыча общая для всех.',5,-3)
    # A complete ordinary door in a two-post frame. The crossbeam is the link.
    for x in (-7,-5):
        f(x,61,-6,x,63,-6,'stripped_spruce_log')
    f(-5,61,-6,-4,62,-6,'spruce_planks')
    street.door(h,-6,-6,'north')
    line(-6,-6,-4,-6,N,63,'spruce_planks')
    post(-6,63,-7,'trip',N,channel=1,zone='"Дверь"')
    post(-4,63,-7,'bell',N,channel=1,zone='"Вход"',striker='1b')
    card(-8,-6,['01 · Звонок','Открой дверь','Датчик сверху','Звонок справа'])
    stop('Убежище','У3','doorbell','Дверь и звонок','Открой еловую дверь. Концевик сверху ударит в звонок по линии в балке. Попробуй изменить режим на закрытие.',-6,-10,0,-2)
    # Secret door at the same height as its neighbours, with a service side.
    f(-2,61,-6,3,62,-6,'spruce_planks')
    f(-2,63,-6,3,63,-6,'stripped_spruce_log[axis=x]')
    for x in (-2,3):f(x,61,-6,x,62,-6,'stripped_spruce_log')
    kit(0,61,-6,'secret',N,skin=0)
    card(4,-6,['02 · Проход','Подойди к','светлой метке','Осмотри тыл'])
    p(0,60,-7,'birch_planks')
    stop('Убежище','У4','hidden','Скрытый проход','Попробуй открыть панель прямо над светлой доской. Посмотри, куда смещается полотно, загляни с обратной стороны.',0,-10)
    # Physical switch and wired double shutter, independent of bell signal.
    kit(8,61,-6,'shutter',I)
    f(6,61,-6,6,62,-6,STONE)
    f(9,61,-6,9,62,-6,STONE)
    f(6,63,-6,9,63,-6,GREEN)
    line(6,-6,8,-6,I)
    for y in (61,62):wire(6,y,-6,I,STONE)
    kit(6,62,-7,'remote',I)
    line(9,-6,10,-6,I)
    kit(10,61,-6,'battery',I,'north',411000)
    stop('Убежище','У5','gate','Затвор с пультом','Проверь открытие с панели на стойке и у самого проёма. Под порогом проходит питающая линия.',8,-10)
    # Owner-side order sheet cabinet. The display is a normal player board.
    p(8,61,1,STONE)
    p(8,62,1,STONE)
    post(8,62,0,'notices',N)
    stop('Убежище','У6','board','Доска объявлений','Проверь доску от лица хозяина. Участники смогут читать оставленные здесь записи.',8,-3)


def connections():
    # Each energy source can be stopped, every machine starts in silence.
    pad(-24,-9,-11,-1)
    # Turned columns support the press while leaving insertion and the shaft clear.
    for y in (61,62,63):p(-20,y,-7,'create:andesite_casing')
    p(-19,61,-7,'create:andesite_casing')
    p(-19,62,-7,'create:andesite_casing')
    p(-19,63,-7,'create:andesite_casing')
    # Feed the middle handle from the rear. The output on top feeds the FE adapter.
    kit(-18,61,-7,'battery',N,'north',430000)
    kit(-18,61,-6,'distributor',N,'south',extra='contacts:0')
    wire(-18,62,-6,N)
    kit(-18,63,-6,'inlet',I,'east',extra="export:1b,tap:3,enabled:1b")
    p(-19,63,-6,'create_new_age:basic_motor[facing=west]')
    p(-20,63,-6,'create:mechanical_press[facing=east]')
    p(-20,61,-6,'create:depot')
    box(-16,-6,[('copper_ingot',18),('iron_ingot',9),('gold_ingot',6),'create:wrench','frostbases:tester'])
    card(-14,-6,['Пресс','Средний рычаг','На стол слиток','Сними пластину'],'south','white')
    stop('Мастерская','Ц1','press','Пресс Create','Включи средний рубильник под подстанцией. Положи слиток на депо под прессом. Выключи привод по окончании.',-18,-3,180,4)
    # Distant charge gauge and lamp. The joint between handle and cell is visible.
    kit(-23,61,-4,'crank',B,'south')
    wire(-22,61,-4,B)
    kit(-21,61,-4,'cell',B,'south',3600)
    wire(-20,61,-4,B)
    kit(-20,61,-3,'lamp',B,'south')
    kit(-22,61,-3,'meter',B,'south')
    stop('Мастерская','Ц2','handle','Динамо и свет','Крути рукоять на корпусе правой кнопкой. Сравни заряд полевого аккумулятора до и после. Прожектор можно выключить.',-22,-1,180,13)
    # Wired alarm and paired viewer, with distinct channels on the same trunk.
    pad(-24,0,-11,8)
    line(-23,6,-13,6,N)
    kit(-23,61,6,'battery',N,'north',425000)
    for x,t,s,c in [(-21,'lens',N,4),(-20,'periscope',I,4),(-18,'viewer',B,4),
                    (-16,'patrol',N,3),(-15,'beam',I,3),(-13,'horn',B,3)]:
        wire(x,61,6,s,STONE)
        if t=='viewer' or t=='patrol':
            post(x,62,6,t,s,channel=c)
        else:
            wire(x,62,6,s,STONE)
            # Single supervised beam. A two-detector vote would never ring here.
            post(x,62,5,t,s,channel=c,mode=0,
                 zone='"Дорожка"',pitch=2 if t in ('lens','periscope') else 0)
    p(-15,61,0,STONE)
    p(-15,62,0,'amethyst_block')
    p(-20,61,1,'target')
    p(-21,61,1,'carved_pumpkin[facing=south]')
    card(-23,1,['Камера','Пост · 5','Рупор · 4','Разные линии'],'south','light_blue')
    f(-15,60,0,-15,60,4,GREEN)  # aim across the light strip
    stop('Мастерская','Ц3','screen','Две камеры и экран','Открой видеопост. Переключись с неподвижной камеры на поворотную. Найди тыкву у мишени.',-18,3)
    stop('Мастерская','Ц4','alarm','Луч и рупор','Смени роль жетоном. Глядя на рупор, ступи на зелёную полосу. Дай сирене прозвучать. Вернись в роль хозяина и открой журнал.',-13,1,31,7)
    # No automatic crafting, so no idle transformer hiss.
    pad(-9,4,8,8)
    line(-8,7,7,7,B)
    kit(-8,61,7,'battery',B,'north',422000)
    for x,k,s in [(-6,'fabricator',B),(-3,'charger',I),(0,'shredder',N),(4,'fabricator',I),(7,'charger',B)]:
        kit(x,61,7,k,s)
    box(-4,7,['@cell','frostbases:pack','frostbases:finder',('coal',8),'frostbases:tester'],B)
    box(1,7,['writable_book','writable_book',('paper',12),('copper_ingot',8),('redstone',16),'frostbases:tester'])
    p(2,61,7,'crafting_table')
    stop('Мастерская','Ц5','solder','Пайка и зарядка','В бочке лежит переносное оборудование. Вставь разряженный прибор в зажим. Станцию пайки осмотри с двух сторон.',-5,4)
    stop('Мастерская','Ц6','paper','Уничтожение бумаг','Возьми черновик из бочки, напиши пару слов и подай книгу в приёмник. Для повтора есть второй черновик.',0,4)


def liquids():
    pad(11,-10,24,-1)
    # A visible open top and three full retained layers, with water kept in
    # actual tanks. Back of the sluice faces the operator at positive Z.
    f(13,61,-9,20,63,-4,'light_blue_stained_glass')
    f(14,61,-8,19,63,-5,'air')
    f(14,60,-8,19,60,-5,'prismarine_bricks')
    for x in (13,20):
        for z in (-9,-4):f(x,61,z,x,63,z,STONE)
    line(15,-4,18,-4,I)
    post(16,61,-4,'sluice',I,channel=3,mode=1,tank=18000,levels=3,zone='"Бассейн"')
    post(17,61,-4,'cistern',I,channel=3,tank=162000,zone='"Резерв"')
    post(18,61,-4,'booster',I,channel=3,zone='"Напор"')
    line(11,-4,14,-4,I)
    kit(11,61,-4,'battery',I,'south',411000)
    card(20,-3,['Бассейн','Сзади клапан','3 уровня','Слив вручную'],'south','light_blue')
    box(14,-2,['bucket','water_bucket','frostbases:spanner','frostbases:tester','@cistern','@booster'],I)
    stop('Среда','С1','fill','Наполнить бассейн','Открой клапан на тыльной стороне затвора. Налей один или три слоя. Вода останется, пока не запустишь возврат.',16,-1,180,15)
    stop('Среда','С2','side','Наблюдать воду','Посмотри сквозь стекло. В затворе и баке конечный запас. Измерь объём, останови наполнение и спусти один слой.',23,-6,90,3)
    pad(11,0,24,8)
    # A circuit with a real, switchable New Age motor and accessible reverser.
    f(20,61,2,24,64,7,'glass')
    f(21,61,3,23,63,6,'air')
    f(21,60,3,23,60,6,'smooth_quartz')
    for z in (2,7):
        f(20,61,z,20,64,z,STONE)
        f(24,61,z,24,64,z,STONE)
    p(22,64,4,LIT)
    for x in range(13,20):p(x,61,5,STONE)
    kit(13,61,7,'battery',B,'south',425000)
    wire(13,61,6,B)
    wire(13,62,6,B)
    kit(13,62,5,'distributor',B,'north',extra='contacts:0')
    # Feed the horizontal motor from above. Its shaft enters a reversible gear.
    p(14,62,5,'create:andesite_casing')
    wire(13,63,5,B)
    wire(14,63,5,B)
    wire(15,63,5,B)
    kit(15,62,5,'inlet',B,'west',extra='export:1b,tap:3,enabled:1b')
    p(16,62,5,'create_new_age:basic_motor[facing=east]{ScrollValue:64}')
    p(17,62,5,'create:gearshift[axis=x]')
    p(17,63,5,'lever[face=floor,facing=north,powered=false]')
    p(18,62,5,'create:encased_fan[facing=east]')
    post(19,62,5,'blower',B,'east',3,0,air='{mix:4,cells:384,sealed:8,filter:384,recover:1b,quota:4,shaft:1b}',zone='"Камера"')
    post(20,62,5,'grille',B,'east')
    box(12,2,['frostbases:air_filter','frostbases:respirator',('frostbases:mist_dose',6),('frostbases:resin_dose',4),'frostbases:tuner','frostbases:repair_kit'])
    card(10,2,['Привод','1 · средний','2 · клапан','3 · реверс'],'east','light_blue')
    stop('Среда','С3','fan','Вытяжка Create','Нажми средний рычаг под проводом. Рычаг на передаче меняет направление. Состояние вентилятора видно на машине.',13,2,0,4)
    stop('Среда','С4','chamber','Подача и реверс','Открой клапан на машине. После подачи разверни привод рычагом, дождись очистки и отключи питание.',18,2,-13,2)


def materials():
    inventory=[
        ('Основа',['pass','pass','mark','finder','tuner','impression','@notices','@hatch','@lock','@shutter','@secret','@remote','@trip','@bell']),
        ('Сеть',['@generator','@turbo','@solar','@wind','@crank','@cell','@battery','@bank','@inlet','@meter','@distributor','@lamp','@cable','@cable','@charger','@fabricator','@shredder']),
        ('Дозор',['@patrol','@watch','@beam','@geophone','@lens','@periscope','@decoy_lens','@viewer','@dispatch','@moth','@sequencer','@horn','@call','@escape','@last_seal','@sentry','@snare']),
        ('Защита',['@drop_floor','@shove','@cut_gate','@tines','@paint_jet','@lancer','@ratchet','@squall','@torchjet','@railgun','@dummy','round','spanner','tester','cutters','repair_kit']),
        ('Среда',['@sluice','@booster','@cistern','@blower','@duct','@grille','@damper','@diffuser','air_filter','respirator','mist_dose','resin_dose','frost_dose'])]
    assert {q[1:] for _,v in inventory for q in v if q.startswith('@')}=={row[2] for row in gallery()}-{'core','vault'}
    for index,(s,y,trim,bright) in enumerate(MATERIALS):
        z=-18+index*14
        label=['НИИ «Мороз»','Грю','Фуфелшмертц'][index]
        pad(30,z-5,53,z+6)
        f(32,60,z-1,51,60,z-1,trim)
        for j,(group,goods) in enumerate(inventory):
            x=37-j
            stock=[(q,24) if q in ('@cable','@duct') else q if q.startswith('@') else 'frostbases:'+q for q in goods]
            box(x,z,stock,s,'north')
            p(x,61,z+1,STONE)
            p(x,62,z+1,STONE)
            sign(x,62,z,[label,group],'north','white')
        p(32,61,z,'crafting_table')
        box(31,z,['frostbases:spanner','frostbases:tester',('spruce_planks',48),('bread',16),('red_dye',16),
                  ('coal',48),('stone_bricks',48),('lever',8),('redstone',32),('iron_ingot',32),('paper',24)])
        card(39,z,[label,'Собери сам','Слева плита','Верстак →'],'north','yellow')
        stop('Своя сборка','Р'+str(index+1),'parts_'+s,label+' · набор','В пяти бочках все виды приборов этой серии. Возьми детали и собери собственную схему на свободной плите слева.',35,z-4)
    # Side-by-side manual and powered connections outside the live firing area.
    pad(-53,-24,-30,22)
    for x,s in [(-47,N),(-41,B),(-35,I)]:
        line(x-1,-18,x+1,-18,s)
        kit(x+1,61,-18,'generator',s,primed=False,extra='fuel:{id:"minecraft:coal",count:6},enabled:0b')
        wire(x+1,61,-17,s)
        kit(x,61,-17,'battery',s,'south',12000)
        wire(x-1,61,-17,s)
        kit(x-1,61,-18,'lamp',s)
    stop('Своя сборка','Р4','motors','Три двигателя под нагрузкой','Запусти один из генераторов рукоятью. Обойди его со стороны привода и сравни заряд аккумулятора.',-41,-23)
    for x,k,s in [(-47,'crank',N),(-41,'crank',B),(-35,'crank',I)]:
        kit(x,61,-9,k,s)
        wire(x,61,-8,s)
        kit(x-1,61,-8,'cell',s,'south',1800)
        wire(x+1,61,-8,s)
        kit(x+1,61,-9,'lamp',s)
    stop('Своя сборка','Р5','cranks','Три динамо','Фонарь расходует заряд. Возьми рукоять пустой рукой и удерживай правую кнопку, пока ячейка не наполнится.',-41,-13)
    # Leave an entire block on each side so both the optic and back plate
    # are visible without flying or looking through a neighbouring camera.
    for x,k in [(-48,'lens'),(-41,'decoy_lens'),(-34,'periscope')]:
        for dx,s in ((2,N),(0,B),(-2,I)):
            p(x+dx,60,-1,dict((kind,hue) for kind,_,hue,_ in MATERIALS)[s])
            if k=='decoy_lens':
                p(x+dx,61,0,'frostbases:decoy_lens[series='+s+',facing=north,mount=floor]')
            else:
                post(x+dx,61,0,k,s,enabled=False)
    card(-52,0,['Р6 · Оптика','Обойди камеры','Муляжи в центре','Видеопост Ц3'],'north','yellow')
    card(-30,0,['Р6 · Оптика','Смотри с тыла','Муляжи в центре','Видеопост Ц3'],'north','yellow')
    stop('Своя сборка','Р6','rear','Оптика без стены','Муляжи в центре, неподвижные и поворотные камеры по краям. Между ними можно пройти. Обойди их сзади. Живое изображение есть на Ц3.',-41,-5)
    for x in (-48,-41,-34):
        f(x-2,60,8,x+2,60,18,DARK)
        for i in range(-1,2):f(x+i,60,9,x+i,60,17,SKIN)
        box(x,7,[('iron_ingot',16),('copper_ingot',16),('redstone',16),'frostbases:spanner','frostbases:tester',
                 'frostbases:radio','frostbases:driver','frostbases:aerial','frostbases:optic','frostbases:board',
                 'frostbases:winding','frostbases:servo','frostbases:substrate','frostbases:escapement',
                 'frostbases:drill','frostbases:lock_probe','frostbases:wedge','frostbases:builders_chalk',
                 'frostbases:pack','frostbases:cassette','create:wrench','create:depot','create:mechanical_press',
                 'create_new_age:basic_motor','create:gearshift','create:encased_fan','frostbases:tester'])
        p(x-1,61,7,'crafting_table')


def equipment():
    registration()
    role_lanes()
    range_lanes()
    connections()
    liquids()
    materials()


def welcome():
    slots=h.welcome()
    rows=['tag @s add frostbases_playground','tag @s add field14','gamemode survival @s',
          'spawnpoint @s 144 61 -38 0','tp @s 144.5 61 -38.12 0 6']
    rows+=[l for l in slots if l.startswith('item replace entity @s ') and 'hotbar.8 ' not in l]
    title=json.dumps({'text':'Поле · F6','italic':False,'color':'aqua'},ensure_ascii=False)
    rows.append("item replace entity @s hotbar.8 with minecraft:compass[minecraft:custom_data={field14:1b},minecraft:custom_name='"+title+"']")
    rows.append('item replace entity @s inventory.10 with minecraft:shield')
    rows.append('item replace entity @s inventory.11 with create:wrench')
    rows.append('item replace entity @s inventory.12 with frostbases:round 8')
    # inventory.13 holds the handbook from the real survival recipe.
    rows.append('item replace entity @s inventory.14 with frostbases:lock_probe')
    rows.append('item replace entity @s inventory.15 with minecraft:gold_nugget 3')
    return rows


def layout(identity):
    workshop.identity=identity
    STOPS.clear()
    cmd.clear()
    foundation()
    floor=tuple(cmd)
    cmd.clear()
    displays()
    equipment()
    assert len({i[2] for i in STOPS})==len(STOPS)
    assert len(cmd)<14000 and all(row.split()[0] in ('setblock','fill') for row in cmd)
    return floor,tuple(cmd)


def install(world,owner,variant=False):
    assert world.name=='SoloQA' and (world/'DISPOSABLE-COPY').is_file()
    folder=world/'datapacks/first-kit/data/playground/function'
    assert len(owner)==4 and (folder/'welcome.mcfunction').is_file()
    floor,stands=layout(','.join(str(int(v)) for v in owner))
    for k,data in [('common',floor),('finishing',stands),('tools',welcome())]:
        (folder/(k+'.mcfunction')).write_text('\n'.join(data)+'\n','utf8')
    (world/'field14.plan').write_text('\n'.join(' '.join(map(str,(kind,x,y,z))) for _,_,kind,_,_,x,y,z in gallery())+'\n','ascii')
    print('Equipment field:',len(stands),'installation steps,',len(STOPS),'independent destinations')


if __name__=='__main__':
    a,b=layout('0,0,0,0')
    INDEX.parent.mkdir(parents=True,exist_ok=True)
    write_index(INDEX,STOPS)
    print('Field 14',len(a),len(b),'catalogue',len(list(gallery())),'scenes',len(STOPS))
