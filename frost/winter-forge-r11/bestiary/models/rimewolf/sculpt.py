"""Hoarfrost wolf. +Z points along the muzzle, +Y up, 24 units per block."""
from pathlib import Path
import sys
if not (Path(__file__).parent/'art'/'mesh.py').is_file():
    sys.path.insert(0,str(Path(__file__).resolve().parents[3]/'wanderers'))
from art.mesh import *

# Pigments are also masks for the local-space fur painter.
PITCH=Dye('191e35');EBONY=stone('100f20');NOSE=stone('211e30')
INK=Dye('252d49');NIGHT=Dye('303958');SLATE=Dye('424f76')
STEEL=Dye('6277a1');RIME=Dye('91a6cf');DOVE=Dye('bbcae6')
WHITE=Dye('e5e6f4');PEARL=Dye('f6eff6');LILAC=Dye('b5acc9')
RIBS=Dye('475786');MASK=Dye('425377');BRUSH=Dye('3d486f')
WINE=Dye('401d37');ROSE=Dye('9a4f6b')
FROST=hot('85d6ff',.52);GLEAM=hot('a8f4ff',.84);PALE=hot('ecfeff',.971)
LAKE=hot('3aa4ef',.84);ICE=hot('87c4fc',.361);GLASS=hot('618eda',.25)
FANG=hot('b8e4ff',.389);SNOWCAP=hot('dcefff',.642)
SIDES=[(1,'l'),(-1,'r')]
SPINE=(0,15.81,0)
HEAD=(.19,13.017,19.443)
HAUNCH=(0,17.432,-10.751)
TAIL0=(0,18.149,-13.216)
PAWS=[(s,f,('fore' if f==1 else 'hind')+'_'+name) for s,name in SIDES for f in (1,-1)]
def silhouette(b,m,rows,cap=None):
    """Octagonal cross sections normal to Z, with explicit angular breaks."""
    def row(z,y,w,h,corner=.176,x=0):
        a=w/2;c=h/2;k=corner*min(w,h)
        return [(x+dx,y+dy,z)for dx,dy in [(-a+k,c),(a-k,c),(a,c-k),(a,-c+k),
                    (a-k,-c),(-a+k,-c),(-a,-c+k),(-a,c-k)]]
    b.solid(m,[row(*r)for r in rows],cap=cap)

def tuft(b,m,p,q,w,h,roll=0,tip=.058,axis0=(1,0,0),cap=None):
    """Tapered lock of fur. A hard ridge in the upper third catches the rim light."""
    d=unit(sub(q,p));n=unit(cross(d,axis0));u=unit(cross(n,d))
    a=radians(roll);u,n=add(mul(u,cos(a)),mul(n,sin(a))),add(mul(n,cos(a)),mul(u,-sin(a)))
    def row(t,k):
        c=lerp(p,q,t)
        return [add(c,add(mul(u,x*w*k),mul(n,y*h*k)))for x,y in
             [(-.48,.25),(-.057,.51),(.5,.314),(.5,-.29),(.111,-.5),(-.48,-.307)]]
    b.solid(m,[row(0,.82),row(.321,1),row(1,tip)],cap=cap)
def slab(b,m,points,d,r=ZERO,at=ZERO):
    b.prism(m,points,0,d,r,at)
def head_mesh(h):
    # The upper muzzle is continuous with the stop, while the jaw pivots below it.
    silhouette(h,MASK,[(-5.347,.21,6.11,7.36),(-2.093,.138,11.419,10.664),
                (2.861,.282,11.639,9.443),(5.475,.018,8.678,7.318),(6.182,-.419,6.078,4.981)])
    silhouette(h,NIGHT,[(-3.92,3.05,7.715,3.564),(1.478,3.216,9.061,4.732),
                         (5.217,2.053,6.89,3.338),(6.348,1.52,2.942,2.704)])
    # Flat central dark blaze reaching down between the eyes.
    silhouette(h,SLATE,[(4.035,1.612,4.332,4.704),(5.966,.88,2.729,4.031),(6.862,.147,2.07,2.314)])
    silhouette(h,WHITE,[(1.94,-1.7,7.634,4.033),(5.816,-1.714,5.769,3.016,.139),
                         (8.384,-2.028,4.478,2.432,.158),(10.829,-2.385,3.501,1.973,.141)])
    silhouette(h,STEEL,[(4.617,-.159,4.268,1.924),(6.27,-.364,3.088,1.612),
                         (9.752,-1.429,2.096,1.142),(10.845,-1.692,2.156,1.04)])
    silhouette(h,NOSE,[(10.114,-2.101,2.619,1.684),(10.934,-2.287,2.873,1.722,.122),
                        (11.717,-2.541,2.228,1.291,.149)],EBONY)
    for s,k in SIDES:
        h.box(EBONY,(s*.763,-2.364,11.661),(.512,.42,.251),(9,9*s,0),b=.061)
        # Angled eye panels face both forward and out, below a low ridged brow.
        face=(s*3.017,.256,5.985);ori=(0,25*s,0)
        eye=h.bone('eye_'+k,face,ori)
        def panel(m,bottom,top,left,right,depth,z):
            eye.prism(m,[(s*left,bottom-.283),(s*right,bottom+.414),
                         (s*right,top+.543),(s*left,top-.444)],z,depth)
        panel(PITCH,-.756,1.02,-1.988,2.014,.723,-.318)
        panel(EBONY,-.704,.834,-1.579,1.721,.403,.126)
        panel(LAKE,-.741,.785,-1.036,.864,.141,.336)
        panel(GLEAM,-.619,.625,-.9,.574,.153,.391)
        eye.box(PALE,(-s*.314,-.166,.484),(.61,.67,.085))
        upper=h.bone('brow_'+k,face,ori)
        slab(upper,NIGHT,[(s*-1.787,.263),(s*1.765,1.286),(s*1.864,2.394),
                   (s*-1.313,2.11)],1.002,at=(0,0,.068))
        upper.beam(SLATE,(-1.72*s,1.367,.332),(1.846*s,2.105,.171),1.513,.796,tip=.831)
        # Cheek flares, ivory whisker pads and lower cheek fringe.
        h.beam(WHITE,(1.93*s,-1.429,6.11),(s*5.061,-.959,3.988),1.482,1.631,tip=1.081)
        for col,p,q,w,dep,roll in [
             (SLATE,(4.272,1.656,1.711),(6.131,2.801,-4.143),3.755,3.009,27),
             (RIME,(4.567,.321,2.501),(7.7,.807,-2.223),2.56,2.264,12),
             (PEARL,(4.321,-.956,3.534),(7.918,-.587,-1.457),3.327,2.782,14),
             (WHITE,(4.504,-1.856,3.249),(7.611,-2.729,-1.511),3.39,3.126,28),
             (DOVE,(3.794,-2.91,2.978),(6.843,-4.702,-1.114),3.258,2.861,21),
             (STEEL,(3.353,-3.071,.98),(5.64,-5.398,-3.773),3.356,3.013,22)]:
            tuft(h,col,(s*p[0],*p[1:]),(s*q[0],*q[1:]),w,dep,roll*s,.388)
        # Triangular ears. The light inner fur is set into angular outer rims.
        ear=h.bone('ear_'+k,(s*3.614,3.719,.569))
        def shell(m,levels):
            ear.solid(m,[[(s*(x+dx),y,z+dz)for dx,dz in [(-w,d),(w,d),(w,-d),(-w,-d)]]
                         for y,x,z,w,d in levels])
        shell(NIGHT,[(-.63,0,0,2.114,2.019),(2.681,.387,-.428,1.93,1.687),
                    (4.729,.391,-.654,1.291,1.426),(8.017,.473,-1.073,.717,.997)])
        shell(INK,[(-.117,-.223,.914,1.531,1.251),(3.217,.041,.219,1.411,1.172),
                   (7.569,.489,-.899,.54,.882)])
        shell(LILAC,[(.268,.039,2.255,1.437,.062),(2.288,.114,1.714,1.24,.096),
                    (3.517,.202,1.39,.964,.065),(6.331,.373,.551,.447,.072)])
        shell(WHITE,[(.516,-.146,2.274,.733,.072),(2.467,-.054,1.716,.592,.073),
                     (3.491,.146,1.43,.307,.073)])
        tuft(ear,SLATE,(s*1.264,.214,-.299),(s*1.94,3.756,-2.352),1.834,1.643,s*13,.365)
        # A long ice canine, a short canine and two back teeth.
        for i,(z,w,l) in enumerate([(9.988,.692,2.104),(8.252,.711,1.662),(6.769,.426,.541),(5.995,.437,.488)]):
            x=s*(1.599+(10.021-z)*.267)
            h.beam(FANG,(x,-3.001,z),(x+s*.058,-3.134-l,z-.276),w,w,tip=.266)
            h.beam(SNOWCAP,(x,-3.118,z+.079),(x+s*.047,-3.091-.749*l,z-.139),w*.726,w*.981,tip=.424)
    h.bone('breath',(0,-2.578,11.728)).box(EBONY,(0,-.077,-.115),(.857,.49,.263),b=.073)
    jaw=h.bone('jaw',(0,-2.857,3.281))
    silhouette(jaw,WHITE,[(-1.06,-.67,6.21,2.73),(.846,-.792,5.84,2.386),
                         (4.033,-1.113,3.899,1.719),(6.886,-1.229,2.634,1.443)])
    silhouette(jaw,PITCH,[(.13,-.061,5.958,1.315),(2.724,-.223,4.568,1.043),
                         (6.846,-.711,2.621,.603)])
    jaw.box(WINE,(0,.022,2.103),(3.551,.617,3.147),(6,0,0),b=.08)
    jaw.box(ROSE,(0,-.013,4.495),(1.967,.412,2.879),(9,0,0),b=.096)
    for s,k in SIDES:
        for i in range(3):
            jaw.beam(WHITE,(s*(1.97-i*.23),-.299,2.107+i*1.166),
                     (s*(1.94-i*.23),.53-i*.129,1.991+i*1.166),.321,.48,tip=.322)
    h.box(WINE,(0,-2.574,3.869),(5.119,1.925,2.474),b=.197)

def crystal(b,z,y,dz,dy,width,scale):
    # A thin swept diamond, cut on both faces around two recessed facets.
    for s,k in SIDES:
        outline=[(0,0),(.335*dz-width*.51,.58*dy), (dz,dy),(.702*dz+width*.62,.38*dy)]
        def v(zy,x):
            zz,yy=zy
            return (s*scale*x,y+yy,z-zz)
        c=(.5*dz,.492*dy)
        pol=[v(p,.371)for p in outline]
        inner=[v(lerp(p,c,.172),.516) for p in outline]
        center=v(c,.787)
        for i in range(4):
            mat=[FROST,SNOWCAP,PALE,ICE][i]
            b.face(mat,[pol[i-1],pol[i],inner[i],inner[i-1]],(s,0,0))
            b.face([GLASS,ICE,FROST,ICE][i],[inner[i-1],inner[i],center],(s,0,0))
            b.face(mat,[pol[i-1],pol[i],v(outline[i],0),v(outline[i-1],0)],sub(mid([pol[i-1],pol[i]]),v(c,0)))
def torso(b):
    def rel(p):return sub(p,SPINE)
    def back(rows,m=RIBS):
        silhouette(b,m,[(z,y-SPINE[1],w,d,c)for z,y,w,d,c in rows])
    back([(-16.339,17.521,6.12,6.87,.22),(-13.912,17.211,10.169,10.165,.192),
          (-10.264,17.167,11.58,11.621,.207),(-5.71,17.07,10.59,10.487,.203),
          (-.993,16.33,10.72,10.99,.186),(5.186,15.67,12.524,12.763,.182),
          (9.251,15.411,12.346,13.794,.208),(12.611,15.058,10.129,11.857,.227),
          (14.69,14.627,8.094,9.614,.23)])
    # Flat, overlapping guard hairs break the contours of the haunches.
    for s,_ in SIDES:
        def rake(m,p,q,w,h,ang=0,tip=.07):
            tuft(b,m,rel((s*p[0],*p[1:])),rel((s*q[0],*q[1:])),w,h,ang*s,tip)
        rake(NIGHT,(1.913,20.79,-7.276),(2.822,22.941,-14.279),4.372,1.947,11)
        rake(SLATE,(4.063,19.442,-8.746),(5.081,18.781,-16.417),2.13,3.669,4)
        rake(STEEL,(4.477,16.091,-10.209),(5.459,13.043,-16.421),2.314,3.426,21)
        rake(SLATE,(3.638,19.424,6.861),(4.961,19.111,-.727),3.216,3.589,29)
        rake(INK,(2.745,21.208,8.172),(3.262,22.395,-2.974),3.465,1.84,16)
    # A one-pixel ribbon of hoarfrost following the true height of the back.
    ridge=[(3.84,22.072,.141),(1.72,22.079,.896),(-.49,21.95,.907),
           (-2.47,22.111,.012),(-4.42,22.356,-.092),(-5.91,22.423,.792),
           (-7.16,22.665,.794),(-8.863,22.971,-.036),(-10.616,23.08,-.143),
           (-11.81,22.861,.563),(-13.419,22.482,.564),(-14.69,21.844,0)]
    points=[rel((x,y,z))for z,y,x in ridge]
    for i,(p,q) in enumerate(zip(points,points[1:])):
        b.beam(ICE if i%4==0 else FROST,p,q,.921,.231,up=(0,1,0))
        b.beam(GLEAM,add(p,(0,.131,0)),add(q,(0,.13,0)),.414,.083,up=(0,1,0))
    # Heavy layered ruff. The shoulder crest remains rooted on the moving thorax.
    back([(2.471,17.7,8.494,8.063,.17),(6.823,16.193,13.532,13.886,.216),
          (10.663,15.927,14.163,14.248,.233),(13.494,15.247,12.165,13.272,.219)],RIBS)
    for s,_ in SIDES:
        for col,p,q,w,d,r in [
          (NIGHT,(2.226,21.72,11.33),(3.105,23.527,2.669),4.448,3.468,9),
          (SLATE,(4.257,20.173,11.048),(5.612,20.854,3.242),3.817,4.163,9),
          (STEEL,(5.328,17.736,10.387),(7.961,15.116,2.317),3.52,4.604,14),
          (RIME,(5.782,15.661,8.412),(8.419,11.021,1.168),3.444,3.986,16),
          (DOVE,(5.628,13.882,8.254),(7.933,9.688,3.347),3.817,3.384,14),
          (RIME,(5.891,14.442,10.62),(8.236,9.443,5.975),3.647,3.984,8),
          (WHITE,(5.797,14.486,12.224),(7.722,10.505,8.447),3.57,3.678,4),
          (DOVE,(3.25,12.393,12.872),(4.93,7.042,8.924),3.876,3.729,9)]:
            rake(col,p,q,w,d,r,.231)
    for j,(z,y,depth,h,w) in enumerate([(12.094,22.206,5.729,6.381,2.02),(7.069,22.531,6.451,7.029,2.328),
                                     (1.328,21.387,4.594,4.776,1.547)]):
        pos=rel((0,y,z))
        tuft(b,NIGHT,add(pos,(0,-.685,.84)),add(pos,(0,.839,-4.961)),3.788,2.229)
        c=b.bone('crest_'+str(j),pos,(0,0,(-1)**j*5))
        crystal(c,0,-.47,depth,h,w,.96 if j<2 else .701)

def neck_mesh(n):
    silhouette(n,MASK,[(-3.267,.45,10.119,12.86),(2.214,.073,13.236,13.603),
                       (6.346,0,11.844,11.415),(10.315,-.173,8.511,8.372)])
    for s,_ in SIDES:
        for col,p,q,w,h,ang in [
          (INK,(2.102,4.422,5.619),(2.965,7.69,-1.978),4.461,3.118,19),
          (SLATE,(4.469,3.209,5.714),(6.436,6.753,-.147),3.581,3.811,18),
          (STEEL,(5.027,1.846,4.692),(7.434,4.177,-1.474),3.829,3.839,24),
          (RIME,(5.152,.531,4.349),(8.49,2.387,-1.137),3.786,3.247,16),
          (DOVE,(5.277,-.777,4.481),(8.468,-1.037,-1.778),4.042,3.419,17),
          (RIME,(5.071,-1.723,4.875),(8.234,-4.458,-.719),3.692,3.647,12),
          (STEEL,(4.382,-2.988,5.923),(6.487,-6.494,1.709),3.793,3.642,15),
          (DOVE,(3.631,-3.368,6.381),(4.253,-6.726,3.204),4.323,3.515,19),
          (STEEL,(2.751,-4.365,4.436),(3.847,-8.035,-.878),4.219,3.911,23)]:
            tuft(n,col,(s*p[0],*p[1:]),(s*q[0],*q[1:]),w,h,ang*s,.194)
    tuft(n,DOVE,(0,-3.97,6.433),(0,-8.474,1.584),6.357,4.038)
def tail_mesh(b):
    par=b
    for i,(w,h,w1,h1) in enumerate([(6.186,6.035,7.278,8.341),(7.855,8.547,8.71,9.326),
                           (8.691,9.474,7.852,8.765),(8.069,9.011,4.93,5.835)]):
        m=par.bone('brush_'+str(i),sub(TAIL0,SPINE) if not i else (0,0,-5.796))
        silhouette(m,BRUSH,[(1.127,0,w*.914,h*.91),(-.841,0,w,h),(-4.776,0,(w+w1)/2,(h+h1)/2),
                         (-6.714,.273,w1,h1)])
        for s,_ in SIDES:
            for j,(p,q,thick,c) in enumerate([
               ((.18,.356),(.192,.516),2.017,[NIGHT,NIGHT,SLATE,DOVE][i]),
               ((.342,.168),(.427,.297),2.419,[INK,SLATE,STEEL,RIME][i]),
               ((.344,-.069),(.503,-.155),2.519,[SLATE,STEEL,RIME,DOVE][i]),
               ((.287,-.257),(.431,-.474),3.074,[STEEL,RIME,DOVE,WHITE][i]),
               ((.161,-.313),(.198,-.61),2.887,[STEEL,RIME,DOVE,PEARL][i])]):
                length=7.437+.351*sin(j*4.75+i)
                a=(w*s*p[0],h*p[1],.762)
                v=(w1*s*q[0],h1*q[1],-length)
                tuft(m,c,a,v,3.812,thick*1.196,s*12,.271 if i==3 else .343)
        if i==3:tuft(m,PEARL,(0,.534,-3.013),(0,1.43,-8.61),5.029,5.059,tip=.271)
        par=m

def limb_mesh(root):
    # The upper legs, radii / tibiae, metapodials and planted feet are independent.
    # Segments point down in bind space. Their lengths are applied by the pose solver.
    def volume(b,m,rows):
        def ring(t,w,d,z):
            a,c=w/2,d/2;l=min(w,d)*.108
            return [(x,-t,z+u)for x,u in [(-a+l,c),(a-l,c),(a,c-l),(a,-c+l),
                  (a-l,-c),(-a+l,-c),(-a,-c+l),(-a,c-l)]]
        b.solid(m,[ring(*row)for row in rows])
    for s,f,k in PAWS:
        upper=root.bone('upper_'+k)
        shin=root.bone('shin_'+k)
        wrist=root.bone('wrist_'+k)
        paw=root.bone('paw_'+k)
        if f==1:
            volume(upper,STEEL,[(-.493,4.274,5.638,0),(.31,4.672,5.693,0),(1.067,3.386,3.869,-.101)])
            volume(shin,RIME,[(-.108,3.827,4.097,-.141),(.548,3.511,3.819,0),(1.133,3.378,3.545,0)])
            volume(wrist,DOVE,[(-.13,3.191,3.614,-.104),(1.039,3.562,3.413,0)])
        else:
            volume(upper,STEEL,[(-.557,4.384,5.446,-.554),(-.116,5.623,7.357,-.163),
                    (.376,5.783,6.87,0),(1.124,4.052,4.647,.225)])
            # Hock tufts follow the thigh, not the shin.
            for j in range(3):
                t=j*.222
                upper.solid([SLATE,STEEL,RIME][j],[[(s*x,-t+y,z)for x,y in
                        [(u-w,a+.18*w),(u+w,a+.11*w),(u+w,a-.13*w),(u-w,a-.16*w)]]
                        for u,a,w,z in [(1.638,0,1.042,-1.337),(2.77,-.331,.561,-3.157),
                                          (2.961,-.446,.088,-4.173+j*.434)]])
            volume(shin,STEEL,[(-.131,3.919,4.944,.223),(.302,4.166,4.926,0),(1.132,3.176,3.473,-.238)])
            volume(wrist,RIME,[(-.13,3.276,3.32,-.047),(.711,2.833,2.918,0),(1.046,3.447,3.151,.159)])
        # Blocky three-toed paws with two inset dark claws. Contact plane at y=0.
        size=1.043 if f==1 else .914
        paw.box(DOVE,(0,1.1765,-.016),(4.779*size,2.353,3.564),b=.125)
        for t in [-1,0,1]:
            x=1.647*t*size
            reach=(3.69-.253*abs(t))*size
            def row(y,w,z):
                return [(x+dx,y,d)for dx,d in [(-w,-.381),(w,-.381),(w,z),(-w,z)]]
            width=.828*size
            paw.solid(WHITE if t else PEARL,[row(.01,width,reach),row(2.69-.18*abs(t),width*.908,reach-.589),
                                           row(2.819-.18*abs(t),width*.863,reach-.742)])
        for t in [-1,1]:
            x=.945*t*size
            def nail(y,w,z):
                return [(x+dx,y,d)for dx,d in [(-w,2.212),(w,2.212),(w,z),(-w,z)]]
            paw.solid(INK,[nail(.015,.373,4.075*size),nail(1.196,.308,3.67*size),nail(1.422,.183,3.045*size)],cap=PITCH)

def make():
    from patina import Painted
    rig=Painted('rimewolf')
    root=rig.root
    b=root.bone('spine',SPINE)
    torso(b)
    tail_mesh(b)
    neck=root.bone('ruff')
    neck_mesh(neck)
    h=root.bone('head',HEAD)
    head_mesh(h)
    limb_mesh(root)
    for i in range(6):
        mist=root.bone('mist_'+str(i))
        mist.box(Dye('dfeaff','glass',.174-.012*i,.417),ZERO,(1.772,1.128,1.871))
        mist.box(Dye('f0f3ff','glass',.137,.342),(-.58,.577,.396),(1.312,1.16,1.202),(-6*i,4,0))
    for i in range(9):
        spark=root.bone('drift_'+str(i))
        spark.box(GLEAM,ZERO,(.184,.683,.198))
        spark.box(PALE,ZERO,(.641,.201,.207))
    return rig
