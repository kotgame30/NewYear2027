"""Midnight Square. Origin is the old spawn, floor 65. North is -Z."""

from math import hypot, sin, cos, pi
from random import Random
import spruce, huts, tower

leaf = "spruce_leaves[persistent=true,distance=1,waterlogged=false]"
banner = {
    "id": "minecraft:banner",
    "patterns": [
        {"pattern": "minecraft:stripe_center", "color": "light_blue"},
        {"pattern": "minecraft:stripe_middle", "color": "light_blue"},
        {"pattern": "minecraft:rhombus", "color": "white"},
        {"pattern": "minecraft:circle", "color": "cyan"},
        {"pattern": "minecraft:curly_border", "color": "blue"},
        {"pattern": "minecraft:border", "color": "blue"},
    ],
}


def limit(x, z):
    a, b = abs(x), abs(z + 5)
    return max(a - 26, b - 26, (a + b - 44) / 1.45)


def gate(x, z):
    return abs(abs(x) - 9) <= 3 and abs(z + 5) > 21


def make(put):
    rng = Random(1701)

    def stone():
        return rng.choice(
            ["stone_bricks"] * 6 + ["cracked_stone_bricks", "andesite", "mossy_stone_bricks", "tuff_bricks"]
        )

    def timber():
        return rng.choice(
            ["spruce_planks"] * 8 + ["stripped_spruce_log[axis=x]", "stripped_spruce_log[axis=z]"]
        )

    def detail(x, z, sign):
        # Carved side posts with trailing pennants and pendant lights.
        for u in (-1, 1):
            a = x + 4 * u
            for h in range(1, 7):
                put(
                    a,
                    h,
                    z,
                    "chiseled_stone_bricks"
                    if h == 1
                    else "dark_oak_log[axis=y]"
                    if h == 2 or h == 5
                    else "spruce_log[axis=y]",
                )
            for v, f in ((1, "south"), (-1, "north")):
                put(a, 4, z + v, "blue_wall_banner[facing=" + f + "]", banner)
                put(a, 1, z + v, "polished_andesite")
                put(a, 2, z + v, "lantern")
            put(a, 7, z, "dark_oak_slab[type=bottom]")
            put(a - u, 5, z, "spruce_log[axis=x]")
            put(a - 2 * u, 5, z, "chain[axis=y]")
            put(a - 2 * u, 4, z, "lantern[hanging=true]")
            put(a + u, 5, z, "dark_oak_stairs[half=top,facing=" + ("east" if u < 0 else "west") + "]")
        for k in range(-5, 6):
            put(x + k, 6, z, "stripped_spruce_log[axis=x]")
            if abs(k) != 4:
                put(x + k, 7, z, "snow[layers=3]")
        for k in [-1, 0, 1]:
            put(x + k, 6, z, "dark_oak_log[axis=z]" if k else "ochre_froglight")
        for k in [-1, 1]:
            put(x, 6, z + k, "spruce_trapdoor[open=true,facing=" + ("north" if k > 0 else "south") + "]")

    def pillar(x, z):
        put(x, 1, z, "chiseled_stone_bricks")
        put(x, 2, z, "polished_andesite")
        put(x, 3, z, "lantern")

    for x in range(-26, 27):
        for z in range(-31, 22):
            d = limit(x, z)
            if d > 0:
                continue
            a, b = abs(x), abs(z + 5)
            ring = round(hypot(a, b))
            v = timber()
            if d >= -1.6:
                v = stone()
            elif d >= -2.55:
                v = "polished_andesite"
            elif d >= -3.5:
                v = "deepslate_bricks"
            elif ring in (18, 21) or a == b + 1:
                v = "stone_bricks"
            elif ring in (19, 20):
                v = "polished_andesite" if (x + z) % 4 else "smooth_stone"
            elif a == b:
                v = "polished_deepslate"
            if b >= 14 and 6 <= a <= 12:
                v = "stone_bricks" if a in (6, 12) else timber()
            if b >= 17 and a in (5, 13):
                v = "polished_andesite"
            if a < 5 and z >= 7:
                v = "polished_andesite" if a == 4 else timber()
            if abs(z + 2) <= 5 and a in (7, 11):
                v = "polished_andesite"
            if z in (4, -8) and a >= 7:
                v = "stone_bricks"
            if (a, b) in [
                (7, 1),
                (7, 10),
                (12, 11),
                (0, 15),
                (21, 6),
                (11, 5),
                (11, 17),
                (14, 16),
                (2, 23),
                (17, 5),
            ]:
                v = "ochre_froglight"
                put(x, 1, z, "light_gray_carpet")
            put(x, 0, z, v)
            if d >= -0.65 and not gate(x, z):
                put(x, 1, z, stone())
                put(x, 2, z, "stone_brick_slab" if rng.random() < 0.58 else "snow[layers=4]")
            elif -1.65 <= d < -0.65 and not gate(x, z) and b != 25:
                put(x, 1, z, leaf if rng.random() > 0.23 else "azalea_leaves[persistent=true]")
                if rng.random() < 0.8:
                    put(x, 2, z, "snow[layers=2]")
            elif d < -1.7 and (a > 11 or z > 10 or z < -20) and not gate(x, z) and rng.random() < 0.15:
                put(x, 1, z, "snow")
    # North-pointing eight-point compass rose in a circular stone frame.
    for x in range(-6, 7):
        for z in range(-6, 7):
            d = hypot(x, z)
            if d > 6.48:
                continue
            a, b = sorted((abs(x), abs(z)))
            v = "blue_ice" if (x * z >= 0) else "packed_ice"
            if d > 5.65:
                v = "polished_andesite" if d > 6 else "smooth_quartz"
            if a == b and a <= 4:
                v = "smooth_quartz"
            if a == 1 and b <= 3:
                v = "prismarine_bricks" if x * z > 0 else "quartz_block"
            if a == 0:
                v = "waxed_oxidized_cut_copper" if b < 6 else "waxed_weathered_copper"
            if x == 0 and z == -6:
                v = "gold_block"
            if b <= 1:
                v = "waxed_exposed_cut_copper" if a else "waxed_weathered_cut_copper"
            if b == 0:
                v = "sea_lantern"
            put(x, 0, z, v)
            put(x, 1, z, "air")
    for s in (-1, 1):
        for j in (-22, -15, -8, -1, 6, 12):
            pillar(s * 26, j)
        for j in (-31, 21):
            for i in [3, 16]:
                pillar(s * i, j)
            detail(s * 9, j, 1 if j > 0 else -1)
        for x, z in [(22, -27), (22, 17), (18, 13), (6, 9), (22, 8), (22, -12), (6, -24)]:
            pillar(s * x, z)
        # Foreground flagstones and standards mark the route from the compass.
        for h in range(1, 6):
            put(s * 5, h, 13, "stripped_spruce_log" if h != 1 else "stone_bricks")
        put(s * 5, 6, 13, "snow[layers=3]")
        for f, t in [("north", -1), ("south", 1)]:
            put(s * 5, 4, 13 + t, "blue_wall_banner[facing=" + f + "]", banner)
        put(s * 4, 5, 13, "spruce_log[axis=x]")
        put(s * 4, 4, 13, "lantern[hanging=true]")
        for j in (9, 10, 11, 12):
            put(s * 7, 1, j, leaf)
            put(s * 7, 2, j, "snow")
        for j in (-9, 6):
            for i in range(13, 20):
                put(s * i, 1, j, "spruce_leaves[persistent=true]")
                put(s * i, 2, j, "snow" if i % 3 else "snow[layers=3]")
            for i in (12, 20):
                pillar(i * s, j)

    def place(x, z, build, r, t):
        for i in range(-r, r + 1):
            for j in range(-t, t + 1):
                for h in (1, 2, 3):
                    put(x + i, h, z + j, "air")
        build(lambda i, y, j, b, e=None: put(x + i, y, z + j, b, e))

    place(0, -15, spruce.build, 8, 8)
    place(-19, -20, tower.build, 6, 6)
    place(-16, -2, huts.board, 4, 5)
    place(16, -2, huts.shelter, 4, 5)
    for y, half in [(1, "lower"), (2, "upper")]:
        put(-16, y, -2, "frostmarket:board[half=" + half + ",facing=east]")
