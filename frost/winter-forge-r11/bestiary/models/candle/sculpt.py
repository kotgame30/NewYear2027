"""Bespoke geometry of the wandering candle. One block = 24 sculpture units."""
from patina import *

def wax(c):return Dye(c,'wax',1,.418)
def cast(c):return Dye(c,'brass',1,.104)
def rim(c):return Dye(c,'metal',1,.22)
def fire(c):return Dye(c,'flame',1,1)
def polar(deg,r,y):
    a=radians(deg)
    return (sin(a)*r,y,cos(a)*r)
def lathe(p,steps,n,offset=0):
    """Band normals follow the profile up the outside and down the inside."""
    for (y,r,*_),row in zip(steps,steps[1:]):
        h,R,m,*omit=row
        for i in range(n):
            if i in omit:continue
            u,v=[offset+(i+d)*360/n for d in (-.5,.5)]
            ps=(polar(u,r,y),polar(v,r,y),polar(v,R,h),polar(u,R,h))
            if r==0:ps=ps[1:]
            if R==0:ps=ps[:3]
            p.face(m,ps,value=(1,.965,1.012,.988)[i%4])

def star_window(p):
    # Cut into the sloped wall, letting the actual facet end on a star contour.
    slope=(6.61-6.092)/2.52
    def pos(x,y,d=0):
        ap=(6.092+(y+1.26)*slope)*cos(pi/14)
        return turn(axis((0,20,0)),(x,y-2.112,ap+d))
    def half(y):return (6.092+(y+1.26)*slope)*sin(pi/14)
    def point(a,r):return (r*sin(a),r*cos(a))
    def toward(a):return polar(20,1,-.2)
    angles=[i*tau/10 for i in range(10)]
    corners=[(s*half(y),y)for y in (-1.26,1.26)for s in (-1,1)]
    params=sorted(angles+[atan2(x,y)%tau for x,y in corners])
    def boundary(a):
        s,c=sin(a),cos(a)
        r=min(1.26/max(.0001,abs(c)),half(0)/max(.0001,abs(s)-slope*sin(pi/14)*c))
        return point(a,r)
    def star(a,s=1):
        k=10*a/tau
        i=int(k)%10
        r=[1.077,.478]
        A=point(i*tau/10,r[i%2]*s)
        B=point((i+1)*tau/10,r[1-i%2]*s)
        v=point(a,1)
        w=sub(B,A)
        t=(v[0]*A[1]-v[1]*A[0])/(w[0]*v[1]-w[1]*v[0])
        return lerp(A,B,t)
    for a,b in zip(params,params[1:]+[0]):
        q=pos(*boundary(a));r=pos(*boundary(b))
        oa,ob=[pos(*star(t,1.145))for t in (a,b)]
        ia,ib=[pos(*star(t,.936),.061)for t in (a,b)]
        ca,cb=[pos(*star(t,.94),-.275)for t in (a,b)]
        p.face(cast('a66931'),(q,r,ob,oa),toward(a))
        p.face(hot('ffbb36',.96),(oa,ob,ib,ia),toward(a))
        p.face(rim('ce751a'),(ia,ib,cb,ca),sub(pos(0,0),ia))
        p.face(Dye('21150f','stone'),(pos(0,0,-.275),ca,cb),toward(a))

def saucer(p):
    lathe(p,[(-4.22,0,None),(-4.22,4.52,cast('4d321b')),(-4.137,4.87,cast('64451c')),
        (-3.61,5.104,cast('735124')),(-3.522,5.23,rim('a66f2e')),(-3.474,5.926,cast('493123')),
        (-3.372,6.092,rim('ae7432')),(-.852,6.61,cast('8c5c32'),0),(-.74,7.043,cast('674422')),
        (-.65,7.21,rim('b67830')),(-.557,7.262,rim('f2b848')), (.045,7.262,rim('d09136')),
        (.126,7.151,rim('ffce68')), (.126,6.36,rim('dd973e')), (.047,6.303,rim('ac6b25')),
        (-.61,6.303,cast('684620')), (-1.82,5.96,cast('513521')),(-1.88,0,cast('5d4223'))],14,20)
    star_window(p)
    # Continuous loop with mitred corners and bright bevels. Local z is its depth.
    points=[(6.34,-.78),(6.34,3.98),(7.81,5.56),(10.64,5.56),(12.04,4.03),(12.04,.98),(10.69,-.61),(6.8,-.81)]
    pivot=axis((0,4,0))
    def vertex(x,y,z):return turn(pivot,(x,y,z))
    rings=[]
    for i,pt in enumerate(points):
        before=unit(sub(pt,points[i-1])) if i else (0,1)
        after=unit(sub(points[i+1],pt)) if i<len(points)-1 else before
        tan=unit(add(before,after))
        normal=mul((-tan[1],tan[0]),1/dot(tan,before))
        rings.append([vertex(*add(pt,mul(normal,s)),z) for s,z in
            ((.46,-.677),(.548,-.57),(.548,.57),(.455,.67),(-.454,.67),(-.562,.57),(-.562,-.57),(-.46,-.677))])
    colors=[rim('d09843'),rim('e3a042'),rim('fab643'),cast('aa712d'),rim('c18338'),cast('674321'),cast('a36627'),cast('925623')]
    for j,(A,B) in enumerate(zip(rings,rings[1:])):
        for i,m in enumerate(colors):
            k=(i+1)%8
            f=(A[i],A[k],B[k],B[i])
            p.face(m,f,sub(mid(f),mid(A+B)),1.09 if j in [1,2] else .95)
    p.box(cast('795025'),(6.568,-1.27,-.452),(1.942,2.426,2.07),b=.268)
    p.box(rim('97612b'),(6.746,-1.121,-.45),(.871,2.64,2.19),b=.103)
    p.box(rim('c48235'),(6.78,-1.04,.701),(.412,.52,.161),b=.058)

def taper(p):
    # 10 wax facets, with lips and a well where the wick meets the liquid wax.
    lathe(p,[(-1.81,0,None),(-1.81,4.025,wax('c49562')),(-.019,3.783,wax('dfb47e')),
        (1.066,3.692,wax('efc794')),(10.967,3.634,wax('f4d19f')),
        (11.24,3.693,wax('dda669')),(11.294,3.846,wax('dc944d')),
        (12.186,3.846,wax('ffcf86')),(12.293,3.734,wax('ffdf98')),
        (12.293,2.64,hot('fff0ba',.56)),(12.172,2.555,wax('ffcd6a')),
        (11.864,2.355,wax('efa245')),(11.838,0,hot('ffbe55',.73))],10)
    # Each stream feeds from the same bevelled top edge. The far side is also sculpted.
    def drip(angle,r,y0,y1,w,d,mat,roll=0):
        p.box(wax(mat),polar(angle,r,(y1+y0)/2),(w,y1-y0,d),(0,angle,roll),b=.065)
    flows=[(-52,8.29,.94),(-24,10.632,1.161),(-9,11.31,1.14),(20,9.42,.938),(51,7.144,.927),
        (74,4.1,.704),(101,8.682,.904),(151,7.98,1.12),(176,10.17,.77),(212,5.89,1.03),(246,8.07,.766)]
    for j,(a,b,w) in enumerate(flows):
        r=3.665 if j%2 else 3.682
        drip(a,r,b,12.158-.107*(j%3),w,.81,['ffd697','f8ca87','ffe0a6'][j%3],(j%3-1)*1.6)
        drip(a,r+.052,b-.089,b+.748,w+.03,.849,'fcd092')
    for args in [(-47,3.72,3.42,5.22,.91,.99,'f4c382'),(-36,3.651,4.51,5.239,1.08,.82,'f6cf99'),
        (3,3.743,1.17,3.929,.864,.911,'f5cb91'),(9,3.66,2.94,3.998,1.252,1.05,'f5ca8d'),
        (-3,3.78,1.04,2.283,1.31,1.094,'f5cb8b'),(40,3.768,-.47,1.876,1.224,1.069,'f9cd91'),
        (-41,3.67,-.674,1.492,1.515,1.02,'f8d49a'),(90,3.716,2.228,3.21,1.07,1.133,'e9b579'),
        (139,3.81,-.55,2.48,1.41,.84,'efc58d'),(207,3.792,4.2,6.342,1.23,.856,'f6c984'),
        (-97,3.815,1.46,3.086,1.301,.826,'f2c689')]:
        drip(*args)
    for j in range(10):
        drip(j*36,3.894,-1.168,.369+.35*sin(j*4.211),1.25+.427*cos(j),1.672,'e8bb84')
    for s,k in ((-1,'left'),(1,'right')):
        yaw=18.41*s
        socket=p.bone('mask_'+k,polar(yaw,3.536,7.05),(0,yaw,0))
        eye=socket.bone('eye_'+k)
        eye.box(wax('ffda9d'),(0,-.067,.044),(.752,1.318,.084),b=.036)
        eye.box('63350f',(0,0,.088),(.687,1.236,.091),b=.029)
        eye.box('281409',(0,.028,.132),(.608,1.097,.058))
        eye.box('46240d',(0,-.319,.166),(.553,.394,.021))
        brow=socket.bone('brow_'+k,(0,.692,.148))
        brow.box('2e180d',(-s*.219,.029,.087),(.614,.417,.289),(0,0,-20*s),b=.031)
        brow.box('32190d',(s*.24,-.059,.094),(.584,.387,.293),(0,0,-6*s),b=.026)
    p.box(bark('784015'),(.02,12.732,0),(1.081,1.729,.983),(0,0,-1.5),b=.048)
    p.box(bark('51300e'),(.151,13.775,0),(.959,1.298,.904),(0,0,-10),b=.052)
    p.box(hot('f27718',.76),(.234,14.334,0),(.891,.383,.921),(0,0,-10),b=.034)


# Voxel rows. Offset at the centre, then colour indices from edge to edge.
FIRE=[
 (0.18,'12321'),(.457,'13465421'),(.538,'13566532'),(1.09,'13555321'),
 (1.477,'1245432'),(1.925,'123432'),(2.852,'234478'),(4.128,'347899'),
 (5.446,'899aa'),(6.964,'9a'),(7.46,'a'),(7.108,'bb')]
PITCH=.798
COLOURS={'1':'ff8d06','2':'ffb00e','3':'ffdb32','4':'ffe766','5':'fff6b0','6':'fffde0',
         '7':'dde569','8':'97eda0','9':'56e6a3','a':'21ddb4','b':'0dd4bb'}
def flame(p):
    for i,(x,row) in enumerate(FIRE):
        tier=p.bone('flame_'+str(i),(x,i*PITCH,0))
        n=len(row)
        for j,c in enumerate(row):
            a=(j-(n-1)*.5)
            # Deep core, stepped sides and cooler tips form a volume even in profile.
            depth=.811+.763*max(0,round(sqrt(max(0,(n*.5)**2-a*a))*.665-.21))
            tier.box(fire(COLOURS[c]),(a*PITCH,0,0),(.806,.831+1e-3*j,depth+.003*j))
        if i<6:
            for k in (-1,1):
                d=.811+.763*max(0,round(n*.3325-.21))
                c=COLOURS['355643'[i]]
                tier.box(fire(c),(0,0,k*.5*d),(.776 if n%2==1 else 1.53,.825,.19))
# A pair of independently moving, solid light trails. Section heights and
# thicknesses are authored together with the centre line for a stepped taper.
WAVES=[
 [(-1.72,-3.84,.75,3.98),(-1.665,-5.51,.76,3.579),(-1.408,-6.99,.731,3.039),
  (-.41,-8.311,.81,2.528),(.94,-8.913,.921,2.077),(2.32,-9.039,1.135,1.678),
  (3.569,-8.716,1.249,1.394),(4.697,-8.542,1.28,1.269),(5.925,-8.781,1.407,1.148),
  (6.864,-9.429,1.44,.992),(7.188,-10.572,1.386,.95),(8.094,-11.451,1.312,.792),
  (9.181,-11.696,1.244,.644),(10.36,-11.516,1.222,.49),(10.968,-10.784,1.118,.365)],
 [(2.139,-3.8,-1.02,3.161),(2.315,-5.303,-.922,2.824),(2.902,-6.282,-.951,2.345),
  (3.933,-6.987,-1.051,1.955),(5.07,-7.174,-1.202,1.572),(6.094,-6.937,-1.353,1.333),
  (7.273,-6.291,-1.419,1.203),(8.462,-6.335,-1.496,1.045),(9.402,-6.9,-1.405,.99),
  (9.703,-7.927,-1.329,.919),(10.231,-8.747,-1.176,.749),(11.256,-9.143,-1.171,.593),
  (12.267,-8.987,-1.054,.483),(12.715,-8.323,-1.086,.364)]]
def trails(p):
    for k,path in enumerate(WAVES):
        stream=p.bone('stream_'+str(k),path[0][:3])
        for i,(A,B) in enumerate(zip(path,path[1:])):
            node=stream.bone(f'wave_{k}_{i}')
            def section(t,r):
                y=.365*r;z=.423*r
                return [(t,Y,Z)for Y,Z in [(y,0),(y,-z),(0,-z),(-y,-z),(-y,0),(-y,z),(0,z),(y,z)]]
            a,b=section(-.179,A[3]),section(1.18,B[3])
            # Cooler outer faces, higher temperature along the lower edge.
            for j in range(8):
                idx=(j+1)%8
                side=1 if j in [2,3,4,5] else 0
                t=i/(len(path)-2)
                m=['107a77','23a58b','4dd89e','93ffc0','6ef7bb','38deab','5cecb9'] if side else ['0a5054','128477','2cb790','51dda1','29c89d','1ab398','38deb2']
                shade_idx=int(np.interp(t,[0,.15,.328,.6,.81,1],[0,2.2,3.56,4.4,5.25,6.1]))
                dye=Dye(m[shade_idx],'ghost',1,1)
                ps=[a[j],a[idx],b[idx],b[j]]
                node.face(dye,ps,sub(mid(ps),(.5,0,0)),(1.077,.79,.862,1.04,1.18,1.05,1.,1.043)[j])
            for sec,side in ((a,-1),(b,1)):
                node.face(Dye('38b08f' if side<0 else '87efb9','ghost',1,1),[sec[j] for j in [1,3,5,7]],(side,0,0))
def make():
    model=Candle('candle')
    cup=model.root.bone('holder',(0,16,0))
    saucer(cup)
    body=cup.bone('candle')
    taper(body)
    flame(body.bone('fire',(.19,13.943,-.518)))
    trails(cup)
    for i in range(17):
        b=model.root.bone('mote_'+str(i))
        b.box(hot(('fff085','ffd660','fffbc0','ffbd23','63ffce')[i%5]),ZERO,(.298,)*3)
    for i in range(5):
        b=model.root.bone('smoke_'+str(i))
        b.box(Dye('abb2cb','light',.356,.71),ZERO,(.573,)*3)
    return model
