"""One fitted line. Hollow ferrules at ends, a slim run, and a real tee at a splice."""
from atelier17 import *
from atelier_cells import rocker

def line_states():
    # A straight stretch has no junction box. All other combinations (loose
    # ends, elbows, tees, crosses) use the six-socket hub. The sleeve follows
    # its actual axis rather than lying across two unrelated ports.
    parts=[]
    axes=({'north','south'},{'east','west'},{'up','down'})
    # The arm ends at z=0. In a blockstate, +90 about Y sends north
    # to east (positive X). Opposite ports share a straight span.
    rotations={'north':{},'south':dict(y=180),'east':dict(y=90),'west':dict(y=270),
               'up':dict(x=270),'down':dict(x=90)}
    dirs=tuple(rotations)
    turns=({},dict(y=90),dict(x=270))
    straight=[{d:str(d in a).lower() for d in dirs} for a in axes]
    other=[{'OR':[{d:'false' if flag=='true' else 'true'} for d,flag in match.items()]} for match in straight]
    for series in SERIES:
        def add(key,criteria,turn=None):
            tests=[{'series':series}]+criteria
            parts.append({'when':{'AND':tests},'apply':{'model':'frostbases:block/power/'+series+'_cable_'+key,**(turn or {})}})
        add('body',other)
        add('band',other+[{'sleeve':'true'}])
        for state in ('cold','low','live'):
            add('hub_'+state,other+[{'line':state}])
        for d,tr in rotations.items():
            add('arm',other+[{d:'true'}],tr)
        for match,tr in zip(straight,turns):
            add('span',[match],tr)
            add('strap',[match,{'sleeve':'true'}],tr)
            for state in ('cold','low','live'):add('diode_'+state,[match,{'line':state}],tr)
    write(ART/'blockstates/cable.json',{'multipart':parts})
    MODIFIED.add('blockstates/cable.json')

def lead(m):
    if m.nii:line_states()
    m.clean()
    # The line is thinner than its couplings. Straight runs are much
    # cheaper than six-armed junctions and use no block entity animation.
    m.strip('arm','band','hub_cold','hub_live','hub_low')
    m.select('body',False)
    m.icons.clear()
    k=m.pick('case','hood','steel')
    if m.nii:
        m.b(5.1,5.1,5.1,10.9,10.9,10.9,k)
    elif m.gru:
        m.rib(4.99,4.99,5.12,11.01,11.01,10.88,k,.77)
        m.b(5.91,5.97,4.94,10.09,10.03,11.06,'brushed')
    else:
        m.top(4.98,5.03,5.03,11.02,10.97,10.97,'hood',.73)
        m.b(5.94,4.94,5.84,10.06,11.06,10.16,'copper')
    # Centre plates remain visible only on free faces of an elbow.
    for state,slot in [('cold','bolt'),('low','low'),('live','on')]:
        m.select('hub_'+state)
        for a,b in [(4.88,5.23),(10.77,11.12)]:
            m.b(6.54,6.54,a,9.46,9.46,b,'steel',north=slot,south=slot)
            m.b(a,6.54,6.54,b,9.46,9.46,'steel',west=slot,east=slot)
            m.b(6.54,a,6.54,9.46,b,9.46,'steel',up=slot,down=slot)
        m.select('diode_'+state)
        m.b(7.46,5.46,7.23,8.54,10.54,8.77,'steel',up=slot,down=slot)
        m.b(5.47,7.46,7.23,10.53,8.54,8.77,'steel',west=slot,east=slot)
    for part,Z in [('arm',5.39),('span',16)]:
        m.select(part,part=='span')
        if m.nii:
            m.b(6.14,6.54,0,9.86,9.46,Z,'rubber')
            m.b(6.58,6.13,0,9.42,9.87,Z,'rubber')
            m.b(7.57,9.73,0,8.43,10.03,Z,'case')
        elif m.gru:
            m.rib(5.98,5.98,0,10.02,10.02,Z,'dark',.74)
            m.b(5.93,7.46,0,10.07,8.54,Z,'case')
        else:
            for x in (6.28,8.23):
                m.b(x,6.68,0,x+1.49,9.32,Z,'wire' if x<8 else 'copper')
                m.b(x+.21,6.42,0,x+1.25,9.58,Z,'rubber' if x<8 else 'clip')
        m.rib(5.68,5.68,.02,10.32,10.32,.68,m.pick('steel','chrome','brass'),.66)
        if part=='arm':
            m.rib(5.43,5.43,3.8,10.57,10.57,5.12,m.pick('hood','brushed','copper'),.68)
        else:
            m.rib(5.68,5.68,15.32,10.32,10.32,15.98,m.pick('steel','chrome','brass'),.66)
            m.rib(5.59,5.59,6.71,10.41,10.41,9.29,k,.63)
    m.select('band')
    for x in (4.72,10.28):
        for y in (4.72,10.28):
            m.b(x,y,5.26,x+1,y+1,10.74,'tape')
    m.select('strap')
    for z in (4.83,10.32):
        m.rib(5.61,5.61,z,10.39,10.39,z+.85,'tape',.62)
    m.sample('diode_cold')

def handwheel(m):
    # The original palm, the loose grip and the handle still trace the
    # actual working circle. Rebuild everything behind the wheel.
    m.clean()
    m.sample('act')
    m.top(.94,.16,2.1,15.09,2.04,14.61,'foot')
    m.b(1.71,.31,1.23 if m.nii else 1.71,14.4,2.43,5.63,'steel',north='mesh')
    m.b(11.62,.31,.89 if m.nii else 1.63,14.56,2.48,2.76,'hood',north='off')
    m.drum(8,7.3,4.73,5.31,12.58,'hood','mesh','vent',7)
    for x in (4.22,10.48):m.b(x,1.67,6.19,x+1.36,5.33,10.59,'brushed')
    if m.nii:
        # A portable military dynamo. One cast stirrup, visible commutator
        # and a separate folding leather shoulder handle.
        m.ring(8,7.3,5.16,.83,4.57,8.94,'case')
        for z in (8.95,10.26,11.57):m.drum(8,7.3,4.95,z,z+.43,'brushed',count=7)
        m.rib(2.42,11.26,4.83,13.61,14.17,11.97,'case')
        m.b(5.36,11.54,4.38,10.66,13.66,5.18,'steel',north='vent')
        m.rail(4.39,11.6,15.17,8.21,.56,'rubber')
        for x in [4.08,11.2]:m.b(x,13.94,7.71,x+.78,15.36,8.81,'nickel')
        m.valve(13.13,11.81,4.63,.93,'rubber')
    elif m.gru:
        m.drum(8,7.3,5.81,4.42,13.58,'case','dark','brushed',9)
        m.ring(8,7.3,5.29,1.12,3.98,5.93,'chrome')
        m.ring(8,7.3,5.55,.89,9.52,10.43,'dark')
        for x in (3.02,12.98):
            m.drum(x,11.94,2.09,6.14,12.43,'steel','chrome','rim')
            m.bezel(x,11.94,5.51,1.61,'brushed','lens')
        # Low inspection hatch with a bolted chrome latch.
        m.can(8,9.7,2.86,12.06,13.56,'hood',cap='label')
        m.rail(5.51,10.51,14.09,9.71,.56,'chrome')
        for x in (5.66,9.65):m.b(x,12.88,9.18,x+.77,14.17,10.21,'clip')
    else:
        m.ring(8,7.3,4.88,.59,4.28,7.52,'brass')
        m.b(2.43,4.65,7.87,12.47,11.52,13.18,'hood',angle=-22.5)
        for x in (3.03,12.97):
            m.can(x,9.42,1.94,2.08,12.92,'hood')
            for j in range(4):m.can(x,9.42,2.29,9.08+j*.94,9.49+j*.94,'copper')
            m.can(x,9.42,1.33,12.74,14.36,'glass',cap='sun')
        m.rail(3.13,12.91,13.11,9.51,.49,'wire')
        m.select('eccentric',True)
        m.clutch(4.02,11.83,4.78,1.81,key='brass')
        m.select('body',True)
        m.drum(4.02,11.83,.48,5.03,10.18,'brushed','bolt')
        m.b(1.12,8.61,6.12,2.42,14.72,7.23,'brass',angle=-22.5)
        m.bezel(1.92,13.86,5.46,1.69,'brass','dial')
    for s in (0,1):
        m.rail(11.86 if s else .77,15.24 if s else 4.14,8,8,2.67,'brushed','steel')
        m.b(15.09 if s else 0,6.01,6.01,16 if s else .92,9.99,9.99,'rubber',west='port',east='port')
    m.drum(8,8,3.05,11.77,15.52,'steel',None,'brushed')
    m.b(5.99,6,15.21,10.01,10,16,'dark',south='port')
    m.b(4.26,10.19,11.26,11.85,14.16,14.43,'case',up='ribs')
    m.ticket(4.4,10.36,14.33,11.61,13.96,14.55,'south')
    m.select('ratchet_ring',True)
    m.drum(8,7.3,1.17,.23,1.41,'brushed','bolt')
    m.b(7.84,5.68,.37,8.16,6.73,.85,'clip')
    if not m.nii:
        # A freely spinning thumb grip, long enough to see the contact.
        m.b(7.23,10.37,-.24,8.77,11.67,.31,'rubber',north='latch')
        m.b(7.52,10.64,-.42,8.48,11.39,-.06,'nickel',north='bolt')

def weather(m):
    # Keep the working panel and the vertical blades. The service fittings
    # cannot touch the panel as it pitches or the scaled rotor as it turns.
    solar=m.kind=='solar'
    m.remove(lambda e:solar and prod(dims(e))>370 and mid(e)[1]<8.5)
    if solar:
        if m.nii:
            m.rib(2.34,2.87,3.44,13.67,6.42,12.71,'case',.61)
            m.b(3.82,4.19,12.07,12.17,7.29,14.24,'hood',south='vent')
            for x in (2.31,11.97):
                m.b(x,5.14,6.66,x+1.72,11.12,9.29,'brushed',angle=-22.5 if x<5 else 22.5)
            m.rail(1,14.97,10.47,8,.75,'steel')
        elif m.gru:
            m.can(8,8.23,5.79,1.89,6.44,'hood',cap='vent',steps=7)
            m.can(8,8.23,5.99,4.97,5.78,'chrome',cap='steel',steps=7)
            m.can(8,8.23,3.91,6.31,8.05,'brushed',cap='label')
            m.rail(2.31,13.58,9.32,8.14,1.42,'chrome')
        else:
            m.rib(2.82,2.07,3.66,13.21,6.98,13.48,'hood')
            m.drum(4.82,6.41,1.93,3.07,6.06,'brass','rotor')
            m.b(3.61,6.31,4.57,4.31,10.39,5.64,'copper',angle=22.5)
            m.b(9.46,5.63,5.01,10.26,9.6,5.97,'brass',angle=-22.5)
            m.can(12.58,10.34,1.35,5.45,8.78,'glass',cap='on')
        m.b(4.31,4.63,11.68,11.62,8.32,14.82,'foot')
        m.ticket(4.48,4.77,14.74,11.45,8.22,14.98,'south')
        m.select('act',True)
        for x in (1.13,14.31):
            m.b(x,11.72,1.32,x+.49,12.86,14.71,m.pick('steel','chrome','brass'))
            for z in (1.41,13.76):
                m.b(x-.21,12.61,z,x+.69,13.09,z+.87,'nickel',up='bolt')
        m.b(6.6,10.54,6.34,9.4,12.07,10.37,'rubber',down='port')
    else:
        # Offset maintenance ladder with a guard rail. These are mast
        # fittings, fixed even as the blades freewheel above the gimbal.
        m.select('tower',True)
        if m.nii:
            for x in (3.49,11.91):
                m.b(x,1.41,7.36,x+.62,14.24,8.17,'steel')
                for j in (0,1):
                    m.b(x+.25,2.21+j*5.79,7.52,x+.78,8.56+j*5.79,8.67,'rim',angle=22.5 if x>8 else -22.5)
            for y in range(2,14,2):m.b(5.45,y,10.41,10.45,y+.37,11.1,'steel')
        elif m.gru:
            for x in (4.23,11.77):
                m.can(x,7.68,1.39,1.21,15.63,'chrome_y',cap='bolt')
                for y in (4,10):m.can(x,7.68,1.61,y,y+.78,'dark',steps=3)
            m.can(8,8,4.51,12.73,16.76,'hood',cap='label')
            m.can(8,8,4.91,15.67,16.71,'chrome',cap='brushed')
        else:
            for j in range(6):
                m.can(8,8.46,3.29,2.14+j*1.94,2.76+j*1.94,'copper',cap='brass')
            m.b(10.47,3.33,7.38,11.08,15.19,8.21,'wire',angle=-22.5)
            m.drum(11.98,13.82,1.86,5.92,9.27,'brass','dial')
        m.select('body',True)
        m.b(4.13,9.98,12.71,11.84,14.06,15.12,'hood')
        m.ticket(4.34,10.13,15.03,11.67,13.81,15.25,'south')
        m.select('act',True)
        m.can(8,8,1.45,28.27,31.12,m.pick('clip','chrome','brass'),cap='label')
        m.can(8,8,.74,31.06,31.94,'red',cap='pilot',steps=3)

def lamp(m):
    # The moving alarm reflection remains on the correct side of the
    # Fresnel lens, below the metal shade and the front wire guards.
    m.clean()
    y,z,r=m.pick((8.82,1.51,4.81),(8.82,2.66,3.71),(8,3.63,3.71))
    m.drum(8,8,3.29,11.27,15.51,'steel','brushed','brushed')
    m.b(5.89,5.89,14.52,10.11,10.11,16,'rubber',south='port')
    m.rail(.89,15.11,y,8.47,.84,'chrome','bolt')
    if m.nii:
        # A cast outdoor floodlight on a U-shaped tilting bridge.
        m.drum(8,y,5.84,2.22,10.54,'case','brushed','mesh',9)
        m.ring(8,y,5.38,.83,.93,3.44,'hood')
        for x in (1.14,13.87):
            m.b(x,4.93,7.44,x+1.01,10.35,12.12,'hood')
            m.b(x-.08,4.79,9.52,x+.87,8.78,14.72,'case',angle=22.5,axis='x')
        m.b(2.07,5.71,12.09,13.93,7.07,14.83,'hood')
        for x in (4.72,7.81,10.89):
            m.b(x,4.57,.46,x+.28,13.21,1.19,'steel')
        m.b(2.37,13.49,.22,13.63,14.14,7.04,'case')
        m.b(4.44,14.11,.16,11.56,14.67,6.54,'rim',up='vent')
        m.rail(4.21,11.74,2.07,6.53,.61,'wire')
        for a in range(0,360,45):m.fasten(8+5.23*cos(radians(a)),y+5.23*sin(radians(a)),.63,.32)
        m.ticket(4.31,13.25,8.06,11.69,13.45,11.75,'up')
        m.b(4,11.74,8.03,12,13.3,12.24,'hood')
    elif m.gru:
        m.drum(8,y,5.71,4.73,11.62,'hood','brushed','steel',9)
        m.drum(8,y,4.87,2.84,5.88,'chrome','dark','brushed',9)
        m.ring(8,y,4.26,.83,2.34,4.11,'chrome')
        m.drum(8,y,4.04,10.02,13.43,'case',None,'vent',7)
        for x in (1.97,14.03):
            m.drum(x,y,1.65,5.83,10.73,'brushed','label','dark')
            m.drum(x,y,.92,5.63,6.04,'dark','bolt')
        for j in (0,1,2):m.drum(8,y,4.71-j*.46,10.92+j,11.37+j,'brushed','steel')
        m.rail(5.2,10.79,14.91,8.87,.56,'clip')
        m.b(5.17,13.68,6.76,10.86,14.88,10.02,'chrome',up='ribs')
    else:
        m.rib(2.21,2.48,7.54,13.86,13.57,12.84,'case',1.31)
        m.drum(8,y,5.07,4.01,9.46,'brass','rubber','mesh',9)
        m.ring(8,y,4.29,1.11,3.2,6.76,'copper')
        for j in range(4):m.b(1.62,5.06+j*1.84,6.13,3.28,5.68+j*1.84,11.67,'brass',angle=-22.5)
        m.can(13.71,8.46,1.71,4.11,13.88,'glass',cap='on')
        m.can(13.71,8.46,1.94,12.32,13.03,'brass')
        m.b(2.63,11.44,8.18,3.44,15.94,9.11,'chrome_y',angle=22.5)
        m.b(1.43,14.91,7.84,2.93,15.94,9.47,'red',up='cross')
        m.rail(4.07,13.97,13.48,10.08,.44,'wire')
        m.b(4.05,10.89,8.04,11.94,14.77,12.71,'hood')
        m.ticket(4.38,11.38,12.67,11.67,14.95,12.89,'south')
    x0,y0,z0,X,Y,Z=m.bounds('sign_live')
    m.b(x0-.27,y0-.21,z0+.1,X+.27,Y+.16,9.41,'steel',north='off')
    m.b(7.61,y0+.07,7.22,8.39,5.51,9.13,'hood')
    m.drum(8,y,r+.09,z+.12,z+1.67,'steel','@reflector',count=9)
    for part,tex in [('alarm','@emergency'),('fire','@fresnel')]:
        m.edits[part]={'ambientocclusion':False,'textures':{},'elements':[]}
        m.select(part)
        m.drum(8,y,r,z,z+.23,'white',tex,count=9,shine=True)

def breaker(m):
    # Leave panel topology and the three lever travel envelopes intact.
    # A branch has a distinct wire colour and a visible moving knife.
    m.remove(lambda e:prod(dims(e))>461 and mid(e)[2]>6)
    if m.nii:
        m.rib(1.36,1.92,2.82,14.64,12.71,13.1,'case',.85)
        m.b(2.11,10.92,3.38,13.96,14.46,11.03,'hood',up='ribs')
        m.b(7.47,11.66,1.53,13.22,14.38,3.69,'pale',north='vent')
        for x in (4.35,8,11.65):
            m.b(x-.41,7.24,2.14,x+.41,10.42,3.67,'copper')
            m.b(x-.84,7.86,1.81,x+.84,8.73,2.65,'brass',north='fuse')
        m.rail(3.12,12.84,13.56,11.61,.64,'wire')
    elif m.gru:
        m.rib(1.51,3.27,4.07,14.51,10.36,13.19,'dark',1.44)
        for j in range(3):
            x=3.41+j*4.59
            m.drum(x,7.11,2.19,1.2,11.87,'hood','chrome','rim')
            m.drum(x,7.11,1.36,.78,1.75,'dark','rubber')
            m.can(x,6.29,1.74,7.23,12.21,'case',cap='mesh')
            m.can(x,6.29,1.9,10.72,11.31,'chrome')
        for x in (3.4,12.6):m.rail(x-1.6,x+1.6,3.13,3.41,.63,'chrome')
    else:
        m.drum(8,7.41,4.84,2.28,12.46,'hood','brass','dark',7)
        m.b(4.76,11.04,6.23,11.16,14.17,10.26,'steel',up='tape')
        for x in (2.43,13.57):
            m.can(x,8.43,1.82,4.92,12.54,'glass',cap='chamber')
            for j in range(3):m.can(x,8.43,2.26,9.61+j*1.12,10.08+j*1.12,'copper',steps=3)
            m.b(x-.47,5.86,2.02,x+.47,10.22,7.73,'brass',north='fuse')
        m.b(2.72,4.84,7.61,12.89,12.56,12.13,'case',angle=22.5)
    m.b(3.54,3.47,11.06,12.42,13.83,14.74,'steel',south='vent')
    m.b(4.23,11.67,12.28,11.76,15.52,14.99,'hood')
    m.ticket(4.41,11.83,14.87,11.62,15.39,15.18,'south')
    for j in range(3):
        part='lever'+str(j)
        x,y,z,X,Y,Z=m.bounds(part)
        key=('blue','clip','red')[j]
        m.select(part,True)
        m.b(x+.22,Y-.48,z-.083,X-.22,Y+.08,z+.45,key,north='line')
        m.select('body',True)
        a,b,c,A,B,C=m.bounds('pilot'+str(j))
        m.b(a-.1,b-.11,c+.13,A+.1,B+.13,C+.72,'dark',north='off')

def instrument(m):
    # Small, front-readable scale under a deep hood. Offset from wall
    # inserts is applied by the original lining model for recessed cases.
    if m.nii:
        m.b(.83,14.28,9.76,15.16,14.91,14.65,'hood',down='pale')
        m.b(2.51,14.87,10.18,13.51,15.39,13.46,'case',up='vent')
        m.b(1.63,3.71,10.34,5.29,6.87,12.07,'rubber',north='ribs')
        m.valve(3.45,5.44,9.69,1.25,'rubber')
        for x in (1.22,14.77):
            m.b(x-.29,3.93,10.29,x+.27,13.14,11.32,'brushed')
    elif m.gru:
        m.ring(4.39,10.29,3.12,.62,10.04,12.08,'chrome')
        m.rib(8.81,8.11,10.91,14.61,12.81,13.47,'hood',.61)
        m.b(3.24,4.53,10.28,12.88,6.87,12.01,'steel',north='@analyser')
        for x in (2.26,13.74):
            m.drum(x,2.76,1.15,10.06,13.58,'chrome','bolt')
    else:
        m.b(1.27,5.88,10.18,4.91,6.93,13.06,'brass',north='tape')
        m.ring(10.17,10.36,4.62,.62,10.51,12.18,'brass',skip=(5,6))
        m.valve(3.22,4.49,10.02,1.23,'red')
        m.b(13.88,3.71,11.44,14.67,7.96,12.19,'wire',angle=-22.5)
    m.b(4.03,11.49,14.56,11.93,15.48,15.7,'hood')
    m.ticket(4.24,11.63,15.58,11.77,15.32,15.87,'south')
    m.select('act',True)
    if not m.gru:
        x=10.03 if m.nii else 10.17
        z=9.82 if m.nii else 10.47
        m.b(x-.41,9.94,z,x+.41,10.78,z+.47,'brushed',north='bolt')
    else:
        m.b(9.71,11.39,10.24,13.52,11.91,10.59,'clip')

def feed(m):
    # The flat rear adapter actually meets Create. All added windings
    # stay on this side of its mounting plane.
    m.remove(lambda e:prod(dims(e))>735 and mid(e)[2]<9)
    if m.nii:
        m.rib(3.11,1.42,2.03,12.89,13.21,11.67,'case')
        for x in (1.81,14.19):
            m.b(x-.86,2.37,4.41,x+.86,12.76,11.59,'hood',north='fuse',west='ribs',east='ribs')
            for y in (3.12,11.64):m.b(x-1.16,y,4.47,x+1.16,y+.43,11.45,'brushed')
        m.b(3.61,12.96,3.93,12.36,14.38,11.72,'hood')
    elif m.gru:
        m.drum(8,8.29,6.37,2.23,11.24,'hood','chrome','mesh',9)
        for z in (4.58,9.19):m.drum(8,8.29,6.74,z,z+.93,'chrome','brushed',count=7)
        m.ring(8,9.1,4.22,.74,1.22,3.57,'chrome',skip=(2,6))
        m.plate(8,3.64,1.71,9.84,4.47,5.61,'steel','brushed')
    else:
        m.b(3.76,2.11,2.47,12.66,12.76,11.61,'case',angle=-22.5)
        for x in (2.36,13.64):
            m.can(x,6.94,1.71,2.38,12.51,'glass',cap='on')
            for j in range(4):m.can(x,6.94,2.11,5.94+j*1.48,6.56+j*1.48,'copper',cap='brass',steps=3)
        m.ring(8,9.23,4.21,.56,1.31,3.11,'brass')
    m.plate(8,14.14,.91,6.33,2.11,2.13,'hood','dark')
    m.b(4.03,11.78,12.32,11.97,15.74,14.88,'hood')
    m.ticket(4.26,11.96,14.84,11.79,15.61,15.04,'south')
    for x in (1.71,14.29):
        m.b(x-.67,2.51,2.94,x+.67,6.83,5.19,'steel',north='ribs')
        for j in range(3):
            m.select('flow_'+str(j))
            m.plate(x,3.29+j*1.34,2.81,.94,.76,.29,'steel','on' if x<8 else 'led')
        m.select('body',True)
    m.select('knife',True)
    m.b(4.11,3.83,.08,7.29,4.61,.54,m.pick('rubber','clip','red'),north='latch')
