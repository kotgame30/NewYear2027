"""Bake only the polar instruments, independently of the other workshops.

python -B tools/iron_moroz.py          publish changed models and enamel sheets
python -B tools/iron_moroz.py --check  compare a clean private bake with the tree
"""
from argparse import ArgumentParser
from collections import Counter
from itertools import product
import json
from math import atan2, cos, pi, radians, sin
from pathlib import Path
from tempfile import TemporaryDirectory
from atomic_art import put
import make_power


def approved(path):
    folder=path.parent.as_posix()
    if folder=="textures/block/power":
        return path.name in ("iron_engraving.png","iron_porcelain.png","iron_department.png")
    if path.suffix!=".json":return False
    if folder=="models/block":return path.stem in ("core_standard","vault_standard")
    if folder=="models/block/theatre":return path.stem.startswith("nii_")
    return (folder in ("models/block/power","models/block/device","models/block/entrance")
            and path.stem.startswith("standard_"))


def rotate(vertex,axis,origin,angle):
    p=list(vertex)
    j,k=(axis+1)%3,(axis+2)%3
    c,s=cos(angle),sin(angle)
    u,v=p[j]-origin[j],p[k]-origin[k]
    p[j],p[k]=u*c-v*s+origin[j],v*c+u*s+origin[k]
    return tuple(p)


def vertices(model):
    for part in model["elements"]:
        r=part.get("rotation")
        for point in product(*zip(part["from"],part["to"])):
            if r:point=rotate(point,"xyz".index(r["axis"]),r["origin"],radians(r["angle"]))
            yield point


def limits(a,b,angles):
    """Bounds of a cos(t) + b sin(t). Extremes need not be at the stops."""
    lo,hi=angles
    peak=atan2(b,a)
    turns=(lo,hi,*(t for t in (peak-pi,peak,peak+pi) if lo<t<hi))
    values=[a*cos(t)+b*sin(t) for t in turns]
    return min(values),max(values)


def sweep(models):
    """Use the pivots of IronRenderer and PowerRenderer, in sixteenths.
    First rotate about the horizontal axle. At fixed yaw the remaining X
    and Z expressions are linear in the resulting depth. Both ends of that
    depth interval therefore cover every intermediate pitch.
    """
    count=0
    clearances={}
    for kind in ("lens","periscope"):
        mount=models[kind+"_mount_ceiling"]["elements"]
        rim=max(v[1] for v in vertices(models[kind+"_sign_off"]))
        plate=min(p["from"][1] for p in mount if p["to"][1]==16)
        post=min(p["from"][2] for p in mount if p["to"][1]<16)
        clearances[kind]=((0,16),(rim,plate),(0,post))
    def test(name,point,offset=0):
        nonlocal count
        count+=1
        kind=name.split("_")[0]
        optical=kind in clearances
        pivot=(8,9.3,6.6) if optical else (8,10,8)
        arc=radians({"lens":0,"periscope":60,"sentry":57,"lancer":32,"dummy":32,
                     "ratchet":52,"squall":40}[kind])
        pitch=(radians(-36),radians(12)) if optical else (radians(-22),radians(26))
        if kind=="sentry":
            pivot=(8,8.35,.493*16)
            pitch=radians(-45),radians(30)
        x,y,z=(v-c for v,c in zip(point,pivot))
        z+=offset
        def check(axis,span):
            low,high=(x+pivot[axis] for x in span)
            start,end=clearances[kind][axis] if optical else (0,16)
            assert low>=start and high<=end,(name,axis,low,high,point)
        check(1,limits(y,-z,pitch))
        for depth in limits(z,y,pitch):
            check(0,limits(x,depth,(-arc,arc)))
            check(2,limits(depth,-x,(-arc,arc)))
    families={"lens":"act","periscope":"act","sentry":"act","lancer":"head carriage ram",
              "dummy":"head carriage","ratchet":"head left right","squall":"head"}
    for kind,keys in families.items():
        if keys!="act":keys+=" lock sight"
        for key in keys.split():
            name=kind+"_"+key
            kick={"ram":-1.43,"carriage":1.14,"left":1.19,"right":1.19}.get(key)
            if kind=="sentry":kick=.092*16
            for point in set(vertices(models[name])):
                test(name,point)
                if kick:test(name,point,kick)
    # Secondary local hinges are sampled every degree in addition to the
    # continuous outer sweep. The moving parts are mounted on those heads.
    for point in set(vertices(models["ratchet_tray"])):
        x,y,z=point
        for dx,dy,angle in product((-.41,.41),(0,.18),range(-12,13)):
            test("ratchet_tray",rotate((x+dx,y+dy,z),2,(8,7.84,4),radians(angle)))
    for key,axis,centre,lo,hi,heights in (
            ("periscope_wiper",2,(8,6.49,2.04),-139,0,(0,)),
            ("squall_louver",0,(8,10,1.19),-69,69,(-2.41,2.41)),
            ("squall_chill",0,(8,10,1.19),-69,69,(2.41,)),
            ("squall_rotor",2,(8,10,0),0,359,(0,)),
            ("squall_vent",0,(8,11.57,11.42),-71,0,(0,)),
            ("ratchet_vent",0,(8,11.57,12.75),-71,0,(0,))):
        label="nii_wiper" if key=="periscope_wiper" else key
        for point in set(vertices(models[label])):
            for angle in range(lo,hi+1):
                x,y,z=rotate(point,axis,centre,radians(angle))
                for dy in heights:test(key,(x,y+dy,z))
    print(count,"head and visor positions checked")


def lamps(models):
    """Test the actual illuminated apertures against the stationary shell."""
    windows=0
    for name,signal in models.items():
        which=next((k for k in ("_sign_live","_pilot0","_pilot1","_pilot2","_bars10")
                    if name.endswith(k)),None)
        if not which:continue
        kind=name[:-len(which)]
        if kind+"_body" not in models:continue
        origin=16 if kind in ("generator","turbo","bank") else 0
        for lamp in signal["elements"]:
            if "north" not in lamp["faces"] or "neoforge_data" not in lamp:continue
            windows+=1
            x,y,z=lamp["from"]
            X,Y,_=lamp["to"]
            for part in models[kind+"_body"]["elements"]:
                if "north" not in part["faces"] or "rotation" in part:continue
                u,v,d=part["from"]
                U,V,_=part["to"]
                if d>z:continue
                across=min(X,U+origin)-max(x,u+origin)
                high=min(Y,V)-max(y,v)
                assert across<=0 or high<=0,(name,lamp["from"],part["from"])
    print(windows,"front windows checked")


def audit(paths,out,src):
    """Check all the files before installing the first one."""
    assert paths and all(approved(p) for p in paths),[p for p in paths if not approved(p)]
    count=0
    used=set()
    moving={}
    for path in paths:
        raw=(out/path).read_bytes()
        if path.suffix==".png":
            assert raw[:8]==b"\x89PNG\r\n\x1a\n",path
            continue
        model=json.loads(raw)
        assert model["elements"],path
        if path.parent.name=="power" or path.stem=="nii_wiper":
            moving[path.stem.removeprefix("standard_")]=model
        used.update(model["textures"].values())
        for part in model["elements"]:
            assert all(-16<=a<=b<=32 for a,b in zip(part["from"],part["to"])),path
            for face in part["faces"].values():
                count+=1
                assert face["texture"][1:] in model["textures"],path
                assert len(face["uv"])==4 and all(0<=q<=16 for q in face["uv"]),path
    for v in used:
        file="textures/"+v.split(":")[1]+".png"
        assert (out/file).is_file() or (src/file).is_file(),v
    lamps(moving)
    if "lancer_head" in moving:sweep(moving)
    print(len(paths),"files,",count,"faces checked")


def bake(folder,args):
    # Localise the destination before any workshop binds its output paths.
    src=make_power.ART
    out=folder/"resources/assets/frostbases"
    make_power.ART=out
    from iron_shop import Press
    from iron_polar import retool
    retool(Press,src/"models/block",first=args.first)
    paths=sorted(p.relative_to(out) for p in out.rglob("*") if p.is_file())
    audit(paths,out,src)
    changed=[p for p in paths if not (src/p).is_file() or (src/p).read_bytes()!=(out/p).read_bytes()]
    print(len(changed),"changed",dict(Counter(p.parent.name for p in changed)))
    if args.check:return int(bool(changed))
    # Install sheets before models that name them. Keep adjacent files intact.
    for p in sorted(changed,key=lambda p:p.suffix!=".png"):
        (src/p).parent.mkdir(parents=True,exist_ok=True)
        put(src/p,(out/p).read_bytes())
    return 0


if __name__=="__main__":
    if not __debug__:raise SystemExit("Run without -O so validation remains enabled")
    parser=ArgumentParser(description=__doc__)
    parser.add_argument("--check",action="store_true",help="leave resources untouched")
    parser.add_argument("--first",action="store_true",help="only the two cabinets and the engines")
    args=parser.parse_args()
    # Keep temporary files on the same volume as atomic_art.put.
    with TemporaryDirectory(dir=Path(__file__).resolve().parent,prefix=".frost-moroz-") as work:
        raise SystemExit(bake(Path(work),args))
