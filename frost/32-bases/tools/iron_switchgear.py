"""Panel instruments. The control centres below are ControlFace projections.
A cable's inspection marks and the pickup's transfer direction are unchanged.
"""
from make_power import move
from field_panels import call
from power_forms import Form
from power_fittings import cable
from iron_polar import emit, frame, loop, pilot
from iron_plant import terminal, level, join


def wire(m):
    base=cable("standard")
    m.parts={key:value for key,value in base.parts.items() if key not in ("body","arm")}
    b=m.part("body").box
    b(5.01,5.01,5.01,10.99,10.99,10.99,"p_rubber",north="p_guard",south="p_guard",
      east="d_deep",west="d_deep",up="p_guard",down="p_guard")
    m.part("arm")
    # Tapered flexible neck. The outer shoe is short enough that two cables can
    # turn through a right angle without sharing any surface.
    b(6.14,6.14,.42,9.86,9.86,5.24,"p_rubber",north=None,south=None)
    b(5.62,5.62,.02,10.38,10.38,.81,"p_iron",north="socket")
    for a,z,Z,c in ((5.59,.67,1.19,"d_milk"),(5.98,1.07,1.39,"p_ceramic"),
                    (6.03,1.76,2.01,"p_lead"),(6.03,2.39,2.63,"p_lead"),
                    (5.83,3.83,4.22,"p_brass"),(5.64,4.25,4.96,"d_deep")):
        b(a,a,z,16-a,16-a,Z,c)
    import copy
    back=copy.deepcopy(m.parts["arm"])
    for q in back:
        q["from"][2],q["to"][2]=round(16-q["to"][2],4),round(16-q["from"][2],4)
        north=q["faces"].pop("north",None)
        south=q["faces"].pop("south",None)
        if north:q["faces"]["south"]=north
        if south:q["faces"]["north"]=south
    emit(m,["arm","hub_live"],preview=back)


def inlet(m):
    b=m.box
    # This pickup transfers FE across its four side sockets. The rear seat
    # is the original stationary Create contact, with no free-spinning shaft.
    terminal(m,"left","right","up","down",mark="outlet")
    b(3.41,3.42,11.42,12.59,12.58,14.61,"p_rubber",south="p_guard")
    b(4.02,4.02,14.51,11.98,11.98,15.11,"p_brass",south="p_copper")
    b(4.42,4.42,14.91,11.58,11.58,15.62,"p_iron",south="p_bolt")
    b(5,5,15.59,11,11,16,"p_shadow",south="inlet")
    b(1.34,.08,2.17,14.66,2.23,13.55,"p_iron",north="p_feet")
    b(1.78,1.89,6.02,14.22,12.47,12.82,"d_navy")
    frame(m,3.14,.84,1.72,12.86,14.12,10.83,"d_slate",.89)
    frame(m,3.29,.72,1.47,12.71,5.76,3.91,"d_milk",.52)
    m.disc(8,9.12,4.03,1.35,2.59,"d_navy","d_slate",steps=11)
    for x in (1.97,14.03):
        b(x-.65,2.03,3.79,x+.65,14.88,5.54,"p_pipe")
        for y in (2.43,3.29,4.15,10.79,11.65,12.51):
            m.collar(x,4.54,1.61,y,y+.61,"d_glaze","d_milk",n=3)
        b(x-1.11,4.61,3.04,x+1.11,10.59,6.49,"p_copper",north="p_coil")
        for y in (5.14,9.38):
            b(x-1.24,y,2.88,x+1.24,y+.63,6.51,"d_navy")
        m.collar(x,4.54,1.16,13.07,14.21,"p_brass","p_bolt")
        b(x-.37,13.43,4.19,x+.37,14.22,8.42,"p_pipe")
        b(x-.57,12.07,7.23,x+.57,14.24,8.53,"p_brass",up="p_stud")
    m.disc(8,9.12,3.64,1.13,2.16,"s_load","p_iron",steps=11)
    m.part("act")
    b(7.86,8.47,.96,8.14,12.01,1.12,"p_ink")
    b(7.86,11.35,.93,8.14,12.01,1,"p_red")
    b(7.61,8.73,.85,8.39,9.51,1.26,"p_steel",north="p_bolt")
    m.part("body")
    m.disc(10.64,3.54,2.23,1.02,2.16,"s_selector","p_iron",steps=9)
    m.part("selector")
    b(10.43,3.66,.68,10.85,5.02,1.17,"p_ink")
    m.disc(10.64,3.54,.87,.32,1.21,"s_knob","p_iron",steps=5)
    b(10.52,4.21,.56,10.76,4.95,.87,"p_red")
    m.part("body")
    b(3.54,1.09,1.13,7.94,5.62,2.33,"p_rubber",north="s_switch")
    m.part("knife")
    b(3.93,3.31,.45,7.55,5.15,1.21,"p_steel",north="p_bolt")
    b(4.17,3.51,.19,7.31,4.95,.53,"p_bakelite",north="p_handle")
    m.part("body")
    pilot(m,12.31,13.49,1.04,.97)
    frame(m,4.73,12.63,.93,11.27,15.48,3.63,"d_navy",.37)
    for group,i in (("to_grid",34),("to_motor",35)):
        m.part(group)
        b(5.1,12.91,.79,10.9,14.74,1.13,"p_iron",north="@"+str(i))
        m.items[-1]["faces"]["north"]["texture"]="#label"
    emit(m,["knife","selector","act","sign_live","to_grid"])


def meter(m):
    terminal(m,"rear",mark="inlet")
    b=m.box
    # Rear cable box and the two shallow, flush-mount cheeks. The lowest
    # point is z=9.61 before the 7.19 / 16 lining inset.
    frame(m,.46,.38,11.64,15.54,15.7,14.97,"d_deep",1.17)
    frame(m,1.04,.83,11.1,14.96,15.13,12.48,"d_milk",.73)
    for x in (1.12,13.7):
        for y in (1.12,13.66):
            b(x,y,10.71,x+1.18,y+1.11,11.62,"p_steel",north="p_slot")
    b(1.76,2.16,10.76,5.71,5.78,11.69,"p_iron",north="d_origin")
    b(5.97,3.85,10.76,14.31,6.19,11.58,"p_iron")
    level(m,6.43,4.29,10.46,7.47,1.42)
    pilot(m,3.86,10.26,10.49,1.68)
    frame(m,1.38,7.62,10.84,6.16,13.78,11.43,"d_jade",.51)
    b(1.77,12.37,10.59,5.94,13.47,11.01,"d_milk",north="d_feed")
    frame(m,5.99,6.37,10.36,14.29,14.51,11.87,"p_bakelite",.54)
    m.disc(10.03,10.35,3.91,10.21,11.59,"s_meter","p_iron",steps=13)
    b(5.97,13.99,9.96,14.31,14.67,12.15,"d_deep")
    m.part("act")
    b(9.92,9.52,9.91,10.14,13.34,10.13,"p_ink")
    b(9.92,12.49,9.87,10.14,13.44,10.02,"p_red")
    b(9.68,10.01,9.77,10.38,10.69,10.27,"p_steel",north="p_bolt")
    # The Bakelite knob replaces one of the original relay caps. Its file mark
    # rotates with the contact setting, never on a timer.
    m.part("body")
    b(6.94,.45,10.59,11.29,3.78,11.54,"p_iron",north="p_mat")
    for key,angle,c in (("red",45,"p_red"),("green",-45,"p_green"),("passive",0,"p_steel")):
        m.part(key)
        m.disc(9.12,2.09,1.42,9.92,10.81,"s_radio","p_bakelite",steps=7)
        pivot=(9.12,2.09,9.87)
        b(9,2.67,9.78,9.24,3.39,10.03,"p_light",angle=angle,pivot=pivot)
        b(9.07,2.48,9.81,9.28,2.72,10.01,"p_cream",angle=angle,pivot=pivot)
        b(10.86,1.44,10.34,12.47,2.94,11.56,c,north={"red":"s_low","green":"s_live","passive":"s_off"}[key],
          bright=12 if angle else 0)
    emit(m,["sign_live","bars6","act","passive"])


def distributor(m):
    terminal(m,"rear",mark="inlet")
    terminal(m,"left","right","up",mark="outlet")
    b=m.box
    frame(m,1.55,1.12,2.73,14.45,12.69,13.03,"d_deep",.78)
    for x in (1.32,11.59):
        b(x,.12,2.32,x+3.09,2.34,13.72,"p_iron",north="p_guard")
        b(x+.88,.37,2.14,x+2.21,1.65,2.82,"p_steel",north="p_stud")
        # Two actual insulators bridle the outgoing bus over the cabinet.
        b(x+.61,11.49,5.17,x+2.61,12.93,12.38,"d_jade")
        c=x+1.61
        m.collar(c,8.44,1.29,12.74,14.73,"d_milk",n=3)
        for y in (13.11,14.07):m.collar(c,8.44,1.56,y,y+.38,"d_glaze",n=3)
        b(c-.55,14.39,7.85,c+.55,15.27,9.23,"p_brass",up="p_slot")
    frame(m,1.29,1.18,1.56,14.71,9.03,3.46,"d_milk",.46)
    frame(m,1.16,8.81,1.94,14.84,11.59,3.82,"d_deep",.37)
    frame(m,2.77,11.38,1.93,13.23,14.91,5.07,"d_jade",.48)
    b(7.21,11.99,1.72,12.85,14.18,2.33,"d_milk",north="d_line")
    pilot(m,5.65,13.04,1.59,1.12)
    for i in range(3):
        x=11.65-3.65*i
        for y in (1.87,2.27):
            b(x-.98,y,1.26,x+.98,y+.23,1.95,"p_steel")
        b(x-1.34,2.76,1.01,x+1.34,8.13,1.98,"p_iron",north="s_switch")
        b(x-1.08,9.23,1.66,x+1.08,11.06,2.19,"p_rubber",north="s_off")
        # A visible edge behind each inspection aperture, a contact and return spring.
        for u in (x-1.51,x+1.08):
            b(u,3.04,.78,u+.43,7.76,2.14,"p_brass")
        # The central rear socket takes precedence over the feedthrough.
        if i!=1:
            b(x-.87,6.47,14.02,x+.87,10.41,14.92,"p_ceramic",south="p_insulator")
            b(x-.48,9.98,11.83,x+.48,11.92,14.76,"p_pipe")
        m.part("lever"+str(i))
        b(x-.57,4.14,.54,x+.57,7.54,1.32,"p_tin",north="p_rib")
        b(x-1.22,5.09,.34,x+1.22,6.59,.98,"p_iron")
        b(x-1.06,5.24,.15,x+1.06,6.44,.52,"p_bakelite",north="p_handle")
        b(x-.18,5.33,.12,x+.18,6.35,.19,"p_cream")
        m.part("pilot"+str(i))
        b(x-.91,9.31,1.54,x+.91,10.94,1.79,"p_iron",north="s_live",bright=13)
        m.part("body")
    # Drawn only for a branch where the existing physical connection bit is zero.
    m.part("nii_contact")
    b(7.05,9.28,1.47,8.95,10.98,1.79,"p_cream",north="s_on")
    emit(m,["sign_live","lever0","lever1","lever2","pilot0","pilot1","pilot2"])


def beacon(m):
    terminal(m,"rear",mark="inlet")
    b=m.box
    # Fixed trunnions and an asymmetric bail. The reflector and lens are
    # concentric with the bulb, never a luminous cube on the back of a wall.
    b(2.74,2.21,11.61,13.26,13.92,14.41,"p_iron",south="p_panel")
    for x in (.47,14.02):
        b(x,1.81,5.24,x+1.51,10.05,9.36,"d_moss")
        b(x,1.21,5.28,x+1.51,3.09,13.61,"d_moss")
        b(x,1.31,10.93,x+1.51,5.39,14.33,"p_steel")
    b(1.23,1.66,11.12,14.77,4.39,14.32,"p_iron",south="p_guard")
    b(.18,7.47,6.16,15.82,10.11,8.77,"p_steel",west="p_bolt",east="p_bolt")
    m.disc(8,8.82,5.43,3.44,12.94,"p_panel","d_khaki",steps=11,back="p_fins")
    m.disc(8,8.82,6.29,2.02,5.27,"s_lamp","d_moss",steps=13,back="d_moss")
    loop(m,8,8.82,6.11,.48,1.14,2.26,"p_tin",steps=13)
    b(6.03,7.01,1.72,9.97,10.63,2.31,"p_ceramic",north="p_cold")
    for x in (4.59,11.06):
        b(x,3.27,.53,x+.35,14.37,1.27,"p_iron")
    for y in (6.18,11.16):
        b(2.76,y,.62,13.24,y+.36,1.52,"p_oil")
    b(3.81,14.16,.22,12.19,14.91,5.66,"d_moss",down="p_ink")
    for x in (2.76,11.98):b(x,12.92,.47,x+1.26,14.37,5.45,"d_moss")
    b(5.26,14.91,2.04,10.74,15.61,5.55,"d_khaki")
    b(5.76,.14,3.17,10.24,2.94,9.11,"p_iron")
    pilot(m,8,1.43,2.67,1.04)
    for name,color in (("fire","p_light"),("alarm","p_amber")):
        m.part(name)
        m.disc(8,8.82,4.87,1.55,1.81,color,"p_cream",steps=11,bright=14)
        b(6.52,7.43,1.49,9.48,10.21,1.62,"p_white" if name=="fire" else "p_hot",bright=15)
    emit(m,["fire","sign_live"])


def pager(m):
    # The rehearsal plunger and four countdown marks keep their exact footprint.
    old=Form("standard","call")
    call(old)
    join(m,old)
    b=m.part("body").box
    for x in (.64,13.27):
        b(x,1.42,10.95,x+2.09,7.72,15.43,"d_oxide")
        b(x,10.94,10.72,x+2.09,14.29,15.43,"d_milk",north="p_dust")
        for y in (1.96,6.07):
            b(x+.31,y,10.59,x+1.78,y+1.43,11.61,"p_steel",north="p_bolt")
    b(4.76,15.07,9.49,11.24,15.89,14.43,"d_red")
    b(3.59,10.09,9.93,4.61,14.97,12.98,"p_steel")
    b(11.39,10.09,9.93,12.41,14.97,12.98,"p_steel")
    loop(m,8,5.64,4.38,.51,9.73,10.79,"p_brass",steps=13)
    b(2.64,3.51,15.31,13.36,13.04,15.91,"p_iron",south="p_panel")
    emit(m,["act","sign_live"])


def install(Press):
    for k,f in (("meter",meter),("distributor",distributor),("lamp",beacon),("inlet",inlet),("call",pager),("cable",wire)):
        f(Press("standard",k))
