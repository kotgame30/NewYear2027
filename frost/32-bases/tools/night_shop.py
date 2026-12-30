"""Source for the night workshop. Reuses FrostBases UVs and the face overlap pass."""
from pathlib import Path
import math
import json
from copy import deepcopy
from pixels import Sprite, shift, grain, mix
import power_paint
from power_forms import Form
import make_power as P

# Components are common. The only finish token is wool.
P.MATERIALS.update(T="tripwire_hook",P="piston",E="ender_pearl",M="amethyst_shard",
                   U="spyglass",J="gold_ingot",Y="string",Z="clock",V="glass_bottle",O="obsidian",
                   X="crossbow",W="white_wool",b="book",h="honeycomb",a="paper",p="oak_planks",
                   r="repeater",q="quartz",s="slime_ball",g="glowstone_dust",t="iron_trapdoor",
                   f="fermented_spider_eye",m="magma_cream",i="iron_nugget",l="lightning_rod",
                   n="snowball",d="diamond_pickaxe",v="slime_block",k="compass",y="chain",u="hopper")
P.MATERIALS.pop("W")
REC={
    "notices": (["pYp","aWa","pIp"],1),
    "last_seal": (["MDM","OWO","rOr"],1),
    "escape": (["IPI","rWr","CtC"],1),
    "diffuser": (["VtV","CWC","rMC"],1),
    "snare": (["TYT","YWI","pCp"],1),
    "sentry": (["IXI","rWr","CMC"],1),
    "sequencer": (["rZr","CWC","IRI"],1),
    "moth": ([" M ","CWC","iRi"],1),
    "dispatch": ([" l ","rWr","CMC"],1),
    "lens": ([" I ","UWU","CRC"],1),
    "periscope": (["PIP","UWU","CJC"],1),
    "viewer": (["GGG","rWr","ICI"],1),
    "trip": ([" T ","CWC"," R "],2),
    "beam": (["GMG","CWC"," R "],1),
    "watch": (["UMI","CWC"," R "],1),
    "geophone": ([" S ","MWM","CRC"],1),
    "bell": ([" C ","CWC"," K "],1),
    "horn": (["INI","CWC"," R "],1),
    "patrol": (["GZG","rWr","ICI"],1),
}
# Short descriptions double as contextual help on the local panel.
TEXT={
 "notices":("Доска объявлений","Доска подработок","Рекламинатор","Дайте листу бумаги имя на наковальне и нажмите по доске. Подпись по желанию. Договоритесь лично.","Notice board"),
 "last_seal":("Последняя печать","Чёрная смена · печать","Финал-инатор · печать","Настоящее самоуничтожение базы. Осмотр с оком Эндера. Только при подтверждении хозяина. Пустая рука отменяет отсчёт.","Last seal"),
 "escape":("Аварийный рычаг","Вахта № 13","Бегствомотиватор","Сбоку щиток и дверь. Снимет ветку, закроет свободный проход, даст импульс вперёд. Вернуть ток можно на щитке.","Escape lever"),
 "diffuser":("Колба тумана","Поливочная бригада","Пеленатор","Кран над стеклом · подача из трубы. Пустая рука по корпусу · взвод и выпуск. Для заправки вручную нажмите бутылочкой.","Brew diffuser"),
 "snare":("Натяжная петля","Ловушка для ботинок","Запутывинатор","Вставь нить. Петлю можно перепрыгнуть или перерезать кусачками. Против игроков — в своём убежище.","Foot snare"),
 "sentry":("Снегомёт","Бригадный снежкомёт","Снежкострелинатор","Вставьте снежки. После хлопка шагните вбок или поднимите щит. Против игроков — только в своей базе.","Snow sentinel"),
 "sequencer":("Шаговое реле","Сменный бригадир","Если-то-инатор","Входы по бокам и с поста. Выход спереди. Часы задают порядок входов. «Резерв» сбросит верх щитка впереди.","Logic relay"),
 "moth":("Мотылёк","Карманный шпион","Жучкинатор","Пустой рукой смените режим. Приёмником зарядите. Ножницы гасят сигнал.","Field moth"),
 "dispatch":("Передатчик","Вышка бригады","Доносинатор","В приёмнике открой «Связь» → «Пост», чтобы услышать тревогу этой линии. Границы и стены ослабляют сигнал.","Alarm transmitter"),
 "lens":("Дозорная оптика","Глазок бригады","Смотринатор","Наклон меняет высоту обзора. По одной линии с монитором. Стена закрывает обзор.","Fixed camera"),
 "periscope":("Поворотная оптика","Крутоглаз","Панораминатор","ПКМ повернёт объектив. Часы включат обход или поворот от боковых контактов.","Pan camera"),
 "viewer":("Видеопост","Телевизор смены","Глядинатор","Камеры на одной линии. Бумага во второй руке даёт снимок владельцу. Гость только смотрит.","Camera monitor"),
 "trip":("Концевик","Щёлк-клик","Двереслушинатор","Прикрепи к стене прямо над дверью или направь язычок на створку. Ток не нужен.","Door contact"),
 "beam":("Световая нить","Луч-ловушка","Пересекатор","Напротив поставьте блок аметиста или полированного андезита. Медь покажет луч.","Light curtain"),
 "watch":("Сторожевой глаз","Круглый дежурный","Не-топай-инатор","Смотрит вперёд. Медленный шаг вдали обманет первый режим. Стена закроет обзор.","Watch sensor"),
 "geophone":("Сейсмоконтакт","Ухогайка","Шумоподозреватор","Слышит ломку блоков в шести шагах. Шерсть глушит вибрации. Режимы добавляют шум.","Vibration pickup"),
 "bell":("Пружинный звонок","Дзынь-бокс","Дверезвонинатор","От концевика или редстоуна без питания. ПКМ по чаше — проба. Shift + ПКМ — режим.","Spring bell"),
 "horn":("Рупор тревоги","Мегафон бригады","Переполохинатор","На общей линии с датчиком или пультом. Вход от красной пыли работает отдельно.","Alarm horn"),
 "patrol":("Пост охраны","Будка бригадира","Паникопульт","Подключите датчики под полом. Одна линия, один сектор. ПКМ снимет тревогу.","Watch desk")
}

def skin(series):
    if series=="standard":
        # Cold pressed steel replaces the olive motor paint on the outdoor devices.
        power_paint.FINISHES[series]=(0x526e80,0x293d4d,0xc0d2cf,0x222938,0x79ffdb,0xd58432,0x80939c)
    power_paint.atlas(series).png(P.ART/"textures/block/power"/("night_"+series+".png"))
    sheet=Sprite(256,256,0x202731)
    main,steel,pale,black,light,accent,edge=power_paint.FINISHES[series]
    # Original lens, curved horn baffles, oscilloscope, scratched nameplates.
    for index in range(64):
        t=Sprite(32,32,black)
        t.plate(0,0,32,32,steel)
        if index in (0,1,2,3):
            col=(0x33b8c2,0xff682e,0x6eabec,0xe4ce98)[index]
            for j in range(15,-1,-1):
                c=shift(edge,-16*j+221) if j>=12 else mix(0x0b121d,col,.09+.74*(j/12)**2)
                if j==13:c=black
                t.disk(16,16,j,c)
            t.disk(15,16,5,0x0c1724)
            t.rect(8,8,7,3,0xf5ffff,1);t.rect(8,10,3,4,0xa7fbff,1)
            t.rect(20,21,4,2,col)
            if series=="despicable": t.rect(3,3,26,4,main,1)
            if series=="phineas": t.rect(22,6,3,4,light)
        elif index==4:
            for j in range(15,-1,-1):
                t.disk(16,16,j,edge if j>=14 else mix(black,pale,.28*j/14))
            for x in range(7,28,4):
                h=round(math.sqrt(134-(x-16)**2))
                t.rect(x,16-h,2,h*2,0x0c131d)
            t.disk(16,16,5,steel);t.disk(16,16,3,accent)
        elif 5<=index<=8:
            t.rect(2,2,28,28,0x13292d,3)
            for x in range(5,30,4):
                t.rect(x,4,1,24,0x204441);t.rect(4,x,24,1,0x204441)
            if index==5:
                for x,y in [(6,16),(15,8),(21,20),(11,24)]:
                    t.rect(x,y,4,4,light)
                t.line(8,17,17,10,light);t.line(17,10,23,22,light)
            elif index==6:
                for i in range(25):
                    t.rect(i+4,round(16-9*math.sin(i*1.6)*math.exp(-.018*(i-11)**2)),1,2,light)
            elif index==7:
                t.stripes(4,5,24,4,0xe8a33c);t.stripes(4,23,24,4,0xe8a33c)
                t.rect(13,10,5,7,0xff6239);t.rect(13,18,5,3,0xff6239)
            else:
                for r in (3,7,11):
                    for i in range(-10,11):
                        a=i*math.pi/28
                        t.rect(round(15+r*math.cos(a)),round(16+r*math.sin(a)),2,2,light)
                t.rect(9,8,3,17,pale)
        elif index in (9,10,11):
            t.plate(0,0,32,32,main)
            if series=="standard":
                t.mountains(4,22,1,pale)
                t.rect(4,25,24,2,accent)
            elif series=="despicable":
                t.plate(5,7,22,18,steel,4)
                for x in (11,20):t.disk(x,14,4,pale);t.disk(x+index%3-1,15,2,black)
                t.rect(12,21,8,2,black)
            else:
                t.line(6,23,15,5,light);t.line(15,5,27,23,light)
                t.rect(6,23,21,2,light);t.rect(14,11,3,7,pale);t.rect(14,19,3,2,pale)
            for x in (3,28):t.screw(x,3)
        elif index==12:
            # Framed sights are the videophone's silk-screen, not a second feed.
            # Three pictograms, one physical set of corners. The open menu is private.
            t.rect(1,1,30,30,0x0d1d24,1)
            for x in range(4,29,2):t.rect(3,x,26,1,0x152f39)
            for a in (0,1):
                for b in (0,1):
                    t.rect(3+19*a,3+24*b,7,2,light)
                    t.rect(3+24*a,3+19*b,2,7,light)
            if series=="standard":
                t.disk(21,10,3,accent)
                for x in range(5,27):
                    h=max(0,13-abs(x-12)*2,9-abs(x-21)*2)
                    if h:t.rect(x,23-h,1,h,0x319787 if x<16 else 0x256470)
                    if h>=10:t.rect(x,23-h,1,3,pale)
                t.rect(5,23,22,1,light)
            elif series=="despicable":
                t.rect(3,14,26,4,0xa45d14)
                for x in (11,21):
                    t.disk(x,16,6,pale);t.disk(x,16,5,0x6d8591)
                    t.disk(x,16,4,0xf9ead2);t.disk(x-1,15,3,black)
                    t.rect(x-2,13,2,2,0xfaffff)
                t.rect(14,24,4,1,light)
            else:
                for x in range(5,27):
                    h=round(8*math.sin(math.pi*(x-5)/21))
                    t.rect(x,16-h,1,2,light);t.rect(x,16+h,1,2,light)
                t.disk(16,16,5,0x33b4c6);t.disk(16,16,3,black)
                t.rect(14,12,3,3,pale)
        elif index==60:
            for j in range(8):
                t.plate(0,j*4,32,4,shift(0x865030,(j*17)%19-8))
                for x in range(4):t.rect((x*13+j*23)%23,j*4+2,6,1,0x714531)
        elif index in (61,62,63):
            t.plate(0,0,32,32,(0xfdeac3,0xfdf6df,0xe8dfb5)[index-61])
            t.rect(3,5,16,3,(0xaa382c,0x286689,0x375532)[index-61])
            for yy in (11,14,17,20,23):t.rect(3,yy,15+(yy*index)%10,1,0x87664e)
            t.disk(24,24,4,0xa63c26);t.disk(24,24,2,0xd66e39)
        else:
            t.plate(0,0,32,32,pale)
            t.rect(1,1,30,5,accent);power_paint.number(t,6,11,str(index//5%5)+str(index%5),black,3,2)
            for x in range(4,29,3):t.rect(x,25,1+(x%2),4,black)
        sheet.paste(t,index%8*32,index//8*32)
    sheet.png(P.ART/"textures/block/power"/("night_marks_"+series+".png"))


def mount(m,i):
    b=m.box
    s=m.series
    f=s=="phineas"; y=s=="despicable"
    thin=m.kind in ("moth","trip","beam")
    e=4.15 if thin else 1.7
    m.chamfer(e,e,14.55,16-e,16-e,15.99,"steel",.74,"rib")
    if not thin:
        b(5.3,1.53,14.31,10.7,5.02,16,"rubber",south="inlet")
        for u in (2.9,12.9):
            b(u,2.4,14.17,u+.61,3.2,14.6,"copper")
    if y:
        for xx in (e+.16,15.26-e):
            b(xx,e+.77,13.98,xx+.59,15.32-e,14.54,"accent",north="stitch")
    if f:
        x=15.23-e
        b(x,e+.48,13.65,x+.73,16-e,14.56,"copper",north="coil")
    if not thin:m.plaque(2.15,10.93,14.01,2.74,2.96,"@9")


def fittings(m,i):
    b=m.box;d=m.disc
    lab=m.series=="phineas";crew=m.series=="despicable"
    if m.kind not in ('snare','last_seal','notices','bell'):mount(m,i)
    if m.kind=="trip":
        b(4.29,5.2,12.01,11.67,10.81,14.61,"shell",north="stripe" if not crew else "stitch")
        b(5,5.8,11.88,11,10.33,12.21,"rubber",north="clip")
        m.part("act");b(5.72,7.06,10.85,10.2,8.94,12.3,"copper",north="edge")
        if lab:b(6.7,8.81,11.1,9.34,11.48,11.82,"pale",north="warning")
        if crew:d(7.84,8.48,1.31,10.32,10.88,"pin")
        # Only present above a doorway. The feeler runs to the lower edge
        # of the lintel, without occupying the walking or door-swing cell.
        m.part("count1")
        b(6.41,.63,14.4,9.59,5.46,15.87,"rubber",north="clip")
        b(7.21,.08,13.89,8.79,4.21,14.58,"copper")
        b(6.85,.03,13.77,9.15,.84,15.92,"edge",north="pin")
        m.part("body");m.status(7.28,5.4,11.43,1.38)
    elif m.kind=="beam":
        if crew:d(8,8,3.95,11,14.72,"yellow","shell")
        else:m.chamfer(4.39,4.35,11.2,11.67,11.65,14.65,"shell",.55,"hatch")
        d(8,8,2.91,10.22,11.42,"bevel","edge",7)
        m.part("act");d(8,8,2.25,9.45,10.24,"@1","copper",7)
        m.part("body")
        if lab:
            for x in (4.11,11.13): b(x,6.2,10.22,x+.7,11.88,11.99,"pale",north="coil")
        m.status(6.79,4.51,10.03,2.29,.89)
    elif m.kind=="watch":
        if crew:
            d(8,8.4,5.43,10.2,14.71,"shell","accent")
            b(3.21,6.5,10,12.76,10.32,11.74,"rubber")
        else:
            m.chamfer(2.29,4.81,10.03,13.76,13.79,14.7,"shell",1.3,"vents")
        if lab:
            b(11.9,4.15,9.1,13.62,14.54,10.2,"copper",north="coil")
            b(12.12,14.47,9.18,13.41,15.63,10.1,"cyan",bright=8)
        m.part("act")
        d(8,9.1,3.7,7.81,10.1,"bevel","rubber")
        d(8,9.1,3.04,7.12,7.86,"@0" if not lab else "@2","pale")
        m.part("body")
        if not crew:b(2.19,13.13,7.22,12.98,14.19,10.8,"edge",north="accent")
        m.status(6.6,3.43,9.33,2.8,1.48)
    elif m.kind=="geophone":
        m.chamfer(2.76,3.3,11.35,13.18,12.83,14.71,"shell",1.13,"rib")
        if crew:
            for x in (3.4,12.6):d(x,11.7,2.14,10.5,13.45,"pin","rubber",7)
        if lab:
            for y in (4,7,10):b(1.11,y,10.34,3.02,y+1.6,12.75,"copper",north="coil")
        m.plaque(4.51,5.4,10.8,6.98,6.51,"@6",bright=3)
        m.part("act");b(4.69,7.54,10.18,11.29,8.3,10.69,"pale")
        b(7.32,6.93,9.83,8.69,9.17,10.24,"copper")
        m.part("body");m.status(6.46,3.23,10.66,3.11,1.32)
    elif m.kind=="bell":
        # A surface-mounted wind-up gong. The narrow spine and two mounting
        # ears leave the real wall visible, including in an unlined installation.
        metal="yellow" if crew else "lilac" if lab else "copper"
        m.chamfer(5.15,1.5,14.34,10.85,14.95,15.99,"steel",.74,"rib")
        m.chamfer(3.51,1.4,11.22,12.49,4.83,15.12,"shell",.63,"stitch" if crew else "hatch")
        for u in (3.4,11.4):
            b(u,7.81,14.56,u+1.2,12.27,15.99,"steel",north="rib")
            for v in (8,11):b(u+.09,v,14.29,u+1.11,v+1,14.57,"edge",north="pin")
        b(6.6,6.17,11.82,9.41,12.1,14.6,"rubber",east="coil",west="coil")
        # Flared lip, domed brass bowl, separate boss and centre fastener.
        d(8,9.83,4.96,11.74,12.89,"steel","rubber",11,back="steel")
        d(8,9.83,5.06,10.88,11.89,"edge",metal,11,back=metal)
        d(8,9.83,4.6,9.53,11.05,metal,metal,11)
        d(8,9.83,3.96,8.57,9.58,metal,"edge",11)
        d(8,9.83,3.04,8,8.62,"@9" if crew else metal,metal)
        d(8,9.83,1.27,7.45,8.07,"bevel","rubber",7)
        b(7.37,9.2,7.16,8.63,10.46,7.58,"steel",north="pin")
        if lab:
            for u in (4.62,10.57):b(u,12.9,12.92,u+.81,14.92,14.98,"copper",north="coil")
        # Keep the pilot in the same place as ControlFace and rotate the
        # striker about its physical screw. Its head meets the lower lip.
        b(10.21,1.75,9.54,11.79,3.33,12.1,"steel")
        m.part("act")
        b(7.18,2.23,9.98,11.35,2.85,10.76,"edge",north="copper")
        b(7.17,2.78,10.06,7.89,3.56,10.77,"steel")
        b(6.53,3.17,9.58,8.53,4.41,11.43,"rubber",north="steel")
        b(6.56,3.94,9.53,8.5,4.36,11.47,metal)
        b(10.34,1.88,9.13,11.66,3.2,10.05,"edge",north="pin")
        m.part("body");m.status(4.04,2.54,10.6,1.7)
    elif m.kind=="horn":
        b(5.16,2.71,11.13,11.21,12.26,14.69,"steel",north="vents")
        # Clear the upper edge of the real stop plunger without moving its hit area.
        height=9 if crew else 9.69
        if crew:
            d(8,9,5.97,6.2,11.96,"shell","accent")
            b(1.72,8.22,6.1,14.24,9.85,7.7,"rubber")
        elif lab:
            for j in range(3): d(8,height,3+j*1.17,9.26-j*2,11.46-j*2,"pale","shell",7)
            b(13.36,5.82,7,14.9,14.87,10.12,"copper",north="coil")
        else:
            for j in range(3):m.chamfer(4.52-j,6.26-j,9.75-j*2.35,11.48+j,13.13+j,12.4-j*2.35,"steel" if j==1 else "shell",.77)
        m.part("act");d(8,height,4.26,4.72,6.5,"@4","edge")
        m.part("body");m.status(6.33,1.82,9.84,3.39,1.94)
    elif m.kind=="patrol":
        m.chamfer(1,0,2.81,15,14.41,14.9,"shell",1.09,"hatch")
        b(1.91,5,2.08,14.17,13.69,3.03,"steel",north="rubber")
        m.plaque(2.49,5.72,1.63,7.24,7.25,"@5",bright=4)
        for j in range(3): b(10.3,6.57+j*1.94,1.74,13.36,7.78+j*1.94,2.47,"edge",north="pad")
        b(1.03,1.08,1.45,14.87,4.81,3.06,"rubber",north="mesh")
        m.part("act");b(5.24,2.28,.75,9.71,3.47,1.7,"knob",north="stripe")
        m.part("body");m.status(11.14,2.03,1.06,2.15)
        if crew:
            for u in (3.15,11.95): d(u,13.14,1.88,1.66,5.93,"pin","shell",7)
            b(3,.19,2.1,13,1.65,10.1,"accent",north="stitch")
        elif lab:
            for y in (0,1):d(13,12.2+y*.7,2.16,1.05-y*.5,2.56-y*.5,"dial","pale")
            b(1.06,4.85,3.4,2.19,15.75,8.12,"copper",west="coil")
        else:
            b(2.1,14.08,4.49,13.67,15.24,10.46,"steel",north="stripe")
    elif m.kind in ("lens","periscope"):
        motor=m.kind=="periscope"
        # Wall arm and tilt fork stay behind the moving barrel.
        b(6.6,2.1,5.17,9.42,3.8,14.61,"steel",north="clip")
        b(5.58,2.84,5.03,10.42,4.23,9.04,"copper" if motor else "rubber",north="vents")
        b(7.23,4.21,6.11,8.77,6.32,7.8,"edge")
        if motor:
            # A stationary crossbar reaches both redstone terminals, below the moving lens.
            for x in (4.72,10.41):b(x,2.88,6.49,x+.91,5,8.61,"edge",north="pin")
            b(.32,2.46,7.88,15.68,3.54,9.12,"steel",north="rib")
            for x in (.12,14.89):
                b(x,2.31,7.19,x+.99,9.55,9.93,"steel",north="clip")
                b(x-.09,6.48,6.43,x+1.08,9.53,7.24,"copper",north="pin")
                b(x-.01,5.51,7.11,x+.98,6.02,9.92,"accent")
        m.status(7.04,2.19,4.76,1.87,1.74)
        m.part("act")
        if crew:
            d(8,9.35,4.43,4.02,9.28,"shell","shell",back="shell")
            # The rear travels with the optic, not the wall shoe. Retain the
            # dark goggle strap around the can and a removable vented hatch.
            b(3.57,8.43,7.14,12.43,10.27,9.49,"rubber")
            b(5.35,7.66,9.25,10.65,11.04,9.72,"accent",south="stitch")
            b(5.79,8.14,9.67,10.21,10.56,9.95,"steel",south="vents")
            for u in (4.28,10.9):
                b(u,8.94,9.46,u+.82,9.76,9.81,"edge",south="pin")
            b(3.47,8.17,5.76,12.5,10.71,7.46,"rubber")
            for x in (3.23,11.67):b(x,8.1,5.01,x+1.06,10.85,7.32,"steel",north="pin")
            b(7.46,13.3,6.48,8.6,14.99,7.87,"accent")
        elif lab:
            m.chamfer(4.19,5.91,4.01,11.8,13.21,10.61,"pale",.68,"shell")
            for x in (3.44,11.21):
                b(x,6.55,3.05,x+1.35,12.13,9.51,"copper",east="coil",west="coil")
                b(x+.12,11.2,6.67,x+1.07,14.63,7.73,"steel")
            d(11.42,12.55,1.35,2.9,4.76,"dial","shell",7)
        else:
            m.chamfer(4.22,6.03,3.43,11.78,12.84,10.56,"shell",.69,"rubber")
            b(3.78,12.33,1.69,12.18,13.39,10.93,"steel",north="edge",up="shell")
            b(4.02,7.45,5.28,11.99,11.52,9.27,"steel",east="vents",west="vents")
            b(4.13,6.62,6.88,11.87,7.39,9.8,"accent")
        d(8,9.36,3.13,2.87,4.57,"bevel","steel",9)
        d(8,9.36,2.64,2.46,3.05,"edge","copper" if motor else "rubber",9)
        d(8,9.36,2.29,1.97,2.57,"@2" if motor else "@0","rubber",9)
        if motor:
            b(5.16,6.04,2.56,6.2,6.89,4.3,"knob",bright=9)
        m.part("body")
    elif m.kind=="viewer":
        b(2.12,.25,3.12,13.87,1.73,14.88,"steel",north="grille")
        b(4.12,1.6,5.42,11.88,4.9,13.6,"copper" if lab else "rubber")
        m.chamfer(.92,3.11,2.28,15.08,14.62,13.55,"pale" if lab else "shell",1.14 if not crew else 1.99,"steel")
        m.chamfer(1.71,4.8,1.61,14.29,13.91,2.37,"rubber",.68,"shadow")
        m.plaque(2.21,5.24,1.15,11.57,8.03,"@12","steel",.49,4)
        if crew:
            for x in (3.26,12.53):d(x,13.6,1.92,1.82,5.9,"pin","accent",7)
        if lab:
            b(1.52,4.01,4.04,2.37,16,6.15,"copper",north="coil")
            b(1.37,14.58,3.78,2.57,15.9,6.5,"lilac",bright=8)
        m.status(2.6,3.29,1.81,2.14,1.14)
        m.part("act");d(11.35,3.67,1.39,1.02,2.49,"pin","edge",7)
        b(10.21,3.43,.78,12.49,3.89,1.35,"pale")
        m.part("body")
    elif m.kind=="moth":
        # The folded antenna is still findable in profile. The front wheel turns only on a pulse.
        m.chamfer(4.49,4.6,12.12,11.51,11.53,14.61,"shell",.84,"vents")
        for x,t in ((4.92,1),(10.53,-1)):
            b(x,9.3,12.4,x+.65,12.92,13.13,"copper" if lab else "steel",angle=t*22.5)
            if lab:b(x-.21,12.48,12.18,x+.88,13.35,13.26,"lilac",bright=6)
        b(4.92,7.36,11.67,11.17,10.31,12.14,"rubber",north="grille")
        if crew:d(7.96,9.11,2.38,11.49,12.4,"pale","steel")
        m.part("act");d(8,8.29,1.94,10.95,11.8,"pin" if crew else "dial","edge" if not lab else "pale",7)
        b(7.78,8.11,10.74,8.24,9.81,10.98,"accent")
        m.part("body")
        m.status(6.94,5.08,11.39,2.21,.95)
    elif m.kind=="dispatch":
        m.chamfer(2.15,1.8,9.54,13.85,9.6,14.71,"shell",.85 if crew else .51,"rib")
        b(3.21,4.31,9.3,12.79,8.85,9.87,"rubber",north="grille")
        b(3.38,9.51,10.9,12.62,10.18,13.6,"edge",north="stitch" if crew else "stripe")
        if lab:
            for x in (4.38,10.41):
                b(x,9.83,11.8,x+1.24,14.77,13.2,"copper",north="coil")
                b(x-.35,14.24,11.45,x+1.59,15.72,13.55,"pale",north="gem",bright=9)
        elif crew:
            for x in (5,10.75):d(x,10.7,2.98,9.01,13.9,"pin","pale")
        else:
            for x,a in ((4.81,22.5),(10.31,-22.5)):
                b(x,9.37,11.37,x+.9,15.67,12.64,"edge",angle=a)
                b(x-.25,9.72,11.15,x+1.15,11.46,12.91,"copper",north="coil")
        m.plaque(7.41,4.53,8.91,4.89,4.09,"@8","rubber",.38,3)
        m.status(8.13,2.34,9.23,3.8,1.25)
        m.part("act")
        d(5.33,5.99,2.34,8.69,9.54,"dial","edge",7)
        b(5.1,5.08,8.27,5.59,7.92,8.76,"knob")
        m.part("body")
    elif m.kind=="sequencer":
        m.chamfer(1.71,1.97,4.2,14.29,14.28,14.63,"pale" if lab else "shell",1.24 if crew else .74,"hatch")
        b(.4,4.08,7.6,2.4,11.86,11.9,"copper",west="inlet")
        b(13.6,4.08,7.6,15.6,11.86,11.9,"copper",east="inlet")
        b(2.42,3.54,3.77,13.58,13.41,4.32,"rubber",north="grille")
        if lab:
            for x in (2.24,12.58):b(x,5.21,3.41,x+1.14,15.4,5.25,"copper",north="coil")
            m.plaque(5.78,10.05,3.39,4.44,3.09,"@11")
        if crew:
            for x in (5.52,10.48):d(x,11.64,2.21,3.31,4.72,"pin","pale")
        if not (lab or crew):
            m.plaque(3.43,10.54,3.51,9.14,2.32,"tag")
        b(4.46,4.23,3.32,11.54,9.57,3.94,"steel",north="mesh")
        for a in (5.51,9.76):b(a,4.24,3.06,a+.76,9.16,3.53,"copper")
        m.status(6.11,2.34,3.47,3.78,1.31)
        m.part("act");b(5.02,6.17,2.47,10.98,7.46,3.37,"pale",north="hazard")
        d(8,6.89,1.02,2.19,2.84,"pin","knob")
        m.part("body")
    elif m.kind=="snare":
        # No invisible trip point. A raised bail and a mechanical return path span the walkway.
        b(1.02,.04,1.26,14.98,.49,14.74,"steel",up="grille")
        b(1.19,.44,1.64,14.81,1.09,3.54,"shell",up="stripe")
        b(1.23,.42,12.41,14.77,1.22,14.51,"edge",up="rib")
        for a in (1.22,12.35):
            b(a,.42,3.47,a+2.43,1.65,12.68,"shell",up="coil" if lab else "clip")
            for z in (4.11,10.26):b(a+.3,1.52,z,a+2.12,2.14,z+1.53,"copper",up="pin")
        if crew:
            for x in (4.59,8.34):b(x,.45,8.12,x+3.1,.78,11.44,"yellow",up="pin")
        else:b(4.41,.4,4.64,11.59,.78,11.37,"steel",up="warning" if lab else "tread")
        m.status(6.32,.37,1.14,3.36,.74)
        m.part("act")
        for z in (5.64,9.69):
            b(3.21,1.07,z,12.79,1.71,z+.67,"pale",up="tread" if lab else "knob" if crew else "pale")
        for x in (3.91,11.37):b(x,1.21,5.97,x+.72,1.96,9.97,"accent")
        m.part("body")
    elif m.kind=="sentry":
        m.chamfer(1.72,1.78,10.89,14.28,13.33,14.77,"shell",1.07,"hatch")
        b(4.3,1.92,5.85,11.7,3.16,11.44,"steel",north="grille")
        m.status(6.33,1.62,5.32,3.34,1.47)
        for x in (1.78,12.58):b(x,2.38,6.35,x+1.64,10.53,11.32,"edge",north="rib")
        m.part("act")
        if crew:
            d(8,8.46,4.92,5.78,11.09,"shell","rubber")
            b(3.09,8.72,5.33,12.91,10.76,8.01,"rubber")
            for x in (5.79,10.21):d(x,10.21,2.13,4.59,6.09,"pin","pale")
            b(5.18,3.96,6.57,10.82,5.32,10.51,"steel",north="stitch")
        elif lab:
            b(4.18,5.31,5.3,11.82,10.73,11.29,"pale",north="vents")
            for x in (3.64,10.83):
                b(x,7.53,7.11,x+1.53,13.65,9.31,"copper",north="coil")
                d(x+.77,13.32,1.32,6.69,9.76,"gem","lilac",7)
            m.plaque(6.12,9.8,5.2,3.76,3.08,"@11")
        else:
            m.chamfer(3.89,4.48,5.3,12.11,12.29,11.34,"shell",.93,"vents")
            b(5.25,10.11,4.98,10.75,11.54,8.41,"steel",north="hot")
            b(4.11,11.49,4.61,11.89,12.67,9.8,"edge")
            b(4.62,4.33,4.47,11.38,5.64,6.2,"copper",north="hazard")
        d(8,7.29,2.63,3.18,6.79,"coil" if lab else "bevel","steel",7)
        d(8,7.29,2.18,2.17,3.65,"bevel","pale",7)
        d(8,7.29,1.57,1.83,2.49,"@3","rubber",6)
        m.part("body")
    elif m.kind=="diffuser":
        # Perforated hood, copper pressure line, glass ampoule with independent fluid level.
        m.chamfer(1.42,1.49,10.36,14.58,13.63,14.8,"shell",.71,"coil" if lab else "grille")
        b(1.55,1.23,4.81,14.45,3.54,10.68,"steel",north="stitch" if crew else "vents")
        b(2.07,3.41,5.88,7.56,12.76,11.31,"rubber",north="glass")
        b(2.32,3.43,4.96,7.42,12.44,6.17,"steel",north="mesh")
        for i,col in enumerate(("cyan","yellow","lilac","pale"),1):
            m.part("count"+str(i))
            b(2.44,3.55,4.56,7.25,12.26,6.12,col)
            b(2.83,11.66,4.48,6.63,12.28,5.81,"pale")
        m.part("body")
        for x in (2.03,7.18):b(x,3.27,4.08,x+.46,12.47,6.71,"edge")
        for j in range(7):
            b(6.26 if j%2==0 else 6.77,4.39+j*1.14,4.13,7.37,4.65+j*1.14,4.63,"pale")
        b(2.01,12.23,4.53,7.71,13.36,11.03,"copper",north="latch")
        b(4.01,13.22,7,9.43,14.61,9.87,"copper",north="rib")
        # A quarter-turn butterfly above the measuring glass. Mount and handle
        # are offset from the sight glass and the larger discharge wheel.
        d(4.84,12.78,1.34,3.54,5.75,"bevel","steel",6)
        b(4.39,12.33,2.52,5.29,13.23,4.14,"copper")
        m.part("tap")
        if lab:
            b(2.48,12.39,1.83,6.45,13.17,2.86,"copper")
            d(6.52,12.78,.87,1.55,3.07,"gem","lilac",5)
            b(2.41,12.04,1.74,2.85,13.52,2.95,"pale")
        elif crew:
            b(2.39,12.17,1.86,7.29,13.39,2.9,"yellow",north="hazard")
            for x in (2.43,6.53):
                b(x,11.94,1.55,x+.72,13.62,3.13,"rubber")
        else:
            b(2.37,12.34,1.85,7.31,13.22,2.94,"accent")
            for x in (2.33,6.37):
                b(x,11.98,1.72,x+.98,13.58,3.05,"copper",north="latch")
            b(2.52,12.56,1.53,7.16,12.99,1.96,"pale")
        b(4.26,12.21,1.34,5.42,13.35,3.21,"steel",north="pin")
        m.part("body")
        b(6.27,14.54,6.26,9.73,15.94,9.74,"steel",up="inlet")
        m.status(3.21,1.46,4.41,3.36,1.6)
        b(9.63,2.77,6.64,12.27,13.5,10.81,"copper",north="coil" if lab else "rib")
        if lab:
            for x in (9.17,12.86):
                b(x,9.72,7.83,x+1.23,14.97,10.91,"lilac",north="cell")
                d(x+.59,14.55,1.06,6.37,10.03,"gem","copper")
            b(8.57,3.02,6.15,13.38,4.74,9.38,"pale",north="warning")
        elif crew:
            d(10.95,10.62,3.47,6.01,11.82,"yellow","shell")
            d(10.95,11.36,2.39,5.59,6.58,"pin","rubber")
            b(8.58,3.07,6.55,13.55,5.16,9.93,"steel",north="stitch")
        else:
            b(8.74,9.03,6.39,13.48,13.81,11.78,"steel",north="hazard")
            d(10.95,12.13,1.86,5.52,6.78,"dial","copper",6)
        d(10.95,8.2,2.84,5.09,9.63,"bevel","steel",7)
        m.part("act")
        b(8.47,7.75,4.01,13.43,8.65,5.19,"accent")
        b(10.5,5.72,3.99,11.4,10.68,5.26,"accent")
        d(10.95,8.2,1.58,3.08,5.32,"coil","copper",5)
        d(10.95,8.2,1.28,1.88,3.64,"@4","pale",5)
        m.part("body")
    elif m.kind=="escape":
        m.chamfer(1.47,1.15,8.34,14.53,14.81,14.8,"shell",.84,"grille")
        b(3.83,3.54,7.56,12.17,12.19,8.69,"rubber",north="mesh")
        for x in (4.11,10.64):
            b(x,3.37,6.17,x+1.25,12.45,7.95,"steel",north="rib")
            for y in (3.19,11.98):b(x-.26,y,5.83,x+1.48,y+.72,8.05,"edge")
        b(1.87,1.49,7.73,14.13,3.14,8.69,"steel",north="stitch" if crew else "hazard")
        b(5.63,1.55,7.34,10.37,2.38,7.83,"rubber")
        m.status(10.85,12.67,7.13,2.57,1.6)
        if lab:
            d(6.08,13.29,2.06,5.64,8.58,"dial","copper")
            for x in (1.59,12.92):
                b(x,4.69,6.55,x+1.49,11.64,9.37,"copper",north="coil")
                d(x+.74,11.61,.91,6.07,8.46,"gem","pale")
        elif crew:
            for x in (4.6,8.13):d(x,13.13,1.74,5.74,8.52,"pin","rubber")
            for x in (1.55,12.79):b(x,4.32,6.82,x+1.66,11.39,8.69,"yellow",north="stripe")
        else:
            b(2.15,12.58,7.67,9.9,14.37,8.6,"copper",north="hazard")
            for x in (1.59,12.81):b(x,5.39,7.09,x+1.6,10.61,8.56,"edge",north="vents")
        m.part("act")
        for x in (3.58,10.14):
            b(x,6.29,5.44,x+2.28,9.71,7.48,"steel",north="knob")
            b(x+.31,7.17,2.83,x+1.97,8.83,5.51,"edge")
        b(2.65,7,1.68,13.35,9,3.67,"accent" if lab else "copper",north="rib")
        b(5.56,6.77,1.36,10.44,9.23,3.93,"hot" if not crew else "rubber",north="warning" if lab else "rib")
        for x in (2.31,12.43):b(x,6.64,1.17,x+1.26,9.36,3.99,"steel")
        m.part("body")
    elif m.kind=="last_seal":
        # A cold, rising crystal in a suspended brass meridian. Never a comedy switch.
        m.chamfer(1.05,.05,1.81,14.95,3.54,14.62,"steel",.74,"rib")
        b(1.37,2.95,1.62,14.63,4.24,14.42,"shell",north="hazard")
        m.status(6.11,.48,1.42,3.78,1.96)
        b(4.66,4.09,4.67,11.34,4.63,11.33,"copper",up="gem")
        for x in (1.72,12.76):
            for z in (2.54,11.59):
                b(x-.32,3.73,z-.29,x+1.85,5.09,z+1.82,"copper")
                b(x,4.53,z,x+1.52,13.13,z+1.53,"edge",north="coil" if lab else "rib")
                b(x-.23,12.32,z-.21,x+1.76,13.82,z+1.72,"copper")
            if lab:
                d(x+.76,10.01,1.59,1.84,4.22,"@2","pale")
                b(x-.46,6.16,4.01,x+1.99,7.02,12.64,"lilac")
            elif crew:
                b(x-.47,5.18,2.21,x+1.99,8.48,4.43,"rubber",north="stitch")
                b(x-.17,9.33,2.29,x+1.7,11.39,4.21,"yellow",north="stripe")
            else:
                b(x-.37,7.32,2.23,x+1.91,8.52,4.42,"rubber",north="latch")
            b(x-.28,13.2,2.61,x+1.84,14.53,13.39,"steel",north="knob")
        for z in (2.5,11.44):b(2.07,13.01,z,13.93,14.29,z+2,"shell",north="hatch" if crew else "vents")
        b(5.36,12.73,6.07,10.64,14.61,10.04,"copper",north="tread")
        b(2.22,13.48,7.31,13.78,14.36,8.69,"pale")
        if lab:d(8,13.64,1.48,1.45,3.02,"dial","copper")
        if crew:d(8,13.62,1.26,1.49,3.09,"pin","rubber")
        m.part("act")
        b(7.23,4.93,7.23,8.77,11.83,8.77,"pale")
        b(6.41,5.82,6.41,9.59,10.94,9.59,"cyan")
        b(5.65,6.88,5.65,10.35,9.88,10.35,"lilac",north="gem",south="gem",east="gem",west="gem")
        for k in (0,1):
            b(4.49,7.88,7.44,11.51,8.73,8.56,"copper",angle=45 if k else -45)
        m.part("body")
    elif m.kind=="notices":
        b(1.16,1.63,13.43,14.84,14.39,15.78,"steel",north="@60")
        b(.91,13.31,12.85,15.09,14.64,15.86,"copper",north="stitch" if crew else "rib")
        b(.91,1.61,12.76,15.09,2.97,15.83,"shell",north="rib")
        for x in (1.09,13.85):
            b(x,2.79,13.01,x+1.06,13.54,15.79,"pale" if lab else "steel",north="coil" if lab else "knob")
        if lab:
            d(8,13.63,1.84,12.08,13.19,"@11","lilac")
        elif crew:
            for x in (6.7,9.3):d(x,13.65,1.18,12.12,13.13,"pin","rubber")
        else:
            m.plaque(6.52,12.21,12.31,2.96,2.98,"@9")
        m.status(12.37,1.64,12.46,1.63,1.09)
        m.part("act");b(5.41,1.84,12.18,10.59,2.69,13.06,"copper",north="latch")
        for j,(x,y) in enumerate(((2.69,7.36),(8.56,6.17),(5.63,3.54))):
            m.part("count"+str(j+1));z=13.09-j*.32
            m.plaque(x,y,z,4.59,4.96,"@"+str(61+j),"pale",.24)
            b(x+1.94,y+4.01,z-.17,x+2.67,y+4.61,z+.12,"hot" if j==0 else "accent")
        m.part("body")
    else:
        extra(m,i)


def bake(m):
    name=m.series+"_"+m.kind
    home=P.ART/"models/block/power"
    textures={"skin":"frostbases:block/power/night_"+m.series,
              "print":"frostbases:block/power/night_marks_"+m.series,
              "particle":"frostbases:block/power/chip_"+m.series}
    for key,parts in m.parts.items():
        P.write(home/(name+"_"+key+".json"),dict(ambientocclusion=False,textures=textures,elements=parts))
    view=P.display(m.kind)
    if m.kind in ("moth","trip","beam","geophone","watch","bell","horn"):
        view["gui"]["scale"]=[1.06 if m.kind in ("moth","trip","beam") else .82]*3
        view["gui"]["translation"]=[-1.6,1.3,0]
    P.write(home/(name+"_kit.json"),dict(ambientocclusion=False,textures=textures,display=view,elements=P.closed(m)))


def localize(ru):
    path=P.ART/"lang"/("ru_ru.json" if ru else "en_us.json")
    data=json.loads(path.read_text(encoding="utf-8"))
    data["power.frostbases.action.station"]="ПКМ · действие   Shift + ПКМ · настройка" if ru else "Use · operate   Sneak + use · settings"
    for kind,(name,crew,lab,tip,english) in TEXT.items():
        base="block.frostbases."+kind
        data[base]=name if ru else english
        for i,series in enumerate(P.SERIES):
            data[base+"."+series]=(name,crew,lab)[i] if ru else english+(" · North"," · Banana"," · Lab")[i]
        data["power.frostbases.use."+kind]=tip if ru else {'trip': 'Mount directly above a door or face a hatch or door. No power needed.', 'watch': 'Adjust the motion detector; the tester previews its field.', 'geophone': 'Detects nearby strikes and drilling.', 'bell': 'Door contact or redstone. Use the bowl to test, sneak-use to configure.', 'horn': 'Connect to a guard desk for audible alarms.', 'patrol': 'Configure the patrol route at the guard desk.', 'lens': 'Power the camera and link it to a monitor; a battery and radio allow remote placement.', 'sentry': 'Load the device and preview its detection field with the tester.', 'escape': 'Check manual emergency release and reset.'}.get(kind, "Use to operate; sneak-use for settings.")
        data["power.frostbases.port."+kind]=("Контакты · сзади и снизу" if ru else "Sockets · rear and bottom")
    for key,value in SPECIAL.items():
        data[key]=value[0 if ru else 1]
    P.write(path,data)

SPECIAL={
    "power.frostbases.action.clock_stop":("Часами по закрытой двери · сменить сторону хода","Use a clock on the closed door to reverse travel"),
    "power.frostbases.aim.reverse":("%s  ·  Сменить сторону хода","%s  ·  Reverse the travel"),
    "power.frostbases.plan.sweep":("Оставьте место для створки","Leave room for the swing"),
    "power.frostbases.plan.slide":("Ход створки · сменить часами","Sliding panel · use a clock to reverse"),
    "power.frostbases.plan.double":("Оставьте оба края свободными","Keep both sides clear"),
    "power.frostbases.plan.secret":("Панель сама выберет сторону","Panel chooses a clear side"),
    "power.frostbases.plan.floor":("Нужна опора под порогом","Support the threshold"),
    "power.frostbases.plan.tight":("Освободите проём","Clear the doorway"),
    "power.frostbases.aim.tap":("%s  ·  Открыть подачу","%s  ·  Open inlet"),
    "power.frostbases.aim.tapseal":("%s  ·  Закрыть подачу","%s  ·  Close inlet"),
    "power.frostbases.aim.arm":("%s  ·  Взвести","%s  ·  Arm"),
    "power.frostbases.aim.standby":("%s  ·  Снять с охраны","%s  ·  Disarm"),
    "power.frostbases.aim.pour":("%s  ·  Заправить колбу","%s  ·  Fill flask"),
    "power.frostbases.aim.puff":("%s  ·  Выпустить смесь","%s  ·  Release mist"),
    "power.frostbases.aim.cool":("%s  ·  Проверить колбу","%s  ·  Check flask"),
    "power.frostbases.aim.refill":("%s  ·  Пополнить запас","%s  ·  Reload"),
    "power.frostbases.aim.sector":("%s  ·  Проверить сектор","%s  ·  Survey field"),
    "power.frostbases.aim.line":("%s  ·  Сменить линию","%s  ·  Change line"),
    "power.frostbases.aim.signpost":("%s  ·  Назвать зону","%s  ·  Name zone"),
    "power.frostbases.aim.see":("%s  ·  Смотреть камеры","%s  ·  Watch feeds"),
    "power.frostbases.aim.pan":("%s  ·  Повернуть объектив","%s  ·  Pan lens"),
    "power.frostbases.aim.patrol":("%s  ·  Журнал поста","%s  ·  Read log"),
    "power.frostbases.aim.ack":("%s  ·  Снять тревогу","%s  ·  Acknowledge"),
    "power.frostbases.aim.relay":("%s  ·  Сбросить реле","%s  ·  Reset relay"),
    "power.frostbases.aim.order":("%s  ·  Поменять порядок","%s  ·  Reverse order"),
    "power.frostbases.aim.drive":("%s  ·  Сменить привод","%s  ·  Change drive"),
    "power.frostbases.aim.pull":("%s  ·  Аварийный рычаг","%s  ·  Pull emergency lever"),
    "power.frostbases.aim.restore":("%s  ·  Взвести рычаг","%s  ·  Reset lever"),
    "power.frostbases.aim.destroy":("%s  ·  Пресс документов","%s  ·  Document press"),
    "power.frostbases.aim.checkseal":("%s  ·  Осмотреть печать","%s  ·  Inspect seal"),
    "power.frostbases.aim.cancel":("%s  ·  Отменить отсчёт","%s  ·  Cancel countdown"),
    "power.frostbases.aim.notice":("%s  ·  Читать доску","%s  ·  Read board"),
    "power.frostbases.aim.post":("%s  ·  Подать объявление","%s  ·  Post a note"),
    "power.frostbases.aim.nick":("%s  ·  Снять с дежурства","%s  ·  Cut out"),
    "power.frostbases.aim.lens":("%s  ·  Проверить прибор","%s  ·  Inspect device"),
    "power.frostbases.aim.settings":("%s  ·  Настроить","%s  ·  Settings"),
    "power.frostbases.aim.bleed":("%s  ·  Слить остаток","%s  ·  Purge intake"),
}
SPECIAL["power.frostbases.port.notices"]=("Бумага · без питания","Paper · no power")
SPECIAL["power.frostbases.port.escape"]=("Боковая тяга · без FE","Lateral linkage · no FE")
SPECIAL["item.frostbases.builders_chalk"]=("Мел смотрителя","Builder's chalk")
SPECIAL["field.frostbases.chalk.hint"]=("ПКМ · проверить    Shift + ПКМ · оставить общим","Use to inspect · sneak and use to exclude")
SPECIAL["field.frostbases.chalk.shared"]=("Во второй руке · строить без личной печати","Off hand · keep new work communal")
SPECIAL["power.frostbases.port.snare"]=("Натяжная петля · работает без FE","Floor mount · no FE")
SPECIAL.update({
 "power.frostbases.port.moth":("Без провода · один развёрнутый модуль","Cordless · one active module"),
 "power.frostbases.aim.coil":("%s · сменить режим","%s · change band"),
 "power.frostbases.aim.sweep":("%s · осмотр","%s · inspect"),
 "power.frostbases.aim.wake":("%s · передать заряд","%s · arm"),
 "item.frostbases.finder":("Полевой приёмник","Field receiver"),
 "item.frostbases.impression":("Полевой отпечаток","Field print"),
 "field.frostbases.print":("ПКМ в воздух · рассмотреть. Выцветает со временем.","Use in air to inspect. Fades over time."),
 "item.frostbases.mark":("Предметный маячок","Object beacon"),
 "field.frostbases.bait":("Снятый маячок","Detached beacon"),
 "field.frostbases.mark":("Товар в другую руку · ПКМ в воздух. Ножницы снимут метку.","Place trade item in off hand. Use in air. Shears recover the beacon."),
 "field.frostbases.loose":("Может передавать сигнал · ножницы в основной руке и Shift + ПКМ, чтобы погасить","Can still broadcast · hold shears and sneak-use in air to silence"),
 "field.frostbases.charge":("Заряд · удерживайте ПКМ на своём накопителе","Hold use on your own battery to recharge"),
 "field.frostbases.band":("Удержание · слушать    Shift + ПКМ · режим","Hold to listen · sneak-use to tune"),
 "field.frostbases.inspect":("Проверить вещь · во вторую руку и Shift + ПКМ","Inspect the offhand item with sneak-use")
})

def portable():
    from make_tools import model,recipe
    # Loose print. A hand cut snow ridge, copper sun and red wax corner.
    # The picture itself only goes to the player opening the item.
    m=Form("standard","impression")
    b=m.box
    b(1.38,1.58,7.89,14.61,14.46,8.27,"pale",south="tag")
    b(2.16,4.14,7.7,13.87,13.62,7.94,"rubber")
    b(2.48,4.45,7.59,13.53,13.32,7.75,"blue")
    b(10.43,10.48,7.42,12.13,12.21,7.61,"accent")
    for x,h in enumerate([2.31,3.8,5.08,6.6,5.28,3.67,4.74,5.6,4.3,2.95]):
        left=2.61+x*1.07
        b(left,4.54,7.4,left+1.068,4.54+h,7.62,"steel")
        if h>4:b(left,3.69+h,7.31,left+1.068,4.54+h+.04,7.47,"edge")
    b(2.26,2.65,7.78,7.1,3.31,7.94,"shell")
    b(11.13,1.69,7.6,13.45,3.94,7.95,"hot",north="seal",angle=22.5)
    model(m)
    m=Form("standard","builders_chalk")
    b=m.box
    b(6.36,1.26,6.51,9.64,11.51,9.49,"pale",north="rib")
    b(6.04,1.11,6.11,9.96,2.31,9.89,"copper")
    b(6.09,5.4,6.24,9.91,9.93,9.76,"steel",north="hatch")
    b(6.81,11.24,6.94,9.19,13.37,9.06,"pale")
    b(7.31,13.31,7.24,8.69,14.22,8.76,"pale")
    model(m)
    recipe("builders_chalk",[" B "," P "," C "],dict(B="bone_meal",P="paper",C="copper_ingot"),1)
    m=Form("standard","finder")
    b=m.box
    m.chamfer(3.7,1.31,5.86,12.3,12.92,10.37,"shell",1.01,"vents")
    b(4.33,1.03,5.56,11.67,3.75,10.59,"steel",north="grille",south="dial")
    b(4.1,12.63,6.45,5.16,15.91,7.53,"copper",north="rib")
    b(8.8,12.73,7.15,11.16,13.68,9.42,"edge",north="knob")
    b(3.46,4.14,6.5,4.11,6.53,8.73,"knob")
    b(4.36,4.03,5.13,11.64,11.94,6.12,"rubber",north="mesh")
    m.disc(8,8.31,3.1,4.77,5.6,"dial","copper")
    b(7.74,8,4.5,8.26,10.53,4.83,"cyan",angle=-22.5)
    b(4.43,6.55,10.2,11.61,11.94,10.83,"pale",south="dial")
    for x in range(5,11,2):b(x,4.53,10.36,x+1.2,5.8,10.75,"cyan" if x==5 else "copper")
    model(m)
    recipe("finder",[" LM","CKC","IRI"],dict(L="lightning_rod",M="amethyst_shard",C="copper_ingot",K="compass",I="iron_ingot",R="redstone"),1)
    m=Form("standard","mark")
    b=m.box
    b(6.1,1.99,7,9.9,13.6,9.21,"steel",north="rib")
    m.disc(8,9.3,4.58,5.77,8.01,"pin","copper",7)
    m.disc(8,9.3,2.82,5.15,5.95,"gem","rubber",7)
    b(7.23,12.35,6.52,8.77,15.26,8.78,"edge")
    b(6.5,3.32,6.69,9.5,5.61,7.29,"cyan",north="cell")
    model(m)
    recipe("mark",[" M ","JDJ","CRC"],dict(M="amethyst_shard",D="diamond",J="gold_ingot",C="copper_ingot",R="redstone"),1)
def main():
    import mechanics_journal,night_cues
    night_cues.install(SPECIAL)
    mechanics_journal.emit()
    portable()
    for s in P.SERIES:skin(s)
    P.RECIPES.update(REC)
    for i,kind in enumerate(REC):
        for series in P.SERIES:
            m=Form(series,kind)
            fittings(m,i)
            assert all(x in m.parts for x in ("body","act","sign_live","sign_dark","sign_low","sign_off")),kind
            bake(m)
        P.states(kind)
        P.recipe(kind)
    localize(True)
    localize(False)
    print("Baked",len(REC),"working instruments in",len(P.SERIES),"finishes")
if __name__=="__main__":main()
