"""Waterworks for the three workshops. Bake after night_hydraulics.py.
The centre line of the collector, operator's wheel, return spindle, top
intake and dry-side/bottom feeds stay on their original MachineOutline seats.
"""
from manifold_art import *
from iron_workshop import preview_worker

def foot(m):
    b=m.box
    for x in (1.38,11.86):
        b(x,0,2.06,x+2.76,.94,13.95,RUBBER,down=GRIP)
        b(x-.31,.73,1.72,x+3.07,1.58,14.31,m.choose(CAST,FRAME,BRASS))
        for z in (1.9,12.58):
            b(x-.26,1.14,z,x+3.02,2.39,z+1.49,ARMOUR)
            b(x+.31,1.47,z-.17,x+2.45,2.23,z+1.62,STEEL,north=HUB,south=HUB)
    if m.crew:
        barrel(m,2,8,1.91,1.79,1.68,14.32,FRAME,HEX,n=5)
        for z in (2.12,11.73):notch(m,1.16,1.28,z,14.84,3.05,z+2.4,ARMOUR)
    elif m.lab:
        for i,z in enumerate((2.26,6.84,11.16)):
            notch(m,1.13,1.18,z,14.87,2.56,z+1.63,ARMOUR,BAND)
            if not i:b(3.79,1.65,z-.26,11.87,2.12,z+.26,BRASS)
    else:
        notch(m,1.23,1.19,1.69,14.77,2.59,14.31,CAST)
        b(3.91,.54,4.46,12.09,1.72,11.54,FRAME,down=GRID)
        for x in (1.26,13.73):
            b(x,1.15,4.24,x+1.01,2.76,11.76,STEEL)
    # Rear and underside are the only powered connections on a pump.
    for d in (0,1,3,4,5):endpoint(m,d,service=(m.kind=="booster" and d in (0,3)))

def nose(m):
    # The front of a reservoir or pump is a sixth unobstructed manifold
    # union, concentric with the hollow shaft, even between differing cases.
    barrel(m,2,8,8,1.08,.38,4.92,BRASS,HEX,n=5)
    barrel(m,2,8,8,1.48,.26,.89,FRAME,STEEL,n=7)
    b=m.box
    b(7.04,7.04,0,8.96,8.96,.29,RUBBER,north=SOCKET,south=None)
    for x in (6.59,9.12):b(x,7.82,.13,x+.29,8.18,.38,STEEL)

def inlet(m):
    # Top butterfly only on appliances with a tank. The push-rod actually
    # pivots between shut and open; the blue colour is a painted grip.
    # Move the bearing outward to clear the boot throughout the turn.
    def b(x,y,z,X,Y,Z,material,**f):m.box(x+.69,y,z,X+.69,Y,Z,material,**f)
    b(10.21,13.58,6.98,12.76,14.66,9.02,ARMOUR,up=SPINE)
    b(11.04,14.35,7.38,12.41,15.08,8.62,BRASS,up=HUB)
    b(10.35,14.36,6.63,10.74,15.16,7.12,STEEL)
    b(12.81,14.36,8.87,13.24,15.16,9.37,STEEL)
    m.part("tap")
    b(11.48,14.93,6.46,12.0,15.45,9.54,STEEL)
    for z in (6.04,8.73):b(11.29,15.05,z,12.19,15.79,z+1.23,AQUA,up=GRIP)
    b(11.28,15.14,7.55,12.20,15.66,8.45,FRAME,up=STUD)
    m.part("body")

def gauge(m,x,y,r,z,tile,part,hi=4.5):
    barrel(m,2,x,y,r,z+.27,hi,FRAME,STEEL,n=9)
    barrel(m,2,x,y,r*.89,z,z+.43,STEEL,tile,n=9)
    needle(m,part,x,y,r*.86,z,colour=m.choose(SIGNAL,FRAME,ARMOUR))
    m.seated=rest_pointer(m,part,x,y)

def glass(m,x,y,w,h,z):
    """Retaining frame, stationary scale, moving meniscus and separate float."""
    b=m.box
    notch(m,x-.88,y-.5,z+.65,x+w+.69,y+h+.49,5.96,CAST,GRID)
    b(x-.22,y,z+.45,x+w+.21,y+h,z+.94,RUBBER,north=BORE)
    for u in (x-.52,x+w+.08):
        b(u,y-.19,z-.07,u+.43,y+h+.19,z+1.04,BRASS)
    b(x-.93,y+.18,z-.24,x-.14,y+h-.18,z+.7,FRAME,north=RULER)
    for v in (y-.32,y+h-.03):
        b(x-.72,v,z-.31,x+w+.67,v+.49,z+1.36,ARMOUR,north=BAND)
        for u in (x-.4,x+w+.35):stud(m,2,u,v+.23,z-.44,.36)
    # The scale is stationary. Only the liquid column is stretched.
    b=m.part("count1").box
    b(x,y,z+.13,x+w,y+h,z+.52,BLUE,north=BLUE,south=None)
    b=m.part("buoy").box
    b(x+.1,y+.04,z-.12,x+w-.1,y+.28,z+.25,AQUA,north=FROST)
    b(x+w*.39,y+.16,z-.21,x+w*.86,y+.53,z+.17,m.choose(SIGNAL,SIGNAL,BRASS))
    m.part("body")

def porthole(m,x,y,r,z,k,scale=False):
    # A full square stem of liquid is revealed progressively through the
    # stepped window. Mask the corners with the same rigid shoulder as the case.
    b=m.box
    barrel(m,2,x,y,r+.23,z+.72,4.69,FRAME,BORE,n=11)
    for i in range(13):
        v=(i+.5)*2/13-1
        half=r*sqrt(1-v*v)
        lo,hi=y-r+2*r*i/13,y-r+2*r*(i+1)/13
        if half<r-.002:
            for a,c in ((x-r-.03,x-half),(x+half,x+r+.03)):
                b(a,lo,z+.05,c,hi,z+.84,k)
    hoop(m,2,x,y,r+.43,.51,z,z+.55,k,13)
    for a in range(0,360,90):stud(m,2,x+(r+.14)*cos(radians(a)),y+(r+.14)*sin(radians(a)),z-.09,.46)
    b=m.part("count1").box
    b(x-r,y-r,z+.50,x+r,y+r,z+.78,BLUE,north=BLUE,south=None)
    b=m.part("buoy").box
    b(x-r,y-r+.02,z+.36,x+r,y-r+.21,z+.61,AQUA,north=FROST)
    b(x-.53,y-r+.12,z+.19,x+.53,y-r+.48,z+.45,SIGNAL,north=GRIP)
    m.part("body")
    # The meniscus moves behind these two glazed highlights.
    b(x-r*.74,y+r*.24,z+.02,x-r*.66,y+r*.51,z+.21,CERAMIC)
    b(x-r*.64,y+r*.49,z+.02,x-r*.42,y+r*.56,z+.21,CERAMIC)
    if scale:
        for i in range(1,10):
            v=(i/5-1)*r
            u=x+sqrt(r*r-v*v)-.26
            b(u-(.7 if i%2 else .35),y+v-.04,z-.18,u+.18,y+v+.08,z+.29,CERAMIC)

def tank_north(m):
    b=m.box
    # A horizontal pressure vessel in two U-saddles. The head and rear
    # have a separate drain line, welded seams and a bolted inspection plate.
    for x in (3.15,11.76):
        b(x,1.87,2.96,x+1.13,6.86,13.92,ARMOUR)
        b(x-.37,2.28,4.15,x+1.53,4.79,12.84,STEEL)
    barrel(m,4,7.44,8.16,5.64,2.29,13.71,PAINT,MILK,PAINT,13)
    for d in (4,5):
        barrel(m,d,7.44 if d==4 else 8.56,8.16,4.98,1.62,2.54,ARMOUR,PAINT,n=11)
        barrel(m,d,7.44 if d==4 else 8.56,8.16,3.84,1.19,1.81,STEEL,MILK,n=9)
    for x in (3.28,11.57):
        barrel(m,4,7.44,8.16,5.89,x,x+1.12,FRAME,n=13)
        barrel(m,4,7.44,8.16,6.0,x+.15,x+.96,STEEL,n=13)
    # The analog dial and the vertical glass are independent instruments.
    gauge(m,3.68,10.55,2.55,.59,LEVEL,"act")
    glass(m,10.71,2.49,2.87,10.04,1.02)
    b(4.19,5.91,2.51,5.42,9.13,5.06,BRASS)
    b(2.83,3.21,2.29,6.55,7.67,4.76,ARMOUR,north=GRID)
    b(2.45,4.22,1.71,6.67,6.62,2.66,STEEL,north=TANK_NOTE)
    for x in (2.78,6.31):stud(m,2,x,4.55,1.55,.32)
    b(4.35,11.79,12.41,11.61,12.77,14.32,FRAME,south=BAND)
    b(4.87,10.49,12.58,8.91,13.17,14.52,STEEL,south=WINTER)
    b(8.78,2.96,12.35,12.81,5.39,14.62,CAST,south=SERIAL)
    # A lead crimp on the lower safety nut.
    b(7.46,4.18,13.07,8.78,5.81,14.52,ARMOUR,south=HUB)
    for x in (8.02,8.41):b(x,3.02,14.34,x+.09,4.42,14.74,BRASS)
    b(7.76,2.67,14.61,8.68,3.51,15.03,LEAD,south=STUD)
    pilot(m,6.49,1.31,1.33,3.02,1.43)

def tank_crew(m):
    b=m.box
    # Double horizontal sample bottles over one rounded sump. One lens
    # is the fill dial; the other is a real wet porthole, down to its float.
    for x in (4.38,11.62):
        barrel(m,2,x,10.27,3.49,2.36,12.64,PAINT,STEEL,STEEL,11)
        barrel(m,2,x,10.27,3.03,12.31,13.43,ARMOUR,back=PAINT,n=9)
        barrel(m,2,x,10.27,2.35,13.27,14.31,STEEL,back=SERIAL,n=9)
        b(x-.38,11.86,14.17,x+.38,12.95,14.58,FRAME,south=HUB)
        for z in (4.16,10.88):barrel(m,2,x,10.27,3.71,z,z+.78,RUBBER,n=11)
        barrel(m,2,x,10.27,3.32,1.49,3.44,FRAME,STEEL,n=11)
        barrel(m,2,x,10.27,3.04,1.13,1.67,STEEL,ARMOUR,n=11)
        for y in (5.17,6.15):
            b(x-2.42,y,2.03,x+2.42,y+.81,12.34,ARMOUR)
    barrel(m,4,8.13,5.33,3.28,1.65,14.35,ARMOUR,STEEL,STEEL,9)
    for x in (2.83,12.17):barrel(m,4,8.13,5.33,3.45,x,x+1.02,PAINT,n=9)
    gauge(m,4.38,10.27,2.68,.64,LEVEL,"act",2.32)
    porthole(m,11.62,10.27,2.29,.56,STEEL,True)
    notch(m,2.16,2.69,2.38,13.84,6.93,6.21,FRAME,SLOT)
    for x in (2.62,11.93):
        b(x,3.09,2.18,x+1.45,6.52,2.51,STEEL,north=HUB)
        b(x-.14,4.27,1.94,x+1.59,5.24,2.47,SIGNAL)
    notch(m,4.48,3.18,1.72,11.52,5.99,2.66,ARMOUR,GRID)
    pilot(m,6.52,3.78,1.42,2.96,1.61)
    b(6.78,6.84,1.99,9.22,12.38,11.91,PAINT)
    b(6.75,10.77,1.64,9.25,11.39,3.35,SIGNAL)
    b(6.51,11.68,5.24,9.63,14.13,10.43,CAST)
    b(3.83,2.78,10.96,12.21,6.91,13.43,FRAME,south=MESH)
    for x in (3.72,10.99):b(x,3.27,13.09,x+1.37,6.72,13.89,STEEL,south=HUB)
    b(6.74,2.52,13.57,9.26,5.27,14.61,FRAME,south=PLATE)

def tank_lab(m):
    b=m.box
    # A bulbous retort, a straight copper return, a spring cage and an
    # oversized lens protected by a real gauge. The central joint stays clear.
    for y,Y,r in ((1.85,3.12,3.73),(3.10,4.28,4.91),(4.27,5.98,5.96),
                  (5.96,10.61,6.56),(10.58,12.02,5.82),(11.96,13.43,4.41),(13.37,14.01,3.63)):
        barrel(m,1,7.88,8.52,r,16-Y,16-y,PAINT if y>4 else ARMOUR,n=9)
    for y,r in ((4.73,6.11),(10.04,6.73)):
        barrel(m,1,7.88,8.52,r,16-y-.67,16-y,BRASS,n=11)
    porthole(m,8.32,7.15,3.66,1.13,BRASS,True)
    gauge(m,3.57,11.83,2.28,.61,LEVEL,"act")
    # Two tall capillary legs, different bores. Only one has been repaired.
    b(12.41,2.48,3.49,13.82,13.49,4.91,AQUA,north=FROST)
    b(1.37,3.44,4.26,2.51,10.55,5.34,BRASS)
    for x,z,w in ((12.06,3.15,2.17),(1.05,3.95,1.74)):
        for y in ((2.67,6.74,11.96) if x>4 else (3.29,6.36,9.45)):
            b(x,y,z,x+w,y+.74,z+w,FRAME,north=HUB)
    for y in (7.68,8.52,9.36,10.2,11.04):
        b(12.14,y,3.29,14.11,y+.41,4.72,BRASS,angle=-22.5)
    b(10.31,12.71,4.02,13.78,13.91,7.99,BRASS)
    b(4.13,13.34,6.72,9.39,14.41,9.53,BRASS)
    b(2.24,12.06,4.46,4.63,14.19,8.91,CAST,up=HEX)
    b(2.89,4.01,12.24,4.12,13.46,13.68,BRASS)
    for y in (4.28,7.19,10.1):b(2.45,y,11.36,5.32,y+.57,13.86,FRAME,south=STUD)
    b(3.06,12.91,9.07,4.91,13.87,13.46,BRASS)
    b(3.41,12.96,8.32,8.13,13.86,10.17,BRASS)
    b(7.84,3.72,13.14,13.66,7.32,14.63,ARMOUR)
    b(8.71,2.19,14.41,13.52,5.03,14.85,PAPER,south=TANK_NOTE)
    pilot(m,1.54,3.23,1.81,2.14,1.94)

def reservoir(m):
    foot(m)
    m.choose(tank_north,tank_crew,tank_lab)(m)
    nose(m);inlet(m)
    # Empty on the shelf. Hand geometry includes the seated top control.
    return [q for k in ("body","tap","sign_off") for q in m.parts[k]]+m.seated

def motor(m):
    # Three stepped sections leave the coupling visible between the head
    # and the armature. They are separate castings on the common steel foot.
    b=m.box
    for x in (3.44,10.38):
        b(x,1.83,4.35,x+2.18,5.88,12.79,ARMOUR)
    barrel(m,2,8,8,2.13,3.83,13.77,FRAME,n=7)
    barrel(m,2,8,8,4.67,7.44,13.06,m.choose(PAINT,ARMOUR,CAST),n=11)
    barrel(m,2,8,8,4.22,12.97,13.56,FRAME,back=GRID,n=11)
    barrel(m,2,8,8,3.59,13.49,14.18,CAST,back=SPINE,n=9)
    for z in (5.01,6.83):barrel(m,2,8,8,2.67,z,z+.43,STEEL,n=7)
    for i in range(5):
        z=7.65+1.06*i
        c=m.choose(ARMOUR,STEEL,BRASS)
        for x in (3.02,11.02):
            b(x,5.34,z,x+1.96,10.66,z+.38,c)
        if not m.crew or i%2==0:
            b(4.98,11.35,z,11.02,13.19,z+.41,c)
        if m.lab and i==1:break
    b=m.part("coupling").box
    barrel(m,2,8,8,2.37,5.44,6.83,m.choose(SIGNAL,STEEL,BRASS),n=7)
    for x,y in ((4.86,7.53),(10.05,7.53),(7.53,4.86),(7.53,10.05)):
        b(x,y,5.67,x+.98,y+.98,6.6,FRAME)
    m.part("body")

def head_north(m):
    b=m.box
    # A split cast-iron volute, a turned nose and a red clutch behind
    # the flywheel. The bridge carries the finger guard and the dated badge.
    barrel(m,2,8,8,5.08,3.26,5.38,FLINT,CAST,n=13)
    barrel(m,2,8,8,4.44,3.08,3.51,MILK,FRAME,n=11)
    barrel(m,2,8,8,3.39,2.92,3.46,PAINT,GRID,n=11)
    notch(m,1.29,3.65,3.49,3.71,12.37,8.11,CAST)
    b(1.37,10.87,3.35,3.69,13.3,5.62,PAINT)
    b(1.04,5.07,3.23,3.44,10.39,5.11,FRAME,north=FINS)
    for y in (4.39,10.32):b(1.1,y,2.99,3.61,y+.74,5.53,STEEL,north=BAND)
    b(1.38,12.91,2.94,14.44,14.41,5.92,ARMOUR)
    b(2.42,13.49,3.11,10.98,14.98,5.76,FLINT)
    b(4.52,12.86,2.61,9.41,15.03,3.41,STEEL,north=PUMP_NOTE)
    for x in (1.57,11.7):stud(m,2,x+.21,13.67,2.76,.68)
    b(1.27,10.66,10.39,5.61,12.93,13.91,ARMOUR,south=STAMP)
    b(1.96,12.68,10.87,5.41,13.57,13.57,STEEL,up=SPINE)
    for x in (2.31,4.03):b(x,10.02,13.56,x+.52,11.11,14.24,RUBBER)
    b(1.91,6.54,12.26,2.46,10.83,13.48,GRIP)
    b(2.07,6.28,12.68,4.44,7.42,13.74,RUBBER)
    b(10.21,2.57,12.81,13.89,5.91,14.19,FLINT,south=FUSES)
    b(10.57,5.59,13.03,13.44,6.31,14.42,STEEL)
    b(11.87,6.28,12.88,12.47,8.74,13.53,RUBBER)
    pilot(m,5.28,1.35,1.24,2.32,1.47)

def head_crew(m):
    b=m.box
    # A thick shrouded water turbine with two opposed followers. The chrome
    # outer stays fixed; the four scalloped blades turn inside its shadow.
    barrel(m,2,8,8,5.62,3.11,5.47,ARMOUR,STEEL,n=13)
    barrel(m,2,8,8,4.94,2.78,3.43,FRAME,MESH,n=13)
    start=len(m.items)
    hoop(m,2,8,8,5.48,.57,1.31,2.97,STEEL,13)
    # The two follower wheels pass through open slots in the rim.
    m.items[start:]=[q for q in m.items[start:] if q["to"][1]<6.13 or q["from"][1]>9.87]
    for top in (False,True):
        y,Y=(11.91,14.52) if top else (2.01,3.97)
        notch(m,2.1,y,4.16,13.9,Y,8.64,PAINT)
        b(4.59,y-.06,3.41,11.41,Y+.12,4.66,FRAME,north=GRID)
        b(5.71,y+.06,3.17,10.29,Y+.05,3.89,STEEL,north=HUB)
    # A cast carry hoop, not a row of plates over the main data lamp.
    b(2.11,13.58,4.21,13.89,14.68,6.19,STEEL)
    b(5.36,13.79,4.01,10.64,14.84,6.58,RUBBER,up=GRIP)
    barrel(m,2,8,8,5.14,11.53,12.77,PAINT,n=9)
    for x in (2.37,11.41):
        b(x,4.51,10.65,x+2.23,11.49,13.78,FRAME,south=FINS)
        b(x-.28,5.42,12.81,x+2.47,6.43,14.32,STEEL)
        b(x-.28,10.08,12.81,x+2.47,11.11,14.32,SIGNAL)
    notch(m,5.18,11.97,12.03,10.82,13.85,13.73,STEEL)
    b(5.83,11.21,13.42,10.17,13.51,14.08,FRAME,south=PLATE)
    pilot(m,6.54,1.46,1.02,2.92,1.31)

def head_lab(m):
    b=m.box
    # Offset fork holding the spring and its capillary bleed. A second
    # train is on the outside of the motor casting, clear of the main pin.
    barrel(m,2,8,8,4.55,3.24,5.02,BRASS,ARMOUR,n=9)
    barrel(m,2,8,8,3.78,3.03,3.51,ARMOUR,TRAIN,n=9)
    notch(m,.96,2.54,3.33,3.04,14.78,6.73,FRAME)
    b(1.28,4.03,2.93,2.61,12.03,4.41,AQUA,north=FROST)
    for y in (3.39,5.07,6.75,8.43,10.11,11.79):
        b(.86,y,2.58,3.08,y+.44,4.75,BRASS,angle=22.5)
    b(1.23,12.67,3.28,5.68,14.68,6.03,BRASS,north=COIL)
    b(3.06,12.01,4.45,7.96,13.99,6.24,ARMOUR)
    b(3.71,12.66,3.14,6.08,15.2,5.53,PAINT,north=PLATE)
    b(4.18,14.85,3.54,5.63,15.64,4.88,SIGNAL,up=STUD)
    b(11.57,10.83,9.44,13.3,14.41,12.04,BRASS)
    b(10.24,12.75,9.45,12.11,14.51,12.04,ARMOUR)
    b(11.61,4.56,11.77,12.77,14.39,12.84,AQUA,south=FROST)
    for y in (4.47,5.91,7.35,8.79,10.23,11.67):
        b(11.31,y,10.53,13.19,y+.61,13.24,BRASS)
    b(2.47,3.02,10.86,6.13,11.62,14.02,ARMOUR,south=HEAT)
    b(2.84,8.02,13.04,5.31,10.57,14.84,FRAME,south=HUB)
    b(2.47,8.43,14.31,5.61,9.72,15.37,SIGNAL,angle=-22.5)
    b(4.87,2.52,12.23,12.67,5.42,13.79,PAINT)
    b(6.63,2.19,13.51,12.31,4.96,14.56,PAPER,south=PUMP_NOTE)
    pilot(m,8.07,1.31,.91,2.42,1.45)

def gear(m,x,y,r,n,key):
    """Two cut gears on the same pitch, timed at 16:8. The driven
    wheel's first gap lies on the small wheel's centre line."""
    b=m.box
    main=n==16
    for i in range(n):
        phase=i*360/n + (0 if main else 22.5)
        quarter=round(phase/90)
        angle=phase-90*quarter
        def land(lo,hi,w,z,Z,k):
            a,c,A,C=lo,-w,hi,w
            for _ in range(quarter%4):a,c,A,C=-C,a,-c,A
            b(x+a,y+c,z,x+A,y+C,Z,k,angle=angle,pivot=(x,y,1.8))
        if main:
            land(r-.92,r-.35,.704,1.51+(i&1)*.036,2.61-(i&1)*.036,key)
        land(r-(.47 if main else .76),r+.18,.318,1.6,2.21,STEEL if not m.lab else BRASS)

def wheel(m):
    # The pitch radii are 3.84 and 1.92. A half-speed main wheel leaves
    # a real central coupling; both pins stay to the sides of that socket.
    m.part("act")
    b=m.box
    key=m.choose(SIGNAL,STEEL,BRASS)
    gear(m,8,8,3.84,16,key)
    if m.crew:
        for i in range(4):
            x,y,X,Y=-.53,.64,.86,3.19
            for j in range(i):x,y,X,Y=-Y,x,-y,X
            b(8+x,8+y,1.46,8+X,8+Y,2.43,PAINT,north=BLADE,angle=-22.5)
        hoop(m,2,8,8,2.61,.39,1.29,1.99,ARMOUR,9)
    else:
        spoke(m,8,8,3.53,1.78,2.52,.62,STEEL if not m.lab else BRASS)
        if not m.lab:spoke(m,8,8,3.39,1.83,2.34,.5,MILK,45)
        else:
            for x,y in ((7.51,10.31),(10.28,7.51),(7.51,4.71),(4.73,7.51)):
                b(x,y,1.54,x+1.0,y+1.0,2.42,SIGNAL,north=HUB)
    barrel(m,2,8,8,1.51,1.16,2.74,STEEL,HUB,n=7)
    # Counterweight and witness mark identify the phase even at a distance.
    b(7.31,10.83,1.17,8.69,11.43,1.74,FRAME,north=STRIPE)
    b(7.73,10.96,1.09,8.27,11.39,1.36,m.choose(CERAMIC,SIGNAL,SIGNAL))
    m.part("body")

def follower(m):
    # The pin runs at a fixed radius and the actual 4.1-unit rod has two
    # bearings. A second follower on the armoured pump runs in opposition.
    b=m.box
    for flip in range(2 if m.crew else 1):
        xm=2.24 if flip else 13.76
        barrel(m,2,xm,8,2.16,2.82,5.68,CAST,FRAME,n=7)
        b(xm-1.11,9.51,2.31,xm+1.11,13.88,5.76,ARMOUR,north=GRID)
        for y in (10.18,13.73):
            b(xm-1.42,y,1.47,xm+1.42,y+.87,5.74,m.choose(PAINT,STEEL,BRASS),north=BAND)
            for x in (xm-1.06,xm+1.06):stud(m,2,x,y+.48,1.36,.41)
        b(xm-.54,13.62,2.32,xm+.54,14.54,4.73,FRAME,up=HUB)
    m.part("pinion")
    gear(m,13.76,8,1.92,8,BRASS)
    barrel(m,2,13.76,8,1.45,1.43,2.27,FRAME,WHEEL,n=11)
    spoke(m,13.76,8,1.33,1.24,1.87,.49,m.choose(STEEL,STEEL,BRASS),45 if m.lab else 0)
    b(13.45,7.69,1.11,14.07,8.31,1.58,STEEL,north=STUD)
    b(13.37,6.60,.34,14.15,7.34,1.69,m.choose(STEEL,SIGNAL,SIGNAL),north=HEX)
    b=m.part("rod").box
    b(13.54,7.93,.62,13.98,12.17,1.08,m.choose(ARMOUR,STEEL,BRASS))
    b(13.39,7.64,.52,14.13,8.36,1.29,FRAME)
    b(13.41,11.75,.48,14.11,12.45,1.09,FRAME,north=STUD)
    if m.lab:
        for y in (8.76,9.61,10.46):b(13.46,y,.56,14.06,y+.31,1.22,STEEL)
    b=m.part("ram").box
    b(13.32,11.27,1.59,14.20,13.52,2.39,STEEL)
    b(12.88,11.71,1.02,14.64,12.49,2.43,m.choose(SIGNAL,SIGNAL,BRASS))
    b(13.48,11.82,.38,14.04,12.38,1.37,STEEL,north=STUD)
    if m.lab:
        # A long concertina cap changes length between the fixed head
        # and the sliding piston. The copper rings travel with the fabric.
        b=m.part("bellows").box
        b(13.12,12.5,1.12,14.4,14.55,2.04,RUBBER,north=GRIP)
        for i in range(4):
            y=12.56+i*.54
            b(12.99,y,1.03,14.53,y+.22,2.23,BRASS)
        b=m.part("body").box
        b(12.65,14.46,.93,14.87,15.23,5.28,ARMOUR,up=HUB)
    m.part("body")

def pump(m):
    foot(m);motor(m);m.choose(head_north,head_crew,head_lab)(m)
    wheel(m);follower(m);nose(m)
    kit=[q for k in ("body","coupling","act","pinion","sign_off") for q in m.parts[k]]
    kit+=P.move(m.parts["rod"]+m.parts["ram"],dy=-1.03)
    if m.crew:
        idle=P.move(m.parts["pinion"],dx=-11.52)
        # Last stud is the crank pin. Its mate starts at top dead centre.
        kit+=idle[:-1]+P.move(idle[-1:],dy=2.06)
        kit+=P.move(m.parts["rod"]+m.parts["ram"],dx=-11.52,dy=1.03)
    if m.lab:
        bellows=deepcopy(m.parts["bellows"])
        for q in bellows:
            for v in ("from","to"):q[v][1]=round(14.55+(q[v][1]-14.55)*(3.08/2.05),4)
        kit+=bellows
    return kit

def return_valve(m):
    # The bulkhead covers the entire cut in the wall. Everything aft of
    # z=13.45 is accessible from the dry gallery, including a return wheel
    # which remains usable after the electrical plant has stopped.
    b=m.box
    shade=m.choose(ARMOUR,FRAME,PAINT)
    b(0,0,12.94,16,16,13.58,FRAME,south=GRID,north=CAST)
    notch(m,.29,.26,13.41,15.71,15.73,13.98,shade)
    for x in (.12,15.19):
        b(x,.27,13.71,x+.69,15.74,14.61,m.choose(STEEL,ARMOUR,BRASS))
        for y in (.63,7.98,14.89):
            b(x+.06,y,14.39,x+.61,y+.54,14.79,FRAME,south=STUD)
    # Both contacts fall below the working arc of the valve. The top
    # edge of the inset combined shoe reaches the manifold centre line.
    b(5.58,3.98,13.63,10.42,8.034,15.44,FRAME,south=GRID)
    b(6.08,4.52,15.07,9.92,8.022,15.73,STEEL,south=BAND)
    b(6.49,5.08,15.45,9.51,8.01,16,RUBBER,south=PORT)
    b(7.03,1.02,13.43,8.97,4.28,14.47,ARMOUR,south=SPINE)
    for y in (1.14,3.56):b(6.49,y,14.11,9.51,y+.42,14.82,STEEL)
    # Full rear view of the same volume. It is scaled from the front
    # gauge's datum. Both glasses have the same head and float travel.
    b(1.47,2.13,13.77,3.99,13.78,14.59,FRAME,south=BORE)
    for x in (1.32,3.72):b(x,2.36,14.41,x+.34,12.87,14.96,STEEL)
    b(3.43,2.92,14.69,4.12,12.11,15.17,FRAME,south=RULER)
    for y in (2.31,12.21):b(1.25,y,14.21,4.21,y+.62,15.19,BRASS,south=HUB)
    b=m.part("count1").box
    b(1.68,3.0,14.48,3.45,12.13,14.83,BLUE,south=BLUE)
    b=m.part("buoy").box
    b(1.73,3.04,14.64,3.38,3.31,14.99,AQUA,south=FROST)
    b(2.07,3.23,14.77,2.97,3.54,15.08,SIGNAL)
    b=m.part("body").box
    barrel(m,3,8,11.38,3.77,1.59,2.13,FRAME,GRID,n=11)
    barrel(m,3,8,11.38,1.17,.77,1.86,BRASS,HEX,n=7)
    if m.crew:
        b(11.92,3.15,13.33,14.88,11.67,14.68,ARMOUR,south=FINS)
        for y in (2.93,10.49):b(11.37,y,14.14,15.01,y+.83,15.01,STEEL)
        b(3.74,1.36,13.89,6.17,4.16,14.32,FRAME,south=PLATE)
        b(10.73,1.28,13.68,14.77,2.46,14.55,SIGNAL)
    elif m.lab:
        b(12.32,2.64,13.77,13.71,11.38,14.81,AQUA,south=FROST)
        for y in (2.3,3.44,4.58,5.72,6.86,8,9.14,10.28):
            b(11.83,y,14.14,14.29,y+.51,15.04,BRASS,angle=-22.5)
        b(3.94,1.34,13.94,6.26,4.59,14.61,ARMOUR,south=HEAT)
        b(3.51,2.49,14.46,6.21,3.44,15.19,SIGNAL,angle=22.5)
    else:
        b(11.91,2.11,13.56,14.78,11.97,14.41,CAST,south=SPINE)
        b(11.66,2.24,14.04,14.53,4.47,14.85,FRAME,south=FUSES)
        b(4.44,1.41,13.91,6.07,4.16,14.74,STEEL,south=GRID)
        for y in (1.78,3.28):b(4.37,y,14.62,6.14,y+.44,14.86,FRAME)
    b(11.38,12.21,13.74,15.18,14.81,14.71,FRAME,south=LOCK_NOTE)
    # The lower status shutter and its slot are present at rest. In use the
    # pointer shows the *direction*, independent of the front wheel.
    b(11.73,5.63,14.31,14.32,9.92,15.19,FRAME,south=BORE)
    b=m.part("count3").box
    b(12.03,6.61,15.11,14.04,8.75,15.47,STEEL,south=FORWARD)
    b=m.part("count2").box
    wheel=m.choose(0,1,2)
    hoop(m,3,8,11.38,3.03,.62,.49,1.15,m.choose(ARMOUR,SIGNAL,BRASS),13)
    if wheel==0:
        spoke(m,8,11.38,2.75,14.97,15.54,.48,STEEL,45)
        for x,y in ((7.57,13.84),(7.57,8.15)):b(x,y,15.19,x+.86,y+.83,15.88,PAINT)
    elif wheel==1:
        spoke(m,8,11.38,2.75,14.83,15.59,.66,ARMOUR)
        for x in (5.03,10.11):b(x,10.46,14.82,x+.86,12.3,15.73,STEEL,south=GRIP)
    else:
        b(5.36,11.01,14.81,10.64,11.75,15.41,BRASS,angle=-22.5)
        b(7.73,8.51,14.89,8.27,14.25,15.46,FRAME)
        b(7.57,13.72,15.05,8.43,14.48,15.78,SIGNAL)
    b(7.17,10.57,15.17,8.83,12.19,15.95,FRAME,south=HEX)
    b(7.69,11.98,15.56,8.31,13.25,15.98,m.choose(CERAMIC,STEEL,SIGNAL))
    m.part("body")

def mouth(m):
    # Grated drain and wet discharge. Three series visibly lift different
    # gates, but the same real transfer stroke moves them all.
    b=m.box
    for x in (2.78,8.64):
        b(x,.44,2.36,x+.74,4.51,5.47,FRAME)
        b(x+.14,.71,2.21,x+.62,4.41,2.78,STEEL)
        for y in (1.04,3.77):stud(m,2,x+.36,y,2.04,.36)
    b(3.26,.51,2.07,8.92,1.07,5.69,ARMOUR,up=GRIP)
    b(3.35,1.03,3.56,8.73,3.96,5.93,RUBBER,north=GRID)
    for i in range(5):
        x=3.76+1.04*i
        b(x,1.02,2.12,x+.19,3.76,2.39,m.choose(STEEL,FRAME,BRASS))
    b(3.23,3.43,2.09,8.86,4.01,2.39,FRAME,north=BAND)
    b(3.23,3.43,3.49,8.86,4.01,4.29,FRAME)
    b=m.part("gate").box
    b(3.51,1.02,2.62,8.57,3.61,3.14,m.choose(PAINT,STEEL,BRASS),north=m.choose(GRID,STRIPE,HEAT))
    b(3.44,.95,2.46,8.62,1.31,3.32,ARMOUR)
    for x in (4.11,7.54):
        b(x,2.88,2.51,x+.42,5.04,3.27,STEEL)
        b(x-.06,2.32,2.44,x+.49,2.96,2.72,FRAME,north=HUB)
    b=m.part("outfall").box
    b(3.46,1.01,3.24,8.68,3.72,3.64,BLUE,north=BLUE)
    b=m.part("spindrift").box
    for i in range(4):
        x=3.96+1.09*i
        b(x,.52+i%2*.16,3.17,x+.48,.79+i%2*.22,3.36,AQUA,north=FROST)
    m.part("body")

def wet_wheel(m):
    # Model X=6.05 is the manual FILL lever at front-view X=9.95.
    # A complete revolution stays within the common 6.8-wide hit area.
    b=m.box
    barrel(m,2,6.05,7.65,3.56,3.61,4.51,m.choose(CAST,FRAME,ARMOUR),GRID,n=13)
    barrel(m,2,6.05,7.65,2.73,3.41,3.86,m.choose(PAINT,STEEL,BRASS),HUB,n=11)
    barrel(m,2,6.05,7.65,.78,.86,2.86,BRASS,n=7)
    b=m.part("act").box
    if m.crew:
        # Captive, flattened quarter-turn grips and a counterweight.
        hoop(m,2,6.05,7.65,3.11,.61,.62,1.57,STEEL,11)
        spoke(m,6.05,7.65,2.87,.93,1.68,.64,ARMOUR)
        for x in (2.93,8.31):
            b(x,6.11,.31,x+.86,9.19,1.07,SIGNAL,north=GRIP)
            b(x-.17,6.41,.26,x+1.03,8.89,.72,SIGNAL)
        b(5.52,9.95,.36,6.58,10.78,1.28,FRAME,north=STRIPE)
    elif m.lab:
        hoop(m,2,6.05,7.65,3.23,.54,.79,1.37,BRASS,13)
        b(3.31,7.32,.68,8.79,7.98,1.55,ARMOUR,angle=22.5)
        b(5.62,5.01,.71,6.48,10.29,1.43,PAINT)
        b(5.21,9.54,.46,6.89,10.74,1.78,BRASS)
        b(5.41,9.72,.19,6.69,10.91,1.32,SIGNAL,north=STUD)
        for y in (5.48,6.06,6.64):b(5.39,y,.52,6.71,y+.32,1.59,BRASS)
    else:
        hoop(m,2,6.05,7.65,3.29,.74,.71,1.53,SIGNAL,13)
        spoke(m,6.05,7.65,2.91,.79,1.43,.44,SIGNAL)
        spoke(m,6.05,7.65,2.83,.87,1.35,.49,SIGNAL,45)
        b(5.71,10.04,.19,6.39,10.89,1.37,RUBBER,north=GRIP)
        b(5.83,10.24,.09,6.27,10.67,.43,STEEL,north=STUD)
    barrel(m,2,6.05,7.65,.95,.42,1.63,FRAME,HEX,n=7)
    b(5.79,8.34,.27,6.31,9.04,.89,m.choose(CERAMIC,SIGNAL,AQUA))
    m.part("body")

def shut_north(m):
    b=m.box
    # An offset ribbed volute and an enamel vertical reservoir.
    barrel(m,2,6.27,7.68,5.27,4.18,12.47,PAINT,ARMOUR,n=13)
    barrel(m,2,6.05,7.65,4.32,3.51,4.41,CAST,PAINT,n=11)
    for x in (1.62,8.83):
        b(x,2.16,3.71,x+.85,11.49,7.51,ARMOUR)
        for y in (4.37,9.96):stud(m,2,x+.43,y,3.28,.78)
    barrel(m,1,11.88,8.27,3.06,2.12,14.31,PAINT,n=9)
    for y in (3.53,11.91):barrel(m,1,11.88,8.27,3.22,16-y-.79,16-y,STEEL,n=9)
    b(1.27,10.76,4.18,4.38,13.91,11.22,CAST,north=HEAT)
    b(1.42,11.27,3.93,4.16,13.59,4.49,STEEL,north=PLATE)
    b(8.43,10.11,3.43,10.72,13.26,8.13,FRAME,north=FINS)
    b(1.28,2.02,8.72,2.62,11.07,10.26,BRASS)
    b(1.48,1.33,3.86,4.19,4.57,9.41,CAST)
    b(3.94,12.84,4.23,8.41,14.26,9.97,PAINT)
    b(10.27,.71,2.94,14.84,4.98,9.13,CAST)
    pilot(m,10.74,1.13,2.21,2.86,1.48)
    return 6.07,12.22,1.88,2.29

def shut_crew(m):
    b=m.box
    # Open, furnished bay for the existing plumber and the actual clutch.
    # The arm sweep has its own channel and never clips the gauge.
    barrel(m,2,7.06,7.28,6.32,4.26,12.71,PAINT,FRAME,n=13)
    barrel(m,2,6.05,7.65,4.56,3.59,5.13,ARMOUR,STEEL,n=13)
    barrel(m,1,11.98,8.35,2.79,1.83,14.41,ARMOUR,n=9)
    for y in (2.91,11.69):barrel(m,1,11.98,8.35,3.08,16-y-.87,16-y,STEEL,n=9)
    b(.94,9.71,3.67,4.25,14.18,8.03,FRAME,north=FINS)
    b(.38,10.15,1.09,3.39,10.72,4.68,STEEL,north=GRID)
    b(3.33,10.43,2.11,4.59,10.72,5.03,PAINT)
    b(.42,10.66,1.19,.88,13.97,4.26,ARMOUR,north=HUB)
    b(.73,10.76,.94,2.77,11.11,1.21,STEEL,north=STRIPE)
    b(3.41,10.68,1.04,4.18,11.19,3.44,FRAME,north=STUD)
    b(.72,14.68,1.76,4.67,15.47,5.61,STEEL,up=SPINE)
    b(.57,13.91,2.95,1.13,14.88,6.61,ARMOUR)
    b(4.13,12.89,4.31,8.43,14.48,9.64,STEEL)
    b(8.88,10.84,3.72,10.77,13.56,7.04,FRAME,north=GRID)
    b(1.21,2.15,5.57,2.87,9.83,11.98,CAST)
    for x in (1.37,9.61):
        b(x,2.66,4.33,x+1.1,10.43,6.13,ARMOUR)
        b(x-.26,4.69,3.98,x+1.37,5.59,7.38,SIGNAL)
    b(10.17,.65,2.87,14.33,3.77,6.42,FRAME,north=GRID)
    pilot(m,11.17,1.08,2.04,2.01,1.28)
    m.driver=preview_worker(2.4,10.72,2.32,.68,"snorkel","plumber","duo_clear","lip")
    return 6.77,12.31,1.8,2.33

def shut_lab(m):
    b=m.box
    # Low pressure bulb with an exposed ceramic stack and crooked pilot line.
    barrel(m,2,6.13,7.11,5.31,4.21,12.67,PAINT,BRASS,n=11)
    barrel(m,2,6.13,7.11,4.72,3.64,5.11,ARMOUR,CAST,n=11)
    barrel(m,1,11.63,8.03,3.26,3.17,14.93,PAINT,n=9)
    b(1.77,10.09,4.32,7.37,12.89,10.87,ARMOUR)
    b(1.46,12.1,4.64,5.11,14.64,8.68,BRASS)
    b(1.87,14.07,5.17,4.74,15.45,8.31,PAINT,up=STAMP)
    for x in (1.41,3.61):
        b(x,10.62,3.93,x+.97,13.97,4.74,AQUA)
        for y in (11.26,12.27,13.28):b(x-.17,y,3.76,x+1.18,y+.36,4.93,BRASS)
    b(1.21,1.11,4.18,2.37,11.12,6.04,ARMOUR,north=COIL)
    b(9.03,1.06,3.14,10.66,13.37,5.94,BRASS)
    b(9.37,4.22,2.91,10.38,11.18,3.52,AQUA)
    for y in (4.16,5.24,6.32,7.40,8.48,9.56,10.64):
        b(9.11,y,2.68,10.72,y+.42,3.87,BRASS,angle=-22.5)
    b(13.71,4.81,4.37,14.74,13.47,6.24,BRASS)
    b(10.31,12.32,5.19,14.58,13.58,7.48,ARMOUR)
    b(10.32,.76,3.16,14.63,3.23,7.47,FRAME,north=GRID)
    b(10.21,2.51,2.84,14.94,3.12,4.16,BRASS)
    pilot(m,11.81,1.16,2.36,2.16,1.39)
    return 6.68,12.62,2.11,2.42

def sluice_glass(m):
    if not m.crew and not m.lab:
        glass(m,11.63,3,1.94,9.13,2.21)
        return
    b=m.box
    if m.crew:
        # A fat tubular standpipe protected by two segmented steel guards.
        barrel(m,1,12.34,4.57,2.37,3.31,13.23,FRAME,n=9)
        for y in (2.68,11.86):
            barrel(m,1,12.34,4.57,2.64,16-y-.92,16-y,STEEL,n=9)
            barrel(m,1,12.34,4.57,2.73,16-y-.52,16-y-.24,ARMOUR,n=9)
        barrel(m,1,12.34,4.57,1.88,2.56,3.76,PAINT,n=7)
        b(11.17,3.29,1.76,13.51,12.01,2.59,COAL,north=BORE)
        for x in (10.59,13.78):
            b(x,3.24,2.07,x+.38,12.11,4.16,STEEL)
            for y in (3.17,7.31,11.33):
                b(x-.31,y,1.81,x+.71,y+.62,3.47,ARMOUR,north=STUD)
        for i in range(7):
            y=4.07+i*1.16
            b(11.06,y,1.14,11.38+(.38 if i%2 else .09),y+.15,1.93,STEEL)
        b(10.14,7.54,1.31,10.94,8.08,3.14,SIGNAL)
        b(13.71,7.54,1.31,14.44,8.08,3.14,SIGNAL)
        b=m.part("count1").box
        b(11.23,3,1.52,13.46,12.13,1.82,BLUE,north=BLUE)
        b=m.part("buoy").box
        b(11.89,3.05,1.21,13.26,3.28,1.59,AQUA,north=FROST)
        b(12.36,3.27,1.15,13.17,3.52,1.58,SIGNAL)
    else:
        # An eccentric graduated column with a second, much narrower leg
        # and a copper bridge joining the two at both ends.
        b(11.09,3.06,2.74,14.54,12.32,5.83,ARMOUR,north=FINS)
        for x,w in ((11.24,1.86),(13.65,.73)):
            b(x,2.87,2.52,x+w,12.37,3.93,COAL,north=BORE)
            for y in (2.91,11.94):
                b(x-.29,y-.31,2.02,x+w+.23,y+.31,4.26,BRASS,north=BAND)
            b=m.part("count1").box
            b(x+.06,3,2.35,x+w-.06,12.13,2.61,BLUE,north=BLUE)
            b=m.part("buoy").box
            b(x+.07,3.04,2.24,x+w-.07,3.37,2.52,SIGNAL,north=FROST)
            b=m.part("body").box
        for y in (3.58,4.85,6.12,7.39,8.66,9.93,11.20):
            b(12.68,y,2.06,13.45,y+.12,2.72,CERAMIC)
        b(11.67,12.23,2.49,14.23,12.98,3.78,BRASS)
        b(11.34,12.72,2.31,12.83,13.64,4.63,ARMOUR,up=STUD)
        b(11.39,13.31,2.24,13.62,13.94,3.56,SIGNAL,angle=22.5)
    m.part("body")

def sluice(m):
    b=m.box
    b(1.04,0,4.36,14.96,1.49,13.41,ARMOUR,down=GRID)
    b(1.15,1.39,9.76,14.74,13.31,13.03,m.choose(PAINT,ARMOUR,PAINT))
    for d in (0,1,4,5):endpoint(m,d,service=(d==0))
    x,y,r,z=m.choose(shut_north,shut_crew,shut_lab)(m)
    mouth(m);wet_wheel(m);return_valve(m);inlet(m)
    sluice_glass(m)
    gauge(m,x,y,r,z,HEAD,"pressure",6.13)
    # Top stem and split link behind the moving front wheel.
    b(4.72,10.26,4.43,7.37,13.72,8.68,CAST)
    b(5.03,13.71,6.14,8.98,14.64,9.81,ARMOUR)
    return [q for k in ("body","gate","act","count2","tap","sign_off") for q in m.parts[k]]+m.seated+getattr(m,"driver",[])

def main():
    for series in P.SERIES:
        paint(series)
        for k,fn in (("sluice",sluice),("booster",pump),("cistern",reservoir)):
            m=Press(series,k)
            assembly(m,fn(m))

if __name__=="__main__":main()
