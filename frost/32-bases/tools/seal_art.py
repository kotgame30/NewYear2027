"""Original hand-stamped mechanical seal art; no external textures.
Rebuild the witness models, variants and material tiles. The ribbon and
its pick shape move into the jamb when the entrance opens.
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
    # The compass is the impression of the actual portable seal.
    from field_ink import printed
    printed("witness").png(TEX/"mark.png")
    printed("bandage").png(TEX/"paper.png")

def box(a,b,skin):
    return {"from": a, "to": b, "faces": {face:{"texture":"#"+skin,"uv":[0,0,16,16]} for face in SIDES}}

def model(broken=False):
    parts=[]
    def b(x,y,z,X,Y,Z,skin):parts.append(box([x,y,z],[X,Y,Z],skin))
    # The cranked anchors reach the front of a recessed frame as well
    # as a flush panel. Shafts and tape are wound between two shoulders.
    for x in (0,14.7):
        b(x,5.86,-5.24,x+1.3,10.14,.36,"dark")
        b(x+.05,6.03,.3,x+1.25,9.97,1.06,"metal")
        for y in (6.2,9.29):b(x+.34,y,1,x+.96,y+.51,1.31,"dark")
        b(x+.35,7.28,1.05,x+.95,8.72,1.62,"thread")
        for y in (7.07,8.61):b(x+.17,y,1.04,x+1.13,y+.28,1.79,"metal")
    b(1.05,7.8,.4,4.85,8.2,.95,"thread")
    b(11.15,7.8,.4,14.95,8.2,.95,"thread")
    for x in (4.5,9.5):
        b(x,5.5,0,x+2,10.5,1.05,"metal")
        b(x-.12,7.2,.8,x+2.12,8.8,1.6,"dark")
        for y in (6.07,9.18):
            b(x+.32,y,1.04,x+1.68,y+.71,1.32,"dark")
            b(x+.54,y+.11,1.32,x+1.46,y+.59,1.48,"metal")
        b(x+.17,5.94,.34,x+1.83,6.13,1.12,"thread")
    if not broken:
        b(4.5,7.33,.79,11.5,8.67,1.63,"paper")
        parts[-1]["faces"]["south"]["uv"]=[0,0,16,16]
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

def stowed(broken):
    # The two steel receivers remain screwed into the jamb. The intact
    # seal winds onto the wide spool. Torn halves trail from both ends.
    parts=[]
    def b(x,y,z,X,Y,Z,skin):parts.append(box([x,y,z],[X,Y,Z],skin))
    for mirror in (False,True):
        def tip(x,y,z,X,Y,Z,skin):
            if mirror:x,X=round(16-X,3),round(16-x,3)
            b(x,y,z,X,Y,Z,skin)
        tip(.02,5.55,-5.24,1.52,10.45,1.18,"dark")
        tip(.23,5.94,1.18,1.68,10.06,1.49,"metal")
        for y in (6.1,9.43):
            tip(.56,y,1.49,1.1,y+.47,1.64,"dark")
        tip(1.37,7.36,.1,2.52,8.64,.86,"metal")
        tip(1.96,7.75,.86,2.46,8.25,1.25,"thread")
        if broken:
            dy=-.62 if mirror else .0
            tip(1.57,6.1+dy,.94,2.17,8.07,1.44,"thread")
            tip(1.71,5.45+dy,1.26,3.55,7.28+dy,1.68,"paper")
            tip(2.93,4.88+dy,1.36,3.55,5.45+dy,1.62,"paper")
            tip(1.67,5.84+dy,1.68,2.96,7.55+dy,2.18,"wax")
            tip(2.02,5.49+dy,1.67,2.74,5.84+dy,2.18,"wax")
    if not broken:
        b(.61,6.04,1.59,3.74,9.96,1.88,"paper")
        b(.48,6.92,1.88,4.27,9.08,2.54,"wax")
        b(1.25,6.2,1.88,3.49,6.92,2.54,"wax")
        b(1.25,9.08,1.88,3.49,9.8,2.54,"wax")
        b(1.01,6.66,2.54,3.74,9.34,2.85,"mark")
        parts[-1]["faces"]["south"]["uv"]=[0,0,16,16]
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
    variants={}
    for folded in (False,True):
        for broken in (False,True):
            name="mechanical_seal_"+("broken" if broken else "intact")+("_stowed" if folded else "")
            parts=(stowed if folded else model)(broken)
            for i,face in enumerate(("north","east","south","west","down","up")):
                suffix="_"+face if i>=4 else ""
                if i==0 or i>=4:
                    save(MODELS/(name+suffix+".json"),dict(ambientocclusion=False,textures=TEXTURES,elements=rotate(parts,face)))
                d={"model":"frostbases:block/"+name+suffix}
                if 1<=i<=3:d["y"]=i*90
                variants[f"broken={broken},facing={face},retracted={folded}".lower()]=d
    save(ART/"blockstates/mechanical_seal.json",dict(variants=variants))
    from field_stock import Kit
    from field_parts import mechanical_seal
    m=Kit("mechanical_seal")
    mechanical_seal(m)
    m.bake(ART)

if __name__=="__main__":generate()
