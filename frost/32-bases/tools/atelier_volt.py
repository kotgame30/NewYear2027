"""Electrical shop. A cast skid, a two-pod compressor and a home-built oscillator."""
from atelier17 import *
import atelier_twin as second_stage

def engine(m):
    turbo=m.kind=='turbo'
    if m.nii:induction(m,turbo)
    elif m.gru:compressor(m,turbo)
    else:oscillator(m,turbo)
    # Replace the square decal over the real rear FE connection with a
    # ferrule, cable boot and keyed face. The datum remains (24,8,16).
    m.select()
    m.remove(lambda e:shape(e)[2]>=13 and 23<mid(e)[0]<25 and 7<mid(e)[1]<9 and dims(e)[0]>5.94)
    m.drum(24,8,3.54,12.41,15.17,'steel',None,'rim',7)
    m.drum(24,8,2.77,14.95,15.65,'rubber',None,m.pick('case','chrome','copper'))
    m.b(21.79,5.79,15.52,26.21,10.21,16,'dark',south='port')
    # Side export socket. Only the small collar touches the next block.
    m.remove(lambda e:e['to'][0]>=31.84 and e['from'][0]>=29 and dims(e)[1]>5.4)
    m.rail(28.64,31.28,8,8,3.54,m.pick('case','hood','steel'),'brushed')
    m.rail(30.97,31.74,8,8,2.95,'rubber','brass' if m.lab else 'chrome')
    m.b(31.67,5.87,5.87,32,10.13,10.13,'dark',east='port')
    # The FD-9 lamp near the regulator does not run off the arming
    # switch. Each filament follows a different speed threshold.
    for j in range(3):
        m.select('body',True)
        x,y,z=m.pick((21.55+1.6*j,4.55,.62),(6.1+1.88*j,11.72,1.58),(27.2+1.32*j,4.46,1.43))
        m.plate(x,y,z,1.04,1.04,1.03,'steel','off')
        m.select('pilot_rpm'+str(j))
        m.plate(x,y,z-.037,.96,.96,.058,'dark',('pilot','led','on')[j])
    # A galvanometer is attached to the shaft regulator on the *back*.
    # It can be inspected without the feed hatch obscuring the windings.
    m.select('body',True)
    if m.gru:
        m.b(11.02,6.17,13.01,17.92,12.16,15.51,'hood',south='blackline')
        m.b(11.92,6.51,15.38,17.21,11.82,15.76,'chrome',south='scale')
    elif m.lab:
        m.b(13.71,4.17,13.62,19.65,10.29,15.46,'brass')
        m.b(14.03,4.51,15.34,19.32,9.81,15.76,'dark',south='scale')
    else:
        m.b(11.59,4.27,13.21,17.65,10.46,15.44,'hood')
        m.b(11.96,4.74,15.38,17.25,10.04,15.76,'dark',south='scale')
    m.select('tach',True)
    x,y=m.pick((14.61,5.92),(14.565,7.69),(16.675,5.69))
    m.b(x-.087,y-.22,15.79,x+.087,y+2.67,15.875,'red')
    m.b(x-.24,y-.24,15.76,x+.24,y+.24,15.94,'dark',south='bolt')
    if turbo:second_stage.build(m)

def induction(m,turbo):
    # The right-hand casting is a real armature. No box behind the wheel.
    def cast(e):
        x,y,z,X,Y,Z=shape(e);a,b,c=mid(e)
        if X<16.45 and x>=.96 and y>=3.28 and z>=4.28 and Z>6 and a<14:
            return not ('fifteen' in str(e['faces']) and Y>=12)
        return X<12.5 and z>=11.5 and y>3
    m.remove(cast)
    m.remove(lambda e:e['to'][0]<=12.42 and e['from'][1]>3.23 and e['to'][2]<5.56)
    c='case' if not turbo else 'hood'
    # Saddles, shock absorbers and paired lifting holes.
    for z in (5.11,10.11):
        m.b(2.48,3.15,z,11.66,4.29,z+1.65,'steel')
        for x in (2.82,9.28):
            m.b(x,4.12,z+.14,x+1.86,6.4,z+1.46,c,angle=22.5 if x<4 else -22.5)
            m.b(x-.14,4.07,z+.21,x+.62,4.72,z+1.31,'nickel',up='bolt')
    m.drum(7,8.58,4.18,4.46,12.83,c,'vent','mesh',7)
    # A short dynamo has separate brushes under Bakelite caps.
    # The long turbo unit is water jacketed and has close cooling rings.
    for z in ([5.1,10.87] if not turbo else [5,6.3,7.6,8.9,10.2,11.5]):
        m.drum(7,8.58,4.41,z,z+(.41 if turbo else .93),'brushed' if not turbo else 'steel',count=7)
    if turbo:
        m.rail(9.47,15.19,7.33,10.38,.76,'copper')
        m.rail(9.47,15.22,5.64,10.47,.73,'copper')
        m.b(2.05,6.67,4.84,2.68,10.85,11.81,'case',west='vent')
        m.b(11.07,5.84,5.12,14.15,10.93,11.09,'case',up='vent')
    else:
        m.rib(2.33,6.93,6.92,4.1,10.12,10.75,'dark')
        m.b(1.62,7.65,7.26,2.45,9.56,10.25,'rubber',west='fuse')
        m.b(9.73,6.06,5.56,13.68,10.97,11.63,'hood',north='ribs')
    m.drum(7,8.58,3.67,12.4,13.87,'steel',None,'mesh',7)
    m.drum(7,8.58,3.28,13.82,14.15,'dark',None,'mesh',5)
    m.drum(7,8.58,1.08,14.57,15.37,'hood',None,'bolt')
    m.b(6.76,4.93,14.12,7.24,12.23,14.83,c)
    m.b(3.43,8.23,14.11,10.59,8.93,14.79,c)
    m.select('exhaust',True)
    for a in (-45,45):
        m.b(6.54,5.64,14.16,7.46,11.52,14.43,'brushed',angle=a)
    m.select('body',True)
    # Junction box and dated maintenance plate on the exposed outer side.
    m.b(11,3.37,8.33,15.73,12.13,13.83,c,up='ribs')
    m.b(11.71,8.37,4.01,15.97,11.31,9.14,'steel',north='vent')
    m.b(10.21,11.44,6.54,14.2,12.14,10.4,'hood')
    m.b(28.84,4.12,3.06,30.96,12.11,13.97,c)
    m.b(30.42,11.26,3.57,31.42,12.36,12.81,'nickel',east='ribs')
    m.b(18.91,3.41,13.07,29.03,4.94,15.46,'steel',south='ribs')
    m.ticket(20.13,13.81,4.03,28.19,13.98,7.99,'up')
    m.b(20.04,13.11,4.01,28.21,13.87,8,'case')
    # Real fabric-sheathed wires and the high voltage feed to the alternator.
    m.rail(9.2,13.42,6.88,12.18,.52,'wire')
    m.rail(8.47,14.52,6.21,11.65,.44,'clip')
    for x in (2.92,10.14):
        m.b(x,11.37,6.71,x+.91,13.01,8.35,'brushed')
    # The old rectangular cage hid all but the hub. A massive
    # horseshoe guard replaces it with a clearance for the conrod.
    m.drum(7,8.58,4.33,3.68,5.16,'dark','mesh',count=7)
    m.ring(7,8.58,4.37,.78,.85,4.96,c,skip=(0,))
    m.ring(7,8.58,4.38,.29,.62,1.1,'brushed',skip=(0,))
    for x,y in ((3.91,5.48),(3.91,11.67),(7,4.21),(7,12.95),(10.1,5.49),(10.1,11.67)):
        m.fasten(x,y,.41,.42,'steel')
    m.b(2.02,4.97,1.13,2.92,12.18,4.57,c,north='tape')
    m.b(4.21,3.19,2.61,9.79,4.57,5.31,'hood')
    # Kettle-shaped enamel inspection cap on the tank.
    m.can(25.22,11.34,2.71,12.25,14.32,'hood',cap='brushed',steps=7)
    m.can(25.22,11.34,2.22,14.24,15.14,c,cap='label')
    m.rail(23.64,26.8,15.36,11.44,.32,'rubber')
    for x in (23.81,26.32):m.b(x,14.93,11.18,x+.35,15.43,11.71,'steel')
    # Slip ring on the exposed flywheel.
    m.select('rotor',True)
    m.drum(7,8.58,1.12,.84,1.41,'steel','bolt')
    m.plate(7,11.42,.97,.74,.92,.54,'white')
    m.select('piston',True)
    m.b(15.17,7.88,1.42,16.58,9.19,1.85,'brass',north='latch')

def compressor(m,turbo):
    # Break the old straight beam into two pressure pods and an open,
    # sprung driver's bucket. Preserve all original moving hardpoints.
    def square(e):
        x,y,z,X,Y,Z=shape(e);a,b,c=mid(e)
        if x>28.12 and Y>5 and y>3.1:return True
        if 16.8<x<22 and y>=3.37 and c<2.6 and X-x>3.5 and z<1.17:return True
        if x>16.13 and y>12.51 and Y>13.56:return True
        if 'fifteen' in str(e['faces']):return False
        if z>13 and X<=18 and x>10:return True
        if x>16 and y>=3.37 and z>2 and Z>5 and X<29.32:return True
        if y>=3.6 and z>=3.6 and X<4.3:return True
        if x>=3.2 and X<=11.82 and z>3 and Z>9:return True
        return y>=12.76 and x>=11 and X<18.1 or y>4 and z>6 and x>11 and X<17.82
    m.remove(square)
    # Right pod, a curved shell around the sliding coal drawer.
    m.drum(7.98,8.07,5.36,3.06,12.78,'hood',count=9)
    m.drum(7.98,8.07,5.12,3,4.52,'brushed','case',count=9)
    m.drum(7.98,8.07,4.96,12.08,13.96,'steel',None,'rim',9)
    m.drum(7.98,8.07,3.87,13.77,14.74,'rubber',None,'mesh',7)
    for z in ([5.84,10.36] if not turbo else [4.67,6.53,8.39,10.25]):
        m.drum(7.98,8.07,5.65,z,z+.64,'chrome' if not turbo else 'case',count=9)
    m.b(4.6,10.52,2.52,11.24,12.57,5.96,'case',north='brushed')
    # Collared duct and a port over an inspection window.
    m.rail(.94,4.75,8.31,8.84,3.09,'steel','lens')
    m.rail(.45,1.58,8.31,8.84,2.86,'chrome','label')
    m.b(.17,7.44,6.87,1.03,9.21,7.42,'clip')
    m.can(8.15,8.4,2.35,12.14,13.46,'steel',cap='mesh')
    m.can(8.15,12.61,2.58,11.63,13.57,'rubber',cap='mesh')
    # Armoured compressor on the other side. Its crosshead and starter
    # are kept in the same plane; wheel, pulley and rods turn together.
    r=5.62 if turbo else 5.09
    m.drum(21.53,8.45,r,3.09,12.84,'case','dark','ribs',9)
    m.drum(21.53,8.45,r+.42,2.17,4.87,'chrome','brushed',count=9)
    for z in (5.82,10.11):
        m.drum(21.53,8.45,r+.28,z,z+.79,'steel','brushed','hood',9)
    m.drum(21.53,8.45,r-.49,12.36,13.41,'hood',None,'mesh',7)
    for a in range(0,360,45):
        x=21.53+r*.957*cos(radians(a));y=8.45+r*.957*sin(radians(a))
        m.fasten(x,y,1.97,.28,'nickel')
    m.drum(27.98,8.46,3.87,2.54,12.77,'hood','brushed',count=7)
    m.rib(26.77,9.18,2.39,30.09,13.18,8.18,'steel')
    m.b(27.29,3.58,4.3,30.49,6.43,11.62,'case',north='vent')
    m.drum(21.53,8.45,4.22,1.41,3.15,'dark','mesh',count=7)
    m.ring(21.53,8.45,4.37,.94,.87,3.13,'rubber',skip=(0,))
    m.ring(21.53,8.45,4.43,.68,.67,1.13,'chrome',skip=(0,))
    for j in (1,3,5,7):
        a=radians(j*45)
        m.fasten(21.53+4.43*cos(a),8.45+4.43*sin(a),.48,.43,'hood')
    m.ring(8.82,7.44,2.84,.89,1.14,3.23,'brushed')
    m.b(5.43,10.41,2.02,11.94,12.65,4.04,'hood')
    # Air-sprung cockpit, black crash beam and reflective brows.
    m.rib(11.02,4.75,6.23,17.92,12.77,13.54,'dark',1.18)
    m.can(14.5,6.52,2.84,4.23,6.89,'brushed',cap='dark')
    m.rail(11.28,17.81,6.88,1.96,.435,'chrome')
    for s,x in enumerate((11.66,17.26)):
        m.b(x-.37,5.56,1.78,x+.37,12.49,2.53,'chrome')
        m.b(x-.48,6.13,1.58,x+.48,7.52,2.72,'clip',north='bolt')
        m.b(x-.39,10.65,1.54,x+.39,14.11,2.66,'brushed',angle=(22.5,-22.5)[s])
        m.b(x-.46,11.98,2.13,x+.46,13.11,7.72,'rubber')
    m.top(10.98,13.43,1.41,18.02,14.46,10.75,'hood',.97)
    m.top(11.81,14.45,2.26,17.2,15.11,9.71,'chrome',.79)
    m.b(12.37,14.95,3.36,16.58,15.48,8.72,'steel',up='label')
    m.plate(14.5,13.93,1.24,4.73,.54,.39,'clip')
    if not turbo:
        m.drum(21.91,13.51,2.12,3.73,11.16,'hood','vent','mesh')
        m.drum(21.91,13.51,2.29,3.51,4.26,'chrome','label')
        m.b(18.86,12.24,5.24,25.19,13.95,10.9,'hood',up='vent')
        m.rail(18.11,25.51,13.67,10.08,.61,'chrome')
        for x in (18.45,24.42):m.b(x,11.69,9.7,x+.64,13.43,10.56,'steel')
    m.ticket(4.48,5.68,15.32,11.87,9.51,15.57,'south')
    m.b(4.26,5.37,13.68,12.01,9.78,15.35,'hood')
    # Spin the little compressor wheel inside its duct, not the guard.
    m.select('exhaust',True)
    m.drum(8.15,8.31,1.87,14.76,14.94,'steel',None,'rotor',5)
    m.select('rotor',True)
    m.drum(21.53,8.45,1.11,-.11,.43,'dark','bolt')
    if turbo:
        m.b(21.18,10.64,.15,21.88,11.28,.57,'clip')
    else:m.b(20.96,11.06,.02,22.09,12.26,.23,'clip')
    m.select('flap',True)
    m.b(7.76,6.97,.42,9.92,7.97,.65,'steel',north='bolt')

def oscillator(m,turbo):
    # The upper tubes, hand-painted needles, false stop mushroom and real
    # feed stay; discard the slab under them. Two unequal V frames support
    # the alternator, so daylight is visible through the broken silhouette.
    def slab(e):
        x,y,z,X,Y,Z=shape(e)
        if 'fifteen' in str(e['faces']):return False
        return (y>=2.7 and X>26 and x>=10 and z>3.1 and Y<=11.04 and X-x>12 or
                x<4.2 and y>4 and z>3 and X-x>7 and Z>13 and Y-y>1.3 or
                x>23.8 and z>=13 and y>4 and Y-y>3)
    m.remove(slab)
    m.remove(lambda e: (e['from'][2]>13.23 and e['to'][0]<13 and e['to'][1]>4.21) or
             (e['from'][2]>14.95 and mid(e)[0]<18 and e['to'][1]<11.4))
    m.rib(2.42,3.98,5.17,11.67,13.43,13.84,'hood',.96)
    m.b(10.47,3.06,5.67,15.72,12.41,12.82,'case',up='ribs')
    m.b(3.77,12.73,5.56,12.14,14.61,12.84,'dark',up='vent')
    m.b(2.09,4.35,4.62,5.87,12.64,14.37,'brushed',west='ribs')
    # A home-wound magnetic bottle tied on with doubled copper wire.
    m.can(2.51,10.38,1.96,4.67,13.49,'glass',cap='copper')
    for j in range(7):
        y=5.21+j*1.14
        m.can(2.51,10.38,2.24,y,y+.46,'brass' if j in (0,6) else 'copper',cap='copper',steps=3)
    m.b(.63,8.28,7.18,1.46,12.58,9.12,'wire',angle=22.5)
    # Freestanding crankcase and induction rack.
    m.b(11.71,2.87,3.86,30.52,3.96,13.79,'steel',up='ribs')
    m.b(14.55,9.47,3.85,30.01,10.46,13.58,'brass',down='copper')
    for x in (16.15,27):
        for z in (4.72,11.63):
            m.b(x,3.4,z,x+1.21,10.14,z+1.36,'hood',angle=-22.5 if x>20 else 22.5)
            m.b(x-.7,3.51,z-.21,x+1.69,4.64,z+1.66,'brass',up='bolt')
    m.drum(20.38,6.35,3.36,3.57,12.75,'copper','dark','vent',7)
    m.rail(15.27,29.52,6.28,7.91,1.46,'brass','chamber')
    for x in (17,23.61,26.24):
        m.rail(x,x+.84,6.28,7.91,2.26,'hood','rotor')
    m.b(27.19,7.38,2.85,30.37,11.46,7.77,'hood',north='ribs')
    m.b(26.56,3.61,4.06,30.21,5.87,10.46,'case',east='tape')
    m.b(27.73,6.55,10.63,31.43,12.34,14.02,'hood',east='boot')
    m.b(26.48,4.93,13.68,31.54,10.57,15.27,'case',south='ribs')
    m.b(27.35,6.28,15.06,30.37,9.41,15.61,'copper',south='bolt')
    # Parallel, counter-rotating reduction gears on the rear.
    m.b(8.42,6.09,13.65,14.37,12.52,14.93,'dark',south='mesh')
    m.b(3.32,7.29,13.61,8.71,13.14,15.26,'case')
    m.b(4.09,10.64,10.08,13.04,13.28,15.34,'hood')
    m.b(3.29,8.72,13.69,11.83,13.39,15.47,'brass')
    m.ticket(3.71,9.03,15.43,11.61,13.07,15.69,'south')
    m.ring(20.38,6.35,3.24,.39,1.28,2.56,'brass',skip=(0,))
    m.b(26.63,9.23,1.37,30.29,9.87,4.53,'copper')
    for j in range(3):
        m.b(26.93+j*1.1,5.43,1.38,27.34+j*1.1,8.99,3.33,'brass',angle=-22.5)
    m.b(26.43,5.12,1.32,30.23,5.73,3.96,'hood',north='tape')
    m.b(9.37,3.91,13.86,13.99,8.56,14.98,'hood',south='mesh')
    # A copper armature and snap-on caps. Adjacent pins remain stationary.
    m.b(13.71,10.47,10.03,15.52,14.16,12.04,'brass')
    m.rail(14.31,18.19,13.79,11.38,.47,'wire')
    for x in (10.13,13.27):
        m.b(x-.62,5.19,13.36,x+.62,7.51,15.94,'steel',south='bolt')
    if turbo:
        # Bank of flux relays deliberately wired in the wrong order.
        for j in (0,1,2):
            x=22.3+3.18*j
            m.can(x,11.3,1.22,10.37,14.61-j*.36,'glass',cap='hook')
            m.can(x,11.3,1.48,10.26,10.97,'brass')
            m.can(x,11.3,1.34,14.55-j*.36,15.38-j*.36,'rubber',cap='sun')
    else:
        m.b(23.19,10.18,10.27,29.86,11.47,13.61,'steel',up='ribs')
        m.rail(24.77,29.34,12.27,11.65,.83,'copper')
        for x in (23.55,28.46):
            m.can(x,11.67,.91,10.38,14.42,'brass',cap='cross',steps=3)
    for j,x in enumerate((10.13,13.27)):
        m.select('exhaust' if j==0 else 'idler',True)
        m.clutch(x,6.28,15.39,1.76,key='brass' if not j else 'copper')
    m.select('rotor',True)
    m.drum(20.38,6.35,.93,.46,.99,'copper','cross')
    m.plate(20.41,8.27,.64,.59,1.24,.32,'clip')
