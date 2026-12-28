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
    "white_wool":"Белая шерсть","green_wool":"Зелёная шерсть","green_dye":"Зелёный краситель","white_banner":"Флаг","glass":"Стекло","charcoal":"Древесный уголь",
    "lapis_lazuli":"Лазурит","bone_meal":"Костная мука","gravel":"Гравий","paper":"Бумага",
    "stone_bricks":"Каменные кирпичи","smooth_stone":"Гладкий камень","obsidian":"Обсидиан",
    "iron_bars":"Железные прутья","iron_trapdoor":"Железный люк","iron_block":"Железный блок",
    "copper_block":"Медный блок","lapis_block":"Лазуритовый блок","redstone_block":"Блок редстоуна",
    "redstone_torch":"Красный факел","repeater":"Повторитель","compass":"Компас","clock":"Часы",
    "tripwire_hook":"Натяжной датчик","piston":"Поршень","furnace":"Печь","blast_furnace":"Плавильная печь",
    "lever":"Рычаг","bow":"Лук","crossbow":"Арбалет","bucket":"Ведро","chest":"Сундук",
    "glass_bottle":"Пузырёк","lightning_rod":"Громоотвод","note_block":"Нотный блок",
    "stone_button":"Каменная кнопка","dispenser":"Раздатчик",
    "daylight_detector":"Датчик света","book":"Книга","leather":"Кожа","barrel":"Бочка",
    "amethyst_shard":"Осколок аметиста","tnt":"Динамит","gunpowder":"Порох","ice":"Лёд",
    "quartz":"Кварц Нижнего мира","andesite":"Андезит","brick":"Кирпич",
    "stone_pressure_plate":"Каменная плита","water250":"Вода · 250 мБ","slime_ball":"Слизь",
    "create:iron_sheet":"Железный лист","create:copper_sheet":"Медный лист","create:golden_sheet":"Золотой лист",
    "create:brass_sheet":"Латунный лист","create:brass_ingot":"Латунь","create:zinc_ingot":"Цинк",
    "create:andesite_alloy":"Андезитовый сплав","create:mechanical_pump":"Механическая помпа",
    "create:fluid_tank":"Бак Create","create:fluid_pipe":"Труба Create",
    "create:shaft":"Вал","create:cogwheel":"Шестерня","create:rose_quartz":"Розовый кварц",
    "create:electron_tube":"Электронная лампа","create:polished_rose_quartz":"Полированный кварц",
    "create:steam_engine":"Паровой двигатель","create:precision_mechanism":"Точный механизм",
    "create:wheat_flour":"Пшеничная мука","flint":"Кремень","glass_pane":"Стеклянная панель",
    "create:water_wheel":"Водяное колесо","create:sand_paper":"Наждачная бумага",
    "create:depot":"Депо","create:chute":"Жёлоб","create:large_cogwheel":"Большая шестерня",
    "create:hand_crank":"Рукоять","create:andesite_casing":"Андезитовый корпус",
    "create:mechanical_mixer":"Механический миксер","create:clutch":"Муфта",
    "create:mechanical_press":"Механический пресс","create:gearshift":"Реверс",
    "create:whisk":"Венчик","create:basin":"Чаша","create:propeller":"Пропеллер",
    "create:encased_fan":"Корпусной вентилятор",
    "spruce_door":"Еловая дверь","hopper":"Воронка","yellow_wool":"Жёлтая шерсть",
    "purple_wool":"Фиолетовая шерсть","yellow_dye":"Жёлтый краситель","purple_dye":"Фиолетовый краситель"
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
            names[key] = "Книга механика"
        elif slug == "decoy_lens":
            names[key] = "Муляж камеры"
        else:
            names[key] = labels.get("block.frostbases."+slug) or labels["item.frostbases."+slug]
        if slug+"_standard" in m.recipes:
            assert m.CRAFTS[key][1]["snow_block"] == 1
            finishes.append(slug)
        recipe=m.recipes.get(slug+"_standard",m.recipes.get(slug))
        parts=m.CRAFTS[key][1]
        shapes[slug]=[""]*9
        if slug in m.PROCESS:
            for x,item in enumerate(m.PROCESS[slug]["items"]):
                shapes[slug][x]=item
        else:
            for y,row in enumerate(m.normalized(recipe)):
                for x,opts in enumerate(row):
                    if not opts:continue
                    choices=[v.removeprefix("minecraft:") for v in opts]
                    shapes[slug][3*y+x]=next(c for c in choices if c in parts)
        cost = m.power({slug:1})
        loads[slug] = [cost[a] for a in ("idle","alarm","peak","capacity","out","source","variable_peak")]
        for item in m.bill({slug:1}):
            assert item in names, item
    for part in m.CRAFTS:
        if part.startswith("create:"):assert part in names,part
        if part.startswith("frostbases:"):
            for ingredient in m.CRAFTS[part][1]:
                assert ingredient in names,ingredient
    presets = dict(m.cases)
    external = {}
    for key,kit in m.SETUPS.items():
        tools,plant=m.JOBS[key]
        presets[key]=kit
        external[key]=m.EXTRAS[key]
        if tools:
            presets[key+" · вместе с цехом"]=dict(m.Counter(kit)+m.Counter(tools))
            external[key+" · вместе с цехом"]=dict(m.Counter(plant)+m.Counter(m.EXTRAS[key]))
        presets["Ремонт · "+key]=m.RESTORE[key]
    assert all(x in names for kit in external.values() for x in kit)
    return dict(catalog=m.CRAFTS, names=names, families=finishes, loads=loads, presets=presets, extras=external, shapes=shapes,
                process=m.PROCESS,line=m.rules["LINE"], coal=m.rules["COAL"], tank=m.rules["FLOOD_CAP"],
                charge=m.rules["DOCK_RATE"], solder=m.rules["SOLDER_RATE"], pump=m.rules["PUMP_RUN"],
                port=m.rules["LOCAL_FE"], local=m.rules["LOCAL_PORTS"], mast=m.rules["MAST_FE"],
                pack=m.rules["PACK"], cistern=m.rules["CISTERN_CAP"], valve=m.rules["FLOOD_RUN"],
                seal=m.rules["SEAL_WAIT"]*20*m.rules["SEAL_RUN"])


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
