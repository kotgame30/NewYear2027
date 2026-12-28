"""Metal faceplates, expedition diorama, pictograms and blueprints. Drawn at GUI scale 1."""
from pixels import Sprite, grain, shift, mix

INK, LIP, STEEL, PAPER = 0x111318, 0x847e70, 0x484d4d, 0xeee2c8
SERIES = [
    ("standard", 0x595e46, 0xffbe55, 0x313839),
    ("despicable", 0xbb7d1f, 0xffd350, 0x32333e),
    ("phineas", 0x724e7d, 0xf69ada, 0x382e42),
]


def chassis(c, accent, metal):
    s = Sprite(312, 222)
    # Outline, a continuous cast rim, the recessed front and two exterior grips.
    for offset, col, bevel in ((0, INK, 13), (1, 0x262328, 12), (2, LIP, 12),
                               (4, metal, 11), (6, 0x17191b, 10), (8, shift(metal, -7), 8)):
        s.plate(3+offset, offset, 306-2*offset, 222-2*offset, col, bevel)
    s.rect(14, 14, 284, 194, INK, 4)
    s.plate(15, 34, 282, 148, shift(metal, -22), 3, .45)
    s.rect(17, 36, 278, 145, shift(metal, -24), 2)
    # Header plate and bottom instruction channel.
    s.plate(13, 10, 286, 23, shift(metal, -6), 5, .65)
    s.rect(18, 14, 21, 15, INK, 2)
    s.plate(19, 15, 19, 13, c, 1)
    s.rect(41, 14, 1, 15, INK)
    s.rect(42, 14, 1, 15, shift(metal, 12))
    s.plate(14, 183, 284, 25, shift(metal, -13), 4, .45)
    s.rect(17, 186, 19, 19, INK, 2)
    s.plate(18, 187, 17, 17, metal, 2)
    s.rect(38, 187, 1, 17, INK)
    for i in range(4):
        s.line(180+5*i, 24, 185+5*i, 17, shift(metal, 32))
        s.line(181+5*i, 24, 186+5*i, 17, shift(metal, 32))
    # Mounting flanges. Cut-outs and separate screws survive Minecraft's integer upscaling.
    for flip in (False, True):
        for bottom in (False, True):
            corner = Sprite(49, 36)
            for d, col in ((0, INK), (1, shift(c, 23)), (2, c), (4, shift(c, -17))):
                for j in range(d, 36-d):
                    for i in range(3+d, 49-d):
                        if (i+j >= 16+d and (i <= 12-d or j <= 8-d or i+j <= 24-d)
                                and j-i <= 26-d and i-j <= 44-d):
                            corner.dot(i, j, shift(col, grain(i, j)+(-6 if bottom else 2)))
            corner.screw(12, 9)
            corner.screw(8, 27)
            corner.screw(39, 4)
            for y, row in enumerate(corner.p):
                for x, v in enumerate(row):
                    if v is not None:
                        s.dot(311-x if flip else x, 221-y if bottom else y, v)
        x = 301 if flip else 0
        s.rect(x, 53, 11, 117, INK, 3)
        s.plate(x+1, 54, 9, 115, STEEL, 2)
        s.rect(x+2, 64, 7, 95, INK, 2)
        s.plate(x+3, 66, 5, 91, metal, 2)
        for y in range(72, 153, 5):
            s.rect(x+3, y, 5, 2, INK)
            s.rect(x+3, y+2, 5, 1, shift(metal, 22))
        s.screw(x+5, 59)
        s.screw(x+5, 163)
        # Service lugs.
        for y in (38, 173):
            s.plate(x+1, y, 10, 11, c, 2)
            s.screw(x+6, y+5)
    for x in (56, 242):
        for y in (4, 216):
            s.screw(x, y)
    for x in (67, 192):
        for k in range(12):
            s.rect(x+4*k, 214, 2, 5, INK)
            s.rect(x+4*k+2, 214, 1, 4, STEEL)
    s.rect(125, 212, 62, 8, INK, 2)
    s.plate(126, 213, 60, 6, c, 1)
    s.stripes(131, 214, 50, 4, shift(accent, -42))
    # Four shrouded status cells.
    s.rect(249, 15, 24, 13, INK, 2)
    for i in range(4):
        s.plate(251+i*5, 17, 4, 9, shift(accent, -48), 1)
        s.rect(252+i*5, 18, 2, 5, accent)
    return s


def landscape(accent):
    # The illustration is static concept art, never a radar or a copy of the world.
    p = Sprite(112, 65)
    for y in range(65):
        for x in range(112):
            color = mix(0x142335, 0x789aaa, y/45)
            color = mix(color, 0xbec6c3, max(0, .38-abs(y-30)/21))
            p.dot(x, y, shift(color, grain(x//2, y//2)*.32))
    for x in range(5, 110):
        if grain(x, 27) == 4:
            p.dot(x, (x*47)%16, 0xc9e3e8)
    p.disk(20, 12, 5.4, 0xbed4d9)
    p.disk(22, 10, 4.5, 0x32475b)
    def range_line(peaks, high, low, snow):
        for (x0, y0), (x1, y1) in zip(peaks, peaks[1:]):
            for x in range(x0, x1):
                y = round(y0+(x-x0)*(y1-y0)/(x1-x0) + grain(x//2, y1)*.13)
                for j in range(y, 55):
                    color = high if y1 > y0 else low
                    if j-y <= 2+grain((x-j)//2, y1)*.4 and y < 31:
                        color = snow if y1 > y0 else mix(snow, low, .53)
                    elif (x+j*2)%15 < 4:
                        color = mix(color, high, .35)
                    p.dot(x, j, shift(color, grain(x//2, j//2)*.58))
    range_line([(0, 33), (9, 23), (23, 31), (42, 12), (65, 31), (80, 20), (90, 23), (112, 7)],
               0x687e94, 0x485d73, 0xd6ebec)
    range_line([(0, 20), (18, 39), (26, 36), (36, 28), (65, 45), (87, 33), (95, 39), (112, 24)],
               0x3c556a, 0x283f54, 0xa3c1cf)
    def pine(x, base, h, c):
        p.line(x, base-h, x, base, c)
        for j in range(2, h, max(3, h//5)):
            w = 1+j//4
            for offset in (-1, 0):
                p.line(x-w, base-h+j+3+offset, x, base-h+j+offset, c)
                p.line(x+w, base-h+j+3+offset, x, base-h+j+offset, c)
            if j%3:
                p.line(x, base-h+j-1, x+w-1, base-h+j+1, shift(c, 44))
    for x in range(0, 112, 3):
        pine(x, 47, 12+grain(x, 34), 0x203648)
    for y in range(45, 65):
        for x in range(112):
            p.dot(x, y, shift(0x95aaba if y < 55 else 0x60798f, grain(x//4, y)*1.5))
    # Signal mast, concrete bunker and a snow-covered walkway.
    for i in range(1, 4):
        p.line(83-i, 42, 83, 12, INK)
        p.line(83+i, 42, 83, 12, INK)
    p.rect(78, 18, 11, 2, INK)
    p.rect(80, 23, 7, 3, 0x596675)
    p.rect(82, 10, 3, 3, 0xfd6243)
    p.dot(83, 10, 0xffdca3)
    p.rect(28, 39, 70, 12, 0x152530, 2)
    p.rect(33, 35, 54, 15, 0x243442)
    p.rect(44, 30, 29, 18, 0x314555, 2)
    p.rect(49, 27, 5, 4, INK)
    p.rect(52, 21, 1, 7, INK)
    p.rect(42, 29, 33, 4, 0x1b2a31)
    p.rect(42, 29, 33, 2, 0xa6bdc8)
    for x, w in ((28, 18), (74, 23)):
        p.rect(x, 37, w, 2, 0xb0c7d4)
        p.rect(x+2, 41, w-4, 6, INK)
        for i in range(x+4, x+w-4, 4):
            p.rect(i, 42, 2, 3, accent)
    p.rect(49, 35, 20, 16, INK, 2)
    p.plate(51, 37, 16, 14, 0x3a4248, 1)
    p.rect(58, 38, 2, 13, INK)
    p.rect(54, 34, 10, 2, accent)
    for x in (45, 70):
        p.rect(x, 37, 3, 14, 0x556470)
        p.rect(x, 40, 3, 3, accent)
    for y in range(52, 65):
        w = 8+(y-52)
        p.rect(59-w, y, w*2, 1, shift(0x425465, grain(0, y)*1.5))
        if y%4 == 0:
            for x in (60-w, 56+w):
                p.rect(x, y, 3, 1, accent)
    for x, size in ((5, 43), (14, 30), (25, 23), (105, 34), (111, 44)):
        pine(x, 58, size, 0x122333)
    for i in range(94):
        p.dot((i*179+4)%112, (i*59+i*i*7)%63, 0xbbd2df)
    return p


def minion_lab():
    """Workshop window. Two mechanics on a catwalk, framed by overhead pipework."""
    from portraits import YELLOW, JEANS, SHADOW
    p = Sprite(112, 65, INK)
    for y in range(65):
        p.rect(0, y, 112, 1, mix(0x152137, 0x4e9099, y/52))
    for x in (0, 23, 49, 75, 98):
        p.plate(x, 6, 9, 57, 0x39465a, 1)
        for y in (13, 39):
            p.rect(x-1, y, 11, 4, 0x263342)
            p.rect(x, y+1, 9, 1, 0x81929b)
    for x in (13, 40, 65, 89):
        p.line(x, 2, x, 10, INK)
        p.rect(x-6, 9, 13, 4, 0x13212f, 1)
        p.rect(x-4, 12, 9, 2, 0x95eaff)
        p.rect(x-2, 12, 5, 1, 0xebfdf6)
    for x in (0, 85):
        p.plate(x, 23, 27, 24, 0x384858, 2)
        for j in range(3):
            p.rect(x+2, 26+j*6, 23, 5, INK)
            for i in range(6):
                p.rect(x+4+i*3, 27+j*6, 2, 2, 0xffad37 if (i+j+x)%4 else 0x5eddc2)
    for x,y,r,eyes in ((76, 18, 15, 2), (34, 7, 16, 1)):
        for dx in (-6, 0, 5):
            p.line(x, y+4, x+dx, y-3, INK)
        p.rect(x-r-1, y-1, 2*r+3, 64-y, INK, r-3)
        p.disk(x, y+r, r, YELLOW, True)
        p.rect(x-r, y+r, 2*r+1, 62-y-r, YELLOW)
        p.rect(x-r, y+r, 2, 25, SHADOW)
        p.rect(x-r-2, y+r-1, 2*r+5, 6, INK)
        for i in ([-7,7] if eyes==2 else [0]):
            a, b, size = x+i, y+r+1, 7 if eyes==2 else 10
            for d, color in ((0,INK), (1,0xa4b1bd), (2,0xe9debf), (3,0xfffcee)):
                p.disk(a, b, size-d, color, d==1)
            a += 2 if eyes==1 else -2
            p.disk(a, b+1, 3, 0x86421a)
            p.disk(a, b+1, 2, INK)
            p.dot(a-1, b, 0xffffff)
        mouth = y+r+12
        p.line(x-4, mouth, x+3, mouth+1, INK)
        p.line(x+3, mouth+1, x+5, mouth-1, INK)
        p.rect(x-r, mouth+10, 2*r+1, 14, JEANS)
        for d in (-1,1):
            for i in range(4):
                p.line(x+d*r, mouth+2+i, x+d*5, mouth+10+i, JEANS)
            p.disk(x+d*6,mouth+10,1.6,INK)
    p.rect(0, 51, 112, 14, INK)
    p.plate(0, 52, 112, 13, 0x3b454e)
    p.stripes(0, 54, 112, 5, 0xf49b20)
    for x in (25, 44, 77):
        p.rect(x-5, 49, 11, 6, INK, 2)
        for i in range(3):
            p.rect(x-4+3*i, 50, 2, 3, 0x44404a, 1)
    return p


def evil_skyline():
    """The crooked headquarters on the riverfront, seen from across the city."""
    from portraits import polygon
    from decals import write
    p = Sprite(112, 65)
    for y in range(65):
        p.rect(0, y, 112, 1, mix(0x403b89, 0xffb58f, y/59))
    for i in range(26):
        p.dot(i*11%112, (i*13)%24, 0xeebbcc)
    for x, y in ((5,13), (23,24), (83,16)):
        p.disk(x+9, y-1, 3, 0xffb1b7)
        p.rect(x, y, 18, 2, 0xffb1b7, 1)
    for i in range(12):
        x, y = i*10, 34+grain(i,5)*2
        p.rect(x, y, 10, 65-y, 0x383056)
        p.rect(x+1, y+1, 8, 64-y, 0x6864a1)
        for j in range(y+3, 57, 4):
            for t in (2, 5):
                p.rect(x+t, j, 2, 2, 0xffcf7b if (x+t+j)%3 else 0x443c71)
    polygon(p, [(36,17),(40,10),(47,5),(55,3),(64,5),(72,11),(74,18),
                (74,25),(86,25),(82,43),(68,43),(65,64),(41,64),
                (39,41),(55,41),(55,34),(37,34)], 0x9586c7)
    for x,y in ((41,10),(48,6),(55,4),(63,6),(71,11)):
        p.line(x, y, 55, 18, 0x544777)
    p.rect(35, 16, 41, 12, 0x392157)
    p.rect(36, 17, 39, 10, 0x52d5a1)
    write(p, "EVIL", 18, 0x572354)
    for x in (42,47,52,57,62):
        p.rect(x, 43, 2, 19, 0x57437a)
    for x in (70,74,78):
        p.rect(x, 29, 2, 10, 0x57437a)
    for x in range(0,112,7):
        p.rect(x, 51+grain(x,8), 8, 24, 0x232139)
    return p


def icons():
    # Order follows Panel.Mark. Drawn at native scale, tint applied by the screen.
    atlas = Sprite(16*12, 12)
    for i in range(16):
        p = Sprite(12, 12)
        white = 0xffffff
        def line(x, y, a, b):
            p.line(x, y, a, b, white)
        def box(x, y, w, h):
            p.rect(x, y, w, h, white)
        def hole(x, y, w, h):
            p.rect(x, y, w, h, None)
        if i in (0, 1):  # navigation
            a, b = (9, 5) if i == 0 else (2, 6)
            box(1, 5, 10, 2)
            for n in (0, 1):
                line(b, 1+n, a, 5+n)
                line(b, 9+n, a, 5+n)
        elif i == 2:
            box(1, 5, 10, 2)
            box(5, 1, 2, 10)
        elif i == 3:
            p.disk(3, 4, 3, white)
            p.disk(3, 4, 1.5, None)
            box(5, 4, 7, 2)
            box(10, 6, 2, 3)
            box(7, 6, 2, 2)
        elif i == 4:
            p.disk(5.5, 5.5, 4.5, white)
            p.disk(5.5, 5.5, 3.5, None)
            box(5, 0, 2, 3)
            box(5, 9, 2, 3)
            box(0, 5, 3, 2)
            box(9, 5, 3, 2)
        elif i == 5:
            for off in (0, 1):
                line(1, 5+off, 4, 8+off)
                line(4, 8+off, 10, 2+off)
        elif i == 6:
            box(0, 0, 12, 12)
            hole(2, 2, 8, 8)
            hole(4, 0, 4, 12)
            hole(0, 4, 12, 4)
        elif i == 7:
            p.disk(5.5, 4, 3.8, white)
            p.disk(5.5, 4, 2, None)
            p.rect(1, 5, 10, 7, white, 1)
            hole(5, 7, 2, 3)
        elif i == 8:
            p.disk(7.5, 3.5, 3.5, white)
            hole(8, 0, 4, 4)
            for x in range(3):
                line(x, 10, 6+x, 4)
        elif i == 9:
            for x in (0, 1):
                line(x, 10, 9+x, 1)
                line(3, x, 8, 3+x)
                line(8, 3+x, 11, 8+x)
        elif i == 10:
            box(5, 1, 2, 2)
            box(5, 5, 2, 6)
            box(4, 5, 2, 1)
            box(4, 10, 4, 1)
        elif i == 11:
            box(0, 1, 12, 10)
            hole(1, 2, 10, 8)
            box(0, 4, 12, 1)
            box(5, 4, 2, 3)
        elif i == 12:
            p.disk(5.5, 3, 2.8, white)
            p.rect(1, 7, 10, 4, white, 1)
        elif i == 13:
            p.disk(5.5, 5.5, 5.6, white)
            p.disk(5.5, 5.5, 4.4, None)
            box(5, 2, 1, 5)
            line(5, 6, 8, 7)
        elif i == 14:
            for j in range(2):
                line(1+j, 1, 9+j, 10)
                line(1+j, 10, 9+j, 1)
        elif i == 15:
            p.rect(0, 2, 12, 8, white, 3)
            p.disk(5.5, 5.5, 3, None)
            p.disk(5.5, 5.5, 1.5, white)
        atlas.paste(p, i*12, 0)
    return atlas


def blueprint():
    p = Sprite(112, 106)
    for y in range(p.h):
        for x in range(p.w):
            shade = 13 if (y-5)%12 == 0 or (x-7)%12 == 0 else 0
            if (y-5)%12 == 0 and (x-7)%12 == 0:
                shade = 40
            p.dot(x, y, shift(0x1d303b, shade + grain(x, y)*.27 - y*.05))
    for x in (3, 108):
        for y in (3, 102):
            p.line(x, y, x + (5 if x==3 else -5), y, 0x84a3a8)
            p.line(x, y, x, y + (5 if y==3 else -5), 0x84a3a8)
    return p


def console_art(folder):
    for name, color, accent, metal in SERIES:
        if name == "standard":
            from polar_gui import console, outpost
            console().png(folder / "console_standard.png")
            outpost().png(folder / "outpost_standard.png")
            continue
        chassis(color, accent, metal).png(folder / ("console_"+name+".png"))
        scene = minion_lab() if name == "despicable" else evil_skyline()
        scene.png(folder / ("outpost_"+name+".png"))
    icons().png(folder / "symbols.png")
    blueprint().png(folder / "blueprint.png")
