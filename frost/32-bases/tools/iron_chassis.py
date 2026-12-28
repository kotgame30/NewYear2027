"""Mounting plates, cast corners and enamel prints made for real instruments.
A large power room shares this single sheet. The broad, cooler backplate is
kept visually quiet, the raised edges get the highlights and the wear.
"""
from math import sin, cos, pi
from iron_alloy import DEST, cells
from iron_captions import text
from pixels import Sprite, shift, mix, grain
from power_paint import banana, lines


# Face, edge, glaze, occlusion, warm accent, photovoltaic crystal, skyline.
COLOURS={
    "north":(0x54605a,0x353d40,0xc0bcad,0x17212a,0xbc8546,0x244962,0x8dcad8),
    "crew":(0xb2c8ce,0x4c6676,0xe3f1eb,0x223342,0xeca532,0x294980,0x91cfef),
    "lab":(0xdec8a5,0x624a72,0xffebb2,0x312944,0xb96c47,0x3c326b,0x61d7cd),
}
SURFACES="plane console rib lip corner bolt grille wrap panel plate sun vane pin foot".split()
SLOTS=[(s,k) for s in COLOURS for k in SURFACES]
SLOTS+=[(s,k) for s in COLOURS for k in ("memo","track","knurl")]
cells("chassis",[f"{s}_{k}" for s,k in SLOTS])


def cast(m,k):
    return m.choose("north_","crew_","lab_")+k


def grainfield(s,colour):
    # Thick forged plate, pressed sheet, and high-fired enamel have different
    # edge response. Avoid noisy borders turning into false status lights.
    p=Sprite(64,64,colour)
    for y in range(64):
        for x in range(64):
            d=min(x,y,63-x,63-y)
            edge=(13 if x<32 and y<62 or y<2 else -22) if d==0 else -8 if d==1 else 0
            if s=="north":
                w=grain(x//4,y//4)*.79+grain(x,y)*.48 - y*.13
            elif s=="crew":
                w=grain(x//8,y)*.48+grain(x,y)*.29+12*cos(pi*(y-19)/49)
            else:
                w=grain(x,y)*.28+11*cos(pi*(x+y-39)/71)
            p.dot(x,y,shift(colour,w+edge))
    return p


def slotted(p,x,y,r,colour,code=0):
    p.disk(x+1,y+1,r,0x1a232b)
    p.disk(x,y,r-1,colour,True)
    a=1 if code&1 else -1
    for i in range(-r+2,r-1):
        p.dot(x+i,y+a*i//2,0x253342)
        p.dot(x+i,y+a*i//2+1,0x526372)


def casting(s,k):
    skin,steel,glaze,ink,amber,cell,sky=COLOURS[s]
    p=grainfield(s,skin if k in ("plane","console","corner","bolt","foot") else steel)
    band=mix(steel,sky,.31)
    if k in ("plane","console"):
        # A visible edge return around a broad recessed well. The smaller
        # instrument version has a boxed-in, soft black felt strip inside.
        ring=0 if s=="north" else 7 if s=="crew" else 3
        p.plate(1,1,62,62,skin,ring,.61)
        p.rect(5,5,54,54,steel,max(0,ring-2))
        p.plate(7,7,50,50,band if k=="console" else mix(skin,steel,.24),max(0,ring-3),.45)
        if k=="console":
            p.rect(11,10,42,44,ink,2)
            for y in range(12,54,4):p.rect(13,y,38,1,shift(ink,9))
        if s=="north":
            for y in (5,56):p.rect(15,y,33,3,amber)
            for x in (4,56):p.plate(x,15,4,34,steel)
        if s=="crew":
            for y in (3,59):
                p.rect(14,y,36,2,glaze if y==3 else band)
                for x in range(16,54,7):p.screw(x,y,glaze)
        if s=="lab":
            for x in (4,56):
                p.plate(x,13,4,38,amber)
                for y in (18,44):p.plate(x-1,y,6,3,glaze)
            for x in (25,35):p.rect(x,6,4,4,amber,1)
        for x in (7,56):
            for y in (7,56):slotted(p,x,y,4,glaze,x+y)
    elif k in ("rib","lip"):
        # One continuous highlight on the metal extrusion. Rotating the
        # grain itself keeps the warm lower face below the bright upper lip.
        for y in range(64):
            for x in range(64):
                t,u=(x,y) if k=="rib" else (y,x)
                bevel=16*cos(pi*(t-12)/32)
                c=mix(steel,glaze,.18)
                if s=="crew":
                    c=mix(steel,skin,.68)
                    if t in range(13,20) or t in range(27,30):c=glaze
                    if t>=53:c=steel
                elif s=="north":
                    if t in range(9,53):c=skin
                    if t in (8,9,50,51):c=ink
                    if t in range(20,25) and 10<u<54:c=amber
                else:
                    if 5<=t<=54:c=amber
                    if 14<=t<=42:c=skin
                    if 21<=t<=24:c=glaze
                    if t>=52:c=ink
                p.dot(x,y,shift(c,bevel+grain(x,y)*.46))
        for u in (3,60):
            if k=="rib":p.rect(4,u,56,1,ink)
            else:p.rect(u,4,1,56,ink)
    elif k in ("bolt","corner","pin"):
        p.plate(1,1,62,62,steel,5)
        if k=="corner":
            p.plate(4,4,56,56,glaze if s=="crew" else amber,7)
            p.plate(8,8,48,48,skin,6)
            for x,y in ((16,16),(47,47)):slotted(p,x,y,6,glaze)
        if k=="bolt":
            p.disk(31,31,29,ink)
            p.disk(31,31,27,skin,True)
            if s=="north":
                p.plate(13,13,38,38,amber,8)
                p.plate(17,17,30,30,steel,6)
                p.rect(18,30,28,5,ink)
            elif s=="crew":slotted(p,31,31,19,glaze)
            else:
                p.disk(31,31,21,amber,True)
                p.disk(31,31,15,steel)
                for i in range(-10,11):
                    p.rect(30+i,30+i,4,4,ink)
                    p.rect(30-i,30+i,4,4,ink)
        if k=="pin":
            p.disk(31,31,29,ink)
            p.disk(31,31,25,glaze,True)
            p.disk(31,31,20,steel)
            for i in range(9):
                x,y=31+round(15*sin(i*2*pi/9)),31+round(15*cos(i*2*pi/9))
                p.disk(x,y,4,amber,True)
            p.disk(31,31,9,ink)
            p.disk(31,31,6,skin,True)
    elif k=="grille":
        p.plate(1,1,62,62,steel,4)
        p.rect(6,7,52,50,ink,2)
        for y in range(9,54,8 if s!="lab" else 10):
            p.plate(7,y,50,5,skin if s!="lab" else amber,1,.43)
            p.rect(10,y+4,44,2,shift(steel,-12))
        if s=="north":
            for x in (20,40):p.plate(x,6,5,51,steel,1)
        if s=="crew":
            p.plate(28,5,7,54,steel,2)
            p.rect(30,8,2,47,glaze)
        for x in (4,59):
            for y in (4,59):p.screw(x,y,glaze)
    elif k=="wrap":
        for i in range(5):
            y=2+12*i
            p.plate(1,y,62,10,amber if s!="crew" else skin,3)
            p.rect(6,y+2,43,2,mix(glaze,amber,.32))
            p.rect(7,y+7,51,2,mix(ink,amber,.41))
            if s=="lab":p.plate(23+i*3,y,4,10,glaze)
        if s=="north":
            for x in (10,44):p.plate(x,1,8,62,steel)
    elif k=="sun":
        # Separate bus fingers and facet lines. A soft sky reflection across
        # cells is interrupted by the etched isolation moat of every wafer.
        for i in range(3):
            for j in range(3):
                x,y=2+20*i,2+20*j
                for a in range(19):
                    for b in range(19):
                        if min(a,18-a)+min(b,18-b)<3:continue
                        c=mix(cell,sky,.09*(2-j)+.095*(i==0))
                        if b%5==1:c=mix(c,sky,.31)
                        if a in (4,14):c=mix(c,glaze,.4)
                        if (x+y+a+b-15)%58 in (0,1,9,10,11,12):c=shift(c,20)
                        p.dot(x+a,y+b,c)
                p.rect(x+8,y,2,19,sky)
    elif k=="panel":
        p.rect(2,2,60,60,ink,3)
        p.plate(4,4,56,56,steel,3)
        for y in (9,17,45,53):
            p.rect(11,y,42,2,band)
            for x in (12,49):p.screw(x,y,glaze)
        if s=="north":
            p.mountains(12,9,3,glaze)
            text(p,"СЕВЕР",34,glaze)
            p.rect(13,47,38,3,amber)
        elif s=="crew":
            # A moon in the sights of a small three-fin test rocket.
            p.disk(44,17,10,glaze)
            p.disk(40,13,3,band)
            p.disk(49,19,2,band)
            lines(p,[(17,45),(21,34),(33,29),(29,41),(17,45)],glaze,3)
            p.disk(25,36,3,sky)
            p.line(14,48,21,41,amber)
            p.line(11,45,17,40,amber)
            p.line(17,50,24,44,amber)
        else:
            lines(p,[(27,17),(27,27),(17,44),(47,44),(37,27),(37,17)],glaze,3)
            p.rect(23,15,18,4,glaze)
            for y in range(32,43):p.rect(26-(y-32)//2,y,13+(y-32),1,sky)
            for x,y in ((28,36),(32,30),(38,37),(34,22)):p.disk(x,y,2,ink)
            text(p,"?!",9,amber,42)
    elif k=="vane":
        p.plate(1,1,62,62,skin,3)
        p.rect(8,5,5,54,glaze)
        p.rect(50,5,6,54,steel)
        p.plate(13,7,38,48,mix(skin,glaze,.18),3)
        if s=="lab":
            for y in range(11,49,6):p.plate(17,y,30,4,amber,1)
        else:
            for x in (18,28,38):p.plate(x,12,6,39,steel,2)
        for y in (5,56):
            for x in (8,32,55):p.screw(x,y,glaze)
    elif k=="plate":
        p.plate(1,1,62,62,skin,2)
        if s=="north":
            p.rect(7,6,50,50,ink,3)
            for i in range(8):
                x,y=32+round(20*sin(i*pi/4)),31+round(20*cos(i*pi/4))
                p.rect(x-1,y-1,3,3,glaze)
            lines(p,[(32,10),(24,38),(32,32),(40,38),(32,10)],glaze,3)
            p.line(32,23,32,49,amber)
        if s=="crew":
            p.plate(5,5,54,54,steel,3)
            p.rect(8,8,48,48,glaze,3)
            banana(p,9,18,3)
            p.rect(12,42,42,2,ink)
            p.rect(12,46,24,2,ink)
            p.screw(31,8)
        if s=="lab":
            p.plate(4,4,56,56,amber,4)
            p.rect(7,7,50,50,skin,4)
            text(p,"ВЕРХ",14,ink)
            lines(p,[(31,25),(31,48),(22,39),(31,48),(41,39)],ink,3)
            p.line(12,12,50,52,0xa2393a)
            p.line(13,12,51,52,0xa2393a)
    elif k=="foot":
        p.plate(1,1,62,62,steel,4)
        for x in (5,49):p.plate(x,5,9,54,skin)
        for y in (7,45):
            p.plate(13,y,38,11,amber,2)
            for x in (18,44):slotted(p,x,y+5,4,glaze)
        p.plate(19,22,26,19,ink)
        for x in range(22,44,6):p.rect(x,24,3,15,steel)
    elif k=="memo":
        # A faded reference drawing on the cork behind the real sheets.
        # The holes left by the former drawing pins are just visible up close.
        base=dict(north=0x304244,crew=0x905739,lab=0x284469)[s]
        chalk=mix(base,glaze,.62)
        p.plate(2,2,60,60,base,1)
        for x,y in ((7,19),(11,6),(26,32),(30,14),(53,30),(19,49),(39,52)):
            p.rect(x,y+1,2,2,shift(base,24),1)
            p.dot(x,y,ink)
        if s=="north":
            # A silhouette cut in blackboard paint. Snow in the shadow of a ridge.
            for x in range(2,62):
                ridge=max(4,17-abs(x-10),27-abs(x-27),14-abs(x-47),21-abs(x-55))
                p.rect(x,62-ridge,1,ridge,mix(base,ink,.47))
                p.rect(x,62-ridge,1,2 if ridge<14 else 3,chalk)
            for x,h in ((5,8),(10,13),(43,7),(48,11),(56,16)):
                for j in range(h):p.rect(x-j//4,62-h+j,1+2*(j//4),1,ink)
            for x,y in ((9,25),(13,19),(44,12),(30,26)):
                p.rect(x-1,y,3,1,chalk)
                p.rect(x,y-1,1,3,chalk)
        elif s=="crew":
            # A chalk trajectory has been rubbed out and drawn a little higher.
            for x in range(8,50,4):
                p.rect(x,50-round(11*sin((x-8)/42*pi))-x//3,2,2,mix(base,chalk,.45))
                p.rect(x,45-round(19*sin((x-8)/42*pi))-x//3,2,2,chalk)
            p.disk(48,24,8,chalk)
            for x,y,r in ((45,22,3),(51,25,2),(47,29,1)):p.disk(x,y,r,base)
            banana(p,5,41,1)
            p.line(5,54,21,54,chalk)
            p.line(8,56,17,56,chalk)
        else:
            for i in range(4,61,6):
                p.rect(i,4,1,57,shift(base,14))
                p.rect(4,i,57,1,shift(base,14))
            # An earlier, inexplicably much smaller version of the same button.
            lines(p,[(13,21),(9,21),(9,29),(25,29),(25,21),(21,21)],chalk)
            lines(p,[(13,26),(13,15),(21,15),(21,26)],chalk)
            lines(p,[(29,18),(43,11),(53,11)],chalk)
            p.rect(29,17,3,3,chalk)
            text(p,"?!",13,chalk,41)
            lines(p,[(39,49),(47,41),(55,49),(47,57),(39,49)],chalk,2)
            p.rect(47,45,2,6,chalk)
            p.rect(47,52,2,2,chalk)
        for x in (4,59):
            for y in (4,59):p.screw(x,y,glaze)
    elif k=="track":
        p.plate(1,1,62,62,mix(steel,ink,.58),3)
        for x in (8,46):
            p.rect(x,4,10,56,ink,2)
            p.plate(x+3,7,4,50,band)
        for i in range(11):
            y=6+5*i
            length=9 if i%5==0 else 5
            for x in (19,45-length):p.rect(x,y,length,2,amber if i%5==0 else skin)
        for y in (4,54):p.plate(26,y,12,6,steel,2)
        p.rect(31,11,2,42,ink)
        for y in (5,57):
            for x in (5,58):p.screw(x,y,glaze)
    elif k=="knurl":
        p.plate(1,1,62,62,ink,4)
        for i in range(8):
            x=4+7*i
            p.plate(x,4,6,56,mix(ink,steel,.49),2)
            p.rect(x+1,9,4,5,band)
            p.rect(x+1,45,4,8,ink)
        for x in (3,58):p.plate(x,3,3,58,amber if s!="crew" else glaze)
        for y in (7,53):
            p.rect(11,y,42,2,shift(steel,12))
    return p


def paint():
    result=Sprite(512,512,0x27323b)
    for i,(s,k) in enumerate(SLOTS):
        result.paste(casting(s,k),i%8*64,i//8*64)
    result.png(DEST/"iron_chassis.png")


def rim(m,x,y,z,X,Y,e,d,*,cap=True):
    """Raised channel around a clear opening. z is the face of the frame,
    NOT the glass. The channels overlap behind four proud corner shoes."""
    b=m.box
    c=m.choose("rifle","steel","copper")
    for u in (x-e,X):
        b(u,y,z,u+e,Y,z+d,c,north=cast(m,"rib"))
    for v in (y-e,Y):
        b(x,v,z,X,v+e,z+d,c,north=cast(m,"lip"))
    if not cap:return
    for u in (x-e,X):
        for v in (y-e,Y):
            b(u-.057,v-.057,z-.11,u+e+.057,v+e+.057,z+d,c,north=cast(m,"corner"))


def bezel(m):
    """Backings of the desk instruments. Leave the key travel, paper slot,
    aperture, crest, status lamp and tuning scales clear at every angle."""
    b=m.part("body").box
    c=m.choose("rifle","steel","copper")
    if m.kind=="patrol":
        b(1.71,4.97,1.94,14.21,13.74,2.52,c,north=cast(m,"plane"))
        b(2.31,5.86,1.82,5.93,12.41,2.04,"rubber",north=cast(m,"console"))
        b(5.84,5.19,1.71,13.98,13.48,2.23,c,north=cast(m,"console"))
        rim(m,6.21,5.64,1.49,13.57,13.05,.41,.69)
        # A long shallow pencil trough below the buttons.
        b(2.42,5.34,1.28,5.67,5.74,2.12,c,north=cast(m,"lip"))
        b(2.88,5.74,1.36,5.42,5.98,1.71,m.choose("brass","hot","cyan"))
        b(2.68,5.79,1.41,2.88,5.93,1.62,"pale")
    elif m.kind=="viewer":
        b(1.48,4.75,1.42,14.52,13.96,2.53,c,north=cast(m,"console"))
        rim(m,2.13,5.19,1.03,13.87,13.32,.56,.81)
        if m.crew:
            for u in (1.07,14.33):
                b(u,6.73,.91,u+.6,11.63,2.84,"steel",north="clip")
        elif m.lab:
            for u in (1.23,14.39):
                b(u,5.64,.89,u+.38,12.88,2.81,"cyan",north="cold_edge")
        else:
            for u in (1.09,14.14):
                for v in (6.28,10.87):
                    b(u,v,.81,u+.77,v+1.24,2.84,"brass",north=cast(m,"bolt"))
    else:
        b(2.87,1.79,9.43,13.13,9.57,9.98,c,north=cast(m,"plane"))
        b(3.12,4.17,9.21,12.91,8.94,9.7,"rubber",north=cast(m,"console"))
        rim(m,3.01,4.05,9.08,13.02,9.03,.47,.74)
        b(2.91,1.36,9.02,13.09,1.97,10.08,c,north=cast(m,"lip"))
        b(8.81,2.08,9.19,12.67,3.51,9.64,c,north=cast(m,"grille"))


def shield(m):
    """Paired shoulders of the arming rack. Its working cage stays open."""
    b=m.part("body").box
    c=m.choose("rifle","steel","copper")
    for u in (1.19,12.39):
        b(u,12.06,2.03,u+2.42,14.61,4.49,c,north=cast(m,"plane"))
        b(u+.32,12.44,1.79,u+2.10,14.22,2.18,c,north=cast(m,"foot"))
        b(u-.14,14.6,2.01,u+2.56,14.98,6.21,c,north=cast(m,"lip"))
        if not m.crew:
            b(u,3.47,1.55,u+2.42,5.37,2.71,c,north=cast(m,"corner"))
    b(4.09,4.96,2.73,11.91,8.26,4.31,"rubber",north=cast(m,"console"))
    b(4.71,5.41,2.21,11.29,7.63,2.74,c,north=cast(m,"plane"))
    for u in (5.01,10.18):
        b(u,6.02,2.04,u+.84,6.86,2.49,c,north=cast(m,"bolt"))
    b(4.18,13.94,2.52,11.82,15.87,5.41,c,north=cast(m,"lip"))
