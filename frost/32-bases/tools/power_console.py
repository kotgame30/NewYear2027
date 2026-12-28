"""Physical faceplates and inventory trays drawn directly at Minecraft's GUI pixel scale."""
from pathlib import Path
from math import cos,sin,pi
from pixels import Sprite, shift, mix, grain
from power_paint import FINISHES, DARK, BONE, TEAL, AMBER, banana, lines, symbol

OUT=Path(__file__).resolve().parents[1]/"resources/assets/frostbases/textures/gui/power"


def badge(p,series,x,y,skin,steel,pale,edge):
    if series=="standard":
        for i in range(-2,3):
            p.line(x+i-11,y+5,x+i-4,y-5,0xf6e6c6 if i>=1 else 0xcbb78c)
            p.line(x+i-4,y-5,x+i+2,y+5,0x9d926e)
            p.line(x+i-3,y+3,x+i+5,y-7,0xf7e5cd if i<1 else 0xcbbe99)
            p.line(x+i+5,y-7,x+i+10,y+5,0xac9f87)
        p.rect(x-8,y+7,17,1,AMBER)
    elif series=="despicable":
        p.plate(x-14,y-10,28,21,0x284778,3)
        for i in range(-9,12,4):
            p.rect(x+i,y+8,2,1,0xf2bd3f)
        banana(p,x-13,y-9,2)
    else:
        p.disk(x,y,10,0x341e41,True)
        p.disk(x,y,8,0x14252d)
        lines(p,[(x+4,y-7),(x-3,y),(x+2,y),(x-3,y+6)],TEAL,2)
        for i in (-1,1):
            p.rect(x+i*11-1,y-3,3,7,0xec99f7)


def inset(p,x,y,w,h,body,gloss=0x657277):
    p.rect(x,y+1,w,h,gloss,2)
    p.rect(x,y,w,h,0x0d1218,2)
    p.rect(x+1,y+1,w-2,h-2,body,1)
    p.rect(x+2,y+1,w-4,1,mix(body,DARK,.5))


def dial(p,x,y,r,case):
    p.disk(x,y,r+2,DARK)
    p.disk(x,y,r+1,case,True)
    p.disk(x,y,r,0x1b1b20)
    p.disk(x,y,r-1,0xf7dcb4)
    for i in range(9):
        a=(1+i/8)*pi
        p.line(round(x+(r-2)*cos(a)),round(y+(r-2)*sin(a)),round(x+(r-4+i%2)*cos(a)),
               round(y+(r-4+i%2)*sin(a)),0xad3630 if i>6 else 0x383442)
    p.rect(x-4,y+3,9,1,0xc29d79)
    p.disk(x,y,1.3,0x26202e)


def panel(series,large):
    if series=="standard":
        from polar_gui import power
        power(large).png(OUT/("standard_engine.png" if large else "standard_station.png"))
        return
    w,h=264,220 if large else 176
    p=Sprite(w,h)
    skin,steel,pale,black,light,accent,edge=FINISHES[series]
    north=series=="standard"
    banana_works=series=="despicable"
    coat=skin if not banana_works else accent
    bay=(0x1c2426 if north else 0x1c2435 if banana_works else 0x251d31)
    cut=4 if north else 10 if banana_works else 7
    p.plate(2,2,w-4,h-4,0x101419,cut)
    p.plate(3,3,w-6,h-7,steel,cut)
    p.plate(5,5,w-10,h-11,coat,cut-2)
    if north:
        for x in (4,249):
            p.plate(x,8,11,h-15,0x55595a,2)
            for y in (22,h-48):
                p.plate(x+1,y,9,26,0x36393e,1)
                for i in range(5): p.rect(x+2,y+3+i*4,7,2,0x191c23)
        for x in (1,242):
            for y in (2,h-18):
                p.plate(x,y,21,15,0x40464a,3)
                p.screw(x+6,y+6)
        for x in (27,204):
            p.stripes(x,h-9,33,4,0xc38b35)
    elif banana_works:
        p.plate(5,5,w-10,34,skin,9)
        for x in range(18,w-19,5):
            p.rect(x,h-11,3,1,0xffbd3e)
        for x in (4,249):
            p.plate(x,42,11,h-65,0x1b335c,3)
            for y in range(49,h-27,5):
                p.rect(x+4,y,1,3,0xedbf52)
            p.plate(x-1,53,13,16,skin,2)
            p.screw(x+5,60)
        for x in (37,202):
            p.plate(x,h-12,25,10,0xf4af24,2)
            p.plate(x+4,h-11,17,7,0x343646,1)
    else:
        for x in (5,249):
            p.plate(x+1,8,8,h-16,0x203945,3)
            p.plate(x+3,12,4,h-24,0x35b9bb,1)
            for y in [20,32,h-47,h-32]:
                p.plate(x-1,y,12,6,0xeac498,1)
                p.screw(x+5,y+2)
        for x in (19,209):
            p.plate(x,1,36,8,0x5d3375,1)
            for i in range(4): p.plate(x+4+i*8,2,5,5,0xf986df,1)
        p.plate(85,h-12,94,10,0x321f40,2)
        for i in range(3): p.plate(118+i*10,h-10,7,5,0x42c8bb,1)
    # A title plate isolated from the functional display.
    p.plate(14,7,236,27,black,4)
    inset(p,46,9,177,22,mix(black,bay,.6),edge)
    badge(p,series,30,20,skin,steel,pale,edge)
    for a in range(3):
        p.plate(216,13+a*5,4,3,light if a==0 else edge)
    inset(p,14,36,236,82 if large else 90,bay,edge)
    if large:
        p.plate(18,55,26,26,steel,3)
        inset(p,21,58,20,20,0x10161a)
        p.plate(47,126,170,85,steel,2)
        for j in range(4):
            for i in range(9):
                x,y=51+i*18,130+j*18+(5 if j==3 else 0)
                c=mix(steel,0x090d14,.35 if j<3 else .22)
                p.rect(x,y,18,18,0x11151c)
                p.rect(x+1,y+1,16,16,c)
                p.rect(x+1,y+17,17,1,0x939181)
                p.rect(x+17,y+1,1,16,0x6b737a)
        for x in (29,235):
            p.plate(x-13,125,27,82,black,3)
            dial(p,x,142,10,edge)
            p.plate(x-8,161,17,38,steel,2)
            for i in range(6):
                p.rect(x-6,165+i*5,13,3,0x10171c)
                p.rect(x-5,168+i*5,11,1,edge)
            for y in (129,203):
                p.screw(x,y)
    else:
        p.plate(14,130,236,31,steel,3)
        inset(p,16,132,232,26,black,edge)
        for x in (22,241):
            p.screw(x,144)
    p.png(OUT/(series+("_engine" if large else "_station")+".png"))


def icons():
    p=Sprite(64,16)
    for i,key in enumerate(("live","dark","low","off")):
        large=Sprite(32,32,0x151921)
        color=(0xa6eb85,0xb7c1cc,0xffbb4a,0xe9a294)[i]
        symbol(large,key,color)
        for y in range(16):
            for x in range(16):
                count=sum(large.p[2*y+dy][2*x+dx]==color for dx in (0,1) for dy in (0,1))
                if count>=2:p.dot(i*16+x,y,color)
    p.png(OUT/"signals.png")


if __name__=="__main__":
    for series in FINISHES:
        panel(series,True)
        panel(series,False)
    icons()
