"""Generate the private, offline shopping list. No game files or network required by the HTML."""
import json
from pathlib import Path
import sys
import night_balance as m

HERE = Path(__file__).parent
TERMS = {
    "iron_ingot":"Железо","copper_ingot":"Медь","gold_ingot":"Золото","redstone":"Редстоун",
    "diamond":"Алмаз","gold_nugget":"Золотой самородок","iron_nugget":"Кусочек железа",
    "snow_block":"Снежный блок","snowball":"Снежок","string":"Нить","sand":"Песок",
    "stone":"Камень","cobblestone":"Булыжник","polished_andesite":"Полированный андезит",
    "stick":"Палка","planks":"Любые доски","spruce_planks":"Еловые доски","spruce_log":"Еловое бревно",
    "spruce_sapling":"Саженец ели","spruce_slab":"Еловая плита","spruce_sign":"Еловая табличка",
    "white_wool":"Шерсть","white_banner":"Флаг","glass":"Стекло","charcoal":"Древесный уголь",
    "lapis_lazuli":"Лазурит","bone_meal":"Костная мука","gravel":"Гравий","paper":"Бумага",
    "stone_bricks":"Каменные кирпичи","smooth_stone":"Гладкий камень","obsidian":"Обсидиан",
    "iron_bars":"Железные прутья","iron_trapdoor":"Железный люк","iron_block":"Железный блок",
    "copper_block":"Медный блок","lapis_block":"Лазуритовый блок","redstone_block":"Блок редстоуна",
    "redstone_torch":"Красный факел","repeater":"Повторитель","compass":"Компас","clock":"Часы",
    "tripwire_hook":"Натяжной датчик","piston":"Поршень","furnace":"Печь","blast_furnace":"Плавильная печь",
    "lever":"Рычаг","bow":"Лук","crossbow":"Арбалет","bucket":"Ведро","chest":"Сундук",
    "glass_bottle":"Пузырёк","lightning_rod":"Громоотвод","note_block":"Нотный блок",
    "stone_button":"Каменная кнопка","dispenser":"Раздатчик"
}


def catalog():
    m.check()
    labels = json.loads((m.ROOT / "resources/assets/frostbases/lang/ru_ru.json").read_bytes())
    names = dict(TERMS)
    loads, finishes, shapes = {}, [], {}
    for key in m.CRAFTS:
        if not key.startswith("frostbases:"):
            continue
        slug = key.split(":")[1]
        if slug == "mechanics_journal":
            names[key] = "Журнал механика"
        else:
            names[key] = labels.get("block.frostbases."+slug) or labels["item.frostbases."+slug]
        if slug+"_standard" in m.recipes:
            assert m.CRAFTS[key][1]["snow_block"] == 1
            finishes.append(slug)
        recipe=m.recipes.get(slug+"_standard",m.recipes.get(slug))
        parts=m.CRAFTS[key][1]
        shapes[slug]=[""]*9
        for y,row in enumerate(m.normalized(recipe)):
            for x,opts in enumerate(row):
                if not opts:
                    continue
                choices=[v.removeprefix("minecraft:") for v in opts]
                if choices[0].startswith("spruce_") and slug!="mechanics_journal":
                    assert choices[0].replace("spruce_","birch_") in choices
                shapes[slug][3*y+x]=next(c for c in choices if c in parts)
        cost = m.power({slug:1})
        loads[slug] = [cost[a] for a in ("idle","alarm","peak","capacity","out","source","variable_peak")]
        for item in m.bill({slug:1}):
            assert item in names, item
    for name in loads:
        for ingredient in m.CRAFTS["frostbases:"+name][1]:
            assert ingredient in names, ingredient
    return dict(catalog=m.CRAFTS, names=names, families=finishes, loads=loads, presets=m.cases, shapes=shapes,
                line=m.rules["LINE"], coal=m.rules["COAL"], diamonds=m.rules["SEAL_GEMS"],
                eyes=m.rules["SEAL_PRICE"], tank=m.rules["FLOOD_CAP"])


def export(path):
    data = json.dumps(catalog(), ensure_ascii=False, separators=(",",":")).replace("<", "\\u003c")
    text = (HERE / "workbench.html").read_text(encoding="utf-8")
    assert text.count("/* DATA */null") == 1
    with path.open("x", encoding="utf-8", newline="\n") as out:
        out.write(text.replace("/* DATA */null", data))
    print("Workbench", path)


if __name__ == "__main__":
    if len(sys.argv)!=2 or Path(sys.argv[1]).suffix.lower()!=".html":
        raise SystemExit("python tools/bench_planner.py path/to/Workshop.html")
    export(Path(sys.argv[1]))
