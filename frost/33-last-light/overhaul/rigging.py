"""Motion pass over the W11 rig bank. Keep all attack, hit and socket tracks intact."""
from facets import *
import io,gzip
def unpack(data):
    f=io.BytesIO(gzip.decompress(data))
    def n():return int.from_bytes(f.read(4),'big')
    def key():return f.read(int.from_bytes(f.read(2),'big')).decode()
    def array():return np.frombuffer(f.read(n()*4),dtype='>f').astype(np.float64)
    count=n()
    if not count:return {},{}
    geo={key():array().reshape((-1,8)) for _ in range(count)}
    clips={key():(n(),array(),array()) for _ in range(n())}
    assert not f.read(1)
    return geo,clips
def pack(geo,clips):
    def arr(v):return num(v.size)+floats(v)
    b=num(len(geo))+b''.join(word(name)+arr(vertices) for name,vertices in geo.items())
    b+=num(len(clips))+b''.join(word(name)+num(n)+arr(p)+arr(fx) for name,(n,p,fx) in clips.items())
    return gzip.compress(b,compresslevel=6,mtime=0)
def limbs(i):
    if i==0:return [[a+'.'+b for a in ('Root','Knee','Foot')] for b in ('Front.R','Front.L','Back.R','Back.L')]
    if i==1:return [[f'Support{n}.'+a for a in ('Hip','Knee','Ankle')] for n in range(1,5)]
    if i==4:return [[a+'.'+b for a in ('Coxa','Femur','Tibia','Foot')] for b in [f'{n}.{s}' for n in range(1,5) for s in 'RL']]
    if i==5:return [[a+'.'+s for a in ('Thigh','Knee','Shin','Ankle','Foot')] for s in 'RL']
    return []
def stance(g,p,j):
    ground=p[:,j]@np.c_[g[:,:3],np.ones(len(g))].T
    h=ground[:,2].min(axis=1)
    contact=(h[:-1]<.006)&(h[1:]<.006)
    y=ground[:,1].mean(axis=1)
    return (len(y)-1)*np.diff(y)[contact],h,y
strides={0:{'walk':.46,'run':.67},1:{'walk':.54,'rush':.93},4:{'walk':.78,'run':1.26},5:{'walk':1.49,'hunt':2.21}}
def turn(src,dst):
    # Shortest arc, preserving twist about each segment.
    a,b=unit(src),unit(dst)
    x,y,z=np.cross(a,b)
    skew=np.array([[0,-z,y],[z,0,-x],[-y,x,0]])
    assert a@b>-.99
    return np.eye(3)+skew+skew@skew/(1+a@b)

def articulate(p,ids,travel):
    # Treat a shin with articulated plates as a subchain. Keep the artist's knee pole,
    # secondary joint angles, toe rotation, and original length of every rigid segment.
    original=p[:,ids].copy()
    heads=original[:,:,:3,3]
    knee=heads[:,1]-heads[:,0]
    ankle=heads[:,-1]-heads[:,0]
    a=np.linalg.norm(knee,axis=1)
    b=np.linalg.norm(ankle-knee,axis=1)
    goal=ankle.copy()
    goal[:,1]+=travel
    # Short root legs need a slightly narrower stance. Intersect the horizontal reach
    # discs of all poses once. One constant offset for the whole loop, no heel drift.
    radius=np.sqrt(np.maximum(0,(.994*(a+b))**2-goal[:,2]**2))
    offset=np.zeros(2)
    for it in range(12):
        for delta,r in zip(goal[:,:2],radius):
            if np.linalg.norm(delta+offset)>r:offset=unit(delta+offset)*r-delta
    assert np.linalg.norm(offset)<.107
    goal[:,:2]+=offset
    for i,bones in enumerate(p):
        start=heads[i,0]
        u=unit(ankle[i]);v=unit(goal[i])
        dist=np.linalg.norm(goal[i])
        assert abs(a[i]-b[i])<dist<(a[i]+b[i])*.9999
        along=(a[i]**2-b[i]**2+dist**2)/(2*dist)
        bend=turn(u,v)@unit(knee[i]-u*(knee[i]@u))
        hinged=along*v+math.sqrt(max(0,a[i]**2-along**2))*bend
        proximal=turn(knee[i],hinged)
        distal=turn(ankle[i]-knee[i],goal[i]-hinged)
        bones[ids[0],:3,:3]=proximal@original[i,0,:3,:3]
        for j,index in enumerate(ids[1:-1],1):
            bones[index,:3,3]=start+hinged+distal@(heads[i,j]-heads[i,1])
            bones[index,:3,:3]=distal@original[i,j,:3,:3]
        bones[ids[-1],:3,3]=start+goal[i]
    new=p[:,ids]
    before=np.linalg.norm(np.diff(heads,axis=1),axis=2)
    after=np.linalg.norm(np.diff(new[:,:,:3,3],axis=1),axis=2)
    assert np.allclose(before,after,rtol=0,atol=.000001)
    old=original[:,:,:,:3];rotated=new[:,:,:,:3]
    assert np.allclose(old.transpose(0,1,3,2)@old,rotated.transpose(0,1,3,2)@rotated,atol=.000001)
    return np.linalg.norm(offset)
def gait(kind,geo,clips,measure=False):
    for name,length in strides.get(kind,{}).items():
        n,data,fx=clips[name]
        p=data.reshape((n,len(geo),3,4))
        for chain in limbs(kind):
            ids=[list(geo).index(b) for b in chain]
            foot=ids[-1]
            g=geo[chain[-1]]
            delta,h,y=stance(g,p,foot)
            slope=np.median(delta)
            assert slope>.05,(kind,name,chain,slope)
            travel=(y-.5*(max(y)+min(y)))*(length/slope-1)
            offset=articulate(p,ids,travel)
            new,nh,_=stance(g,p,foot)
            assert np.allclose(nh,h,atol=.00001)
            if measure:
                before=np.mean(abs(1-delta/length));after=np.mean(abs(1-new/length))
                print(kind,name,chain[-1],round(slope,3),round(float(offset),3),round(before,3),round(after,3))
def build(base,dst,measure=False):
    dst.mkdir(parents=True,exist_ok=True)
    with ZipFile(base) as jar:
        (dst/'textures').mkdir(exist_ok=True)
        import porcelain
        porcelain.build(dst/'textures')
        from materials import putty
        (dst/'textures/putty.png').write_bytes(putty())
        (dst/'textures/patina.png').write_bytes(atlas())
        for i in range(6):
            geo,clips=unpack(jar.read(f'assets/fwnocturne/{i}.bin'))
            (dst/f'trim{i}.bin').write_bytes(trim(i,geo,clips))
            if i in (2,3):continue
            gait(i,geo,clips,measure)
            (dst/f'{i}.bin').write_bytes(pack(geo,clips))


def trim(i,geo,clips):
    """Rigid additions are authored in display coordinates at the idle reference.
    Bind once to the inverse pose, never change an authored weapon contact."""
    m=Model('ornament')
    if i==0:
        m.part('Valve.Upper')
        # Frost along the top jaw. Its underside must stay clear of the teeth.
        for s in (-1,1):
            m.rod('frost',vec(s*.177,.708,.37),vec(s*.094,.785,.23),.022)
            m.rod('snow',vec(s*.129,.753,.30),vec(s*.183,.765,.258),.018)
            m.box('brass',vec(s*.258,.597,.061),(.04,.088,.08))
        m.part('Calyx')
        for j in range(5):
            n=rot(Y,(j-2)*.49)@(-Z)
            tip=Y*(.78+.115*(j%2))+n*.51
            m.leaf('pine',Y*.33+n*.21,tip,.084,n)
            m.leaf('snow',tip-Y*.093-n*.041,tip+Y*.006+n*.013,.042,n)
    elif i==1:
        m.part('Vessel')
        # The kiln-fired pot retains its split wall, repaired with three hammered staples.
        for j in range(3):
            y=.776+.148*j
            theta=-.45+.12*j
            n=rot(Y,theta)@Z;t=rot(Y,theta)@X
            at=n*(.374+j*.024)+Y*y
            m.rod('brass',at-t*.085,at+t*.085,.027)
            for s in (-1,1):m.rod('iron',at+t*s*.081-n*.061,at+t*s*.081+n*.016,.03)
        for j in range(5):
            n=rot(Y,.98+j*.91)@Z
            m.gem('frost',n*.422+Y*(1.15-.018*j),.035,.172+.034*j,Y,4)
        m.part('Deadwood.0')
        at=vec(.129,1.799,.251)
        m.rod('twig',vec(.054,1.656,.14),at,.04)
        m.rod('snow',at,vec(.16,1.819,.309),.049)
        m.gem('frost',at+vec(.022,-.075,.037),.026,.196,Y,4)
        m.part('!Vessel')
        for j in range(8):
            n=rot(Y,j*pi/4)@X
            m.leaf('fern',Y*1.17+n*.297,Y*(1.48+.11*(j%2))+n*.46,.088,n)
            m.gem('lilac' if j%2 else 'snow',Y*(1.51+.11*(j%2))+n*.461,.072,.16,Y,5)
    elif i==2:
        m.part('Head')
        for s in (-1,1):
            m.leaf('red',vec(s*.068,.889,.02),vec(s*.111,.983,-.192),.054,Y)
            m.rod('frost',vec(s*.074,.963,-.158),vec(s*.107,.98,-.19),.018)
        m.part('Tail')
        for s in (-1,1):
            m.leaf('red',vec(.021*s,.313,-.23),vec(.109*s,.034,-.649),.063,Y)
            m.leaf('coal',vec(.056*s,.291,-.246),vec(.123*s,.068,-.61),.043,Y)
    elif i==3:
        # Soft-body glass inclusions. Track actual surface vertices, including slip and mend.
        for j,anchor in enumerate([1136,1622,381,1791]):
            m.part(str(anchor))
            q=rot(Y,j*2.39)@rot(Z,.23+j*.096)
            m.box('jade',q@Y*.045,(.096 if j==0 else .071,.159,.033),q)
            m.box('fern',q@Y*.122,(.089 if j==0 else .064,.018,.036),q)
            m.box('glass',q@vec(.022,.069,.021),(.022,.078,.007),q)
    elif i==4:
        m.part('Lancet')
        for j in range(7):
            r=rot(Z,(j-3)*.455)@Y
            o=vec(0,1.1,-.401)
            m.gem('honey',o+r*.623,.059,.18,r,4)
        m.part('Thorax')
        for s in (-1,1):
            m.gem(['sun','rose'],vec(s*.165,.783,.706),.067,.14)
        m.part('!Lancet')
        for j in range(7):
            r=rot(Z,(j-3)*.455)@Y
            o=vec(0,1.1,-.401)
            m.leaf('orchid',o+r*.531,o+r*(.9+.114*(j%2)),.13,Z)
            m.gem('mint',o+r*.84,.046,.16,r,5)
    elif i==5:
        m.part('Mask')
        # A fine blue-white slit, the original single diamond and three offset panes.
        m.gem(['white','mint'],vec(0,3.54,.332),.026,.473,Y,4)
        m.gem('white',vec(0,3.544,.353),.037,.091,Y,4)
        m.part('Thorax')
        o=vec(0,2.638,.316)
        m.gem(['frost','glass','ice','white'],o,.134,.491,Y,4)
        for side in (-1,1):
            m.rod('brass',o+X*side*.17,o+vec(0,.302,.003),.028)
            m.rod('brass',o+X*side*.17,o+vec(0,-.302,.003),.028)
        for j in range(3):
            m.part('Pane.'+str(j+1))
            end=[vec(1.307,3.726,-1.01),vec(1.514,3.363,-1.16),vec(1.266,2.99,-1.159)][j]
            mid=vec(.21,3.42-j*.31,-.42)
            m.rod('frost',mid,end,.024)
            m.rod('glass',end,end-vec(.054,.125,-.03),.029)
        m.part('Wrist.R')
        for side in (-1,1):
            m.box('brass',vec(-.889+side*.219,1.592,.588),(.055,.078,.378),rot(Z,-.12))
        m.part('Clamp.L')
        m.box('brass',vec(.889,2.239,.193),(.108,.105,.043))
        m.box('iron',vec(.889,2.239,.221),(.052,.055,.024))
    if i==3:return bind(m,geo,None)
    n,v,fx=clips['perch' if i==2 else 'idle']
    frames=v.reshape(n,len(geo),3,4)[0]
    return bind(m,geo,frames)
def bind(m,geo,frames):
    chunks=[]
    for name,(quads,_) in m.parts.items():
        if not quads:continue
        bone=list(geo).index(name.lstrip('!')) if frames is not None else int(name)
        transform=frames[bone] if frames is not None else np.eye(3,4)
        inv=np.linalg.inv(transform[:,:3])
        # Display XYZ -> Blender X,-Z,Y then local bone space.
        rotation=inv@np.array([[1,0,0],[0,0,-1],[0,1,0]])
        for glow in (False,True):
            flat=[]
            for q in quads:
                if bool(q[3])!=glow:continue
                vertices=np.array(q[4:]).reshape(4,5)
                normal=unit(rotation@q[:3])
                for a in [0,1,2,0,2,3]:
                    p=vertices[a,:3]
                    flat.extend([*(rotation@p-inv@transform[:,3]),*normal,*vertices[a,3:]])
            if flat:chunks.append(num(bone)+num((2 if name.startswith('!') else 0)+int(glow))+num(len(flat))+floats(flat))
    return num(len(chunks))+b''.join(chunks)


def repose(k,base):
    """First frame of awaken. The court projection faces east at the entrance."""
    with ZipFile(base) as jar:geo,clips=unpack(jar.read('assets/fwnocturne/5.bin'))
    n,v,_=clips['awaken']
    transforms=v.reshape(n,len(geo),3,4)[0]
    m=k.new('repose')
    axis=np.array([[0,-1,0],[0,0,1],[-1,0,0]])
    for (name,vertices),bone in zip(geo.items(),transforms):
        if not len(vertices):continue
        pos=vertices[:,:3]@(axis@bone[:,:3]).T+axis@bone[:,3]
        uv=vertices[:,6:].clip(.00001,.99999)
        tris=np.c_[pos,uv].reshape(-1,3,5)
        i=0
        while i<len(tris):
            a,b,c=tris[i];d=c
            normal=np.cross(b[:3]-a[:3],c[:3]-a[:3])
            i+=1
            if np.linalg.norm(normal)<1.e-6:continue
            if i<len(tris) and np.array_equal(tris[i,:2],[a,c]):
                d=tris[i,2];i+=1
            light=1 if name=="Mask" else 2 if name.startswith('Pane.') else 0
            m.quads.append([*unit(normal),light,*a,*b,*c,*d])
    assert len(m.quads)>1600
