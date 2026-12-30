"""Production benches. All moving parts use the same local datum as the tools.
The material indicators are deliberately generic; the server reveals no recipe."""
from atelier17 import *

def tag(m,x,y,z,w,back=True):
    m.ticket(x,y,z,x+w,y+w*.5,z+.18,'south' if back else 'north')

def solder(m):
    # Rebuild the entire upper mechanism. The three front lights and the
    # lower tray are also the existing, working hand and hopper controls.
    m.strip('act','count1')
    m.remove(lambda e:e['to'][1]>6.15 and not (m.gru and mid(e)[0]>=12.5 and mid(e)[2]<3.9 and e['to'][1]<7))
    m.b(1.37,3.55,7.24,14.61,6.12,15.31,'foot',south='ribs')
    m.plate(8,5.99,1.63,9.52,.42,6.03,'steel')
    m.b(4.29,6.12,1.72,11.71,6.27,6.49,'blackline',up='trace')
    # A nest, two insulated jaws and two parallel stainless guide rods.
    for x in (3.53,11.63):
        m.b(x,5.99,1.62,x+.84,6.74,7.61,'brushed',up='latch')
        m.b(x+.12,6.46,2.13,x+.72,7.05,3.18,'rubber',up='bolt')
    for y in (10.03,11.17):m.rail(1.53,14.54,y,5.46,.38,'chrome','bolt')
    m.rail(1.84,14.13,10.59,6.59,.43,'blackline','bolt')
    if m.nii:
        # Twin columns, trapezoid bearings and a hammered enamel controller.
        m.rib(.91,5.07,8.52,15.06,12.62,14.91,'case',.85)
        m.rib(2.44,10.78,8.23,13.43,14.22,14.84,'pale',.69)
        for x in (1.92,14.08):
            m.can(x,5.83,.77,5.64,11.76,'chrome_y',cap='bolt')
            m.b(x-1,9.13,4.78,x+.91,11.84,9.06,'hood',north='bolt')
            m.b(x-.87,6.02,4.71,x+.88,7.52,8.83,'case')
            m.b(x-.53,9.71,4.48,x+.53,10.87,4.95,'rubber',north='bolt')
        m.b(4.9,11.63,8.01,10.16,13.87,8.55,'hood',north='scope')
        m.valve(11.57,12.84,7.32,1,'rubber')
        m.b(13.13,8.49,8.63,15.45,11.65,14.05,'steel',east='ribs')
        m.b(9.74,7,14.42,14.07,10.91,15.46,'brushed',south='fuse')
        m.rail(5.47,12.83,14.87,11.38,.49,'rubber')
        for x in (5.66,11.99):m.b(x,13.73,10.87,x+.48,15.02,11.87,'steel')
    elif m.gru:
        # The right column is a service well. The other end cantilevers
        # over a protected inspection station for the current electrician.
        m.drum(7.98,9.13,4.94,8.84,14.73,'hood','vent','mesh',7)
        m.rib(1.36,5.73,9.15,14.63,11.93,14.23,'brushed',1.33)
        m.can(2.31,6.34,1.71,5.36,12.43,'steel',cap='sun')
        for y in (6.34,8.19,10.79):m.can(2.31,6.34,1.89,y,y+.46,'chrome',cap='rim')
        m.rib(12.49,8.98,4.89,15.55,12.11,9.43,'steel')
        m.b(13.07,7,7.17,14.63,12.62,11.43,'brushed',angle=-22.5)
        m.drum(13.91,10.6,1.32,4.31,5.41,'chrome','label')
        m.b(5.52,11.53,8.34,10.41,13.67,10.23,'dark',north='vent')
        m.can(8,11.74,2.54,13.17,14.57,'chrome',cap='label')
        m.b(13.76,6.33,1.91,14.14,8.12,3.42,'rubber')
        m.b(10.21,6.46,14.21,12.67,9.63,15.55,'steel',south='label')
    else:
        # Fulcrum on the left. The other end of the guide is suspended
        # from a salvaged scissor arm, with a ceramic insulator on top.
        m.b(1.22,5.11,9.52,14.6,9.74,15.19,'hood',south='vent')
        m.b(1.11,6.04,7.61,6.68,13.3,14.23,'case',west='ribs')
        m.b(2.15,7.47,4.32,3.27,12.88,10.1,'brass')
        m.b(.78,9.43,4.72,3.83,11.91,8.82,'hood')
        m.valve(1.93,10.58,3.99,1.08,'red')
        m.b(12.34,5.47,6.12,13.61,11.08,7.24,'brass',angle=-22.5)
        m.b(12.22,6.02,7.22,13.47,11.44,8.37,'copper',angle=22.5)
        m.b(13.32,9.58,4.74,14.97,11.82,8.47,'steel',north='bolt')
        for x,h in ((8.64,14.11),(11.77,12.87)):
            m.can(x,12.18,1.37,8.34,h,'glass',cap='on')
            for j in range(3):m.can(x,12.18,1.54,9.63+j*.91,9.94+j*.91,'copper',cap='copper',steps=3)
            m.can(x,12.18,.87,h-.12,h+.82,'brass',cap='cross')
        m.rail(4.71,11.82,13.52,12.16,.37,'wire')
        m.b(8.06,6.17,9.78,13.43,9.41,15.36,'brass',south='dial')
    # Rear cable, stand for the reel and its axle.
    m.b(1.81,6.59,14.35,9.96,11.05,15.62,'hood')
    tag(m,2.02,6.82,15.57,7.73)
    m.b(2.18,11.52,6.33,4.24,13.74,10.58,'steel')
    m.b(2.84,12.62,5.79,3.64,13.42,9.07,'nickel',north='bolt')
    m.select('wire_reel',True)
    m.drum(3.24,13.02,2.05,6.52,8.94,'band','copper')
    for z in (6.14,8.81):m.drum(3.24,13.02,2.26,z,z+.43,m.pick('rubber','dark','brass'),'rotor')
    m.b(3.08,14.13,6.05,3.4,14.94,6.28,'clip')
    m.select('board')
    m.b(4.82,6.26,2.02,11.18,6.48,6.11,'green',up='wafer')
    for x in (5.66,7.22,8.78,10.34):
        for z in (3,4.86):m.b(x-.41,6.45,z-.36,x+.41,6.57,z+.36,'brass',up='pad')
    m.b(6.51,6.47,3.57,9.49,6.85,4.21,'dark',up='trace')
    m.select('act',True)
    # Captive guide truck. The stepper remains on the rail even while
    # the spring and iron travel down to the board.
    m.rib(6.66,9.13,4.63,9.34,12.04,6.78,'steel',.46)
    m.b(7.44,9.33,2.77,8.56,11.78,5.04,'brushed')
    for y in (10,11.12):
        m.b(6.85,y-.33,4.39,7.54,y+.33,4.83,'nickel',north='bolt')
        m.b(8.63,y-.33,4.39,9.17,y+.33,4.83,'nickel',north='bolt')
    m.select('stylus',True)
    m.b(7.84,7.35,3.77,8.16,8.48,4.09,'copper')
    m.b(7.65,7.97,3.54,8.35,9.33,4.32,'brass')
    m.b(7.26,8.87,3.22,8.74,11.36,4.64,m.pick('rubber','dark','clip'),north='ribs')
    m.b(7.12,9.81,3.01,8.88,10.48,4.74,'brushed',north='bolt')
    m.b(7.5,10.87,3.46,8.5,13.65,4.4,'chrome_y')
    for j in range(4):
        y=11.26+j*.53
        m.b(7.13,y,3.14,8.87,y+.23,4.72,m.pick('steel','clip','copper'),angle=22.5 if m.lab else 0)
    if m.lab:
        m.b(7.31,13.49,3.21,8.69,14.52,4.63,'red',up='cross')
        m.b(5.9,9.63,3.73,7.17,10.55,4.12,'wire',angle=-22.5)
    elif m.gru:
        m.drum(8,11.75,1.1,2.88,3.48,'chrome','lens')
    else:
        m.b(7.22,13.31,3.29,8.78,13.99,4.61,'case',up='bolt')
    # Solder guide approaches the hot point from the side.
    m.b(8.79,8.01,3.84,9.1,10.21,4.16,'steel',angle=-22.5)
    m.b(8.14,7.44,3.85,8.32,8.32,4.12,'nickel',angle=-22.5)
    m.b(8.54,9.96,3.63,9.52,10.67,4.28,'brass')
    m.select('count1')
    m.b(7.78,7.31,3.69,8.22,8.29,4.16,'light',shine=True)
    m.select('pool')
    m.b(7.66,7.29,3.6,8.34,7.51,4.26,'white',shine=True)

def pulp(m):
    # Both cutters turn around x=8, y=13.35. Original paper stages in
    # PolarMotion pass through z=8 then emerge from the lip at z=1.38.
    m.strip('body','act')
    m.orig('kit')['elements']=[]
    for x in (1,12.12):
        for z in (2,11.44):
            m.b(x,0,z,x+2.88,1.18,z+2.56,'rubber')
            m.b(x+.31,.91,z+.27,x+2.5,2.01,z+2.24,'brushed')
    m.top(.84,1.34,.83,15.16,2.91,15.18,'foot')
    m.b(2.94,2.57,.96,13.16,3.54,10.64,'steel',up='mesh')
    m.b(3.21,2.71,.56,12.83,3.76,1.05,'chrome',north='ribs')
    m.rib(2.14,2.39,7.23,13.91,10.31,14.64,'hood',.81)
    m.b(3.47,3.63,6.83,12.53,8.48,7.52,'dark',north='vent')
    m.b(5.66,1.29,13.54,10.34,6.11,15.96,'steel',south='port')
    m.b(3.52,7.81,1.74,12.48,9.76,11.73,'dark',north='mesh')
    m.b(4.09,7.69,1.05,11.97,8.21,2.17,'steel',north='brushed')
    m.rib(1.34,8.93,2.31,14.66,12.01,13.72,'case')
    m.b(2.1,11.66,3.54,13.92,12.15,12.58,'rubber',up='mesh')
    m.b(11.71,9.51,.76 if m.nii else .63,14.3,11.97,2.52,'steel',north='off')
    for s,x in enumerate((1.56,14.44)):
        m.b(x-1.11,11.23,4.52,x+1.11,14.53,11.53,m.pick('case','steel','copper'))
        for z in (6.05,9.95):
            m.rail(x-1.42,x+1.42,13.35,z,.88,'brushed','bolt')
        m.b(x-.85,14.47,5.08,x+.85,14.91,10.99,'rubber',up='latch')
    for z in (3.33,12.67):
        m.b(2.03,11.45,z-.59,13.94,14.63,z+.62,m.pick('case','hood','steel'),angle=22.5 if z>8 else -22.5,axis='x')
    tag(m,3.8,7.49,14.61,8.39)
    m.b(3.17,6.77,13.23,12.69,12.49,14.67,'case')
    if m.nii:
        # Paper mill. Two bolted cheeks, service fuses and a hooded key.
        for x in (.99,12.14):
            m.rib(x,2.19,1.65,x+2.91,10.91,14.11,'case',.54)
            m.b(x+.16,3.34,1.42,x+2.68,7.68,2.04,'hood',north='fuse')
        m.b(.63,8.79,1.89,15.41,12.21,13.66,'rim')
        m.b(1.23,9.12,1.09,11.34,11.94,2.33,'pale',north='vent')
        m.b(4.22,8.32,1.46,12.86,8.88,2.96,'dark',north='tape')
        m.valve(2.62,10.51,.46,1.16,'rubber')
        for x in (3.42,12.54):m.b(x-.26,12.33,11.71,x+.26,15.85,13.19,'chrome_y')
        m.rail(3.11,12.82,15.48,12.57,.46,'nickel')
    elif m.gru:
        # Bin with two shock-mounted ball bearings. The little mechanical
        # pupils close as the paper is gripped, pulled by the same cam.
        for x in (2.43,13.57):
            m.can(x,6.39,2.15,2.25,9.24,'hood',cap='bolt')
            for y in (3.31,7.41):m.can(x,6.39,2.43,y,y+.78,'chrome')
            m.b(x-1.19,3.07,1.27,x+1.19,9.61,5.51,'steel',north='ribs')
        m.rib(.54,8.61,1.96,15.47,12.71,13.79,'hood',1.33)
        m.rib(.96,9.12,1.14,15.07,11.93,3.41,'chrome')
        m.b(1.58,9.89,.58,4.09,11.67,1.37,'clip',north='label')
        for x in (6.08,9.92):
            m.drum(x,10.71,1.92,.52,3.09,'rubber','brushed',count=7)
            m.drum(x,10.71,1.49,.31,.63,'chrome','lens')
            m.select('catcher',True)
            m.b(x-1.41,11.62,.24,x+1.41,12.02,.52,'steel',north='nickel')
            m.select('body',True)
        m.rail(3.55,12.43,3.34,.97,.56,'clip')
    else:
        # The over-engineered paper eater has a genuine second pair of
        # meshed feed gears. The crank is concentric with the left wheel.
        m.rib(1.86,2.61,3.89,4.72,10.73,12.49,'case')
        m.rib(11.3,2.12,3.12,14.37,10.81,12.69,'hood')
        m.b(.56,5.47,2.46,2.49,11.58,6.51,'brass',angle=-22.5)
        m.b(13.13,3.73,2.05,15.44,11.94,4.19,'case',north='vial')
        m.b(1.29,8.74,1.61,14.81,12.31,4.61,'steel',north='vent')
        for x in (5.62,9.34):m.b(x-.36,10.39,.38,x+.36,11.13,2.27,'brass',north='bolt')
        for j,x in enumerate((5.62,9.34)):
            m.select('feed_b' if j else 'feed_a',True)
            m.clutch(x,10.76,.61,2.1,key='copper' if j==0 else 'brass')
        m.select('body',True)
        for x in (12.68,14.19):
            m.b(x-.38,11.44,11.84,x+.38,14.33,13.38,'copper')
            m.b(x-.61,13.73,11.61,x+.61,14.98,13.43,'red',up='cross')
    # One row of alternating hooked knives. Draw the same row on the
    # countershaft with the coupling half a tooth out of phase.
    m.select('act',True)
    m.rail(2.42,13.57,13.35,6.05,.72,'steel')
    for j in range(10):
        x=2.92+j*1.04
        k=m.pick('brushed','chrome','brass') if j%2==0 else 'steel'
        m.b(x,12.33,5.04,x+.88,14.37,7.06,k,angle=45 if j%2 else 0,axis='x')
        m.b(x+.1,12.09,5.89,x+.76,14.61,6.21,'nickel',angle=45 if j%2==0 else 0,axis='x')
    for e in list(m.new['act']):m.new['kit'].append(displaced(e,0,0,3.9))

def dock(m):
    # The clamp reaches over a real cradle. An inserted instrument stays
    # visible from the street, even when both cheeks are fully closed.
    m.remove(lambda e:e['to'][1]>6.74 and (mid(e)[2]>9.53 or e['from'][1]>9.78))
    m.b(1.34,4.21,9.96,14.66,6.42,14.78,'hood')
    m.b(3.43,5.64,3.98,12.58,6.13,10.07,'rubber',up='trace')
    for x in (4.87,10.29):
        m.b(x,5.91,4.05,x+.84,6.45,10.73,'chrome_y',up='brass')
        m.b(x-.41,6.12,3.52,x+1.25,6.82,5.13,'steel',up='tape')
    for j in range(5):
        x=4.51+1.71*j
        m.b(x-.68,5.57,1.31,x+.68,6.23,2.52,'steel',north='off')
        m.select('volt'+str(j))
        m.b(x-.63,5.63,1.28,x+.63,6.19,1.58,'dark',north='led' if j<2 else 'on',shine=True)
        m.select('body',True)
    if m.nii:
        # A workshop rectifier with a heat sink and interchangeable fuses.
        m.rib(.76,5.51,10.46,15.18,12.29,14.96,'case',.8)
        m.rib(4.09,11.86,10.41,12.67,13.87,14.36,'pale',.69)
        for x in (2.31,13.74):
            m.b(x-.75,7.23,10.21,x+.75,11.56,11.09,'rubber',north='fuse')
            m.valve(x,10.61,9.82,.76,'rubber')
        for x in (4.72,6.21,7.73,9.24,10.75):
            m.b(x-.27,12.73,10.96,x+.27,14.42,14.37,'brushed')
        m.b(5.31,8.48,10.17,10.58,11.35,10.87,'steel',north='vent')
        m.rail(10.21,14.63,13.48,11.32,.45,'wire')
        m.b(13.71,10.36,10.92,14.45,13.66,11.71,'rubber')
    elif m.gru:
        # A pair of rounded transformers and a heavy chrome bridge.
        m.rail(.98,15.04,8.31,12.77,2.74,'steel','rotor')
        for x in (3.47,12.53):
            m.drum(x,9.39,2.87,10.09,14.31,'brushed','chrome','rim')
            m.drum(x,9.39,2.13,9.81,10.46,'steel','rotor')
            m.drum(x,9.39,.96,9.61,10.41,'rubber','label')
        m.rib(5.15,6.38,10.72,10.85,13.44,14.81,'hood')
        m.rail(3.48,12.51,12.24,12.46,.86,'chrome')
        m.b(5.63,10.46,10.31,10.37,12.79,11.18,'steel',north='tape')
    else:
        # A Leyden jar, the hand-wound primary and a sprung shunt.
        m.rib(1.57,5.67,10.27,14.44,10.11,14.96,'hood')
        m.can(12.54,12.58,2.22,7.34,14.28,'glass',cap='on')
        m.can(12.54,12.58,2.42,8.37,9.06,'copper')
        m.can(12.54,12.58,1.88,14.01,14.84,'brass')
        m.can(12.54,12.58,.81,14.53,15.73,'clip',cap='cross')
        m.can(4.34,12.21,1.44,8.33,13.93,'dark')
        for j in range(5):
            m.can(4.34,12.21,1.93,9.48+j*.89,9.86+j*.89,'copper',cap='brass',steps=3)
        m.rail(4.17,12.52,13.56,12.29,.34,'wire')
        m.b(6.32,8.41,10.23,7.18,12.79,11.07,'chrome_y',angle=-22.5)
        m.b(7.46,11.83,10.09,9.42,13.13,11.06,'red',north='latch')
    # The impeller is powered only while the jaws are carrying current.
    m.b(1.43,5.41,12.64,7.25,10.93,15.32,'hood',south='mesh')
    m.b(7.35,6.12,13.44,14.28,10.17,15.42,'steel')
    tag(m,7.49,6.39,15.33,6.61)
    m.select('rectifier',True)
    m.drum(4.31,8.13,2.24,15.36,15.71,'brushed',None,'rotor',7)
    for x,key in ((12.64,'count1'),(3.36,'count2')):
        m.select(key,True)
        m.b(x-.67,6.42,3.51,x+.67,9.48,4.62,'brass',north='fuse')
        m.b(x-.76,9.26,3.42,x+.76,9.74,4.74,'clip')
        m.b(x-.81,6.27,3.43,x+.81,6.86,4.86,'rubber')
        if m.nii:
            m.b(x-.45,9.53,3.99,x+.45,10.53,4.83,'brushed',up='bolt')
