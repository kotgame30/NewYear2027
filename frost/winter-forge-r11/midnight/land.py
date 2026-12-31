"""Rebuild the Midnight square on a clean copy after moving the homes."""

from copy import deepcopy
import gzip

from hamlets import state, replace
from readmap import GROUND, asraw, blocks, chunk, get, layers, n, name, np, pack, point, region
import plaza
from random import Random
from math import hypot
from collections import defaultdict
from functools import lru_cache

X, Y, Z = 1680, 65, -1571
ground = GROUND | {
    "windswept:dry_mossy_cobblestone",
    "windswept:ginger_soil",
    "water",
    "ice",
    "packed_ice",
    "copper_ore",
    "coal_ore",
    "iron_ore",
}


@lru_cache(None)
def decode(s):
    a, _, p = s.partition("[")
    props = dict(kv.split("=") for kv in p[:-1].split(",")) if p else {}
    if ":" in a:
        return n.Compound(Name=n.String(a), Properties=n.Compound({k: n.String(v) for k, v in props.items()}))
    return state(a, **props)


def tag(a):
    if type(a) == dict:
        return n.Compound({k: tag(v) for k, v in a.items()})
    if type(a) == list:
        return n.List([tag(v) for v in a])
    if type(a) == str:
        return n.String(a)
    if type(a) == int:
        return n.Byte(a)
    raise TypeError(a)


def packpos(x, y, z):
    return ((x & 67108863) << 38) | ((z & 67108863) << 12) | (y & 4095)


def construct(w):
    rng = Random(311226)
    new = {}
    extra = {}
    plan = {}

    def put(x, y, z, b, e=None):
        p = (x + X, y + Y, z + Z)
        new[p] = b
        extra.pop(p, None)
        if e is None and "_wall_banner" in b:
            e = plaza.banner
        if e is None and b.startswith("bell["):
            e = {"id": "minecraft:bell"}
        if e is not None:
            extra[p] = n.Compound({**tag(e), **point(*p)})

    @lru_cache(None)
    def old(x, y, z):
        return name(get(w, x + X, y + Y, z + Z))

    @lru_cache(None)
    def h(x, z):
        return next(y for y in range(24, -11, -1) if old(x, y, z) in ground)

    def design(x, z, y, b):
        plan[x, z] = (y, b)

    for x in range(-38, 39):
        for z in range(-42, 32):
            d = plaza.limit(x, z)
            if d <= 0:
                design(x, z, 0, "stone_bricks")
            elif d < 10:
                slope = (max(0, d - 1) / 9) ** 1.17
                g = h(x, z)
                ht = round(g * slope)
                if d > 7 and abs(ht - g) < 2:
                    continue
                design(x, z, ht, "grass_block[snowy=true]")
    # Two forest lanes each way. Each axis climbs at most a block per step.
    paths = {}
    for sz in (-1, 1):
        for sx in (-1, 1):
            start = -5 + sz * 26
            end = 23 if sz > 0 else 21

            def axis(i):
                return sx * (9 + max(0, (i - 4) // 3)), start + sz * i

            last = h(*axis(end))
            heights = [round(last * max(i - 1, 0) / (end - 1)) for i in range(end + 1)]
            for i in range(1, end + 1):
                cx, z = axis(i)
                f = heights[i]
                for dx in range(-7, 8):
                    x = cx + dx
                    if abs(dx) > 3:
                        if x == -21 and abs(z - 33) < 3:
                            continue
                        y = round(f + (h(x, z) - f) * ((abs(dx) - 3) / 5) ** 1.4)
                        if abs(dx) > 5 and abs(y - h(x, z)) < 2:
                            continue
                        design(x, z, y, "grass_block[snowy=true]")
                    else:
                        up = f > heights[i - 1]
                        down = i < end and f > heights[i + 1]
                        side = "south" if (sz > 0) == up else "north"
                        block = (
                            "spruce_stairs[facing=" + side + "]"
                            if up or down
                            else "spruce_planks"
                            if i <= 9
                            else rng.choice(
                                ["coarse_dirt", "gravel", "andesite", "cobblestone", "cobblestone"]
                            )
                        )
                        if abs(dx) == 3:
                            block = "stone_bricks" if i < end - 2 else "cobblestone"
                        design(x, z, f, block)
                        paths[x, z] = (i, dx, f)
    for (x, z), (i, dx, f) in paths.items():
        if abs(dx) == 3 and i in (5, 11, 17):
            put(x, f + 1, z, "stripped_spruce_log")
            put(x, f + 2, z, "lantern")
        if abs(dx) == 3 and i in (6, 7, 12, 13):
            put(x, f + 1, z, plaza.leaf)
    # Retain underlying caves, replace only the immediately exposed terrain layer.
    for (x, z), (y, b) in plan.items():
        g = h(x, z)
        for k in range(min(g, y - 2), y):
            put(x, k, z, "stone" if k < y - 1 or b.startswith("grass") is False else "dirt")
        put(x, y, z, b)
        for k in range(y + 1, 43):
            if (x + X, k + Y, z + Z) not in new and old(x, k, z) != "air":
                put(x, k, z, "air")
        if b.startswith("grass"):
            put(x, y + 1, z, "snow[layers=" + str(rng.choice([1, 1, 1, 2, 3])) + "]")
    # Remove detached parts of existing trees bridging cut lines.
    for x, z in list(plan):
        if not any(old(x, i, z).endswith("_log") for i in range(h(x, z) + 1, h(x, z) + 5)):
            continue
        for i in range(x - 4, x + 5):
            for j in range(z - 4, z + 5):
                if (i, j) in plan or (i + 21) ** 2 + (j - 33) ** 2 < 10:
                    continue
                if any(old(i, k, j).endswith("_log") for k in range(h(i, j) + 1, h(i, j) + 4)):
                    continue
                for k in range(h(i, j) + 2, 42):
                    if old(i, k, j).endswith(("_leaves", "pinecone", "_log")) or old(i, k, j) == "snow":
                        put(i, k, j, "air")
    # Snowy fir silhouettes frame the space and soften the cuts.
    for i, (x, z) in enumerate(
        [
            (-28, -26),
            (-29, -14),
            (-29, 4),
            (-24, 17),
            (-17, 22),
            (4, 26),
            (20, 21),
            (27, 12),
            (30, 1),
            (29, -12),
            (28, -22),
            (22, -30),
            (17, -34),
            (2, -35),
            (-4, -35),
            (-21, -32),
            (-30, -5),
            (29, -5),
            (26, -28),
            (-30, -20),
        ]
    ):
        y = plan.get((x, z), (h(x, z), "grass_block"))[0]
        size = rng.randint(10, 18)
        for k in range(size + 1):
            r = min(3.55, (size - k) * 0.45 + 0.50) - (k % 3) * 0.48 if size - k >= 2 else 0.48
            if k >= 3:
                for dx in range(-3, 4):
                    for dz in range(-3, 4):
                        if hypot(dx, dz) > r + rng.uniform(-0.35, 0.35) or plaza.limit(x + dx, z + dz) <= 0:
                            continue
                        if (x + dx, z + dz) in paths or plan.get((x + dx, z + dz), (h(x + dx, z + dz),))[
                            0
                        ] >= y + k:
                            continue
                        put(x + dx, y + k, z + dz, plaza.leaf)
                        put(x + dx, y + k + 1, z + dz, "snow[layers=2]")
            put(x, y + k, z, "spruce_log" if k < size - 2 else plaza.leaf)
        put(x, y + size + 1, z, "snow")
    plaza.make(put)
    for x in range(-6, 7):
        for z in range(-6, 7):
            if hypot(x, z) <= 6.4 and (x * 2 + z) % 4 == 0 and new.get((x + X, 66, z + Z), "air") == "air":
                put(x, 1, z, "light[level=12,waterlogged=false]")
    for k in (0, 1, 2):
        put(0, k + 1, 0, "air")
    # The merchant validates this old meeting point before loading the remote cart.
    put(2, 0, -6, "ochre_froglight")
    put(2, 1, -6, "air")
    put(2, 2, -6, "air")
    # A small stand of wind-bent firs between the eastern walk and the slope.
    for x, z, hgt in [(21, -21, 12), (17, -24, 8), (20, -16, 6), (-21, 10, 7), (22, 9, 8)]:
        for dx in range(-2, 3):
            for dz in range(-2, 3):
                if hypot(dx, dz) > 2.4:
                    continue
                put(x + dx, 0, z + dz, "podzol[snowy=true]")
                put(x + dx, 1, z + dz, "snow[layers=3]")
                for t in range(2, hgt):
                    r = min((hgt - t) * 0.61 + 0.55, 2.5) - 0.55 * (t % 2)
                    if hypot(dx, dz) <= r + rng.uniform(-0.24, 0.24):
                        put(x + dx, t, z + dz, plaza.leaf)
                        put(x + dx, t + 1, z + dz, "snow")
        for t in range(1, hgt - 1):
            put(x, t, z, "spruce_log")
        put(x, hgt, z, plaza.leaf)
        put(x, hgt + 1, z, "snow")
    # Keep a softly lit approach without changing the daylight cycle.
    for x, z in [
        (-14, -2),
        (14, -2),
        (-19, -14),
        (-19, -12),
        (18, 1),
        (0, -9),
        (-5, -10),
        (5, -10),
        (0, -25),
        (5, 5),
        (-5, 5),
    ]:
        if new.get((x + X, 68, z + Z), "air") == "air":
            put(x, 3, z, "light[level=14,waterlogged=false]")
    # Never overwrite block entities or man-made player storage.
    groups = defaultdict(dict)
    for p, s in new.items():
        groups[p[0] // 16, p[2] // 16][p] = s
    changes = {}
    # First 22 chunks and final 15 were written one second apart in the release.
    for index, ((cx, cz), g) in enumerate(groups.items()):
        c = deepcopy(chunk(w, cx, cz))
        pal = blocks(c)
        sets = {}
        lookup = {}
        for (x, y, z), s in g.items():
            yy = y // 16
            t = pal[yy]
            if yy not in sets:
                sets[yy] = layers(t)
                lookup[yy] = {str(v): i for i, v in enumerate(t["palette"])}
            a = decode(s)
            key = str(a)
            if key not in lookup[yy]:
                lookup[yy][key] = len(t["palette"])
                t["palette"].append(a)
            sets[yy][y % 16, z % 16, x % 16] = lookup[yy][key]
        for yy, arr in sets.items():
            t = pal[yy]
            t["data"] = pack(arr, max(4, (len(t["palette"]) - 1).bit_length()))
            assert np.array_equal(arr, layers(t))

        def kept(e):
            return tuple(int(e[a]) for a in "xyz") not in g

        assert all(kept(e) for e in c["block_entities"]), [
            (i["id"], i["x"], i["z"]) for i in c["block_entities"] if not kept(i)
        ]
        for field in ("block_entities", "block_ticks", "fluid_ticks"):
            c[field] = n.List[n.Compound](
                [e for e in c[field] if kept(e)]
                + ([extra[p] for p in g if p in extra] if field == "block_entities" else [])
            )
        for key in list(c["Heightmaps"]):
            if not key.endswith("_WG"):
                del c["Heightmaps"][key]
        c.pop("isLightOn", None)
        for sec1 in c["sections"]:
            for key in ("BlockLight", "SkyLight"):
                sec1.pop(key, None)
        key = "region/" + region(cx, cz)
        if key not in changes:
            changes[key] = (w / key).read_bytes()
        changes[key] = replace(
            changes[key] + bytes(-len(changes[key]) % 4096), cx, cz, asraw(c), 1798686470 + (index >= 22)
        )
    for k, v in changes.items():
        (w / k).write_bytes(v)
    ledger = "frost-market.nbt"
    book = n.load(w / ledger)
    assert int(book.get("plaza", 0)) in (0, packpos(1682, 66, -1573))
    book["plaza"] = n.Long(packpos(1664, 66, -1573))
    with gzip.GzipFile(w / ledger, "wb", mtime=1798686471) as stream:
        book.write(stream)
    print(
        len(plan),
        "columns",
        len(new),
        "writes",
        len(groups),
        "chunks",
        len(extra),
        "block entities",
        flush=True,
    )
