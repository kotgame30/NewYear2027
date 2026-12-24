"""Fortification meshes, wear levels, loot & vanilla-resource recipe book. Run with Python 3."""
import json
from pixels import Sprite, grain, shift
from make_power import ART, DATA, ROOT, DIRECTIONS, write, craft_material

MATERIALS = {
    # id, display name, technical purpose, output, pattern, ingredients
    "timber": ("Армированное дерево","Braced timber","I · Топор. Доступно в первые дни.","I · Axe. An early shelter.",8,["PPP","INI","PPP"],dict(P="spruce_planks",N="iron_nugget",I="stick")),
    "masonry": ("Стяжная кладка","Strapped masonry","II · Кирка. Защита из местного камня.","II · Pickaxe. Local stone.",8,["BBB","CIC","BBB"],dict(B="stone_bricks",I="iron_ingot",C="copper_ingot")),
    "concrete": ("Армированный бетон","Reinforced concrete","III · Прочный монолит, труднее бурить.","III · Tough solid pour. Resists boring.",8,["BBB","IRI","BBB"],dict(B="light_gray_concrete",I="iron_ingot",R="iron_bars")),
    "steel": ("Стальная броня","Steel armour","IV · Держит удар и сильно замедляет бур.","IV · Heavy, slow to drill.",6,["IRI","BCB","IRI"],dict(I="iron_ingot",R="iron_bars",B="blast_furnace",C="copper_ingot")),
    "composite": ("Слоистый композит","Layered composite","V · Самое долгое бурение. Дорогой рубеж.","V · Longest to drill. Expensive.",6,["III","ODO","III"],dict(I="iron_ingot",O="obsidian",D="diamond")),
    "armour_glass": ("Бронестекло","Armoured glass","Пропускает свет и выдаёт происходящее внутри.","Keeps daylight. Reveals activity inside.",6,["GGG","IRI","GGG"],dict(G="glass",I="iron_ingot",R="iron_bars")),
    "blast_panel": ("Противовзрывная панель","Blast shield","Держит взрыв. Уязвима для бура.","Blast resistant. Vulnerable to drilling.",4,["IOI","ICI"],dict(I="iron_ingot",O="obsidian",C="copper_ingot")),
    "baffle": ("Акустическая обшивка","Acoustic baffle","Приглушает шаги и удары через панель.","Dampens footsteps and impacts across the panel.",4,["WWW","PPP"],dict(P="spruce_slab",W="gray_wool")),
    "cladding": ("Маскировочная обшивка","Camouflage cladding","Еловая облицовка с усиленной изнанкой.","Spruce face with a reinforced backing.",6,["PPP","INI"],dict(P="spruce_planks",I="stick",N="iron_ingot")),
}
BLOCKS=tuple(MATERIALS)[:5]
SIDES=("east","south","west","north")
MAPS = {"ru_ru":0,"en_us":1}


def paint(kind,stage):
    p=Sprite(32,32,0x353435)
    if kind=="timber":
        for y in range(0,32,8):
            c=shift(0x98603b,grain(y,2)*1.5)
            p.plate(0,y,32,8,c,0,1.3)
            for x in range(32):
                for i in (2,4,5):
                    p.dot(x,y+i,shift(c,grain(x//5,i+y)*1.75))
        for x in (2,26):
            p.plate(x,0,4,32,0x504d45)
            for y in (4,20): p.screw(x+1,y)
    elif kind=="masonry":
        for j in range(4):
            for i in range(-1,3):
                x,y=16*i+8*(j%2),8*j
                p.plate(x,y,16,8,shift(0x817c71,grain(i%2+1,j)),1,1.3)
        p.plate(0,13,32,5,0x514f50)
        for x in (4,26): p.screw(x,15)
    elif kind=="concrete":
        p.plate(0,0,32,32,0xa9a498,1,1.5)
        for y in range(2,30):
            for x in range(2,30):
                p.dot(x,y,shift(0xa6a195,grain(x,y)+grain(x//4,y//6)*.57))
        for x in (5,26):
            for y in (5,26):
                p.disk(x,y,2,0xbab5a7)
                p.disk(x,y,1,0x676059)
    elif kind in ("steel","blast_panel"):
        p.plate(0,0,32,32,0x4e5e68,2,.75)
        p.plate(3,3,26,26,0x738794,3,.6)
        for y in (4,26):
            for x in (4,26): p.screw(x,y)
        if kind=="blast_panel":
            for y in (7,19):
                p.plate(1,y,30,6,0x292831)
                p.stripes(2,y+1,28,4,0xe89c30)
        else:
            for x in (9,12,15,18,21):
                p.rect(x,8,2,16,0x5a707e)
                p.rect(x,8,1,16,0x879a9e)
    elif kind=="composite":
        p.plate(0,0,32,32,0x233541,1)
        p.plate(2,2,28,28,0x4d565b,4)
        for y in range(5,27):
            for x in range(5,27):
                p.dot(x,y,shift(0x374248,((x+y)%4)*5+grain(x//3,y)*.4))
        for x in (2,27):
            for y in (2,27): p.plate(x,y,3,3,0xba884d)
        p.rect(10,2,12,2,0x648f94)
    elif kind=="armour_glass":
        p=Sprite(32,32)
        for x in (0,30): p.plate(x,0,2,32,0x466775)
        for y in (0,30): p.plate(0,y,32,2,0x52939a)
        for x in (2,28):
            for y in (2,28): p.rect(x,y,2,2,0x9ca99e)
        for i in range(7):
            p.dot(6+i,13-i,0xc3eeeb)
            p.dot(17+i,26-i,0x99ccd1)
        p.line(9,14,11,12,0x99ccd1)
    elif kind=="baffle":
        for x in range(0,32,8):
            for y in range(0,32,8):
                p.plate(x,y,8,8,0x33303c,1)
                p.plate(x+2,y+2,4,4,0x544d5b)
    else:
        p.plate(0,0,32,32,0x775538)
        for y in (3,15,25): p.plate(0,y,32,4,0x585852)
    if stage:
        for i,(x,y) in enumerate(((15,14),(6,23),(24,7),(27,25))[:stage*2]):
            p.disk(x,y,3,0x493931)
            p.disk(x,y,2,0x221f23)
            for a,b in [(0,0),(31,31),(0,31)]:
                dx,dy=(a-x)//4,(b-y)//4
                p.line(x,y,x+dx,y+dy,0x211c22)
                p.line(x+dx,y+dy,x+dx+2,y+dy,0xf5c298)
                p.line(x+dx+2,y+dy,x+2*dx+2,y+dy*2,0x27232b)
    return p


def output(kind, shape):
    id=kind+shape
    states={}
    models=ART/"models/block/fort"
    for stage in range(3):
        prefix=f"{kind}_{stage}"
        tile="frostbases:block/fort/"+prefix
        model="frostbases:block/fort/"+prefix
        base="fracture="+str(stage)
        if shape=="" and kind in BLOCKS+("armour_glass",):
            data=dict(parent="minecraft:block/cube_all",textures=dict(all=tile))
            if kind=="armour_glass": data["render_type"]="minecraft:cutout"
            write(models/(prefix+".json"),data)
            states[base]=dict(model=model)
        elif shape=="_stairs":
            for variant in ("stairs","inner_stairs","outer_stairs"):
                write(models/(prefix+"_"+variant+".json"),dict(parent="minecraft:block/"+variant,
                    textures=dict(bottom=tile,side=tile,top=tile)))
            for half in ("bottom","top"):
                for form in ("straight","inner_left","inner_right","outer_left","outer_right"):
                    for i,facing in enumerate(SIDES):
                        turn=i-(1 if form.endswith("_left") else 0)
                        if half=="top" and form!="straight": turn+=1
                        name={"straight":"stairs","outer":"outer_stairs","inner":"inner_stairs"}[form.split("_")[0]]
                        variant=dict(model=model+"_"+name)
                        if half=="top": variant["x"]=180
                        if turn%4: variant["y"]=90*(turn%4)
                        if len(variant)>1: variant["uvlock"]=True
                        states[base+f",facing={facing},half={half},shape={form}"]=variant
        elif shape=="_slab":
            for name in ("slab","slab_top"):
                write(models/(prefix+"_"+name+".json"),dict(parent="minecraft:block/"+name,
                    textures=dict(bottom=tile,top=tile,side=tile)))
            for mode,suffix in (("bottom","_slab"),("top","_slab_top"),("double","")):
                states[base+",type="+mode]=dict(model=model+suffix)
        else:
            face="minecraft:block/spruce_planks" if kind=="cladding" and stage==0 else tile
            faces={side:dict(texture="#face" if side=="north" else "#side") for side in DIRECTIONS}
            part={"from":[0,0,11],"to":[16,16,16],"faces":faces}
            write(models/(prefix+"_panel.json"),dict(parent="minecraft:block/block",
                  textures=dict(side=tile,face=face,particle=tile),elements=[part]))
            for side,rotation in DIRECTIONS.items():
                states[base+",facing="+side]=dict(model=model+"_panel",**rotation)
    write(ART/"blockstates"/(id+".json"),dict(variants=states))
    write(ART/"models/item"/(id+".json"),dict(parent=next(iter(states.values()))["model"]))
    item=dict(type="minecraft:item",name="frostbases:"+id)
    if shape=="_slab":
        item["functions"]=[dict(function="minecraft:set_count",count=2,
                            conditions=[dict(condition="minecraft:block_state_property",block="frostbases:"+id,
                                             properties=dict(type="double"))])]
    pool=dict(rolls=1,entries=[item],conditions=[dict(condition="minecraft:survives_explosion")])
    write(DATA/"loot_table/blocks"/(id+".json"),dict(type="minecraft:block",pools=[pool]))


def recipe(id,pattern,keys,count):
    ingredients={k:craft_material(v) for k,v in keys.items()}
    write(DATA/"recipe"/(id+".json"),dict(type="minecraft:crafting_shaped",category="building",
          pattern=pattern,key=ingredients,result=dict(id="frostbases:"+id,count=count)))
    first=next(iter(ingredients.values()))
    item=(first[0] if isinstance(first,list) else first)["item"]
    trigger=dict(trigger="minecraft:inventory_changed",conditions=dict(items=[dict(items=item)]))
    write(DATA/"advancement/recipes"/(id+".json"),dict(parent="minecraft:recipes/root",criteria={"material":trigger},
          rewards=dict(recipes=["frostbases:"+id])))


def content():
    tags={}
    for k,(ru,en,tip,tipen,count,pattern,keys) in MATERIALS.items():
        for i in range(3): paint(k,i).png(ART/"textures/block/fort"/f"{k}_{i}.png")
        shapes=("","_panel","_slab","_stairs") if k in BLOCKS else ("",)
        for suffix in shapes:
            id=k+suffix
            output(k,suffix)
            if not suffix: recipe(k,pattern,keys,count)
            else:
                recipe(id,{"_panel":["##","##"],"_slab":["###"],"_stairs":["#  ","## ","###"]}[suffix],
                       {"#":"frostbases:"+k},{"_panel":8,"_slab":6,"_stairs":6}[suffix])
            tool="axe" if k in ("timber","cladding","baffle") else "pickaxe"
            paths=["minecraft/tags/block/mineable/"+tool,"create/tags/block/non_movable"]
            if suffix=="_stairs": paths.append("minecraft/tags/block/stairs")
            if suffix=="_slab": paths.append("minecraft/tags/block/slabs")
            if k in ("steel","composite"): paths.append("minecraft/tags/block/needs_iron_tool")
            for path in paths: tags.setdefault(path,[]).append("frostbases:"+id)
    for path,entries in tags.items():
        file=ROOT/"data"/(path+".json")
        old=json.loads(file.read_text("utf8")) if file.exists() else {"replace":False,"values":[]}
        old["values"]=list(dict.fromkeys(old["values"]+entries))
        write(file,old)
    for locale,i in MAPS.items():
        file=ART/"lang"/(locale+".json")
        lang=json.loads(file.read_text("utf8"))
        lang["fort.frostbases.mount"]=("На грань блока. С Shift ставится вертикально.","Place against a face. Sneak to stand upright.")[i]
        for k,row in MATERIALS.items():
            name=row[i]
            key="block.frostbases."+k
            lang[key]=name
            lang["fort.frostbases."+k]=row[i+2]
            if k in BLOCKS:
                for shape,labels in dict(stairs=("Ступени","stairs"),slab=("Плита","slab"),panel=("Панель","panel")).items():
                    lang[key+"_"+shape]=(labels[0]+" · "+name.lower(),name+" "+labels[1])[i]
        write(file,lang)


if __name__=="__main__":
    content()
