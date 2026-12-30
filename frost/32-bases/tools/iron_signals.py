"""Light mechanical instruments. Sliders, styli and shutters are bolted to
their existing moving part so no extra client animation state is needed.
The shallowest faces keep the same clearance when fitted into a wall.
"""
from iron_chassis import cast, rim
from iron_service import BASE, SERIES, attach


def trim(m):
    return m.choose("brass","edge","copper")


def trip(m):
    # A bridge slides between two spring blocks. The actual stop plunger sits
    # below this bridge, and the optional feeler extends from the wall plate.
    b=m.box
    for u in (4.39,10.48):
        b(u,5.51,11.27,u+1.16,10.57,12.41,"steel",north=cast(m,"rib"))
        b(u-.14,7.24,10.53,u+1.28,8.86,12.12,trim(m),north=cast(m,"wrap"))
        b(u+.14,9.53,11.13,u+1.02,10.41,11.54,trim(m),north=cast(m,"bolt"))
    m.part("act")
    if m.crew:
        b(5.71,7.28,10.68,10.29,8.72,11.08,"blue",north=cast(m,"lip"))
        b(7.67,7.96,9.91,8.65,8.94,10.52,"steel",north="clip")
    elif m.lab:
        b(5.93,7.32,10.19,10.07,8.68,11.3,"ivory",north="hazard")
        b(7.53,7.38,9.82,8.47,8.57,10.44,"copper",north="tooth")
    else:
        b(5.74,7.24,10.36,10.26,8.81,10.98,"rifle",north=cast(m,"lip"))
        for x in (6.2,8.86):b(x,7.48,10.09,x+.94,8.42,10.64,"brass",north=cast(m,"bolt"))


def beam(m):
    # Top and lateral light baffles leave a clear line out of the sliding optic.
    b=m.box
    if m.crew:
        b(6.11,10.52,9.41,9.89,11.58,12.27,"steel",north=cast(m,"lip"))
        b(6.89,11.24,9.86,9.11,12.07,13.07,"edge",up="cool")
        for u in (4.61,10.58):
            b(u,7,9.92,u+.81,9.01,11.57,"blue",north="clip")
    elif m.lab:
        for i,u in enumerate((3.93,10.97)):
            b(u,5.41,9.86,u+1.11,6.53,12.12,"copper",north=cast(m,"bolt"))
            b(u,10.87,9.93,u+1.11,11.96,12.07,"copper",north=cast(m,"corner"))
            if i:b(u+.23,11.61,10.06,u+.88,12.93,11.54,"lilac",north="gem")
        b(5.71,10.59,9.27,10.29,11.26,11.67,"ivory",north=cast(m,"lip"))
    else:
        b(4.72,10.77,8.59,11.28,11.58,13.08,"rifle",north=cast(m,"lip"),up="rib")
        for u in (4.32,10.92):
            b(u,6.31,9.59,u+.76,10.93,12.32,"rifle",north=cast(m,"rib"))
            b(u-.08,9.51,9.16,u+.84,10.43,10.28,"brass",north=cast(m,"corner"))


def watch(m):
    b=m.box
    # Upper and lower pivots conceal the narrow gap between the casting
    # and lens at either end of the actual 16 degree sweep.
    for y in (5.21,12.18):
        b(7.19,y,8.29,8.81,y+.85,10.74,"steel",north=cast(m,"lip"))
    if m.crew:
        b(5.21,12.83,8.19,10.79,13.91,13.19,"steel",north=cast(m,"lip"),up="cool")
        b(6.54,13.67,8.94,9.46,14.61,12.78,"edge",north="stitch")
    elif m.lab:
        b(11.82,9.37,8.89,13.38,13.38,10.56,"ivory",north=cast(m,"wrap"))
        b(11.53,12.77,8.46,13.67,13.68,10.71,"copper",north="tooth")
        b(4.54,13.51,7.04,11.29,14.52,11.84,"ivory",north=cast(m,"lip"),up="vents")
    else:
        b(2.94,13.84,7.54,13.86,14.55,13.38,"rifle",up="vents")
        for u in (3.15,12.01):
            b(u,9.21,8.97,u+.94,13.24,11.16,"rifle",north=cast(m,"rib"))
            b(u-.09,10.33,8.79,u+1.03,11.45,9.16,"brass",north=cast(m,"bolt"))
    m.part("act")
    for x in (6.5,8.73):
        b(x,11.87,7.48,x+.77,12.36,8.03,trim(m),north=cast(m,"lip"))


def geophone(m):
    b=m.box
    rim(m,4.42,5.33,10.49,11.58,11.98,.39,.91,cap=False)
    for u in (3.34,11.93):
        b(u,5.03,10.37,u+.71,10.68,11.72,"steel",north=cast(m,"rib"))
        for v in (5.18,9.19):
            b(u-.14,v,10.15,u+.85,v+.98,10.84,trim(m),north=cast(m,"bolt"))
    if m.lab:
        b(1.86,4.09,10.74,2.88,12.27,12.96,"cyan",north="cold_edge")
        for y in (4.23,11.25):b(1.67,y,10.49,3.21,y+.88,13.22,"copper")
    elif not m.crew:
        b(4.08,12.38,10.72,11.92,13.5,13.18,"rifle",north=cast(m,"lip"),up="rib")
    m.part("act")
    # Pen, nib and end rollers move together. No substitute graph over the glass.
    for u in (4.22,10.86):
        b(u,7.26,9.94,u+.92,8.56,10.55,"steel",north=cast(m,"corner"))
    b(7.54,7.33,9.64,8.46,8.26,10.03,trim(m),north=cast(m,"bolt"))
    b(7.82,9.07,9.99,8.18,9.94,10.4,m.choose("brass","hot","cyan"))


def moth(m):
    # Folded metal wings and a small balance weight opposite the actual
    # rotating needle. A pulse makes the whole escape wheel step forward.
    b=m.box
    for u,a in ((4.44,22.5),(10.05,-22.5)):
        b(u,6.93,11.17,u+1.51,10.94,12.31,trim(m),north=cast(m,"vane"),angle=a)
        b(u+.21,6.19,11.23,u+1.31,7.24,12.41,"steel",north=cast(m,"bolt"))
    if m.crew:b(6.96,10.49,11.56,9.04,11.81,13.13,"blue",north="stitch")
    elif m.lab:b(6.67,10.92,11.88,9.33,11.79,13.89,"ivory",north="tooth")
    m.part("act")
    b(7.86,7,10.73,8.14,8.48,11.22,"steel")
    b(7.59,6.82,10.44,8.41,7.59,11.24,trim(m),north=cast(m,"bolt"))
    b(7.64,7.99,10.41,8.36,8.61,10.89,"steel",north="pin")


def horn(m):
    # True diaphragm on bellows, clear of the separate pressure-sensitive
    # stop and the detachable radio and power pack at the two bottom corners.
    b=m.box
    if m.lab:
        for u in (4.23,10.78):
            b(u,13.64,6.13,u+.99,15.77,9.93,"copper",north=cast(m,"rib"))
            b(u-.17,15.02,6.01,u+1.16,15.94,7.86,"lilac",north="gem")
        b(12.88,8.09,6.01,14.54,13.29,9.14,"ivory",east=cast(m,"wrap"))
        b(13.13,8.38,5.67,14.31,12.92,6.19,"cyan",north="coil")
    else:
        for u in (2.16,12.21):
            b(u,7.11,4.82,u+1.63,12.27,10.66,"rifle",north=cast(m,"rib"))
            for y in (7.39,10.58):
                b(u+.12,y,4.51,u+1.51,y+1.36,5.09,"brass",north=cast(m,"corner"))
        b(3.21,14.56,4.84,12.79,15.48,10.04,"rifle",north=cast(m,"lip"),up="heat_sink")
    m.part("act")
    m.disc(8,9.69,1.34,4.23,4.91,cast(m,"pin"),"steel",steps=7)
    m.disc(8,9.69,.67,3.86,4.41,cast(m,"bolt"),trim(m),steps=5)


def sequencer(m):
    b=m.box
    c=trim(m)
    # A recessed scale between the two real sliding rods. The central cam
    # reaches each extreme before the small stops, never crossing the plunger.
    b(1.87,2.61,3.94,14.13,13.54,4.59,"steel",north=cast(m,"plane"))
    b(2.42,3.57,3.63,13.58,13.39,4.03,"steel",north=cast(m,"console"))
    b(4.44,4.18,3.21,11.56,9.54,3.54,"rubber",north=cast(m,"track"))
    for u in (3.77,11.61):
        b(u,4.06,3.14,u+.62,9.71,3.94,c,north=cast(m,"rib"))
        for y in (4.11,8.73):b(u-.16,y,2.91,u+.78,y+.94,3.49,c,north=cast(m,"corner"))
    for u in (2.68,10.64):
        b(u,2.06,3.47,u+2.68,3.31,4.29,c,north=cast(m,"grille"))
    b(4.16,9.43,3.12,11.84,9.91,3.86,c,north=cast(m,"lip"))
    if m.crew:
        b(3.28,13.53,5.08,12.72,14.64,12.53,"steel",up="cool")
        for u in (2.61,12.17):
            b(u,9.85,3.17,u+1.22,13.23,6.51,"edge",north="clip")
            b(u-.14,12.51,3.69,u+1.36,14.51,9.19,"steel",up=cast(m,"pin"))
    elif m.lab:
        b(3.92,13.79,4.76,12.08,14.91,11.61,"copper",up=cast(m,"grille"))
        for u in (2.08,12.42):
            b(u,13.49,3.04,u+1.5,15.46,6.27,"ivory",north=cast(m,"wrap"))
            b(u+.32,15.41,3.42,u+1.18,15.91,5.42,"cyan",up="gem")
    else:
        b(3.1,13.28,3.16,12.9,14.47,11.66,"rifle",north=cast(m,"lip"),up="heat_sink")
        for u in (1.39,13.29):b(u,3.25,3.36,u+1.32,12.97,6.21,"rifle",north=cast(m,"rib"))
    # Each side socket is left untouched. The two strips are front shoulders.
    for u in (.38,13.56):
        b(u,4.18,6.73,u+2.06,11.74,7.94,c,north=cast(m,"wrap"))
    m.part("act")
    for u in (4.97,9.69):
        b(u,5.94,2.32,u+1.34,7.73,3.29,c,north=cast(m,"corner"))
    b(7.54,6.43,1.94,8.46,7.35,2.51,c,north=cast(m,"bolt"))


def escape(m):
    b=m.box
    c=trim(m)
    b(1.71,2.51,8.16,14.29,13.49,8.61,"steel",north=cast(m,"plane"))
    b(3.82,3.48,7.37,12.18,12.11,7.97,"rubber",north=cast(m,"track"))
    for u in (4.34,10.87):
        b(u,3.4,6.06,u+.79,12.41,6.35,c,north=cast(m,"rib"))
        for y in (3.19,11.91):
            b(u-.55,y,5.64,u+1.34,y+.68,6.28,c,north=cast(m,"lip"))
    if m.crew:
        b(3.31,13.53,7.92,11.96,14.52,12.61,"steel",up="cool")
    elif m.lab:
        b(5.83,13.84,7.57,11.56,14.63,12.53,"ivory",up="lab_coil")
    else:
        b(2.64,13.68,8.11,13.36,14.55,11.21,"rifle",up="range_strip")
    m.part("act")
    # Caps move with the bail. A laboratory warning is part of the grip.
    for u in (2.25,12.37):
        b(u,6.81,.94,u+1.38,9.19,1.81,c,north=cast(m,"corner"))
        b(u+.21,7.51,.74,u+1.17,8.47,1.21,"steel",north=cast(m,"bolt"))
    for u in (5.27,10.22):b(u,6.63,1.26,u+.51,9.37,3.76,c,north=cast(m,"rib"))
    if not m.lab:b(5.75,6.98,1.21,10.25,9.02,1.62,"rubber",north=cast(m,"knurl"))


def snare(m):
    b=m.box
    c=trim(m)
    # Keep a low tread. The bail and both shoes remain part of the actual
    # sprung trap and lift together. The painted centre is different per shop.
    for u in (1.57,12.63):
        b(u,1.64,6.01,u+1.8,1.97,10.01,c,up=cast(m,"wrap"))
        b(u-.18,1.57,7.18,u+1.98,2.03,8.84,"steel",up=cast(m,"bolt"))
    for u in (1.39,10.57):
        b(u,.82,1.41,u+4.04,1.27,3.51,c,up=cast(m,"lip"))
    b(4.46,1.12,12.84,11.54,1.37,14.68,"steel",up=cast(m,"grille"))
    m.part("act")
    for x in (3.77,11.26):
        for z in (5.49,9.44):
            b(x,1.49,z,x+.97,2.04,z+1.07,c,up=cast(m,"corner"))
    for z in (5.81,9.85):
        b(5.79,1.41,z,10.21,1.81,z+.34,m.choose("brass","blue","copper"))


def notices(m):
    b=m.box
    c=trim(m)
    # Fully behind the three real pieces of paper and their separate pins.
    b(2.12,2.79,13.34,13.88,13.41,13.77,"steel",north=cast(m,"memo"))
    for u in (1.14,13.96):
        for y in (3.05,12.1):
            b(u-.19,y,12.66,u+1.09,y+1.26,13.34,c,north=cast(m,"corner"))
        if not m.lab:b(u,4.22,12.93,u+.9,12.22,13.29,"steel",north=cast(m,"rib"))
    # Upper binder and a short ledge for a spare chalk or pencil.
    for u in (1.14,10.63):b(u,13.5,12.61,u+4.23,14.61,13.28,c,north=cast(m,"lip"))
    b(10.73,2.41,11.87,14.39,2.96,13.16,"steel",north=cast(m,"lip"))
    b(10.99,2.96,12.12,13.31,3.34,12.56,m.choose("pale","hot","cyan"))
    b(13.31,3.01,12.18,13.71,3.29,12.51,"rubber")
    m.part("act")
    for u in (5.38,9.79):
        b(u,1.79,12.06,u+.83,2.76,12.66,c,north=cast(m,"bolt"))
    b(6.87,1.89,11.93,9.13,2.57,12.44,"rubber",north=cast(m,"knurl"))


def call(m):
    b=m.box
    c=trim(m)
    # Loose clearance around the moving card (7 degree swing) and push button.
    b(4.12,8.48,10.81,11.88,15.77,12.71,"steel",north=cast(m,"plane"))
    for u in (4.11,11.39):
        b(u,9.24,10.33,u+.5,15.46,11.45,c,north=cast(m,"rib"))
    b(4.42,15.45,10.18,11.58,15.91,12.38,c,north=cast(m,"lip"))
    if m.crew:
        for u in (1.42,12.47):
            b(u,10.75,10.93,u+2.11,12.73,11.53,"steel",north=cast(m,"corner"))
            b(u+.41,12.53,11.19,u+1.7,14.61,12.39,"blue",north="clip")
    elif m.lab:
        b(1.11,10.78,10.64,3.54,14.38,12.13,"ivory",north=cast(m,"wrap"))
        b(1.51,13.93,10.77,3.14,15.09,12.24,"copper",north="tooth")
        b(12.58,10.91,11,14.84,14.63,12.02,"ivory",north=cast(m,"rib"))
    else:
        for u in (1.32,12.67):
            b(u,10.83,10.91,u+2.01,13.88,12.04,"rifle",north=cast(m,"foot"))
    # Two opposed ears slide into the rim when pressed.
    m.part("act")
    for u in (4.46,10.87):b(u,4.93,8.48,u+.67,6.35,9.86,c,north=cast(m,"rib"))


def inlet(m):
    b=m.box
    c=trim(m)
    # The grid/motor transfer switch occupies the lower left. Keep the
    # actual direction arrow and the four-setting selector unobstructed.
    b(3.88,5.67,1.64,12.11,12.65,2.48,"steel",north=cast(m,"plane"))
    b(3.67,1.66,1.02,7.81,5.29,1.36,"steel",north=cast(m,"track"))
    for u in (3.53,7.72):
        b(u,1.38,.87,u+.42,5.53,1.76,c,north=cast(m,"rib"))
    b(8.81,.93,1.34,12.58,2.27,1.93,"steel",north=cast(m,"lip"))
    for u in (1.17,12.87):
        b(u,1.26,2.17,u+1.96,2.93,3.98,c,north=cast(m,"foot"))
        b(u-.14,13.69,3.21,u+2.1,14.53,6.66,c,north=cast(m,"lip"))
    if m.crew:
        b(.55,10.69,7.68,4.45,14.46,9.22,"steel",north=cast(m,"panel"))
    elif m.lab:
        # A separate backing for the spring joke. Clear of the real switch.
        b(.57,7.06,2.79,3.72,10.72,4.01,"steel",north=cast(m,"corner"))
        for u in (1.43,12.98):
            b(u,14.51,4.13,u+1.61,15.36,6.81,"ivory",up=cast(m,"bolt"))
    else:
        b(1.49,14.32,4.91,3.87,15.43,10.72,"rifle",up=cast(m,"grille"))
    m.part("knife")
    for u in (4.01,6.81):b(u,3.38,.26,u+.47,5.07,1.15,c,north=cast(m,"rib"))


def lamp(m):
    b=m.box
    if m.crew:
        # Lobed projector shell with two strap guides and four screws.
        for u in (1.31,13.14):
            b(u,6.98,4.31,u+1.55,10.61,6.38,"steel",north=cast(m,"foot"))
        for x,y in ((3.66,6.61),(3.66,11.01),(12.34,6.61),(12.34,11.01)):
            b(x-.48,y-.48,2.93,x+.48,y+.48,3.43,"steel",north=cast(m,"bolt"))
        b(5.71,13.78,3.96,10.29,14.93,7.34,"steel",north=cast(m,"lip"))
    elif m.lab:
        # Clamp only the tube ends. The prop is on the right pillar.
        for u in (2.24,12.16):
            for y in (4.17,11.13):
                b(u-.13,y,3.79,u+1.73,y+.77,4.56,"copper",north=cast(m,"lip"))
        b(2.36,5.06,4.19,3.88,11.44,5.18,"ivory",north=cast(m,"wrap"))
        b(12.12,5.07,4.14,13.57,8.41,5.09,"ivory",north=cast(m,"wrap"))
        b(4.21,12.34,2.48,11.79,13.66,3.24,"copper",north=cast(m,"lip"))
    else:
        for u in (2.27,12.93):
            b(u,3.13,2.97,u+.8,12.86,5.39,"rifle",north=cast(m,"rib"))
            for y in (2.93,11.73):
                b(u-.14,y,2.38,u+.94,y+1.07,3.77,"brass",north=cast(m,"corner"))
        b(2.19,12.78,2.11,13.81,13.58,3.18,"steel",north=cast(m,"lip"))
        # Two captive screws along the central guard, not on the glass.
        for x in (4.38,11.62):
            b(x-.37,7.59,2.55,x+.37,8.33,3.12,"brass",north=cast(m,"bolt"))


def distributor(m):
    b=m.box
    if m.crew:
        b(1.07,4.41,1.47,14.93,10.27,2.93,"steel",north=cast(m,"plane"))
        for u in (2.19,10.72):
            b(u,1.19,1.24,u+3.09,2.99,2.79,"blue",north=cast(m,"grille"))
    elif m.lab:
        b(3.25,3.13,2.27,12.75,12.71,4.08,"ivory",north=cast(m,"plane"))
        b(11.19,10.68,3.31,14.73,14.13,5.82,"ivory",north=cast(m,"corner"))
        b(1.84,9.19,3.78,3.36,13.18,6.33,"cyan",north=cast(m,"wrap"))
        b(1.61,12.53,3.43,3.56,13.77,6.45,"copper",north=cast(m,"lip"))
        for u in (3.51,10.87):
            b(u,3.64,2.12,u+1.62,5.18,3.28,"copper",north=cast(m,"bolt"))
    else:
        b(2.13,3.23,1.45,13.87,8.94,1.97,"rifle",north=cast(m,"console"))
        b(2.05,9.01,.97,13.95,9.67,1.54,"rifle",north=cast(m,"lip"))
        for u in (2.47,6.11,9.76,13.41):
            b(u,3.44,1.16,u+.31,8.75,1.86,"steel",north=cast(m,"rib"))
        for u in (1.21,13.41):
            b(u,9.67,2.36,u+1.38,12.49,3.44,"rifle",north=cast(m,"foot"))
    for i in range(3):
        # Source drawings count from the left. The renderer uses model X.
        b=m.part("lever"+str(i)).box
        x=8+(1-i)*m.choose(3.65,4.59,5.62)
        if m.crew:
            b(x-1.11,11.57,1.48,x+1.11,12.46,2.83,"blue",north=cast(m,"lip"))
            b(x-.89,12.51,1.16,x+.89,13.62,1.38,"rubber",north=cast(m,"knurl"))
        elif m.lab:
            y=13.54 if i==1 else 7.51
            for u in (x-1.42,x+.91):
                b(u,y-1.46,.86,u+.51,y-.94,1.41,"copper",north=cast(m,"bolt"))
        else:
            b(x-.58,5.97,.09,x+.58,6.62,.29,"steel",north=cast(m,"knurl"))


def meter(m):
    b=m.box
    c=trim(m)
    if m.crew:
        for u in (1.19,13.69):
            b(u,7.36,11.58,u+1.12,12.76,13.57,"blue",north=cast(m,"rib"))
        for u in (2.34,6.42,9.23,13.27):
            b(u,12.94,10.62,u+.88,13.82,11.91,"steel",north=cast(m,"bolt"))
        for u in (3.17,6.98,10.79):
            b(u,6.79,11.11,u+2.01,7.73,11.94,"steel",north=cast(m,"lip"))
    elif m.lab:
        rim(m,9.01,1.43,10.86,14.36,5.58,.27,.68)
        b(1.46,6.51,11.21,4.76,7.27,11.89,"ivory",north=cast(m,"lip"))
        for u in (1.34,4.47):
            b(u,7.26,11.02,u+.37,12.89,11.65,"copper",north=cast(m,"rib"))
        for u in (1.06,5.96):
            b(u,13.11,11.29,u+.69,13.8,11.74,c,north=cast(m,"bolt"))
    else:
        rim(m,1.94,6.78,10.73,7.93,13.74,.34,1.14)
        for u in (.53,13.83):
            b(u,2.38,11.46,u+1.64,12.91,12.34,"rifle",north=cast(m,"rib"))
        b(5.47,5.99,10.81,14.42,6.64,11.84,"rifle",north=cast(m,"lip"))
        for u in (.82,13.73):
            for h in (.48,13.31):
                b(u,h,11.18,u+1.48,h+1.48,11.53,c,north=cast(m,"bolt"))


def instruments(Press):
    makers=[trip,beam,watch,geophone,moth,horn,sequencer,escape,snare,notices,
            call,inlet,lamp,distributor,meter]
    for series in SERIES:
        if series=="standard":continue
        for make in makers:
            if make is horn and series=="despicable":continue
            kind=make.__name__
            m=Press(series,kind)
            make(m)
            def path(key):return BASE/"power"/f"{series}_{kind}_{key}.json"
            stack=[]
            for key,parts in m.parts.items():
                if not parts:continue
                attach(path(key),series,parts)
                stack.extend(parts)
            attach(path("kit"),series,stack,dz=-5 if kind in ("call","meter") else 0)
