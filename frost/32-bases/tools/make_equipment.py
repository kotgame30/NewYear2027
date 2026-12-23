"""Build original voxel shells and equal-cost cosmetics. Python 3, standard library only."""
from pathlib import Path
import json
from materials import materials
from console_art import console_art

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


from geometry import components, closed
from decals import stickers


def articulated(path, parent, refs, parts=None):
    model = {"parent": "frostbases:block/"+parent, "textures": {k: "frostbases:block/"+v for k,v in refs.items()}}
    if not parts:
        save(path, model)
        return
    path.parent.mkdir(parents=True, exist_ok=True)
    encoded = json.dumps(model, indent=2)[:-2]
    rows = (json.dumps(item, separators=(",", ":")) for item in parts)
    path.write_text(encoded + ',\n  "elements": [\n    ' + ',\n    '.join(rows) +
                    '\n  ]\n}\n', encoding='utf-8', newline='\n')


def devices():
    for name, *_ in SERIES:
        groups = components(name)
        for part, parts in groups.items():
            kind = "core" if part in ("base", "head", "control") else "vault"
            refs = references(name, kind)
            root = "device/"+name+"_"+part
            articulated(ASSETS / f"models/block/{root}.json", kind+"_shell", refs, parts)
            for status in (("off","fault","alarm") if part=="head" else
                           ("open","breached","alarm","sealed") if part=="case" else ()):
                colors = {"off":"black","fault":"red","alarm":"red","breached":"violet","sealed":"amber","open":"green"}
                appearance = {"lamp":colors[status]}
                if part == "head" and status=="fault":
                    appearance["dial"] = "core_"+name+"_fault"
                if part == "head" and status=="off":
                    appearance["dial"] = "core_"+name+"_off"
                if status in ("alarm","fault","breached"):
                    appearance["reaction"] = name+"_react"
                    if name=="despicable":
                        appearance["mouth"] = name+"_shock"
                elif status=="off":
                    appearance["reaction"] = name+"_sleep"
                articulated(ASSETS / f"models/block/{root}_{status}.json", root, appearance)
        for kind in TYPES:
            stem = kind+"_"+name
            articulated(ASSETS / f"models/block/{stem}.json", kind+"_shell", references(name, kind), closed(groups, kind))
            if kind == "core":
                articulated(ASSETS / f"models/block/{stem}_fault.json", stem, {"dial":stem+"_fault", "lamp":"red",
                                                                            "reaction":name+"_react"})


def references(name, kind):
    return dict(coat=name, dial=kind+"_"+name, lamp="violet" if name=="phineas" else "amber",
                badge=name+"_badge", rear=name+"_rear", title=name+"_title", reaction=name+"_display",
                display=name+"_display", label=name+"_label", denim="denim", turquoise="turquoise", red="red", tube="tube", mouth="despicable_label")


def build():
    materials(ASSETS / "textures/block")
    console_art(ASSETS / "textures/gui")
    stickers(ASSETS / "textures/block")
    devices()
    langs = {lang: json.loads((ASSETS / f"lang/{lang}.json").read_text("utf-8")) for lang in ["ru_ru", "en_us"]}
    for kind, (ru, en, pattern, base) in TYPES.items():
        held = [.19]*3 if kind == "core" else [.16]*3
        save(ASSETS / f"models/block/{kind}_shell.json", {
            "parent": "minecraft:block/block",
            "textures": {"particle": "frostbases:block/steel", "steel": "frostbases:block/steel",
                         "edge": "frostbases:block/edge", "black": "frostbases:block/black"},
            "display": {
                "gui": {"rotation":[26, 225, 0], "translation":[0,0,0], "scale":[.39,.39,.39] if kind=="core" else [.328,.328,.328]},
                "ground": {"rotation":[0,0,0], "translation":[0,3,0], "scale":[.18,.18,.18]},
                "fixed": {"rotation":[0,180,0], "translation":[0,0,0], "scale":[.34,.34,.34]},
                "firstperson_righthand": {"rotation":[5, 135, 0], "translation":[.1,3.0,0], "scale":held},
                "firstperson_lefthand": {"rotation":[5, 315, 0], "translation":[.1,3.0,0], "scale":held},
                "thirdperson_righthand": {"rotation":[60, 40, 0], "translation":[0,2.5,0], "scale":[.23,.23,.23]}
            }
        })
        variants = {"":{"model":"frostbases:block/frame"}}
        outputs = []
        overrides = []
        for lang, label in zip(langs.values(), (ru, en)):
            lang[f"block.frostbases.{kind}"] = label
        for i, (name, wool, _, title_ru, title_en) in enumerate(SERIES, 1):
            for lang, label in zip(langs.values(), (f"{ru} · {title_ru}", f"{en} · {title_en}")):
                lang[f"block.frostbases.{kind}.{name}"] = label
            if name == "despicable":
                langs["ru_ru"][f"block.frostbases.{kind}.{name}"] = ("Банано-ядро" if kind=="core" else "Сейф «Не трогать!»") + " · Миньоны"
            elif name == "phineas":
                langs["ru_ru"][f"block.frostbases.{kind}.{name}"] = ("Ядро-инатор" if kind=="core" else "Сейф-инатор") + " · Финес и Ферб"
            stem = f"{kind}_{name}"
            # Multipart proxies are rendered once by the controller. They share only a particle texture.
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
    langs["ru_ru"].update({
        "item.frostbases.series.standard": "Северная экспедиция",
        "item.frostbases.series.despicable": "Гадкий я · Миньоны · КБ «Банан»",
        "item.frostbases.series.phineas": "Фуфелшмертц Пакостинг Инкорпорейтед",
        "item.frostbases.phineas.studio": "Doofenshmirtz Evil Inc. · Финес и Ферб",
        "item.frostbases.footprint.core": "1 × 2 · Оставьте место сверху. ПКМ для настройки.",
        "item.frostbases.footprint.vault": "2 × 2 · Ставьте за левый нижний угол. ПКМ для монтажа.",
        "block.frostbases.frame": "Корпус оборудования",
    })
    langs["en_us"].update({
        "item.frostbases.series.standard": "Northern Expedition",
        "item.frostbases.series.despicable": "Despicable Me · Minions · Banana Works",
        "item.frostbases.series.phineas": "Doofenshmirtz Evil Incorporated",
        "item.frostbases.phineas.studio": "Phineas and Ferb",
        "item.frostbases.footprint.core": "1 × 2 · Leave space above. Right-click to set up.",
        "item.frostbases.footprint.vault": "2 × 2 · Place bottom left. Right-click to secure.",
        "block.frostbases.frame": "Equipment housing",
    })
    for lang, content in langs.items():
        save(ASSETS / f"lang/{lang}.json", content)


if __name__ == "__main__":
    build()
