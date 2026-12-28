"""Hand-painted identification, casting and enamel for НИИ «Мороз».

All lettering is drawn into the face of the part at its intended aspect.
The knobs and the moving needles live on separate solid parts. Neither this
atlas nor the printed serials contain player or network state.
"""
from math import sin, cos, pi
from iron_alloy import cells
from iron_captions import LETTERS
from iron_porcelain import fastener, wear, band, brush
from pixels import Sprite, grain, shift, mix

# Moulded case colours in daylight. The thin exposed zinc along a worn edge
# should still separate two parts in the shade of a machine room.
JADE=0x488b80
MINT=0x80b5a4
DEEP=0x265959
MILK=0xe6d7b6
CHALK=0xf6e8c1
SLATE=0x42677a
BLUE=0x29465a
KHAKI=0x788152
MOSS=0x535f3a
OXIDE=0x8e3728
PAINT=0xca4e31
SIGN=0x9c2c26
TAR=0x1d2b2e
ZINC=0xc4c6b7
HONEY=0xe3aa50

CASTS=dict(jade=JADE,deep=DEEP,mint=MINT,milk=MILK,navy=BLUE,slate=SLATE,
           khaki=KHAKI,moss=MOSS,oxide=OXIDE,red=PAINT,glaze=CHALK,rim=ZINC)
NAMES=list(CASTS)+"""
    polyus crest source power intake core_id vault_id
    reserve steel17 seal armoured lead
    coal forced screw motor booster step cooling pump
    carry section drawers index dynamo line feed radio
    station charge paper monitor anchor lock gate ward
    r1 r2 hatch wind air liquid nozzle rivet
    barrier post danger ground eyelet generator_id turbo_id origin
    """.split()
assert len(NAMES)==64
cells("department",["d_"+k for k in NAMES])

LET=LETTERS|{
    '№':[18,29,18,24,20,18,17], '0':[14,17,17,17,17,17,14],
    '1':[4,12,20,4,4,4,14], '3':[31,2,4,14,1,17,14], '7':[31,1,2,4,4,8,8],
    'С':[15,16,16,16,16,16,15], 'Р':[30,17,17,30,16,16,16],
    'О':[14,17,17,17,17,17,14], 'А':[4,10,10,17,31,17,17],
    'З':[30,1,1,14,1,1,30], 'К':[17,18,20,24,20,18,17],
    'П':[31,17,17,17,17,17,17], 'Л':[15,9,9,9,9,9,17],
}


def typeface(p,line,rect,ink,lean=0,bold=0,stencil=False):
    """Press capitals into a rectangular field. A slot in a stencilled letter
    holds the middle of the die in place, the rest gets the same roller pass.
    """
    x,y,w,h=rect
    slots=[]
    for glyph in line:
        rows=LET[glyph]
        for j in range(3 if glyph in ' .,' else 5):
            n=j+(1 if glyph in '.,' else 0)
            slots.append((glyph,n,rows))
        slots.append((' ',0,LET[' ']))
    span=len(slots)-1
    assert w-lean-bold>=span and h>=7,(line,rect)
    for u in range(w-lean-bold):
        glyph,j,rows=slots[(2*u+1)*span//(2*(w-lean-bold))]
        for v in range(h):
            row=min(6,(2*v+1)*7//(2*h))
            if not rows[row]&(16>>j):continue
            if stencil and j==2 and glyph in 'АБВДОРФЮЭЯ04689':continue
            delta=round(lean*(h-1-v)/(h-1))
            p.rect(x+u+delta,y+v,bold+1,1,ink)


def stock(key,tone):
    p=Sprite(64,64,tone)
    n=NAMES.index(key)
    for y in range(64):
        for x in range(64):
            # Hammer enamel dimples under diffuse light and a worn rolled lip.
            frost=grain((x+3*n)//4,(y+5*n)//4)*.58+grain(x,y)*.19
            glint=11-y*.29+3*(x<16)-5*(x>=57)
            if key=="rim":glint+=(12,-12,6,16,25,11,-7,-13)[x//8]
            if x<2 or y<2:glint+=15
            if x>=62 or y>=62:glint-=18
            p.dot(x,y,shift(tone,frost+glint))
    if key!="glaze":
        wear(p,9+n*3%35,62)
        if n%2:wear(p,1,13+n%32,0,1)
    return p


def angular_star(p,x,y,r,tone):
    def point(a,t):
        theta=pi*.2*a
        return (round(x+t*sin(theta)),round(y-t*cos(theta)))
    for i in range(10):
        u,v=point(i,r if not i%2 else r*.42)
        X,Y=point(i+1,r if i%2 else r*.42)
        for j in range(2*r+1):
            p.line(x,y,u+round(j*(X-u)/(2*r)),v+round(j*(Y-v)/(2*r)),tone)


def sign(p,ink=SIGN):
    # The connected brush signature on the instrument visor reads «Полюс».
    # The rising lower stroke doubles as the ridge of the station emblem.
    strokes=(
        [(4,46),(8,15),(16,13),(13,43)],
        [(24,25),(20,28),(18,39),(19,43),(23,43),(25,39),(26,29),(24,25)],
        [(25,43),(28,41),(32,26),(35,25),(34,42),(36,43),(38,41)],
        [(40,25),(38,42)],[(39,34),(43,34)],
        [(48,25),(45,27),(43,38),(44,42),(47,42),(50,38),(50,28),(48,25)],
        [(60,28),(59,24),(56,25),(53,31),(53,39),(55,42),(58,41),(60,37)],
        [(3,55),(12,51),(35,47),(59,47)])
    for i,stroke in enumerate(strokes):
        for j in range(2 if i!=0 else 3):
            band(p,[(x+j,y) for x,y in stroke],ink,3 if i!=0 else 4)


TITLES={
    "section":("АКБ",MILK,TAR),"drawers":("АКБ",DEEP,MILK),
    "dynamo":("ДИНАМО",DEEP,CHALK),"line":("ЛИНИИ",MILK,TAR),
    "feed":("ВВОД",MILK,TAR),"radio":("СВЯЗЬ",SLATE,CHALK),
    "station":("ПАЙКА",MILK,TAR),"charge":("ЗАРЯД",JADE,CHALK),
    "paper":("БУМАГА",BLUE,CHALK),"monitor":("ЭКРАН",MILK,BLUE),
    "lock":("ДОСТУП",DEEP,CHALK),
    "gate":("ЗАТВОР",MOSS,CHALK),"ward":("УБЕЖИЩЕ",BLUE,CHALK),
    "wind":("СССР",SIGN,CHALK),"air":("ВОЗДУХ",SLATE,CHALK),
    "liquid":("ВОДА",BLUE,CHALK),"nozzle":("СМЕСЬ",SLATE,CHALK),
    "post":("ПОСТ",SLATE,CHALK),"danger":("АВАРИЯ",SIGN,CHALK),
}


def design(key):
    if key in CASTS:return stock(key,CASTS[key])
    if key in TITLES:
        words,color,ink=TITLES[key]
        p=stock(key,color)
        typeface(p,words,(5,11,54,42),ink,bold=1 if len(words)<=4 else 0)
        return p
    tone={
        "polyus":MILK,"crest":MILK,"source":MILK,"power":DEEP,
        "intake":TAR,"core_id":TAR,"vault_id":TAR,"reserve":MOSS,"steel17":KHAKI,
        "seal":KHAKI,"armoured":KHAKI,"lead":0xbd9b72,
        "coal":JADE,"forced":MILK,"screw":MOSS,"motor":JADE,"booster":BLUE,
        "anchor":0x41494b,"rivet":BLUE,"eyelet":0x4c603e,
        "step":MILK,"cooling":TAR,"pump":MINT,
        "index":MILK,"carry":KHAKI,"r1":JADE,"r2":JADE,"hatch":MOSS,
        "barrier":TAR,"ground":0xd9b645,"generator_id":TAR,"origin":TAR,"turbo_id":TAR,
    }[key]
    p=stock(key,tone)
    if key=="polyus":
        sign(p)
    elif key=="crest":
        # Single red polar star, with a needle over a range of ice.
        typeface(p,"НИИ",(3,4,22,10),BLUE)
        typeface(p,"МОРОЗ",(28,4,34,10),BLUE)
        p.rect(5,16,54,1,BLUE)
        angular_star(p,32,28,10,SIGN)
        for pts in ([(3,33),(11,28),(18,34),(26,28)],[(38,31),(45,25),(51,31),(60,22)],[(54,22),(60,22),(60,28)]):
            band(p,pts,DEEP,2)
        p.rect(0,39,64,23,SIGN)
        typeface(p,"СССР",(7,43,50,16),CHALK,bold=1)
    elif key=="source":
        typeface(p,"СЕТЬ",(6,9,52,47),TAR,bold=1)
    elif key=="power":
        typeface(p,"АВТ",(8,12,48,41),CHALK)
    elif key in ("intake","cooling"):
        for i in range(5 if key=="intake" else 9):
            y=4+i*(12 if key=="intake" else 7)
            p.rect(4,y,56,4,0x0d191b,1)
            p.rect(5,y+4,54,2,JADE if key=="intake" else 0x9caaab)
            p.rect(5,y+4,54,1,MINT if key=="intake" else ZINC)
    elif key in ("core_id","vault_id","generator_id","turbo_id"):
        stamp={"core_id":"№ 1132","vault_id":"№ 0476","generator_id":"№ 0685","turbo_id":"№ 0124"}[key]
        p.rect(2,2,60,60,ZINC)
        p.rect(3,3,58,58,TAR)
        typeface(p,"СССР",(12,7,40,12),MILK,lean=2)
        p.rect(5,22,54,1,ZINC)
        typeface(p,"ГОСТ",(7,27,23,8),MILK)
        typeface(p,"ОТК",(34,27,22,8),MILK)
        p.rect(6,39,52,16,ZINC)
        typeface(p,stamp,(11,42,42,10),TAR)
    elif key=="reserve":
        typeface(p,"РЕЗЕРВ",(6,12,52,39),CHALK)
        for x in (2,60):
            p.rect(x,7,2,50,0xadb588)
    elif key=="steel17":
        # Local shop's paint stencil. A broken overspray border and left
        # edge corrections keep the digits from looking freshly printed.
        typeface(p,"17",(4,13,56,39),MILK,lean=3,bold=2)
        p.rect(5,25,54,2,KHAKI)
        for x,y in ((17,7),(26,31),(43,51),(47,12),(37,59),(58,13)):
            p.rect(x,y,3,2,shift(KHAKI,12))
            p.dot(x+1,y+1,0x8f8e65)
    elif key=="seal":
        p.rect(5,9,54,46,MOSS,2)
        p.rect(7,11,50,42,KHAKI,2)
        typeface(p,"ОТК",(11,16,41,12),MOSS)
        typeface(p,"08",(16,32,32,15),MOSS,lean=3)
    elif key=="armoured":
        p.rect(0,8,64,2,shift(KHAKI,-14))
        p.rect(0,10,64,2,shift(KHAKI,16))
        wear(p,3,45)
        for x in (5,58):
            for y in (5,58):fastener(p,x,y,2,0x9b9f82,0)
    elif key=="lead":
        p.disk(31,31,29,0x483e30)
        p.disk(31,31,26,0xb7aa8f,True)
        p.disk(31,31,22,0x7f6d54)
        p.disk(31,31,20,0xc0ad8e)
        typeface(p,"ОТК",(14,16,35,13),TAR)
        typeface(p,"8",(25,33,13,16),TAR)
    elif key in ("coal","forced"):
        turbo=key=="forced"
        typeface(p,"Г-2Ф" if turbo else "Г-1",(4,13,56,38),SIGN if turbo else CHALK,lean=1 if turbo else 4,bold=1)
    elif key in ("screw","rivet","anchor","eyelet"):
        # The retaining washer is in the outer corner of the mounting foot
        # for clearance behind the micrometer head and the horn.
        coat={"screw":0xa98850,"rivet":ZINC,"anchor":0x9ca5a2,"eyelet":0xb5b7a5}[key]
        p.rect(5,5,54,54,shift(tone,-15),5)
        p.rect(7,7,50,50,shift(tone,6),4)
        p.disk(21,21,15,TAR)
        p.disk(21,21,13,shift(coat,-29))
        fastener(p,21,21,10,coat,{"screw":-1,"rivet":0,"anchor":3,"eyelet":2}[key])
        wear(p,9,47)
    elif key in ("motor","booster"):
        typeface(p,"МОРОЗ",(5,8,54,48),CHALK)
    elif key=="step":
        typeface(p,"ШАГ",(6,8,52,48),TAR)
    elif key=="pump":
        typeface(p,"ПОМПА",(5,10,54,44),TAR)
    elif key=="index":
        # Numbered cassette handles, four columns and three rows.
        for i in range(12):
            x=16*(i%4)
            y=21*(i//4)
            typeface(p,str(i+1).zfill(2),(x+2,y+5,12,11),TAR)
    elif key=="carry":
        typeface(p,"АКБ",(5,7,54,24),CHALK,bold=1)
        p.rect(6,34,52,2,CHALK)
        p.rect(11,46,15,4,CHALK)
        p.rect(38,46,15,4,CHALK)
        p.rect(44,40,4,16,CHALK)
    elif key in ("r1","r2"):
        typeface(p,key[1],(14,9,36,45),MILK,lean=3,bold=2)
        p.rect(12,31,40,2,JADE)
        wear(p,16,43)
    elif key=="hatch":
        p.rect(4,27,54,10,CHALK)
        for i in range(22):p.rect(37+i,10+i,1,44-2*i,CHALK)
    elif key=="ground":
        p.disk(31,31,29,TAR)
        p.disk(31,31,26,0xd9b645)
        p.rect(29,12,5,21,TAR)
        for j in range(3):p.rect(11+6*j,30+j*8,41-12*j,5,TAR)
    elif key=="barrier":
        for x in range(64):
            for y in range(64):
                if (x+y//4)%22<11:p.dot(x,y,shift(HONEY,grain(x,y)*.4))
        wear(p,48,42)
    elif key=="origin":
        p.rect(1,1,62,62,ZINC)
        p.rect(2,2,60,60,TAR)
        typeface(p,"СДЕЛАНО",(6,7,52,15),ZINC)
        typeface(p,"В СССР",(6,27,52,20),MILK)
        p.rect(5,52,54,4,ZINC)
    return p


def paint(art):
    p=Sprite(512,512,TAR)
    for i,key in enumerate(NAMES):
        p.paste(design(key),64*(i%8),64*(i//8))
    p.png(art/"textures/block/power/iron_department.png")
