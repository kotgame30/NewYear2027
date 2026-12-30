"""Travelling heads. Keep proven foundations and exact hinges of the heavy turrets.
The wall sentry has a new cradle, a real last snowball and a spring-delivery cup."""
from atelier17 import shape,mid

def ball(m,x,y,z,r):
    # Square-cut rolled snow. Leave visible space around the snowball in the tube.
    m.b(x-r,y-r*.53,z-r*.53,x+r,y+r*.53,z+r*.53,'tube',north='pale')
    m.b(x-r*.6,y-r,z-r*.49,x+r*.6,y+r,z+r*.48,'tube')
    m.b(x-r*.63,y-r*.67,z-r,x+r*.63,y+r*.67,z+r,'tube',up='pale')

    # Keep snow white in all three series, including the gold of the Lab.
    m.orig(m.part)['textures']['powder']='minecraft:block/snow'
    for e in m.new[m.part][-3:]:
        for fc in e['faces'].values():fc.update(texture='#powder',uv=[0,0,9,9])

def snow(m):
    # CLEARANCE The back plate stands still. The centre of the spindle is 8,8.35,7.89.
    m.clean().strip('act')
    m.rib(.76,1.3,14.4,15.24,14.16,15.99,'foot',.88)
    m.rib(1.02,1.56,13.62,14.98,13.9,14.42,'case')
    m.ticket(4.5,10.06,13.39,11.5,13.42,13.68)
    for x in (1.86,14.14):
        for y in (2.12,12.85):m.fasten(x,y,13.39)
    m.top(4.55,.18,5.64,11.45,3.54,15.09,'hood',.59)
    m.b(5.41,.4,5.31,10.59,3.59,6,'rim',north='ribs')
    m.b(5.69,1.22,5.26,10.31,3.49,5.53,'rubber')
    m.b(6.51,.1,11,9.49,.39,14.19,'dark',down='port')
    m.b(6.41,1.2,15.25,9.59,4.38,16,'rubber',south='port')
    for x in (1.99,14.01):
        m.rib(x-1,2.14,6.45,x+1,9.08,13.94,'hood',.48)
        m.rib(x-.83,2.31,6.13,x+.83,9.29,6.48,m.pick('case','chrome','case'),.31)
        m.b(x-.71,2.63,6.06,x+.71,4.7,6.19,'mesh')
        m.rail(x-1.42,x+1.42,8.35,7.89,1.62,'brushed','sight')
        m.rail(x-1.91,x+1.91,8.35,7.89,1.07,'dark')
        m.b(x-.71,4.94,5.94,x+.71,5.64,6.24,'clip')
    m.rail(2.07,13.93,8.35,7.89,.8,'steel')
    # A two-bay magazine behind the gimbal. First ball leaves the breech on fire.
    m.b(11.98,9.86,11.03,14.49,10.52,13.74,'steel',up='hole')
    m.b(12.04,13.9,11.12,14.48,14.4,13.66,'rim',up='latch')
    for x in (12.08,14.33):m.b(x-.135,10.27,11.11,x+.135,14.05,13.58,'nickel')
    m.b(12.28,10.47,13.1,14.14,13.97,13.49,'dark')
    if m.nii:
        # Parallel buffers and a bolted Bakelite inspection cap.
        m.b(1.23,9.27,9.18,3.62,12.11,13.74,'case',north='vent',up='shoe')
        m.meter(2.4,10.93,8.78,1.03)
        for z in (10.03,12.48):m.b(1,11.97,z,3.7,12.4,z+.44,'steel')
        m.b(2,12.24,10.27,2.64,12.98,12.6,'rubber')
    elif m.gru:
        m.can(2.6,11.9,1.68,9.05,13.62,'chrome_y',cap='cross')
        m.can(2.6,11.9,1.8,10.37,11.1,'clip',cap='dark')
        m.can(2.6,11.9,.86,13.58,14.34,'rubber')
        m.rail(2,3.2,14.14,11.9,.33,'red')
    else:
        m.spindle(.97,9.36,11,3.16,10.43,13.24,'chrome')
        m.can(2.12,12.03,1.23,10.18,13.84,'glass',cap='tube')
        m.can(2.12,12.03,.62,13.83,15.03,'brass')
        m.b(1.67,14.84,11.59,4.65,15.56,12.47,'copper')
        m.can(4.32,12.06,.57,13.79,15.38,'rubber')
        m.b(3.21,10.38,12.11,4.26,11.4,13.85,'clip',north='bolt')
    m.select('store_a')
    ball(m,13.21,11.32,12.17,.77)
    m.select('store_b')
    ball(m,13.21,13.01,12.17,.77)
    m.select('act',True)
    y=8.35
    if m.nii:
        m.rib(4.48,5.15,5.41,11.52,11.53,10.47,'case',.85)
        m.rib(4.85,5.74,10.37,11.15,10.99,11.09,'steel')
        m.b(5.69,11.41,6.38,10.31,11.86,9.61,'rubber',up='vent')
        for x in (4.67,11.33):
            m.drum(x,y,.76,4.05,9.42,'brushed','bolt')
            m.b(x-.71,9.56,5.12,x+.71,10.13,10.16,'rim')
            m.b(x-.73,6.55,5.17,x+.73,7.17,10.13,'rim')
        m.b(6.89,11.71,6.67,9.11,12.59,9.27,'steel',up='dial')
    elif m.gru:
        m.drum(8,y,3.68,5.63,9.95,'hood','rim',count=7)
        m.drum(8,y,3.38,9.93,10.46,'chrome','mesh','vent')
        m.drum(8,y,2.46,10.43,11.16,'dark','case','rotor')
        m.drum(8,y,3.82,7.08,7.72,'chrome')
        m.drum(8,11.78,.98,5.43,8.16,'rubber','lens')
        m.b(7.21,12.55,5.89,8.79,12.95,6.49,'clip')
    else:
        m.rib(5.17,5.58,5.21,10.83,11.09,10.8,'case')
        m.drum(5.11,9.16,1.24,4.47,10.19,'brass','chamber')
        m.drum(10.97,7.39,1.05,4.66,10.02,'dark','cross')
        m.b(8.37,10.44,6.52,10.56,11.99,9.71,'brass')
        m.b(6.98,11.73,6.61,9.28,12.61,9.53,'copper',up='hook')
        m.b(5.63,10.41,7.44,6.28,13.27,8.24,'steel',angle=22.5)
        m.b(4.5,13.02,7.29,6.28,13.62,8.47,'red',up='pilot')
    for x in (4.59,11.41):m.rail(x-1.11,x+1.11,y,7.89,1.4,'rubber','bolt')
    m.ring(8,y,2.4,1.04,4.19,5.93,m.pick('steel','chrome','copper'))
    m.ring(8,y,2.22,.57,3.85,4.53,'rubber')
    m.drum(8,y,1.97,4.46,5.89,'dark','hole')
    m.select('snow_cup',True)
    if m.gru:
        m.ring(8,y,2.18,.54,1.23,3.06,'hood')
        m.ring(8,y,2.23,.61,2.2,2.72,'clip')
    elif m.lab:
        for i,k in enumerate(('brass','case','copper','glass')):
            m.ring(8,y,2.48-.19*i,.64,1.02+i*.51,1.56+i*.51,k)
    else:
        m.ring(8,y,2.17,.74,1.16,3.21,'case')
        for x in (6.24,9.76):m.fasten(x,10.08,1.02,.29)
    m.ring(8,y,1.67,.43,1.15,4.59,'brushed')
    m.ring(8,y,1.51,.33,.97,2.15,'dark')
    m.select('snow_load')
    ball(m,8,y,2.79,1.22)

def pilot_stand(m):
    # The periscope used to cover the pilot's entire face, even with no target.
    # A rotating knuckle on the left corner now swings it up from the gunwale.
    if not m.gru:return
    broad=m.kind in ('ratchet','squall')
    x=13.79 if broad else 13.73
    y=11.39 if broad else 10.48
    m.select('yaw',True)
    m.remove(lambda e:abs(mid(e)[0]-x)<.68 and 5.76<mid(e)[2]<6.58
                       and e['to'][1]>y+1.6,('yaw',))
    m.b(13.45,y+.42,5.61,14.4,y+1.16,6.42,'chrome')
    m.rail(13.26,14.53,y+.94,5.91,.39,'steel','bolt')
    m.b(12.86,y-1.11,6.81,15.92,y-.56,9.12,'hood')
    m.b(13.96,y-.56,6.88,15.89,y+.012,9.01,'steel',up='shoe')
    m.b(15.21,y-.85,6.15,15.71,y+.32,6.83,'brushed')
    m.b(15.31,y-.88,8.85,15.8,y+.32,9.32,'brushed')
    m.b(15.24,y+.28,6.11,15.84,y+.6,9.37,'clip')
    m.select('yaw_rod')
    m.b(13.74,y+.86,5.72,14.1,y+2.55,6.07,'chrome_y')
    m.b(13.59,y+2.21,5.54,14.29,y+2.62,6.3,'dark')
    m.b(13.74,y+1.18,5.55,14.09,y+1.73,5.86,'clip')

def single(m):
    pilot_stand(m)
    m.select('head',True)
    # Offset, reciprocating range tubes over the fork. A second cap on the
    # Inator looks straight into the first scope. No change to the server ray.
    x=4.46;y=13.2
    m.b(4.01,11.38,4.52,5.67,12.41,5.83,'steel',north='bolt')
    m.b(4.13,11.72,9.96,5.7,12.65,11.06,'steel')
    if m.nii:
        m.rib(3.35,12.22,4.75,5.6,14.17,11.24,'hood',.36)
        m.b(3.93,14.16,6.03,5.13,14.44,10.06,'rubber',up='strip')
        m.can(4.49,8.58,.74,14.31,15.5,'dark',cap='dial')
        m.b(3.22,12.48,5.03,3.55,13.87,10.21,'case',west='label')
        m.drum(x,y,1.22,3.64,5.34,'case','chrome')
        m.drum(x,y,.75,11.12,12.38,'rubber','dial','scope')
        m.ring(x,y,1.02,.37,11.56,12.24,'steel')
    elif m.gru:
        m.drum(x,y,1.49,4.36,10.65,'hood','rim',count=7)
        m.drum(x,y,1.32,10.64,11.49,'chrome','dark','sight')
        for z in [4.87,9.44]:m.drum(x,y,1.61,z,z+.43,'chrome')
        m.drum(x,y,1.4,3.12,4.4,'chrome','dark')
        m.b(4.01,14.65,5.51,4.88,14.93,8.68,'clip')
    else:
        m.drum(x,y,1.08,3.81,10.6,'brass','chamber')
        for j in range(5):m.ring(x,y,1.12,.4,4.38+j*.91,4.69+j*.91,'clip' if j==2 else 'copper')
        m.b(3.47,13.74,9.08,4.51,15.07,10.54,'steel')
        m.b(3.12,14.56,8.56,5.38,15.45,9.16,'case')
        m.drum(4.25,15.39,.74,6.61,10.32,'brass','lens','glass')
        m.drum(4.25,15.39,.94,6.13,6.91,'copper','sight')
        m.b(4.14,15.7,7.44,4.41,16.56,7.93,'dark')
        m.b(3.87,16.45,7.29,4.68,16.77,8.31,'red')
    m.select('range_tube',True)
    m.drum(x,y,.89,2.25,4.55,'brushed','lens')
    m.ring(x,y,.97,.37,1.87,2.93,m.pick('rubber','dark','brass'))
    m.b(4.29,14.03,2.21,4.63,14.41,2.72,'clip')
    m.select('range_live')
    m.drum(x,y,.65,2.12,2.3,'rubber','on',count=3,shine=True)

def double(m):
    pilot_stand(m)
    # Left/right witness on the distributor. Feed carrier changes sides with
    # the second shot, not on every render tick.
    m.select('head',True)
    m.b(7.21,11.85,5.02,8.79,13.42,8.66,'steel',north='ribs')
    m.b(7.44,13.36,6.88,8.56,14.54,7.89,'dark')
    m.rail(7.08,8.92,14.01,7.37,.39,'chrome')
    if m.nii:
        for x in (4.11,11.89):
            m.b(x-.44,12.01,9.35,x+.44,14.1,10.41,'hood')
            m.b(x-.34,13.6,10.17,x+.34,14.78,11.69,'case',axis='x',angle=-22.5)
            m.b(x-.55,14.55,10.91,x+.55,15.04,12.13,'rim',up='ribs')
        m.b(4.15,14.18,11.24,11.85,14.84,11.83,'rubber')
        m.b(5.14,13.54,11.12,10.86,14.77,11.91,'case',north='strip')
    elif m.gru:
        m.rib(5.01,12.97,10.47,10.99,15.56,12.51,'hood',.54)
        for x in (6.14,9.86):
            m.drum(x,14.3,.99,9.61,12.62,'brushed','rotor','bolt')
        m.b(6.91,13.93,9.92,9.09,14.64,10.47,'clip',north='shoe')
        m.b(5.56,12.1,10.68,10.44,13.52,11.81,'rubber')
    else:
        for x,n in ((5.08,3),(10.92,1)):
            m.can(x,10.97,1.09,13.34,14.55,'dark',cap='brass')
            m.can(x,10.97,.65,14.41,14.84+.49*n,'tube',cap='on')
            for j in range(n):m.can(x,10.97,.88,14.65+j*.49,14.85+j*.49,'copper')
            m.b(x-.22,14.14,10.63,x+.28,14.92+.49*n,11.28,'brass')
    m.select('selector',True)
    m.drum(8,14.4,.74,6.13,7.93,'chrome','bolt')
    if m.lab:
        m.b(7.77,14.32,6.39,8.23,16.57,7.04,'steel')
        m.drum(8,16.57,.69,6.23,7.22,'red','pilot')
    else:
        m.b(6.83,14.27,6.91,9.17,14.74,7.53,'brass')
        m.b(7.73,14.77,6.57,8.27,15.31,7.46,'clip')
        m.b(7.5,15.24,6.36,8.5,15.54,7.65,'rubber')
    for s,x in enumerate((5.5,10.5)):
        m.select('port_star' if s==0 else 'starboard_star')
        # Small translucent-looking pixels are part of the strip, no world light.
        for i in range(2):
            m.b(x-.44,9.53,.39,x+.44,10.47,1.41,'light',angle=i*45,shine=True)
        m.b(x-.21,9.84,.06,x+.21,10.16,.52,'tube',shine=True)
    radiator(m)

def radiator(m):
    # Cooling vanes are hinged at the leading edge. From the front you can
    # read a hot gun even when the exhaust at the back is against a wall.
    m.select('head',True)
    z=10 if m.kind=='ratchet' else 7
    a=2.93
    m.b(a-.46,11.42,z-.16,a+.46,13.21,z+1.94,'steel',north='vent')
    m.b(a+.02,11.86,z+.2,4.53,12.21,z+1.51,'dark')
    m.rail(a-.81,a+.51,13.48,z,.46,'nickel')
    m.select('ears',True)
    for x in (a-.45,a+.1):
        m.b(x-.19,13.33,z-.11,x+.19,13.69,z+2.58,m.pick('case','chrome','brass'),down='ribs')
        m.b(x-.2,13.27,z+2.09,x+.2,13.75,z+2.44,'clip')
    m.select('heat_sink')
    for i in range(4):
        m.b(a-.47,13.13,z+i*.48+.26,a+.48,13.37,z+i*.48+.46,'copper',up='pilot',shine=True)

def wind_tunnel(m):
    # A pressure vane in the flow, a second tall mesh guard and insulated intake.
    pilot_stand(m)
    m.select('head',True)
    rim=m.pick('case','chrome','copper')
    if m.nii:
        # Recessed mouth. Do not mask the real moving blades or the two shutters.
        for x in (4.38,11.62):
            m.b(x-.47,7.37,1.49,x+.47,12.79,4.76,'case',north='ribs')
            for y in (7.5,12.56):m.fasten(x,y,1.33,.27)
        m.rib(5.8,13.61,4.52,10.15,15.09,9.08,'case',.3)
        m.b(6.31,14.98,5.08,9.69,15.29,8.52,'steel',up='mesh')
        m.b(6.61,14.1,4.12,9.39,14.77,4.67,'dark',north='strip')
    elif m.gru:
        m.ring(8,10,3.54,.56,1.38,2.1,'chrome')
        m.ring(8,10,3.44,.48,1.04,1.49,'dark',skip=(2,6))
        m.drum(8,14.2,1.24,4.5,8.78,'hood','rotor','vent')
        m.drum(8,14.2,1.07,3.93,4.53,'chrome','mesh')
        m.b(7.43,15.28,5.11,8.57,15.6,6.53,'clip')
    else:
        # Half a funnel and a bent weathercock instead of a symmetrical shroud.
        m.ring(8,10,3.65,.69,.78,1.98,'brass',skip=(5,6,7))
        m.b(10.49,12.71,5.09,11.23,16.35,5.95,'chrome_y')
        m.b(9.86,15.11,4.83,11.82,15.52,6.22,'copper')
        m.b(10.83,15.41,4.87,12.4,16.03,5.87,'clip',angle=22.5)
        m.drum(8,14.61,.91,4.35,7.28,'brass','chamber')
    for s in (-1,1):
        m.b(8+1.5*s-.23,12.96,2.47,8+1.5*s+.23,14.75,3.91,rim)
    m.rail(6.04,9.96,14.42,2.73,.31,'steel')
    m.select('vane',True)
    m.b(7.01,14.31,.24,8.99,14.61,2.81,'clip',up='shoe',down='strip')
    m.b(7.32,14.09,.06,8.68,14.74,.47,'rubber')
    radiator(m)

def rail(m):
    # Seven stages along both rails. Each new pair uses the exact server
    # level and inherits the carriage recoil, including a partial charge.
    m.select('sled',True)
    for j in range(7):
        z=7.68-1.02*j
        for sign in (-1,1):
            x=8+sign*2.52
            m.b(x-.68,11.35,z-.32,x+.68,11.98,z+.32,m.pick('hood','dark','copper'))
            m.b(x-.46,11.95,z-.19,x+.46,12.11,z+.19,'glass')
    for j in range(7):
        m.select('charge'+str(j+1))
        for a in range(j+1):
            z=7.68-1.02*a
            for sign in (-1,1):
                x=8+sign*2.52
                m.b(x-.48,12.08,z-.21,x+.48,12.23,z+.21,'tube' if a==j else 'light',shine=True)
    m.select('head',True)
    if m.nii:
        for x in (5,11):
            m.rib(x-1.08,12.6,8.13,x+1.08,14.39,11.62,'case',.38)
            m.b(x-.83,14.35,8.31,x+.83,14.67,11.31,'rubber',up='mesh')
            m.b(x-.69,13.13,7.7,x+.69,14.16,8.24,'rim',north='bolt')
        m.b(5.99,12.5,11.11,10.01,13.5,11.83,'steel',south='label')
    elif m.gru:
        m.drum(4.29,13.52,1.56,7.51,11.52,'chrome','dark','vent')
        m.drum(4.29,13.52,1.21,6.89,7.62,'hood','rotor')
        m.drum(4.29,13.52,1.67,8.26,9.11,'dark')
        m.drum(4.29,13.52,1.69,9.22,9.62,'clip')
        m.rib(5.34,13.41,8.57,8.51,14.79,11.64,'hood',.36)
    else:
        m.b(1.74,11.48,8.14,4.24,12.89,10.51,'hood',up='bolt')
        m.can(2.81,9.33,.51,12.79,16.22,'tube',cap='brass')
        for j in range(4):m.can(2.81,9.33,.88-.08*j,13.0+j*.73,13.32+j*.73,'copper')
        m.b(2.3,15.78,8.81,3.43,16.67,9.85,'brass',angle=-22.5)
        m.b(3.24,15.56,9.01,5.63,16.07,9.53,'chrome',angle=-22.5)
    # The return unit moves back with the two live bus bars. It gives the
    # operator a hand-readable cue even while looking from behind the gun.
    m.b(6.61,11.91,10.35,9.39,13.85,12.15,'steel',south='vent')
    m.select('interlock',True)
    m.b(7.48,12.33,10.86,8.52,14.22,11.6,'chrome_y')
    m.rib(6.77,13.69,10.63,9.23,14.55,11.92,m.pick('red','clip','clip'),.21)
    m.b(7.29,14.51,10.71,8.71,14.78,11.84,'dark',up='cross')
    m.select('arc')
    for i in (-1,1):
        m.b(8+1.45*i-.21,9.74,.47,8+1.45*i+.21,10.27,1.08,'tube',shine=True)
    m.b(6.37,9.84,.55,9.63,10.15,.84,'tube',angle=-22.5,shine=True)

def torch(m):
    # A valve stem with a sliding tell-tale. Spark and flame are different
    # parts. Only the server's paid discharge reveals the blue pilot flame.
    m.select('head',True)
    if m.nii:
        m.rib(3.92,12.02,6.67,6.04,14.13,10.99,'case',.37)
        m.meter(4.96,13.74,6.21,1.16)
        m.b(4.01,12.73,10.56,5.9,14.15,11.56,'rubber',south='strip')
        m.b(4.02,11.92,7.63,4.36,13.39,10.44,'copper',west='label')
    elif m.gru:
        m.drum(4.7,13.37,1.68,5.82,10.39,'hood','brushed','vent')
        m.drum(4.7,13.37,1.34,5.41,5.97,'chrome','dial')
        m.drum(4.7,13.37,1.77,6.69,7.33,'chrome')
        m.drum(4.7,13.37,1.75,9.11,9.83,'clip')
        # Fire watch. A separate seat stays on the azimuth frame.
        m.select('yaw',True)
        m.rib(12.37,10.78,6.24,15.86,11.65,9.87,'hood',.31)
        m.b(12.84,11.61,6.64,15.57,11.8,9.43,'steel',up='shoe')
        m.b(12.86,11.62,9.22,15.68,13.31,9.87,'rubber',south='vent')
        m.b(12.46,11.3,5.59,15.84,12.35,6.68,'brushed',north='shoe')
        for x in (12.91,15.15):
            m.b(x-.2,12.1,5.83,x+.2,12.99,6.32,'dark')
            m.b(x-.29,12.87,5.77,x+.29,13.2,6.4,'red')
        m.select('head',True)
    else:
        m.b(3.46,11.29,6.32,5.91,12.39,10.17,'steel',north='mesh')
        m.can(4.68,7.53,1.38,12.26,14.95,'glass',cap='fuse')
        m.can(4.68,7.53,1.49,12.48,12.81,'brass')
        m.can(4.68,7.53,1.45,14.61,14.98,'copper')
        m.b(4.32,14.76,7.34,5.19,16.19,8.06,'copper')
        m.b(4.73,15.43,7.23,6.93,16.13,8.32,'steel',angle=22.5)
        m.b(6.37,14.01,7.11,7.26,16.12,8.49,'dark')
        m.b(6.49,12.12,7.41,7.1,14.46,8.18,'copper')
    m.b(4.08,11.79,9.8,5.64,13.82,11.49,'steel',west='ribs')
    m.can(4.87,10.76,.85,13.61,14.51,'brushed',cap='hole')
    m.b(6.57,11.2,1.85,7.08,12.16,3.8,'brass')
    m.b(6.54,11.83,1.42,7.18,12.31,2.24,'dark')
    m.select('plunger',True)
    m.b(4.58,12.38,10.53,5.16,14.89,11.05,'chrome_y')
    m.can(4.87,10.76,.74,14.67,15.17,m.pick('rubber','red','clip'),cap='bolt')
    m.select('igniter')
    m.b(6.71,11.4,1.15,7.01,12.06,1.57,'light',shine=True)
    m.select('pilot')
    for i in (-1,1):
        m.b(6.72+i*.11,11.45,.31,7.03+i*.11,11.86,1.46,'tube',angle=i*22.5,axis='x',shine=True)
    m.b(6.64,11.42,.09,7.04,11.85,.86,'light',axis='x',angle=-22.5,shine=True)
