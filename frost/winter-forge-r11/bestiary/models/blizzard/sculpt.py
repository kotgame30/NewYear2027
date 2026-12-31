"""The eighth post. A rigid-joint voxel puppet in 1/24 block units, facing +Z."""
from pathlib import Path
import sys
if not (Path(__file__).parent/'art'/'mesh.py').is_file():
    sys.path.insert(0,str(Path(__file__).resolve().parents[3]/'wanderers'))
from art.mesh import *

LINER=Dye('161829');BLACK=Dye('0a0a11');SABLE=Dye('1e2031')
CLOTH=Dye('32364f');WEFT=Dye('393d56');COAL=Dye('292e44')
TAPE=Dye('4f546c');PATCH=Dye('444962');SEAM=Dye('777b96');ITCH=Dye('9498b1')
DUST=Dye('888eaa','snow');HOAR=Dye('b8bed8','snow');SNOW=Dye('e4ebff','snow')
CRUST=Dye('ced9fa','snow')
CARMINE=Dye('893645');WINE=Dye('722535');BLOOD=Dye('5b2435');WOOL=Dye('9a4051')
OLDGOLD=metal('b18556');BRONZE=metal('805938');STUD=metal('d7ad76')
COPPER=metal('664d40');NAIL=metal('c7b397')
BIRCH=bark('ede0d0');BONE=bark('d4c6bf');BARK=bark('9f8c86');KNOT=bark('837269')
SOOT=bark('28212b');ELM=bark('594b4c');ASH=bark('756462');OAK=bark('68585a')
FERRULE=metal('867975');BAND=metal('59505a');STRAP=bark('433843');HEEL=bark('241f2a')
CLAW=stone('242737');SLATE=stone('3c4152');FLINT=stone('313547')
FROST=hot('c9dcf9',.51);VEIL=Dye('c6d6f1','glass',.28,.21)
SIDES=[(-1,'r'),(1,'l')]
HIPS=(0,43.489,0)
UPPER=19.94
LOWER=9.747
ANKLE=6.125
THIGH=18.304
SHIN=18.836
SHOULDER=13.95
FOLDS=[4.81,4.212,4.19,3.98,3.358,3.61,3.404,3.578,3.732,3.169,2.648]
def ring(x,y,z,w,d,c=.142):
    a=w*.5;e=d*.5;l=min(w,d)*c
    return [(x+dx,y,z+dz) for dx,dz in [(-a+l,e),(a-l,e),(a,e-l),(a,-e+l),
               (a-l,-e),(-a+l,-e),(-a,-e+l),(-a,e-l)]]
def stack(b,m,rows,cap=None):
    b.solid(m,[ring(*row)for row in rows],cap=cap)
def blanket(b,p,q,d=.52,w=.284,seed=1,axisup=(0,1,0)):
    # Jagged caps of accumulated snow sit above dark, damp seams.
    r=random.Random(seed)
    n=max(2,round(length(sub(p,q))/.52))
    for j in range(n):
        h=r.uniform(.48,1.36)
        if r.random()<.092:continue
        t=lerp(p,q,(j+.51)/n)
        v=add(t,mul(axisup,d*h*.114))
        b.box(DUST if h<.671 else HOAR if h<1.011 else CRUST,v,(w,d*h,w*.974))
def hood(h):
    # Sloped cut edge, black recess, ridge at the crown and swept-back point.
    # Rings run around the open hood from the left hem to the right hem.
    outline=[(-2.688,-.11),(-6.341,.124),(-6.381,4.417),(-4.297,8.825),
        (-3.743,9.467),(-.477,10.26),(.505,10.034),(3.48,9.457),
        (4.836,8.552),(6.41,4.408),(6.026,.156),(2.677,-.194)]
    def arch(scale,z,x=0,y=0,crown=0):
        return [(x+i*scale,(v-4.1)*scale+4.1+y+crown*max(0,1-abs(i)/4.63),
                z+.147*abs(i)-.16*max(0,4.5-v)) for i,v in outline]
    rim=arch(1,3.768)
    inner=arch(.896,3.727)
    steps=[inner,rim,arch(.994,2.291,0,.371,.483),
          arch(.961,-.776,-.212,1.061,2.651),arch(.722,-3.164,.137,1.129,3.54),
          arch(.278,-5.27,.583,1.03,1.421)]
    for j,(a,b) in enumerate(zip(steps,steps[1:])):
        for i in range(len(rim)-1):
            q=[a[i],a[i+1],b[i+1],b[i]]
            m=([COAL,CLOTH,COAL,WEFT,CLOTH,COAL][i%6]if j else COAL)
            h.face(m,q,(0,0,1) if j==0 else sub(mid(q),(0,4,-.314)),double=True)
    for i in range(len(inner)-1):
        q=[inner[i],inner[i+1],steps[4][i+1],steps[4][i]]
        h.face(LINER,q,sub((0,3.749,3.599),mid(q)),double=True)
        a,b=steps[4][i:i+2]
        h.face(SABLE,[a,b,(0,4.371,-3.328)],(0,0,-1),double=True)
    stack(h,LINER,[(0,-.7,-.687,6.53,5.97),(0,3.19,-.71,8.448,6.678),
                   (0,7.076,-.691,8.369,6.488),(.071,9.071,-1.227,4.844,3.18)])
    for s,k in SIDES:
        h.beam(CLOTH,(s*4.429,1.692,.151),(s*3.79,.084,-3.691),2.72,3.456,tip=.798)
        h.beam(COAL,(s*3.214,8.976,.41),(s*.342,12.473,-2.445),1.676,2.337,tip=.677)
    for i in [3,4,6,7,8]:
        blanket(h,add(rim[i],(0,.098,-.324)),add(rim[i+1],(0,.03,-.335)),.396,.623,24+i)
    blanket(h,add(rim[2],(-.121,.151,-.128)),add(rim[4],(-.076,.117,-.213)),.332,.514,31)
    blanket(h,steps[3][5],steps[3][3],.353,.661,96)
    for i in [3,4,5,7]:
        blanket(h,steps[2][i],steps[3][i],.31,.619,8*i)
    blanket(h,steps[3][5],steps[4][5],.276,.562,7)
    blanket(h,steps[3][5],steps[3][8],.211,.833,5)
    # A mortised birch face. Each eye is a real dark cavity with four cut walls.
    m=h.rig.root.bone('mask',(0,4.558,3.339))
    m.box(SOOT,(0,0,-.811),(4.795,5.947,.746),b=.136)
    m.box(BARK,(0,0,-.644),(4.969,6.057,.687),b=.071)
    m.box(BLACK,(0,.398,-.216),(4.366,2.673,.268))
    for s,_ in SIDES:
        m.box(BIRCH,(s*2.045,.479,.203),(.84,2.203,1.011))
        m.box(SABLE,(s*1.097,.49,-.142),(1.044,2.157,.148))
        m.box(BLACK,(s*1.097,.49,-.03),(1.022,2.144,.192))
    m.box(BIRCH,(0,.479,.203),(1.162,2.203,1.011))
    m.box(BIRCH,(0,2.31,.203),(4.929,1.46,1.011))
    m.box(BIRCH,(0,-1.837,.203),(4.929,2.514,1.011))
    for j,(px,y,length0) in enumerate([(-2.378,1.884,.373),(-2.13,-2.016,.674),
               (2.315,-1.06,.297),(.774,-2.586,.79),(-.359,2.52,.411),(2.421,2.011,.586)]):
        m.box(BARK if j in (0,5) else BONE,(px,y,.707),(.092,length0,.046))
    # Keep the outline free of features other than the two eye slots.
    m.box(BONE,(0,-3.086,.164),(4.853,.163,.945),b=.045)
def scarf(b):
    # Wide overlapping knitted turns with a dark core just inside the hood.
    b.box(BLOOD,(0,0,-.11),(7.329,3.486,6.713),b=.782)
    for i,(w,d,y,rot,m) in enumerate([(9.314,8.139,-.891,(-9,-7,7),BLOOD),
        (9.288,8.375,-.117,(4,4,-5),CARMINE),(9.711,8.375,.653,(-6,-9,4),WINE),
        (9.231,8.593,1.432,(-3,4,1),CARMINE)]):
        b.box(m,(0,y,.287),(w,1.291,d),rot,b=.449)
    b.box(WINE,(3.293,.391,2.61),(2.468,3.314,2.885),(9,17,14),b=.238)
    for i in (0,1,2):
        b.beam([WINE,WOOL,BLOOD][i],(-3.74,-.591+i*.697,4.067),
               (2.633,-1.393+i*.727,4.891),.651,.328,tip=.941)
    blanket(b,(3.582,1.995,.737),(4.317,1.986,2.687),.285,.451,12)
def train(root):
    # Independent rectangular bands on a moving centreline. The final split
    # is continuous with the fabric and reveals the background through the tears.
    for i,d in enumerate(FOLDS):
        part=root.bone('silk_'+str(i))
        def strip(mat,x0,x1,y0,y1,z=.013,r=0):
            part.box(mat,((x0+x1)/2,(y0+y1)/2,z),(x1-x0,y1-y0,.991),(0,0,r),b=.067)
        w0=-.45;w1=d+.451
        if i<7:
            strip(WINE if i in (2,4,6) else CARMINE,w0,w1,-2.17,2.047)
            part.box(BLOOD,(d/2,-1.984,.219),(d+.516,.368,.58))
        elif i==7:
            strip(WINE,w0,w1,-2.429,2.051)
            strip(BLOOD,.08,d+.17,-2.74,-2.22)
        elif i==8:
            strip(CARMINE,w0,w1,.079,2.052)
            strip(WINE,w0,w1,-2.78,-.526)
            strip(CARMINE,-.121,d*.531,-.919,.328)
        elif i==9:
            strip(WINE,w0,w1,.185,2.091)
            strip(CARMINE,w0,d*.49,-.269,.699)
            strip(WINE,w0,d*.815,-2.645,-1.284)
            strip(BLOOD,.451,d+.199,-1.943,-1.052)
        else:
            strip(CARMINE,w0,.482,.838,1.931)
            strip(CARMINE,.418,d-.639,1.069,1.751)
            strip(WINE,w0,1.886,.449,1.297)
            strip(WINE,1.343,d,.463,1.106)
            strip(WINE,-.26,.981,-1.631,-.982)
        if i>0 and i<10:
            part.box(WOOL,(d/2,1.884,.194),(d+.334,.289,.558))
        if i in (1,3,4,5,6,8):
            blanket(part,(.072,2.056,.017),(d-.121,2.06,.12),.191,.451,41+i)

def basting(b,p,q):
    b.beam(COAL,p,q,.346,.092)
    count=max(1,round(length(sub(p,q))/1.758))
    for j in range(count):
        a,b2=(j+.088)/count,(j+.745)/count
        b.beam(SEAM,lerp(p,q,a),lerp(p,q,b2),.269,.184)
def jacket(ch):
    stack(ch,CLOTH,[(0,-2.3,0,13.42,8.912),(0,2.638,0,11.731,8.146),
                    (0,6.813,0,10.496,7.355),(0,10.987,.129,11.618,8.043),
                    (0,15.317,.086,14.820,8.733),(.039,17.119,0,12.721,7.912)])
    # A proper double-breasted placket that narrows at the belt line.
    edges=[(-2.401,4.474,3.763),(2.764,4.184,3.272),(6.678,3.818,2.959),
           (10.663,4.341,3.021),(13.152,4.48,3.214)]
    ch.solid(WEFT,[[(-x,y,z+.223),(x,y,z+.223),(x,y,z-.463),(-x,y,z-.463)]for y,z,x in edges])
    for s,k in SIDES:
        path=[(s*x,y,z+.307) for y,z,x in edges]
        for a,b in zip(path,path[1:]):basting(ch,a,b)
        for j,(y,z) in enumerate([(2.69,4.505),(6.302,4.189),(9.773,4.561)]):
            x=s*(1.59-.064*j)
            ch.box(SABLE,(x,y-.087,z),(1.524,1.482,.278),b=.063)
            ch.box(BRONZE,(x,y,z+.157),(1.344,1.29,.358),b=.099)
            ch.box(OLDGOLD,(x,y+.027,z+.286),(1.19,1.148,.316),b=.064)
            ch.box(STUD,(x,y+.069,z+.449),(.617,.603,.182),b=.047)
            ch.box(NAIL,(x,y+.064,z+.556),(.311,.315,.147),b=.044)
        # Interleaved lapels, padded collar and epaulette.
        lap=[(s*x,y) for x,y in [(0,10.478),(5.809,14.559),(4.36,17.432),(2.475,17.12)]]
        ch.prism(PATCH,lap,4.343,.767)
        ch.beam(COAL,(0,10.224,4.914),(s*5.7,14.537,4.32),.58,.81)
        ch.beam(TAPE,(0,10.783,5.156),(s*5.519,14.73,4.599),.18,.451)
        ch.box(COAL,(s*4.38,15.535,2.82),(3.731,4.472,3.736),(10,22*s,-19*s),b=.431)
        ch.box(WEFT,(s*4.784,17.053,-.675),(5.209,3.412,6.217),(11,6*s,-12*s),b=.613)
        ch.box(ELM,(s*5.148,18.232,-.086),(2.31,.751,6.183),(10,9*s,-12*s),b=.13)
        blanket(ch,(s*3.989,18.984,.019),(s*6.654,18.434,.165),.281,.659,63+s)
        ch.box(CLOTH,(s*5.267,1.784,.211),(1.415,3.171,5.786),(-9,0,17*s),b=.129)
        ch.box(TAPE,(s*5.915,1.882,.211),(.539,.558,5.632),(-8,0,15*s),b=.064)
    ch.box(SABLE,(0,15.6,4.029),(4.147,5.767,.847),b=.135)
    ch.box(COAL,(0,16.337,-2.496),(10.267,5.245,4.579),(-11,0,0),b=.788)
    ch.box(CLOTH,(0,17.331,-3.518),(10.048,3.326,3.45),(-17,0,0),b=.541)
# Each half of the split skirt is a bell of overlapping panels and a dark lining.
# Top and hem knots specify the sweep and the asymmetric drop on the left.
PANELS=[
 ('front_r',CLOTH,(-5.614,3.997),(1.013,4.468),(-11.453,6.247,27.973),(-.713,6.014,19.81)),
 ('side_r',COAL,(-6.793,1.491),(-5.175,4.111),(-14.601,.277,31.584),(-10.617,6.454,27.331)),
 ('wing_r',CLOTH,(-5.817,-3.758),(-6.648,1.966),(-12.423,-6.118,27.466),(-13.611,1.149,30.14)),
 ('back_r',COAL,(.619,-4.484),(-6.123,-3.459),(-.373,-6.727,21.126),(-12.872,-5.843,27.216)),
 ('back_l',COAL,(5.931,-3.592),(-.376,-4.49),(9.814,-5.815,21.192),(.119,-6.934,21.177)),
 ('wing_l',CLOTH,(6.816,1.984),(5.463,-3.891),(10.495,1.366,19.296),(10.337,-6.047,21.709)),
 ('side_l',CLOTH,(4.913,4.137),(6.746,1.224),(7.884,5.831,16.349),(10.621,.733,19.434)),
 ('front_l',COAL,(-.89,4.204),(5.311,4.11),(3.488,5.826,16.372),(9.011,5.811,18.994))]
def skirt(hips):
    stack(hips,LINER,[(0,-7.821,0,14.459,8.733),(0,-.17,0,12.92,8.191),(0,2.291,0,11.821,7.604)])
    for i,(label,m,left,right,end1,end2) in enumerate(PANELS):
        b=hips.bone(label)
        rng=random.Random(22261+i)
        # Fractions along the panel and from the waist to the hem.
        def pos(u,v):
            x,z=lerp(left,right,u);a,c,d=lerp(end1,end2,u)
            x+=(a-x)*v;z+=(c-z)*v
            return (x,-v*d+.28*(1-v),z)
        nh=unit(cross(sub(pos(1,0),pos(0,0)),(0,1,0)))
        if dot(nh,pos(.5,0))<0:nh=mul(nh,-1)
        out=mul(nh,.144)
        def band(u,v,top,bottom,mat=m,dip=0):
            q=[pos(u,top),pos(v,top),add(pos(v,bottom),(0,dip,0)),add(pos(u,bottom),(0,dip,0))]
            front=[add(a,out)for a in q]
            back=[sub(a,out)for a in q]
            b.face(mat,front,nh)
            b.face(LINER,back,mul(nh,-1))
            for j in (0,1,2,3):
                face=[front[j-1],front[j],back[j],back[j-1]]
                b.face(mat,face,sub(mid(face),mid(q)))
        band(0,1,0,.922)
        width=length(sub(pos(1,1),pos(0,1)))
        n=max(4,round(width/.814))
        for j in range(n):
            u,v=j/n,(j+1)/n
            tear=rng.uniform(-1.566,.948) if j%4 else rng.uniform(-3.23,.079)
            band(u,v,.922,1,m if j%3 else WEFT,tear)
            if j%3!=1:
                a=pos((j+.5)/n,1)
                b.beam(PATCH,add(a,(0,1.084,0)),add(a,(0,tear-.474,0)),.237,.236,tip=.67)
        if label.startswith('front'):
            u=.302 if label=='front_r' else .744
            basting(b,add(pos(u,.003),mul(nh,.234)),add(pos(u,.863),mul(nh,.234)))
        if label.startswith(('side','wing')):
            t=.227 if label=='side_r' else .438
            a=add(pos(.044,t),mul(nh,.365));c=add(pos(.952,t+.042),mul(nh,.363))
            for j in range(3):
                b.beam(PATCH if j!=2 else COAL,add(a,(0,-.699*j,0)),add(c,(0,-.699*j,0)),.835,.775,up=nh)
            blanket(b,add(a,(0,.416,0)),add(c,(0,.425,0)),.516,.574,74+i)
        # Trails of blown snow along the soaked lower edge and tearing surface.
        for j in range(n):
            if rng.random()>.66:continue
            u=(j+.5)/n
            a=add(pos(u,rng.uniform(.784,.964)),mul(nh,.191))
            for h in range(rng.randrange(1,4)):
                b.box(DUST if h else HOAR,add(a,(0,h*.433,0)),(.519,.457,.309))
        if i in (0,1,2,6):
            a,c=pos(.026,.625),pos(.743,.594)
            blanket(b,add(a,mul(nh,.285)),add(c,mul(nh,.285)),.521,.528,81+i)

def legs(root):
    for s,k in SIDES:
        thigh=root.bone('thigh_'+k)
        thigh.box(ELM,(0,-THIGH/2,0),(2.078,THIGH+.217,2.212),b=.115)
        thigh.box(OAK,(s*.748,-THIGH/2,.854),(.463,THIGH,.574))
        thigh.box(STRAP,(0,-THIGH+.671,0),(2.353,1.311,2.467),b=.091)
        shin=root.bone('shin_'+k)
        shin.box(ELM,(0,-SHIN*.5,0),(1.961,SHIN,1.977),b=.09)
        shin.box(OAK,(s*.773,-SHIN*.51,-.177),(.477,SHIN-.506,1.324))
        shin.box(BAND,(0,-.183,0),(2.391,1.622,2.441),b=.104)
        shin.box(ASH,(0,-1.412,0),(2.052,.833,2.117))
        if s>0:
            shin.box(HOAR,(0,-12.678,.914),(1.935,.361,.241),(0,0,13))
            shin.box(DUST,(-.646,-12.871,.924),(.722,.449,.226))
        # Layered soles, heel, straps, squared toe box, packed snow.
        boot=root.bone('boot_'+k)
        boot.box(HEEL,(0,.453,1.336),(3.922,.906,6.395),b=.131)
        boot.box(STRAP,(0,1.105,1.22),(3.941,.74,6.153),b=.126)
        boot.box(STRAP,(0,2.871,0),(3.524,4.251,3.911),b=.223)
        boot.box(ELM,(0,1.967,2.445),(3.772,1.92,3.959),b=.23)
        boot.box(STRAP,(0,2.764,2.081),(3.498,1.78,2.747),(26,0,0),b=.121)
        for y,w,d,hgt in [(4.576,3.879,4.353,.831),(6.036,4.039,4.43,1.45),(7.22,4.244,4.622,1.283)]:
            boot.box(BAND if y>6.58 else STRAP,(0,y,0),(w,hgt,d),b=.138)
        boot.box(HEEL,(0,5.315,0),(3.576,2.115,4.064))
        blanket(boot,(-1.758,2.982,3.76),(1.791,2.972,3.76),.319,.68,75+s)
        blanket(boot,(-1.784,7.88,1.859),(1.888,7.844,1.86),.351,.615,2+s)
        blanket(boot,(s*1.834,7.918,-1.312),(s*1.821,7.887,1.724),.273,.578,8+s)
        blanket(boot,(-1.427,3.135,3.321),(1.725,3.129,3.284),.326,.571,20-s)
def limbs(ch):
    for s,k in SIDES:
        sleeve=ch.bone('sleeve_'+k,(s*6.653,15.985,.12))
        stack(sleeve,COAL,[(0,-9.897,.1,3.713,4.138),(0,-6.271,0,4.291,4.751),
                         (0,-1.045,0,4.633,5.291),(0,1.28,-.35,4.156,4.815)])
        stack(sleeve,CLOTH,[(0,-14.761,.144,5.227,5.873),(0,-10.761,.231,4.467,4.915),
                           (0,-8.512,0,3.951,4.479)])
        stack(sleeve,PATCH,[(0,-15.517,0,5.379,6.098),(0,-14.047,.113,5.262,5.926)])
        sleeve.box(LINER,(0,-15.486,0),(4.874,.256,5.279),b=.071)
        sleeve.beam(TAPE,(s*2.091,-.514,.288),(s*1.852,-9.161,.488),.218,.42)
        blanket(sleeve,(-1.816,1.36,1.749),(1.819,1.379,1.731),.47,.685,18+s)
        blanket(sleeve,(s*1.782,1.38,1.379),(s*1.675,1.354,-1.812),.494,.647,4+s)
        blanket(sleeve,(-1.75,-14.234,2.923),(1.878,-13.737,2.886),.661,.482,34-s)
        blanket(sleeve,(s*1.796,-9.381,1.691),(s*1.589,-8.423,.988),.241,.513,35+s)
        # Exposed jointed wooden spars below the hollow cuff.
        sleeve.box(ELM,(0,-16.893,0),(1.737,6.464,1.956),b=.083)
        sleeve.box(OAK,(s*.462,-17.438,.957),(.61,4.094,.181))
        joint=sleeve.bone('arm_'+k,(0,-UPPER,0))
        joint.box(BAND,(0,.043,0),(2.175,1.838,2.232),b=.071)
        joint.box(FERRULE,(0,.113,.029),(2.251,1.136,2.354),b=.054)
        joint.box(OAK,(0,-LOWER*.5,0),(1.553,LOWER+.116,1.878),b=.069)
        joint.box(ASH,(-.384,-LOWER*.53,.897),(.509,8.314,.144))
        joint.box(ELM,(s*.749,-LOWER*.5,0),(.244,8.98,1.553))
        joint.box(BAND,(0,-LOWER+.208,0),(2.497,1.614,2.483),b=.114)
        joint.box(FERRULE,(0,-LOWER+.521,0),(2.597,.892,2.55),b=.079)
        blanket(joint,(-.986,-LOWER+.95,1.116),(1.155,-LOWER+1.031,1.116),.335,.594,1+s)
        blanket(joint,(s*.737,-LOWER+2.35,.521),(s*.723,-LOWER+.992,.612),.45,.622,8-s)
        hand=joint.bone('hand_'+k,(0,-LOWER,0))
        stack(hand,ELM,[(0,-5.796,.021,2.466,1.717),(.102,-3.381,0,2.261,1.872),
                      (0,-.09,0,1.694,1.776)])
        for j in range(3):
            x=s*(j-1)*.774
            hand.beam(ASH if j==1 else OAK,(.738*x,-.386,.677),(x,-5.593,.857),.612,.509)
            finger=hand.bone('claw_'+k+str(j),(x,-5.398,.377))
            v=[3.286,4.131,3.453][j]
            finger.beam(SLATE,(0,.042,0),(0,-v,.21),.769,.967,tip=.826)
            point=finger.bone('tip_'+k+str(j),(0,-v,.21))
            end=[5.087,6.443,4.61][j]
            point.beam(FLINT,(0,.161,0),(0,-end*.537,0),.724,.838,tip=.771)
            point.beam(CLAW,(0,-end*.526,0),(-s*.266,-end,.321),.57,.711,tip=.232)
        thumb=hand.bone('thumb_'+k,(-s*.724,-3.035,.13))
        thumb.beam(BAND,(0,.193,0),(-s*1.04,-.558,.104),.998,1.192)
        thumb.beam(SLATE,(-s*1,-.552,.124),(-s*2.165,-3.27,.271),.812,1.065,tip=.864)
        thumb.beam(CLAW,(-s*2.16,-3.219,.271),(-s*2.033,-7.079,.671),.814,.982,tip=.282)
        blanket(thumb,(s*.027,.082,.296),(-s*.811,-.192,.326),.194,.523,14+s)
def make():
    from patina import Painted
    rig=Painted('blizzard')
    root=rig.root
    hips=root.bone('hips',HIPS)
    chest=hips.bone('chest')
    jacket(chest)
    skirt(hips)
    limbs(chest)
    legs(root)
    scarf(chest.bone('wrap',(-1.865,16.493,.921)))
    hood(chest.bone('hood',(-2.495,17.627,1.377)))
    train(root)
    for i in range(14):
        chip=root.bone('sleet_'+str(i))
        chip.box(VEIL,ZERO,(1.357,.418,.649))
        chip.box(FROST,(.342,.021,.022),(.779,.214,.369))
    for i in range(13):
        vap=root.bone('gust_'+str(i))
        vap.box(Dye('dfeaff','glass',.174,.284),ZERO,(10.411,4.783,5.478),(0,14,9))
        vap.box(Dye('bdcfe8','glass',.183,.247),(3.221,-2.496,.896),(6.341,3.664,5.583),(-8,6,0))
        vap.box(Dye('d1e6ff','glass',.214,.26),(-2.51,.846,.937),(7.714,1.874,3.16),(0,8,7))
        vap.box(VEIL,(2.267,.941,1.369),(10.226,.876,1.145))
    return rig
