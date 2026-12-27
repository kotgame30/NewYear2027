"""A winter mantle for the tree in 09. Rime grows on the actual W11 boughs."""
from facets import *
from io import BytesIO

def wood(source):
    with ZipFile(source) as jar: stream=BytesIO(jar.read("assets/fwlastlightdecor/north.bin"))
    def get(n=4):return int.from_bytes(stream.read(n),'big')
    def key():return stream.read(get(2)).decode()
    def read(n):return np.frombuffer(stream.read(n*4),dtype='>f')
    assert stream.read(4)==b'NTH1'
    for _ in range(get()):
        name=key()
        parts={key():read(24*get()).reshape(-1,24) for _ in range(get())}
        mat=read(len(parts)*12).reshape((-1,3,4))
        for _ in range(get()):
            key()
            stream.seek(48*get()*len(parts),1)
        read(6)
        if name!='winter_elm':continue
        for i,(piece,quads) in enumerate(parts.items()):
            if not piece.startswith('Bough'):continue
            uvs=quads[:,4:].reshape(-1,4,5)
            # Visit only the horizontal faces on the upper surface of the snow.
            normals=quads[:,:3]@mat[i,:,:3].T
            tile=np.floor(uvs[:,0,3]*6)+6*np.floor(uvs[:,0,4]*6)
            positions=uvs[(normals[:,1]>.61)&(tile==13),:,:3].mean(axis=1)
            p=positions@mat[i,:,:3].T+mat[i,:,3]
            assert len(p)>4
            yield p.astype('f8')
        return
    raise KeyError("W11 elm")

def ice(k,source):
    # A thin skin catches reflected light and covers the upper third of each branch.
    # Roots, cover and hit boxes remain those of the authored tree.
    cold=k.new('hoarfrost')
    hot=k.new('melt')
    rand=random.Random(437)
    totals=[]
    for index,points in enumerate(wood(source)):
        radius=np.hypot(points[:,0],points[:,2])
        knots=[]
        for t in (0.46,.65,.79,.92):
            order=np.argsort(np.abs(radius-t*max(radius)))
            p=next((points[i] for i in order if all(np.linalg.norm(points[i]-q)>1.16 for q in knots)),None)
            if p is None:continue
            knots.append(p)
            side=unit(np.cross(Y,p))*(1 if len(knots)%2 else -1)
            n=unit(np.cross(side,Y))
            across=.18+rand.uniform(0,.27)
            for m,lit in [(cold,False),(hot,True)]:
                q=p+side*across+Y*.018
                m.rod('snow',p-Y*.035,q,.24,.135)
                # Ice collects on the outboard lip, with a warm centre after heating.
                for j in (-1,0,1):
                    reach=(.46 if j==0 else .19)+.144*(1+sin(index*3.1+j*.73+t*7))
                    at=q+n*j*.079-Y*reach*.442
                    m.gem('frost' if not lit else 'mint' if j==0 else 'ice',at,.068,reach,Y,4)
                if lit:
                    m.gem('sun',q+side*.047-Y*.08,.093,.198,Y,4)
                m.box('snow',q,(.281,.123,.261))
        totals.append(len(knots))
    assert len(totals)==12 and sum(totals)>=30
    k.add('hoarfrost',2168.5,65,-2831.5,180,1,'heat','melt')

def shoreline(m):
    # The upper step is a 37-block disc in the W11 terrain. Thin bark and
    # overhanging streaks of snow mask the exposed stone riser between roots.
    # A film on the stone face has less than one mm of outward stand-off.
    rnd=random.Random(92113)
    for x in range(-3,4):
        for z in range(-3,4):
            if x*x+z*z>10:continue
            base=vec(x,2,z)
            h=.057+rnd.random()*.043
            if x*x+z*z>=4:
                m.box('twig',base+Y*.018,(.999,.063,.999))
                if (x*z+x)%4!=1:
                    m.box('snow',base+Y*(.033+h*.28),(.992,h*.71,.993))
            for dx,dz in ((1,0),(0,1),(-1,0),(0,-1)):
                if (x+dx)**2+(z+dz)**2<=10:continue
                out=vec(dx,0,dz);s=vec(-dz,0,dx)
                face=base+out*.50076
                def tile(mat,a,b,lo,hi):
                    m.face(mat,face+s*a+Y*lo,face+s*b+Y*lo,
                           face+s*b+Y*hi,face+s*a+Y*hi,True)
                # The broken edge drapes over the bark. No coplanar faces.
                for column in range(5):
                    a=column*.2-.5
                    edge=-.056-.053*rnd.randint(0,3)
                    if column==1 and (x+z)%3==0:edge-=.172
                    tile('twig' if column%3 else 'pine',a,a+.2,-.935,edge-.029)
                    tile('frost',a,a+.2,edge-.029,edge)
                    tile('snow',a,a+.2,edge,h*.61)
    # Snow only catches on the broken upper face of the longer roots.
    # Dark, tapering fingers cross the white ground between the snowdrops.
    for i in range(11):
        a=i*tau/11+.012
        axis=vec(cos(a),0,sin(a));side=unit(np.cross(Y,axis))
        bend=rnd.uniform(-.635,.635)
        width=.411+.321*rnd.random()
        prev=None
        for j,r in enumerate((2.26,3.54,4.039,4.45,5.044,5.638)):
            p=Y*(1.025+.015*cos(i+j))+axis*r+side*bend*(j-2.612)*.64
            w=width*(1-.137*j)*(.91+.102*sin(i*3.1+j))
            band=[p-side*w*.834-Y*.083,p-side*w*.757+Y*.011,p-side*w*.35+Y*.046,
                  p+side*w*.274+Y*.047,p+side*w*.653+Y*.004,p+side*w*.739-Y*.092]
            if j:
                for n in range(5):
                    mat='twig' if n!=2 or j>4 or (i+j*3)%5==2 else 'snow'
                    m.face(mat,prev[n],prev[n+1],band[n+1],band[n],True)
            prev=band

def verge(k):
    # A rough broken skirt of frozen twigs on the actual raised snow blocks.
    m=k.new('snowdrop')
    for j in range(7):
        a=j*2.39
        d=vec(cos(a),0,sin(a));v=unit(np.cross(d,Y))
        h=.39+.524*(.5+.5*sin(j*3.69))
        u=d*.196
        b=d*.391+Y*h*.72
        top=b+d*.047+Y*h*.28
        m.rod('twig',u-Y*.054,b,.046)
        m.rod('sand',b,top,.036)
        for i in (-1,1):
            o=b*.82+u*.18
            p=o+v*i*.163+Y*.202
            m.leaf('pine',o,p,.076,d)
            m.gem('snow',p,.057,.127,Y,4)
        bud=top+d*.071
        m.rod('pine',top,bud,.042)
        m.gem(['lilac','snow','snow'],bud-Y*.07,.069,.19,Y,6)
    for i in range(16):
        a=i*pi/8+.081
        k.add('snowdrop',2168.5+cos(a)*4.86,66,-2831.5+sin(a)*4.86,i*71%360,.67+.137*(i%4))
    # Reach the two stair treads in the actual plinth. The wood is thick and
    # braided in the barrier core, then spreads flat over the stone below.
    m=k.new('root_collar')
    rnd=random.Random(2775)
    def row(p,side,d,w,t,lift):
        u=unit(Y*(1.04-lift)+d*lift)
        return [p-side*w*.46-u*t,p-side*w*.56,p-side*w*.312+u*t*.43,
                   p+side*w*.154+u*t*.519,p+side*w*.487+u*t*.111,p+side*w*.403-u*t]
    def belt(prev,pts,j,i,mat):
        for s in range(len(pts)):
            nxt=(s+1)%len(pts)
            m.face(mat if s in (1,3) else 'twig' if s!=0 else 'pine',
                   prev[s],pts[s],pts[nxt],prev[nxt],True)
    def drift(prev,pts,side,height,offset):
        # A discontinuous stepped crust, always supported on the upper edge.
        a,b=prev[2],prev[3]
        c,d=pts[2],pts[3]
        w=(b-a)*.41+(d-c)*.59
        l=a*(1-offset)+c*offset
        r=b*(1-offset)+d*offset
        strip=[l-w*.17,r+w*.08,d+w*.21,c-w*.08]
        tip=Y*height
        for ix in range(4):
            p=strip[ix];q=strip[(ix+1)%4]
            m.face('frost' if ix==2 else 'snow',p-Y*.042,q-Y*.042,q+tip,p+tip,True)
        m.face('snow',*(a+tip for a in strip),True)
    def root(i,angle,twist,reach):
        axis=vec(cos(angle),0,sin(angle))
        side=unit(np.cross(Y,axis))
        high=5.39+1.06*cos(i*2.39)
        # A projecting shoulder only where the original central barrier is wider.
        r=2.209 if i%2==0 else 1.86
        t=rnd.uniform(.79,1.08)
        rings=[
            (.61,high+.27,1.02,.52,.853,-twist*.42),
            (1.072,high-.629,.98,.618,.675,-twist*.31),
            (r*.68,3.376+.501*sin(i*1.451),1.25,.573,.604,twist*.71),
            (r*.909,2.973+.21*sin(i*.88),1.142,.498,.565,twist*.16),
            (r,2.49+.107*sin(i*2.478),.947,.357,.436,twist*.075),
            (r+.04,1.981,.911,.218,.001,-twist*.34),
            (2.841,1.974,.739,.171,.002,-twist*.58),
            (2.857,1.019,.713,.136,.002,-twist*.535),
            (3.38,.995,.713,.158,.001,-twist*.21),
            (4.063,.984,.47,.074,.001,twist*.61),
            (reach,.974,.201,.079,.001,twist*.894)]
        for j,(radius,h,w,depth,lift,lean) in enumerate(rings):
            p=axis*radius+Y*h+side*lean
            pts=row(p,side,axis,w*t,depth,lift)
            if j:
                belt(prev,pts,j,i,'pine' if (i+j*3)%11==1 else 'twig')
                if j in (3,4) and (i+j)%3!=0:
                    drift(prev,pts,side,.135+.068*sin(i+j),.27)
                if j==2 and i%3==2:
                    drift(prev,pts,side,.164,.614)
                if j in (6,8,9) and i%3!=1:
                    drift(prev,pts,side,.048,.22)
                if j in (1,2,3,4,5):
                    a=prev[1];b=pts[1]
                    m.rod('pine' if j==3 else 'twig',a,b,.081)
                    if j==3:
                        m.rod('frost',a+(b-a)*.33,a+(b-a)*.59,.094,.116)
                        m.gem('snow',a+(b-a)*.48+Y*.037,.129,.19,Y,5)
            if j==len(rings)-1:
                m.face('twig',pts[0],pts[1],pts[4],pts[5],True)
                m.face('twig',pts[1],pts[2],pts[3],pts[4],True)
            prev=pts
    # Two smaller laterals wind up each side of the main roots. Sparse clumps
    # rather than vertical bands of snow, with drooping icicles at the elbows.
    for i in range(8):
        a=i*pi/4+.032*sin(3.12*i)
        t=(.52+.22*sin(i))*(-1 if i%2 else 1)
        root(i,a,t,5+.148*sin(i*2.197))
        for s in (-1,1):
            angle=a+s*(.296+.104*cos(i*3.351))
            points=[]
            for j,(r,h,phase) in enumerate([(.79,5.87,.31),(1.2,4.36,.18),
                                      (1.472,3.892,-.103),(1.81,3.22,.079),(1.884,2.912,.173),
                                      (1.763,2.308,.264),(1.906,1.965,.33)]):
                v=angle+s*phase
                y=h+(.218*sin(i*1.18+s+j) if j<6 else 0)
                p=vec(cos(v)*r,y,sin(v)*r)
                d=unit(vec(p[0],0,p[2]))
                if j:
                    width=(.368 if j<=2 else .217 if j<5 else .157)
                    m.rod('twig',points[-1],p,width,width*.874)
                    if j in (2,4) and (i+s+j)%3:
                        x=points[-1]*.429+p*.571+d*width*.268+Y*width*.397
                        m.box('snow',x,(width*1.17,.142,width*1.06),rot(Y,angle))
                        m.gem('frost',x+d*.069-Y*.136,.071,.382,Y,4)
                points.append(p)
    # The collar shares the scale of the flared roots at the second step.
    q=np.array(m.quads)
    q[:,4:].reshape(-1,4,5)[:,:,(0,2)]*=.936
    q[:,(0,2)]/=.936
    q[:,:3]/=np.linalg.norm(q[:,:3],axis=1)[:,None]
    m.quads[:]=q.tolist()
    shoreline(m)
    k.add('root_collar',2168.5,65,-2831.5)

def spurs(k,source):
    from fit import taper,buttress
    with ZipFile(source) as jar:
        stream=BytesIO(jar.read("assets/fwlastlightdecor/north.bin"))
        placement=jar.read("assets/fwlastlightdecor/placements.csv").decode('utf-8-sig')
    def word(n=4):return int.from_bytes(stream.read(n),'big')
    def label():return stream.read(word(2)).decode()
    def data(n):return np.frombuffer(stream.read(4*n),'>f').astype(float)
    assert stream.read(4)==b'NTH1'
    for _ in range(word()):
        model=label();parts=word()
        blocks=[]
        for _ in range(parts):
            label();v=data(24*word()).reshape(-1,24)
            if model.startswith('flare_'):
                taper(v)
                uv=v[:,4:].reshape(-1,4,5)
                hit=(np.floor(uv[:,0,3]*6)+6*np.floor(uv[:,0,4]*6))==13
                blocks.extend(uv[hit,:,:3].reshape(-1,12,4,3))
        data(12*parts)
        for _ in range(word()):
            label();stream.seek(48*word()*parts,1)
        data(6)
        if not blocks:continue
        assert len(blocks)==6
        m=k.new('snow_'+model)
        rnd=random.Random(494+int(model[-1]))
        for j,g in enumerate(blocks):
            # Two triangle pairs on the W11 upper face. Step the recesses along the grain.
            a,b,c,d=g[0,0],g[0,1],g[2,0],g[2,1]
            axis=unit((c+d)-(a+b))
            side=unit(b-a)
            norm=unit(np.cross(side,axis))
            if norm[1]<0:norm=-norm
            for i in range(7 if j==0 else 4 if j<3 else 3):
                u=(i+rnd.random()*.3)/(7 if j==0 else 4 if j<3 else 3)
                low,high=a*(1-u)+c*u,b*(1-u)+d*u
                h=rnd.uniform(.07,.16)
                radius=rnd.uniform(.154,.344)
                p=(low if i%2==0 else high)+norm*.011
                n=side*(-1 if i%2==0 else 1)
                m.rod('snow',p-n*.157,p+n*radius,.31,h)
                q=p+n*radius*.82
                if i%3==0:
                    m.rod('frost',q-n*.034,q-Y*.176,.083)
                    m.gem('frost',q-Y*.216,.075,.405,Y,4)
                if i==1 or i==4:
                    tip=q+n*.167+Y*rnd.uniform(.274,.568)
                    m.rod('twig',p-Y*.18,tip,.066)
                    m.rod('snow',tip,tip+Y*.134+n*.072,.069)
                    m.rod('twig',tip-Y*.143,tip-Y*.05+axis*.184,.039)
                    m.gem('snow',tip-Y*.049+axis*.184,.053,.136,Y,4)
                if i%3==2:
                    # Splinters of dark bark interrupt the long bands of snow.
                    mid=(low+high)*.5
                    m.rod('twig',mid+n*.12-axis*.15,mid+axis*.17,.084)
                    m.rod('pine',mid+axis*.12,mid+axis*.236-n*.02,.057)
        # Warp the attached rime with the same function as the timber below it.
        q=np.array(m.quads)
        coords=q[:,4:].reshape(-1,4,5)[...,:3]
        buttress(coords)
        normals=np.cross(coords[:,1]-coords[:,0],coords[:,2]-coords[:,0])
        length=np.linalg.norm(normals,axis=1)
        good=length>1e-8
        side=np.where((normals*q[:,:3]).sum(1)<0,-1.,1.)
        q[good,:3]=normals[good]*(side[good]/length[good])[:,None]
        assert np.isfinite(q).all()
        m.quads[:]=q.tolist()
        for line in placement.splitlines():
            fields=line.split(',')
            if fields[1]==model:
                k.add('snow_'+model,*map(float,fields[2:6]),float(fields[9]))

def drifts(k,source):
    m=k.new('snow_branch')
    for ix,points in enumerate(wood(source)):
        radius=np.hypot(points[:,0],points[:,2])
        knots=[]
        for i in np.argsort(-radius):
            p=points[i]
            if radius[i]<2.7 or p[1]>25.64 or any(np.linalg.norm(p-q)<.953 for q in knots):continue
            if len(knots)==12:break
            knots.append(p)
            side=unit(np.cross(Y,p))*(1 if (ix+len(knots))%2 else -1)
            n=unit(np.cross(Y,side))
            # The snow hangs over one lip, leaving the underside of each bough visible.
            reach=.318+.247*(.5+.5*cos(ix*2.821+len(knots)*.4))
            q=p+side*reach
            m.rod('snow',p-side*.083,q,.425,.148)
            m.box('snow',q-Y*.082,(.22,.187,.246))
            if len(knots)%2==1:
                icicle=.411+.492*(.5+.5*cos(1.75*ix+len(knots)))
                m.rod('frost',q,q-Y*icicle*.52,.094)
                m.gem('frost',q-Y*icicle*.622,.073,icicle*.728,Y,4)
                m.gem('frost',q-Y*.201+n*.08,.05,.314,Y,4)
    k.add('snow_branch',2168.5,65,-2831.5,180)

def build(k,source):
    ice(k,source);verge(k);spurs(k,source);drifts(k,source)
