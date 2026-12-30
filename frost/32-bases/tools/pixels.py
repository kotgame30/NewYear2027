"""Original pixel materials for FrostBases, with deterministic lighting and wear."""
import math
import struct
import zlib
from atomic_art import put


def mix(a, b, f):
    f = min(1, max(0, f))
    return sum(round(((a >> i) & 255) * (1-f) + ((b >> i) & 255) * f) << i for i in (0, 8, 16))


def shift(a, v):
    return sum(round(min(255, max(0, ((a >> i) & 255) + v))) << i for i in (0, 8, 16))


def grain(x, y):
    n = (x * 971 + y * 4513 + 371) * (x * 757 + y * 593 + 241)
    return ((n ^ n >> 9) % 17) - 8


def chunk(key, data):
    return struct.pack(">I", len(data)) + key + data + struct.pack(">I", zlib.crc32(key + data))


class Sprite:
    def __init__(self, width, height, c=None):
        self.w, self.h = width, height
        self.p = [[c] * width for _ in range(height)]

    def png(self, path):
        path.parent.mkdir(parents=True, exist_ok=True)
        out = bytearray()
        for row in self.p:
            out.append(0)
            for v in row:
                out.extend((0 if v is None else (v << 8) | 255).to_bytes(4, "big"))
        hdr = struct.pack(">IIBBBBB", self.w, self.h, 8, 6, 0, 0, 0)
        put(path,b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", hdr) +
            chunk(b"IDAT", zlib.compress(out, 9)) + chunk(b"IEND", b""))

    def dot(self, x, y, c):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.p[y][x] = c

    def rect(self, x, y, w, h, c, cut=0):
        for j in range(h):
            inset = max(0, cut - min(j, h-1-j))
            for i in range(inset, w-inset):
                self.dot(x+i, y+j, c)

    def plate(self, x, y, w, h, c, cut=0, wear=1):
        for j in range(h):
            for i in range(w):
                a = min(i, w-1-i)
                b = min(j, h-1-j)
                if a+b < cut:
                    continue
                shine = 5 - j * 12 / h
                if a == 0 or b == 0 or a+b == cut:
                    shine += 40 if not j or (not i and j < h-1) or (a+b == cut and j < h/2) else -32
                elif j == h-2:
                    shine -= 10
                elif j == 1:
                    shine += 8
                form = grain((x+i)//3, (y+j)//2) * .55 + grain(x+i, y+j) * .75
                self.dot(x+i, y+j, shift(c, shine + wear * form))

    def line(self, x, y, x1, y1, c):
        n = max(1, abs(x1-x), abs(y1-y))
        for k in range(n+1):
            self.dot(round(x+(x1-x)*k/n), round(y+(y1-y)*k/n), c)

    def disk(self, x, y, radius, c, bevel=False):
        for i in range(math.floor(x-radius), math.ceil(x+radius)+1):
            for j in range(math.floor(y-radius), math.ceil(y+radius)+1):
                u, v = i-x, j-y
                d = math.hypot(u, v)
                if d > radius:
                    continue
                value = c
                if bevel:
                    value = shift(c, -(u+v)*28/radius + (8 if u*v < 0 else -6) +
                                  (23 if d > radius - 1.5 and v <= 0 else 0) + grain(i, j) * .48)
                self.dot(i, j, value)

    def screw(self, x, y, light=0xbdb8a8):
        self.rect(x-1, y-1, 3, 3, 0x14171b, 1)
        self.dot(x, y, light)
        self.dot(x+1, y, shift(light, -65))

    def stripes(self, x, y, w, h, color, width=4):
        self.rect(x, y, w, h, 0x18191d)
        for i in range(w):
            for j in range(h):
                if ((i+j)//width) % 2 == 0:
                    self.dot(x+i, y+j, shift(color, grain(i, j) - j*4))

    def mountains(self, x, y, factor, color):
        for j, row in enumerate((".....#.......", "....###..#...", "...##.#####..",
                                 "..##...##.##.", ".##..#..#..##", "##..###..#..#")):
            for i, value in enumerate(row):
                if value == "#":
                    self.rect(x+i*factor, y+j*factor, factor, factor, color)

    def paste(self, src, x, y):
        for j, row in enumerate(src.p):
            for i, c in enumerate(row):
                if c is not None:
                    self.dot(x+i, y+j, c)
