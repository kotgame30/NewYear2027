"""Texture atlas, dial faces and pressed metal details. Unit scale is 1/16 block."""
import math
from pixels import Sprite, grain, mix, shift

INK, DARK, IVORY = 0x171a1f, 0x292d33, 0xf0dab0
# Shell, hard metal, scuff, painted stripe, light, darkened light.
PALETTE = {
    "standard": (0x636a49, 0x474f53, 0x9b9988, 0xe1ceb0, 0xffb432, 0xa83f0d),
    "despicable": (0xedab24, 0x434657, 0x9695a3, 0xffbd26, 0xffc336, 0xb8360a),
    "phineas": (0x784091, 0x40344e, 0xb78db2, 0xffedca, 0xfc61ea, 0xad1677)
}


def housing(name):
    coat, steel, rim, trim, hot, low = PALETTE[name]
    tile = Sprite(128, 128)
    for index in range(16):
        p = Sprite(32, 32, INK)
        def plate(c):
            p.plate(1, 1, 30, 30, c, 2)
        if index == 0:  # side armour and individual series badge
            plate(coat)
            p.rect(1, 6, 30, 1, shift(coat, -39))
            p.rect(1, 7, 30, 1, shift(coat, 25))
            if name == "standard":
                p.mountains(9, 10, 1, IVORY)
                for i in range(3):
                    p.line(9+i*4, 3, 7+i*4, 5, trim)
                    p.line(10+i*4, 3, 8+i*4, 5, trim)
            elif name == "despicable":
                p.stripes(1, 2, 30, 4, trim)
                for x in (12, 19):
                    p.disk(x, 13, 4.2, INK)
                    p.disk(x, 13, 2.7, trim)
            else:
                p.rect(1, 3, 30, 2, trim)
                for i in range(3):
                    p.line(16+i, 8, 12+i, 13, IVORY)
                    p.line(12+i, 13, 17+i, 13, IVORY)
                    p.line(17+i, 13, 14+i, 17, IVORY)
            p.rect(6, 19, 20, 9, INK, 1)
            for i in range(3):
                p.plate(7, 19+3*i, 18, 2, steel)
            for x in (3, 28):
                for y in (3, 28):
                    p.screw(x, y)
        elif index == 1:  # upper plate
            plate(coat)
            p.rect(6, 4, 20, 24, INK, 3)
            p.plate(7, 5, 18, 22, steel, 2)
            for y in range(8, 24, 3):
                p.rect(9, y, 14, 2, INK, 1)
                p.rect(10, y+2, 12, 1, rim)
            for x in (4, 27):
                for y in (4, 27):
                    p.screw(x, y)
        elif index == 2:  # service hatch
            plate(steel)
            p.stripes(3, 23, 26, 5, trim)
            p.rect(4, 5, 24, 16, INK, 2)
            p.plate(5, 6, 22, 14, coat, 1)
            p.rect(7, 8, 9, 9, DARK)
            for y in (9, 12, 15):
                p.rect(8, y, 7, 1, INK)
                p.rect(8, y+1, 7, 1, rim)
            p.screw(23, 9)
            p.screw(23, 16)
            p.plate(17, 12, 6, 3, rim)
        elif index == 3:  # door recess, tongue and groove
            plate(coat)
            p.rect(3, 3, 26, 26, INK, 3)
            p.plate(4, 4, 24, 24, steel, 3)
            p.rect(6, 6, 20, 20, DARK, 3)
            for x in (3, 28):
                for y in (3, 28):
                    p.screw(x, y)
        elif index in (4, 5, 6, 7, 12, 13):
            c = {4:coat, 5:steel, 6:rim, 7:0x2a2832, 12:trim, 13:0x684733}[index]
            p.plate(0, 0, 32, 32, c, 0, 1.2)
            for x, y in ((4, 3), (22, 10), (7, 20), (15, 27)):
                p.line(x, y, x+3, y, shift(c, 15))
        elif index in (8, 9):
            p.plate(0, 0, 32, 32, steel if index == 8 else coat)
            if index == 8:
                p.stripes(1, 8, 30, 16, trim)
            else:
                p.rect(3, 4, 26, 24, INK, 2)
                for y in range(6, 25, 4):
                    p.plate(4, y, 24, 2, steel)
        elif index == 10:
            plate(steel)
            p.disk(15.5, 15.5, 14, INK)
            p.disk(15.5, 15.5, 11, rim, True)
            p.disk(15.5, 15.5, 8, DARK, True)
            p.disk(15.5, 15.5, 5, rim, True)
            p.line(12, 19, 19, 12, INK)
            p.line(13, 19, 19, 13, INK)
        elif index == 11:
            # Paired inspection lenses, individually framed.
            p.disk(15.5, 15.5, 16, 0x74624d, True)
            p.disk(15.5, 15.5, 14, 0xc5b9a3, True)
            p.disk(15.5, 15.5, 11, INK)
            for i in range(10, 0, -1):
                p.disk(15.5, 15.5, i, mix(low, 0xfff1bc, 1-(i/12)**2))
            p.disk(12, 12, 2.5, 0xfff9cd)
        elif index == 14:
            plate(coat)
            p.rect(1, 5, 30, 22, DARK)
            p.mountains(3, 10, 2, IVORY)
        else:
            plate(steel)
            p.plate(4, 3, 24, 26, rim, 3)
            p.disk(15.5, 15.5, 10, INK)
            p.disk(15.5, 15.5, 8.5, DARK, True)
            p.disk(15.5, 15.5, 6, trim, True)
        tile.paste(p, (index%4)*32, (index//4)*32)
    return tile


def face(name, core, fault=False):
    coat, steel, rim, trim, hot, low = PALETTE[name]
    if fault:
        hot, low = 0xff4634, 0x862331
    p = Sprite(48, 48, INK)
    x = y = 23.5
    for i, c in enumerate((steel, rim, DARK, steel, INK)):
        p.disk(x, y, 24-i, c, True)
    for k in range(8):
        a = math.pi*(.125+k/4)
        p.screw(round(x+21*math.cos(a)), round(y+21*math.sin(a)))
    if core:
        if name == "phineas" and not fault:
            p.disk(x, y, 19, 0xe6cdab, True)
            p.disk(x, y, 17, 0xffedc7)
            for k in range(17):
                a = math.pi*(.84+1.32*k/16)
                ct, st = math.cos(a), math.sin(a)
                p.line(round(x+16*ct), round(y+16*st), round(x+(11 if k%4==0 else 14)*ct),
                       round(y+(11 if k%4==0 else 14)*st), INK if k < 13 else 0xb9315c)
            for a in range(3):
                p.line(22+a, 29, 34, 12, 0x9d1649)
            p.disk(23.5, 28.5, 4, steel, True)
            p.rect(17, 35, 14, 3, coat)
            return p
        # The bright annular contact is never a point light in the world.
        for k in range(19, 0, -1):
            c = mix(INK, low, max(0, 1-abs(15-k)*.18))
            if k == 17 or k == 14:
                c = hot
            if k in (15, 16):
                c = 0xffedac if not fault else 0xff9474
            p.disk(x, y, k, c)
        for a in (0, math.pi/2, math.pi, 1.5*math.pi):
            cx, cy = round(x+16*math.cos(a)), round(y+16*math.sin(a))
            p.rect(cx-2, cy-2, 5, 5, INK, 1)
            p.rect(cx-1, cy-1, 3, 3, hot, 1)
        if fault:
            for k in range(15):
                p.rect(23-k*2//3, 15+k, 2+2*(k*2//3), 1, hot)
            p.rect(23, 20, 2, 5, DARK)
            p.rect(23, 26, 2, 2, DARK)
            for a, b in ((35, 3), (3, 35), (40, 28)):
                p.line(a, b, a-3, b+5, INK)
                p.line(a-3, b+5, a+1, b+8, INK)
                p.line(a+1, b+8, a-4, b+13, INK)
        else:
            for i in range(-8, 9):
                w = 2 if abs(i) < 3 else 1
                p.rect(24-w, 24+i, w*2, 1, hot)
                p.rect(24+i, 24-w, 1, w*2, hot)
            p.disk(x, y, 5, hot)
            p.disk(x, y, 3, 0xfff3ba)
    else:
        p.disk(x, y, 19, trim if name != "standard" else 0x97856c, True)
        p.disk(x, y, 15, INK)
        p.disk(x, y, 13, steel, True)
        for k in range(32):
            a = k*math.pi/16
            c = 0x6e1339 if k == 24 else DARK
            p.line(round(x+18*math.cos(a)), round(y+18*math.sin(a)),
                   round(x+(15 if k%4==0 else 17)*math.cos(a)), round(y+(15 if k%4==0 else 17)*math.sin(a)), c)
        for k in range(4):
            a = k*math.pi/2 + .785
            p.screw(round(x+11*math.cos(a)), round(y+11*math.sin(a)))
        p.disk(x, y, 9, rim, True)
        p.disk(x, y, 6, DARK, True)
    return p


def materials(folder):
    for i, c in enumerate((0x454951, 0x99948c, 0x24252c)):
        tile = Sprite(16, 16)
        tile.plate(0, 0, 16, 16, c)
        tile.png(folder / (("steel", "edge", "black")[i]+".png"))
    for stem, color in (("amber", 0xffad25), ("red", 0xff3020), ("violet", 0xec34d1), ("green", 0x41e29c)):
        p = Sprite(16, 64)
        for i, f in enumerate((1., .87, .68, .87)):
            for y in range(16):
                for x in range(16):
                    q = min(x, y, 15-x, 15-y)
                    c = mix(shift(color, -74), color, min(1, .24+q/4))
                    p.dot(x, i*16+y, mix(0x4c1f11, mix(c, 0xfffaca, max(0, q-2)/8), f))
        p.png(folder / (stem+".png"))
        (folder / (stem+".png.mcmeta")).write_text(
            '{"animation":{"frametime":' + ('4' if stem=="red" else '10') + ',"interpolate":true}}\n',
            encoding="utf-8", newline="\n")
    for name in PALETTE:
        housing(name).png(folder / (name+".png"))
        face(name, True).png(folder / ("core_"+name+".png"))
        face(name, True, True).png(folder / ("core_"+name+"_fault.png"))
        off = face(name, True)
        for y, row in enumerate(off.p):
            for x, color in enumerate(row):
                value = sum((color >> k) & 255 for k in (0, 8, 16))
                off.dot(x, y, shift(0x17191e, value / 11))
        off.png(folder / ("core_"+name+"_off.png"))
        face(name, False).png(folder / ("vault_"+name+".png"))
