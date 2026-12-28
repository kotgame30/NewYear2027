"""Original entrances, panels and field tools. Models are in sixteenths of a block."""
from pixels import Sprite, shift, grain
from power_forms import Form
from power_paint import FINISHES
from make_power import ART, DATA, ROOT, SERIES, DIRECTIONS, WOOL, move, display, write, craft_material
from make_fort import recipe as simple
import json

DOORS={
    "hatch":(["PIP","BWB","PIP"],dict(P="spruce_planks",I="iron_ingot",B="iron_bars")),
    "lock":(["ICI","BWB","IRI"],dict(I="iron_ingot",B="iron_bars",C="comparator",R="redstone")),
    "shutter":(["ICI","BWB","DRD"],dict(I="iron_block",C="comparator",B="obsidian",D="diamond",R="redstone_block")),
    "secret":(["PIP","SWP","PIP"],dict(P="spruce_planks",I="iron_ingot",S="sticky_piston")),
    "remote":(["BLB","CWC","IRI"],dict(B="stone",L="lever",C="copper_ingot",I="iron_ingot",R="repeater"))
}
SKINS=["spruce_planks","stone_bricks","deepslate_bricks","bookshelf","snow"]
HOME=ART/"models/block/entrance"
PREFIX="frostbases:block/entrance/"


def panel(s):
    if s=="standard":
        from polar_gui import access
        access().png(ART/"textures/gui/access/standard.png")
        return
    p=Sprite(280,218)
    enamel,frame,trim,_,_,_,_=FINISHES[s]
    p.plate(0,0,280,218,0x15181c,9)
    p.plate(2,2,276,214,frame,8)
    p.plate(4,4,272,210,enamel,6)
    p.plate(10,8,260,23,frame,4)
    p.plate(11,32,258,177,0x0d1116,4)
    for y in range(34,207):
        for x in range(13,267):
            p.dot(x,y,shift(0x252a30,grain(x,y)*.3+(2 if y%3 else -1)))
    for x in (6,273):
        for y in (16,45,103,166,200): p.screw(x,y,trim)
    if s=="standard":
        for i in range(3): p.plate(16+i*5,14,4,10,trim)
        p.stripes(12,210,90,3,trim)
    elif s=="despicable":
        for x in (19,29):
            p.disk(x,19,6,0xb7bdca,True)
            p.disk(x,19,4,0xffe6a1)
            p.disk(x-1,19,2,0x352a21)
        p.plate(44,209,192,6,frame)
        for x in range(49,231,6): p.rect(x,211,4,1,trim)
    else:
        for i in range(3): p.disk(24,19,8-i*3,(0x26baa8,frame,0xf06aed)[i])
        for x in (97,115,133,151,169):
            p.plate(x,208,15,7,frame,2)
            p.rect(x+2,210,11,2,0x65e3ce)
    p.png(ART/"textures/gui/access"/(s+".png"))


def equipment(m):
    b=m.box
    w=m.w
    if m.kind=="remote":
        m.chamfer(1,1,11,15,15,15.92,"shell",1.3,"back")
        b(2,2,10.36,14,13.7,11.38,"steel",north="grille")
        b(2.5,8,10.05,13.5,13,10.46,"rubber",north="deadlink")
        if m.series=="standard":
            for i in range(3):
                x=3.35+i*3.67
                b(x,3.52,9.12,x+1.86,6.7,10.52,"copper",north="rib")
        elif m.series=="despicable":
            m.disc(8,5.42,3.51,8.48,10.32,"knob","hot")
            b(1.6,14,12,14.4,15.69,15,"shell",north="hazard")
        else:
            m.plaque(3.2,3.22,10,4,4,"gem")
            b(10.21,4.52,8.8,11.89,10.24,10.37,"pale",angle=22.5)
            b(10.67,9.29,8.52,13.35,11.48,10.21,"lilac",north="gem")
        m.part("live").plaque(3.02,8.69,9.93,9.96,3.55,"network","cyan",.09,14)
        return
    heavy=w==32
    frame=2.1 if heavy else 1.28
    for x in (0,w-frame):
        b(x,0,5,x+frame,32,11,"steel",north="tread",south="tread")
        for y in (1,14.3,25.81):
            b(x,y,4.57,x+frame,y+3.1,11.43,"edge",north="pin",south="pin")
    b(frame,30.19,5,w-frame,32,11,"steel",north="hazard" if heavy else "stripe")
    if m.kind=="hatch":
        b(frame,0,5.48,w-frame,.43,10.52,"pale",up="tread")
    else:
        b(0,0,0,w,.43,16,"steel",up="tread")
        b(.12,.43,.7,w-.12,.49,1.8,"rubber",up="hazard")
        b(.12,.43,14.2,w-.12,.49,15.3,"rubber",up="hazard")
    b(.11,11.63,10.79,3.43,18.4,11.69,"pale",south="latch")
    b(.72,13.64,11.69,3.33,15.15,12.41,"hot",south="hazard")
    if m.kind!="hatch":
        b(.15,11.63,4.26,3.8,18.73,5.67,"rubber",north="cool")
        b(.44,15.78,4.05,3.5,18.44,4.35,"steel",north="low")
        m.part("live").plaque(.5,15.87,3.9,2.93,2.51,"live","shadow",.15,13)
    for j in range(2 if heavy else 1):
        m.part("left" if j==0 else "right")
        x=frame if j==0 else 16
        X=16 if heavy and j==0 else w-frame
        u=(x+X)/2
        if m.series=="standard":
            if m.kind=="hatch":
                for i in range(4):
                    k=(X-x)/4
                    b(x+k*i,.43,6.53,x+k*(i+1),30.19,9.47,"shell",north="hatch",south="rib")
                for y in (3,24):
                    b(x,y,5.76,X,y+2.55,10.24,"edge",north="rib")
                    m.fasten(x+.63,y+.5,5.53,1.3); m.fasten(X-2,y+.5,5.53,1.3)
                b(u-1,3.27,5.88,u+1,26.36,6.43,"steel",angle=22.5)
                m.disc(10.5,14.5,2.16,4.79,6.76,"latch","pale")
            else:
                b(x,.43,6,X,30.19,10,"shell",north="hatch",south="vents")
                for y in (2,11.55,21.13):
                    m.chamfer(x+.41,y,5.36,X-.41,y+7.61,6.36,"edge",.6,"back" if heavy else "mesh")
                    for offset in (x+.97,X-2.16): m.fasten(offset,y+.7,5.11,1.13)
                if heavy:
                    for y in (8,21):
                        b(x,y,4.97,X,y+2.31,5.71,"steel",north="hazard")
                    b(u-.89,1,4.63,u+.89,29.3,5.62,"steel",north="tread")
                    m.disc(u,15.6,4.45,3.81,5.56,"fly","edge")
                else:
                    m.plaque(7,22.64,4.76,6,3.7,"stripe")
                    b(11.9,11,4.97,13.33,18.63,5.5,"copper")
        elif m.series=="despicable":
            b(x,.43,6,X,30.19,10,"shell",north="yellow",south="yellow")
            b(x+.03,.55,5.72,X-.03,12.31,10.28,"blue",north="stitch",south="stitch")
            b(x+.055,19.74,5.82,X-.055,22.24,10.18,"rubber")
            for dx in (-3.81,3.14):
                b(u+dx,9.6,5.44,u+dx+1.08,14.05,10.56,"blue")
                m.fasten(u+dx,10.03,5.22,1.1)
            if j or m.kind=="lock":
                for dx,key in ((-3.09,"@29"),(3.09,"@30")):
                    m.disc(u+dx,21.28,2.96,4.61,6.15,key,"pale",11)
                b(u-.28,20.86,4.38,u+.28,21.73,5.83,"steel")
            else:
                m.disc(u,21.28,4.24,4.51,6.21,"@31","pale",13)
            # The crooked grin is made of separate teeth and has a slight underbite.
            if j or m.kind=="lock":
                b(u-1.48,15.31,5.61,u+1.29,16.32,6.08,"rubber")
                b(u-2.01,15.86,5.64,u-1.48,16.45,6.12,"rubber")
                b(u+1.29,15.7,5.62,u+2.01,16.62,6.14,"rubber")
                b(u+2.01,16.23,5.68,u+2.37,16.82,6.12,"rubber")
                for i in range(3):
                    a=u-1.18+i*.81
                    b(a,15.84,5.49,a+.74,16.29,5.79,"pale")
                b(u-.67,15.32,5.51,u+.69,15.62,5.88,"hot")
            else:
                b(u-.91,15.48,5.58,u+1.34,16,6.17,"rubber")
                b(u+1.34,15.87,5.62,u+2.11,16.4,6.12,"rubber")
            b(u-2.41,4.46,5.23,u+2.41,9.34,5.94,"blue",north="@32")
            b(u-2.66,5.91,10.15,u+2.66,8.48,10.42,"blue",south="@33")
            if heavy:
                for y in (1,27):
                    b(x+.075,y,4.5,X-.075,y+2.31,6.6,"edge",north="hazard")
                b(u-2,24.31,4.44,u+2,26.84,6.65,"shell",north="pin")
        else:
            b(x,.43,6,X,30.19,10,"shell",north="back",south="mesh")
            m.chamfer(x+.64,3,5.52,X-.64,26.52,6.59,"lilac",1.3,"coil")
            for y in (1.66,9.82,24.37,27.56):
                b(x+.05,y,5.12,X-.05,y+1.72,10.45,"steel",north="stripe")
            m.disc(u,17.74,5,4.91,6.08,"socket","edge")
            m.disc(u,17.74,3.24,4.11,5.07,"gem","cyan")
            b(u-.82,4.1,4.78,u+.82,13.15,5.64,"cyan",north="cell")
            if heavy:
                for off in (-5.6,4.36):
                    b(u+off,4.51,4.52,u+off+1.22,25.23,5.9,"pale")
                    for y in (5,22): b(u+off-.31,y,4.39,u+off+1.53,y+2.19,6.07,"cyan")
            if m.kind=="hatch": b(9,8,4.32,11,18,5.51,"knob",angle=22.5)


def skin(i):
    tex={"particle":"minecraft:block/"+SKINS[i],"face":"minecraft:block/"+SKINS[i]}
    if i==3: tex["edge"]="minecraft:block/oak_planks"
    pieces=[]
    for y in (0,16):
        sides={side:dict(texture="#edge" if i==3 and side in ("up","down") else "#face",uv=[0,0,16,16]) for side in DIRECTIONS}
        pieces.append({"from":[0,y,0],"to":[16,y+16,16],"faces":sides})
    write(HOME/f"secret_{i}.json",dict(textures=tex,elements=pieces))
    for side in DIRECTIONS: pieces[0]["faces"][side]["cullface"]=side
    write(HOME/f"wall_{i}.json",dict(textures=tex,elements=[pieces[0]]))


def door(k):
    states=[]
    overrides=[]
    for index,s in enumerate(SERIES):
        name=f"{s}_{k}_"
        path=PREFIX+name
        overrides.append(dict(predicate=dict(custom_model_data=index+1),model=path+"kit"))
        tex={"skin":"frostbases:block/power/"+s,"particle":"frostbases:block/power/chip_"+s}
        if s=="despicable": tex["print"]="frostbases:block/power/print_"+s
        m=Form(s,k)
        if k!="remote": m.h=32
        if k=="shutter": m.w=32
        if k=="secret":
            m.box(1,1,6,15,31,10,"shell",north="hatch")
            m.disc(8,16,5.73,4,6.45,("dial","goggle","gem")[index],"edge")
            m.plaque(5,5,5.63,6,4,"warning")
            for x in (2,12.61): m.box(x,2,5.58,x+1.33,30,6.04,"pale")
        else: equipment(m)
        kit=[]
        heavy=k=="shutter"
        for key,parts in m.parts.items():
            kit+=parts
            if key=="body" and k=="secret": continue
            if key=="body" and heavy: parts=move(parts,-16)
            write(HOME/(name+key+".json"),dict(textures=tex,ambientocclusion=False,elements=parts))
        if k!="remote":
            if k!="secret":
                leaves=m.parts["left"]+m.parts.get("right",[])
                write(HOME/(name+"closed.json"),dict(textures=tex,ambientocclusion=False,elements=move(leaves,-16 if heavy else 0)))
            if k!="secret":
                m.part("cracks")
                x=17 if heavy else 7
                for i in range(5):
                    m.box(x+i*.62,17-i*1.3,3.54,x+i*.62+.82,18.62-i*1.3,3.79,"rubber")
                m.box(x-1,15,3.57,x+2,15.9,3.72,"copper",angle=22.5)
                write(HOME/(name+"cracks.json"),dict(textures=tex,elements=move(m.parts["cracks"],-16 if heavy else 0)))
        write(HOME/(name+"kit.json"),dict(textures=tex,ambientocclusion=False,
              display=display("meter" if k=="remote" else "bank" if heavy else "battery"),
              elements=move(kit,-8 if heavy else 0,0 if k=="remote" else -8,-5 if k=="remote" else 0)))
        for face,rot in DIRECTIONS.items():
            if face in ("up","down"): continue
            when=dict(series=s,facing=face)
            if k=="secret":
                if index: continue
                states.append(dict(when=dict(open="true",facing=face),apply=dict(model=PREFIX+"rail_body",**rot)))
                if face!="north": continue
                for i in range(5):
                    states.append(dict(when=dict(open="false",facade=str(i)),
                        apply=dict(model=PREFIX+"wall_"+str(i))))
                states.append(dict(when=dict(open="false",facade="5"),apply=dict(model=PREFIX+"wall_0")))
                continue
            if k=="remote":
                states.append(dict(when=when,apply=dict(model=path+"body",**rot)))
                continue
            states.append(dict(when=dict(**when,facade="0"),apply=dict(model=path+"body",**rot)))
            states.append(dict(when=dict(**when,facade="0",open="false"),apply=dict(model=path+"closed",**rot)))
            states.append(dict(when=dict(**when,open="false",fracture="1|2"),apply=dict(model=path+"cracks",**rot)))
            if index: continue
            # A quiet, neutral receiver also covers the themed frame and control light.
            states.append(dict(when=dict(facing=face,facade="1|2|3|4|5"),apply=dict(model=path+"body",**rot)))
            for trim in range(1,6):
                states.append(dict(when=dict(facing=face,facade=str(trim),open="false"),
                                  apply=dict(model=PREFIX+f"trim{trim}_{k}_closed",**rot)))
        pattern,ingredients=DOORS[k]
        materials=dict(**ingredients,W=WOOL[index])
        result=dict(id="frostbases:"+k,count=1,components={"minecraft:block_state":{"series":s},"minecraft:custom_model_data":index+1})
        write(DATA/"recipe"/f"{k}_{s}.json",dict(type="minecraft:crafting_shaped",category="redstone",pattern=pattern,
            key={l:craft_material(v) for l,v in materials.items()},result=result))
    write(DATA/"advancement/recipes"/(k+".json"),dict(parent="minecraft:recipes/root",criteria={"material":{
          "trigger":"minecraft:inventory_changed","conditions":{"items":[{"items":"minecraft:iron_ingot"}]}}},
          rewards=dict(recipes=["frostbases:"+k+"_"+s for s in SERIES])))
    write(ART/"blockstates"/(k+".json"),dict(multipart=states))
    write(ART/"models/item"/(k+".json"),dict(parent=overrides[0]["model"],overrides=overrides))


def card(name):
    p=Sprite(32,32)
    if name=="pass":
        p.plate(2,5,28,21,0x24303a,2)
        p.plate(3,6,26,19,0xecdaa7,2)
        p.rect(3,10,26,4,0x42565a)
        p.plate(6,15,7,6,0xc68039)
        p.rect(9,15,1,6,0x6a462c)
        p.rect(6,17,7,1,0x6a462c)
        p.rect(16,16,10,2,0x535751)
        p.rect(16,20,7,1,0x535751)
    else:
        p.plate(4,3,24,24,0x4c4951,2)
        p.plate(6,5,20,20,0x277366,1)
        for i in (0,1,2,3):
            p.plate(7+i*5,25,3,5,0xe29d4d)
            p.rect(8+i*5,15,1,10,0xeba656)
        for i in range(3):
            p.plate(8,7+i*5,9,4,0x273940)
            p.plate(18,7+i*5,6,4,0xffcf61 if i!=1 else 0xc04938)
    p.png(ART/"textures/item"/(name+".png"))
    item=dict(parent="minecraft:item/generated",textures=dict(layer0="frostbases:item/"+name))
    if name=="pass":
        item["overrides"]=[]
        for i,s in enumerate(SERIES):
            q=Sprite(32,32)
            q.plate(2,5,28,21,0x24303a,2)
            q.plate(3,6,26,19,(0xe8cda2,0xfcc434,0x8651b2)[i],2)
            q.rect(4,9,24,3,(0x364737,0x204585,0x2a233e)[i])
            q.plate(6,15,7,6,0xc68039)
            q.rect(9,15,1,6,0x6a462c)
            q.rect(6,17,7,1,0x6a462c)
            if i==0:
                q.plate(16,12,10,10,0x4f6342,2)
                q.line(17,19,21,14,0xffe6aa)
                q.line(21,14,24,19,0xffe6aa)
                q.rect(17,19,8,1,0xffe6aa)
            elif i==1:
                for x in (18,25):
                    q.disk(x,14,4,0x435268)
                    q.disk(x,14,3,0xfff0cf)
                    q.disk(x-1,14,1,0x56352a)
                q.rect(15,21,12,3,0x305393)
            else:
                q.disk(21,15,6,0x422a68)
                q.disk(21,15,4,0x2bcfc4)
                q.disk(21,15,2,0xc9f9e3)
                q.rect(18,21,7,2,0x2d0c4c)
            id="pass_"+s
            q.png(ART/"textures/item"/(id+".png"))
            write(ART/"models/item"/(id+".json"),dict(parent="minecraft:item/generated",textures=dict(layer0="frostbases:item/"+id)))
            item["overrides"].append(dict(predicate=dict(custom_model_data=i+1),model="frostbases:item/"+id))
        training_badges(item["overrides"])
    write(ART/"models/item"/(name+".json"),item)


def training_badges(overrides):
    """Two-sided enamel tokens. Same item, silhouettes legible with the hotbar at 1x."""
    for id,number in (("yard_host",81),("yard_raider",82)):
        m=Form("standard",id)
        def band(y,h,x,material,depth):
            m.box(x,y,8-depth,16-x,y+h,8+depth,material)
        def relief(x,y,w,h,material):
            for z in (6.6,9.1):
                m.box(x,y,z,x+w,y+h,z+.3,material)
        if id=="yard_host":
            # Brass, teal, a raised golden house pierced by the entryway.
            for y,h,x in ((1,1,5),(2,1,3),(3,2,2),(5,6,1),(11,2,2),(13,1,3),(14,1,5)):
                band(y,h,x,'accent',.8)
            for y,h,x in ((2,1,5),(3,1,4),(4,1,3),(5,6,2),(11,1,3),(12,1,4),(13,1,5)):
                band(y,h,x,'cyan',1.1)
            for i in range(5):
                relief(3+i,8+i,10-i*2,1,'edge')
            relief(4.5,4,2.25,4,'hot')
            relief(9.25,4,2.25,4,'hot')
            relief(6.75,7,2.5,1,'hot')
        else:
            # Angular red shield and a black half-mask, with two bright cutouts.
            for y,h,x in ((1,1,7),(2,1,5),(3,1,4),(4,1,3),(5,2,2),(7,6,1),(13,1,2),(14,1,4)):
                band(y,h,x,'knob',1.1)
            relief(2,8,12,2,'shadow')
            relief(3,6,10,2,'shadow')
            relief(4,5,3,1,'shadow')
            relief(9,5,3,1,'shadow')
            for z in (6.35,9.4):
                for x in (4,9):
                    m.box(x,7,z,x+3,8.5,z+.25,'edge',bright=10)
        transforms=display(id)
        transforms["gui"]=dict(rotation=[0,180,0],translation=[0,0,0],scale=[1.05]*3)
        write(ART/"models/item"/(id+".json"),dict(ambientocclusion=False,gui_light="front",
            textures=dict(skin="frostbases:block/power/standard",particle="frostbases:block/power/chip_standard"),
            display=transforms,elements=m.items))
        overrides.append(dict(predicate=dict(custom_model_data=number),model="frostbases:item/"+id))


def main():
    import entrance_shop
    entrance_shop.make()
    for s in SERIES: panel(s)
    for i in range(5): skin(i)
    for k in DOORS: door(k)
    for k in ("pass","tuner"): card(k)
    simple("pass",["PP","NC"],dict(P="paper",N="iron_nugget",C="copper_ingot"),1)
    simple("tuner",["GCG","RQR","ICI"],dict(G="gold_nugget",R="redstone",C="copper_ingot",I="iron_ingot",Q="comparator"),1)
    cells=[dict(when=dict(kind="secret",open="false",facade=str(i)),apply=dict(model=PREFIX+"wall_"+str(i))) for i in range(5)]
    cells.append(dict(when=dict(kind="secret",open="false",facade="5"),apply=dict(model=PREFIX+"wall_0")))
    cells.append(dict(apply=dict(model="frostbases:block/power/foot")))
    write(ART/"blockstates/gate_leaf.json",dict(multipart=cells))
    # Atlas 0.9 and other vanilla-aware observers must not classify the concealed leaf as a door.
    write(ROOT/"data/minecraft/tags/block/doors.json",dict(replace=False,
          values=["frostbases:"+k for k in ("hatch","lock","shutter")]))
    for stem in ("create/tags/block/non_movable","minecraft/tags/block/mineable/pickaxe"):
        path=ROOT/f"data/{stem}.json"
        data=json.loads(path.read_text("utf8"))
        data["values"]=list(dict.fromkeys(data["values"]+["frostbases:"+k for k in (*DOORS,"gate_leaf","inlet","call")]))
        write(path,data)


if __name__=="__main__":
    main()
