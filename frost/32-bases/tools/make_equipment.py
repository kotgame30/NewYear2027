"""Build original voxel shells and equal-cost cosmetics. Python 3, standard library only."""
from pathlib import Path
import json
import struct
import zlib

ROOT = Path(__file__).resolve().parents[1] / "resources"
ASSETS = ROOT / "assets/frostbases"
DATA = ROOT / "data/frostbases"
SERIES = [
    ("standard", "green_wool", 0x555B43, "Северная экспедиция", "Northern Expedition"),
    ("despicable", "yellow_wool", 0xBB8930, "КБ «Банан»", "Banana Works"),
    ("phineas", "purple_wool", 0x714882, "Инаторы", "Inators"),
]
TYPES = {
    "core": ("Ядро убежища", "Shelter core", ["IRI", "CWC", "ISI"], "smooth_stone"),
    "vault": ("Защищённый сейф", "Anchored vault", ["III", "CWC", "ISI"], "chest"),
}


def save(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8", newline="\n")


def chunk(key, data):
    return struct.pack(">I", len(data)) + key + data + struct.pack(">I", zlib.crc32(key + data))


def texture(name, color, trim=False):
    # Flat north-light highlights, punched seam and corner rivets. No external textures.
    rows = bytearray()
    for y in range(32):
        rows.append(0)
        for x in range(32):
            shade = ((x * 17 + y * 7 + x * y * 11) % 9 - 4) + (2 if y < 14 else -2)
            if trim:
                if x in (0, 31) or y in (0, 31): shade = -30
                elif y == 1 or x == 1: shade = 29
                elif y == 30 or x == 30: shade = -17
                if x in (3, 4, 27, 28) and y in (3, 4, 27, 28):
                    shade = 46 if y in (3, 27) else -34
                if y in (23, 24) and 4 < x < 27:
                    shade = -26 if y == 23 else 12
            for shift in (16, 8, 0):
                rows.append(min(255, max(0, ((color >> shift) & 255) + shade)))
    png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", 32, 32, 8, 2, 0, 0, 0))
    path = ASSETS / f"textures/block/{name}.png"
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(png + chunk(b"IDAT", zlib.compress(rows, 9)) + chunk(b"IEND", b""))


def box(lo, hi, texture):
    return {"from": lo, "to": hi, "faces": {d: {"texture": "#" + texture}
        for d in ("north", "south", "east", "west", "up", "down")}}


def model(kind):
    # North is the front. Parts meet on their inner faces, outlines stay inside the block.
    parts = [box([0.5, 0.5, 1.5], [15.5, 15.5, 15.5], "coat"),
             box([1.5, 1.5, 1], [14.5, 14.5, 1.5], "black"),
             box([2, 2, 0.75], [14, 14, 1], "steel" if kind == "core" else "coat")]
    for x in (0, 14):
        parts.append(box([x, 0, 1], [x+2, 16, 16], "steel"))
        for y in (0, 13):
            parts.append(box([x, y, 0.5], [x+2, y+3, 1], "edge"))
        for y in (4, 10):
            parts.append(box([x, y, 0.5], [x+2, y+2, 1], "black"))
    for y in (0, 14.5):
        parts.append(box([2, y, 1], [14, y+1.5, 16], "black"))
    for y in (3, 5, 7):
        parts.append(box([4, y, 15.5], [12, y+1, 15.8], "steel"))
    if kind == "core":
        for x, y, width, height in ((4, 6, 8, 4), (5, 5, 6, 6), (6, 4, 4, 8)):
            depth = (width - 4) / 32
            parts.append(box([x, y, 0.55+depth], [x+width, y+height, 0.75], "black"))
        for x, y, width, height in ((5, 6, 1, 4), (10, 6, 1, 4), (6, 5, 4, 1), (6, 10, 4, 1)):
            parts.append(box([x, y, 0.28], [x+width, y+height, 0.55], "lamp"))
        parts += [box([7, 7, 0.1], [9, 9, 0.55], "lamp"),
                  box([4, 12, 0.3], [12, 13, 0.75], "lamp"),
                  box([4, 2.4, 0.3], [6, 3.3, 0.75], "lamp"),
                  box([7, 2.4, 0.3], [9, 3.3, 0.75], "lamp"),
                  box([10, 2.4, 0.3], [12, 3.3, 0.75], "lamp")]
    else:
        parts += [box([4.5, 4.5, 0.5], [11.5, 11.5, 0.75], "black"),
                  box([5, 5, 0.25], [11, 11, 0.5], "edge"),
                  box([6, 6, 0.125], [10, 10, 0.25], "steel"),
                  box([7.5, 5, 0], [8.5, 11, 0.125], "edge"),
                  box([2.6, 6, 0.4], [3.4, 10, 0.75], "lamp")]
        for y in (3, 10):
            parts.append(box([12.5, y, 0], [14.5, y+3, 0.75], "edge"))
    save(ASSETS / f"models/block/{kind}_shell.json", {"parent": "minecraft:block/block",
        "textures": {"particle": "#steel", **{s: "frostbases:block/" + s for s in ("steel", "black", "edge")}},
        "elements": parts})


def build():
    for name, color in [("steel", 0x41494B), ("edge", 0xA5987E), ("black", 0x22282B),
                        ("amber", 0xF5B349), ("red", 0xB64D45)]:
        texture(name, color, name == "steel")
    for name, _, color, _, _ in SERIES:
        texture(name, color, True)
    langs = {lang: json.loads((ASSETS / f"lang/{lang}.json").read_text("utf-8")) for lang in ["ru_ru", "en_us"]}
    for kind, (ru, en, pattern, base) in TYPES.items():
        model(kind)
        variants = {}
        outputs = []
        overrides = []
        for lang, label in zip(langs.values(), (ru, en)):
            lang[f"block.frostbases.{kind}"] = label
        for i, (name, wool, _, title_ru, title_en) in enumerate(SERIES, 1):
            for lang, label in zip(langs.values(), (f"{ru} · {title_ru}", f"{en} · {title_en}")):
                lang[f"block.frostbases.{kind}.{name}"] = label
            stem = f"{kind}_{name}"
            for fault in (False, True):
                suffix = "_fault" if fault and kind == "core" else ""
                model_id = f"frostbases:block/{stem}{suffix}"
                save(ASSETS / f"models/block/{stem}{suffix}.json", {
                    "parent": f"frostbases:block/{kind}_shell", "textures": {
                        "coat": f"frostbases:block/{name}", "lamp": "frostbases:block/" + ("red" if suffix else "amber")}})
                for rot, facing in enumerate(("north", "east", "south", "west")):
                    variants[f"facing={facing},fault={str(fault).lower()},series={name}"] = {"model": model_id, "y": rot * 90}
            overrides.append({"predicate": {"custom_model_data": i}, "model": f"frostbases:block/{stem}"})
            ingredients = {"I": "iron_ingot", "C": "copper_ingot", "W": wool, "S": base, "R": "redstone"}
            save(DATA / f"recipe/{stem}.json", {"type": "minecraft:crafting_shaped", "category": "redstone",
                "pattern": pattern, "key": {key: {"item": "minecraft:" + value}
                for key, value in ingredients.items() if key in "".join(pattern)},
                "result": {"id": f"frostbases:{kind}", "count": 1, "components": {
                    "minecraft:block_state": {"series": name}, "minecraft:custom_model_data": i}}})
            outputs.append(f"frostbases:{stem}")
        save(ASSETS / f"blockstates/{kind}.json", {"variants": variants})
        save(ASSETS / f"models/item/{kind}.json", {"parent": f"frostbases:block/{kind}_standard", "overrides": overrides})
        save(DATA / f"advancement/recipes/{kind}.json", {"parent": "minecraft:recipes/root",
            "criteria": {"iron": {"trigger": "minecraft:inventory_changed", "conditions": {
                "items": [{"items": "minecraft:iron_ingot"}]}}}, "rewards": {"recipes": outputs}})
    for lang, content in langs.items():
        save(ASSETS / f"lang/{lang}.json", content)


if __name__ == "__main__":
    build()
