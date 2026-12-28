"""Short folding mounts, collars and thermal hoods. A lens rotates with its
actual camera pivot. Nothing here samples the image or the identity of a visitor.
"""
from math import sqrt
from iron_service import BASE, SERIES, attach, moving
from iron_captions import note
from iron_cast import save
from iron_chassis import bezel


def camera(m):
    # All optical elements turn with the original axis at (8,9.3,6.6).
    motor=m.kind=="periscope"
    b=m.part("act").box
    if m.lab:
        # A compulsory-looking copper and porcelain laboratory objective.
        for r,z,Z,t in ((3.14,2.46,3.54,"copper"),(2.84,2.12,2.59,"ivory"),
                        (2.65,1.97,2.23,"copper")):
            m.disc(8,9.36,r,z,Z,t,t,steps=9)
        m.disc(8,9.36,2.41,1.63,2.01,"objective","rubber",steps=9)
        for dx in (-2.79,2.18):
            b(8+dx,8.48,1.81,8+dx+.61,10.36,3.84,"steel",north="tooth")
        if motor:
            for x in (4.72,10.59):
                b(x,11.31,4.52,x+.72,13.89,6.24,"copper")
                b(x-.29,13.58,4.42,x+1.01,14.07,6.36,"ivory",north="bolt")
            m.collar(8,6.09,1.83,12.96,13.86,"steel","lab_coil")
        else:
            b(6.83,12.07,2.41,11.17,13.23,6.22,"ivory",north="rib")
            for x in (7.07,9.28):
                b(x,12.92,4.03,x+1.09,14.76,6.31,"steel",north="coil")
                b(x-.22,14.17,4.04,x+1.31,14.98,6.32,"copper",north="pin")
    elif m.crew:
        # Separate visor and cheek screws around the real optical glass.
        for x in (4.7,10.51):
            b(x,8.39,2.42,x+.79,10.37,5.09,"steel",north="rib")
            b(x-.14,8.87,2.18,x+.93,9.92,2.53,"pale",north="pin")
        if motor:
            m.collar(8,6.83,1.66,12.93,13.79,"blue","stitch")
            m.collar(8,6.83,1.27,13.72,14.63,"pale","vents_small")
            for x in (5.51,9.92):
                b(x,6.11,4.19,x+.57,7.23,7.63,"blue",north="clip")
        else:
            m.chamfer(4.41,12.27,1.38,11.59,13.51,6.47,"edge",.37,"shell")
            b(6.04,13.42,2.41,9.96,13.94,5.41,"steel",up="vents_small")
    else:
        if motor:
            m.collar(8,6.11,2.41,12.94,13.94,"rifle","expedition")
            m.collar(8,6.11,1.32,13.81,14.53,"brass","bearing")
            for x in (4.31,11.04):
                b(x,7.48,4.47,x+.65,11.61,8.82,"rifle",north="rib")
        else:
            b(3.84,12.32,.93,12.11,13.44,4.46,"rifle",north="range_strip")
            for x in (4.11,10.79):
                b(x,10.69,2.73,x+1.1,12.71,5.63,"steel",north="pin")
    m.part("body")
    if motor:
        # A second stationary outer band under the moving fork.
        m.collar(8,7.34,2.72,3.51,3.96,m.choose("brass","blue","copper"),"rib")
        for a in (.37,14.39):
            b(a,4.29,6.83,a+1.23,6.13,9.35,"steel",north="rib")
    else:
        b(5.77,3.71,7.92,10.23,4.57,10.86,"steel",up="bearing")


def monitor(m):
    # Keep the entire front open for the monitor, photo tray, knob and indicator.
    desk=m.kind=="patrol"
    b=m.part("body").box
    if m.lab:
        if desk:
            b(5.04,14.12,4.03,13.87,15.48,11.23,"ivory",north="rib",up="vents")
            for x in (5.18,11.83):b(x,14.51,4.39,x+1.39,15.79,6.12,"copper",up="pin")
            b(3.24,5.77,14.56,12.76,10.04,15.67,"ivory",south=note("planb"))
        else:
            for a in (4.49,8.58):
                b(13.71,5.67,a,15.49,12.51,a+1.09,"cyan",east="cell")
                for y in (5.18,10.91):b(13.61,y,a-.38,15.76,y+.88,a+1.45,"copper",east="coil")
            b(3.57,7.92,13.29,12.43,13.14,14.61,"ivory",south=note("mirror"))
            b(2.17,14.39,2.03,10.93,15.16,8.19,"steel",north="tooth",up="cool")
            for x in (3.02,8.88):b(x,14.85,3.34,x+1.32,15.68,6.13,"copper",up="pin")
    elif m.crew:
        m.chamfer(2.12,6.02,13.39,13.88,12.88,15.14,"steel",.74)
        b(3.13,6.63,14.98,12.87,12.28,15.31,"shell",south="vents")
        m.handle(4.13,14.21,6.49,7.74,"edge",1.01)
        if desk:
            m.disc(8,14.39,1.35,1.47,3.34,"silver_stamp","steel",steps=9)
            # A metal ratchet directly attached to the sliding patrol reset.
            b=m.part("act").box
            b(6.91,2.04,.51,8.86,3.71,.86,"blue",north="clip")
        else:
            b(.46,5.24,4.49,1.81,12.41,11.72,"steel",west="cool")
            b(14.19,5.24,4.49,15.54,12.41,11.72,"steel",east="cool")
    else:
        for x in (.47,14.32):
            b(x,4.17,4.32,x+1.21,13.01,10.23,"rifle",west="heat_sink",east="heat_sink")
            for y in (5.23,11.79):b(x-.17,y,4.11,x+1.38,y+.93,10.44,"brass",north="bolt")
        if desk:
            b(2.42,6.11,14.71,9.11,12.57,15.64,"rifle",south="inspection")
            b=m.part("act").box
            b(5.69,2.37,.59,6.53,3.49,.97,"brass",north="pin")
        else:
            b(2.42,13.62,.76,13.61,14.97,8.49,"rifle",north="range_strip")
            b(3.11,14.74,2.38,12.89,15.54,8.16,"steel",up="vents")


def transmitter(m):
    b=m.box
    if m.lab:
        b(.47,4.15,9.84,2.97,7.14,15.47,"ivory",west=note("radar"))
        for x in (2.81,11.19):
            b(x,8.83,10.11,x+.85,10.77,14.96,"copper",north="tooth")
        b=m.part("count1").box
        # The old live mast is replaced by a bearing for the movable dish.
        b(6.71,9.77,10.76,9.29,12.95,13.12,"steel",north="rib")
        b(7.54,12.02,9.92,8.46,13.04,14.27,"copper")
        for x in (3.86,10.09):
            b(x,9.86,10.62,x+2.03,10.51,13.06,"ivory",north="bolt")
    elif m.crew:
        for x in (5,10.75):
            m.disc(x,10.7,1.89,8.82,9.36,"speaker","steel",steps=7)
            m.disc(x,10.7,.74,8.62,9.03,"pin","pale",steps=5)
        b(2.88,1.36,9.42,13.12,2.21,13.86,"blue",north="stitch")
    else:
        for x in (1.39,12.97):
            b(x,2.37,9.36,x+1.64,8.71,13.33,"rifle",north="rib")
            b(x+.12,7.21,9.11,x+1.49,8.51,9.67,"brass",north="bolt")


def dish(m):
    # Three nested, hollow rims. The outer one is nearest to the viewer.
    # No vertex crosses the 6.72-pixel reveal, even in a recessed wall.
    b=m.part("aerial_dish").box
    for ring,(outer,inner,z,c) in enumerate(((3.06,2.36,8.39,"ivory"),
                                             (2.39,1.43,8.87,"steel"),(1.46,0,9.32,"copper"))):
        for i in range(7):
            y=(i+.5)*2*outer/7-outer
            span=sqrt(outer*outer-y*y)
            hole=sqrt(max(0,inner*inner-y*y))
            lo=12.48-outer+2*i*outer/7
            hi=12.48-outer+2*(i+1)*outer/7
            intervals=((-span,-hole),(hole,span)) if hole else ((-span,span),)
            for x,X in intervals:b(8+x,lo,z,8+X,hi,z+.68,c)
    b(7.81,12.28,7.63,8.19,12.68,10.51,"steel")
    b(7.41,11.91,7.36,8.59,13.05,8.11,"cyan",north="gem")
    save(m)


def optics(Press):
    dish(Press("phineas","dish"))
    for s in SERIES:
        if s=="standard":continue
        for kind in ("periscope","lens","viewer","patrol","dispatch"):
            m=Press(s,kind)
            if kind in ("lens","periscope"):camera(m)
            elif kind in ("patrol","viewer"):monitor(m)
            else:transmitter(m)
            if kind in ("patrol","viewer","dispatch"):bezel(m)
            def path(key):return BASE/"power"/f"{s}_{kind}_{key}.json"
            stack=[]
            for key,parts in m.parts.items():
                if key=="count1":moving(path(key),s,parts)
                else:
                    attach(path(key),s,parts)
                    stack.extend(parts)
            attach(path("kit"),s,stack)
