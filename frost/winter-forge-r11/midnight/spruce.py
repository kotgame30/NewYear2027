"""The fir at Midnight Square. +Z is the front. Ground is at y=0."""

from math import atan2, cos, hypot, sin
from random import Random


def build(put):
    rng = Random(20271231)
    cells = {}

    def set_at(x, y, z, state):
        cells[x, y, z] = state

    def brick():
        return rng.choice(("stone_bricks", "stone_bricks", "andesite", "stone_bricks", "polished_andesite"))

    # Four short flights, with a continuous two-step chamfer around the rim.
    # The low wall lamps leave the axes free for foot traffic.
    for x in range(-8, 9):
        for z in range(-8, 9):
            d = hypot(x, z)
            if d > 8.38:
                continue
            facing = ("north" if z > 0 else "south") if abs(x) < abs(z) else ("west" if x > 0 else "east")
            stairs = "stone_brick_stairs[facing=%s,half=bottom,shape=straight,waterlogged=false]" % facing
            lane = min(abs(x), abs(z)) <= 2
            if d >= 7.72:
                set_at(x, 1, z, stairs if lane else "andesite_slab[type=bottom,waterlogged=false]")
                continue
            set_at(x, 1, z, brick() if lane else "deepslate_bricks")
            if d < 6.46:
                set_at(x, 2, z, brick() if d >= 5.42 else "spruce_planks")
            elif d < 7.36:
                set_at(x, 2, z, stairs if lane else "stone_brick_slab[type=bottom,waterlogged=false]")
            if 5.42 <= d < 6.46 and not lane and rng.random() < 0.62:
                set_at(x, 3, z, "white_carpet")

    for u in (-1, 1):
        for v in (-1, 1):
            for x, z in ((3 * u, 7 * v), (7 * u, 3 * v)):
                set_at(x, 2, z, "chiseled_stone_bricks")
                set_at(x, 3, z, "lantern[hanging=false,waterlogged=false]")

    # Square heartwood, side buttresses and short exposed limbs.
    for y in range(3, 20):
        for x in range(-1, 2):
            for z in range(-1, 2):
                if y < 9 or y < 13 and x * z == 0 or x == z == 0:
                    set_at(x, y, z, "spruce_log[axis=y]")
    for x, z, facing in [(1, 0, "west"), (-1, 0, "east"), (0, 1, "north"), (0, -1, "south")]:
        set_at(
            2 * x,
            3,
            2 * z,
            "dark_oak_stairs[facing=%s,half=bottom,shape=straight,waterlogged=false]" % facing,
        )

    def present(cx, cz, w, h, depth, paper, ribbon, bow):
        for i in range(w):
            for k in range(depth):
                for dy in range(h):
                    band = i == w // 2 or (depth > 1 and k == depth // 2)
                    set_at(cx + i - w // 2, 3 + dy, cz + k - depth // 2, ribbon if band else paper)
        set_at(cx, 3 + h, cz, bow + "[face=floor,facing=north,powered=false]")

    # Different sizes and interleaved ribbons keep the trunk visible between parcels.
    for x, z, w, h, depth, red in [
        (-3, 3, 3, 2, 3, True),
        (2, 4, 3, 1, 3, False),
        (-1, 5, 3, 1, 1, True),
        (4, 1, 3, 2, 3, True),
        (-4, -1, 3, 1, 3, False),
        (3, -3, 3, 1, 3, False),
        (-1, -4, 3, 2, 3, True),
    ]:
        if red:
            present(x, z, w, h, depth, "red_wool", "yellow_concrete", "birch_button")
        else:
            present(x, z, w, h, depth, "yellow_terracotta", "red_concrete", "crimson_button")
    for x, z in [(-4, 1), (-2, -2), (0, 3), (4, 3), (1, -4), (-3, -4)]:
        set_at(x, 3, z, "red_concrete")
        set_at(x, 4, z, "bamboo_button[face=floor,facing=east,powered=false]")

    # Each skirt has its own lobes. Never place non-persistent leaves,
    # growing plants or unsupported falling snow around the warm lamps.
    levels = (
        (6, 6.85, 5.56, 4.12),
        (9, 5.94, 4.76, 3.48),
        (12, 4.95, 3.83, 2.65),
        (15, 3.65, 2.42),
        (17, 2.55, 1.42),
        (19, 0.62),
    )
    for layer, (yb, *radii) in enumerate(levels):
        for off, radius in enumerate(radii):
            y = yb + off
            for x in range(-7, 8):
                for z in range(-7, 8):
                    a = atan2(z, x)
                    d = hypot(x, z)
                    lobe = 0.39 * cos((12 - layer) * a + layer * 2.7) + 0.21 * sin(5 * a + layer)
                    if d > radius + lobe + rng.uniform(-0.26, 0.26) or (x, y, z) in cells:
                        continue
                    if off == 0 and x * z == 0 and d < radius - 1.6:
                        set_at(x, y, z, "spruce_log[axis=%s]" % ("x" if x else "z"))
                    else:
                        set_at(x, y, z, "spruce_leaves[distance=7,persistent=true,waterlogged=false]")

    # Hand-spaced ornaments. Coordinates mark the visible surface of each skirt.
    # Alternate lamps and baubles on the four sides, with the brightest row
    # sweeping down toward the centre of each face.
    rings = [
        [
            (0, 6, 7, "lamp"),
            (2, 7, 5, "ruby"),
            (4, 6, 5, "gold"),
            (-2, 6, 6, "gold"),
            (-4, 7, 4, "lamp"),
            (-5, 6, 5, "ruby"),
        ],
        [(0, 10, 5, "ruby"), (2, 9, 6, "lamp"), (4, 9, 4, "ruby"), (-2, 10, 5, "gold"), (-3, 9, 5, "lamp")],
        [
            (0, 12, 5, "gold"),
            (-2, 12, 5, "ruby"),
            (2, 13, 3, "lamp"),
            (-3, 12, 4, "lamp"),
            (3, 12, 4, "ruby"),
        ],
        [(0, 16, 3, "lamp"), (-2, 15, 3, "gold"), (2, 15, 3, "ruby")],
        [(0, 17, 3, "ruby"), (1, 17, 2, "lamp")],
    ]
    for side in range(4):
        for ring in rings:
            for x, y, z, kind in ring:
                for _ in range(side):
                    x, z = -z, x
                dx, dz = [(0, 1), (-1, 0), (0, -1), (1, 0)][side]
                leaf = "spruce_leaves[distance=7,persistent=true,waterlogged=false]"
                cells.setdefault((x - dx, y, z - dz), leaf)
                if kind == "lamp":
                    set_at(x, y, z, "spruce_wood[axis=y]")
                    set_at(x, y - 1, z, "lantern[hanging=true,waterlogged=false]")
                elif kind == "gold":
                    set_at(x, y, z, "ochre_froglight[axis=y]")
                else:
                    set_at(x, y, z, "red_concrete")
                    if (x, y + 1, z) not in cells:
                        set_at(x, y + 1, z, "birch_button[face=floor,facing=north,powered=false]")
                    if (x, y + 1, z) not in cells:
                        set_at(x, y + 1, z, "bamboo_button[face=floor,facing=north,powered=false]")

    # Fine, flickering lights on each lip, grouped in short arcs across the boughs.
    for (x, y, z), state in list(cells.items()):
        if not state.startswith("spruce_leaves") or (x, y + 1, z) in cells:
            continue
        if y in (6, 9, 12, 15) and abs(x) + abs(z) > 3 and (x + z) % 3 == 0:
            set_at(x, y + 1, z, "yellow_candle[candles=2,lit=true,waterlogged=false]")
    # Scalloped snowy boughs, using carpet so the lighting cannot melt the trim.
    for (x, y, z), state in list(cells.items()):
        if y < 19 and state.startswith("spruce_leaves") and (x, y + 1, z) not in cells:
            if rng.random() + 0.23 * sin(5 * atan2(z, x) + y) > 0.34:
                set_at(x, y + 1, z, "white_carpet")

    # Eight-point star. Four main rays extend beyond the diagonal sparks;
    # the crossed planes give the same silhouette from all four roads.
    centre = 22
    set_at(0, 19, 0, "glowstone")
    set_at(0, 20, 0, "end_rod[facing=down]")
    set_at(0, 21, 0, "ochre_froglight[axis=y]")
    set_at(0, centre, 0, "pearlescent_froglight[axis=y]")
    set_at(0, centre + 1, 0, "ochre_froglight[axis=y]")
    set_at(0, centre + 2, 0, "end_rod[facing=up]")
    for x, z, facing in [(1, 0, "east"), (-1, 0, "west"), (0, 1, "south"), (0, -1, "north")]:
        set_at(x, centre, z, "ochre_froglight[axis=y]")
        set_at(x * 2, centre, z * 2, "end_rod[facing=%s]" % facing)
        for dy in (-1, 1):
            set_at(x, centre + dy, z, "end_rod[facing=%s]" % ("up" if dy > 0 else "down"))

    for (x, y, z), state in sorted(cells.items(), key=lambda b: b[0][1]):
        put(x, y, z, state)
