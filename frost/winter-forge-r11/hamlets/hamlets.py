"""Relocate the six homes, including villagers, props and containers."""

from collections import Counter, defaultdict
from copy import deepcopy
import math
import zlib

from readmap import (
    CLEAR,
    GROUND,
    asraw,
    blocks,
    bounds,
    chunk,
    get,
    layers,
    n,
    name,
    np,
    orig,
    pack,
    payload,
    point,
    region,
)

# Preserve the original R13.2 export timestamps for reproducible hashes.
HOMES_TIMESTAMP = 1798682983

ids = dict(
    grinch="green_merchant",
    yeti="yeti_banschik",
    crow="crow_hoarder",
    walrus="walrus_fisherman",
    beaver="beaver_miner",
    sable="sable_tailor",
)
target = dict(
    grinch=(-824, -1496),
    yeti=(1320, 824),
    crow=(3192, -4088),
    walrus=(4072, -1176),
    beaver=(2896, -2526),
    sable=(264, -3768),
)
mapping = {v: k for k, v in ids.items()} | {"crow_counter": "crow", "beaver_prop": "beaver"}
offsets = {k: (x - orig[k][0], z - orig[k][2]) for k, (x, z) in target.items()}


def translated(k, p):
    x, y, z = p
    dx, dz = offsets[k]
    return x + dx, y, z + dz


def state(b, **kw):
    s = n.Compound(Name=n.String("minecraft:" + b))
    if kw:
        s["Properties"] = n.Compound({k: n.String(str(v).lower()) for k, v in kw.items()})
    return s


def replace(data, x, z, raw, timestamp=HOMES_TIMESTAMP):
    b = bytearray(data or bytes(8192))
    k = x % 32 + 32 * (z % 32)
    a = zlib.compress(raw, 6)
    q = (len(a) + 1).to_bytes(4, "big") + b"\x02" + a
    start = len(b) // 4096
    b += q + bytes((-len(q)) % 4096)
    count = len(b) // 4096 - start
    assert 0 < count < 256
    b[k * 4 : k * 4 + 4] = start.to_bytes(3, "big") + bytes([count])
    b[4096 + k * 4 : 4100 + k * 4] = timestamp.to_bytes(4, "big")
    assert zlib.decompress(payload(b, x, z)) == raw
    return bytes(b)


def natural(a):
    return a in CLEAR | GROUND | {
        "water",
        "ice",
        "packed_ice",
        "cave_air",
        "windswept:shale",
        "windswept:pinecone",
        "snow",
        "powder_snow",
    } or a.endswith(("_ore", "_leaves", "_log", "_wood", "_sapling"))


def move(w, write):
    changes = {}
    blocksMoved = {}
    new = {}
    extra = defaultdict(list)
    placed = Counter()

    def save(t, x, z, c):
        key = t + "/" + region(x, z)
        p = w / key
        if key not in changes:
            changes[key] = p.read_bytes() if p.exists() else b""
        changes[key] = replace(changes[key], x, z, asraw(c))

    def setb(p, v, source=False):
        x, y, z = p
        if not source:
            a = chunk(w, x // 16, z // 16)
            assert (
                a["Status"] == "minecraft:initialize_light"
                and not a["InhabitedTime"]
                and not a["block_entities"]
                and not a["entities"]
                and not a["structures"]["starts"]
            )
            before = name(get(w, *p))
            assert natural(before), (p, before)
        new[p] = state(v) if type(v) == str else v

    for k, (x, y, z) in orig.items():
        X, Z = target[k]
        l, r, b, t, u, v = bounds[k]

        def local(i, h, j, a):
            setb((X + i, y + h, Z + j), a)

        def bed(i, j, h):
            for m in range(h - 1, h - 8, -1):
                a = name(get(w, X + i, y + m, Z + j))
                if a in GROUND:
                    break
                local(i, m, j, "dirt" if m < h - 1 else "cobblestone")

        for i in range(l, r + 1):
            for j in range(u, v + 1):
                for h in range(b, t + 1):
                    old = (x + i, y + h, z + j)
                    s = get(w, *old)
                    a = name(s)
                    if k == "grinch" and a != "light":
                        continue
                    if k == "walrus" and not (
                        h == -1 and (j <= 1 or i <= 0) or a in ("lantern", "spruce_slab", "chest")
                    ):
                        continue
                    if k == "sable" and h < -1:
                        continue
                    if k == "beaver":
                        if j <= 0 and h > 6 + int(abs(i) <= 8 and j <= -2) + int(
                            abs(i) <= 5 and -13 <= j <= -4
                        ):
                            continue
                        if j > 0 and h > 3 and a != "spruce_planks":
                            continue
                    if k in ("crow", "yeti") and (
                        a in CLEAR | GROUND - {"mossy_cobblestone"}
                        or a.startswith("windswept:")
                        or a.endswith("_leaves")
                    ):
                        continue
                    if a in ("birch_log", "spruce_log") and k == "beaver":
                        continue
                    blocksMoved[old] = k
                    if k == "walrus":
                        repl = "ice" if h == -1 else "water" if h < -1 else "air"
                    elif k == "beaver":
                        repl = (
                            "stone"
                            if h < -2
                            else "dirt"
                            if h == -2
                            else "grass_block"
                            if h == -1
                            else "snow"
                            if h == 0
                            else "air"
                        )
                    elif k == "crow":
                        repl = "dirt" if h < 1 else "grass_block" if h == 1 else "snow" if h == 2 else "air"
                    elif k == "yeti":
                        repl = "dirt" if h < -1 else "grass_block" if h == -1 else "snow" if h == 0 else "air"
                    elif k == "sable":
                        repl = "snow" if h == -1 else "air"
                    else:
                        repl = "air"
                    setb(old, repl, True)
                    if k not in ("crow", "yeti"):
                        local(i, h, j, s)
                if k in ("yeti", "crow", "sable", "beaver"):
                    floor = {"crow": 2, "yeti": -1, "sable": -1, "beaver": -1}[k]
                    bed(i, j, floor)
                    if k in ("yeti", "crow"):
                        local(i, floor, j, "grass_block")
                        for m in range(floor + 1, t + 1):
                            local(i, m, j, "air")
                        for h in range(b, t + 1):
                            if (x + i, y + h, z + j) in blocksMoved:
                                local(i, h, j, get(w, x + i, y + h, z + j))
                        if (
                            name(new[X + i, y + floor, Z + j]) == "grass_block"
                            and name(new[X + i, y + floor + 1, Z + j]) == "air"
                        ):
                            local(i, floor + 1, j, "snow")
                    if k == "beaver" and j <= 0:
                        top = 6 + int(abs(i) <= 8 and j <= -2) + int(abs(i) <= 5 and -13 <= j <= -4)
                        for m in range(top + 1, 9):
                            local(i, m, j, "air")
                    if k == "beaver" and j > 0:
                        for h in range(4, 9):
                            if (x + i, y + h, z + j) not in blocksMoved:
                                local(i, h, j, "air")
                    for m in range(t + 1, 36):
                        a = name(get(w, X + i, y + m, Z + j))
                        if a != "air":
                            local(i, m, j, "air")
        if k == "beaver":
            # Recessed entrance, with a six-step ramp to the forest on the south side.
            for j in range(7, 14):
                for i in range(-10, 11):
                    step = min(5, j - 7)
                    floor = step - 1
                    for m in range(-1, 15):
                        local(i, m, j, "air" if m > floor else "stone")
                    local(
                        i,
                        floor,
                        j,
                        state(
                            "spruce_stairs",
                            facing="south",
                            half="bottom",
                            shape="straight",
                            waterlogged=False,
                        )
                        if abs(i) <= 2 and j < 13
                        else "cobblestone"
                        if abs(i) <= 3
                        else "grass_block",
                    )
                    if abs(i) > 3:
                        local(i, floor + 1, j, "snow")
                    if abs(i) == 3 and j in [7, 10, 13]:
                        local(i, floor + 1, j, "stripped_spruce_log")
                        local(i, floor + 2, j, "lantern")
        if k == "walrus":
            for i in range(-2, 1):
                for j in range(2, 4):
                    for h in [-2, -3]:
                        if (i, h, j) != (-1, -3, 3):
                            local(i, h, j, "water")
            for j in range(-6, -1):
                for i in range(-2, 2):
                    local(i, -1, j, "spruce_planks")
                    for m in range(0, 5):
                        local(i, m, j, "air")
            for i in [-2, 1]:
                for j in [-5, -2]:
                    local(i, 0, j, "stripped_spruce_log")
                    local(i, 1, j, "lantern")
        if k == "grinch":
            # A wayside trading shelter with a striped awning; the mobile cart is part of the NPC.
            for i in range(-5, 6):
                for j in range(-6, 6):
                    bed(i, j, -1)
                    local(i, -1, j, "spruce_planks" if abs(i) < 5 and -5 < j < 5 else "stripped_dark_oak_log")
                    for h in range(0, 8):
                        local(i, h, j, "air")
                    if abs(i) == 4 and j in (-3, 1, 4):
                        for h in range(6):
                            local(i, h, j, "stripped_spruce_log")
                    if j == 4:
                        for h in range(4):
                            local(
                                i,
                                h,
                                j,
                                "dark_oak_planks" if h != 2 or abs(i) % 3 == 0 else "yellow_stained_glass",
                            )
                    if -4 <= j <= 5:
                        ht = 5 + (5 - abs(i)) // 2
                        local(
                            i,
                            ht,
                            j,
                            ("red_wool" if i % 2 else "white_wool") if j == -4 else "dark_oak_planks",
                        )
                        local(i, ht + 1, j, "snow")
                    if abs(i) == 3 and j in (-3, 3):
                        local(i, 4, j, state("lantern", hanging=True, waterlogged=False))
                        local(i, 5, j, "spruce_planks")
                    if abs(i) == 4 and j == -6:
                        local(i, 0, j, "stripped_spruce_log")
                        local(i, 1, j, "lantern")
            for i in [-2, 2]:
                local(i, 3, -1, state("light", level=13, waterlogged=False))
        if k == "sable":
            for i in range(-6, 7):
                for j in [6, 7]:
                    local(i, -1, j, "spruce_planks")
                    for h in range(15):
                        local(i, h, j, "air")
                    if abs(i) == 5 and j == 6:
                        local(i, 0, j, "stripped_spruce_log")
                        local(i, 1, j, "lantern")
    # Transfer saved sign text, campfire state and inventories with their blocks.
    groups = defaultdict(dict)
    for p, s in new.items():
        groups[p[0] // 16, p[2] // 16][p] = s
    for cx, cz in groups:
        for e in chunk(w, cx, cz)["block_entities"]:
            p = tuple(map(int, (e["x"], e["y"], e["z"])))
            if p not in blocksMoved:
                continue
            dest = translated(blocksMoved[p], p)
            obj = deepcopy(e)
            obj.update(point(*dest))
            extra[dest[0] // 16, dest[2] // 16].append(obj)
            assert name(new[dest]) == name(get(w, *p))
    assert sum(map(len, extra.values())) == 10
    for (cx, cz), g in groups.items():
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
            if str(s) not in lookup[yy]:
                lookup[yy][str(s)] = len(t["palette"])
                t["palette"].append(s)
            sets[yy][y % 16, z % 16, x % 16] = lookup[yy][str(s)]
        for yy, arr in sets.items():
            t = pal[yy]
            t["data"] = pack(arr, max(4, (len(t["palette"]) - 1).bit_length()))
            assert np.array_equal(arr, layers(t))

        def kept(e):
            return tuple(int(e[a]) for a in "xyz") not in g

        for field in ("block_entities", "block_ticks", "fluid_ticks"):
            c[field] = n.List[n.Compound](
                [e for e in c[field] if kept(e)] + (extra[cx, cz] if field == "block_entities" else [])
            )
        for key in list(c["Heightmaps"]):
            if not key.endswith("_WG"):
                del c["Heightmaps"][key]
        c.pop("isLightOn", None)
        for sec1 in c["sections"]:
            for key in ("BlockLight", "SkyLight"):
                sec1.pop(key, None)
        save("region", cx, cz, c)
    # Empty old profession markers cannot keep pointing at the abandoned plots.
    for k in ("sable", "yeti"):
        x, y, z = orig[k]
        p = deepcopy(chunk(w, x // 16, z // 16, "poi"))
        if p:
            for sect in p["Sections"].values():
                sect["Records"] = n.List[n.Compound](
                    [v for v in sect["Records"] if tuple(map(int, v["pos"])) not in blocksMoved]
                )
                sect["Valid"] = n.Byte(0)
            save("poi", x // 16, z // 16, p)
    ent = defaultdict(list)
    for cx, cz in groups:
        obj = deepcopy(chunk(w, cx, cz, "entities"))
        if not obj:
            continue
        for e in list(obj["Entities"]):
            typ = str(e["id"]).split(":")[-1]
            if typ not in mapping:
                continue
            k = mapping[typ]
            x, y, z = map(float, e["Pos"])
            assert math.hypot(x - orig[k][0], z - orig[k][2]) < 12
            pos = translated(k, (x, y, z))
            placed[typ] += 1
            obj["Entities"].remove(e)
            e["Pos"] = n.List[n.Double](pos)
            for key in ("Motion",):
                e[key] = n.List[n.Double]([0.0, 0.0, 0.0])
            ent[math.floor(pos[0] / 16), math.floor(pos[2] / 16)].append(e)
        if len(obj["Entities"]) != len(chunk(w, cx, cz, "entities")["Entities"]):
            save("entities", cx, cz, obj)
    assert sum(placed.values()) == 9 and set(placed) == set(mapping), placed
    for (cx, cz), items in ent.items():
        assert chunk(w, cx, cz, "entities") is None
        save(
            "entities",
            cx,
            cz,
            n.File(
                {
                    "Position": n.IntArray([cx, cz]),
                    "DataVersion": n.Int(3955),
                    "Entities": n.List[n.Compound](items),
                }
            ),
        )
    print(
        w.name,
        len(groups),
        len(new),
        len(changes),
        sum(map(len, changes.values())) // 1024**2,
        "MB",
        flush=True,
    )
    for key, v in changes.items():
        write(w, key, v)
