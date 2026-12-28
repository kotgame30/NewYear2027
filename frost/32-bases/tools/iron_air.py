"""Walkable sheet-metal duct work. The space inside the one-pixel liners is real."""
from iron_captions import note
from iron_workshop import preview_worker


def wheel(m,cx,cy,z,r):
    """Four swept vanes and an asymmetric balance mark. One mesh for the entire rotor."""
    b=m.part("rotor").box
    fin=m.choose("cold_edge","shell","ivory")
    for k in range(4):
        def segment(x,y,X,Y,depth,Z,material,angle=0):
            for _ in range(k):
                x,y,X,Y=-Y,x,-y,X
            b(cx+r*x,cy+r*y,z+depth,cx+r*X,cy+r*Y,z+Z,material,angle=angle)
        segment(-.115,.04,.16,.61,.12,.65,fin)
        segment(-.12,.39,.25,.95,.08,.71,fin,-22.5)
        segment(.055,.71,.312,.92,.035,.68,
                "knob" if k==0 else m.choose("brass","blue","copper"),-22.5)
    m.disc(cx,cy,r*.268,z,z+.83,"bearing","steel",5)
    m.part("body")


def sleeve(m):
    b = m.box
    case = m.choose("olive","shell","ivory")
    rim = m.choose("rifle","blue","shell")
    sheet=m.choose("pressed_north","pressed_crew","pressed_lab")
    inset=.31 if m.kind=="damper" else 0
    for x in (0,15):
        b(x+(inset if x==0 else 0),1,0,x+1-(inset if x==15 else 0),15,16,rim,west=sheet if x==0 else "inner_skin",
          east=sheet if x==15 else "inner_skin",north=rim,south="steel")
    b(0,inset,0,16,1,16,rim,up="tread",north="cold_edge",down=sheet)
    b(0,15,0,16,16-inset,16,rim,down="inner_skin",up=sheet)
    # Inner lap joint and depth bands. Never bridge the 14 x 14 bore.
    for z in (2.12,12.93):
        for x in (.92,14.87):
            b(x,.96,z,x+.21,15.04,z+.78,"steel",west="rib",east="rib")
        b(.94,14.84,z,15.06,15.12,z+.78,"steel",down="rib")
    for x in (.98,14.94):
        inner=m.choose("overshoes","mitten_tug","wrong_socket")
        b(x,6.32,6.14,x+.08,10.38,10.23,"brass",
          west=inner if x>8 else None,east="hatch_plate" if x<8 else None)
    return case,rim


def hatch(m):
    b = m.box
    case,rim = sleeve(m)
    trim = m.choose("brass","shell","copper")
    # Hinge and handle both remain accessible from the passage when the leaf is up.
    for x in (.95,12.94):
        b(x,13.43,.02,x+2.11,15.65,1.43,rim,north="bolt",south="bolt")
        b(x+.31,13.83,.01,x+1.79,15.21,1.67,trim,north="bolt",south="bolt")
    b(2.84,14.28,.47,13.16,15.08,1.32,trim,south="tooth")
    for x in (4.11,10.7):
        b(x,13.19,.13,x+1.19,14.77,1.82,"steel",north="bolt",south="bolt")
    m.part("handle")
    b(4.53,13.15,.05,11.47,13.99,1.98,trim,north="rib",south="rib")
    b(6.6,13.04,.02,9.4,14.13,2.1,"rubber",north="door_pull",south="door_pull")
    m.part("leaf")
    if m.kind=="damper":
        return damper(m,case,rim,trim)
    # A narrow slot beside the slats lets the real two-piece streamer blow either way.
    b(1.09,1.08,.22,1.89,13.51,1.21,case)
    b(3.82,1.07,.2,4.36,13.45,1.22,trim)
    b(13.87,1.07,.2,14.87,13.52,1.21,case)
    b(1.22,1.05,.14,14.8,1.91,1.24,case,north="rib")
    b(1.26,12.36,.18,14.8,13.09,1.23,rim)
    if m.crew:
        # Rounded stamping with two conspicuous catches and a broad blue spine.
        b(8.57,1.81,.1,9.52,12.44,1.38,"blue")
        for y in (2.75,4.92,7.09,9.26,11.43):
            b(4.31,y-.46,.36,13.92,y+.46,1.3,"shell",axis="x",angle=22.5)
        for x in (5.74,11.96):m.disc(x,2.33,.81,.04,.49,"bolt","blue",5)
        b(12.81,10.91,.08,14.79,12.87,1.11,"shell",north="counter",south="mitten_tug")
    elif m.lab:
        # Opposed ceramic banks and a copper actuator at one end.
        for x in (5.1,7.09,9.08,11.07,13.06):
            b(x-.34,1.9,.37,x+.34,12.37,1.07,"ivory",axis="y",angle=-22.5)
        b(4.29,4.33,.13,14.34,4.99,.53,"copper")
        b(4.29,9.87,.13,14.34,10.53,.53,"copper")
        b(11.98,2.13,.09,14.78,4.93,1.19,"shell",north="drive",south="wrong_socket")
        b(13.67,5.21,.1,14.74,10.21,.61,"copper",north="coil")
    else:
        for i in range(6):
            y=2.62+1.78*i
            b(4.32,y-.36,.34,13.92,y+.36,1.19,"olive",up="cold_edge",down="rifle",angle=22.5,axis="x")
        b(10.24,1.5,.1,10.84,12.45,.64,"rifle")
        b(11.18,1.43,.055,14.76,3.98,.49,"steel",north="expedition",south="overshoes")
        for y in (3.3,9.93):b(4.01,y,.08,4.62,y+2.02,.37,"brass")
    m.part("body")
    b(2.24,12.35,.37,3.57,13.91,1.18,"steel",north="bolt",south="bolt")
    m.part("tape")
    b(2.33,9.75,.66,3.47,12.57,.79,"hot",north="hot",south="pale")
    b(2.33,9.75,.63,3.47,10.49,.82,"knob")
    m.part("tip")
    b(2.33,7.32,.66,3.47,9.77,.79,"pale",north="pale",south="hot")
    b(2.33,7.32,.63,3.47,8.48,.82,"knob")
    m.part("body")
    return ["leaf","handle","tape","tip"]


def damper(m, case, rim, trim):
    b=m.box
    panel=m.choose("pressed_north","pressed_crew","pressed_lab")
    b(1.03,1.04,.49,14.97,13.63,1.07,rim,north=panel,south="inner_skin")
    b(1.14,1.11,.16,14.86,2.1,1.25,trim,north="hazard")
    b(1.2,12.41,.2,14.8,13.22,1.2,trim)
    if m.crew:
        m.disc(8,7.13,4.59,.08,.54,"blue_valve","blue",9)
        b(5.2,4.91,.02,10.8,9.34,.19,"blue",north="door_pull")
        for x in (1.42,12.46):
            b(x,4.12,.21,x+2.12,10.4,.74,"blue",north="clip")
    elif m.lab:
        for x in (2.12,10.49):
            b(x,3.98,.11,x+1.01,12.81,.68,"copper",north="coil")
        b(3.13,6.32,.19,11.44,7.38,.79,"shell",north="rib")
        m.disc(6.56,6.95,2.87,.045,.58,"drive","copper",7)
        b(10.21,9.35,.04,13.69,12.2,.39,"ivory",north="wrong_socket")
    else:
        for x in (1.58,11.83):b(x,1.88,.19,x+2.59,12.64,.76,"rifle",north="rib")
        for y in (3.17,10.12):
            b(1.24,y,.06,14.76,y+1.06,.53,"steel",north="tooth")
        b(5.6,4.71,.12,10.42,9.56,.54,"olive",north="flow_meter")
    b(6.01,5.67,1.03,10.36,9.76,1.24,"brass",south=m.choose("vanes","reversed","bent_fin"))
    m.part("body")
    # Raised controls on all four accessible sides of the elbow. Thin plates
    # sit just proud of the skin without reducing the walkable bore.
    for x in (.19,15.64):
        b(x,4.66,4.71,x+.17,11.34,11.29,rim,west="needle_dial",east="needle_dial")
    for y in (.19,15.64):
        b(4.82,y,4.82,11.18,y+.17,11.18,rim,up="needle_dial",down="needle_dial")
    for key in ("lever_x","lever_y"):
        m.part(key)
        for a in (.01,15.82):
            if key=="lever_x":
                b(a,7.61,7.6,a+.17,10.38,8.4,"knob")
                b(a,7.34,7.34,a+.17,8.66,8.66,trim,east="bolt",west="bolt")
            else:
                b(7.6,a,5.62,8.4,a+.17,8.39,"knob")
                b(7.34,a,7.34,8.66,a+.17,8.66,trim,up="bolt",down="bolt")
    m.part("bypass")
    b(3.83,13.61,.01,6.52,14.56,1.91,"knob",north="hazard",south="hazard")
    m.part("body")
    return ["leaf","handle","lever_x","lever_y"]


def duct(m):
    b=m.box
    rim=m.choose("rifle","blue","shell")
    cuff=m.choose("cold_edge","shell","copper")
    for x in (0,15):
        for y in (0,15):
            for z in (0,15):
                b(x,y,z,x+1,y+1,z+1,cuff,north="bolt",south="bolt",east="bolt",west="bolt")
            b(x,y,1,x+1,y+1,15,rim)
            b(x,1,y,x+1,15,y+1,rim)
            b(1,x,y,15,x+1,y+1,rim)
    m.part("wall")
    b(1,1,.25,15,15,1,rim,north=m.choose("pressed_north","pressed_crew","pressed_lab"),south="inner_skin")
    b(5.63,5.53,.08,10.37,10.47,.37,rim,north="patch")
    if m.lab:
        for x in (3.02,12.07):
            b(x,2.58,.04,x+.91,13.42,.28,"copper",north="coil")
    elif m.crew:
        for y in (2.42,11.96):
            b(3.24,y,.16,12.76,y+1.62,.48,"blue",north="rib")
    else:
        b(2.42,2.39,.17,6.2,4.66,.35,"steel",north="range_strip")
    m.part("steps")
    for x in (3.78,10.59):
        b(x,0,1.01,x+1.63,16,1.29,rim,south="steel")
    for y in (2,9.99):
        b(3.4,y,1.12,12.6,y+1.14,1.69,cuff,south="rib")
    b(6.57,5,1.01,9.43,7.84,1.18,"steel",south="ladder")
    m.part("rip")
    b(5.27,5.42,.015,10.73,10.58,.15,"knob",north="breach")
    m.part("tail")
    b(7.4,4.29,.04,8.6,8.22,.14,"hot")
    b(7.4,4.11,.02,8.6,5.72,.17,"knob")
    m.part("body")


def blower(m):
    b=m.box
    case=m.choose("olive","shell","ivory")
    rim=m.choose("rifle","blue","shell")
    trim=m.choose("brass","blue","copper")
    for x in (1,11.74):
        b(x,0,1.42,x+3.26,1.42,14.73,"rubber",north="tread")
    b(.64,1.16,1.42,15.36,2.1,14.64,rim,down="hatch_plate")
    b(4.96,0,4.96,11.04,1.59,11.04,"steel",down="inlet")
    # One common centreline for a Create shaft or the rear FE tap.
    b(4.51,4.52,13.83,11.49,11.48,15.77,rim,south="inlet")
    b(5,5,15.71,11,11,15.97,"steel",south="inlet")
    for x in (1.42,11.78):
        b(x,5.77,13.34,x+2.8,10.28,14.97,case,south="cool")
    if m.crew:
        # Leave a genuine rear service booth above the filter motor. The
        # technician is clear of the common FE / shaft socket and side levers.
        m.chamfer(1.05,1.9,5.66,14.95,14.55,10.96,"shell",1.24,"blue")
        b(1.2,2.38,10.79,14.8,10.22,14.31,"shell")
        b(5.41,9.98,10.73,14.13,14.63,14.51,"edge",south="vents")
        b(1.41,10.15,10.77,5.14,10.56,15.46,"steel",south="rib")
        b(1.44,10.46,10.92,5.12,14.91,12.37,"blue",south="rib")
        b(1.49,14.87,10.77,5.39,15.63,14.73,"shell",up="hatch")
        for x in (1.45,4.59):b(x,10.37,14.62,x+.52,11.86,15.41,"steel",south="bolt")
        b(1.87,10.71,14.98,4.82,11.26,15.47,"edge",south="stripe")
        m.driver=preview_worker(3.28,10.56,13.52,.62,"safety","operator","duo_clear","lip",back=True)
        m.disc(8,8,7.36,3.04,6.11,"rib","blue",11,back="blue")
        m.disc(8,8,6.26,2.75,3.14,"mesh","shell",11)
        for x in (2.1,12.42):
            b(x,4.77,.57,x+1.48,11.23,3.32,"shell",north="rib")
        for x in (3.4,12.6):
            m.disc(x,12.68,1.75,.71,3.53,"needle_dial","blue",7)
        b(4.12,1.52,.46,11.88,2.59,3.23,"blue",north="hazard")
        b(5.42,13.08,.96,10.58,14.63,3.67,"shell",north="rib")
    elif m.lab:
        b(1.16,1.93,2.89,14.84,14.79,14.63,"ivory",north="mesh",south="pressed_lab")
        b(1.22,2.13,.73,3.11,14.37,3.38,"shell",north="coil")
        b(12.88,1.78,.42,14.73,15.83,4.04,"copper",north="lab_coil")
        for y in (3.05,6.54,10.03,13.52):
            b(12.65,y,.32,15.11,y+.87,4.29,"shell",north="rib")
        b(1.91,12.97,.94,12.87,14.45,3.57,"ivory",north="flow_meter")
        b(3.01,1.57,.79,13.24,2.89,3.24,"copper",north="coil")
        b(1.06,14.52,3.04,2.91,15.66,12.32,"cyan",up="glass")
        for z in (4.34,8.14,11.94):
            b(.91,14.23,z,3.04,15.89,z+.6,"copper")
        b(4.51,11.59,14.61,11.48,14.62,14.97,"ivory",south=note("reverse"))
        b(3.97,1.93,14.43,12.03,4.31,14.89,"steel",south="rib")
    else:
        b(1.09,1.93,2.94,14.91,14.39,14.54,"olive",north="mesh",south="pressed_north")
        b(.91,14.02,1.6,15.09,14.91,14.93,"rifle",up="pressed_north")
        for x in (1.13,13.01):
            b(x,1.96,.21,x+1.86,14.28,3.63,"rifle",north="steel")
            for y in (2.12,12.24):
                b(x+.11,y,.08,x+1.75,y+1.64,.92,"brass",north="bolt")
        for y in (1.94,13.08):
            b(2.82,y,.27,13.18,y+1.26,3.46,"olive",north="range_strip")
        for x in (1.02,13.51):
            b(x,1.86,12.58,x+1.47,14.21,14.32,"rifle",south="rib")
    # Shared 8 x 8 hand area on each flank and top. Inserts read from either side.
    for x in (.65,14.81):
        b(x,4.31,4.51,x+.54,11.69,11.49,rim,west="needle_dial",east="needle_dial")
    b(4.3,14.31,4.36,11.7,15.17,11.64,rim,up="needle_dial")
    for x in (.4,14.7):
        b(x,3.24,11.73,x+.9,12.77,13.82,rim,east="shadow",west="shadow")
        for y in (3.08,11.99):
            b(x-.09,y,11.48,x+.99,y+1,14.05,trim,up="bolt")
    for x in (.33,14.49):
        b(x,10.98,3.09,x+1.18,13.99,6.1,rim,east="dead",west="dead")
    b(5.19,13.98,11.76,10.81,15.21,14.24,rim,up="mesh")
    m.status_at(6.78,13.16,.135,2.44,1.34)
    if not m.crew:
        m.disc(11.27,13.51,1.39,.17,1.69,"needle_dial",rim,7)
    # One raised pointer for speed, a second for mixture on the twin-gauge shell.
    # Pivots are in native model coordinates as in IronRenderer.blower().
    for key,x in (("rpm",12.6),("quantity",3.4)) if m.crew else (("rpm",11.27),):
        y=12.68 if m.crew else 13.51
        z=.53 if m.crew else .04
        m.part(key)
        b(x-.11,y-.09,z+.03,x+.11,y+(1.42 if m.crew else 1.07),z+.21,
          "knob" if key=="rpm" else "blue")
        b(x-.18,y-.18,z,x+.18,y+.18,z+.19,"rubber")
    m.part("lever")
    for x in (.06,15.37):
        b(x,7.38,7.39,x+.57,10.82,8.61,trim)
        b(x,7.07,7.07,x+.57,8.93,8.93,"steel",west="bolt",east="bolt")
        b(x-.04,9.52,6.78,x+.61,10.99,9.22,"knob",west="rib",east="rib")
    m.part("knob_top")
    b(7.31,15.24,5.24,8.69,15.84,8.59,trim)
    b(7.12,15.11,7.12,8.88,15.92,8.88,"steel",up="bolt")
    b(6.48,15.19,4.93,9.52,15.94,6.19,"knob",up="rib")
    m.part("filter")
    b(5.52,15.09,11.94,10.48,15.88,14.06,"cyan",up="pleat",north="filter_good",south="pleat")
    m.part("coupling")
    b(11.98,14.04,9.03,14.89,15.18,11.94,"brass",up="drive")
    m.part("shaft")
    m.disc(8,8,2.88,15.54,16,"steel","copper",steps=7,back="drive")
    m.part("bypass")
    b(3.23,13.91,.02,6.52,14.68,1.49,"knob",north="hazard")
    for i,colour in enumerate(("cyan","hot","lilac","pale")):
        m.part("mix"+str(i+1))
        for x in (.18,15.52):
            b(x,4.09,11.87,x+.3,11.98,13.7,colour)
    for name in ("intake","exhaust"):
        m.part(name)
        for x in (.21,15.59):
            b(x,11.19,3.29,x+.2,13.78,5.89,"steel",east=name,west=name)
            # In native block UVs east looks along -Z, west along +Z.
            m.items[-1]["faces"]["east"]["rotation"]=90
            m.items[-1]["faces"]["west"]["rotation"]=270
    wheel(m,8,8,1.59,4.87)
    m.part("louver")
    b(2.67,7.65,.43,13.33,8.35,1.18,case,north="cold_edge",down=rim)
    m.part("body")
    return ["lever","knob_top","rotor","sign_live","filter","mix1","intake","rpm"]+(["quantity"] if m.crew else [])
