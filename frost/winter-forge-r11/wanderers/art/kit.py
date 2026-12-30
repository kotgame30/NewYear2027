from .mesh import *
sides=[(-1,'r'),(1,'l')]
def pair(x,y,z):return [(s*x,y,z) for s,k in sides]
def tuft(b,m,at,width,h,angle=0,lean=0,thick=.9,tilt=0,tip=.67):
    # Three-level blocky cut feather or fur tuft, flat-ended at the root
    w=width*.5
    b.prism(m,[(-w,0),(w,0),(.9*w,-h*.67),(.49*w,-h*.87),((tip-.96)*w,-h),(-.96*w,-h*.72)],0,thick,(lean,tilt,angle),at)
def frill(b,colors,at,radii,h,num,width,flare,depth=.85,skip=0,jitter=0,step=0):
    # Segmented ring of fur or ruffled feathers descending outwards
    rng=random.Random(741+num+round(at[1]*9))
    for j in range(num):
        t=tau*(j+.5)/num
        if min(t,tau-t)<skip:continue
        pos=add(at,(radii[0]*sin(t),jitter*(rng.random()-.5)+step*cos(t),radii[1]*cos(t)))
        w=width*(1+rng.uniform(-.086,.1));length=h*(1+rng.uniform(-.13,.14))
        tip=rng.uniform(-.18,.18)
        pts=[(-w*.54,0),(w*.54,0),(w*.45,-length*.77),(w*tip,-length),(-w*.5,-length*.84)]
        # Orient an XY silhouette with face normal directed out from body.
        b.prism(colors[j%len(colors)],pts,0,depth,(-flare,degrees(t),0),pos)
def stud(b,m,x,y,z,size=.6):b.box(m,(x,y,z),(size,size,size*.6),(0,0,45))
def band(b,m,start,end,at,h,w,d=None,**opts):
    b.beam(m,lerp(start,end,at-h/2),lerp(start,end,at+h/2),w,d,**opts)
def cuff(b,base,edge,a,z,w,d=None,n=8):
    b.beam(base,a,z,w,d,n=n)
    for h in [0,1]:band(b,edge,a,z,h,.19,w*1.05,(d or w)*1.05,n=n)
def tassel(b,m,edge,at,h,w):
    b.loft(m,[(-h,w*1.24,w*1.24),(-h*.25,w*.65,w*.65),(0,w,w)],at=at)
    b.box(edge,add(at,(0,-h*.25,0)),(w*.82,h*.14,w*.82))
def circle(b,m,at,diameter,depth,r=ZERO,n=10):
    t=turn(axis(r),(0,0,depth/2))
    b.beam(m,sub(at,t),add(at,t),diameter,n=n)
def sword_glint(b,m,origin,h):
    b.star(m,origin,h)
    b.box(hot('fffbe3',1,.7),add(origin,(0,0,.2)),(h*.92,h*.033,.09),(0,0,37))
def trail(b,m,inner,outer,angle,width=86,n=14,offset=0):
    # Long wedge starting at the moving weapon and tapering off into a trail.
    for j in range(n):
        a,beta=[radians(angle+width*q/n)for q in(j,j+1)]
        def v(rad,t):return (rad*cos(t),rad*sin(t),offset)
        e=lerp((inner,outer),((inner+outer)/2,)*2,j/n)
        f=lerp((inner,outer),((inner+outer)/2,)*2,(j+1)/n)
        b.face(m,[v(e[0],a),v(e[1],a),v(f[1],beta),v(f[0],beta)],double=True)
def hand(b,m,edge,width=3.9):
    u=width/4
    b.box(m,(0,0,0),mul((3.72,4.2,3.8),u),b=.52*u)
    for i in range(-1,2):
        b.box(edge,mul((0,i*1.24,1.77),u),mul((3.58,1.1,1.31),u),b=.17*u)
    b.box(m,mul((1.66,1,1.93),u),mul((1.36,2,1.43),u),(0,0,13),.16)
def strapline(b,m,points,w,t=.55):
    for p,q in zip(points,points[1:]):b.beam(m,p,q,w,t)
def buckle(b,at,d=3.2,angle=0,m=gilt):
    mat=axis((0,0,angle))
    for s,k in sides:
        for i in (0,1):
            b.box(m,add(at,turn(mat,(s*d*.49*i,s*d*.49*(1-i),0))),((.53 if i else d+.4),(.53 if not i else d-.1),.6),(0,0,angle))
    b.box(m,add(at,turn(mat,(-.27*d,0,.11))),(d*.53,.32,.5),(0,0,angle))
def plume_snow(b,at,size,count,seed=1):
    rng=random.Random(seed)
    x,y,z=size
    b.box(snow,at,size)
    for j in range(count):
        qx=x*rng.uniform(.14,.46);qz=z*rng.uniform(.22,.6)
        b.box(snow if j%3 else snow2,add(at,(rng.uniform(-1,1)*(x-.8*qx)/2,y*rng.uniform(-.27,.64),rng.uniform(-1,1)*(z-.78*qz)/2)),(qx,y*rng.uniform(.7,1.22),qz))
