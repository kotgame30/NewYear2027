"""Paint FrostBases' physical panels at their native GUI pixel pitch.

Only pixel primitives are used. No fonts, borrowed textures or screenshots.
Run "python -B tools/dials_art.py" from the module. Pass --out DIR for a
detached preview or a single fixture name for one group of plates.
"""
import argparse
from math import cos, sin, pi
from pathlib import Path
from pixels import Sprite, mix, shift, grain
import dials_prints
import dials_folio

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "resources/assets/frostbases/textures/gui/dials"
NAMES = ("standard", "despicable", "phineas")
# Powder enamel, metal trim, punched silk, Bakelite, chrome anchor, copper.
BODY = (0x637968, 0x455361, 0x63416C)
PALE = (0xCBC2A3, 0xA9BEC6, 0xCCA181)
DECK = (0x263336, 0x202935, 0x332638)
CAP = (0x404645, 0x3B4D61, 0x684D70)
BRIGHT = (0xE2A448, 0xF9BF3A, 0x5DD2B7)
METAL = (0x998356, 0x879AA8, 0xAF7045)
DARK, GUM, BLACK, CHALK = 0x141A1A, 0x242729, 0x090D0F, 0xE7E1C9


def box(p,x,y,w,h,c,cut=0):
    p.rect(x,y,w,h,c,cut)


def lines(p,points,c):
    for (x,y),(u,v) in zip(points,points[1:]):
        p.line(x,y,u,v,c)


def edge(p,x,y,w,h,c,cut=1):
    """Folded lip above a die-cut opening."""
    p.rect(x,y,w,h,DARK,cut)
    p.rect(x+1,y+1,w-2,h-2,shift(c,-35),max(0,cut-1))
    p.rect(x+1,y+1,w-3,h-3,shift(c,36),max(0,cut-1))
    p.rect(x+2,y+2,w-4,h-4,c,max(0,cut-1))


def brow(p,x,y,w,h,c,cut=2):
    p.rect(x,y,w,h,shift(c,52),cut)
    p.rect(x,y,w-1,h-1,BLACK,cut)
    p.rect(x+1,y+1,w-3,h-3,shift(c,-7),max(0,cut-1))
    p.rect(x+2,y+2,w-5,h-5,c,max(0,cut-2))
    p.rect(x+3,y+3,w-7,1,shift(c,6))


def screw(p,x,y,c,a=1):
    p.disk(x,y+1,2.7,DARK)
    p.disk(x,y,2.55,BLACK)
    p.disk(x,y,1.95,c,True)
    p.line(x-1,y-a,x+1,y+a,DARK)


def bolt(p,x,y,c):
    p.rect(x-2,y-2,5,6,0x101419,1)
    p.rect(x-2,y-2,5,5,c,1)
    p.rect(x-1,y-2,3,1,shift(c,65))
    p.rect(x-1,y+2,3,1,shift(c,-47))
    p.disk(x,y,1.25,BLACK)


def clip(p,x,y,w,h,c,side=0):
    # Radial banding of polished steel or copper on a cylindrical handle.
    stops=(.28,.6,1.28,1.06,.84,.72,.44,.55,.69,.32)
    p.rect(x,y,w,h,BLACK,1)
    for i in range(1,(h if side else w)-1):
        cf=stops[int((i-1)*len(stops)/((h if side else w)-2))]
        cc=mix(c,0xFFFFFF,(cf-1)*2) if cf>1 else mix(BLACK,c,cf)
        if side:p.rect(x+1,y+i,w-2,1,cc)
        else:p.rect(x+i,y+1,1,h-2,cc)


def window(p,x,y,w,h,c):
    """Recessed smoked glass, with reflected light restricted to the rim."""
    brow(p,x,y,w,h,c,3)
    p.rect(x+4,y+2,w-10,1,shift(c,30))
    p.rect(x+2,y+5,1,h-10,shift(c,14))
    for j in range(4):
        p.line(x+3,y+7+j,x+7+j,y+3,shift(c,9-j))


def lamp(p,x,y,r,c,on=True):
    p.disk(x,y+1,r+1.15,0x576261)
    p.disk(x,y,r+1,BLACK)
    p.disk(x,y,r,mix(0x000000,c,.68) if on else 0x4C504E)
    p.disk(x,y-.5,r-.8,c if on else 0x31383C,True)
    p.rect(x-1,y-1,2,1,mix(c,0xFFFFFF,.74) if on else 0x787F80)


def thread(p,x,y,w,h,c):
    for v in range(y+2,y+h-3,4):
        p.rect(x,v-1,w,4,DARK,1)
        p.rect(x+1,v+2,w-2,1,shift(c,-32))
        p.rect(x+2,v,w-4,1,shift(c,41))
        p.rect(x+2,v+1,w-4,1,c)


def gills(p,x,y,w,h,c):
    for v in range(y,y+h-2,5):
        p.rect(x,v,w,4,shift(c,26),1)
        p.rect(x,v,w,3,BLACK,1)
        p.rect(x+2,v+2,w-3,1,shift(c,-50))


def cord(p,points,c):
    for n in range(1,len(points)):
        x,y=points[n-1]
        a,b=points[n]
        length=max(abs(a-x),abs(b-y),1)
        for t in range(length+1):
            u,v=round(x+(a-x)*t/length),round(y+(b-y)*t/length)
            p.disk(u,v,2,BLACK)
            p.disk(u,v,1.42,c)
            p.dot(u-1,v-1,shift(c,62))


def stamp(p,x,y,i):
    """Housing marks. Enamel mountain, lens reticle and eccentric worm gear."""
    if i==0:
        edge(p,x,y,23,15,0x273432,2)
        lines(p,[(x+4,y+10),(x+8,y+5),(x+12,y+10),(x+14,y+8),(x+15,y+9),(x+19,y+3)],CHALK)
        p.rect(x+16,y+3,4,1,CHALK)
        p.rect(x+19,y+3,1,4,CHALK)
        p.rect(x+14,y+11,2,1,BRIGHT[i])
    elif i==1:
        p.rect(x,y+2,23,11,0x0F1622,3)
        p.disk(x+11,y+7,7.4,BLACK)
        p.disk(x+11,y+7,6.6,0xCBD9DA,True)
        p.disk(x+11,y+7,5.1,0x252A35)
        p.disk(x+11,y+7,3.8,BRIGHT[i],True)
        p.disk(x+11,y+7,2.6,0x1C2130)
        p.rect(x+11,y+6,5,2,BRIGHT[i])
        p.rect(x+10,y+3,3,1,CHALK)
    else:
        p.rect(x+1,y+2,21,11,0x251A2C,2)
        for n in range(8):
            a=n*pi/4
            p.rect(x+8+round(5*cos(a)),y+6+round(5*sin(a)),3,3,BRIGHT[i])
        p.disk(x+9,y+7,5,BRIGHT[i])
        p.disk(x+9,y+7,3.2,0x362341)
        p.line(x+9,y+7,x+17,y+2,CHALK)
        p.disk(x+17,y+2,1.3,0xE88155)
        p.rect(x+15,y+10,5,1,0xDA986B)


def shell(p,i,band=10,profile=0):
    """Three unrelated chassis. A wall meter, a pressure case, a converted coil rack."""
    w,h=p.w,p.h
    r=band
    c,m,u=BODY[i],METAL[i],PALE[i]
    if i==0:
        # Folded army-green shell under a screw-on cream bridge.
        p.rect(0,1,w,h-1,BLACK,5)
        p.plate(1,1,w-2,h-3,shift(c,-14),4)
        p.plate(3,0,w-6,h-5,c,4)
        p.plate(r-2,4,w-2*r+4,h-12,mix(c,DECK[i],.64),3)
        for x in (2,w-r+1):
            p.plate(x,8,r-3,h-18,c,2)
            for y in (10,h-14):
                screw(p,x+(r-4)//2,y,m,1 if x==2 else -1)
            gills(p,x+1,23,r-5,25 if profile%2 else 35,c)
            gills(p,x+1,h-54,r-5,30,c)
            for j in range(3):
                y=h//2-9+j*9
                p.rect(x+1,y,r-5,4,shift(c,-22),1)
                p.line(x+2,y+1,x+r-6,y+1,shift(c,29))
            for j in (65,h-64):
                p.rect(x+1,j,r-5,2,shift(c,18))
                p.rect(x+2,j+1,r-6,1,shift(c,-37))
        for x in (17,w-55):
            p.rect(x,h-5,38,4,0x1B2525,1)
            p.rect(x+4,h-5,30,1,0x747C69)
        for x in (30,w-76):
            p.line(x,2,x+45,2,shift(c,21))
        for x in range(w//2-23,w//2+24,4):
            p.rect(x,h-6,2,3,0x2F4039)
            p.dot(x,h-4,0x8B937F)
    elif i==1:
        # Rounded chrome end hoops; dark pressure shell and raised latches.
        p.rect(1,0,w-2,h,BLACK,13)
        p.plate(2,1,w-4,h-3,0x8396A4,12)
        p.plate(4,3,w-8,h-7,0x27323D,10)
        p.plate(r-2,5,w-2*r+4,h-12,0x344354,6)
        for x in (2,w-r):
            clip(p,x,20,r-2,h-41,0xAABCC3)
            for y in (24,h-33):
                edge(p,x-1,y,r,10,0x4F6273)
                bolt(p,x+(r-2)//2,y+5,0xCDDADE)
            for y in (h//3,h*2//3):
                clip(p,x-1,y-3,r,7,0xE79920,1)
            for j in range(6):
                p.rect(x+1,h//2-13+j*5,r-4,4,BLACK,1)
                p.rect(x+1,h//2-13+j*5,r-5,1,0xA6B0B5)
        for y in (2,h-8):
            clip(p,18,y,w-36,6,0xCBDADA,1)
            for x in (25,w-39):
                p.plate(x,y-1,14,7,0x485569,1)
                screw(p,x+6,y+2,0xAFB6B7)
        p.stripes(w//2-18,h-7,36,3,0xF5B640,5)
    else:
        # The lid used to be a transformer. One of the shoes is still bolted to it.
        p.rect(2,1,w-3,h-1,BLACK,4)
        p.plate(3,2,w-5,h-5,c,4)
        p.plate(7,1,w-16,h-9,0x514057,6)
        p.plate(r,5,w-2*r,h-11,0x422C4B,3)
        p.plate(4,0,63,7,0x996E4A,2)
        for x in (9,60):screw(p,x,3,0xDBAD72)
        p.rect(2,22,r-4,h-44,0x131016)
        clip(p,2,25,r-4,h-49,0xC47738)
        thread(p,0,28,r,h//3,0xAC633A)
        thread(p,0,h//2+17,r,h//3,0xAC633A)
        for y in (20,h//2+9,h-26):
            clip(p,0,y,r+2,7,0xB49B78,1)
        x=w-r+2
        clip(p,x,20,r-3,h-43,0x5AC4A7)
        p.rect(x+2,30,1,h-60,0xBAF7D7)
        for y in (14,48,h-61,h-31):
            clip(p,x-2,y,r,9,0xB18863,1)
        for y in (h-13,8):
            screw(p,w-10,y,0xC9AB83,-1)
        for x in (18,w-46):
            p.plate(x,h-7,27,6,0x312936,2)
        p.stripes(w-91,3,40,4,0xD6B859,5)
        p.plate(68,h-6,52,5,0xAB784B,1)
        p.rect(70,h-6,48,1,0xDCA868)
        p.rect(134,h-6,18,3,0x14191C)
        p.rect(136,h-6,13,2,0x57AF94)
    # Dark backing, at a constant depth but a different cut on each machine.
    brow(p,r,7,w-2*r,h-14,DECK[i],(3,6,2)[i])
    return p


def rail(p,i,x,y,w,h=25):
    """Name bridge plus the factory badge."""
    edge(p,x,y,w,h,PALE[i] if i==0 else BODY[i],(2,5,3)[i])
    window(p,x+27,y+2,w-30,h-4,mix(DECK[i],BLACK,.26))
    stamp(p,x+3,y+(h-15)//2,i)


def paper(p,x,y,w,h,c=0xE3D4AE,rule=0):
    p.rect(x+1,y+2,w,h,0x131516,2)
    p.rect(x,y,w,h,0xBAA477,1)
    p.rect(x+1,y+1,w-2,h-2,c)
    p.rect(x+1,y+1,w-3,1,shift(c,18))
    p.rect(x+1,y+2,1,h-4,shift(c,9))
    for j in range(y+8,y+h-5,8):
        p.rect(x,j,2,3,0x4A4940,1)
    if rule:
        for j in range(y+rule,y+h-3,rule):p.rect(x+6,j,w-10,1,shift(c,-18))
    for j in range(6):
        p.rect(x+w-j-1,y+h-1-j,j+1,1,0xB8A87F)
        p.dot(x+w-j-1,y+h-1-j,0xFFF2CD)


def knob(p,x,y,r,i,dark=True):
    """Serrated phenolic or knurled brushed-metal selector."""
    c=METAL[i] if i else 0x806444
    p.disk(x,y+1,r+.5,BLACK)
    p.disk(x,y,r,shift(c,20),True)
    p.disk(x,y,r-1,0x151A21)
    for k in range(12):
        a=k*pi/6
        p.dot(round(x+(r-1.6)*sin(a)),round(y+(r-1.6)*cos(a)),shift(c,39))
    p.disk(x,y,r-2,0x353837 if dark else c,True)
    p.disk(x,y,r-3,0x212628 if dark else shift(c,-23))


def scale(p,x,y,w,h,i,small):
    """Swept meter scale. The pivot itself is a live Java overlay."""
    b=(0xD6CAAA,0xD8DEE0,0xDFC79E)[i]
    ink=0x323532
    if small:
        r,cx,cy=9,x+12,y+12
        p.disk(cx,cy+1,11.8,BLACK)
        p.disk(cx,cy,11.8,METAL[i],True)
        p.disk(cx,cy,10.45,DARK)
        p.disk(cx,cy,9.3,b)
    else:
        edge(p,x,y,w,h,METAL[i],(3,7,2)[i])
        p.rect(x+2,y+2,w-4,h-4,BLACK,2)
        p.rect(x+3,y+3,w-6,h-6,b,2)
        r,cx,cy=h-10,x+w//2,y+h-5
        p.rect(x+5,y+3,w-10,1,shift(b,-24))
        for q in (x+5,x+w-7):p.screw(q,y+h-6)
    count=10 if small else 20
    for j in range(count+1):
        a=(j/count-.5)*pi*.78
        tip=r-1
        stem=tip-(2 if j%5==0 else 1 if not small else 0)
        p.line(round(cx+sin(a)*tip),round(cy-cos(a)*tip),
               round(cx+sin(a)*stem),round(cy-cos(a)*stem),
               0xA6432E if j>=count*.8 else ink)
    if small:
        p.rect(cx-2,cy+5,5,1,shift(b,-65))
        p.dot(cx-1,cy+4,ink)
        p.rect(cx-6,cy+1,2,1,ink)
        p.rect(cx+5,cy+1,2,1,0x98442B)
    else:
        for j in range(-10,11):
            a=pi*.37*j/10
            px,py=round(cx+sin(a)*(r-5)),round(cy-cos(a)*(r-5))
            p.dot(px,py,shift(b,-78))
        p.rect(cx-11,cy-3,23,1,shift(b,-45))
    p.disk(cx,cy,1.8,DARK)


def key(p,y,i,state):
    """Three-slice raised cap. 64 x 24, neutral/hover/off/detent/danger/pressed."""
    w,h=64,24
    hot=state in (1,5,7)
    enabled=state!=2
    detent=state in (3,7)
    alert=state in (4,5)
    cut=(2,6,3)[i]
    c=CAP[i]
    if detent:c=(0x435D48,0x2F5160,0x30544F)[i]
    if alert:c=(0x7D3B33,0x6E3436,0x84334A)[i]
    c=shift(c,16 if hot else 0)
    if not enabled:c=mix(DECK[i],0x292D30,.7)
    rim=(0x90927B,0xA3B1B6,0xAE8462)[i]
    if hot:rim=BRIGHT[i] if not alert else 0xF1855C
    if detent:rim=0x85BE8B
    if not enabled:rim=mix(rim,DECK[i],.7)
    t=(1 if enabled else 3)+(2 if state==6 else 0)
    p.rect(0,y,w,h,BLACK,cut)
    p.rect(1,y+1,w-2,h-2,0x1C2225,cut)
    p.rect(1,y+t+1,w-2,h-t-3,shift(c,-27),cut-1)
    p.rect(1,y+t,w-2,h-5,rim,cut-1)
    p.rect(2,y+t+1,w-4,h-7,c,cut-1)
    p.rect(3,y+t+1,w-6,1,shift(c,27 if enabled else 7))
    p.rect(3,y+t+2,w-6,1,shift(c,8))
    p.rect(3,y+t+16,w-6,1,shift(c,-19))
    p.rect(6,y+t+17,w-12,1,shift(c,-11))
    if hot:p.rect(6,y+t,w-12,1,mix(rim,CHALK,.52))
    if i==0:
        for side in (3,60):
            p.rect(side,y+t+5,1,9,shift(c,-29))
            p.rect(side+1,y+t+5,1,9,shift(c,18))
        for x in range(6,60,3):
            p.rect(x,y+20,1,2,0x1C2425)
    elif i==1:
        for a,b in ((2,5),(61,58)):
            p.rect(a,y+t+6,1,8,shift(c,24))
            p.rect(b,y+t+17,2,1,shift(c,-45))
        for x in (4,57):
            p.rect(x,y+t+3,2,1,shift(c,34))
            p.rect(x-1,y+t+4,2,1,shift(c,34))
        p.rect(10,y+20,44,2,0x151F29)
    else:
        p.rect(2,y+t+5,2,9,shift(rim,-21))
        p.rect(3,y+t+5,1,7,shift(rim,17))
        p.rect(59,y+t+13,3,3,shift(c,-32),1)
        p.dot(60,y+t+14,rim)
        p.rect(6,y+20,51,2,shift(c,-34))
    if detent:
        p.rect(6,y+18,5,2,0xD1F8A8)
        p.rect(53,y+18,5,2,0xD1F8A8)


def wheel(p,x,y,i):
    a=METAL[i]
    p.disk(x,y,25,BLACK)
    p.disk(x,y,24,a,True)
    p.disk(x,y,22,0x263031)
    p.disk(x,y,17,BLACK)
    for j in range(36):
        phi=j*pi/18
        radii=(17,21 if j%3==0 else 19)
        v=[(round(x+r*sin(phi)),round(y-r*cos(phi))) for r in radii]
        lines(p,v,CHALK if j%3==0 else 0x868773)
    knob(p,x,y,15,i)
    p.rect(x-1,y-12,3,6,BRIGHT[i])
    p.rect(x,y-12,1,6,CHALK)
    bolt(p,x,y,a)


def widgets(i):
    p=Sprite(256,256)
    for j in range(8):key(p,24*j,i,j)
    # Number keys have a porcelain face in a round collar. The lug and
    # the guide rods share the footprint of the 35 x 23 switch seat.
    for j in range(3):
        x,y=220,2+j*25
        edge(p,x,y+1,35,21,shift(DECK[i],12),3)
        for side in (4,30):screw(p,x+side,y+11,METAL[i],1)
        body=(0xDACCA9,0xF5C353,0x82C9BD)[i] if j!=2 else 0x5C6262
        p.disk(x+17,y+11,11,0x101419)
        p.disk(x+17,y+11,10,shift(METAL[i],18) if j==0 else BRIGHT[i] if j==1 else 0x323838)
        p.disk(x+17,y+11,9,0x2F292A)
        p.disk(x+17,y+10,8,shift(body,-26))
        p.disk(x+17,y+9,7.6,shift(body,15 if j==1 else 0))
        p.rect(x+14,y+3,7,1,shift(body,31))
        p.rect(x+14,y+16,7,1,shift(body,-10))
    for j,c in enumerate((0x535A59,0x9FE889,0xF2B447,0xEB6547,0x69D0C6,0xD8A5E8)):
        lamp(p,76+10*j,4,3,c,j!=0)
    for j in range(2):
        x=72+26*j
        y=12
        # A two-position paddle in a captive spring seat.
        edge(p,x+2,y,18,21,METAL[i],3)
        p.rect(x+4,y+2,14,17,BLACK,3)
        p.rect(x+6,y+(13 if j else 3),10,5,0x79BF83 if j else 0x504843,1)
        p.rect(x+8,y+5,6,11,0x707975)
        clip(p,x+7,y+3,8,15,0xD7D6BD)
        cap=0xD2B789 if i==0 else BRIGHT[i]
        p.plate(x+3,y+(2 if j else 10),16,9,shift(cap,-15) if not j else cap,2)
        for t in (5,8,11,14):p.rect(x+t,y+(5 if j else 13),1,4,shift(cap,-53))
        x=72+j*38
        y=37
        edge(p,x,y,36,15,0x5C686C,3)
        p.rect(x+2,y+2,32,11,0x204836 if j else 0x4D2B26,3)
        px=x+(19 if j else 3)
        clip(p,px,y+1,14,13,PALE[i])
        p.rect(px+6,y+4,2,7,0xB35135 if not j else 0xD6F4A8)
    for n in range(3):knob(p,81+n*21,64,8,i,n!=1)
    wheel(p,190,30,i)
    scale(p,72,80,24,24,i,True)
    scale(p,100,80,48,30,i,False)
    scale(p,151,80,63,33,i,False)
    x,y=218,79
    edge(p,x,y,35,35,shift(METAL[i],-26),3)
    p.disk(x+17,y+17,16.3,0x1C1F23)
    p.disk(x+17,y+17,14.4,shift(DECK[i],20),True)
    for a,b in ((4,4),(30,30),(4,30),(30,4)):p.screw(x+a,y+b)
    for j in range(2):
        y=118+j*14
        brow(p,72,y,160,11,0x1E282A if not j else 0x181A21,1)
        p.rect(75,y+2,154,1,0x667779 if not j else 0x51474D)
        p.rect(75,y+8,154,1,0x4A4944)
    for j in range(2):
        x,y=73+j*13,149
        bc=0x21262A if not j else 0x632D29
        brow(p,x,y,12,16,bc,1)
        p.rect(x+1,y+3,10,9,shift(bc,19))
        p.rect(x+2,y+3,8,1,shift(bc,27))
        p.rect(x+2,y+7,8,1,shift(bc,1))
        p.rect(x+2,y+13,8,1,shift(bc,-8))
    for j in range(4):
        x,y=101+21*j,149
        p.rect(x,y,20,20,[0x192225,0x202B29,0x763B29,0x173E37][j],2)
        p.rect(x+1,y+1,18,18,[0x606966,0xBBC376,0xECB867,0x7DC2A4][j],1)
        p.rect(x+1,y+1,17,17,[0x0F151D,0x42553E,0x633520,0x13403A][j],1)
        p.rect(x+2,y+2,16,16,[0x253035,0x415344,0x734324,0x254A49][j])
        p.rect(x+2,y+2,16,1,0x13181B if j==0 else CHALK)
    # Soldering iron on a carriage. Tip at (x+3, y+14).
    x,y=189,150
    for k in range(-2,3):
        p.line(x+3,y+14+k//2,x+10,y+7+k//2,0x8B6B42 if k>0 else 0xE2C49D)
    for k in range(6):
        p.line(x+8+k,y+6,x+14+k,y,shift(0x9D5838,[6,37,8,-7,-24,-42][k]))
    p.line(x+8,y+4,x+14,y+10,BLACK)
    p.line(x+8,y+3,x+14,y+9,0xD3B372)
    p.dot(x+3,y+14,0xEAA44C)
    # Printed warning leaves and wiring plans.
    paper(p,0,192,254,62,0xE7D7B3)
    for x in (3,247):
        p.rect(x,197,2,48,0xB59A66)
        p.rect(x,200,1,43,0xDAC493)
    for x in (11,225):clip(p,x,192,15,5,0xA48C6B,1)
    return p


def socket_tray(p,x,y,i,gap=4):
    edge(p,x-5,y-5,170,80+gap,mix(BODY[i],0x758289,.45),3)
    p.rect(x-2,y-2,164,74+gap,0x151B1C,1)
    for row in range(4):
        for col in range(9):
            u,v=x+18*col,y+18*row+(gap if row==3 else 0)
            p.rect(u-1,v-1,18,18,shift(PALE[i],-49))
            p.rect(u-1,v-1,17,17,0x101419)
            p.rect(u,v,16,16,shift(DECK[i],5))
            p.rect(u+1,v+1,14,1,shift(DECK[i],-2))
    p.rect(x,y+53,160,gap,shift(BODY[i],-16))
    for k in range(3):p.rect(x+75+k*4,y+54,2,gap-2,DARK)


def cabinet(i):
    p=shell(Sprite(312,222),i,13,1)
    # Copper brackets and an independent window for the operator badge.
    edge(p,13,6,286,29,PALE[i] if i==0 else BODY[i],3)
    window(p,16,9,26,23,DECK[i])
    window(p,43,9,157,23,0x1B2529)
    edge(p,201,9,73,23,mix(CAP[i],BLACK,.43),2)
    for x in (202,273):p.line(x,14,x,27,shift(METAL[i],32))
    brow(p,275,9,22,23,DECK[i])
    # Cartridge border is present with the safe, survey and register pages.
    p.plate(13,34,286,148,shift(BODY[i],-17),3)
    brow(p,15,36,282,145,DECK[i])
    for y in (41,171):
        for x in (8,304):screw(p,x,y,PALE[i],-1)
    edge(p,13,181,286,33,BODY[i],2)
    window(p,16,183,22,29,DECK[i])
    brow(p,39,182,258,31,shift(DECK[i],-8))
    return p


def access(i):
    p=shell(Sprite(280,218),i,11,0)
    rail(p,i,11,6,258,26)
    p.plate(11,33,258,141,shift(BODY[i],-20),4)
    brow(p,15,35,250,138,DECK[i],3)
    for x in (18,260):
        for y in (42,164):p.screw(x,y,PALE[i])
        p.rect(x,62,1,80,shift(BODY[i],5))
        p.rect(x+1,62,1,80,shift(BODY[i],-25))
    window(p,13,176,254,33,shift(DECK[i],-6))
    return p


def power(i,engine=False):
    p=shell(Sprite(264,220 if engine else 176),i,13,1)
    rail(p,i,13,6,238,29)
    brow(p,158,9,65,23,0x12171A,3)
    brow(p,224,9,23,23,0x15171A,3)
    if not engine:
        window(p,14,36,236,90,shift(DECK[i],-8))
        edge(p,14,127,236,35,shift(BODY[i],-7),3)
        brow(p,17,130,230,30,mix(DECK[i],DARK,.3),2)
        return p
    # Fuel hatch, inspection light, regulator and two independent instruments.
    window(p,14,36,236,79,mix(DECK[i],DARK,.28))
    edge(p,17,55,28,26,METAL[i],4)
    p.rect(20,58,22,20,BLACK,3)
    p.rect(22,59,18,18,shift(DECK[i],-14))
    for x in (18,42):
        for y in (60,74):p.screw(x,y,PALE[i])
    clip(p,18,82,26,4,0xB99257,1)
    for x in (28,234):
        p.plate(x-14,126,30,85,mix(BODY[i],0x707D79,.38),3)
    scale(p,17,130,24,24,i,True)
    scale(p,223,130,24,24,i,True)
    socket_tray(p,52,131,i,5)
    gills(p,20,160,18,43,BODY[i])
    gills(p,226,160,18,43,BODY[i])
    if i==1:
        for x in (21,227):p.stripes(x,202,16,3,BRIGHT[i])
    if i==2:
        for x in (19,225):
            thread(p,x,157,18,33,0xB5784A)
            clip(p,x+2,190,14,8,0x4AB897,1)
    brow(p,18,115,142,10,shift(DECK[i],-7),2)
    return p


def probe(i):
    """The timing challenge occupies a glass delay line with a captive needle."""
    p=shell(Sprite(280,218),i,13)
    # Portable leather end caps. The older rack is split by a new timing insert.
    c=(0x777B62,0x505D6B,0x7C5268)[i]
    p.plate(14,9,252,199,c,7 if i==1 else 4)
    edge(p,20,15,240,186,PALE[i] if i==0 else shift(c,-16),4)
    brow(p,24,22,232,44,DECK[i])
    window(p,22,129,236,67,shift(DECK[i],-6))
    for x in (18,261):
        for y in (19,196):screw(p,x,y,METAL[i])
    for x in (32,225):gills(p,x,29,22,10,DECK[i])
    cord(p,[(17,92),(17,146),(24,153),(46,153),(53,161),(65,161)],0xA13F2B)
    cord(p,[(262,99),(262,133),(252,155),(238,155),(230,163),(214,163)],0xAE834B if i!=2 else 0x4E9993)
    for x in (39,239):
        p.disk(x,161,10,0x10151A)
        p.disk(x,161,8.5,METAL[i],True)
        p.disk(x,161,6,0x181A21)
        p.disk(x,161,4.7,0xA7462C if x<140 else 0x86724D,True)
        screw(p,x,161,CHALK,-1)
    # Graticule is printed on the back of the cover. The target and needle
    # are drawn separately from the received server position.
    edge(p,26,67,228,64,METAL[i],(3,8,5)[i])
    p.rect(29,70,222,58,BLACK,4)
    face=(0x15312F,0x172D3B,0x241C37)[i]
    p.rect(31,72,218,54,face,4)
    for y in range(75,125):
        for x in range(35,245):
            r=abs((x-140)/106)**5+abs((y-100)/25)**4
            p.dot(x,y,shift(face,7-int(8*r)+int(grain(x,y)*.15)))
    for y in range(80,125,10):
        p.rect(36,y,207,1,shift(face,22))
    for n in range(51):
        x=40+4*n
        strong=n%5==0
        if strong:p.rect(x,75,1,49,shift(face,35))
        c=shift((0x94BDA6,0x87B2CD,0xAF96BF)[i],-10 if strong else -38)
        d=6 if n%25==0 else 4 if strong else 2
        p.rect(x,76,1,d,c);p.rect(x,124-d,1,d,c)
        if strong:p.rect(x-1,99,3,2,shift(c,-27))
    p.rect(41,73,191,1,shift(face,47))
    p.rect(35,77,1,43,shift(face,30))
    for d in (0,1,5):p.line(36+d,86,46+d,76,shift(face,43))
    return p


def contact_print():
    p=Sprite(278,199)
    paper(p,0,0,277,197,0xF2E5C5)
    p.rect(8,8,262,150,0xAE9C80)
    p.rect(9,9,260,148,0x24292B)
    for x in (5,271):
        for y in range(12,154,8):
            p.rect(x,y,2,4,0xB09B76,1)
            p.rect(x,y,1,3,0x82775E)
    for x in range(11,267,5):p.rect(x,161,3,1,0xB19F7D)
    p.rect(11,167,4,25,0x235852)
    for j in (0,2):
        ink=0x9E3F31 if j==0 else 0xBE7353
        w=110-2*j
        p.rect(157+j,166+j,w,26-2*j,ink,1)
        p.rect(158+j,167+j,w-2,24-2*j,0xF2E5C5,1)
    # Red corner crop marks and a real perforation, no baked date or image.
    for x,s in ((11,1),(266,-1)):
        for y,t in ((11,1),(154,-1)):
            p.line(x-4*s,y,x-4*s,y+6*t,0x772E24)
            p.line(x,y-4*t,x+6*s,y-4*t,0x772E24)
    return p


def station(i,kind):
    p=shell(Sprite(282,206),i,9,1)
    edge(p,9,6,264,24,PALE[i] if i==0 else shift(BODY[i],21),3)
    window(p,12,8,258,20,shift(DECK[i],-9))
    edge(p,9,31,264,160,mix(BODY[i],DECK[i],.44),2)
    brow(p,11,32,260,156,DECK[i],2)
    # The indicator pocket above the controls changes with the actual device.
    if kind=='deck':
        for x in (24,257):
            for y in (41,178):screw(p,x,y,METAL[i],1)
        for y in (40,180):
            p.rect(39,y,204,1,shift(DECK[i],12))
            p.rect(39,y+1,204,1,shift(DECK[i],-16))
    elif kind=='viewer':
        edge(p,10,31,201,116,METAL[i],4)
        window(p,12,33,197,112,0x081516)
        for t in (38,71,104,137):
            for x in (10,208):p.screw(x,t,PALE[i])
    elif kind=='seal':
        for y in (34,130):
            p.stripes(17,y,248,5,0xD8973F,7)
        for x in (9,267):
            clip(p,x,39,6,87,0xB65A3F)
    elif kind=='notes':
        p.plate(12,34,258,103,0x7D5B42,2,2)
        for x in (19,261):
            bolt(p,x,40,0xD1BA80)
            bolt(p,x,130,0xD1BA80)
    elif kind=='tank':
        edge(p,12,33,258,66,METAL[i],4)
        window(p,15,36,252,60,0x17292D)
        clip(p,19,40,28,52,0xB1BDC0)
        p.rect(21,42,24,48,0x0B1C22,2)
    else:
        window(p,13,33,256,31,shift(DECK[i],-14))
        edge(p,13,66,256,70,mix(BODY[i],METAL[i],.43),3)
        for x in (12,267):
            for y in (72,128):p.screw(x,y,PALE[i])
    return p


def bench(i,name):
    p=shell(Sprite(244,208),i,7,0)
    window(p,8,5,228,18,shift(DECK[i],-9))
    for x in (12,230):p.screw(x,13,PALE[i])
    edge(p,7,23,230,90,shift(BODY[i],-22),3)
    brow(p,9,24,226,87,DECK[i],2)
    socket_tray(p,41,121,i)
    # Mounts on either side of the player's satchel.
    for x in (8,210):
        edge(p,x,115,26,84,mix(BODY[i],METAL[i],.15),3)
        brow(p,x+2,118,22,77,shift(DECK[i],-5))
    if name=='receiver':
        p.rect(8,117,25,78,DARK,2)
        for j in range(4):
            p.rect(11,120+18*j,18,18,shift(PALE[i],-31))
            p.rect(12,121+18*j,16,16,DECK[i])
        clip(p,212,119,21,54,0xCCC3A8)
        p.rect(214,122,17,48,0x212B2A,2)
        p.rect(215,178,18,18,shift(PALE[i],-31))
        p.rect(216,179,16,16,DECK[i])
        return p
    if name=='solder':
        for j in (0,1,2,3):
            x=21+28*j if j<3 else 202
            edge(p,x-4,50,24,24,(0x746745 if j<3 else 0x9B773E),3)
            p.rect(x-1,53,18,18,BLACK)
            p.rect(x,54,16,16,0x252A2D)
            p.screw(x+7,49)
        # Exposed copper traces and insulated tips.
        for x in (40,68):
            p.rect(x,61,6,2,0xC18A43)
        brow(p,100,49,95,27,0x272C2A)
        p.rect(106,55,81,1,0x8B6B42)
        for x in range(107,185,10):
            p.disk(x,59,2,0xB48345)
            p.disk(x,59,1,0x352A23)
            p.line(x,57,x+2,55,0xA57640)
        window(p,10,77,224,15,0x161F22)
        p.rect(13,123,16,64,0x261E19)
        p.rect(14,130,14,3,0xC9AB72)
        thread(p,13,134,16,39,0xB36231)
        p.rect(14,174,14,3,0xCCA569)
        for y in (125,148,171):
            clip(p,213,y,19,16,0xB6BBBA)
            p.rect(215,y+3,15,10,0x1B2124)
    elif name=='charge':
        edge(p,13,31,39,52,shift(BODY[i],23),5)
        for j in range(4):
            x=19+j*8
            clip(p,x,37,5,39,0xD29B55)
        brow(p,21,43,24,24,0x151F23)
        p.rect(25,47,16,16,0x2D3844)
        for x in (12,214):
            clip(p,x,127,18,58,0x838388)
            p.rect(x+2,132,14,46,BLACK)
            for y in (123,181):clip(p,x,y,18,7,METAL[i],1)
        window(p,10,86,224,20,0x19282A)
    elif name=='press':
        window(p,11,25,222,32,0x1E1F22)
        p.stripes(13,85,23,22,0xD9AA3E,5)
        p.stripes(208,85,23,22,0xD9AA3E,5)
        for x in (12,214):
            for y in range(123,191,9):
                p.plate(x,y,18,7,0x748786,1)
                p.line(x+3,y,x+12,y+5,0xD9DAC7)
    elif name in ('fill','magazine'):
        if name=='fill':
            window(p,10,49,224,21,0x151F23)
        else:
            window(p,11,26,222,36,0x192225)
            window(p,11,63,222,20,0x1B272B)
        for x in (11,213):
            if name=='fill':
                clip(p,x,123,20,67,0xCED2AC)
                p.rect(x+2,127,16,58,0x0C1C1F,2)
            else:
                for j in range(4):
                    y=123+17*j
                    p.rect(x+1,y,18,15,0x171C1D,3)
                    clip(p,x+2,y,16,14,METAL[i],1)
    else:
        for x in (12,214):
            cord(p,[(x+6,172),(x+6,158),(x+3,149),(x+3,133)],0xA96033)
            for y in (126,149,173):
                edge(p,x,y,18,14,BODY[i],3)
                screw(p,x+8,y+7,0xD8BD8D,-1)
    return p


def catalog():
    yield "contact",contact_print
    yield "schemes",dials_prints.sheet
    yield "folio",dials_folio.atlas
    for i,series in enumerate(NAMES):
        for name,make in (("face",cabinet),("lock",access),("probe",probe),("parts",widgets)):
            yield f"{name}_{series}",lambda make=make,i=i:make(i)
        for engine in (True,False):
            name="engine" if engine else "power"
            yield f"{name}_{series}",lambda engine=engine,i=i:power(i,engine)
        for name in ("station","deck","viewer","seal","notes","tank"):
            yield f"{name}_{series}",lambda name=name,i=i:station(i,name)
        for name in ("solder","charge","press","fill","magazine","mount","receiver"):
            if name=="receiver" and i:continue
            yield f"{name}_{series}",lambda name=name,i=i:bench(i,name)


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--out",type=Path,default=OUT)
    parser.add_argument("fixture",nargs="?",help="a group, e.g. engine, or a full name, e.g. engine_standard")
    args=parser.parse_args()
    count=0
    for name,make in catalog():
        if args.fixture and args.fixture not in (name,name.split("_")[0]):continue
        make().png(args.out/(name+".png"))
        count+=1
    if not count:parser.error("Unknown fixture")
    print(f"{count} panel textures in {args.out}")


if __name__=="__main__":
    main()
