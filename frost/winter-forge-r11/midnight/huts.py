"""The two open pavilions on Midnight Square. +Z is the near gable."""

import json


_lantern = "lantern[hanging=true,waterlogged=false]"
_sprig = "spruce_leaves[distance=1,persistent=true,waterlogged=false]"
_brick = "stone_bricks"
_cut = "polished_andesite"
_plank = "spruce_planks"


def _stair(kind, side, top=False):
    half = "top" if top else "bottom"
    return f"{kind}_stairs[facing={side},half={half},shape=straight,waterlogged=false]"


def _notice(lines, heading=False):
    def line(s):
        return json.dumps({"text": s}, ensure_ascii=False)

    return {
        "id": "minecraft:sign",
        "is_waxed": 1,
        "front_text": {
            "messages": [line(s) for s in lines],
            "color": "yellow" if heading else "black",
            "has_glowing_text": int(heading),
        },
        "back_text": {"messages": [line("")] * 4, "color": "black", "has_glowing_text": 0},
    }


def _standard():
    return {
        "id": "minecraft:banner",
        "patterns": [
            {"pattern": "minecraft:rhombus", "color": "yellow"},
            {"pattern": "minecraft:circle", "color": "red"},
            {"pattern": "minecraft:border", "color": "orange"},
            {"pattern": "minecraft:triangles_bottom", "color": "yellow"},
        ],
    }


def _roof(put, center, width, eave, length=5):
    # Snow follows the two rake boards and forms a soft cornice at the eaves.
    for z in range(-length, length + 1):
        edge = abs(z) == length
        for dx in range(-width, width + 1):
            x = center + dx
            y = eave + width - max(1, abs(dx))
            beam = "dark_oak_log[axis=z]" if abs(dx) == width else _plank
            if edge:
                beam = "spruce_log[axis=z]" if abs(dx) != 1 else "dark_oak_planks"
            put(x, y, z, beam)
            if dx and abs(dx) < width:
                put(x, y - 1, z, _stair("dark_oak" if edge else "spruce", "west" if dx > 0 else "east", True))
            if dx == 0:
                put(x, y - 1, z, "stripped_spruce_log[axis=z]")
            put(x, y + 1, z, "snow_block")
            if dx == 0:
                put(x, y + 2, z, "snow[layers=5]")
            elif abs(dx) <= 2 and (x + 2 * z) % 4:
                put(x, y + 2, z, f"snow[layers={1 + (x + z) % 3}]")


def board(put):
    """Roofed public noticeboard, readable from the east."""
    for z in range(-4, 5):
        for y in range(1, 5):
            frame = y in (1, 4)
            put(-1, y, z, "dark_oak_log[axis=z]" if frame else "stripped_spruce_log[axis=y]")
        if 0 < abs(z) < 4:
            put(0, 1, z, "spruce_slab[type=top]")
    _roof(put, -1, 3, 5)
    for s in (-1, 1):
        z = 4 * s
        put(-1, 1, z, _brick)
        for y in range(2, 6):
            put(-1, y, z, "spruce_log[axis=y]")
        for x in range(-3, 2):
            put(x, 5, z, "spruce_log[axis=x]")
        for x in (-2, -1, 0):
            put(x, 6, z, "stripped_spruce_log[axis=y]")
        put(0, 4, z, _stair("spruce", "west", True))
        put(-2, 4, z, _stair("spruce", "east", True))
        put(1, 4, z, _lantern)
        put(1, 1, z, "chiseled_stone_bricks")
        put(1, 2, z, "lantern[hanging=false]")
        put(-2, 1, z, _sprig)
        put(-2, 2, z, "snow[layers=3]")
        put(0, 3, 3 * s, "red_wall_banner[facing=east]", _standard())
        put(1, 1, 3 * s, "stripped_spruce_log[axis=y]")
        # Leave a clear approach to the interactive FrostMarket board at (0,1,0).
        for z in (s, 2 * s):
            put(1, 1, z, _stair("spruce", "west"))
    put(0, 4, 0, "dark_oak_wall_sign[facing=east]", _notice(["", "ПЛОЩАДЬ", "ПОЛУНОЧИ", ""], True))
    for z, y, lines in (
        (2, 3, ["Журнал", "НПС и квесты", "Навыки", "— F6 —"]),
        (0, 3, ["Доска", "объявлений", "↓", "ПКМ"]),
        (-2, 3, ["Реликвии", "Два гнезда", "Коллекция", "— I —"]),
        (1, 2, ["В метель", "не теряй", "из виду", "фонари."]),
        (-1, 2, ["По тропам", "бродят", "странники.", "Будь начеку!"]),
    ):
        put(0, y, z, "birch_wall_sign[facing=east]", _notice(lines))


def shelter(put):
    """Open west and south sides, stone hearth and hollow flue."""
    for z in range(-4, 5):
        for x in range(-3, 4):
            if -1 <= x <= 2 and -2 <= z <= 1:
                put(x, 0, z, _cut if (x - z) % 3 else _brick)
            elif abs(x) == 3 or abs(z) == 4:
                put(x, 0, z, "spruce_log[axis=z]" if abs(x) == 3 else "spruce_log[axis=x]")
            else:
                put(x, 0, z, _plank)
    _roof(put, 0, 4, 4)
    for s in (-1, 1):
        z = s * 4
        for x in range(-3, 4):
            put(x, 4, z, "dark_oak_log[axis=x]")
            if abs(x) <= 2:
                put(x, 5, z, "stripped_spruce_log[axis=y]")
            if abs(x) <= 1:
                put(x, 6, z, "spruce_planks")
        for x in (-3, 3):
            put(x, 1, z, "chiseled_stone_bricks")
            for y in (2, 3, 4):
                put(x, y, z, "spruce_log[axis=y]")
        put(-4, 3, z, "red_wall_banner[facing=west]", _standard())
        put(3, 3, z + s, f"red_wall_banner[facing={'south' if s > 0 else 'north'}]", _standard())
        put(-2, 3, z, _lantern)
        put(2, 3, z, _stair("spruce", "east", True))
        put(0, 5, z + s, _lantern)
        put(0, 4, z + s, _sprig)
    # Log rafters and the two windbreaks. Leave both approaches walkable.
    for z in range(-3, 4):
        for x in (-3, 3):
            put(x, 4, z, "spruce_log[axis=z]")
        for y in (1, 2):
            put(3, y, z, "stripped_spruce_log[axis=z]")
        if z in (-3, 0, 3):
            put(3, 3, z, "spruce_log[axis=y]")
    for x in range(-2, 3):
        for y in (1, 2):
            put(x, y, -4, "spruce_log[axis=x]")
        put(x, 1, -3, _stair("spruce", "north"))
    for x in (-1, 0):
        put(x, 1, 3, "spruce_slab[type=bottom]")
    for x in (-2, 1):
        put(x, 1, 3, "stripped_spruce_log[axis=y]")
    for z in (2, 3):
        put(2, 1, z, "spruce_log[axis=x]")
    put(2, 2, 2, "spruce_log[axis=x]")
    put(2, 2, 3, "lantern[hanging=false]")
    # Offset masonry chimney. No second fire or unguarded flame on the roof.
    for y in range(1, 10):
        for x in range(0, 3):
            for z in range(-2, 1):
                if (x, z) == (1, -1):
                    if y >= 5:
                        put(x, y, z, "air")
                    continue
                if y < 4 and x < 2 and z > -2:
                    if y == 1:
                        put(x, y, z, "polished_andesite_slab[type=bottom]")
                    continue
                mat = _cut if y in (4, 9) else (_brick if (x + z + 2 * y) % 4 else "cobblestone")
                put(x, y, z, mat)
    put(1, 0, -1, "hay_block")
    put(
        1,
        1,
        -1,
        "campfire[facing=west,lit=true,signal_fire=true,waterlogged=false]",
        {"id": "minecraft:campfire"},
    )
