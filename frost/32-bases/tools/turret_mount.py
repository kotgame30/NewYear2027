"""Pedestals, trunnions and calibrated panels for the two powered turrets.

The world-facing side is north (-Z), in sixteenths. Press already handles
the mirroring used by the underlying power_forms authoring system.
"""
from math import sqrt
from iron_shop import Press
from iron_polar import loop
import turret_ink


class Casting(Press):
    def __init__(self,series,kind):
        super().__init__(series,kind)
        self.rail=kind=='railgun'
        self.case=self.choose('t_field','t_alum','t_orchid')
        self.edge=self.choose('t_drab','t_slate','t_amethyst')
        self.plate=self.choose('t_cream','t_frost','t_pearl')
        self.trim=self.choose('t_titan','t_tungsten','t_copper')
        self.grip=self.choose('t_resin','t_yellow','t_turquoise')
        self.kit=[]

    def cover(self,x,y,z,X,Y,Z,c,r=.56,front=None,rear=None,**faces):
        """Clipped shoulder with continuous printing across the two rolled lips."""
        assert r*2<min(X-x,Y-y)
        for a,b,w in ((y,y+r,r),(y+r,Y-r,0),(Y-r,Y,r)):
            uv=(w/(X-x),1-(b-y)/(Y-y),1-w/(X-x),1-(a-y)/(Y-y))
            self.box(x+w,a,z,X-w,b,Z,c,north=(front or c,uv),south=(rear or c,uv),
                     down=c if not w or a==y else None,up=c if not w or b==Y else None,**faces)

    def shell(self,x,y,rx,ry,z,Z,c,front=None,rear=None,n=9):
        """Meet a cylindrical casting with a pressed oval rather than a square cap."""
        for i in range(n):
            w=sqrt(1-((i+.5)*2/n-1)**2)
            v=((1-w)*.5,1-(i+1)/n,(1+w)*.5,1-i/n)
            self.box(x-w*rx,y-ry+2*ry*i/n,z,x+w*rx,y-ry+2*ry*(i+1)/n,Z,c,
                     north=(front or c,v),south=(rear or c,v),
                     up=c if i>=n//2 else None,down=c if i<=n//2 else None)

    def rim(self,x,y,r,t,z,Z,c,n=9):
        loop(self,x,y,r,t,z,Z,c,n)

    def bolt(self,x,y,z,r=.43,deep=.39,c='t_cast'):
        self.box(x-r,y-r,z,x+r,y+r,z+deep,c,north='t_anchor')

    def boss(self,x,X,y,z,r,c):
        # A flush end cap and continuous journal around the X trunnion.
        for i in range(7):
            w=sqrt(1-((i+.5)*2/7-1)**2)
            v=((1-w)*.5,1-(i+1)/7,(1+w)*.5,1-i/7)
            self.box(x,y-r+2*r*i/7,z-r*w,X,y-r+2*r*(i+1)/7,z+r*w,c,
                     west=('t_rotor',v),east=('t_rotor',v),
                     up=c if i>=3 else None,down=c if i<=3 else None)


def foundation(m):
    """Stable feet and chassis remain in the chunk mesh. The back is laid out
    to TurretHandle.PIN and TRAY. The cable ends really touch both sockets."""
    b=m.part('body').box
    case,edge,trim=m.case,m.edge,m.trim
    if m.rail:
        banks(m)
    elif m.crew:
        # Split skis. Rounded noses leave a broad notch under the power key.
        for x in (3.2,12.8):
            m.cover(x-2.27,0,1.52,x+2.27,2.73,14.53,edge,.57)
            m.shell(x,2.56,2.64,1.87,.98,13.83,case,edge,trim,n=7)
            b(x-1.42,.09,1.36,x+1.42,.64,14.81,'t_rubber',down='tread')
            for z in (4.11,9.78):
                m.shell(x,2.56,2.73,1.9,z,z+.43,trim,n=7)
        m.cover(3.21,1.12,1.44,12.79,4.14,14.52,trim,.49,'t_brushed')
        b(5.47,3.54,2.24,10.53,4.26,4.87,'t_alum',up='t_brushed')
    elif m.lab:
        # Low, unbalanced table riding on clamped porcelain feet.
        for x in (.95,11.67):
            for z in (1.22,10.01):
                b(x,0,z,x+3.38,.88,z+4.41,edge,down='tread')
                b(x+.31,.83,z+.16,x+3.07,1.93,z+4.19,m.plate,north='t_tap')
                b(x+.22,1.39,z+.14,x+3.14,1.81,z+4.34,trim)
        m.cover(.66,1.77,1.33,15.34,3.86,14.42,case,.42,edge)
        b(.61,2.56,1.21,15.39,3.07,14.54,trim)
        m.cover(1.43,3.71,2.42,14.57,4.14,13.46,edge,.15)
        for i in range(3):
            z=4.27+2.11*i
            b(.28,1.97,z,1.78,3.86,z+1.27,m.plate,west='t_coil')
            b(14.55,1.56,z,15.72,3.61,z+1.33,trim,east='t_plug')
        b(.51,1.04,4.41,1.57,2.09,11.58,edge)
    else:
        # Cast iron runners on rubber isolators and four anchor bolts.
        for x in (.71,11.41):
            b(x,0,.96,x+3.88,1.01,14.94,'t_rubber',north='tread',down='tread')
            b(x+.13,.93,1.16,x+3.75,2.59,14.73,edge,north='t_anchor')
        m.cover(.96,1.72,1.48,15.04,3.97,14.56,case,.48,edge)
        b(.72,2.69,1.67,15.28,3.06,14.36,trim)
        for x in (1.14,13.33):
            for z in (1.9,11.74):
                b(x,3.14,z,x+1.53,4.13,z+1.64,edge,up='t_anchor')
        b(1.06,1.44,5.47,14.96,3.51,10.94,edge,west='t_vent',east='t_vent')
    b(5.43,0,5.48,10.57,1.91,10.52,'t_rubber',down='inlet')
    # The vertical rear shoe ends in the actual contact centre, never at
    # the height of the plinth. The rotating equipment clears it at all angles.
    b(6.54,1.92,12.74,9.46,4.28,15.85,edge,south='t_vent')
    b(7.08,3.86,14.82,8.92,8.52,15.79,'t_rubber')
    for y in (4.31,5.97):
        b(6.86,y,14.73,9.14,y+.51,15.92,trim)
    b(6.61,6.61,15.14,9.39,9.39,16,edge,south='inlet')
    b(6.39,6.44,14.94,9.61,9.56,15.38,trim,north='t_vent')
    # The central kingpin and the thrust race are a stationary lower ring
    # and a separate yawing upper ring without an overlapping planar face.
    m.collar(8,8,4.55,3.61,4.39,'t_cast','tooth',7)
    m.collar(8,8,4.13,4.35,4.56,m.trim,m.edge,7)
    control(m)
    if not m.rail:
        b(4.99,3.36,1.91,11.01,4.22,3.89,m.edge,up='range_strip')
        panel(m)


def banks(m):
    """Two low runners take the reaction force. Leave an air gap between the
    central bridge, the separate bearing blocks and the capacitor cassettes."""
    b=m.part('body').box
    b(4.28,.97,4.24,11.72,4.09,12.33,m.edge,north='t_vent')
    b(2.07,1.26,4.13,13.93,2.38,6.41,m.trim)
    b(1.86,1.38,10.38,14.14,3.52,14.09,m.case)
    m.cover(5.41,1.15,3.41,10.59,3.22,5.08,m.edge,.41,'t_vent')
    b(5.72,2.65,3.63,10.28,3.33,4.55,m.trim,up='t_vent')
    m.status_at(6.77,1.43,2.94,2.46,1.46)
    for sign in (-1,1):
        x=8+sign*5.31
        for z in (.19,10.93):
            b(x-2.27,0,z,x+2.27,.68,z+4.43,'t_rubber',down='tread',north='tread')
            b(x-1.98,.49,z+.08,x+1.98,1.39,z+4.32,m.edge)
        b(x-2.18,.73,1.21,x+2.18,1.65,14.61,m.trim)
        b(x-1.91,1.05,3.28,x+1.91,2.31,13.22,m.edge)
        b(x-1.98,1.24,11.79,x+1.98,4.31,14.25,m.edge,east='t_vent',west='t_vent')
        b(x-1.67,4.18,11.97,x+1.67,4.57,13.9,m.case,up='t_plate' if m.crew else 't_anchor')
        # A horizontal bridge is separated from the load-bearing shoes by
        # two real windows. The tower pivots at the centre, clear of the fins.
        u=x-sign*1.52
        b(u-.67,1.22,2.39,u+.67,3.48,12.07,m.case)
        for i in range(4):
            z=4.37+i*2.08
            if m.lab:
                m.collar(x,z,1.01,2.16,4.38,m.trim,'t_coil',7)
                for y in (2.43,3.16,3.94):
                    b(x-1.39,y,z-.77,x+1.39,y+.41,z+.77,m.plate)
                m.collar(x,z,.67,4.31,4.81,m.edge,'t_tap')
            elif m.crew:
                b(x-1.54,1.81,z-.99,x+1.54,4.23,z+.99,m.case,west='t_brushed',east='t_brushed')
                b(x-1.22,4.17,z-.92,x+1.22,4.48,z+.92,m.plate,up='t_plate')
                b(x-.7,4.32,z-.66,x+.7,4.83,z+.66,m.trim,up='t_rotor')
            else:
                b(x-1.66,1.99,z-.96,x+1.66,4.36,z+.96,m.edge,west='t_vent',east='t_vent')
                b(x-1.37,4.21,z-.79,x+1.37,4.48,z+.79,m.plate,up='t_coil')
                b(x-1.83,1.58,z-.92,x+1.83,3.92,z-.63,m.trim)
        a=x+sign*1.92
        b(a-.19,1.83,2.88,a+.19,2.83,12.61,'t_soot')
        for z in (2.78,12.14):b(a-.26,1.66,z,a+.26,3.16,z+.52,m.trim)
        m.part('bus')
        b(a-.25,2.03,3.28,a+.25,2.63,12.12,'t_neon')
        m.part('body')
        shoe(m,x,sign)


def shoe(m,x,sign):
    """Two horizontal telltales and the moving rack sit on wide recoil stops."""
    b=m.part('body').box
    if m.crew:
        m.cover(x-2.29,.76,.53,x+2.29,4.16,3.49,m.trim,.69)
        m.cover(x-2.11,2.14,.42,x+2.11,4.34,3.23,m.case,.49)
        b(x-.83,4.06,1.24,x+.83,4.57,2.79,m.grip,up='t_brushed')
    elif m.lab:
        m.cover(x-2.24,.75,.49,x+2.24,3.96,3.54,m.edge,.34)
        for u in (x-2.26,x+1.85):
            b(u,1.27,.34,u+.41,4.48,2.91,m.trim,north='t_coil')
            b(u-.08,3.86,.27,u+.49,4.31,3.29,m.plate)
    else:
        b(x-2.22,.74,.51,x+2.22,4.04,3.47,m.edge)
        m.cover(x-2.09,1.89,.44,x+2.09,4.37,3.31,m.case,.33)
        for u in (x-1.63,x+.54):
            b(u,4.02,1.13,u+1.09,4.57,2.67,m.trim,up='t_anchor')
    for key,c in (('body','t_cold'),('aim','t_spark'),('ready','t_hot')):
        m.part(key)
        b(x-1.62,.92,.31 if key=='body' else .23,x+1.62,1.62,.72 if key=='body' else .39,c)
    m.part('body')
    if not m.crew and not m.lab:
        # A steel guard in front of the warning strip leaves four bright
        # openings visible from a corridor, including a low viewing angle.
        for u in (-1.68,-.84,0,.84,1.68):
            b(x+u-.07,.82,.11,x+u+.07,1.72,.57,m.trim)
        for y in (.78,1.64):b(x-1.81,y,.08,x+1.81,y+.11,.51,m.edge)
    if sign<0:
        b(x-1.22,1.77,.27,x+1.22,3.84,.62,m.trim,north='t_warning')
        for u in (x-1.58,x+1.58):m.bolt(u,2.76,.25,.19,.38)
    else:
        b(x-1.63,1.93,.27,x+1.63,3.67,.62,m.trim,north='t_charge'+m.choose('','_g','_i'))
        m.part('needle')
        b(x+1.18,1.89,.17,x+1.34,3.78,.26,m.grip if m.crew else 't_oxide')
        b(x+1.02,3.49,.09,x+1.5,3.99,.48,m.trim,north=('t_arrow',(0,1,1,0)))
        m.part('body')


def control(m):
    """Front mechanical light and sight. Rear latch and protected load cover."""
    b=m.part('body').box
    case,edge,trim=m.case,m.edge,m.trim
    if not m.rail:
        m.cover(5.61,.91,.85,10.39,3.3,2.96,edge,.37)
        for x in (6.02,9.98):m.bolt(x,2.12,.68,.26,.33)
        m.status_at(6.77,1.38,.44,2.46,1.46)
    # Pin on the left of the service face. The red handle has real travel
    # on switching the line, even with no incoming power.
    m.cover(2.07,1.78,14.06,6.17,6.42,14.61,edge,.54,rear='t_ram')
    b(2.21,1.26,12.81,5.91,3.79,14.37,edge)
    for x in (2.43,4.94):
        b(x,2.77,14.44,x+.82,5.96,15.14,'t_copper',south='t_coil')
        b(x-.07,4.78,15.07,x+.9,5.81,15.56,trim,south='t_tap')
    b(3.52,2.88,14.52,4.71,5.68,15.03,'t_soot')
    m.part('switch')
    b(3.69,3.21,15.12,4.54,5.23,15.67,'t_titan')
    b(3.29,4.93,15.28,4.93,5.58,15.94,'t_oxide',south='t_heat' if not m.rail else 't_belt')
    m.part('body')
    m.cover(9.49,1.94,14.06,14.71,6.46,14.66,edge,.51,rear='t_feed' if not m.rail else 't_coil')
    b(9.87,1.34,12.73,14.12,3.61,14.28,edge)
    if m.rail:
        # Fixed inspection plate. A railgun has no ammunition loading door.
        b(9.83,2.53,14.53,14.38,5.92,15.17,trim,south=m.choose('t_gunner','t_brand','t_instruction'))
        for x in (9.94,13.78):
            b(x,2.33,14.79,x+.47,2.98,15.33,edge,south='t_anchor')
    else:
        for x in (9.47,14.18):
            b(x,1.19,14.49,x+.53,6.17,15.29,trim,south='t_spine')
        b(10.49,2.76,14.41,13.63,5.76,14.85,'t_titan',south='t_heat')
        m.part('lid')
        b(9.97,2.87,14.95,14.21,6.03,15.39,case)
        b(10.03,2.98,15.34,14.15,5.51,15.51,edge,south=m.choose('t_shorted','t_brand','t_forged_i'))
        for x in (10.13,13.44):b(x,5.49,15.24,x+.59,6.15,15.73,trim)
        b(10.32,5.67,15.58,13.86,6.18,15.97,m.grip)
    m.part('body')


def panel(m):
    b=m.part('body').box
    # Front dial stays visible even when the head is fully depressed.
    # An offset pointer pivots at the physical punch mark of the dial.
    x,y=12.71,2.39
    face='t_temp'+m.choose('','_g','_i')
    if m.lab:
        m.cover(10.61,.41,.76,14.91,4.46,2.63,m.trim,.69)
        for u in (11.26,13.85):b(u,3.66,1.08,u+.53,4.94,2.58,m.plate)
    else:
        m.shell(x,y,2.13,2.1,.71,2.94,m.edge,n=7)
    m.disc(x,y,1.92,.48,1.46,face,m.trim,steps=9)
    m.part('needle')
    b(x-.093,y-.31,.21,x+.093,y+1.31,.38,'t_oxide' if not m.crew else 't_yellow')
    b(x-.21,y-.21,.17,x+.21,y+.21,.37,'t_cast',north='t_anchor')
    # The wire guard is in front of the active red glass, with an open centre.
    m.part('body')
    x=3.19
    if m.crew:
        m.shell(x,2.42,1.98,1.8,.74,2.51,m.trim,n=7)
    else:
        m.cover(1.19,.74,.72,5.19,4.06,2.67,m.edge,.49,m.plate)
    m.disc(x,2.48,1.35,.59,1.24,'t_pressure',m.edge,steps=7)
    for key,c in (('aim','t_spark'),('ready','t_hot')):
        m.part(key)
        m.disc(x,2.48,1.26,.51,.69,c,m.trim,steps=5)
    m.part('body')
    if m.lab:
        for u in (1.51,4.63):b(u,1.19,.34,u+.25,3.73,.95,m.trim)
    elif m.crew:
        for v in (1.23,3.51):b(1.98,v,.32,4.39,v+.22,.86,m.edge)
    else:
        for u in (2.31,3.9):b(u,1.16,.31,u+.16,3.74,.94,m.trim)
        for v in (1.53,3.14):b(1.83,v,.28,4.59,v+.17,.86,m.trim)


def yaw(m):
    b=m.part('yaw').box
    m.collar(8,8,3.98,4.52,5.11,m.edge,m.trim,7)
    m.collar(8,8,3.69,5.04,5.39,m.trim,m.case,5)
    b(7.68,4.57,3.34,8.32,5.08,5.09,m.grip,north='t_arrow')
    for s in (-1,1):
        x=8+s*5.41
        c=m.trim if m.crew else m.case
        b(min(x,8)-.63,4.97,6.46,max(x,8)+.63,5.56,9.54,m.edge)
        if m.lab:
            for z in (6.72,8.63):
                b(x-.48,5.46,z,x+.48,10.57,z+.78,m.trim)
                for y in (6.21,7.88,9.32):b(x-.61,y,z-.11,x+.61,y+.39,z+.89,m.plate)
        else:
            m.cover(x-.86,5.27,6.46,x+.86,10.48,9.54,c,.38)
            b(x-.61,5.82,6.31,x+.61,8.34,6.52,m.edge,north='t_vent')
        if m.crew:
            m.boss(x-1.01,x+1.01,10,8,1.96,m.trim)
            m.boss(x-1.15,x+1.15,10,8,1.21,m.edge)
            b(x-.88,5.61,8.13,x+.88,7.51,9.81,m.trim,east='t_brushed',west='t_brushed')
        elif m.lab:
            m.boss(x-.82,x+.82,10,8,1.58,m.trim)
            b(x-.97,9.41,7.37,x+.97,10.59,8.63,m.edge,east='t_plug',west='t_plug')
            b(x-.22,6.15,6.31,x+.22,9.19,7.08,m.grip)
        else:
            b(x-1.01,8.71,6.63,x+1.01,11.29,9.37,m.edge,east='t_rotor',west='t_rotor')
            b(x-1.15,9.33,7.29,x+1.15,10.67,8.71,m.trim,east='t_anchor',west='t_anchor')
            b(x-.71,5.31,9.32,x+.71,9.46,9.93,m.edge)
            b(x-.91,6.32,7.02,x+.91,8.46,9.14,m.trim,east='t_plate',west='t_plate')
    m.part('body')
