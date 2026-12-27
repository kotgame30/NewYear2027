"""Fly bars, mitres and side-wall studies for the smaller rooms.
Coordinates measured in blocks. These assemblies have no block or inventory state.
The map's north wall is at depth 0. Deeper recesses use the existing front beam.
"""
from vignettes import panel
from sets import *

SHOPS='in closet springs supply rubble master fly'.split()
GLASS='stage2 screen secret glass back blind low drop2'.split()
SALONS='wardin hidden board fake keys old drop3'.split()
DRIVES='machine view cat lift metal stone rope orch'.split()
FOYERS='deaf side shortcut stageway ruin store out'.split()
ACTS=SHOPS,GLASS,SALONS,DRIVES,FOYERS

def locate(k):
    # Size, distance inward from the wall, height, beam index, pin offset.
    if k in SHOPS:
        if k in ('closet','fly'):return .823,3.10,4.23,2,1.52
        if k in ('in','master'):return 1,3.039,4.26,2,1.63
        if k in ('springs','rubble'):return 1,3.01,4.25,2,1.36
        return 1,1.273,3.83,0,1.52
    if k in GLASS:
        if k in ('glass','low'):return .788,3.031,4.39,2,1.27
        return 1,3.19,4.39,2,1.27
    if k in SALONS:
        if k in ('keys','old'):return .879,2.776,4.325,2,1.33
        return (.915 if k in ('wardin','drop3','fake') else 1),3.12,4.23,2,1.39
    if k in DRIVES:
        if k in ('lift','orch','metal','rope'):
            return (.764 if k=='orch' else 1),1.18,4.27,0,1.09
        return 1,2.967,4.191,2,1.09
    if k in ('deaf','store','stageway'):return .905,2.83,4.23,2,1.32
    if k=='ruin':return .82,3.46,4.32,2,1.35
    if k=='out':return .688,1.19,4.52,0,1.18
    if k=='shortcut':return .89,2.831,4.22,2,1.93
    return .89,1.24,4.22,0,1.32

def header(k):
    size,depth,y,beam,u=locate(k)
    def sub(v=0,z=0,*,scale=1,**kw):
        return part(k,0,y+v*size,rooms[k][4]-depth-z*size,size=size*scale,**kw)
    frame=sub()
    b=frame.box
    # Copper arms go into the *front* of a solid beam. The signal casings in
    # the machinery galleries are below the lintel and have to remain clear.
    reach=(depth-beam-.5+.019)/size
    height=0
    if k in DRIVES:
        if beam==2 or k in ('lift','orch'):
            height=1.094
            if beam==0:height=1.118
        else:height=.228
    high=k in DRIVES and k in ('lift','orch','cat')
    if high:
        b(0,height,-.064,2.346,.136,.136,STEEL)
    def arm(x,at):
        b(x,at,-reach*.5,.155,.132,reach+.026,BRONZE)
        b(x,at,-reach+.061,.262,.248,.111,WOOD)
        b(x,at,-.086,.199,.191,.164,UMBER)
    if high and k=='cat':arm(0,height)
    else:
        for s in (-1,1):
            # In the lift rooms the bottom of the lintel is the carrying
            # member. Use the same height on both ends, clear of the lamps.
            arm(s*u,height)
    if k in SHOPS:
        marquee(frame,0,0,0,3.46)
        for s in (-1,1):
            b(1.52*s,.018,0,.138,.51,.329,GOLD)
            chain(frame,1.52*s,.05,0,.41)
            diamond(frame,1.52*s,-.49,0,.22)
        if SHOPS.index(k)%2:
            b(0,-.254,-.261,.119,.585,.136,BRONZE)
            b(0,0,-.181,.214,.186,.27,WOOD)
            b(0,-.48,.003,.159,.159,.588,BRASS)
            gear(sub(-.48,.262,mode=3,amount=360,period=162),.463)
        else:
            b(0,-.062,.172,.158,.122,.475,BRONZE)
            b(0,-.189,.341,.118,.282,.112,BRASS)
            spindle(sub(-.71,.341,mode=2,amount=47,period=125,scale=.79),TEAL)
    elif k in GLASS:
        for s in (-1,1):
            b(s*1.36,0,0,1.38,.096,.114,GOLD)
            for j in range(4):
                x=s*(.88+j*.355)
                h=.3+.17*((j+len(k))%4)
                chain(frame,x,0,0,h)
                diamond(frame,x,-h,0,.18+(j%2)*.07)
            # Polished trunnions. Leave a small annular gap between hoops.
            b(0,s*.58,0,.071,.213,.096,BRONZE)
            b(0,s*.631,0,.135,.071,.153,BRASS)
        frame.ring(0,0,0,.72,.126,.115,BRASS,8)
        inner=sub(mode=2,amount=91,period=185)
        inner.ring(0,0,0,.506,.084,.093,FOAM,7)
        inner.box(0,0,0,.046,.999,.046,BRONZE)
        diamond(inner,0,0,0,.45,FIRE)
    elif k in SALONS:
        marquee(frame,0,0,0,4)
        for s in (-1,1):fringe(frame,s*.92,-.13,0,1.81,.49,PLUM,PINK,7)
        b(0,-.137,.172,.152,.108,.441,GOLD)
        b(0,-.258,.322,.111,.285,.121,BRONZE)
        face(sub(-.726,.303,mode=2,period=156,amount=23,scale=.81))
    elif k in DRIVES:
        for s in (-1,1):
            b(s*1.09,.5,0,.22,1.57,.14,SHADOW)
            b(s*1.09,0,0,.314,.154,.18,BRASS)
            b(s*1.09,1.11,0,.26,.139,.222,BRONZE)
            b(s*1.09,1.11,.132,.093,.092,.057,BRASS)
        b(0,0,0,2.52,.11,.14,BRONZE)
        b(0,0,.118,.377,.377,.265,SHADOW)
        gear(sub(0,.22,mode=3,amount=360,period=191),.73,BRASS,STAR)
    else:
        b(0,.016,-.024,5.024,.114,.19,WOOD)
        b(0,.058,.081,5.043,.061,.095,GOLD)
        for s in (-1,1):fringe(frame,s*1.25,0,0,2.52,.69,RED,SCARLET,8)
        b(0,-.318,-.101,.102,.662,.137,BRONZE)
        b(0,-.62,.102,.147,.147,.459,GOLD)
        bird(sub(-.62,.32,mode=1,amount=9,period=127))
    return frame

def bars():
    for rooms_in_act in ACTS:
        for key in rooms_in_act:header(key)
