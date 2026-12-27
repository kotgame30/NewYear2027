"""Practical hardware inside the copper hoist. These pieces are visual only.
They follow the existing deck. No entities, commands, shaft or landing edits.
"""
from sets import *

BLOCK=(30,3,60)
FRONT=1.423
RADIUS=.263
PULLEY=FRONT-RADIUS
HIGH=7.145
CROWN=3.448
START=-18
TRAVEL=21
LENGTH=HIGH-START-CROWN
SUSPENSION=[]
def mounting(x,y,z,drive=0,**kw):
    assert drive in (0,21,22,23)
    q=Part(BLOCK,(24+x,y,57-z),mode=96+drive,**kw)
    SUSPENSION.append(q)
    return q

def headgear():
    # The wooden crosspieces attach to the masonry of the well at Y7, below
    # the existing roof. The axles sit in collars inboard of the rotating sheaves.
    q=mounting(0,HIGH,0)
    b=q.box
    for s in (-1,1):
        for t in (-1,1):
            b(1.047*s,.518,t*.96,.976,.179,.331,UMBER)
            b(1.382*s,.523,t*.96,.238,.316,.428,BRONZE)
            b(1.347*s,.39,t*.96,.239,.107,.342,BRASS)
            b(PULLEY*s,.303,t*1.081,.162,.473,.211,STEEL)
            b(PULLEY*s,.048,t*1.081,.29,.232,.193,GOLD)
            b(PULLEY*s,.018,t*1.184,.203,.177,.063,BRASS)
            b(PULLEY*s,0,t*1.204,.151,.117,.088,BRONZE)
            b(PULLEY*s,.004,t*1.346,.089,.092,.295,STEEL)
            b(.528*s,.458,.977*t,.227,.221,.371,GOLD)
        b(PULLEY*s,0,0,.089,.093,2.139,STEEL)
        b(PULLEY*s,0,0,.151,.201,1.379,BRONZE)
        for t in (-1,1):
            b(PULLEY*s,0,.626*t,.209,.232,.103,BRASS)
            b(PULLEY*s,0,.567*t,.184,.198,.059,SHADOW)
        b(0,.499,.96*s,1.489,.174,.275,CHERRY)
        for j in (-1,0,1):b(.284*j,.434,.96*s,.082,.135,.304,BRONZE)
    b(0,.547,0,.226,.139,2.335,WOOD)
    b(0,.493,0,.32,.249,.333,BRONZE)
    b(0,.362,0,.16,.053,.172,FIRE)

def sheaves():
    for s in (-1,1):
        for t in (-1,1):
            # One turn advances one circumference. Positive platform motion
            # draws the outside of each wheel up and pays out at the inside.
            q=mounting(PULLEY*s,HIGH,FRONT*t,23,amount=s*180/(RADIUS*pi))
            q.ring(0,0,0,.287,.066,.094,BRONZE,7)
            for i in range(8):
                x=.273*cos(i*pi/4);y=.273*sin(i*pi/4)
                q.box(x,y,0,.066,.068,.108,GOLD)
                if i%2:
                    for j in range(4):q.box(x*(.2+.22*j),y*(.2+.22*j),0,.072,.077,.081,BRASS)
            q.box(0,0,0,.191,.183,.126,STEEL)
            q.box(0,0,0,.108,.103,.147,GOLD)
            # Fixed line section with a changing length, never a stretched chain.
            p=mounting(FRONT*s,HIGH,FRONT*t,22,amount=LENGTH)
            p.box(0,-.5,0,.064,1,.056,BRONZE)
            p.box(-s*.024,-.5,-t*.022,.018,1,.021,BRASS)

def cage():
    q=mounting(0,START,0,21)
    b=q.box
    for s in (-1,1):
        for t in (-1,1):
            # Corner tie rods stay clear of all nine boarding positions.
            x=FRONT*s;z=FRONT*t
            b(x,CROWN/2,z,.06,CROWN,.063,BRONZE)
            b(x-.026*s,CROWN/2,z-.027*t,.021,CROWN,.021,BRASS)
            for h in (.115,CROWN-.107):
                b(x,h,z,.129,.19,.127,UMBER)
                b(x,h-.087,z,.135,.055,.132,BRASS)
                b(x,h+.092,z,.138,.059,.139,GOLD)
            for h in (.494,.593,2.861,2.971):
                b(x,h,z,.086,.041,.087,BRASS)
            b(x,CROWN,z,.121,.136,.128,GOLD)
            b(x,CROWN+.084,z,.099,.085,.097,UMBER)
        # Flying transoms around a square of open sky.
        b(0,3.389,s*FRONT,2.791,.159,.119,CHERRY)
        b(s*FRONT,3.388,0,.119,.155,2.793,CHERRY)
        b(0,3.299,s*FRONT,2.808,.041,.133,BRASS)
        b(s*FRONT,3.299,0,.135,.042,2.814,BRASS)
        for t in (-1,1):
            b(s*1.247,3.343,t*FRONT,.143,.137,.134,BRONZE)
            b(s*FRONT,3.342,t*1.247,.136,.14,.133,BRONZE)
        b(s*.804,3.395,0,.1,.097,2.768,BRONZE)
        b(0,3.371,s*.791,2.798,.076,.099,BRONZE)
        for t in (-1,1):b(s*.805,3.324,t*.789,.164,.078,.164,BRASS)
        b(0,3.344,s*FRONT,.581,.161,.129,BRONZE)
        b(0,3.347,s*1.352,.374,.076,.056,GOLD)
        b(s*FRONT,3.342,0,.13,.166,.585,BRONZE)
        b(s*1.357,3.346,0,.048,.077,.381,GOLD)
        # Low copper edging. No transverse bar across the (+X) open side.
        b(0,.051,s*1.473,2.868,.089,.047,BRONZE)
        b(0,.108,s*1.472,2.87,.041,.045,GOLD)
    b(-1.472,.047,0,.048,.078,2.838,BRONZE)
    b(-1.47,.109,0,.045,.044,2.844,GOLD)

def make():
    headgear();sheaves();cage()
