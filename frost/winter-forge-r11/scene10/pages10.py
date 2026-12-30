"""Bake one GUI sheet per chapter for VolumeMesh. No game files are changed here."""
from io import BytesIO
import json
from math import cos, sin, tau
from random import Random

from PIL import Image, ImageDraw, ImageFilter


ROOT = "assets/frosteye/textures/"
FOCUS = {
    # Fractional x of the visual subject of each 500-by-246 landscape.
    140: .55, 141: .39, 142: .32, 143: .48, 144: .445,
    145: .50, 146: .53, 147: .43, 148: .46, 149: .50,
    150: .47, 151: .49, 152: .52, 153: .61, 154: .28,
    155: .30, 156: .31, 157: .34, 158: .28, 171: .28, 172: .37
}
LIGHT = dict(uncommon="#7affb5", rare="#68dfff", epic="#d396ff", legendary="#ffce64")
GOLD, CREAM, BROWN = "#ffdb8d", "#ffeec0", "#482c22"
RUNES = (
    ((0,1),(0,-1),(.73,-.28),(0,.28)),
    ((0,1),(0,-1),(-.63,0),(.63,0),(0,-1)),
    ((-.6,-1),(0,.1),(.6,-1),(0,.1),(0,1)),
    ((0,1),(-.62,0),(0,-1),(.62,0),(0,1)),
    ((.52,.62),(0,0),(-.52,.62),(0,0),(0,-1),(0,1)),
    ((-.6,1),(.6,-1),(-.6,-1),(.6,1)),
    ((-.57,-1),(-.57,1),(.57,-1),(.57,1)),
    ((-.6,-.64),(.58,-.06),(0,.46),(0,-1),(0,1))
)
# Pixel letters keep the same Cyrillic title on every machine, independent of OS fonts.
LETTERS = (
    (17,17,17,15,1,1,1), (31,16,16,30,16,16,31), (30,17,17,30,16,16,16),
    (31,4,4,4,4,4,4), (31,16,16,30,16,16,31), (73,73,42,28,42,73,73)
)


def rune(draw, x, y, scale, i, color):
    draw.line([(round(x+u*scale),round(y+v*scale)) for u,v in RUNES[i%8]],
              fill=color, width=max(2,round(scale*.24)), joint="curve")


def diamond(draw, x, y, r, color):
    draw.polygon(((x,y-r),(x+r,y),(x,y+r),(x-r,y)),fill=color)


def paper():
    stops = [(0,"#c28745"),(.075,"#e4b979"),(.21,"#ffe2a5"),(.68,"#f8d69c"),(.94,"#e7bd77"),(1,"#b67e47")]
    img = Image.new("RGB",(400,500))
    d = ImageDraw.Draw(img,"RGBA")
    for (p,a),(q,b) in zip(stops,stops[1:]):
        lo,hi = bytes.fromhex(a[1:]),bytes.fromhex(b[1:])
        for i in range(round(400*p),round(400*q)):
            u = (i/400-p)/(q-p)
            d.line((i,0,i,500),tuple(round(x+(y-x)*u) for x,y in zip(lo,hi)))
    rng = Random(107)
    for k in range(2300):
        x,y = rng.randrange(100)*4,rng.randrange(125)*4
        d.rectangle((x,y,x+rng.randrange(1,4)*4,y+3),"#893e160b" if k%3 else "#fffbdd22")
    d.rectangle((15,13,384,486),outline="#ae7035",width=4)
    d.rectangle((25,23,374,476),outline="#c68b45",width=2)
    return img


def frame(img, ink, size):
    d = ImageDraw.Draw(img,"RGBA")
    for x in (26,374):
        for y in (26,474):
            diamond(d,x,y,15,BROWN)
            diamond(d,x,y,11,GOLD)
            diamond(d,x,y,6,ink)
    for i in range(50):
        for x in (i,399-i):
            d.line((x,0,x,500),fill=(49,21,29,round(88*(1-i/50))))
    return img.resize(size,Image.Resampling.LANCZOS)


def portrait(blank, hero, root):
    assert hero.size == (500,246)
    x = round(500*FOCUS[root]-93)
    assert 0 <= x <= 314
    img = blank.copy()
    d = ImageDraw.Draw(img,"RGBA")
    d.rectangle((28,26,371,473),BROWN)
    d.rectangle((33,31,366,468),"#f9d487")
    img.paste(hero.crop((x,0,x+186,246)).resize((324,428),Image.Resampling.NEAREST),(38,36))
    for i in range(132):
        d.line((38,332+i,361,332+i),fill=(12,16,34,round(237*i/132)))
    for k in range(8):
        rune(d,104+k*28,426,10,k+root,CREAM)
    return img


def blueprint(blank, weapon, color):
    img = blank.copy()
    d = ImageDraw.Draw(img,"RGBA")
    d.rectangle((29,27,370,472),"#875329")
    d.rectangle((34,32,365,467),"#f4c679")
    d.rectangle((39,37,360,462),"#1b2945")
    for x in range(46,361,22):
        d.line((x,37,x,462),"#93b7e322",width=2)
    for y in range(52,463,22):
        d.line((39,y,360,y),"#93b7e322",width=2)
    for radius,op in ((136,"73"),(128,"48")):
        d.ellipse((200-radius,254-radius,200+radius,254+radius),outline=color+op,width=2)
    for k in range(64):
        a = tau*k/64
        d.line([(200+r*cos(a),254+r*sin(a)) for r in (131,135+(8 if k%4==0 else 2))],color+"8e",width=2)
    x = 125
    for i,letter in enumerate(LETTERS):
        width = 7 if i==5 else 5
        for row,bits in enumerate(letter):
            for col in range(width):
                if bits & (1<<(width-col-1)):
                    d.rectangle((x+4*col,64+4*row,x+4*col+3,67+4*row),CREAM)
        if i==4:
            for dx in (4,12):
                d.rectangle((x+dx,56,x+dx+3,59),CREAM)
        x += 4*(width+1)
    d.line((96,102,304,102),GOLD,width=2)
    for x in (70,330):
        diamond(d,x,102,7,GOLD)
    shape = weapon.resize((282,282),Image.Resampling.NEAREST)
    mask = Image.new("L",img.size)
    mask.paste(shape.getchannel("A"),(59,113))
    halo = mask.filter(ImageFilter.GaussianBlur(23))
    img.paste(color,(0,0,*img.size),halo.point(lambda v: v//3))
    border = mask.filter(ImageFilter.MaxFilter(7))
    img.paste(color,(0,0,*img.size),border.point(lambda v: v*2//3))
    img.paste(shape,(59,113),shape)
    for k in range(10):
        rune(d,92+k*24,431,9,10-k,color)
    return img


def letter(blank, root):
    img = blank.copy()
    d = ImageDraw.Draw(img,"RGBA")
    rng = Random(root)
    for line in range(12):
        for j in range(20):
            if rng.random()>.18:
                x,y = 47+j*15,58+line*34
                d.rectangle((x,y,x+rng.randrange(10,18),y+rng.randrange(4,11)),"#7f5225a9")
    for r,col in ((101,"#ecc587"),(87,"#7f5225"),(83,"#ffdea0")):
        diamond(d,200,250,r,col)
    d.ellipse((146,196,254,304),outline="#7f5225",width=4)
    rune(d,200,250,31,root,"#7f5225")
    return img


def boards(img, ink):
    out = Image.new("RGB",(192,240),ink)
    face = img.resize(out.size,Image.Resampling.NEAREST)
    out.paste(face,(0,0),face)
    d = ImageDraw.Draw(out)
    for x,s in ((5,1),(187,-1)):
        for y,t in ((4,1),(236,-1)):
            for length,col in ((26,"#65341e"),(21,GOLD)):
                d.line([(x+length*s,y),(x,y),(x,y+(length-2)*t)],col,width=4)
            diamond(d,x+6*s,y+6*t,4,"#ce8341")
    return out


def sides(tex,ink,root):
    spine = Image.new("RGB",(68,240),ink)
    spine.paste(tex.crop((0,80,48,88)).resize(spine.size,Image.Resampling.NEAREST),(0,0))
    d = ImageDraw.Draw(spine,"RGBA")
    d.rectangle((0,0,67,239),ink+(219,))
    d.rectangle((0,0,7,239),"#31142593")
    d.rectangle((59,0,67,239),"#300c23aa")
    for y in (10,34,192,217):
        d.rectangle((0,y,67,y+12),"#461f1f")
        d.rectangle((0,y,67,y+8),"#b66b27")
        d.rectangle((5,y+1,64,y+4),GOLD)
    for r,color in ((25,"#471e2b"),(21,GOLD),(17,ink)):
        diamond(d,34,120,r,color)
    rune(d,34,120,10,root+1,CREAM)
    return spine


def paper_edge():
    img = Image.new("RGB",(60,240),"#efca8a")
    d = ImageDraw.Draw(img,"RGBA")
    rng = Random(281)
    for x in range(1,60,3):
        d.line((x,0,x,239),rng.choice(("#b1763c","#d99d57")),width=2)
    for j in range(120):
        x,y = rng.randrange(20)*3,rng.randrange(235)
        d.line((x,y,x,y+14),"#74422859")
    return img


def assets(read):
    """Use a callable on the combined base and generated Atlas 9 resources."""
    def png(key):
        with Image.open(BytesIO(read(ROOT+key+".png"))) as source:
            return source.convert("RGBA")

    chapters = json.loads(read("assets/frosteye/chapters.json"))
    assert len(chapters)==21 and {v["id"] for v in chapters} == set(FOCUS)
    out = {}
    blank,edge = paper(),paper_edge()
    for chapter in chapters:
        root = chapter["id"]
        key = chapter["key"].split(".")[-1]
        tex = png("item/codex_"+key)
        front = png(f"atlas9/cover{root}")
        hero = png(f"chapters/a{root}")
        weapon = png(f"atlas9/weapon{root}")
        assert tex.size == (128,128) and front.size == (60,60)
        ink = front.getpixel((11,43))[:3]
        sheet = Image.new("RGB",(1024,512),ink)
        sheet.paste(frame(portrait(blank,hero,root),ink,(320,400)),(0,0))
        sheet.paste(frame(blueprint(blank,weapon,LIGHT[chapter["kind"]]),ink,(320,400)),(320,0))
        sheet.paste(boards(front.crop((6,0,54,60)),ink),(640,0))
        sheet.paste(boards(tex.crop((48,0,96,60)),ink),(640,240))
        sheet.paste(sides(tex,ink,root),(832,0))
        sheet.paste(edge,(900,0))
        sheet.paste(frame(letter(blank,root),ink,(160,200)),(832,240))
        # A small white swatch supports solid faces and interpolated gleam within the same batch.
        sheet.paste("white",(1000,490,1024,512))
        path = ROOT+f"scene10/mesh{root}.png"
        buf = BytesIO()
        sheet.save(buf,format="PNG",compress_level=4)
        out[path] = buf.getvalue()
        out[path+".mcmeta"] = b'{"texture":{"blur":true,"clamp":true}}'
    return out
