"""Frost War · present mimic. Rigid attach points in units of 1/24 block.
The upper jaw hinges on the back of the parcel. The feet fold under the box.
"""
from pathlib import Path
import sys
if not (Path(__file__).parent/'art'/'mesh.py').is_file():
    sys.path.insert(0,str(Path(__file__).resolve().parents[3]/'wanderers'))
from art.mesh import *

W,D,H=18.41,16.26,8.52
X,Z=W/2,D/2
MASK,LID=2.49,3.246
STRIP=3.71
SCALE=1.109
PAPER=Dye('b01836');LAC=Dye('c42340');GARNET=Dye('96152f')
OX=Dye('6e0d23');CLARET=Dye('630f25');WRINKLE=Dye('450e1a')
RIBBON=metal('ef9f27');KNOT=metal('f0a32a');TAIL=metal('d3881f');EDGE=metal('ffc558')
STAR=metal('ffb837');GLINT=metal('ffdc71');EMBER=metal('df8626')
GUM=Dye('3d101b');DEPTH=Dye('200915');THROAT=Dye('110712');LIP=Dye('761221')
IVORY=Dye('f6d4a3');VANILLA=Dye('ffe4b2');SHADE=Dye('d39f79')
FUR=bark('633a2c');PALM=bark('58342b');SOLE=bark('422521');TOE=bark('704331');NAIL=bark('86503a')
INK=stone('170b10');ORBIT=stone('310e1b')
YELLOW=hot('efff13',.94);IRIS=hot('d6fa06',.962);GLOW=hot('fcff50')
MOSS=hot('95ae05',.41);LIME=hot('c4dd08',.598);LEMON=hot('edff28',.832)
FIRE=hot('fffba4');LIGHT=hot('ffff29')
NSEG=13
NSPARK=4
NSTRIP=14
def star(b,x,y,z,size,angle=0):
    # A pixel cross picked out in three grades of metallic foil.
    m=axis((0,angle,0))
    def mark(mat,x0,y0,dep,w,h,t):
        b.box(mat,add((x,y,z),turn(m,(x0*size,y0*size,dep))),(w*size,h*size,t),(0,angle,0))
    mark(STAR,0,0,.019,.214,1,.057)
    for k in (-1,1):
        mark(EMBER if k<0 else STAR,.304*k,0,.022,.394,.211,.054)
    mark(GLINT,0,0,.057,.214,.213,.047)

def crate(c):
    # The four corner recesses take the folded wooden legs when the box sleeps.
    c.box(GARNET,(0,1.94,0),(W-.64,3.87,D-.64),b=.09)
    c.box(PAPER,(0,H*.5-.056,0),(W-4.064,H-.124,D),b=.08)
    c.box(PAPER,(0,H*.5-.056,0),(W,H-.124,D-4.1),b=.08)
    for k in (-1,1):
        for j in (-1,1):
            c.box(PAPER,(k*(X-1.071),H*.5+1.064,j*(Z-1.054)),(2.12,H-2.37,2.079),b=.055)
    # A single front plane avoids interrupting the print at the corners.
    for side in (-1,1):
        c.box(PAPER,(0,(H+2.34)*.5,side*(Z+.016)),(W+.022,H-2.34,.173),b=.052)
        c.box(PAPER,(side*(X+.015),(H+2.36)*.5,0),(.173,H-2.36,D-.027),b=.047)
        c.box(PAPER,(0,1.18,side*(Z+.008)),(W-4.033,2.36,.162),b=.042)
        c.box(PAPER,(side*(X+.012),1.18,0),(.161,2.36,D-4.07),b=.042)
    c.box(GUM,(0,H-.079,0),(W-.22,.187,D-.31),b=.06)
    c.box(DEPTH,(0,H+.019,0),(W-1.667,.076,D-1.68),b=.016)
    c.box(THROAT,(0,H+.061,-.492),(W-4.15,.082,D-5.22))
    for k in (-1,1):
        c.box(LIP,(0,H-.096,k*(Z-.425)),(W-.16,.232,1.011),b=.054)
        c.box(GARNET,(k*(X-.419),H-.092,0),(.937,.232,D-.646),b=.052)
        c.box(RIBBON,(0,H*.5,k*(Z+.133)),(STRIP,H+.042,.226),b=.048)
        c.box(RIBBON,(k*(X+.145),H*.5,0),(.236,H+.052,STRIP),b=.043)
        c.box(TAIL,(0,H-.014,k*(Z-.219)),(STRIP,.154,.703),b=.05)
        for dx,y,s in [(-4.614,4.474,2.846),(3.794,3.401,2.243),(7.141,6.311,2.327)]:
            star(c,k*dx,y,k*(Z+.097),s,0 if k==1 else 180)
        for dz,y,s in [(-4.339,4.587,2.542),(4.984,5.814,2.483)]:
            star(c,k*(X+.099),y,-k*dz,s,90*k)
        # Diagonal folded flaps on the underside.
        c.box(TAIL,(k*4.8,.016,0),(8.64,.183,STRIP),b=.031)
    c.box(TAIL,(0,-.013,0),(STRIP,.205,D+.117),b=.034)
    # Three tooth rows, one at the front and two shorter rows behind the corners.
    teeth=c.bone('mandible',(0,H+.03,0))
    for i,(x,h,w) in enumerate([(-7.23,1.291,.977),(-5.539,2.159,1.84),(-3.103,.667,1.59),(-.74,1.406,1.703),(2.041,2.259,1.74),(4.205,.79,.96),(6.042,1.094,1.48)]):
        fang(teeth,x,Z-.854,h,w,1,i)
    for k in (-1,1):
        for i,(z,h) in enumerate([(4.466,1.112),(1.893,1.275)]):
            fang(teeth,k*(X-1.043),z,h,1.163,1,i+5,True)
def fang(b,x,z,h,w,side,i,rotate=False):
    # Broad, flat ends, corner bevels and slightly uneven ivory wedges.
    depth=min(w*1.03,1.363)
    if rotate:w,depth=depth,w
    ds=.325*sin(i*7.82+side*.73);dz=.135*cos(i*.845)
    def row(y,shrink):
        sx=w*.5*shrink;sz=depth*.5*shrink
        c=.084*shrink
        return [(x+dx+ds*y,side*(y*h-.042),z+u+dz*y)for dx,u in [(-sx+c,sz),(sx-c,sz),(sx,sz-c),(sx,-sz+c),(sx-c,-sz),(-sx+c,-sz),(-sx,-sz+c),(-sx,sz-c)]]
    b.solid(IVORY if i%3 else VANILLA,[row(0,1),row(.95,.696),row(1,.615)],cap=VANILLA)

def jaws(b):
    h=b.bone('hinge',(0,H,-Z))
    # Eyebrow and socket geometry slides underneath the lid as it closes.
    a=h.bone('mask',(0,0,Z))
    a.box(GARNET,(0,MASK*.501,-.41),(W-.047,MASK,D-.833),b=.062)
    a.box(DEPTH,(0,.037,.021),(W-1.03,.095,D-1.124))
    for k,L in [(-1,'l'),(1,'r')]:
        a.box(GARNET,(k*(X-.425),1.291,Z-.443),(.948,MASK-.011,1.026),b=.061)
        a.box(ORBIT,(k*4.97,1.261,Z-.451),(6.839,2.27,.901),b=.038)
        a.box(INK,(k*4.954,1.262,Z-.038),(6.091,1.928,.398),b=.041)
        p=a.bone('eye_'+L,(k*4.861,1.217,Z+.14))
        p.box(IRIS,(0,0,0),(3.306,1.727,.224),b=.04)
        p.box(YELLOW,(0,-.414,.108),(3.205,.813,.086))
        p.box(GLOW,(-k*.184,-.61,.156),(1.89,.44,.031))
        pupil=p.bone('pupil_'+L,(-k*.119,.275,.173))
        pupil.box(INK,(0,0,0),(.432,1.144,.118))
        # Eyelids overhang the light to cut a sharp diagonal glare.
        brow=a.bone('brow_'+L,(k*1.429,2.076,Z+.352))
        points=[(k*x,y)for x,y in [(-.081,-.977),(6.173,.117),(6.173,.505),(-.081,.505)]]
        brow.prism(PAPER,points,0,.681)
        brow.beam(OX,(-k*.063,-.994,.237),(k*6.129,.101,.237),.126,.238)
    a.box(PAPER,(0,1.23,Z-.09),(3.27,MASK,1.282),b=.04)
    a.box(PAPER,(0,.224,Z+.236),(W+.019,.505,.921),b=.051)
    a.box(GARNET,(0,.108,Z-.383),(W-.09,.251,.911))
    upper=h.bone('fangs',(0,0,Z))
    for i,(x,hgt,w) in enumerate([(-7.466,2.579,1.941),(-4.824,1.761,1.867),(-2.163,1.061,1.532),(-1.021,1.019,.826),(1.241,2.723,1.91),(3.439,1.331,1.221),(5.163,1.694,1.417),(7.293,2.539,1.74)]):
        fang(upper,x,Z-.761,hgt,w,-1,i)
    for k in (-1,1):
        for j,(z,len2) in enumerate([(4.933,1.184),(2.538,.721)]):
            fang(upper,k*(X-1.029),z,len2,1.18,-1,j+1,True)
    # Bellows open behind the teeth. Their upper edge follows the inclined lid.
    throat=b.bone('throat',(0,H,-Z))
    for side in (-1,1):
        def wall(mat,x,front,d):
            rings=[]
            for height,extent in [(-.012,front),(.275,front*.889),(.54,front*.852),(.81,front*.909),(1,front)]:
                rings.append([(x+delta,height*(.245+z*.00413+.00264*(x+delta)),z)for delta,z in [(-d,.048),(d,.048),(d,extent),(-d,extent)]])
            for i,(u,v) in enumerate(zip(rings,rings[1:])):
                for j in [0,1,2,3]:
                    q=[u[j-1],u[j],v[j],v[j-1]]
                    throat.face(mat,q,[(-1,0,0),(0,0,1),(1,0,0),(0,0,-1)][j-1],.97+.026*i)
        wall(GUM,side*(X-.802),8.639,.473)
        wall(DEPTH,side*(X-2.126),10.02,.939)
        wall(THROAT,side*3.679,9.163,3.722)
    throat.box(WRINKLE,(0,.119,.483),(W-1.11,.256,1.228))
    throat.box(THROAT,(0,.129,5.51),(W-3.11,.287,4.918))
    for j in range(3):
        throat.box(GUM,(0,.051+j*.069,-.186),(W-1.254,.054,.387),b=.016)
    a.box(TAIL,(0,1.241,-Z-.103),(STRIP,MASK+.035,.327),b=.052)
    for k in (-1,1):
        a.box(TAIL,(k*(X+.111),1.241,0),(.253,MASK+.035,STRIP),b=.057)
    lid=h.bone('lid',(0,MASK,Z))
    lid.box(LAC,(0,LID*.5,0),(W+1.062,LID,D+1.471),b=.122)
    lid.box(OX,(0,.034,.169),(W+.717,.161,D+.99),b=.045)
    for k in (-1,1):
        lid.box(RIBBON,(0,LID*.5,k*(Z+.794)),(STRIP,LID+.062,.269),b=.071)
        lid.box(RIBBON,(k*(X+.597),LID*.5,0),(.261,LID+.062,STRIP),b=.061)
        for j in (-1,1):
            star(lid,j*6.202,LID*.506,k*(Z+.729),1.85,0 if k==1 else 180)
            star(lid,k*(X+.526),LID*.493,j*5.447,1.88,k*90)
    lid.box(RIBBON,(0,LID+.057,0),(W+1.29,.226,STRIP),b=.051)
    lid.box(RIBBON,(0,LID+.13,0),(STRIP,.246,D+1.773),b=.056)
    bow(lid)

def fold(b,mat,path,width):
    # Mitred folds with continuous chamfered selvedges. The band twists in depth.
    norms=[unit((p[1]-q[1],q[0]-p[0],0)) for p,q in zip(path,path[1:])]
    rows=[]
    for i,(x,y,z,t) in enumerate(path):
        a,bis=norms[max(i-1,0)],norms[min(i,len(norms)-1)]
        m=unit(add(a,bis));m=mul(m,1/max(.53,dot(a,m)))
        d=width/2;w=t/2;v=.077
        rows.append([add((x,y,z+j),mul(m,k))for k,j in
              [(-w,d-v),(-w+v,d),(w-v,d),(w,d-v),(w,-d+v),(w-v,-d),(-w+v,-d),(-w,-d+v)]])
    for u,v in zip(rows,rows[1:]):
        center=mid(u+v)
        for k in range(8):
            q=[u[k-1],v[k-1],v[k],u[k]]
            b.face(mat,q,sub(mid(q),center),1.145 if k%2 else 1)
    for u,v in ((rows[0],rows[1]),(rows[-1],rows[-2])):
        for j in range(0,8,2):
            b.face(mat,[mid(u),u[j],u[j+1],u[(j+2)%8]],sub(mid(u),mid(v)))
def bow(lid):
    knot=lid.bone('knot',(0,LID+.106,0))
    knot.box(TAIL,(0,1.43,.017),(3.36,2.784,3.913),(-5,0,0),b=.23)
    knot.box(KNOT,(0,1.48,.195),(2.987,2.947,3.866),(-6,0,0),b=.231)
    for s,k in [(-1,'l'),(1,'r')]:
        loop=knot.bone('loop_'+k)
        shape=[(.71,1.221,-.513,1.711),(4.568,5.237+.21*s,-.79,1.929),
               (7.851,5.898+.27*s,-.117,1.873),(9.026,4.118,.25,1.843),
               (9.025,2.535,1.064,1.878),(7.98,1.073,1.513,1.19),
               (4.414,.87,1.448,.85),(.895,.699,.45,.72)]
        fold(loop,KNOT,[(s*x,y,z,t)for x,y,z,t in shape],3.462)
        trail=lid.bone('tail_'+k,(0,LID+.165,-.259),(0,-s*28,0))
        fold(trail,RIBBON,[(s*x,y,z,t)for x,y,z,t in
             [(1.02,.413,0,.512),(5.73,1.382,.09,.721),(9.724,1.248,.086,.741),
              (11.328,.656,-.135,.865),(11.855,-.919,-.215,.906)]],3.19)

PAWS=[(s,f,('fore' if f==1 else 'rear')+('_l' if s==-1 else '_r'))for s in [-1,1]for f in [1,-1]]
def paws(root):
    for s,f,n in PAWS:
        p=root.bone(n)
        p.box(SOLE,(0,.867,-.184),(5.091,1.705,3.341),b=.092)
        p.box(PALM,(0,1.183,.087),(5.162,1.989,2.966),b=.123)
        p.box(FUR,(0,1.824,-.087),(4.311,1.313,2.831),b=.17)
        for i in [-1,0,1]:
            x=i*1.743
            toe=.163*(1-abs(i))
            def row(y,w,z):
                return [(x+dx,y,d) for dx,d in [(-w,.18),(w,.18),(w,z+toe),(-w,z+toe)]]
            p.solid(TOE,[row(.01,.597,2.643),row(1.165,.621,2.493),
                         row(2.289,.634,2.072),row(2.351,.584,1.972)],cap=NAIL)
        leg=root.bone('shin_'+n)
        leg.beam(FUR,(0,.093,0),(0,1.073,0),3.538,3.019,tip=1.044)
        leg.box(PALM,(0,.836,0),(3.731,.29,3.102))

def pyrotechnics(b,root):
    for i in range(NSEG):
        piece=b.bone('wick_'+str(i))
        m=MOSS if i<6 else LIME if i<11 else LEMON
        piece.box(m,(.5,0,0),(1.17,.617,.652),(i*7%21,0,0),b=.038)
    tip=b.bone('match')
    tip.box(LEMON,(0,0,0),(.651,.659,.653),(0,13,11))
    for k in range(NSPARK):
        p=b.bone('spark_'+str(k))
        p.box(FIRE if k==1 else LIGHT,ZERO,(.533,.558,.524),b=.019)
    fx=root.bone('flash')
    fx.box(FIRE,ZERO,(11,11,11),(31,23,37))
    for i in range(12):
        a=tau*i/12
        v=unit((cos(a),sin(a),sin(19*a+.6)*.71))
        k=15.1+2.412*cos(a*3)
        fx.beam(LEMON if i%2 else FIRE,mul(v,3),mul(v,k),4.521,3.552,tip=.052)
    for i in range(NSTRIP):
        p=root.bone('foil_'+str(i))
        if i%3==0:
            p.box(GLINT,ZERO,(.644,2.727,.314))
            p.box(STAR,ZERO,(2.568,.629,.34))
            p.box(FIRE,ZERO,(.702,.73,.407))
        elif i%3==1:
            p.box(LAC,ZERO,(2.841,2.007,.304),b=.068)
            p.box(RIBBON,(.357,0,0),(.784,2.11,.415),b=.04)
        else:
            fold(p,RIBBON,[(-2.2,-.37,0,.37),(-.535,.66,0,.37),(.894,-.392,0,.39),(2.231,.117,0,.375)],.972)

def make():
    from patina import Painted
    rig=Painted('mimic')
    root=rig.root
    b=root.bone('body',(0,3.8,0))
    crate(b)
    jaws(b)
    paws(root)
    pyrotechnics(b,root)
    return rig
