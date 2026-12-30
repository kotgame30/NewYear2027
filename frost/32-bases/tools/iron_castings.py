"""Adapt the original calibrated instruments to the polar foundry.
All work is in authoring space, before bake and UV conflict resolution.
In particular, targets, charge counts and tilt pivots are not estimated from
a picture or extracted from the last run's JSON.
"""
from pathlib import Path
import re
from copy import deepcopy
from power_forms import Form
from power_paint import TILES
from iron_alloy import CUSTOM
from iron_enamel import NAMES
from iron_polar import emit, frame, loop, PREFIX
from make_power import move
import night_shop as night
import engineering_shop as machine
import iron_lab as lab
import iron_signals as signals
import iron_optics as optics
from iron_chassis import bezel

NIGHT={"night":PREFIX+"night_marks_standard"}
SHEET={
    "shell":"p_sage","steel":"p_iron","edge":"p_steel","rubber":"p_rubber",
    "pale":"p_cream","accent":"p_brass","copper":"p_pipe","knob":"p_red",
    "pad":"p_ink","shadow":"p_shadow","seal":"p_bakelite","dim":"p_oil",
    "vents":"p_grill","cool":"p_vent","mesh":"p_mesh","rib":"p_rib",
    "hatch":"p_bare","back":"p_guard","pin":"p_bolt","tread":"p_tread",
    "side":"p_panel","tag":"p_label","grille":"p_dust","clip":"p_stud",
    "stitch":"p_panel","bevel":"p_wheel","fly":"s_fly","latch":"p_lock",
}
MARK={
    "rifle":"p_oil","brass":"p_brass","olive":"p_olive","ivory":"p_cream",
    "bolt":"p_bolt","expedition":"p_label","bearing":"s_bearing","tooth":"p_jaws",
    "range_strip":"p_seam","heat_sink":"p_fins","crest":"p_label","cold_edge":"p_ice",
    "pressed_north":"p_panel","inner_skin":"p_bare",
}
SECURITY=("lens","periscope","viewer","patrol","dispatch","watch","geophone","beam","sentry","trip","sequencer","snare")
# Per-department castings, applied to this line's own models only. Preserve
# calibrated lamps, the warning faces and every sensor's masking silhouette.
WORKS={
    "viewer":("d_jade","d_deep"),"patrol":("d_slate","d_navy"),
    "dispatch":("d_slate","d_navy"),"sequencer":("d_jade","d_deep"),
    "lens":("d_khaki","d_moss"),"periscope":("d_khaki","d_moss"),
    "watch":("d_khaki","d_moss"),"geophone":("d_khaki","d_moss"),
    "trip":("d_khaki","d_moss"),"beam":("d_khaki","d_moss"),
    "bell":("d_milk","d_oxide"),"horn":("d_milk","d_oxide"),
    "notices":("d_milk","d_jade"),"moth":("d_jade","d_moss"),
    "escape":("d_oxide","p_iron"),"last_seal":("d_oxide","p_iron"),
    "diffuser":("d_milk","d_slate"),"sluice":("d_slate","d_navy"),
    "cistern":("d_milk","d_navy"),"booster":("d_jade","d_deep"),
    "sentry":("d_slate","d_navy"),
    "lancer":("d_khaki","d_moss"),"dummy":("d_khaki","d_moss"),
    "ratchet":("d_moss","p_iron"),"squall":("d_slate","d_navy"),
    "duct":("d_slate","d_navy"),"grille":("d_milk","d_navy"),
    "damper":("d_slate","d_navy"),"blower":("d_jade","d_deep"),
}
BUTTONS=re.findall(r"^        bind\(([A-Z_]+),([\d.,]+)\);$",
    (Path(__file__).resolve().parents[1]/"src/frostbases/ControlFace.java").read_text(encoding="utf-8"),re.M)
BUTTONS={key.lower():tuple(map(float,args.split(","))) for key,args in BUTTONS}


def tile(face):
    a,b,c,d=face["uv"]
    return int((a+c)/4)+8*int((b+d)/4)


def replace(face,i,name):
    sheet,j=CUSTOM[name]
    du,dv=2*(j%8-i%8),2*(j//8-i//8)
    face["texture"]="#"+sheet
    face["uv"]=[round(v+w,5) for v,w in zip(face["uv"],(du,dv,du,dv))]


def enamel(m):
    """Reuse the original calibrated UV rectangle on a new painted island.
    Existing lens art, danger pictograms and the common contact colours survive."""
    skin=SHEET.copy()
    if m.kind in SECURITY:skin.update(shell="p_oil",steel="p_iron",edge="p_sage")
    elif m.kind in ("diffuser","sluice","cistern"):
        skin.update(shell="p_cream",edge="p_sage",dial="s_reserve" if m.kind=="cistern" else "s_valve")
        if m.kind=="sluice":skin.update(hot="p_bakelite")
    elif m.kind=="booster":skin.update(shell="p_sage",accent="p_steel")
    elif m.kind=="last_seal":skin.update(shell="p_oil",edge="p_sage")
    elif m.kind=="bell":skin.update(copper="p_brass")
    elif m.kind in ("squall","ratchet","lancer","dummy"):skin.update(shell="p_oil",edge="p_steel")
    chassis={8:"p_label"}
    marks=MARK.copy()
    finish={}
    if m.kind in WORKS:
        body,edge=WORKS[m.kind]
        skin.update(shell=body,side=body,dim=edge,back=edge,hatch=body)
        marks.update(rifle=edge,olive=body,pressed_north=body,inner_skin=edge)
        if m.kind in ("duct","grille","damper","blower"):
            marks.update(pressed_north="s_aircase" if m.kind=="grille" else
                         "d_jade" if m.kind=="blower" else "s_airduct",needle_dial="s_handleplate")
        chassis.update({0:body,1:edge,2:edge,3:body,4:body})
        finish={CUSTOM[x][1]:y for x,y in (
            ("p_panel",body),("p_bare",body),("p_sage",body),("p_oil",edge))}
    for key,parts in m.parts.items():
        for p in parts:
            for face in p["faces"].values():
                name=face["texture"]
                index=tile(face)
                if name=="#skin":dest=skin.get(TILES[index])
                elif name=="#print":dest=marks.get(NAMES[index])
                elif name=="#chassis":dest=chassis.get(index)
                elif name=="#porcelain":dest=finish.get(index)
                elif name=="#night" and index==9:
                    dest={"watch":"d_eyelet","horn":"d_anchor","bell":"d_anchor",
                          "lens":"d_screw","periscope":"d_screw","geophone":"d_eyelet",
                          "notices":"p_mat","dispatch":"d_rivet"}.get(m.kind,"p_label")
                else:dest=None
                # The grounded mounting plates are single stampings. Do not
                # carry a full-width cooling grille behind each small sensor.
                if key in ("body","mount_plate") and p["from"][2]==14.55 and dest=="p_rib":
                    dest={"lens":"d_moss","periscope":"d_moss","geophone":"d_moss",
                          "dispatch":"d_navy","horn":"p_iron","watch":"d_moss"}.get(m.kind,dest)
                if dest:replace(face,index,dest)


def calibrated(m):
    """The original pneumatic connections and electrical contacts come from
    the exact same shop drawings as the other two manufacturers."""
    k=m.kind
    raw=Form("standard",k)
    build={"cistern":machine.cistern,"booster":machine.booster,"sluice":machine.headgate}.get(k)
    if build:build(raw)
    else:night.fittings(raw,list(night.REC).index(k))
    m.parts={}
    for key,parts in raw.parts.items():
        for p in parts:
            if key=="body":
                # The rubber escutcheon is also the conduit back to the
                # mounting rail. Its contact point stays in the old plane.
                a=p["from"]
                depth={"bell":11.42,"moth":12.31,"horn":11.34,"patrol":1.65,
                       "geophone":11.58,"watch":10.44}
                if k in depth and abs(a[2]-(11.41 if k=="moth" else BUTTONS[k][2]+.02))<.001:
                    p["to"][2]=depth[k]
                if k=="diffuser" and a[2]==4.43:p["to"][2]=4.94
                f=p["faces"].get("north")
                if f and f["texture"]=="#print" and tile(f)==9:
                    if a[2]==14.01:p["to"][2]=14.74
                    if a[2]==12.31:p["to"][2]=13.17
            for face in p["faces"].values():
                if face["texture"]=="#print":face["texture"]="#night"
        m.parts[key]=parts
    m.part("body")
    if k in BUTTONS:
        # Keep the whole two-position press cap, including its selected depth,
        # on the exact projected position from ControlFace.bind.
        x,y,z,w,h=BUTTONS[k]
        x=16-x-w
        for key,lit in (("dark",0),("off",0),("low",13),("live",14)):
            part="sign_"+key
            m.parts[part]=[]
            b=m.part(part).box
            d=z-(.89 if key=="off" else .55)
            b(x-.38,y-.28,z-.31,x+w+.38,y+h+.28,z+.13,"p_rubber")
            b(x-.19,y-.14,d+.07,x+w+.19,y+h+.14,z-.19,"p_tin")
            b(x,y,d,x+w,y+h,d+.12,"p_ink",north=key,bright=lit)
            for dx in (x-.52,x+w+.28):
                b(dx,y-.14,z-.46,dx+.22,y+h+.14,z-.11,"p_oil",north="p_stud")
            b(x+w*.16,y-.29,z-.32,x+w*.84,y-.17,z-.05,"p_cream",bright=3)
        m.part("body")


def camera(m):
    plates=[]
    for p in m.parts["body"]:
        lo,hi=p["from"],p["to"]
        if lo[2]>=13.6 and not (lo[0]>=5 and hi[0]<=11 and lo[1]<2 and hi[1]<6):plates.append(p)
    m.parts["body"]=[q for q in m.parts["body"] if q not in plates]
    m.parts["mount_plate"]=plates
    b=m.part("mount_wall").box
    b(4.5,1.05,14.55,11.5,5.25,16,"p_oil",north="p_sage")
    for x in (4.8,10.05):
        b(x,1.4,14.18,x+1.15,5,14.68,"p_steel",north="p_guard")
        b(x+.15,3.8,14,x+.95,4.7,14.19,"p_iron",north="p_slot")
    m.part("mount_floor")
    b(4.3,0,6.8,11.7,.76,14.5,"p_iron",up="p_bare")
    b(6.6,.76,8.2,9.42,2.35,13.7,"p_oil")
    for x in (4.65,10.35):b(x,.76,7.15,x+1,1.08,8.15,"p_steel",up="p_bolt")
    m.part("mount_ceiling")
    # The rear corner of the hood reaches z=13.21 near 39 degrees of pan.
    b(4.6,15.32,10.6,11.4,16,15.77,"p_oil",down="p_panel")
    b(6.65,3.55,13.54,9.35,15.32,15.61,"p_iron",north="p_sage")
    for y in (5.1,10.6):b(6.25,y,13.35,9.75,y+.8,15.85,"p_steel",north="p_bolt")
    optics.camera(m)
    # At full downward tilt the upper corners sweep furthest forward.
    # Recess the fixed rain lip and step the rotating roof back from its
    # narrower visor. Both retain the same lens centre and wiper plane.
    turning=m.kind=="periscope"
    for q in m.parts["body"]:
        if q["from"][1:]==[2.88,6.49]:q["to"][1]=4.14
    lens={(1.97,2.57):(2.73,3.16),(2.46,3.05):(3.01,3.43),(2.87,4.57):(3.25,4.57)}
    for q in m.parts["act"]:
        if q["from"]==[3.84,12.32,.93]:q["from"][2]=1.57
        if turning and q["from"]==[3.82,12.33,1.69]:q["from"][2]=3.39
        # Recess the glass in two retaining rings. At -36 degrees the
        # spindle and blade clip must both clear the power key (y=4.21).
        span=q["from"][2],q["to"][2]
        if span in lens:q["from"][2],q["to"][2]=lens[span]
    # A captive flexible boot meets a real clamp rather than ending in air.
    m.part("body")
    b(6.66,3.08,8.66,9.34,4.93,10.87,"p_iron",north="p_bore")
    b(7.21,3.44,10.13,8.79,4.24,14.65,"p_rubber")
    for z in (10.13,12.88):b(7.12,3.29,z,8.88,4.41,z+.58,"p_ceramic")
    m.part("act")
    # Axis trunnions, rolled visor, rain lip and parked wiper motor.
    for x in (3.81,11.44):
        b(x,8.21,5.21,x+.75,10.46,7.66,"p_steel",west="p_bolt",east="p_bolt")
        b(x+.11,7.23,7.83,x+.68,11.22,8.41,"p_iron")
    if turning:
        b(4.42,12.04,2.52,11.58,12.96,4.82,"d_khaki",down="p_ink")
        b(5.17,12.05,1.96,10.83,12.81,3.54,"d_moss",down="p_ink")
        b(5.79,12.01,1.28,10.21,12.29,2.42,"p_iron")
    else:
        b(4.18,12.04,1.29,11.82,12.87,4.82,"d_khaki",down="p_ink")
        b(4.77,12.01,1.11,11.23,12.38,1.83,"p_iron")
    for x in (4.11,11.42):
        b(x,7.23,2.71,x+.47,12.06,5.49,"d_moss")
        b(x+.06,7.54,2.56,x+.41,11.82,3.66,"d_khaki")
    b(7.27,5.96,3.01,8.73,6.98,3.85,"p_oil")
    b(7.61,6.19,2.59,8.39,6.79,3.38,"p_iron",north="p_stud")
    b(7.72,6.30,2.26,8.28,6.68,2.92,"p_steel",north="p_slot")
    if m.kind=="periscope":
        b(5.18,13.99,5.31,7.21,14.5,6.12,"p_steel",up="p_stud")
    m.part("nii_wiper")
    # Keep even the blade clip ahead of the glass at z=2.73.
    b(4.99,6.38,2.35,8,6.6,2.55,"p_tin")
    b(4.64,6.59,2.42,7.06,6.94,2.67,"p_rubber")
    b(5.74,6.27,2.30,6.18,6.85,2.69,"p_steel")


def observation(m):
    k=m.kind
    if k in ("lens","periscope"):
        camera(m)
        return ["mount_plate","mount_wall","nii_wiper"]
    if k=="dispatch":optics.transmitter(m)
    else:optics.monitor(m)
    bezel(m)
    b=m.part("body").box
    if k=="viewer":
        # Hood on three sides, an open lower edge for the photograph tray,
        # and a separate, stepped channel knob on the existing moving shaft.
        m.parts["body"][:]=[p for p in m.parts["body"] if p["from"][2]!=1.15 or
                           p["faces"].get("north",{}).get("texture")!="#night"]
        b(2.22,5.24,1.15,13.79,13.27,1.64,"p_iron",north="s_glass")
        m.part("nii_scope")
        b(2.26,5.28,1.09,13.75,13.23,1.17,"p_ink",north="s_scope",bright=9,
          up=None,down=None,west=None,east=None,south=None)
        m.part("body")
        frame(m,1.15,13.57,.51,14.85,15.46,4.29,"d_milk",.37)
        b(1.43,13.49,.46,14.57,13.93,4.14,"d_deep",down="p_shadow")
        b(4.78,13.98,.44,11.22,15.41,1.21,"d_milk",north="d_monitor")
        for x in (1.43,13.91):
            b(x,5.19,.77,x+.66,13.89,3.74,"d_mint")
            for y in (5.47,12.41):b(x+.05,y,.62,x+.57,y+.64,1.53,"p_steel",north="p_stud")
        for x in (.46,14.69):
            frame(m,x,4.42,3.51,x+.85,13.79,12.31,"d_jade",.29)
            b(x-.06,6.21,5.11,x+.91,12.68,11.51,"d_jade",east="d_intake",west="d_intake")
        b(3.21,2.39,1.41,6.16,4.49,2.65,"d_milk")
        m.part("act")
        m.disc(4.65,3.67,1.21,.51,1.49,"s_knob","p_iron",steps=7)
        b(4.43,3.81,.37,4.87,4.63,.81,"p_tin")
        m.part("body")
        b(11.42,13.72,6.21,13.74,15.11,11.86,"d_jade",up="p_vent")
        b(2.46,13.91,6.73,10.69,15.07,11.31,"d_jade",up="d_intake")
        return ["nii_scope"]
    elif k=="patrol":
        b(2.53,13.48,4.51,11.04,14.78,12.04,"d_slate",up="p_dust")
        frame(m,5.46,13.64,1.17,14.42,15.67,5.18,"d_navy",.49)
        b(6.69,13.8,1.04,13.3,15.46,2.04,"d_khaki",north="d_post")
        for y in (5.57,11.37):
            b(1.14,y,2.19,4.09,y+.48,4.78,"p_steel")
    else:
        for x in (2.31,11.83):b(x,1.67,9.83,x+1.88,4.13,12.78,"p_steel",north="p_label")
        frame(m,3.07,9.48,8.87,12.93,11.17,11.63,"d_slate",.31)
        b(5.23,9.51,8.75,10.77,11.08,9.66,"d_slate",north="d_radio")
    return []


def alarm(m):
    k=m.kind
    if k=="bell":
        # The lower edge of the bell is y=4.77. At ten degrees a point
        # (9.47,4.017) reaches 4.77 on the orbit about (5,2.54).
        m.parts["act"][2:4]=move(m.parts["act"][2:4],dy=-.394)
        for p in m.parts["body"]:
            f=p["faces"].get("north")
            if p["from"][2]==8 and f and f["texture"]=="#skin" and TILES[tile(f)]=="copper":
                replace(f,tile(f),"s_gong")
        b=m.part("body").box
        for x in (4.61,10.19):
            b(x-.34,11.95,13.66,x+1.54,14.37,15.78,"p_sage",north="p_guard")
            b(x+.13,13.17,13.48,x+1.06,14.07,13.79,"p_steel",north="p_stud")
        b(6.19,1.46,10.88,9.71,2.04,12.61,"d_oxide")
        m.disc(8,9.83,1.28,7.04,7.67,"s_bearing","p_iron",steps=7)
        return
    if k=="horn":
        b=m.part("body").box
        # Narrow throat, open stepped bell and a forward rolled rim.
        # Only the diaphragm moves. The pressure plunger is below the skirt.
        m.parts["body"][:]=[p for p in m.parts["body"] if p["from"][2]>10 or p["to"][1]<5]
        # Leave a direct line from normal eye height to the full contact
        # rectangle, including its upper lip, a block and a half away.
        cy=10.89
        m.disc(8,cy,2.16,9.63,13.42,"p_shadow","p_iron",steps=7,back="p_fins")
        for i in range(4):
            z=8.91-i*1.27
            r=2.58+i*.72
            loop(m,8,cy,r,.91,z,z+1.76,("p_iron","p_steel","d_rim","d_milk")[i],steps=9)
        loop(m,8,cy,4.93,.61,4.91,5.88,"d_red",steps=15)
        m.parts["act"]=[]
        m.part("act")
        m.disc(8,cy,1.79,8.55,9.77,"p_grill","p_ink",steps=9)
        m.disc(8,cy,1.07,7.85,8.96,"s_bearing","p_iron",steps=7)
        m.part("body")
        for x in (2.51,11.72):
            b(x,8.41,6.83,x+1.77,12.47,10.89,"p_iron",north="p_guard")
            b(x+.19,10.14,6.49,x+1.53,11.51,7.59,"p_steel",north="p_bolt")
            b(x+.17,8.51,10.62,x+1.47,12.31,14.68,"p_sage")
        return
    if k=="geophone":
        # Visible suspended mass. The pair of springs run from the exposed
        # upper crossmember down to the narrow moving axle.
        b=m.part("body").box
        b(4.03,11.76,9.58,11.97,12.38,12.64,"d_moss")
        frame(m,3.61,12.29,9.29,12.39,13.47,13.77,"d_khaki",.37)
        for x in (4.13,11.23):
            b(x,7.72,9.76,x+.64,12.32,10.42,"p_tin")
            for j in range(4):
                y=9.91+.48*j
                b(x-.21,y,9.54,x+.86,y+.25,10.37,"p_brass",angle=22.5)
        m.part("act")
        b(4.1,7.47,9.39,11.9,8.39,10.64,"p_tin")
        frame(m,6.26,6.47,8.74,9.74,9.51,10.46,"p_iron",.36,"p_bakelite")
        m.disc(8,8,1,8.61,9.28,"p_bolt","p_steel",steps=5)
        return
    getattr(signals,k)(m)
    b=m.part("body").box
    if k=="trip":
        for x in (5.34,9.67):b(x,7.33,10.91,x+1.06,8.62,12.3,"p_ceramic",north="p_insulator")
        m.part("act")
        b(6.54,7.34,9.84,9.46,8.64,10.71,"p_bakelite",north="p_pad")
    elif k=="beam":
        for x in (5.21,10.26):b(x,7.28,9.49,x+.53,8.69,10.47,"p_iron",north="p_slot")
    elif k=="watch":
        frame(m,2.94,13.73,7.31,13.06,14.81,11.09,"d_khaki",.38)
        b(3.41,13.64,7.14,12.59,13.99,9.71,"d_moss",down="p_ink")
    elif k=="sequencer":
        b(13.71,6.01,5.09,14.86,11.67,10.86,"p_bakelite",east="p_rib")
        b(3.65,10.64,3.42,12.35,12.77,3.71,"d_milk")
        b(5.31,10.75,3.31,10.69,12.66,3.52,"d_milk",north="d_step")
    elif k=="moth":
        b(6.54,10.48,11.93,9.46,11.37,14.86,"p_sage",up="p_stud")
    elif k=="notices":
        for x in (.47,14.44):
            b(x,1.42,13.12,x+1.09,14.62,15.87,"p_oil",north="p_steel")
        # A bent sheet spring holds the board in the top rail.
        b(6.56,13.26,12.17,9.44,14.65,13.48,"p_steel")
        for x in (6.59,8.77):b(x,12.87,11.91,x+.64,14.89,12.63,"p_tin",north="p_slot")
        b(6.41,12.16,11.72,9.59,12.82,13.18,"p_bakelite")
    elif k=="escape":
        # Stop just below the lower edge of the live/off window.
        for shoe in m.parts["body"]:
            if shoe["from"]==[3.88,11.98,5.83]:shoe["to"][1]=12.59
        b(6.08,12.52,7.49,13.89,14.43,8.38,"d_oxide",north="d_danger")
        for x in (.42,13.89):
            b(x,3.14,2.09,x+1.69,12.3,5.74,"d_oxide")
            b(x+.22,5.11,1.94,x+1.47,10,2.73,"d_milk")
            for y in (3.35,10.38):b(x+.13,y,1.87,x+1.51,y+1.37,2.33,"p_steel",north="p_stud")
            for y in (3.56,10.61):
                b(x+.18,y,5.48,x+1.48,y+.95,8.77,"p_sage",up="p_bare")
                b(x+.11,y-.09,7.77,x+1.57,y+1.05,8.37,"p_steel")
        b(6.11,4.27,7.24,9.89,8.06,7.69,"p_iron",north="s_arrow")
        m.part("act")
        b(6.92,6.94,1.08,9.08,9.06,1.34,"p_red",north="s_alarm")
    elif k=="snare":
        # The shallow profile and thread colour are deliberately unchanged.
        for x in (1.08,13.44):b(x,.22,6.46,x+1.52,1.03,9.52,"p_iron",up="p_bolt")


def install(Press):
    for k in ("lens","periscope","viewer","patrol","dispatch","horn","geophone","bell","trip","beam",
              "watch","moth","sequencer","notices","escape","snare"):
        m=Press("standard",k)
        calibrated(m)
        show=["act","sign_live"]
        if k in ("lens","periscope","viewer","patrol","dispatch"):show+=observation(m)
        else:alarm(m)
        enamel(m)
        emit(m,show,extra=NIGHT)
