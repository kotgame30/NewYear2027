"""Leather, nickel rings and index slips for the mechanic's field book."""
from math import cos,sin,pi
from pixels import Sprite,grain,shift

HIDE,SKIN,SEAM,METAL=0x613B2D,0x985938,0xE2B574,0xAF8A52
LINEN,BOARD,TEAL=0x213836,0x112523,0x3B6961
PAGE,PEN=0xEBDAB0,0x704D35


def metal(p,x,y,w,h,tone=0xB89960):
    p.rect(x,y,w,h,0x463626)
    p.rect(x+1,y+1,w-2,h-2,shift(tone,-46))
    p.rect(x+1,y+1,w-3,h-3,shift(tone,34))
    p.rect(x+2,y+2,w-4,h-4,tone)


def stitch(p,x,y,w):
    for i in range(w):
        if i%5<3:p.dot(x+i,y,0x9F6844)


def binder(p):
    p.rect(0,0,256,126,0x271C18,4)
    p.rect(1,1,254,123,HIDE,3)
    p.rect(2,2,252,121,SKIN,2)
    p.rect(3,3,250,119,LINEN,2)
    for y in range(4,122):
        for x in range(5,251):
            if 31<y<98:continue
            k=((x//2+y)%3-1)*2+grain(x,y)%5-2
            p.dot(x,y,shift(LINEN,k))
    stitch(p,7,5,242);stitch(p,7,119,242)
    for x in (4,250):
        p.rect(x,8,2,109,BOARD)
        for y in range(12,115,5):p.rect(x, y,1,3,0x825538)
    # A loose block of sheets, clamped to a stiff leather backing.
    p.rect(4,29,248,73,0x463327)
    p.rect(5,30,246,71,0x976440)
    p.rect(5,31,245,69,0xB99566)
    p.rect(5,31,244,68,PAGE)
    p.rect(6,31,242,1,0xFFF2CF)
    p.rect(7,32,1,66,0xCAAF7E)
    p.rect(8,32,1,66,0xD5BB8D)
    p.rect(9,32,2,66,0xDFC79E)
    p.rect(11,32,1,66,0xF9EACA)
    p.rect(248,32,1,67,0xF3E4BE)
    p.rect(8,97,240,1,0xDEBD8C)
    for y in range(32,97):
        for x in range(12,247):
            c=grain(x,y)%5
            if c>=3:p.dot(x,y,shift(PAGE,c-1))
    # Brass book-corners.
    for left in (True,False):
        for top in (True,False):
            x=2 if left else 243
            y=2 if top else 112
            metal(p,x, y if top else y+7,11,4)
            metal(p,x if left else x+7,y,4,11)
            p.dot(x+(1 if left else 9),y+(1 if top else 9),0x6E4529)


def leaf(p,x,y,hot):
    c=0xFFEDBE if hot else 0xF7E5BC
    p.rect(x,y,96,48,0x9F804F,2)
    p.rect(x+1,y,94,47,0xBD9566,1)
    p.rect(x,y,95,46,c,2)
    p.rect(x+2,y+1,90,1,0xFFF6D6)
    p.rect(x+24,y+3,1,40,0xCCAD7D)
    p.rect(x+3,y+42,17,1,0xDFCAA4)
    for i in range(3):
        p.rect(x+7+i*5,y+4,2,1,PEN)
    p.rect(x+5,y+4,16,1,0xB28F5E)
    p.rect(x+5,y+3,16,1,0xB3BAB2)
    for j in range(6):
        p.rect(x+94-j,y+40+j,1+j,1,0xCAAA73)
        p.rect(x+94-j,y+40+j,1,1,0x8B6B42)
    p.rect(x+90,y+43,3,1,0xE9CD99)
    if hot:
        p.rect(x+1,y+2,1,40,0xC67037)
        p.rect(x+2,y+44,86,1,0xDD9C5C)


def tab(p,x,y,hot):
    base=0x3E6A60 if hot else 0x2F504C
    p.rect(x,y,64,20,0x0B1819,3)
    p.rect(x+1,y+1,62,18,0x8E663D,2)
    p.rect(x+1,y+1,62,16,0xF3BC69 if hot else 0x668278,2)
    p.rect(x+2,y+2,60,14,base,1)
    p.rect(x+3,y+2,58,1,shift(base,11))
    p.rect(x+5,y+17,54,1,0xAF8351)
    for a in (3,59):p.rect(x+a,y+5,1,8,shift(base,-12))


def badge(p,x,y,body):
    p.rect(x,y,22,22,0x674D35,3)
    p.rect(x+1,y+1,20,20,shift(body,-39),2)
    p.rect(x+2,y+2,18,18,body,1)
    p.rect(x+3,y+19,16,1,shift(body,19))
    for a,b in ((2,2),(19,2),(2,19),(19,19)):p.dot(x+a,y+b,0xA88754)


def ribbon(p,x,y,hot):
    p.rect(x,y+2,20,22,0x271B19,3)
    p.rect(x,y+1,20,22,0x6D3D24,3)
    p.rect(x+1,y+1,19,21,0xCB8947,2)
    p.rect(x+2,y+2,18,19,0x436F60 if hot else 0x1D423F,1)
    for i in range(3):
        metal(p,x+2+6*i,y+1,4,4,0xD6B47A)
    for i in range(2):
        a=x+3+i*7
        p.rect(a,y+8,8,10,0x9A663F,1)
        p.rect(a,y+7,8,10,0xF9E0AA if hot else 0xEFD5A2,1)
        p.rect(a+1,y+10,5,1,0xA77745);p.rect(a+1,y+12,4,1,0x946139)
        p.rect(a+1,y+14,5,1,0xB98956)
    p.rect(x+10,y+8,1,9,0xBD8B58)
    p.rect(x+12,y+6,2,5,0xB94131)
    for a in range(3,19,4):p.rect(x+a,y+19,2,1,0xA66F39)


def atlas():
    p=Sprite(256,256)
    binder(p)
    for i in (0,1):
        leaf(p,100*i,128,i==1)
        tab(p,0,179+22*i,i==1)
        ribbon(p,69+i*22,179,i==1)
    # Original side rings and eyelets.
    p.disk(79,213,4,0x9D7950)
    p.disk(79,213,3,0x4A3324)
    p.rect(69,211,12,5,0x291E1B,2)
    p.rect(70,211,10,4,0x94938B,1)
    p.rect(71,211,7,1,0xFBF0D8)
    p.rect(77,212,3,1,0xEAD5AD)
    p.rect(71,214,9,1,0x755B42)
    for i,c in enumerate((0xE5C996,0xF8DEA5,0xAECDB9)):
        badge(p,118+i*24,180,c)
    # A little steel rule, compass and gear tooled into the headband.
    ink=0xC49A61
    for i in range(9):
        a=2*pi*i/9
        p.rect(135+round(8*cos(a)),215+round(8*sin(a)),3,3,ink)
    for r,c in ((8,ink),(6,LINEN),(4,ink),(2,LINEN)):p.disk(136,216,r,c)
    p.line(146,223,155,210,ink);p.line(147,223,156,210,ink)
    p.line(155,210,161,223,ink);p.line(156,210,162,223,ink)
    p.rect(152,217,9,1,ink)
    p.disk(155,210,2,ink);p.dot(155,210,LINEN)
    metal(p,166,210,32,12,0xB78F5A)
    for i in range(10):p.rect(168+i*3,211,1,6 if i%3==0 else 3,0x55391D)
    # Indigo mat on the recipe sheet, imprinted with a pale measuring grid.
    p.rect(0,228,254,27,0x243735,2)
    p.rect(1,229,252,25,0x325156,1)
    for x in range(6,253,8):p.rect(x,230,1,23,0x3D5C60)
    for y in (233,241,249):p.rect(2,y,250,1,0x416264)
    for x in (3,249):
        for y in (231,251):p.dot(x,y,0xCAA569)
    return p
