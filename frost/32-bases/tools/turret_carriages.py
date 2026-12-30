"""Visible working ends of the older three weapons. Long parts follow the
actual slide, locking parts ride the head, and the fan has a hollow stator.
A spent charge and the shutter for clearing the drum have separate paths.
"""
from math import sqrt
from turret_mount import Casting
from iron_polar import loop

cover=Casting.cover
shell=Casting.shell


def narrow(parts,shoulder,ratio):
    """Leave the optical centre and the axial journal alone. Mill only
    the excess width of the old outer sheet, identically on adjacent faces."""
    for p in parts:
        for a in ('from','to'):
            v=p[a]
            d=abs(v[0]-8)
            if d>shoulder:v[0]=round(8+(1 if v[0]>8 else -1)*(shoulder+(d-shoulder)*ratio),4)


def nosering(m,x,r,t,z,Z,c,n):
    """A continuous machined face, genuine through bore and a dark lip
    rather than repeating an entire bolt texture on each tiny land."""
    face=m.choose('p_bore','throat','bearing')
    for j in range(n):
        pitch=2*r/n
        h=(j+.5)*pitch-r
        outer=sqrt(r*r-h*h)
        inner=sqrt(max(0,(r-t)**2-h*h))
        y=10-r+j*pitch
        for u,v in (((-outer,-inner),(inner,outer)) if inner else ((-outer,outer),)):
            uv=(.5-v/(2*r),1-(j+1)/n,.5-u/(2*r),1-j/n)
            m.box(x+u,y,z,x+v,y+pitch,Z,c,north=(face,uv),
                  west='rubber' if u>0 else c,east='rubber' if v<0 else c)


def tube(m):
    # The dark wall sits a full unit behind the lip. The same guard,
    # centreline and sight are used on the harmless spring demonstrator.
    narrow(m.parts['head'],2.78,.57)
    m.parts['carriage'].clear()
    b=m.part('carriage').box
    nosering(m,8,1.94,.77,.39,1.19,m.trim,11)
    loop(m,8,10,1.68,.54,1.09,2.1,m.edge,9)
    shell(m,8,10,1.7,1.64,1.96,5.17,m.case,'shadow',n=9)
    shell(m,8,10,.98,.98,1.74,2.01,'rubber','shadow',n=5)
    b(6.78,8.35,1.89,9.22,8.94,5.14,m.trim,north='tooth')
    for s in (-1,1):
        x=8+s*1.83
        for v in (9.21,10.79):
            u=8+s*1.32
            b(u-.14,v-.14,.33,u+.14,v+.14,.77,m.cuff,north='bolt')
        if m.crew:
            b(x-.34,9.27,1.62,x+.34,10.73,5.63,m.edge,north='bolt')
            for z in (2.31,3.54):
                b(x-.54,9.16,z,x+.54,10.84,z+.54,m.plate)
            b(x-.44,9.76,1.31,x+.44,10.24,3.93,m.trim,north='knob')
        elif m.lab:
            b(x-.39,9.48,1.36,x+.39,10.52,5.17,'cyan',north='glass')
            for z in (1.51,2.63,3.75):
                b(x-.51,9.26,z,x+.51,10.74,z+.47,'copper')
        else:
            b(x-.47,9.03,1.41,x+.47,10.97,5.41,m.edge,north='p_bolt')
            b(x-.31,9.46,1.32,x+.31,10.54,4.76,m.trim,north='p_slot')
            b(x-.54,9.21,2.14,x+.54,10.79,2.83,m.case)
    m.part('head')
    if m.crew:
        b(6.71,12.89,3.48,9.29,13.43,4.71,m.edge,north='rib')
        b(6.92,13.23,3.39,9.08,13.59,6.53,m.case)
        for x in (5.14,10.18):b(x,8.08,4.29,x+.68,9.26,6.81,m.edge,north='tooth')
    elif m.lab:
        b(6.74,12.88,3.58,9.23,13.47,6.32,'copper')
        b(6.67,12.83,3.39,7.77,13.27,6.49,'cyan',north='glass')
    else:
        for x in (6.34,9.29):b(x,11.31,4.06,x+.37,12.89,4.74,m.trim,north='p_slot')
    if m.kind=='dummy' and (m.lab or m.crew):
        z=11.92 if m.crew else 8.24
        b(6.88,12.28,z,9.12,12.97,z+1.05,m.trim,up='tooth')
        b(7.41,12.73,z+.15,8.59,13.26,z+.89,'hot')


def pair(m):
    # Slim the cast cheeks, preserving the original case artwork and both
    # feed rails. The two independent bolts share the service cartridge.
    narrow(m.parts['head'],3.54,.37)
    b=m.part('head').box
    for key,x in (('left',5.5),('right',10.5)):
        # Keep the polar overhead ejectors, rebuild the hotter end.
        m.parts[key]=[v for v in m.parts[key] if v['from'][1]>12]
        m.part(key)
        nosering(m,x,1.23,.54,1.09,1.88,m.cuff,9)
        loop(m,x,10,1.37,.64,1.76,2.47,m.edge,9)
        shell(m,x,10,1.53,1.49,2.29,4.44,m.case,'shadow',n=7)
        b(x-.83,9.17,2.07,x+.83,10.83,2.44,'rubber',north='shadow')
        for s in (-1,1):
            u=x+s*1.54
            b(u-.28,9.18,1.71,u+.28,10.82,5.31,m.trim,north='bolt')
            b(u-.31,9.41,2.59,u+.31,10.59,4.29,m.edge)
        b(x-.93,11.16,2.01,x+.93,11.71,4.56,m.edge,north='rib')
        # One pale band on the first bolt, two on the second.
        for u in ((-.23,) if x<8 else (-.63,.19)):
            b(x+u,11.21,1.92,x+u+.44,11.79,3.06,m.plate)
        if m.lab:
            for z in (2.34,3.33):
                b(x-1.11,8.19,z,x+1.11,8.78,z+.51,'copper')
        if m.crew: b(x-.89,8.53,2.43,x+.89,9.37,5.11,m.edge,north='vents')
    # The moving rocker has its own trunnion under the stationary sight.
    m.part('head')
    b(7.27,7.41,4.54,8.73,9.01,6.73,m.trim,north='bearing')
    m.parts['tray'].clear()
    m.part('tray')
    cover(m,4.57,7.44,3.14,11.43,8.16,5.13,m.edge,.19,'tooth')
    for x in (5.43,10.57):
        b(x-.93,7.27,3.11,x+.93,7.69,4.88,m.trim)
        for u in (x-.7,x+.53):
            b(u,7.34,2.98,u+.19,8.11,4.23,m.cuff)
    b(7.34,7.29,2.87,8.66,8.36,5.12,m.grip,north='bolt')
    m.part('head')
    # The lower two fins are fixed. Only the light upper half rotates.
    b(4.09,8.09,12.13,11.91,10.07,12.74,m.edge,south='vents')
    m.parts['vent'].clear()
    m.part('vent')
    b(5.37,10.14,12.58,10.63,11.73,12.93,m.case,south='cool',north='bent_fin')
    b(4.21,11.44,12.34,11.79,12.07,13.09,m.trim,south='rib')
    for x in (5.21,9.87):
        b(x,10.19,12.89,x+.93,11.31,13.07,m.edge,south='mesh')
    if m.lab:
        from iron_captions import note
        b(5.43,10.15,12.92,10.57,11.72,13.24,'pale',south=note('miss'))


def fan(m):
    # Reuse the blades, cooler flaps, polar frost and eyepiece. The old
    # grille covered the working edges at high pitch. An annular air horn
    # seats the shaft behind an honest gap between rotor and stator.
    m.parts['head'].clear()
    b=m.part('head').box
    cover(m,4.04,7.38,4.79,11.96,12.66,11.17,m.edge,.68,'mesh',rear='vents')
    shell(m,8,10,3.89,3.57,3.32,5.81,m.case,'mesh',n=11)
    b(7.36,9.36,2.94,8.64,10.64,4.16,m.trim)
    # Keep the lower course of fins on the stator. The lighter upper
    # louvre clears the raised power saddle at full heat and elevation.
    b(4.05,7.88,10.92,11.95,9.39,11.31,m.edge,south='vents')
    for leaf in m.parts['vent']:
        if leaf['from'][1]<11:
            for corner in ('from','to'):
                v=leaf[corner]
                v[1]=round(11.57+(v[1]-11.57)*.615,4)
    loop(m,8,10,3.91,.54,2.91,4.12,m.case,15)
    loop(m,8,10,3.73,.41,2.24,3.27,m.plate,15)
    loop(m,8,10,3.59,.32,1.93,2.38,m.trim,15)
    for x in (5.28,10.39):
        for y in (7.59,12.41):
            b(x,y-.16,1.11,x+.33,y+.16,3.63,m.trim)
            u=x-.31 if x<8 else x+.02
            b(u,y-.31,1.19,u+.62,y+.31,1.78,m.edge,north='bolt',east='bolt',west='bolt')
    if m.lab or m.crew:
        for key in ('louver','chill'):
            for q in m.parts[key]:
                for f in ('from','to'):
                    v=q[f]
                    v[0]=round(8+(v[0]-8)*(.49 if key=='louver' else .39),4)
                    if key=='chill':v[1]=round(10+(v[1]-10)*.68,4)
    for s in (-1,1):
        x=8+3.46*s
        # The return comes down outside the cylindrical cold chamber.
        b(x-.53,9.64,3.99,x+.53,12.27,5.09,m.trim)
        b(x-.44,11.97,4.07,x+.44,13.07,9.87,m.cuff,up='coil')
        b(x-.51,9.43,9.28,x+.51,12.77,10.41,m.case)
        for z in (5.23,8.17):
            b(x-.59,11.93,z,x+.59,13.22,z+.68,m.edge,up='bolt')
    b(5.31,12.47,6.68,10.69,13.41,10.73,m.case,up='cool')
    if not m.crew and not m.lab:
        for x in (4.41,10.89):
            b(x,11.74,3.96,x+.71,13.76,5.27,'p_ice',north='p_cold')
            b(x-.14,13.21,4.11,x+.85,13.95,9.97,'d_slate')
            b(x+.06,13.76,5.28,x+.65,14.14,9.46,'p_ice')
        for x in (5.65,7.76,9.87):
            b(x,13.04,6.61,x+.48,13.66,10.81,'p_steel')
        b(6.48,6.83,6.35,9.52,7.77,10.06,m.trim,north='p_vent')
    m.part('body')


def refit(m):
    if m.kind=='squall':fan(m)
    elif m.kind=='ratchet':pair(m)
    else:tube(m)
    b=m.part('head').box
    half=5.11 if m.kind in ('ratchet','squall') else 3.97
    b(8-half,9.54,7.53,8+half,10.46,8.47,m.trim)
    if 'warning' in m.parts:
        # The caution flag folds into the upper half of the rear vent.
        for p in m.parts['warning']:
            for key in ('from','to'):
                a=p[key]
                a[1]=round(11.57+(a[1]-11.57)*(.45 if m.kind=='ratchet' else .57),4)
    m.part('body')
