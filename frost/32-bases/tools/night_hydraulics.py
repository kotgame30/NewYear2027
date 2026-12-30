"""Hydraulic bench. The fittings have the same seat in all three shops.
The six contact planes are shared with adjacent cases. The dry-side FE plug
sits inside the coupling on motorised appliances only. No FE on the cistern.
"""
from foundry_stock import Cast, POWER, SERIES, cabinet, frame, loop, sheet, publish, part_path
from math import sin, cos, radians

def foot(m):
    b=m.box
    for x in (1.25,11.75):
        b(x,0,2.1,x+3,1.21,13.95,"f15_rubber",down="f15_carbon")
        b(x-.34,.98,1.76,x+3.34,2,14.36,m.metal)
        m.rivet(x+1.5,1.41,1.57,.35)
    frame(m,1.16,1.25,1.88,14.84,2.61,14.19,m.shell,.34)
    b(5.62,0,5.62,10.38,1.49,10.38,"f15_iron",
      down="f15_flange" if m.kind=="cistern" else "f15_head")
    b(5.15,.42,5.15,10.85,1.2,10.85,m.edge)

def union(m):
    # At both lateral glanding faces the clamping cheeks leave a recessed
    # rubber joint. Each cabinet owns exactly its own side of this joint.
    b=m.box
    for x in (0,1):
        def rail(d,D,y,Y,z,Z,key,ink=None):
            edge="east" if x else "west"
            sides={edge:ink} if ink else {}
            b(16-D if x else d,y,z,16-d if x else D,Y,Z,key,**sides)
        rail(.93,4.4,6.18,9.82,6.18,9.82,m.metal)
        rail(.63,1.89,5.44,10.56,5.44,10.56,m.band,"f15_flange")
        rail(.195,.78,5.81,10.19,5.81,10.19,m.edge,"f15_gasket")
        rail(0,.35,6.33,9.67,6.33,9.67,"f15_rubber","f15_flange")
        for y in (5.66,9.85):
            for z in (5.68,9.84):rail(.41,.72,y,y+.48,z,z+.48,"f15_grey","f15_screw")
    if m.kind=="sluice":return
    face="f15_flange" if m.kind=="cistern" else "inlet"
    frame(m,5.37,5.37,12.19,10.63,10.63,15.46,m.metal,.52,rear="f15_gasket")
    b(5.75,5.75,15.22,10.25,10.25,15.87,m.edge,south="f15_gasket")
    b(6.11,6.11,15.62,9.89,9.89,16,"f15_rubber",south=face)

def collar(m):
    b=m.box
    b(5.29,12.37,5.29,10.71,14.93,10.71,m.metal)
    b(5.72,14.76,5.71,10.28,15.73,10.29,m.edge)
    b(6.05,15.63,6.05,9.95,16,9.95,"f15_rubber",up="f15_flange")
    if m.kind=="cistern":
        b(6.08,14.8,5.44,9.92,15.79,5.98,"f15_rubber")
        m.part("tap")
        # A blue raised lever follows the intake bit. No independent glow.
        b(6.39,14.97,5.12,9.61,15.65,5.46,"f15_sea",north="f15_valve")
        m.part("body")

def status(m,x,y,z,w,h):
    m.box(x-.28,y-.24,z+.08,x+w+.28,y+h+.24,z+1.11,m.metal)
    for k in ("off","dark","low","live"):
        m.part("sign_"+k).box(x,y,z,x+w,y+h,z+.094,"f15_rubber",
          north=("s_"+("off" if k=="dark" else k) if m.series=="standard" else k),south=None)
    m.part("body")

def level(m):
    # Volume and liner scale separately. The float retains the same physical
    # height at one and at thirty-one graduations. The empty window is dark.
    b=m.box
    frame(m,7.99,1.37,2.21,14.96,13.51,5.65,m.metal,.58)
    b(8.67,2.01,2.12,14.1,12.82,2.49,"f15_iron",north="f15_scale")
    for x in (8.29,14.05):
        b(x,1.91,1.18,x+.49,12.88,3.54,m.edge)
        for y in (2.12,11.95):b(x-.17,y,1.05,x+.66,y+.65,3.12,m.band,north="f15_screw")
    for i in range(9):
        w=.92 if i%2==0 else .54; y=2.53+i*1.17
        b(8.77,y,1.35,8.77+w,y+.14,2.07,"f15_tin",south=None)
    for y in (1.6,12.82):
        b(8.14,y,1.15,14.76,y+.52,3.17,m.shell)
    # Isolated vertical liquid insert. No glow on a tank full of water.
    m.part("count1")
    b(8.82,2.10,1.82,13.99,12.7,2.26,"f15_sea",north="glass",south=None)
    b(8.87,12.52,1.74,13.98,12.76,1.94,"cold_edge",south=None)
    m.part("buoy")
    b(11.45,2.16,1.28,13.62,2.68,1.78,m.metal)
    b(11.78,2.61,1.18,13.41,2.97,1.68,m.mark)
    m.part("body")
    # The needle centre is the existing 4.38/10.42 server instrument.
    frame(m,1.22,7.24,2.22,7.62,13.58,5.48,m.metal,.68)
    m.shell_disc(4.38,10.42,3.19,1.55,3.46,m.metal)
    m.shell_disc(4.38,10.42,2.91,1.18,1.66,m.edge,"f15_psi" if m.lab else "f15_level")
    m.part("act")
    b(4.24,10.16,.71,4.52,12.60,1.15,"f15_amber" if m.lab else "p_red",south=None)
    m.disc(4.38,10.42,.51,.51,1.22,"f15_screw",m.metal,5)
    m.part("body")
    status(m,2.91,.73,.68,3.01,1.14)

def reservoir(m):
    b=m.box
    foot(m)
    if m.crew:
        # A paired pressure bottle, banded into a single saddle. Dark rubber
        # at the seams, clean silvery sheet on the domes.
        for x in (5.14,10.91):
            m.cast_tube(x,8.43,3.31,2.25,13.21,"f15_grey")
            m.cast_tube(x,8.43,2.79,13.15,14.12,"f15_blue")
            m.cast_tube(x,8.43,2.13,13.95,14.76,m.edge)
            b(x-.87,14.5,7.42,x+.87,15.16,9.58,m.metal,up="f15_screw")
            for y in (3.53,10.48):
                m.cast_tube(x,8.43,3.57,y,y+.87,m.metal)
        for j in (3.74,11.98):b(j,2.37,11.18,j+1.07,12.14,12.63,m.metal)
        b(4.33,5.19,11.54,11.72,9.42,13.5,"f15_steel",south="f15_roll")
        # Pair of flush caps under a borrowed goggle strap.
        for x in (3.14,5.76):
            m.shell_disc(x,5.13,1.44,1.43,5.93,m.metal)
            m.shell_disc(x,5.13,1.16,1.22,1.67,m.edge,"f15_turbine")
        b(1.58,6.85,2.58,7.42,7.46,5.09,m.mark)
    elif m.lab:
        # A one-sided pressure globe under a square cage. The upper and
        # lower seams reduce to a smaller neck, leaving real negative space.
        for y,Y,r in [(1.89,3.28,4.81),(3.25,5.2,5.44),(5.18,11.19,6.14),
                      (11.17,13.32,5.47),(13.28,14.63,4.09)]:
            m.cast_tube(8.11,8.47,r,y,Y,m.shell)
        for y in (3.87,11.83):m.cast_tube(8.11,8.47,5.83,y,y+.66,m.band)
        b(1.63,2.38,7.17,2.66,13.75,9.17,m.metal)
        b(1.6,13.25,7.27,8.05,14.29,9.21,m.band)
        b(2.4,2.38,2.07,3.24,7.96,5.24,"f15_steel")
        b(5.48,2.31,2.72,6.43,8.16,6.18,"f15_steel")
        b(2.78,3.09,1.51,6.41,6.91,2.97,m.metal)
        m.badge(2.99,3.36,1.31,3.24,3.32,"theory")
        # External return with ceramic collars. Don't occlude the level glass.
        b(12.37,2.46,12.71,13.47,14.26,13.8,"cyan")
        for y in (2.12,5.03,9.2,13.57):
            b(10.47,y,10.89,13.74,y+.59,14.09,m.band)
        b(11.6,13.97,8.21,13.5,14.58,13.51,m.band)
        b(8.27,13.98,8.04,12.48,14.62,9.04,m.band)
    else:
        # Enamel tank, a heavy riveted perimeter seam, projecting neck
        # and a pair of steel hoops. The rear remains legible from a service aisle.
        m.cast_tube(8,9.11,6.28,2.12,13.16,"p_sage")
        for y in (3.42,11.09):m.cast_tube(8,9.11,6.61,y,y+.85,"p_tin")
        m.cast_tube(8,9.11,5.81,13.16,13.64,"p_iron")
        m.cast_tube(8,9.11,5.16,13.64,14.07,"p_sage")
        b(2.13,2.24,1.88,6.83,6.91,4.23,"p_iron",north="p_vent")
        m.badge(2.29,4.98,1.67,4.39,1.52,"water")
        for y in (3.18,3.99):
            b(2.38,y,1.46,6.49,y+.4,2.33,"p_bakelite")
        b(5.59,11.16,13.21,10.41,13.36,14.75,"p_steel",south="s_plate")
    for x in (4.11,10.25):
        b(x,1.1,1.67,x+1.68,1.98,2.54,m.edge)
    union(m);collar(m);level(m)
    cabinet(m,("act","buoy","sign_off"))

def pump(m):
    b=m.box
    foot(m);union(m);collar(m)
    # Front pump, rear motor. Space between them exposes the common shaft.
    for x in (3.26,10.05):
        b(x,1.97,3.78,x+2.6,6.67,12.96,m.metal)
    m.shell_disc(8,8.35,2.09,2.02,13.76,"f15_grey","f15_gasket")
    m.shell_disc(8,8.35,4.72,7.47,13.7,m.shell)
    for z in (8.17,9.34,10.5,11.67,12.84):
        if m.crew and z>10.9:continue
        for sign in (-1,1):
            x=8+sign*4.32
            b(x-1.10,5.39,z,x+1.1,11.31,z+.51,m.edge)
        b(4.82,12.05,z,11.18,13.77,z+.55,m.metal)
    m.shell_disc(8,8.35,4.35,3.36,5.31,m.metal,"f15_wind")
    if m.crew:
        # Aircraft intake. Blunt red stripes and an arched handle.
        m.shell_disc(8,8.35,5.62,3.22,5.39,"f15_steel","f15_turbine")
        for x in (2.52,12.41):b(x,6.74,3.25,x+1.16,14.58,6.02,m.metal)
        b(2.52,13.98,3.17,13.57,15.13,6.02,m.edge)
        b(4.85,14.18,2.89,11.26,14.95,3.41,"f15_rubber",north="f15_carbon")
        b(2.09,6.16,3.17,3.91,10.62,7.23,m.mark)
        b(2.81,11.67,11.81,13.26,12.83,13.98,"f15_red")
    elif m.lab:
        # Exposed copper C-brace and asymmetric bypass, held off the motor.
        for x in (1.26,12.95):
            b(x,2.16,4.43,x+1.46,14.5,5.89,m.metal)
            for y in (4.78,8.37,12.42):b(x-.25,y,4.1,x+1.79,y+.57,6.21,m.band)
        b(1.26,13.94,4.03,14.36,14.82,5.72,m.band)
        b(1.47,13.24,9.14,4.25,15.11,12.21,m.metal)
        b(1.62,4.18,11.22,2.62,14.39,12.53,"cyan")
        for y in (4.3,8.1,11.36,13.51):
            b(1.34,y,10.77,5.07,y+.56,12.92,m.band)
        b(3.2,10.68,12.14,5.76,14.58,13.94,m.shell,south="f15_swept")
    else:
        frame(m,1.49,12.77,2.28,12.38,14.91,5.52,"p_sage",.51)
        m.badge(3.59,13.04,2.05,6.46,1.56,"supply")
        for x in (1.4,11.92):b(x,2.41,4.14,x+1.27,13.76,6.06,"p_iron")
        b(1.6,10.2,11.48,6.77,13.17,13.94,m.shell,south="s_maker")
    # Real dual-action crank. The eccentric stud and the moving yoke share
    # a phase in PowerRenderer. The pivoting arm joins them continuously.
    b(13.13,3.12,2.51,15.42,13.27,5.69,m.metal,north="f15_carbon")
    for y in (3.07,11.72):b(12.98,y,2.12,15.76,y+1.77,5.91,m.band,north="f15_screw")
    if m.lab:
        # The external purge cock leans out from the left-hand tube.
        b(.68,4.63,3.11,2.32,11.32,4.99,"cyan")
        for y in (4.41,7.14,10.47):b(.41,y,2.78,2.61,y+.77,5.14,m.band)
        b(.61,10.97,3.43,2.28,13.76,4.51,m.metal)
        b(.31,13.12,2.93,2.58,13.86,5.18,m.mark,angle=-22.5)
    m.part("ram")
    b(13.79,5.27,1.56,14.72,11.45,2.41,m.edge)
    b(13.21,7.76,.94,15.22,8.94,2.27,m.mark,north="f15_screw")
    m.part("rod")
    b(9.77,7.96,.72,14.24,8.74,1.24,m.edge)
    m.part("ram")
    b(13.78,7.91,.51,14.67,8.79,1.07,"f15_grey",north="f15_screw")
    m.part("act")
    spoke=m.choose("p_tin","f15_grey","f15_bronze")
    loop(m,8,8.35,4.55,.93,1.39,3.51,m.choose("p_bakelite","f15_steel","f15_bronze"),13)
    for a in ((0,45) if not m.crew else (22.5,)):
        b(3.87,7.97,1.68,12.13,8.73,2.22,spoke,angle=a)
        b(7.62,4.22,1.64,8.38,12.48,2.26,spoke,angle=a)
    m.shell_disc(8,8.35,1.21,1.17,3.17,spoke,"f15_screw")
    b(8.63,7.91,1.36,11.84,8.79,2.81,m.mark)
    m.disc(9.77,8.35,.61,.41,1.87,"f15_screw",m.band,5)
    m.part("body")
    b(5.59,1.08,1.35,10.41,3.14,2.7,m.metal)
    status(m,6.07,1.28,.97,3.86,1.57)
    cabinet(m,("act","rod","ram","sign_off"))

def rear(m):
    # Cut the sheet metal back to a real dry-side well. Retain the old wet
    # handwheel, live worker and pressure tube on the flooded side verbatim.
    b=m.box
    def seat(old):
        out=[]
        for e in old:
            if e['from'][2]>=12.31:continue
            if e['to'][2]>13.23:e['to'][2]=13.23
            out.append(e)
        return out
    union(m)
    b(0,0,12.77,16,16,13.61,m.metal,south="f15_carbon",north="f15_steel")
    b(.27,.25,13.38,15.72,15.72,13.89,m.shell)
    for x in (.12,15.14):
        b(x,.16,13.29,x+.74,15.83,14.57,m.edge)
        for y in (.63,7.23,14.67):
            b(x+.06,y,14.48,x+.67,y+.62,14.67,m.metal,south="f15_screw")
    for y in (.17,15.2):b(.85,y,13.67,15.15,y+.61,14.41,m.edge)
    # Sight glass and meniscus. Same scaling origin as the wet side.
    b(1.13,2.51,13.47,3.54,14.27,14.46,m.metal,south="f15_scale")
    for y in (2.34,13.68):
        b(1.02,y,14.15,3.65,y+.76,15.05,m.band,south="f15_screw")
    for i in range(9):
        y=3.54+i*1.14
        b(1.21,y,14.55,1.93+(i%2)*.24,y+.19,15.17,m.edge)
    b(1.12,2.67,13.95,1.46,14.05,14.98,m.metal)
    b(3.08,3.03,13.89,3.47,13.78,14.93,m.metal)
    m.part("count1")
    b(1.48,3,14.34,3.07,13.57,14.74,"f15_sea",south="glass")
    b(1.5,13.21,14.68,3.02,13.61,14.89,"cold_edge")
    m.part("body")
    # Hub, barrier and keyed FE terminal below it. The badge reads
    # correctly on the south face; the signal is only lit when full or flowing.
    m.disc(8,11.38,3.54,13.62,14.36,m.metal,m.metal,steps=9,back="f15_gasket")
    b(7.23,10.6,13.94,8.77,12.16,15.33,m.band,south="f15_head")
    frame(m,5.63,2.03,13.4,10.37,7.16,15.28,m.metal,.65,rear="f15_gasket")
    b(6.39,3.11,15.13,9.61,6.32,15.88,"f15_rubber",south="inlet")
    b(6.58,0,6.21,9.42,1.36,9.79,m.metal,down="inlet")
    b(12.01,6.21,13.39,14.98,12.37,14.72,m.metal,south="f15_carbon")
    b(11.71,12.64,13.73,15.08,14.52,14.72,m.edge,south="f15_drain")
    if m.crew:
        for x in (4.11,10.12):
            b(x,1.37,13.68,x+1.62,6.82,14.8,m.edge,south="f15_mesh")
            b(x-.06,2.68,14.61,x+1.71,3.41,15.12,m.mark)
        b(12.27,2.1,13.71,14.89,5.72,14.07,m.metal,south="f15_roll")
        b(.98,14.98,13.99,3.71,15.69,14.84,"f15_red")
    elif m.lab:
        for y in (2.32,3.63,4.94):b(3.64,y,13.68,5.84,y+.68,14.71,m.band)
        b(11.7,1.19,13.87,14.8,5.27,14.31,m.edge,south="f15_sigh",angle=-22.5)
        b(10.47,2.46,13.57,11.21,9.44,14.74,"cyan")
    else:
        b(3.97,1.54,13.48,5.24,6.98,14.47,"p_bakelite",south="p_vent")
        b(10.78,1.83,13.44,14.62,4.82,14.28,m.metal,south="s_plate")
        for y in (5.14,5.63):b(11.68,y,13.81,14.69,y+.36,14.54,m.edge)
    m.part("count2")
    loop(m,8,11.38,3.37,.68,14.69,15.54,m.choose("p_red","f15_amber","f15_bronze"),13)
    for a in ((0,) if m.crew else (45,) if m.lab else (0,45)):
        for v in (0,1):
            w,h=(3.03,.22) if v else (.22,3.03)
            b(8-w,11.38-h,14.86,8+w,11.38+h,15.51-.12*v,m.edge,angle=a)
    b(7.15,10.53,15.31,8.85,12.23,15.92,m.metal,south="f15_screw")
    b(7.48,13.89,15.27,8.52,14.73,15.99,m.mark)
    m.part("count3")
    b(12.57,6.68,14.65,14.46,11.92,14.94,m.mark,south="f15_valve")
    for part in ("body","count1","count2","count3"):
        publish(part_path(m,part),m.series,m.parts[part],keep=part in ("body","count1"),fit=seat)
    publish(part_path(m,"kit"),m.series,m.parts["body"]+m.parts["count2"],keep=True,fit=seat)

def make():
    sheet()
    for series in SERIES:
        reservoir(Cast(series,"cistern"))
        pump(Cast(series,"booster"))
        rear(Cast(series,"sluice"))
if __name__=="__main__":make()
