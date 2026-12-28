"""Modular, local-space voxel actors. Based on the supplied six character sheets.
From a front view, model +X is on the left. The model's floor pin is (8,0,8).
Jacket, shoes, arms, tool, eyes, mouth and headgear have independent pivots.
"""
from math import hypot
from make_power import ART, write
from pixels import Sprite, shift, mix, grain
from iron_alloy import DEST, cells, brand, rolled, aliases
from iron_service import BASE, PREFIX
from surfaces import resolve

DYES={
    "lemon":0xffcf25,"honey":0xf4af14,"denim":0x3070aa,"washed":0x6399c7,
    "boot":0x212433,"webbing":0x483a37,"brim":0x8e4a31,"plum":0x562c45,
    "duck":0x1ba6a2,"beak":0xff941f,"tail":0xed995d,"coat":0xe2eddf,
    "oil":0x6a483d,"insulated":0xcb4935,"navy":0x254465,"bib":0x327bbe,
    "guardcoat":0x283858,"waders":0x41786e,"apron":0xb07043,"smock":0xf5f2df,
    "hi_vis":0xff6d1d,"oilskin":0xe89515,"pyjamas":0x85bad3,"badge_brass":0xf7ba4f,
    "steelrim":0xb6c4ce,"beacon":0xe63026,"fizz":0x67d286,"peel":0xf6c314,
    "pith":0xffed92,"blush":0xc96a56,"hornbell":0xc3b8a2,"berry":0x883250,
}
DETAIL="""lens lid sleepy_eye grin gasp pout lip briefcase
          duck_eye duck_squint badge crosshatch fuse red_lens speaker stripes_white
          masks vents_small silver_stamp badge_pocket banana_pocket buckle capbadge siren_base
          copper_stamp sleeve_line rubber_tread pages frog zipper starlight throat""".split()
cells("cast",list(DYES)+DETAIL)


def goggles(p,kind):
    # Hand drawn octagonal optical sandwich with a warm white sclera and iris.
    for y in range(32):
        for x in range(32):
            a,b=x-15.5,y-15.5
            r=hypot(a,b)
            c=0x343b47
            if r<15.65:c=shift(0xb9c9d4,-(a+b)*1.7)
            if r<13.7:c=shift(0x8996a9,(a+b)*1.8)
            if r<12.5:c=0x53515a
            if r<11.7:
                c=shift(0xfffcf4,min(0,7-r)*6)
                if kind=="lid" or kind=="sleepy_eye" and b<-.28*a:
                    c=shift(0xffc833,-b*1.35)
                    if abs(b+.28*a)<.75:c=0x916130
            p.dot(x,y,c)
    if kind!="lid":
        p.disk(16,18,5.6,0x552c1d)
        p.disk(16,18,4.5,0xa3632d)
        p.disk(16,18,3.8,0x221b1d)
        p.rect(13,15,3,3,0xffffff,1)
        p.dot(18,20,0xffddb4)
    for x in range(4,14):
        y=round((x-14)**2/23+2)
        p.rect(x,y,2,2,0xf5fcff)


def paint():
    result=Sprite(256,256,0x1a2532)
    for idx,k in enumerate(list(DYES)+DETAIL):
        c=DYES.get(k,0xb6c4ce)
        p=Sprite(32,32,c)
        if k in DYES:
            for y in range(32):
                for x in range(32):
                    val=grain(x,y)*(.86 if k in ("denim","washed","bib","apron") else .26)
                    p.dot(x,y,shift(c,val+5-10*y/31))
            if k in ("bib","apron","guardcoat","hi_vis","smock","waders","oilskin","pyjamas"):
                for x in (4,26):
                    p.rect(x,0,2,14,shift(c,33))
                    p.rect(x-1,4,4,4,0x202633,1)
                    p.rect(x,4,2,2,0xb6bac2)
                if k=="bib":
                    p.plate(7,11,18,18,0x4a88b7,2)
                    brand(p,16,19,7,0x4a88b7)
                if k=="guardcoat":
                    p.rect(14,0,4,32,0x364961)
                    for y in (5,13,22):p.rect(15,y,3,3,0xffcb62,1)
                    p.disk(23,11,4,0xffc449,True)
                if k=="apron":
                    p.plate(4,13,24,14,0x845031,2)
                    p.rect(6,15,20,2,0x462e27)
                    for x in (7,11,19):p.rect(x,7,2,9,0xcacccd)
                    p.rect(17,7,5,4,0x3e3134,1)
                if k=="smock":
                    p.rect(11,0,10,7,0x54779a,2)
                    p.rect(14,0,4,16,0xba3c4c,1)
                    p.rect(15,16,1,16,0x75859d)
                    p.plate(20,14,9,10,0xcfd4d9,1)
                    for x,a in ((21,0x25639d),(25,0xcf3031)):p.rect(x,9,2,7,a)
                if k in ("hi_vis","oilskin"):
                    for y in (12,23):
                        p.rect(0,y,32,5,0xeeedbd)
                        p.rect(0,y,32,2,0xa6c8c0)
                    p.rect(15,0,2,32,0x263344)
                if k=="waders":
                    p.plate(6,13,20,15,0x355653,1)
                    p.plate(8,15,16,4,0x689589)
                if k=="pyjamas":
                    for y in range(6,32,12):
                        for x in range(4,32,12):
                            p.rect(x-2,y,5,1,0xf6df91)
                            p.rect(x,y-2,1,5,0xfff1bc)
        elif k in ("lens","lid","sleepy_eye"):goggles(p,k)
        elif k in ("grin","gasp","pout","lip"):
            p.rect(0,0,32,32,DYES["lemon"])
            for x in range(3,29):
                u=(x-16)/13
                a,b=(12+4*u-4*u*u,26-12*u*u+3*u) if k=="grin" else (
                    (5+10*u*u,27-10*u*u) if k=="gasp" else
                    (12+9*u*u,17+10*u*u) if k=="pout" else
                    (15-3*u*u,19-3*u*u))
                for y in range(round(a),round(b)):
                    c=0x422435
                    if k=="grin" and y<a+6 and abs(u)<.9:c=0xffffea
                    if k=="gasp" and y>b-6:c=0xe37972
                    p.dot(x,y,c)
        elif k in ("duck_eye","duck_squint"):
            p.rect(0,0,32,32,DYES["duck"])
            p.disk(16,16,15,0x223337)
            p.disk(16,16,13.7,0xfff8fa)
            p.disk(13 if k=="duck_eye" else 20,16,4.6,0x382735)
            p.rect(12 if k=="duck_eye" else 19,13,2,3,0xffffff)
            if k=="duck_squint":
                for x in range(32):
                    y=6+x//3
                    p.rect(x,0,1,y,DYES["duck"])
                    p.rect(x,y,1,2,0x202135)
        elif k=="crosshatch":
            p.rect(0,0,32,32,DYES["tail"])
            for x in range(-28,64,10):
                for d in (-1,1):p.line(x,0,x+d*32,32,0xb86247)
        elif k in ("red_lens","starlight","frog"):
            col={"red_lens":0xf42c23,"starlight":0xffdc3e,"frog":0x24d08a}[k]
            for x in range(32):
                p.rect(x,0,1,32,shift(col,25-(abs(x-12)*4)))
            p.rect(5,2,5,27,mix(col,0xfff4dd,.5))
            p.rect(6,3,3,8,0xffffda)
            p.rect(12,2,2,5,0xffd294)
        elif k=="silver_stamp":
            p=rolled(0xafc5c8)
            brand(p,16,16,14,0xc0d0cf)
        elif k in ("speaker","vents_small","siren_base","throat","rubber_tread"):
            p=rolled(0x364454)
            if k in ("speaker","throat"):
                p.disk(16,16,14,0x16202c)
                p.disk(16,16,9,0x33404a,True)
                if k=="speaker":
                    for x in range(6,29,5):p.rect(x,6,2,19,0x11151e)
                else:p.disk(16,16,5,0x171b26)
            else:
                for y in range(3,30,5):p.rect(3,y,26,3,0x192331)
        elif k=="stripes_white":
            for y in range(0,32,8):p.rect(0,y,32,4,0x263046)
        elif k in ("badge","capbadge","buckle","copper_stamp","badge_pocket","banana_pocket"):
            p=rolled(0x30405a if k!="copper_stamp" else 0xc47a4e)
            p.disk(16,16,13,0x1e222b)
            p.disk(16,16,11,0xeab743,True)
            if k=="capbadge":
                for x,y in ((16,7),(9,20),(23,20)):p.rect(x-1,y-1,3,3,0xfffbd7)
                p.rect(10,14,13,3,0xffed9e)
            else:brand(p,16,16,8,0xeab743)
        elif k in ("briefcase","pages"):
            p=rolled(0xb68457)
            p.plate(3,3,26,26,0xffedc4,1)
            for y in range(8,26,4):p.rect(6,y,14+y%6,2,0x534946)
            p.plate(9,0,14,5,0x647580)
        else:
            p=rolled(0x374151)
            for y in range(0,32,5):p.rect(4,y,24,2,0x8d9ba4)
        result.paste(p,idx%8*32,idx//8*32)
    result.png(DEST/"iron_cast.png")


def save(m):
    fixed={"particle":PREFIX+"chip_"+m.series,"skin":PREFIX+"night_"+m.series,"print":PREFIX+"iron_marks"}
    for key,parts in m.parts.items():
        if not parts: continue
        write(BASE/"theatre"/(key+".json"),
              dict(ambientocclusion=False,textures=fixed|aliases(parts),elements=resolve(parts)))


def parts(Press):
    paint()
    m=Press("despicable","actor")
    worker(m)
    outfits(m)
    props(m)
    save(m)
    a=Press("phineas","visitor")
    visitor(a)
    save(a)


def worker(m):
    b=m.box
    # Trouser waist and the thick rounded cuffs follow the torso. Each boot
    # is free to swing about the hip at +/- .75, 1.18, 0.
    for name,pants,front in (
        ("classic","denim","bib"),("smith","denim","apron"),("electric","navy","hi_vis"),
        ("scientist","coat","smock"),("security","navy","guardcoat"),("rescue","boot","oilskin"),
        ("plumber","waders","waders"),("operator","coat","oilskin"),("chef","denim","smock"),
        ("sleep","pyjamas","pyjamas"),("festive","insulated","stripes_white")):
        m.part("coat_"+name)
        b(6.7,1,6.91,9.3,1.56,9.15,pants)
        b(6.35,1.3,6.63,9.65,2.25,9.37,pants)
        b(6.19,1.65,6.87,9.81,2.37,9.13,pants)
        jacket="lemon" if name in ("classic","smith","plumber","chef") else pants
        b(6.31,2.18,6.57,9.69,3.44,9.43,jacket)
        b(6.16,2.28,6.86,9.84,3.4,9.14,jacket)
        w=1.36 if jacket=="lemon" else 1.72
        b(8-w,1.53,6.46,8+w,3.37,6.76,pants,north=front)
        if jacket=="lemon":
            for x0,d in ((6.14,1),(9.49,-1)):
                b(x0,2.91,6.55,x0+.37,3.26,9.43,pants,angle=22.5*d,axis="x")
            b(6.71,2.15,9.23,9.29,3.02,9.48,pants)
        else:
            b(6.37,1.71,9.24,9.63,3.25,9.47,pants,south=front if name=="rescue" else pants)
            b(6.18,1.69,6.68,9.82,1.91,9.26,"webbing",north="buckle")
        if name in ("scientist","chef"):
            b(6.09,1.11,6.72,6.41,2.98,9.25,"coat")
            b(9.59,1.11,6.72,9.91,2.98,9.25,"coat")
    m.part("shoe")
    b(7.43,.44,7.46,8.57,1.21,8.58,"navy")
    b(7.37,.1,7.18,8.63,.65,8.62,"boot")
    b(7.46,.06,6.83,8.54,.48,7.55,"boot",down="rubber_tread")
    b(7.36,0,7.12,8.64,.18,8.66,"boot")
    for key,cuff in (("hand","lemon"),("glove","coat"),("gauntlet","insulated"),("guard","navy")):
        m.part(key)
        b(7.7,1.61,7.7,8.3,3.34,8.3,cuff)
        b(7.64,1.51,7.62,8.36,1.98,8.37,"boot")
        b(7.58,.99,7.61,8.42,1.71,8.39,"boot")
        b(7.82,1.29,7.38,8.32,1.65,7.66,"boot")
        b(7.72,.86,7.7,8.3,1.11,8.29,"boot")
    m.part("head")
    b(6.32,3.32,6.6,9.68,5.86,9.4,"lemon")
    b(6.17,3.34,6.84,9.83,5.69,9.16,"lemon")
    b(6.6,5.75,6.9,9.4,6.25,9.1,"lemon")
    b(6.87,6.23,7.19,9.13,6.42,8.81,"lemon")
    # Strap behind the rims is physical, including the buckle and the back.
    b(6.25,4.61,6.52,9.75,5.03,9.47,"boot")
    b(6.09,4.64,6.76,9.91,5,9.24,"boot")
    for x in (6.02,9.71):b(x,4.55,7.03,x+.27,5.09,7.46,"steelrim")
    for single in (True,False):
        for state,tex in (("clear","lens"),("wink","lid"),("squint","sleepy_eye")):
            m.part(("solo_" if single else "duo_")+state)
            for dx in ((0,) if single else (-.843,.843)):
                m.disc(8+dx,4.87,1.18 if single else .847,6.01,6.75,tex,"steelrim",steps=7)
            if not single:b(7.81,4.75,6.02,8.19,5.02,6.37,"steelrim")
    for k in ("grin","gasp","pout","lip"):
        m.part("mouth_"+k)
        b(7.22,3.39,6.57,8.78,4.01,6.63,"lemon",north=k)
    m.part("tuft")
    for i,a in enumerate((-45,-22.5,0,22.5,45)):
        b(7.93,6.34,7.68+i*.14,8.05,7.17-i%2*.23,7.78+i*.14,"boot",angle=a,pivot=(8,6.37,8))
    m.part("parting")
    for i in (-1,1):
        for j in (0,1):
            x=8+i*.56
            b(x-.64,6.31,7.27+j*.65,x+.64,6.45,7.48+j*.65,"boot",angle=-22.5*i)
    m.part("bristles")
    for j in range(7):
        x=6.9+j*.35
        b(x,6.25,7.77,x+.11,6.75+(j%3)*.035,7.89,"boot",angle=(j//3-1)*-22.5)


def outfits(m):
    b=m.box
    # Interchangeable occupational headgear follows the moving head.
    for key,colour,mark in (("hardhat","hot","insulated"),("firehat","insulated","capbadge"),
                            ("patrol_cap","navy","capbadge"),("safety","pale","vents_small")):
        m.part(key)
        b(6.02,5.8,6.11,9.98,6.19,9.53,colour)
        b(6.29,6.15,6.55,9.71,6.66,9.28,colour)
        b(6.69,6.58,6.97,9.31,6.92,8.97,colour)
        if key=="patrol_cap":
            b(6.28,5.69,5.68,9.72,5.89,6.93,"boot")
            b(6.17,6.12,6.37,9.83,6.82,7.92,"navy",angle=-22.5,axis="x")
        elif key!="safety":b(7.72,6.19,6.69,8.28,7.07,9.08,colour)
        b(7.44,5.92,6.01,8.56,6.8,6.59,colour,north=mark)
    m.part("headset")
    for x in (5.8,9.67):
        b(x,4.24,7.35,x+.53,5.69,8.76,"boot",east="speaker",west="speaker")
        b(x+.11,5.42,7.83,x+.34,6.37,8.32,"boot")
    b(6.03,6.27,7.84,9.98,6.56,8.22,"boot")
    b(5.96,4.22,6.34,6.17,4.49,7.7,"boot")
    b(6.02,3.81,6.12,7.14,4.16,6.42,"boot",angle=22.5)
    b(6.81,3.63,5.99,7.28,4.07,6.49,"boot")
    m.part("winter")
    b(6.13,5.74,6.51,9.87,6.27,9.48,"coat")
    b(6.36,6.23,6.77,9.64,6.7,9.23,"berry")
    b(6.87,6.61,7.13,9.13,7.11,8.93,"berry")
    b(7.63,7.07,7.64,8.37,7.72,8.36,"coat")
    b(6.1,3.08,6.41,9.9,3.46,9.36,"berry")
    b(6.16,1.89,6.2,6.81,3.29,6.55,"berry",north="stripes_white",angle=-22.5)
    m.part("cook")
    b(6.44,5.78,6.68,9.56,6.72,9.32,"coat")
    for x in (6.19,7.41,8.63):
        b(x,6.57,6.54,x+1.24,7.49-(0 if x==7.41 else .18),9.46,"coat")
    m.part("nightcap")
    b(6.22,5.86,6.58,9.78,6.28,9.42,"pyjamas")
    b(6.64,6.14,6.94,9.36,6.86,9.06,"pyjamas")
    b(7.83,6.61,7.21,10.07,7.2,8.8,"pyjamas",angle=-22.5)
    b(9.57,6.06,7.45,10.25,6.77,8.14,"pith")
    m.part("respirator")
    b(6.73,3.23,6.11,9.27,4.01,6.69,"boot")
    b(7.31,3.24,5.83,8.69,4.27,6.17,"steel",north="vents_small")
    for x in (6.23,8.78):b(x,3.16,5.82,x+.99,4.13,6.65,"hot",north="speaker")
    m.part("snorkel")
    b(6.01,3.62,6.77,6.39,6.75,7.28,"cyan")
    b(5.97,6.68,6.68,6.42,7.28,7.35,"hot")
    b(6.1,3.42,6.12,7.77,3.77,6.79,"boot")
    b(7.52,3.34,5.98,8.44,3.87,6.63,"boot",north="speaker")


def props(m):
    b=m.box
    # Grip coincides with the hand after translation to the lateral shoulder.
    m.part("spanner")
    b(7.83,1.19,6.62,8.17,1.55,9.71,"steelrim")
    b(7.54,1.1,9.51,8.46,1.68,9.94,"steelrim")
    for x in (7.51,8.22):b(x,1.17,9.87,x+.27,1.59,10.55,"steelrim")
    m.part("flask")
    b(7.86,1.28,7.93,8.14,1.53,9.57,"coat")
    b(7.49,.95,9.05,8.51,1.86,10.14,"fizz",north="frog")
    b(7.74,1.19,10.05,8.26,1.64,10.55,"coat")
    m.part("pencil")
    b(7.86,1.08,7.11,8.12,1.4,10.31,"hot")
    b(7.92,1.17,10.23,8.05,1.33,10.67,"boot")
    m.part("clipboard")
    b(7.19,.89,7.8,8.81,1.29,10.03,"webbing",down="pages")
    m.part("banana")
    b(7.32,1.3,7.8,8.72,1.94,8.2,"peel")
    b(6.92,1.57,7.88,7.51,2.32,8.23,"peel",angle=22.5)
    b(8.47,1.53,7.86,9.03,2.57,8.2,"peel",angle=-22.5)
    b(8.8,2.41,7.89,9.12,2.84,8.17,"webbing")
    b(7.52,1.82,7.77,8.66,2.08,8.17,"pith")
    m.part("throttle")
    b(12.37,7.92,1.35,12.72,8.97,1.72,"steel")
    b(12.08,8.79,1.23,13.04,9.29,1.93,"hot")
    m.part("idea")
    b(7.63,0,7.59,8.37,.79,8.41,"steel",north="rib")
    b(7.29,.68,7.29,8.71,1.82,8.71,"starlight")
    b(7.52,1.71,7.53,8.48,2.13,8.47,"pith")
    for x0,a in ((6.72,-45),(8.97,45)):
        b(x0,1.81,7.91,x0+.27,2.56,8.16,"pith",angle=a)
    b(7.89,2.46,7.87,8.11,2.94,8.13,"pith")


def visitor(m):
    b=m.box
    # A quiet, long-bodied visitor followed by a very short pause and the hat.
    m.part("visitor")
    b(6.91,.54,6.92,9.09,2.88,9.71,"duck")
    b(6.75,.34,7.02,9.25,1.28,9.77,"duck")
    for x in (6.52,8.37):
        b(x,.08,6.34,x+1.11,.48,8.35,"beak")
        b(x+.22,.31,7.52,x+.94,1.08,8.47,"duck")
    m.part("paddle")
    b(7.57,.82,9.44,8.43,1.38,10.94,"tail")
    b(6.81,.58,10.29,9.19,1.17,12.41,"tail",up="crosshatch",down="crosshatch")
    b(7.06,.61,12.32,8.94,1.12,12.86,"tail",up="crosshatch")
    m.part("bill")
    b(6.92,2.58,6.87,9.08,4.6,9.5,"duck")
    b(7.13,2.85,5.91,8.87,3.37,7.21,"beak")
    b(6.81,2.92,5.38,9.19,3.24,6.66,"beak")
    b(7.05,2.91,5.09,8.95,3.23,5.54,"beak")
    b(7.22,2.72,5.45,8.78,2.98,6.99,"tail")
    for key in ("duck_eye","duck_squint"):
        m.part(key)
        for i in (-1,1):
            x=8+.67*i
            b(x-.53,3.33,6.77,x+.53,4.26,7.04,"duck",north=key)
            if i<0:
                u,v,w,h=m.items[-1]["faces"]["north"]["uv"]
                m.items[-1]["faces"]["north"]["uv"]=[w,v,u,h]
    m.part("fedora")
    b(5.99,4.17,6.04,10.01,4.39,9.96,"plum")
    b(6.28,4.15,5.72,9.72,4.37,6.61,"plum")
    b(6.62,4.35,6.75,9.38,5.23,9.31,"brim")
    b(6.56,4.39,6.71,9.44,4.73,9.35,"boot")
    b(6.81,5.11,6.95,9.19,5.69,9.11,"brim")
    b(7.09,5.59,7.04,8.94,5.77,8.14,"plum")
    m.part("palm")
    b(7.72,1.54,7.76,8.28,2.56,8.24,"duck")
    b(7.74,1.21,7.19,8.26,1.8,8.07,"duck")
    for x in (7.69,7.94,8.19):b(x,1.25,6.81,x+.18,1.57,7.23,"duck")
