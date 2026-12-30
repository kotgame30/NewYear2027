"""Mirrored spectre. The veil, dress panels, loose fingers and floating
mirror fragments all have their own hinges. No flat alpha-cut sprites."""
from .kit import *
tulle=silk('b5c5ed',.29)
fold=silk('d8e6ff',.31)
lace=silk('eef5ff',.66)
weave=['385661','4b6c71','567579','3f5e68','61838a']
eau='7c9b9b'
hem='c9c6d0'
chain=metal('b6abc1')
handblack='1c1c30'
glass=metal('252a41')
night=metal('191829')
spark=hot('c7fffc')
def rose(b,p,w):
    b.box('544a74',p,(1.75*w,1.58*w,1.37*w),(0,0,20))
    for j in range(5):
        a=j*tau/5
        b.box('9172b3' if j%2 else 'b196d5',add(p,(w*.68*cos(a),w*.68*sin(a),.58*w)),(w*.82,w*.96,w*.88),(0,0,degrees(a)+9))
    b.box('d1b3ee',add(p,(0,0,w)),(1.09*w,1.05*w,.71*w),(0,0,25))
    b.box('755786',add(p,(0,.02,1.39*w)),(.63*w,.64*w,.26*w),(0,0,14))
def diamonds(b,key,p,n,d):
    for i in range(n):
        jewel=b.bone(key+str(i),add(p,((i-1)*.84,0,.03*i)))
        h=d+[0,1.58,.72][i]
        jewel.beam(chain,ZERO,(0,-h,0),.21)
        jewel.box(silver,(0,-h,0),(.62,1.14,.59))
def veil(h):
    for j in range(5):
        s=j-2
        tip=h.bone('veil'+str(j),(s*1.53,4.92,-3.27),(32,-s*12,2*s))
        sections=[(0,0,0,1.16),(s*.48,-6,-2.14,1.96),(s*.68,-12,-3,2.52),(s*1.16,-18,-4.21,2.83)]
        for t in range(2):
            for i,((x,y,z,w),(X,Y,Z,W)) in enumerate(zip(sections,sections[1:])):
                e=(-1)**t
                a=(x,y,z+1);b=(x+e*w,y,z);c=(X+e*W,Y,Z);d=(X,Y,Z+1)
                tip.face(tulle if t==0 else fold,[a,b,c,d],double=True)
                if (abs(s)>1 and s*e>0)or i==0:tip.beam(lace,b,c,.19,.16)
        free=tip.bone('float'+str(j),(s*1.16,-18,-4.21),(21,0,0))
        length=[9,14,16,13,9.42][j]
        for i in range(2):
            e=(-1)**i
            outline=[(0,0,1),(e*2.83,0,0),(e*3.48,-length*.48,-1.69),(0,-length*.48,-.41),
                     (e*2.68,-length*.9,-.35),(e*1.31,-length*.95,-.27),(0,-length,1.76)]
            a,b,c,d,f,g,k=outline
            free.face(fold if i==0 else tulle,[a,b,c,d],double=True)
            free.face(tulle if i==0 else fold,[d,c,f,g],double=True)
            free.face(fold,[d,g,k],double=True)
            free.line(lace,[c,f,g,k],.19)
            free.line(lace,[lerp(c,f,.87),add(g,(0,.64,0)),add(k,(0,.64,0))],.15)
            if abs(s)>1:free.line(lace,[b,c],.2)
            free.box(lace,add(g,(0,0,-.17)),(.52,.53,.42),(0,0,45))
def head(h):
    h.loft(weave[0],[(-4.84,7.23,7.61),(-1,9.78,8.85),(5.27,9.69,8.79),(5.97,7.98,7.89)],square=.46)
    veil(h)
    h.box(night,(0,-.05,4.29),(7.73,10.45,1.37))
    h.box(glass,(0,.41,5.04),(6.05,8.27,.54))
    h.box(night,(0,-4.09,4.66),(3.36,3.54,1.4))
    frame=[(-3.39,4.98,5.37),(3.39,4.98,5.37),(3.39,-3.91,5.37),(1.72,-3.91,5.37),
        (1.72,-5.51,5.37),(-1.72,-5.51,5.37),(-1.72,-3.91,5.37),(-3.39,-3.91,5.37),(-3.39,4.98,5.37)]
    h.line(iron,frame,.88,.79)
    h.line(chain,[add(p,(0,0,.42))for p in frame],.44,.36)
    for i in range(3):h.box(ice('9c9cc5',.14),(-1.47+.61*i,2+.62*i,5.34),(.41,2.6,.12),(0,0,-36))
    fissure=h.bone('crack')
    fissure.line(silver,[(-3,-3.1,5.49),(-.73,-1.29,5.49),(-.41,-.49,5.49),(.52,.07,5.49),(.37,.45,5.49),(2.14,1.48,5.49),(3,2.47,5.49)],.151,.179)
    fissure.line(chain,[(-.54,-1,5.52),(-.56,-1.83,5.52),(-1,-2.68,5.52)],.093)
    fissure.line(chain,[(2,1.4,5.52),(1.36,2.1,5.52),(1.94,3.07,5.52)],.096)
    h.box(iron,(0,5.47,2.38),(10.07,1.28,5.56),b=.31)
    h.box(silver,(0,5.66,5.03),(9.31,.53,.98))
    for s,k in sides:
        h.box(chain,(s*1.03,6.53,4.56),(1,2.13,1.33))
        h.box(silver,(s*1.63,6.3,4.84),(.5,1.26,.94))
        rose(h,(s*4.6,2.58,4.35),1.33)
        rose(h,(s*5.79,1.49,3.52),.81)
        diamonds(h,'tear'+k,(s*5.07,1,4.82),3,2.32)
        plume_snow(h,(2.57*s,6.23,.26),(4.36,.71,6.93),5,7+s)
    h.box(silver,(0,6.47,5.47),(1.21,3.77,1.26),b=.22)
    h.jewel(iron,(0,4.85,5.84),1.22)
    h.jewel(cyan,(0,5.01,6.3),.78)
    h.box(hot('aefdf4',.77),(0,6.21,6.18),(.39,1.98,.31))
def shard(parent,i,at,pts,r):
    b=parent.bone('glass'+str(i),at,r)
    b.prism(metal('51617e'),pts,0,.62)
    b.prism(metal('324161'),[(x*.9,y*.91)for x,y in pts],.36,.19)
    b.line(chain,[(x,y,.11)for x,y in [*pts,pts[0]]],.3,.83)
    a,c=pts[:2]
    b.beam(snow,(a[0],a[1]+.37,.1),(c[0],c[1]+.37,.1),.54,1)
    if i==1:
        for x in [-1,1]:
            b.box(hot('72fbf7',1,.29),(x,.42,.55),(1.7,1.63,.32))
            b.box(cyan,(x,.42,.76),(.69,.85,.39))
            b.box(white,(x,.42,.96),(.41,.54,.27))
    else:
        b.beam(ice('9ed3e7',.51),(-1,-1.3,.51),(1,1.63,.51),.45,.23)
def dress(hips):
    d=hips.bone('dress',(0,.8,0),(16,0,0))
    d.loft(weave[0],[(-16,15.48,15.5,-1),(-9,13,13.3,-.48),(0,7.01,7.02)])
    # Individual torn gores with a scalloped border. Inner layer dissolves
    # into detached prisms of ice so there are no feet under the dress.
    for i in range(15):
        a=i*tau/15
        h=19.75-(cos(a)*2.71)+sin(8*a)*2.32
        g=d.bone('fold'+str(i),(sin(a)*2.95,-.09,cos(a)*3.27),(-19,degrees(a),0))
        tip=.47+sin(7*a)*.39
        g.prism(weave[i%5],[(-1.39,0),(1.39,0),(2.42,-.75*h),(2.1,-.97*h),(-.82,-h),(-2.31,-h*.87)],0,1.14)
        g.beam(eau,(-.27,-1,.53),(.44,-h*.87,.58),.41,.4,1.74)
        for t in [-1,1]:
            x=t*1.11;y=-h*(.93+.11*sin(a*4+t))
            g.box(weave[(i+t)%5],(x,y+.77,-.27),(2.27,4.28,.96))
            g.box(weave[(i+t+1)%5],(x*.87,y-1.42,-.43),(1.29,2.54,.79))
            if i%3==0:
                g.box(hot('7dece1',.91,.54),(x,y-2.33,-.28),(1.23,2.81,.91))
        if i%2==0:
            g.line(hem,[(-2.08,-h*.84,.64),(-.8,-h*.84,.64),(-.32,-h*.91,.64),(1.33,-h*.91,.64),(2.31,-h*.76,.64)],.77,.44)
            g.box(snow2,(-.96,-h*.84,.92),(1.04,.91,.39),(0,0,45))
        if i in (0,1,5,8,11,14):
            g.box(snow,(0,-h*.61,.71),(3.87,.53,.92),(0,0,6))
    for j in range(10):
        a=j*tau/10;h=7.8+3.36*(1-cos(a))
        g=d.bone('flounce'+str(j),(sin(a)*4.01,-.21,cos(a)*4.22),(-28,degrees(a),0))
        g.prism(weave[(j+3)%5],[(-1.47,0),(1.44,0),(3.07,-.82*h),(1.11,-h),(-2.84,-h*.83)],0,.88)
        g.line(hem,[(-2.94,-h*.79,.58),(1.11,-h,.58),(3.01,-h*.8,.58)],.74,.44)
        g.beam(eau,(-1.1,-.3,.42),(-1.96,-h*.73,.51),.36,.41,1.52)
    for j in range(11):
        a=j*tau/11
        g=d.bone('drop'+str(j),(5.83*sin(a),-20.81-2.21*cos(a*3),5.57*cos(a)))
        g.box(hot('85fff8',1,.52),ZERO,(1.12,1.59+.69*sin(2*a),1.06))
        g.box(cyan,(0,-.56,.54),(.92,.24,.21))
def arms(chest):
    for s,k in sides:
        a=chest.bone('arm'+k,(s*4.82,10.64,.1),(0,-s*18,s*(48 if s<0 else 31)))
        a.loft(weave[2],[(-7.62,2.77,3.01),(-2.66,3.54,3.48),(-1.48,4.67,4.71),(1.02,4.79,4.75)])
        a.box(weave[1],(0,.27,0),(4.94,1.96,5.63),b=.42)
        plume_snow(a,(0,1.23,.25),(4.93,.77,5.46),8,s)
        a.beam(hem,(0,-2.36,0),(0,-2.91,0),3.93,n=8)
        f=a.bone('fore'+k,(0,-7.11,.22),(-24 if s<0 else -38,0,s*13))
        f.loft(weave[3],[(-5.78,4.64,4.64),(-3.57,3.82,4.05),(.67,3.09,3.09)])
        f.beam(weave[1],(0,-3.39,0),(0,-2.84,0),4.37,n=8)
        f.box(hem,(0,-5.24,.14),(4.68,.78,4.66),b=.23)
        f.box(snow,(s*1.14,-4.89,.64),(2.84,.77,3.84))
        f.beam(handblack,(0,-5.73,0),(0,-8.32,0),1.81,n=8)
        cuff=f.bone('sleeve'+k,(0,-4.64,0))
        for q in range(-2,3):
            x=q*.83;y=-6.93-q*.3+1.57*cos(q*2.7)
            cuff.beam(weave[q%5],(x,0,1.06),(x*1.33,y,.51),.94,2.74,1.21)
            cuff.box(weave[0],(x*1.31,y-.1,.64),(.87,2.6,.89))
        cuff.box(hem,(-1.74*s,-3.06,2.36),(.75,6.51,.71),(0,0,-s*5))
        g=f.bone('hand'+k,(0,-8.77,.1))
        if s<0:
            g.box(handblack,(.17,0,.03),(3.36,2.81,1.72),b=.29)
            for i,(p,q)in enumerate([((-2.18,-.34,.1),(-3.02,-1.69,.2)),((-3.83,.56,.52),(-4.81,-.33,.81)),((-3.41,2.48,.33),(-4.91,2.05,.48)),((-.71,3.41,.2),(-2.11,4.06,.46))]):
                v=g.bone('finger'+str(i),(-.74,-.69+.66*i,0))
                v.beam(handblack,ZERO,p,.78,.85,.85)
                v.beam(handblack,p,q,.71,.76,.76)
            g.beam(handblack,(.93,.94,.33),(1.91,-1.24,1.36),.96,1.04)
        else:
            hand(g,handblack,night,2.97)
            dagger=g.bone('dagger',(0,.04,.47),(0,0,-14))
            dagger.beam(iron,(0,3.51,0),(0,-3.24,0),.97,.91,n=8)
            for y in (2.59,-2.25):dagger.box(silver,(0,y,0),(1.76,.49,1.44))
            dagger.jewel(silver,(0,3.51,.07),.97)
            dagger.jewel(cyan,(0,3.51,.7),.52)
            dagger.box(chain,(0,-2.77,0),(5.27,.64,1.57),b=.26)
            dagger.jewel(iron,(0,-2.78,.53),1.64)
            dagger.jewel(cyan,(0,-2.78,1.41),.96)
            dagger.beam(hot('4babaa',.61),(0,-3,0),(0,-12.49,0),1.61,.71,.05)
            for u in (-1,1):
                dagger.beam(spark,(.89*u,-3.11,0),(0,-12.47,0),.19,.67,.67)
            dagger.beam(ice('cafffd',.43),(0,-3,.1),(0,-12.72,.1),2.05,1.4,.09)
            trail(dagger.bone('daggerfx'),hot('85fff8',1,.26),9.67,12.41,-89,-96)
def make():
    r=Rig('widow')
    hips=r.root.bone('hips',(0,28.73,0));dress(hips)
    chest=hips.bone('chest',ZERO,(5,0,0))
    chest.loft(weave[1],[(-.78,7.89,6.95),(4.21,6.11,5.77),(8.64,10.57,8.48,.69),(10.69,10.52,7.16),(12.48,6.6,5.41)])
    chest.loft(weave[0],[(11.77,5.76,5),(15.77,5.02,5)])
    for s,k in sides:
        chest.line(hem,[(0,.31,3.42),(0,4.25,3.14),(s*.54,9.33,4.87),(s*4.2,11.67,2.24)],.51,.32)
        chest.beam(eau,(s*2,.81,2.81),(s*3.59,9.16,3.62),.56,.36)
        chest.box(hem,(s*1.15,10.03,4.31),(2.95,.57,.45),(0,s*21,s*14))
    for j in range(3):chest.box(hem,(0,2.64+j*2.67,3.35+j*.69),(1.18,.44,.49))
    hips.loft(hem,[(-.89,9.44,8.97),(.58,9.26,8.46)],r=(0,0,-11))
    rose(hips,(-2.61,.32,4.28),1.61);rose(hips,(-4.12,-.86,3.53),1.08)
    rose(chest,(-3.41,11.32,3.51),1.1);diamonds(chest,'beads',(-3.52,10.26,3.56),3,3.34)
    for i in range(2):
        pts=[(-1.1+j*.74,-.71-j*.41-(2.94+2.31*i)*sin(pi*j/8),4.95+.37*i+2.56*sin(pi*j/8))for j in range(9)]
        hips.line(chain,pts,.24,.25)
        for q in pts:hips.box(silver,q,(.62,.65,.49),(0,0,24))
    head(chest.bone('head',(0,19.36,.41),(0,0,-4)))
    arms(chest)
    bits=hips.bone('mirrors',(13.72,16.12,2.31))
    shard(bits,0,(-1.89,6.35,0),[(-2.93,2.29),(3.09,3.57),(1.72,-1.96),(-3.17,-3.32)],(0,-17,9))
    shard(bits,1,(4.26,.43,0),[(-3,4.65),(3.26,2.01),(2.12,-4.54),(-.22,-5.24),(-3.21,-.33)],(-4,-9,-11))
    shard(bits,2,(-1.52,-3.9,1),[(-1.21,2.72),(2.87,4.19),(1.45,-1.16),(-3.11,-3.66)],(-11,21,6))
    shard(bits,3,(3.18,-9,.35),[(-1.23,1.53),(2.73,2.31),(1.35,-1.45),(-2.31,-2.79)],(3,-16,11))
    return r
