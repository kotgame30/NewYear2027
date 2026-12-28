"""Hand-lettered Russian workshop cards. Each panel has its own cropped UV island.
Artwork and the narrow Cyrillic capitals are drawn from scratch at native LED/paper size.
"""
from pixels import Sprite, shift, grain
from iron_alloy import DEST, cells, brand
from power_paint import lines, banana

# Seven rows, five punched pixels in each row, MSB first. Short punctuation
# and narrow letters are cropped horizontally. The paper is 64 pixels across.
LETTERS={
    'А':[14,17,17,31,17,17,17], 'Б':[31,16,16,30,17,17,30],
    'В':[30,17,17,30,17,17,30], 'Г':[31,16,16,16,16,16,16],
    'Д':[6,10,10,10,10,31,17], 'Е':[31,16,16,30,16,16,31],
    'Ё':[10,0,31,16,30,16,31], 'Ж':[21,21,21,14,21,21,21],
    'З':[14,17,1,6,1,17,14], 'И':[17,17,19,21,25,17,17],
    'Й':[10,4,17,19,21,25,17], 'К':[17,18,20,24,20,18,17],
    'Л':[7,9,9,9,9,9,17], 'М':[17,27,21,21,17,17,17],
    'Н':[17,17,17,31,17,17,17], 'О':[14,17,17,17,17,17,14],
    'П':[31,17,17,17,17,17,17], 'Р':[30,17,17,30,16,16,16],
    'С':[14,17,16,16,16,17,14], 'Т':[31,4,4,4,4,4,4],
    'У':[17,17,17,15,1,2,28], 'Ф':[4,14,21,21,21,14,4],
    'Х':[17,17,10,4,10,17,17], 'Ц':[18,18,18,18,18,31,1],
    'Ч':[17,17,17,15,1,1,1], 'Ш':[21,21,21,21,21,21,31],
    'Щ':[21,21,21,21,21,31,1], 'Ъ':[24,8,8,14,9,9,14],
    'Ы':[17,17,17,29,21,21,29], 'Ь':[16,16,16,30,17,17,30],
    'Э':[14,17,1,15,1,17,14], 'Ю':[18,21,21,29,21,21,18],
    'Я':[15,17,17,15,5,9,17], '0':[14,17,19,21,25,17,14],
    '1':[4,12,4,4,4,4,14], '2':[14,17,1,2,4,8,31],
    '3':[30,1,1,14,1,1,30], '4':[2,6,10,18,31,2,2],
    '5':[31,16,16,30,1,17,14], '6':[14,16,16,30,17,17,14],
    '7':[31,1,2,4,8,8,8], '8':[14,17,17,14,17,17,14],
    '9':[14,17,17,15,1,2,12], '!':[4,4,4,4,4,0,4],
    '?':[14,17,1,2,4,0,4], '.':[0,0,0,0,0,0,4],
    ',':[0,0,0,0,0,4,8], '-':[0,0,0,31,0,0,0],
    ' ':[0]*7, '/':[1,1,2,4,8,16,16], '+':[0,4,4,31,4,4,0],
}
INK=0x30293b
RED=0xae2f30
PAPER=0xf6e6bb
BLUE=0x315070
BULB=0x77edb7


def width(t):
    return sum(4 if c==' ' else 3 if c in '.,!' else 6 for c in t)-1


def text(p,line,y,col=INK,x=None):
    if x is None:x=(64-width(line))//2
    assert x>=1,(line,width(line))
    for ch in line:
        for i,row in enumerate(LETTERS[ch]):
            for j in range(5):
                if row & (16>>j):p.dot(x+j-(2 if ch in '.,!' else 0),y+i,col)
        x+=4 if ch==' ' else 3 if ch in '.,!' else 6


# A leading slash marks crossed-out drawings. A star is a new revision in red pencil.
NOTES={
    "company":("ИНДУСТРИИ","ФУФЕЛА"),
    "chief":("ГЕНИАЛЬНО","*ПО МОЕЙ","*ВЕРСИИ"),
    "planb":("/ПЛАН Б","*СГОРЕЛ."),
    "priority":("ЗАХВАТ","ОКРУГА","*ПОСЛЕ ЧАЯ"),
    "stool":("МОЙ СТУЛ.","*Я СТОЮ!"),
    "hands":("НЕ ЖАТЬ.","*ДАЖЕ МНЕ"),
    "oops":("ЗАБЫЛ","*КНОПКУ"),
    "cover":("КОЛПАК","*КОЛПАКА"),
    "sorry":("ПРОСТИ,","*СТЕНА."),
    "aim_later":("ПРИЦЕЛ","*НА ГЛАЗ"),
    "miss":("ПРОМАХ","*ПО ПЛАНУ"),
    "squall":("ЛЁД ЕСТЬ.","*ЧАЙ ГДЕ?"),
    "dummy":("БОЕВОЙ","/ОБРАЗЕЦ","*МАКЕТ"),
    "mag":("Я ЖЕ","*ЗАРЯЖАЛ!"),
    "water":("/СЛИВ","*ФОНТАН"),
    "pipe":("ТЕЧЁТ?","*ПОКА ДА"),
    "tap_again":("ОПЯТЬ","*НЕ ТОТ","КРАН"),
    "vapor":("ГАЗ","*БРАТУ","*НЕ ДАВАТЬ"),
    "reverse":("ОБРАТНО","*НЕ ДУТЬ!"),
    "filter":("ВЫДОХ","*ПЛАТНЫЙ"),
    "vacuum":("ТЯНЕТ!","*И МЕНЯ"),
    "reserve":("РЕЗЕРВ","*РЕЗЕРВА"),
    "charge":("ТОК ЕСТЬ","*СИЛ НЕТ"),
    "motor":("/ВЕЧНЫЙ","*ДО ОБЕДА"),
    "crank":("КРУЧУ","*СУДЬБОЙ"),
    "upgrade":("УЛУЧШИЛ.","*ЗАЧЕМ?"),
    "hours":("НЕ ГУДИТ?","*ПОГОДИ."),
    "mine":("НЕ ДЕНЬГИ","*ПЛАНЫ!"),
    "locknote":("ПЕРРИ,","*ТЫ ОПЯТЬ?"),
    "secretbox":("ТАЙНИК","*НЕ ПИСАТЬ"),
    "keyhere":("КЛЮЧ","*СЪЕЛ Я."),
    "hello":("КТО ТАМ?","*Я ЖЕ ЗНАЮ"),
    "desk":("ПЕРЕГОВОР","*С СОБОЙ"),
    "extra":("ВИНТ БЫЛ","*ЛИШНИМ."),
    "mirror":("ТОЛЬКО","*НЕ В","ЗЕРКАЛО!"),
    "radar":("ЛОВЛЮ","*ОСУЖДЕНИЕ"),
    "radio":("БРАТА НЕ","*ЛОВИТ. УФ"),
    "no_read":("СЮДА НЕ","*СМОТРЕТЬ"),
    "seen":("НУ ВОТ.","*ПОСМОТРЕЛ"),
    "true":("СДЕЛАНО!","*ПОЧТИ."),
    "gnome":("ОХРАНА.","*МОЛЧИТ."),
    "delayed":("/НА ВЧЕРА","*НА ПОТОМ"),
    "outside":("ВЕРХ ТУТ.","*ПРОВЕРЯЛ"),
    "wrong":("НЕ ЭТА!","*ВОТ ТА"),
    "self":("САМОУНИЧ-","ТОЖЕНИЕ","*ЭТИКЕТКИ"),
    "pointless":("НЕ НУЖНА.","*ЖАЛКО."),
}
ART="""moon_sheet switch_sheet scan_ok scan_idle watch_banana two_bites
       boss_tower duck_sheet confidence glacier stamp_blue porthole_ice
       orbit inspection factory_left factory_right paper_cloud objective""".split()
cells("notes",list(NOTES)+ART)


def note(key):
    h=len(NOTES[key])*10+7
    return key,(0,(32-h//2)/64,1,(32-h//2+h)/64)


def factory_name():
    # A single, continuous face crosses two neighbouring cells. Together the
    # two have the clearance to letter the full company name, even on one line.
    i=len(NOTES)+ART.index("factory_left")
    assert i%8<7 and ART[ART.index("factory_left")+1]=="factory_right"
    return "factory_left",(0,.246,3.95/1.95,.754)


def factory():
    p=Sprite(128,64,0x35314a)
    for y in range(18,46):
        for x in range(2,126):
            p.dot(x,y,shift(0x64dbac,grain(x,y)*.32+(29-y)*1.3))
    for y in (18,44):p.rect(2,y,124,2,0x377c7d)
    for x in (4,121):
        p.rect(x,22,3,6,0x3c2b57,1)
        p.rect(x,35,3,6,0x3c2b57,1)
    for line,y in (("ФУФЕЛШМЕРТЦ",22),("ПАКОСТИНКОРПОРЕЙТЕД",34)):
        text(p,line,y,0x34213e,(128-width(line))//2)
    p.rect(15,25,11,1,0x453359)
    p.rect(102,25,11,1,0x453359)
    return p


def card(k):
    company=k=="company"
    base=0x69d7ab if company else PAPER
    p=Sprite(64,64,base)
    for y in range(64):
        for x in range(64):
            p.dot(x,y,shift(base,grain(x,y)*.55-(5 if y%10==0 else 0)))
    rows=NOTES[k]
    h=len(rows)*10+7
    top=32-h//2
    if company:
        for j in (top,top+h-3):p.rect(0,j,64,3,0x443650)
    else:
        p.rect(0,top+h-2,64,2,0xd7b68d)
        p.rect(0,top+1,64,1,0xffffd6)
        for x in (2,60):p.rect(x,top+2,2,2,0x895b43)
    for i,line in enumerate(rows):
        y=top+5+i*10
        col=RED if line.startswith("*") else 0x442d5e if company else BLUE if i==0 else INK
        text(p,line.lstrip("*/"),y,col)
        if line.startswith("/"):
            n=width(line[1:])//2+2
            p.line(32-n,y+5,32+n,y+2,RED)
            p.line(34-n,y+5,31+n,y+3,RED)
    return p


def sketch(k):
    p=Sprite(64,64,PAPER)
    for i in range(4,64,6):
        p.rect(i,0,1,64,0xe6dcb6)
        p.rect(0,i,64,1,0xe6dcb6)
    p.rect(7,0,1,64,0xcb9286)
    if k in ("moon_sheet","orbit"):
        p.rect(0,0,64,64,0x263855)
        for x,y in ((7,19),(21,8),(53,24),(51,53),(41,43),(12,37),(34,57)):
            p.rect(x-1,y,3,1,0xf5ebbc)
            p.rect(x,y-1,1,3,0xf5ebbc)
        p.disk(43,18,13,0xe8edce)
        for x,y,r in ((36,19,3),(44,11,2),(47,22,4),(40,25,2)):p.disk(x,y,r,0xabb7bb)
        p.disk(7,61,22,0x6898bd)
        p.disk(11,51,6,0x82c485)
        p.disk(18,62,7,0x82c485)
        lines(p,[(44,32),(43,38),(33,44),(23,38)],0xffc72b,2)
        lines(p,[(22,44),(21,36),(29,36)],0xffc72b,2)
        if k=="moon_sheet":text(p,"ЛУНА",15,0xfbe9c3,5)
    elif k=="switch_sheet":
        for x,y,r in ((20,35,10),(39,42,8),(50,27,6)):
            for u,v in ((-r,0),(r,0),(0,-r),(0,r)):p.rect(x+u-2,y+v-2,5,5,BLUE)
            p.disk(x,y,r,BLUE);p.disk(x,y,r-2,PAPER);p.disk(x,y,3,BLUE)
        lines(p,[(13,25),(13,14),(45,14),(45,22)],RED,2)
        p.rect(23,8,9,6,RED)
        p.disk(39,12,6,0xffcb29);p.disk(39,12,3,0xfffbba)
        text(p,"ЗАЧЕМ?",55,RED)
    elif k in ("scan_ok","scan_idle"):
        p.rect(0,0,64,64,0x19313c)
        for y in range(4,64,6):p.rect(0,y,64,1,0x224650)
        # Workwear silhouette, cuff seam, belt loops and a slipping safety pin.
        for x in (15,32):
            p.rect(x,19,17,23,0x4470a4,3)
            p.rect(x+3,23,11,10,0x345381,2)
            p.rect(x+4,24,9,2,0x88aed9)
            p.rect(x+3,39,11,4,0x324777)
        p.rect(14,15,36,7,0x305180)
        for x in (17,30,44):p.rect(x,14,3,7,0x6799ba)
        p.rect(12,32,40,2,0x4ff8de)
        for x in (6,48):
            for y in (8,47):p.rect(x,y,10,2,BULB)
            for y in (8,40):p.rect(6 if x==6 else 56,y,2,9,BULB)
        if k=="scan_ok":lines(p,[(36,46),(43,53),(58,35)],0xc4ff56,4)
        else:text(p,"СТОЙ",53,BULB)
    elif k in ("watch_banana","two_bites"):
        p.disk(32,32,28,RED)
        p.disk(32,32,24,PAPER)
        banana(p,11,17,3)
        if k=="watch_banana":lines(p,[(10,10),(50,50)],RED,4)
        else:
            p.disk(34,24,6,PAPER)
            p.disk(40,22,5,PAPER)
            text(p,"КТО?",47,INK)
    elif k=="boss_tower":
        p.rect(2,2,60,60,0x9bccd5)
        for x,h in ((3,21),(11,28),(45,21),(54,31)):p.rect(x,62-h,7,h,0x8999a8)
        p.rect(19,13,24,49,0x736481)
        p.rect(19,15,9,44,0x8c86ae)
        p.disk(31,15,12,0x746e91)
        p.rect(17,15,28,7,0x58dca5)
        p.rect(19,26,10,6,0x9bccd5)
        p.rect(41,25,7,13,0x645375)
        lines(p,[(3,9),(12,18),(9,17),(12,18),(11,14)],RED,2)
    elif k=="duck_sheet":
        for x in (17,47):
            p.rect(x-10,23,20,24,0x287a7c)
            for dx in (-5,5):
                p.disk(x+dx,26,5,0xfcf3f4);p.disk(x+dx+1,26,2,INK)
            p.rect(x-7,31,19,5,0xff9f28,2)
        p.rect(34,20,26,3,INK);p.rect(39,11,16,10,0x804539,3)
        p.rect(38,17,18,3,INK)
        text(p,"?",9,RED,13);text(p,"?!",4,RED,50)
    elif k=="objective":
        from math import atan2,hypot,pi
        # A six-blade iris behind blue glass. The two opposed glints stay
        # separate at the lower mip levels of a wall-mounted camera.
        for y in range(64):
            for x in range(64):
                dx,dy=x-31.5,y-31.5
                r=hypot(dx,dy)
                a=(atan2(dy,dx)+pi)*3/pi
                if r>30:c=0x291e32
                elif r>26:c=0xe6a16b if dy<0 else 0x99624c
                elif r>23:c=0x382646
                elif r<10:c=0x0a122f
                else:
                    blade=(a+(r-10)*.043)%1
                    c=shift(0x424e90,(blade-.5)*68+dy*1.7)
                    if blade<.1:c=0x272552
                p.dot(x,y,c)
        p.rect(16,16,10,8,0xdafafa,2)
        p.rect(25,24,4,4,0xbce9ff)
        lines(p,[(48,37),(43,44),(36,48)],0xbe97ff,3)
        p.rect(39,42,4,3,0xffd5ec)
    elif k=="paper_cloud":
        p.rect(0,0,64,64,0xf6eccc)
        for x,y,r in ((13,24,7),(27,20,11),(42,17,14),(51,25,10)):
            p.disk(x,y,r,BLUE);p.disk(x,y,r-2,0xdfd5c6)
        for x in (12,23,37,48):
            lines(p,[(x,37),(x+3,33),(x+3,31),(x,28)],RED,2)
        text(p,"ПУК!",46,INK)
    elif k in ("glacier","porthole_ice"):
        p.rect(0,0,64,64,0x243b51)
        p.disk(32,32,31,0xb6d0d5)
        p.disk(32,32,28,0x3c5965)
        for y in range(8,56):
            for x in range(8,56):
                if (x-32)**2+(y-32)**2<24**2:
                    c=shift(0x235274,(y-16)*.85)
                    if x+y in range(36,40) or x+y in range(44,55):c=shift(c,36)
                    if k=="glacier":
                        peak=min(27+abs(x-35),34+abs(x-21),32+abs(x-46))
                        if y>peak:c=0xc6f5f3 if y<peak+3 else 0x688dad
                    p.dot(x,y,c)
        if k=="porthole_ice":
            p.disk(39,23,9,0xc0dfeb)
            for x,y,r in ((35,21,2),(40,25,3),(43,20,2)):p.disk(x,y,r,0x6f94b0)
            for x,y in ((19,26),(24,38),(46,36),(31,48)):
                p.rect(x-1,y,3,1,0xefffff);p.rect(x,y-1,1,3,0xefffff)
    elif k=="inspection":
        p.rect(0,0,64,64,0x43514c)
        for y in (1,60):p.rect(2,y,60,2,0xd1d2b1)
        text(p,"ОБХОД",9,0xffdb94)
        text(p,"06.30",23,0xe8e5cb)
        p.rect(8,35,48,1,0xb5b991)
        text(p,"ВАРЕЖКИ",40,0xffdb94)
        text(p,"СУШИТЬ",50,0xe8e5cb)
    elif k=="confidence":
        from math import radians,cos,sin
        p.disk(32,32,31,0x563a65)
        p.disk(32,32,28,0xffefb5)
        for i in range(-6,7):
            a=radians(i*13.8)
            for r in range(19 if i%2 else 16,26):
                p.rect(round(31+sin(a)*r),round(32-cos(a)*r),2,2,BLUE if i<3 else 0xbe5c22)
        text(p,"УМ",37,0x603957)
        text(p,"Я!",26,RED,44)
        p.disk(32,32,4,0x462439)
    elif k=="stamp_blue":
        p.rect(0,0,64,64,0x4b6784)
        brand(p,32,32,26,0x6a8baa,0x12263a)
    else:
        p.rect(12,9,41,43,BLUE,3)
        p.rect(15,12,35,37,PAPER,2)
        p.rect(20,18,24,17,0x749ea6,2)
        p.rect(18,27,28,4,0x33505c)
        p.rect(21,34,22,6,0x4e5e77)
        p.rect(28,39,8,5,INK)
    return p


def paint():
    result=Sprite(512,512,0x352e40)
    for i,key in enumerate(list(NOTES)+ART):
        if key=="factory_right":continue
        if key=="factory_left":
            result.paste(factory(),i%8*64,i//8*64)
            continue
        result.paste(card(key) if key in NOTES else sketch(key),i%8*64,i//8*64)
    result.png(DEST/"iron_notes.png")
