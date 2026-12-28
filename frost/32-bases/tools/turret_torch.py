"""Short exit and split throttle. The glowing throat is visible only in
the published firing phase. Tank fill is the actual remaining four doses.
"""


def jet(m):
    b=m.part('head').box
    # Common physical axle. Only its centre intersects the yaw trunnions.
    b(3.43,9.54,7.53,12.57,10.46,8.47,'t_cast')
    if m.crew:ovoid(m)
    elif m.lab:retort(m)
    else:jacket(m)
    mouth(m)
    chamber(m)
    relief(m)
    m.part('body')


def jacket(m):
    b=m.box
    m.cover(4.09,7.12,4.52,11.91,12.91,11.98,m.case,.86,m.edge,'t_vent')
    m.cover(4.24,7.43,4.32,11.76,12.6,6.15,m.plate,.61)
    b(4.44,12.03,5.17,11.56,13.07,11.39,m.case)
    for x in (4.11,11.26):
        b(x,7.84,5.43,x+.63,11.97,11.63,m.trim)
        b(x+.06,8.06,5.21,x+.57,11.74,11.39,m.case,west='t_vent',east='t_vent')
        m.bolt(x+.36,7.94,4.24,.21,.56)
    # A Bakelite grip inside a thick bridge. The outer shoe is the
    # protective hoop, separated from the grip by a visible air gap.
    for x in (5.66,9.58):
        b(x,12.91,6.45,x+.76,14.48,8.03,m.edge)
        b(x+.12,13.19,6.28,x+.61,13.89,6.56,m.trim,north='t_anchor')
    b(5.96,13.21,6.82,10.14,13.82,7.58,'t_resin')
    b(5.76,14.22,6.27,10.24,14.75,8.17,m.case)
    b(6.41,12.91,9.62,9.59,13.26,10.73,m.trim,up='t_vent')
    # Thick pressed roof above the short orifice. Its rolled lip is painted,
    # leaving the red valve and the adjacent sight gauge visible.
    m.cover(5.93,11.69,2.63,10.07,12.34,5.12,m.case,.23)
    b(6.33,11.54,2.26,9.67,12.01,2.93,m.edge)


def ovoid(m):
    b=m.box
    # Riveted pressure shell, tapering end domes and twin external bands.
    m.shell(8,10.1,3.98,3.46,5.37,10.86,m.case,'t_plate','t_brushed')
    m.shell(8,10.1,3.71,3.18,4.69,11.57,m.case,'t_plate','t_plate')
    m.shell(8,10.1,3.26,2.81,4.16,11.89,m.trim,m.case,m.edge,n=7)
    for z in (5.75,9.91):
        m.shell(8,10.1,4.14,3.64,z,z+.56,m.edge,n=9)
        for x in (3.81,11.54):
            b(x,10.82,z-.27,x+.65,11.59,z+.83,m.trim,west='t_anchor',east='t_anchor')
    b(5.84,12.64,4.18,10.16,13.41,5.98,m.trim)
    b(6.62,13.16,4.35,9.38,13.76,5.17,m.edge,up='t_brushed')
    b(7.11,13.38,7.14,8.89,13.85,9.13,m.case,up='t_brand')
    # The inspection port is recessed into a separate bolted ring.
    m.disc(8,12.36,.74,3.21,4.87,'t_port',m.edge,steps=7)
    for x in (4.48,10.93):
        b(x,7.91,5.56,x+.59,9.51,9.94,m.trim,west='t_vent',east='t_vent')
    b(5.91,7.09,4.92,10.09,7.77,9.65,m.trim)
    b(6.16,7.17,4.76,9.84,7.66,5.22,m.grip)


def retort(m):
    b=m.box
    m.cover(4.51,7.24,5.28,11.16,12.51,11.91,m.case,.72,m.plate,m.edge)
    b(5.61,8.93,4.58,9.81,12.68,6.34,m.edge)
    b(4.57,7.22,6.32,10.86,7.83,10.47,m.trim)
    # Left tank, bent neck and cable shroud to the off-axis valve.
    m.collar(10.98,5.06,1.58,7.11,13.41,m.trim,m.trim,7)
    m.collar(10.98,5.06,1.34,13.37,13.88,m.edge,m.plate,7)
    b(10.56,13.77,4.79,11.43,14.52,5.57,m.trim)
    b(8.46,13.83,4.84,10.99,14.43,5.51,m.trim)
    b(8.29,12.41,4.78,8.93,14.38,5.59,m.trim)
    for z in (6.97,8.39,9.81):
        b(4.14,8.46,z,5.23,11.45,z+.71,m.trim,west='t_coil')
    # Oversized heat deflector on its own two brackets.
    for x in (5.84,8.73):b(x,11.99,3.62,x+.57,13.16,5.62,m.trim)
    b(5.47,12.71,3.13,9.61,13.62,3.92,m.plate,angle=22.5,axis='x')
    b(5.64,12.88,2.98,9.42,13.58,3.27,m.edge,north='t_heat',angle=22.5,axis='x')
    b(5.63,12.44,5.56,7.76,13.94,6.51,m.case)
    b(6.07,12.28,6.41,7.41,13.27,10.57,m.trim,up='t_coil')


def mouth(m):
    b=m.part('head').box
    x,y=8,10
    m.shell(x,y,1.99,1.99,2.62,6.06,m.edge,'t_shield',n=9)
    m.rim(x,y,1.86,.51,1.78,3.49,m.choose('t_titan','t_alum','t_copper'),9)
    m.rim(x,y,1.66,.44,1.01,1.94,m.choose('t_cast','t_tungsten','t_amethyst'),9)
    if m.crew:
        m.rim(x,y,1.76,.39,1.33,1.77,'t_alum',9)
    elif m.lab:
        m.rim(x,y,1.81,.44,1.12,1.49,'t_copper',7)
    else:
        for u in (6.63,9.13):
            for v in (8.76,10.95):b(u,v,1.13,u+.24,v+.32,2.82,m.trim)
    # A real slit, not a painted line on the nose. Both shutters fold
    # backwards from the same hinges and stay inside the cylindrical throat.
    for h in (-1,1):
        m.part('upper' if h>0 else 'lower')
        bottom=10.045 if h>0 else 8.86
        b(6.87,bottom,1.16,9.13,bottom+1.095,1.39,m.trim,north='t_vent')
        panel=bottom+.07 if h>0 else bottom+.13
        b(7.32,panel,1.09,8.68,panel+.9,1.24,m.edge,north=('t_heat',(0,0 if h>0 else .5,1,.5 if h>0 else 1)))
    m.part('firing')
    m.disc(x,y,1.2,1.25,2.65,'t_flame','t_hot',steps=7)
    m.disc(x,y,.76,1.06,1.32,'t_spark','t_flame',steps=5)
    m.part('head')
    # Side-driven valve. The pointers track an actual warning/lock/fire
    # pulse and visibly unwind before the cooling louvres close.
    x,y=(4.78 if m.lab else 5.21),10.49
    r=m.choose(1.37,1.23,1.77)
    m.disc(x,y,r*.84,3.41,5.94,'t_rotor',m.edge,steps=7)
    b(x-.31,y-.31,2.58,x+.31,y+.31,4.11,'t_cast')
    b(4.81,8.28,4.14,5.61,10.23,5.86,m.trim,north='t_coil')
    m.part('valve')
    c=m.choose('t_oxide','t_yellow','t_turquoise')
    m.rim(x,y,r,.36 if not m.lab else .46,2.46,2.97,c,9)
    for a in (0,90) if not m.lab else (0,90,45,-45):
        if a==90:b(x-r+.25,y-.13,2.57,x+r-.25,y+.13,2.93,c)
        else:b(x-.13,y-r+.25,2.57,x+.13,y+r-.25,2.93,c,angle=a)
    b(x-.39,y-.39,2.28,x+.39,y+.39,2.83,m.trim,north='t_anchor')
    b(x-.22,y+r-.31,2.15,x+.22,y+r+.05,2.64,m.plate)


def chamber(m):
    """Four marks on the protected window line up with the true fuel column."""
    b=m.part('head').box
    x=10.98
    if not m.lab:
        m.collar(x,5.54,1.28,7.56,12.41,m.case,m.plate,7)
        m.collar(x,5.54,1.07,12.33,12.94,m.trim,m.edge,5)
        b(x-.39,12.71,5.13,x+.39,13.32,5.98,m.grip,up='t_anchor')
        if m.crew:
            b(9.84,8.11,4.27,12.06,11.73,5.36,m.trim)
        else:
            b(9.92,7.66,4.27,12.19,12.24,5.37,m.case)
        for v in (7.51,11.86):m.collar(x,5.54,1.39,v,v+.54,m.edge,m.trim,7)
    else:
        for v in (7.61,12.26):m.collar(x,5.06,1.66,v,v+.52,m.edge,m.plate,7)
    z=3.12 if m.lab else 3.78
    if m.crew:
        m.shell(x,9.99,1.23,2.41,3.98,4.84,m.case,m.trim,n=9)
    b(10.19,7.93,z,11.85,12.01,5.39,m.edge,north='t_cold')
    for u in (10.13,11.54):
        b(u,7.87,z-.23,u+.37,12.13,z+.71,m.trim)
    for v in (7.75,11.73):b(10.19,v,z-.31,11.81,v+.51,z+.81,m.plate)
    for j in range(5):
        h=8.23+.87*j
        b(11.25,h,z-.41,11.83,h+.13,z-.13,'t_white')
    m.part('fuel')
    b(10.53,8.25,z-.15,11.51,11.73,z+.23,'t_fuel')


def relief(m):
    b=m.part('head').box
    # Front and rear stops for the pressure slide. A passive heat shield
    # exposes the ribs during the real cooldown, including a partial restore.
    b(5.84,8.06,11.29,10.16,11.94,12.09,m.edge,south='t_vent')
    for x in (5.51,10.05):b(x,8.11,11.62,x+.44,12.31,12.52,m.trim,south='t_tap')
    m.part('cool')
    for y in (8.25,9.06,9.87):
        b(5.94,y,12.11,10.06,y+.52,12.59,m.case,south='t_brushed' if m.crew else m.case)
    b(7.66,8.18,11.86,8.34,10.46,12.22,m.trim)
