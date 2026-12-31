"""Midnight clock tower. +Z is the entrance, the ladder reaches the bell deck."""

from itertools import product


def build(put):
    states = {}

    def set_at(x, y, z, block):
        states[x, y, z] = block

    def sheet(y, half, block):
        for x, z in product(range(-half, half + 1), repeat=2):
            set_at(x, y, z, block)

    timber = "dark_oak_log[axis=y]"
    lantern = "lantern[hanging=true]"
    for y in (0, 6, 12, 18):
        sheet(y, 3, "spruce_planks")
    for y in (5, 11, 17):
        for d in (-2, 2):
            for x in range(-3, 4):
                set_at(x, y, d, "stripped_dark_oak_log[axis=x]")
            set_at(0, y - 1, d, lantern)

    stone = [
        "stone_bricks",
        "andesite",
        "stone_bricks",
        "cracked_stone_bricks",
        "stone_bricks",
        "tuff_bricks",
        "stone_bricks",
        "stone_bricks",
    ]
    directions = ["south", "west", "north", "east"]
    for i, face in enumerate(directions):
        inside = directions[(i + 2) % 4]
        left, right = directions[(i + 1) % 4], directions[(i - 1) % 4]
        u, v = [(0, 1), (-1, 0), (0, -1), (1, 0)][i]

        def wall(dx, y, r, block):
            set_at(v * dx + u * r, y, v * r - u * dx, block)

        def step(material, direction, top=False):
            half = "top" if top else "bottom"
            return f"{material}_stairs[facing={direction},half={half}]"

        beam = "dark_oak_log[axis=" + ("x]" if v else "z]")
        for x in range(-4, 5):
            for y in range(1, 9):
                mat = stone[(3 * x + y * y + 3 * y + i * 5) % len(stone)]
                if y == 1:
                    mat = "deepslate_bricks"
                if abs(x) == 4:
                    mat = timber if y > 2 else "polished_deepslate"
                if y == 8 or y == 5 and abs(x) < 4:
                    mat = beam
                if face == "south" and abs(x) <= 1 and y <= 4:
                    mat = "air"
                    if y == 4 and x:
                        mat = step("dark_oak", left if x < 0 else right, True)
                elif x == 0 and 2 <= y <= 4:
                    mat = "orange_stained_glass"
                wall(x, y, 4, mat)
            wall(x, 9, 4, "deepslate_bricks")
            wall(x, 9, 5, "dark_oak_planks")
            wall(x, 17, 4, beam)
            wall(x, 17, 5, "dark_oak_planks")
            wall(x, 18, 4, "dark_oak_planks")
            wall(x, 18, 5, "dark_prismarine_slab[type=bottom]")
            if abs(x) < 4:
                rail = f"spruce_fence[{left}=true,{right}=true]"
                wall(x, 19, 4, rail)

        # Protruding dressed corners and snow-edged lintel over the arcade.
        for sign in (-1, 1):
            for y in range(1, 9):
                wall(4 * sign, y, 5, "polished_deepslate" if y <= 2 else timber)
            wall(4 * sign, 3, 5, "chiseled_stone_bricks")
            wall(4 * sign, 8, 6, "dark_oak_planks")
            wall(4 * sign, 9, 6, "dark_prismarine_slab[type=bottom]")
            wall(4 * sign, 7, 6, lantern)
            for y in range(1, 6):
                wall(2 * sign, y, 5, "stone_bricks" if y <= 2 else "spruce_log[axis=y]")
            wall(2 * sign, 4, 6, "blue_wall_banner[facing=" + face + "]")
            wall(2 * sign, 6, 5, step("dark_oak", inside, True))
            wall(sign, 7, 4, "yellow_stained_glass")
        for x in range(-2, 3):
            wall(x, 5, 5, beam)
            wall(x, 6, 5, step("dark_prismarine", inside))
        wall(0, 5, 6, "dark_oak_planks")
        wall(0, 4, 6, lantern)
        wall(0, 6, 6, "snow[layers=2]")
        if i:
            wall(0, 1, 5, "stone_brick_slab[type=top]")
            wall(0, 2, 5, "spruce_leaves[persistent=true,distance=1]")
            wall(0, 3, 5, "snow[layers=1]")

        # Four flush glowing dials, minute hand upright, hour hand almost at twelve.
        for y in range(10, 17):
            for x in range(-4, 5):
                h = y - 13
                mat = "ochre_froglight[axis=y]"
                if abs(x) + abs(h) > 5 or abs(x) == 4:
                    mat = "dark_oak_planks"
                if abs(x) == 4:
                    mat = timber
                    wall(x, y, 5, timber)
                if (x == 0 and h >= 0) or (x, h) in ((-1, 1), (-2, 2)):
                    mat = "black_concrete"
                wall(x, y, 4, mat)
                if abs(x) == 3 and abs(h) == 3:
                    wall(x, y, 5, step("dark_oak", left if x < 0 else right, h > 0))
        for x, h in ((0, 0), (-3, 0), (3, 0), (0, -3), (-2, 3), (2, 3), (-2, -3), (2, -3)):
            wall(x, 13 + h, 5, "polished_blackstone_button[face=wall,facing=" + face + "]")

        for x in (-4, 4):
            wall(x, 19, 4, "polished_deepslate")
            wall(x, 20, 4, "lantern")
            for y in range(19, 23):
                wall(3 if x > 0 else -3, y, 3, timber)
        for y in range(9, 18):
            wall(5, y, 5, "dark_oak_planks" if y in (9, 17) else timber)
        for x in range(-4, 5):
            wall(x, 22, 4, beam)
            if abs(x) == 2:
                wall(x, 21, 3, step("dark_oak", left if x < 0 else right, True))

    # Solid gold lip and an actual bell slung below it, reachable from the deck.
    set_at(0, 22, 0, "stripped_dark_oak_log[axis=y]")
    set_at(0, 21, 0, "gold_block")
    for x, z in product(range(-1, 2), repeat=2):
        if not x * z:
            set_at(x, 20, z, "gold_block")
    set_at(0, 19, 0, "bell[attachment=ceiling,facing=south]")

    # Snow sits on the exposed ledges of the copper roof.
    for y in range(23, 29):
        r = 28 - y
        sheet(y, r, "waxed_oxidized_cut_copper")
        if r == 0:
            break
        for x, z in product(range(-r, r + 1), repeat=2):
            if max(abs(x), abs(z)) != r:
                continue
            if abs(x) == abs(z):
                set_at(x, y, z, "dark_prismarine")
                set_at(x, y + 1, z, "snow[layers=3]")
            elif (x * 7 + z * 13 + y) % 6 in (0, 1):
                set_at(x, y + 1, z, "snow[layers=2]")
            else:
                f = ("west" if x > 0 else "east") if abs(x) == r else ("north" if z > 0 else "south")
                set_at(x, y, z, step("waxed_oxidized_cut_copper", f))
    set_at(0, 29, 0, "lightning_rod[facing=up]")

    # Rug, bookcases, reading alcove and access to the clock mechanism.
    for x, z in product(range(-1, 2), range(-1, 4)):
        set_at(x, 1, z, "blue_carpet" if x else "light_blue_carpet")
    for x in (-2, 2):
        for y in (1, 2, 3):
            set_at(x, y, -3, "bookshelf")
        set_at(x, 4, -3, "dark_oak_slab[type=bottom]")
    for x in range(-1, 2):
        set_at(x, 1, -3, "spruce_stairs[facing=north,half=bottom]")
    for y in range(1, 19):
        set_at(-3, y, -3, "ladder[facing=east]")
    for (x, y, z), block in sorted(states.items(), key=lambda kv: kv[0][1]):
        if block != "air":
            put(x, y, z, block)
