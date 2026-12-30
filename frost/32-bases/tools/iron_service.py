"""Mount separately painted fittings on legacy, already baked workshop subassemblies.
Only islands that this pass owns are replaced. Earlier recipe, texture, GUI and
language generators do not need to be rerun. Original material slots survive.
"""
import json
from copy import deepcopy
from itertools import product
from math import cos, sin, radians
from make_power import ART, SERIES, move, write
from surfaces import resolve
from iron_alloy import aliases

BASE=ART/"models/block"
PREFIX="frostbases:block/power/"


def centre_icon(pose,elements):
    """Contain the rotated outline in a 16 px slot. Respect Minecraft's XYZ quaternion
    order and the actual per-element origin. Do not accumulate changes across runs."""
    gui=pose["gui"]
    def rotate(v,i,a):
        j,k=(i+1)%3,(i+2)%3
        c,s=cos(radians(a)),sin(radians(a))
        v[j],v[k]=v[j]*c-v[k]*s,v[j]*s+v[k]*c
    u,v=[],[]
    for box in elements:
        for xyz in product(*zip(box["from"],box["to"])):
            if "rotation" in box:
                r=box["rotation"]
                pt=[a-b for a,b in zip(xyz,r["origin"])]
                rotate(pt,"xyz".index(r["axis"]),r["angle"])
                xyz=[a+b for a,b in zip(pt,r["origin"])]
            pt=[a-8 for a in xyz]
            for i in (2,1,0):rotate(pt,i,gui["rotation"][i])
            u.append(pt[0]);v.append(pt[1])
    scale=round(14.98/max(max(u)-min(u),max(v)-min(v)),5)
    gui["scale"]=[scale]*3
    gui["translation"]=[round(-scale*(max(a)+min(a))/2,4) for a in (u,v)]+[0]
    return pose


def paired(pose):
    # ItemTransform.apply already reflects Y/Z rotation and X offset for the left hand.
    # The same authoring pose gives the other hand a mirrored view of the same face.
    for mode in ("firstperson","thirdperson"):
        right=pose.get(mode+"_righthand")
        if right:pose[mode+"_lefthand"]=deepcopy(right)
    return pose


def attach(path,series,parts,dx=0,dy=0,dz=0):
    model=json.loads(path.read_text(encoding="utf-8"))
    if "display" in model:paired(model["display"])
    slots={"#print":"#iron_mark","#skin":"#iron_case","#cast":"#iron_cast","#notes":"#iron_notes",
           "#chassis":"#iron_chassis"}
    legacy=[p for p in model["elements"]
            if not all(face["texture"] in slots.values() for face in p["faces"].values())]
    if path.parent.name=="item":
        legacy=resolve(legacy)
    fittings=move(parts,dx,dy,dz)
    for p in fittings:
        for face in p["faces"].values():
            face["texture"]=slots[face["texture"]]
    model["textures"].update(iron_mark=PREFIX+"iron_marks",iron_case=PREFIX+"night_"+series)
    for key,value in aliases(parts).items():model["textures"]["iron_"+key]=value
    # Older sheets have priority at any shared plane. Thus re-running after
    # a paint or shape change always leaves every original face intact.
    model["elements"]=fittings+legacy
    resolved=resolve(model["elements"])
    assert [p for p in resolved if any(f["texture"] not in slots.values()
            for f in p["faces"].values())]==legacy,path
    if path.parent.name=="item":model["elements"]=resolved
    if "display" in model:centre_icon(model["display"],resolved)
    write(path,model)


def moving(path,series,parts):
    paint=dict(skin=PREFIX+"night_"+series,particle=PREFIX+"chip_"+series,print=PREFIX+"iron_marks")
    write(path,dict(textures=paint|aliases(parts),ambientocclusion=False,elements=parts))


def lintel(m):
    """Two pivot straps or a pair of opposed rolling rails. All hardware is on the jamb."""
    m.part("body")
    brass=m.choose("brass","edge","ivory")
    trim=m.choose("rifle","blue","copper")
    w=m.w
    if m.kind=="hatch":
        # GateTravel.AXLE_X = .88, AXLE_Z = .51.
        for y in (5.96,21.22):
            m.box(13.71,y,5.19,15.92,y+4.4,10.81,trim,north="rib",south="rib")
            for h in (y-.49,y+4.18):
                m.collar(14.08,8.16,1.14,h,h+.72,brass,"bolt")
            m.box(14.09,y+1.6,4.96,15.79,y+2.9,11.02,"steel",north="bolt",south="bolt")
        m.box(1.47,30.05,4.59,14.53,30.8,11.16,trim)
    else:
        for y,z,Z in ((30.03,4.36,5.44),(30.29,10.51,11.55)):
            m.box(.4,y,z,w-.4,y+.88,Z,trim,north="tooth",south="tooth")
        for x in (1.42,w-3.18):
            m.box(x,29.89,4.29,x+1.76,31.87,11.71,"steel",north="bolt",south="bolt")
        # A low step with directional wear on the room side. Entirely below walk height.
        for x in (3.15,w-5.85):
            m.box(x,.39,11.41,x+2.7,.45,13.71,"steel",up="cold_edge")
    if m.lab:
        m.box(w-1.42,19.41,4.45,w-.25,25.89,5.26,"copper")
        for y in (20.58,23.24):
            m.box(w-1.68,y,4.12,w-.09,y+.59,5.47,"ivory")
    elif m.crew:
        for x in (.12,w-1.46):
            m.box(x,5.12,4.65,x+1.34,9.2,5.37,"blue",north="stitch")
            m.box(x-.08,7.36,4.34,x+1.42,8.94,5.31,"edge",north="clip")
    else:
        for x in (.14,w-1.06):
            m.box(x,4.1,4.37,x+.92,5.94,6.42,"rifle",north="range_strip")


def leaf(m,side,lo,hi):
    mid=(lo+hi)/2
    wide=m.kind=="shutter"
    hatch=m.kind=="hatch"
    trim=m.choose("brass","edge","ivory")
    steel=m.choose("rifle","blue","copper")
    m.part(side)
    if hatch:
        # The pull is pinned through the leaf and turns on both faces.
        for y in (6.51,22.07):
            m.box(11.04,y,5.04,14.49,y+2.52,6.59,steel,north="rib")
            m.box(11.27,y+.53,4.79,12.74,y+1.95,5.29,trim,north="bolt")
        m.box(4.21,13.14,4.46,6.82,15.82,10.2,"steel",north="bearing",south="bearing")
        m.part("catch_"+side)
        for z,Z in ((4.11,4.73),(10.02,10.87)):
            m.box(2.84,14.04,z,5.94,14.96,Z,trim,north="rib",south="rib")
            m.box(5.04,13.88,z-.09,6.11,15.08,Z+.09,steel,north="bolt",south="bolt")
        m.part(side)
    else:
        # The top wheel engages a rack as the door slides. Back guide and front
        # flange share the same steel axle and use the exact projected displacement.
        m.box(mid-1.97,26.81,4.48,mid+1.97,29.19,10.56,steel,north="rib",south="rib")
        m.part("catch_"+side)
        m.disc(mid,28.46,1.49,4.08,4.58,"bearing",trim,steps=7)
        m.disc(mid,28.46,1.43,10.47,11.03,"steel",trim,steps=7,back="bearing")
        m.box(mid-.29,28.34,3.98,mid+.29,29.7,4.12,"knob")
        m.box(mid-.29,28.34,10.99,mid+.29,29.7,11.15,"knob")
        m.part(side)

    # Working side. The panel is on the inside, never carried by the frame.
    for y in (2.24,24.47):
        m.box(lo+.31,y,9.93,hi-.31,y+.67,10.75,steel,south="rib")
    m.box(mid-3.17,12.63,9.48,mid+3.17,19.61,10.34,"rubber",south="hatch_plate")
    m.box(mid-2.56,13.11,10.27,mid+2.56,18.42,10.61,trim,
          south=m.choose("overshoes","mitten_tug" if side=="left" else "mitten_drop","reach"))
    if hatch:
        # Keep the lever clear of the service plate.
        for p in m.items[-2:]:
            p["from"][1]+=3.72
            p["to"][1]+=3.72
    for x in (lo+.89,hi-1.92):
        m.box(x,6.71,10.04,x+1.03,10.49,10.83,trim,south="tooth")

    if m.crew:
        # Removable clamshell and two toggles, clear of the original local art.
        m.box(lo+.47,11.62,5.13,hi-.47,12.37,5.82,"blue",north="fabric")
        for x in (lo+.61,hi-2.49):
            m.box(x,9.02,4.95,x+1.88,11.61,5.69,"pale",north="clip")
        if not wide:
            m.box(lo+.43,.87,5.29,hi-.43,2.41,6.31,"steel",north="tread")
        if hatch:
            m.chamfer(4.26,26.22,5.15,11.74,28.83,6.22,"shell",.62,"rib")
    elif m.lab:
        # The violet manifold gets a real conductor and insulated ceramic saddles.
        x=lo+1.61 if side=="left" else hi-2.32
        m.box(x,4.54,4.78,x+.71,9.99,5.76,"copper")
        for y in (5.11,8.08):
            m.box(x-.49,y,4.45,x+1.2,y+.68,5.82,"ivory")
        if not wide:
            m.box(hi-3.54,4.53,4.96,hi-2.27,8.31,5.68,"steel",north="tooth")
        m.box(mid-1.86,22.55,4.82,mid+1.86,23.45,5.63,"ivory",north="rib")
    else:
        if hatch:
            m.box(2.02,.92,5.94,14.18,2.29,9.87,"rifle",north="tread",south="tread")
            m.plaque(2.21,19.34,5.28,4.25,4.12,"expedition","steel",1.56)
        elif wide:
            x=hi-3.87 if side=="left" else lo+1.22
            m.box(x,23.84,4.92,x+2.65,26.54,5.62,"rifle",north="expedition")
            m.disc(mid,15.6,1.24,3.52,3.86,"bolt","brass",steps=7)
        else:
            m.box(2.6,10.82,4.79,3.83,18.86,5.17,"rifle",north="rib")
            for y in (10.61,18.01):
                m.box(2.12,y,4.54,4.41,y+1.38,5.63,"pale",north="bolt")
            m.box(6.02,3.84,5.09,10.05,7.68,5.5,"steel",north="expedition")


def entries(Press):
    from iron_gates import skin, rebuild, remote
    home=BASE/"entrance"
    for series in SERIES:
        if series!="standard":remote(Press(series,"remote"),home)
        for kind in ("hatch","lock","shutter"):
            wide=kind=="shutter"
            m=Press(series,kind)
            m.w=32 if wide else 16
            m.h=32
            lintel(m)
            if series=="standard":
                # The veneered variants share the neutral jamb. The new leaves
                # in iron_bulkheads never enter that common model.
                attach(home/f"{series}_{kind}_body.json",series,m.parts["body"],-16 if wide else 0)
                continue
            leaf(m,"left",16 if wide else 1.28,29.9 if wide else 14.72)
            if wide:leaf(m,"right",2.1,16)
            def path(key):return home/f"{series}_{kind}_{key}.json"
            skin(m,"left",16 if wide else 1.28,29.9 if wide else 14.72)
            if wide:skin(m,"right",2.1,16)
            rebuild(m,path)

    # These rollers only ever appear on the existing open pocket. Never mount
    # decals, props, a status light or an extra layer on a closed wall swatch.
    m=Press("standard","secret")
    m.h=32
    for x in (.18,14.67):
        for y in (4.11,20.72):
            m.box(x,y,1.66,x+1.16,y+5.88,14.33,"rifle",north="rib",south="rib")
            for h in (y+.49,y+4.03):
                m.box(x+.04,h,1.53,x+1.12,h+1.15,14.51,"brass",north="bearing",south="bearing")
    attach(home/"rail_body.json","standard",m.parts["body"])
