"""Original hand-stamped mechanical seal art; no external textures.
Rebuild only the seven witness models and the material tiles. The witness
stays one block and uses the original centred collision/interaction shape.
The fine strings and jamb tips are decorative, not extra hit boxes.
"""
from pathlib import Path
import json
from pixels import Sprite, shift, grain

ART = Path(__file__).resolve().parents[1] / "resources/assets/frostbases"
TEX = ART / "textures/block/seal"
MODELS = ART / "models/block"
SIDES = ("north", "south", "east", "west", "up", "down")
TEXTURES = {name: "frostbases:block/seal/" + name for name in ("metal", "paper", "wax", "mark", "thread", "dark")}
TEXTURES["particle"] = TEXTURES["wax"]

def material(name, color, roughness=1):
    p = Sprite(16, 16, color)
    for y in range(16):
        for x in range(16):
            p.dot(x, y, shift(color, grain(x, y)*roughness + (3 if y%3==0 else -2)))
    return p

def paint():
    metal=material("metal",0x8c918b,.55)
    metal.rect(0,0,16,1,0xc0c7bf);metal.rect(0,15,16,1,0x535b59)
    metal.rect(1,1,2,14,0xa9aea4);metal.rect(13,1,2,14,0x727975)
    metal.png(TEX/"metal.png")
    paper=material("paper",0xd5c8a9,.76)
    for y in (3,12):paper.rect(0,y,16,2,0xa58a67)
    for x in range(2,16,4):paper.dot(x,7,0xa99776)
    paper.png(TEX/"paper.png")
    thread=material("thread",0xbfa382,.55)
    for x in range(0,16,4):thread.line(x,0,x+3,15,0x786447)
    thread.png(TEX/"thread.png")
    dark=material("dark",0x3f4544,.5);dark.png(TEX/"dark.png")
    wax=material("wax",0x963c32,1)
    wax.rect(0,0,16,1,0xc9644e);wax.rect(0,15,16,1,0x5a2825)
    wax.png(TEX/"wax.png")
    mark=material("mark",0xa54a39,.65)
    mark.disk(7.5,7.5,6.6,0xc46249,True)
    mark.disk(7.5,7.5,5.3,0x863b33,True)
    # A fictional four-point compass stamp. The stamp breaks apart with
    # the wax; no light, text, electronic lamp or owner-specific marking.
    for x,y in ((7,4),(7,5),(7,6),(7,7),(7,8),(7,9),(7,10),(4,7),(5,7),(6,7),(8,7),(9,7),(10,7),(6,6),(8,6),(6,8),(8,8)):
        mark.dot(x,y,0xe08c66)
    mark.png(TEX/"mark.png")

def box(a,b,skin):
    return {"from": a, "to": b, "faces": {face:{"texture":"#"+skin} for face in SIDES}}

def model(broken=False):
    parts=[]
    def b(x,y,z,X,Y,Z,skin):parts.append(box([x,y,z],[X,Y,Z],skin))
    # Jamb ends: visually attach the witness to the opening, rather than a
    # floating wax coin. A thin fibre continues into the central clip.
    for x in (0,14.7):
        b(x,7.05,.05,x+1.3,8.95,1.05,"metal")
        b(x+.35,7.55,1.05,x+.95,8.45,1.25,"dark")
    b(1.05,7.8,.4,4.85,8.2,.95,"thread")
    b(11.15,7.8,.4,14.95,8.2,.95,"thread")
    for x in (4.5,9.5):
        b(x,5.5,0,x+2,10.5,1.05,"metal")
        b(x-.12,7.2,.8,x+2.12,8.8,1.6,"dark")
        b(x+.65,9.15,1.05,x+1.35,9.85,1.2,"metal")
    if not broken:
        b(4.5,7.3,.7,11.5,8.7,1.55,"paper")
        # Non-overlapping bevelled wax petals and the embossed flat face.
        b(6.7,5.9,1.25,9.3,10.1,2.1,"wax")
        b(5.9,6.7,1.25,6.7,9.3,2.1,"wax")
        b(9.3,6.7,1.25,10.1,9.3,2.1,"wax")
        b(6.4,6.4,2.1,9.6,9.6,2.55,"mark")
        parts[-1]["faces"]["south"]["uv"]=[0,0,16,16]
    else:
        # The torn paper hangs in two unmistakably disconnected tails.
        b(4.5,7.3,.7,6.45,8.7,1.55,"paper")
        b(6.2,5.55,.8,6.8,8.65,1.5,"paper")
        b(9.55,7.3,.7,11.5,8.7,1.55,"paper")
        b(9.2,4.75,.8,9.8,8.6,1.5,"paper")
        b(5.85,6.35,1.55,7.35,8.65,2.25,"wax")
        b(6.3,6.15,1.55,7.0,6.35,2.25,"wax")
        b(8.7,5.4,1.55,10.0,6.85,2.25,"wax")
        b(9.1,5.05,1.55,9.65,5.4,2.25,"wax")
    return parts

def rotate(parts, direction):
    # Map the original outward south face to the exposed hatch face.
    if direction=="north":return parts
    mapping={"up":{"north":"up","south":"down","up":"south","down":"north","west":"west","east":"east"},
             "down":{"north":"down","south":"up","up":"north","down":"south","west":"west","east":"east"}}[direction]
    def point(v):
        x,y,z=v
        return (x,16-z,y) if direction=="up" else (x,z,16-y)
    out=[]
    for p in parts:
        a,b=point(p["from"]),point(p["to"])
        q={"from":[round(min(x,y),3) for x,y in zip(a,b)],"to":[round(max(x,y),3) for x,y in zip(a,b)],
           "faces":{mapping[face]:data for face,data in p["faces"].items()}}
        out.append(q)
    return out

def save(path, d):
    path.write_text(json.dumps(d,ensure_ascii=False,indent=2)+"\n",encoding="utf-8",newline="\n")

def generate():
    paint()
    for broken in (False,True):
        name="mechanical_seal_"+("broken" if broken else "intact")
        for direction in ("north","up","down"):
            suffix="" if direction=="north" else "_"+direction
            save(MODELS/(name+suffix+".json"),dict(ambientocclusion=False,textures=TEXTURES,elements=rotate(model(broken),direction)))
    parts=model(False)
    for p in parts:
        for side in ("from","to"):
            x,y,z=p[side];p[side]=[round(8+(x-8)*.85,3),y,round(10-z,3)]
        p["from"][2],p["to"][2]=p["to"][2],p["from"][2]
        # Item's front is north after mirroring depth.
        p["faces"]["north"],p["faces"]["south"]=p["faces"]["south"],p["faces"]["north"]
    save(ART/"models/item/mechanical_seal.json",dict(parent="minecraft:block/block",ambientocclusion=False,textures=TEXTURES,elements=parts,display={"gui":{"rotation":[16,32,0],"scale":[1.1,1.1,1.1]}}))

if __name__=="__main__":generate()
