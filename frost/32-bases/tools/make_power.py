"""Bake original models, inventory miniatures, recipes and labels. Python 3, no downloads."""
from copy import deepcopy
from surfaces import resolve
from pathlib import Path
from atomic_art import put
import json
from power_paint import FINISHES, atlas
from power_machines import machinery
from frontier_power import AUX, auxiliary
from field_panels import station, trim, inator
from presswork import sheet
from power_fittings import equipment, cable

ROOT=Path(__file__).resolve().parents[1]/"resources"
ART=ROOT/"assets/frostbases"
DATA=ROOT/"data/frostbases"
SERIES=tuple(FINISHES)
WOOL=("green_wool","yellow_wool","purple_wool")
KINDS=("generator","battery","cable","distributor","meter","lamp","inlet","call")+AUX
DIRECTIONS=dict(north={},east={"y":90},south={"y":180},west={"y":270},up={"x":270},down={"x":90})
RECIPES={
    "generator":(["ICI","FWF","IRI"],1),
    "battery":(["CRC","IWI","CRC"],1),
    "cable":(["   ","CWC"," R "],12),
    "distributor":(["LLL","CWC","IRI"],1),
    "meter":([" G ","CWC"," R "],1),
    "lamp":([" G ","GWG"," C "],2),
    "turbo":(["IBI","DWD","IRI"],1),
    "solar":(["GGG","QWQ","CRC"],1),
    "wind":(["AIA","CWC","IRI"],1),
    "crank":([" L ","CWC"," S "],1),
    "cell":([" C ","RWR"," C "],1),
    "inlet":(["ICI","HWH","CRC"],1),
    "call":([" K ","CWC"," N "],1),
    "bank":(["IHI","DWD","IHI"],1)
}
MATERIALS=dict(I="iron_ingot",C="copper_ingot",R="redstone",F="furnace",G="glass",L="lever",
               S="stone",A="white_banner",Q="daylight_detector",B="blast_furnace",
               H="copper_block",D="diamond",K="stone_button",N="note_block")


def write(path, data):
    path.parent.mkdir(parents=True,exist_ok=True)
    file=json.dumps(data,ensure_ascii=False,indent=2)
    if data.get("elements"):
        base=data.copy()
        pieces=resolve(base.pop("elements")) if path.parent.name in ("entrance","power") else base.pop("elements")
        file=json.dumps(base,indent=2)[:-2]+',\n  "elements": [\n    '
        file+=',\n    '.join(json.dumps(q,separators=(",",":")) for q in pieces)+'\n  ]\n}'
    put(path,(file+"\n").encode("utf-8"))


def move(parts,dx=0,dy=0,dz=0):
    shifted=deepcopy(parts)
    def translate(values):
        return [round(a+b,4) for a,b in zip(values,(dx,dy,dz))]
    for element in shifted:
        for key in ("from","to"):
            element[key]=translate(element[key])
            assert min(element[key])>=-16 and max(element[key])<=32
        if "rotation" in element:
            r=element["rotation"]
            r["origin"]=translate(r["origin"])
    return shifted


def closed(m):
    if m.kind=="cable":
        arms=deepcopy(m.parts["arm"])
        for e in arms:
            e["from"][2],e["to"][2]=round(16-e["to"][2],4),round(16-e["from"][2],4)
            if "north" in e["faces"]: e["faces"]["south"]=e["faces"].pop("north")
        return arms+m.parts["arm"]+m.parts["body"]+m.parts["hub_live"]
    whole=[]
    for part,boxes in m.parts.items():
        if part.startswith("sign") and part!="sign_live": continue
        if part.startswith(("count","ember")) or part=="grate" or part in ("red","green","to_motor","mark_off","briquette"): continue
        if part.startswith("bars") and part!="bars8": continue
        if m.kind=="wind":
            boxes=deepcopy(boxes)
            for box in boxes:
                for v in [box["from"], box["to"]] + ([box["rotation"]["origin"]] if "rotation" in box else []):
                    v[1]=round(v[1]*.73 + (23.36 if part in ("tower","act") else 0) - 15.36,4)
        whole+=boxes
    if m.kind=="wind": return whole
    return move(whole,(16-m.w)/2,(16-m.h)/2,-5 if m.kind in ("meter","call") else 0)


def display(kind):
    wide=kind in ("generator","battery","turbo","bank","wind")
    def transform(r,pos,s):
        return dict(rotation=r,translation=pos,scale=[s]*3)
    return {
        "gui":transform([22,209 if kind!="cable" else 232,0],[0,0,0],
                        dict(generator=.416,battery=.436,turbo=.409,bank=.348,wind=.307,cable=1.07,meter=.832).get(kind,.76)),
        "ground":transform([0,0,0],[0,3,0],.18 if wide else .33),
        "fixed":transform([0,180,0],[0,0,0],.39 if wide else .77),
        "firstperson_righthand":transform([4,139,0],[.1,2.4,0],.22 if wide else .39),
        "firstperson_lefthand":transform([4,315,0],[.1,2.4,0],.22 if wide else .39),
        "thirdperson_righthand":transform([40,150,0],[0,2,1],.22 if wide else .36),
        "thirdperson_lefthand":transform([40,300,0],[0,2,1],.22 if wide else .36),
    }


def models(m):
    name=m.series+"_"+m.kind
    home=ART/"models/block/power"
    textures={"skin":"frostbases:block/power/"+m.series,"particle":"frostbases:block/power/chip_"+m.series}
    if any(f["texture"]=="#print" for v in m.parts.values() for b in v for f in b["faces"].values()):
        textures["print"]="frostbases:block/power/print_"+m.series
    for group,parts in m.parts.items():
        # Stationary detail lives in the chunk mesh. Only small moving parts go through the renderer.
        if group=="body" and m.w==32: parts=move(parts,-16)
        write(home/(name+"_"+group+".json"),dict(ambientocclusion=False,textures=textures,elements=parts))
    write(home/(name+"_kit.json"),dict(ambientocclusion=False,textures=textures,display=display(m.kind),elements=closed(m)))


def states(kind):
    sections=[]
    overrides=[]
    for n,series in enumerate(SERIES):
        path="frostbases:block/power/"+series+"_"+kind+"_"
        overrides.append(dict(predicate=dict(custom_model_data=n+1),model=path+"kit"))
        if kind=="cable":
            sections.append(dict(when=dict(series=series),apply=dict(model=path+"body")))
            sections.append(dict(when=dict(series=series,sleeve="true"),apply=dict(model=path+"band")))
            for line in ("cold","live","low"):
                sections.append(dict(when=dict(series=series,line=line),apply=dict(model=path+"hub_"+line)))
            for side,rotation in DIRECTIONS.items():
                sections.append(dict(when={"series":series,side:"true"},apply=dict(model=path+"arm",**rotation)))
        else:
            for facing,rotation in DIRECTIONS.items():
                if facing in ("up","down") and kind!="lamp": continue
                sections.append(dict(when=dict(series=series,facing=facing),apply=dict(model=path+"body",**rotation)))
    write(ART/"blockstates"/(kind+".json"),dict(multipart=sections))
    write(ART/"models/item"/(kind+".json"),dict(parent=overrides[0]["model"],overrides=overrides))


def craft_material(value):
    """The short campaign may close the Nether. Existing loot still fits the same slot."""
    alternatives = {"daylight_detector":"amethyst_shard","comparator":"repeater"}
    standard = {"item":value if ":" in value else "minecraft:"+value}
    return [{"item":"minecraft:"+alternatives[value]},standard] if value in alternatives else standard


def recipe(kind):
    names=[]
    pattern,count=RECIPES[kind]
    pattern=[row for row in pattern if row.strip()]
    for idx,series in enumerate(SERIES):
        materials=dict(**MATERIALS,W=WOOL[idx])
        key={symbol:craft_material(materials[symbol]) for symbol in sorted(set("".join(pattern)) - {" "})}
        components={"minecraft:block_state":{"series":series},"minecraft:custom_model_data":idx+1}
        item=dict(id="frostbases:"+kind,count=count,components=components)
        stem=kind+"_"+series
        names.append("frostbases:"+stem)
        write(DATA/"recipe"/(stem+".json"),dict(type="minecraft:crafting_shaped",category="redstone",
              pattern=pattern,key=key,result=item))
    ingredient="glass" if kind=="lamp" else "copper_ingot"
    trigger=dict(trigger="minecraft:inventory_changed",conditions=dict(items=[dict(items="minecraft:"+ingredient)]))
    write(DATA/"advancement/recipes"/(kind+".json"),dict(parent="minecraft:recipes/root",criteria={"material":trigger},
          rewards=dict(recipes=names)))


def passive_shoes():
    """Slip rings on existing wires. The shoe is wholly within the cable cell."""
    from power_forms import Form
    write(DATA/"tags/block/rotor_contacts.json",dict(replace=False,values=[
        dict(id="create_new_age:carbon_brushes",required=False)]))
    colors=dict(skin="frostbases:block/power/standard",particle="frostbases:block/power/chip_standard")
    for direction in DIRECTIONS:
        m=Form("standard","cable")
        # Axisymmetric: the same metal casting on every electrical series.
        def fit(a,d,t,key,**kwargs):
            i={"north":2,"south":2,"west":0,"east":0,"up":1,"down":1}[direction]
            lo,hi=[a]*3,[16-a]*3
            # Form.box mirrors X to use the viewer's left as local zero.
            lo[i],hi[i]=(d,t) if direction in ("north","down","east") else (16-t,16-d)
            m.box(*lo,*hi,key,**kwargs)
        fit(3.41,.006,.56,"steel")
        fit(3.96,.47,1.52,"copper")
        fit(3.28,1.32,1.78,"rubber")
        fit(4.22,1.66,2.77,"edge")
        fit(3.87,2.31,2.92,"pale")
        fit(4.54,2.89,3.54,"copper")
        fit(4.98,3.44,3.76,"steel")
        write(ART/"models/block/power"/("contact_"+direction+".json"),
              dict(ambientocclusion=False,textures=colors,elements=m.parts["body"]))
        m=Form("standard","cable")
        fit(5.61,.045,.58,"steel")
        fit(6.34,.51,1.04,"copper")
        fit(6.77,.91,4.23,"rubber")
        fit(6.14,1.84,2.38,"pale")
        fit(6.02,3.01,3.46,"pale")
        fit(5.86,4.08,4.84,"steel")
        fit(6.13,4.78,5.28,"pad")
        write(ART/"models/block/power"/("saddle_"+direction+".json"),
              dict(ambientocclusion=False,textures=colors,elements=m.parts["body"]))


def main():
    inator()
    passive_shoes()
    for series in SERIES:
        surface=atlas(series)
        sheet(series).png(ART/"textures/block/power"/("print_"+series+".png"))
        surface.png(ART/"textures/block/power"/(series+".png"))
        # A separate particle sprite, authored using the same palette as the pressed parts.
        from pixels import Sprite
        chip=Sprite(16,16)
        chip.plate(0,0,16,16,FINISHES[series][0])
        chip.png(ART/"textures/block/power"/("chip_"+series+".png"))
        for kind in KINDS:
            if kind in ("generator","battery"): m=machinery(series,kind)
            elif kind in ("inlet","call"): m=station(series,kind)
            elif kind in AUX: m=auxiliary(series,kind)
            elif kind=="cable": m=cable(series)
            else: m=equipment(series,kind)
            trim(m)
            models(m)
    for kind in KINDS:
        states(kind)
        recipe(kind)
    write(ART/"models/block/power/foot.json",dict(textures=dict(particle="frostbases:block/power/chip_standard")))
    write(ART/"blockstates/power_foot.json",dict(variants={"":dict(model="frostbases:block/power/foot")}))
    print(f"Baked {len(KINDS)*len(SERIES)} kits, three atlases and equal-price recipes")


if __name__=="__main__":
    main()
