"""Visible, short-stroke interlocks for the three gate families.
World coordinates share GateTravel's anchor. A closed gate is a chunk mesh.
The drawbar and eccentric stay separate at rest, including a rejected pull.
The kit captures only their latched position."""
from atelier17 import move

def door(m):
    wide=m.w==32
    hatch=m.kind=='hatch'
    front=m.pick('rim','chrome','brass')
    grip=m.pick('red','band','green')
    for hand in ('left','right') if wide else ('left',):
        left=hand=='left'
        side=1 if left else -1
        # The two locking dogs meet in the centre of the paired shutter.
        # A single dog instead reaches into the jamb on the free edge.
        origin=16 if wide else 0
        y=11.4 if wide else 11.63 if hatch else 13.03
        def slab(a,h,z,b,H,Z,k,*args,**opt):
            x,X=sorted((origin+side*a,origin+side*b))
            m.b(x,y+h,z,X,y+H,Z,k,*args,**opt)
        x=origin+side*5.77
        m.select(hand,True)
        slab(.16 if wide else 1.48,-.78,4.32,7.33,.79,6.37,'hood',north='ribs')
        slab(1.47,-1.03,3.54,2.38,1.04,5.63,'steel',north='collar')
        slab(3.43,-.87,3.72,4.3,.86,5.24,front,north='collar')
        slab(4.46,-1.29,3.52,7.08,1.29,5.62,'dark',north='mesh')
        # Actual back of the drive, actuated by the same spindle.
        slab(1.61,-.77,9.95,6.11,.77,11.44,'hood',south='latch')
        slab(2.16,-.95,10.02,3.12,.95,11.63,'steel',south='bolt')
        m.drum(x,y,1.14,10.92,11.67,'case',back='collar',count=5)
        if not wide or left:
            # On the rear this can only be read from inside the room.
            tx=22.94 if wide else 7.6
            ty=7.65 if hatch else 5.37
            m.ticket(tx-3.66,ty-1.83,10.61,tx+3.66,ty+1.83,11.4,'south')
            for d in (-3.86,3.86):
                m.b(tx+d-.22,ty-.42,10.03,tx+d+.22,ty+.42,11.52,'steel',south='bolt')
        if m.gru:
            # Thick split bezel on the front, riveted bumper on the reverse.
            cx=22.95 if wide and left else 9.05 if wide else 6.58 if hatch else 7.28
            cy=15.39 if wide else 21.18 if hatch else 19.86
            r=3.09 if wide else 4.12 if hatch else 4.26
            m.ring(cx,cy,r,.41,4.04,5.48,'chrome')
            for a,b in ((r,0),(-r,0),(0,r),(0,-r)):
                m.fasten(cx+a,cy+b,3.86,.34,'steel')
            for step in (0,1,2):
                t=18.41+1.21*step if wide and left else 12.62-1.21*step if wide else 3.28+1.21*step
                m.b(t,3.75,4.86,t+.73,5.36,5.74,'band',angle=-22.5)
            slab(4.22,5.71,10.41,6.58,8.64,11.25,'dark',south='vent')
        elif m.lab:
            # Spring latch and the secondary, implausible return spring.
            cx=26.53 if wide and left else 5.48 if wide else 10.77 if hatch else 11.09
            start=18.7 if not hatch else 16.9
            m.spindle(cx-.26,start,3.99,cx+.26,24.56,4.54,'copper')
            for i in range(6):
                h=start+.68+i*(24-start)/6
                m.b(cx-.58,h,3.89,cx+.58,h+.3,4.94,'brass',angle=-22.5)
            m.b(cx-.51,24.31,3.92,cx+.51,25.17,5.63,'clip')
            m.b(cx-.56,start-.12,3.86,cx+.56,start+.72,5.78,'steel',north='bolt')
            m.b(cx-1.32,18.42,10.46,cx+1.32,21.5,11.19,'tape',angle=22.5,south='trace')
        else:
            # A maintainable greasing point, grease pencil and inspection wire.
            cx=26.32 if wide and left else 5.68 if wide else 11.78
            m.b(cx-.69,5.8,4.29,cx+.69,7.83,5.61,'steel',north='ribs')
            m.fasten(cx,7.23,4.09,.34,'brass')
            m.b(cx+.4,5.45,4.12,cx+.54,6.53,4.4,'wire',angle=22.5)
            m.b(cx+.12,5.18,4.05,cx+.85,5.91,4.52,'red',north='bolt')
        # Left/right in B16 are full-size leaves, closed is in chunk space.
        m.select('bolt_'+hand,True)
        # Tip sits in the keeper. The heel disappears under the casting.
        start=.033 if wide else .65
        slab(start,-.43,3.86,5.12,.43,4.41,'chrome',north='brushed')
        slab(start+.08,-.57,3.65,start+.69,.57,4.51,grip,north='strip')
        slab(start,-.43,11.04,4.81,.43,11.56,'chrome',south='brushed')
        slab(start+.08,-.57,10.95,start+.69,.57,11.71,grip,south='strip')
        m.select('turn_'+hand,True)
        if m.lab:
            m.clutch(x,y,3.02,1.49,key='brass',axle='cross')
            slab(5.35,-1.25,2.68,6.16,-.53,3.41,'red',north='led')
        elif m.nii:
            m.drum(x,y,1.13,3.09,3.68,'brushed','collar')
            m.b(x-1.27,y-.28,2.84,x+1.27,y+.28,3.35,'rubber')
            m.b(x+.66,y-.21,2.72,x+1.12,y+.21,2.87,'red')
            m.fasten(x,y,2.65,.27,'brass')
        else:
            m.drum(x,y,1.33,3.18,3.67,'chrome','rotor')
            m.drum(x,y,.73,2.79,3.2,'dark','pilot')
            slab(6.39,-.18,2.83,6.96,.18,3.31,'band')
        m.b(x-.25,y-1.07,11.49,x+.25,y+1.07,11.96,'rubber',south='latch')
        m.b(x-.19,y+.61,11.91,x+.19,y+1.03,12.05,grip)
        m.new['closed']+=move(m.new[hand],16-m.w)

def remote(m):
    # A reversible selector. Only its local stroke is replicated. No public
    # indication of which gate has been selected, or what state it's in.
    m.clean()
    m.orig('live')['elements']=[]
    m.b(4.14,4.14,12.41,11.86,11.86,16,'dark',south='port')
    m.rib(1.37,1.35,10.36,14.61,14.77,14.94,'hood',.96)
    m.rib(1.61,1.51,9.97,14.38,14.54,10.71,'case',.61)
    if m.nii:
        # Split Bakelite operating plate and ceramic protection.
        for x in (1.51,13.21):
            m.b(x,1.51,9.6,x+1.31,14.51,13.09,'brushed',north='ribs')
            for y in (2.43,13.32):m.fasten(x+.65,y,9.39,.38)
        m.rib(2.94,8.07,9.38,13.04,13.71,10.61,'rubber',.53)
        m.b(3.43,8.63,9.21,12.48,13.07,9.61,'steel',north='@analyser')
        m.b(10.27,3.83,9.29,12.55,7.44,10.33,'rubber',north='fuse')
        m.b(9.81,1.98,9.18,13.07,3.54,10.17,'brushed',north='label')
        m.ticket(4.18,5.99,14.88,11.82,9.81,15.46,'south')
        m.b(3.45,14.38,10.37,12.55,15.04,13.71,'steel',up='vent')
        m.b(7.25,4.68,9.63,8.36,7.54,10.2,'brass',north='latch')
    elif m.gru:
        m.rib(.54,6.42,10.08,15.46,15.16,14.44,'steel',1.64)
        m.rib(1.03,7.1,9.02,14.97,14.83,10.27,'dark',1.32)
        for x in (4.62,11.38):
            m.drum(x,11.09,3.39,8.12,9.94,'steel','chrome',count=7)
            m.drum(x,11.09,2.54,7.97,8.41,'dark','lens',count=7)
            m.b(x-1.42,14.06,8.62,x+1.42,14.76,10.12,'rim')
        m.rib(7.44,2.26,9.29,14.04,6.79,11.36,'dark',.73)
        m.ticket(7.68,2.83,8.76,13.86,5.92,9.4)
        m.spindle(12.58,5.81,10.11,14.36,9.83,12.27,'steel')
        for d in (-1,1):
            m.b(8+d*6.67-.56,6.92,10.63,8+d*6.67+.56,12.72,13.77,'band',west='tape',east='tape')
    else:
        m.b(2.29,1.07,9.63,14.78,12.97,13.64,'hood',north='ribs')
        m.rib(4.31,7.79,8.96,15.56,14.68,13.08,'brass',.77)
        m.b(4.87,8.53,8.74,14.94,14,9.23,'dark',north='@postmap')
        m.b(10.6,1.66,9.49,15.11,6.61,11.09,'tape')
        m.ticket(7.09,5.48,8.28,11.42,7.64,9.74,angle=0)
        m.can(2.21,10.6,1.07,4.63,15.27,'tube',cap='sun')
        for i in range(6):
            y=5.81+i*1.49
            m.b(.83,y,9.22,3.59,y+.54,11.98,'copper',angle=22.5)
        for y in (4.12,14.56):
            m.b(.63,y,9,4.02,y+.91,12.1,'steel',north='clip')
        m.spindle(1.96,1.52,10.38,2.57,5.2,11.04,'red')
    x=5.43;y=4.81
    m.drum(x,y,2.69,8.33,10.51,'dark','scale')
    m.drum(x,y,1.88,8.04,8.52,m.pick('steel','chrome','copper'),'rotor')
    m.select('paddle',True)
    m.drum(x,y,.99,7.24,8.33,'chrome','collar')
    m.b(x-2.33,y-.41,7.52,x+.94,y+.41,8.02,m.pick('brushed','case','brass'))
    m.b(x-2.94,y-.75,6.44,x-1.78,y+.75,7.78,m.pick('rubber','band','red'),north='latch')
    if m.lab:
        m.b(x-3.23,y-.29,6.21,x-1.49,y+.29,7.05,'green',angle=45)
    m.fasten(x,y,7.05,.39)
    m.select('live')
    if m.gru:
        for x in (4.62,11.38):m.drum(x-.42,11.14,1.24,7.84,8.04,'blue','pilot',shine=True)
    else:
        m.b(5.58,9.13,8.67 if m.lab else 9.16,6.41,10.05,9.31,'green',north='on',shine=True)
        m.b(6.34,9.48,8.66 if m.lab else 9.15,10.76,9.72,9.25,'on',shine=True)

def secret(m):
    # Nothing here is drawn while closed. The kit is a cutaway,
    # never a sample of the last player's disguised wall.
    m.icons.discard('body')
    m.orig('kit')['elements']=[]
    m.select('kit')
    m.b(.21,-7.95,6.85,15.79,23.95,9.35,'rim',north='hood',south='brushed')
    for x in (.47,13.87):
        m.b(x,-7.82,5.67,x+1.66,23.8,7.34,'rubber',north='ribs')
    for y in (-6.22,20.13):
        m.b(.31,y,5.19,15.69,y+2.31,6.97,'dark',north='tape')
        for x in (3.15,12.85):m.bezel(x,y+1.15,4.36,1.4,'chrome','rotor')
    for y in (3.94,9.62):m.b(.4,y,4.36,2.95,y+1.24,6.96,'steel')
    m.b(1.08,4.58,3.53,2.34,10.22,4.95,'copper')
    # The moving cheek occupies the thin space between the carved rail
    # and the pull. Mounts mirrored automatically by the renderer.
    m.select('cheek')
    # The service plate, hand wheel and return spring share one strut.
    # Return sheaves bolt to the top and bottom crossmembers.
    m.b(7.11,3.54,2.67,8.89,27.67,2.96,'steel',north='ribs')
    m.b(7.54,9.96,2.35,8.46,19.37,2.81,'chrome',north='chrome_y')
    for y in (4.11,10.43,17.92,26.99):
        m.b(6.71,y,2.17,9.29,y+.56,2.87,m.pick('brushed','case','band'),north='latch')
    for x in (4.66,10.83):
        m.b(x,7.26,2.44,x+.52,9.91,2.89,'dark',north='ribs')
    m.rib(3.11,18.48,2.12,12.89,24.78,2.99,'hood',.78)
    m.ticket(3.78,19.43,1.95,12.22,23.65,2.31)
    for x in (3.72,12.28):
        for y in (19.16,23.97):m.fasten(x,y,1.91,.25)
    m.b(5.78,5.44,2.38,10.22,10.39,2.96,'steel',north='mesh')
    m.rail(4.17,11.83,9.67,2.25,.27,'chrome')
    if m.gru:
        m.ring(8,7.66,2.19,.47,1.86,2.48,'chrome')
        m.b(4.29,14.82,2.54,11.71,15.16,2.98,'band')
    elif m.lab:
        m.b(5.53,6.27,2.33,6.06,10.18,3,'wire',angle=-22.5)
        m.b(4.66,10.36,2.2,5.92,11.81,3.06,'red',north='cross')
    else:
        m.b(10.84,5.41,2.36,11.72,10.43,3.06,'brass',north='fuse')
    m.select('idler')
    m.clutch(8,7.66,1.48,1.74,key=m.pick('steel','brushed','brass'))
    m.sample('cheek','idler',delta=(0,0,3.93))
