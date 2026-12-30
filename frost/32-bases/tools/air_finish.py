"""Artwork for the four air devices, assembled by air_foundry.py.

The section liner, the swept return and the sleeve are construction solids
from air_foundry. Everything here goes on a *seat* on that shell. Moving
parts use the same local centres in AirRenderer and in the inventory.
"""
from manifold_art import *
from iron_workshop import preview_worker


def collars(m,d):
    # The dark split in a paired flange is a gasket, not an open crack.
    # The nut and its outer ear belong to *this* side of the joint.
    for u,v in product((1.59,14.41),repeat=2):
        face(m,d,u-.43,v-.43,.22,u+.43,v+.43,1.43,BRASS,HEX,STUD)
    # A lock wrapped over the flange is visible on the *outside* of
    # a coupled joint. Keep every fastener outside the chamfered aperture.
    for u in (.37,14.61):
        face(m,d,u,6.83,.21,u+1.02,9.17,1.56,ARMOUR,RIB)
        face(m,d,u+.08,7.48,.09,u+.94,8.52,1.77,m.choose(BRASS,STEEL,BRASS),STUD)
    if m.crew:
        for u in (1.02,13.92):
            face(m,d,u,11.44,.19,u+1.06,14.48,1.47,FRAME,GRIP)
            face(m,d,u+.17,11.1,.24,u+.89,11.96,1.67,STEEL,HUB)
    elif m.lab:
        for v in (2.91,10.72):
            face(m,d,.31,v,.17,1.22,v+2.35,1.52,BRASS,COIL)
            face(m,d,.19,v+.88,.34,1.12,v+1.47,1.65,FRAME,STUD)
    else:
        for u in (3.09,11.23):
            face(m,d,u,.32,.18,u+1.68,1.16,1.46,CAST,STEEL)
            face(m,d,u+.47,.24,.31,u+1.21,.86,1.61,STEEL,STUD)


def selectors(m,blower=False):
    """Three real selectors with the same central ray target.

    On the valve the pin of each arm lies 2.55 units above its trunnion.
    The rear edge of each handle clears both the ampoule and the spinner.
    """
    sides="lever" if blower else "lever_x"
    top="knob_top" if blower else "lever_y"
    for d in (4,5,1):
        # The little sector is an insert in the casting. Its bezel does
        # not intersect the roots of the rotating arms.
        index=("air_motor_" if blower else "air_hand_")+("l" if d==5 else "r")
        if m.crew:
            if blower:
                barrel(m,d,8,8,3.54,.87,2.52,FRAME,STEEL,n=7)
            else:
                face(m,d,4.69,5.08,.94,11.31,10.92,1.73,FRAME,SPINE)
                face(m,d,5.24,4.6,.88,10.76,11.4,1.86,ARMOUR,HEAT)
                for u,v in ((4.73,7.08),(10.47,7.08)):
                    face(m,d,u,v,.76,u+.8,v+1.84,1.67,STEEL,HUB)
            barrel(m,d,8,8,3.09,.73,.96,STEEL,index,n=9)
        elif m.lab:
            if blower:
                face(m,d,4.92,4.89,.94,11.08,11.11,2.36,BRASS,HEAT)
                face(m,d,5.24,5.21,.74,10.76,10.79,1.28,FRAME,index)
            else:
                face(m,d,4.89,6.73,.91,11.11,9.27,1.68,BRASS,COIL)
                face(m,d,6.47,4.98,1.04,9.53,11.02,1.73,BRASS,HEAT)
                barrel(m,d,8,8,2.84,.77,1.39,FRAME,index,n=7)
            for u,v in (((5.22,10.21),(10.78,5.79)) if blower else ((5.22,8.69),(10.78,7.31))):
                stud(m,d,u,v,.67,.67)
        elif blower:
            face(m,d,4.83,4.74,.90,11.17,11.26,2.35,CAST,PAINT)
            face(m,d,5.34,5.28,.72,10.66,10.72,1.09,FRAME,index)
            for u,v in product((5.22,10.78),(5.15,10.85)):stud(m,d,u,v,.65,.49)
        else:
            barrel(m,d,8,8,3.17,.77,1.81,CAST,index,n=9)
            for u in (4.39,10.84):
                face(m,d,u,5.38,.71,u+.77,10.62,1.71,STEEL,BAND)
                for v in (5.78,10.22):stud(m,d,u+.38,v,.59,.56)
        face(m,d,7.37,7.35,.49,8.63,8.65,1.62,STEEL,HUB)
        m.part(top if d==1 else sides)
        def limb(u,v,z,U,V,Z,k,f=None):
            # In top view positive local y points aft. Turn the handle
            # forward so that it agrees with the side indicator.
            if d==1:u,v,U,V=16-U,16-V,16-u,16-v
            face(m,d,u,v,z,U,V,Z,k,f)
        if not blower:
            limb(7.65,7.14,.24,8.35,10.68,.64,m.choose(BRASS,FRAME,BRASS))
            limb(7.35,9.8,.19,8.65,11.19,.67,m.choose(FRAME,SIGNAL,ARMOUR),GRIP)
            limb(7.61,10.15,.06,8.39,10.93,.44,STEEL,HUB)
            if m.lab:
                limb(5.83,10.29,.21,7.56,10.88,.58,BRASS)
                limb(5.16,9.93,.17,6.27,11.38,.63,SIGNAL)
            elif m.crew:limb(6.91,9.44,.27,9.09,9.91,.54,STEEL)
            else:limb(7.5,11.07,.2,8.5,11.52,.62,SIGNAL)
        elif m.crew:
            limb(7.23,7.06,.21,8.77,10.56,.59,ARMOUR,RIB)
            limb(6.56,9.78,.17,9.44,11.22,.58,SIGNAL)
            limb(7.4,9.64,.11,8.6,11.33,.63,FRAME,GRIP)
        elif m.lab:
            limb(7.64,7.09,.18,8.36,10.86,.62,BRASS)
            limb(6.72,10.04,.18,8.39,10.92,.58,STEEL)
            limb(5.95,9.87,.14,7.29,11.13,.53,FRAME,COIL)
            limb(5.46,9.62,.11,6.94,11.39,.65,SIGNAL)
            limb(7.44,9.96,.14,8.56,11.03,.61,FRAME,STUD)
        else:
            limb(7.57,7.13,.24,8.43,10.68,.64,STEEL)
            limb(7.13,9.23,.18,8.87,11.19,.57,RUBBER,GRIP)
            limb(7.24,10.29,.12,8.76,11.21,.61,SIGNAL)
        limb(7.21,7.21,.09,8.79,8.79,.65,STEEL,HUB)
        m.part("body")


def bed(m):
    b=m.box
    for x in (1.33,11.96):
        b(x,0,2.12,x+2.71,1.29,13.81,RUBBER,down=GRIP)
        b(x-.38,.88,1.39,x+3.09,1.83,14.47,ARMOUR,north=HUB,south=HUB)
        for z in (2.14,12.42):
            b(x-.15,1.22,z,x+2.86,2.62,z+1.37,STEEL,up=BAND)
    b(2.22,1.39,4.24,13.78,2.34,11.76,FRAME)
    b(5.3,.57,5.36,10.7,2.67,10.64,ARMOUR,down=STEEL)
    b(5.81,.18,5.7,10.19,.94,10.3,STEEL,down=BAND)
    b(6.28,0,6.28,9.72,.44,9.72,RUBBER,down=PORT)


def hub(m):
    """The rear centre line is shared by the shaft and the electrical shoe.
    One and only one of the two cartridges closes the bearing in service.
    """
    barrel(m,3,8,8,3.33,1.17,4.61,CAST,STEEL,n=9)
    barrel(m,3,8,8,2.78,.98,1.27,FRAME,BORE,n=9)
    for u,v in ((5.07,8),(10.93,8),(8,5.03),(8,10.97)):
        stud(m,3,u,v,.79,.55)
    m.part("electrode")
    barrel(m,3,8,8,2.39,.39,1.05,ARMOUR,BAND,n=7)
    face(m,3,6.48,6.48,0,9.52,9.52,.47,RUBBER,PORT)
    m.part("coupling")
    barrel(m,3,8,8,2.55,.47,1.26,BRASS,HEX,n=7)
    for u in (5.57,9.58):face(m,3,u,7.25,.25,u+.85,8.75,1.17,STEEL,HUB)
    m.part("shaft")
    face(m,3,6.76,6.76,.17,9.24,9.24,.57,FRAME,AXLE)
    face(m,3,7.13,7.13,0,8.87,8.87,.34,STEEL,HEX)
    face(m,3,7.85,8.77,.03,8.15,9.21,.35,SIGNAL)
    # The filter insert projects out of the station. A dark empty slot
    # remains when no cartridge has been fitted.
    b=m.part("body").box
    b(5.87,11.27,10.93,13.82,14.66,14.36,m.choose(PAINT,ARMOUR,CAST),south=GRID)
    b(6.11,11.62,14.26,13.59,14.34,14.74,FRAME,south=MESH)
    for x in (6.16,12.77):
        b(x,11.46,14.14,x+.72,14.47,15.14,STEEL,south=HUB)
    b=m.part("filter").box
    if m.crew:
        b(6.87,11.71,14.36,12.77,14.27,15.17,ARMOUR,south=SPINE)
        for x in (7.91,9.82,11.73):
            barrel(m,3,16-x,12.94,1.01,.62,1.58,STEEL,"air_carbon",n=5)
        b(9.54,11.82,15.24,10.1,14.06,15.77,SIGNAL,south=GRIP)
    elif m.lab:
        b(6.87,11.96,14.51,12.77,13.96,15.34,AQUA,south=FROST)
        for x in (7.1,8.22,9.34,10.46,11.58):
            b(x,11.74,14.44,x+.46,14.17,15.68,BRASS,angle=22.5)
    else:
        b(6.92,11.82,14.39,12.72,14.16,15.28,MILK,south="air_carbon")
        for x in (7.12,11.87):b(x,11.83,14.73,x+.64,14.14,15.52,BRASS,south=COIL)
        b(8.42,12.42,15.17,11.22,13.56,15.74,FRAME,south=GRIP)
    m.part("body")


def north_case(m):
    # Deep motor bell, jacket ribs and a two-piece yoke on a removable sled.
    b=m.box
    barrel(m,2,8,8,5.76,5.29,9.31,PAINT,n=11)
    barrel(m,2,8,8,4.85,9.29,13.55,CAST,back=GRID,n=9)
    barrel(m,2,8,8,4.43,13.37,14.41,PAINT,back=FINS,n=9)
    for x in (2.58,11.94):
        b(x,2.01,4.13,x+1.48,8.56,12.06,ARMOUR)
        b(x-.19,1.87,3.7,x+1.67,2.79,12.94,STEEL)
        for z in (9.42,10.41,11.4,12.39):
            b(x-.34,4.67,z,x+1.79,11.49,z+.36,PAINT)
    # Insulated lift handles and the halved cover joint along the crown.
    b(3.21,10.59,4.4,12.83,13.39,10.17,PAINT,up=FINS)
    b(4.22,13.19,3.85,11.78,14.52,11.37,MILK)
    for x in (2.14,12.51):
        b(x,10.81,5.33,x+1.35,13.34,10.63,CAST)
        for z in (5.14,9.57):
            b(x+.12,12.67,z,x+1.25,15.43,z+1.26,STEEL,up=STUD)
        b(x+.15,14.78,6.14,x+1.2,15.57,9.89,RUBBER,up=GRIP)
    b(1.62,6.03,12.86,4.63,9.62,14.71,CAST,south="air_seal")
    b(11.57,6.01,12.97,14.26,9.65,14.81,ARMOUR,south=FINS)
    b(10.47,3.39,12.94,13.9,5.84,14.64,PAINT,south=WINTER)
    # Low front tray and two removable cheeks of the belt guard.
    b(3.48,.67,1.01,12.51,2.14,3.96,ARMOUR,north=SPINE)
    for x in (1.12,13.17):
        b(x,2.55,1.33,x+1.71,13.85,4.78,PAINT)
        b(x+.37,3.17,.51,x+1.36,12.94,1.69,CAST,north=HEAT)
        for y in (3.59,11.86):stud(m,2,x+.88,y,.33,.79)
    b(2.43,10.77,.36,5.71,13.6,1.96,CAST,north=FAN_NOTE)
    b(5.33,13.51,1.05,10.09,14.52,4.55,MILK,north=RIB)
    return 11.72,12.17,1.56


def crew_case(m):
    # The vacuum chamber drops down to a low flywheel casing at the back,
    # leaving a real covered work ledge at the existing operator's coordinates.
    b=m.box
    barrel(m,2,8,8,6.97,3.92,8.82,ARMOUR,n=13)
    barrel(m,2,8,8,6.32,8.66,11.55,PAINT,back=FINS,n=13)
    barrel(m,2,8,8,5.29,11.37,12.34,STEEL,back=GRID,n=9)
    b(1.21,2.11,9.06,14.79,10.37,14.49,ARMOUR,south=FINS)
    for x in (.93,12.23):
        b(x,1.76,2.09,x+2.84,4.62,13.29,FRAME)
        b(x+.15,2.86,3.53,x+2.69,4.29,12.87,STEEL)
        b(x+.39,1.92,13.13,x+2.45,3.87,14.81,PAINT,south=HUB)
        b(x+.13,4.19,11.02,x+2.71,5.07,14.42,SIGNAL)
    b(1.41,10.15,10.77,5.14,10.56,15.46,STEEL,south=RIB)
    b(1.44,10.46,10.92,5.12,14.91,12.37,FRAME,south=SPINE)
    b(1.49,14.87,10.77,5.39,15.51,14.73,PAINT,up=BAND)
    for x in (1.45,4.59):b(x,10.37,14.62,x+.52,11.86,15.41,STEEL,south=STUD)
    b(1.87,10.71,14.98,4.82,11.26,15.47,FRAME,south=STRIPE)
    b(2.94,11.01,14.89,3.74,11.59,15.31,SIGNAL,south=HUB)
    m.driver=preview_worker(3.28,10.56,13.52,.62,"safety","operator","duo_clear","lip",back=True)
    b(4.48,12.36,4.58,11.52,14.81,11.08,FRAME)
    for x in (1.42,12.49):
        b(x,11.86,4.02,x+2.09,14.38,11.47,ARMOUR)
        b(x+.47,13.66,4.06,x+1.62,15.11,10.34,STEEL,up=GRIP)
        b(x-.04,2.29,1.01,x+2.13,4.51,4.12,PAINT,north=HUB)
    # A two-eyed instrument carrier above the independent throat.
    b(2.18,11.71,1.24,13.82,13.69,1.96,STEEL,north=GRID)
    b(3.92,1.14,1.22,12.08,2.31,3.38,STEEL,north=GRID)
    for x in (4.11,9.71):b(x,1.26,.41,x+2.18,2.77,1.72,ARMOUR,north=SPINE)
    for x in (.89,13.46):
        b(x,4.77,1.18,x+1.65,11.96,4.06,FRAME)
        b(x-.08,6.87,.34,x+1.73,9.23,1.48,STEEL,north=HEAT)
        b(x+.27,7.24,.11,x+1.38,8.67,.67,SIGNAL,north=HEX)
    return 11.72,12.17,1.56


def lab_case(m):
    # An offset vessel on twin insulators. A copper winding bridges into a
    # crooked condenser, with a second smaller return on the other shoulder.
    b=m.box
    barrel(m,2,8.76,8.21,5.34,5.08,13.72,PAINT,back=FINS,n=11)
    b(1.83,2.07,5.56,12.33,6.29,13.93,FRAME)
    b(7.28,4.45,10.07,14.74,12.13,14.03,ARMOUR,south=GRID)
    b(1.58,5.03,8.06,6.33,12.39,13.27,CAST)
    b(3.43,11.42,3.46,12.12,14.17,10.76,ARMOUR,up=RIB)
    b(2.01,5.66,12.48,4.54,10.46,14.73,BRASS,south=COIL)
    b(2.59,9.68,12.64,3.99,13.59,14.39,AQUA,south=FROST)
    for j in range(5):b(2.02,9.63+j*.86,12.29,4.56,10.01+j*.86,14.77,BRASS,angle=-22.5)
    b(1.94,13.23,11.04,4.84,14.44,14.33,FRAME,up=HUB)
    b(2.91,13.77,10.97,3.76,15.91,12.04,SIGNAL,up=STUD)
    b(11.68,5.46,13.31,14.37,10.74,14.78,BRASS,south=GRID)
    b(10.19,2.22,12.85,13.89,5.14,14.98,CAST,south=FAN_NOTE)
    for x in (1.91,12.1):
        b(x,11.83,5.15,x+2.09,13.8,11.1,ARMOUR)
    b(1.73,12.43,3.44,3.76,14.31,10.87,BRASS,up=HEAT)
    b(2.12,13.59,4.63,3.37,15.64,9.72,AQUA,up=FROST)
    for z in (4.59,5.72,6.85,7.98,9.11):
        b(1.63,13.62,z,3.86,15.79,z+.42,BRASS)
    # Short bent crown and long eccentric front feed.
    b(1.37,3.24,1.19,2.87,13.69,3.82,FRAME)
    b(1.64,3.69,.67,2.55,13.29,1.42,AQUA,north=FROST)
    for y in (3.42,5.11,6.8,8.49,10.18,11.87):
        b(.89,y,.31,3.28,y+.65,1.92,BRASS,angle=-22.5)
    b(2.78,10.79,.38,5.31,13.51,1.96,FRAME,north=PLATE)
    b(6.26,13.26,.79,11.29,14.3,3.63,BRASS,north=COIL)
    b(12.32,11.79,3.86,14.09,14.84,10.86,BRASS,up=SPINE)
    b(12.62,13.62,6.27,13.89,15.63,10.46,FRAME,up=GRIP)
    b(12.38,14.94,8.26,14.13,15.95,9.92,SIGNAL,up=HUB)
    b(13.13,2.42,1.06,14.62,11.51,4.03,CAST,north=FINS)
    for y in (3.32,8.63):b(12.93,y,.56,14.82,y+.71,2.06,BRASS)
    return 11.72,12.17,1.56


def spinner(m):
    # Outer shape follows the flange while the rotor turns inside a round
    # bellmouth. Two crossed struts hold the bearing just *behind* the fan.
    b=m.box
    case=m.choose(ARMOUR,STEEL,CAST)
    trim=m.choose(STEEL,FRAME,BRASS)
    barrel(m,2,8,8,6.17,4.23,5.61,case,MESH,n=13)
    for angle in (-45,45):
        b(7.53,1.94,3.61,8.47,14.06,4.51,FRAME,angle=angle)
    b(6.89,6.89,2.91,9.11,9.11,4.64,STEEL,north=HUB)
    hoop(m,2,8,8,6.74,1.13,1.03,4.68,case,17)
    hoop(m,2,8,8,6.09,.46,.91,1.34,trim,19)
    b=m.part("rotor").box
    for i in range(4):
        def wing(x,y,X,Y,z,Z,k,angle=0,f=None,root=False):
            for _ in range(i):x,y,X,Y=-Y,x,-y,X
            b(8+x,8+y,z,8+X,8+Y,Z,k,north=f or k,angle=angle,pivot=(8,8,2.54) if root else None)
        if m.crew:
            # Eight vanes, with a second set of imbricated dark shoulders.
            wing(-.56,.64,.56,4.03,2.38,3.12,ARMOUR)
            wing(-.85,2.93,1.06,4.87,2.23,3.02,STEEL,-22.5,BLADE)
            wing(-.38,.96,.48,4.91,2.44,3.29,PAINT,45,STEEL,True)
            wing(-.84,3.2,.89,4.6,2.31,3.16,STEEL,45,BAND,True)
        elif m.lab:
            if i&1:
                wing(-.42,.48,.42,4.19,2.31,3.03,BRASS)
                wing(-.87,2.49,.62,4.68,2.17,2.83,ARMOUR,22.5)
                wing(-.85,3.51,.83,4.52,2.09,2.72,SIGNAL,22.5)
            else:
                wing(-.71,.56,.67,3.83,2.48,3.22,BRASS)
                wing(-1.61,1.92,.93,4.52,2.28,3.11,MILK,22.5,BLADE)
                wing(-1.27,3.86,.74,4.67,2.19,2.74,BRASS,22.5)
        else:
            # A broad pitched blade, a folded back edge and a single
            # painted timing tip for finding the direction at low rpm.
            wing(-.63,.43,.69,3.75,2.33,3.18,STEEL)
            wing(-.84,1.54,1.54,4.58,2.16,3.12,MILK,-22.5,BLADE)
            wing(-.12,4.04,1.68,4.64,2.07,2.73,SIGNAL if not i else BRASS,-22.5)
    barrel(m,2,8,8,1.38,1.63,3.11,case,HUB,n=7)
    b(7.49,7.49,1.45,8.51,8.51,1.76,STEEL,north=HEX)
    b(7.69,8.67,1.32,8.31,9.26,1.75,SIGNAL)
    b=m.part("body").box
    for x in (2.43,12.86):
        for y in (6.06,9.94):
            b(x,y-.51,.48,x+.71,y+.51,1.91,trim,north=STUD)
    # Guard louvres are not blades of the fan. They trail pressure instead
    # of shaft rpm and swivel away from the aperture when the flow reverses.
    b=m.part("louver").box
    b(3.08,7.83,.41,12.92,8.13,1.11,trim,north=FINS)
    b(3.23,8.09,.26,12.77,8.28,.83,case,north=BAND)
    if m.crew:b(6.93,7.58,.24,9.07,8.31,.66,ARMOUR,north=STRIPE)
    elif m.lab:b(8.93,7.68,.22,10.13,8.29,.49,SIGNAL)
    m.part("body")


def shaft_windows(m):
    # A geared witness, on both flanks so it can still be seen when a
    # complete pipe covers the impeller. The transparent aperture is empty
    # geometry. The coloured sector moves with the *shaft*, not pressure.
    for d in (4,5):
        x,y=(12.78 if d==4 else 3.22),5.66
        barrel(m,d,x,y,2.31,.64,2.72,ARMOUR,STEEL,n=7)
        barrel(m,d,x,y,1.91,.54,.79,FRAME,BORE,n=7)
        m.part("witness")
        face(m,d,x-1.71,y-.24,.29,x+1.71,y+.24,.49,STEEL,BAND)
        face(m,d,x-.24,y-1.71,.21,x+.24,y+1.71,.53,BRASS)
        face(m,d,x-.62,y+.82,.15,x+.62,y+1.62,.44,SIGNAL)
        face(m,d,x-.54,y-.54,.08,x+.54,y+.54,.69,FRAME,HUB)
        if m.lab:face(m,d,x+.84,y-.39,.12,x+1.53,y+.39,.51,PAINT,STUD)
        m.part("body")
        # A separate mechanical flow direction flag. Turning the bypass
        # can change the arrows while the witness continues in one sense.
        u=8
        face(m,d,u-2.67,11.64,.72,u+2.67,13.54,2.84,FRAME,SPINE)
        for key,t in (("intake",FORWARD),("exhaust",RETURN)):
            m.part(key)
            q=t if d==4 else (t,(1,0,0,1))
            face(m,d,u-2.37,11.83,.48,u+2.37,13.35,.93,FRAME,q)
        m.part("body")
        # Service pipework leads into the two sight glasses, independent
        # of the drive. The sight glasses remain charged after switch-off.
        x=3.22 if d==4 else 12.78
        face(m,d,x-1.38,3.48,.63,x+1.38,12.57,2.88,ARMOUR,BORE)
        for u in (x-1.36,x+1.05):
            face(m,d,u,3.93,.19,u+.31,12.14,.91,m.choose(BRASS,STEEL,BRASS))
        for v in (3.32,11.94):
            face(m,d,x-1.51,v,.11,x+1.51,v+.84,1.46,FRAME,BAND)
        for i in range(1,7):
            v=4.09+i*7.89/7
            face(m,d,x-1.21,v,.06,x-(.43 if i%2==0 else .73),v+.11,.39,MILK)
        face(m,d,x+.61,4.09,.14,x+.72,11.89,.36,TRIM)
        for i,colour in enumerate(("frost","resin","frail","mist"),1):
            m.part("mix"+str(i))
            face(m,d,x-1.03,4.09,.26,x+1.03,11.98,.67,"air_"+colour)
        m.part("meniscus")
        face(m,d,x-.89,4.07,.15,x+.91,4.28,.41,TRIM,FROST)
        m.part("body")


def dial(m,part,x,y,r,tile):
    barrel(m,2,x,y,r,.55,2.03,FRAME,STEEL,n=9)
    barrel(m,2,x,y,r*.89,.35,.76,STEEL,tile,n=9)
    needle(m,part,x,y,r*.79,.35,m.choose(SIGNAL,ARMOUR,FRAME))
    return rest_pointer(m,part,x,y)


def adapter(m):
    # The blower steps out of the round bell to a shallow square neck.
    # This rim covers all four sides of the 11.6-wide mating duct, without
    # boxing in the instruments or turning the face into a solid plate.
    b=m.box
    for x in (1.05,13.8):
        b(x,2.19,0,x+1.15,13.81,1.46,FRAME,north=HEAT)
    for y in (1.1,13.8):
        b(2.04,y,0,13.96,y+1.1,1.39,FRAME,north=RIB)
    for x,y in product((1.37,13.06),(1.36,13.07)):
        b(x,y,.23,x+1.57,y+1.57,2.37,ARMOUR,north=HUB)
    if m.crew:
        # The four curved rolls share their centre with the bell. The
        # lower pair also bears the central run lamp.
        for x in (1.59,12.71):
            for y in (1.79,11.28):
                b(x,y,.41,x+1.7,y+2.93,2.54,STEEL,north=BAND)
        for y in (1.13,13.97):
            b(3.03,y,.36,12.97,y+.86,2.21,PAINT,north=BAND)
    elif m.lab:
        for x in (1.45,13.45):
            b(x,2.17,.36,x+1.1,13.33,1.48,BRASS,north=COIL)
        for y in (2.31,12.73):
            b(3.18,y,.43,4.89,y+.81,1.94,SIGNAL,north=STUD)
    else:
        for x in (1.46,13.74):
            b(x,2.06,.16,x+.8,13.94,1.34,PAINT)
        for y in (1.32,13.87):
            b(2.39,y,.17,13.61,y+.81,1.31,PAINT)
        for x,y in product((2.46,13.54),(2.28,13.72)):
            stud(m,2,x,y,.07,.63)


def blower(m):
    adapter(m)
    bed(m);hub(m)
    x,y,r=m.choose(north_case,crew_case,lab_case)(m)
    spinner(m);shaft_windows(m);selectors(m,True)
    arrows=dial(m,"rpm",x,y,r,SPEED)
    if m.crew:arrows+=dial(m,"quantity",4.28,12.17,1.56,LEVEL)
    b=m.box
    b(4.32,1.64,.52,11.68,2.91,1.97,FRAME,north=GRID)
    pilot(m,6.71,2.43,.17,2.58,1.22)
    b(6.09,12.31,.55,9.91,14.36,1.58,FRAME,north=GRID)
    b=m.part("bypass").box
    b(6.33,12.57,.18,9.67,13.61,.87,SIGNAL,north=STRIPE)
    # A missing cartridge leaves a blue-black slot. No phantom filter or
    # Create shaft in the item, which is an idle, empty motor.
    kit=[q for key in ("body","rotor","electrode","witness","sign_off")
          for q in m.parts[key]]
    for dy in (-1.94,1.94):kit+=P.move(m.parts["louver"],dy=dy)
    return kit+idle_linkage(m,45)+arrows+getattr(m,"driver",[])


def tilt(d,angle):
    return dict(angle=angle if not d&1 else -angle,axis=("y","z","x")[d//2])


def service(m,d,straight=False):
    """Pressing on a closed face only. The shoe and the direction cleats
    sit INSIDE the edge rail. A neighbouring tee can be capped on every
    non-port face without closing its own lumen.
    """
    if straight:
        # Straight master runs along Z. U is always the longitudinal axis.
        def rail(u,v,z,U,V,Z,k,f=None,angle=0):
            if d in (0,1):u,v,U,V,angle=v,u,V,U,-angle
            face(m,d,u,v,z,U,V,Z,k,f,**tilt(d,angle))
        if m.crew:
            # Segmented armour and one deep, clamped pressure trough.
            rail(1.09,3.54,1.48,14.91,12.46,1.94,PAINT,BAND)
            for u in (1.24,10.68):
                rail(u,4.85,1.21,u+4.08,11.15,1.76,ARMOUR,RIB)
            rail(4.63,5.54,1.31,11.37,10.46,1.72,STEEL)
            rail(5.15,6.48,1.05,10.85,9.52,1.42,FRAME,"air_needleway")
            for u in (4.38,10.65):
                rail(u,6,.86,u+.97,10,1.41,FRAME,GRIP)
                rail(u+.08,7.59,.67,u+.89,8.41,1.13,STEEL,HUB)
            rail(6.26,9.63,1.09,9.74,10.36,1.51,SIGNAL)
        elif m.lab:
            # A return capillary above and a hand-wound current trace below.
            rail(1.14,3.87,1.12,14.86,4.73,1.94,BRASS,COIL)
            rail(1.09,4.71,1.37,14.91,5.21,1.92,AQUA)
            rail(1.16,11.57,1.36,14.84,12.27,1.92,BRASS)
            rail(3.63,6.26,1.34,12.37,10.84,1.91,CAST,SPINE)
            rail(5.18,6.59,1.05,10.82,9.41,1.61,FRAME,"air_needleway")
            for u in (3.39,11.64):
                rail(u,6.01,1.06,u+.97,11.59,1.94,BRASS)
                rail(u+.03,7.53,.84,u+.94,8.44,1.29,FRAME,STUD)
            for u in (3.43,6.15,8.87,11.59):
                rail(u,3.37,.86,u+.58,5.51,1.65,BRASS,angle=-22.5)
            rail(5.59,9.94,1.01,10.41,10.51,1.64,SIGNAL)
        else:
            # A folded seam, longitudinal angle stock and two brass dogs.
            for v in (3.32,12.11):
                rail(1.15,v,1.23,14.85,v+.57,1.95,ARMOUR)
            rail(3.62,5.08,1.37,12.38,10.92,1.94,PAINT,CAST)
            rail(4.37,6.37,1.17,11.63,9.63,1.57,STEEL,BAND)
            rail(4.79,6.79,1.05,11.21,9.21,1.47,FRAME,"air_needleway")
            for u in (4.02,11.05):
                rail(u,5.63,.93,u+.93,10.37,1.52,BRASS)
                rail(u+.12,7.62,.76,u+.81,8.31,1.08,STEEL,STUD)
        return
    if m.crew:
        barrel(m,d,8,8,3.41,1.33,1.97,ARMOUR,STEEL,n=7)
        barrel(m,d,8,8,2.77,1.14,1.47,FRAME,BORE,n=7)
        for u in (4.36,10.68):
            face(m,d,u,6.62,.85,u+.96,9.38,1.68,ARMOUR,GRIP)
            stud(m,d,u+.48,8,.74,.72)
    elif m.lab:
        face(m,d,4.97,4.93,1.32,11.03,11.07,1.93,BRASS,HEAT)
        face(m,d,5.56,5.41,1.11,10.44,10.59,1.61,FRAME,BORE)
        for x,y in ((5.21,10.96),(10.79,5.04)):stud(m,d,x,y,.91,.86)
    else:
        face(m,d,4.84,4.78,1.38,11.16,11.22,1.96,ARMOUR,PAINT)
        face(m,d,5.31,5.28,1.19,10.69,10.72,1.64,STEEL,BAND)
        face(m,d,5.6,5.58,1.04,10.4,10.42,1.39,FRAME,BORE)
        for x,y in product((5.15,10.85),repeat=2):stud(m,d,x,y,.98,.52)


def elbow(m,d):
    # The canonical north-to-east elbow has two flat cheeks, and two
    # radial faces at the outer return. The inner throat has no decorations.
    if d in (0,1):
        def arc(u,v,w,h,z,Z,k,angle=0,front=None):
            if d==0:v,angle=16-v,-angle
            face(m,d,u-w/2,v-h/2,z,u+w/2,v+h/2,Z,k,front,**tilt(d,angle))
        # Tangents to the outside of the bend. The feet extend *into* the
        # metal at the back. A trapped air gap behind a rib is not a bond.
        for i,(u,v,w,h,ang) in enumerate(((3.32,3.26,1,4.41,0),
                            (3.91,6.81,1.04,3.44,-22.5),(5.96,9.79,1.13,4.52,-45),
                            (9.17,11.94,3.96,1.05,22.5),(12.95,12.65,3.94,1.05,0))):
            arc(u,v,w,h,.98+.04*(i&1),1.99,m.choose(ARMOUR,STEEL,BRASS),ang)
            if i in (0,2,4):arc(u,v,.78,.78,.77,1.23,FRAME,front=STUD)
        arc(11.62,3.97,3.17,3.11,1.23,1.99,CAST,front=RUN_NOTE)
        if m.lab:
            arc(12.32,7.13,.77,3.69,1.07,1.94,SIGNAL)
            arc(9.33,3.83,1.91,.73,1.11,1.94,AQUA)
        elif m.crew:
            arc(12.56,7.46,1.15,3.43,1.06,1.97,FRAME)
            arc(12.56,7.46,1.31,.84,.83,1.42,SIGNAL)
        service(m,d)
    else:
        # On the curved faces use a wide cinching belt in the *local*
        # tangent plane. It must not be mistaken for a direction gauge.
        face(m,d,6.34,3.52,.68,9.66,12.48,1.74,m.choose(CAST,FRAME,BRASS),"air_seam")
        for v in (3.62,11.52):
            face(m,d,6.15,v,.57,9.85,v+.86,1.39,STEEL,BAND)
            stud(m,d,8,v+.42,.48,.67)


def duct(m,joints,used):
    for name,ports in joints.items():
        if name not in used:continue
        m.part(name)
        for d in ports:collars(m,d)
        for d in range(6):
            if d in ports:continue
            if name=="bend":
                elbow(m,d)
                continue
            service(m,d,name=="body")
            if name in ("wall","cap"):
                # Blind end, not a grille. The seam stands proud of
                # the central test well, not across the path of a flag.
                for v in (3.49,11.88):face(m,d,4.29,v,1.14,11.71,v+.63,1.96,STEEL,BAND)
            elif name!="body":
                # Spring brackets radiate toward *actual* neighbouring
                # ports. The return is never decorated as a straight run.
                local=((3,2,4,5),(2,3,4,5),(0,1,4,5),(0,1,5,4),(0,1,3,2),(0,1,2,3))[d]
                for i,port in enumerate(local):
                    if port not in ports:continue
                    a,b=(1.16,4.99) if i%2==0 else (11.01,14.84)
                    l,r=(7.09,8.91)
                    if i<2:face(m,d,l,a,1.23,r,b,1.97,CAST,SPINE)
                    else:face(m,d,a,l,1.23,b,r,1.97,CAST,SPINE)
    b=m.part("steps").box
    for x in (4.32,11.29):b(x,1.92,2.12,x+.39,14.08,2.3,ARMOUR)
    for y in (3.78,10.15):
        b(4.26,y,2.16,11.74,y+.59,2.44,STEEL,south="air_tread")
        for x in (4.32,11.27):b(x,y-.07,2.22,x+.41,y+.66,2.52,FRAME,south=STUD)
    b=m.part("rip").box
    b(5.32,5.53,.51,10.68,10.47,1.27,RUBBER,north="breach")
    b(5.11,7.94,.37,9.33,8.47,.84,STEEL,angle=22.5)
    b(8.99,5.88,.18,9.57,8.37,.63,BRASS,angle=-22.5)
    b=m.part("tail").box
    b(7.46,4.83,.03,8.54,8.12,.15,"air_flag")
    b(7.43,4.46,.01,8.57,5.33,.19,SIGNAL)
    b=m.part("arrow").box
    b(7.8,7.36,.74,8.2,8.22,1.68,STEEL)
    b(7.56,6.21,.56,8.44,8.67,.88,"air_flag")
    b(6.91,8.07,.53,9.09,8.74,.91,SIGNAL)
    b(7.14,8.68,.48,8.86,9.24,.88,SIGNAL)
    b(7.57,9.21,.46,8.43,9.76,.86,SIGNAL)
    return deepcopy(m.parts["body"])


def sidewalls(m,screen):
    """External pressure frame, with a different change of section at
    each series. Seats beneath the wall sleeve remain undisturbed."""
    for d in (4,5):
        if screen:
            if m.crew:
                # Two rolled chrome cheeks and an eye-shaped inspection port.
                for v in (2.76,10.43):
                    face(m,d,2.52,v,1.06,13.48,v+2.81,1.91,FRAME,SPINE)
                    face(m,d,4.36,v+.39,.81,11.64,v+2.42,1.37,STEEL,BAND)
                barrel(m,d,8,8,3.83,.78,1.63,ARMOUR,STEEL,n=9)
                barrel(m,d,8,8,3.21,.53,.91,FRAME,GRILLE_NOTE if d==4 else FEATHER,n=9)
                for u in (2.28,12.42):
                    face(m,d,u,6.1,.71,u+1.3,9.9,1.63,ARMOUR,GRIP)
                    face(m,d,u+.17,7.37,.46,u+1.13,8.63,.93,SIGNAL,HEX)
            elif m.lab:
                # Interlocked offset pipe and box of replacement vanes.
                face(m,d,3.42,2.28,1.02,4.38,13.72,1.91,AQUA,FROST)
                for v in (2.57,4.12,5.67,7.22,8.77,10.32,11.87):
                    face(m,d,2.81,v,.73,4.99,v+.71,1.61,BRASS,**tilt(d,-22.5))
                face(m,d,5.24,4.31,1.22,13.53,11.83,1.73,ARMOUR,HEAT)
                face(m,d,5.71,4.77,.98,11.43,10.69,1.41,FRAME,GRILLE_NOTE if d==4 else STAMP)
                for v in (3.77,11.54):
                    face(m,d,4.93,v,.69,13.06,v+.73,1.56,BRASS)
                face(m,d,11.71,5.63,.68,12.81,9.44,1.39,SIGNAL,COIL)
            else:
                face(m,d,2.69,3.25,1.16,13.31,12.75,1.71,CAST,PAINT)
                face(m,d,3.58,4.58,1.02,12.42,11.42,1.42,PAINT,FINS)
                face(m,d,6.1,5.7,.76,9.9,10.3,1.34,FRAME,GRILLE_NOTE if d==4 else FEATHER)
                for v in (3.46,11.79):
                    face(m,d,3.14,v,.81,12.86,v+.77,1.4,STEEL)
                    for x in (3.72,12.28):stud(m,d,x,v+.38,.61,.59)
        else:
            # Low guide for the small sliding pressure telltale.
            face(m,d,4.43,2.83,.88,11.57,3.95,1.72,FRAME,BORE)
            for u in (3.84,11.43):face(m,d,u,2.57,.79,u+.73,4.19,1.71,STEEL,HUB)
            if m.crew:
                face(m,d,2.53,11.39,.87,13.47,13.21,1.84,ARMOUR,SPINE)
                face(m,d,5.83,11.73,.54,10.17,12.69,1.18,SIGNAL)
            elif m.lab:
                face(m,d,3.47,11.98,.86,13.42,12.94,1.66,BRASS,COIL)
                face(m,d,3.27,6.61,.91,4.11,12.28,1.66,AQUA,FROST)
            else:
                face(m,d,4.09,12.07,.69,11.91,12.91,1.74,CAST,RIB)
        # Longitudinal floor angles are mirrored on the two sides.
        face(m,d,1.13,2.06,1.02,14.87,2.64,1.66,m.choose(ARMOUR,STEEL,BRASS))
        face(m,d,1.13,13.39,1.04,14.87,13.94,1.66,m.choose(ARMOUR,STEEL,BRASS))
    b=m.box
    for x in (3.88,11.07):
        b(x,.78,1.09,x+1.05,1.63,14.91,m.choose(ARMOUR,STEEL,BRASS))
        for z in (2.89,12.26):
            b(x+.12,.54,z,x+.93,1.11,z+.82,FRAME,down=STUD)
    b(5.33,1.06,5.31,10.67,1.69,10.69,CAST,down=FEATHER if screen else DAMPER_NOTE)
    if not screen:return
    if m.crew:
        for x in (2.73,9.74):
            b(x,14.41,3.01,x+3.53,14.89,12.99,ARMOUR,up=SPINE)
            b(x+.29,14.81,4.07,x+3.24,15.31,11.93,STEEL,up=BAND)
            b(x+.88,15.21,5.15,x+2.65,15.72,10.85,FRAME,up=GRIP)
        b(4.29,14.53,7.19,11.71,15.16,8.81,FRAME,up=STRIPE)
    elif m.lab:
        for x in (3.14,5.77):
            b(x,14.29,2.43,x+1.11,15.43,13.57,BRASS,up=COIL)
        for z in (3.77,10.93):
            b(2.93,14.83,z,7.09,15.74,z+1.29,ARMOUR,up=GRID)
        b(7.46,14.39,4.16,13.25,15.02,11.84,BRASS,up=HEAT)
        b(8.16,14.91,5,12.55,15.32,9.92,FRAME,up=WINTER)
    else:
        b(3.21,14.41,2.16,12.79,14.83,13.84,PAINT,up=FINS)
        for x in (2.76,11.68):
            b(x,14.23,1.07,x+1.56,15.26,14.93,ARMOUR)
            for z in (2.05,12.78):
                b(x+.22,14.91,z,x+1.34,15.5,z+1.17,STEEL,up=STUD)
        b(5.16,14.81,5.38,10.84,15.18,10.62,FRAME,up=FEATHER)


def spindle(m):
    # A full axle runs beside, not through, the 11.6-wide aperture.
    b=m.box
    trim=m.choose(STEEL,PAINT,BRASS)
    b(.11,13.41,.63,15.89,14.19,1.37,trim,east=HUB,west=HUB)
    for x in (1.11,12.53):
        b(x,12.86,.42,x+2.36,14.9,2.27,ARMOUR,north=RIB)
        b(x+.43,13.13,.14,x+1.93,14.52,.83,trim,north=HUB)
    for x in (1.27,13.91):
        b(x,2.94,.39,x+.82,12.44,1.78,ARMOUR,north=HEAT)
    b(4.02,13.27,.83,11.98,15.51,2.41,FRAME,north=SPINE)
    for x in (4.39,10.02):
        b(x,14.06,1.22,x+1.59,15.63,2.58,CAST,up=HUB)
    b=m.part("handle").box
    for x in (4.24,10.52):b(x,13.64,.27,x+1.24,14.92,1.94,trim,north=STUD)
    b(4.61,13.61,.23,11.39,14.38,.71,STEEL)
    if m.crew:
        b(5.03,13.18,.13,10.97,14.59,.94,SIGNAL)
        b(6.23,13.11,.07,9.77,14.62,.99,FRAME,north=GRIP)
    elif m.lab:
        b(5.09,13.29,.17,10.91,14.69,.99,BRASS)
        for x in (5.14,8.67):b(x,13.16,.09,x+2.19,14.39,1.08,SIGNAL,north=FROST)
        b(7.38,13.34,.04,8.62,14.85,.88,ARMOUR,north=HUB)
    else:
        b(5.29,13.16,.09,10.71,14.49,.98,RUBBER,north=GRIP)
        b(7.36,14.27,.05,8.64,14.84,.93,SIGNAL)
    m.parts["handle"]=P.move(m.parts["handle"],dy=.74)
    m.part("body")


def slatted(m):
    # A fixed ribbon occupies its own narrow return. None of the slats
    # crosses its path, even when the frame folds up inside the ceiling.
    b=m.box
    b(2.24,11.98,.32,3.16,13.49,1.73,STEEL,north=HUB)
    b=m.part("tape").box
    b(2.38,8.92,.44,3.14,12.17,.57,"air_flag")
    b(2.38,8.86,.41,3.14,9.67,.61,SIGNAL)
    b=m.part("tip").box
    b(2.38,5.9,.44,3.14,8.99,.57,"air_flag")
    b(2.36,5.71,.39,3.16,6.83,.64,SIGNAL)
    b=m.part("leaf").box
    shade=m.choose(PAINT,ARMOUR,BRASS)
    for x,w in ((1.96,.29),(3.48,.89),(13.03,1.01)):
        b(x,2.19,.67,x+w,13.76,1.59,shade)
    for v in (1.94,12.37):
        b(1.92,v,.49,14.08,v+.82,1.6,shade,north=BAND,south=SPINE)
        for x in (2.17,12.92):stud(m,2,x+.41,v+.41,.29,.69)
    for x in (4.49,10.43):
        b(x,12.74,.61,x+1.08,13.84,1.51,shade)
    if m.crew:
        # A divided bank and two deep lower shoes. The centre bar is
        # forward of the vanes and does not intersect their pivots.
        b(7.96,2.19,.23,9.29,12.64,.39,FRAME,north=GRIP)
        for y in (2.89,10.84):
            b(7.65,y,.18,9.6,y+1.14,.55,SIGNAL,north=HUB)
    elif m.lab:
        b(12.22,2.44,.36,13.42,12.4,.74,BRASS,north=COIL)
        for v in (3.11,7.12,11.13):b(12.12,v,.22,13.71,v+.61,.79,SIGNAL)
    else:
        for x in (3.84,13.18):b(x,2.48,.32,x+.39,12.43,.73,BRASS)
    # A separate narrow blade with its pivots. A large row is not a
    # stretched copy of a small one. The retaining lips differ as well.
    count=m.choose(5,4,6)
    spacing=9.27/count
    b=m.part("slat").box
    if m.crew:
        for x,X in ((4.31,8.13),(9.16,13.13)):
            b(x,7.28,1.01,X,8.64,1.55,PAINT,north=BAND,down=FRAME)
            b(x+.12,7.19,.86,X-.12,7.61,1.23,STEEL)
            b(x+.31,8.23,.9,X-.3,8.77,1.42,FRAME,north=RIB)
    elif m.lab:
        b(4.31,7.54,.88,13.13,8.47,1.48,BRASS,north=HEAT,down=ARMOUR)
        b(4.41,7.69,.69,8.26,8.39,1.13,SIGNAL,north=FROST)
        b(8.18,7.48,.73,8.84,8.52,1.24,ARMOUR,north=STUD)
    else:
        b(4.31,7.46,.94,13.13,8.53,1.49,MILK,north=BAND,down=ARMOUR)
        b(4.36,8.23,.79,13.08,8.6,1.59,PAINT)
        b(4.45,7.39,1.11,12.99,7.58,1.66,STEEL)
    for i in range(count):
        v=7.61+(i-(count-1)*.5)*spacing
        for x in (3.6,13.13):stud(m.part("leaf"),2,x+.31,v,.24,.49)
    m.part("body")
    return [q for i in range(count) for q in P.move(m.parts["slat"],dy=(i-(count-1)*.5)*spacing-.39)]


def watertight(m):
    # A continuous rolled seat remains behind the embossing. When the door
    # swings up the underside of that seat is visible inside the tunnel.
    b=m.part("leaf").box
    shade=m.choose(PAINT,ARMOUR,CAST)
    b(1.92,1.94,1.15,14.08,13.89,1.59,ARMOUR,south=SPINE)
    b(2.07,2.1,.94,13.93,13.31,1.36,shade,north=shade)
    b(3.21,3.37,1.53,12.79,11.86,1.62,shade,south=FINS)
    b(5.77,5.51,1.59,10.23,9.95,1.68,FRAME,south=DAMPER_NOTE)
    for x in (2.43,12.83):
        b(x,2.11,.76,x+.74,12.77,1.24,ARMOUR,north=BAND)
        for y in (2.92,12.16):stud(m,2,x+.37,y,.58,.64)
    if m.crew:
        # A submarine hatch, four strike blocks and a central safety yoke.
        barrel(m,2,8,7.53,4.89,.81,1.19,PAINT,BAND,n=11)
        barrel(m,2,8,7.53,4.21,.69,.97,FRAME,SPINE,n=11)
        barrel(m,2,8,7.53,3.37,.57,.79,ARMOUR,PLATE,n=9)
        for x,y in ((3.77,7.53),(12.23,7.53),(8,3.3),(8,11.76)):
            b(x-.68,y-.68,.51,x+.68,y+.68,1.03,FRAME,north=GRIP)
            b(x-.54,y-.34,.43,x+.54,y+.34,.64,SIGNAL)
    elif m.lab:
        # Porcelain pressure shield. Two different return straps trap the
        # inner spring. The wing of the latch clears the small reminder.
        b(3.05,3.21,.72,4.26,12.11,1.13,AQUA,north=FROST)
        for j in range(6):
            y=3.82+j*1.41
            b(2.78,y,.53,4.61,y+.53,1.07,BRASS,angle=-22.5)
        for y in (2.85,11.59):b(4.09,y,.57,13.11,y+.86,1.22,BRASS)
        b(4.92,4.57,.79,11.66,10.53,1.31,ARMOUR,north=HEAT,angle=22.5)
        b(10.21,8.49,.47,13.29,11.73,1.29,FRAME,north=DAMPER_NOTE)
        b(4.13,3.46,.42,8.62,4.12,1.09,SIGNAL)
        barrel(m,2,8,7.53,2.46,.51,.89,BRASS,TRAIN,n=9)
    else:
        # Formed X ribs spread the load into the four sides of the leaf.
        for a in (-45,45):
            b(7.46,1.61,.71,8.54,13.45,1.23,CAST,angle=a)
        for y in (2.66,11.51):
            b(2.92,y,.56,13.08,y+.91,1.19,STEEL,north=BAND)
            for x in (3.53,12.47):stud(m,2,x,y+.45,.41,.69)
        for x in (3.64,11.43):b(x,6.51,.64,x+.93,8.55,1.26,CAST,north=HUB)
        barrel(m,2,8,7.53,3.02,.58,1.07,FRAME,STEEL,n=9)
        barrel(m,2,8,7.53,2.51,.46,.74,CAST,GRID,n=9)
    b=m.part("dog").box
    # A short turn operates the locking dog before the full stroke of the
    # door. Everything on this spindle stays behind the 12.94 return.
    if m.crew:
        spoke(m,8,7.53,3.51,.31,.52,.76,STEEL,45)
        for x in (5.14,9.68):
            for y in (4.72,9.26):b(x,y,.23,x+1.18,y+1.08,.46,FRAME,north=HUB)
    elif m.lab:
        b(5.99,7.11,.31,10.01,7.95,.59,BRASS,angle=-22.5)
        b(5.62,7.54,.22,6.97,8.88,.44,SIGNAL,north=HUB)
        b(9.26,6.49,.29,10.31,7.34,.46,FRAME,north=STUD)
    else:
        b(4.91,7.16,.27,11.09,7.9,.45,BRASS)
        for x in (4.72,10.11):b(x,6.97,.23,x+1.17,8.09,.61,FRAME,north=GRIP)
    b(7.06,6.59,.18,8.94,8.47,.69,ARMOUR,north=HUB)
    m.part("body")


def linkage(m):
    selectors(m)
    # The steel rod changes its extension. The shorter cylinder is a
    # rigid piece, hung on the upper pin. Neither half enters the lumen.
    b=m.part("rod").box
    for x in (.035,15.77):b(x,0,7.8,x+.195,8,8.2,STEEL)
    b=m.part("cylinder").box
    for x in (.014,15.71):
        b(x,.11,7.56,x+.276,3.37,8.44,m.choose(ARMOUR,STEEL,BRASS))
        for y in (.16,2.74):b(x,y,7.49,x+.276,y+.48,8.51,m.choose(BRASS,ARMOUR,SIGNAL))
    b=m.part("telltale").box
    for x in (.46,15.27):
        b(.49 if x<8 else 14.94,3.15,7.61,1.06 if x<8 else 15.51,3.58,8.39,STEEL)
        b(x,3.13,6.91,x+.27,3.6,9.93,"air_flag")
        b(x,2.81,6.58,x+.27,3.92,7.23,SIGNAL)
        b(x,3.12,6.14,x+.27,3.61,6.59,SIGNAL)
    b=m.part("bypass").box
    b(1.05,10.24,.11,2.16,12.23,.62,SIGNAL,north=STRIPE)
    m.part("body")


def idle_linkage(m,angle):
    """The kit uses the closest legal element angle to a closed lever.
    In the world, the linkage is continuously aimed between the pivots.
    """
    parts=[]
    side,top=("lever","knob_top") if m.kind=="blower" else ("lever_x","lever_y")
    for key,axis in ((side,"x"),(top,"y")):
        for q in deepcopy(m.parts[key]):
            q["rotation"]=dict(origin=[8,8,8],axis=axis,angle=angle if axis=="x" else -angle)
            parts.append(q)
    if "cylinder" not in m.parts:return parts
    a=2.55*cos(radians(angle))
    # Angles are restricted in baked cuboids. A diagonal at 22.5 ends
    # slightly aft of the pin, where a short fork takes up the difference.
    for key in ("rod","cylinder"):
        for q in deepcopy(m.parts[key]):
            extent=9.43
            lo,hi=q["from"],q["to"]
            for p in (lo,hi):
                p[1],p[2]=round(8+a-(p[2]-8),4),round(8+a-(
                    p[1]/8*extent if key=="rod" else extent-3.37+p[1]),4)
            q["from"],q["to"]=list(map(min,lo,hi)),list(map(max,lo,hi))
            q["rotation"]=dict(origin=[8,round(8+a,4),round(8+a,4)],axis="x",angle=22.5)
            parts.append(q)
    return parts


def shutter(m):
    screen=m.kind=="grille"
    collars(m,3)
    sidewalls(m,screen)
    spindle(m)
    if screen:
        detail=slatted(m)
        m.parts["bank"]=deepcopy(detail)
        visible=("body","handle","leaf","tape","tip")
    else:
        watertight(m);linkage(m)
        detail=idle_linkage(m,45)
        visible=("body","handle","leaf","dog")
    return [q for k in visible for q in m.parts[k]]+detail
