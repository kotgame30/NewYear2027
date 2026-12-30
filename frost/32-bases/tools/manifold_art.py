"""Profiled sheet stock and shared machining for air and hydraulic equipment.

The authored space is x east, y up, z into the cabinet. A switch on the
near side belongs to the case, even if an adjacent machine is removed.
All curves are tessellated once during the bake. A part never owns a sprite
of a complete machine. Its atlas contains individual materials and dials.
"""
from math import sin, cos, pi, sqrt, radians
from copy import deepcopy
from itertools import product

from foundry_stock import caption
from iron_alloy import brand, cells, aliases
from iron_polar import STOCK, frame
from iron_service import paired, centre_icon
from iron_shop import Press
from pixels import Sprite, mix, grain, shift
from surfaces import PLANES
import make_power as P

NAMES="""paint milk armour frame rubber steel brass signal
aqua ceramic cast coal flint paper lead trim
socket neck stud axle hub grid hex port
blue bore speed level head serial band plate
on dim trip off forward return mesh slot
ruler wheel train fuses heat blade coil stripe
blower duct grille damper sluice booster cistern winter
rib cable fins stamp frost feather spine grip""".split()
cells("headworks",["mn_"+n for n in NAMES])
(PAINT, MILK, ARMOUR, FRAME, RUBBER, STEEL, BRASS, SIGNAL,
 AQUA, CERAMIC, CAST, COAL, FLINT, PAPER, LEAD, TRIM,
 SOCKET, NECK, STUD, AXLE, HUB, GRID, HEX, PORT,
 BLUE, BORE, SPEED, LEVEL, HEAD, SERIAL, BAND, PLATE,
 ON, DIM, TRIP, OFF, FORWARD, RETURN, MESH, SLOT,
 RULER, WHEEL, TRAIN, FUSES, HEAT, BLADE, COIL, STRIPE,
 FAN_NOTE, RUN_NOTE, GRILLE_NOTE, DAMPER_NOTE, LOCK_NOTE, PUMP_NOTE, TANK_NOTE, WINTER,
 RIB, CABLE, FINS, STAMP, FROST, FEATHER, SPINE, GRIP)=["mn_"+n for n in NAMES]

# Pressed mint enamel and bakelite, satin nickel over graphite, oxidised
# copper over violet ceramic. Reserve strong colour for functional hardware.
STOCKS={
    "standard":(0x589081,0xCCD4B4,0x41645C,0x293838,0x231F20,0xA8BAB2,0xB59058,0xB83821,
                0x6CBCC1,0xECE2C7,0x395453,0x112225,0x6E8990,0xF5DEA9,0x748179,0x98B7A1),
    "despicable":(0x849BB1,0xD6E4ED,0x344962,0x1B2737,0x101923,0xADC3D6,0x7C91AB,0xF4B51D,
                0x41D8E0,0xE2ECF4,0x50687F,0x080E18,0x556A7F,0xEFBF49,0x687E8E,0xEAF6FF),
    "phineas":(0x865A8B,0xF2CB8F,0x533B66,0x352445,0x231B32,0xCCAFAC,0xD5864E,0x19D3B7,
                0x45F3DA,0xFCE7BD,0x6D486B,0x1F172C,0x654075,0xF1D198,0xA7644D,0x6AB9A6),
}
NOTES={
    "standard":(
        ("ВЫТЯЖКА","МВ-17"),("ШОВ 4","ОТК 08"),("ВН-6","ПРОДУВ"),("ПОВОРОТ","90"),
        ("ВОЗВРАТ","СУХАЯ"),("НАСОС","Н-26"),("ЗАПАС","СМЕНА 3"),("С НОВЫМ","ГОДОМ!")),
    "despicable":(
        ("КЛАСС 2","ФИЛЬТР"),("СЕКЦИЯ","02"),("СКОБА","С-6"),("ЗАПОР","07"),
        ("СЛИВ","02"),("НАДДУВ","М-6"),("БАК","03"),("СМЕНА","ПРИНЯТА")),
    "phineas":(
        ("СКВОЗНЯК","ПО ПЛАНУ"),("ВЫХОД","ГДЕ-ТО"),("ПЫЛЬ","ВНУТРЬ"),("НЕ ДВЕРЬ","ПОЧТИ"),
        ("ОКЕАН","ПОЗЖЕ"),("МОРЕ","ЗАКАЧАНО"),("ВНУТРИ","СУХО!"),("ПЕРЕРЫВ","НА НАУКУ"))
}

def base_tile(index,colours,series):
    c=colours[index]
    p=Sprite(64,64,c)
    rolled=index in (5,6,9,12,14,15)
    hammered=index in (0,1,2,10) and series=="standard"
    for y in range(64):
        for x in range(64):
            edge=min(x,63-x,y,63-y)
            # Tiny enamel pools with differently lit lips. A rubbed edge is
            # narrow and directional, rather than rust across every surface.
            glint=grain(x//2+index*11,y//2)*.38+grain(x,y)*.29+6-y*.23
            if hammered:
                j=y//6
                u,v=(x+3*(j%2))%6-3,y%6-3
                glint+=grain(x//6,j)+(.54*u+.63*v)*(2 if u*u+v*v>5 else -1)
            elif rolled:
                glint+=(-14,-4,12,23,39,21,6,3,-4,-7,-13,-18,-11,-6,9,-14)[y//4]
                glint+=grain(11,y)*.49
                if index==5 and series=="despicable":glint+=18 if 13<=y<=17 or 42<=y<=44 else -7
            elif index in (3,4,11):
                glint=glint*.56+(-3 if (x+y)%11 in (6,7) else 0)
            elif index in (0,1,2,10):
                glint+=(-7,1,13,16,5,0,-2,-4,-8,-10,-14,-19,-22,-9,3,-10)[y//4]
            if edge<2:
                glint+=(-32 if x>61 or y>61 else 24) if edge==0 else 6
            if edge<3 and grain(x+index*7,y+11)==7 and index not in (4,11):
                glint+=18
            p.dot(x,y,shift(c,glint))
    return p

def mark(p,text,box,ink,lean=0,stencil=False):
    caption(p,text,box,ink,lean=lean,stencil=stencil)

def mechanics(t,k,series,C):
    steel,gold,flag,ink,pale=C[5],C[6],C[7],C[11],C[9]
    t.rect(0,0,64,64,C[3])
    if k in ("neck","socket","port","stud","hex","axle","hub"):
        for r,c in ((31,C[4]),(29,steel),(27,C[2]),(25,C[5] if k in ("axle","stud") else gold),(22,ink)):
            t.disk(31.5,31.5,r,c,True)
        if k in ("neck","socket","port"):
            for i in range(8):
                x,y=round(31.5+25*cos(i*pi/4)),round(31.5+25*sin(i*pi/4))
                t.disk(x,y,2,ink);t.dot(x,y,steel)
            if k=="socket":
                # Through manifold. Exposed sockets have a machined shoulder.
                t.disk(31.5,31.5,18,C[12],True);t.disk(31.5,31.5,15,ink)
                t.line(23,39,30,44,C[8]);t.line(30,44,36,44,C[8])
            elif k=="port":
                for left in (21,36):
                    t.plate(left,20,7,23,0xE0A64E,1)
                    t.rect(left+1,19,3,14,0xFFEAC0)
                t.rect(28,38,7,7,0xD47934,1)
            else:
                for i in range(19):
                    t.rect(31-i//2,14+i,i+1,1,C[8])
                t.disk(31.5,34,10,C[8]);t.line(26,31,29,25,pale)
        else:
            t.disk(31.5,31.5,21,C[14],True)
            for i in range(37):
                a=min(i,36-i)
                d=max(0,9-a//2)
                t.rect(12+d,13+i,40-2*d,1,shift(gold if k=="hex" else steel,22-i))
            if k=="stud":
                for o in range(5):t.line(17+o,42,42+o,17,C[3])
                t.line(18,44,44,18,pale)
            else:
                t.disk(31.5,31.5,10,ink)
                if k=="hub":t.disk(31.5,31.5,6,flag,True)
                if k=="axle":t.rect(29,5,6,21,flag)
        return
    if k in ("level","speed","head"):
        # needle travel -68 to +68. Minecraft front UV is mirrored in world X.
        paper=0xE4DFC6 if series=="standard" else (0xCFECF4 if series=="despicable" else 0xFFF0CB)
        t.disk(31.5,31.5,31,ink)
        t.disk(31.5,31.5,29,paper)
        for i in range(25):
            a=radians(-68+136*i/24)
            r=20 if i%6==0 else 22 if i%3==0 else 24
            line=0xA42B20 if (i>=21 and k!="level" or i<=3 and k=="level") else ink
            for j in range(r,28):t.dot(round(31.5+j*sin(a)),round(31.5-j*cos(a)),line)
        for x,word in ((7,"0"),(48,"1" if k!="speed" else "2")):
            mark(t,word,(x,25,7,7),ink)
        mark(t,dict(speed="ОБ-МИН",level="ЗАПАС",head="НАПОР")[k],(10,40,44,7),ink)
        t.disk(31.5,31.5,3,C[2])
        t.rect(26,51,12,4,ink,1)
        if series=="phineas":t.line(41,32,55,18,0xb63e29)
        return
    if k in ("on","dim","trip","off"):
        value={"on":0x6CFFAC,"trip":0xFF853D,"dim":0x7B5151,"off":0x3E535B}[k]
        t.plate(2,2,60,60,C[3],7)
        t.plate(6,6,52,52,mix(value,ink,.45),6)
        t.plate(9,9,46,46,value,6,wear=.2)
        for x in range(12,53,6):t.rect(x,14,2,36,shift(value,13))
        t.rect(14,11,36,3,shift(value,43))
        if k=="trip":
            t.rect(28,16,8,21,ink);t.rect(28,41,8,6,ink)
        elif k=="off":t.rect(19,29,26,6,ink)
        elif k=="dim":t.rect(29,17,6,29,ink)
        else:
            for j in range(6):
                t.line(15,29+j,27,40+j,ink);t.line(27,40+j,48,18+j,ink)
        return
    if k in ("forward","return"):
        c=C[8] if k=="forward" else 0xFFBA46
        t.plate(0,0,64,64,ink,5)
        for i in range(14):
            for y in range(12,52):
                x=9+i+abs(32-y)
                if k=="return":x=63-x
                t.dot(x,y,c);t.dot(x+(20 if k=="forward" else -20),y,c)
        return
    if k in ("plate","fuses","train","stamp","serial","feather"):
        t.plate(0,0,64,64,C[10],5)
        t.plate(4,4,56,56,ink,6)
        for x,y in product((7,56),repeat=2):t.screw(x,y,steel)
        if k=="plate":
            if series=="despicable":brand(t,32,32,22,steel)
            elif series=="phineas":
                t.plate(12,13,40,38,C[13],4)
                for i in (0,1):
                    t.line(21+i,44,41+i,18,0x9E3C32);t.line(19+i,24,40+i,44,0x9E3C32)
                t.disk(32,32,4,ink)
            else:
                mark(t,"МЕХ",(11,11,42,13),pale,stencil=True)
                mark(t,"№17",(12,32,40,14),pale,stencil=True)
        if k=="fuses":
            for j in range(3):
                x=11+j*15
                t.plate(x,11,11,42,C[14],2)
                t.rect(x+1,19,9,26,C[9],1)
                t.rect(x+4,18,3,28,C[6])
                for y in (14,45):t.plate(x-1,y,13,6,C[6],1)
        if k=="serial":
            if series=="standard":
                mark(t,"БАК",(9,11,46,16),C[1],stencil=True)
                t.rect(10,31,44,2,C[5])
                mark(t,"№06",(9,38,46,15),C[1],stencil=True)
            else:
                t.disk(31.5,31.5,24,C[2])
                for a in range(0,360,45):
                    x,y=round(31.5+19*cos(radians(a))),round(31.5+19*sin(radians(a)))
                    t.disk(x,y,3,C[5],True)
                t.disk(31.5,31.5,16,C[4])
                t.disk(31.5,31.5,11,C[5],True)
                t.rect(16,28,32,8,C[7])
        if k=="stamp":
            if series=="standard":
                # A motor passport with the lubrication stamp below it.
                mark(t,"ПРИВОД",(7,10,50,12),C[1],stencil=True)
                t.rect(9,27,46,2,C[5])
                mark(t,"Н-26",(7,35,50,15),C[1],stencil=True)
            elif series=="despicable":
                t.plate(8,12,48,38,C[2],4)
                for x in (11,28,45):t.rect(x,16,7,30,C[3])
                t.rect(8,30,48,4,flag)
            else:
                t.rect(7,10,50,43,C[13])
                t.line(11,14,52,48,C[7]);t.line(11,16,52,50,C[7])
                mark(t,"УПС",(12,21,40,17),C[3],2)
        if k=="feather":
            # Crossed pressure fins, with a bright shoulder and a dark gutter.
            for j in range(4):
                x=9+j*12
                t.plate(x,10,9,43,C[2],1)
                t.rect(x+1,11,2,41,C[5])
                t.rect(x+6,10,2,43,C[3])
            t.rect(8,30,48,4,C[6])
            t.screw(14,32,C[5]);t.screw(50,32,C[5])
        if k=="train":
            for x,y,r in ((22,22,14),(40,41,16)):
                for j in range(8):
                    a=j*pi/4
                    t.rect(round(x-2+r*cos(a)),round(y-2+r*sin(a)),5,5,gold)
                t.disk(x,y,r,gold,True);t.disk(x,y,r-4,C[2],True);t.disk(x,y,4,steel,True)
        return
    if k in ("mesh","grid","slot","bore"):
        t.rect(0,0,64,64,ink)
        if k=="mesh":
            for x in range(-65,65,11):
                t.line(x,0,x+64,64,steel);t.line(x+64,0,x,64,C[14])
        if k in ("grid","slot"):
            for y in range(1,63,9):
                t.rect(2,y,60,4,C[2]);t.rect(2,y,60,1,steel)
            if k=="grid":
                for x in (11,51):t.rect(x,1,3,62,C[14])
        if k=="bore":
            t.rect(5,2,54,60,C[3]);t.rect(12,2,39,60,C[11])
            t.rect(22,2,9,60,C[2]);t.rect(39,2,3,60,C[10])
        return
    if k in ("blue","ruler"):
        for i in range(64):
            c=0x266991 if k=="blue" else C[3]
            t.rect(i,0,1,64,shift(c,int(18*cos(i*.26)-11*cos(i*.076))))
        for x,v,w in ((4,0x3D909F,6),(10,0xA9E3E4,3),(18,0x54B3CB,8),(52,0x78BBC6,4)):
            if k=="blue":t.rect(x,0,w,64,v)
        if k=="ruler":
            for j in range(13):
                t.rect(3,3+round(j*4.68),35 if j%3==0 else 19,2,pale)
            for j,g in enumerate(("4","3","2","1","0")):mark(t,g,(42,1+j*14,15,7),pale)
        return
    if k in ("band","stripe","rib","cable","grip","fins","blade","heat","coil","wheel","frost","spine"):
        c={"band":steel,"stripe":C[2],"rib":C[3],"cable":C[4],"grip":C[4],"fins":C[10],
           "blade":C[1],"heat":C[6],"coil":C[6],"wheel":C[7],"frost":0xA5F0E7,"spine":C[3]}[k]
        for y in range(64):
            t.rect(0,y,64,1,shift(c,round(-21*cos(y*.104))))
        for x in range(64):
            t.dot(x,2,shift(c,33));t.dot(x,62,shift(c,-37))
        if k=="stripe":t.stripes(0,8,64,48,C[7],11)
        if k in ("rib","cable","grip","fins","coil"):
            for y in range(0,64,8 if k!="coil" else 13):
                t.rect(0,y,64,3,shift(c,-32));t.rect(0,y+3,64,1,shift(c,26))
        if k in ("blade","frost","wheel","band"):
            t.rect(0,6,64,2,shift(c,28));t.rect(0,48,64,6,shift(c,-21))
            if k=="blade":
                t.rect(47,1,6,62,C[7]);t.rect(53,1,3,62,C[3])
        if k in ("heat","spine"):
            for x in range(3,62,9):t.rect(x,3,4,57,shift(c,-29));t.rect(x,3,1,57,shift(c,24))
        return
    raise KeyError(k)

def notes(t,k,series,C):
    key=NAMES.index(k)-48
    text=NOTES[series][key]
    fg,bg,stamp=(C[1],0x293D3C,0xBE5742)
    if series=="phineas":
        bg=0xF6DBA3;fg=0x36324B;stamp=0xAC4240
    elif series=="despicable":
        bg=0x132332;fg=C[1];stamp=C[7]
    t.rect(0,0,64,64,C[3])
    t.plate(1,1,62,62,bg,2)
    if k=="winter" and series=="standard":
        t.plate(3,3,58,58,0xB5D9D7,2)
        for angle in range(0,180,30):
            a=radians(angle)
            t.line(28-round(17*cos(a)),24-round(17*sin(a)),28+round(17*cos(a)),24+round(17*sin(a)),0xF7FFEA)
        t.disk(45,28,5,stamp,True)
        mark(t,"С НОВЫМ",(7,42,50,7),C[3]);mark(t,"ГОДОМ!",(9,51,46,7),C[3])
        return
    if series=="phineas":
        for y in range(12,62,7):t.rect(4,y,57,1,0xD5BD94)
        t.rect(17,0,31,9,0xA49375);t.rect(18,1,29,6,0xD8BD8D)
        t.line(9,45,54,42,stamp);t.line(9,47,38,44,stamp)
        mark(t,text[0],(6,14,52,10),fg,3)
        mark(t,text[1],(5,30,54,10),stamp,3)
        t.line(25,57,43,53,fg);t.line(43,53,37,51,fg);t.line(43,53,39,58,fg)
    elif series=="despicable":
        brand(t,32,19,16,C[5]);t.rect(7,38,50,3,C[7])
        mark(t,text[0],(5,46,54,10),fg,stencil=True)
    else:
        t.rect(5,29,54,2,C[5]);t.rect(7,50,27,2,C[5])
        mark(t,text[0],(5,11,54,12),fg,stencil=True)
        mark(t,text[1],(6,35,52,10),fg,stencil=True)
        t.disk(48,52,8,stamp);t.disk(48,52,6,bg)
        mark(t,"О",(44,49,8,7),stamp)
    if series!="phineas":
        for x,y in product((5,58),(5,58)):t.screw(x,y,C[5])

def paint(series):
    C=STOCKS[series]
    atlas=Sprite(512,512)
    for i,k in enumerate(NAMES):
        t=base_tile(i,C,series) if i<16 else Sprite(64,64,C[3])
        if 48<=i<56:notes(t,k,series,C)
        elif i>=16:mechanics(t,k,series,C)
        atlas.paste(t,(i%8)*64,(i//8)*64)
    atlas.png(P.ART/("textures/block/power/manifold_ink_"+series+".png"))

D=("down","up","north","south","west","east")

def face(m,d,x,y,z,X,Y,Z,k,front=None,back=None,**kw):
    """North-local cuboid turned into any of the six contact planes."""
    def turn(pt):
        x,y,z=pt
        return ((x,z,16-y),(x,16-z,y),(x,y,z),(16-x,y,16-z),(z,y,16-x),(16-z,y,x))[d]
    a,b=turn((x,y,z)),turn((X,Y,Z))
    if front:kw[D[d]]=front
    if back:kw[D[d^1]]=back
    m.box(*map(min,a,b),*map(max,a,b),k,**kw)

def barrel(m,d,x,y,r,z,Z,k,front=None,back=None,n=7):
    """Stepped cylinder. Inner faces of neighbouring strips are hidden.
    On a side or top use a local axis, so all front plates stay readable."""
    for j in range(n):
        v=(j+.5)*2/n-1
        half=round(r*sqrt(1-v*v),4)
        l,u=(1-half/r)/2,(1+half/r)/2
        y1,y2=y-r+2*r*j/n,y-r+2*r*(j+1)/n
        upright=(l,1-(j+1)/n,u,1-j/n)
        top=(l,j/n,u,(j+1)/n)
        texture=(front or k,top if d==1 else upright)
        rear=(back or k,top if d==0 else upright)
        # The back is a face too, visible between brackets and from below.
        kw={}
        low,high=((3,2),(2,3),(0,1),(0,1),(0,1),(0,1))[d]
        if j>n//2:kw[D[low]]=None
        if j<n//2:kw[D[high]]=None
        face(m,d,x-half,y1,z,x+half,y2,Z,k,texture,rear,**kw)

def hoop(m,d,x,y,r,t,z,Z,k,n=11):
    """Open ring, same centre for case, fixed spindle and moving rotor."""
    for i in range(n):
        v=(i+.5)*2/n-1
        a=r*sqrt(1-v*v)
        b=sqrt(max(0,(r-t)**2-(r*v)**2))
        h,H=y-r+2*r*i/n,y-r+2*r*(i+1)/n
        if b<=.005:
            face(m,d,x-a,h,z,x+a,H,Z,k)
        else:
            for l,u in ((x-a,x-b),(x+b,x+a)):face(m,d,l,h,z,u,H,Z,k)

def stud(m,d,x,y,z,size=.57,k=STEEL):
    h=size*.5
    face(m,d,x-h,y-h,z,x+h,y+h,z+min(.67,size),k,STUD)

def track(m,d,x,y,z,r,bolt=STUD,arm=STEEL):
    # Square stamped edges imply a nut without a dense ring of tiny faces.
    face(m,d,x-r,y-r,z+.11,x+r,y+r,z+.6,arm,bolt)
    face(m,d,x-r*.64,y-r*.64,z,x+r*.64,y+r*.64,z+.16,FRAME,bolt)

def notch(m,x,y,z,X,Y,Z,k,ink=None):
    frame(m,x,y,z,X,Y,Z,k,min(.51,(X-x)*.18,(Y-y)*.18),front=ink or k)

def needle(m,part,x,y,r,z,colour=SIGNAL):
    """Z is the dial plane. The bearing cap traps a raised moving pointer."""
    w=max(.083,r*.051)
    b=m.part(part).box
    b(x-w,y-r*.24,z-.17,x+w,y+r*.77,z-.03,colour,south=None)
    b(x-r*.14,y-r*.14,z-.23,x+r*.14,y+r*.14,z-.12,FRAME,north=HUB)
    m.part("body")

def rest_pointer(m,part,x,y):
    # A model element may turn only in steps of 22.5 degrees. A horizontal
    # pointer at the first tick of the scale is at -67.5 degrees from vertical.
    line,hub=deepcopy(m.parts[part])
    a,b=line["from"],line["to"]
    h=(b[0]-a[0])*.5
    a[:2]=[round(x+a[1]-y,4),round(y-h,4)]
    b[:2]=[round(x+b[1]-y,4),round(y+h,4)]
    line["rotation"]=dict(origin=[x,y,8],axis="z",angle=22.5)
    return [line,hub]

def pilot(m,x,y,z,w,h,d=2):
    # The unlit and disabled lenses are as physical as a lit one.
    face(m,d,x-.21,y-.18,z+.08,x+w+.21,y+h+.18,z+.93,FRAME,HEAT)
    for k,t in zip(("live","dark","low","off"),(ON,DIM,TRIP,OFF)):
        m.part("sign_"+k)
        face(m,d,x,y,z,x+w,y+h,z+.13,RUBBER,t)
    m.part("body")

def spoke(m,x,y,r,z,Z,width,c,angle=0):
    m.box(x-r,y-width*.5,z,x+r,y+width*.5,Z,c,angle=angle)
    m.box(x-width*.5,y-r,z+.035,x+width*.5,y+r,Z-.035,c,angle=angle)

def endpoint(m,d,service=False):
    """Every appliance reaches the centre of its neighbour's gasket.
    Only the back/bottom of a powered device has a live shoe in the bore."""
    intake=d==1 and m.kind!="booster"
    key=PORT if service else NECK if intake else SOCKET
    # The front of a reservoir mates to the central branch of its sight glass.
    size=1.40 if d==2 else 1.77
    shell=m.choose(PAINT,ARMOUR,BRASS)
    face(m,d,8-size,8-size,.52,8+size,8+size,4.32,shell)
    r=size+.75
    if m.crew:
        barrel(m,d,8,8,r,.58,1.58,FRAME,STEEL,n=5)
    elif m.lab:
        face(m,d,8-r,8-r,.84,8+r,8+r,1.61,FRAME,COIL)
        face(m,d,8-r+.21,8-r+.21,.53,8+r-.21,8+r-.21,1.01,BRASS)
    else:
        face(m,d,8-r,8-r,.62,8+r,8+r,1.6,CAST,PAINT)
        for u,v in product((-1,1),repeat=2):stud(m,d,8+u*(r-.41),8+v*(r-.41),.42,.51)
    face(m,d,8-size-.29,8-size-.29,.17,8+size+.29,8+size+.29,.91,STEEL,BAND)
    face(m,d,8-size,8-size,0,8+size,8+size,.34,RUBBER,key)

def exposed(parts):
    """Discard a face only when its whole rectangle is buried in a rigid
    opaque neighbour. A swept linkage or a separate part is never a mask.
    Retain the single-sided liner of a duct. It has no volume of its own.
    """
    volumes=[]
    for p in parts:
        l,h=p["from"],p["to"]
        if "rotation" in p or any(i>=j for i,j in zip(l,h)):continue
        if all(f["texture"] in ("#air","#headworks") for f in p["faces"].values()):
            volumes.append((l,h))
    out=[]
    for p in parts:
        if "rotation" in p:
            out.append(p)
            continue
        lo,hi=p["from"],p["to"]
        visible={}
        for side,face in p["faces"].items():
            axis,end,u,v=PLANES[side]
            i,j=abs(u)-1,abs(v)-1
            q=(lo,hi)[end][axis]
            for a,b in volumes:
                if not (a[axis]<=q<b[axis] if end else a[axis]<q<=b[axis]):continue
                if a[i]<=lo[i] and a[j]<=lo[j] and b[i]>=hi[i] and b[j]>=hi[j]:break
            else:
                visible[side]=face
        if visible:out.append(p|{"faces":visible})
    return out


def publish(m,key,parts,icon=False):
    parts=exposed(parts)
    prefix="frostbases:block/power/"
    refs=STOCK|aliases(parts)|{"skin":prefix+"night_"+m.series,
        "headworks":prefix+"manifold_ink_"+m.series,"air":prefix+"air_pressed_"+m.series}
    used={q["texture"][1:] for p in parts for q in p["faces"].values()}
    spec={"ambientocclusion":False,"textures":{"particle":prefix+"chip_"+m.series}|
          {k:refs[k] for k in sorted(used)}}
    if icon:
        pose=paired(P.display(m.kind))
        # See a useful side as well as a readable operator face in a 16 px slot.
        elevation,angle={"duct":(16,202),"damper":(22,217),"grille":(19,206),"blower":(20,209),
                         "booster":(19,213),"cistern":(18,211),"sluice":(17,203)}[m.kind]
        pose["gui"]["rotation"]=[elevation,angle,0]
        for hand in ("left","right"):
            pose["firstperson_"+hand+"hand"].update(rotation=[9,148,0],translation=[.06,2.4,-.23],scale=[.383]*3)
            pose["thirdperson_"+hand+"hand"].update(rotation=[37,155,0],translation=[0,2,1.25],scale=[.352]*3)
        spec["display"]=centre_icon(pose,parts)
    assert parts
    spec["elements"]=parts
    P.write(P.ART/("models/block/power/"+m.series+"_"+m.kind+"_"+key+".json"),spec)

def assembly(m,parts):
    for k,v in m.parts.items():publish(m,k,v)
    publish(m,"kit",parts,True)
    print(m.series,m.kind, len(m.parts["body"]),"body",len(m.parts),"models",len(parts),"inventory")
