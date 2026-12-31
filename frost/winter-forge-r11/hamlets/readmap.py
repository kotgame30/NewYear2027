"""Anvil helpers for the offline 0.9.17 -> R13.2 map rebuild."""

import io
import zlib
from functools import lru_cache

import nbtlib as n
import numpy as np


def region(cx, cz):
    return f"r.{cx // 32}.{cz // 32}.mca"


def payload(b, x, z):
    k = (x % 32 + 32 * (z % 32)) * 4
    start = int.from_bytes(b[k : k + 3], "big") * 4096
    if not start:
        return None
    size = int.from_bytes(b[start : start + 4], "big")
    assert b[start + 4] == 2 and size + 4 <= b[k + 3] * 4096
    return b[start + 5 : start + size + 4]


def indices(b, bit, count):
    strip = 64 // bit
    longs = np.array(b, dtype=">i8").astype("uint64")
    return (
        ((longs[:, None] >> np.arange(0, strip * bit, bit, dtype="uint64")) & ((1 << bit) - 1))
        .ravel()[:count]
        .astype("int32")
    )


def layers(tag):
    return (
        indices(tag["data"], max(4, (len(tag["palette"]) - 1).bit_length()), 4096).reshape(16, 16, 16)
        if "data" in tag
        else np.zeros((16, 16, 16), dtype="int32")
    )


def blocks(d):
    return {int(s["Y"]): s["block_states"] for s in d["sections"] if "block_states" in s}


def name(v):
    return str(v["Name"]).removeprefix("minecraft:")


CLEAR = {
    "air",
    "snow",
    "short_grass",
    "tall_grass",
    "fern",
    "large_fern",
    "sweet_berry_bush",
    "dead_bush",
    "brown_mushroom",
    "red_mushroom",
    "dandelion",
    "poppy",
    "lilac",
    "allium",
    "azure_bluet",
    "oxeye_daisy",
    "lily_of_the_valley",
    "blue_orchid",
    "cornflower",
    "windswept:holly_berry_bush",
    "windswept:snowy_spruce_sapling",
}
GROUND = {
    "grass_block",
    "dirt",
    "coarse_dirt",
    "gravel",
    "stone",
    "podzol",
    "snow_block",
    "sand",
    "andesite",
    "diorite",
    "granite",
    "moss_block",
    "rooted_dirt",
    "mud",
    "clay",
    "mossy_cobblestone",
}


def pack(ids, bit):
    a = ids.ravel().astype("uint64")
    assert a.max() < (1 << bit)
    w = 64 // bit
    a = np.pad(a, (0, (-len(a)) % w)).reshape((-1, w))
    a = (a << np.arange(0, w * bit, bit, dtype="uint64")).sum(1)
    return n.LongArray(a.view("int64"))


def point(x, y, z):
    return {"x": n.Int(x), "y": n.Int(y), "z": n.Int(z)}


def asraw(d):
    buf = io.BytesIO()
    d.write(buf)
    return buf.getvalue()


orig = {
    "grinch": (1685, 66, -1570),
    "yeti": (1655, 65, -1569),
    "crow": (1679, 66, -1600),
    "walrus": (1736, 63, -1500),
    "beaver": (1600, 66, -1614),
    "sable": (1704, 80, -1547),
}
bounds = {
    "yeti": (-4, 7, -2, 9, -5, 5),
    "crow": (-4, 4, -1, 18, -4, 4),
    "walrus": (-2, 1, -4, 2, -1, 3),
    "beaver": (-11, 11, -3, 8, -18, 6),
    "sable": (-5, 5, -4, 5, -5, 5),
    "grinch": (-2, 2, 0, 4, -1, 2),
}


@lru_cache(28)
def buf(w, t, r):
    return (w / t / r).read_bytes() if (w / t / r).exists() else bytes(8192)


@lru_cache(300)
def chunk(w, x, z, t="region"):
    a = payload(buf(w, t, region(x, z)), x, z)
    return n.File.parse(io.BytesIO(zlib.decompress(a))) if a else None


@lru_cache(800)
def sec(w, x, y, z):
    tag = blocks(chunk(w, x, z))[y]
    return layers(tag), tag["palette"]


def get(w, x, y, z):
    a, p = sec(w, x // 16, y // 16, z // 16)
    return p[int(a[y % 16, z % 16, x % 16])]
