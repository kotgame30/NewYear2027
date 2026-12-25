#!/usr/bin/env python3
"""Reproduce the candidate's example bills of materials and FE envelopes, using only the standard library."""
from collections import Counter
import json
import math
from pathlib import Path
import re

ROOT=Path(__file__).resolve().parents[1]
recipes={p.stem:json.loads(p.read_bytes()) for p in (ROOT/"resources/data/frostbases/recipe").glob("*.json")}
text=(ROOT/"src/frostbases/Rules.java").read_text(encoding="utf-8")
rules={name:int(value) for name,value in re.findall(r'IntValue\s+([A-Z_]+)\s*=\s*number\("[^"]+",\s*(\d+)',text)}
cases={
    "Свой дом и тайник":dict(core=1,vault=1),
    "Ночной дозор":dict(beam=1,lens=1,viewer=1,patrol=1,battery=1,horn=1,cable=12),
    "Белая завеса":dict(diffuser=1,cell=1,mist_dose=4,cable=3,crank=1),
    "Первый рейд":dict(drill=1,wedge=1,finder=1),
    "Последняя печать":dict(last_seal=1,battery=1,cable=6),
    "Заправка без пасеки":dict(diffuser=1,resin_dose=6,mist_dose=4,cell=1,cable=2,crank=1),
    "Стена с бойницей":dict(steel=5,steel_slab=4,steel_panel=3,armour_glass=2),
    "Набор для поиска":dict(finder=1),
    "Метка на одну вещь":dict(mark=1),
    "Контроль входа":dict(lock=1,escape=1,trip=1,bell=1,cable=6,cell=1),
    "Дым (4 выпуска)":dict(mist_dose=4),
    "Янтарь (4 выпуска)":dict(resin_dose=4),
    "Бассейн на 60 вёдер":dict(sluice=1,battery=1,cable=6,crank=1),
    "Звонок к обычной двери":dict(trip=1,bell=1,cable=2),
    "Землянка":dict(core=1,vault=1,hatch=1,trip=2,bell=1,cable=6,timber=8),
    "Свет от рукоятки":dict(crank=1,battery=1,cable=6,lamp=1),
    "Шлюз с водой и завесой":dict(generator=1,battery=1,cable=16,lock=1,sluice=1,
        trip=1,horn=1,patrol=1,diffuser=1,escape=1),
    "Мастерская":dict(core=1,vault=1,lock=1,hatch=1,generator=1,battery=1,distributor=1,
        cable=23,lamp=2,beam=1,watch=1,patrol=1,horn=1,lens=1,viewer=1,masonry=8,armour_glass=6),
    "Бункер":dict(core=1,vault=1,lock=1,hatch=1,shutter=1,secret=1,remote=1,generator=1,bank=1,
        distributor=2,cable=47,lamp=3,trip=2,bell=1,beam=1,watch=1,geophone=1,patrol=1,horn=1,
        periscope=1,lens=1,viewer=1,dispatch=1,sequencer=1,snare=1,sentry=1,diffuser=1,
        escape=1,last_seal=1,masonry=24,steel=6,armour_glass=6,baffle=4)
}
# Selected vanilla conversions. Sticks, planks, smelted stone, wool and glass are
# purchasing units, not an estimate of travel, tool wear, furnace fuel or logs.
parts={
    "lapis_block":(1,dict(lapis_lazuli=9)),
    "gold_nugget":(9,dict(gold_ingot=1)), "white_banner":(1,dict(white_wool=6,stick=1)),
    "spruce_sign":(3,dict(spruce_planks=6,stick=1)),
    "dispenser":(1,dict(cobblestone=7,redstone=1,bow=1)), "bow":(1,dict(string=3,stick=3)),
    "compass":(1,dict(iron_ingot=4,redstone=1)), "bucket":(1,dict(iron_ingot=3)),
    "redstone_torch":(1,dict(redstone=1,stick=1)),
    "iron_bars":(16,dict(iron_ingot=6)), "iron_nugget":(9,dict(iron_ingot=1)),
    "iron_block":(1,dict(iron_ingot=9)), "copper_block":(1,dict(copper_ingot=9)),
    "redstone_block":(1,dict(redstone=9)), "furnace":(1,dict(cobblestone=8)),
    "iron_trapdoor":(1,dict(iron_ingot=4)), "blast_furnace":(1,dict(iron_ingot=5,furnace=1,smooth_stone=3)),
    "spyglass":(1,dict(copper_ingot=2,amethyst_shard=1)), "clock":(1,dict(gold_ingot=4,redstone=1)),
    "tripwire_hook":(2,dict(iron_ingot=1,stick=1,planks=1)), "glass_bottle":(3,dict(glass=3)),
    "crossbow":(1,dict(iron_ingot=1,stick=3,tripwire_hook=1,string=2)),
    "note_block":(1,dict(planks=8,redstone=1)), "lever":(1,dict(stick=1,cobblestone=1)),
    "repeater":(1,dict(redstone=3,stone=3,stick=2)), "lightning_rod":(1,dict(copper_ingot=3)),
    "piston":(1,dict(iron_ingot=1,cobblestone=4,planks=3,redstone=1)),
    "sticky_piston":(1,dict(slime_ball=1,piston=1)), "spruce_slab":(6,dict(spruce_planks=3)),
    "chest":(1,dict(planks=8)), "stone_button":(1,dict(stone=1))
}
def normalized(recipe):
    pattern=recipe["pattern"]
    def key(c):
        if c==" ":return ()
        obj=recipe["key"][c]
        return tuple(v["item"] for v in (obj if isinstance(obj,list) else [obj]))
    return tuple(tuple(key(c) for c in row) for row in pattern)

def check():
    count=0
    used={}
    for name,value in recipes.items():
        shape=normalized(value)
        # Compare actual alternatives as well as mirror images.
        for other,second in used.items():
            if len(shape)!=len(second) or len(shape[0])!=len(second[0]):continue
            for sign in [1,-1]:
                if all((not a and not b) or set(a)&set(b) for row,peer in zip(shape,second)
                       for a,b in zip(row,peer[::sign])):
                    raise ValueError(f"{name} collides with {other}")
        used[name]=shape
        if not name.endswith("_standard"):continue
        for skin,color in (("despicable","yellow_wool"),("phineas","purple_wool")):
            alt=recipes[name[:-8]+skin]
            delta=[(x,y) for row,peer in zip(shape,normalized(alt),strict=True)
                for x,y in zip(row,peer,strict=True) if x!=y]
            assert len(delta)==1 and delta[0][0][0]=="minecraft:snow_block" and delta[0][1][0]=="minecraft:"+color,(name,skin)
            assert not set(delta[0][0]) & set(delta[0][1]),(name,skin)
            assert alt["result"]["id"]==value["result"]["id"] and alt["result"]["count"]==value["result"]["count"]
            assert alt["group"]==value["group"]
        count+=1
    # No mandatory expedition outside the winter overworld or into a geode.
    rare={"soul_sand","glowstone","blaze_powder","blaze_rod","ender_eye","nether_star",
        "amethyst_shard","honey_bottle","honeycomb","magma_cream","quartz","spyglass",
        "daylight_detector","comparator","slime_ball","sticky_piston","honey_block"}
    for recipe,shape in used.items():
        for row in shape:
            for slot in row:
                if not slot:continue
                allowed={v.split(':')[-1] for v in slot}
                assert allowed-rare,(recipe,allowed)
    return count

# Batch accounting covers every workstation output including walls cut into
# stairs, slabs and panels. Keep separate namespaces for devices and parts.
def catalog():
    table = {name:(size, dict(inputs)) for name, (size, inputs) in parts.items()}
    for key in sorted(recipes):
        if key.endswith(("_despicable", "_phineas")):
            continue
        name = key.removesuffix("_standard")
        recipe = recipes[key]
        cost = Counter()
        for row in normalized(recipe):
            for choice in row:
                if not choice:
                    continue
                item = choice[0]
                # Use the wood alternative when a winter sign or slab works.
                if item in ("minecraft:paper", "minecraft:book"):
                    item = next((v for v in choice if v in ("minecraft:spruce_sign", "minecraft:spruce_slab")), item)
                cost[item.removeprefix("minecraft:")] += 1
        table["frostbases:" + name] = (recipe["result"].get("count", 1), dict(cost))
    # Process parents before children so all requests for a component are
    # merged before rounding up the number of crafts.
    order = []
    remaining = set(table)
    while remaining:
        children = {c for k in remaining for c in table[k][1]}
        layer = remaining - children
        if not layer:
            raise ValueError("Cycle in ingredient graph")
        order.extend(sorted(layer))
        remaining -= layer
    return {k:table[k] for k in order}


CRAFTS = catalog()


def bill(setup):
    cost = Counter({"frostbases:" + key:qty for key,qty in setup.items()})
    if not set(cost) <= CRAFTS.keys() or any(type(q) is not int or q < 0 for q in cost.values()):
        raise ValueError("Unknown device or count")
    # Include the reflector a working beam needs. No assumption of a geode.
    cost["polished_andesite"] += setup.get("beam", 0)
    for name, (size, ingredients) in CRAFTS.items():
        batches = math.ceil(cost.pop(name, 0) / size)
        if batches:
            for item,qty in ingredients.items():
                cost[item] += qty * batches
    assert all(not k.startswith("frostbases:") for k in cost)
    return +cost

def power(setup):
    n=Counter(setup)
    fixed={k:rules[k.upper()] for k in ("lock","remote","shutter")}
    fixed.update(lamp=rules["LIGHT"],watch=rules["WATCH_COST"],beam=rules["WATCH_COST"],
        geophone=rules["WATCH_COST"],patrol=rules["ALARM_COST"],horn=rules["ALARM_COST"],
        sequencer=rules["ALARM_COST"],dispatch=rules["ALARM_COST"]+1,lens=rules["CAMERA_FE"],
        viewer=rules["CAMERA_FE"],periscope=rules["CAMERA_FE"]+1,sentry=rules["GUARD_IDLE"],
        diffuser=rules["MIST_IDLE"],sluice=1,last_seal=rules["SEAL_COST"])
    idle=sum(n[k]*rate for k,rate in fixed.items())
    # One live feed, not every camera. Alarm load is a transient upper bound.
    alarm=idle+2*min(n["lens"]+n["periscope"],n["viewer"])+n["dispatch"]+n["sentry"]*rules["GUARD_ACTIVE"]+n["diffuser"]*rules["MIST_FLOW"]
    alarm+=n["sluice"]*(rules["FLOOD_RUN"]-1)
    peak=alarm+n["last_seal"]*(rules["SEAL_RUN"]-rules["SEAL_COST"])
    capacity=n["cell"]*rules["CELL_CAP"]+n["battery"]*rules["STORAGE"]+n["bank"]*rules["BANK_CAP"]
    out=n["cell"]*rules["CELL_OUT"]+n["battery"]*rules["DISCHARGE"]+n["bank"]*rules["BANK_OUT"]
    source=n["generator"]*rules["GENERATION"]+n["turbo"]*rules["TURBO"]
    variable=n["crank"]*rules["HAND_OUT"]+n["solar"]*rules["SOLAR"]+n["wind"]*rules["WIND"]
    minutes=lambda cap,use:round(cap/use/1200,1) if use else None
    return dict(idle=idle,alarm=alarm,peak=peak,source=source,variable_peak=variable,capacity=capacity,out=out,
                normal_minutes=minutes(capacity,idle),peak_minutes=minutes(capacity,peak),
                coal_minutes=minutes(rules["COAL"],idle),
                ten_second_peak=capacity//(peak*200) if peak else None,
                full_peak_supply=peak<=min(out,rules["LINE"]))
if __name__=="__main__":
    groups=check()
    # Six steel blocks in total means a single batch, not two.
    assert bill(dict(steel=3,steel_slab=6))==bill(dict(steel=6))
    assert bill(dict(steel=3,steel_panel=1))==bill(dict(steel=7))
    assert bill(dict(cable=1))==bill(dict(cable=12)) and bill(dict(cable=13))["string"]==2
    for part in CRAFTS:
        if part.startswith("frostbases:"):
            assert bill({part.split(":")[1]:1})
    results={k:dict(setup=v,materials=bill(v),energy=power(v)) for k,v in cases.items()}
    print(json.dumps(dict(recipes=len(recipes),equal_groups=groups,scan_samples=rules["FINDER_CAP"]//rules["SCAN_COST"],
        seal_charge=rules["SEAL_RUN"]*(rules["SEAL_ARM"]+rules["SEAL_WAIT"])*20,cases=results),ensure_ascii=False,indent=2))
