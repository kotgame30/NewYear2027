"""Private Field 15. Compile small, bounded, declarative *block* templates.
No commands are interpreted by the companion. All coordinates with active
circuits are relative to the single, normally registered 49 × 49 shelter.
The old field is never read, converted or cleared.
"""
from pathlib import Path
import re
import field14 as base
from field14 import (N,B,I,SKIN,STONE,DARK,GREEN,COPPER,LINE,LIT,HERE,STOPS,
    gallery,write_index,p,f,kit,post,wire,box,line,pad,card,stop,sign,cmd,h,street,workshop)
ROOT=HERE.parent/'field14/resources'
BOARDS={}
BREAKS={}
OWNER="117751758,-162029487,-999987183,88771131"
METAL='polished_tuff'
GLASS='light_gray_stained_glass'
GUNS=dict(lancer='Заслон',ratchet='Трещотка',squall='Метель',dummy='Макет',
          torchjet='Огнемёт',railgun='Рельсотрон')
DESCRIPTION={
    'lancer':'Средняя дистанция. Сравни одиночный выстрел и рывок к следующей опоре. С тыла есть лоток под заряды.',
    'ratchet':'Ближний бой. Дай стволам раскрутиться и нырни за угол. Вторая пуля летит следом за первой.',
    'squall':'Попробуй добраться до рычага против потока. «Метель» отбрасывает и замедляет. Заряды не нужны.',
    'dummy':'Никаких боевых выстрелов. Выбери осмотр с тыла и взведи пружину. Вернись к носу установки.',
    'torchjet':'При щелчке клапана спрячься за косяком. Кнопка слева заполняет узкую канавку за дверью. Дождись пара и перебеги к тылу.',
    'railgun':'На мосту следи за наполнением катушек. Сместись за опору в момент фиксации. Вплотную к установке есть мёртвая зона.'
}
def capture():
    rows=tuple(cmd)
    cmd.clear()
    return rows

def board(name,area,rows):
    """Expand repeated writes only once. The starting field and the in-game
    repeat button get exactly the same geometry, including air and barriers."""
    x0,z0,x1,z1,y0,y1=area
    assert -24<=x0<=x1<=24 and -24<=z0<=z1<=24 and 49<=y0<=y1<=77
    assert name not in BOARDS and rows
    out=[]
    for row in rows:
        mode=row.split(" ",1)[0]
        if mode=='setblock':
            _,a,b,c,what=row.split(" ",4)
            x=X=int(a)-144;y=Y=int(b);z=Z=int(c)
        else:
            assert mode=='fill',row
            _,a,b,c,d,e,g,what=row.split(" ",7)
            x=int(a)-144;y=int(b);z=int(c)
            X=int(d)-144;Y=int(e);Z=int(g)
        assert x0<=x<=X<=x1 and y0<=y<=Y<=y1 and z0<=z<=Z<=z1,(name,area,row)
        assert not(x<=0<=X and z<=0<=Z) and not(x<=5 and X>=4 and z<=0<=Z),(name,row)
        what=what.replace('[I;'+workshop.identity+']','[I;'+OWNER+']')
        out.append((x,y,z,X,Y,Z,what))
    BOARDS[name]=(area,out)

def replay(x,z,face='south'):
    dx,dz=dict(north=(0,-1),south=(0,1),east=(1,0),west=(-1,0))[face]
    f(x,61,z,x,62,z,DARK)
    sign(x+dx,62,z+dz,['ЕЩЁ РАЗ','Нажми кнопку','↓'],face,'yellow')
    p(x+dx,61,z+dz,'stone_button[face=wall,facing='+face+']')

def entrance():
    # Keep one working circuit and one guard desk. The two cameras use
    # another channel. Their optics cannot accidentally vote on this line.
    pad(-24,0,-10,8)
    line(-23,6,-12,6,B)
    kit(-23,61,6,'battery',B,'north',425000)
    for x,k,c in [(-21,'lens',4),(-20,'periscope',4),(-18,'viewer',4),
                  (-16,'patrol',3),(-15,'beam',3),(-13,'horn',3),(-12,'dispatch',3)]:
        wire(x,61,6,B,STONE)
        if k in ('patrol','viewer'):
            post(x,62,6,k,B,channel=c,zone='"Караул"')
        else:
            wire(x,62,6,B,STONE)
            post(x,62,5,k,B,channel=c,mode=0,zone='"Луч у входа"' if k=='beam' else '"Вход"',
                 pitch=2 if k in ('lens','periscope') else 0)
    # Backing plus a decoy, away from the beam and line of sight.
    f(-22,61,6,-22,62,6,STONE)
    p(-22,62,5,'frostbases:decoy_lens[series='+B+',facing=north,mount=wall]')
    p(-15,61,0,STONE)
    p(-15,62,0,'amethyst_block')
    p(-20,61,1,'target')
    p(-21,61,1,'carved_pumpkin[facing=south]')
    f(-15,60,0,-15,60,4,GREEN)
    f(-18,60,2,-11,60,2,'waxed_exposed_cut_copper')
    p(-15,60,2,'yellow_concrete')
    p(-11,60,2,LIT)
    # Instructions are on the single return post. Keep cameras and lane visible.
    replay(-19,2,'east')
    sign(-18,62,2,['Пройди','через луч','↓ Ещё раз','F6 · выбор'],'east','yellow')
    stop('Первый опыт','А1','alarm','Пройти через датчик',
         'Иди прямо по медной полосе. На жёлтой плитке луч заметит нарушителя. Рупор рядом, передатчик справа. Для повтора нажми кнопку за лучом или F6. Подсветка видна только на поле.',-11,2,84,7)
    stop('Первый опыт','А2','near_horn','Вызвать тревогу',
         'Останься у рупора. Сигнал поступит на пост охраны даже без прохода через датчик. В F6 отключи только рупор и сравни с обесточенной линией.',-13,2,0,0)
    stop('Первый опыт','А3','screen','Две камеры и экран',
         'На экране переключай неподвижную и поворотную камеры. Найди тыкву у мишени. Слева от пары стоит муляж. Сигнал оптики идёт по линии 5.',-18,3,0,3)
    board("entry",(-24,0,-10,8,60,64),capture())

def aux_alarm():
    pad(-24,0,-10,8)
    line(-23,6,-12,6,N)
    kit(-23,61,6,'battery',N,'north',425000)
    for x,t,c in [(-21,'watch',2),(-20,'geophone',2),(-18,'patrol',2),(-16,'sequencer',2),(-14,'horn',2),(-12,'dispatch',2)]:
        wire(x,61,6,N,STONE)
        if t=='patrol':post(x,62,6,t,N,channel=c)
        else:
            wire(x,62,6,N,STONE)
            post(x,62,5,t,N,channel=c,zone='"Второй пост"')
    kit(-16,61,5,'call',N)
    p(-17,61,5,'redstone_lamp')
    f(-21,60,2,-13,60,2,GREEN)
    post(-13,61,1,'moth',N,'south',1,0,prepaid=320)
    box(-11,1,['frostbases:finder','frostbases:tester','frostbases:radio'])
    replay(-23,3,'east')
    stop('Первый опыт','А4','watching','Шаги и помеха',
         'Пройди перед датчиком движения. Прыгни у сейсмоконтакта, сравни журнал. На старте «Мотылёк» успеет создать помеху. Сравни приём после разряда.',-14,2,73,9)
    board("watching",(-24,0,-10,8,60,64),capture())

def traps():
    base.role_lanes()
    rows=capture()
    for x,k in zip((18,9,0,-9,-18),('drop_floor','shove','cut_gate','paint_jet','tines')):
        selected=[r for r in rows if abs(int(r.split()[1])-144-x)<=3]
        replay(x+1,-12,'north')
        board(k,(x-3,-24,x+3,-12,55 if k=='drop_floor' else 59,64),tuple(selected)+capture())

def power():
    # Reuse the proven press, with visible shaft and actual FE adapter.
    old=len(STOPS)
    base.connections()
    rows=capture()
    del STOPS[old:]
    press=[];solder=[]
    for row in rows:
        _,a,b,c=row.split()[:4]
        if int(c)<0 and int(a)-144<-9 and (int(b)<=60 or int(c)<=-5):press.append(row)
        if int(c)>0 and int(a)-144>=-9:solder.append(row)
    # The mechanical line and the manual line are electrically separate.
    # This one has a rear bus and no parallel cable underneath.
    kit(-23,61,-4,'crank',B,'south')
    kit(-22,61,-4,'cell',B,'south',850)
    wire(-21,61,-4,B)
    wire(-21,61,-3,B)
    kit(-21,61,-2,'distributor',B,'south',extra='contacts:3')
    wire(-21,62,-2,B)
    kit(-21,62,-1,'lamp',B,'south')
    wire(-22,61,-2,B)
    kit(-22,61,-1,'meter',B,'south')
    wire(-20,61,-2,B)
    kit(-19,61,-2,'bank',B,'south',15000)
    board('press',(-24,-10,-10,-1,60,65),tuple(press)+capture())
    board('shop',(-9,4,8,8,60,64),solder)
    stop('Энергия','Э1','press','Пресс Create',
         'Подними среднюю рукоять на стойке перед редуктором. Положи на депо слиток из бочки, дождись удара и сними лист. Опусти рукоять и проверь вал.',-18,-4,180,-5)
    stop('Энергия','Э2','handle','Динамо и резерв',
         'Крути рукоять слева и следи за ячейкой. На щитке средний рубильник питает верхнюю лампу, левый подключает измеритель, правый — резервный шкаф. Попробуй включить его, когда погаснет лампа.',-24,-1,205,14)
    stop('Мастерская','М1','solder','Пайка и зарядка',
         'Возьми разряженный прибор из бочки. Зажми его перед аккумулятором. Для пайки проверь схему и подай компоненты в лотки станции.',-5,4)
    stop('Мастерская','М2','paper','Уничтожение бумаг',
         'Открой уничтожитель с подписанным черновиком. Выбери его и подтверди резку. Копии останутся у тех, кому ты их уже передал. Книгу без подписи ножи не примут.',0,4)
    pad(-24,-10,-10,-1)
    for x,k in ((-22,'generator'),(-18,'turbo'),(-15,'solar'),(-12,'wind')):
        kit(x,61,-7,k,N,'south',primed=False,**({'extra':'fuel:{id:"minecraft:coal",count:6},enabled:0b'} if k in ('generator','turbo') else {}))
        line(x,-7,x,-4,N,skin=COPPER)
        kit(x,61,-4,'cell',N,'south',4300)
        wire(x,61,-3,N)
        kit(x,61,-2,'lamp',N,'south')
    stop('Энергия','Э3','motors','Тепло, солнце и ветер',
         'Запусти один из двигателей за рукоять. Сравни поступление в четыре ячейки. Панели нужен свет. Ветряк на такой высоте работает слабее.',-19,-5,180,10)
    board('motors',(-24,-10,-10,-1,60,65),capture())

def hatchways():
    # The registered nodes are placed with the real kits later. Templates
    # never contain, erase or move those two nodes.
    mark=len(STOPS)
    base.registration()
    access=[]
    for row in capture():
        if int(row.split()[3])<=-5:access.append(row)
        else:BREAKS.setdefault('square',[]).append(row)
    # Board and passage demonstrations are deliberately separate from stock.
    stop('Убежище','У7','locks','Замок и аварийный сброс',
         'Открой дверь с двух сторон. Отключи питание, затем нажми аварийный рычаг со стороны помещения. Верни его вручную. Рядом простая механическая дверь.',0,-10)
    stop('Убежище','У8','joinery','Дверь со сменным фасадом',
         'Открой дверь с кедровой панелью. Чтобы закрыть, нажми на уехавшую створку или потяни кольцо изнутри. Ключ в руке откроет настройку закрытой двери. Сравни отделки.',-7,-10)
    f(-8,61,-6,7,62,-6,'spruce_planks')
    f(-8,63,-6,7,63,-6,'stripped_spruce_log[axis=x]')
    for x in (-8,-5,-2,7):f(x,61,-6,x,62,-6,'stripped_spruce_log')
    line(-7,-6,8,-6,N)
    kit(-7,61,-6,'lock',N,skin=1)
    for x,k in ((-4,'hatch'),(0,'lock'),(4,'secret')):kit(x,61,-6,k,N,skin=0)
    # Facing south, accessible from *inside*. Cable backs the lever.
    wire(1,61,-6,N,STONE)
    wire(1,62,-6,N,STONE)
    post(1,62,-5,'escape',N,'south')
    kit(8,61,-6,'battery',N,'north',424000)
    f(9,61,-6,9,62,-3,STONE)
    card(-9,-6,['01 · Кедр','02 · Петля','03 · Замок','04 · Стенка'])
    board('locks',(-9,-10,9,-3,60,65),capture())
    # The two eastern face cells are clear of the hydraulic and air plots.
    access=[r.replace("154 60 -6", "153 60 -6").replace("154 61 -6", "153 61 -6").replace("154 62 -6", "153 62 -6") for r in access]
    board('doors',(-9,-10,9,-4,60,65),access)

def air():
    # A powered Create motor working into a reversible fan, transparent
    # inspection boxes and a separate floor-level walk-through connection.
    pad(10,-10,24,8)
    x,y,z=15,61,-1
    kit(10,y,1,'battery',N,'south',432000)
    wire(10,y,0,N)
    kit(10,y,z,'distributor',N,'north',extra='contacts:2')
    wire(10,62,z,N)
    wire(10,63,z,N)
    wire(11,63,z,N)
    wire(11,62,z,N)
    kit(11,y,z,'inlet',N,'west',extra='export:1b,tap:3,enabled:1b')
    p(12,y,z,'create_new_age:basic_motor[facing=east]{ScrollValue:64}')
    p(13,y,z,'create:gearshift[axis=x]')
    p(13,y+1,z,'lever[face=floor,facing=north,powered=false]')
    p(14,y,z,'create:encased_fan[facing=east]')
    line(10,z,15,z,N,skin=COPPER)
    post(x,y,z,'blower',N,'east',3,0,air='{mix:4,cells:384,sealed:8,filter:384,recover:1b,quota:2,shaft:1b}',zone='"Развилка"')
    for a,b in [(1,0),(2,0),(2,1),(2,2),(3,2),(4,2)]:post(x+a,y+b,z,'duct',N,'east')
    for side in (-1,1):
        cx=x+4
        door='north' if side<0 else 'south'
        post(cx,y+2,z+side,'damper',N,door)
        for level in (2,1,0):
            post(cx,y+level,z+side*2,'duct',N,door)
        Z=z+side*5
        f(cx-2,y,Z-2,cx+2,y+3,Z+2,GLASS)
        f(cx-1,y,Z-1,cx+1,y+2,Z+1,'air')
        for dx in (-2,2):
            for dz in (-2,2):f(cx+dx,y,Z+dz,cx+dx,y+3,Z+dz,STONE)
        f(cx-1,y-1,Z-1,cx+1,y-1,Z+1,'smooth_quartz')
        p(cx,y+3,Z,LIT)
        # One outlet sits in a load-bearing, full-thickness rim.
        if side>0:
            f(cx-1,y,z+side*3,cx+1,y+1,z+side*3,STONE)
        post(cx,y,z+side*3,'grille',N,door)
        street.door(h,cx-2,Z,'west',wood='spruce')
        p(cx-3,60,Z,GREEN)
    # The third outlet is normally shut, not a cosmetic dead end.
    post(x+5,y+2,z,'damper',N,'east',mode=1)
    post(x+6,y+2,z,'duct',N,'east')
    post(x+7,y+2,z,'grille',N,'east')
    p(x+8,60,z,COPPER)
    for i in range(-4,3):
        k='grille' if i in (-4,2) else 'damper' if i==-1 else 'duct'
        post(23,61,i,k,N,'north' if i<0 else 'south',mode=int(k=='grille'))
    # A safe diagnostic branch for gas; hardware is outside the exhaust.
    line(10,-6,13,-6,N,skin=COPPER)
    kit(10,61,-6,'battery',N,'south',392000)
    wire(13,61,-6,N,STONE)
    wire(13,62,-6,N,STONE)
    post(13,62,-5,'diffuser',N,'south',5,0,stock=6,zone='"Дым"')
    cmd[-1]=cmd[-1].replace('post:{','brew:4,packets:6,post:{')
    box(11,4,['frostbases:air_filter','frostbases:respirator',('frostbases:mist_dose',6),('frostbases:resin_dose',4),
              'frostbases:tuner','frostbases:repair_kit',('paper',24),'create:wrench'])
    card(12,5,['1 · Клапан','2 · Заслонка','3 · Реверс','Рычаг на валу'],'north','light_blue')
    replay(22,5,'south')
    stop('Воздух','В1','fan','Вал и заслонки',
         'Нажми ПКМ по рычагу перед тобой. Стрелки на вытяжке сменят направление. Поверни заслонку над одной камерой и посмотри, как изменится поток у решёток.',12,2,198.43,8)
    stop('Воздух','В2','chamber','Воздух в комнате',
         'Открой деревянную дверь. Брось лист перед решёткой и сравни с закрытой веткой. Выйди, закрой дверь и посмотри на распространение через стекло.',15,-5,-99,9)
    stop('Воздух','В3','ductrun','Пролезть через канал',
         'Нижняя труба открыта с двух сторон. Попробуй войти ползком. Затем закрой заслонку посередине и осмотри стык короба с решёткой.',23,-7,0,18)
    stop('Воздух','В4','fog','Локальный дым',
         'Подойди к маховику с пустой рукой и открой подачу. Сравни рассеивание на открытом воздухе с вытяжкой за стеклом.',13,-3,180,4)
    board('air',(10,-10,24,8,60,66),capture())

def flood():
    old=len(STOPS)
    base.liquids()
    before=capture()
    del STOPS[old:]
    starts=next(i for i,row in enumerate(before) if row.startswith('fill 155 60 0 '))
    # Closed door and independent return at the bottom of the chamber.
    street.door(h,13,-7,'west',wood='spruce')
    f(11,60,-8,12,60,-6,'prismarine_bricks')
    f(10,61,-9,10,61,-5,STONE)
    f(11,61,-9,12,61,-9,STONE)
    f(11,61,-5,12,61,-5,STONE)
    replay(21,-2,'south')
    card(14,3,['Дверь слева','Утечка ≠ слив','Возврат воды','на затворе'],'north','light_blue')
    stop('Вода','С1','fill','Наполнить камеру',
         'Открой заднюю панель затвора, подай три слоя. В F6 нажми «К двери». Для слива вернись к заднему вентилю. Бак ограничивает запас, насос ускоряет подачу.',16,-1,180,15)
    stop('Вода','С2','side','Приоткрыть дверь',
         'Дождись подъёма воды. Открой дверь у приямка и снова закрой. В F6 нажми «К затвору», чтобы вернуться к клапану слива.',11,-7,-90,5)
    board('flood',(10,-10,24,8,60,66),before[:starts]+capture())

def firing():
    # The same marks, flank, load switch and shielded observation path
    # serve every gun. No gun outside this single bench is armed.
    pad(-23,10,23,24)
    f(-21,61,12,16,63,12,GLASS)
    f(-21,61,23,16,62,23,GLASS)
    f(-21,61,13,-21,63,22,STONE)
    f(-20,60,16,13,60,18,'smooth_stone')
    for x in range(-18,13,2):
        for z in (15,19):p(x,60,z,COPPER if x%4==0 else GREEN)
    for x in (-20,-12,-4,4,12):
        p(x,61,12,DARK);p(x,62,12,STONE);p(x,63,12,LIT)
    f(6,60,13,6,60,22,'yellow_terracotta')
    # Sheltered starting pocket and the route *behind* the shield.
    f(-18,61,16,-18,63,18,GLASS)
    f(-18,61,14,-18,63,15,GLASS)
    f(-19,61,12,-19,62,12,'air')
    f(15,61,12,15,62,12,'air')
    line(12,17,14,17,N,skin=COPPER)
    kit(14,61,17,'bank',N,'east',700000)
    wire(13,61,17,N)
    p(11,61,19,'polished_tuff')
    p(10,61,19,'lever[face=wall,facing=west]')
    p(12,61,19,'redstone_lamp')
    box(16,19,[('frostbases:round',16),('fire_charge',12),('snowball',12),'frostbases:tester',
               'frostbases:repair_kit','frostbases:tuner','frostbases:spanner','shield','bread'])
    card(18,16,['Задний люк','Питание','и пополнение','F6 · тир'],'west','yellow')
    card(-19,20,['Старт','Рычаг справа','Обход за','стеклом'],'north','yellow')
    replay(17,21,'west')
    board('lane',(-23,10,23,24,59,65),capture())
    # Optional cover, the jet vestibule and the bridge use the same end points.
    for x in (-8,0,6):
        f(x,61,17,x,63,18,STONE)
        p(x,62,17,COPPER)
    board('cover',(-23,10,23,24,59,65),capture())
    for z in (14,20):
        f(3,61,z,13,63,z,GLASS)
        f(6,61,z,6,63,z,STONE)
    for z in (15,16,18,19):f(6,61,z,6,63,z,STONE)
    f(6,63,15,6,63,19,STONE)
    # The left jamb contains an ordinary dispenser with one bucket.
    # Its warped button is distinct from the stone replay button. This
    # trench is capped on all sides and never touches the main dry lane.
    f(7,59,16,9,59,16,'blue_terracotta')
    f(7,60,16,9,60,16,'air')
    p(6,60,16,'dispenser[facing=east]{Items:[{Slot:0b,id:"minecraft:water_bucket",count:1}]}')
    p(6,61,16,'light_blue_concrete')
    p(5,61,16,'warped_button[face=wall,facing=west]')
    sign(5,62,16,['ВОДА','За дверью','слева','↓ Наполнить'],'west','light_blue')
    board('vestibule',(-23,10,23,24,59,65),capture())
    # Wet variant starts with the entire bed filled. Don't leave a
    # dispenser that would try to recapture an infinite water surface.
    p(6,60,16,'blue_terracotta')
    p(5,61,16,'air')
    sign(5,62,16,['ВОДА','Приямок','уже полон'],'west','light_blue')
    f(7,60,16,10,60,18,'water')
    board('douse',(-23,10,23,24,59,65),capture())
    for z in (13,14,15,19,20,21,22):
        f(-14,60,z,10,60,z,'packed_ice')
        f(-14,59,z,10,59,z,'blue_ice')
    for x in (-12,-6,0,6):
        for z in (15,19):
            f(x,61,z,x,63,z,STONE)
            p(x,64,z,'snow_block')
    f(-15,60,16,9,60,18,'snow_block')
    # Rear gallery aligned with the two rails, close enough to hear the coils.
    # The gun and the runner must be visible simultaneously over the edge.
    # A shallow front finger leaves service access to the bank below.
    f(16,63,14,20,63,20,STONE)
    f(15,63,14,15,63,17,'glass')
    for x in (16,20):
        for z in (14,20):f(x,61,z,x,62,z,DARK)
    for z in (14,20):f(16,64,z,20,64,z,'iron_bars')
    f(20,64,15,20,64,19,GLASS)
    board('bridge',(-23,10,23,24,59,65),capture())
    for i,(k,title) in enumerate(GUNS.items()):
        fuel=dict(torchjet=4,ratchet=3,lancer=4).get(k,0)
        post(12,61,17,k,N,'west',2,0 if k=='dummy' else 2,enabled=False,stock=fuel)
        board(k,(-23,10,23,24,59,65),capture())
        stop('Тир','Т'+str(i+1),'gun_'+k,title,DESCRIPTION[k],5,11,312,8)
    for i,k in enumerate(('sentry','snare')):
        if k=='sentry':
            wire(12,61,17,N,STONE)
            post(12,62,17,k,N,'west',2,2,enabled=False,stock=4)
        else:
            line(7,17,12,17,N,skin=COPPER)
            post(7,61,17,k,N,'west',2,2,enabled=False,stock=2)
        board(k,(-23,10,23,24,59,65),capture())
        stop('Тир','Т'+str(i+7),'gun_'+k,'Снегомёт' if i==0 else 'Натяжная петля',
             'Пройди к рычагу. В арсенале за рубежом есть запас. Возврат на старт восстанавливает подачу и выпускает из захвата.',0,17,-90,7)

def seal():
    # The public field has no cassette in this controller. A real armed
    # exercise is launched from its own disposable profile instead.
    pad(-24,-10,-10,-1)
    f(-23,61,-8,-11,64,-8,'bricks')
    f(-23,61,-7,-23,63,-4,'bricks')
    # An unpowered, manually passable escape hatch with lamps on the
    # actual seal circuit. Both sides open onto clear standing room.
    line(-22,-7,-12,-7,N)
    line(-12,-7,-12,-8,N)
    kit(-13,61,-8,'hatch',N,'south',skin=0)
    kit(-12,61,-8,'lamp',N,'south')
    kit(-18,61,-7,'lamp',N,'south')
    kit(-16,61,-7,'lamp',N,'south')
    kit(-22,61,-7,'battery',N,'south',421000)
    kit(-20,61,-7,'shredder',N,'south')
    post(-17,61,-7,'last_seal',N,'south',0,0)
    post(-15,61,-7,'horn',N,'south',0,0)
    post(-14,61,-7,'patrol',N,'south',0,0)
    card(-11,-6,['Выход рядом','с фонарём','Подрыв только','в «Аварии»'],'south','yellow')
    stop('Убежище','У9','seal','Последняя печать',
         'От пульта пройди три блока к аккумулятору. В уничтожителе выбери подписанный «Черновик» и запусти ножи. В пульте посмотри план обрушения. Для пуска выйди из игры и запусти «Авария».',-17,-4,180,13)
    board('seal',(-24,-10,-10,-1,60,65),capture())

def layout(identity):
    workshop.identity=identity
    STOPS.clear();BOARDS.clear();BREAKS.clear();cmd.clear()
    base.foundation()
    floor=capture()
    entrance();aux_alarm();traps();hatchways();power();air();flood();firing();seal()
    base.displays()
    base.materials()
    # Cases and all the free building space remain separate from armed plots.
    taken=set()
    for i,s in enumerate(STOPS):
        if s[2] in taken:STOPS[i]=(*s[:2],'side_'+s[2],*s[3:])
        taken.add(s[2])
    outside=tuple(s.replace("frostbases:cassette","frostbases:repair_kit") for s in capture())
    return floor,tuple(BREAKS['square'])+outside

def write_boards():
    ROOT.mkdir(parents=True,exist_ok=True)
    layout(OWNER)
    write_index(ROOT/'field15.tsv',STOPS)
    rows=[]
    for name,(area,lines) in BOARDS.items():
        rows.append('#'+name+' '+' '.join(str(i) for i in area))
        for row in lines:
            rows.append(' '.join(str(v) for v in row).replace('[I;'+OWNER+']','%owner%'))
    (ROOT/'field15-boards.txt').write_text('\n'.join(rows)+'\n','utf8')
    print(len(BOARDS),'templates',len(STOPS),'routes',len(list(gallery())),'types')

def install(world,owner,variant=False):
    assert world.name=='SoloQA' and (world/'DISPOSABLE-COPY').is_file()
    folder=world/'datapacks/first-kit/data/playground/function'
    assert len(owner)==4 and (folder/'welcome.mcfunction').is_file()
    floor,stands=layout(','.join(str(int(v)) for v in owner))
    ready=[s for s in base.welcome() if not (s.startswith('tp ') or s.startswith('spawnpoint '))]
    ready+=[
        'gamerule doImmediateRespawn true','gamerule keepInventory true',
        'gamerule doMobSpawning false','gamerule doDaylightCycle false','time set 1800',
        'spawnpoint @s 133 61 2 84','tp @s 133.5 61 2.5 84 7',
        'tag @s add field15'
    ]
    for name,data in [('common',floor),('finishing',stands),('tools',ready)]:
        (folder/(name+'.mcfunction')).write_text('\n'.join(data)+'\n','utf8')
    (world/'field14.plan').write_text('\n'.join(' '.join(map(str,(kind,x,y,z))) for _,_,kind,_,_,x,y,z in gallery())+'\n','ascii')
    print('Field 15',len(stands),'installation steps,',len(STOPS),'exercises')

if __name__=='__main__':write_boards()
