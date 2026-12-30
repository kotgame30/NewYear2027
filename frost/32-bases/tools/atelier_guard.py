"""Mechanical stations on the firing line. Local coordinates in 1/16 block."""
from atelier17 import *
from atelier_bore import pilot_stand

def blank(m):
    pilot_stand(m)
    # The spring only ejects the shaft. With the spindle home the gun still
    # reads like a real gun. The hidden telescoping joints deploy in order.
    m.select('carriage',True)
    m.drum(8,10,1.66,.08,.51,m.pick('steel','blackline','brass'),'collar')
    m.drum(8,10,1.04,-.015,.15,'rubber','hole')
    m.select('squib')
    for j in (0,45):
        for a,b in ((1.86,.53),(.53,1.86)):
            z=-1.24-j*.004-(.06 if a<1 else 0)
            m.b(8-a,10-b,z,8+a,10+b,z+.33,'light',angle=j,shine=True)
    m.drum(8,10,.73,-1.66,.06,'sun','white',count=3,shine=True)
    m.select('spindle')
    m.b(7.5,9.5,-1.68,8.5,10.5,1.1,'steel')
    m.b(7.66,9.66,-3.22,8.34,10.34,-1.55,'chrome')
    m.b(7.47,9.53,-3.4,8.53,10.47,-2.62,'brass')
    m.select('pennant')
    m.b(2.62,7.36,-3.75,13.38,12.71,-3.59,'clip',north='@pennant',south='@pennant')
    for x in (2.43,13.32):
        m.b(x,7.22,-3.82,x+.26,12.8,-3.48,'brass')
    m.b(2.33,12.68,-3.87,13.67,12.87,-3.44,'brushed')
    m.b(7.68,7.22,-3.5,8.32,12.77,-3.28,'steel')
    m.select('head',True)
    if m.nii:
        # Flat spring cage and brass winding key.
        m.b(6.11,13.62,6.41,9.89,14.52,10.6,'hood',up='vent')
        m.b(7.71,14.4,8.59,8.29,15.46,9.14,'steel')
        m.rail(6.18,9.82,15.55,8.85,.45,'brass')
    elif m.gru:
        m.can(8,9.5,2.1,13.52,14.86,'chrome','y','label')
        m.can(8,9.5,1.42,14.82,15.45,'hood','y','bolt')
        for x in (5.9,10.1):m.drum(x,13.31,.8,6.7,10.84,'dark','bolt')
    else:
        for j in range(5):m.b(5.26+j,13.61,7.13,5.75+j,14.86,8.72,'brass',angle=-22.5)
        m.b(5.13,13.73,7.64,11.31,14.1,8.21,'copper')
        m.b(10.82,13.46,7.38,11.79,14.36,8.42,'red')
