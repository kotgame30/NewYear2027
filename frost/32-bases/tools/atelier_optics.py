"""Camera heads, field sensors and inspection equipment.
Keep the switch coordinates, aim axle and wall depth specified in ControlFace."""
from atelier17 import *

def socket(m,cx,cy,cz):
    m.drum(cx,cy,1.08,cz-.24,cz+.07,'rubber','dark','port')
    m.drum(cx,cy,.62,cz-.22,cz+.21,'chrome','dark','hole',count=3)

def cartridges(m,x,y,z,r,w,h):
    # The snap cell, aerial and their two telltales are separate optional
    # parts. No phantom batteries or signal LEDs in an empty mount.
    for j in ('count1','count2','count3','count4'):
        m.strip(j)
    m.select()
    for mount in (x,16-x):
        m.b(mount-.51,y+.42,z+1.12,mount+.51,y+h-.38,14.26,'steel',north='port')
    m.select('count1')
    b=16-x
    m.rib(b-w*.5,y,z,b+w*.5,y+h,z+1.24,m.pick('hood','steel','brass'),.24)
    m.b(b-w*.35,y+.29,z-.09,b+w*.35,y+.82*h,z+.06,'dark',north='ribs')
    m.can(b,z+.59,.35,y+h-.02,y+h+.42,'rubber',steps=3)
    m.b(b-.115,y+h+.33,z+.46,b+.115,y+h+r,z+.72,'chrome_y',up='brass')
    m.b(b-.17,y+h+r-.34,z+.4,b+.17,y+h+r+.08,z+.78,'clip')
    m.select('count3')
    m.b(b-.24,y+h-.6,z-.16,b+.24,y+h-.14,z+.1,'dark',north='on')
    m.select('count2')
    m.rib(x-w*.5,y,z,x+w*.5,y+h,z+1.57,'foot',.23)
    m.b(x-w*.41,y+h*.09,z-.12,x+w*.41,y+h*.91,z+.15,'case',north='vial')
    m.b(x-w*.55,y+h-.33,z-.24,x+w*.55,y+h+.13,z+1.53,'rim',up='blackline')
    m.select('count4')
    m.b(x-w*.3,y+h-.3,z-.28,x+w*.3,y+h+.05,z-.17,'on')
    m.select()

def head(m):
    swing=m.kind=='periscope'
    m.clean()
    m.strip('act')
    m.select()
    # Slide the entire folded bracket between the feet and the pivot.
    m.top(5.1,1.7,11.44,10.9,4.24,15.92,'hood')
    m.b(5.26,1.91,12.25,10.74,4.1,15.99,'foot',south='mesh')
    m.b(7.11,1.95,6.12,8.89,3.83,12,'rubber',down='ribs')
    for x in (6.64,9.36):
        m.b(x-.35,2.01,6.48,x+.35,4.07,12.84,m.pick('case','chrome_y','brass'),down='foot')
        m.fasten(x,3.05,6.34,.26)
    m.top(5.64,2.08,4.82,10.36,4.14,9.34,'hood')
    m.b(6.32,1.88,4.67,9.68,4.2,5.51,'rubber')
    m.can(8,6.66,1.93,4.05,4.47,'steel',cap='latch')
    m.can(8,6.66,1.49,4.46,4.94,m.pick('red','clip','copper'),cap='collar')
    m.can(8,6.66,.91,4.93,6.76,'chrome_y')
    if swing:
        # Powered pan base. A physical index follows the pan plane, not
        # the pitch plane. Raised yellow limits stop short of the optic.
        m.can(8,7.29,3.67,3.72,4.23,'dark',cap='steel',steps=7)
        m.ring(8,3.24,1.44,.34,4.72,4.95,'chrome',skip=(5,6,7))
        for x in (4.11,11.89):
            m.top(x-1.42,1.38,6.52,x+1.42,3.86,10.72,'case')
            m.valve(x,2.63,5.86,.97,'foot','rotor')
            m.b(x-.62,1.53,7.68,x+.62,3.75,11.91,'steel',down='ribs')
            m.b(x-1.14,1.37,8.75,x+1.14,3.88,9.63,'clip')
        m.select('bearing',True)
        m.can(8,6.68,2.6,4.21,4.47,'chrome_y',cap='rim')
        m.b(7.7,4.08,3.49,8.3,4.6,5.27,'clip',up='red')
        m.select()
    else:
        m.b(3.81,2.03,9.75,12.19,3.28,11.05,'steel',north='hole')
        for x in (4.43,11.57):
            m.b(x-.52,1.76,9.26,x+.52,3.53,10.68,'brushed',north='latch')
        cartridges(m,4.25,1.47,8.34,2.89,2.13,2.35)
    # The overhead installation shares a bolted through-frame. In the
    # floor mounting, the wall plate is absent and the shoe takes the load.
    m.select('mount_floor',False)
    m.b(5.12,.52,8.35,6.03,2.66,12.23,'steel',west='bolt')
    m.b(9.97,.52,8.35,10.88,2.66,12.23,'steel',east='bolt')
    m.b(5.04,.81,12.14,10.96,2,13.07,m.pick('rim','chrome','copper'),south='ribs')
    m.select('mount_ceiling')
    m.b(7.28,3.83,11.79,8.72,15.72,13.12,'rubber')
    for y in (5.66,11.38,14.12):
        m.b(6.91,y,11.65,9.09,y+.48,13.19,m.pick('case','chrome','brass'),south='bolt')
    m.select('act',True)
    # Pan centre = 8, 9.3, 6.6. A rear housing allows for clearance over
    # the tilt range. No automatic idle sweep or independent second aim.
    if m.nii:
        # Heater below the glass, stainless cold-weather hood, enamel
        # control box and inspection plate on the service side.
        m.rib(4.05,6.21,4.15,11.95,12.25,10.56,'case',.61)
        m.b(4.42,6.46,10.38,11.58,11.8,11.03,'hood',south='vent')
        m.b(4.12,6.11,4.68,11.88,6.86,9.7,'rubber',down='ribs')
        m.b(4.14,6.16,2.8,11.86,6.86,5.41,'brushed',north='ribs')
        m.b(6.93,6.01,2.66,9.07,6.88,3.84,'dark',north='latch')
        for x in (3.85,11.81):
            m.b(x,8.51,5.3,x+.34,11.31,9.92,'rim',west='vent',east='vent')
            m.b(x-.014,11.67,1.95,x+.36,12.48,10.42,'case')
        m.ticket(11.98,7.01,5.1,12.23,9.52,10.11,'east')
        m.b(3.68,12.14,1.68,12.32,12.87,10.53,'case',north='rim')
        m.b(4.27,12.72,4.83,11.73,13.05,9.63,'hood',up='vent')
        m.b(4.1,11.95,1.56,11.9,12.32,2.1,'dark')
        for x in (4.65,11.35):m.fasten(x,11.2,3.87,.34)
        socket(m,8,8.87,11.08)
        if swing:
            m.b(5.32,12.7,5.7,10.68,14.56,9.67,'case',north='sight',up='ribs')
            for x in (5.47,10.53):m.b(x-.17,13.11,4.31,x+.17,14.82,7.43,'rim')
    elif m.gru:
        # Riveted pressure tube. Two arched cable runs go from the rear
        # ceramic insulators round to the binocular retaining strap.
        m.drum(8,9.35,3.47,3.85,10.56,'hood','brushed','port',7)
        m.drum(8,9.35,3.72,4.31,5.55,'chrome_y','rim','steel',7)
        m.drum(8,9.35,3.57,8.37,9.18,'steel','brushed','chrome',7)
        m.drum(8,9.35,2.86,9.93,11.18,'foot','dark','rotor',7)
        for x in (4.22,11.78):
            m.rail(x-.73,x+.73,9.3,6.85,1.72,'chrome','port')
            m.b(x-.48,9.13,5.34,x+.48,10.09,9.98,'rubber',up='ribs')
            m.b(x-.53,9.06,5.53,x+.53,10.16,6.19,'clip')
            m.b(x-.55,9.04,9.12,x+.55,10.16,9.55,'chrome_y')
            m.b(x-.81,8.2,6.45,x+.81,10.46,7.42,'hood',east='collar',west='collar')
        m.b(6.31,12.38,4.13,9.69,13.12,9.48,'rubber')
        m.b(6.75,13.1,4.55,9.25,13.56,9.18,'chrome',up='blackline')
        m.ticket(6.2,7.42,11.04,9.8,9.24,11.38,'south')
        m.b(6.16,5.66,5.83,9.84,6.48,8.53,'steel',north='blackline')
        if swing:
            for x in (6.28,9.72):
                m.drum(x,13.61,1.12,4.12,8.63,'hood','steel')
                m.bezel(x,13.61,3.67,1.04,'chrome','sight')
            m.b(5.33,12.52,6.77,10.67,13.18,7.53,'clip')
    else:
        # Lab periscope: oversize magnifier, taped-up pencil cam and
        # a separate little viewfinder that looks backwards.
        m.rib(4.92,6.04,4.12,11.19,12.19,10.23,'case')
        m.rib(5.51,6.21,9.74,11.74,12.44,11.19,'hood')
        m.drum(5.02,11.27,1.54,4.88,10.87,'copper','rotor','brass')
        m.drum(5.02,11.27,1.29,10.71,11.79,'brass','rubber','lens')
        m.b(4.16,7.02,6.78,5.15,11.24,8.23,'steel',west='wire')
        for h in range(5):m.b(3.64,7.22+.48*h,6.48,4.52,7.49+.48*h,8.61,'copper')
        m.can(11.61,7.52,.88,6.31,12.42,'clip',cap='vial')
        for y in (6.05,11.89):m.b(10.24,y,6.5,12.71,y+.74,8.51,'brass',east='bolt')
        m.b(6.81,11.93,6.04,10.64,13.22,10.31,'rim')
        m.ticket(6.01,7.63,11.06,11.65,10.42,11.39,'south',angle=-22.5)
        m.b(6.13,6.61,10.79,7.63,8.58,11.46,'tape',angle=22.5)
        m.drum(5.05,11.29,1.12,4.22,5.74,'rim','dial')
        if swing:
            m.b(8.76,12.87,7.14,9.29,14.34,7.8,'brass')
            m.drum(9.03,14.27,1.16,5.08,8.73,'hood','lens','tape')
            m.b(9.91,13.05,6.81,11.56,13.57,8.61,'red',angle=22.5)
    y=9.38
    front=m.pick(2.84,1.67,1.48)
    c=m.pick('steel','chrome','brass')
    m.drum(8,y,2.83,front+.68,4.53,'rubber','blackline',count=7)
    m.drum(8,y,2.57,front+.19,front+.89,c,'collar',count=7)
    m.drum(8,y,2.06,front,front+.27,'dark','lens',count=7)
    m.ring(8,y,2.34,.29,front-.05,front+.36,c)
    if m.gru or m.lab:
        for x in (5.06,10.94):
            m.b(x-.36,8.42,front+1,x+.36,10.47,4.65,'clip' if m.gru else 'copper',north='bolt')
    m.select('lid_top')
    for band,j in ((.6,1.92),(1.6,1.39)):
        m.b(8-j,y+band-.6,front-.133,8+j,y+min(band+.6,2.04),front-.02,'hood',north='brushed')
    m.select('lid_base')
    for band,j in ((.6,1.94),(1.68,1.36)):
        m.b(8-j,y-min(band+.6,2.04),front-.143,8+j,y-band+.6,front-.022,'hood',north='blackline')
    m.select('exposure')
    m.b(7.66,y+2.25,front+.077,8.34,y+2.64,front+.39,'dark',north='low',shine=True)
    m.sample('mount_plate','mount_wall','sign_off')

def display(m):
    # A paper throat sits at (8,3,1). The photo still exits from this
    # location; none of the CRT graphics ever contains a player's view.
    movie=m.kind=='viewer'
    m.clean()
    m.strip('act')
    m.select()
    m.top(.94,.16,2.38,15.06,1.43,15.24,'foot')
    for x in (1.72,14.28):
        for z in (2.96,12.76):
            m.b(x-.7,0,z-.7,x+.7,.63,z+.7,'rubber',down='bolt')
    b='rim' if m.nii else 'hood'
    # Lower bay. An independently driven capstan or a semaphore slides
    # in the slot. There is a full metal plate even on the service side.
    m.rib(.91,1.11,2.07 if movie else 1.49,15.09,5.16,14.72,b,.49)
    m.b(1.63,1.43,14.51,14.37,5.09,15.26,'hood',south='mesh')
    m.b(5.43,1.61,15.19,10.57,4.76,16,'rubber',south='port')
    for x in (1.54,14.46):
        m.b(x-.37,1.21,4.34,x+.37,4.75,13.47,'steel',east='ribs',west='ribs')
    if movie:
        # Keep the sheet path unobstructed. The mechanical fine tuner
        # on the right turns on a channel change, never as an idle loop.
        m.b(5.91,2.04,1.42,10.66,4.13,2.65,'steel',north='hole')
        m.b(5.73,2.27,1.3,10.84,3.43,1.56,'rubber',north='dark')
        m.b(5.62,1.74,.58,10.93,2.28,1.84,'brushed',up='ribs')
        for x in (5.67,10.89):m.b(x-.17,1.71,.56,x+.17,2.64,1.82,'rim')
        m.b(10.85,2.66,1.94,14.02,4.85,2.37,'dark')
        m.bezel(3.43,3.06,1.56,1.73,'chrome','scale')
        m.select('act',True)
        m.valve(3.43,3.06,.55,1.38,m.pick('rubber','dark','red'),'dial' if m.lab else 'bolt')
    else:
        m.b(2.27,1.74,1.04,5.39,4.53,1.63,'rubber')
        m.b(5.81,2.07,1.24,13.69,3.71,1.7,'rubber',north='hole')
        for x in (6.34,8.35,11.46):
            m.b(x-.1,3.58,1.09,x+.1,4.15,1.37,'clip')
        m.select('act',True)
        m.b(7.46,2.57,.76,9.23,3.28,1.44,'brushed')
        m.b(7.11,2.25,.34,9.58,3.55,.93,'clip',north='blackline')
        m.select()
        for x in (11.57,12.44,13.31):
            m.b(x-.23,3.85,1.32,x+.23,4.32,1.58,'steel',north='bolt')
    m.select()
    if movie:
        sx,sy,sw,sh=8,9.57,11.08,7.83
    else:
        sx,sy,sw,sh=m.pick(9.56,8.65,7.58),m.pick(10.37,10.38,9.76),m.pick(7.74,9.54,9.65),m.pick(4.96,5.17,4.51)
    x=sx-sw/2;X=x+sw;y=sy-sh/2;Y=y+sh
    # The outer profiles and the backs are different castings.
    if m.nii:
        if movie:
            m.rib(1.03,4.52,2.81,14.97,14.66,12.03,'case',.85)
            m.rib(2.12,5.45,11.35,13.88,13.56,14.3,'hood',.64)
            m.rib(3.24,6.45,13.92,12.76,12.57,15.65,'case',.64)
            m.b(4.02,7.37,15.52,11.98,12.12,15.88,'steel',south='ribs')
            m.ticket(4.91,5.09,14.13,10.85,8.09,15.96,'south')
            for x1 in (3.47,12.53):m.b(x1-.36,14.28,5.75,x1+.36,15.71,6.49,'steel')
            m.b(3.11,15.05,5.53,12.89,15.96,6.71,'rubber',up='brushed')
            for x1 in (1.46,14.54):
                m.b(x1-.44,5.19,4.96,x1+.44,13.17,10.37,'case',west='vent',east='vent')
        else:
            # Switchboard, four rack louvres and a mechanical log roller.
            m.rib(1.45,4.16,3.45,14.55,14.52,13.24,'case',.42)
            m.b(1.23,5.57,1.64,5.35,13.96,5.71,'pale',north='ribs')
            m.b(5.82,5.04,1.9,13.61,7.44,4.28,'brushed',north='label')
            m.b(6.11,5.19,1.59,13.31,7.19,2.26,'paper',north='strip')
            for y1 in (5.21,7.27):m.rail(6.12,13.32,y1,1.52,.23,'dark')
            for y1 in (6.56,9.11,11.66):
                m.valve(3.33,y1,.92,.79,'rubber','bolt')
            m.b(2.2,12.99,1.48,4.43,13.51,1.95,'red')
            m.b(3,14.5,4.72,13,15.18,7.29,'pale',north='label')
            for x1 in (.79,14.11):
                m.b(x1,4.61,2.84,x1+1.1,14.73,12.65,'brushed',east='vent',west='vent')
                for t in (5.44,13.68):m.fasten(x1+.55,t,2.71)
            m.b(2.35,4.49,13.22,13.65,14.02,15.14,'hood',south='ribs')
            m.ticket(4.44,7.64,15.05,11.56,11.26,15.37,'south')
    elif m.gru:
        m.rib(1.12,4.36,2.9,14.88,14.76,11.71,'hood',1.64)
        m.rib(2.46,4.72,11.22,13.54,14.33,15.36,'steel',1.29)
        m.b(3.94,5.4,15.28,12.06,13.35,15.52,'rubber',south='mesh')
        for x1 in (1.21,14.79):
            m.rib(x1-.89,5,4.23,x1+.89,13.88,10.88,'rubber',.43)
            for y1 in (5.63,12.63):
                m.b(x1-1,y1,4.1,x1+1,y1+.85,10.99,'chrome',east='bolt',west='bolt')
            for z in (5.45,9.45):
                m.rail(max(.12,x1-1),min(15.88,x1+1),9.33,z,.8,'brushed','port')
        m.top(3.81,14.65,4.53,12.19,15.33,10.96,'rim')
        m.ticket(5.52,15.31,6.36,10.48,15.48,8.84,'up')
        if not movie:
            m.b(3.66,4.65,1.41,13.93,7.37,3.36,'chrome',north='vent')
            for x1 in (6.84,10.28):
                m.bezel(x1,6.02,.92,1.15,'chrome','rotor')
            m.b(.83,4.47,3.24,3.64,13.93,8.72,'steel',north='ribs')
            m.b(1.35,5.51,2.93,3.16,7.62,3.71,'dark',north='blackline')
            m.ticket(4.68,6.97,15.48,11.32,10.38,15.81,'south')
    else:
        # Taped-up trapezoid, flyback transformer and unhelpful second
        # indicator on a sprung bracket.
        m.rib(1.53,4.26,2.42,14.55,14.19,10.51,'case',.92)
        m.rib(2.29,5.14,9.85,13.71,13.17,15.43,'hood',1.28)
        m.b(3.37,5.86,15.36,12.63,12.48,15.52,'brass',south='mesh')
        m.can(14.55,8.58,1.14,5.16,14.44,'tube',cap='brass')
        for y1 in (5.26,6.17,10.46,11.43,12.4,13.59):
            m.b(13.71,y1,7.28,15.91,y1+.44,9.88,'copper')
        m.b(.35,6.43,4.86,2.22,13.84,9.37,'steel',west='ribs',north='vent')
        m.b(.3,11.12,4.71,2.84,11.79,9.87,'tape')
        if movie:
            m.ticket(.16,6.37,4.96,.51,9.13,10.47,'west')
            m.b(4.28,14.05,5.02,8.52,14.83,6.69,'brass')
            m.b(7.31,14.72,4.61,11.69,15.31,7.14,'clip',angle=22.5)
            m.b(1.67,12.85,1.06,3.72,14.42,2.85,'tape',angle=22.5)
        else:
            m.rib(2.17,4.59,1.78,13.15,7.11,3.07,'brass')
            m.b(2.96,5,1.61,11.47,6.84,2.21,'dark',north='trace')
            m.meter(12.94,6.17,.54,1.7)
            m.can(14.2,5.4,.74,8.21,14.52,'clip',cap='low')
            for t in (8.59,13.67):m.b(13.16,t,4.51,15.26,t+.41,6.32,'brass')
            m.ticket(4.37,12.42,1.43,11.59,15.64,3.91)
            m.b(7.33,15.11,1.26,8.89,15.81,3.01,'tape')
        for x1 in (2.86,13.17):m.b(x1-.32,3.37,10.24,x1+.32,6.12,14.88,'copper')
    # Recessed picture tube. Dark glass when the circuit is dead.
    m.rib(x-.9,y-.86,1.41,X+.9,Y+.85,4.31,m.pick('hood','brushed','rim'),.51)
    m.b(x-.45,y-.44,1.24,X+.45,Y+.44,1.47,'rubber')
    m.b(x,y,1.16,X,Y,1.28,'dark',north='glass')
    for x1 in (x-.52,X+.52):
        for y1 in (y-.52,Y+.52):m.fasten(x1,y1,1.21,.231)
    m.select('glass')
    m.b(x,y,1.111,X,Y,1.166,'dark',north='@raster' if movie else '@postmap')
    m.select('test')
    m.b(x+.11,y+.08,1.054,X-.11,y+.31,1.13,'on' if movie else 'low')
    if not movie:
        m.select('siren')
        m.b(x-.53,Y+.43,1.03,X+.53,Y+.74,1.52,'red',north='low',shine=True)
    m.sample('sign_off','glass')

def foot(m,W,H,y,z,band):
    """Fixed insulator at the actual mounting plane. No false void
    between device and wall, including the back of a free-standing rig."""
    a,b=8-W*.5,8+W*.5
    bottom,top=y-H*.5,y+H*.5
    m.rib(a,bottom,14.39,b,top,16,'foot',.53 if W>8 else .29)
    m.rib(a+.29,bottom+.25,z,b-.29,top-.25,14.9,band,.52)
    m.b(6.6,y-1.11,15.88,9.4,y+1.11,16.0,'dark',south='port')
    for x1 in (a+.84,b-.84):
        for y1 in (bottom+.84,top-.84):m.fasten(x1,y1,z-.18,.285 if W>8 else .19)

def beam(m):
    m.clean()
    m.strip('act')
    m.select()
    foot(m,7.88,7.87,8,12.76,'case')
    # Split transmitter and return mirror. Power button remains centred
    # beneath the optical axis at the calibrated click plane.
    m.rib(6.17,4.23,9.91,9.83,6.18,13.43,'rubber',.23)
    m.b(4.53,5.62,11.38,11.47,6.61,14.32,'hood',down='ribs')
    if m.nii:
        m.rib(5.04,5.73,10.87,10.96,11.08,13.67,'case')
        m.b(4.43,10.43,9.22,11.57,11.37,14.16,'case',up='vent')
        m.b(4.82,10.34,9.07,11.18,10.64,10.14,'steel')
        for x in (4.72,10.88):m.b(x,7.24,10.65,x+.4,10.74,13.17,'brushed',east='bolt',west='bolt')
        m.ticket(5.55,11.22,11.24,10.45,11.54,13.82,'up')
    elif m.gru:
        m.drum(8,8.25,3.54,10.91,13.41,'hood','brushed',count=7)
        m.ring(8,8.25,2.88,.84,10.38,11.61,'chrome')
        m.b(6.12,11.04,10.55,9.88,11.81,13.8,'rubber',up='blackline')
        m.b(6.62,11.57,11.41,9.38,12.12,13.14,'clip',up='latch')
        for x in (5.21,10.79):m.fasten(x,8.3,10.19,.39)
    else:
        m.rib(5.68,5.77,10.81,10.48,10.82,13.41,'hood')
        # A tiny secondary alignment laser sprouts from one side.
        m.drum(10.47,10.44,1.3,9.25,12.96,'brass','rubber')
        m.bezel(10.47,10.44,8.83,.93,'copper','pilot')
        m.b(4.28,7.03,11.12,5.87,10.65,13.72,'clip',west='fuse')
        for y in (7.02,8.03,9.04,10.05):m.b(4.09,y,10.65,5.66,y+.36,12.93,'brass')
        m.ticket(5.57,10.82,11.15,10.44,11.13,13.64,'up')
    m.drum(8,8.18,2.23,10.35,11.26,'steel','port')
    m.select('act',True)
    m.drum(8,8.18,1.95,9.66,11.11,m.pick('rubber','dark','copper'),'collar')
    m.drum(8,8.18,1.49,9.48,9.84,'dark','lens')
    m.drum(8,8.18,.39,9.41,9.53,'rubber','off',count=3)
    m.select('crossed')
    m.drum(8,8.18,.62,9.3,9.44,'red','low',count=3,shine=True)
    cartridges(m,4.77,4.49,9.71,2.45,1.93,2.18)
    m.sample('sign_live')

def watch(m):
    m.clean()
    m.strip('act')
    m.select()
    foot(m,12.69,13.09,8.18,12.9,'hood')
    m.rib(5.63,2.15,9.23,10.37,5.72,14.09,'case',.51)
    m.b(5.91,2.93,9.07,10.09,5.38,9.63,'rubber')
    m.can(8,10.32,1.47,5.44,6.53,'chrome_y')
    if m.nii:
        # Fixed semicircular shade and slotted phenolic pivot.
        m.rib(2.56,6.18,11.38,13.44,13.3,13.36,'case')
        m.b(2.43,12.79,7.12,13.57,13.92,13.87,'case',north='brushed',up='case')
        for x in (3.06,12.94):
            m.b(x-.49,6.52,9.42,x+.49,12.97,13.62,'case',north='ribs')
            m.fasten(x,11.99,9.27,.28)
        m.ticket(4.84,13.87,9.16,11.16,14.07,12.29,'up')
    elif m.gru:
        m.drum(8,9.34,5.1,11.75,13.81,'hood','steel',count=7)
        m.ring(8,9.34,4.91,.73,10.63,12.02,'chrome',skip=(6,))
        for x in (2.91,13.09):
            m.drum(x,9.4,1.02,9.65,12.79,'clip','bolt')
        m.b(6,13.73,9.51,10,14.82,13.09,'rubber',north='blackline')
    else:
        m.b(3.21,5.67,11.43,12.42,12.94,13.8,'case',north='trace')
        m.can(12.99,10.87,.85,5.12,14.03,'tube',cap='led')
        for y in (6.14,9.15,12.58):m.b(11.62,y,9.82,14.21,y+.6,13.53,'brass',north='bolt')
        m.ticket(3.47,12.49,10.18,10.62,15.6,13.57,angle=-22.5)
        m.b(3.14,12.82,10.09,4.3,15.55,11.29,'tape',angle=22.5)
    m.select('act',True)
    if m.gru:
        # A horizontal twin monocle with a yellow rubber bridge.
        m.rib(4.19,7,9.69,11.81,11.57,11.64,'foot')
        for x in (6.23,9.77):
            m.drum(x,9.26,1.78,7.63,10.09,'chrome_y','rim')
            m.bezel(x,9.26,7.09,1.53,'chrome','lens')
        m.b(7.43,8.87,7.01,8.57,9.58,8.34,'clip')
    elif m.nii:
        m.rib(4.74,6.64,8.6,11.26,11.92,11.71,'rim')
        m.b(5.1,7.06,7.86,10.9,11.43,8.91,'rubber',north='mesh')
        for x in (5.26,7.08,8.9):
            m.b(x,7.27,7.5 if x!=7.08 else 7.19,x+1.72,11.14,7.92,'brushed',north='@fresnel')
    else:
        m.drum(8,9.19,3.18,8.16,12.03,'brass','rubber',count=7)
        m.drum(8,9.19,2.76,7.47,8.44,'clip','lens',count=7)
        m.b(5.16,10.92,7.28,10.74,11.38,8.45,'hood',angle=22.5)
        m.drum(9.71,7.79,.82,7.18,8.54,'chrome','sight')
    m.select('crossed')
    m.b(7.56,6.43,8.11,8.44,6.93,9.9,'red',north='low',shine=True)
    cartridges(m,3.48,2.41,8.88,3.48,2.29,3.04)
    m.sample('sign_live')

def geophone(m):
    m.clean()
    m.strip('act')
    m.select()
    foot(m,12.57,12.77,7.9,12.86,'foot')
    m.rib(5.41,2.12,10.44,10.59,5.48,14,'hood',.42)
    m.b(5.72,2.81,10.37,10.28,5.06,10.82,'rubber')
    # A sprung proof mass hangs between two conductive guide rods.
    for x in (4.77,11.23):
        m.spindle(x-.2,5.19,10.73,x+.2,12.73,11.15)
    for y in (4.91,12.41):m.b(3.91,y,10.28,12.09,y+.57,13.19,'steel',north='blackline')
    if m.nii:
        m.b(3.18,5.5,12.12,12.82,12.54,13.61,'case',north='@analyser')
        for x in (2.66,12.62):
            m.b(x,5.11,11.74,x+.72,13.16,14.07,'case',north='ribs')
        m.b(3.44,12.83,10.07,12.56,13.79,14.35,'pale',north='label')
        m.ticket(5.12,13.62,10.77,10.88,13.98,13.49,'up')
    elif m.gru:
        m.drum(8,8.64,5.24,11.91,14.21,'hood','port',count=7)
        for x in (3.1,12.9):
            m.drum(x,9.29,1.21,10.06,13.15,'chrome_y','bolt')
        m.ring(8,8.72,5.1,.78,11.47,12.14,'brushed',skip=(6,))
        m.b(5.03,12.97,10.81,10.97,14.68,12.88,'rubber',north='blackline')
    else:
        m.b(3.49,5.1,12.06,12.51,12.44,14.06,'hood',north='trace')
        m.b(2.23,5.47,10.88,3.64,12.97,13.53,'brass',north='fuse')
        m.meter(11.26,12.37,9.27,2.16)
        m.ticket(3.28,11.76,9.96,8.74,14.56,12.2,angle=-22.5)
        m.b(6.71,13.64,9.6,8.19,15.23,12.14,'tape')
    m.select('act',True)
    m.b(4.39,8.16,9.78,11.61,9.18,11.69,'brushed')
    for x in (4.76,11.24):
        m.b(x-.47,7.97,9.62,x+.47,9.38,11.51,'chrome_y',north='bolt')
    if m.nii:
        m.rib(5.37,7.57,9.21,10.73,9.56,10.74,'steel',.3)
        m.b(7.89,6.93,9.08,8.22,10.67,9.37,'red')
    elif m.gru:
        m.rail(5.33,10.67,8.61,10.09,1.05,'chrome_y','rotor')
        m.b(7.35,7.37,8.85,8.65,9.85,10.64,'clip',north='blackline')
    else:
        m.drum(8,8.69,1.23,9.27,11.31,'copper','rotor')
        m.b(7.71,6.86,9.09,8.29,10.29,9.36,'clip',angle=22.5)
    for name in ('top_spring','bottom_spring'):
        m.select(name,True)
        top=name=='top_spring'
        for i in range(5):
            y=(9.32 if top else 5.57)+i*.55
            for x in (5.97,10.03):
                m.b(x-.39,y,10.24,x+.39,y+.25,11.41,m.pick('steel','brass','clip'),angle=22.5 if i%2 else -22.5)
    cartridges(m,3.47,2.27,10.04,2.07,2.51,2.68)
    m.sample('sign_live')

def contact(m):
    m.clean()
    m.strip('act')
    m.select()
    foot(m,7.44,7.73,7.96,12.87,'hood')
    m.rib(6.34,4.27,11.31,9.66,7.32,14.01,'steel',.35)
    m.b(6.71,4.97,11.27,9.31,7.14,11.68,'rubber')
    if m.nii:
        # A porcelain door plunger with a visible return spring.
        m.rib(4.66,7.06,11.83,11.34,11.16,13.21,'case',.4)
        m.b(5.18,9.65,11.64,10.82,10.98,12.11,'pale',north='label')
        m.b(6.58,7.36,11.47,9.42,9.38,11.98,'rubber',north='hole')
        for x in (5.41,10.59):m.fasten(x,8.33,11.62,.39)
    elif m.gru:
        m.drum(8,8.33,3.54,11.72,13.26,'hood','brushed',count=7)
        m.b(5.53,7.55,11.51,10.47,9.11,12.21,'rubber',north='hole')
        m.b(5.91,9.96,11.53,10.09,10.62,13.33,'clip',north='blackline')
        m.b(7,10.47,11.86,9,11.83,13.46,'steel',north='latch')
    else:
        m.b(5.46,7.69,11.86,10.54,10.26,13.74,'case',north='trace')
        m.rail(4.72,10.71,9.83,11.91,.56,'brass')
        m.drum(10.43,10.04,.99,10.48,12.13,'copper','rotor')
        m.b(5.09,9.41,11.24,5.51,11.88,12.01,'clip',angle=22.5)
        m.b(6.57,7.23,11.43,9.43,9.32,12.46,'steel',north='hole')
    m.select('act',True)
    m.b(7.61,7.89,10.04,8.39,8.77,12.54,'chrome')
    for j in range(3):
        m.b(7.29,7.63,10.63+.39*j,8.71,9.01,10.89+.39*j,'steel')
    if m.lab:
        m.drum(8,8.3,1.08,9.87,10.9,'brass','low')
        m.b(7.7,7.76,9.77,8.3,9.08,9.91,'red',angle=22.5)
    elif m.gru:
        m.drum(8,8.3,1.12,9.92,10.78,'chrome','collar')
        m.drum(8,8.3,.73,9.71,10.13,'rubber','off')
    else:
        m.rib(6.28,7.41,9.88,9.72,9.23,10.71,'rubber',.32)
        m.b(6.47,7.65,9.61,9.53,8.94,10.12,'rim',north='ribs')
    m.sample('sign_live')

def moth(m):
    m.clean()
    m.strip('act')
    m.select()
    foot(m,7.87,7.68,8.13,13.56,'foot')
    m.b(6.45,4.88,11.48,9.55,7.2,13.74,'hood')
    if m.nii:
        m.rib(4.47,6.31,11.97,11.56,11.7,14.51,'case')
        m.b(5.32,9.92,11.41,10.68,11.32,12.14,'pale',north='label')
        m.b(8.27,10.18,11.31,8.54,11.29,11.53,'red')
        m.b(5.31,11.53,12.33,6.32,12.08,13.78,'rubber')
        m.b(5.6,11.96,12.68,5.93,15.17,13.11,'chrome')
    elif m.gru:
        m.drum(8,8.44,3.65,11.54,13.81,'hood','chrome',count=7)
        for x in (5.18,10.82):
            m.drum(x,10.78,1.24,11.78,14.14,'rubber','blackline')
            m.b(x-.45,11.78,12.51,x+.45,13.38,13.43,'chrome_y')
            m.b(x-.66,13.22,12.09,x+.66,13.91,13.79,'clip')
        m.b(5.14,6.19,11.27,10.86,6.88,12.33,'rubber',north='blackline')
    else:
        m.rib(4.62,6.47,11.81,10.86,11.33,14.06,'hood')
        m.drum(5.36,10.47,1.25,10.88,13.04,'brass','vial')
        m.can(10.76,12.54,.63,7.13,13.37,'tube',cap='pilot')
        for y in range(8,14):m.b(9.91,y,11.63,11.65,y+.32,13.29,'copper')
        m.b(11.13,12.84,12.11,11.56,15.3,12.55,'steel',angle=22.5)
        m.ticket(5.93,10.32,11.24,9.67,12.47,13.56)
    m.drum(8,8.27,2.1,11.37,12.43,'steel','scale')
    m.select('act',True)
    m.valve(8,8.29,10.39,1.49,m.pick('rubber','dark','red'),'bolt')
    m.b(7.87,9.32,10.24,8.13,10.24,10.93,'clip')
    m.sample('sign_dark')
