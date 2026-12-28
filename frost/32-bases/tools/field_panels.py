"""Handwheel, stationary pickup and the local rehearsal button. Model units are sixteenths."""
from power_forms import Form


def handwheel(m):
    b=m.box
    yellow=m.series=="despicable"
    lab=m.series=="phineas"
    b(1.34,.1,3.8,14.66,2.1,14.17,"steel",north="grille")
    b(1.65,1.81,5.03,14.35,12.41,13.94,"rubber",south="cool")
    for x in (1.13,11.67):
        b(x,1.02,4.55,x+3.2,12.72,14.33,"blue" if yellow else "steel",north="tread")
        b(x+.31,.04,2.24,x+2.89,1.46,14.65,"pad")
    if lab:
        for x in (1.24,11.56):
            b(x,6.01,5.2,x+3.2,14.99,10.38,"cyan",north="coil")
            for y in (10.45,12,13.55):
                b(x-.29,y,4.76,x+3.49,y+.73,10.78,"lilac")
            b(x+.46,14.39,5.9,x+2.74,15.77,9.42,"hot",up="gem")
        m.disc(8,7.3,5.46,4.07,6.26,"socket","shell",13)
    elif yellow:
        m.chamfer(1.7,2.22,5.33,14.3,14.76,14.77,"shell",1.94,"yellow")
        b(1.47,1.77,4.55,14.53,5.51,14.86,"blue",south="stitch")
        b(6.6,14.3,8.48,9.41,15.93,11.2,"knob")
        m.disc(8,7.3,5.66,4.1,6.1,"goggle","pale",13)
    else:
        m.handle(4.5,12.13,8,7)
        m.disc(8,7.3,5.36,4.08,5.61,"fly","pale",13)
    # The upper maker's mark is readable above the rotating arm.
    b(5.5,11.23,4.29,10.5,15.88,7.08,"steel",north="@1")
    b(1.32,.11,1.79,14.68,2.71,5.61,"pad")
    m.status(1.96,.42,1.55,1.86)
    m.bars([(4.28+i*.94,.63,1.49,.77,1.35) for i in range(10)],"gem" if lab else "live")
    m.part("act")
    # Opposed crank weight, real stand-off, collar, ivory grip and spoke ends.
    for a in range(4):
        x,y=((3.85,7.3),(12.15,7.3),(8,11.45),(8,3.15))[a]
        b(x-.48,y-.48,3.16,x+.48,y+.48,4.02,"copper",north="pin")
    b(4.2,6.91,3.48,11.8,7.69,3.98,"steel")
    b(7.46,3.42,3.03,8.54,11.14,3.93,"steel")
    b(6.69,3.07,2.42,9.31,4.36,3.78,"lilac" if lab else "edge")
    m.disc(8,7.3,1.69,2.38,4.37,"pin","pale",7)
    b(7.32,7.57,2.64,8.68,11.53,3.13,"copper")
    b(6.87,10.05,1.82,9.13,12.04,3.16,"edge")
    b(7.46,10.58,.65,8.54,11.54,2.46,"pale")
    b(7.08,10.21,.17,8.92,11.88,1.94,"cyan" if lab else "rubber",north="rib")
    b(6.97,10.07,.05,9.03,12.03,.49,"edge",north="pin")
    m.part("body")


def inlet(m):
    b=m.box
    yellow=m.series=="despicable"
    lab=m.series=="phineas"
    skin="blue" if yellow else "shell"
    trim="lilac" if lab else "edge"
    # Backplane, round insulated contact shoe and four proper output bushings.
    b(1.21,.07,2.56,14.79,2.34,14.17,"pad",north="tread")
    b(2.42,2.01,10.03,13.58,13.24,13.32,skin,south="cool")
    b(3.21,3.08,13.21,12.79,12.92,14.72,"rubber",south="socket")
    for z in (14.51,15.22):
        b(4.04,4.04,z,11.96,11.96,z+.41,"copper",south="coil")
    m.port("rear","inlet")
    for port in ("left","right","up","down"): m.port(port,"outlet")
    # Two ceramic insulators with exposed copper windings. The pickup never rotates.
    for x in (1.03,11.76):
        b(x,1.72,3.38,x+3.21,13.66,6.84,"rubber")
        for j in range(6):
            y=3.12+j*1.14
            b(x-.29,y,3.14,x+3.5,y+.81,7.02,"cyan" if lab else "copper",north="coil")
        for j in range(3):
            y=10.63+1.05*j
            b(x-.31,y,3.04,x+3.52,y+.71,7.22,"pale")
        b(x+.45,13.31,3.7,x+2.76,14.97,6.43,trim,up="pin")
    m.chamfer(3.16,1.26,1.77,12.84,14.09,11.47,skin,.71,"tread")
    if yellow:
        b(2.42,7.55,1.57,13.58,10.11,4.05,"rubber")
        m.disc(8,9.12,4.65,1.23,2.05,"goggle","steel",11)
    elif lab:
        for x in (3.31,11.77):
            b(x,6.02,1.36,x+.92,12.9,2.09,"cyan",north="gem")
    m.gauge(8,9.12,1,3.82)
    m.disc(5.36,3.54,2.19,1.04,1.95,"@23","pale",7)
    m.part("selector")
    b(5.11,3.02,.37,5.61,4.79,1.11,"pale")
    b(4.89,3.08,.12,5.83,4.03,.82,"steel",north="pin")
    m.part("body")
    b(8.16,1.31,1.06,12.44,5.54,1.99,"rubber",north="tread")
    m.part("knife")
    b(8.65,3.52,.38,11.87,4.93,1.33,"hot",north="hazard")
    m.part("body")
    m.status(3.21,13.08,1.51,1.47,1.26)
    b(4.96,12.76,.92,11.04,14.89,2.1,"steel")
    for group,i in (("to_grid",34),("to_motor",35)):
        m.part(group).plaque(5.1,12.91,.79,5.8,1.83,"@"+str(i),"pad",.18)
    m.part("body")
    # Side sketches are above the bus sockets, on the parts that do not spin.
    b(.52,10.19,8.61,4.32,15.16,13.89,"steel",east="@11")
    b(11.57,10.22,8.62,15.46,15.15,13.88,"steel",west="@11")


def call(m):
    b=m.box
    yellow=m.series=="despicable"
    lab=m.series=="phineas"
    skin="blue" if yellow else "shell"
    m.chamfer(.76,.44,12.43,15.24,15.32,15.74,skin,1.03,"vents")
    b(1.04,1.07,11.83,14.96,9.93,12.99,"rubber",north="hazard")
    if yellow:
        for x in (1.17,12.13):
            b(x,4.64,11.31,x+2.7,14.11,13.11,"shell",north="yellow")
            b(x-.37,10.67,11.19,x+3.07,12.57,13.23,"blue",north="stitch")
        b(5.62,14.05,12.15,10.38,15.97,14.23,"rubber")
    elif lab:
        for x in (.47,13.25):
            b(x,2.28,11.58,x+2.28,13.98,14.69,"pale")
            for y in (3.3,5.25,7.2):
                b(x-.36,y,11.28,x+2.64,y+.99,14.98,"lilac",north="coil")
    else:
        for x in (1.24,12.54):
            b(x,2.04,11.06,x+2.22,13.95,14.23,"steel",north="tread")
            b(x+.29,4.25,10.76,x+1.93,5.79,11.39,"edge",north="pin")
    m.disc(8,5.64,4.56,10.65,12.16,"bevel","pale",11)
    m.disc(8,5.64,3.86,10.27,10.93,"socket","rubber",9)
    b(4.59,8.87,10.65,11.41,15.53,12.86,"pale")
    b(4.94,9.17,10.42,11.06,15.18,10.84,"pad",north="@12")
    m.status(1.56,8.21,10.75,1.85)
    b(12.28,8.31,10.91,14.56,10.62,11.45,"steel",north="warning")
    m.part("act")
    m.disc(8,5.64,3.42,8.64,10.49,"@22","hot",11)
    for count in range(1,5):
        m.part("count"+str(count)).plaque(5.01,9.22,10.26,5.98,5.84,"@"+str(17+count),"pad",.07,14)
    m.part("body")


def station(series,kind):
    m=Form(series,kind)
    (inlet if kind=="inlet" else call)(m)
    return m


def engine_controls(m):
    """Model pivots match ControlFace. The bottom rail on a laboratory engine
    is structural. Its one large pink-handled knife switch lives on the right."""
    b=m.part("body").box
    lab=m.series=="phineas"
    banana=m.series=="despicable"
    if lab:
        # I/O jewels above the guarded knife. Both stay legible in either position.
        off,on,y=28.21,24.73,14.01
        b(23.34,12.92,1.52,29.52,15.23,4.35,"steel",north="tread")
        # A spring-loaded piston at the left of the three glass coils.
        m.part("act")
        b(8.23,3.54,.38,10.05,4.26,1.11,"cyan",north="gem")
        m.part("body")
    else:
        off,on,y=10.82,21.18,2.01
        b(9.16,.22,.79,22.84,3.51,3.23,"blue" if banana else "steel",north="tread")
        b(12.1,.24,.68,19.9,5.56,2.22,"rubber",north="@39")
        for x in (9.18,22.16):
            b(x,.29,.47,x+.63,3.34,2.44,"copper")
        # Pivot just above the lower rail, arm sweeps across the assembly seam.
        m.part("starter")
        b(15.34,1.87,.31,16.66,4.86,.88,"pale",north="rib")
        m.disc(16,1.87,1.05,.17,.97,"pin","copper",7)
        b(14.24,3.92,.14,17.76,5.54,.69,"pad",north="tread")
        b(14.38,4.01,.04,17.62,5.45,.31,"yellow" if banana else "hot",north="@40")
        for x in (14.13,17.46):
            b(x,3.87,.065,x+.41,5.59,.66,"pale" if not banana else "blue")
        if banana:
            for x in (15.06,15.74,16.42):
                b(x,5.16,.09,x+.49,5.88,.52,"knob")
        m.part("body")
    for x,k,part in ((off,36,"mark_off"),(on,37,"mark_on")):
        z=.81 if lab else .28
        m.disc(x,y,1.19,z+.12,z+1.01,"pad","pale",7)
        m.plaque(x-.9,y-.89,z,1.8,1.78,"@"+str(k+5),"steel",.14)
        m.part(part).plaque(x-.9,y-.89,z-.051,1.8,1.78,"@"+str(k),"steel",.069,13)
        m.part("body")


def fuel_chute(m):
    """Front flap, coal well and a purely visual briquette. Only server acceptance
    fires the loading animation. No ItemEntity or extra slot is created."""
    x,y,z={"standard":(7.05,5.32,.82),"despicable":(23.16,5.16,1.23),
           "phineas":(17.79,9.81,2.54)}[m.series]
    b=m.part("body").box
    # Active opening, angled side cheeks and a brass hinge below it.
    b(x-2.67,y-.19,z-.057,x+2.67,y+4.64,z+1.69,"steel",north="grille")
    b(x-2.18,y+.42,z-.16,x+2.18,y+4.18,z+.08,"shadow",north="@43")
    for u in (x-2.78,x+2.12):
        b(u,y-.27,z-.42,u+.66,y+4.69,z+.65,"blue" if m.series=="despicable" else "steel")
        b(u-.05,y-.12,z-.62,u+.71,y+.62,z+.14,"copper",north="pin")
    m.part("flap")
    b(x-2.07,y+.05,z-.44,x+2.07,y+4.36,z-.21,"steel",north="@38")
    b(x-1.42,y+3.99,z-.67,x+1.42,y+4.47,z-.17,"pale" if m.series=="standard" else "edge")
    # The closed flap and the open firebed have distinct luminous surfaces.
    # Both follow output, so a stopped or idling engine stays cold.
    for i in range(3):
        m.part("ember"+str(i))
        b(x-2.03,y+.09,z-.49,x+2.03,y+4.31,z-.45,"steel",north="@"+str(44+i),bright=14)
    m.part("grate")
    b(x-2.16,y+.46,z-.21,x+2.16,y+4.15,z-.166,"steel",north="@47",bright=14)
    m.part("briquette")
    b(x-1.43,y+.79,z-.56,x+1.44,y+2.87,z+1.11,"pad",north="mesh")
    b(x-1.12,y+2.26,z-.49,x+.61,y+3.52,z+1.29,"rubber",north="pad")
    b(x-.71,y+2.76,z-.53,x-.12,y+3.26,z+.21,"steel")
    m.part("body")


def rocker(m):
    """Clearly visible keyed master switch for storage / solar / wind feet."""
    x=16 if m.kind=="bank" else 8
    b=m.part("body").box
    b(x-2.66,.08,.51,x+2.66,2.49,2.21,"steel",north="tread")
    b(x-2.31,.27,.39,x+2.31,2.29,.89,"rubber",north="mesh")
    m.part("rocker")
    b(x-.76,.37,.09,x+.76,2.19,.47,"edge",north="rib")
    m.part("mark_on").plaque(x-1.82,.57,.21,1.51,1.48,"@37","steel",.22,13)
    m.part("mark_off").plaque(x+.31,.57,.21,1.51,1.48,"@36","steel",.22,12)
    m.part("body")


def trim(m):
    # Rotate the set of workshop placards. No pasted photo covering a whole case.
    k,s=m.kind,m.series
    b=m.part("body").box
    if k in ("generator","turbo"):
        b(30.18,3.65,3.66,31.79,12.53,12.44,"steel",west="@0" if k=="generator" else "@6")
        engine_controls(m)
        fuel_chute(m)
    elif k=="battery":
        b(12.31,14.77,4.02,15.27,23.91,13.03,"steel",west="@2")
    elif k=="bank":
        # A service chart belongs above the rear terminals. The whole front
        # row stays clear for the ten genuinely independent charge segments.
        b(9.03,11.57,13.89,20.86,18.98,15.81,"pad",south="@10")
        b(29.77,16.91,2.88,31.96,27.04,13.3,"steel",west="@15")
    elif k=="wind":
        b(9.97,5.44,1.12,14.34,10.04,2.45,"pad",north="@7")
    elif k=="solar":
        b(2.49,2.67,1.49,6.32,6.34,2.48,"steel",north="@8")
    elif k=="cell":
        b(5.64,11.73,2.03,10.36,15.6,6.39,"steel",north="@9")
    elif k=="meter":
        x=6.01 if s=="standard" else 8.29 if s=="phineas" else 7
        if s=="phineas":
            # Cover the original painted red key under the circular prop.
            # Keep the true relay selector in front of this ribbed insert.
            b(10.21,2.12,10.014,14.61,5.56,11.41,"steel",north="rib")
        b(x-1.09,.84,10.04,x+2.83,3.37,11.72,"steel")
        for name,key in (("red","hot"),("green","live"),("passive","dead")):
            m.part(name).plaque(x-.78,1.11,9.96,3.31,1.95,key,"rubber",.1,0 if name=="passive" else 13)
    elif k=="distributor":
        if s=="standard":m.plaque(2.56,9.83,2.39,4.11,4.21,"@3")
        elif s=="despicable":b(10.73,10.62,8.62,15.23,15.23,13.67,"blue",west="@3")
        else:b(10.85,10.86,8.74,15.18,15.29,13.73,"steel",north="@3")
    if k in ("wind","solar","cell","battery","bank"):
        rocker(m)
    m.part("body")

def inator():
    from make_power import ART,write
    m=Form("phineas","gag")
    m.h=32
    b=m.part("collar").box
    b(5.96,5.96,7.27,10.04,10.04,10.51,"pad",north="hazard")
    for x in (6.14,9.33):
        b(x,6.12,7.09,x+.49,6.64,7.55,"pale",north="pin")
    m.part("button")
    m.disc(8,8,1.66,6.11,7.48,"@22","hot",7)
    for i,k in enumerate(("one","two","three")):
        m.part(k).plaque(6.68,6.68,6.01,2.64,2.64,"@"+str(19+i),"rubber",.087,14)
    m.part("spring")
    b(7.81,8,6.12,8.19,13.4,6.76,"steel")
    for i in range(5):
        b(7.42,8.12+i*.75,6.06,8.58,8.5+i*.75,6.92,"edge",angle=22.5)
    for i,key in enumerate((28,2,6,18,0)):
        m.part("flag"+str(i))
        b(4.44,11.55,5.79,11.56,18.55,6.64,"edge",north="@"+str(key),south="hazard",bright=12)
    tex={"skin":"frostbases:block/power/phineas","print":"frostbases:block/power/print_phineas",
         "particle":"frostbases:block/power/chip_phineas"}
    for key,parts in m.parts.items():
        if parts: write(ART/"models/block/power"/("gag_"+key+".json"),dict(ambientocclusion=False,textures=tex,elements=parts))
