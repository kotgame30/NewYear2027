"""Original pressed metal, glass, markings and instruments for the machine shop."""
from math import cos, sin, pi
from pixels import Sprite, shift, mix, grain

DARK = 0x151822
BONE = 0xffe6be
LIME = 0xbdff47
TEAL = 0x46ffe0
AMBER = 0xffb324
# Enamel, frame, trim, hinge, indicator, accent, neutral highlight
FINISHES = {
    "standard":   (0x767a52, 0x46494a, 0xe9d5a5, 0x353639, 0xbaff48, 0xe29827, 0xa39e91),
    "despicable": (0xffbd19, 0x354968, 0xffdf62, 0x292635, 0xb9ff53, 0x2a5592, 0xb5b6c4),
    "phineas":    (0x743c89, 0x40304e, 0xffdcb3, 0x31233c, 0x3ff6dd, 0x18b6ab, 0xbf9eb0),
}
TILES = """
shell steel edge rubber pale accent copper knob pad shadow cyan seal hot dim lilac blue
n1 n2 n3 n4 n5 vents cool mesh hazard stripe stitch clip rib hatch coil back
outlet inlet both fly drum dial drumcap bevel glass cell yellow gem socket bulb dead grille
dark live low off network deadlink warning leaf tag latch goggle pin front side tread inside
""".split()
assert len(TILES) == len(set(TILES)) == 64
DIGITS = {
    "0": ("###", "# #", "# #", "# #", "###"),
    "1": (" # ", "## ", " # ", " # ", "###"),
    "2": ("###", "  #", "###", "#  ", "###"),
    "3": ("###", "  #", " ##", "  #", "###"),
    "4": ("# #", "# #", "###", "  #", "  #"),
    "5": ("###", "#  ", "###", "  #", "###"),
}


def number(p, x, y, text, col, sx=2, sy=3):
    for k, digit in enumerate(text):
        for j, row in enumerate(DIGITS[digit]):
            for i, bit in enumerate(row):
                if bit == "#":
                    p.rect(x+(4*k+i)*sx, y+j*sy, sx, sy, col)


def banana(p, x, y, scale=1):
    for j, row in enumerate(("          XX ", "          YX ", "         YYX ",
                             "        YYGY ", "      YYYGGY ", "XYYYYYYGGGY  ",
                             " YYYYYGGGY   ", "  YGGGGGY    ", "   YYYYY     ")):
        for i, c in enumerate(row):
            if c != " ":
                p.rect(x+i*scale,y+j*scale,scale,scale,dict(X=DARK,Y=0xffdb29,G=0xf09907)[c])


def lines(p, points, color, size=1):
    for a,b in zip(points, points[1:]):
        for i in range(size):
            for j in range(size):
                p.line(a[0]+i, a[1]+j, b[0]+i, b[1]+j, color)


def symbol(p, mode, color):
    if mode == "live":
        lines(p, [(5,16),(12,23),(24,8)], color, 3)
    elif mode == "dark":
        lines(p, [(9,15),(4,20),(4,22),(8,26),(10,26),(15,21)], color, 2)
        lines(p, [(16,9),(21,4),(23,4),(27,8),(27,10),(22,15)], color, 2)
        lines(p, [(11,19),(14,16)], color, 2)
        lines(p, [(17,13),(20,10)], color, 2)
        p.line(8,6,12,10,color)
        p.line(19,20,23,24,color)
    elif mode == "low":
        for i in range(21):
            w = (i+1)*12//21
            p.rect(16-w,5+i,1+w*2,1,color)
        p.rect(15,12,3,7,DARK)
        p.rect(15,21,3,3,DARK)
    else:
        p.disk(15.5,16,10,color)
        p.disk(15.5,16,7,DARK)
        p.rect(11,3,10,9,DARK)
        p.rect(14,4,4,12,color)


def glass(p, c):
    for j in range(32):
        for i in range(32):
            side = (0.53,0.82,1.08,1.23,1.02,0.91,0.8,0.5)[i//4]
            v = (0.45-abs(j-14)/38)*0.43
            value = mix(shift(c, 140*(side-1)), 0xe2fff9, max(0,v))
            if i in (4,5,10) and j not in (0,1,29,30,31):
                value = shift(value,42)
            if j in (0,1,30,31):
                value = shift(value,-38)
            p.dot(i,j,shift(value,grain(i,j)//2))


def atlas(name):
    skin, steel, pale, black, light, accent, edge = FINISHES[name]
    result = Sprite(256,256,DARK)
    colors = [skin, steel, edge, black, pale, accent, 0xc4763c, 0xce3e30, 0x343238, DARK,
              0x269e98, 0x643445, 0xffac20, 0x5a4d48, 0xae85cc, 0x284976]
    for k, key in enumerate(TILES):
        p = Sprite(32,32,DARK)
        def bolts(at=3):
            for x in (at,31-at):
                for y in (at,31-at):
                    p.screw(x,y,shift(edge,25))
        if k<16:
            c=colors[k]
            p.plate(0,0,32,32,c,0,.8)
            for x,y in [(4,9),(23,23),(9,25)]:
                p.rect(x,y,2,1,shift(c,-13))
                p.dot(x+2,y,shift(c,15))
            if key in ("edge","copper"):
                for y in (3,4,10,24):
                    p.rect(1,y,30,1,shift(c,22 if y<8 else -17))
        elif key.startswith("n") and len(key)==2:
            p.plate(0,0,32,32,skin)
            number(p,5,5,"0"+key[1],0x383330,3,3)
            number(p,5,4,"0"+key[1],pale,3,3)
            for i in range(3):
                lines(p,[(4+7*i,27),(8+7*i,23)],pale,3)
            bolts(2)
        elif key in ("vents","cool","mesh","grille"):
            base = skin if key=="vents" else steel
            p.plate(0,0,32,32,base)
            p.rect(3,3,26,26,DARK,2)
            if key in ("mesh","grille"):
                for y in range(4,27,4):
                    for x in range(4,27,4):
                        p.rect(x,y,3,3,shift(base,-12),1)
                        p.dot(x+1,y,edge)
            else:
                for j in range(5,28,5):
                    p.rect(4,j,24,2,shift(base,-15))
                    p.rect(4,j+2,24,1,shift(base,25))
            bolts(2)
        elif key=="hazard":
            p.stripes(0,0,32,32,0xffba24,6)
            p.rect(0,0,32,3,0x444249)
            p.rect(0,29,32,3,DARK)
        elif key=="stripe":
            p.plate(0,0,32,32,skin)
            for x in (6,13,20):
                lines(p, [(x-3,18),(x+3,11)],pale,3)
        elif key in ("stitch","clip","tag"):
            p.plate(0,0,32,32,accent if key!="tag" else 0x274670)
            for u in range(4,29,4):
                for v in (2,29):
                    p.rect(u,v,2,1,0xffbb33)
                    p.rect(v,u,1,2,0xf5c54a)
            if key=="tag":
                banana(p,3,7,2)
            if key=="clip":
                p.rect(10,9,12,3,AMBER)
                p.rect(14,9,4,15,AMBER)
                p.rect(11,22,10,2,AMBER)
            bolts(3)
        elif key in ("rib","tread"):
            p.plate(0,0,32,32,black)
            for x in range(0,32,8):
                p.plate(x,0,5,32,shift(black,12),0,.2)
        elif key in ("hatch","back","front","side","latch"):
            base = skin if key in ("side","front") else steel
            p.plate(0,0,32,32,base)
            p.rect(4,4,24,24,DARK,1)
            p.plate(5,5,22,22,skin if key!="latch" else black,1)
            if key=="back":
                for j in range(10,24,4):
                    p.rect(8,j,16,2,black)
                    p.rect(8,j+2,16,1,shift(skin,38))
            elif key=="latch":
                p.plate(9,8,14,16,edge,2)
                p.rect(14,12,4,8,DARK,1)
            elif key=="side":
                p.mountains(10,12,1,pale)
                p.rect(9,20,14,1,pale)
            elif key=="front":
                p.stripes(5,21,22,5,AMBER,4)
                p.plate(8,10,16,5,black)
                p.plate(9,10,14,3,edge)
            else:
                p.rect(5,8,22,3,black)
                p.plate(8,17,16,6,steel)
                p.rect(9,18,14,2,edge)
            bolts(3)
        elif key=="coil":
            glass(p,0x0cc7bb)
            for j in range(5,32,8):
                p.rect(0,j,32,2,0x1b615d)
                p.rect(0,j,32,1,0x227e86)
        elif key in ("outlet","inlet","both","socket"):
            color={"outlet":0xffb429,"inlet":TEAL,"both":pale,"socket":edge}[key]
            p.plate(0,0,32,32,steel)
            p.rect(5,5,22,22,DARK,2)
            p.plate(6,6,20,20,color,1)
            p.rect(9,9,14,14,0x100f16,1)
            p.rect(11,11,10,10,black,1)
            p.rect(12,12,8,8,DARK)
            for x in (13,17):
                p.plate(x,14,2,4,0xba8645)
            if key=="both":
                p.rect(9,6,7,2,0xffb429)
                p.rect(16,6,7,2,TEAL)
                p.rect(9,24,7,2,0xffb429)
                p.rect(16,24,7,2,TEAL)
            bolts()
        elif key in ("fly","drum","dial","drumcap","bevel","goggle","pin","inside"):
            p.disk(15.5,15.5,16,steel,True)
            p.disk(15.5,15.5,14.8,pale if key=="dial" else edge,True)
            p.disk(15.5,15.5,12.5,DARK,True)
            if key in ("fly","drum"):
                p.disk(15.5,15.5,12,0xbd6e1d if key=="fly" else 0xb0aebe,True)
                p.disk(15.5,15.5,10.5,black,True)
                for j in range(6):
                    a=j*pi/3
                    lines(p,[(15,15),(round(15+9*cos(a)),round(15+9*sin(a)))],steel,2)
                p.disk(15.5,15.5,4.6,edge,True)
                p.disk(15.5,15.5,2.4,black,True)
            elif key=="dial":
                p.disk(15.5,15.5,12.5,BONE)
                for j in range(11):
                    a=pi*(1+j/10)
                    d=8 if not j%2 else 10
                    lines(p,[(round(15+d*cos(a)),round(16+d*sin(a))),
                             (round(15+11*cos(a)),round(16+11*sin(a)))],DARK if j<9 else 0xad3627,1)
                p.disk(15.5,16,2.6,black)
                p.rect(10,22,12,1,0xa07e61)
            elif key=="drumcap":
                p.disk(15.5,15.5,11,0xf9b72a,True)
                p.rect(9,14,14,5,black,1)
            elif key=="goggle":
                p.disk(15.5,15.5,11.8,0xffc333,True)
                p.disk(15.5,15.5,6.8,black,True)
                p.disk(15,15,5,0x4c310d)
            elif key=="pin":
                p.disk(15.5,15.5,10,accent,True)
                p.disk(15.5,15.5,6,black)
                p.disk(15.5,15.5,4.5,edge,True)
            elif key=="bevel":
                for j in range(12):
                    a=pi*j/6
                    p.rect(round(15+13.5*cos(a)),round(15+13.5*sin(a)),2,2,DARK)
                p.disk(15.5,15.5,10,skin,True)
            else:
                p.disk(15.5,15.5,11,0x282736,True)
        elif key in ("glass","cell","yellow","gem","bulb","dead"):
            glass(p,dict(glass=0x106561,cell=0x0ce3cb,yellow=0xffb41a,gem=0xe957ed,
                         bulb=0xffe8a4,dead=0x41404c)[key])
            if key=="bulb":
                for y in range(32):
                    for x in range(32):
                        depth=min(x,31-x,y,31-y)
                        p.dot(x,y,mix(p.p[y][x],0xffffe6,min(.92,depth*.14)))
                for x in (4,13,22):
                    p.rect(x,4,2,24,0xfffeda)
                    p.rect(x+2,6,1,20,0xffedab)
        elif key in ("live","low","dark","off","network","deadlink","warning"):
            p.plate(0,0,32,32,black)
            signal = dict(live=light,low=AMBER,off=0xc6bdb0,dark=0xbeb9ac,
                          network=light,deadlink=0xbeb9ac,warning=AMBER)[key]
            p.rect(2,2,28,28,mix(0x0c131b,signal,.11 if key!="low" else .19),2)
            if key=="network":
                for j in range(5,28,5):
                    p.rect(3,j,26,1,0x263839)
                    p.rect(j,3,1,26,0x263839)
                for x,y in [(13,5),(5,20),(21,20)]:
                    p.rect(x,y,6,6,light)
                    p.rect(x+2,y+2,2,2,DARK)
                p.rect(15,10,2,6,light)
                p.rect(7,14,18,2,light)
                p.rect(7,14,2,6,light)
                p.rect(23,14,2,6,light)
            else:
                symbol(p,dict(warning="low",deadlink="dark").get(key,key),signal)
        elif key=="leaf":
            p.plate(0,0,32,32,black)
            p.rect(3,5,26,22,DARK,2)
            p.rect(5,8,22,16,mix(light,DARK,.28),1)
            p.rect(6,10,20,10,light,1)
            p.rect(7,11,18,3,mix(light,0xffffff,.65))
        else:
            raise ValueError(key)
        result.paste(p,(k%8)*32,(k//8)*32)
    return result
