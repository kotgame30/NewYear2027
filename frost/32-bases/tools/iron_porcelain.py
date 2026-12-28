"""Polar station. Original cold enamel castings and faceplates at native pixel size.
The stamp, gauges and pencil marks all have their own bounded UV islands. Only
models made by the polar shop refer to these two sheets.
"""
from math import hypot, sin, cos, radians
from iron_alloy import cells
from iron_captions import text, width
from pixels import Sprite, grain, shift, mix

SAGE=0x66796b
IVORY=0xc6bda0
IRON=0x343d40
OLIVE=0x575e42
BLACK=0x252b2c
BRASS=0xab8349
AMBER=0xe4a84d
RED=0xac4437
LIGHT=0xe4dbbe
INK=0x20292a
STEEL=0x848e8a
COLORS={
    "sage":SAGE,"cream":IVORY,"iron":IRON,"olive":OLIVE,
    "rubber":BLACK,"brass":BRASS,"amber":AMBER,"red":RED,
    "light":LIGHT,"ink":INK,"steel":STEEL,"oxide":0x49453b,
    "ceramic":0xe1d6b7,"tin":0xacb5af,"oil":0x485854,"shadow":0x151d1e,
    "bakelite":0x613326,"oak":0x9d6946,"tape":0x285688,"lead":0x373d42,
    "white":0xe8e5d7,"pipe":0xa27246,"ice":0xa5c7bc,"green":0x598368,
}
SMALL=list(COLORS)+"""
    stud bolt slot cap relay hot vent cold
    panel panel2 rivets feet jaws pad rib seam
    rust lock handle tread felt mat copper dust
    guard dish coil wheel boot grill fins scar
    mesh label insulator edge bare grommet bore seal
    """.split()
LARGE="""
    brand badge archive pencil legend pv plate meter
    volts scale face knob radio rim firetag hazard
    glass chart alert broken on off low live
    load speed ring brassring bearing fly gong loader
    scope shield aircase airduct handleplate ratchet squall maker
    bank cell holds distributor meterplate selector contact crank
    frame arrow eye lamp clock tap valve guard
    charge wind manual blower alarm reserve hatch switch
    """.split()
assert len(SMALL)==len(LARGE)==64
cells("porcelain",["p_"+key for key in SMALL])
cells("engraving",["s_"+key for key in LARGE])


def band(p,points,c,w=1):
    for (x,y),(X,Y) in zip(points,points[1:]):
        for i in range(w):
            p.line(x,y+i,X,Y+i,c)


def mark(p,x,y,c=LIGHT,k=1):
    # 16 x 9. Two peaks become an instrument pointer and a three-pixel barb.
    pts=[(0,8),(4,2),(8,7),(10,5),(11,6),(15,0),(12,0),(15,0),(15,3)]
    band(p,[(x+i*k,y+j*k) for i,j in pts],c,k)
    p.rect(x+10*k,y+6*k,2*k,2*k,c)


def brush(p,col,seed,hard=False):
    """Worn edges follow the rolled stock. Large middles are left very quiet."""
    for y in range(p.h):
        for x in range(p.w):
            a=abs(x-p.w//2); b=abs(y-p.h//2)
            v=(grain((x+seed)//5,y//4)*.43+grain(x,y+seed)*.14-y*7/p.h+4)
            if hard:
                v+=7*(x<p.w//3)+2*(x%7==1)-6*(x>p.w*3//4)
            if a+b<p.w*.37:v+=2
            p.dot(x,y,shift(col,v))


def wear(p,x,y,dx=1,dy=0):
    for i,c in enumerate((STEEL,0xafaf98,0x443c2e,0x544d42,STEEL)):
        p.dot(x+dx*i,y+dy*i,c)
        if i in (1,2):p.dot(x+dx*i+dy,y+dy*i+dx,0xb6b8a1)


def fastener(p,x,y,r,col=STEEL,slot=1):
    p.disk(x,y,r,0x12191c)
    p.disk(x,y,r-.7,col,True)
    if r>=4:p.disk(x,y,r-2,shift(col,-13),True)
    a=int(r*.58)
    if slot==2:
        for i in (0,1):
            p.line(x-a,y+i,x+a,y+i,INK)
            p.line(x+i,y-a,x+i,y+a,INK)
    elif slot==3:
        p.rect(x-a//2,y-a//2,a+1,a+1,INK,1)
    else:
        p.line(x-a,y-slot*a,x+a,y+slot*a,0x23201a)
        if a>=3:p.line(x-a,y-slot*a-1,x+a,y+slot*a-1,BLACK)


def small(key,i):
    p=Sprite(32,32,BLACK)
    if key in COLORS:
        c=COLORS[key]
        shine=key in ("brass","tin","steel","ceramic","pipe","ice","amber","oak","bakelite","lead")
        brush(p,c,i,shine)
        if shine:
            for x,v in ((3,11),(4,23),(5,12),(21,-9),(30,-12)):
                p.rect(x,0,1,32,shift(c,v))
        if key in ("sage","olive","oil"):
            wear(p,27-i%6,28)
            wear(p,1,2+(i*11)%25,0,1)
        if key=="tape":
            for y in range(-1,32,6):
                p.line(0,y+3,31,y,shift(c,-17))
                p.line(0,y+4,31,y+1,shift(c,17))
        if key=="oak":
            for y in (3,8,17,26):band(p,[(0,y),(11,y+2),(18,y),(31,y+1)],shift(c,-17))
        return p
    if key in ("stud","bolt","slot","cap","bore"):
        p.plate(0,0,32,32,IRON,wear=.3)
        if key=="bore":
            p.disk(16,16,13,STEEL,True);p.disk(16,16,10,INK);p.disk(16,16,7,0x13181a)
        else:
            c,slot={"stud":(STEEL,2),"bolt":(STEEL,3),"slot":(BRASS,-1),"cap":(IVORY,0)}[key]
            fastener(p,16,16,13,c,slot)
    elif key in ("hot","cold","relay","seal"):
        c={"hot":AMBER,"cold":0x536465,"relay":0x98c6aa,"seal":RED}[key]
        p.plate(1,1,30,30,IRON,2)
        p.disk(16,16,14,INK)
        p.disk(16,16,12,c,True)
        p.line(9,12,13,8,shift(c,78));p.line(11,12,14,9,shift(c,68))
        if key=="seal":mark(p,8,12,0x652921)
        if key=="hot":p.rect(11,10,11,13,0xffe6a3,3)
    elif key in ("vent","grill","fins","dust","jaw","mesh"):
        p.plate(0,0,32,32,IRON,wear=.3)
        p.rect(2,2,28,28,0x10191b)
        if key=="mesh":
            for y in range(-28,31,6):
                p.line(2,15+max(-13,y-13),29,15+min(14,y+14),0x445556)
                p.line(2,15+min(14,y+14),29,15+max(-13,y-13),0x394244)
        elif key=="fins":
            for x in range(3,30,3):
                p.rect(x,3,1,26,0x686f69)
                p.rect(x+1,3,1,26,0x383e3c)
        else:
            for y in range(3,29,5):
                c=STEEL if key=="vent" else SAGE if key=="grill" else 0x746856
                p.rect(3,y,26,1,c)
                p.rect(3,y+1,26,1,shift(c,-42))
                for x in range(5,27):
                    if grain(x,y)>6:p.dot(x,y+2,0x473e2e)
    elif key in ("panel","panel2","rivets","guard","scar","rust","bare","edge","seam","jaws"):
        c={"panel":SAGE,"panel2":IVORY,"rivets":OLIVE,"guard":IRON,"scar":SAGE,"rust":OLIVE,
           "bare":SAGE,"edge":STEEL,"seam":IRON,"jaws":BLACK}[key]
        p.plate(0,0,32,32,shift(c,-24),wear=.3)
        p.plate(1,1,30,30,c,1,.47)
        if key in ("panel","panel2","rivets","guard"):
            for x in (4,27):
                for y in (4,27):p.screw(x,y)
        if key in ("scar","rust"):
            for x,y in ((1,6),(5,29),(19,30),(25,4)):wear(p,x,y)
            if key=="rust":
                band(p,[(1,12),(3,12),(3,16),(2,17),(2,19)],0x895035,2)
        if key=="jaws":
            for y in range(3,30,4):p.rect(2,y,28,1,0x625747)
    elif key in ("copper","coil","rib","insulator","boot","grommet"):
        c={"coil":0x925b33,"copper":0xbd7944,"insulator":IVORY,"rib":STEEL,"boot":0x323837,"grommet":BLACK}[key]
        p.plate(0,0,32,32,shift(c,-23),wear=.23)
        n=4 if key in ("coil","copper") else 8
        for y in range(0,32,n):
            p.plate(1,y,30,n-1,c,wear=.4)
            p.rect(7,y+1,4,1,shift(c,40))
    elif key in ("lock","wheel","dish"):
        p.plate(0,0,32,32,IRON,wear=.5)
        for r,c in ((15,STEEL),(13,BLACK),(12,BRASS),(9,IRON),(7,BLACK),(6,STEEL)):
            p.disk(16,16,r,c,True)
        if key=="lock":
            p.disk(16,13,4,0x101619);p.rect(14,15,5,7,0x101619)
        else:fastener(p,16,16,5,IVORY,3)
    elif key=="handle":
        p.plate(0,0,32,32,0x71412c,wear=.3)
        for x in range(3,31,4):
            p.rect(x,1,2,30,0x4f2e25);p.rect(x,2,1,13,0x955641)
        p.rect(1,7,30,5,0xa46e4a)
        p.rect(1,8,30,2,0xd3986b)
        wear(p,7,11)
    elif key=="label":
        p.plate(0,0,32,32,0x263335,1,.3)
        mark(p,8,6)
        for y,w in ((19,20),(22,18),(25,10)):p.rect(6,y,w,1,STEEL)
    elif key in ("tread","pad","felt","mat","feet"):
        c=IRON if key in ("pad","tread") else BLACK
        p.plate(0,0,32,32,c,wear=.32)
        if key in ("pad","feet"):
            for y in range(3,31,5):
                p.rect(2,y,28,2,shift(c,-13))
                p.rect(2,y,28,1,shift(c,20))
        elif key=="tread":
            for y in range(3,30,6):
                for x in range(3,30,6):
                    a=(x+y)//6%2
                    p.line(x-2,y+2-a*4,x+2,y-2+a*4,STEEL)
        else:p.plate(2,2,28,28,shift(c,-11),3,.25)
    else:raise KeyError(key)
    return p


def legend(p,line,y,col=LIGHT,k=1,x=None,casual=False):
    if x is None:x=(64-width(line)*k)//2
    assert x>=0 and x+width(line)*k<=64,(line,k,x)
    src=Sprite(64,7)
    text(src,line,0,col)
    for j,row in enumerate(src.p):
        for i,color in enumerate(row):
            if color is None:continue
            u=i-(64-width(line))//2
            skew=(6-j)//3 if casual else 0
            v=1-(u//11)%3 if casual else 0
            p.rect(x+u*k+skew,y+j*k+v,k,k,shift(col,grain(i,j)//2 if casual else 0))


def scale(p,key):
    """Scale ticks and figures are baked, metal index rotates about (32,32)."""
    brass=key in ("scale","speed")
    for r,c in ((32,IRON),(30,BRASS if brass else STEEL),(28,BLACK),(26,IVORY),(24,LIGHT)):
        p.disk(32,32,r,c,r!=24)
    if key in ("scale","meter"):
        divisions=20 if key=="meter" else 12
        for i in range(divisions+1):
            a=radians(-90+i*180/divisions)
            for d in range(16 if i%(5 if key=="meter" else 3)==0 else 19,23):
                p.dot(round(32+sin(a)*d),round(32-cos(a)*d),RED if i>=divisions*.9 else INK)
        if key=="meter":
            legend(p,"0",34,BLACK,x=13)
            legend(p,"10",34,BLACK,x=41)
            legend(p,"5",17,BLACK)
            legend(p,"СЕТЬ",42,INK)
            return
        mark(p,24,39,INK)
        return
    for i in range(21):
        a=radians(-72+i*7.2)
        c=RED if i>17 else INK
        x,y=sin(a),-cos(a)
        a=17 if i%5==0 else 19 if i%2==0 else 21
        for d in range(a,24):
            u,v=round(32+x*d),round(32+y*d)
            p.dot(u,v,c)
            if not i%5:p.dot(u+1,v,c)
    legend(p,"0",31,BLACK,x=11)
    legend(p,"10",31,BLACK,x=43)
    p.rect(24,41,17,1,INK)
    legend(p,"А" if key=="load" else "М" if key=="speed" else "В",43,INK)
    p.line(17,15,22,10,0xfffaeb)
    if key=="speed":
        p.line(7,28,13,32,0x685f55);p.line(8,29,13,33,0x8f8475)


def hydraulic_scale(p,key):
    """Angles derived from the two actual public indicator travels.
    No units or extra numerical precision are implied by either dial."""
    water=key=="reserve"
    lo,hi=(-68,68.4) if water else (-67,61)
    for r,c in ((32,IRON),(31,STEEL),(29,BRASS),(28,INK),(26,IVORY),(24,LIGHT)):
        p.disk(32,32,r,c,r>26)
    for i in range(17):
        a=radians(lo+(hi-lo)*i/16)
        c=INK if water or i<14 else RED
        x,y=sin(a),-cos(a)
        for d in range(16 if i%4==0 else 19 if i%2==0 else 21,24):
            u,v=round(32+x*d),round(32+y*d)
            p.dot(u,v,c)
            if not i%4:p.dot(u+1,v,c)
    p.rect(20,40,25,1,STEEL)
    if water:
        for i in range(2):
            band(p,[(21+4*j,44+4*i+2*(j%2)) for j in range(6)],0x3e635f,2)
    else:
        legend(p,"НАПОР",43,INK)
    p.line(41,9,47,14,0xfffaeb)
    p.line(43,9,47,12,0xfffaeb)


def arrows(p):
    """Stamped discharge symbol, pointing down in the direction of pull."""
    p.plate(0,0,64,64,INK,2,.34)
    p.plate(2,2,60,60,RED,2,.52)
    for x in (8,55):
        for y in (8,55):fastener(p,x,y,3)
    p.rect(25,11,14,23,LIGHT)
    for j in range(22):p.rect(10+j,31+j,44-j*2,1,LIGHT)
    for x,y in ((17,32),(25,16),(40,38),(11,51)):
        wear(p,x,y)


def large(key):
    p=Sprite(64,64,IRON)
    if key in ("volts","scale","load","speed","meter"):
        scale(p,key)
    elif key in ("valve","reserve"):
        hydraulic_scale(p,key)
    elif key=="tap":
        for r,c in ((32,IRON),(29,BRASS),(28,BLACK),(26,IVORY),(22,SAGE),(16,IRON)):
            p.disk(32,32,r,c,True)
        for i in range(0,91,5):
            t=radians(i)
            p.dot(round(32+24*cos(t)),round(32-24*sin(t)),BLACK)
        p.rect(28,5,8,7,INK)
        p.rect(53,28,7,8,INK)
        p.rect(31,6,2,5,LIGHT)
        p.rect(54,31,5,2,LIGHT)
        for x,y in ((10,32),(32,53)):fastener(p,x,y,3,STEEL)
    elif key=="clock":
        for r,c in ((32,IRON),(30,BRASS),(28,BLACK),(26,IVORY),(24,LIGHT)):
            p.disk(32,32,r,c,True)
        for i in range(17):
            a=radians(-78+i*9.75)
            for d in range(16 if i%4==0 else 20,24):
                x,y=round(32+sin(a)*d),round(32-cos(a)*d)
                p.dot(x,y,INK)
                if i%4==0:p.dot(x+1,y,INK)
        legend(p,"ОБ",42,INK)
        p.line(11,28,16,29,IRON)
    elif key=="blower":
        p.plate(0,0,64,64,IRON,3,.4)
        p.plate(2,2,60,60,SAGE,2,.52)
        p.disk(32,32,25,INK,True)
        for i in range(4):
            t=i*1.570796327
            for j in range(18):
                a=t+.042*j
                p.disk(round(32+sin(a)*(4+j)),round(32-cos(a)*(4+j)),3+j//8,IVORY,False)
        p.disk(32,32,7,INK,True)
        fastener(p,32,32,5,BRASS)
        for x in (6,57):
            for y in (6,57):fastener(p,x,y,3)
    elif key=="loader":
        p.plate(0,0,64,64,IRON,2,.43)
        p.plate(3,3,58,58,0x263031,2,.26)
        for x in (11,26,41):
            p.plate(x,18,12,24,BRASS,1,.28)
            p.rect(x+3,13,6,6,LIGHT)
            p.rect(x,36,12,3,INK)
            p.rect(x+2,21,2,11,IVORY)
        p.rect(9,46,46,3,STEEL)
        p.rect(11,51,28,2,SAGE)
    elif key=="pv":
        p.plate(0,0,64,64,0x849292,2,.19)
        p.plate(1,1,62,62,INK,2,.1)
        for i in range(2):
            for j in range(2):
                x,y=3+30*i,3+30*j
                p.plate(x,y,28,28,0x243b4d,3,.14)
                for u in range(2,27):
                    for v in range(2,27):
                        light=12 if 28<x+y+u+v<44 else 6 if 47<x+y+u+v<52 else 0
                        col=shift(0x25445b,light+3*((u+v)//7%3)+grain(u,v)//4)
                        p.dot(x+u,y+v,col)
                for v in range(4,27,4):p.rect(x+2,y+v,24,1,0x385d72)
                for u in (8,20):p.rect(x+u,y+1,1,26,0x85a4aa)
        for i in (11,23,41,53):p.rect(i,30,1,5,0xaec1bf)
        p.rect(3,3,24,1,0x9caead)
    elif key=="wind":
        brush(p,IVORY,27)
        for i in range(8):
            x=8*i
            p.rect(x,0,1,64,0x978e7a)
            p.rect(x+1,0,1,64,LIGHT)
        for y in (8,53):
            p.rect(0,y,64,3,0x736e65)
            p.rect(0,y,64,1,0xf2e5c4)
            for x in range(4,64,8):fastener(p,x,y+1,1)
        mark(p,8,19,0x4c5c51,3)
        p.rect(9,46,46,1,0x736e65)
    elif key=="arrow":
        arrows(p)
    elif key=="alarm":
        p.plate(0,0,64,64,INK,1,.25)
        p.plate(2,2,60,60,RED,2,.42)
        legend(p,"АВАРИЯ",13,LIGHT)
        p.rect(27,25,10,26,LIGHT)
        p.rect(19,33,26,10,LIGHT)
        for x in (6,57):fastener(p,x,33,3)
    elif key=="hazard":
        p.plate(0,0,64,64,IRON,2,.42)
        p.plate(2,2,60,60,BLACK,1,.3)
        for y in range(5,59):
            for x in range(5,59):
                if (y+x)%24<11:p.dot(x,y,shift(AMBER,grain(x,y)//3))
        p.plate(18,9,28,46,BLACK,2,.23)
        p.rect(29,14,6,22,LIGHT)
        p.rect(29,42,6,6,LIGHT)
    elif key=="manual":
        p.plate(0,0,64,64,IRON,2,.31)
        p.plate(2,2,60,60,IVORY,2,.25)
        for x in (6,57):fastener(p,x,31,3)
        legend(p,"СХЕМА",9,INK)
        for y in (20,47):p.rect(12,y,40,2,INK)
        for x in (17,32,47):
            p.rect(x,21,2,26,INK)
            p.rect(x-4,29,10,10,INK)
            p.rect(x-2,31,6,6,RED if x==32 else IVORY)
        p.rect(14,53,21,1,SAGE)
        p.rect(38,53,11,1,RED)
    elif key=="frame":
        p.plate(0,0,64,64,IRON,2,.32)
        p.plate(2,2,60,60,SAGE,2,.52)
        p.plate(7,7,50,50,IRON,2,.43)
        for j in range(7):
            y=11+6*j
            p.rect(11,y,42,4,0x151d1e)
            p.rect(11,y,42,1,STEEL)
        for x in (4,59):
            for y in (4,59):fastener(p,x,y,3)
        for x in (15,35,47):wear(p,x,4)
    elif key=="eye":
        for r,c in ((32,IRON),(29,STEEL),(27,INK),(24,BLACK),(21,0x677e7b),(19,0x3e5557),
                    (16,0x314445),(12,0x1e2929),(10,0x0d1516)):
            p.disk(32,32,r,c,True)
        band(p,[(17,27),(22,21),(27,19)],0x93a59d,3)
        p.rect(22,21,5,5,LIGHT)
        p.rect(36,39,4,4,0x8db5a8)
        band(p,[(35,49),(42,45),(47,39)],0x7d9a95,2)
        for x in (5,58):fastener(p,x,32,3)
    elif key=="guard":
        for r,c in ((32,IRON),(29,STEEL),(26,INK),(24,0xabbbb0),(19,0x75918b),(17,0x38494c),(14,INK),(11,0x11191c)):
            p.disk(32,32,r,c,True)
        for i in range(8):
            a=radians(i*45)
            fastener(p,round(32+sin(a)*21),round(32+cos(a)*21),2,LIGHT)
        for x,y in ((16,9),(24,5),(30,4),(40,6),(44,9),(51,13)):
            p.rect(x-2,y,6,3,0xe3edda)
            p.rect(x,y+3,3,3+x%4,0xb7d2ca)
            p.rect(x,y,3,2,0xf6f7ed)
    elif key=="gong":
        # Concentric turning marks follow one dish, including a narrow polished
        # shoulder with offset reflections and patina around the central boss.
        for y in range(64):
            for x in range(64):
                dx,dy=x-31.5,y-31.5
                r=(dx*dx+dy*dy)**.5
                value=round(11-(dx+dy)*.56)
                if 28<r<30 or 14<r<16:value-=31
                if 26<r<28 or 30<r<31 or 16<r<17:value+=17
                if r<14:value-=37
                if 19<r<24 and dx<-5 and dy<-8:value+=39
                c=0x9f3c2a if r>29 else 0xc8924f
                p.dot(x,y,shift(c,value+grain(x,y)//3))
        for i in range(-38,45,5):
            x,y=round(32+sin(radians(i))*25),round(32+cos(radians(i))*25)
            p.rect(x,y,2,1,0x897150)
        # Clear the projecting central nut even from slightly below.
        band(p,[(13,21),(15,17),(19,14)],0xf3da99,2)
        legend(p,"ЗВ-1",8,0x482b19)
    elif key=="scope":
        # A printed test pattern in phosphor green. No remote image, camera
        # count, player, line number or private observation is depicted.
        brush(p,0x142522,21)
        for i in range(8,63,8):
            p.rect(3,i,58,1,0x28413b)
            p.rect(i,3,1,58,0x28413b)
        for x,y in ((8,13),(12,23),(24,17),(39,10),(33,16),(43,28),(55,23)):
            p.rect(x,y,2,2,0xa7c59f)
        p.disk(48,16,6,0xc0daad,False)
        p.disk(51,14,5,0x142522,False)
        band(p,[(4,45),(14,34),(19,39),(31,26),(48,42),(54,36),(60,44)],0x99dbb4,2)
        band(p,[(23,34),(28,33),(31,29),(34,33),(37,33)],0x659c85,2)
        p.rect(10,48,44,2,0x69ab8e)
        for i in range(10):
            p.rect(12+i*4,52,3,4,shift(0x447865,i*7))
        for y in range(2,61,3):
            for x in range(2,62):
                p.dot(x,y,shift(p.p[y][x],-11))
    elif key in ("brand","badge","archive","pencil","legend","plate","maker"):
        dark=key in ("brand","badge","archive","maker")
        col=LIGHT if dark else INK
        coat=0x283335 if dark else IVORY
        if key=="pencil":
            brush(p,IVORY,15)
            legend(p,"ВРЕМЕННО.",19,0x53544e,casual=True)
            legend(p,"1983 Г.",34,0x4e524b,casual=True)
            p.line(10,45,56,41,0x747565)
            return p
        p.plate(0,0,64,64,BRASS if dark else STEEL,2,.3)
        p.plate(2,2,60,60,coat,2,.2)
        if key in ("brand","badge"):
            mark(p,8,5,col,3)
            legend(p,"МОРОЗ",37,col,k=2)
            p.rect(11,54,42,1,BRASS)
        elif key=="archive":
            legend(p,"НИИ МОРОЗ",9)
            p.rect(7,19,50,1,BRASS)
            legend(p,"ПОЛЮС",23,k=2)
            legend(p,"БЛОК 17",42)
            legend(p,"033-58",51)
        elif key=="legend":
            legend(p,"ЛИНИЯ",8,INK)
            legend(p,"КАНАЛ",43,INK)
            for x in range(7,61,7):p.rect(x,21,1,8 if x%3 else 14,INK)
        elif key=="maker":
            mark(p,24,7,BRASS)
            legend(p,"РЕЗЕРВ",21)
            legend(p,"М-32",33,LIGHT,k=2)
            legend(p,"0429",50,BRASS)
        else:
            legend(p,"НИИ МОРОЗ",8,col)
            p.rect(8,18,48,1,col)
            legend(p,"П-14",23,col,k=2)
            legend(p,"ОТК 06",44,col)
        for x in (5,58):
            for y in (5,58):p.screw(x,y)
    elif key=="firetag":
        p.plate(0,0,64,64,0xa78753,4,.5)
        p.plate(1,1,62,62,0xedd7a1,3,.4)
        p.rect(6,6,52,52,RED)
        p.rect(7,7,50,50,0xedd7a1)
        for line,y in (("ПРИ",11),("ПОЖАРЕ",21),("ВЫНОСИТЬ",34),("ПЕРВЫМ",45)):
            legend(p,line,y,RED if y in (11,21) else INK)
        fastener(p,31,5,4,BRASS)
    elif key in ("face","knob","radio","bearing"):
        for r,c in ((32,BLACK),(29,BRASS if key=="radio" else STEEL),(27,INK),(22,0x513328 if key=="radio" else IRON)):
            p.disk(32,32,r,c,True)
        for i in range(24):
            x,y=sin(i*3.141593/12),cos(i*3.141593/12)
            p.line(round(32+x*22),round(32+y*22),round(32+x*27),round(32+y*27),0x0d1516)
        if key=="bearing":
            fastener(p,32,32,15,STEEL,3)
        else:
            p.disk(32,32,20,0x84563e if key=="radio" else BLACK,True)
            if key!="radio":
                band(p,[(32,7),(32,27)],LIGHT,3)
                p.rect(30,9,4,14,LIGHT)
            p.rect(24,17,12,1,0xbc8e64 if key=="radio" else 0x586365)
    elif key in ("glass","chart","alert","broken"):
        for y in range(64):
            for x in range(64):
                d=((abs(32-x)/32)**4+(abs(32-y)/32)**4)**.25
                c=mix(0x243b3b if key=="glass" else 0x244640,0x0e1518,d*d)
                if key!="glass" and d<.94 and (not x%8 or not y%8):c=shift(c,15)
                if key!="glass" and not y%3:c=shift(c,-5)
                p.dot(x,y,c)
        if key!="glass":
            c={"chart":0xade7bf,"alert":0xffb257,"broken":0xfe8a66}[key]
            if key=="chart":
                for j in (0,1,2):
                    a=8+2*j
                    band(p,[(a,42+j),(23,19+j),(33,35+j),(41,26+j),(44,29+j),(55,12+j)],c)
                p.rect(46,12,10,2,c);p.rect(54,12,2,10,c)
                p.disk(43,30,2,c)
                p.rect(16,47,37,1,0x609776)
                for x in range(16,52,4):p.rect(x,48,1,3,c)
            elif key=="alert":
                band(p,[(9,50),(32,11),(55,50),(9,50)],c,3)
                p.rect(30,23,5,14,c);p.rect(30,41,5,4,c)
            else:
                band(p,[(7,36),(17,36),(19,27),(24,38),(27,35)],c,2)
                band(p,[(39,35),(42,32),(48,41),(50,36),(57,36)],c,2)
                p.line(26,41,36,26,c)
        band(p,[(5,14),(11,7),(19,6)],0x6a8c85,2)
        p.line(7,16,13,9,0x415f59)
    elif key in ("on","off","low","live"):
        lit=key in ("low","live")
        c={"on":0x455b53,"off":0x4b514c,"live":0xf3b24d,"low":RED}[key]
        p.plate(0,0,64,64,BLACK,4)
        p.disk(32,32,29,0x14191c)
        p.disk(32,32,25,c,True)
        if lit:p.disk(32,32,19,shift(c,30),True)
        if key=="live":
            p.rect(29,17,7,30,LIGHT);p.rect(31,18,3,28,0xfffbc3)
        elif key=="off":
            p.disk(32,32,14,STEEL);p.disk(32,32,9,c)
        elif key=="low":
            p.rect(29,15,7,23,LIGHT);p.rect(29,43,7,6,LIGHT)
        else:
            band(p,[(16,28),(23,28),(23,38),(28,38),(37,25),(41,25),(41,36),(49,36)],IVORY,4)
        p.line(18,18,23,13,shift(c,85))
    elif key in ("rim","ring","brassring","fly"):
        col=BRASS if key=="brassring" else 0x818e86
        for r,c in ((32,BLACK),(30,col),(28,IRON),(24,BLACK),(22,col),(21,IRON)):
            p.disk(32,32,r,c,True)
        for i in range(12):
            dx,dy=sin(radians(30*i)),cos(radians(30*i))
            fastener(p,round(32+dx*26),round(32+dy*26),2,IVORY,0)
        if key=="fly":
            for a in range(0,360,60):
                x,y=round(32+sin(radians(a))*20),round(32+cos(radians(a))*20)
                for d in range(-2,3):p.line(32+d,32,x+d,y,OLIVE)
            p.rect(28,1,8,10,AMBER)
        fastener(p,32,32,8,STEEL,3)
    elif key in ("bank","cell","holds","charge","crank"):
        p.plate(0,0,64,64,IRON,3,.4)
        p.plate(3,3,58,58,0x243030,3,.3)
        col=LIGHT if key!="charge" else 0xffc15c
        if key in ("bank","cell","charge"):
            p.rect(10,14,44,27,col,2)
            p.rect(13,17,38,21,IRON)
            for x in (16,39):p.rect(x,9,10,6,col)
            p.rect(17,26,12,3,col)
            p.rect(35,26,12,3,col)
            p.rect(39,22,3,12,col)
            legend(p,{"bank":"КАССЕТА","cell":"ЭЛ-2","charge":"ЗАРЯД"}[key],47,col)
        elif key=="crank":
            p.disk(32,26,19,STEEL);p.disk(32,26,16,INK)
            band(p,[(17,31),(32,26),(46,21)],IVORY,3)
            fastener(p,32,27,6,STEEL,3)
            fastener(p,46,22,5,BRASS,0)
            legend(p,"ДИНАМО",48,IVORY)
        else:
            for x in (10,26,42):
                p.plate(x,12,12,27,IVORY,1)
                p.rect(x+3,17,6,17,INK)
                p.rect(x+4,20,4,11,STEEL)
            legend(p,"ВВОД",45,IVORY)
        for x in (6,57):
            for y in (6,57):p.screw(x,y)
    elif key in ("distributor","meterplate","selector","contact","switch"):
        p.plate(0,0,64,64,BRASS if key=="selector" else IRON,1,.28)
        p.plate(2,2,60,60,LIGHT if key=="selector" else 0x243030,1,.2)
        if key=="selector":
            for i,ch in enumerate("1234"):
                a=radians(-54+36*i)
                x,y=round(32+sin(a)*24),round(32-cos(a)*24)
                legend(p,ch,y-2,BLACK,x=x-2)
                p.line(round(32+sin(a)*12),round(32-cos(a)*12),round(32+sin(a)*18),round(32-cos(a)*18),INK)
            legend(p,"ТОК",48,INK)
        elif key=="contact":
            band(p,[(8,20),(26,20),(26,32),(13,32),(13,44),(25,44)],IVORY,3)
            band(p,[(56,20),(38,20),(38,32),(51,32),(51,44),(39,44)],IVORY,3)
            p.rect(28,27,8,11,AMBER,1)
        elif key=="switch":
            for x in (14,43):
                p.rect(x,7,7,50,BRASS)
                for y in (10,44):fastener(p,x+3,y,6,STEEL,3)
            p.rect(11,28,44,9,BLACK)
            p.rect(14,32,36,1,STEEL)
        else:
            if key=="distributor":
                p.rect(31,9,3,30,BRASS)
                p.rect(13,24,39,3,BRASS)
                for x in (13,32,51):
                    p.rect(x-1,24,3,13,BRASS)
                    fastener(p,x,37,5,STEEL,0)
                legend(p,"ЛИНИИ",48,IVORY)
            else:
                mark(p,16,8,BRASS,2)
                legend(p,"УЗЕЛ",31,IVORY)
                legend(p,"ВВОДА",44,IVORY)
        for x in (5,58):p.screw(x,32)
    elif key=="hatch":
        for r,c in ((32,IRON),(30,STEEL),(28,BLACK),(26,0x293839),(22,0x354748)):
            p.disk(32,32,r,c,True)
        p.line(14,22,22,14,0x879a91)
        p.line(15,24,25,14,0x6a807c)
        mark(p,16,24,IVORY,2)
        for i in range(8):
            a=radians(i*45)
            fastener(p,round(32+sin(a)*28),round(32+cos(a)*28),2,IVORY)
    elif key=="lamp":
        for r,c in ((32,IRON),(30,STEEL),(28,BLACK),(26,IVORY),(24,STEEL),(18,LIGHT),(15,IVORY),(9,BRASS),(8,BLACK)):
            p.disk(32,32,r,c,True)
        for i in range(12):
            a=radians(i*30)
            p.line(round(32+10*sin(a)),round(32+10*cos(a)),round(32+22*sin(a)),round(32+22*cos(a)),0xe1e0cf)
        p.disk(32,32,6,0xc0ad7a,True)
    elif key in ("shield","ratchet","squall"):
        stamp,color={"shield":("З-1",0x53613d),"ratchet":("Т-2",0x465338),
                     "squall":("М-3",0x345768)}[key]
        brush(p,color,7)
        p.rect(3,3,58,3,shift(color,21))
        p.rect(3,58,58,3,shift(color,-27))
        glyphs=Sprite(64,21)
        legend(glyphs,stamp,0,LIGHT,3)
        for y,row in enumerate(glyphs.p):
            for x,ink in enumerate(row):
                if ink is not None:p.rect(x,9+2*y,1,2,ink)
        p.rect(8,53,48,2,LIGHT)
        wear(p,14,24)
        for x in (6,57):
            for y in (9,54):fastener(p,x,y,2,STEEL)
    elif key in ("aircase","airduct"):
        # A folded seam with two shallow pressings. Quiet enough to repeat
        # across a long service run, including its rotated vertical segments.
        c=0xb3b6a8 if key=="aircase" else 0x4c7081
        brush(p,c,43)
        p.plate(1,1,62,62,shift(c,-11),1,.21)
        p.plate(4,4,56,56,c,1,.13)
        for y in (10,51):
            p.rect(8,y,48,3,shift(c,-19),1)
            p.rect(9,y+1,46,2,shift(c,18),1)
        for x in (5,58):
            for y in (5,58):fastener(p,x,y,2,STEEL)
    elif key=="handleplate":
        # A scale for either side of the ventilation lever. Leave both ends
        # unlabelled because the same sleeve can be fitted vertically.
        brush(p,0x233640,18)
        for r,c in ((31,STEEL),(29,INK),(27,0xdacead),(24,LIGHT)):
            p.disk(32,32,r,c,True)
        for i in range(-6,7):
            a=radians(i*10)
            for d in range(13 if i%3==0 else 17,25):
                p.dot(round(32+sin(a)*d),round(32-cos(a)*d),INK)
        for x in (8,54):
            p.rect(x,19,3,10,RED)
        p.rect(19,43,26,2,INK)
        mark(p,24,46,INK)
    else:
        return None
    return p


def paint(art):
    out=art/"textures/block/power"
    for sheet,names,draw,n in (("porcelain",SMALL,small,32),("engraving",LARGE,large,64)):
        p=Sprite(8*n,8*n,IRON)
        for i,key in enumerate(names):
            src=draw(key,i) if sheet=="porcelain" else draw(key)
            if src:p.paste(src,(i%8)*n,(i//8)*n)
        p.png(out/("iron_"+sheet+".png"))
