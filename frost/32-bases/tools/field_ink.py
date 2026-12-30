"""Original pixels for the portable line. Metals, insulators, engraved scales and labels.
Each 64 px island has its own edge treatment. Shared sheets are opaque so that model
assembly, the item renderer and distant inventory mip levels agree on their silhouettes.
"""
from functools import lru_cache
from math import cos,sin,radians,hypot,atan2,pi
from pixels import Sprite,grain,shift,mix
from iron_captions import LETTERS

PORTABLE={
    "iron":0x6d7f89, "alloy":0xaabdc1, "chrome":0xe1e4dc, "white":0xf3edcf,
    "gun":0x415462, "coal":0x283740, "rubber":0x262a30, "plain":0x49555a,
    "bronze":0xbd8045, "gold":0xeab961, "copper":0xe9884f, "cork":0x97633b,
    "red":0xc24332, "heat":0xf16437, "orange":0xf99138, "ochre":0xdb9d31,
    "lemon":0xffd865, "blue":0x366396, "azure":0x4c9fae, "teal":0x23867f,
    "mint":0x91cebc, "olive":0x778452, "pine":0x3c5a51, "cream":0xd9c699,
    "khaki":0xb69b69, "ink":0x132129, "amber":0xffad38, "aqua":0x64ecc9,
    "lit":0xafffee, "hot":0xfff088, "glass":0x287a8a, "night":0x1c3342,
    "ash":0xc0cbd0, "solder":0xbdb6b2, "low":0xff4a2d, "lilac":0x7967aa,
}
PATTERNS={
    "ribs":0x575e61, "band":0x394147, "grip":0x242e34, "blue_grip":0x235b79,
    "teal_grip":0x1e6e69, "knurl":0x869498, "brass_cut":0xce9852, "thread":0x8b806d,
    "hose":0x353d40, "wood":0xb27345, "red_grip":0xba392b, "vent":0x57747a,
    "perforate":0x47535d, "heatwall":0x74554c, "cloth":0x635340, "stitch":0x825c3f,
    "coil":0xd26b38, "filter":0xc7c8b7, "hazard":0xffba39, "mesh":0x30414d,
    "worn":0x719698, "chevron":0xd14424, "brush":0xbacaca, "checker":0x283039,
    "lattice":0x729090, "plate":0x415662, "tape":0x161e23, "tinned":0xc4c5c6,
}
DIALS=("screw","cross","nut","pivot","socket","port","ceramic","cog","seal","iris",
       "optic","valve","speaker","bulb","bulb_on","dim","meter","bearing","resonance",
       "selector","battery","relay","weld","weld_lit","amp","terminal","cap","supply",
       "pack_pos","pack_neg","mount","live","load","face_cup","filter_low","filter_good",
       "warning","polar_photo","quartz","chip","tip","snowstamp","contact","piston",
       "wound","pad","hatch","vacuum","treatment","frequency","blade","mask_back")
PRINTS=("krot","spool","tag","tool","rx","cell","kp","over","fault","repair","dial",
        "notch","junction","pitch","paddle","switch","bank","spring","date","flag","service",
        "reg","needle","dial_zero","tire","emblem","wax","gear","glassbar","heat_sink","needle_tip",
        "pcb","blank","reverse","round","seal1","seal2","seal3","seal4","ampoule",
        "resin","mist","frost","stamp","fibre","sieve","stamp_steel","true","loan","visits",
        "switchboard","map","roll","intake","leaks","press","mark","whip","case","shield","leather",
        "witness","bandage","numbered")
SKINS={"stock":"frostbases:item/field_stock","face":"frostbases:item/field_faces",
       "print":"frostbases:item/field_print",
       "particle":"frostbases:item/field_stock"}
MATERIALS=tuple(PORTABLE)+tuple(PATTERNS)
LABELS=DIALS+PRINTS
assert len(MATERIALS)==64 and len(DIALS)<=64 and len(PRINTS)<=64
assert len(set(MATERIALS+LABELS))==len(MATERIALS+LABELS)
INK=0x172733
CREAM=0xffefbf
RED=0xc83221
BONE=0xd6c495
TEAL=0x47e9bc
GOLD=0xe3aa50
SILVER=0xa9bbc0
TYPE=LETTERS|{"F":[31,16,16,30,16,16,16],"E":[31,16,16,30,16,16,31],
              "G":[15,16,16,23,17,17,15],":":[0,4,0,0,0,4,0],
              "×":[0,17,10,4,10,17,0],"=":[0,0,31,0,31,0,0]}


@lru_cache(None)
def uv(k):
    if k in MATERIALS:group,i="stock",MATERIALS.index(k)
    elif k in DIALS:group,i="face",DIALS.index(k)
    else:group,i="print",PRINTS.index(k)
    x,y=i%8*64,i//8*64
    return group,(x/32,y/32,(x+64)/32,(y+64)/32)


def glyph(p,word,x,y,w,h,ink,lean=0):
    """Punch a little condensed face. Repeated cells have true equal advance."""
    span=len(word)*6-1
    assert span<=w and h>=7,(word,w,h)
    for u in range(w):
        i,b=divmod((u*2+1)*span//(2*w),6)
        for v in range(h):
            row=TYPE[word[i]][min(6,(v*2+1)*7//(2*h))]
            if b<5 and row&(16>>b):p.dot(x+u+round(lean*(h-v-1)/(h-1)),y+v,ink)


def stock(k):
    c=(PORTABLE|PATTERNS)[k]
    p=Sprite(64,64,c)
    seed=MATERIALS.index(k)
    metal=k in ("iron","alloy","chrome","bronze","gold","copper","solder","gun","brush","tinned","coil")
    enamel=k in ("teal","mint","pine","blue","olive","azure","worn","ochre","red","cream","heat","orange")
    for y in range(64):
        v=(6,10,14,23,33,28,21,10,4,2,-6,-11,-13,-22,-28,-14)[y//4]
        for x in range(64):
            r=grain(x+seed,y*2)*.46+grain((x+seed)//3,(y+seed)//3)*.51
            if metal:d=v+grain(17,y)*.22+r
            elif enamel:d=v*.38+grain((x+seed)//2,y//2)*.66+r
            else:d=v*.41+r*.74
            if x<2 or y<2:d+=18 if metal else 12
            if x>61 or y>61:d-=20 if metal else 14
            if k in ("knurl","brass_cut","checker","cloth"):
                d+=8 if (x+y)%8<3 else -8
                if (y-x)%8==0:d+=8
            if k in ("grip","teal_grip","red_grip","blue_grip","hose","coil","tinned","band","thread","ribs","tape"):
                j=y+x//7 if k in ("tape","thread") else y
                v1=((18,26,10,2,-7,-13,-29,-10) if k in ("thread","coil","tinned") else (9,18,3,2,-1,-5,-16,-11))
                d+=v1[j%8]
            if k=="brush":d+=grain(x//8,y//2)*.8
            if k=="wood":d+=grain((x+round(1.7*sin(y/12)))//3,3)*1.8
            if k=="mesh":d+=-18 if (x%5 and y%5) else 6
            if k=="filter":d+=(24,14,7,0,-12,-25,-33,-17)[x%8]
            if k=="heatwall":d+=grain(x//4,y//6)+18*cos(x/6)
            if k=="lattice":d+=(-32 if x%9>1 and y%9>1 else 18)
            p.dot(x,y,shift(c,d))
    if enamel or k=="brush":
        for x,y,n in ((5+seed%9,60,8),(47,1,7),(49,3,3),(1,23,4)):
            p.rect(x,y,n,2,shift(c,-27))
            p.rect(x,y,n//2,1,mix(c,SILVER,.78))
    if k=="hazard":p.stripes(0,0,64,64,c,13)
    if k=="chevron":
        for y in range(64):
            for x in range(64):
                if (x+abs(y-32)//2)%24>13:p.dot(x,y,shift(CREAM,grain(x,y)))
    if k=="stitch":
        for y in range(4,64,9):
            for x in (4,58):p.rect(x,y,2,5,0xc0a276)
    if k=="vent":
        for y in range(6,62,11):
            p.rect(5,y+2,54,9,SILVER,2)
            p.rect(5,y,54,8,INK,2)
            p.rect(8,y+5,48,3,0x354549)
    if k in ("perforate","heatwall"):
        for i in range(5):
            for j in range(5):
                x,y=6+i*12+(j%2)*3,7+j*12
                p.disk(x+1,y+1,4,shift(c,20))
                p.disk(x,y,4,INK)
    if k=="plate":
        p.plate(2,2,60,60,0x425760,4)
        for x in (6,57):
            for y in (6,57):p.screw(x,y)
    return p


def rings(p,*spec):
    for r,c in spec:p.disk(31.5,31.5,r,c,True)


def point(angle,r,x=31.5,y=31.5,ratio=1):
    a=radians(angle)
    return round(x+r*sin(a)),round(y-r*cos(a)*ratio)


def arc(p,lo,hi,r,c,x=31.5,y=31.5,ratio=1):
    last=point(lo,r,x,y,ratio)
    for a in range(lo+1,hi+1):
        nextp=point(a,r,x,y,ratio)
        p.line(*last,*nextp,c)
        last=nextp


def meter(p):
    # This window is 7.56 x 5.04 model units. Its hand pivots 1/8 from the bottom.
    p.rect(0,0,64,64,0xf8edcc)
    p.rect(0,0,64,3,BONE)
    p.rect(0,59,64,5,0xe3d3b0)
    for r in (25,26):arc(p,-68,68,r,INK,32,56,1.5)
    for r in range(19,22):arc(p,40,68,r,RED,32,56,1.5)
    arc(p,-65,37,19,0x32776f,32,56,1.5)
    for i in range(26):
        a=-67.5+i*135/25
        c=INK if i<21 else RED
        p.line(*point(a,24 if i%5 else 20,32,56,1.5),*point(a,28,32,56,1.5),c)
    glyph(p,"0",2,23,5,7,INK)
    glyph(p,"100",16,6,17,7,INK)
    glyph(p,"250",46,12,17,7,RED)
    glyph(p,"FE/Т",20,34,23,9,INK)
    for x in (8,55):p.screw(x,51)


def scale(k):
    p=Sprite(64,64,INK)
    if k=="polar_photo":
        # A stock envelope illustration. The protected exposure is only ever shown in PrintScreen.
        p.plate(0,0,64,64,0x32506c)
        p.disk(48,13,8,0xffc15d)
        for x,y in ((5,8),(19,5),(12,23),(33,11),(42,3),(58,29)):p.rect(x,y,2,2,CREAM)
        for x,peak,w,col in ((13,16,24,0x80a7b6),(38,24,18,0x698498),(60,23,20,0x647e9c)):
            for i in range(-w,w+1):
                y=peak+abs(i)*2
                p.line(x+i,y,x+i,63,col)
                if y<peak+14:p.line(x+i,y,x+i,y+8-i%3,0xe3f4f3)
        for i in range(64):
            y=41+(i//7)%3*2
            p.rect(i,y,1,64-y,0xe4ddca)
        for x,y,h in ((5,43,20),(11,50,24),(58,50,30),(51,53,18)):
            for j in range(h):
                r=round((j%9)*.22+j*.1)
                p.rect(x-r,y-h+j,1+2*r,1,INK)
        p.rect(22,35,18,15,0x724436)
        p.rect(20,33,22,4,0xffe6c6)
        p.rect(26,41,4,5,0xffbd55)
        p.rect(34,41,4,5,0xffbd55)
        p.rect(22,25,3,11,0x543b32)
        return p
    if k=="warning":
        p.plate(1,1,62,62,INK)
        for j in range(49):
            r=round(j*.53)
            p.rect(32-r,6+j,r*2+1,1,GOLD)
            if 16<j<39:p.rect(40-r,6+j,r*2-15,1,INK)
        p.rect(30,26,5,12,CREAM)
        p.rect(30,41,5,5,CREAM)
        return p
    if k in ("quartz","chip","frequency"):
        col={"chip":0x26373e,"quartz":0xc1cfcd,"frequency":0x28484e}[k]
        ink=INK if k=="quartz" else CREAM
        p.plate(1,1,62,62,col,4)
        glyph(p,{"chip":"К155","quartz":"КВ-4","frequency":"КАНАЛ"}[k],8,17,48,15,ink)
        p.rect(10,38,43,2,ink)
        p.disk(9,53,3,ink)
        return p
    if k=="vacuum":
        p.plate(0,0,64,64,0x496a6d)
        for x in (11,45):p.rect(x,10,7,54,0x212f38)
        p.plate(15,8,34,40,0x523c3d,3)
        for j in range(4):p.rect(20,12+j*9,24,4,0xd78246)
        p.rect(23,48,5,16,GOLD)
        p.rect(36,48,5,16,GOLD)
        p.rect(4,4,4,41,0xb6dfd8)
        p.rect(10,5,18,3,0xd9e8d8)
        return p
    if k=="wound":
        rings(p,(32,INK),(29,0x8d4023),(27,0xd57239),(24,0x933419),(21,0xf78e4d),(18,0x793d30),
              (15,0xce7d39),(12,0x513a2c),(10,INK))
        return p
    if k in ("piston","contact","pad"):
        rings(p,(32,INK),(29,SILVER),(25,0x5d6e71),(20,INK),(18,GOLD),(12,INK),(9,SILVER))
        for a in range(0,360,90):p.disk(*point(45+a,24),3,INK)
        return p
    if k=="tip":
        p.plate(0,0,64,64,0xf0f0d9)
        for i in range(47):
            p.rect((17*i+2)%64,(i*i+3*i)%64,i%5+1,2,0xdedbc8)
        return p
    if k=="snowstamp":
        p.plate(0,0,64,64,0x196274)
        for a in range(0,360,60):
            for d in (-1,0,1):p.line(32+d,32,*point(a,24,32+d,32),CREAM)
            p.disk(*point(a,16,32,32),3.7,CREAM)
        return p
    if k in ("blade","mask_back","hatch","treatment"):
        p=stock("plate")
        for i in range(6):p.rect(12,13+i*7,40,3,INK)
        return p
    if k=="meter":
        meter(p)
        return p
    if k in ("resonance","battery"):
        rings(p,(32,0x3a4242),(30,SILVER),(28,0x1b2b31),(26,CREAM))
        for r in (20,21):arc(p,-113,113,r,INK)
        for i in range(25):
            a=-112.5+9.375*i
            p.line(*point(a,16 if i%2==0 else 20),*point(a,24),RED if not i or i==24 else INK)
        if k=="battery":
            glyph(p,"-",10,42,6,7,RED)
            glyph(p,"+",46,42,6,7,INK)
            glyph(p,"FE",26,45,11,7,INK)
        else:
            glyph(p,"0",9,44,5,7,INK)
            glyph(p,"12",43,44,11,7,RED)
        return p
    if k=="bearing":
        rings(p,(32,0x795b3b),(30,GOLD),(28,0x0e2c36))
        for r in (12,21,25):arc(p,0,360,r,0x39656b)
        for i in range(32):
            a=i*360/32
            p.line(*point(a,20 if i%4==0 else 24),*point(a,26),TEAL if i%4==0 else SILVER)
            if i%4==0:
                x,y=point(a,21)
                p.disk(x,y,2,CREAM if i else 0xff753d)
        for i in range(4):p.line(*point(i*90,14),32,32,0x6ba69c)
        for i in range(4):p.line(31,4+i,32+i,4+i,0xff815b)
        return p
    if k=="selector":
        rings(p,(32,0x424e51),(29,0x242d32),(27,0xd3c5a5))
        for i in range(20):
            a=-140+280*i/19
            p.line(*point(a,20),*point(a,25),INK if i<17 else RED)
        rings(p,(18,0x3d403b),(14,INK))
        return p
    if k in ("optic","iris"):
        rings(p,(32,0x233d48),(29,SILVER),(26,INK),(22,0x216d84),(20,0x1e535c),(16,0x12283d))
        for a,b,c in ((210,284,0x6fa5ae),(287,323,0xcaf4f5),(101,166,0x4e8c99)):
            for r in (17,18,19):arc(p,a,b,r,c)
        p.rect(21,17,11,7,0xb7e8ee,2)
        p.rect(16,26,4,6,0x8ce1e0,1)
        p.rect(38,42,6,3,0x56b5bc,1)
        return p
    if k=="cap":
        rings(p,(32,INK),(29,0x9664c7),(26,0xcc99ff),(20,0x824bae),(17,0x373350))
        p.rect(20,7,17,4,0xe8c5ff,1)
        return p
    if k in ("live","seal","relay","bulb","bulb_on","supply","dim","weld","weld_lit"):
        c={"live":TEAL,"seal":RED,"relay":GOLD,"bulb":0x603824,"bulb_on":0xff752e,
           "supply":0x6aa89c,"dim":0x35565a,"weld":0x8e543e,"weld_lit":0xffbd45}[k]
        rings(p,(32,0x31464c),(29,SILVER),(26,INK),(22,c),(17,shift(c,25)))
        p.rect(19,16,12,6,mix(c,0xffffff,.75),2)
        p.rect(15,24,4,5,mix(c,0xffffff,.55),1)
        return p
    if k in ("face_cup","filter_low","filter_good","speaker","valve"):
        c=0x909e95 if k in ("face_cup","speaker") else 0xff7732 if k=="filter_low" else 0x68edd9
        rings(p,(32,INK),(30,c),(24,0x263336))
        for i in range(12):
            x,y=point(i*30,20)
            p.disk(x,y,3.8,INK)
            p.line(*point(i*30+15,13),*point(i*30+15,26),SILVER)
        rings(p,(15,INK),(12,c),(7,0x2a4147))
        return p
    if k in ("pack_neg","pack_pos"):
        c=0xf15f3f if k=="pack_pos" else 0x1c323e
        rings(p,(32,c),(27,SILVER),(23,INK),(21,c))
        p.rect(18,28,28,7,CREAM)
        if k=="pack_pos":p.rect(28,18,7,28,CREAM)
        return p
    rings(p,(32,0x35424b),(29,INK),(26,0xa0b2b6),(21,SILVER))
    if k in ("screw","cross"):
        p.rect(15,28,34,8,INK,1)
        if k=="cross":p.rect(28,15,8,34,INK,1)
    if k in ("socket","port","amp","mount","ceramic","terminal","load"):
        rings(p,(19,INK),(15,0x72482a),(12,GOLD),(9,INK if k!="amp" else TEAL))
    if k in ("nut","pivot","cog"):
        rings(p,(22,INK),(19,GOLD if k=="pivot" else SILVER),(11,INK),(8,0x657980))
        if k=="cog":
            for i in range(12):p.disk(*point(i*30,22),4,0x485862)
    return p


TAG={
    "krot":("КРОТ","МБ-6",0x344c57,CREAM),"spool":("ПОС 61","ОЛОВО",0xf4deb1,RED),
    "tag":("СМЕНА","14",0x455b53,CREAM),"tool":("Ц-25","СССР",0x372f2a,CREAM),
    "rx":("АЗИМУТ","ПР-2",0x395349,CREAM),"cell":("БП-4","ЗАРЯД",0x444a42,CREAM),
    "kp":("РЗ-12","РЕЗОНАНС",0x664029,CREAM),"over":("ВЕРХ","ПУСК",RED,CREAM),
    "fault":("ОТК","81",0xe6d6aa,0x434656),"repair":("ПАЙКА","ЭП-40",0x194446,CREAM),
    "dial":("ШКАЛА","1-4",INK,CREAM),"notch":("ШАГ","12",0xe3c996,INK),
    "junction":("МОСТ","2А",0x503d46,CREAM),"pitch":("ТОЧНО","0",0x495343,CREAM),
    "paddle":("КЛИН","РК-6",0x512d25,CREAM),"switch":("СЕТЬ","ЦЕПЬ",0x34434b,CREAM),
    "bank":("ЗАПАС","FE",0x533822,CREAM),"spring":("Ч-12","ХОД",0x664932,CREAM),
    "date":("31 ДЕК","СМЕНА 2",0xf4dfad,0x375681),"flag":("МЕЛ","НИИ",0x247e7d,CREAM),
    "service":("РЕЗЕРВ","17",0xddd2af,INK),"reg":("А-17","НИИ",0x384750,CREAM),
    "sieve":("Ф-4","ВПУСК",0x215350,CREAM),"stamp_steel":("ОТК","СССР",0xc7d1cd,INK),
    "true":("ХОЗЯИН","ПОЛИГОН",0x296653,CREAM),"loan":("УЧЕНИЕ","ПОЛИГОН",0x9d3e2d,CREAM),
    "visits":("ВИЗИТ","1 РАЗ",RED,CREAM),"press":("СЛЕД","ПОЛЕ 2",0xdfcd9c,INK),
    "mark":("МАЯК","М-6",0x19464e,CREAM),"whip":("ДАЛЬ","А-4",0x314252,CREAM),
    "numbered":("ПЛОМБА","04 71",0xe7d2a8,0x793535),
    "case":("ВСТАВКА","К-8",0x682620,CREAM),"shield":("ЗАЩИТА","ПМ-4",0x303f40,CREAM),
}


def printed(k):
    p=Sprite(64,64,INK)
    if k=="spool":
        p.plate(0,0,64,64,RED)
        p.disk(31.5,31.5,29,CREAM)
        arc(p,0,360,27,RED)
        glyph(p,"ПОС",17,10,30,10,RED)
        glyph(p,"61",24,43,16,10,RED)
        p.disk(31.5,31.5,10,INK)
    elif k=="witness":
        p.plate(0,0,64,64,0x822f29)
        rings(p,(31,0xb94736),(29,0xd3583e),(27,0x89251e),(26,0xcc563b),
              (20,0xa53a32),(18,0x862825),(16,0xa5412c))
        for a in range(0,360,15):
            x,y=point(a,23)
            p.disk(x+1,y+1,1.23,0x85352c)
            p.disk(x,y,1.23,0xffaf68)
        for a in range(0,360,90):
            for r in range(1,16):
                x,y=point(a,r)
                p.disk(x+1,y+2,1.15+(16-r)*.19,0x771b11)
                p.disk(x,y,1.12+(16-r)*.186,0xf19262)
        for i in range(5):p.rect(11+i,8-i,8,2,0xf29367)
    elif k=="bandage":
        p.plate(0,0,64,64,0xe5cf9f)
        for i in range(0,64,8):
            p.rect(i,6,6,4,0xa5533c)
            p.rect(i,53,6,4,0x7d3524)
        for i in range(0,64,5):p.rect(i,32,1,1,0x553321)
        for x in (4,59):p.rect(x,16,2,31,0xb38456)
    elif k in TAG:
        word,serial,base,ink=TAG[k]
        p.plate(1,1,62,62,base,3,.6)
        p.rect(6,35,52,2,ink)
        glyph(p,word,7,9,50,21,ink)
        glyph(p,serial,8,43,48,13,ink)
        for x in (4,59):
            for y in (4,59):p.screw(x,y)
    elif k in ("needle","dial_zero","needle_tip"):
        p.rect(0,0,64,64,RED if k=="needle" else CREAM)
        p.rect(2,1,60,8,CREAM if k=="needle" else RED)
    elif k in ("tire","glassbar","heat_sink","intake"):
        c=0x78959b if k=="glassbar" else 0x4e5e62
        p.rect(0,0,64,64,c)
        for x in range(3,62,8):
            p.rect(x,4,6,56,INK,2)
            p.rect(x+1,6,3,44,0x34484b)
            if k=="glassbar":p.rect(x+1,12,3,32,0x34565d)
    elif k in ("pcb","blank","reverse","switchboard"):
        c={"pcb":0x1e715c,"blank":0xe2c89d,"reverse":0x396a65,"switchboard":0x34597a}[k]
        p.plate(0,0,64,64,c)
        for x in (5,58):
            for y in (5,58):
                p.disk(x,y,3.8,GOLD)
                p.disk(x,y,2,INK)
        trace=0xab6d42 if k=="blank" else 0xcfbc72 if k=="reverse" else 0x76bd95
        for i in range(6):
            x=9+i*8
            y=13+(i%3)*5
            for d in (0,1):
                p.line(x+d,7,x+d,y,trace)
                p.line(x+d,y,x+d+5,y+5,trace)
                p.line(x+d+5,y+5,x+d+5,46-i%2*4,trace)
                p.line(x+d+5,46-i%2*4,x+d-1,52-i%2*4,trace)
            for v in (9,48):
                p.disk(x,v,2.4,GOLD)
                p.dot(x,v,INK)
    elif k in ("seal1","seal2","seal3","seal4"):
        i=int(k[-1])-1
        c=(0x73787b,0x327766,0x323d49,0x703765)[i]
        p.plate(0,0,64,64,CREAM)
        p.rect(2,2,60,21,c)
        glyph(p,("БЛАНК","НИИ МОРОЗ","G","ИНДУСТРИИ")[i],5,6,54,12,CREAM)
        if i==2:
            p.rect(20,3,24,17,c)
            p.rect(3,4,58,17,c)
            glyph(p,"G",23,5,17,14,GOLD)
        glyph(p,("ПРОПУСК","ПРОПУСК","ДОПУСК","ТОЛЬКО Я")[i],6,28,52,10,INK)
        p.rect(5,44,40,2,c)
        for j in range(14):
            x=6+j*3
            p.rect(x,49,1+j%2,9,INK)
        p.disk(53,50,9,c)
        p.disk(53,50,6,CREAM)
        p.disk(53,50,4,c)
    elif k in ("resin","mist","frost","ampoule"):
        c={"resin":0xdc7d27,"mist":0xc1dbce,"frost":0x3996b2,"ampoule":0xafbb70}[k]
        p.plate(0,0,64,64,c)
        p.rect(4,4,5,50,mix(c,0xffffff,.5))
        p.rect(10,6,2,28,mix(c,0xffffff,.6))
        p.disk(34,28,19,INK)
        if k=="resin":
            p.disk(34,34,10,GOLD)
            for i in range(18):p.rect(34-i//2,13+i,1+i,1,GOLD)
            p.rect(28,32,3,5,CREAM)
        elif k=="mist":
            for y in (21,28,35):
                p.rect(21+y%5,y,23,4,CREAM,1)
        else:
            for a in range(0,360,60):
                for d in (-1,0,1,2):p.line(34+d,28,*point(a,15,34+d,28),CREAM)
                p.disk(*point(a,10,34,28),3.25,CREAM)
        if k=="mist":glyph(p,"ДЫМ",19,49,26,10,INK)
        else:glyph(p,{"resin":"СМОЛА","frost":"ИНЕЙ","ampoule":"ЗАПАС"}[k],15,50,40,10,INK)
    elif k in ("stamp","wax","map"):
        p.plate(0,0,64,64,0xe6d3ad)
        for r in range(5,26,4):arc(p,-80+r,180+r,round(r*.92),0x6f4a35)
        for r in range(9,26,4):arc(p,159,260,r,0x6f4a35)
        p.rect(7,56,48,2,RED)
        p.screw(7,7)
    elif k=="gear":
        rings(p,(32,0x804222),(30,GOLD),(27,0xd99047),(26,0xbc6c2b),(21,0xc17b35),(18,0x945327))
        for i in range(4):
            x,y=point(i*90+45,20)
            p.disk(x,y,6,0x834725)
            p.disk(x,y,4.6,0x422c21)
            p.rect(x-2,y+3,5,1,CREAM)
    elif k in ("emblem","round"):
        rings(p,(32,INK),(28,GOLD),(25,0x813520),(18,INK),(16,CREAM),(10,RED))
        for i in range(8):p.disk(*point(i*45,22),2,SILVER)
    elif k in ("fibre","roll","leaks","leather"):
        p=stock("stitch" if k=="leather" else "filter")
    else:raise KeyError(k)
    return p


def paint(root):
    for key,bank,fn in (("stock",MATERIALS,stock),("face",DIALS,scale),("print",PRINTS,printed)):
        atlas=Sprite(512,512,INK)
        for i,k in enumerate(bank):atlas.paste(fn(k),(i%8)*64,(i//8)*64)
        atlas.png(root/"textures"/(SKINS[key].split(":")[1]+".png"))
