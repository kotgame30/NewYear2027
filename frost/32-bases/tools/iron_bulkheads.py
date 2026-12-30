"""Freestanding door leaves. The common unmarked frame remains unaltered so
wood, stone, snow and other veneers can still share it. No concealed model
and no paint on any reveal visible through a closed secret wall.
"""
from copy import deepcopy
import json
from make_power import move, display
from iron_polar import model, frame, ROOT
from iron_plant import terminal

HOME=ROOT/"entrance"


def static(m,key,source):
    path=(source or ROOT)/"entrance"/f"standard_{m.kind}_{key}.json"
    data=json.loads(path.read_bytes())
    refs={}
    for q in data["elements"]:
        for face in q["faces"].values():
            name=face["texture"][1:]
            alias="jamb_"+key+"_"+name
            face["texture"]="#"+alias
            refs[alias]=data["textures"][name]
    return move(data["elements"],m.w-16 if key=="body" else 0),refs


def cover(m,side,lo,hi):
    wide=m.kind=="shutter"
    hinged=m.kind=="hatch"
    middle=(lo+hi)/2
    paint="d_khaki" if hinged else "d_moss" if wide else "d_jade"
    brace="d_moss" if hinged else "p_iron" if wide else "d_deep"
    b=m.part(side).box
    # Solid inner slab, overlapping rubber lips and recessed side-edge strip.
    b(lo,.47,6.12,hi,30.14,9.88,"p_oil")
    b(lo+.11,.68,5.86,hi-.11,29.89,10.06,"p_rubber")
    frame(m,lo+.51,1.08,5.64,hi-.51,29.54,10.31,paint,.78)
    for x in (lo+.09,hi-.55):
        b(x,.63,5.42,x+.46,30.01,10.57,brace)
    for x in (lo+.03,hi-.33):
        b(x,2.77,6.79,x+.3,26.24,9.2,"p_rubber",east="p_boot",west="p_boot")
    # Back face. Retaining rails wrap round onto the working edge.
    for y in (1.84,25.08):
        b(lo+.43,y,10.12,hi-.43,y+.79,10.79,brace)
    for x in (lo+1.09,hi-1.96):
        b(x,2.27,10.04,x+.88,25.88,10.49,brace)
        for y in (3.81,22.94):b(x-.17,y,10.32,x+1.07,y+1.28,10.86,"p_steel",south="p_bolt")
    # Cast carrier inside the jamb. The plunger itself is drawn separately
    # on the very same transform as the leaf, both at rest and in motion.
    l=hi if side=="left" and wide else lo
    y=14.5 if hinged else 10.36
    for a,d in ((1.73,2.31),(3.62,4.26)):
        x,X=(l-d,l-a) if side=="left" and wide else (l+a,l+d)
        b(x,y-1.03,4.18,X,y+1.02,10.76,"p_iron",north="p_stud",south="p_stud")
        for v in (y-1.07,y+.74):b(x-.07,v,4.09,X+.07,v+.33,10.93,"p_steel")
    if hinged:
        for y in (6.51,22.07):
            b(9.63,y,5.04,14.49,y+2.52,10.62,brace)
            for x in (10.08,12.34):
                b(x,y+.58,4.72,x+1.29,y+1.96,10.87,"p_steel",north="p_bolt",south="p_bolt")
        b(2.13,2.63,5.11,13.87,4.42,6.63,brace)
        for x in (2.49,12.35):
            b(x,2.96,4.79,x+1.14,4.09,5.73,"p_iron",north="p_bolt")
        frame(m,2.43,25.17,5.02,13.57,28.76,6.53,"d_navy",.38,"d_ward")
        frame(m,3.32,4.51,5.37,9.58,10.81,6.28,brace,.43)
        b(3.77,5.02,5.04,9.17,9.93,5.72,"p_iron",north="p_grill")
        for y in (5.82,7.23,8.64):b(3.68,y,4.74,9.26,y+.41,5.42,brace)
        # A heavy blind roundel sits between the straps of the upper hinge.
        m.disc(7.06,20.56,3.31,5.12,6.59,brace,"p_iron",steps=9)
        m.disc(7.06,20.56,2.86,4.85,5.57,"s_hatch","p_tin",steps=9)
        m.disc(7.06,20.56,2.98,10.13,10.83,brace,"p_iron",steps=9,back="s_hatch")
        b(3.87,5.27,10.22,9.16,9.54,10.72,brace,south="d_origin")
        # A long lever is keyed through the two halves of the mortise.
        b(4.37,13.04,4.54,7.14,15.95,10.57,"p_iron",north="p_guard",south="p_guard")
        b(6.77,12.98,5.17,10.37,15.89,10.42,"p_oil",north="p_label",south="p_label")
        m.part("catch_"+side)
        b(5.15,14.15,4.17,5.85,14.85,10.84,"p_tin")
        for z,Z in ((4.02,4.75),(10.23,10.99)):
            b(3.01,14.08,z,6.12,14.92,Z,"p_brass")
            b(2.84,13.97,z-.09,4.33,15.03,Z+.11,"p_oak",north="p_handle",south="p_handle")
            b(4.96,13.96,z-.13,6.04,15.04,Z+.17,"p_steel",north="p_bolt",south="p_bolt")
        return
    # Rollers, pin and witness marks share the rack's actual travel.
    b(middle-1.94,26.71,4.67,middle+1.94,29.27,10.68,"p_steel",north="p_guard",south="p_guard")
    m.part("catch_"+side)
    m.disc(middle,28.46,1.49,4.17,4.84,"s_bearing","p_iron",steps=7)
    m.disc(middle,28.46,1.43,10.55,11.14,"p_iron","p_tin",steps=7,back="s_bearing")
    for z in (4.11,11.05):
        b(middle-.17,28.63,z,middle+.17,29.78,z+.17,"p_amber")
    m.part(side)
    if not wide:
        # Narrow electrical access. Mechanical override on the reverse, an
        # enamel rib below the reader, and a stationary sleeve on the leaf.
        frame(m,2.48,12.24,5.11,13.29,26.42,6.34,"d_milk",.91)
        frame(m,3.47,17.16,4.78,12.31,22.58,5.69,brace,.41)
        b(5.41,17.44,4.66,10.23,22.31,5.1,"p_steel",north="s_contact")
        b(3.59,22.97,4.97,12.15,25.82,5.63,brace,north="d_lock")
        b(4.07,13.39,4.97,10.43,16.79,5.67,"p_iron",north="d_intake")
        for x in (6.68,10.93):
            b(x,6.29,5.16,x+1.34,10.59,5.86,brace)
            b(x+.31,9.52,4.89,x+1.02,10.24,5.47,"p_steel",north="p_slot")
        b(2.48,2.39,5.25,13.57,5.76,6.27,"p_steel",north="p_tread")
        frame(m,3.24,12.41,10.13,12.76,22.68,10.54,"d_milk",.61)
        b(4.44,19.42,10.46,11.56,21.98,10.69,brace,south="d_lock")
        b(5.31,13.34,10.42,10.69,18.91,10.74,"p_cream",south="s_contact")
        b(4.74,4.01,10.14,11.26,7.98,10.69,"p_oil",south="p_grill")
    else:
        # An airtight pair: thick lips, three polished dogs at the abutting
        # edge, rubber cord all the way around and reinforced foot plates.
        left=side=="left"
        x=lo+.11 if left else hi-1.19
        b(x,.91,4.64,x+1.08,29.68,10.77,"p_rubber",north="p_pad",south="p_pad")
        for y in (3.11,14.68,24.33):
            b(x-.1,y,4.51,x+1.18,y+2.27,10.98,"p_steel",north="p_stud",south="p_stud")
        centre=middle-1.04 if left else middle+1.04
        frame(m,centre-4.1,2.18,5.26,centre+4.1,7.51,6.28,"d_khaki",.61)
        b(centre-3.13,3.34,4.87,centre+3.13,6.3,5.67,"p_iron",north="p_grill")
        # The two painted arrows meet at the pressure seal. Marks are part
        # of each travelling leaf, clear of the bearing and status reader.
        arrow=("d_hatch",(1,0,0,1)) if not left else "d_hatch"
        frame(m,centre-4.44,20.08,5.19,centre+4.44,25.75,6.49,"d_khaki",.63)
        b(centre-3.86,20.73,4.92,centre+3.86,25.11,5.71,brace,north=arrow)
        b(lo+.37,12.42,5.13,hi-.37,18.99,10.64,"d_khaki")
        for y in (12.09,18.72):
            b(lo+.57,y,4.92,hi-.57,y+.54,10.74,"p_steel")
        m.disc(centre,15.68,2.66,4.51,5.49,"s_ring","p_iron",steps=11)
        m.disc(centre,15.68,1.73,4.26,4.67,"s_bearing","p_steel",steps=7)
        m.disc(centre,15.68,2.61,10.53,10.88,"p_steel","p_iron",steps=9,back="s_ring")
        b(centre-3.81,3.08,10.14,centre+3.81,6.23,10.49,brace,south="p_guard")
        b(centre-3.84,21.02,10.14,centre+3.84,24.72,10.57,"d_moss",south="d_gate" if left else "p_grill")


def door(m,source):
    wide=m.kind=="shutter"
    m.w=32 if wide else 16
    m.h=32
    stem="standard_"+m.kind+"_"
    path=lambda key:HOME/(stem+key+".json")
    body,refs=static(m,"body",source)
    if m.kind!="hatch":
        live,colors=static(m,"live",source)
        body+=live
        refs.update(colors)
    # The body also belongs to veneered doors of the other series. A reader
    # surround, sleeve and both pins are separate from that shared mesh.
    if m.kind!="hatch":
        b=m.part("nii_reader" if not wide else "nii_seal_reader").box
        x=m.w-3.99
        b(x,11.78,3.98,x+3.84,15.65,4.86,"p_iron",north="p_guard")
        b(x+.47,12.28,3.86,x+3.39,15.16,4.21,"p_steel",north="s_contact")
        b(x,18.51,3.47,x+3.84,18.94,5.62,"p_oil")
        for u in (x+.03,x+3.46):
            b(u,15.69,3.68,u+.32,18.66,4.58,"p_ceramic")
    out=[]
    for side,lo,hi in ([("left",16,29.9),("right",2.1,16)] if wide else [("left",1.28,14.72)]):
        cover(m,side,lo,hi)
        for part in (side,"catch_"+side):
            model(path(part),m.parts[part])
            out+=m.parts[part]
        stem2="nii_"+m.kind+"_bolt"+("_b" if side=="right" else "")
        # One casting with both witness bands. Release stroke is +1.24 for
        # the small door and right leaf, -1.24 for the other half of the pair.
        b=m.part(stem2).box
        y=14.5 if m.kind=="hatch" else 10.36
        flipped=side=="left" and wide
        for z in (4.28,10.04):
            for a,d,h,c in ((-.37,3.96,.37,"p_tin"),(.36,.79,.42,"p_brass"),(2.61,2.98,.44,"p_ink")):
                x,X=(hi-d,hi-a) if flipped else (lo+a,lo+d)
                b(x,y-h,z,X,y+h,z+.56,c)
    model(path("closed"),move(out,16-m.w))
    for key,parts in m.parts.items():
        if key.startswith("nii_"):
            model(ROOT/"theatre"/(key+".json"),parts)
            out+=parts
    tiny=move(body+out,-8 if wide else 0,-8)
    pose=display("bank" if wide else "battery")
    pose["gui"]["rotation"]=[16,201,0]
    model(path("kit"),tiny,pose=pose,extra=refs)


def remote(m,source):
    terminal(m,"rear",mark="inlet")
    b=m.box
    frame(m,.74,1.01,11.83,15.26,15.17,15.54,"d_deep",.91)
    frame(m,1.53,1.63,10.43,14.47,14.47,12.04,"d_jade",.51)
    b(2.49,8.06,10.1,13.51,12.94,11.96,"p_rubber",north="deadlink")
    b(2.37,12.91,9.27,13.63,13.52,11.77,"d_deep")
    frame(m,2.09,2.76,9.98,13.91,7.38,10.81,"d_milk",.41)
    for x in (3.11,6.95,10.79):
        b(x,3.28,9.57,x+2.1,7.19,10.76,"p_iron",north="p_mat")
        b(x+.33,4.14,9.25,x+1.77,6.43,9.82,"p_bakelite",north="p_handle")
    for y in (2.99,11.74):
        for x in (.39,14.17):b(x,y,10.83,x+1.44,y+2.1,15.78,"p_steel",north="p_stud")
    model(HOME/"standard_remote_body.json",m.parts["body"])
    live,refs=static(m,"live",source)
    model(HOME/"standard_remote_kit.json",move(m.parts["body"]+live,dz=-5),pose=display("remote"),extra=refs)


def install(Press,source):
    for kind in ("hatch","lock","shutter"):
        door(Press("standard",kind),source)
    remote(Press("standard","remote"),source)
