#!/usr/bin/env python3
"""Build two untouched survival scenes for FrostBases in Minecraft 1.21.1.

No input save, profiles, mod classes, command blocks, functions or scripts in
the resulting worlds. Only level.dat and one standard Anvil region per copy.
Python 3.11+, standard library.
"""
import argparse
from collections import defaultdict, deque
import gzip
import hashlib
import json
from pathlib import Path
import struct
import zlib

VERSION = 3955
SECTOR = 4096
SPAWN = (96, 10, 42)
CORE = (96, 10, 96)
EXCHANGE = (96, 10, 77)


# NBT subset used by this small, self-contained map.
class Byte(int):
    pass


class Long(int):
    pass


class Float(float):
    pass


class Longs(list):
    pass


TAGS = {Byte: 1, int: 3, Long: 4, Float: 5, float: 6, str: 8, list: 9, dict: 10, Longs: 12}


def text(value):
    data = value.encode("utf-8")
    if "\0" in value or any(ord(c) > 65535 for c in value) or len(data) > 65535:
        raise ValueError("Text outside the NBT subset")
    return struct.pack(">H", len(data)) + data


def payload(value):
    kind = TAGS[type(value)]
    if kind == 8:
        return text(value)
    if kind == 10:
        return b"".join(bytes((TAGS[type(v)],)) + text(k) + payload(v) for k, v in value.items()) + b"\0"
    if kind == 12:
        return struct.pack(">i" + "Q" * len(value), len(value), *value)
    if kind == 9:
        item_type = TAGS[type(value[0])] if value else 0
        if not all(TAGS[type(item)] == item_type for item in value):
            raise ValueError("Mixed NBT list")
        return struct.pack(">Bi", item_type, len(value)) + b"".join(map(payload, value))
    return struct.pack({1: ">b", 3: ">i", 4: ">q", 5: ">f", 6: ">d"}[kind], value)


def nbt(contents):
    return b"\x0a\0\0" + payload(contents)


def bits(values, width):
    """1.21 stores whole entries per word, least-significant entry first."""
    packed = Longs()
    per = 64 // width
    for i, index in enumerate(values):
        if not 0 <= index < 1 << width:
            raise ValueError("Packed value overflow")
        if i % per == 0:
            packed.append(0)
        packed[-1] |= index << ((i % per) * width)
    return packed


def level(second):
    layers = [{"block": "minecraft:" + k, "height": h}
              for k, h in (("bedrock", 1), ("stone", 71), ("dirt", 1), ("snow_block", 1))]
    flat = {"type": "minecraft:flat", "settings": {"features": Byte(0), "lakes": Byte(0),
            "biome": "minecraft:snowy_plains", "layers": layers, "structure_overrides": []}}
    dimensions = {
        "minecraft:overworld": {"type": "minecraft:overworld", "generator": flat},
        "minecraft:the_nether": {"type": "minecraft:the_nether", "generator": {
            "type": "minecraft:noise", "settings": "minecraft:nether",
            "biome_source": {"type": "minecraft:multi_noise", "preset": "minecraft:nether"}}},
        "minecraft:the_end": {"type": "minecraft:the_end", "generator": {
            "type": "minecraft:noise", "settings": "minecraft:end",
            "biome_source": {"type": "minecraft:the_end"}}},
    }
    time = 12680 if second else 11720
    data = {
        "LevelName": "Один негатив · " + ("Б / Ночная касса" if second else "А / Проявочная"),
        "version": 19133, "DataVersion": VERSION,
        "Version": {"Name": "1.21.1", "Series": "main", "Id": VERSION, "Snapshot": Byte(0)},
        "Time": Long(time), "DayTime": Long(time), "LastPlayed": Long(1798243200000),
        "SpawnX": SPAWN[0], "SpawnY": SPAWN[1], "SpawnZ": SPAWN[2], "SpawnAngle": Float(0),
        "GameType": 0, "Difficulty": Byte(2), "allowCommands": Byte(0), "hardcore": Byte(0),
        "initialized": Byte(1), "raining": Byte(0), "thundering": Byte(0),
        "DragonFight": {"NeedsStateScanning": Byte(1), "DragonKilled": Byte(0), "PreviouslyKilled": Byte(0)},
        "ScheduledEvents": [],
        "GameRules": {"doMobSpawning": "false", "doPatrolSpawning": "false", "doTraderSpawning": "false",
                      "doDaylightCycle": "false", "doWeatherCycle": "false", "spawnRadius": "0"},
        "DataPacks": {"Enabled": ["create:dynamic_data", "vanilla", "mod_data"],
                      "Disabled": ["bundle", "trade_rebalance"]},
        "WorldGenSettings": {"seed": Long(132701 + int(second)), "bonus_chest": Byte(0),
                             "generate_features": Byte(0), "dimensions": dimensions},
    }
    return gzip.compress(nbt({"Data": data}), compresslevel=9, mtime=0)


def state(name, **props):
    record = {"Name": "minecraft:" + name}
    if props:
        record["Properties"] = {k: str(v).lower() for k, v in props.items()}
    return record


def section(y, updates):
    blocks = ["air"] * SECTOR
    if y < 0:
        blocks = ["stone"] * SECTOR
        if y == -4:
            blocks[:256] = ["bedrock"] * 256
    elif y == 0:
        blocks = ["stone"] * 2048 + ["dirt"] * 256 + ["snow_block"] * 256 + ["air"] * 1536
    for index, key in updates.items():
        blocks[index] = key
    palette = dict.fromkeys(blocks)
    entries = []
    for i, key in enumerate(palette):
        palette[key] = i
        entries.append(state(key) if isinstance(key, str) else state(key[0], **dict(key[1])))
    packed = {"palette": entries}
    if len(entries) > 1:
        packed["data"] = bits((palette[b] for b in blocks), max(4, (len(entries) - 1).bit_length()))
    return {"Y": Byte(y), "block_states": packed, "biomes": {"palette": ["minecraft:snowy_plains"]}}


def chunk(x, z, changes, entities):
    # Missing heightmaps are recomputed by the game. The absent lighting
    # arrays and isLightOn=false request a real sky and block light pass.
    return nbt({
        "DataVersion": VERSION, "Status": "minecraft:full", "xPos": x, "zPos": z, "yPos": -4,
        "InhabitedTime": Long(0), "LastUpdate": Long(0), "isLightOn": Byte(0),
        "sections": [section(y, changes.get(y, {})) for y in range(-4, 20)],
        "structures": {"starts": {}, "References": {}}, "PostProcessing": [[] for _ in range(24)],
        "block_ticks": [], "fluid_ticks": [], "block_entities": entities,
    })


def region(scene):
    changes = defaultdict(lambda: defaultdict(dict))
    entities = defaultdict(list)
    for (x, y, z), key in scene.blocks.items():
        if not 0 <= x < 512 or not 0 <= z < 512 or not -64 <= y < 320:
            raise ValueError("Coordinates outside r.0.0.mca")
        changes[x >> 4, z >> 4][y >> 4][(x & 15) + 16 * (z & 15) + 256 * (y & 15)] = key
    for (x, _, z), entity in scene.entities.items():
        entities[x >> 4, z >> 4].append(entity)
    out = bytearray(SECTOR * 2)
    for x, z in sorted(changes):
        compressed = zlib.compress(chunk(x, z, changes[x, z], entities[x, z]), level=9)
        record = struct.pack(">IB", len(compressed) + 1, 2) + compressed
        record += bytes(-len(record) % SECTOR)
        struct.pack_into(">I", out, 4 * (x + 32 * z), (len(out) // SECTOR << 8) | (len(record) // SECTOR))
        out.extend(record)
    return bytes(out)


def item(slot, name, count=1, **components):
    result = {"Slot": Byte(slot), "id": name, "count": count}
    if components:
        result["components"] = {"minecraft:" + k: v for k, v in components.items()}
    return result


def kit(slot, name, count=1):
    # The same public item components as the standard survival recipe.
    # No block_entity_data, owner, UUIDs, grants or active modes.
    extras = {"custom_data": {"remaining_fe": 150000}} if name == "battery" else {}
    return item(slot, "frostbases:" + name, count, block_state={"series": "standard"},
                custom_model_data=1, **extras)


def notebook(slot, *pages):
    if any(len(page) > 230 for page in pages):
        raise ValueError("Keep the pocket guide short")
    return item(slot, "minecraft:writable_book", writable_book_content={"pages": list(pages)})


def component(label):
    return json.dumps({"text": label}, ensure_ascii=False, separators=(",", ":"))


class Scene:
    def __init__(self, second=False):
        self.second = second
        self.blocks = {}
        self.entities = {}
        self.facing = -1 if second else 1
        self.orange = (self.x(-12), 10, 74)
        self.cyan = (self.x(0), 10, 74)
        self.bell = 85 if second else 81
        self.line = (["dummy", "ratchet", "lens", "beam", "viewer"] if second
                     else ["viewer", "dummy", "lens", "beam", "lancer"])
        self.gun = "Трещотка" if second else "Заслон"
        self.street()
        self.studio()
        self.counters()
        self.verify()

    def x(self, offset):
        return 96 + self.facing * (6 + offset)

    def put(self, x, y, z, name, **props):
        if (x, y, z) in self.entities:
            raise ValueError(f"Would replace a container or sign at {(x,y,z)}")
        self.blocks[x, y, z] = (name, tuple(sorted(props.items()))) if props else name

    def fill(self, x, y, z, xx, yy, zz, name, **props):
        for i in range(min(x, xx), max(x, xx) + 1):
            for j in range(min(y, yy), max(y, yy) + 1):
                for k in range(min(z, zz), max(z, zz) + 1):
                    self.put(i, j, k, name, **props)

    def entity(self, x, y, z, name, **fields):
        self.entities[x, y, z] = dict(id="minecraft:" + name, x=x, y=y, z=z, **fields)

    def sign(self, x, y, z, *lines, color="white", face="north"):
        if len(lines) > 4 or any(len(s) > 14 for s in lines):
            raise ValueError(f"Sign too long {lines}")
        self.put(x, y, z, "spruce_wall_sign", facing=face, waterlogged=False)
        front = {"messages": [component(s) for s in (*lines, *[""] * (4 - len(lines)))],
                 "color": color, "has_glowing_text": Byte(1)}
        self.entity(x, y, z, "sign", front_text=front, is_waxed=Byte(1),
                    back_text={"messages": [component("")] * 4, "color": "black", "has_glowing_text": Byte(0)})

    def barrel(self, pos, label, contents):
        x, y, z = pos
        slots = {i["Slot"] for i in contents}
        if len(slots) != len(contents) or any(not 0 <= s < 27 for s in slots):
            raise ValueError("Invalid fixture slots")
        self.put(x, y, z, "barrel", facing="north", open=False)
        self.entity(x, y, z, "barrel", Items=contents, CustomName=component(label))

    def lamp(self, x, z):
        self.put(x, 10, z, "polished_tuff")
        self.fill(x, 11, z, x, 12, z, "spruce_fence", east=False, west=False,
                  north=False, south=False, waterlogged=False)
        self.put(x, 13, z, "ochre_froglight", axis="y")
        self.put(x, 14, z, "dark_prismarine_slab", type="bottom", waterlogged=False)

    def tree(self, x, z, h):
        for layer in range(3, h + 1):
            radius = min((h + 2 - layer) // 2, 2 if layer % 2 == 0 else 3)
            for dx in range(-radius, radius + 1):
                for dz in range(-radius, radius + 1):
                    if abs(dx) + abs(dz) > radius + 1:
                        continue
                    self.put(x + dx, 9 + layer, z + dz, "spruce_leaves",
                             distance=1, persistent=True, waterlogged=False)
                    if layer == h or max(abs(dx), abs(dz)) == radius:
                        self.put(x + dx, 10 + layer, z + dz, "snow", layers=1)
        self.fill(x, 10, z, x, 7 + h, z, "spruce_log", axis="y")

    def street(self):
        for x in (74, 81, 89, 104, 112, 120):
            for z in range(34, 123, 10):
                if 62 <= z < 113 and 80 < x < 111:
                    continue
                self.tree(x + (z // 10 + x) % 3, z + x % 4, 7 + (x * z) % 5)
        for side in (-1, 1):
            # Two frozen canals under the apron and the service bridge.
            self.fill(96 + 5 * side, 9, 47, 96 + 12 * side, 9, 68, "packed_ice")
            self.fill(96 + 6 * side, 9, 49, 96 + 8 * side, 9, 65, "blue_ice")
            for z in (44, 55, 62):
                self.lamp(96 + 4 * side, z)
            self.lamp(96 + 8 * side, 69)
            for z in range(46, 68):
                if z % 3:
                    self.put(96 + side * 4, 10, z, "spruce_slab", type="bottom", waterlogged=False)
        self.fill(93, 9, 39, 99, 9, 76, "spruce_planks")
        self.fill(95, 9, 39, 97, 9, 76, "stripped_spruce_log", axis="z")
        for z in range(47, 70, 5):
            for x in (94, 98):
                self.put(x, 9, z, "ochre_froglight", axis="y")
                self.put(x, 10, z, "orange_carpet")
        # A small awning and a giant camera silhouette. The path stays open.
        for x in (93, 99):
            self.fill(x, 10, 52, x, 15, 52, "dark_oak_log", axis="y")
            self.put(x, 12, 51, "ochre_froglight", axis="z")
        self.fill(92, 14, 52, 100, 15, 52, "waxed_oxidized_copper")
        self.fill(92, 16, 51, 100, 16, 53, "snow_block")
        self.fill(95, 14, 51, 97, 16, 51, "polished_blackstone")
        self.put(96, 15, 51, "sea_lantern")
        self.put(96, 15, 50, "blue_stained_glass")
        self.put(94, 15, 51, "ochre_froglight", axis="z")
        self.sign(97, 13, 51, "ОДИН", "НЕГАТИВ", "Двое", "Один лист", color="yellow")
        self.sign(95, 13, 51, "По бочке", "на игрока", "Прочтите", "тетради", color="light_blue")
        for x in (95, 97):
            self.put(x, 13, 52, "dark_oak_planks")
        self.fill(86, 9, 70, 106, 9, 81, "tuff_bricks")
        for x, color in ((self.cyan[0], "cyan"), (self.orange[0], "orange")):
            self.fill(x, 9, 71, 96, 9, 71, color + "_concrete")
            self.fill(x, 9, 71, x, 9, 73, color + "_concrete")
            self.fill(x - 2, 10, 75, x + 2, 13, 75, "stripped_spruce_log", axis="y")
            self.fill(x - 2, 13, 72, x + 2, 13, 75, color + "_wool")
            self.fill(x - 2, 14, 72, x + 2, 14, 75, "snow_block")
            for edge in (-2, 2):
                self.fill(x + edge, 10, 73, x + edge, 12, 73, "dark_oak_log", axis="y")
            self.put(x, 13, 73, "ochre_froglight", axis="y")
            self.fill(x - 1, 10, 74, x + 1, 10, 74, "spruce_planks")
        self.fill(95, 10, 78, 97, 11, 78, "waxed_cut_copper")
        self.fill(95, 12, 78, 97, 12, 78, "dark_oak_slab", type="bottom", waterlogged=False)
        self.put(95, 11, 77, "lantern", hanging=False, waterlogged=False)
        self.put(95, 10, 77, "polished_tuff")
        self.sign(96, 11, 77, "СДАЧА", "КАДРОВ", "Лист сюда", "↓", color="yellow")

    def counters(self):
        lineup = [kit(3 + i, name) for i, name in enumerate(self.line)]
        self.barrel(self.orange, "Фотомастер · прочитай тетрадь", [
            kit(0, "core"), kit(1, "battery"), kit(2, "cable", 5), *lineup,
            item(8, "frostbases:round", 2), item(9, "frostbases:spanner"), item(10, "minecraft:paper"),
            item(11, "frostbases:tester"), item(12, "minecraft:bread", 3),
            notebook(17,
                "ФОТОМАСТЕР\n\nИди по рыжей дорожке к золоту. Поставь ядро. ПКМ, «Закрепить».\n\nМонтируй приборы с белой полосы. Стой лицом к вывескам.",
                "ПИТАНИЕ\n\nАккумулятор на синий квадрат. Пять кабелей на медь и красный квадрат.\n\nНа красном «" + self.gun + "» СВЕРХУ на кабель. Другие приборы перед кабелями. Смотри на вывески.",
                "ОХРАНА\n\nКлючом открой муляж и нажми «Запустить».\n\nОба готовы к бою? Подай заряды в правый лоток с тыла установки. Ключом выбери «Охрана», затем «Взвести».",
                "ПОСЛЕДНИЙ ЛИСТ\n\nУ монитора нажми «Автокадр». Встань на узор и позвони в колокол.\n\nБеги к монитору. Нажми «Снять лист». Неси в общую бочку или предложи сделку."),
        ])
        self.barrel(self.cyan, "Разведка · прочитай тетрадь", [
            item(0, "minecraft:shield"), item(1, "minecraft:bread", 3), item(2, "frostbases:cutters"),
            item(3, "minecraft:snowball", 4), item(4, "minecraft:spyglass"),
            notebook(8,
                "РАЗВЕДКА\n\nИди по синей линии к окну. Встань на голубой квадрат. Жди колокола.\n\nЗа аметистом работает световая нить. Пересеки её, чтобы камера сделала снимок.",
                "ПОД ЗАЩИТОЙ\n\nНа первый щелчок подними щит и смотри на ствол. Уйди за укрытие.\n\nЕсли хочешь подобраться с тыла, снаружи есть боковой вход. До звонка туда не заходи.",
                "ЛОТОК\n\nУ монитора освободи обе руки. Присядь и удерживай ПКМ на листе внизу около секунды. Не двигайся. Открой снимок ПКМ в воздухе.\n\nОтнеси его в общую бочку или назови свою цену."),
        ])
        self.barrel(EXCHANGE, "Негатив · один экземпляр", [])
        self.sign(self.orange[0], 11, 74, "ФОТОМАСТЕР", "ПКМ по бочке", "Ядро на золото", "↓", color="orange")
        self.sign(self.cyan[0], 11, 74, "РАЗВЕДКА", "Щит и тетрадь", "Жди звонка", "↓", color="light_blue")


    def studio(self):
        x = self.x
        ink = "deepslate_tiles" if self.second else "bricks"
        edge = "waxed_cut_copper" if self.second else "waxed_oxidized_cut_copper"
        self.fill(x(-12), 9, 80, x(10), 9, 108, "polished_tuff")
        self.fill(x(-9), 9, 88, x(6), 9, 105, "spruce_planks")
        self.fill(x(-9), 10, 88, x(6), 15, 88, ink)
        self.fill(x(-9), 10, 105, x(6), 15, 105, ink)
        for wall in (-9, 6):
            self.fill(x(wall), 10, 88, x(wall), 15, 105, ink)
            for z in range(90, 105, 4):
                self.fill(x(wall), 11, z, x(wall), 13, z + 1, "light_blue_stained_glass")
                self.fill(x(wall), 10, z - 1, x(wall), 15, z - 1, "dark_oak_log", axis="y")
        self.fill(x(-10), 16, 87, x(7), 16, 106, edge)
        self.fill(x(-10), 17, 87, x(7), 17, 106, "snow_block")
        self.fill(x(-4), 16, 90, x(3), 17, 102, "cyan_stained_glass")
        self.fill(x(-3), 17, 91, x(2), 17, 101, "glass")
        for z in (89, 94, 99, 104):
            self.fill(x(-8), 15, z, x(5), 15, z, "stripped_dark_oak_log", axis="x")
            for u in (-6, -2, 2, 5):
                self.put(x(u), 14, z, "lantern", hanging=True, waterlogged=False)
        # A long backlit film strip on the facade, alternating opaque frames.
        self.fill(x(-9), 13, 87, x(6), 15, 87, "polished_blackstone")
        for u in range(-8, 6):
            if u % 2:
                for y in (13, 15):
                    self.put(x(u), y, 87, "ochre_froglight", axis="z")
            self.put(x(u), 14, 87, "verdant_froglight" if u % 4 else "sea_lantern", axis="z")
            self.put(x(u), 14, 86, "orange_stained_glass" if u < -2 else "cyan_stained_glass")
        # Orange registration alcove and a blue blind safe from the gun
        # while the other player installs it. No starting gate is locked.
        self.fill(x(-7), 10, 88, x(-5), 12, 88, "air")
        self.fill(x(2), 10, 88, x(4), 12, 88, "air")
        self.fill(x(-2), 11, 88, x(1), 12, 88, "cyan_stained_glass")
        for u in (-8, -4, 1, 5):
            self.fill(x(u), 10, 87, x(u), 12, 87, edge)
        # Both routes go around the inner side of the stall, without
        # crossing the other trail or disappearing under the public barrel.
        for u, turn, color in ((-9, 79, "orange_concrete"), (-3, 80, "cyan_concrete")):
            self.fill(x(u), 9, 71, x(u), 9, turn, color)
            self.fill(x(u), 9, turn, x(u + 3), 9, turn, color)
        self.fill(96, 9, 79, 96, 9, 95, "orange_concrete")
        self.fill(x(0), 9, 80, x(0), 9, 86, "cyan_concrete")
        self.put(x(0), 9, 86, "light_blue_concrete")
        self.sign(x(0), 12, 87, "СТАРТ", "Жди звонка", "Щит к стволу", "Ищи нить", color="light_blue")
        z = self.bell
        self.fill(x(-8), 9, z - 2, x(-6), 9, z - 2, "orange_concrete")
        self.put(x(-8), 9, z - 2, "orange_glazed_terracotta", facing="north")
        self.put(x(-8), 9, z, "waxed_cut_copper")
        self.put(x(-8), 10, z, "bell", facing="north", attachment="floor", powered=False)
        self.entity(x(-8), 10, z, "bell")
        self.fill(x(-9), 10, z + 1, x(-9), 11, z + 1, edge)
        self.sign(x(-9), 11, z, "СТАРТ", "Лист готов?", "Встань на узор", "и позвони", color="orange")
        self.put(96, 9, 96, "gold_block")
        self.fill(x(-7), 10, 97, x(-5), 12, 97, "dark_oak_planks")
        self.put(96, 12, 97, "ochre_froglight", axis="z")
        self.sign(96, 12, 96, "1 · ЯДРО", "ПКМ", "Закрепить", "↓", color="yellow")
        self.fill(x(-5), 9, 96, x(-3), 9, 96, "orange_concrete")
        self.fill(x(-3), 9, 97, x(3), 9, 97, "white_concrete")
        # Amethyst occupies the actual reflector voxel. All seven cells
        # between the thread and this end post stay traversable.
        self.put(x(1), 10, 92, "amethyst_block")
        self.fill(x(1), 9, 93, x(1), 9, 96, "lime_concrete")
        self.fill(x(1), 9, 98, x(1), 9, 99, "lime_concrete")
        self.fill(x(1), 11, 92, x(1), 12, 92, "purple_stained_glass")
        self.put(x(1), 13, 92, "pearlescent_froglight", axis="y")
        self.fill(x(-3), 9, 101, x(2), 9, 101, "waxed_cut_copper")
        self.put(x(-3), 9, 101, "blue_concrete")
        self.fill(x(-4), 13, 102, x(3), 13, 102, "dark_oak_planks")
        self.fill(x(-4), 14, 102, x(3), 14, 102, "ochre_froglight", axis="y")
        for u in (-4, 3):
            self.fill(x(u), 10, 102, x(u), 13, 102, edge)
        self.sign(x(-3), 13, 101, "2 · СИНИЙ", "Аккумулятор", "5 проводов", "рядом", color="light_blue")
        labels = {
            "viewer": ("yellow", "Монитор", "Автокадр"),
            "beam": ("lime", "Нить", "К аметисту"),
            "dummy": ("white", "Муляж", "Запустить"),
            "lens": ("light_blue", "Камера", "К проходу"),
            "lancer": ("red", "Заслон", "На провод"),
            "ratchet": ("red", "Трещотка", "На провод"),
        }
        for u, name in enumerate(self.line, start=-2):
            color, label, action = labels[name]
            self.put(x(u), 9, 101 if color == "red" else 100, color + "_concrete")
            self.sign(x(u), 13, 101, "3", label, action, "↓", color=color)
        self.sign(x(-4), 11, 101, "Встань на", "белую полосу", "Лицом сюда", color="yellow")
        self.sign(x(3), 11, 101, "Заряды", "подай сзади", "в правый лоток", color="red")
        # A side passage gets a raider behind the line without tripping
        # the beam. The rematch changes the approach, post and gun ranges.
        if self.second:
            self.fill(x(-9), 10, 99, x(-9), 11, 100, "air")
            self.fill(x(-8), 10, 99, x(-6), 12, 99, "bookshelf")
            self.fill(x(-5), 10, 90, x(-4), 12, 93, "dark_oak_planks")
            self.fill(x(-1), 10, 93, x(0), 11, 94, "bookshelf")
            self.fill(x(3), 10, 95, x(4), 11, 96, "tuff_bricks")
            self.fill(x(-10), 9, 88, x(-10), 9, 100, "dark_prismarine")
            self.fill(x(-7), 10, 101, x(-6), 11, 102, "bookshelf")
            self.lamp(x(-11), 99)
        else:
            self.fill(x(6), 10, 101, x(6), 11, 102, "air")
            self.fill(x(4), 10, 101, x(4), 12, 103, "spruce_planks")
            self.fill(x(3), 10, 92, x(4), 11, 93, "stripped_spruce_log", axis="y")
            self.fill(x(-3), 10, 92, x(-2), 12, 95, "waxed_oxidized_cut_copper")
            self.fill(x(7), 9, 88, x(7), 9, 102, "dark_prismarine")
            self.lamp(x(8), 101)
        # A camera developer's tiny darkroom and chimney on the skyline.
        self.fill(x(-7), 17, 101, x(-6), 21, 102, "bricks")
        self.fill(x(-7), 20, 101, x(-6), 20, 102, "red_nether_bricks")
        self.fill(x(-7), 22, 101, x(-6), 22, 102, "snow_block")
        for u in (-10, 5):
            self.lamp(x(u), 85)
        for u in (-7, 4):
            self.fill(x(u), 10, 104, x(u + 1), 10, 104, "dark_oak_planks")
            self.put(x(u), 11, 104, "lantern", hanging=False, waterlogged=False)


    def verify(self):
        def free(x, z):
            return all(self.blocks.get((x, y, z), "air") == "air" for y in (10, 11))

        def insist(ok, message):
            if not ok:
                raise ValueError(message)

        insist(free(96, 96) and CORE[2] - SPAWN[2] > 24 + 24, "Spawn or core")
        pads = [(self.x(u), 100) for u in range(-2, 3)] + [(self.x(u), 101) for u in range(-3, 3)]
        insist(all(free(*pos) for pos in pads), "Blocked mount")
        insist(all(free(self.x(1), z) for z in range(93, 100)), "Beam obstructed")
        insist(self.blocks[self.x(1), 10, 92] == "amethyst_block", "Missing reflector")
        for (x, y, z), e in self.entities.items():
            insist(e["id"] in {"minecraft:bell", "minecraft:sign", "minecraft:barrel"}, "Unexpected device")
            if e["id"] == "minecraft:sign":
                insist((x, y, z + 1) in self.blocks, "Unsupported sign")
        contents = [i for e in self.entities.values() for i in e.get("Items", [])]
        for name, count in (("minecraft:paper", 1), ("frostbases:core", 1), ("frostbases:round", 2),
                            ("frostbases:cable", 5), ("frostbases:viewer", 1)):
            insist(sum(i["count"] for i in contents if i["id"] == name) == count, "Wrong supply " + name)
        blocked = set(pads + [(96, 96)])
        seen = {(SPAWN[0], SPAWN[2])}
        queue = deque(seen)
        while queue:
            x, z = queue.popleft()
            for cell in ((x - 1, z), (x + 1, z), (x, z - 1), (x, z + 1)):
                if (80 <= cell[0] <= 112 and 40 <= cell[1] <= 106 and cell not in blocked
                        and cell not in seen and free(*cell)):
                    queue.append(cell)
                    seen.add(cell)
        for goal in [(90, 73), (102, 73), (96, 76), (96, 95), (self.x(0), 86), (self.x(-8), self.bell - 2),
                     (self.x(1), 95), (self.x(-2), 98), (self.x(2), 98), (self.x(2), 103)]:
            insist(goal in seen, f"No route to {goal}")


def build(out):
    scenes = {}
    for second, name in enumerate(("Negative-A", "Negative-B")):
        scene = Scene(bool(second))
        scenes[name] = {"level.dat": level(second), "region/r.0.0.mca": region(scene)}
    out.mkdir()
    receipt = []
    for name, files in scenes.items():
        folder = out / name
        folder.mkdir()
        (folder / "region").mkdir()
        for filename, blob in files.items():
            path = folder / filename
            with path.open("xb") as stream:
                stream.write(blob)
            digest = hashlib.sha256(path.read_bytes()).hexdigest()
            if digest != hashlib.sha256(blob).hexdigest():
                raise OSError("Verification failed")
            receipt.append(f"{digest}  {name}/{filename}\n")
    with (out / "SHA256SUMS.txt").open("xb") as stream:
        stream.write("".join(receipt).encode("ascii"))
    print("".join(receipt), end="")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("out", type=Path, help="new directory for Negative-A, Negative-B and SHA256SUMS.txt")
    build(parser.parse_args().out)
