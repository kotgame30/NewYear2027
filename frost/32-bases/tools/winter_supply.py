#!/usr/bin/env python3
"""Aggregate supply on the distributed Frost1211 template, never a play save.
python tools/winter_supply.py PATH/TO/Frost1211.zip  (nbtlib, numpy).
Outputs only counts. Does not read containers, inventories or entity regions.
"""
from collections import Counter
import gzip
import hashlib
from io import BytesIO
import json
from pathlib import Path
import random
import sys
import zlib
from zipfile import ZipFile

import nbtlib
import numpy as np

WORLD = "a4a352010ffd63c53158869b6742e055c9bfdab2ada85f2d8a64be3c7b577ffd"
ORE = ("iron", "copper", "redstone", "diamond", "gold", "lapis", "coal")
SURFACE = ("bee_nest", "beehive", "snow", "snow_block", "spruce_log", "sand",
           "sugar_cane", "bamboo", "cactus", "amethyst_block", "obsidian", "lava",
           "oak_log", "birch_log", "dark_oak_log", "spruce_leaves", "dandelion", "poppy",
           "white_wool", "cobweb", "honey_block")
LEVELS = (-56, -32, 0, 16, 48, 80)
GROUP = {prefix + name + "_ore": name for prefix in ("", "deepslate_") for name in ORE}
GROUP.update({name:name for name in SURFACE})
NUM = {name:i for i, name in enumerate(ORE + SURFACE, 1)}
SECTION = np.arange(4096, dtype=np.uint64)


def cells(states):
    palette = states["palette"]
    ids = np.asarray([NUM.get(GROUP.get(str(p["Name"]).removeprefix("minecraft:")), 0)
                      for p in palette], dtype=np.uint8)
    if not ids.any():
        return None
    if len(palette) == 1:
        return np.full((16, 16, 16), ids[0], dtype=np.uint8)
    # 1.21.1 packs whole indices into each long, leaving spare high bits.
    bits = max(4, (len(palette)-1).bit_length())
    per = 64 // bits
    words = np.asarray(states["data"], dtype=np.int64).view(np.uint64)
    assert len(words) == (4096 + per - 1) // per
    indices = (words[SECTION // per] >> (SECTION % per * bits)) & ((1 << bits) - 1)
    return ids[indices].reshape(16, 16, 16)


def survey(chunk, column):
    # One hypothetical straight passage per height. Count only its two blocks
    # and immediate floor, ceiling and sides. No extrapolation to adjacent veins.
    area = np.zeros((384, 16, 16), dtype=np.uint8)
    for sec in chunk["sections"]:
        y = int(sec["Y"]) * 16 + 64
        if not (0 <= y < 384) or "block_states" not in sec:
            continue
        band = cells(sec["block_states"])
        if band is not None:
            area[y:y+16] = band
    counts = np.bincount(area.reshape(-1), minlength=len(NUM)+1)
    totals = {}
    for foot in LEVELS:
        y = foot + 64
        front = np.concatenate((area[y-1:y+3, :, column].reshape(-1),
                                area[y:y+2, :, column-1].reshape(-1),
                                area[y:y+2, :, column+1].reshape(-1)))
        assert front.size == 128
        totals[foot] = np.bincount(front, minlength=len(NUM)+1)
    return counts, totals


def scan(path):
    with path.open("rb") as file:
        if hashlib.file_digest(file, "sha256").hexdigest() != WORLD:
            raise ValueError("Expected the archived, unplayed Frost1211.zip")
    rng = random.Random(801)
    pres, stock = Counter(), Counter()
    seen = {y: Counter() for y in LEVELS}
    samples = Counter()
    with ZipFile(path) as world:
        meta = nbtlib.File.parse(BytesIO(gzip.decompress(world.read("Frost1211/level.dat"))))["Data"]
        assert int(meta["DataVersion"]) == 3955 and int(meta["BorderSize"]) == 5500
        cx, cz = (float(meta["BorderCenter" + axis]) for axis in "XZ")
        for file in sorted(world.namelist()):
            if not (file.startswith("Frost1211/region/") and file.endswith(".mca")):
                continue
            reg = world.read(file)
            offsets = [int.from_bytes(reg[j:j+3], "big") * 4096 for j in range(0, 4096, 4)]
            offsets = [off for off in offsets if off and reg[off+4] == 2]
            took = 0
            for off in offsets:
                size = int.from_bytes(reg[off:off+4], "big")
                data = zlib.decompress(reg[off+5:off+4+size])
                if b"minecraft:full" not in data:
                    continue
                chunk = nbtlib.File.parse(BytesIO(data))
                if chunk["Status"] != "minecraft:full":
                    continue
                dx = int(chunk["xPos"])*16+8-cx
                dz = int(chunk["zPos"])*16+8-cz
                if max(abs(dx),abs(dz)) > 2742 or dx*dx+dz*dz < 128**2:
                    continue
                counts, faces = survey(chunk, rng.randrange(1, 15))
                for name, pos in NUM.items():
                    pres[name] += int(counts[pos]>0)
                    stock[name] += int(counts[pos])
                for y in LEVELS:
                    for ore in ORE:
                        seen[y][ore] += int(faces[y][NUM[ore]])
                took += 1
            samples[took] += 1
    n = sum(qty * regions for qty, regions in samples.items())
    if not n:
        raise ValueError("No complete terrain")
    return dict(sampled_chunks=n, regions=sum(samples.values()) - samples[0],
                blocks=stock, chunks_with=pres, each_level_blocks_walked=n * 16,
                exposed_per_100_blocks={y: {k: round(v*100/(16*n), 2) for k,v in row.items()}
                                        for y,row in seen.items()})


if __name__ == "__main__":
    if len(sys.argv)!=2:
        raise SystemExit(__doc__)
    print(json.dumps(scan(Path(sys.argv[1])), indent=2))
