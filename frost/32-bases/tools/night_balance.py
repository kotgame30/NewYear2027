#!/usr/bin/env python3
"""Reproduce the candidate's example bills of materials and FE envelopes, using only the standard library."""
from collections import Counter
import json
import math
from pathlib import Path
import re

ROOT=Path(__file__).resolve().parents[1]
DATA=ROOT/"resources/data/frostbases/recipe"
recipes={p.stem:r for p in DATA.glob("*.json")
         if (r:=json.loads(p.read_bytes()))["type"]=="minecraft:crafting_shaped"}
text=(ROOT/"src/frostbases/Rules.java").read_text(encoding="utf-8")
rules={name:int(value) for name,value in re.findall(r'IntValue\s+([A-Z_]+)\s*=\s*number\("[^"]+",\s*(\d+)',text)}
cases={
    "Первый тайник с пломбой":dict(trip=1,bell=1,cable=2,mechanical_seal=1),
    "Ложное убежище":dict(mechanical_seal=1,decoy_lens=2),
    "Свой дом и тайник":dict(core=1,vault=1),
    "Звонок к обычной двери":dict(trip=1,bell=1,cable=2),
    "Свет от рукоятки":dict(crank=1,cell=1,cable=6,lamp=1),
    "Землянка":dict(core=1,vault=1,hatch=1,trip=2,bell=1,cable=6,timber=8),
    "Ключи и монтаж":dict(spanner=1,cutters=1,tester=1,repair_kit=2,builders_chalk=1),
    "Свой цех":dict(fabricator=1,generator=1,cable=8,distributor=1,charger=1,meter=1,battery=1),
    "Первая пайка":dict(board=3,servo=2,pack=1),
    "Ночной дозор":dict(beam=1,lens=1,viewer=1,patrol=1,battery=1,horn=1,cable=12),
    "Дозор без кабеля во дворе":dict(watch=1,lens=1,radio=2,pack=2,charger=1,dispatch=1,
        viewer=1,patrol=1,battery=1,horn=1,cable=8,spanner=1),
    "Дальняя связь":dict(finder=1,dispatch=1,aerial=2,trip=1,cable=6,generator=1),
    "Контроль входа":dict(lock=1,escape=1,trip=1,bell=1,cable=6,cell=1,**{"pass":1}),
    "Белая завеса":dict(diffuser=1,cell=1,mist_dose=4,cable=3,crank=1),
    "Составы без пасеки":dict(resin_dose=6,mist_dose=4,frost_dose=4),
    "Тамбур на 60 вёдер":dict(sluice=1,battery=1,cable=6,crank=1),
    "Зал 7 × 13 на четыре слоя":dict(sluice=1,cistern=2,booster=1,battery=1,generator=1,cable=12),
    "Шлюз с водой и завесой":dict(generator=1,battery=1,cable=16,lock=1,sluice=1,
        trip=1,horn=1,patrol=1,diffuser=1,mist_dose=4,escape=1),
    "Стена с бойницей":dict(steel=5,steel_slab=4,steel_panel=3,armour_glass=2),
    "Метку в багаж":dict(finder=1,mark=1,cutters=1,pack=1),
    "Первый рейд":dict(drill=1,wedge=1,finder=1),
    "Последняя печать":dict(last_seal=1,cassette=1,battery=1,cable=6),
    "Мастерская":dict(core=1,vault=1,lock=1,hatch=1,generator=1,battery=1,distributor=1,
        cable=23,lamp=2,beam=1,watch=1,patrol=1,horn=1,lens=1,viewer=1,masonry=8,
        armour_glass=6,fabricator=1,charger=1,spanner=1,tester=1),
    "Бункер":dict(core=1,vault=1,lock=1,hatch=1,shutter=1,secret=1,remote=1,generator=1,bank=1,
        distributor=2,cable=47,lamp=3,trip=2,bell=1,beam=1,watch=1,geophone=1,patrol=1,horn=1,
        periscope=1,lens=1,viewer=1,dispatch=1,sequencer=1,snare=1,sentry=1,diffuser=1,
        escape=1,last_seal=1,cassette=1,masonry=24,steel=6,armour_glass=6,baffle=4)
}
# Selected vanilla conversions. Sticks, planks, smelted stone, wool and glass are
# purchasing units, not an estimate of travel, tool wear, furnace fuel or logs.
parts={
    # Ordinary Create 6.0.10 recipes on the accessible crafting route.
    # Treat a random precision mechanism as one purchased unit. Expanding
    # a successful roll as a guaranteed input would hide failures.
    "create:iron_sheet":(1,dict(iron_ingot=1)),
    "create:copper_sheet":(1,dict(copper_ingot=1)),
    "create:golden_sheet":(1,dict(gold_ingot=1)),
    "create:brass_sheet":(1,{"create:brass_ingot":1}),
    "create:brass_ingot":(2,{"copper_ingot":1,"create:zinc_ingot":1}),
    "create:andesite_alloy":(1,dict(andesite=2,iron_nugget=2)),
    "create:shaft":(8,{"create:andesite_alloy":2}),
    "create:cogwheel":(1,{"create:shaft":1,"planks":1}),
    "create:fluid_tank":(1,{"create:copper_sheet":2,"barrel":1}),
    "create:fluid_pipe":(4,{"create:copper_sheet":2,"copper_ingot":1}),
    "create:mechanical_pump":(1,{"create:fluid_pipe":1,"create:cogwheel":1}),
    "create:steam_engine":(1,{"create:golden_sheet":1,"copper_block":1,"create:andesite_alloy":1}),
    "create:electron_tube":(1,{"create:iron_sheet":1,"create:polished_rose_quartz":1}),
    "create:polished_rose_quartz":(1,{"create:rose_quartz":1}),
    "create:rose_quartz":(1,dict(quartz=1,redstone=8)),
    "barrel":(1,dict(planks=6,spruce_slab=2)),
    "book":(1,dict(paper=3,leather=1)),
    "daylight_detector":(1,dict(glass=3,quartz=3,spruce_slab=3)),
    "tnt":(1,dict(gunpowder=5,sand=4)),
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
TAGS={"c:plates/iron":"create:iron_sheet","c:plates/brass":"create:brass_sheet",
      "c:plates/copper":"create:copper_sheet","minecraft:spruce_logs":"minecraft:spruce_log",
      "minecraft:planks":"minecraft:planks"}
# The purchasing unit "planks" remains generic, but collision checking
# must also see every concrete choice of the vanilla planks tag.
PLANK_CHOICES={"minecraft:"+x+"_planks" for x in
    ("oak","spruce","birch","jungle","acacia","dark_oak","mangrove","cherry","bamboo","crimson","warped")}
def overlap(cell):
    values=set(cell)
    return values|PLANK_CHOICES if "minecraft:planks" in values else values
def material(obj):
    if "item" in obj:return obj["item"]
    if "tag" in obj:return TAGS[obj["tag"]]
    if "fluid" in obj:
        assert obj["fluid"]=="minecraft:water" and obj["amount"]==250
        return "water250"
    raise ValueError(obj)

# Product, batch, inputs, process and work come from the same data as the game.
def processes():
    source=(ROOT/"src/frostbases/Pattern.java").read_text("utf8")
    plans={}
    for result,n,fe,fill in re.findall(r'^[ ]+[A-Z_]+\(([A-Z_]+),\s*(\d+),\s*(\d+), (.+)\)[,;]',source,re.M):
        parts=[]
        for value in fill.split(', '):
            if value.startswith("Items."): item=value[6:].lower()
            elif value.startswith('"'): item="create:"+value.strip('"')
            else: item='frostbases:'+value.lower()
            parts.append(item)
        assert len(parts)==3 and result not in plans
        plans[result.lower()]=dict(count=int(n),items=parts,kind="solder",fe=int(fe))
    assert len(plans)==6
    for stem in ("compacting/substrate","sandpaper_polishing/optic","resin_dose","mist_dose","frost_dose"):
        recipe=json.loads((DATA/(stem+".json")).read_bytes())
        out=recipe['results'][0]
        parts=[material(x).removeprefix('minecraft:') for x in recipe['ingredients']]
        kind=recipe["type"].split(':')[-1]
        if recipe.get("heat_requirement")=="heated":kind="heated"
        plans[out['id'].split(':')[-1]]=dict(count=out.get("count",1),items=parts,kind=kind,fe=0)
    return plans
PROCESS=processes()
def normalized(recipe):
    pattern=recipe["pattern"]
    def key(c):
        if c==" ":return ()
        obj=recipe["key"][c]
        return tuple(material(v) for v in (obj if isinstance(obj,list) else [obj]))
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
                if all((not a and not b) or overlap(a)&overlap(b) for row,peer in zip(shape,second)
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
    assert count==47 and len(recipes)==181
    assert used['solar_standard'][1][0]==('minecraft:daylight_detector',)
    assert PROCESS['driver']['items'][2]=='create:electron_tube'
    assert PROCESS['mist_dose']['kind']==PROCESS['resin_dose']['kind']=='heated'
    assert PROCESS['frost_dose']['kind']=='mixing'
    assert "create:precision_mechanism" in {x for line in used['last_seal_standard'] for cell in line for x in cell}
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
    for part,plan in PROCESS.items():
        key='frostbases:'+part
        assert key not in table
        table[key]=(plan['count'],dict(Counter(plan['items'])))
    # Process parents before children so all requests for a component are
    # merged before rounding up the number of crafts.
    order = []
    remaining = set(table)
    while remaining:
        children = {c for k in remaining for c in table[k][1]}
        if any("snow_block" in table[k][1] for k in remaining):children.add("gold_nugget")
        layer = remaining - children
        if not layer:
            raise ValueError("Cycle in ingredient graph")
        order.extend(sorted(layer))
        remaining -= layer
    return {k:table[k] for k in order}


CRAFTS = catalog()


def bill(setup,trim="snow_block",packed=False,inventory=None):
    cost = Counter({"frostbases:" + key:qty for key,qty in setup.items()})
    if not set(cost) <= CRAFTS.keys() or any(type(q) is not int or q < 0 for q in cost.values()):
        raise ValueError("Unknown device or count")
    # Include the reflector a working beam needs. No assumption of a geode.
    cost["polished_andesite"] += setup.get("beam", 0)
    if trim not in ("snow_block","gold_nugget","lapis_lazuli"):raise ValueError(trim)
    if inventory:
        for name,qty in inventory.items():
            if type(qty)!=int or qty<0:raise ValueError(qty)
            cost[name]-=qty
    for name, (size, ingredients) in CRAFTS.items():
        if packed and name.startswith("create:"):continue
        batches = math.ceil(max(0,cost.pop(name, 0)) / size)
        if batches:
            for item,qty in ingredients.items():
                if item=="snow_block" and name.startswith("frostbases:"):item=trim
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
    # Loose radio boards are fitted to the available field devices first.
    # Includes their draw in the total even if supplied by their own cells.
    radio=min(n["radio"],sum(n[k] for k in ("beam","watch","lens","geophone","horn")))
    idle+=radio*rules["LOCAL_FE"]+min(n["aerial"],n["dispatch"])*rules["MAST_FE"]
    # One live feed, not every camera. Alarm load is a transient upper bound.
    alarm=idle+2*min(n["lens"]+n["periscope"],n["viewer"])+n["dispatch"]+n["sentry"]*rules["GUARD_ACTIVE"]+n["diffuser"]*rules["MIST_FLOW"]
    alarm+=n["sluice"]*(rules["FLOOD_RUN"]-1)
    alarm+=n["booster"]*rules["PUMP_RUN"]
    peak=alarm+n["fabricator"]*rules["SOLDER_RATE"]+n["charger"]*rules["DOCK_RATE"]+n["shredder"]*16
    peak+=n["last_seal"]*(rules["SEAL_RUN"]-rules["SEAL_COST"])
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
    # Wall shapes share the same 8-plate batch.
    assert bill(dict(steel=3,steel_slab=6))==bill(dict(steel=6))
    assert bill(dict(steel=3,steel_panel=1))==bill(dict(steel=7))
    assert bill(dict(steel=9))==bill(dict(steel=16))
    assert bill(dict(board=3))==dict(copper_ingot=1,brick=1,redstone=2,gold_ingot=1)
    assert bill(dict(board=3),inventory={"frostbases:substrate":1})==dict(redstone=1,gold_ingot=1)
    assert bill(dict(mark=1),packed=True)["amethyst_shard"]==1
    assert bill(dict(cassette=1))["gunpowder"]==5
    assert bill(dict(booster=1))["create:zinc_ingot"]==1
    assert bill(dict(mist_dose=5))["water250"]==2
    assert bill(dict(cable=1))==bill(dict(cable=12)) and bill(dict(cable=13))["string"]==2
    for part in CRAFTS:
        if part.startswith("frostbases:"):
            assert bill({part.split(":")[1]:1})
    # The first session must not require FE, heated Create, or a skilled engineer.
    for name in ("Первый тайник с пломбой","Звонок к обычной двери","Ложное убежище","Землянка"):
        setup=cases[name]
        assert power(setup)["peak"]==0 and not any(k.startswith("create:") for k in bill(setup,packed=True))
    assert tuple(bill(cases["Первый тайник с пломбой"])[k] for k in ("iron_ingot","copper_ingot","redstone"))==(2,7,0)
    assert tuple(bill(cases["Ложное убежище"])[k] for k in ("iron_ingot","copper_ingot","redstone"))==(1,1,0)
    assert tuple(bill(cases["Звонок к обычной двери"])[k] for k in ("iron_ingot","copper_ingot","redstone"))==(1,7,0)
    assert tuple(bill(cases["Землянка"])[k] for k in ("iron_ingot","copper_ingot","redstone"))==(13,11,1)
    assert tuple(bill(cases["Бункер"])[k] for k in ("iron_ingot","copper_ingot","redstone"))==(80,95,55)
    results={k:dict(setup=v,materials=bill(v),energy=power(v)) for k,v in cases.items()}
    print(json.dumps(dict(recipes=len(recipes),equal_groups=groups,scan_samples=rules["FINDER_CAP"]//rules["SCAN_COST"],
        seal_charge=rules["SEAL_RUN"]*rules["SEAL_WAIT"]*20,cases=results),ensure_ascii=False,indent=2))
