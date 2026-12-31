"""Neutral stance, four pairs of legs and their ice points."""
from carving import *

YAW=22.
HEIGHT=6.56
ORIGIN=turn(axis((0,YAW,0)),(-.77,HEIGHT,0))
LEGS={
    # hip, knee, toe, tarsus offset, width
    'L0':((-3.05,4.77,4.263),(-5.764,6.778,5.694),(-6.054,0,9.12),(-1.485,0,.012),1.951),
    'L1':((-4.08,4.731,2.139),(-7.264,6.967,2.423),(-9.885,0,3.54),(-.39,0,.37),1.823),
    'L2':((-4.769,4.767,-.586),(-8.835,6.91,-2.721),(-11.552,0,-3.343),(-.143,0,.39),1.674),
    'L3':((-5.34,5.171,-3.421),(-9.053,7.043,-9.592),(-11.21,0,-12.97),(-.279,0,.08),1.568),
    'R0':((3.071,4.984,4.341),(8.381,7.093,7.395),(10.985,0,9.236),(.63,0,-.043),2.011),
    'R1':((4.216,4.644,2.064),(8.411,6.156,2.922),(10.126,0,2.946),(.21,0,-.168),1.799),
    'R2':((4.769,4.926,-.531),(9.076,7.962,-2.03),(11.632,0,-3.163),(.041,0,-.21),1.678),
    'R3':((5.304,5.21,-3.487),(9.187,6.781,-7.171),(11.261,0,-10.572),(.359,0,-.24),1.624)}
def legs(body):
    for k,(hip,knee,toe,curve,w) in LEGS.items():
        s=-1 if k[0]=='L' else 1
        idx=int(k[1])
        a=body.bone('coxa_'+k,hip)
        d=sub(knee,hip)
        b=a.bone('tibia_'+k,d)
        v=sub(toe,knee)
        midjoint=add(mul(v,.503),curve)
        tipRoot=lerp(midjoint,v,.073)
        c=b.bone('claw_'+k,tipRoot)
        soft=plate('1c1933')
        a.box(soft,ZERO,(w*1.16,w*1.16,w*1.19),(0,-s*18,5),.136)
        a.beam(plate('241e3c'),mul(d,-.044),mul(d,.946),w*.914,w*.995,.892,up=(0,1,0))
        a.beam(plate('31244d'),mul(d,.183),mul(d,.714),w*.947,w*.974,.837,up=(0,1,0))
        a.beam(soft,mul(d,.711),d,w*.784,w*.786,up=(0,1,0))
        # One raised saddle on the knee, a long shin with a single bevel,
        # then a narrowing, dark-rooted ice needle.
        twist=([-14,-2,-1,3] if s<0 else [11,3,-8,5])[idx]
        direction=(0,0,1)
        b.beam(soft,mul(midjoint,-.027),tipRoot,w*.84,w*.792,.71,up=direction,twist=twist)
        b.beam(plate('3f305e'),mul(midjoint,-.253),mul(midjoint,.36),
               w*1.108,w*1.161,tip=1.008,up=direction,twist=twist)
        b.beam(plate('35294f'),mul(midjoint,.355),mul(midjoint,1.027),
               w*.984,w*1.02,tip=.956,up=direction,twist=twist)
        b.beam(plate('281e43'),mul(midjoint,.938),mul(midjoint,1.083),
               w*.931,w*.973,tip=.984,up=direction,twist=twist)
        q=sub(v,tipRoot)
        shard(c,Dye('ffffff','glass',.983,.411),
            [(mul(q,-.188),w*.727,w*.742,0),
            (mul(q,.396),w*.629,w*.619,.537),
            (mul(q,.944),w*.103,w*.105,.929),(q,0,0,1)],
            twist+s*6,.012)
        c.tip=q
