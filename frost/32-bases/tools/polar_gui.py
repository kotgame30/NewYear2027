"""Factory panels for the standard series. Run from anywhere with Python 3.
Only five standard sprites are produced. Coordinates are native GUI pixels.
"""
from argparse import ArgumentParser
from math import cos, sin, pi
from pathlib import Path
from pixels import Sprite, mix, shift

ART = Path(__file__).resolve().parents[1] / "resources/assets/frostbases/textures/gui"
SAGE, IVORY, GRAPHITE = 0x66796B, 0xC6BDA0, 0x343D40
OLIVE, RUBBER, BRASS = 0x575E42, 0x252B2C, 0xAB8349
INK, WELL, LIGHT, AMBER = 0x101719, 0x1C2728, 0xE2DABB, 0xE4A84D


def stroke(p, points, c):
    for (x, y), (a, b) in zip(points, points[1:]):
        p.line(x, y, a, b, c)


def stamp(p, x, y, c):
    # The same 16 x 9 ridge/pointer as the enamel stamp on the actual core.
    ridge = ((0, 8), (4, 2), (8, 7), (10, 5), (11, 6), (15, 0))
    stroke(p, [(x+i, y+j) for i, j in ridge], c)
    p.rect(x+12, y, 4, 1, c)
    p.rect(x+15, y, 1, 4, c)
    p.rect(x+10, y+6, 2, 2, c)


def well(p, x, y, w, h, color=WELL, bevel=2):
    """Fixed dark reading surface. No baked-in status or moving parts."""
    p.rect(x, y+1, w, h, 0x8B9383, bevel)
    p.rect(x, y, w, h, INK, bevel)
    p.rect(x+1, y+1, w-2, h-2, color, max(0, bevel-1))
    p.rect(x+3, y+1, w-6, 1, mix(color, INK, .64))
    p.rect(x+2, y+2, 1, h-4, mix(color, INK, .3))
    p.rect(x+4, y+h-2, w-8, 1, shift(color, 6))


def bolt(p, x, y, metal=0x8B907F, turn=1):
    p.disk(x, y+1, 3.1, RUBBER)
    p.disk(x, y, 3.1, INK)
    p.disk(x, y, 2.4, metal, True)
    p.line(x-1, y-turn, x+1, y+turn, 0x252A26)
    p.dot(x-1, y-2, LIGHT)


def fins(p, x, y, width, n):
    """Bent grilles, black voids and a little dust on the lowermost lip."""
    p.rect(x-1, y-1, width+2, n*4+1, 0x48544E, 1)
    for i in range(n):
        yy = y+4*i
        p.rect(x, yy, width, 3, 0x101819, 1)
        p.rect(x+1, yy, width-2, 1, 0x090E0F)
        p.rect(x+1, yy+2, width-2, 1, 0x293533)
        p.rect(x+1, yy+3, width-2, 1, 0x849082 if i<n-1 else 0x9A9478)


def edge(p, x, y, w):
    p.rect(x, y, w, 1, 0x37423C)
    p.rect(x+1, y+1, w-2, 1, 0xA1A38D)
    p.rect(x+2, y, w//3, 1, 0x9D8F74)
    p.dot(x+w-1, y-1, 0x4F5041)


def shell(width, height, paint):
    p = Sprite(width, height)
    p.rect(0, 2, width, height-2, INK, 8)
    p.plate(1, 0, width-2, height-3, RUBBER, 8, .14)
    p.plate(3, 2, width-6, height-6, paint, 7, .36)
    p.rect(15, 4, width-30, 1, shift(paint, 23))
    return p


def crest(p, x, y):
    p.rect(x-3, y-3, 22, 16, INK, 2)
    p.plate(x-2, y-2, 20, 13, GRAPHITE, 1, .2)
    stamp(p, x, y, LIGHT)


def console():
    p = shell(312, 222, SAGE)
    # Hinged front door with two rubber cable seals. The brass fasteners
    # differ from the replacement above the polished release on the right.
    for x in (2, 299):
        p.plate(x, 28, 11, 162, GRAPHITE, 3, .18)
        for y in (35, 162):
            p.plate(x-1, y, 13, 19, OLIVE, 2, .4)
            bolt(p, x+5, y+9, BRASS if x==2 or y>35 else 0x9C9C93)
        fins(p, x+2, 65, 7, 9)
        fins(p, x+2, 118, 7, 9)
        for y in (18, 199):
            bolt(p, x+5, y, turn=-1)
    p.plate(13, 7, 286, 27, IVORY, 4, .18)
    well(p, 16, 10, 186, 22, GRAPHITE)
    p.rect(41, 12, 1, 18, INK)
    p.rect(42, 12, 1, 18, 0x727D73)
    p.rect(20, 13, 18, 17, WELL, 3)
    well(p, 205, 10, 69, 22, 0x28322F)
    for i in range(4):
        # Alarm overlays in PanelScreen cover each of these four lenses.
        x = 251+5*i
        p.rect(x-1, 16, 6, 11, INK, 1)
        p.rect(x, 17, 4, 9, 0x815122, 1)
        p.rect(x+1, 18, 2, 7, 0xB17934)
        p.rect(x+1, 18, 2, 2, AMBER)
    stamp(p, 278, 16, 0x3D4942)

    # Both the 3-wide vault grid and the left-hand photo sit on this well.
    well(p, 14, 35, 284, 146, 0x1B2526, 3)
    p.rect(15, 36, 116, 144, 0x46514D, 2)
    p.rect(16, 37, 114, 143, INK, 1)
    well(p, 14, 182, 284, 29, GRAPHITE, 3)
    p.rect(18, 187, 16, 18, WELL, 2)
    p.rect(37, 186, 1, 21, 0x768073)
    p.rect(38, 186, 1, 21, INK)
    for x in (22, 229):
        fins(p, x, 213, 59, 1)
    p.plate(123, 212, 65, 6, 0x454F44, 1, .2)
    p.rect(130, 214, 51, 2, 0x252A29)
    p.rect(145, 214, 20, 1, 0x938B6D)
    edge(p, 275, 211, 13)
    for x in (10, 300):
        p.plate(x, 186, 4, 17, BRASS, 1, .25)
    return p


def access():
    p = shell(280, 218, 0x56675B)
    p.plate(10, 6, 260, 25, IVORY, 4, .15)
    stamp(p, 16, 14, 0x38483F)
    well(p, 35, 9, 207, 20, GRAPHITE, 2)
    well(p, 245, 9, 22, 20)
    well(p, 11, 32, 258, 176, 0x1E282A, 3)
    for x in (2, 269):
        for y in (44, 153):
            p.plate(x, y, 9, 32, GRAPHITE, 2, .22)
            p.plate(x+1, y+3, 7, 26, SAGE, 1, .25)
            for yy in (y+8, y+23):
                p.screw(x+4, yy, BRASS)
            p.rect(x+2, y+13, 5, 6, 0x1D2625)
            p.rect(x+2, y+14, 5, 2, BRASS)
        for y in (18, 108, 198):
            bolt(p, x+4, y, turn=-1)
    for x in (22, 205):
        p.rect(x, 210, 54, 2, 0x29312F)
        p.rect(x, 212, 54, 1, 0x98A590)
    edge(p, 97, 210, 17)
    edge(p, 118, 209, 7)
    return p


def gauge(p, x, y):
    # The red needle in PowerScreen pivots at (x,y) and reaches 7 px.
    p.disk(x, y+1, 13, RUBBER)
    p.disk(x, y, 13, INK)
    p.disk(x, y, 12, 0x757D71, True)
    p.disk(x, y, 11, 0x413F34)
    p.disk(x, y, 10.5, 0xE2D6AF)
    p.line(x-5, y-8, x-2, y-9, LIGHT)
    for i in range(13):
        a = pi*(1+i/12)
        length = 7 if i%3==0 else 8
        def at(r):
            return x+round(r*cos(a)), y+round(r*sin(a))
        p.line(*at(length), *at(9), 0x403D31 if i<10 else 0x9E632E)
    p.rect(x-6, y+3, 13, 1, 0xB9AA7F)
    for dx in (-5, 5):
        p.dot(x+dx, y+5, 0x8B816B)
    # Punched inspection mark below the pivot.
    p.line(x-2, y+7, x, y+5, 0x555946)
    p.line(x, y+5, x+2, y+7, 0x555946)


def bin_slot(p, x, y, hot):
    p.rect(x-1, y-1, 18, 18, INK)
    p.rect(x, y, 16, 16, 0x354241 if hot else 0x2B3637)
    p.rect(x, y+16, 17, 1, 0xA29B80 if hot else 0x818A7B)
    p.rect(x+16, y, 1, 16, 0x647068)
    p.rect(x, y, 16, 1, 0x232E2E)


def power(engine):
    h = 220 if engine else 176
    p = shell(264, h, 0x536559)
    for x in (2, 250):
        p.plate(x, 8, 12, h-16, GRAPHITE, 3, .24)
        for y in (16, h-48):
            fins(p, x+2, y, 8, 8)
        for y in (3, h-18):
            p.plate(x-1, y, 14, 14, 0x677267, 3, .35)
            bolt(p, x+6, y+6, BRASS, 0)
    p.plate(14, 6, 236, 28, IVORY, 3, .16)
    crest(p, 22, 15)
    well(p, 46, 9, 111, 23, GRAPHITE)
    well(p, 158, 10, 64, 21)
    well(p, 225, 10, 21, 21)
    well(p, 14, 35, 236, 83 if engine else 91, 0x1B2526, 3)

    if engine:
        p.plate(18, 55, 26, 25, 0x667469, 3, .4)
        well(p, 20, 57, 22, 21, INK)
        p.rect(23, 60, 16, 16, 0x272D2A)
        edge(p, 21, 79, 10)
        p.rect(16, 120, 144, 1, 0x84917D)
        p.rect(16, 121, 144, 1, 0x313D37)
        for i in range(27):
            p.rect(21+i*5, 123, 1, 3 if i%5==0 else 1, 0x343B36)
        for x in (29, 235):
            p.plate(x-14, 128, 29, 82, GRAPHITE, 4, .18)
            gauge(p, x, 142)
            for i in (-8, 8):
                p.screw(x+i, 203)
            p.plate(x-10, 158, 21, 40, 0x4D5C51, 2, .28)
            fins(p, x-7, 162, 15, 8)
        p.plate(47, 126, 170, 85, 0x37423D, 3, .2)
        for col in range(9):
            for row, y in enumerate((131, 149, 167, 190)):
                bin_slot(p, 52+18*col, y, row==3)
        p.rect(52, 186, 160, 1, 0xB4AC8F)
        p.rect(52, 187, 160, 1, INK)
    else:
        p.plate(14, 129, 236, 32, 0x748173, 3, .14)
        well(p, 16, 131, 232, 27, 0x283432)
        p.screw(20, 144, BRASS)
        p.screw(243, 144, BRASS)
        for x in (23, 178):
            fins(p, x, 164, 63, 1)
        p.rect(96, 165, 72, 1, 0x26302C)
        p.rect(96, 166, 72, 1, 0x859281)
    return p


def pine(p, x, y, h, shade):
    p.rect(x, y-h, 1, h, shade)
    for k in range(3):
        top = y-h+k*h//5
        for line in range(h//3+1):
            half = (line+k)//2
            p.rect(x-half, top+line, half*2+1, 1, shade)
            if line%3==2:
                p.rect(x-half, top+line, half+1, 1, mix(shade, 0xACC6D5, .61))


def outpost():
    """Night shift above the pass. The bottom 12 rows sit under a caption."""
    p = Sprite(112, 65)
    for y in range(65):
        p.rect(0, y, 112, 1, mix(0x102341, 0x72A29C, y/32))
    for x in range(112):
        ribbon = 7+round(3*sin(x*.084)+1.4*cos(x*.17))
        for i in range(-4, 8):
            if ribbon+i < 0:
                continue
            c = p.p[ribbon+i][x]
            f = max(0, .38-.043*abs(i)-.12*sin(x*.1))
            p.dot(x, ribbon+i, mix(c, 0x75DEBC, f))
    for i in range(28):
        x, y = (13+43*i)%112, (27*i+2)%19
        p.dot(x, y, 0xCEDDCB if i%4==0 else 0x8BB8BF)
    p.disk(87, 10, 5, 0xEEE8CB)
    p.disk(89, 8, 4.4, 0x47787F)

    ridge = [(0, 20), (10, 13), (19, 21), (25, 16), (34, 24), (50, 9),
             (66, 22), (70, 18), (78, 26), (95, 14), (101, 19), (111, 12)]
    for (x, y), (a, b) in zip(ridge, ridge[1:]):
        for i in range(x, a+1):
            level = y+round((b-y)*(i-x)/(a-x))
            p.rect(i, level, 1, 40-level, 0x507287 if y>b else 0x335369)
            p.rect(i, level, 1, 1+((i*3+2)%5)//2, 0xB4D1D1 if y>b else 0x819FAC)
    for x, y in ((50, 9), (95, 14), (10, 13)):
        for i in range(7):
            p.line(x-i, y+i, x-i*2, y+i+6, 0x89ABBB if i%3 else 0x61879D)
        p.line(x, y, x+4, y+5, 0xDFE8DD)
    for x in range(0, 118, 4):
        pine(p, x, 41, 12+(x*7%11), 0x274551)
    for y in range(41, 65):
        p.rect(0, y, 112, 1, mix(0x93B4BF, 0x49687D, (y-41)/29))

    # Radio crossbar with two taut guy wires, one sloping supply lead.
    p.line(27, 8, 21, 33, 0x162D38)
    p.line(27, 8, 33, 33, 0x162D38)
    p.rect(27, 6, 1, 27, 0x203438)
    p.rect(23, 12, 9, 1, 0x132732)
    p.rect(24, 17, 7, 1, 0x132732)
    p.rect(26, 6, 3, 2, 0xF9BF65)
    stroke(p, [(28, 16), (34, 21), (41, 23), (53, 24)], 0x152832)

    # A lit central watch cabin, recessed garage and enamel service wing.
    p.rect(20, 33, 71, 13, 0x12202C)
    p.rect(21, 34, 66, 10, 0x455959)
    p.rect(22, 36, 64, 2, 0x677C69)
    p.rect(16, 31, 78, 4, 0x263A43, 1)
    p.rect(18, 30, 73, 2, 0xDBE9E1, 1)
    p.line(85, 32, 90, 32, 0xA7BEBD)
    for x in (24, 32, 72, 80):
        p.rect(x, 36, 7, 6, 0x1B2529)
        p.rect(x+1, 37, 5, 3, 0xC27737)
        p.rect(x+1, 37, 5, 1, 0xFFE197)
        p.rect(x+3, 37, 1, 4, 0x503E31)
    p.rect(43, 25, 26, 22, 0x162731, 2)
    p.rect(45, 26, 22, 19, 0x5C6E65)
    p.rect(45, 26, 22, 6, 0xB7B393)
    p.rect(47, 27, 18, 4, 0x3E3628)
    for x in range(48, 65, 4):
        p.rect(x, 27, 3, 3, 0xD39748)
        p.rect(x, 27, 3, 1, 0xFFF2C5)
    p.rect(41, 23, 30, 3, 0x344653, 1)
    p.rect(42, 22, 28, 2, 0xE2E9DA, 1)
    p.rect(48, 34, 16, 13, 0x16272B, 2)
    p.rect(50, 36, 12, 10, 0x34424A)
    for y in (37, 40, 43):
        p.rect(51, y, 10, 1, 0x587070)
    p.rect(53, 33, 6, 2, 0xF4B552)
    p.rect(54, 33, 4, 1, 0xFFF9CD)
    p.rect(55, 37, 2, 10, 0xD39242)
    p.rect(55, 39, 1, 8, 0xFFDA83)

    for y in range(47, 65):
        w = 3+(y-47)//2
        p.rect(54-w, y, 4+2*w, 1, mix(0xE4BA75, 0x647D8B, (y-47)/10))
        for k in (-1, 1):
            p.rect(56+k*(w+6), y, 2, 1, 0x3D5A69)
    for x, y, h in ((4, 46, 28), (12, 50, 24), (18, 49, 16),
                    (109, 46, 31), (99, 47, 20), (93, 49, 13)):
        pine(p, x, y, h, 0x162E38)
    for x, y, w in ((1, 47, 13), (18, 51, 11), (29, 47, 12), (79, 48, 15), (99, 45, 10)):
        p.rect(x, y, w, 2, 0xC1D4D4, 1)
        p.rect(x+2, y+2, w, 1, 0x7697AC)
    return p


def panels():
    yield "console_standard.png", console(), (312, 222)
    yield "outpost_standard.png", outpost(), (112, 65)
    yield "access/standard.png", access(), (280, 218)
    yield "power/standard_engine.png", power(True), (264, 220)
    yield "power/standard_station.png", power(False), (264, 176)


def generate(folder):
    for name, sprite, expected in panels():
        if (sprite.w, sprite.h) != expected:
            raise ValueError(f"{name} must match its screen")
        sprite.png(folder / name)


def main():
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true", help="compare the five new PNG streams in memory")
    args = parser.parse_args()
    if args.check:
        from unittest.mock import patch
        def verify(target, content):
            if not target.is_file() or target.read_bytes() != content:
                raise SystemExit(f"stale GUI sprite {target.name}")
        with patch("pixels.put", side_effect=verify) as output:
            generate(ART)
            if output.call_count != 5:
                raise SystemExit("unexpected output count")
        print("Five standard GUI sprites reproduced")
    else:
        generate(ART)


if __name__ == "__main__":
    main()
