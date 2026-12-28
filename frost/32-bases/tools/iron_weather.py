"""Wind and solar, rebuilt from the control foot to the weatherproof cap.
The two-storey mast and rotated assembly have their original world origins.
"""
from power_forms import Form
from field_panels import rocker
from make_power import move, display
from iron_plant import join, terminal
from iron_polar import pilot, frame, emit, model, POWER, ROOT
from iron_castings import enamel, tile, replace
from iron_roof import mast, impeller, compressed


def footing(m):
    # A keyed switch is common to the removable power supplies. Its marks
    # and the throw of its contact follow the same projected positions.
    panel=Form("standard",m.kind)
    rocker(panel)
    join(m,panel)
    terminal(m,"rear","down","left","right",mark="outlet")
    b=m.part("body").box
    for x in (1.19,11.38):
        b(x,0,1.08,x+3.43,1.47,14.92,"p_rubber",north="p_feet")
        b(x+.06,1.29,1.29,x+3.37,2.13,14.71,"p_iron")
        for z in (1.11,13.07):
            b(x+.86,1.84,z,x+2.57,2.46,z+1.79,"p_sage",up="p_bolt")
    b(1.43,.56,1.94,14.57,3.54,14.32,"p_iron",south="p_fins")
    for x in (1.87,11.74):
        b(x,2.52,12.31,x+2.39,7.63,14.74,"p_steel",south="p_guard")
        b(x+.55,4.27,14.36,x+1.84,5.56,14.92,"p_iron",south="p_stud")


def panel(m):
    footing(m)
    b=m.part("body").box
    frame(m,2.16,2.19,2.21,13.84,7.34,13.94,"d_slate",.78)
    b(1.64,6.81,2.43,14.36,7.52,13.64,"d_navy",up="d_cooling")
    for x in (2.18,10.22):
        b(x,2.61,1.78,x+3.6,6.48,3.32,"d_milk",north="p_fins")
    pilot(m,8,4.85,1.66,1.3)
    # A genuine horizontal axle with two cheek bearings. The rear outlet
    # is below the descending corner even at the full eleven-degree tilt.
    b(5.65,7.39,6.59,10.35,11.61,9.41,"p_iron",north="p_dust")
    for x in (3.54,10.96):
        b(x,7.33,6.57,x+1.47,11.77,9.43,"d_milk")
        b(x-.31,8.03,6.21,x+1.78,8.87,9.73,"p_steel",north="p_stud")
        b(x-.18,10.61,6.69,x+1.65,11.76,9.31,"p_brass",north="p_bolt")
    b(2.69,11.33,7.28,13.31,12.09,8.72,"p_steel",west="p_bolt",east="p_bolt")
    m.part("act")
    # Four uninterrupted laminated sheets with thin rolled lips. Independent
    # metal trims at the centre intersect below the glass, never above it.
    b(.13,11.97,.13,15.87,12.36,15.87,"d_navy",down="d_milk")
    for x in (.45,8.17):
        for z in (.45,8.17):
            b(x,12.31,z,x+7.38,12.73,z+7.38,"p_steel",up="s_pv")
    for z in (.05,7.84,15.51):
        b(.31,11.94,z,15.69,12.86,z+(.32 if z==7.84 else .44),"d_rim")
    for x in (.05,7.84,15.51):
        b(x,11.91,.04,x+(.32 if x==7.84 else .44),12.83,15.96,"p_steel",up="p_bare")
    for x in (.12,14.83):
        for z in (.12,14.83):b(x,12.19,z,x+1.05,12.91,z+1.05,"p_oil",up="p_bolt")
    # Junction box on the moving back sheet. The two flexible runs from the
    # corners enter through porcelain glands. No exposed copper on the glass.
    b(5.17,10.19,3.23,10.83,12.08,6.76,"d_slate")
    b(5.42,10.03,3.47,10.59,10.42,6.54,"p_iron",down="p_guard")
    for x in (4.72,10.46):
        b(x,10.68,4.11,x+.82,11.67,5.21,"p_cream")
    for x in (3.33,12.07):
        b(x,11.43,3.96,x+.59,12.17,14.71,"p_rubber")
        b(min(x,10.61),11.31,4.34,max(5.39,x+.59),11.94,4.97,"p_rubber")
        for z in (5.71,10.43,13.56):b(x-.17,11.31,z,x+.76,12.16,z+.47,"p_sage")
    enamel(m)
    emit(m,["act","mark_on","sign_live"],preview=move(m.parts["rocker"],dx=-.856))


def mill(m):
    m.h=32
    footing(m)
    b=m.part("body").box
    frame(m,1.64,2.24,2.13,14.36,13.14,14.13,"d_navy",1.01)
    b(2.86,12.96,2.23,13.14,15.17,13.46,"d_slate",north="p_fins")
    b(9.71,5.59,1.13,13.31,10.28,2.49,"p_steel",north="d_cooling")
    pilot(m,8,8,1.27,1.32)
    b(5.58,3.07,1.76,10.42,5.51,2.49,"p_iron",north="p_bare")
    b(7.46,3.76,1.47,8.54,4.84,1.92,"p_steel",north="p_slot")
    b(3.21,11.94,13.03,12.79,14.64,14.76,"p_cream",south="p_guard")
    m.collar(8,8,5.23,14.81,15.71,"p_steel","p_rib",9)
    b(6.11,14.96,6.11,9.89,32,9.89,"d_milk")
    for y in (17.64,24.36):
        b(5.97,y,5.97,10.03,y+2.86,10.03,"d_red")
    for y in (16.06,22.43,29.24):
        b(4.05,y,5.83,11.95,y+1.28,10.31,"d_navy",east="p_bolt",west="p_bolt")
    mast(m)
    # Four real ladder brackets bridge the join at the second-storey datum.
    for x in (4.19,10.66):
        for z in (5.34,9.31):b(x,0,z,x+1.15,1.97,z+1.41,"p_steel",north="p_bolt")
        b(x+.11,1.61,9.43,x+1.04,3.54,10.56,"p_sage")
    b(4.41,2.77,9.12,11.59,3.31,10.33,"p_steel",south="p_bare")
    b(5.99,0,5.99,10.01,17.92,10.01,"d_milk")
    for y in (3.47,9.34):b(5.88,y,5.88,10.12,y+2.46,10.12,"d_red")
    for y in (2.17,7.84,13.51):
        b(4.73,y,5.03,11.27,y+.94,10.97,"d_navy",east="p_bolt",west="p_bolt")
    # A serviceable gearbox below the sweep. The rear spine and a two-tone
    # weather vane are stationary. They never share the rotor's scaling.
    frame(m,3.41,12.23,4.13,12.59,17.78,12.31,"d_navy",1.19,"p_grill",rear="d_slate")
    b(5.18,12.39,3.41,10.82,17.13,5.36,"d_slate",north="s_frame")
    for x in (3.03,10.23):
        b(x,13.16,5.43,x+2.74,16.91,10.62,"p_steel",west="s_bearing",east="s_bearing")
        b(x-.28,14.23,7.16,x+3.02,15.86,8.79,"p_iron",west="p_bolt",east="p_bolt")
    b(7.21,17.69,7.21,8.79,18.79,8.79,"p_iron")
    b(6.81,9.01,9.07,9.19,12.66,13.27,"p_steel",east="p_bolt",west="p_bolt")
    b(7.46,10.42,11.42,8.54,11.62,15.97,"p_iron")
    m.part("tail_stock")
    b(7.51,10.53,1.61,8.49,11.51,12.47,"p_iron")
    # Red-white-red bands widen towards the trailing edge. Clear sight
    # of the fin is especially useful from ground level and below the rim.
    for i,ink in enumerate(("d_red","d_milk","d_red")):
        z=4.01+2.69*i
        b(7.56,9.16-.93*i,z,8.44,12.91+.93*i,z+2.69,ink)
        for y in (9.17-.93*i,12.62+.93*i):
            b(7.43,y,z,8.57,y+.33,z+2.73,"p_oil")
    b(7.4,9.69,4.71,8.6,12.39,11.79,"d_oxide",east="d_wind",west="d_wind")
    b(7.38,6.97,11.97,8.62,15.08,12.54,"p_steel",south="p_guard")
    m.parts["nii_vane"]=move(m.parts.pop("tail_stock"),dz=11.11)
    impeller(m)
    # One common shaft carries all four profiled cups. Contrasting end caps
    # make the direction and the actual changing speed legible at distance.
    for side in m.parts["act"]:
        for face in side["faces"].values():
            if face["texture"]=="#chassis" and tile(face)==11:replace(face,11,"s_wind")
    enamel(m)
    path=lambda key:POWER/("standard_wind_"+key+".json")
    for key,pieces in m.parts.items():
        if key=="nii_vane":model(ROOT/"theatre"/"nii_vane.json",pieces)
        else:model(path(key),pieces)
    kit=[]
    for key in ("body","tower","act","rocker","mark_on","sign_live"):
        pieces=m.parts[key]
        if key=="rocker":pieces=move(pieces,dx=-.856)
        kit+=compressed(pieces,key if key in ("tower","act") else "body")
    kit+=compressed(m.parts["nii_vane"],"tower")
    view=display("wind")
    view["gui"]["rotation"]=[16,212,0]
    model(path("kit"),kit,pose=view)


def install(Press):
    panel(Press("standard","solar"))
    mill(Press("standard","wind"))
