"""Fit W11 decorative profiles to the native collision envelopes.

Only the lower root courses, gate clearances and column profiles change. The
original rig hierarchy, visible UVs, action frames and placements remain intact.
"""
import io
import numpy as np

def reshape(name,part,v):
    # Input XYZ in original rest pose. Leave UV and emitted intensity untouched.
    x,y,z=v[...,0],v[...,1],v[...,2]
    if name=='elm_base':
        # The lower trunk protruded through its five-block square collider.
        t=np.clip((y-4.62)/4,0,1)
        radius=.733+.267*t*t*(3-2*t)
        x*=radius;z*=radius
    elif name=='elm_toe':
        x*=.622;z*=.622
    elif name=='root_seam':
        y*=.571
    elif name=='lift_gate_open':
        x+=np.clip(x/1.18,-1,1)*1.326
    elif name=='gate_shut':
        x*=1.319 if part=='Root' else 1.30
    elif name=='colonnade':
        radius=.643+.357*np.clip((y-1.62)/1.12,0,1)
        x*=radius;z*=radius
    elif name=='turn_aligned' and part=='Root':
        radius=.805+.195*np.clip((y-.38)/.67,0,1)
        x*=radius;z*=radius
    elif name=='turn_aligned':return
    else:raise ValueError(name)
def taper(a):
    # Snow on the three long buttress roots had the same width as the trunk.
    # Recover each authored trapezoid's high and low ends, shift only the snow
    # towards the sheltered edge. Keep the two faces welded along every seam.
    q=a[:,4:].reshape(-1,4,5)
    tile=np.floor(q[:,0,3]*6)+6*np.floor(q[:,0,4]*6)
    mask=tile==13
    if not mask.any():return
    flakes=q[mask].copy().reshape(-1,12,4,5)
    for i,faces in enumerate(flakes):
        f=faces[:,:,:3]
        hi=(f[0,0]+f[0,1])*.5
        lo=(f[2,0]+f[2,1])*.5
        n=f[0,1]-f[0,0];n/=np.linalg.norm(n)
        span=lo-hi
        t=np.clip(((f-hi)@span)/(span@span),0,1)
        w=((f-hi)-t[...,None]*span)@n
        across=.51+.192*np.sin(i*2.7+1.64*t)+.221*i/max(1,len(flakes)-1)
        off=.066*np.cos(1.723*i+2.91*t)
        f[:]+=((across-1)*w+off)[...,None]*n
    q[mask]=flakes.reshape(-1,4,5)

def buttress(v):
    x,y,z=v[...,0],v[...,1],v[...,2]
    # The eight snow-covered roots rotate around an anchor one block from centre.
    # Their exposed edges ease onto the two occupied courses of the plinth.
    r=np.hypot(x+1,z)
    x0=1+x
    def smooth(k):
        a=np.clip(k,0,1)
        return a*a*(3-2*a)
    h=y+.58
    a=smooth((r-2.31)/1.06)
    b=smooth((r-1.86)/1.22)
    floor=1.014+.802*(1-b)
    reduced=floor+.038*(h-floor)
    out=h*(1-a)+reduced*a
    y[:]=out-.58
    pillar=np.minimum(r*.955,1.832+.089*(r-1.97))
    foot=np.maximum(pillar,r*(.58+.33*smooth((r-3.31)/2.68)))
    rr=pillar+(foot-pillar)*smooth((r-3.22)/1.452)
    delta=rr/np.maximum(r,.0001)
    x[:]=x0*delta-1
    z*=delta

def bole(part,v):
    x,y,z=v[...,0],v[...,1],v[...,2]
    if part=='Bole':
        t=np.clip((y-5.1)/2.35,0,1)
        scale=.746+.254*t*t*(3-2*t)
        x*=scale;z*=scale
    elif part.startswith('Rootlet'):
        y*=.667
        scale=.823
        x*=scale;z*=scale

def fit(source):
    data=bytearray(source)
    f=io.BytesIO(source)
    def n():return int.from_bytes(f.read(4),'big')
    def key():return f.read(int.from_bytes(f.read(2),'big')).decode()
    def skip(n):f.seek(n,1)
    expected={'winter_elm','elm_base','elm_toe','lift_gate_open','gate_shut','colonnade','turn_aligned','root_seam','flare_0','flare_1','flare_2'}
    updated=set()
    assert f.read(4)==b'NTH1'
    for i in range(n()):
        name=key();size=n();points=[]
        for j in range(size):
            part=key();count=n()
            if name in expected:
                block=np.frombuffer(data,dtype='>f',count=count*24,offset=f.tell()).reshape(-1,24)
                a=block.astype(float)
                vertices=a[:,4:].reshape(-1,4,5)[...,:3]
                if name.startswith('flare_'):
                    taper(a)
                    buttress(vertices)
                elif name=='winter_elm':
                    bole(part,vertices)
                else:reshape(name,part,vertices)
                if name=='winter_elm' and part!='Bole' and not part.startswith('Rootlet'):
                    # Do not alter even the stored normals of the crown.
                    points.append(vertices.reshape(-1,3))
                    skip(count*24*4)
                    continue
                normals=np.cross(vertices[:,1]-vertices[:,0],vertices[:,2]-vertices[:,0])
                length=np.linalg.norm(normals,axis=1)
                good=length>1e-8
                side=np.where((normals*a[:,:3]).sum(1)<0,-1.,1.)
                a[good,:3]=normals[good]*(side[good]/length[good])[:,None]
                assert np.isfinite(a).all()
                block[:]=a
                points.append(vertices.reshape(-1,3))
            skip(count*24*4)
        matrix=np.frombuffer(f.read(12*size*4),'>f').reshape(-1,3,4)
        clips=n()
        for _ in range(clips):key();skip(n()*12*size*4)
        if name in expected:
            assert np.allclose(matrix,np.eye(3,4)),name
            full=np.concatenate(points)
            bounds=np.frombuffer(data,dtype='>f',count=6,offset=f.tell())
            # Retain any authored padding needed by the animation.
            bounds[:3]=np.minimum(bounds[:3],full.min(0))
            bounds[3:]=np.maximum(bounds[3:],full.max(0))
            updated.add(name)
        skip(24)
    assert updated==expected and f.tell()==len(source)
    return bytes(data)
