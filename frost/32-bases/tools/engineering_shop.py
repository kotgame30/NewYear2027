"""Own pressed housings and assembly tools for 0.9. Uses the existing workshop atlases.
Run from an existing checkout after the earlier tools. No external models or images."""
from night_shop import P, Form, bake
from make_tools import model
import json

NAMES={
"spanner": ("Монтажный ключ","Fitting spanner","Петли, реле, вводы и монтаж в стену."),
"tester": ("Тестер сети","Line tester","Показывает контакты, связи и зону действия."),
"lock_probe": ("Резонатор замка","Lock resonator","Тихое вскрытие сейфа. Держи в руке и нажми по сейфу."),
"cutters": ("Диэлектрические кусачки","Insulated cutters","Изолируют ветвь кабеля. Перерезают тяги ловушек."),
"repair_kit": ("Ремкомплект","Repair kit","Поставь запчасти через панель повреждённого узла."),
"substrate": ("Керамическая подложка","Copper laminate","Заготовка для печатных плат."),
"winding": ("Медная обмотка","Field winding","Катушка для моторов, зарядки и радиосвязи."),
"optic": ("Объектив","Polished objective","Оптика наблюдения и прицеливания."),
"board": ("Плата управления","Control board","Логика датчиков и автоматики."),
"servo": ("Сервопривод","Servo","Двигает засовы, клапаны и поворотные опоры."),
"radio": ("Радиомодуль","Radio module","Настроенный контур передачи и поиска."),
"driver": ("Силовой модуль","Power module","Управляет большой нагрузкой."),
"pack": ("Полевой аккумулятор","Field battery","ПКМ · пополнить прибор в пути. Вставь в датчик для резерва."),
"aerial": ("Направленная антенна","Directional antenna","Усиливает связь с постом и поиск меток."),
"cassette": ("Подрывная кассета","Demolition cassette","Вставляется в пульт подрыва до взведения."),
}
BLOCKS={
"cistern": ("Секционный бак","Бак бригады","Резервуар-инатор","Modular water tank","Стыкуй баки бок о бок с затвором. Наполни ведром или по трубе."),
"booster": ("Напорный насос","Помпа бригады","Нагнетатель-инатор","Pressure booster","Приставь к баку или затвору. Подведи питание. Каждый добавит блок напора."),
"fabricator": ("Паяльная станция","Сборочная артель","Спаиватель-инатор","Soldering bench","Выбери изделие и подай детали. Питание сзади или снизу."),
"charger": ("Зарядный зажим","Зарядная люлька","Зарядоинатор","Charging dock","Вставь прибор. Забери пустой рукой."),
"shredder": ("Уничтожитель бумаг","Бумагоед","Секретоинатор","Paper shredder","Только свои подписанные оригиналы."),
}

def tools(only=None):
    for key in NAMES:
        if only is not None and key not in only:continue
        m=Form("standard",key)
        b=m.box
        d=m.disc
        if key=="spanner":
            b(6.7,.45,7,9.3,12.42,9,"steel")
            for y in (1,2.4,3.8,5.2):
                b(6.3,y,6.51,9.7,y+1.05,9.49,"rubber",north="tread")
            b(5.1,10.22,6.7,10.9,12.43,9.3,"pale",north="rib")
            for x in (4.11,9.94):
                b(x,11.1,6.46,x+1.95,15.77,9.54,"pale")
            b(6.12,8.69,6.65,9.88,10.03,9.35,"copper")
            d(8,11.12,.91,6.37,6.78,"pin")
        elif key=="lock_probe":
            # Fictional resonator: a dial-and-ceramic instrument, not a reskinned pick.
            m.chamfer(4.6,1.1,5.6,11.4,11.8,10.4,"steel",.72,"shell")
            b(5.15,1.2,5.13,10.85,5.45,10.87,"rubber",north="tread")
            b(4.35,6.1,5.45,11.65,7.15,10.55,"copper")
            d(8,9.3,2.52,4.35,5.55,"dial","steel")
            d(8,9.3,.77,4.04,4.52,"pin")
            b(6.7,11.81,6.05,9.3,14,9.95,"pale",north="rib")
            d(8,14.2,1.63,6.72,9.28,"cyan","copper")
            b(7.2,14.7,7.05,8.8,15.78,8.95,"pale")
        elif key=="cutters":
            for side in (-1,1):
                def jaw(x,y,w,h,tile,a,z):
                    u=8+side*x
                    b(u-w/2,y-h/2,z,u+w/2,y+h/2,z+1.9,tile,angle=a*side)
                jaw(2.07,5.21,1.22,8,"steel",-22.5,6.87+.22*side)
                jaw(2.96,3.52,2.23,5.34,"hot",-22.5,6.52)
                jaw(1.37,11.42,1.73,6.31,"steel",22.5,6.87+.16*side)
                jaw(1.18,13.61,1.46,3.72,"pale",-22.5,6.66)
            d(8,9,1.82,6.05,9.73,"pin","rubber")
        elif key=="tester":
            m.chamfer(4.5,1.06,5.5,11.5,11.35,10.51,"accent",.62,"shell")
            m.plaque(5.31,6.84,5.22,5.38,3.54,"network")
            d(8,4.35,1.92,4.98,5.58,"dial","steel")
            for x,t in ((5.4,"hot"),(9.4,"rubber")):
                b(x,10.67,6.7,x+1.24,13.2,9.3,t)
                b(x+.31,12.88,7.36,x+.93,15.88,8.64,"pale")
        elif key=="repair_kit":
            m.chamfer(1,2.77,4.06,15,11.74,11.94,"steel",.67,"shell")
            b(1.35,8.21,3.61,14.65,10.37,12.39,"accent")
            for x in (3.4,11.1):b(x,6.94,3.17,x+1.5,10.94,4.16,"pale",north="latch")
            b(5,11.25,7,11,13.66,9,"rubber")
            b(6,11.68,6.93,10,12.75,9.07,"shadow")
        elif key=="optic":
            for i,(r,tile) in enumerate(((5,"steel"),(5.6,"copper"),(6.2,"rubber"))):
                d(8,8,r,8.8-i*1.93,11.1-i*1.93,"mesh",tile)
            d(8,8,4.97,4.68,5.07,"glass","cyan")
            b(5.82,9.34,4.55,7.32,11.12,4.87,"pale")
        elif key=="winding":
            for y in (1.87,12.06):b(1.53,y,3.61,14.47,y+2.03,12.39,"steel",up="drumcap")
            for i in range(6):
                b(2.6,3.88+i*1.35,4.15,13.4,5.15+i*1.35,11.85,"copper",north="coil")
            b(11.9,4.86,3.67,14.82,6.19,7.07,"copper")
        elif key=="aerial":
            b(7.23,.38,7.14,8.77,15.42,8.86,"steel")
            for i,w in enumerate((7.31,5.94,4.57,3.2)):
                y=5.81+i*2.71
                b(8-w,y,7.31,8+w,y+.77,8.69,"pale")
                b(6.78,y-.22,6.63,9.22,y+1.04,9.37,"copper")
            b(5.48,1.67,6.16,10.52,4.83,9.84,"rubber",north="network")
        elif key in ("pack","cassette"):
            charge=key=="pack"
            m.chamfer(3.1,1.52,4.27,12.91,13.93,11.73,"steel",.71,"shell" if charge else "hazard")
            for x in (4.35,9.19):b(x,13.76,6.67,x+2.46,15.4,9.33,"copper")
            for y in (2.31,11.39):b(2.87,y,3.86,13.13,y+1.55,12.14,"rubber")
            m.plaque(5.21,4.32,3.88,5.58,6.45,"cell" if charge else "warning","steel")
            for x in (3.46,11.3):b(x,3.87,3.65,x+1.24,11.31,4.71,"cyan" if charge else "hot")
        elif key=="servo":
            m.chamfer(1.38,3.81,4.5,13.16,12.19,11.53,"steel",1,"vents")
            d(9,8,5.76,4.13,11.96,"fly","copper")
            d(9,8,2.63,2.45,4.42,"pin","steel")
            b(1.82,4.24,4.15,3.16,11.76,11.85,"copper")
        else:
            tile={"board":"blue","radio":"lilac","driver":"hot"}.get(key,"shell")
            b(1.51,2.3,7.12,14.49,13.7,8.88,tile)
            for x in (2.25,4.11,5.97,7.83,9.69,11.55):
                b(x,1.71,6.89,x+1,4.72,8.16,"copper")
            for y in (6.14,8.57,11.42):
                b(2.44,y,6.79,13.56,y+.56,7.39,"pale" if key=="board" else "copper")
            if key!="substrate":b(5.16,5.66,5.43,10.84,11.34,7.22,"rubber",north="network")
            if key=="radio":b(11.46,8.66,6.34,12.72,15.82,8.36,"pale")
            if key=="driver":
                for x in (3.09,11.71):b(x,4.67,4.36,x+1.2,12.42,7.47,"steel",north="rib")
        model(m)
        path=P.ART/"models/item"/(key+".json")
        item=json.loads(path.read_text(encoding="utf-8"))
        pose=item['display']
        twist=-28 if key in ('spanner','tester','cutters','aerial','lock_probe') else -7
        pose['gui']['rotation']=[22,207,twist]
        pose['gui']['scale']=[.97]*3
        pose['fixed']['rotation']=[0,180,0]
        pose['firstperson_righthand']['rotation']=[8,154,6]
        pose['firstperson_lefthand']['rotation']=[8,334,-6]
        item['gui_light']='front'
        P.write(path,item)

def stand(m):
    b=m.box
    for x in (1.43,11.32):
        for z in (1.38,11.23):b(x,0,z,x+3.25,1.79,z+3.26,"rubber")
    b(1.04,1.12,1.23,14.96,3.23,14.77,"steel",up="tread",north="rib")
    b(5.62,0,6.26,10.38,1.36,11.02,"rubber",down="inlet")
    b(5.62,1.32,14.35,10.38,6.08,16,"rubber",south="inlet")

def solder(m):
    b=m.box
    crew=m.series=="despicable"
    lab=m.series=="phineas"
    stand(m)
    m.chamfer(.62,2.38,6.33,15.38,14.81,15.46,"shell",1.17 if crew else .51,"stitch" if crew else "vents")
    b(1,2.96,1.05,15,5.77,10.92,"steel",north="stripe" if not lab else "hazard",up="tread")
    b(3.41,5.6,1.33,12.59,6.13,8.21,"rubber",up="network")
    b(4.14,6,2.01,11.86,6.28,7.21,"blue",up="coil")
    # Open loading chute, rear bus, tool rail and a mobile twin solder head.
    b(5.4,14.44,8.61,10.6,15.18,13.81,"rubber",up="mesh")
    for x in (4.78,10.52):b(x,14.54,8.12,x+.7,16,14.22,"copper")
    for z in (8.08,13.54):b(5.41,14.56,z,10.47,15.97,z+.67,"steel")
    b(.73,10.64,4.89,15.27,13.54,9.33,"edge",north="stitch" if crew else "rib")
    b(1.63,10.94,4.51,14.37,12.23,5.42,"shadow")
    for x in (1.72,12.97):
        b(x,4.86,3.63,x+1.31,12.85,5.49,"steel")
        b(x-.38,6.49,3.19,x+1.69,7.89,5.92,"copper")
    if lab:
        b(.2,6.03,7.48,1.15,15.53,9.86,"copper")
        for y in (9.13,11.24,13.35):b(.11,y,6.98,2.61,y+.71,10.41,"cyan")
        m.plaque(10.03,12.94,4.89,3.38,2.13,"warning")
    if crew:
        b(.52,9.77,7.97,15.48,11.61,15.54,"rubber")
        for x in (1.77,12.83):b(x,2.93,.84,x+1.4,5.83,1.66,"accent",north="stitch")
    m.status(1.45,3.51,.73,1.63,1.47)
    b(3.76,2.76,.58,12.24,4.92,1.31,"rubber",north="mesh")
    # Three aligned feed lamps and a return lip. Only occupancy bits enter
    # the public model. A finished lot slides under the physical tray handle.
    for i,x in enumerate((5.38,8,10.62)):
        b(x-.84,4.86,.45,x+.84,5.69,1.22,"edge")
        m.part("count"+str(2+i))
        b(x-.62,5.03,.31,x+.62,5.57,.63,"cyan" if not lab else "hot",bright=14)
        m.part("body")
    b(4.22,2.54,.19,11.78,2.91,1.17,"steel")
    m.part("count5")
    b(4.47,2.94,.11,11.53,4.68,.78,"copper",north="tread")
    b(5.97,3.12,.03,10.03,4.41,.5,"pale",north="latch")
    b(4.36,3.11,.02,5.29,4.52,.62,"cyan",bright=14)
    m.part("act")
    b(6.12,10.18,2.58,9.88,13.68,5.64,"accent",north="coil")
    if crew:m.disc(8,12,2.24,1.91,2.78,"goggle","pale")
    for x in (6.61,8.5):
        b(x,8.37,3.44,x+.89,10.49,4.58,"copper")
        b(x+.22,7.12,3.67,x+.67,8.47,4.35,"pale")
    m.part("count1")
    b(6.71,6.81,3.42,7.4,7.43,4.59,"cyan",bright=14)
    b(8.61,6.81,3.42,9.3,7.43,4.59,"hot",bright=14)
    m.part("body")

def dock(m):
    b=m.box
    crew=m.series=="despicable"
    lab=m.series=="phineas"
    stand(m)
    m.chamfer(1,2.38,1.12,15,5.64,14.88,"shell",.69,"stitch" if crew else "vents")
    b(3.42,5.47,3.54,12.58,6.18,11.31,"rubber",up="cell")
    for x in (4.39,9.82):
        b(x,6.02,6.36,x+1.79,6.75,8.35,"copper")
    b(2.07,5.37,10.34,13.93,10.06,14.28,"steel",north="coil")
    if lab:
        for i in range(3):b(1.11,6.23+i*1.41,9.18,14.89,6.89+i*1.41,12.09,"lilac",north="rib")
        b(6.54,9.78,10.83,9.46,12.48,13.75,"cyan",up="gem")
    elif crew:
        for x in (4.67,11.33):m.disc(x,9.22,2.64,9.27,10.88,"goggle","pale")
        b(1.98,7.99,10.23,14.02,9.87,14.46,"rubber")
    else:
        for x in (2.43,10.37):b(x,6.35,10.02,x+3.2,9.68,13.15,"copper",north="rib")
    m.status(10.49,3.28,.86,2.53,1.42)
    m.disc(4,4,1.76,.91,1.84,"dial","steel")
    # The front needle and the sliding jaws follow the actual device in the slot.
    m.part("act")
    b(3.89,3.81,.68,4.11,5.37,.96,"hot")
    for idx,x in enumerate((1.12,12.81)):
        m.part("count"+str(idx+1))
        b(x,5.39,4.77,x+2.07,9.37,9.44,"accent")
        b(x-.34,7.13,4.45,x+2.41,8.66,9.65,"copper")
    m.part("body")

def shred(m):
    b=m.box
    stand(m)
    crew=m.series=="despicable"
    lab=m.series=="phineas"
    m.chamfer(1.64,2.24,2.24,14.36,10.33,13.78,"steel",.67,"stitch" if crew else "vents")
    b(3,3.16,1.84,13,9.46,2.81,"rubber",north="glass")
    for i,x in enumerate((3.62,5.08,6.54,8.01,9.47,10.93)):
        b(x,3.91,1.61,x+.88,5.05+(i*3%4)*.43,1.98,"pale",angle=22.5 if i%2 else -22.5)
    b(1.04,9.21,1.12,14.96,12.82,14.88,"shell",north="hazard" if lab else "stripe")
    b(2.63,12.69,5.31,13.37,13.33,10.69,"rubber",up="mesh")
    for z in (4.62,9.96):b(2.37,12.78,z,13.63,13.99,z+1.25,"edge")
    for x in (1.21,13.11):b(x,2.51,2.13,x+1.68,9.63,12.13,"shell",north="rib")
    if crew:
        b(.97,10.09,1,15.03,11.94,15,"rubber")
        for x in (6.19,9.81):m.disc(x,11.16,1.78,.53,1.27,"goggle","pale")
    if lab:
        b(12.81,10.78,10.86,14.79,15.48,13.12,"copper")
        b(12.55,13.86,10.54,15.06,15.96,13.52,"hot",north="gem")
    m.status(2.06,10.34,.57,1.91,1.42)
    m.part("act")
    for i in range(8):
        x=3.12+i*1.27
        b(x,12.71,6.51,x+.81,13.67,9.63,"pale",up="tread")
    m.part("body")

def bulkhead(m):
    # A structural tailpiece fills the wall all the way to the adjoining
    # block. The machinery sits proud of the gasket, with real rear sockets.
    b=m.box
    b(0,0,12.88,16,16,15.6 if m.kind=="sluice" else 15.92,"steel",south="hatch",north="tread")
    b(.21,.19,12.57,15.79,15.81,13.07,"rubber",north="rib")
    for x in (.29,14.61):
        for y in (.22,14.65):b(x,y,12.36,x+1.1,y+1.07,12.75,"copper",north="knob")

def headgate(m):
    from hydraulics import form
    form(m)
    bulkhead(m)
    # Dry face. The return stem can open the bypass, never the supply.
    # Leave the lower contact accessible. Use a dark throat behind the rim.
    m.part("body")
    b=m.box
    x,y=8,11.38
    rim="yellow" if m.series=="despicable" else "lilac" if m.series=="phineas" else "copper"
    b(4.09,7.53,15.38,11.91,15.23,15.68,"edge",south="mesh")
    b(5.23,8.52,15.42,10.77,14.18,15.69,"shadow",south="drumcap")
    b(7.38,10.75,15.47,8.62,12.01,15.85,"steel")
    # Graduated pressure glass at the left of the wheel.
    b(12.44,2.52,15.28,15.11,14.88,15.71,"rubber",south="glass")
    b(12.94,3.71,15.65,14.55,13.69,15.74,"shadow")
    for j in range(10):
        u=4.02+j*.99
        b(14.06 if j%2==0 else 14.37,u,15.72,14.88,u+.17,15.94,"pale")
    for u in (2.43,13.77):b(12.28,u,15.44,15.24,u+.81,15.89,rim,south="rib")
    m.part("count1")
    b(12.97,3,15.74,14.52,13.61,15.78,"cyan")
    b(12.97,13.37,15.78,14.52,13.62,15.85,"pale")
    m.part("body")
    b(1.05,3,15.32,3.68,14.75,15.72,"edge",south="rib")
    for u in (3.45,13.21):
        b(1.87,u,15.68,2.84,u+1.12,15.84,"steel",south="knob")
    # Security seal on the dry side. The stem itself remains turnable.
    b(6.11,4.22,15.46,9.89,6.31,15.87,"edge",south="hazard")
    for side in (-1,1):
        a=8+side*.88
        b(a-.15,6.08,15.72,a+.15,8.48,15.89,"copper")
    b(7.31,4.75,15.81,8.69,6.81,15.94,"yellow",south="knob")
    # An arrow on the right follows the state of the return spring.
    for lit in (False,True):
        m.part("count3" if lit else "body")
        z=15.82 if lit else 15.73
        ink="cyan" if lit else "pale"
        b(2.03,7.83,z,2.75,11.97,z+.08,ink,bright=13 if lit else 0)
        for k in range(3):
            u,v=6.55+.45*k,.37+.34*k
            b(2.39-v,u,z,2.39+v,u+.46,z+.06,ink,bright=13 if lit else 0)
    # Profiled eight-piece wheel, centred on ControlFace.RETURN. Kept in
    # the last half-unit of the block so a rear cable still meets its socket.
    m.part("count2")
    b(x-3.1,y-.32,15.74,x+3.1,y+.32,15.85,"steel")
    b(x-.32,y-3.1,15.75,x+.32,y+3.1,15.86,"steel")
    for side in (-1,1):
        a,bx=x+2.99*side,y+2.99*side
        b(x-1.42,bx-.43,15.76,x+1.42,bx+.43,15.91,rim)
        for angle in (-45,0,45):
            b(a-.43,y-1.42,15.75,a+.43,y+1.42,15.93+angle/3000,rim,angle=angle,pivot=(x,y,15.81))
    b(x-1.09,y-1.1,15.83,x+1.09,y+1.1,15.95,"edge",south="knob")
    b(x-.34,y+2.53,15.89,x+.34,y+3.45,15.98,"pale")
    m.part("body")

def sideflanges(m,y):
    # A continuous coupling between adjacent iron cabinets.
    for x,X in [(0,2.1),(13.9,16)]:
        m.box(x,y-2.27,5.72,X,y+2.27,10.28,"copper",east="both",west="both")
        u=.63 if x==0 else 14.43
        m.box(u,y-2.73,5.27,u+.94,y+2.73,10.73,"steel",north="rib")

def cistern(m):
    bulkhead(m)
    crew=m.series=="despicable"
    lab=m.series=="phineas"
    b=m.box
    d=m.disc
    for y in (.16,12.77):
        m.chamfer(.67,y,.84,15.33,y+2.07,15.16,"steel",.74,"stitch" if crew else "rib")
    m.chamfer(1.11,1.56,2.41,14.89,13.42,14.76,"shell",1.24,"glass")
    sideflanges(m,5.87)
    for x in (1.17,7.23):
        b(x,1.88,1.6,x+.75,13.16,4.27,"copper")
    b(1.89,2.01,2.09,7.28,13.01,2.66,"rubber",north="glass")
    for j in range(10):
        y=2.61+j*1.03
        b(5.47 if j%2==0 else 6.43,y,1.42,7.44,y+.19,1.77,"pale")
    b(8.27,2.19,1.92,14.57,12.85,4.21,"shell",north="stitch" if crew else "rib")
    d(11.62,10.42,2.91,1.06,2.61,"dial","steel")
    b(9,3.2,1.49,14.05,7.06,2.62,"edge",north="tread")
    if lab:
        for i in range(3):b(9.54+i*1.38,3.59,1.05,10.25+i*1.38,6.6-i*.61,1.7,"lilac",north="coil")
        b(10.47,12.84,8.1,13.05,15.85,10.7,"copper",up="knob")
    elif crew:
        for i in range(2):d(10.28+i*2.52,5.59,1.18,.92,1.81,"goggle","pale")
    else:
        b(9.33,4.01,1.17,13.76,6.37,1.65,"steel",north="warning")
    b(5.46,14.36,5.46,10.54,16,10.54,"copper",up="inlet")
    b(5.48,0,5.48,10.52,.68,10.52,"copper",down="both")
    b(5.38,3.82,14.42,10.62,9.06,16,"copper",south="both")
    m.status(10.08,.57,.46,3.01,1.14)
    m.part("act")
    b(11.46,10.01,.57,11.81,12.5,1.13,"hot")
    d(11.62,10.42,.51,.29,.88,"pin","pale",5)
    m.part("count1")
    b(2.01,2.10,1.85,7.22,12.71,2.33,"cyan",north="cyan")
    b(2.04,12.29,1.789,7.18,12.76,2.03,"pale")
    m.part("tap")
    b(6.39,14.98,5.19,9.61,15.7,5.49,"cyan",bright=12)
    m.part("body")

def booster(m):
    bulkhead(m)
    b=m.box
    d=m.disc
    stand(m)
    crew=m.series=="despicable"
    lab=m.series=="phineas"
    m.chamfer(1.3,2.47,6.28,14.7,13.76,14.53,"shell",1.42,"coil" if lab else "rib")
    sideflanges(m,5.87)
    # The pump housing, rear motor, pipes and removable front impeller.
    d(8,8.35,6.33,3.54,8.52,"drumcap","steel")
    d(8,8.35,5.31,3.12,3.71,"goggle" if crew else "mesh","copper")
    for x in (1.63,12.1):
        for y in (3.01,11.71):
            b(x,y,3.41,x+2.27,y+2.31,7.74,"copper",north="knob")
    b(1.48,12.19,8.39,3.98,15.42,10.77,"copper")
    b(12.04,12.26,8.41,14.53,15.44,10.77,"copper")
    b(1.8,13.82,8.6,14.25,15.61,10.61,"edge" if crew else "copper",north="tread")
    if lab:
        b(5.82,12.89,7.76,10.18,15.77,11.4,"lilac",north="hazard")
        d(8,14.18,1.37,6.88,8.19,"dial","copper")
    if crew:
        for x in (5.94,10.06):d(x,13.55,1.91,6.57,9.24,"goggle","edge")
    m.status(6.07,1.28,.97,3.86,1.57)
    m.part("act")
    for angle in (0,45):
        b(3.21,7.87,1.98+angle*.001,12.79,8.83,2.78+angle*.001,"lilac" if lab else "pale",
            north="stripe" if crew else "rib",angle=angle,pivot=(8,8.35,2.1))
        b(7.52,3.56,1.87+angle*.001,8.48,13.14,2.89+angle*.001,"accent",
            north="hazard" if lab else "tread",angle=angle,pivot=(8,8.35,2.1))
    d(8,8.35,1.42,1.26,3.52,"pin","copper")
    b(7.68,11.19,1.59,8.32,12.41,2.14,"yellow" if crew else "cyan")
    m.part("body")

def field_fittings():
    # The two detachable pods clip to the fixed rear support, not to the
    # moving optic. Even the inset versions keep both lamps in the opening.
    from night_shop import fittings, REC
    # left edge, foot, front depth, connection depth, tip
    bases={"watch":(2.41,3.8,7.19,10.64,12.41),
           "geophone":(2.7,3.49,8.85,11.86,12.15),
           "beam":(3.86,4.2,8.48,11.78,11.66),
           "horn":(1.37,2.38,4.37,11.81,10.25),
           "lens":(2.04,1.58,5.75,7.58,7.08)}
    for series in P.SERIES:
        for kind,(x,y,z,back,top) in bases.items():
            m=Form(series,kind)
            fittings(m,list(REC).index(kind))
            b=m.box
            bridge=6.92 if kind in ("horn","lens") else 5.34
            m.part("count1")
            b(x+.31,y+.51,z+.93,bridge,y+1.35,back,"steel",north="clip")
            b(x,y,z,x+1.91,y+3.46,z+1.65,"rubber",north="vents")
            b(x-.08,y+2.52,z-.17,x+1.97,y+3.12,z+1.58,"copper")
            b(x+.32,y+3.32,z+.33,x+1.54,y+4.03,z+1.36,"edge")
            b(x+.7,y+3.8,z+.62,x+1.17,top,z+1.1,"steel")
            if series=="phineas":
                m.disc(x+.93,top,.72,z+.22,z+1.42,"gem","lilac",5)
            elif series=="despicable":
                b(x+.29,top-1.11,z+.23,x+1.57,top+.23,z+1.39,"yellow",north="hazard")
            else:
                b(x+.59,top-.9,z+.46,x+1.25,top+.16,z+1.23,"copper")
            m.part("count3")
            b(x+.29,y+.67,z-.14,x+1.62,y+1.6,z+.08,"cyan",bright=12)
            m.part("count2")
            left=16-x-2.04
            b(16-bridge,y+.55,z+1.14,left+1.87,y+1.22,back+.12,"steel",north="clip")
            b(left,y-.07,z+.21,left+2.07,y+3.91,z+2.26,"steel",north="cell")
            b(left+.17,y+3.8,z+.39,left+1.91,y+4.24,z+1.95,"copper")
            b(left-.11,y+2.81,z+.07,left+2.18,y+3.31,z+2.33,"edge")
            b(left-.06,y+.06,z+.04,left+2.13,y+.56,z+2.28,"rubber")
            m.part("count4")
            b(left+.56,y+.92,z+.03,left+1.46,y+2.46,z+.32,"yellow",bright=12)
            bake(m)

def aerial_fitting():
    # The folded dipole fits inside the reveal even when the post is flush.
    from night_shop import fittings, REC
    for series in P.SERIES:
        m=Form(series,"dispatch")
        fittings(m,list(REC).index("dispatch"))
        b=m.box
        m.part("count1")
        b(6.91,8.52,7.62,9.09,14.01,9.56,"steel",north="coil")
        b(7.43,10.07,7.16,8.57,15.91,8.31,"copper")
        for j in range(3):
            y=11.11+j*1.95
            start=1.67+j*1.24
            b(start,y,7.51,16-start,y+.59,8.26,"edge" if j==0 else "pale")
            for x in (start,15.21-start):
                b(x,y-.22,7.26,x+.79,y+.81,8.51,"copper",north="knob")
        b(7.55,9.46,6.94,8.45,10.47,7.64,"cyan",bright=8)
        bake(m)

def pushbuttons():
    # A two-position press cap replaces the painted indicators on equipment
    # that supports a local stop. Regenerate only the four status submodels,
    # leaving populated field fittings, hulls and other animations intact.
    import re
    source=(P.ART.parents[2]/"src/frostbases/ControlFace.java").read_text(encoding="utf-8")
    keys=re.findall(r"^        bind\(([A-Z_]+),([\d.,]+)\);$",source,re.M)
    assert len(keys)==12
    home=P.ART/"models/block/power"
    for name,args in keys:
        x,y,z,w,h=map(float,args.split(','))
        kind=name.lower()
        for series in P.SERIES:
            m=Form(series,kind)
            b=m.box
            for state,light in (("dark",0),("live",14),("low",13),("off",0)):
                m.part("sign_"+state)
                rim="copper" if series=="phineas" else "steel" if series=="standard" else "yellow"
                depth=z-(.89 if state=="off" else .55)
                b(x-.38,y-.28,z-.31,x+w+.38,y+h+.28,z+.13,"rubber")
                b(x-.19,y-.14,depth+.07,x+w+.19,y+h+.14,z-.19,rim)
                m.plaque(x,y,depth,w,h,state,"shadow",.12,light)
                for dx in (x-.52,x+w+.28):
                    b(dx,y-.14,z-.46,dx+.22,y+h+.14,z-.11,rim,north="knob")
                b(x+w*.16,y-.29,z-.32,x+w*.84,y-.17,z-.05,"pale",bright=3)
                which="sign_"+state
                dest=home/(series+"_"+kind+"_"+which+".json")
                doc=json.loads(dest.read_bytes())
                doc["elements"]=m.parts[which]
                P.write(dest,doc)


def charge_latch():
    # The slot in the base is empty until a server-backed cartridge is seated.
    from night_shop import fittings, REC
    for series in P.SERIES:
        m=Form(series,"last_seal")
        fittings(m,list(REC).index("last_seal"))
        b=m.box
        b(4.28,2.38,1.14,11.72,4.87,2.54,"edge",north="vents")
        b(4.65,2.67,.96,11.35,4.57,1.17,"rubber")
        m.part("count1")
        b(4.8,2.76,.49,11.2,4.48,1.28,"copper",north="hazard")
        for x in (4.72,10.38):b(x,2.63,.32,x+.9,4.66,1.21,"pale",north="tread")
        b(6.74,2.9,.13,9.26,4.29,.54,"copper",north="latch")
        bake(m)

def handbook(d,i):
    patches={
        "power.frostbases.port.cable": ("Тестер покажет цепь. Кусачки разомкнут стык.", "Use a line tester to trace the wire or cutters to open a joint."),
        "power.frostbases.aim_arm": ("Наведи кусачки на край обшитого кабеля или стык двух кабелей.", "Aim at the edge of a lined cable or a cable joint."),
        "power.frostbases.insulated": ("Контакт разомкнут. Нажми кусачками на полосатую муфту для соединения.", "Use the cutters on the striped collar to reconnect this joint."),
        "power.frostbases.bridge_tip": ("Кусачки разъединяют соседние кабели.", "Cutters isolate neighbouring cables."),
        "power.frostbases.use.hatch": ("Нажми по створке. Для отделки приложи блок к закрытой двери.", "Use the leaf. Apply a block to the closed door to change the finish."),
        "power.frostbases.use.shutter": ("Нажми по створке или потяни кольцо изнутри. Закрытую дверь можно обшить.", "Use either leaf or the inside ring. Fit a panel while closed."),
        "door.frostbases.split_ok": ("Секция ослаблена. Ремкомплект закроет трещины.", "The plate is weakened. Patch it with a repair kit."),
        "power.frostbases.action.blocked": ("Топка занята. Shift + ПКМ откроет её.", "Firebox busy. Sneak-use to open it."),
        "door.frostbases.finish_hint": ("Приложи блок обшивки к закрытой двери.", "Apply a block to the closed door to refinish it."),
        "power.frostbases.action.inspect": ("Shift + ПКМ  ·  Открыть панель", "Sneak-use to open controls"),
        "power.frostbases.action.turn_frame": ("Поверни предмет в соседней рамке в течение 20 секунд.", "Turn a nearby framed item within 20 seconds."),
        "door.frostbases.feather_tip": ("«Связать с рамкой» · поверни предмет рядом.", "Choose a frame, then turn the item in it."),
        "power.frostbases.action.trace": ("ПКМ тестером · подсветить свою трассу на 5 секунд.", "Use tester · reveal your cable route for five seconds."),
        "power.frostbases.aim.bypass": ("%s  ·  Сброс у заднего колеса", "%s  ·  Release at rear wheel"),
        "power.frostbases.aim.emergency": ("%s  ·  Срезать пломбу слива", "%s  ·  Cut drain seal"),
        "power.frostbases.aim.break_feed": ("%s  ·  Остановить подачу", "%s  ·  Stop feed"),
        "power.frostbases.aim.recover": ("%s  ·  Вернуть воду в баки", "%s  ·  Return water to tanks"),
        "power.frostbases.aim.inspect": ("%s  ·  Открыть панель", "%s  ·  Open panel"),
        "power.frostbases.use.beam": ("Тестер покажет луч. Напротив поставь блок аметиста или полированного андезита.", "Trace the beam with a tester. Face it towards amethyst or polished andesite."),
        "power.frostbases.use.periscope": ("Нажми для поворота. Настрой обход или управление от боковых контактов на видеопосте.", "Use to turn. Set patrol or side inputs at the monitor."),
        "power.frostbases.use.viewer": ("Камеры и экран на одной линии. Для снимка нужен лист в рюкзаке хозяина.", "Attach cameras to this line. The owner needs a sheet of paper in their bag to print."),
        "power.frostbases.use.moth": ("Пустой рукой смени режим. Приложи приёмник для зарядки. Кусачки погасят сигнал.", "Use an empty hand to switch modes. Charge with a receiver. Cutters silence the device."),
        "power.frostbases.aim.sweep": ("%s  ·  Режим помех", "%s  ·  Jammer mode"),
        "field.frostbases.mark": ("ПКМ · выбери вещь в рюкзаке.", "Use to select an item in your pack."),
        "field.frostbases.loose": ("Для отключения выбери метку в разделе «Маячки» на приёмнике.", "To silence, select the loose beacon in the receiver."),
        "field.frostbases.band": ("ПКМ · выбрать волну или проверить вещи", "Use to tune in or inspect items"),
        "field.frostbases.charge": ("Заряди от полевого аккумулятора или в зажиме.", "Charge with a battery or at a dock."),
        "field.frostbases.inspect": ("«Маячки» на приёмнике · проверить снаряжение", "Use the Beacons tab to check equipment."),
        "power.frostbases.use.sequencer": ("Входы по бокам и с поста. Выход спереди. Выбери условие срабатывания в настройках.", "Side inputs and a desk input. Output at the front. Select a rule in settings."),
        "power.frostbases.use.snare": ("Вставь нить. Петлю можно перепрыгнуть или перерезать кусачками. Против игроков — в своём убежище.", "Load string. Jump over or cut the snare with cutters. Affects players inside your base only."),
        "power.frostbases.use.last_seal": ("Вставь кассету заранее. Взведи пульт и подтверди пуск. Отбой до нуля сохранит заряд.", "Insert a cartridge before arming. Confirm to start. Abort before zero to keep the charge."),
        "power.frostbases.use.notices": ("Возьми бумагу в рюкзак. Напиши объявление прямо на доске. Подпись по желанию.", "Bring paper in your bag. Write directly on the board. A signature is optional."),
        "power.frostbases.aim.checkseal": ("%s  ·  План подрыва", "%s  ·  Demolition plan"),
        "power.frostbases.action.clock_stop": ("«Петли» меняют ход закрытой створки.", "Select hinges to reverse the closed door."),
        "power.frostbases.plan.slide": ("Ход створки · «Петли» на замке", "Change swing under Hinges"),
        "power.frostbases.use.sluice": ("Тестер измерит зал. Задай глубину на корпусе. Передний вентиль заливает и осушает, задний только возвращает воду.", "Check the room with a tester. Set depth on the case. Front wheel floods or drains, rear wheel only drains."),
        "power.frostbases.aim.branch": ("%s  ·  Нагрузка на провод", "%s  ·  Check line load"),
        "power.frostbases.aim.sheathe": ("%s  ·  Установить обшивку", "%s  ·  Fit a cover"),
        "power.frostbases.aim.melt": ("%s  ·  Снег плавится в смесителе", "%s  ·  Melt snow in a mixer"),
        "power.frostbases.aim.mount": ("%s  ·  Монтажный отсек", "%s  ·  Open service bay"),
        "power.frostbases.aim.dock": ("%s  ·  Вставить в зажим", "%s  ·  Insert into dock"),
        "power.frostbases.aim.retrieve": ("%s  ·  Забрать из зажима", "%s  ·  Remove from dock"),
        "power.frostbases.aim.bench": ("%s  ·  Открыть станок", "%s  ·  Open machine"),
        "power.frostbases.aim.charge_seal": ("%s  ·  Установить кассету", "%s  ·  Fit cartridge"),
        "power.frostbases.aim.press": ("%s  ·  Выбрать документ", "%s  ·  Choose a document"),
        "power.frostbases.aim.supply": ("%s  ·  Зарядить", "%s  ·  Load magazine"),
        "power.frostbases.aim.offer_part": ("%s  ·  Подать деталь", "%s  ·  Offer a part"),
        "power.frostbases.aim.collect": ("%s  ·  Забрать партию", "%s  ·  Collect output"),
        "power.frostbases.aim.assemble": ("%s  ·  Выбрать изделие", "%s  ·  Choose a product"),
        "power.frostbases.aim.check_tray": ("%s  ·  Сверить детали", "%s  ·  Check parts"),
        "power.frostbases.use.inlet": ("Монтажный ключ меняет направление. Рукоять ограничивает поток.", "Reverse with a wrench. Turn the handle to limit power."),
        "power.frostbases.use.diffuser": ("Кран над стеклом открывает впуск. Маховик справа взводит и выпускает смесь. Корпус — заправка и настройка.", "Top tap for fluid input. Right wheel to arm and release. Use the housing to refill and adjust."),
        "power.frostbases.use.dispatch": ("Подключи к посту. Проверь номер у радиомодуля датчика. В приёмнике открой «Связь» → «Пост».", "Wire to a desk. Match the plate number on sensor modules. Tune a receiver to your desk."),
        "part.frostbases.radio": ("Вставь в отсек датчика, камеры или рупора. Нужен передатчик.", "Fit in a sensor, camera or horn. Needs a dispatch."),
        "part.frostbases.repair_kit": ("Нажми по трещине в броне. Ядро чини через панель.", "Use on a cracked plate. Repair the core in its panel."),
        "part.frostbases.pack": ("ПКМ · отдать заряд. Нажми по датчику для установки.", "Use to charge tools or fit to a sensor."),
        "part.frostbases.aerial": ("Вставь в приёмник или в передатчик для дальней связи.", "Fit to a receiver or dispatch for more range."),
        "part.frostbases.driver": ("Коммутирует силовую цепь. Нужна электронная лампа.", "Switches a heavy load. Requires an electron tube."),
        "part.frostbases.substrate": ("Пресс над чашей. Заготовка для печатных плат.", "Use a press above a basin. A blank for circuit boards."),
        "part.frostbases.optic": ("Отполируй стекло наждачной бумагой Create.", "Polish glass with Create sandpaper."),
        "part.frostbases.spanner": ("Открывает отсеки, меняет петли и направление ввода.", "Access bays, hinges and port direction."),
        "part.frostbases.tester": ("Нажми на кабель: трасса на поверхности, красный знак — разрыв. Наведи для нагрузки.", "Use on wiring: trace the surface route, red marks a break. Look at it for load."),
        "power.frostbases.aim.splice": ("Свой стык · %s    Чужой · удерживай", "Your joint · %s    Other lines · hold"),
        "power.frostbases.aim.cut_terminal": ("Держи %s · срезать клемму", "Hold %s to cut the terminal"),
        "power.frostbases.aim.find_terminal": ("Клемма левее лотка", "The terminal is left of the tray"),
        "part.frostbases.cutters": ("На своём кабеле щёлкни по стыку. На чужом удерживай три секунды. Обе жилы должны быть открыты.", "Click your own cable joint. Hold for three seconds on another player’s line. Both arms must be exposed."),
    }
    for key,local in patches.items():d[key]=local[i]

def camera_mounts():
    # Bridge the existing support arm to a real surface without rotating the lens.
    home=P.ART/"models/block/power"
    for series in P.SERIES:
        for kind in ("lens","periscope"):
            m=Form(series,kind); b=m.box
            # Every camera has the same six faces, orientation and electrical
            # socket. Only the mounting hardware differs: a pressed steel
            # angle, the crew's rubber-isolated clamp, or a ceramic conduit.
            if series=="standard":
                m.part("mount_wall")
                b(4.5,1.05,14.55,11.5,5.25,16,"steel",north="rib")
                for x in (4.8,10.05):
                    b(x,1.4,14.18,x+1.15,5,14.55,"copper",north="clip")
                    b(x+.15,3.8,14,x+.95,4.7,14.18,"steel",north="pin")
                m.part("mount_floor")
                b(4.3,0,6.8,11.7,.76,14.5,"steel",up="rib")
                b(6.6,.76,8.2,9.42,2.35,13.7,"steel")
                for x in (4.65,10.35):b(x,.76,7.15,x+1,1.08,8.15,"copper",up="pin")
                m.part("mount_ceiling")
                b(4.6,15.2,10.6,11.4,16,15.5,"steel",down="rib")
                b(6.65,3.55,12.4,9.35,15.2,14.45,"steel",north="rib")
                for y in (5.1,10.6):b(6.25,y,12.05,9.75,y+.8,14.8,"copper",north="clip")
            elif series=="despicable":
                # Stepped octagonal-looking boot and twin clamp fingers. The
                # enlarged rubber washers keep the assembly chunky, but low.
                m.part("mount_wall")
                b(4.4,1.25,15.15,11.6,5.1,16,"rubber",north="stitch")
                b(4.85,1.65,14.35,11.15,4.7,15.2,"yellow",north="shell")
                for x in (4.8,9.65):
                    b(x,2.15,13.9,x+1.55,4.2,14.55,"edge",north="pin")
                m.part("mount_floor")
                b(3.9,0,7.65,12.1,.62,14.1,"rubber",up="stitch")
                b(4.6,.62,6.9,11.4,1.25,14.85,"yellow",up="shell")
                b(6.15,1.25,8.25,9.85,2.45,13.55,"steel",up="rib")
                for x in (4.65,10.25):b(x,.95,10.15,x+1.05,1.8,12.65,"edge",up="pin")
                m.part("mount_ceiling")
                b(4.1,15.5,10.15,11.9,16,15.75,"rubber",down="stitch")
                b(4.8,14.7,9.7,11.2,15.5,15.9,"yellow",down="shell")
                b(6.55,3.55,12.42,9.45,14.7,14.7,"steel",north="rib")
                for y in (5.,7.1,9.2,11.3,13.4):
                    b(6.15,y,12.05,9.85,y+.8,15.05,"yellow",north="stitch")
            else:
                # Porcelain wall shoe and twin copper delivery tubes, with
                # an obvious physical elbow instead of an oversized plate.
                m.part("mount_wall")
                b(5.2,.95,14.9,10.8,5.45,16,"pale",north="shell")
                b(5.4,1.5,14.18,7.05,4.85,14.9,"copper",north="coil")
                b(8.95,1.5,14.18,10.6,4.85,14.9,"copper",north="coil")
                b(6.8,2.15,14.1,9.2,3.7,14.9,"steel",north="clip")
                m.part("mount_floor")
                b(4.45,0,8.25,11.55,.65,14.6,"pale",up="shell")
                b(5.2,.65,9.35,6.7,2.5,13.65,"copper",north="coil",east="coil")
                b(9.3,.65,9.35,10.8,2.5,13.65,"copper",north="coil",west="coil")
                b(6.6,1.4,10.7,9.4,2.35,13.2,"steel",up="rib")
                m.part("mount_ceiling")
                b(4.75,15.25,10,11.25,16,15.8,"pale",down="shell")
                for x in (5.6,9.05):
                    b(x,4.05,12.65,x+1.35,15.25,14.2,"copper",north="coil")
                    b(x-.2,4,12.1,x+1.55,5.15,14.65,"steel",north="clip")
                b(5.6,3.55,12.35,10.4,4.5,14.55,"pale",north="rib")
                for y in (8,12.2):b(5.4,y,12.2,10.6,y+.68,14.7,"steel",north="clip")
            textures={"skin":"frostbases:block/power/night_"+series,
                      "print":"frostbases:block/power/night_marks_"+series,
                      "particle":"frostbases:block/power/chip_"+series}
            for part in ("mount_wall","mount_floor","mount_ceiling"):
                P.write(home/(series+"_"+kind+"_"+part+".json"),dict(ambientocclusion=False,textures=textures,elements=m.parts[part]))
            # The original rear face is only a mounting plate, not the camera
            # itself. A compact socket stays on the base in every orientation.
            # Preserve the already-resolved faces verbatim; idempotent on a
            # second engineering pass after the night-model generator.
            body=home/(series+"_"+kind+"_body.json")
            plate=home/(series+"_"+kind+"_mount_plate.json")
            model=json.loads(body.read_text(encoding="utf-8"))
            def rear_panel(e):
                a,z=e["from"],e["to"]
                socket=a[0]>=5 and z[0]<=11 and a[1]<2 and z[1]<6
                return a[2]>=13.6 and not socket
            plates=[e for e in model["elements"] if rear_panel(e)]
            if plates:
                model["elements"]=[e for e in model["elements"] if not rear_panel(e)]
                def exact(path,data):
                    header=dict(data);pieces=header.pop("elements")
                    rendered=json.dumps(header,ensure_ascii=False,indent=2)[:-2]+',\n  "elements": [\n    '
                    rendered+=',\n    '.join(json.dumps(q,separators=(",",":")) for q in pieces)+'\n  ]\n}\n'
                    path.write_text(rendered,encoding="utf-8",newline="\n")
                exact(body,model)
                exact(plate,dict(ambientocclusion=False,textures=textures,elements=plates))
            else:
                assert plate.is_file(), (series,kind,"missing mounting plate")

def generate():
    camera_mounts()
    field_fittings()
    aerial_fitting()
    charge_latch()
    pushbuttons()
    tools()
    for key,build in [("fabricator",solder),("charger",dock),("shredder",shred),("cistern",cistern),("booster",booster),("sluice",headgate)]:
        for series in P.SERIES:
            m=Form(series,key)
            build(m)
            bake(m)
        P.states(key)
    for i,language in enumerate(("ru_ru","en_us")):
        path=P.ART/"lang"/(language+".json")
        d=json.loads(path.read_text(encoding="utf-8"))
        for key,(title,en,tip) in NAMES.items():
            d["item.frostbases."+key]=(title,en)[i]
            d["part.frostbases."+key]=(tip,{
                "lock_probe":"Quiet safe access. Use on a safe while holding the resonator.",
                "spanner":"Adjust hinges, redstone and fittings.", "tester":"Check contacts, wiring and detection area.",
                "cutters":"Isolate a wire or cut a trap linkage.", "repair_kit":"Replace damaged control parts.",
                "substrate":"Copper clad panel for the soldering bench.", "winding":"Coil for motors and radio equipment.",
                "optic":"Optical element for a camera or sight.", "board":"Sensor and automation logic.",
                "servo":"Moves bolts, valves and pivots.", "radio":"Tuned transmitter and receiver.",
                "driver":"Switches a heavy load.", "pack":"Charge in a dock and insert in a field device.",
                "aerial":"Extends radio and tag reception.", "cassette":"Insert in the demolition console before arming."
            }[key])[i]
        d["part.frostbases.solder"]=("Паяльная станция","Soldering bench")[i]
        for k,row in BLOCKS.items():
            base="block.frostbases."+k
            d[base]=row[3] if i else row[0]
            for j,series in enumerate(P.SERIES):d[base+"."+series]=row[3]+(" · North"," · Banana"," · Lab")[j] if i else row[j]
            d["power.frostbases.port."+k]=("Контакты · сзади и снизу","Power from the back and below")[i]
            d["power.frostbases.use."+k]=row[4] if not i else "Use the front of the machine."
            if k=="cistern":d["power.frostbases.port."+k]=("Вода сверху · самотёк","Top water inlet · passive")[i]
        for key,(title,en) in {
            "resin_dose":("Липкая смола","Tack resin"),
            "mist_dose":("Дымовая смесь","Smoke compound"),
            "frost_dose":("Холодная взвесь","Frost suspension")
        }.items():d["item.frostbases."+key]=(title,en)[i]
        handbook(d,i)
        P.write(path,d)

if __name__=="__main__":generate()
