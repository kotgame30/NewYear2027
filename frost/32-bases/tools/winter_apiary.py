#!/usr/bin/env python3
"""Build a standalone Minecraft Java 1.21.1 structure for an optional winter apiary.
Only the exporter uses nbtlib. No mods, loot, command blocks or automatic placement.
Usage: python tools/winter_apiary.py PATH/TO/Winter-Apiary-1.21.1.zip
"""
from gzip import compress
from io import BytesIO
import json
from pathlib import Path
import sys
from zipfile import ZipFile, ZipInfo, ZIP_DEFLATED

from nbtlib import Byte, Compound, File, Int, List, String

WIDTH, HEIGHT, DEPTH = 11, 7, 9
STRUCTURE = "data/frostbases/structure/winter_apiary.nbt"


def occupant(pollen=False):
    # No UUID, home coordinates or name, even in a second placement.
    # A worker on the last seconds of its initial trip starts the first harvest.
    return Compound({
        "entity_data": Compound({"id": String("minecraft:bee"),
                                 "HasNectar": Byte(pollen), "PersistenceRequired": Byte(1)}),
        "ticks_in_hive": Int(2280 if pollen else 180),
        "min_ticks_in_hive": Int(2400 if pollen else 600)
    })


def greenhouse():
    states, blocks = [], {}

    def put(x, y, z, name, data=None, **props):
        assert 0 <= x < WIDTH and 0 <= y < HEIGHT and 0 <= z < DEPTH
        state = Compound({"Name": String("minecraft:" + name)})
        if props:
            state["Properties"] = Compound({k: String(str(v).lower()) for k, v in props.items()})
        if state not in states:
            states.append(state)
        block = Compound({"state": Int(states.index(state)), "pos": List[Int]([x, y, z])})
        if data is not None:
            block["nbt"] = data
        blocks[x, y, z] = block

    # A sheltered service porch at the north end. Ground level includes the
    # floor. The public side has no opening to the bees or exposed fire.
    for z in range(DEPTH):
        for x in range(WIDTH):
            inside = 0 < x < 10 and 3 < z < 8
            base = "grass_block" if inside else "spruce_planks" if 0 < x < 10 and z < 3 else "stone_bricks"
            put(x, 0, z, base)
            for y in range(1, HEIGHT):
                put(x, y, z, "air")
    for x in (0, 10):
        for z in range(9):
            for y in range(1, 5):
                if z in (0, 3, 8):
                    put(x, y, z, "stripped_spruce_log", axis="y")
                elif y == 1:
                    put(x, y, z, "stone_bricks")
                elif y == 4:
                    put(x, y, z, "spruce_log", axis="z")
                else:
                    put(x, y, z, "glass")
    for z in (3, 8):
        for x in range(1, 10):
            for y in range(1, 5):
                if y == 4:
                    put(x, y, z, "spruce_log", axis="x")
                elif x in (1, 5, 9):
                    put(x, y, z, "stripped_spruce_log", axis="y")
                elif y == 1 and (z != 3 or x in (3, 7)):
                    put(x, y, z, "birch_planks")
                else:
                    put(x, y, z, "glass")

    for x in range(1, 10):
        put(x, 4, 0, "spruce_log", axis="x")
    for x in (1, 9):
        for y in range(1, 4):
            put(x, y, 0, "stripped_spruce_log")
    for x in (2, 8):
        put(x, 3, 0, "lantern", hanging=True)
        put(x, 1, 0, "spruce_fence")
        put(x, 4, 6, "lantern", hanging=True)
    for x in (3, 7):
        put(x, 0, 3, "campfire", lit=True, facing="north")
        residents = [occupant(x == 3)]
        if x == 7:
            residents.append(occupant())
        hive = Compound({"id": String("minecraft:beehive"), "bees": List[Compound](residents)})
        put(x, 1, 3, "beehive", hive, facing="south", honey_level=4 if x == 3 else 0)
        put(x, 2, 3, "stripped_birch_log", axis="x")
        rows = (["ПАСЕКА", "Пузырёк по", "улью внизу", "Костёр под ним"] if x == 3 else
                ["ЗА СТЕКЛОМ", "Пчёлы и цветы", "Сбор нектара", "в ясный день"])
        sign = Compound({"id": String("minecraft:sign"), "is_waxed": Byte(1),
                         "front_text": Compound({
                             "messages": List[String]([String(json.dumps({"text": r}, ensure_ascii=False)) for r in rows]),
                             "color": String("yellow"), "has_glowing_text": Byte(1)
                         })})
        put(x, 2, 2, "spruce_wall_sign", sign, facing="north")
        put(x, 0, 2, "birch_planks")
        put(x, 4, 2, "lantern", hanging=True)
    for i, (x, z) in enumerate(((1, 4), (1, 6), (2, 5), (2, 7), (3, 6), (4, 5),
                                 (4, 7), (5, 4), (5, 6), (6, 5), (6, 7), (7, 6),
                                 (8, 5), (8, 7), (9, 4), (9, 6))):
        put(x, 1, z, ("dandelion", "poppy", "cornflower", "oxeye_daisy")[i % 4])
    for z in range(DEPTH):
        for x in range(WIDTH):
            if x in (0, 10):
                put(x, 5, z, "spruce_stairs", facing="east" if x == 0 else "west")
            elif x in (1, 5, 9):
                put(x, 5, z, "spruce_log", axis="z")
            elif z in (0, 2, 3, 8):
                put(x, 5, z, "spruce_planks")
            else:
                put(x, 5, z, "glass")
        for x in (1, 5, 9):
            put(x, 6, z, "spruce_slab")
    assert len(blocks) == WIDTH * HEIGHT * DEPTH
    # Full cubes first, support-dependent decorations last.
    def order(k):
        x, y, z = k
        name = states[int(blocks[k]["state"])]["Name"]
        return (name.endswith(("lantern", "poppy", "dandelion", "cornflower", "daisy", "sign")), y, z, x)
    return File({
        "DataVersion": Int(3955), "size": List[Int]([WIDTH, HEIGHT, DEPTH]),
        "palette": List[Compound](states),
        "blocks": List[Compound]([blocks[k] for k in sorted(blocks, key=order)]),
        "entities": List[Compound]()
    })


def export(path):
    body = BytesIO()
    greenhouse().write(body)
    meta = {"pack": {"pack_format": 48, "description": "Зимняя пасека · Только шаблон постройки"}}
    with ZipFile(path, "x") as pack:
        for name, data in [("pack.mcmeta", json.dumps(meta, ensure_ascii=False).encode("utf-8")),
                           (STRUCTURE, compress(body.getvalue(), mtime=0))]:
            pack.writestr(ZipInfo(name), data, compress_type=ZIP_DEFLATED)
    print("frostbases:winter_apiary", WIDTH, HEIGHT, DEPTH, path)


if __name__ == "__main__":
    if len(sys.argv) != 2 or not sys.argv[1].lower().endswith(".zip"):
        raise SystemExit(__doc__)
    export(Path(sys.argv[1]))
