"""Offline checks for the two untouched Duel templates, without nbtlib."""
from collections import Counter
import gzip
import heapq
import io
import math
import struct
import unittest
import zlib

import duel_world as duel


def parse(data):
    stream = io.BytesIO(data)

    def number(code):
        return struct.unpack(">" + code, stream.read(struct.calcsize(">" + code)))[0]

    def string():
        return stream.read(number("H")).decode("utf-8")

    def read(kind):
        if kind == 8:
            return string()
        if kind == 9:
            sub = number("B")
            return [read(sub) for _ in range(number("i"))]
        if kind == 10:
            result = {}
            while sub := number("B"):
                name = string()
                result[name] = read(sub)
            return result
        if kind == 12:
            return [number("Q") for _ in range(number("i"))]
        return number({1: "b", 3: "i", 4: "q", 5: "f", 6: "d"}[kind])

    if number("B") != 10 or string():
        raise ValueError("Unnamed root compound expected")
    result = read(10)
    if stream.read():
        raise ValueError("Trailing bytes")
    return result


def decode_chunks(raw):
    for i in range(1024):
        offset = 4096 * int.from_bytes(raw[i * 4:i * 4 + 3], "big")
        if not offset:
            continue
        length, compression = struct.unpack_from(">IB", raw, offset)
        if length + 4 > 4096 * raw[4 * i + 3] or compression != 2:
            raise ValueError("Invalid Anvil header")
        data = parse(zlib.decompress(raw[offset + 5:offset + 4 + length]))
        if i != data["xPos"] + 32 * data["zPos"]:
            raise ValueError("Incorrect region location index")
        yield data


def at(chunks, x, y, z):
    section, = [s for s in chunks[x // 16, z // 16]["sections"] if s["Y"] == y // 16]
    states = section["block_states"]
    palette = states["palette"]
    width = max((len(palette) - 1).bit_length(), 4)
    point = y % 16 * 256 + z % 16 * 16 + x % 16
    word, bit = divmod(point, 64 // width)
    index = 0 if len(palette) == 1 else states["data"][word] >> (bit * width) & ((1 << width) - 1)
    return palette[index]["Name"]


def approach(scene, scout):
    """Shortest floor route to a comfortable direct reach of the monitor.

    Both participants start on their coloured marks. The scout must trip
    the beam. The photographer must run from the bell. Diagonal walking is
    allowed but clipping wall corners is not. Shots, shield use, button
    timings, aiming skill and the time spent taking the sheet are separate.
    """
    x = scene.x
    monitor = x(scene.line.index("viewer") - 2)
    closed = {(x(u), 101) for u in range(-3, 3)} | {(96, 96)}
    closed.update((x(u), 100) for u, item in enumerate(scene.line, -2) if item not in ("ratchet", "lancer"))

    def clear(a, b):
        return (82 <= a <= 111 and 73 <= b <= 104 and (a, b) not in closed and
                all(scene.blocks.get((a, y, b), "air") == "air" for y in (10, 11)))

    start = (x(0), 86) if scout else (x(-8), scene.bell - 2)
    queue, seen = [(0.0, *start, not scout)], set()
    while queue:
        distance, a, b, crossed = heapq.heappop(queue)
        if (a, b, crossed) in seen:
            continue
        seen.add((a, b, crossed))
        if crossed and 97 <= b < 100 and abs(a - monitor) <= 1:
            return distance
        for da in (-1, 0, 1):
            for db in (-1, 0, 1):
                p, q = a + da, b + db
                if not (da or db) or not clear(p, q):
                    continue
                if da and db and not (clear(p, b) and clear(a, q)):
                    continue
                call = crossed or (p == x(1) and 93 <= q < 100)
                heapq.heappush(queue, (distance + math.hypot(da, db), p, q, call))
    raise AssertionError("No unobstructed route")


class DuelTest(unittest.TestCase):
    def test_normal_survival_without_history(self):
        for second in (False, True):
            raw = gzip.decompress(duel.level(second))
            data = parse(raw)["Data"]
            self.assertEqual(data["DataVersion"], 3955)
            self.assertEqual((data["GameType"], data["Difficulty"], data["allowCommands"]), (0, 2, 0))
            self.assertFalse(data["ScheduledEvents"])
            self.assertNotIn("Player", data)
            self.assertIn("DragonFight", data)
            self.assertGreater(abs(data["SpawnZ"] - duel.CORE[2]), 48)
            self.assertEqual(data["WorldGenSettings"]["dimensions"]["minecraft:overworld"]["generator"]["type"],
                             "minecraft:flat")

    def test_read_back_every_chunk(self):
        for second in (False, True):
            scene = duel.Scene(second)
            native = duel.region(scene)
            self.assertEqual(native, duel.region(duel.Scene(second)))
            chunks = {(c["xPos"], c["zPos"]): c for c in decode_chunks(native)}
            entities = []
            for ch in chunks.values():
                self.assertEqual(ch["Status"], "minecraft:full")
                self.assertNotIn("neoforge:attachments", ch)
                for section in ch["sections"]:
                    self.assertTrue(all(b["Name"].startswith("minecraft:") and "command_block" not in b["Name"]
                                        for b in section["block_states"]["palette"]))
                entities.extend(ch["block_entities"])
            self.assertEqual(Counter(e["id"] for e in entities),
                             {"minecraft:bell": 1, "minecraft:sign": 16, "minecraft:barrel": 3})
            for pos, key in scene.blocks.items():
                self.assertEqual(at(chunks, *pos), "minecraft:" + (key if isinstance(key, str) else key[0]))
            for entity in entities:
                self.assertEqual(entity, scene.entities[entity["x"], entity["y"], entity["z"]])
            self.assertEqual(at(chunks, 96, 9, 96), "minecraft:gold_block")
            self.assertEqual(at(chunks, scene.x(1), 10, 92), "minecraft:amethyst_block")
            self.assertEqual(at(chunks, scene.x(-1 if second else 2), 9, 101), "minecraft:red_concrete")

    def test_real_supplies_and_alternate_route(self):
        a, b = duel.Scene(), duel.Scene(True)
        self.assertNotEqual(a.line, b.line)
        for template in (a, b):
            contents = [stack for e in template.entities.values() for stack in e.get("Items", [])]
            self.assertEqual(sum(s["count"] for s in contents if s["id"] == "minecraft:paper"), 1)
            self.assertFalse(template.entities[duel.EXCHANGE]["Items"])
            charged = [s for s in contents if "minecraft:custom_data" in s.get("components", {})]
            self.assertEqual(len(charged), 1)
            self.assertEqual(charged[0]["id"], "frostbases:battery")
            self.assertEqual(charged[0]["components"]["minecraft:custom_data"], {"remaining_fe": 150000})
            self.assertTrue(all("minecraft:block_entity_data" not in s.get("components", {}) for s in contents))
        self.assertEqual(a.blocks[a.x(6), 10, 101], "air")
        self.assertEqual(b.blocks[b.x(-9), 10, 100], "air")

    def test_coloured_trails_and_race(self):
        for scene in (duel.Scene(), duel.Scene(True)):
            self.assertEqual(sum(v == "gold_block" for v in scene.blocks.values()), 1)
            for pos, trail, end in ((scene.orange, "orange_concrete", (96, 95)),
                                    (scene.cyan, "cyan_concrete", (scene.x(0), 85))):
                first = (pos[0], pos[2] - 1)
                seen, queue = {first}, [first]
                while queue:
                    a, b = queue.pop()
                    for p, q in ((a - 1, b), (a + 1, b), (a, b - 1), (a, b + 1)):
                        tile = scene.blocks.get((p, 9, q))
                        if isinstance(tile, tuple):
                            tile = tile[0]
                        if (p, q) in seen or tile not in (trail, "orange_glazed_terracotta"):
                            continue
                        if any(scene.blocks.get((p, y, q), "air") != "air" for y in (10, 11)):
                            continue
                        seen.add((p, q))
                        queue.append((p, q))
                self.assertIn(end, seen)
            # The scout spends another second crouched at the tray.
            lead = approach(scene, False) - approach(scene, True)
            self.assertGreater(lead, 5)
            self.assertLess(lead, 7)


if __name__ == "__main__":
    unittest.main()
