"""Visible second stages, all turned by the main crankshaft.

Retain the starter, fuel door, side contact, camshaft, conrod pin and gauge
datums. The turbo models use a separate set of heads and guards so the
upgraded machine can be identified without reading anything.
"""
from atelier17 import *

def turbine(m,x,y,r,z,name):
    # A thin impeller in its own stamped housing. A single painted tip
    # makes the spin-down easy to follow under the guard.
    m.select(name,True)
    for j in (0,-45,45):
        m.b(x-.136*r,y-r,z+.006*j/15,x+.136*r,y+r,z+.17*r,'brushed' if j else 'pale',angle=j)
    m.b(x-r,y-.126*r,z+.014,x+r,y+.126*r,z+.165*r,'rim')
    m.b(x-.137*r,y+.66*r,z-.026,x+.137*r,y+.978*r,z+.075,'clip')
    m.drum(x,y,.34*r,z-.117*r,z+.19*r,'nickel','bolt',count=3)
    m.select('body',True)

def radiator(m):
    # Cast tunnel, open space over the flywheel and a raised fan on the
    # outside cheek. The louvres are hung by the top edge of each blade.
    m.remove(lambda e:e['to'][0]<14.51 and e['from'][1]>12.33 and e['from'][2]<4.71)
    m.b(1.11,4.87,2.52,2.46,12.88,11.06,'hood',west='ribs')
    m.b(.28,6.11,5.49,1.58,9.81,10.36,'steel',west='mesh')
    m.b(.63,9.51,3.54,1.92,13.43,11.47,'brushed',west='vent')
    m.b(1.71,3.05,3.83,3.19,7.36,9.57,'steel',angle=22.5)
    m.b(4.5,12.53,2.13,13.66,15.48,5.32,'dark',north='mesh')
    m.b(4.61,12.38,1.34,13.84,12.93,4.45,'nickel')
    m.b(4.74,15.45,1.14,13.87,15.93,5.13,'hood',up='ribs')
    m.b(5.24,12.48,1.01,5.74,15.83,4.47,'hood')
    m.b(13.45,12.37,.91,14.01,15.79,4.43,'steel')
    m.drum(2.69,13.43,2.49,1.28,7.18,'hood','mesh',count=7)
    m.ring(2.69,13.43,2.21,.53,.42,2.33,'brushed')
    m.b(.72,12.59,1.13,1.85,13.56,4.47,'hood')
    m.b(3.44,12.11,4.66,6.21,15.06,5.81,'case')
    turbine(m,2.69,13.43,1.84,.77,'assist')
    for j in range(3):
        m.select('gill'+str(j),True)
        y=15.48-.83*j
        m.b(5.77,y-.79,1.34,13.42,y,1.57,'case' if j!=2 else 'hood',up='nickel')
        m.b(5.81,y-.75,1.23,13.39,y-.62,1.41,'brushed')
    m.select('body',True)
    # Steam line to the header. The knurled cap and four removable
    # clips remain on the stationary part when the blades open.
    for y in (13.18,15.31):
        for x in (5.46,13.72):m.fasten(x,y,.72,.23,'steel')
    m.can(30.58,9.54,1.24,9.27,14.17,'steel',cap='brass')
    m.can(30.58,9.54,1.08,14.11,15.16,'rubber',cap='latch')
    for y in (11.94,13.68):
        m.rail(26.63,30.77,y,9.52,.38,'copper')
    # A transport rail, enamel corners and overlapping, ribbed shields.
    m.b(20.24,12.58,1.33,30.54,13.01,3.72,'case')
    m.b(20.63,9.96,.79,30.58,10.33,2.67,'brushed')
    m.b(30.01,4.02,1.65,30.82,13.44,4.37,'hood',east='tape')
    m.b(20.21,9.71,1.52,20.72,13.38,3.16,'rim')
    for y in (6.24,8.41):m.rail(27.27,30.41,y,1.48,.29,'steel')

def jets(m):
    # A pair of contra-rotating superchargers with deep intakes instead
    # of the low valve box above the flywheel of the smaller set.
    m.remove(lambda e:mid(e)[0]>=17.48 and e['from'][1]>=12.46)
    for i,x in enumerate((19.92,25.17)):
        y=13.29
        m.drum(x,y,2.57,2.39,11.74,'hood','dark','vent',count=7)
        m.drum(x,y,2.26,10.72,13.85,'rubber',None,'mesh')
        m.drum(x,y,2.28,1.627,3.63,'steel','mesh',count=7)
        m.ring(x,y,2.37,.55,.991,2.49,'chrome')
        m.ring(x,y,2.13,.24,.973,1.83,'rubber')
        for z in (4.72,10.77):
            m.drum(x,y,2.65,z,z+.43,'brushed',count=5)
        turbine(m,x,y,1.92,1.205,'assist' if i==0 else 'opposed')
    m.b(17.23,12.42,4.48,27.92,13.82,12.31,'case',up='mesh')
    m.b(27.82,9.45,1.42,30.98,14.72,5.98,'steel',north='ribs')
    m.b(28.21,14.53,1.76,30.59,15.26,5.77,'brushed',up='vent')
    m.b(27.71,10.04,1.24,31.11,10.82,6.21,'clip')
    m.b(28.61,11.02,1.18,30.03,14.08,2.89,'rubber',north='vent')
    # Two intake ducts taper into one armoured flame trap around the
    # hopper. The whistle and the black turbine below remain exposed.
    m.rail(.41,5.42,8.34,8.84,3.64,'dark','mesh')
    m.rail(.14,1.39,8.34,8.84,3.26,'chrome','ribs')
    m.b(.72,6.49,2.81,4.71,12.09,6.74,'steel',west='vent')
    m.b(1.17,11.48,3.23,5.03,13.81,8.51,'hood',angle=-22.5)
    m.b(2.11,12.48,3.61,5.79,14.91,7.38,'case',up='mesh')
    m.b(1.43,6.43,1.63,4.77,11.83,4.62,'rubber',north='mesh')
    for j in range(4):
        m.b(1.47,6.68+j*1.29,1.21,4.59,7.12+j*1.29,2.14,'chrome',angle=22.5,axis='x')
    m.b(1.12,5.76,1.11,1.69,12.38,4.89,'steel')
    m.b(4.44,6.14,1.12,4.91,12.19,3.07,'brushed')
    m.b(1.08,5.21,1.32,5.41,6.46,4.66,'hood',north='tape')
    for y in (6.25,11.86):m.fasten(1.42,y,.96,.29,'clip')
    # Split canopy frames the driver's face.
    m.rail(11.02,18.1,13.49,1.03,.29,'steel')
    m.b(11.24,13.67,.88,17.74,14.61,1.97,'hood',north='tape')

def overdose(m):
    # A ridiculous hand-assembled booster. The winding hugs the
    # right flank; the escapement on the front shares the camshaft.
    m.remove(lambda e:e['to'][0]<2.91 and e['from'][1]>3.44 and e['to'][1]<13.69 and e['to'][2]>11.18)
    m.can(2.64,4.92,2.07,5.17,14.49,'glass',cap='pilot',steps=7)
    for j in range(6):
        y=5.81+1.29*j
        m.can(2.64,4.92,2.47,y,y+.61,'brass' if j%2==0 else 'copper',cap='copper',steps=3)
    m.can(2.64,4.92,2.2,13.31,14.44,'hood',cap='green')
    m.can(2.64,4.92,1.67,14.21,15.24,'brass',cap='bolt')
    m.rail(2.49,6.37,15.21,4.93,.48,'wire')
    m.b(5.99,13.42,4.57,6.73,15.39,5.31,'copper')
    m.b(.39,5.12,4.28,.97,13.57,5.66,'clip',west='vial')
    # A clockwork crank on a second vertical plate. Real displacement
    # of the rod and flywheel is drawn at the same phase.
    m.b(9.46,4.42,2.26,16.63,9.62,5.33,'hood',north='mesh')
    m.b(9.76,4.15,1.63,16.21,4.64,3.34,'brass')
    m.b(10.03,4.5,1.91,15.97,9.34,2.48,'rubber',north='chamber')
    for x in (10.13,15.89):
        m.b(x-.36,4.48,1.74,x+.36,9.74,3.56,'copper')
        m.fasten(x,4.83,1.56,.285,'brass','cross')
    m.drum(13.19,7.15,.59,.63,2.78,'brushed')
    m.select('assist',True)
    m.clutch(13.19,7.15,.79,2.07,key='brass',axle='cross')
    m.b(12.88,5.51,.49,13.49,8.82,.81,'clip',angle=45)
    m.fasten(12.2,8.14,.28,.325,'nickel','bolt')
    m.select('opposed',True)
    m.clutch(16.06,5.38,.88,1.33,key='copper',axle='cross')
    m.select('body',True)
    m.drum(16.06,5.38,.56,1.12,3.53,'steel',count=3)
    # The indicator arm on the over-sized ballast stands up under load.
    m.b(1.66,3.17,.97,4.47,11.97,3.19,'case',north='scale')
    m.b(2.06,5.14,.82,4.18,11.68,1.46,'steel',north='vial')
    m.b(1.51,11.68,.37,4.72,12.98,3.69,'brass',north='latch')
    m.b(1.58,3.85,.38,4.69,5.21,3.82,'hood',north='tape')
    for x in (1.84,4.36):m.b(x-.19,4.48,.44,x+.19,12.16,1.69,'chrome')
    m.select('mercury',True)
    m.b(2.2,5.36,.41,4.04,6.45,.95,'clip',north='on')
    m.fasten(3.12,5.94,.28,.37,'brass')

def build(m):
    m.select('body',True)
    (radiator,jets,overdose)[m.i](m)
