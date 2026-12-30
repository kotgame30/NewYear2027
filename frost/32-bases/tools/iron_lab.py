"""The genuine two-stage console and the hydraulic instruments.
Moving parts deliberately use independent UV islands for every pointer and float.
"""
from iron_service import BASE, SERIES, attach, moving
from iron_workshop import preview_worker
from iron_captions import note
from iron_chassis import shield


def console(m):
    trim=m.choose("brass","edge","ivory")
    steel=m.choose("rifle","blue","copper")
    # Positive stops for the removable cartridge underneath the interlock.
    m.box(4.44,2.52,1.11,11.56,4.76,1.88,"rubber",north="grille")
    for x in (4.11,11.21):
        m.box(x,2.62,.76,x+.68,4.68,2.36,steel,north="tooth")
    m.box(4.37,5.17,2.34,11.63,7.83,3.8,steel,north="rib")
    m.disc(8,6.51,1.28,1.87,2.77,"bearing","steel",steps=7)
    for x in (4.24,10.94):
        m.box(x,9.12,1.33,x+.82,14.01,2.59,"steel",north="tooth")
        m.box(x-.11,13.11,1.01,x+.93,14.4,2.74,trim,north="bolt")
    # Two captive, contrasting parts. The lever can only clear the guard when armed.
    m.part("breaker")
    m.box(7.54,6.09,1.4,8.46,10.11,2.01,"steel",north="rib")
    m.disc(8,6.51,.79,1.19,1.93,"bolt",trim,steps=5)
    m.box(6.31,9.24,1.07,9.69,10.59,2.2,"knob")
    m.box(6.83,9.16,.85,9.17,10.67,1.1,"knob",north="hazard")
    m.part("safety")
    m.chamfer(4.57,8.58,.35,11.43,11.43,.78,"steel",.39,"hazard")
    m.box(6.81,8.62,.14,9.19,11.32,.42,"rubber",north="release")
    for x in (4.43,10.64):
        m.box(x,9.19,.25,x+.93,10.82,1.62,trim,north="rib")
    m.part("body")
    # Five independently extinguishing lamps follow the actual final seconds.
    m.box(4.44,14.05,2.28,11.56,15.77,4.61,"rubber",north="rib")
    for i in range(5):
        x=4.83+1.32*i
        m.plaque(x,14.48,2.08,1.03,.96,"dead","steel",.29)
        for k in range(i+1,6):
            m.part("seconds"+str(k)).plaque(x,14.48,1.97,1.03,.96,"ember","rubber",.14)
        m.part("body")
    # The insert is visible from the room and from the service side.
    for x in (1.72,12.77):
        m.box(x,3.79,11.11,x+1.52,5.11,14.11,steel,south="pin")
    m.box(4.21,6.84,12.11,11.79,10.27,13.47,"rubber",south="hazard")
    m.box(6.32,6.93,13.36,9.68,10.19,13.73,trim,south="split_pin")
    for x in (3.03,11.48):
        m.box(x,7.88,12.39,x+1.49,9.34,13.23,steel)
    if m.crew:
        # Split blue cradle and yellow glove-sized bumpers on the cassette rails.
        for x in (.47,12.93):
            m.chamfer(x,1.31,1.08,x+2.6,5.49,14.76,"blue",.66,"stitch")
            m.box(x+.19,3.61,.71,x+2.41,5.3,1.47,"shell",north="clip")
            m.box(x+.11,12.23,2.63,x+2.49,14.82,13.39,"blue")
        m.box(12.88,5.12,5.21,15.24,9.41,10.16,"steel",east="manual")
    elif m.lab:
        # Actual interlock is a paired knife and rail, distinct from the round prop.
        m.box(13.13,4.52,6.86,14.92,12.98,9.45,"cyan")
        for y in (5.16,7.31,9.46,11.61):
            m.box(12.88,y,6.46,15.44,y+.71,9.86,"copper")
        m.box(13.11,12.3,6.31,15.33,15.18,10.17,"ivory",up="lab_coil")
        m.box(.69,4.13,5.28,2.67,8.81,10.23,"ivory",west="counterweight")
    else:
        # Armour below the sight line. Leave air through the top of the cage.
        for x in (.44,12.77):
            m.box(x,.13,1.29,x+2.79,2.79,14.73,"rifle",north="bolt",south="bolt")
            m.box(x+.22,3.71,4.17,x+2.57,7.12,11.72,"rifle",west="heat_sink",east="heat_sink")
            m.box(x+.12,6.31,2.3,x+2.67,7.21,13.21,"brass")
        m.box(1.19,12.88,7.42,14.81,14.92,9.33,"rifle",up="rib")
    shield(m)
    return ("body","breaker","safety")


def float_gauge(m):
    # The liquid scales. This buoy does not; its physical thickness remains constant.
    x,y,z={"sluice":(12.7,3.31,3.72),"cistern":(12.81,2.56,1.37),
           "diffuser":(11.98,3.82,4.09)}[m.kind]
    m.part("buoy")
    m.box(x-.7,y-.21,z,x+.7,y+.25,z+.51,"steel")
    m.box(x-.52,y+.18,z-.04,x+.52,y+.64,z+.54,"brass",north="cold_edge")
    m.part("body")


def hydraulic(m):
    trim=m.choose("brass","edge","ivory")
    steel=m.choose("rifle","blue","copper")
    if m.kind!="booster":float_gauge(m)
    if m.kind=="cistern":
        # Tank windows depend on actual amount. The dry clamp is above the fill line.
        m.box(7.74,2.04,1.01,8.51,12.99,2.7,steel,north="rib")
        m.box(14.05,2.18,1.24,15.08,12.87,3.68,steel)
        for h in m.choose((3.11,11.41),(3.06,5.27,11.31),(3.18,8.04,11.29)):
            m.box(13.81,h,.84,15.46,h+.76,3.92,trim)
        if m.crew:
            m.box(.34,3.82,2.81,1.53,12.02,4.2,"blue",west="fabric")
        elif m.lab:
            m.box(.53,4.52,2.97,1.91,11.9,4.64,"copper")
            for y in (5.13,7.67,10.21):m.box(.33,y,2.45,2.23,y+.61,4.99,"ivory")
        else:
            m.box(.61,3.97,2.73,1.58,10.51,5.13,"rifle",west="tooth")
        return ("body",)
    if m.kind=="sluice":
        # The gauge above the handwheel measures delivery, not tank volume.
        m.part("pressure")
        m.box(5.85,11.58,3.33,6.15,13.16,3.63,"knob")
        m.box(5.64,11.38,3.12,6.36,12.06,3.66,"rubber",north="bolt")
        m.part("body")
        m.box(.79,4.43,3.94,1.56,10.87,6.31,steel)
        for y in (5.16,9.18):m.box(.57,y,3.57,1.89,y+1.06,6.46,trim,north="pin")
        m.box(10.49,3.18,3.19,14.04,3.77,5.37,trim,north="rib")
        m.part("act")
        m.box(5.72,10.38,.38,6.38,11.31,1.71,trim,north="cold_edge")
        return ("body","pressure","act")
    if m.kind=="diffuser":
        m.box(13.86,3.45,4.37,14.71,12.34,6.79,steel)
        m.box(8.13,3.42,4.01,14.13,4.12,5.41,trim,north="rib")
        for h in (4.53,10.76):
            m.box(13.58,h,3.99,15.08,h+1.13,7.07,trim,north="bolt")
        m.box(1.39,3.53,4.59,2.33,6.29,7.17,steel,west="pleat")
        m.box(1.69,4.04,4.11,3.32,5.95,6.39,"steel",north="filter_good")
        return ("body",)
    # A bright piston ring behind the front cheek follows the actual pump wheel.
    m.box(13.18,4.04,2.14,15.01,12.63,4.61,"rubber",north="tooth")
    for y in (4.43,10.67):
        m.box(12.92,y,1.68,15.28,y+1.47,4.84,steel,north="rib")
    m.part("ram")
    m.box(13.71,5.03,1.91,14.47,11.68,2.25,"pale")
    m.box(13.11,7.81,1.57,15.07,8.88,2.23,trim,north="bolt")
    m.part("act")
    m.box(10.77,7.84,1.02,11.81,8.86,2.22,trim,north="bolt")
    m.part("body")
    # Distinct fixed outlet cheeks leave clearance for mounting and rotating the wheel.
    if m.lab:
        m.box(.63,4.43,2.38,2.23,12.21,4.18,"cyan")
        for y in (4.87,6.84,8.81,10.78):m.box(.43,y,2.17,2.63,y+.61,4.34,"copper")
    elif m.crew:
        m.chamfer(.53,4.98,2.76,2.73,11.69,5.03,"blue",.63,"stitch")
        m.plaque(.63,7.51,2.47,1.91,1.88,"clip")
    else:
        m.box(.51,4.56,2.13,2.11,12.26,4.91,"rifle",north="rib")
        for y in (5.01,10.53):m.box(.28,y,1.93,2.46,y+1.16,5.2,"brass",north="bolt")
    return ("body","ram","act")


def sentry(m):
    # Compact original wall mount. Strengthen the two side bearings and give
    # the short muzzle a contrasting stationary sight and a genuinely recessed bore.
    trim=m.choose("brass","edge","ivory")
    steel=m.choose("rifle","blue","copper")
    for x in (1.38,12.56):
        m.box(x,3.53,5.91,x+2.06,11.45,10.23,steel,north="rib")
        m.box(x-.41,6.71,6.06,x+2.47,10,9.81,trim,west="bearing",east="bearing")
        m.box(x+.43,9.71,6.42,x+1.63,10.22,8.63,"steel")
    m.part("act")
    for x in (5.73,9.47):
        m.box(x,6.43,1.47,x+.8,8.21,3.38,trim)
    m.box(7.19,9.06,1.36,8.81,9.79,3.33,steel,north="cold_edge")
    m.box(7.13,4.96,1.64,8.87,5.62,3.42,"steel",north="rib")
    if m.crew:
        m.box(5.28,4.34,3.14,10.72,5.04,5.67,"blue",north="fabric")
    elif m.lab:
        for x in (5.01,10.43):m.box(x,5.79,3.16,x+.56,9.27,5.19,"copper")
    else:
        m.box(5.11,11.59,3.93,10.89,12.86,6.88,"rifle",north="range_strip")
    return ("body","act")


def watchmen(m):
    """Keep both operator bays outside the armed breaker's entire arc."""
    m.part("body")
    b=m.box
    drivers=[]
    for x in (2.12,13.88):
        b(x-1.83,5.48,.29,x+1.83,5.82,4.96,"blue",north="rib")
        b(x-1.74,5.81,2.14,x+1.74,11.12,2.5,"steel",north="vents")
        for dx in (-1.84,1.58):
            b(x+dx,5.63,.37,x+dx+.26,11.18,2.95,"steel",north="tooth")
        b(x-1.87,10.96,.21,x+1.87,11.84,4.11,"shell",north="stripe")
        b(x-1.54,11.75,1.04,x+1.54,12.37,3.98,"steel",north="vents")
        b(x-1.34,5.76,.13,x+1.34,6.12,.83,"edge",north="cold_edge")
        if x<8:drivers+=preview_worker(x,5.82,1.33,.60,"parting","classic","solo_clear","lip")
        else:drivers+=preview_worker(x,5.82,1.33,.60,"bristles","smith","duo_clear","lip")
    return drivers


def waterman(m):
    # A hand-operated clutch at the upper edge of the large wheel. Its fork
    # stops short of the pressure needle and the latch below the glass.
    b=m.part("body").box
    b(.32,8.96,3.47,1.04,13.72,6.52,"steel",west="tooth")
    b(.32,10.16,1.27,3.44,10.72,4.88,"steel",north="rib")
    b(3.43,10.46,2.29,4.57,10.72,4.88,"edge")
    b(.41,13.53,3.46,1.16,14.18,6.86,"edge",north="bolt")
    b(.37,10.68,1.19,.96,12.33,3.69,"blue",north="bolt")
    b(.84,10.76,.97,2.71,11.13,1.46,"steel",north="stripe")
    b(3.43,10.71,1.02,4.13,11.21,3.23,"blue",north="pin")
    return preview_worker(2.4,10.72,2.32,.68,"snorkel","plumber","duo_clear","lip")


def chemist(m):
    b=m.part("body").box
    b(2.02,10.77,1.12,7.37,11.08,7.93,"steel",north="rib")
    for x in (2.07,6.77):
        b(x,10.93,4.36,x+.53,14.87,6.41,"blue",north="tooth")
        b(x-.13,14.38,4.11,x+.66,15.11,6.64,"edge",north="pin")
    b(2.24,14.86,4.47,7.04,15.45,7.91,"shell")
    b(6.39,11.01,1.23,7.39,12.81,4.58,"steel",north="bolt")
    b(6.51,12.78,1.58,7.27,13.17,2.57,"hot")
    b(3.83,11.19,1.01,6.81,11.51,1.47,"edge",north="hazard")
    return preview_worker(4.57,11.09,2.94,.665,"tuft","scientist","duo_clear","lip")


def distillery(m):
    """Asymmetric pressure vessels and inventor's notes, clear of the actual gauges."""
    b=m.part("body").box
    if m.kind=="diffuser":
        # A bent copper neck in a two-post chemical stand.
        b(1.11,10.42,5.77,3.13,14.75,7.68,"cyan")
        for y in (10.91,13.76):
            b(.89,y,5.46,3.44,y+.62,7.99,"copper")
        b(1.67,14.56,6.21,2.71,15.68,7.23,"steel")
        b(1.71,15.04,6.23,7.26,15.71,7.26,"copper")
        b(6.45,12.51,6.21,7.29,15.23,7.32,"copper")
        b(2.03,11.09,3.31,7.78,14.83,5.76,"ivory",north=note("vapor"))
    elif m.kind=="sluice":
        b(.69,6.08,6.16,1.76,13.49,8.04,"cyan")
        for y in (6.11,8.09,10.07,12.05):b(.47,y,5.89,1.99,y+.58,8.31,"copper")
        b(.28,10.46,5.11,1.87,14.65,11.87,"ivory",west=note("tap_again"))
        b(.73,13.95,6.32,2.48,15.06,9.33,"steel",up="bolt")
    elif m.kind=="booster":
        b(.59,11.99,2.69,1.92,13.47,4.06,"steel")
        b(.57,12.96,2.76,1.81,13.88,8.87,"copper")
        b(.49,12.36,5.51,2.32,14.26,7.41,"pale",north="pin")
        b(.21,10.37,5.09,1.77,13.69,12.18,"ivory",west=note("pipe"))
    elif m.kind=="cistern":
        for x in (2.44,6.36):
            b(x,5.59,.88,x+.56,7.52,3.31,"copper")
        b(1.69,3.83,.56,7.73,6.73,1.27,"steel",north=note("water"))


def science(Press):
    for series in SERIES:
        if series=="standard":continue
        for kind in ("last_seal","cistern","booster","sluice","diffuser","sentry"):
            m=Press(series,kind)
            kit=(console if kind=="last_seal" else sentry if kind=="sentry" else hydraulic)(m)
            extra=[]
            if m.crew:
                if kind=="last_seal":extra=watchmen(m)
                elif kind=="sluice":extra=waterman(m)
                elif kind=="diffuser":extra=chemist(m)
            elif m.lab:
                distillery(m)
            path=lambda part:BASE/f"power/{series}_{kind}_{part}.json"
            for key,parts in m.parts.items():
                if key in ("body","act"):attach(path(key),series,parts)
                else:moving(path(key),series,parts)
            attach(path("kit"),series,[p for name in kit for p in m.parts[name]]+extra)
