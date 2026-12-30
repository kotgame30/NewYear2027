"""Boards, manual pull bars, spray pots and the real evacuation console."""
from atelier17 import *

def notices(m):
    m.clean().strip('act','count1','count2','count3')
    # A full board still reads as three anonymous sheets. There is no
    # dynamic text in a world-space texture or a packet outside the menu.
    m.rib(.91,1.58,13.43,15.09,14.61,15.94,'foot',.57)
    m.b(1.58,2.77,13.36,14.42,13.79,13.63,'hood',north='!ledger')
    m.b(1.25,1.38,12.61,14.75,3.06,15.54,'hood',south='latch')
    m.b(1.83,1.46,12.53,3.78,2.88,12.71,'rubber')
    m.b(4.81,1.48,12.34,11.38,2.92,12.76,'rim',north='hole')
    m.b(5.16,1.67,12.28,10.84,2.84,12.59,'dark')
    if m.nii:
        # Wooden frame, edge of a map tube, pencil and a folded postcard.
        for x in (1.39,14.61):
            m.b(x-.71,1.26,12.36,x+.71,14.73,15.21,'case',north='hood')
            m.b(x-.34,1.88,12.15,x+.34,14.26,12.61,'rim')
            for y in (2.12,13.97):m.fasten(x,y,11.96)
        m.b(1.02,13.72,12.72,14.98,14.89,15.59,'case')
        m.b(1.97,13.99,12.38,14.03,14.54,12.89,'brass')
        m.b(5.51,13.81,12.09,10.48,14.78,13.04,'steel',north='label')
        m.rail(11.62,14.33,2.23,12.35,.76,'pale','hole')
        m.b(1.16,3.39,11.72,1.66,9.43,12.19,'red')
        m.b(1.26,9.39,11.76,1.56,10.12,12.14,'pale')
        m.b(.83,4.27,11.56,1.98,5.08,13.26,'brass')
    elif m.gru:
        m.rib(1.02,13.31,12.52,14.98,15.37,15.78,'hood',.45)
        for x in (1.43,14.57):
            m.b(x-.6,1.98,12.28,x+.6,14.52,14.76,'chrome_y')
            for y in (2.29,13.91):
                m.drum(x,y,1.14,12.01,14.36,'dark','brushed')
                m.drum(x,y,.76,11.72,12.19,'rim','rotor')
            for y in (4.39,11.13):m.b(x-.84,y,12.16,x+.84,y+.73,13.99,'rubber',north='shoe')
        for x in (6.91,9.09):
            m.b(x-.61,13.89,11.78,x+.61,14.36,13.94,'chrome')
            m.drum(x,14.47,.86,11.66,12.84,'steel','bolt')
        m.b(3.43,13.61,12.27,5.13,15.07,12.98,'clip',north='cross')
        # Someone left a chipped enamel mug.
        m.can(12.69,12.19,.84,2.17,3.81,'clip',cap='dark')
        m.b(11.43,2.65,11.97,12.26,3.42,12.39,'brushed',north='hook')
        m.b(11.42,1.84,11,14.42,2.29,13.46,'steel')
    else:
        for x in (1.22,14.78):
            m.b(x-.52,1.71,12.47,x+.52,14.85,15.27,'case',north='ribs')
            for z in range(3):m.b(x-.74,4.9+z*2.18,12.39,x+.74,5.45+z*2.18,13.91,'copper')
        m.b(.43,13.55,12.5,15.51,14.73,14.82,'brass')
        m.b(4.33,13.91,12.39,12.57,14.61,13.44,'hood',north='vent',angle=-22.5)
        m.drum(2.48,13.8,1.54,12.17,14.94,'brass','chamber')
        m.b(12.73,11.97,12.1,13.34,15.67,12.89,'steel',angle=22.5)
        m.ticket(10.47,12.44,11.67,15.88,15.08,12.48,angle=-22.5)
        m.drum(13.71,2.11,1.04,11.89,13.16,'dark','pilot')
    for x in (3.17,12.83):
        m.b(x-.54,8.75,15.63,x+.54,13.54,15.98,'brushed',south='hook')
    m.select('act',True)
    m.rib(5.48,1.84,11.71,10.51,2.66,12.98,'brushed',.21)
    m.b(6.18,2.08,11.55,9.82,2.46,11.92,m.pick('rubber','clip','brass'))
    # Only the number of slips is read on a public block.
    for j,(x,y,z,k,a) in enumerate(((10.92,9.55,13.09,'report',0),(5.07,8.57,12.74,'memento',0),(8.44,5.81,12.25,'memo',-22.5))):
        m.select('count'+str(j+1))
        m.b(x-2.57,y-1.93,z,x+2.57,y+1.93,z+.31,'pale',north='!'+k,angle=a)
        pin=x+(.57 if a<0 else 0)
        m.b(pin-.23,y+1.37,z-.37,pin+.23,y+1.78,13.52,'brass')
        m.fasten(pin,y+1.59,z-.54,.32,('red','blue','clip')[j],'cross')

def escape(m):
    # Shared contact: X 8, Y 8 +/- 2.21, Z 1.36. The bar carries the
    # actual release, with no second protruding switch on the housing.
    m.clean().strip('act')
    m.rib(.96,1.22,13.22,15.05,14.88,16,'foot',.68)
    m.rib(1.34,1.61,8.91,14.66,14.46,13.74,'hood',.72)
    m.rib(1.23,11.99,7.23,14.78,14.9,13.61,'case',.54)
    m.b(2.32,12.42,7.2,5.41,14.64,7.66,'rubber')
    m.b(6.09,12.24,6.99,13.44,14.69,7.83,'brushed',north='!pull')
    m.b(6.63,6.33,15.74,9.37,9.07,16,'rubber',south='port')
    m.b(4.42,4.76,8.68,11.58,11.83,9.67,'dark',north='shoe')
    m.b(4.11,1.52,6.61,11.91,4.36,10,m.pick('case','hood','case'),north='!down')
    for s in (-1,1):
        x=8+s*5.79
        m.spindle(x-.58,3.36,4.73,x+.58,12.37,5.92,'chrome_y')
        for y in (2.01,11.82):
            m.rib(x-1.12,y,4.13,x+1.12,y+1.95,12.08,'foot',.38)
            m.fasten(x,y+.91,3.94,.52)
        if m.nii:
            m.b(x-.35,3.76,6.1,x+.35,12.34,10.26,'steel',north='ribs')
            m.b(x-1.13,2.39,6.46,x-.73,13.45,12.09,'case',west='label')
        elif m.gru:
            for z in (2.96,12.82):
                m.drum(x,z,1.48,3.45,7.84,'hood','brushed')
                m.drum(x,z,1.01,3.17,3.67,'chrome','rotor')
            m.b(x-.87,4,7.06,x+.87,11.79,9.62,'brushed',north='vent')
        else:
            m.b(x-.53,3.18,6.67,x+.53,12.39,10.61,'dark',north='glass')
            for t in range(6):m.b(x-.98,4.21+t*1.23,6.49,x+.98,4.62+t*1.23,9.68,'brass')
    if m.nii:
        m.b(1.04,1.24,10.16,14.94,1.82,14.1,'steel',down='ribs')
        m.rail(4.42,11.66,12.56,9.91,.54,'nickel')
    elif m.gru:
        m.drum(8,8.03,3.51,7.76,9.22,'chrome','rubber')
        m.drum(8,8.03,2.87,7.28,7.86,'dark','rotor')
    else:
        m.meter(12.94,13.62,5.91,1.51)
        m.ticket(3.71,7.1,7.74,9.46,9.95,8.92,angle=22.5)
        m.b(9.11,8.83,7.62,10.68,9.47,8.32,'clip',angle=-22.5)
    m.select('act')
    material=m.pick('red','clip','red')
    for x in (2.23,13.77):
        m.top(x-1.03,7.14,1.78,x+1.03,8.86,6.78,'steel',.29)
        m.rail(x-1.12,x+1.12,8,2.62,1.18,'dark')
        m.fasten(x,8,1.31,.66,'rim')
        m.b(x-.63,7.56,1.11,x+.63,8.44,2.17,'rubber')
    if m.nii:
        m.rail(2.63,13.37,8,1.76,1.17,'rubber')
        m.b(3.26,7.14,.72,12.74,8.86,1.81,material)
        for x in (4.09,11.91):m.b(x-.33,7,.64,x+.33,9,2.25,'brushed')
    elif m.gru:
        m.rail(2.59,13.41,8,1.79,1.23,'chrome')
        m.b(4.01,7.02,.52,11.99,8.98,1.76,'rubber',north='shoe')
        for x in (4.51,11.49):m.b(x-.33,6.83,.41,x+.33,9.17,2.61,'clip')
    else:
        m.rail(2.57,13.43,8,1.71,.89,'brass')
        m.rib(4.09,6.79,.38,11.91,9.21,2.71,material,.49)
        for x in (4.89,5.81,10.19,11.11):
            m.b(x-.25,7.16,.22,x+.25,8.84,1.31,'clip',angle=22.5)
        m.b(6.77,7.57,.14,9.23,8.43,.59,'dark',north='shoe')
    # A toothed steel rod and a return gear are on the same axial plane.
    m.b(2.46,7.53,4.76,5.63,8.48,5.44,'steel')
    m.b(4.96,4.93,5.12,5.41,11.06,6.97,'brushed')
    for j in range(8):
        m.b(5.35,5.11+j*.75,6.31,5.98,5.45+j*.75,6.76,'brass')
    m.sample('act',delta=(0,2.21,0))
    m.select('return',True)
    m.drum(8,8.32,.61,6.36,9.23,'steel','bolt')
    m.clutch(8,8.32,6.27,2.36,key=m.pick('steel','brushed','copper'))

def diffuser(m):
    # Centre of the UP fluid capability: a real pipe seat with two seals.
    # An offset gland leaves both the scientist and the inspection dial clear.
    m.can(8,8,2.52,14.01,15.46,'steel',cap='dark')
    m.can(8,8,2.2,15.37,15.89,'brushed',cap='port')
    m.can(8,8,1.58,15.79,16,'rubber',cap='port')
    for s in (-1,1):
        m.b(8+s*1.78-.24,15.18,7.77,8+s*1.78+.24,15.94,8.23,'steel',up='bolt')
    # A fixed bypass gauge stands to the left of the front glass, distinct
    # from the real top fill handle. Its piston follows line pressure.
    m.b(13.71,2.33,4.78,15.27,13.07,8.18,'hood',north='ribs')
    m.b(14.03,3.54,4.36,15.29,11.67,4.85,'rubber',north='dark')
    for x in (13.94,15.34):
        m.b(x-.119,3.49,4.09,x+.119,11.72,5.48,'chrome_y')
    for j in range(8):
        y=3.92+j*1.03
        m.b(14 if j%3 else 13.77,y,3.87,14.38,y+.11,4.73,'pale' if j<6 else 'red')
    for y in (3.02,11.33):m.b(13.58,y,3.91,15.77,y+.63,6,'steel',north='bolt')
    m.select('stem',True)
    m.b(14.48,3.65,4.12,15.17,4.31,4.8,'brass',north='clip')
    m.b(14.33,3.92,4.01,15.29,4.12,4.34,'rim')
    m.select('body',True)
    # Opposite the fluid scale a short pipe bends towards the atomiser.
    m.b(1.05,3.57,5.6,2.45,10.38,6.97,'brushed')
    m.b(1.12,3.15,5.48,4.32,4.61,6.94,'steel')
    m.b(1.44,9.42,5.72,4.43,10.53,7.09,'steel')
    m.b(2.07,2.1,3.34,7.36,4.67,5.55,'hood',north='!release')
    for y in (4.38,9.11):m.b(.91,y,5.39,2.62,y+.54,7.12,'rubber')
    # The pump stays against the real back casting. No invisible battery.
    if m.nii:
        m.b(.78,4.72,5.02,2.71,8.99,10.82,'case',west='label',north='vent')
        m.b(1.32,4.94,4.73,2.18,8.82,5.16,'rim',north='ribs')
        m.b(3.21,13.87,10.39,5.07,14.71,12.19,'case')
        m.rail(4.01,12.06,14.74,11.51,.49,'rubber')
        m.b(11.04,13.11,10.63,12.87,14.89,12.09,'steel')
        m.ticket(1.14,6.38,8.11,1.58,9.22,13.79,'west')
    elif m.gru:
        m.can(2.07,7.47,1.58,4.45,9.82,'hood',cap='brass')
        for y in (5.02,8.67):m.can(2.07,7.47,1.79,y,y+.56,'chrome',cap='dark')
        m.can(2.07,7.47,1.68,6.58,7.48,'clip')
        m.b(1.94,10.48,2.19,7.12,11.14,4.47,'hood',north='shoe')
        m.b(2.42,11.03,2.41,6.98,11.16,4.11,'dark',up='ribs')
        m.rail(1.84,3.17,13.28,7.95,1.29,'chrome','vent')
        m.b(6.74,11.06,3.4,7.19,14.89,4.12,'brushed')
    else:
        m.b(.78,3.51,7.47,2.4,10.19,9.86,'dark',west='fuse')
        m.can(1.46,7.31,.91,4.56,12.89,'tube',cap='glass')
        for j in range(5):m.can(1.46,7.31,1.28,5.11+j*1.39,5.59+j*1.39,'copper')
        m.can(1.46,7.31,1.17,12.18,13.47,'brass')
        m.b(1.11,12.94,6.96,2.71,15.28,7.63,'steel',angle=22.5)
        m.b(.63,15.03,6.55,3.3,15.68,8.21,'clip')
        m.ticket(14.19,6.81,6.84,15.38,10.24,13.72,'east')
    # The small handle and large front valve remain independently targetable.
    m.select('tap',True)
    m.b(9.14,12.08,1.19,13.16,13.48,1.45,'hood',north='!fill')
    m.select('act',True)
    m.drum(5.05,8.2,.89,1.18,2.51,'brushed','port')
    m.drum(5.05,8.2,.54,1.05,1.41,'dark','hole')
    m.select('nozzle',True)
    m.ring(5.05,8.2,.87,.24,.89,1.48,m.pick('rubber','chrome','copper'))
    for x in (4.1,6):m.b(x-.24,7.95,.79,x+.24,8.45,1.31,'clip',north='bolt')
    m.select('partial')
    m.b(10.47,3.14,3.94,11.61,3.54,4.76,'tube',north='blink',shine=True)

def seal(m):
    # Space in front of both evacuation hatches remains empty for the crew.
    if m.nii:
        for x in (2.37,13.63):
            m.rib(x-1.42,5.07,1.31,x+1.42,12.74,4.4,'case',.53)
            m.rib(x-1.16,5.41,1.04,x+1.16,12.33,1.36,'dark',.42)
            for y in (6.28,11.49):
                m.b(x-.8,y-.36,.7,x+.8,y+.36,1.63,'rim',north='bolt')
            m.b(x-.62,7.04,.91,x+.62,10.78,1.19,'pale',north='fuse')
            m.b(x-.21,7.32,.76,x+.21,10.47,.96,'copper')
        m.b(2.42,13.76,9.56,13.58,15.02,12.82,'case',up='vent')
        m.ticket(4.63,9.35,15.51,11.38,12.77,15.93,'south')
    elif m.gru:
        for x in (2.04,13.97):
            m.drum(x,13.05,1.61,2.07,5.22,'hood','brushed')
            m.drum(x,13.05,1.28,1.54,2.36,'chrome','vent')
            m.b(x-.69,11.38,2.7,x+.69,11.94,4.84,'clip')
            m.b(x-.97,11.67,10.58,x+.97,13.39,13.99,'rubber',up='ribs')
        m.b(5.74,13.84,9.93,10.26,14.26,13.98,'hood',up='cross')
    else:
        # Oversized eccentric escapement and an emergency pair of insulators.
        m.b(11.68,5.54,1.44,15.02,12.18,5.07,'hood',north='ribs')
        m.b(12.81,5.21,1.13,13.76,12.41,1.62,'glass')
        for j in range(4):m.b(12.07,6.17+j*1.53,.84,14.57,6.65+j*1.53,1.89,'copper')
        m.drum(13.58,12.67,1.63,1.17,4.12,'brass','chamber')
        m.b(2.68,4.72,5.36,3.39,14.43,6.21,'clip')
        m.ticket(3.97,10.05,15.42,11.03,13.56,15.93,'south')
    # A pair of synchronised actual warning lenses. The true procedure is
    # marked on the cover, separate from the Inator's comedy attachments.
    for x in (2.48,13.52):
        m.rib(x-1.41,13.43,4.56,x+1.41,15.96,7.83,'steel',.54)
        m.drum(x,14.71,1.11,4.16,4.87,'rubber','off')
        m.b(x-.91,15.77,4.16,x+.91,15.98,6.97,'rim')
        m.b(x-.56,13.16,6.85,x+.56,14.14,10.25,'wire')
    m.select('safety',True)
    m.b(4.78,8.74,.015,11.22,11.24,.27,'rubber',north='!isolate')
    m.b(4.46,8.69,-.028,4.79,11.31,.74,'brushed')
    m.b(11.21,8.69,-.028,11.54,11.31,.74,'brushed')
    m.select('armed_text')
    m.b(4.78,8.74,-.023,11.22,11.24,.074,'red',north='!armed',shine=True)
    for x,name in ((2.48,'notice_a'),(13.52,'notice_b')):
        m.select(name)
        m.drum(x,14.71,.89,4.03,4.21,'red','@emergency',shine=True)
    m.select('paused')
    for x in (2.48,13.52):m.drum(x,14.71,.89,4.03,4.21,'brass','low',shine=True)
    m.select('breaker',True)
    m.drum(8,6.51,.79,.53,1.3,'rim','bolt')
    m.select('count1')
    m.b(5.81,2.92,-.041,10.19,4.36,.21,'steel',north='!quartz')
