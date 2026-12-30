"""Coal-fed engines and removable power supplies for the polar station."""
from make_power import move
from power_forms import Form
from field_panels import engine_controls, fuel_chute
from iron_polar import emit, frame, loop, pilot, POWER, ROOT, PREFIX
import json


def join(m,old):
    """Keep the original projected lever, briquette and contacts. These are
    placed in front-view space in the panel generator, opposite to our castings."""
    for key,pieces in old.parts.items():
        for box in pieces:
            for face in box["faces"].values():
                if face["texture"]=="#print":face["texture"]="#label"
        m.parts.setdefault(key,[]).extend(pieces)


def engine(m,source=None):
    turbo=m.kind=="turbo"
    m.w=32
    b=m.box
    casting="d_navy" if turbo else "d_deep"
    lacquer="d_slate" if turbo else "d_jade"
    panel=Form("standard","generator")
    panel.ports()
    panel.kind=m.kind
    engine_controls(panel)
    fuel_chute(panel)
    join(m,panel)
    # The base is static. Two skids, four isolation feet, welded front rail.
    for x in (2.03,24.49):
        for z in (1.66,10.38):
            b(x-.34,0,z,x+5.88,.84,z+4.11,"p_rubber",north="p_feet")
        b(x,.76,1.61,x+5.55,2.38,14.53,casting)
        b(x-.32,.58,1.43,x+5.87,1.13,14.79,casting)
        for a in (x+.61,x+3.99):
            for z in (1.39,14.26):
                b(a,1.07,z,a+1.01,2.08,z+.58,"p_steel",north="p_bolt",south="p_bolt")
        for a in (x+.53,x+3.77):
            b(a,2.04,3.54,a+1.38,3.87,12.41,"p_rubber",north="p_grommet",south="p_grommet")
    b(1.09,2.28,1.46,30.73,3.24,14.73,"p_iron")
    for z in (1.24,14.43):
        b(.97,2.38,z,30.97,2.88,z+.59,lacquer)
    b(8.13,3.14,4.52,25.58,4.64,12.92,"p_oil")
    # Stator. Ceramic socket faces stay precisely at x=32, z=16.
    frame(m,19.22,3.21,2.31,29.88,13.49 if turbo else 12.79,13.87,casting,.84)
    frame(m,20.18,3.56,1.37,29.87,10.86,3.07,casting,.67)
    frame(m,20.52,9.98,1.14,29.97,13.43,3.89,"d_milk" if turbo else lacquer,.31)
    b(20.47,12.59,3.11,29.48,13.68,13.23,casting,up="p_bare")
    b(20.94,12.21,4.16,28.19,13.76,12.14,"p_tin",up="p_vent")
    if turbo:
        # A second heat exchanger above the firebox, with two U returns.
        b(20.66,13.54,3.31,29.13,14.01,12.36,"p_rubber",up="p_dust")
        b(20.77,13.34,2.14,29.09,15.46,4.49,casting,north="d_cooling")
        b(20.86,15.33,1.93,29.02,15.95,4.41,lacquer)
        for x in (21.01,22.72,24.43,26.14,27.85):
            b(x,13.76,4.09,x+.75,15.11,12.37,"p_steel",up="p_rib")
        for z in (4.72,10.72):
            b(20.97,14.92,z,28.61,15.68,z+1.12,"d_oxide")
            for x in (20.88,27.61):
                b(x,13.46,z-.1,x+1.12,15.69,z+1.23,"p_brass",north="p_stud")
    else:
        b(20.84,13.44,4.22,28.69,13.82,12.32,"p_oil",up="p_grill")
        m.collar(26.42,9.52,1.66,13.73,14.51,"p_steel","p_bolt")
        b(25.24,14.22,9.14,27.61,14.89,9.91,"p_iron")
    b(29.42,3.88,3.21,30.87,12.12,12.77,casting)
    # The unoccupied end of the winding sits behind a ring of air slots.
    # The contact faces at y=5..11 and the block boundary are left bare.
    for y in (3.68,11.76):b(29.79,y,3.52,31.25,y+.53,12.48,lacquer)
    for z in (3.64,11.65):b(29.69,4.02,z,31.36,11.92,z+.74,lacquer,east="p_rib")
    for x in (20.36,28.54):
        b(x,3.17,13.26,x+.73,13.42,14.81,"p_steel",south="p_rib")
        for y in (4.39,11.02):
            b(x-.23,y,13.68,x+.89,y+1.14,15.11,"p_iron",south="p_bolt")
    # Narrow band of enameled pipe clips and the charging mouth.
    for x in (21.16,27.87):
        b(x,4.49,1.11,x+.82,10.41,1.91,"p_brass")
        b(x-.13,8.29,.94,x+.96,9.03,2.23,"p_iron")
    b(22.09,3.39,1.18,27.67,4.98,2.43,"p_steel",north="p_vent")
    b(24.34,10.26,1.06,29.59,13.12,2.08,"d_milk" if turbo else lacquer,north="d_forced" if turbo else "d_coal")
    pilot(m,22.49,11.67,.85,1.12)
    for x in (20.36,28.67):
        b(x,4.52,.83,x+.79,9.98,2.09,lacquer)
        b(x-.05,4.81,.68,x+.84,9.63,1.11,casting,north="p_rib")
    b(21.54,4.79,.58,28.12,5.08,1.61,casting)
    b(28.68,5.34,13.24,30.03,10.77,14.28,casting,south="p_vent")
    b(21.56,11.46,13.75,28.14,13.15,14.38,casting,south="p_vent" if turbo else "d_motor")
    # Load gauge with a physical pointer at a shared true zero. Turbo receives
    # a separate higher instrument post and a pencilled calibration mark.
    gx,gy=(17.53,12.24) if turbo else (17.68,11.13)
    b(15.27,5.35,2.52,19.77,gy+1.09,8.73,"p_iron")
    if turbo:
        frame(m,14.41,8.89,1.82,20.65,15.77,6.99,"d_milk",.52)
        b(15.53,15.13,2.76,19.53,15.94,6.07,casting,up="p_vent")
        b(14.86,7.48,1.95,20.03,9.51,3.21,casting,north="p_grill")
    else:
        m.disc(gx,gy,2.96,1.81,6.79,"d_mint",casting,steps=9,back=casting)
        b(16.34,6.16,1.94,19.39,9.38,4.26,lacquer,north="p_rib")
    m.disc(gx,gy,2.54,1.29,2.36,"s_speed" if turbo else "s_load","p_iron",steps=9)
    if turbo:b(gx-2.71,gy+2.35,.87,gx+2.71,gy+2.95,3.21,casting)
    m.part("nii_turbo_dial" if turbo else "nii_load")
    b(gx-.115,gy-.41,1.12,gx+.115,gy+1.97,1.25,"p_ink")
    b(gx-.115,gy+1.59,1.07,gx+.115,gy+2,1.15,"p_red")
    b(gx-.38,gy-.38,.97,gx+.38,gy+.38,1.36,"p_iron",north="p_bolt")
    m.part("body")
    # A full-depth rear radiator. Black cavities stay behind real, spaced fins.
    X,Y=(15.4,14.42) if turbo else (11.98,12.72)
    b(1.22,3.33,10.97,X,Y,14.63,"p_iron",south="p_fins",west="p_dust")
    b(1.48,3.67,14.44,X-.31,Y-.38,14.89,"p_shadow",south="p_dust")
    for i in range(9 if turbo else 7):
        x=2.03+i*1.46
        b(x,3.8,14.72,x+.47,Y-.48,15.42,casting,south=lacquer)
    for y in (3.4,Y-.62):
        b(1.02,y,10.23,X+.18,y+.82,15.67,lacquer)
    for z in (6.34,8.22,10.06):
        b(.48,4.75,z,2.37,Y-.68,z+.67,"p_steel",west="p_fins")
    b(.36,Y-1.42,5.33,2.88,Y-.47,13.52,lacquer)
    b(.41,5.17,10.99,1.74,Y-1.61,14.52,casting,west="d_turbo_id" if turbo else "d_generator_id")
    # Bridge to the rear terminal cabinet. Ceramic separators on the winding.
    b(11.57,3.89,11.23,19.71,12.15,13.81,"p_oil",south="p_panel")
    for x in (15.68,18.16):
        b(x,4.43,13.59,x+.98,12.92,14.21,"p_pipe")
        for y in (6.54,9.01):
            b(x-.19,y,13.29,x+1.17,y+1.11,14.58,"p_ceramic",south="p_insulator")
    b(15.56,12.11,12.13,19.82,13.32,14.69,"p_iron")
    # On a cold engine a visible elbow connects the exhaust to the sensor heel.
    b(1.12,10.86,3.28,3.96,12.81,7.56,"p_iron",west="p_vent")
    b(1.12,4.99,3.88,3.65,7.83,6.83,"p_oil")
    # Shaft, flywheel and crosshead. Pin radius and conrod length are shared
    # with Draw.linkage. Only the cylinder heads shake, not the bearings.
    b(2.02,3.45,4.41,15.87,11.89,11.82,"p_iron",north="p_guard")
    b(1.97,4.71,3.64,11.46,12.53,5.32,"p_ink",north="p_dust")
    b(10.49,7.87,1.46,15.97,9.33,4.81,"p_shadow",north="p_jaws")
    for y in (7.72,9.21):
        b(10.26,y,1.34,16.12,y+.29,4.39,"p_oil")
    x,y,r,L=7,8.58,2.06,6.10
    m.part("rod")
    b(x+r-.13,y-.32,.64,x+r+L+.1,y+.32,1.04,"p_tin")
    b(x+r+.33,y-.1,.57,x+r+L-.42,y+.1,.66,"p_oil")
    m.disc(x+r,y,.54,.49,1.21,"p_slot","p_iron",steps=5)
    m.disc(x+r+L,y,.42,.53,1.18,"p_bolt","p_iron",steps=5)
    m.part("piston")
    b(x+r+L-.48,y-.56,1.07,x+r+L+.68,y+.56,1.73,"p_steel",north="p_rib")
    m.part("rotor")
    b(x+r-.34,y-.28,1.12,x+r+.32,y+.28,2.71,"p_steel")
    if turbo:
        m.disc(x,y,3.79,1.94,3.59,"s_fly","p_steel",steps=13,back="s_bearing")
        for a in (-45,0,45):
            b(6.76,5.13,1.69,7.24,12.03,2.13,"p_brass",angle=a)
        b(3.69,8.32,1.69,10.31,8.84,2.11,"p_brass")
        loop(m,x,y,3.51,.49,1.53,2.19,"d_red",steps=13)
    else:
        loop(m,x,y,3.85,.81,1.78,3.48,"d_red",steps=13)
        for a in (-45,45):
            b(x-.34,y-3.59,1.91,x+.34,y+3.59,3.11,"d_oxide",angle=a)
        b(x-.36,y-3.65,1.86,x+.36,y+3.66,3.2,"d_oxide")
        b(x-3.62,y-.35,1.84,x+3.67,y+.35,3.21,"d_oxide")
        b(x-.47,y-3.79,1.66,x+.47,y-2.93,3.49,"d_milk")
    m.disc(x,y,1.18,1.38,3.71,"s_bearing","p_iron",steps=7)
    m.part("body")
    # Guard stays still. Its opening shows the crank throw at the end of the rod.
    for x in (2.19,11.46):
        b(x,3.31,1.13,x+.66,7.11,4.85,casting)
        b(x,10.11,1.33,x+.66,13.46,4.85,casting)
    for y in (4.11,12.52):
        b(1.97,y,.23,12.17,y+.52,3.09,lacquer)
        for x in (2.04,11.45):
            b(x,y-.07,.082,x+.64,y+.59,.61,"p_steel",north="p_bolt")
    # Wide windows keep the moving balance mark, pin and full crosshead in
    # view. The turbo gets a heavier straight guard and a full-depth fairing.
    for x in (2.41,4.16,8.86):
        b(x,4.45,.16,x+.19,12.73,.41,"d_rim" if turbo else "p_steel")
    for x in (10.24,11.39):
        for y in (4.47,10.54):
            b(x,y,.16,x+.21,y+2.16,.41,"p_steel")
    for y in (6.33,10.56):
        b(2.13,y,.06,11.78,y+.17,.52,casting)
    if turbo:
        b(1.12,3.63,.88,2.34,13.16,6.17,lacquer,north="p_rib")
        frame(m,.81,12.82,1.03,14.23,15.62,4.44,casting,.59)
        b(2.94,12.89,.96,12.17,15.43,1.84,casting,north="d_booster")
        b(1.12,15.41,1.46,13.87,15.86,4.73,lacquer)
    else:
        for y,Y in ((3.96,5.51),(11.49,13.21)):
            b(1.57,y,.62,3.17,Y,3.18,lacquer)
        b(1.24,5.14,.91,2.57,12.03,4.47,lacquer)
        b(1.64,5.58,.83,2.33,11.49,1.36,casting,north="p_rib")
    # The head and upper pipework form one sprung casting.
    m.part("act")
    b(3.51,10.33,4.94,14.52,12.48,11.96,"p_oil",north="p_dust")
    if turbo:
        for x in (3.68,7.31,10.91):
            b(x,11.74,5.16,x+2.87,15.19,10.82,"p_iron",north="p_fins")
            for h in (12.24,13.03,13.82,14.61):
                b(x-.08,h,4.66,x+2.92,h+.37,11.07,"p_steel")
        b(3.92,15.08,6.02,13.49,15.72,9.66,"d_oxide")
        b(1.03,13.58,5.91,3.54,14.41,11.97,"p_iron")
        b(1.44,11.47,5.88,2.49,14.31,6.93,"p_pipe")
        b(1.49,13.83,5.94,4.23,14.77,6.96,"p_pipe")
    else:
        for x in (4.28,7.69):
            b(x,11.47,5.33,x+2.73,13.71,10.34,"p_steel",north="p_rib")
            b(x-.23,13.39,5.04,x+2.94,14.42,10.62,lacquer,up="p_bolt")
        b(3.28,13.98,7.32,9.73,14.73,8.41,"p_pipe")
        b(2.91,11.17,7.32,3.98,14.73,8.41,"p_pipe")
        # A loose washer creeps across the vibrating tray and reaches the stop.
        b(9.83,11.77,2.82,14.48,13.52,6.14,"p_sage",up="p_bare")
        for x in (9.74,14.27):b(x,13.21,2.72,x+.35,13.91,6.28,"p_iron")
        b(9.84,13.29,2.63,14.5,13.76,3.19,"p_oil")
        b(13.57,13.42,3.64,14.49,14.27,4.68,"p_steel",up="p_bolt")
        m.part("nii_washer")
        for x in (10.45,11.34):b(x,13.48,3.72,x+.28,13.81,4.62,"p_brass")
        for z in (3.56,4.53):b(10.59,13.48,z,11.48,13.81,z+.28,"p_brass")
    m.part("fire")
    b(22.93,4.13,1.16,26.8,4.37,1.37,"p_amber",bright=14)
    # Retain the heat-operated latch, made by counterweight.py. Same stance in
    # the miniature as the existing machine, no new model or game-state keys.
    kit=[]
    refs={}
    for key in ("heel","counter","fob"):
        name=f"standard_{m.kind}_{key}.json"
        data=json.loads(((source or ROOT)/"power"/name).read_bytes())
        for part in data["elements"]:
            for f in part["faces"].values():
                old=f["texture"][1:]
                refs["hold_"+old]=data["textures"][old]
                f["texture"]="#hold_"+old
            kit.append(part)
    show=["starter","flap","rotor","rod","piston","act","sign_live","mark_on",
          "nii_turbo_dial" if turbo else "nii_load"]
    if not turbo:show.append("nii_washer")
    emit(m,show,preview=kit,extra=refs)


def terminal(m,*sides,mark="both"):
    """Grommet, socket and the original coloured port symbol. Every wide
    cabinet connects on its root half. x grows to the observer's left."""
    b=m.part("body").box
    w=m.w
    for side in sides:
        if side=="rear":
            b(w-11.54,4.46,12.88,w-4.46,11.54,15.48,"p_iron",south="p_panel")
            b(w-11.22,4.78,15.36,w-4.78,11.22,15.82,"p_rubber")
            b(w-11,5,15.79,w-5,11,16,"p_shadow",south=mark)
        elif side=="down":
            b(w-11.36,.19,4.64,w-4.64,2.52,11.36,"p_iron")
            b(w-11,0,5,w-5,.28,11,"p_rubber",down=mark)
        elif side=="up":
            b(4.62,11.84,4.62,11.38,15.63,11.38,"p_cream")
            b(5,15.57,5,11,16,11,"p_rubber",up=mark)
        else:
            assert side in ("left","right")
            right=side=="right"
            a,d=(.31,2.87) if right else (w-2.87,w-.31)
            b(a,4.58,4.51,d,11.42,11.49,"p_iron",east="p_rivets",west="p_rivets")
            a=.03 if right else w-.42
            b(a,4.91,4.94,a+.39,11.09,11.06,"p_rubber")
            a=0 if right else w-.21
            b(a,5,5,a+.21,11,11,"p_shadow",west=mark,east=mark)


def bridge(m,x,y,z,X,H,c="p_rubber"):
    b=m.box
    for a in (x,X-1.11):
        b(a,y,z,a+1.11,H,z+1.58,"p_steel",north="p_edge")
        b(a-.19,y-.14,z-.27,a+1.3,y+1.23,z+1.79,"p_iron",north="p_stud")
    b(x+.41,H-1.07,z+.13,X-.41,H+.03,z+1.45,"p_tin")
    b(x+.97,H-1.29,z-.03,X-.97,H+.14,z+1.61,c,north="p_pad")


def level(m,x,y,z,w,h,vertical=False):
    """Ten windows for the ten public steps, all in one moving model."""
    b=m.part("body").box
    b(x-.31,y-.3,z+.123,x+w+.31,y+h+.3,z+1.12,"p_iron",north="p_felt")
    for i in range(10):
        u,v=(x,y+h*i/10) if vertical else (x+w*i/10,y)
        W,H=(w,h*.078) if vertical else (w*.078,h)
        b(u,v,z+.052,u+W,v+H,z+.19,"p_rubber",north="p_jaws")
        for stage in range(i+1,11):
            m.part("bars"+str(stage))
            b(u,v,z,u+W,v+H,z+.08,"p_amber",north="p_light" if i==9 else "p_amber",bright=12)
        m.part("body")


def store(m):
    cell=m.kind=="cell"
    bank=m.kind=="bank"
    m.w=32 if bank else 16
    m.h=16 if cell else 32
    sides=("rear","down","left")+(() if bank else ("right",))
    terminal(m,*sides)
    b=m.box
    x=1.62 if bank else 2.26
    height=9.18 if cell else 15.92
    # Charge direction rides on a separate slide. The ten actual steps remain fixed.
    b(x-.97,height-3.13,.77,x+.97,height+3.13,3.8,"p_iron",north="p_guard")
    b(x-.77,height-2.85,.56,x+.77,height+2.85,1.1,"p_rubber",north="p_pad")
    for v,key in ((1.38,"outlet"),(-2.66,"inlet")):
        b(x-.63,height+v,.43,x+.63,height+v+1.26,.71,"p_iron",north=key)
    for way,key in (("current_in","p_ice"),("current_out","p_amber")):
        m.part(way)
        b(x-.73,height-.39,.14,x+.73,height+.39,.51,key,bright=13)
        for i in range(2):
            h=(.38+.29*i)*(1 if way=="current_out" else -1)
            w=.52-.27*i
            b(x-w,height+h-.19,.092,x+w,height+h+.19,.28,key,bright=13)
    # Master rocker, same position in both hands and in the world.
    from field_panels import rocker
    panel=Form("standard",m.kind)
    panel.w=m.w
    rocker(panel)
    join(m,panel)
    b=m.part("body").box
    for x in (1.29,m.w-4.93):
        b(x,.05,1.09,x+3.64,1.91,15.06,"p_rubber",north="p_feet")
        b(x+.08,1.11,1.19,x+3.59,2.42,14.95,"p_iron")
        for z in (.98,14.77):b(x+1.19,1.21,z,x+2.28,2.28,z+.46,"p_steel",north="p_bolt",south="p_bolt")
    b(1.37,.47,1.92,m.w-1.37,3.01,13.93,"p_iron",south="p_dust")
    if cell:
        # A field battery, formed from a single olive steel pressing. The
        # continuous dark bead is the lid gasket, not an extra charge bar.
        frame(m,1.13,1.96,2.17,14.87,11.77,13.73,"d_moss",.76)
        frame(m,1.46,4.92,1.84,14.54,10.83,6.12,"d_khaki",.52)
        b(.97,10.55,1.62,15.03,11.53,14.39,"p_rubber")
        frame(m,.78,11.16,1.44,15.22,12.71,14.61,"d_khaki",.44)
        for z in (2.43,12.57):
            b(1.19,12.48,z,14.81,12.94,z+.79,"d_moss")
        for x in (2.12,12.01):
            b(x,12.23,9.42,x+1.82,13.41,11.86,"p_ceramic",north="p_insulator")
            b(x+.28,13.33,9.78,x+1.55,13.86,11.51,"p_brass",up="p_bolt")
        bridge(m,2.79,12.42,5.17,13.21,15.79,"p_bakelite")
        # Recessed die-stamped battery symbol and paired sliding catches.
        b(5.41,5.23,1.73,11.19,10.21,2.92,"d_khaki",north="d_carry")
        for x in (4.11,11.64):
            b(x,5.29,1.45,x+1.17,12.35,2.62,"p_steel")
            b(x-.16,7.36,1.26,x+1.26,9.85,2.13,"p_iron",north="p_guard")
            m.part("act")
            b(x-.11,8.42,1.02,x+1.28,9.54,1.81,"p_brass",north="p_slot")
            m.part("body")
        pilot(m,13.18,3.89,.79,1.08)
        level(m,2.03,3.09,1.07,9.29,1.58)
    elif bank:
        # Draw-out modules, each with a recessed steel grip and two contacts.
        # Solid behind the bays, including all views from the rear and the sides.
        b(.91,2.43,3.19,31.02,30.74,13.44,"p_iron",south="d_deep")
        frame(m,.31,29.58,.81,31.69,31.87,14.91,"d_deep",.58)
        b(12.49,29.62,.65,19.51,31.83,1.22,"d_deep",north="d_drawers")
        for x in (2.34,20.56):
            b(x,30.02,.52,x+9.1,31.42,1.68,"p_iron",north="p_vent")
        for x in (2.46,17.41):
            b(x,31.54,3.24,x+12.13,31.97,13.08,"d_jade",up="d_intake")
        for x in (.47,29.42):
            b(x,2.2,1.4,x+2.11,30.72,14.37,"d_deep",north="d_jade")
            for y in (3.13,10.66,21.21,28.27):
                b(x+.34,y,.94,x+1.77,y+1.38,2.48,"p_steel",north="p_bolt")
        for y in (14.28,21.8):
            b(2.22,y,.94,29.81,y+.44,3.98,"d_rim")
        for i in range(4):
            x=3.12+i*6.54
            for j in range(3):
                y=7.21+j*7.52
                coat="d_milk" if (i,j)==(1,2) else ("d_jade" if not j else "d_mint")
                frame(m,x,y,1.54,x+6.03,y+7.13,4.82,coat,.34)
                b(x+.76,y+2.64,1.21,x+5.25,y+5.59,2.34,"p_ink",north="p_mat")
                for u in (x+.94,x+4.41):
                    b(u,y+3.32,.42,u+.7,y+4.88,1.46,"p_steel",north="p_stud")
                b(x+1.14,y+3.67,.27,x+4.84,y+4.72,.99,"p_bakelite" if coat=="d_milk" else "p_steel")
                for u in (x+.94,x+4.39):
                    b(u,y+.64,1.37,u+.71,y+1.35,1.8,"p_steel",north="p_slot")
                a,u=3-i,2-j
                label=(a/4,u*21/64,(a+1)/4,(u+1)*21/64)
                b(x+1.97,y+.35,1.32,x+4.09,y+2.17,1.81,"d_milk",north=("d_index",label))
                if (i,j)==(1,2):
                    # The replacement drawer still has its lead seal under
                    # the handle. The soft wire is bent round the right screw.
                    b(x+.51,y+.52,1.25,x+1.27,y+.68,1.51,"p_steel")
                    b(x+.42,y+.58,1.23,x+.61,y+1.96,1.54,"p_steel")
                    m.disc(x+.74,y+2.02,.52,1.11,1.68,"d_lead","p_steel",steps=5)
        frame(m,2.44,2.39,1.28,29.57,6.99,4.46,"d_deep",.34)
        b(23.62,2.28,.97,28.39,6.24,2.12,"p_iron",north="s_switch")
        m.part("act")
        b(24.23,3.35,.15,27.73,5.01,1.38,"p_bakelite",north="p_handle")
        m.part("body")
        for x in (5.03,15.48,25.88):
            y=13.39 if x>20 else 3.93
            b(x,y,13.27,x+1.17,30.56,14.78,"p_steel",south="p_rib")
        for x in (7.47,18.42):
            b(x,18.18,13.09,x+5.99,27.08,14.09,"d_jade",south="d_intake")
        b(8.06,6.67,13.06,14.35,12.07,14.5,"p_iron",south="s_bank")
        pilot(m,4.99,4.32,.42,1.57)
        level(m,7.38,3.29,.58,15.01,2.38)
    else:
        # Two separate glazed steel vessels below the ceramic service deck.
        frame(m,1.11,2.31,3.31,14.89,26.67,13.73,"d_deep",.78)
        for x in (2.11,12.57):
            b(x,2.47,1.34,x+1.26,29.32,14.52,"p_iron",north="d_mint")
        for j,y in enumerate((3.41,13.62)):
            frame(m,3.29,y,1.63,12.58,y+9.34,4.46,"d_jade",.81)
            for u in (4.04,11.17):
                b(u,y-.04,1.38,u+.81,y+9.33,2.48,"d_deep")
                for h in (y+.56,y+7.72):
                    b(u-.14,h,1.16,u+1,h+1.09,1.66,"p_iron",north="p_slot")
            b(5.12,y+1.94,1.52,8.35,y+7.69,2.34,"d_jade",north="d_r1" if j else "d_r2")
            b(8.47,y+1.05,1.41,10.89,y+8.13,2.34,"d_deep",north="d_intake")
            b(3.12,y+8.64,1.22,12.93,y+9.39,4.87,"d_deep")
        frame(m,.73,23.12,1.34,15.27,28.68,13.39,"d_milk",.52)
        b(1.08,28.41,1.23,14.92,29.03,14.04,"d_deep")
        b(6.76,23.31,1.15,12.63,24.78,1.61,"d_milk",north="d_section")
        b(3.08,24.76,.81,4.99,28.17,2.34,"p_iron",north="s_switch")
        m.part("act")
        b(3.21,26.24,.33,4.91,27.76,1.49,"p_bakelite",north="p_handle")
        m.part("body")
        for x in (4.34,11.66):
            m.collar(x,8.07,1.51,28.79,31.11,"p_ceramic","p_cap")
            for y in (29.32,30.33):m.collar(x,8.07,1.69,y,y+.36,"p_cream")
            m.collar(x,8.07,1.06,30.96,31.78,"p_brass","p_bolt")
            b(x-.45,13.79,13.34,x+.45,28.64,14.46,"p_pipe")
            for h in (16.71,24.53):
                b(x-.82,h,13.35,x+.82,h+1.49,14.82,"p_ceramic",south="p_insulator")
        b(5.46,16.71,13.29,10.54,22.64,14.34,"p_iron",south="s_charge")
        # A removable side tray below the bus, separated from the socket by
        # a ceramic feedthrough. The second side carries the ventilation grille.
        b(.62,13.38,4.14,1.66,22.61,12.42,"d_jade")
        b(.43,14.09,4.91,.73,21.87,11.66,"d_deep",west="d_intake")
        b(14.68,13.3,4.13,15.46,23.13,12.51,"d_jade")
        b(15.27,15.61,5.46,15.72,20.36,11.21,"d_jade",east="d_origin")
        for y in (14.47,20.79):
            b(15.08,y,5.08,15.77,y+.74,11.39,"p_oil")
        for x in (.46,14.53):
            b(x,11.31,7.56,x+1.01,13.77,8.85,"p_pipe")
            for h in (11.64,12.38):b(x-.17,h,7.33,x+1.18,h+.46,9.08,"p_ceramic")
        level(m,6.38,25.17,.92,6.6,2.41)
        pilot(m,13.49,21.39,.77,1.28)
    emit(m,["act","mark_on","sign_live","bars6"],preview=move(m.parts["rocker"],dx=-.856))


def dynamo(m):
    """Cast-iron cheeks either side of the rotating assembly. The shaft and
    crank are one assembly, the beech sleeve can turn freely on its own pin."""
    terminal(m,"rear","left","right","down",mark="outlet")
    b=m.box
    for x in (1.34,11.76):
        b(x,.08,2.03,x+2.91,1.32,14.79,"p_rubber",north="p_feet")
        b(x+.29,1.09,1.94,x+2.65,4.25,14.53,"p_iron",north="p_bolt")
        b(x+.38,3.44,5.55,x+2.64,13.99,12.15,"p_iron")
        for y in (3.84,11.82):
            b(x-.43,y,4.23,x+3.31,y+1.36,13.37,"d_deep")
        b(x-.14,4.96,4.13,x+3.03,12.08,11.86,"p_copper",north="p_coil")
        for y in (5.87,10.18):b(x-.28,y,3.97,x+3.16,y+.61,12,"p_brass")
    b(2.14,1.46,4.66,13.86,3.13,13.35,"p_iron")
    frame(m,1.36,12.21,5.34,14.64,14.67,11.07,"d_jade",.62)
    b(1.64,12.42,7.16,14.36,13.5,12.03,"p_steel")
    frame(m,2.52,12.74,4.19,13.48,15.77,8.69,"d_deep",.52,"d_dynamo")
    b(4.25,3.12,9.12,11.75,13.12,13.54,"d_deep")
    m.disc(8,7.3,3.42,4.79,11.78,"p_bore","p_copper",steps=9)
    b(1.29,.11,1.49,14.71,2.41,5.84,"p_iron")
    level(m,2.01,.51,1.05,9.38,1.41)
    pilot(m,12.92,1.3,.77,.94)
    m.part("act")
    loop(m,8,7.3,4.6,.74,2.24,3.83,"d_rim",steps=15)
    for a in (0,-45,45):
        b(7.68,3.27,2.69,8.32,11.33,3.78,"d_jade",angle=a)
    b(3.97,6.98,2.88,12.03,7.62,3.86,"d_jade")
    b(6.72,3.09,1.83,9.28,4.37,2.96,"p_bakelite",north="p_guard")
    b(7.43,7.21,1.66,8.57,11.41,3.02,"p_brass")
    m.disc(8,7.3,1.26,1.54,5.32,"s_bearing","p_iron",steps=9)
    b(7.32,10.11,1.47,8.68,11.75,3.61,"p_iron")
    b(7.62,10.61,.12,8.38,11.37,1.91,"p_tin")
    m.part("nii_grip")
    m.disc(8,10.99,.86,.24,1.55,"p_oak","p_oak",steps=7)
    m.disc(8,10.99,.6,.07,.29,"p_slot","p_brass",steps=5)
    emit(m,["act","nii_grip","sign_live","bars4"])
