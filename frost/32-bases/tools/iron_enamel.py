"""Hand-pixelled stamps and service cartoons. Each 32 px tile is an independent UV island."""
from math import cos, sin, pi
from pixels import Sprite, shift, mix, grain
from power_paint import lines, number

INK, STEEL, SKY, SNOW = 0x141d2b, 0x44627a, 0x8cd4ed, 0xf3ffff
GOLD, CREAM, BRASS, RUST = 0xffc337, 0xffecc4, 0xc98a49, 0xd44726
AQUA, BLUE, RED, PLUM = 0x47fce4, 0x275193, 0xff3838, 0x6a377e
PAPER = 0xf5dfaa
NAMES = """
olive rifle brass ivory cold_edge emerald ember bolt
expedition counter lab_coil load_cell bearing range_strip tooth drive
hatch_plate overshoes mitten_tug wrong_socket last_round tea door_pull glaze
pressed_north pressed_crew pressed_lab inner_skin needle_dial open_arrow intake exhaust
breach patch pleat cylinder face_cup filter_good filter_low filter_blank
vanes reversed ladder scarf bent_fin blue_valve flow_meter slide
surrender guard_a guard_b mitten_drop manual porthole practice crest
split_pin missing_spanner counterweight release fabric heat_sink folded reach
""".split()
TILE = {name:i for i,name in enumerate(NAMES)}
assert len(TILE)==len(NAMES)<=64


def paper(p):
    p.plate(0,0,32,32,BRASS)
    p.plate(1,1,30,30,PAPER,2,.6)
    p.rect(23,26,6,2,0xdfb774)
    p.rect(26,23,2,5,0xdfb774)
    p.rect(13,1,7,3,STEEL,1)
    p.line(14,1,18,1,SNOW)


def cell(p, x, y, s, inverted=False):
    for j,(w,col) in enumerate(((3,RUST),(5,BRASS),(5,GOLD),(5,GOLD),(5,CREAM),(5,SKY),(5,STEEL),(7,RUST))):
        v = y+(7-j if inverted else j)*s
        p.rect(x-w*s//2,v,w*s,s,INK)
        p.rect(x-w*s//2+1,v+1,w*s-2,s-1,col)


def fan(p,x,y,r,c):
    p.disk(x,y,r,INK)
    p.disk(x,y,r-1,CREAM)
    for k in range(4):
        for i in range(1,r):
            a = k*pi/2+i*.55/r
            w = 1+int(i>.5*r)
            p.rect(round(x+i*sin(a))-w+1,round(y+i*cos(a))-w+1,w+1,w+1,c)
    p.disk(x,y,2,INK)
    p.dot(x,y,GOLD)


def finish(p, name):
    if name in ("olive","rifle","brass","ivory","cold_edge"):
        c = dict(olive=0x757952,rifle=0x354151,brass=0xc58945,ivory=0xffdbac,cold_edge=0x93aeb3)[name]
        p.plate(0,0,32,32,c)
        p.rect(1,1,30,1,shift(c,24))
        p.rect(1,29,30,2,shift(c,-20))
        for x,y,w in ((2,22,5),(21,4,4),(24,17,3),(7,6,2),(27,27,3),(2,9,2)):
            p.rect(x,y,w,1,shift(c,-23))
            p.rect(x,y+1,w-1,1,shift(c,24))
        if name=="brass":
            for y in (4,7,21,24):p.rect(1,y,30,1,shift(c,22 if y<16 else -17))
    elif name in ("emerald","ember"):
        c = AQUA if name=="emerald" else 0xff5b28
        for r,v in ((16,.08),(13,.54),(11,.86),(9,1)):
            p.disk(15.5,15.5,r,mix(INK,c,v))
        p.disk(15,15,7,mix(c,SNOW,.4))
        p.rect(7,7,9,3,SNOW,1)
        p.rect(7,9,3,5,SNOW,1)
        p.rect(19,21,4,2,c)
    elif name=="bolt":
        p.plate(0,0,32,32,STEEL,3)
        p.disk(16,16,14,INK)
        p.disk(16,16,12,0x82919c,True)
        p.disk(16,16,8,0x505662)
        lines(p,[(9,21),(20,10)],CREAM,3)
        lines(p,[(9,20),(20,9)],INK,3)
    elif name=="expedition":
        p.plate(0,0,32,32,0x505c48)
        number(p,5,5,"04",INK,3,3)
        number(p,5,4,"04",CREAM,3,3)
        p.rect(4,22,24,2,BRASS)
        for i in range(4):p.rect(5+6*i,25,4,2,CREAM)
    elif name=="counter":
        p.plate(0,0,32,32,BLUE)
        p.rect(2,2,28,28,GOLD,4)
        p.rect(4,6,24,20,INK,4)
        for x in (11,21):
            p.disk(x,15,5,CREAM)
            p.disk(x+1,16,3,BLUE)
            p.dot(x,15,SNOW)
        p.rect(9,22,12,2,BRASS)
        for x in (5,26):p.screw(x,4)
    elif name=="lab_coil":
        p.plate(0,0,32,32,PLUM)
        p.rect(3,3,26,26,INK,3)
        for j in range(4):
            for i in range(24):
                t = 2*pi*i/24
                p.rect(round(15+9*cos(t)), round(8+5*j+4*sin(t)),2,2,BRASS if i<12 else GOLD)
        p.rect(14,4,4,24,AQUA)
        p.rect(15,6,1,13,SNOW)
    elif name=="load_cell":
        p.plate(0,0,32,32,INK)
        p.plate(4,2,24,28,STEEL,4)
        for r,col in ((12,INK),(10,BRASS),(7,GOLD),(6,CREAM),(4,AQUA)):
            p.disk(15,16,r,col,True)
        p.rect(14,12,3,9,INK)
        p.rect(11,15,9,3,INK)
        p.rect(14,15,3,3,SNOW)
    elif name in ("bearing","drive"):
        for r,v in ((16,STEEL),(14,INK),(12,BRASS),(9,INK),(6,GOLD if name=="bearing" else AQUA)):
            p.disk(15.5,15.5,r,v,True)
        for k in range(12):
            t = pi*k/6
            p.rect(round(15+11*cos(t)),round(15+11*sin(t)),2,2,CREAM)
        p.rect(13,13,6,6,INK,1)
        p.rect(14,14,4,4,STEEL)
    elif name=="range_strip":
        p.plate(0,0,32,32,0x374850)
        p.rect(1,15,30,2,CREAM)
        for x in range(2,31,3):
            p.rect(x,16,1,11 if x%9==2 else 6,GOLD)
        lines(p,[(11,5),(15,12),(19,5)],RUST,2)
    elif name=="tooth":
        p.plate(0,0,32,32,INK)
        for i in range(0,32,5):
            p.plate(i,2,4,28,0xb7bdad,1)
            p.rect(i,6,4,3,0xe3e6cf)
            p.rect(i,20,4,2,STEEL)
    elif name=="hatch_plate":
        p.plate(0,0,32,32,STEEL)
        for i in range(3):
            y = 5+i*8
            p.rect(4,y,24,7,INK,2)
            p.rect(6,y+1,20,2,0x8fb1b4)
        for x in (3,28):
            for y in (3,28):p.screw(x,y)
    elif name=="overshoes":
        # Winter manual inside the northern air lock. A boot on ice.
        paper(p)
        for k in range(2):
            c=INK if not k else SKY
            lines(p,[(5,23+k),(11,21+k),(17,23+k),(26,21+k)],c,2)
        p.rect(9,8,7,8,BLUE)
        p.rect(8,7,9,3,INK)
        p.rect(9,13,14,5,BLUE,2)
        p.rect(9,17,14,2,INK)
        for x in (11,15,19):p.rect(x,17,2,2,GOLD)
        lines(p,[(20,5),(25,10)],STEEL,2)
        lines(p,[(20,10),(25,5)],STEEL,2)
        p.rect(22,4,2,9,STEEL)
    elif name=="mitten_tug":
        # A spring has caught a work glove.
        paper(p)
        lines(p,[(3,18),(6,18),(8,12),(11,22),(14,11),(17,17)],INK,2)
        p.rect(17,12,9,11,BLUE,2)
        p.rect(23,15,5,4,BLUE,1)
        for i,y in enumerate((9,6,7,10)):
            p.rect(17+i*2,y,2,8,BLUE)
            p.dot(17+i*2,y,INK)
        p.rect(17,21,9,3,GOLD)
        lines(p,[(8,5),(7,8),(3,7)],RUST,2)
    elif name=="wrong_socket":
        paper(p)
        fan(p,11,13,7,BLUE)
        fan(p,21,20,7,BRASS)
        lines(p,[(5,26),(24,4)],RUST,3)
        p.rect(24,7,3,7,INK)
        p.rect(24,15,3,2,INK)
    elif name=="last_round":
        paper(p)
        cell(p,15,8,2,True)
        lines(p,[(5,26),(24,5)],RUST,3)
        p.rect(22,24,5,2,INK)
    elif name=="tea":
        paper(p)
        p.rect(18,13,8,8,INK,2)
        p.rect(19,15,5,4,PAPER)
        p.rect(7,12,15,12,BLUE,2)
        p.rect(7,11,15,3,INK,1)
        p.rect(10,12,10,1,BRASS)
        p.rect(6,24,19,2,RUST)
        for x in (10,15):lines(p,[(x,9),(x+2,7),(x,5)],STEEL,2)
    elif name=="door_pull":
        p.plate(0,0,32,32,0x241e29)
        for x in (2,18):
            lines(p,[(x,17),(x+5,9),(x+10,17)],GOLD,3)
            p.rect(x+4,18,5,6,CREAM)
    elif name=="glaze":
        p.plate(0,0,32,32,0x547485)
        for x in range(32):
            h = max(1,round(4+grain(x//2,8)*.45))
            p.rect(x,0,1,h,SKY)
            p.rect(x,0,1,max(1,h-2),SNOW)
        for x in (3,9,13,22,24,27):
            p.rect(x,2,1,9+grain(x,2),SKY)
    elif name.startswith("pressed_"):
        crew,lab=name.endswith("crew"),name.endswith("lab")
        base=GOLD if crew else 0xffd8ad if lab else 0x757952
        edge=BLUE if crew else PLUM if lab else 0x324657
        # Folded side skin. Catch the eye at corners, keep the long run quiet.
        p.plate(0,0,32,32,edge)
        p.plate(1,1,30,30,base,3 if crew else 1)
        if crew:
            p.plate(4,4,24,24,shift(base,-12),6)
            for x in (9,17):
                p.plate(x,11,6,10,shift(base,-10),2)
            p.rect(5,25,11,2,BLUE)
        elif lab:
            for j in (0,1):
                lines(p,[(2,22+j),(10,22+j),(24,8+j),(29,8+j)],BRASS)
            for x,y in ((9,22),(24,9)):
                p.disk(x,y,3,PLUM);p.disk(x,y,2,BRASS,True);p.dot(x,y,AQUA)
        else:
            for x in (5,23):
                p.plate(x,5,4,22,shift(base,-19),1)
            p.rect(11,24,10,2,BRASS)
            for j in range(2):p.rect(11,19+j*3,3,2,CREAM)
        for x in (3,28):
            for y in (3,28):p.screw(x,y)
    elif name=="inner_skin":
        p.plate(0,0,32,32,0x414f5b)
        for j in (3,27):
            p.rect(1,j,30,2,INK)
            p.rect(1,j+1,30,1,0x788387)
        for x in (4,14,26):
            p.screw(x,4);p.screw(x,28)
        for x,y in ((5,8),(14,24),(21,15)):
            p.line(x,y,x+2,y,0x67788a)
    elif name=="needle_dial":
        p.plate(0,0,32,32,INK)
        p.disk(15.5,15.5,15,BRASS,True)
        p.disk(15.5,15.5,13,CREAM)
        for j in range(13):
            t=pi*(j-6)/12
            for r in range(8 if j%3==0 else 10,13):
                p.rect(round(15+r*sin(t)),round(16-r*cos(t)),2,2,RED if j>=10 else STEEL)
        p.rect(7,20,6,2,BLUE)
        p.rect(19,20,6,2,RUST);p.rect(21,18,2,6,RUST)
        p.disk(16,16,3,INK)
        p.dot(16,15,CREAM)
    elif name in ("open_arrow","intake","exhaust"):
        c=AQUA if name=="intake" else GOLD
        p.plate(0,0,32,32,INK)
        for y in (5,15):
            lines(p,[(5,y+9),(14,y),(23,y+9)],c,4)
        if name=="exhaust":p.p.reverse()
    elif name=="breach":
        p.plate(0,0,32,32,BRASS)
        p.plate(2,2,28,28,STEEL,2)
        for x in (3,28):
            for y in (3,28):p.screw(x,y)
        pts=[(2,16),(7,13),(9,17),(15,12),(15,18),(22,15),(24,19),(28,17)]
        lines(p,pts,INK,4)
        lines(p,pts,RED,2)
        lines(p,[(16,6),(15,9),(13,6)],GOLD,2)
    elif name=="patch":
        p.plate(0,0,32,32,0x4c6169)
        p.rect(2,14,28,4,INK)
        p.plate(10,4,12,24,BRASS,1)
        for y in (9,23):
            p.disk(16,y,4,INK);p.disk(16,y,3,0xa5c7c9,True)
            p.line(14,y,18,y,STEEL)
    elif name in ("pleat","cylinder"):
        p.plate(0,0,32,32,STEEL)
        for x in range(2,30,4):
            value=0xb7e6dc if name=="pleat" else GOLD
            shade=-(x-15)**2//3
            p.rect(x,1,3,30,shift(value,shade))
            p.rect(x+2,1,1,30,shift(value,shade-43))
        p.rect(2,1,28,3,INK)
        p.rect(2,28,28,3,0x243546)
    elif name=="face_cup":
        p.disk(15.5,15.5,16,STEEL,True)
        p.disk(15.5,15.5,14,INK)
        p.disk(15.5,15.5,12,0x354655,True)
        for j in range(4):
            w=8 if j in (0,3) else 11
            p.rect(16-w,8+j*4,2*w,3,INK,1)
            p.rect(16-w,8+j*4,2*w,1,0x7a9194)
    elif name in ("filter_good","filter_low","filter_blank"):
        c=AQUA if name=="filter_good" else RUST if name=="filter_low" else STEEL
        p.plate(0,0,32,32,0x30414d)
        p.disk(15.5,15.5,15,c,True)
        p.disk(15.5,15.5,12,INK)
        if name=="filter_blank":
            lines(p,[(8,8),(20,20)],RUST,4);lines(p,[(20,8),(8,20)],RUST,4)
        else:
            for j in range(3):lines(p,[(8,10+5*j),(13,10+5*j),(17,8+5*j),(21,8+5*j)],c,2)
    elif name in ("vanes","reversed"):
        paper(p);fan(p,15,16,8,BLUE)
        if name=="vanes":
            lines(p,[(6,10),(10,6),(23,6),(20,3)],STEEL,2)
            lines(p,[(25,20),(21,25),(8,25),(11,28)],STEEL,2)
        else:
            lines(p,[(4,9),(11,4),(22,5),(26,10)],RED,2)
            lines(p,[(4,5),(4,10),(9,10)],RED,2)
            lines(p,[(23,23),(26,26),(23,29)],INK,2)
    elif name=="ladder":
        p.plate(0,0,32,32,STEEL)
        for y in (7,15,23):p.rect(7,y,18,3,GOLD)
        for x in (5,23):p.rect(x,5,4,22,CREAM)
    elif name=="scarf":
        # A draught winds a striped scarf around the rotor.
        paper(p)
        fan(p,12,13,8,BRASS)
        lines(p,[(14,14),(21,12),(24,19),(18,25),(6,23)],BLUE,3)
        for x in (8,12,16):p.rect(x,23,2,4,RED)
        for i in range(3):p.rect(3,22+2*i,4,1,BLUE)
    elif name=="bent_fin":
        paper(p)
        for i in range(3):p.plate(5,6+7*i,15,5,STEEL,1)
        lines(p,[(17,21),(23,11),(27,12)],RED,3)
        p.rect(21,4,3,5,RED)
        p.rect(21,10,3,2,RED)
    elif name=="blue_valve":
        p.plate(0,0,32,32,BLUE)
        fan(p,16,16,13,STEEL)
    elif name=="flow_meter":
        p.plate(0,0,32,32,0x213341)
        for x in range(3,31,5):
            p.rect(x,4,2,5 if x%2 else 8,CREAM)
        for y in (17,23):lines(p,[(3,y),(9,y-2),(22,y+1),(27,y-2)],AQUA,2)
    elif name=="slide":
        p.plate(0,0,32,32,INK)
        for j in range(4):p.plate(1,1+8*j,30,7,0x768894,1)
    elif name=="surrender":
        # A tiny winding key gives up. Its own flag is a square of white tape.
        p.plate(0,0,32,32,0xfff8ea,1,.28)
        p.rect(1,26,30,1,0xe2dad0)
        for x in (4,15,26):p.rect(x,2,1,23,0xf2eee3)
        p.disk(11,14,7,INK)
        p.disk(11,14,5,GOLD)
        p.rect(6,19,10,5,STEEL,1)
        p.rect(9,12,1,3,INK);p.rect(13,12,1,3,INK);p.rect(10,17,3,1,INK)
        lines(p,[(17,20),(21,15),(21,4)],INK,2)
        p.rect(22,4,7,7,INK)
        p.rect(23,5,5,5,SNOW)
        p.rect(11,7,2,3,INK)
        p.disk(10,6,2,BRASS);p.disk(14,6,2,BRASS)
        p.rect(7,23,2,3,INK);p.rect(14,23,2,3,INK)
    elif name in ("guard_a","guard_b"):
        outside=name=="guard_b"
        p.plate(0,0,32,32,PLUM if outside else 0xc4763c)
        p.plate(3,3,26,26,INK,4)
        for j in range(2 if outside else 1):
            x,y=8+4*j,9-4*j
            p.rect(x,y+5,13,10,AQUA if j==0 else GOLD,1)
            p.rect(x+2,y,9,7,CREAM,2)
            p.rect(x+4,y+2,5,3,INK)
            p.rect(x+5,y+7,3,5,INK)
        for x in (3,28):p.screw(x,3);p.screw(x,28)
    elif name=="mitten_drop":
        paper(p)
        lines(p,[(4,9),(7,13),(10,7),(13,14),(15,5),(18,11)],STEEL,2)
        for x,y in ((15,18),(17,16),(19,15),(21,16)):
            p.rect(x,y,2,7,BLUE)
        p.rect(15,20,8,5,BLUE)
        p.rect(14,24,10,3,GOLD)
        p.rect(23,19,3,3,BLUE)
        p.rect(23,6,2,6,RUST);p.rect(20,9,8,2,RUST)
    elif name=="manual":
        paper(p)
        p.plate(6,7,18,18,BLUE,2)
        p.rect(8,9,14,14,CREAM)
        p.rect(14,9,2,14,STEEL)
        for j in range(3):p.rect(9,11+4*j,4,2,STEEL)
        lines(p,[(16,12),(21,17),(17,20)],RED,2)
        lines(p,[(21,17),(26,16),(26,10)],RED,2)
    elif name=="porthole":
        p.disk(15.5,15.5,15,STEEL,True)
        p.disk(15.5,15.5,12,INK)
        p.disk(15.5,15.5,10,0x23576b)
        for j in range(4):p.rect(7+j,11+j,9,1,SKY)
        p.rect(17,21,5,2,AQUA)
        for x in (6,25):
            for y in (6,25):p.screw(x,y)
    elif name=="practice":
        p.plate(0,0,32,32,CREAM)
        for r in (13,10,7,4):p.disk(15.5,15.5,r,RUST if r%2 else CREAM)
        p.disk(15.5,15.5,2,INK)
        lines(p,[(5,25),(10,20)],BLUE,2)
        p.rect(4,22,4,4,GOLD)
    elif name=="crest":
        p.plate(0,0,32,32,0x2d4556)
        p.mountains(3,12,2,SKY)
        p.rect(8,21,18,2,CREAM)
        p.rect(7,6,2,5,GOLD);p.rect(5,8,6,2,GOLD)
    elif name=="split_pin":
        p.plate(0,0,32,32,INK)
        for j in (3,18):
            p.plate(j,8,11,16,BRASS,2)
            p.plate(j+2,10,7,8,0xb8c1bc)
        lines(p,[(3,25),(11,19),(11,12),(20,9),(27,17)],RED,2)
    elif name=="missing_spanner":
        paper(p)
        lines(p,[(8,22),(19,11)],BLUE,5)
        p.disk(20,11,6,BLUE)
        p.disk(22,8,4,PAPER)
        lines(p,[(5,5),(25,25)],RUST,2)
    elif name=="counterweight":
        p.plate(0,0,32,32,0x213341)
        for x in (8,21):
            p.rect(x,2,3,26,STEEL)
            p.rect(x-2,5 if x==8 else 17,7,9,BRASS,1)
            p.rect(x-1,6 if x==8 else 18,5,3,GOLD)
    elif name=="release":
        p.plate(0,0,32,32,0x234854)
        for x in (6,15,24):p.rect(x,6,2,9,AQUA)
        lines(p,[(6,15),(15,24),(24,15)],CREAM,3)
    elif name=="fabric":
        p.plate(0,0,32,32,BLUE)
        for x in range(2,31,5):
            p.rect(x,2,3,2,GOLD);p.rect(x,28,3,2,GOLD)
        for j in range(6):p.line(2,6+3*j,29,8+3*j,0x315e91)
    elif name=="heat_sink":
        p.plate(0,0,32,32,INK)
        for x in range(1,30,5):p.plate(x,2,4,28,STEEL,1)
        for y in (5,22):p.rect(2,y,29,2,BRASS)
    elif name=="folded":
        paper(p)
        lines(p,[(6,17),(12,6),(26,12),(21,25),(6,17)],BLUE,2)
        lines(p,[(6,17),(16,15),(12,6)],STEEL,2)
        lines(p,[(16,15),(21,25)],RUST,2)
    elif name=="reach":
        paper(p)
        p.plate(4,5,8,20,STEEL,1)
        for y in (7,13,19):p.rect(5,y,6,2,GOLD)
        lines(p,[(12,13),(18,13),(22,18),(24,25)],BLUE,2)
        p.rect(20,9,8,2,RUST);p.rect(23,6,2,8,RUST)
    else:
        raise ValueError(name)


def marks():
    sheet = Sprite(256,256,INK)
    for name,i in TILE.items():
        p = Sprite(32,32,INK)
        finish(p,name)
        sheet.paste(p,(i%8)*32,(i//8)*32)
    return sheet
