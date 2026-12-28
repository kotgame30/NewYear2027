"""Visible mechanical load paths on the generator sets, hand dynamo and reserve line."""
from iron_service import BASE, SERIES, attach, moving
from make_power import move
from iron_captions import note


def belt(m):
    north=not (m.lab or m.crew)
    turbo=m.kind=="turbo"
    trim=m.choose("brass","edge","ivory")
    steel=m.choose("rifle","blue","copper")
    # Same crank throw and pin-to-pin length as Draw.engine in PowerRenderer.
    x,y,r,length=m.choose((7,8.58,2.06,6.1),(21.53,8.45,1.93,6.36),(20.38,6.35,1.38,3.0))
    pin=x+r
    end=pin+length
    d=.83 if north else .22 if m.lab else .05
    # Slot between the guide rails. The crosshead travels along the horizontal centreline.
    m.box(end-2*r-.43,y-.76,d+.53,end+.42,y+.76,3.69,"rubber",north="tooth")
    for h in (y-.88,y+.54):
        m.box(end-2*r-.51,h,d+.39,end+.47,h+.37,3.14,steel)
    m.part("rod")
    m.box(pin-.09,y-.26,d+.09,end+.11,y+.26,d+.34,trim)
    m.box(pin+.46,y-.11,d+.025,end-.44,y+.11,d+.11,steel)
    m.disc(pin,y,.54,d,d+.68,"bolt",steel,steps=5)
    m.disc(end,y,.43,d+.016,d+.46,"pin",steel,steps=5)
    m.part("piston")
    m.box(end-.55,y-.51,d+.375,end+.56,y+.51,d+.68,"steel",north="rib")
    m.part("rotor")
    m.box(pin-.33,y-.31,d+.64,pin+.33,y+.31,3.23 if north else (2.27 if m.lab else .91),steel)
    m.part("body")
    # Insulated link and two riveted bands on the exhaust side. Keep the rear FE outlet clear.
    for x0 in (3.17,13.48):
        m.box(x0,4.76,13.67,x0+.82,12.09,15.46,steel)
        for h in (5.21,10.43):
            m.box(x0-.28,h,14.01,x0+1.1,h+1.04,15.59,trim,south="bolt")
    if north:
        m.box(5.22,5.63,13.61,12.46,10.98,15.12,"rifle",south="heat_sink")
        if not turbo:
            m.box(12.04,13.46,4.67,16.52,14.92,10.75,"rifle",up="hatch_plate")
            m.box(12.28,14.87,5.06,16.26,15.27,8.64,"steel",up="crest")
        m.box(2.24,2.98,2.47,11.86,3.82,5.25,"rifle",north="range_strip")
    elif m.crew:
        # Large removable canopy, a painted air grille and sprung toggles.
        m.box(16.53,13.41,3.68,25.79,13.89,6.65,"blue",up="hatch_plate")
        for a in (16.71,24.49):
            m.box(a,12.31,2.11,a+1.18,13.96,3.89,"pale",north="clip")
            m.box(a+.21,11.76,2.16,a+.96,12.44,2.98,"steel",north="rib")
        m.box(16.83,13.47,9.81,24.95,13.83,12.68,"brass",up="rib")
        m.box(6.26,6.07,13.77,11.8,11.36,15.31,"steel",south="wrong_socket")
        m.box(5.16,4.44,13.21,12.69,5.67,15.18,"blue",south="fabric")
    else:
        # A C-shaped return line, one ceramic pedestal and asymmetric top ventilators.
        for z in (4.39,10.53):
            m.box(18.14,11.44,z,28.19,12.45,z+.98,"copper")
            for x0 in (19.16,23.36,26.98):
                m.box(x0,11.8,z-.11,x0+.61,12.73,z+1.12,"ivory")
        if not turbo:
            m.box(4.45,15,7.37,11.21,15.44,11.63,"steel",up="heat_sink")
        m.box(5.52,4.55,13.34,11.51,10.67,15.38,"steel",south="lab_coil")
        # An extravagant confidence meter and three independent annunciators.
        # All sit clear of the knife switch, actual ignition lamp and FE sockets.
        m.chamfer(17.94,10.25,2.13,30.77,14.46,5.28,"ivory",.64,"rib")
        m.disc(27.84,12.69,2.81,1.81,4.31,"steel","steel",steps=9)
        m.disc(27.84,12.69,2.49,1.47,2.18,"confidence","copper",steps=9)
        m.box(17.71,10.67,1.82,24.79,14.11,4.19,"ivory",north=note("hours" if turbo else "motor"))
        for i in range(3):
            x=18.41+2.17*i
            m.box(x,9.96,1.77,x+1.62,10.71,2.64,"steel",north="dead")
        # The springy aerial parks in this cup on the cantilever.
        m.collar(16.02,6.42,1.19,11.81,13.27,"steel","pin")
        m.collar(16.02,6.42,.97,13.24,13.64,"copper","pin")
        if turbo:
            for z in (5.96,9.35):
                m.box(13.18,13.74,z,17.04,14.33,z+.69,"steel",north="bolt")
            for x in (10.91,11.73):m.box(x,4.28,.78,x+.52,11.91,2.93,"copper",north="rib")
            m.box(4.31,5.78,15.07,12.95,10.29,15.76,"ivory",south=note("chief"))
        else:
            m.box(4.68,4.33,15.28,12.44,11.86,15.72,"ivory",south="switch_sheet")
            for x in (4.72,11.44):m.box(x,11.32,15.14,x+.87,12.34,15.79,"copper",south="pin")


def reserve(m):
    cell=m.kind=="cell"
    bank=m.kind=="bank"
    H=8.4 if cell else 13.7 if bank else 16.4
    x=1.23 if cell else 1.63
    trim=m.choose("brass","edge","ivory")
    steel=m.choose("rifle","blue","copper")
    # Fixed slot and two moulded terminals. The telltale can point the other
    # way without changing any of the ten independent capacity windows.
    m.box(x-.93,H-3.11,.59,x+.96,H+3.12,3.37,steel,north="tooth")
    m.box(x-.73,H-2.85,.44,x+.73,H+2.85,.66,"rubber",north="rib")
    m.plaque(x-.63,H+1.49,.34,1.26,1.22,"outlet","steel",.12)
    m.plaque(x-.63,H-2.71,.34,1.26,1.22,"inlet","steel",.12)
    for direction,key in (("current_in","emerald"),("current_out","ember")):
        m.part(direction)
        m.box(x-.81,H-.43,.12,x+.82,H+.43,.42,"rubber",north=key)
        for i in range(2):
            h=(.34+.31*i)*(1 if direction=="current_out" else -1)
            w=.55-.31*i
            m.box(x-w,H+h-.22,.075,x+w,H+h+.22,.31,key)
    m.part("body")
    if bank:
        # Bank frame is a pair of tall skids with a split heat sink and bus
        # on the rear, not an enlarged single battery housing.
        for a in (2.29,11.89):
            m.box(a,3.13,13.31,a+8.39,27.7,14.82,"rubber",south="heat_sink")
            for h in (4.17,25.71):
                m.box(a-.43,h,14.39,a+8.87,h+1.12,15.55,steel,south="rib")
        m.box(21.54,12.23,13.48,26.39,25.89,14.78,steel,south="counterweight")
        m.box(23.67,14.88,14.62,28.95,20.33,15.43,trim,
              south=m.choose("manual","mitten_drop","wrong_socket"))
        for a in (1.14,17.41):
            m.box(a,1.37,1.42,a+13.41,2.35,2.77,"steel",north="rib")
        for a in (.28,29.52):
            m.box(a,3.04,.81,a+2.19,5.52,4.49,"rubber",north="bolt")
        if m.crew:
            for a in (.09,28.79):
                m.chamfer(a,18.05,.32,a+3.12,27.29,2.86,"blue",.81,"stitch")
                m.box(a+.18,22.64,.15,a+2.94,26.47,.65,"edge",north="clip")
            m.box(9.77,29.47,.52,22.23,31.97,3.25,"steel",north="range_strip")
            for y in (16.4,26.34):
                m.box(30.87,y,3.7,31.94,y+1.34,13.32,"blue",east="rib")
        elif m.lab:
            m.box(5.08,19.41,14.74,16.56,24.62,15.64,"ivory",south=note("reserve"))
            for x in (5.24,15.49):
                m.box(x,23.89,14.57,x+.82,25.22,15.87,"copper",south="bolt")
            m.box(29.95,10.52,.46,31.76,26.61,3.24,"copper",north="coil")
            for y in (12.9,17.72,22.54):
                m.box(29.48,y,.29,31.99,y+1.14,4.23,"ivory",north="rib")
            m.box(29.77,25.93,.36,31.87,28.42,3.57,"steel",north="drive")
            m.box(30.94,13.28,4.61,31.98,26.89,12.48,"rubber",east="lab_coil")
        else:
            for a in (1.42,29.33):
                m.box(a,18.11,.74,a+1.25,28.43,3.54,"rifle",north="rib")
                for h in (19.63,25.88):
                    m.box(a-.31,h,.42,a+1.56,h+1.38,3.98,"brass",north="bolt")
            m.box(30.79,14.8,4.64,31.97,24.82,12.71,"rifle",east="expedition")
            m.box(31.52,23.79,3.99,31.95,25.21,13.45,"steel")
            for a in (3.49,26.81):
                m.box(a,28.42,.51,a+1.61,31.99,14.31,"rifle",north="bolt")
            m.box(12.57,29.14,.42,19.43,31.32,1.13,"steel",north="range_strip")
    elif not cell:
        for a in (3.17,11.68):
            m.box(a,12.27,12.11,a+1.15,25.49,15.18,steel)
        m.box(4.01,15.71,13.39,11.94,23.97,15.12,"steel",
              south=m.choose("heat_sink","manual","counterweight"))
        for a in (3.83,11.21):
            for h in (15.36,23.35):
                m.box(a,h,14.67,a+1.09,h+1.12,15.43,trim,south="bolt")
        if m.lab:
            # Thin tell-tube cap fixed to the offset flask.
            m.box(2.86,24.17,3.63,5.49,25.79,6.67,"ivory")
            m.box(3.43,25.79,4.41,4.91,28.46,5.87,"copper",north="rib")
            m.box(3.49,27.61,4.45,7.81,28.63,5.83,"copper")
            m.box(3.78,17.43,14.94,12.22,21.44,15.78,"ivory",south=note("charge"))
        elif m.crew:
            for a in (.41,13.79):
                m.box(a,19.23,.85,a+1.8,22.61,2.34,"edge",north="clip")
                m.box(a+.18,17.81,1.04,a+1.62,20.18,2.54,"blue")
        else:
            m.box(13.45,11.31,1.24,15.63,22.68,3.69,"rifle",north="rib")
            for h in (11.18,21.98):
                m.box(13.28,h,.62,15.77,h+1.34,4.06,"brass",north="bolt")
    else:
        m.box(2.42,11.57,11.77,13.19,13.17,13.89,steel,up="rib")
        if m.lab:
            m.box(4.13,12.63,10.36,11.81,13.64,14.33,"ivory",up=note("upgrade"))
        for a in (2.41,11.97):
            m.box(a,5.21,13.27,a+1.65,11.69,14.69,steel,south="rib")
            m.box(a-.11,9.36,14.13,a+1.87,11.08,14.93,trim,south="bolt")


def dynamo(m):
    # A scuffed rim and a proud counterbalance, both part of the existing flywheel.
    m.part("act")
    m.box(6.62,2.89,2.1,9.38,4.21,2.59,m.choose("brass","blue","copper"),north="rib")
    for x in (3.04,11.92):
        m.box(x,6.91,2.96,x+1.04,7.69,3.93,"steel",north="bolt")
    m.part("body")
    if m.crew:
        for x in (1.08,12.97):
            m.box(x,4.38,2.78,x+1.95,9.76,4.43,"blue",north="fabric")
            m.box(x+.16,9.11,2.59,x+1.79,10.71,3.42,"edge",north="clip")
    elif m.lab:
        for y in (4.97,6.88,8.79,10.7):
            m.box(13.24,y,2.98,15.57,y+.73,5.44,"copper")
        m.box(4.26,11.92,13.96,11.84,15.42,15.44,"ivory",south=note("crank"))
    else:
        m.box(.56,4.43,2.41,2.45,11.72,4.19,"rifle",north="rib")
        m.box(.46,9.95,2.09,2.54,12.04,3.31,"brass",north="bolt")
    m.box(2.44,12.18,12.53,13.55,14.08,14.84,"steel",south="rib")


def mains(Press):
    for series in SERIES:
        for kind in ("cell","battery","bank","generator","turbo","crank"):
            if series=="standard":
                continue  # iron_plant rebuilds the hull around the original controls.
            if series=="despicable" and kind in ("generator","turbo","cell","battery","bank"):
                continue  # iron_workshop.engine constructs the full hull around the cab.
            m=Press(series,kind)
            m.w=32 if kind in ("bank","generator","turbo") else 16
            m.h=32 if kind in ("bank","battery") else 16
            if kind in ("generator","turbo"):belt(m)
            elif kind=="crank":dynamo(m)
            else:reserve(m)
            path=lambda part:BASE/f"power/{series}_{kind}_{part}.json"
            stack=[]
            for key,parts in m.parts.items():
                if key in ("current_in","current_out","rod","piston"):moving(path(key),series,parts)
                else:attach(path(key),series,parts,16-m.w if key=="body" else 0)
                if not key.startswith("current"):stack.extend(parts)
            attach(path("kit"),series,stack,(16-m.w)//2,(16-m.h)//2)
