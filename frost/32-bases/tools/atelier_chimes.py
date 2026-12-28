"""Door striker, practice trigger and three alarm horns."""
from atelier_optics import *

def bell(m):
    # Contact in the lower right, optional loose cam and its pull ring
    # in the lower left. Keep their physical fit and click footprints.
    m.clean()
    m.strip('act')
    m.select()
    m.rib(4.06,1.79,14.18,11.94,14.2,16,'foot')
    m.b(5.41,2.52,15.77,10.59,13.69,16,'steel',south='ribs')
    m.rib(3.21,1.82,11.71,12.79,4.52,15.61,'hood')
    m.b(9.78,2.04,10.44,12.72,4.68,12.43,'rubber')
    m.b(4.08,1.85,10.98,5.91,7.22,14.63,'steel',north='mesh')
    m.rib(6.11,4.67,12.14,9.89,14.69,15.32,'case')
    m.b(7.36,5.04,11.4,8.64,6.39,13.45,'rubber')
    if m.nii:
        # Drawn bell dome with a spun plated edge and slotted centre nut.
        m.drum(8,9.65,4.78,11.1,13.32,'steel','brushed',count=9)
        m.drum(8,9.65,4.49,10.12,11.49,'rim','case',count=9)
        m.drum(8,9.65,3.98,9.07,10.37,'case','case',count=9)
        m.drum(8,9.65,3.22,8.52,9.13,'case','rim',count=7)
        m.drum(8,9.65,1.42,8.18,8.65,'steel','collar')
        m.fasten(8,9.65,8.01,.56)
        m.b(4.62,13.85,12.84,11.38,14.52,15.67,'case',up='ribs')
        m.ticket(6.08,4.64,7.72,9.93,6.54,11.4,'down')
    elif m.gru:
        m.drum(8,9.9,4.85,10.37,13.31,'hood','chrome',count=9)
        m.drum(8,9.9,4.38,9.42,10.53,'brushed','steel',count=9)
        m.ring(8,9.9,3.59,.66,9.01,9.51,'chrome')
        m.drum(8,9.9,2.89,8.89,9.67,'dark','brushed',count=7)
        m.drum(8,9.9,1.7,8.54,9.15,'chrome','port')
        m.b(7.47,9.37,8.39,8.53,10.43,8.57,'clip',north='bolt')
        for x in (3.09,12.91):
            m.drum(x,10.26,1.15,10.14,14.61,'rubber','blackline')
            m.b(x-.47,9.73,9.87,x+.47,10.79,10.3,'chrome',north='bolt')
        m.ticket(6.35,5.01,12.23,9.65,6.76,14.57,'down')
    else:
        # The loud gong has its own smaller, much less important gong.
        m.drum(7.54,9.64,4.37,10.61,13.41,'hood','brass',count=9)
        m.drum(7.54,9.64,3.82,9.16,10.79,'brass','copper',count=7)
        m.drum(7.54,9.64,2.94,8.59,9.67,'copper','brass',count=7)
        m.drum(7.54,9.64,1.16,8.12,8.72,'rim','bolt')
        m.b(9.72,10.85,12.06,13.81,11.86,14.48,'brushed',angle=22.5)
        m.drum(12.54,12.47,2.06,9.41,12.84,'clip','brass',count=7)
        m.drum(12.54,12.47,1.41,8.64,9.75,'steel','low')
        m.ticket(2.78,12.7,10.14,7.67,15.18,12.94,angle=22.5)
        m.b(5.17,13.53,10.04,6.09,15.31,11.81,'tape',angle=-22.5)
    m.select('act',True)
    m.drum(5,2.58,.86,9.17,11.23,'steel','bolt')
    m.b(4.88,2.24,9.46,8.63,2.91,10.42,'chrome')
    m.b(7.57,2.79,9.47,8.49,3.4,10.4,'chrome')
    m.drum(8.15,3.68,.78,9.12,10.88,m.pick('rubber','clip','red'),'brushed')
    m.sample('sign_live')

def call(m):
    m.clean()
    m.strip('act')
    m.select()
    # Four native countdown cards slide behind the pointer shutter.
    m.rib(1.11,1.03,13,14.89,14.93,15.99,'foot')
    m.b(3.16,1.59,15.87,12.84,14.39,16,'steel',south='ribs')
    m.rib(3.66,8.79,10.67,12.34,15.61,14.19,'hood')
    m.b(4.61,9.08,10.58,11.39,15.27,10.79,'rubber',north='mesh')
    m.b(12.34,8.08,10.81,14.63,10.22,14.72,'steel')
    if m.nii:
        # A training control, with seals and protected cheeks.
        m.rib(1.49,.78,11.9,14.51,9.03,15.31,'case')
        for x in (2.03,13.97):
            m.b(x-.73,1.41,10.07,x+.73,7.67,14.49,'case',north='brushed',east='ribs',west='ribs')
            for y in (2.14,6.94):m.fasten(x,y,9.94)
        m.b(3.51,1.07,10.71,12.49,2.05,13.12,'pale',north='label')
        m.b(3.02,14.84,10.21,12.98,15.8,14.36,'case',up='ribs')
        m.b(1.34,9.69,12.71,3.77,13.34,14.19,'brushed',north='fuse')
        m.ticket(4.58,10.41,15.97,11.42,13.76,16,'south')
    elif m.gru:
        m.drum(8,5.69,5.26,11.27,14,'hood','brushed',count=9)
        m.ring(8,5.65,4.57,.82,10.28,11.63,'chrome',skip=(2,))
        for x in (2.17,13.83):
            m.drum(x,5.24,1.44,10.84,13.78,'chrome_y','port')
            m.b(x-.58,1.32,12.19,x+.58,8.16,14.71,'rubber')
            m.b(x-.63,2.77,12.03,x+.63,3.61,14.87,'clip')
        m.b(2.11,10.42,11.7,4.36,14.31,14.66,'rim',north='blackline')
        m.ticket(5.53,15.47,11.03,10.47,15.67,13.58,'up')
    else:
        m.rib(2.14,1.02,11.82,13.86,9.36,15.37,'case')
        m.b(11.82,2.29,11.32,14.16,12.09,13.53,'brass',east='ribs')
        for y in (3,4,5,6,7):
            m.b(13.71,y,11.03,15.44,y+.47,13.84,'clip')
        m.b(1.49,2.82,11.43,3.31,11.83,13.62,'brushed')
        m.b(1.04,2.62,11.27,3.79,3.72,13.77,'tape')
        m.drum(2.54,10.8,2.01,10.07,13.09,'brass','rubber')
        m.drum(2.54,10.8,1.53,9.45,10.57,'red','cross')
        m.b(11.85,12.68,11.62,15.56,13.36,12.66,'steel',angle=22.5)
        m.ticket(10.73,12.36,9.83,15.89,14.92,12.18,angle=22.5)
        m.b(12.61,14.13,9.64,13.86,15.49,11.57,'tape')
    m.drum(8,5.66,3.87,10.97,12.81,'rubber','steel',count=9)
    m.drum(8,5.66,3.49,10.37,11.68,'brushed','blackline',count=9)
    m.select('act',True)
    m.drum(8,5.66,3.07,9.39,12.81,'dark','rubber',count=9)
    m.drum(8,5.66,2.88,8.71,9.76,m.pick('red','clip','red'),m.pick('low','led','cross'),count=9)
    m.select('shuttle')
    m.b(4.61,9.12,10.16,11.39,9.47,10.56,'chrome',north='blackline')
    m.sample('sign_dark')

def horn(m):
    m.clean()
    m.strip('act','striker')
    m.select()
    foot(m,12.86,12.01,8.07,13.34,'hood')
    m.rib(5.48,1.56,9.62,10.52,9.93,14.69,'case')
    m.b(5.67,1.64,9.57,10.33,4.09,10.32,'rubber')
    m.b(4.27,4.73,11.67,11.73,7.04,14.97,'steel',north='vent')
    if m.nii:
        # A deep flared projector with a slotted cover and a separate
        # reed. The diaphragm sits at the small end, not on the grille.
        m.drum(8,10.59,2.82,10.34,14.15,'rubber','hole',count=7)
        for j in range(4):
            m.ring(8,10.59,2.66+j*.79,.94,9.42-j*1.28,11.23-j*1.28,'case' if j<3 else 'rim')
        for x in (4.72,6.36,8,9.64,11.28):
            h=4.94 if 6.3<x<9.7 else 3.64
            m.b(x-.16,10.59-h,5.49,x+.16,10.59+h,5.91,'brushed')
        m.b(3.45,10.29,5.28,12.55,10.89,5.66,'rim',north='label')
        m.b(12.33,7.14,8.97,14.43,13.52,13.67,'case',east='ribs',north='fuse')
        m.b(1.19,7.42,8.92,3.17,10.57,14.71,'brushed',north='bolt')
        m.ticket(12.22,10.06,9.12,14.72,12.46,13.92,'east')
        m.select('striker',True)
        m.b(1.23,7.98,8.25,1.74,11.88,9.57,'chrome')
        m.drum(1.5,11.71,.67,7.46,9.22,'rubber','bolt')
        m.select('act',True)
        m.drum(8,10.59,2.36,9.95,10.67,'dark','rotor',count=7)
        m.drum(8,10.59,1.08,8.41,10.51,'brushed','pilot')
    elif m.gru:
        # The two acoustic projectors deliberately leave a full passage
        # for the worker's retracting booth and alternating beacon.
        for x in (2.63,13.37):
            m.drum(x,10.97,2.21,9.8,13.77,'hood','dark')
            m.ring(x,10.97,1.83,.56,8.65,10.31,'brushed')
            m.ring(x,10.97,2.09,.57,7.61,9.06,'chrome')
            m.ring(x,10.97,2.32,.56,6.92,7.99,'hood')
            m.b(x-.91,6.91,10.62,x+.91,10.8,13.72,'rubber')
            m.b(x-.97,7.41,10.46,x+.97,8.23,13.85,'clip',north='blackline')
            m.b(x-.22,8.78,6.83,x+.22,13.16,7.12,'brushed')
            m.b(x-1.96,10.74,6.81,x+1.96,11.24,7.07,'brushed')
        m.b(4.21,5.14,10.78,11.79,14.53,13.77,'dark',north='ribs')
        m.ticket(5.23,12.57,10.47,10.77,15.29,11.05)
        for x in (4.65,11.35):
            m.b(x-.38,3.93,6.31,x+.38,5.63,12.1,'chrome_y')
        m.select('act',True)
        for x in (2.63,13.37):
            m.drum(x,10.97,1.44,9.41,10.37,'rubber','rotor')
            m.drum(x,10.97,.83,8.79,9.78,'clip','pilot')
        m.select('striker',True)
        m.b(2.63,4.06,6.04,13.37,4.57,6.91,'brushed',north='blackline')
        for x in (2.63,13.37):m.drum(x,4.24,.63,5.91,7.07,'rubber','bolt')
    else:
        # Spiral compressor, unmistakably oversized mouth and a finger
        # dial measuring the amount of shouting still permitted.
        m.drum(7.31,10.2,3.41,8.52,14.09,'hood','hole',count=7)
        for j in range(4):
            m.ring(7.31,10.2,2.84+j*.73,.82,7.23-1.34*j,9.23-j*1.34,'brass' if j==3 else 'case')
        for j in range(5):m.b(12.26,8.32+j,7.42,15.62,8.82+j,12.1,'copper')
        m.can(13.98,9.62,1.01,7.01,14.54,'tube',cap='pilot')
        m.b(1.39,7.82,8.03,3.48,9.91,13.87,'brushed',north='bolt')
        m.meter(12.96,13.18,6.74,2.29)
        m.ticket(3.56,4.06,7.82,9.24,6.93,11.78,angle=-22.5)
        m.b(7.44,5.71,7.69,8.51,7.73,9.48,'tape',angle=22.5)
        m.select('act',True)
        m.drum(7.31,10.2,2.37,8.01,8.96,'dark','rotor',count=7)
        m.drum(7.31,10.2,1.12,5.36,8.28,'brass','low')
        m.select('striker',True)
        m.b(1.71,8.47,7.64,2.33,12.41,8.96,'brass')
        m.drum(2,12.19,.77,7.27,9.1,'clip','bolt')
    m.select()
    cartridges(m,3.43,1.94,9.06,1.91,2.52,2.15)
    for x in (3.51,12.49):
        m.b(x-.93,13.23,10.76,x+.93,14.86,13.99,'rubber',north='port')
        m.b(x-.75,14.22,11.24,x+.75,15.43,13.42,'rim',up='off')
        m.select('beacon_a' if x<8 else 'beacon_b')
        m.b(x-.74,14.39,10.36,x+.74,15.31,11.53,'red',north='low',up='@emergency')
        m.select()
    m.sample('sign_live')

def radio(m):
    # The transmission needle turns around (10.67, 5.99). The optional
    # dish, its compensating arm and the bottom live switch are retained.
    m.clean()
    m.strip('act')
    m.select()
    m.rib(1.71,1.79,14.31,14.29,14.42,16,'foot')
    m.rib(2.42,2.77,10.08,13.58,8.94,15.11,'hood')
    m.b(3.43,2.01,8.94,8.46,4.14,10.63,'rubber')
    m.b(3.17,4.42,9.23,7.63,7.93,10.79,'steel',north='mesh')
    m.rib(6.01,8.11,11.67,9.99,13.65,14.78,'brushed')
    m.b(7.16,9.87,9.29,8.84,12.82,12.41,'foot')
    m.b(6.72,10.13,9.01,9.28,12.51,10.78,'dark',north='port')
    if m.nii:
        # Field radio with chin brackets and spare fuses under bakelite.
        m.rib(1.58,1.64,10.13,14.42,8.57,15.64,'case',.51)
        m.rib(1.46,8.44,11.73,5.61,12.77,15.54,'case')
        for x in (2.14,3.54,4.94):m.b(x-.47,9.05,11.47,x+.47,12.14,12.26,'steel',north='fuse')
        m.b(3.71,4.57,9.02,7.13,5.01,10.11,'pale',north='label')
        m.b(1.16,2.27,8.74,2.29,7.94,13.14,'steel')
        m.b(1.01,2.97,8.37,2.23,7.21,9.78,'rubber',north='ribs')
        m.b(13.71,2.12,8.88,14.84,7.79,13.24,'steel')
        m.b(13.99,2.83,8.42,15.11,7.03,9.91,'rubber',north='ribs')
        m.ticket(6.64,4.17,15.94,13.64,7.7,16,'south')
    elif m.gru:
        m.rib(1.67,2.32,9.71,14.33,9.16,14.6,'hood',.91)
        m.rib(2.13,4.03,9.42,7.93,8.49,10.63,'chrome',.58)
        m.drum(5.24,6.23,1.81,8.91,9.71,'rubber','blackline')
        m.drum(5.24,6.23,1.2,8.77,9.51,'chrome','rotor')
        m.b(3.41,8.78,11.81,5.81,12.94,14.69,'chrome_y',north='blackline')
        for x in (1.68,14.32):
            m.can(x,11.97,.91,3.08,8.01,'rubber',cap='brass')
            for y in (3.4,6.84):m.b(x-1,y,10.91,x+1,y+.75,13.03,'chrome',north='bolt')
        m.ticket(5.16,8.18,15.89,10.84,11,16,'south')
    else:
        m.b(3.74,4.53,8.99,7.13,7.95,9.81,'brass',north='trace')
        m.valve(5.49,6.11,8.39,1.37,'clip','bolt')
        m.can(2.09,10.57,.82,3.01,10.93,'tube',cap='low')
        for y in range(3,10):
            m.b(.97,y,9.51,3.31,y+.39,11.65,'copper')
        m.b(12.37,3.11,10.67,14.71,12.27,13.14,'brass',east='fuse')
        m.ticket(9.46,8.37,10.34,14.75,11.31,10.87,angle=-22.5)
        m.b(11.45,10.46,10.24,12.68,11.78,10.77,'tape')
    m.drum(10.67,5.99,2.82,9.09,10.75,'rim','steel',count=7)
    m.drum(10.67,5.99,2.38,8.88,9.29,'rubber','scale',count=7)
    m.select('act',True)
    m.b(10.55,5.81,8.51,10.79,8.03,8.78,'red')
    m.fasten(10.67,5.99,8.41,.4,'dark')
    m.sample('sign_live')

def sequence(m):
    m.clean()
    m.strip('act')
    m.select()
    # I and II feed from opposing sides; the paired bus bars, bridging
    # carriage and three notches follow the physical relay outputs.
    m.rib(.91,1.52,6.43,15.09,14.31,15.62,m.pick('case','hood','case'),.61)
    m.b(3.44,2.54,15.52,12.56,12.51,16,'steel',south='mesh')
    for x in (.46,14.11):
        m.b(x,4.13,8,x+1.42,11.74,13.28,'rubber',west='port',east='port')
    m.b(5.19,1.66,3.37,10.81,4.42,7.22,'foot',north='rubber')
    m.rib(4.09,4.24,3.17,11.91,9.97,6.61,'dark')
    for x in (5.4,10.6):
        m.spindle(x-.21,4.45,2.79,x+.21,9.82,3.16,'brass')
        for y in (5.18,6.76,8.35):m.b(x-.62,y,2.76,x+.62,y+.47,3.71,'brushed',north='bolt')
    if m.nii:
        # Relay rack with two mica windows and cable identification.
        m.rib(1.52,4.53,4.41,14.48,13.57,8.92,'case')
        for x in (2.77,13.23):
            m.b(x-1.11,3.21,3.12,x+1.11,12.92,5.42,'rim',north='vent')
            for y in (5.44,9.17):m.b(x-.72,y,2.91,x+.72,y+2.86,3.68,'brushed',north='fuse')
        m.ticket(4.71,10.07,3.37,11.29,13.46,5.89)
        m.b(2.13,13.84,7.73,13.87,14.61,12.83,'brushed',up='ribs')
    elif m.gru:
        m.rib(1.0,2.06,5.55,15,13.65,14.91,'steel',1.72)
        for x in (2.68,13.32):
            m.can(x,5.32,1.74,3.01,12.22,'chrome_y',steps=7)
            for y in (3.77,7.51,10.04):m.b(x-1.82,y,3.48,x+1.82,y+.71,7.37,'rubber',north='blackline')
            m.drum(x,11.97,1.67,3.49,6.77,'chrome','rotor')
        m.ticket(5.14,10.13,5.17,10.86,12.98,6.49)
        m.b(3.27,13.65,5.34,12.73,14.78,12.76,'chrome',up='vent')
    else:
        for x in (2.78,13.22):
            m.can(x,4.74,1.12,3.37,13.43,'clip',cap='pilot')
            for y in (3.12,4.04,5,6.03,8.52,9.56,10.61,11.65,12.68):
                m.b(x-1.43,y,3.18,x+1.43,y+.53,6.89,'copper')
        m.meter(7,12.35,4.32,2.84)
        m.b(5.86,10.44,4.91,8.11,14.26,7.13,'hood')
        m.ticket(9.29,10.43,3.12,14.46,13.12,5.39,angle=22.5)
        m.b(10.11,11.97,3.04,11.04,14.51,4.41,'tape',angle=22.5)
    m.b(7.71,4.25,2.88,8.29,9.94,3.31,'rim')
    m.select('act',True)
    m.b(4.77,6.43,2,11.23,7.41,3.24,'brass',north='brushed')
    m.b(6.04,6.13,1.53,9.96,7.71,2.69,m.pick('rubber','clip','red'),north='latch')
    for x in (5.52,10.48):m.fasten(x,6.93,1.84,.34)
    for n in range(3):
        m.select('relay_'+str(n))
        y=5.52+n*1.36
        m.b(4.99,y-.25,1.84,6.13,y+.25,2.14,'red',north=('off','led','on')[n])
    m.sample('sign_live')
