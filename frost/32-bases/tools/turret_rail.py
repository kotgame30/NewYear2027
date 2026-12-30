"""Visible gap along both rails. Charged inserts are selected by the seven
actual steps of charge, without guessing how long the server has run."""
from iron_workshop import preview_worker
from turret_torch import relief


def rail(m):
    b=m.part('head').box
    b(3.43,9.54,7.53,12.57,10.46,8.47,'t_cast')
    # The split breech is the only bridge across the two guides. There are
    # no solid faces across the firing path ahead of it.
    m.cover(4.53,7.35,8.32,11.47,12.22,11.96,m.edge,.64,'t_vent')
    b(6.96,8.86,7.87,9.04,11.14,8.59,m.trim,north='t_shield')
    b(6.88,7.19,7.41,9.12,8.89,10.44,m.trim,north='t_coil')
    if m.crew:streamlined(m)
    elif m.lab:arch(m)
    else:bridge(m)
    rear(m)
    muzzle(m)
    relief(m)
    if m.crew:observer(m)
    m.part('body')


def bridge(m):
    b=m.part('head').box
    # Laminated switchgear and staggered ceramic ribs, with the capacitors
    # exposed above a bolted double iron beam.
    for x in (4.11,9.92):
        m.cover(x,7.16,7.15,x+1.97,12.58,11.89,m.case,.47,'t_vent')
        b(x+.12,10.54,7.86,x+1.85,13.01,11.82,m.edge,west='t_vent',east='t_vent')
        b(x+.37,12.86,8.34,x+1.6,13.49,11.23,m.plate,up='t_anchor')
        m.bolt(x+.89,8.34,6.91,.39,.39)
    m.cover(4.06,7.44,10.61,11.94,8.09,12.1,m.trim,.17)
    m.part('sled')
    for s in (-1,1):
        x=8+s*2.34
        b(x-.83,8.98,1.31,x+.83,11.02,9.08,m.edge,north='t_ram')
        for y in (8.81,10.63):b(x-1.11,y,1.25,x+1.11,y+.52,7.16,m.trim)
        b(x-.53,9.19,1.12,x+.53,10.81,2.14,'t_soot',north='t_vent')
        b(x-.57,9.27,1.05,x+.57,10.73,1.17,'t_cast',north='t_coil')
        for z in (4.45,5.27,6.09,6.91):
            m.cover(x-1.29,8.47,z,x+1.29,11.53,z+.52,m.plate,.44)
        b(x-.46,8.23,3.98,x+.46,8.89,7.66,m.edge)
        b(x-.94,9.73,1.83,x+.94,10.27,4.59,'t_copper')
        m.bolt(x,11.01,1.16,.19,.41)
    m.part('head')


def streamlined(m):
    b=m.part('head').box
    # Two distinct swept housings with central positive and negative feed.
    m.shell(8,10.29,3.97,3.42,8.42,11.81,m.case,'t_plate','t_brushed')
    m.shell(8,10.29,3.41,3.11,11.42,12.05,m.trim,n=7)
    for x in (4.57,10.23):
        b(x,7.39,7.75,x+1.21,12.31,9.07,m.edge)
        b(x+.17,11.32,8.53,x+1.02,14.01,10.97,m.trim)
        b(x+.25,12.86,9.23,x+.94,14.27,10.88,m.edge)
    b(6.72,12.82,9.39,9.28,13.82,11.71,m.case,up='t_brand')
    m.part('sled')
    for s in (-1,1):
        x=8+s*2.34
        m.shell(x,10,1.56,1.89,3.86,8.66,m.case,'t_plate',m.trim,n=9)
        m.shell(x,10,1.43,1.57,2.67,4.36,m.trim,m.case,n=7)
        m.shell(x,10,1.24,1.31,1.87,3.06,m.case,m.trim,n=7)
        m.shell(x,10,.94,1.05,1.05,2.29,m.edge,'t_rotor',n=7)
        m.shell(x,10,1.73,2.03,6.87,7.54,m.edge,n=9)
        # Winglets are stepped back from the tip, leaving the central gap.
        u=x+s*1.41
        m.cover(u-.39,8.79,4.73,u+.39,11.21,8.43,m.trim,.23)
        b(u-.32,9.62,3.12,u+.32,10.38,6.23,m.edge,north='t_yellow')
        b(x-.63,8.32,5.13,x+.63,8.91,7.87,m.edge)
        b(x-.57,8.38,5.29,x+.57,8.61,6.96,m.grip)
    m.part('head')


def arch(m):
    b=m.part('head').box
    # The magnet yoke is visibly hollow above the breech. Double feet are
    # seated in the two battery banks, with a ceramic bushing at each end.
    for x in (4.21,10.36):
        m.cover(x,7.41,7.58,x+1.43,13.27,11.47,m.case,.39,'t_vent')
        b(x+.26,12.23,8.52,x+1.17,14.13,10.17,m.trim)
        for y in (11.98,13.26):b(x+.06,y,8.39,x+1.37,y+.52,10.28,m.plate,north='t_tap')
    for x in (5.02,9.61):b(x,13.76,8.71,x+1.37,14.88,9.98,m.trim)
    b(5.83,14.45,8.75,10.17,15.22,9.94,m.trim)
    b(6.51,14.29,8.39,9.49,15.34,10.21,m.edge,north='t_spine')
    for x in (6.59,8.86):b(x,14.17,8.28,x+.51,15.4,10.31,m.plate)
    # Twisted pairs between two open-ended forks. The inner gap is kept free.
    m.part('sled')
    for s in (-1,1):
        x=8+s*2.34
        b(x-.71,9.31,1.53,x+.71,10.69,9.31,m.case,north='t_vent')
        b(x-.87,9.62,1.24,x+.87,10.38,8.07,m.trim)
        for y in (8.71,10.58):
            b(x-.86,y,1.61,x+.86,y+.71,7.93,m.edge)
            b(x-.63,y-.07,1.04,x+.63,y+.78,2.27,m.trim,north='t_plug')
        for z in (3.17,4.63,6.09):
            b(x-1.08,8.47,z,x+1.08,11.53,z+.65,m.trim)
            for y in (8.21,11.09):b(x-.69,y,z-.09,x+.69,y+.71,z+.81,m.plate)
        b(x-.77,8.14,4.01,x+.77,8.72,8.67,m.case)
    m.part('head')


def rear(m):
    b=m.part('head').box
    # The exposed toggle rotates on the axis through the two brass caps.
    for x in (6.57,8.83):
        b(x,11.54,7.93,x+.6,12.81,9.15,m.edge)
        b(x-.08,12.04,7.85,x+.68,12.81,8.93,m.trim,west='t_anchor',east='t_anchor')
    b(6.81,12.18,8.13,9.19,12.62,8.61,'t_titan')
    m.part('latch')
    for x in (7.18,8.44):b(x,12.23,5.91,x+.38,12.57,8.83,m.trim)
    b(7.09,12.11,5.51,8.91,12.69,6.24,m.grip,north='t_belt' if m.lab else m.grip)
    m.part('head')
    for i in range(3):
        x=6.21+i*1.27
        b(x,11.61,9.61,x+1.01,13.04,11.67,m.plate,south='t_tap')
        b(x+.11,12.89,9.86,x+.9,13.32,11.42,m.trim,up='t_coil')


def muzzle(m):
    # Seven separate stations on the charge circuit. At distance the paired
    # top strips show the direction, in profile the individual pickups are visible.
    b=m.part('sled').box
    for s in (-1,1):
        x=8+s*2.34
        for step in range(7):
            z=7.22-1.02*step
            if m.crew:y=(12.02,12.04,11.94,11.94,11.94,11.64,11.02)[step]
            elif m.lab:y=11.77 if 1<=step<=4 else 11.39
            else:y=11.53 if step<=3 else 11.15
            b(x-.42,y-.66,z,x+.42,y+.04,z+.97,m.edge,up='t_cold')
            # Slight taper over the optical insulator. The inner bus stays
            # clear of the active slot and the moving latch.
            w=(.74,.72,.69,.66,.63,.54,.36)[step]
            b(x-w*.5,y-.23,z-.04,x+w*.5,y+.11,z+.11,m.trim)
            # A second contact rail on the exposed outer face keeps the
            # charging wave legible from a low camera or across a passage.
            if m.crew:reach=(1.66,1.66,1.66,1.66,1.49,1.31,1.05)[step]
            elif m.lab:reach=1.09
            else:reach=1.38 if step<4 else 1.04
            side=x+reach*s
            b(side-.14,9.81,z,side+.14,10.19,z+.99,m.edge)
            for level in range(step+1,8):
                m.part('charge'+str(level))
                b(x-.28,y+.01,z+.07,x+.28,y+.17,z+.94,'t_arc' if level==step+1 else 't_neon')
                b(x-.36,y-.09,z+.01,x+.36,y+.14,z+.18,'t_neon')
                a=side+.14*s
                b(a-.06,9.84,z+.03,a+.06,10.16,z+.95,'t_arc' if level==step+1 else 't_neon')
            m.part('sled')
        # A visible unlit centre on the forward ends. Once charging, a
        # retreating glass insert flashes along the open inner rail.
        b(x-.23,9.48,1.01,x+.23,10.52,1.68,'t_soot',north='t_cold')
        for level in range(1,8):
            m.part('charge'+str(level))
            u=x-s*.83
            z=7.22-(level-1)*1.02
            b(u-.19,9.47,z,u+.19,10.53,z+.69,'t_neon')
            if level==7:b(x-.21,9.48,.96,x+.21,10.52,1.19,'t_arc')
        m.part('sled')
    m.part('firing')
    b(5.71,9.77,1.02,10.29,10.23,1.45,'t_arc')
    b(7.65,9.23,1.01,8.35,10.77,1.93,'t_neon')
    b(7.81,9.36,.96,8.19,10.64,1.13,'t_arc')
    m.part('head')


def observer(m):
    # The seat and the breaker box ride on the yaw fork. The technician
    # stays outside the tilting envelope and clear of the two guide tips.
    b=m.part('yaw').box
    b(12.32,10.61,6.14,15.48,11.39,9.59,m.trim,north='t_brushed')
    b(12.34,11.31,6.51,15.33,11.48,9.48,m.edge)
    b(12.47,11.26,9.22,15.12,13.31,9.67,m.edge,south='t_brand')
    b(12.34,11.05,5.77,15.31,12.11,6.39,m.edge,north='t_vent')
    for x in (12.52,14.54):
        b(x,11.89,5.91,x+.44,12.59,6.36,'t_titan')
        b(x-.03,12.41,5.84,x+.48,12.77,6.39,m.grip)
    m.kit=preview_worker(13.79,11.48,7.96,.545,'hardhat','electric','solo_clear','lip')
