"""Casting dies for the existing Z-1, twin, fan and spring demonstrator.

The three shops share the exact service points. Each mechanism has its own
load path down to the ground. All bases, including the rear power saddle, go
in the chunk mesh.
"""
from turret_mount import Casting
from iron_workshop import preview_worker

cover=Casting.cover
shell=Casting.shell


def finish(m):
    fan=m.kind=='squall'
    pair=m.kind=='ratchet'
    m.case=m.choose('d_slate' if fan else 'd_moss' if pair else 'd_khaki','shell','lilac')
    m.edge=m.choose('d_navy' if fan else 'p_iron' if pair else 'd_moss','blue','rubber')
    m.trim=m.choose('p_steel','steel','copper')
    m.plate=m.choose('p_cream','edge','ivory')
    m.grip=m.choose('p_bakelite','hot','cyan')
    m.cuff=m.choose('p_ice' if fan else 'p_brass','edge','copper')
    m.code='s_squall' if fan else 's_ratchet' if pair else 's_shield'


def service(m):
    # A single backplane for both sockets, with the insulating vertical
    # riser running behind the clockwork, never across its sliding shoe.
    b=m.part('body').box
    b(5.03,0,5.04,10.97,2.38,10.96,'rubber',down='inlet')
    b(6.78,1.14,9.78,9.22,4.19,14.95,m.edge,south='mesh')
    b(7.21,3.52,14.04,8.79,7.23,15.11,'rubber')
    for y in (4.11,5.83):
        b(6.89,y,14.01,9.11,y+.46,15.21,m.trim)
    b(6.32,6.42,14.94,9.68,9.58,15.46,m.trim,north='mesh')
    b(6.61,6.61,15.14,9.39,9.39,16,m.edge,south='inlet')
    # The two terminals are separated by a Bakelite commutator. It really
    # changes position on a manual switch, even when the supply is out.
    cover(m,2.17,1.28,12.41,5.99,5.16,14.51,m.case,.41)
    cover(m,2.17,1.53,14.07,5.99,5.98,14.73,m.case,.41,rear='mesh')
    b(3.21,2.32,14.48,4.93,5.49,15.14,'rubber')
    for x in (2.43,4.91):
        b(x,2.44,14.56,x+.76,5.32,15.24,m.trim,south='coil')
        for y in (2.46,4.61):
            b(x-.06,y,14.96,x+.84,y+.81,15.52,m.plate,south='bolt')
    m.part('switch')
    b(3.73,3.77,14.97,4.41,5.09,15.66,m.trim)
    b(3.18,4.82,15.49,4.95,5.43,15.94,m.grip,south='knob' if m.lab else m.grip)
    m.part('body')
    if m.kind=='squall':
        cover(m,9.82,1.57,12.46,14.14,5.18,14.33,m.edge,.49)
        cover(m,9.82,1.69,14.06,14.14,5.93,14.91,m.case,.57,rear='cool')
        b(10.27,2.12,14.81,13.69,5.54,15.41,m.edge,south='blue_valve')
        for x in (10.01,13.43):b(x,1.81,15.09,x+.52,2.4,15.49,m.trim,south='bolt')
        return
    b(9.46,1.56,12.54,14.07,5.19,14.33,m.edge)
    b(9.52,1.51,14.03,14.01,6.04,14.61,m.case,south='hatch_plate')
    for x in (9.17,13.87):
        b(x,.94,14.31,x+.43,6.23,15.21,m.trim,south='rib')
        b(x-.09,5.41,14.63,x+.54,6.13,15.45,m.cuff,south='bolt')
    if m.kind=='dummy':
        # The clockwork runs under the common FE plug. Its compressed
        # and released end positions stay between the two brass clips.
        b(5.21,3.87,14.16,6.29,5.97,15.56,m.trim,south='bolt')
        b(5.74,4.64,15.32,9.34,5.14,15.66,'rubber')
        b(9.51,5.95,14.16,13.31,7.32,15.09,m.edge)
        m.parts['spring'].clear()
        m.part('spring')
        for j in range(5):
            x=6.14+j*.348
            b(x,4.11,15.34,x+.18,5.63,15.81,m.cuff if j%2 else m.plate,angle=22.5)
        b(7.79,4.03,15.21,8.02,5.73,15.87,m.grip)
        m.part('body')
    else:
        b(9.83,3.03,14.42,13.69,5.64,14.67,'shadow',south='load_cell')
        m.part('lid')
        b(10.06,5.12,15.04,13.26,5.68,15.41,m.trim)
        if m.crew:b(10.09,3.14,15.01,13.26,4.94,15.29,m.edge,south='mitten_tug')
        m.part('body')


def single(m):
    """A narrow sprung pedestal. The paired anchors take the impulse from
    the long single slide. The demonstrator uses the identical front die."""
    b=m.part('body').box
    for x in (3.03,12.97):
        b(x-1.6,0,1.19,x+1.6,.79,14.93,'rubber',down='tread')
        cover(m,x-1.51,.66,1.28,x+1.51,2.32,14.69,m.edge,.31,'bolt')
        if m.crew:
            shell(m,x,2.48,1.79,1.68,.78,10.74,m.case,m.trim,n=7)
            shell(m,x,2.48,1.29,1.19,.54,1.04,m.edge,'bearing',n=7)
        elif m.lab:
            cover(m,x-1.56,1.31,1.26,x+1.56,3.83,6.12,m.case,.41,'rib')
            b(x-1.31,3.55,1.54,x+1.31,4.27,5.34,m.trim)
            if x<8:
                for a in (x-1.23,x+.61):
                    b(a,1.11,.86,a+.62,4.17,2.29,m.edge,north='coil')
                    for y in (1.56,3.51):b(a-.11,y,.74,a+.73,y+.47,1.66,m.plate)
                b(x-.31,1.81,1.11,x+.31,3.77,1.76,'cyan',north='glass')
            else:
                shell(m,x,2.67,1.61,1.52,.88,2.84,m.plate,'drive',n=7)
                b(x-.29,2.38,.49,x+.29,2.96,1.21,m.trim,north='bolt')
        else:
            cover(m,x-1.61,1.22,.91,x+1.61,4.19,6.13,m.case,.47)
            b(x-1.15,1.64,.72,x+1.15,3.85,1.12,m.trim,north='bearing')
            b(x-.59,2.18,.51,x+.59,3.31,.86,m.edge,north='bolt')
            b(x-.67,3.91,2.43,x+.67,4.51,4.47,m.trim,up='bolt')
    cover(m,2.06,1.62,3.69,13.94,4.16,13.72,m.edge,.48)
    b(3.61,1.39,1.72,12.39,3.57,4.81,m.trim,north='rib')
    b(4.21,3.16,2.39,11.79,3.96,5.79,m.case)
    for x in (4.69,10.42):
        b(x,3.68,1.93,x+.89,4.51,3.07,m.cuff,up='bolt')
    for z in (4.96,10.76):b(.83,1.41,z,2.49,4.15,z+.68,m.trim,up='bolt')


def rapid(m):
    """A broad twin shock absorber with two toothed idlers in open cheeks."""
    b=m.part('body').box
    for x in (2.31,13.69):
        for z in (.71,10.66):
            b(x-1.81,0,z,x+1.81,.76,z+4.27,'rubber',down='tread')
            b(x-1.58,.69,z+.07,x+1.58,2.23,z+4.09,m.edge,north='rib')
        b(x-1.71,1.47,1.38,x+1.71,2.31,13.79,m.trim,north='vents')
    cover(m,.91,1.88,2.53,15.09,4.13,13.71,m.case,.39,'mesh')
    b(.73,2.31,3.38,15.27,2.82,13.47,m.trim)
    for x in (3.51,12.49):
        if m.crew:
            shell(m,x,2.54,2.65,1.97,1.31,4.19,m.trim,m.case,n=9)
            shell(m,x,2.54,2.17,1.63,.88,2.51,m.edge,'vents',n=7)
            for h in (1.84,2.41,2.98):
                b(x-1.69,h,.68,x+1.69,h+.26,1.02,m.plate)
            b(x-.57,3.81,1.08,x+.57,4.55,3.61,m.grip,north='knob')
        elif m.lab and x<8:
            cover(m,x-2.37,1.03,1.57,x+2.37,4.41,4.12,m.edge,.43,'lab_coil')
            b(x-1.64,1.29,.94,x+1.64,3.72,2.04,'cyan',north='glass')
            for u in (-1.71,-.62,.49,1.41):b(x+u,1.14,.66,x+u+.48,4.02,2.17,m.trim,north='coil')
            for y in (1.07,3.79):b(x-2.08,y,.53,x+2.09,y+.57,2.31,m.plate)
        else:
            cover(m,x-2.67,.88,1.19,x+2.67,4.39,4.31,m.edge,.58,'mesh')
            shell(m,x,2.59,1.96,1.76,.86,2.51,m.trim,'bearing',n=7)
            m.disc(x,2.59,1.23,.56,1.12,'drive' if m.lab else 's_bearing',m.edge,steps=7)
            b(x-.49,2.11,.41,x+.49,3.07,.72,m.plate,north='bolt')
            for a in (x-2.3,x+1.91):
                b(a,1.73,.79,a+.39,3.89,2.46,m.cuff)
    b(5.81,1.33,1.04,10.19,3.58,3.27,m.trim,north='rib')
    for z in (3.99,11.29):b(.54,.91,z,1.67,4.24,z+.72,m.edge,west='bolt')


def cold(m):
    """Inlet under the fan. Four vibration mounts leave the drain clear."""
    b=m.part('body').box
    for x in (2.94,13.06):
        for z in (2.89,12.26):
            m.collar(x,z,1.96,0,.81,'rubber','tread',5)
            m.collar(x,z,1.69,.67,1.87,m.trim,m.trim,5)
            b(x-1.36,1.59,z-1.31,x+1.36,2.29,z+1.31,m.plate)
    cover(m,1.01,1.97,1.91,14.99,4.09,14.12,m.case,.39,'vents')
    b(1.38,3.59,2.31,14.62,4.33,13.61,m.edge)
    b(5.52,1.11,1.41,10.48,3.56,3.11,m.edge,north='rib')
    for x in (3.41,12.59):
        if m.crew:
            shell(m,x,2.71,2.06,1.74,1.11,4.19,m.case,m.trim,n=9)
            m.disc(x,2.71,1.49,.89,1.38,'vanes',m.edge,steps=7)
            b(x-.36,2.32,.62,x+.36,3.09,1.24,m.trim,north='bolt')
        elif m.lab:
            cover(m,x-2.26,1.44,1.23,x+2.26,4.19,3.92,m.edge,.41,'lab_coil')
            for j in range(2 if x<8 else 3):
                u=x-1.91+(1.84 if x<8 else 1.27)*j
                w=1.51 if x<8 else 1.24
                b(u,1.27,1.09,u+w,4.21,2.33,m.trim)
                b(u+.17,1.96,.79,u+w-.17,3.66,1.49,'cyan' if x<8 else 'cold_edge',north='glass')
                for y in (1.48,3.57):b(u+.09,y,.73,u+w-.09,y+.53,1.37,m.plate)
        else:
            shell(m,x,2.89,2.46,1.43,1.01,3.42,m.trim,'mesh',n=7)
            for i in range(3):
                y=1.96+.77*i
                b(x-1.81,y,.74,x+1.81,y+.32,1.18,m.plate)
            b(x-.21,1.32,.56,x+.21,4.24,1.47,m.edge)
    b(13.14,2.39,4.01,15.46,4.43,12.38,m.edge,east='flow_meter')
    for z in (4.07,11.43):b(13.84,1.93,z,15.61,4.53,z+.83,m.trim,east='bolt')
    b(14.23,4.21,5.14,15.26,4.63,11.43,m.cuff)


def feed(m):
    """Two-wall magazine. The openings and the lifting pawl coincide with
    the exact four singles or three pairs represented in the existing dial."""
    b=m.part('body').box
    pair=m.kind=='ratchet'
    n=6 if pair else 4
    b(12.37,2.14,3.93,15.29,4.89,13.78,m.case,north='clip',south='clip')
    b(14.76,2.52,4.09,15.43,5.03,13.54,'rubber',east='mesh')
    for y in (2.32,4.91):
        b(14.12,y,3.94,15.59,y+.34,13.63,m.trim)
    for j in range(n):
        z=4.52+8.54*j/n+(.08 if pair and j%2==0 else 0)
        w=8.54/n-(.24 if pair else .16)
        b(15.32,2.66,z,15.56,4.93,z+w,'steel',east='dead')
        if not pair or j%2==0:
            b(15.26,2.44,z-.19,15.72,5.09,z-.03,m.plate)
        if m.kind=='dummy':continue
        for level in range(j+1,n+1):
            m.part('stock'+str(level))
            b(15.63,4.42,z+.13,15.86,4.81,z+w-.13,m.cuff,east='brass')
        m.part('body')
    for z in (3.86,13.13):
        b(14.21,2.21,z,15.65,5.4,z+.44,m.edge,east='bolt')
    if m.crew and m.kind!='dummy':
        b(14.48,4.51,6.71,15.12,5.64,10.71,m.edge,up='shadow')


def pedestal(m):
    m.parts['body'].clear()
    if m.kind=='squall':cold(m)
    elif m.kind=='ratchet':rapid(m)
    else:single(m)
    if m.kind!='squall':feed(m)
    b=m.part('body').box
    # Visible signal and a genuine engraved sector, common to empty and
    # loaded models. The side stamp identifies the family even in a row.
    cover(m,6.19,1.15,.98,9.81,3.51,3.22,m.edge,.41,'rubber')
    b(6.56,1.41,.89,9.44,3.39,1.24,m.trim)
    b(5.79,3.29,1.86,10.21,4.21,3.27,'rubber',up='range_strip')
    cover(m,.62,1.74,4.79,2.92,4.44,11.83,m.edge,.39)
    b(.43,1.96,5.08,1.61,4.23,11.57,m.case,west=m.choose(m.code,'pressed_crew','pressed_lab'))
    for z in (4.43,11.68):
        b(.35,1.48,z,1.27,4.39,z+.47,m.trim,west='bolt')
    service(m)
    if m.kind=='squall':
        m.collar(8,8,2.77,3.82,4.36,m.trim,'tooth',7)
    else:
        m.collar(8,8,4.21,3.82,4.41,m.edge,'tooth',7)
        m.collar(8,8,3.98,4.37,4.65,m.trim,m.trim,7)


def swivel(m):
    """Keep the wider fork clear of the service latch during traverse."""
    m.parts['yaw'].clear()
    b=m.part('yaw').box
    wide=m.kind in ('ratchet','squall')
    if m.kind=='squall':
        m.collar(8,8,2.37,4.38,4.66,m.edge,m.trim,7)
        m.collar(8,8,1.51,4.57,5.47,m.trim,m.case,7)
        b(4.21,4.97,6.51,5.31,5.61,8.18,m.grip,north='knob')
    else:
        m.collar(8,8,3.87,4.67,5.13,m.edge,m.trim,7)
        m.collar(8,8,3.21,5.06,5.46,m.trim,m.case,7)
        b(7.57,4.71,3.19,8.43,5.17,5.67,m.choose('p_red','hot','cyan'),north='knob')
    for s in (-1,1):
        x=8+s*(5.52 if wide else 4.43)
        b(min(x,8)-.54,5.33,7.44 if m.kind=='squall' else 6.76,max(x,8)+.54,5.94,9.24,m.edge)
        b(x-.67,5.39,6.41,x+.67,6.22,9.68,m.trim,west='rib',east='rib')
        b(x-.41,5.51,6.34,x+.41,6.26,6.78,m.edge,north='bolt')
        if m.lab:
            for z in (6.61,8.81):
                b(x-.61,5.71,z,x+.61,10.37,z+.61,'copper')
                for y in (6.31,7.91):
                    b(x-.69,y,z-.18,x+.69,y+.54,z+.79,m.plate)
            b(x-.73,8.73,6.91,x+.73,11.27,9.43,m.edge,west='drive',east='drive')
            b(x-.84,9.31,7.33,x+.84,10.69,8.67,m.trim,west='bolt',east='bolt')
        else:
            cover(m,x-.74,5.66,6.58,x+.74,10.79,9.42,m.case,.31)
            b(x-.51,6.01,6.44,x+.51,8.33,6.77,m.edge,north='rib')
            b(x-.89,8.46,6.53,x+.89,11.54,9.47,m.edge,west='bearing',east='bearing')
            b(x-1.01,9.27,7.31,x+1.01,10.73,8.69,m.cuff,west='bolt',east='bolt')
    if m.crew:pilot(m,wide)
    m.part('body')


def pilot(m,wide):
    x,y,z,scale=(13.79,11.39,8.05,.54) if wide else (13.73,10.48,8.11,.585)
    b=m.part('yaw').box
    b(12.42 if wide else 11.63,y-.61,6.41,15.37,y,9.64,m.edge,north='tooth')
    b(12.46,y-.21,6.49,15.11,y+.03,9.59,m.plate)
    b(12.59,y-.52,9.38,14.99,y+1.67,9.91,m.trim,south='cool')
    b(12.84,y+.13,9.16,14.74,y+1.58,9.54,'rubber')
    b(12.37,y-.43,5.74,15.21,y+.61,6.83,m.edge,north='rib')
    for dx in (-1.24,.81):
        b(x+dx,y+.51,z-2.03,x+dx+.45,y+1.11,z-1.63,m.trim)
        b(x+dx-.06,y+1.03,z-2.09,x+dx+.51,y+1.34,z-1.57,'hot')
    b(x-.24,y+.47,z-2.14,x+.24,y+2.07,z-1.68,'edge')
    b(x-.43,y+1.62,z-2.24,x+.43,y+2.31,z-1.48,'rubber',north='bearing')
    cold=m.kind=='squall'
    m.driver=preview_worker(x,y,z,scale,'winter' if cold else 'patrol_cap',
                            'classic' if cold else 'security','duo_clear','lip')
