"""Pack GUI sprites for the seasonal specialization page from model UVs."""
from collections import Counter
from io import BytesIO
import json
from pathlib import Path
from zipfile import ZipFile

from PIL import Image

PREFIX = "assets/frosteye/textures/atlas9/"
GUNS = {"pistol", "shotgun", "sniper"}


def texture(read, key):
    with Image.open(BytesIO(read(key + ".png"))) as img:
        return img.convert("RGBA")


def square(sprite):
    """Keep the original pixel density. The GUI can blit all sprites as 1:1 quads."""
    w, h = sprite.size
    side = max(w, h)
    out = Image.new("RGBA", (side, side))
    out.paste(sprite, ((side - w) // 2, (side - h) // 2))
    return out


def front(eye, key, page=False):
    """Use the broad front strips from bindings.py, including the torn edges.

    The inverse side, material palette and spine share the texture sheet.
    Thin embossing boxes reuse the same pixels as the underlying strips.
    """
    model = json.loads(eye("assets/frosteye/models/item/" + key + ".json"))
    atlas = texture(eye, "assets/frosteye/textures/item/" + key)
    assert atlas.size == (128, 128)
    height = 54 if page else 60
    out = Image.new("RGBA", (48, height))
    rows = []
    for element in model["elements"]:
        face = element["faces"].get("south")
        if not face:
            continue
        x, y, u, v = (round(value * 8) for value in face["uv"])
        # A strip is at least 34px wide. All emblem relief UVs fit in 32px.
        if 0 <= x < u <= 48 and 0 <= y < v <= height and u - x > 32:
            out.paste(atlas.crop((x, y, u, v)), (x, y))
            rows.extend(range(y, v))
    assert sorted(rows) == list(range(height)), key
    return square(out)


def weapon(eye, guns, plan):
    name = plan["key"]
    if plan["style"] in GUNS:
        slot = texture(guns, "assets/winterforge/textures/gun/slot/" + name)
        return square(slot.crop(slot.getbbox()))
    blade = texture(eye, "assets/frosteye/textures/item/" + name)
    if name == "midnight":
        # Match the two handed blades in the preview, with their hilts apart.
        second = texture(eye, "assets/frosteye/textures/item/high_noon")
        assert blade.size == second.size
        blade = Image.alpha_composite(second.transpose(Image.Transpose.FLIP_LEFT_RIGHT), blade)
    return square(blade)


def badge(rows, colors):
    img = Image.new("RGBA", (15, 15))
    assert len(rows) == 15 and all(len(row) == 15 for row in rows)
    for y, row in enumerate(rows):
        for x, code in enumerate(row):
            if code != ".":
                img.putpixel((x, y), tuple(bytes.fromhex(colors[code])) + (255,))
    return img


def assets(path: Path) -> dict[str, bytes]:
    """Fast overlay from the previous release and its installed gun pack."""
    from build import lab, pack
    with ZipFile(path) as eye, ZipFile(lab / "client/tacz" / pack) as guns:
        return from_readers(eye.read, guns.read)


def from_readers(eye, guns) -> dict[str, bytes]:
    """Read from matching archives or the two in-memory resource dictionaries."""
    sprites = {}
    def put(key, img):
        dst = PREFIX + key + ".png"
        assert dst not in sprites and img.width == img.height and img.getbbox()
        assert img.mode == "RGBA" and img.getchannel("A").getextrema()[0] == 0
        data = BytesIO()
        img.save(data, format="PNG")
        sprites[dst] = data.getvalue()

    chapters = json.loads(eye("assets/frosteye/chapters.json"))
    plans = {entry["id"]: entry for entry in json.loads(eye("assets/frosteye/forge/plans.json"))}
    assert Counter(c["kind"] for c in chapters) == dict(uncommon=4, rare=4, epic=8, legendary=5)
    assert sorted(c["id"] for c in chapters) == [*range(140, 159), 171, 172]
    for c in chapters:
        root = str(c["id"])
        key = c["key"].split(".")[-1]
        put("cover" + root, front(eye, "codex_" + key))
        if c["kind"] == "rare":  # 'unyielding' still has 'uncommon' inside its old translation key.
            for part in range(1, 4):
                put(f"part{root}_{part}", front(eye, f"fragment_{key}_{part}", page=True))

        icon = weapon(eye, guns, plans[c["number"]])
        put("weapon" + root, icon)
        shadow = Image.new("RGBA", icon.size, (54, 35, 18))
        shadow.putalpha(icon.getchannel("A").point(lambda a: a * 0.84))
        put("shadow" + root, shadow)

    put("lock", badge([
        "....#######....",
        "....#+++++#....",
        "..##+++++++##..",
        "..##++###++##..",
        "..##++###++##..",
        ".#############.",
        ".#+++++++++++#.",
        ".#++++ooo++++#.",
        ".#++++ooo++++#.",
        ".#+++++o+++++#.",
        ".#+++++o+++++#.",
        ".#===========#.",
        ".#===========#.",
        ".#############.",
        "...............",
    ], {"#": "241933", "+": "ffda85", "=": "ad6532", "o": "422039"}))
    put("done", badge([
        "..###########..",
        "..#+++++++++#..",
        "###+++++++++###",
        "#+++++++++++++#",
        "#++++++++vvv++#",
        "#++++++++vvv++#",
        "#++vv++vvvvv++#",
        "#++vv++vvv++++#",
        "#++vvvvvvv++++#",
        "#++vvvvv++++++#",
        "#++++vvv++++++#",
        "#+++++++++++++#",
        "###+++++++++###",
        "..#+++++++++#..",
        "..###########..",
    ], {"#": "1c2a3c", "+": "116956", "v": "affece"}))
    assert len(sprites) == 21 * 3 + 12 + 2
    return sprites
