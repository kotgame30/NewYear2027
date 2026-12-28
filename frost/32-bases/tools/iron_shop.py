"""FrostBases 0.9 workshop. Run python -B tools/iron_shop.py after the older generators.
Authored in block coordinates (+X east, +Y up, -Z forward), in sixteenths.
The renderer and the shape/fire tests share those coordinates, including off-centre parts.
"""
from copy import deepcopy
from math import sqrt

import make_power as P
from power_forms import Form
from iron_enamel import marks, TILE
from iron_service import paired, centre_icon
from iron_alloy import CUSTOM, aliases, finish


def material(key):
    if isinstance(key, tuple):
        return material(key[0]), key[1]
    if key in CUSTOM:
        return "@" + str(CUSTOM[key][1])
    return "@" + str(TILE[key]) if key in TILE else key


class Press(Form):
    @property
    def crew(self):
        return self.series == "despicable"

    @property
    def lab(self):
        return self.series == "phineas"

    def choose(self, north, crew, lab):
        return crew if self.crew else lab if self.lab else north

    def box(self, x, y, z, X, Y, Z, key="steel", *, bright=0, angle=0, axis="z", pivot=None, **faces):
        if pivot:
            pivot = (self.w-pivot[0], pivot[1], pivot[2])
        super().box(self.w-X, y, z, self.w-x, Y, Z, material(key), bright=bright, angle=angle,
                    axis=axis, pivot=pivot, **{k: material(v) for k,v in faces.items()})
        if CUSTOM:
            for side,f in self.items[-1]["faces"].items():
                k=faces.get(side,key)
                k=k[0] if isinstance(k,tuple) else k
                if k in CUSTOM:f["texture"]="#"+CUSTOM[k][0]

    def button(self, x, y, z, X, Y, Z, rim, cap):
        """Short stepped hub, recessed on a flat face."""
        self.disc((x+X)/2, (y+Y)/2, (X-x)/2, z, Z, cap, rim, steps=5)

    def collar(self, x, z, r, y, Y, key, top=None, n=5):
        """Stepped horizontal ring. Continuous ink on the upper surface."""
        for j in range(n):
            w = sqrt(1-((j+.5)*2/n-1)**2)
            v = ((1-w)/2, j/n, (1+w)/2, (j+1)/n)
            self.box(x-w*r,y,z-r+2*r*j/n,x+w*r,Y,z-r+2*r*(j+1)/n,key,
                     up=(top or key,v), north=key if j<=n//2 else None,
                     south=key if j>=n//2 else None)

    def status_at(self, x, y, z, w, h):
        self.box(x-.21,y-.2,z+.11,x+w+.21,y+h+.2,z+.56,"rubber")
        for lamp in ("live","low","dark","off"):
            self.part("sign_"+lamp).plaque(x,y,z,w,h,lamp,"steel",.15)
        self.part("body")


def save(m, show, *, static=(), extras=()):
    path = P.ART / "models/block/power"
    stem = m.series+"_"+m.kind+"_"
    base = "frostbases:block/power/"
    skin = {"particle":base+"chip_"+m.series, "skin":base+"night_"+m.series, "print":base+"iron_marks"}
    for key, elements in m.parts.items():
        assert elements, (stem,key)
        P.write(path/(stem+key+".json"),dict(ambientocclusion=False, textures=skin|aliases(elements), elements=elements))
    kit = deepcopy(m.parts["body"])
    for key in show:
        kit += deepcopy(m.parts[key])
    kit += list(extras)
    kit += getattr(m,"driver",[])
    view = paired(P.display(m.kind))
    view["gui"]["rotation"] = [18,332,0] if m.kind=="dummy" else [23,214,0]
    centre_icon(view,kit)
    P.write(path/(stem+"kit.json"),dict(ambientocclusion=False,textures=skin|aliases(kit),display=view,elements=kit))
    return sorted(set(m.parts)-{"body",*static})


def states(kind):
    if kind not in ("grille","damper","duct"):
        P.states(kind)
        return
    sections, overrides = [], []
    for i,series in enumerate(P.SERIES):
        path = "frostbases:block/power/"+series+"_"+kind+"_"
        overrides.append(dict(predicate=dict(custom_model_data=i+1),model=path+"kit"))
        if kind=="duct":
            sections.append(dict(when=dict(series=series),apply=dict(model=path+"body")))
        for facing,rotation in P.DIRECTIONS.items():
            if kind=="duct":
                sections.append(dict(when={"series":series,facing:"false"},apply=dict(model=path+"wall",**rotation)))
                if facing not in ("up","down"):
                    for mode in ({"up":"true"},{"up":"false","down":"true"}):
                        sections.append(dict(when={"series":series,facing:"false",**mode},apply=dict(model=path+"steps",**rotation)))
            else:
                sections.append(dict(when=dict(series=series,facing=facing),apply=dict(model=path+"body",**rotation)))
    P.write(P.ART/"blockstates"/(kind+".json"),dict(multipart=sections))
    P.write(P.ART/"models/item"/(kind+".json"),dict(parent=overrides[0]["model"],overrides=overrides))


def duct_kit(m):
    """Portable straight section. Four copies of the same pressed wall, open at both ends."""
    from math import cos, sin, radians
    out=[]
    for k in range(4):
        def turn(point):
            x,y,z=point
            c,s=round(cos(radians(90*k))),round(sin(radians(90*k)))
            return (round(8+c*(x-8)+s*(z-8),4),y,round(8-s*(x-8)+c*(z-8),4))
        order=("north","west","south","east")
        for box in deepcopy(m.parts["wall"]):
            lo,hi=turn(box["from"]),turn(box["to"])
            box["from"]=[min(a,b) for a,b in zip(lo,hi)]
            box["to"]=[max(a,b) for a,b in zip(lo,hi)]
            box["faces"]={order[(order.index(d)+k)%4] if d in order else d:face for d,face in box["faces"].items()}
            for d,face in box["faces"].items():
                if d in ("up","down") and k:face["rotation"]=(90*k if d=="up" else -90*k)%360
            out.append(box)
    return out


def main():
    from iron_guard import weapon
    from iron_air import hatch,duct,blower
    from iron_kit import held
    from iron_show import props
    from iron_safe import write_devices
    from iron_service import entries
    from iron_power import mains
    from iron_lab import science
    from iron_optics import optics
    from iron_station import workstations
    from iron_roof import roof
    from iron_signals import instruments
    from iron_tools import tools
    import iron_cast, iron_captions, iron_workshop, iron_theatre, iron_chassis
    finish()
    marks().png(P.ART/"textures/block/power/iron_marks.png")
    iron_captions.paint()
    iron_chassis.paint()
    iron_cast.parts(Press)
    iron_theatre.write(Press)
    iron_workshop.machines(Press)
    held(Press)
    props(Press)
    write_devices(Press)
    entries(Press)
    mains(Press)
    science(Press)
    optics(Press)
    workstations(Press)
    roof(Press)
    instruments(Press)
    tools(Press)
    for kind, build in (("lancer", weapon), ("ratchet",weapon), ("squall",weapon), ("dummy",weapon),
                        ("blower",blower), ("grille", hatch), ("damper",hatch), ("duct",duct)):
        states(kind)
        for series in P.SERIES:
            if series=="standard":continue
            m = Press(series, kind)
            if kind=="duct":
                duct(m)
                keys=save(m,[],static=("wall","steps"),extras=duct_kit(m))
            elif kind in ("squall","blower"):
                show=build(m)
                spacing=(-2.41,2.41) if kind=="squall" else (-3.81,-1.27,1.27,3.81)
                bars=[v for dy in spacing for v in P.move(m.parts["louver"],dy=dy)]
                keys=save(m,show,extras=bars)
            else:
                keys = save(m, build(m))
            print(kind, series, len(m.parts["body"]), "baked pieces |", " ".join(keys))
    # Keep the original standard ID and all of the other manufacturers' sheets.
    from iron_polar import retool
    retool(Press)


if __name__ == "__main__":
    main()
