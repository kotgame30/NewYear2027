"""Visible mechanisms without altering trip lines, collision, sample flooring or access."""
from atelier17 import *

def noose(m):
    m.clean().strip('act')
    m.top(.26,.06,1.26,15.74,.48,14.74,'foot',.74)
    m.b(3.55,.47,3.54,12.45,.61,12.45,'rubber',up='mesh')
    m.b(5.72,.38,1.22,10.28,1.21,2.77,'hood',up='label')
    m.b(6.09,.29,1.19,9.91,1.21,1.7,'rubber')
    m.b(5.31,.45,13.07,10.69,1.33,14.82,'hood',south='ribs',up='strip')
    for s in (-1,1):
        x=8+s*5.56
        if m.nii:
            m.top(x-1.6,.38,2.34,x+1.6,1.19,13.66,'case',.4)
            for z in (2.92,12.18):
                m.b(x-1.28,1.16,z,x+1.28,1.52,z+1.01,'steel',up='ribs')
            for z in (4.72,11.02):
                m.can(x,z,.64,1.16,1.53,'rim',cap='bolt')
        elif m.gru:
            m.top(x-1.84,.39,3.12,x+1.84,1.29,12.88,'hood',1.04)
            for z in (4.83,11.17):
                m.can(x,z,1.55,1.18,1.55,'brushed',cap='dark')
                m.can(x,z,1.08,1.53,1.78,'chrome',cap='hook')
                m.b(x-.44,1.69,z-.39,x+.44,1.96,z+.39,'clip')
        else:
            m.b(x-1.16,.41,3.44,x+1.16,1.14,12.56,'hood',up='trace')
            for z in (5,11):
                m.b(x-1.5,.87,z-.63,x+1.56,1.28,z+.63,'copper')
                for i in range(3):m.b(x-1.34+.87*i,1.2,z-.81,x-1+.87*i,1.55,z+.81,'brass')
            if s==-1:m.can(x,3.11,.96,.34,1.81,'clip',cap='pilot')
            else:m.can(x,12.8,1.03,.41,1.47,'brass',cap='dial')
        m.can(x,8,1.56,1.11,1.48,'rubber',cap='hole')
        m.can(x,8,.95,1.4,1.79,'copper',cap='brass')
        m.b(x-.41,1.22,7.58,x+.41,1.99,8.42,'steel',up='bolt')
    for z in (2.26,13.74):
        for x in (4.79,11.21):
            m.b(x-.97,.45,z-.38,x+.97,1.13,z+.38,'steel',up='bolt')
    m.select('clutch',True)
    m.can(8,8,1.37,1.71,2.13,m.pick('case','chrome','copper'),cap='rotor')
    m.b(7.78,2.12,6.99,8.22,2.32,7.69,'clip')
    m.b(7.61,2.06,7.61,8.39,2.34,8.39,'dark',up='cross')
    m.icons.remove('clutch')
    for dx in (-5.56,5.56):m.sample('clutch',delta=(dx,0,0))
    m.select('act',True)
    # A loop drawn down around the centre of the pressure plate.
    rope=m.pick('pale','brass','clip')
    for j in (0,45):
        for s in (-1,1):
            m.b(6.06,1.54+j*.0006,8+s*4.34-.18,9.94,1.87+j*.0006,8+s*4.34+.18,
                rope,angle=j,axis='y',pivot=(8,1.7,8))
            m.b(8+s*4.34-.18,1.56,6.06,8+s*4.34+.18,1.89,9.94,
                rope,angle=j,axis='y',pivot=(8,1.7,8))
    m.b(7.22,1.47,12.03,8.78,2,12.71,'brushed',up='cross')
    # One component for both running ends. The renderer pins each
    # to the capstan and rotates the far end to the true arc of the loop.
    m.select('line')
    m.b(0,-.128,7.85,1,.128,8.15,rope)
    m.select('kit')
    for x in (2.45,12.33):m.b(x,1.59,7.85,x+1.22,1.85,8.15,rope)

def floor(m):
    # A full-height wood sample is drawn above both leaves on the client.
    # B16 accidentally placed the RH brake on the left side. Keep all steel
    # inside its own half, including the last degree of rotation in the slot.
    m.strip('west','east')
    m.orig('kit')['elements']=[]
    m.sample('body','safe')
    for s,k in ((1,'west'),(-1,'east')):
        m.select(k,True)
        def slat(x,X,z,Z,y,Y,mat,**kw):
            x,X=(x,X) if s==1 else (16-X,16-x)
            m.b(x,y,z,X,Y,Z,mat,**kw)
        rail=m.pick('case','hood','case')
        slat(.893,7.92,.025,15.975,15.49,15.911,'rubber',up='dark',down='brushed')
        slat(7.54,7.91,.042,15.958,15.09,15.54,'rubber',down='shoe')
        slat(.48,1.53,.28,15.72,15.15,15.65,'steel',down='ribs')
        for z in (.38,12.69):
            slat(1.47,7.58,z,z+2.92,15.12,15.54,rail,down='vent')
            for x in (1.69,6.51):
                slat(x,x+.86,z+.92,z+1.91,14.98,15.18,'rim',down='bolt')
        for z in (4.11,10.81):
            slat(.65,3.98,z,z+1.09,15.09,15.56,rail,down='bolt')
            slat(.293,1.22,z+.28,z+.85,14.98,15.69,'nickel',down='latch')
        slat(1.45,7.19,3.8,12.16,15.27,15.53,'hood',down='mesh')
        if m.nii:
            slat(2.07,2.77,4.59,11.38,15.02,15.43,'chrome_y')
            for z in (5.2,9.79):slat(1.92,2.99,z,z+.91,14.98,15.24,'dark',down='bolt')
            slat(3.21,6.45,4.74,11.17,15.18,15.31,'case',down='@drop_floor')
        elif m.gru:
            for x in (2.31,5.63):slat(x,x+.71,4.51,11.51,15.08,15.4,'chrome')
            slat(3.04,5.61,4.59,11.41,15.11,15.34,'hood',down='shoe')
            for z in (4.94,8.52):
                slat(3.16,5.47,z,z+2.5,14.94,15.19,'chrome',down='rotor')
        else:
            for j in range(5):slat(1.72,3.73,5.4+j,5.76+j,15.03,15.32,'brass')
            slat(3.86,6.62,5.04,10.88,15.13,15.39,'paper',down='@drop_floor')
            slat(2.46,2.94,5.1,10.63,14.96,15.13,'copper')
        # A flush release handle under each leaf, visible from the pit.
        slat(6.7,7.44,6.06,9.94,14.94,15.4,m.pick('red','clip','clip'))
        for z in (5.89,9.52):slat(6.58,7.53,z,z+.65,14.99,15.43,'steel',down='bolt')

def teeth(m):
    # Alternating hinge pins. A toothed strip used to grow upwards like rubber.
    # Both banks now fit face down inside the original one-pixel sill.
    m.strip('row')
    m.orig('kit')['elements']=[]
    m.sample('body','safe')
    for j in range(7):
        x=2.59+1.86*j
        back=j%2==1
        z=10.72 if back else 5.28
        s=-1 if back else 1
        m.select('body',True)
        m.rail(x-.78,x+.78,.77,z,.21,'steel')
        m.select('counter' if back else 'row')
        def barb(a,b,w,y,Y,mat,**kw):
            u,v=sorted((z+s*a,z+s*b))
            m.b(x-w,y,u,x+w,Y,v,mat,**kw)
        if m.nii:
            barb(-.1,2.05,.64,.676,.901,'hood',up='ribs')
            barb(1.86,4.09,.51,.681,.88,'steel',up='chrome')
            barb(3.79,4.91,.34,.69,.848,'nickel')
            barb(4.72,5.41,.16,.71,.829,'chrome_y')
            barb(.36,1.18,.41,.884,.951,'case',up='bolt')
        elif m.gru:
            barb(-.14,1.84,.61,.671,.911,'chrome',up='shoe')
            barb(1.58,3.02,.58,.68,.899,'hood')
            barb(2.91,4.49,.47,.692,.89,'brushed')
            barb(4.29,5.16,.33,.7,.872,'clip')
            barb(5.03,5.37,.19,.71,.86,'steel')
            barb(1.86,2.74,.44,.88,.966,'rubber',up='cross')
        else:
            barb(.04,1.36,.63,.684,.904,'brass',up='rotor')
            barb(1.23,4.71,.31,.681,.846,'copper')
            for k in range(3):barb(1.36+k*.85,1.67+k*.85,.6-k*.056,.693,.921,'clip' if k==1 else 'brass')
            barb(4.16,4.92,.448,.693,.914,'dark')
            barb(4.81,5.45,.19,.714,.887,'tube')
    # A half lift lets the inventory silhouette show the two rows.
    for key,z,angle in [('row',5.28,-45),('counter',10.72,45)]:
        for e in m.new[key]:
            q=deepcopy(e)
            q['rotation']=dict(angle=angle,axis='x',origin=[8,.77,z])
            m.new['kit'].append(q)

def shove(m):
    # The existing rear casting and input switch are retained. The head no
    # longer stretches the end caps of two pistons by a factor of fifteen.
    m.strip('head','piston')
    m.orig('kit')['elements']=[]
    m.sample('body','safe','collar')
    if m.lab:m.sample('needle')
    for key,r,tip,sleeve in (('piston',1.22,3.32,'steel'),('middle',.96,2.98,'brushed'),('tip',.71,2.57,'chrome')):
        m.select(key,True)
        for x in (4.39,11.61):
            m.drum(x,7.8,r,tip,tip+6.11,sleeve,'bolt','dark')
            m.drum(x,7.8,r+.13,tip-.21,tip+.14,'rubber','brass' if m.lab else 'rim')
            if key=='tip':m.drum(x,7.8,1.22,2.17,2.66,'rim','bolt')
    m.select('head',True)
    if m.nii:
        # Press ram, replaceable tread pads and enamel dust cap.
        m.rib(1.46,2.39,1.37,14.54,13.32,2.56,'hood',.71)
        m.rib(1.75,2.59,.77,14.25,13.1,1.62,'case',.61)
        for x in (2.32,8.39):
            m.rib(x,3.82,.31,x+5.29,11.81,1.06,'rubber',.64)
            for i in range(4):m.b(x+.38,4.43+1.87*i,.064,x+4.91,5.51+1.87*i,.39,'foot',north='ribs')
        for y in (2.58,11.98):m.b(2.73,y,.41,13.27,y+.99,1.36,'steel',north='shoe')
        for x in (2.22,13.78):
            for y in (3.31,12.25):m.fasten(x,y,.23,.47)
        m.b(7.86,3.6,.68,8.14,12.08,.97,'steel')
    elif m.gru:
        m.b(1.55,3.67,1.24,14.45,12.03,2.5,'hood',south='vent')
        m.drum(8,7.81,5.49,.86,2.57,'chrome','dark','rotor',count=9)
        m.drum(8,7.81,4.69,.55,.91,'hood','clip',count=9)
        # Two chunky boot soles stamped into the pad. Their studs actually
        # stick out, and there is a gap under each instep.
        for sign in (-1,1):
            x=8+sign*2.08
            m.rib(x-1.42,4.35,.265,x+1.42,10.96,.79,'rubber',.59)
            m.rib(x-1.13,4.81,.08,x+1.13,6.52,.41,'steel',.29)
            for i in range(3):m.b(x-1.01,7.54+i*1.03,.04,x+1.01,8.11+i*1.03,.43,'hood',north='ribs')
            for y in (4.72,10.88):m.fasten(8+sign*5.45,y,.99,.42)
        m.b(7.47,11.49,.11,8.53,12.16,.65,'rubber',north='cross')
    else:
        # A boxing glove, enormous cuff and one hopelessly small patch.
        m.rib(1.61,2.53,1.33,14.39,13.21,2.57,'hood',.97)
        m.rib(2.49,3.82,.71,12.83,12.94,1.92,'red',1.12)
        for j in range(4):
            x=2.78+j*2.42
            high=(11.65,13.26,13.08,11.93)[j]
            m.rib(x,7.4,.15,x+2.32,high,1.11,'red',.47)
            m.b(x+.49,high-.91,.085,x+1.66,high-.55,.24,'pale')
            m.b(x+.08,7.63,.105,x+2.24,8.04,.38,'clip')
        m.rib(2.9,5.44,.36,11.93,7.7,.95,'red',.5)
        m.rib(10.49,5.36,.06,14.49,9.74,1.17,'red',.63)
        m.b(11.37,6.38,-.068,13.15,7.33,.16,'pale',north='shoe',angle=-22.5)
        m.b(2.48,2.54,.39,12.44,5.46,1.49,'case',north='ribs')
        m.ticket(4.01,2.79,.22,10.19,5.28,.51)
    for x in (4.39,11.61):
        m.drum(x,7.8,1.51,2.26,2.62,'dark','brushed','port')
    # Moving lateral guides are visible behind the pressing pad.
    m.select('collar')
    for x in (2.42,13.58):
        m.b(x-.45,3.56,6.63,x+.45,12.23,9.23,'brushed')
        for y in (4.41,7.87,11.33):
            m.b(x-.66,y-.38,6.54,x+.66,y+.38,8.53,m.pick('rubber','clip','copper'),north='bolt')

def paint(m):
    # The side strip is useful only before installation in a wall.
    # A second calibrated capillary shares the nozzle's pigment and level.
    m.b(13.71,3.18,.75,15.51,12.55,2.38,'steel',north='dark')
    m.b(14.03,3.36,.71,15.24,12.27,.89,'glass',north='hole')
    for x in (13.81,15.34):m.b(x-.156,3.34,.13,x+.156,12.37,.91,'chrome_y')
    for y in (2.79,12.14):m.b(13.38,y,.15,15.8,y+.81,1.9,m.pick('case','hood','brass'),north='latch')
    for j in range(9):
        y=3.56+j*1.07
        m.b(13.87,y-.08,.09,14.61 if j%4 else 14.92,y+.08,.43,'pale' if j%4 else 'light')
    m.select('pigment')
    m.b(14.12,3.56,.31,15.12,12.12,.8,'tube')
    sheet=m.orig('pigment')
    key=next(iter(sheet['elements'][0]['faces'].values()))['texture']
    for v in m.new['pigment'][0]['faces'].values():v.update(texture=key,uv=[0,0,10,16])
    m.select('body',True)
    # A mechanical trip flag is visible on the front even when the piston
    # fires away from the observer.
    m.b(1.02,3.18,.88,2.28,12.32,2.38,'hood',north='ribs')
    for y in (3.17,11.86):m.b(.91,y,.36,2.37,y+.52,1.49,'rim',north='bolt')
    m.b(1.38,3.66,.57,1.92,12.19,1.1,'chrome_y')
    m.select('witness',True)
    m.b(1.04,3.51,.19,2.29,4.41,1.22,'rubber',north='shoe')
    m.b(.83,3.72,.035,1.29,4.23,.56,'clip')
    m.select('body',True)
    if m.nii:
        # Keep the original numbered plate. Put it behind a clamp with a
        # lead seal on the strap and a stamped pressure test strip.
        m.b(6.12,6.21,1.54,13.47,6.82,2.01,'steel')
        m.b(6.19,13.97,1.53,13.57,14.55,2.07,'case')
        for x in (6.51,13.01):
            m.fasten(x,14.19,1.36,.23)
            m.b(x-.25,9.12,1.34,x+.25,11.36,2.14,'chrome_y')
        m.b(6.3,9.12,.93,6.57,10.36,1.58,'wire')
        m.fasten(6.54,8.94,.76,.35,'nickel','cross')
        m.ticket(7.21,5.01,1.33,12.89,6.64,1.74)
    elif m.gru:
        # Twin blinkers. The upper eyelids close just ahead of a paint jet,
        # then slide back into the brow. No paper-thin decal over the optics.
        for x in (5.64,10.33):
            m.ring(x,10.73,2.09,.47,.12,.46,'chrome')
            m.b(x-1.6,13.03,.27,x+1.6,13.64,.94,'rubber',north='ribs')
        m.b(3.41,13.48,.61,12.63,13.86,1.39,'chrome')
        m.select('blinkers')
        for x in (5.64,10.33):
            m.rib(x-1.78,9.11,-.022,x+1.78,12.39,.18,'hood',.57)
            m.b(x-1.23,9.32,-.13,x+1.23,9.61,.12,'clip')
    else:
        m.b(5.41,7.53,1.27,6.91,13.56,2.69,'glass')
        for j in range(4):m.b(5.22,8.11+j*1.11,1.13,7.15,8.53+j*1.11,2.66,'brass')
        m.ticket(8.13,5.29,1.54,13.51,7.88,2.16)
        m.b(5.68,13.13,.91,6.69,14.91,1.96,'copper')
        m.b(4.54,14.58,.65,6.94,15.36,2.16,'clip')
    m.select('jet',True)
    for x in (6.68,9.32):
        m.drum(x,3.04,.42,.49,1.63,'steel','hole',count=3)
    m.ring(8,3,1.08,.32,.13,.61,m.pick('chrome','clip','brass'))
    m.select('body',True)
    m.b(10.03,2.51,1.03,13.62,3.61,1.97,'dark',north='ribs')
    m.b(11.62,3.53,1.16,12.52,4.92,1.96,'copper')
    m.b(12.03,4.21,.93,13.98,5.01,1.52,'brass')

def gate(m):
    # Four uninterrupted clearances between rods. Side racks turn the drums
    # as the shoe travels. Nothing filled-in between the bars cheats arrows.
    roller=m.pick('case','hood','brass')
    for x in (.73,15.27):
        for a,b in ((1.83,13.85),(15.68,16.91),(23.15,29.3)):
            m.b(x-.48,a,4.83,x+.48,b,5.37,'dark',north='ribs')
            m.b(x-.21,a,4.62,x+.21,b,5.05,roller)
        for y in (2.63,6.3,10.05,13.92,23.88,27.54):
            m.b(x-.58,y,4.39,x+.58,y+.49,5.34,'rim',north='bolt')
    # Interleaved anti-runback dogs. The eight notches on the indicator
    # correspond to holding the real release from either side.
    m.b(2.42,29.5,3.19,5.77,31.8,4.67,'dark')
    m.drum(4.16,30.68,1.29,2.86,3.89,'brushed','hole')
    if not m.lab:
        m.b(10.46,29.6,3.19,13.83,31.92,4.43,'foot',north='strip')
        m.drum(12.04,30.68,1.25,2.84,3.69,'brushed','hole')
    if m.nii:
        m.b(1.69,28.92,3.78,14.41,29.56,4.92,'hood',north='shoe')
        for x in (1,14.04):
            m.b(x-.66,29.39,3.66,x+.62,31.7,5.24,'case',north='vent')
        m.ticket(5.41,29.58,12.65,10.59,31.84,13.02,'south')
    elif m.gru:
        for x in (2.31,13.91):
            m.rail(x-.86,x+.86,30.59,5.17,1.31,'hood','rotor')
            m.b(x-.32,29.39,3.29,x+.32,31.68,4.46,'clip')
        m.b(5.53,29.07,3.79,10.53,29.61,4.69,'rubber',north='ribs')
    else:
        m.b(5.54,29.71,2.96,6.2,31.49,4.41,'clip')
        m.b(1.74,29.8,2.83,2.81,31.18,4.09,'copper',north='bolt')
        m.ticket(5.22,29.69,12.92,10.78,31.89,13.35,'south')
    m.select('winch',True)
    m.clutch(4.16,30.68,1.21,1.19,key=roller)
    m.b(3.95,31.03,1.16,4.37,31.62,1.45,'clip')
    m.drum(4.16,30.68,.52,1.61,3.02,'brass','bolt')
    m.select('brace',True)
    for x in (2.24,13.76):
        m.b(x-.46,9.33,6.4,x+.46,11.28,9.6,'steel',north='bolt',south='bolt')
    m.b(4.44,9.8,6.51,11.56,10.68,9.56,'hood',north='strip',south='strip')
    m.select('pull',True)
    # Front and rear grips are carried by the mid-span brace.
    for z in (5.88,9.49):
        m.b(6.18,9.77,z,9.82,10.66,z+.64,m.pick('red','clip','brass'),north='shoe',south='shoe')
        for x in (5.98,10.02):
            m.b(x-.31,9.72,z-.05,x+.31,10.74,z+.68,'steel',north='bolt',south='bolt')
    m.select('bottom',True)
    for x in (1.84,14.16):
        m.b(x-.51,.51,6.16,x+.51,1.53,9.84,'dark',north='bolt',south='bolt')
    # The model in hand has the gate down. There is only one item model.
    if not m.lab:m.sample('winch',delta=(7.88,0,0))
