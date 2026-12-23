"""Original pixel renditions of the character and building references supplied for the test profile."""
from math import sqrt, sin, pi
from pixels import Sprite, shift, mix, grain
from materials import INK, IVORY

YELLOW, SHADOW, JEANS = 0xffd13b, 0xc28120, 0x345b82
BROWN, SKIN, TEAL = 0x753718, 0xf8c08d, 0x27b5a4


def polygon(p, points, paint, edge=INK):
    for row in range(min(y for x,y in points), max(y for x,y in points)+1):
        hits = []
        for (a,b),(c,d) in zip(points, points[1:]+points[:1]):
            if min(b,d) <= row < max(b,d):
                hits.append(round(a+(c-a)*(row-b)/(d-b)))
        hits.sort()
        for i in range(0,len(hits)-1,2):
            p.rect(hits[i], row, hits[i+1]-hits[i]+1, 1, paint)
    if edge is not None:
        for a,b in zip(points, points[1:]+points[:1]):
            p.line(*a,*b,edge)


def goggles(state="idle", offset=0):
    p = Sprite(48,48,INK)
    for radius, color in ((24,0x272129),(22.8,0xdad3bd),(21.3,0x9099a3),
                          (19.5,0xd9dfd5),(18.3,0x4c4c53),(17,0xede9df)):
        p.disk(23.5,23.5,radius,color,True)
    x = 27+offset if state!="alarm" else 20
    p.disk(x,24.5,8.5,0x3b2117)
    p.disk(x,24.5,7.3,0xac5925 if state!="alarm" else 0xec631d,True)
    p.disk(x,24.5,5.3,0x14121a)
    p.disk(x-2,22,2,0xfff9e0)
    p.dot(x+2,27,0xffefc5)
    for y in range(48):
        for x in range(48):
            if (x-23.5)**2+(y-23.5)**2>16.9**2:
                continue
            line = {"idle":17+(x-23)//6,"alarm":7,"closed":22,"sleep":22}.get(state,17)
            if state in ("closed","sleep") or y<=line or y>36:
                p.dot(x,y,shift(YELLOW, (22-y)*1.4 + grain(x,y)*.4))
                if y==line:
                    p.dot(x,y,0x673918)
                    if state=="sleep":
                        p.dot(x,y+1,0x673918)
    return p


def bib():
    p = Sprite(64,64,JEANS)
    for y in range(64):
        for x in range(64):
            shade = grain(x//2,y//2)+grain(x,y)*.8 + (6 if x%3==y%3 else 0) - abs(32-x)*.42
            p.dot(x,y,shift(JEANS,shade))
    for x in (3,60):
        p.disk(x,4,3,INK)
        p.disk(x,4,1.7,0xb3ada4,True)
    for x in range(0,64,3):
        p.dot(x,9,0xadb4a4)
    polygon(p,[(11,16),(52,16),(51,46),(45,54),(31,57),(17,54),(11,46)],0x527ca0,0x1b3e61)
    for x in range(13,52,3):
        p.dot(x,19,0x96b0be)
    for x in (13,49):
        for y in range(20,47,3):
            p.dot(x,y,0x96b0be)
    p.disk(31.5,36,15,0x122737)
    polygon(p,[(32,23),(45,36),(32,49),(19,36)],0x6e96ad,0x6397a9)
    p.disk(32,36,8,INK)
    p.rect(32,35,11,3,0x6693a8)
    p.rect(32,34,8,2,INK)
    return p


def grin(alarm):
    p = Sprite(48,16,0xedab24)
    if alarm:
        p.rect(7,2,34,12,0x461e1c,5)
        p.rect(16,10,17,4,0xdd6c6a,2)
        for k in range(5):
            p.rect(12+5*k,3,4,3,0xfff8de)
    else:
        polygon(p,[(4,4),(13,6),(24,6),(35,4),(42,1),(38,8),(32,12),(22,13),(12,10)],0x452525,0x542b21)
        for i in range(6):
            p.rect(11+i*4,7-(i//2),4,3,0xfff6d7)
    return p


def backs(write):
    # Three rear poses from the supplied turnaround. A tiny back-panel gag.
    p=Sprite(96,96,0x212432)
    p.plate(1,1,94,94,0x424859,4)
    p.rect(4,4,88,87,0x1c202c,2)
    for row in range(8,74):
        p.rect(5,row,86,1,mix(0x2f394d,0x88929a,row/95))
    for x,r,y,h,hair in ((19,10,18,45,0),(46,12,28,35,1),(75,12,22,41,2)):
        p.rect(x-r,72,2*r,2,0x39353b)
        for d in (-1,1):
            p.rect(x+d*5-2,y+h-3,4,13,YELLOW)
            p.rect(x+d*6-3,70,7,3,SHADOW,1)
            p.line(x+d*(r-1),y+18,x+d*(r+2),y+31,SHADOW)
            p.line(x+d*r,y+18,x+d*(r+3),y+31,YELLOW)
            p.disk(x+d*(r+2),y+31,2.5,INK)
        p.rect(x-r,y,2*r+1,h,SHADOW,r//2)
        p.disk(x,y+r,r+.3,YELLOW,True)
        p.rect(x-r,y+r,2*r+1,h-2*r+2,YELLOW)
        for i in range(-r,r+1):
            tone=shift(YELLOW,-abs(i)*1.5)
            for j in range(y+r,y+h-6):
                p.dot(x+i,j,tone)
        for d in (-1,1):
            p.disk(x+d*r*.4,y+h-5,r*.61,YELLOW,True)
        p.line(x,y+h-5,x,y+h-1,SHADOW)
        for n in range(-r,r+1):
            p.rect(x+n,y+r+int(2*(1-(n/r)**2)),1,3,INK)
        for d in (-1,1):
            p.rect(x+d*r-1,y+r-1,3,6,0x9da5ae)
        if hair==0:
            for dx in (-5,-2,2,4):
                p.line(x,y+1,x+dx,y-6+abs(dx)//2,INK)
        elif hair==2:
            for k in range(4):
                p.line(x-7,y+k+3,x-1,y+k,0x47322a)
                p.line(x+7,y+k+3,x+1,y+k,0x47322a)
    p.stripes(6,5,84,4,0xefb524)
    p.rect(4,75,88,14,INK)
    write(p,"НЕ ПОДГЛЯДЫВАТЬ",79,0xffcf55)
    return p


def scientist(worried=False):
    p = Sprite(64,64,0x2d2043)
    p.plate(1,1,62,62,0x865bb4 if not worried else 0xba4b53,4)
    for y in range(4,60):
        p.rect(4,y,56,1,mix(0x332346,0x8355a6,y/60) if not worried else mix(0x502140,0xc54643,y/60))
    # Three-fingered silhouette, crooked nose and sweeping jaw. Reference faces left.
    polygon(p,[(32,40),(43,41),(53,47),(60,63),(24,63),(30,44)],0xf0eeed)
    polygon(p,[(34,43),(40,43),(46,62),(37,62)],0x18151c)
    polygon(p,[(40,44),(48,53),(45,55),(51,62),(46,59)],0xe1e2e9,0x8687a5)
    polygon(p,[(36,42),(31,49),(33,53),(29,56),(33,62)],0xffffff,0xb4aabb)
    polygon(p,[(38,13),(45,15),(38,37),(40,43),(34,44),(17,43),(10,44),(10,41),
               (15,32),(11,32),(20,28),(5,29),(10,25),(26,23)],SKIN)
    p.disk(39,30,4.6,0x69392e)
    p.disk(39,30,3.6,SKIN)
    p.line(38,31,41,29,0xab6a44)
    polygon(p,[(37,12),(30,8),(25,8),(29,6),(36,8),(33,2),(38,5),(41,11),(50,9),
               (46,13),(51,16),(51,20),(45,17),(47,22),(41,20),(41,15),(32,14),(24,18),(29,12)],BROWN)
    for x,y,r in ((25,23,4.8),(33,24,5.5)):
        p.disk(x,y,r+.7,INK)
        p.disk(x,y,r,0xfff5ff)
        p.disk(x-2.5,y+.7,1.9,0x201739)
        p.dot(x-3,y,0xffffff)
    p.line(23,17,28,15,INK)
    p.line(32,15,37,18,INK)
    p.line(32,16,37,19,INK)
    if worried:
        p.disk(22,36,3.7,0x662a28)
        p.rect(20,37,4,2,0xf66b7c)
    else:
        p.line(14,32,23,33,0x683824)
        p.line(23,33,30,30,0x683824)
        p.line(29,29,31,31,0x683824)
    return p


def agent():
    p = Sprite(64,64,0x193844)
    p.plate(1,1,62,62,0x378483,4)
    for y in range(4,60):
        p.rect(4,y,56,1,mix(0x122938,0x326a73,y/60))
    polygon(p,[(25,55),(13,40),(5,39),(3,44),(16,62),(26,63)],0xe78349)
    for y in (45,50,55):
        p.line(10,y+1,16,y-1,0x8a5128)
    polygon(p,[(19,22),(42,18),(44,45),(50,61),(17,62)],TEAL)
    for x in (30,39):
        p.disk(x,26,5,INK)
        p.disk(x,26,4.1,0xffffff)
        p.disk(x+2,26,2.1,INK)
        p.dot(x+2,25,IVORY)
    polygon(p,[(8,22),(19,17),(22,8),(28,11),(39,6),(44,15),(57,16),(50,19),(16,25)],0x522139)
    polygon(p,[(19,17),(44,12),(45,16),(19,20)],INK)
    polygon(p,[(29,35),(35,28),(41,32),(53,30),(57,32),(55,34),(45,34),(40,38),
               (49,41),(43,43),(32,41),(29,38)],0xf59d26)
    p.line(34,38,42,36,0x712b25)
    p.line(34,37,42,36,0x712b25)
    p.line(26,49,38,56,INK)
    p.line(44,49,32,53,INK)
    return p


def city():
    p=Sprite(96,96,0x3d3956)
    for y in range(93):
        p.rect(0,y,96,1,mix(0x416ec7,0xaff9fe,y/87))
    for x,y in ((4,13),(57,7),(70,40)):
        p.disk(x+13,y,5,0xb6dffa)
        p.rect(x,y,23,5,0xc7e4ff,2)
    for i in range(10):
        x=i*10
        y=59+grain(i,1)*2
        p.plate(x,y,11,96-y,0x7295ac)
        for row in range(y+3,93,5):
            p.rect(x+3,row,4,2,0xffdd85 if row%4==0 else 0x344266)
    # Roof fan, cut-in balcony and right-hand projection from the building reference.
    polygon(p,[(21,25),(24,17),(30,11),(43,8),(55,10),(64,17),(68,25),(66,37),(80,37),
               (75,63),(61,63),(57,95),(28,95),(26,61),(48,60),(48,49),(26,49)],0x8874b3)
    for x,y in ((25,17),(32,12),(42,9),(54,11),(61,16)):
        p.line(x,y,44,25,0x4d3b7b)
    for x in range(32,59,6):
        p.rect(x,63,2,33,0x564879)
    # The sign is a separate raised plate, with its own crisp lettering.
    return p


def board(write):
    s = Sprite(144,16,0x2f1d46)
    s.plate(1,1,142,14,0x60e3a0,1,.12)
    write(s,"Doofenshmirtz Evil Inc.",4,0x75196e)
    return s


def pulse_eyes(folder):
    import json
    sheet = Sprite(48, 48*5)
    for i, image in enumerate((goggles(), goggles(offset=-7), goggles(offset=-3), goggles("closed"), goggles("alarm"))):
        sheet.paste(image, 0, 48*i)
    sheet.png(folder / "despicable_display.png")
    frames = [{"index":i,"time":t} for i,t in ((0,29),(2,4),(1,17),(3,3),(1,12),(4,12),(3,2),(0,15))]
    (folder/"despicable_display.png.mcmeta").write_text(json.dumps({"animation":{"frames":frames}})+"\n",
        encoding="utf-8", newline="\n")
    tube = Sprite(16,64)
    for i in range(4):
        tube.rect(0,i*16,16,16,0x29627c)
        tube.rect(2,i*16,12,16,0x24c7cb)
        tube.rect(4,i*16,2,16,0xb7fff1)
        for j in (6,10):
            tube.rect(j, i*16+(j*2-4*i)%14, 2, 2, 0xb1fff6)
    tube.png(folder/"tube.png")
    (folder/"tube.png.mcmeta").write_text('{"animation":{"frametime":4}}\n',encoding="utf-8",newline="\n")


def references(folder,write):
    for tag, img in {
        "despicable_rear":backs(write), "despicable_badge":bib(),
        "despicable_display":goggles(), "despicable_react":goggles("alarm"),
        "despicable_sleep":goggles("sleep"), "despicable_label":grin(False),
        "despicable_shock":grin(True), "phineas_label":agent(), "phineas_display":scientist(),
        "phineas_react":scientist(True), "phineas_rear":city(), "phineas_title":board(write),
        "phineas_badge":scientist()
    }.items():
        img.png(folder/(tag+".png"))
    pulse_eyes(folder)
