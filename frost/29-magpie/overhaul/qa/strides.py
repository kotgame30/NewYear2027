"""Running cycles from the three approved puppets. Offline two-link leg solve.

The film uses original rig coordinates (forward +Z). The ankle follows the
ground backwards exactly during stance. During flight both feet can clear the
ground. Hand, weapon and thread skeletons retain the author's rigid transforms.
"""
from survey import *
import struct
def model(name):
    with (RES/f'assets/frosttheatre/{name}.rig').open('rb') as f:
        def R(fmt):
            return struct.unpack('>'+fmt,f.read(struct.calcsize('>'+fmt)))
        def S():return f.read(R('H')[0]).decode('utf8')
        assert R('i')[0]==0x53544731
        n=R('i')[0]
        bones={}
        for i in range(n):
            key=S()
            arm,N=R('ii')
            bones[key]=np.frombuffer(f.read(N*9*4),dtype='>f').reshape(N,9)[:,:3]
        clips={}
        for i in range(R('i')[0]):
            clip=S();N=R('i')[0]
            clips[clip]=np.frombuffer(f.read(N*n*12*4),dtype='>f').reshape(N,n,3,4)
        return bones,clips

# Distance per cycle, grounded fraction per foot, heel lift, sole lateral offset.
# Lower cadences retain the long contacts of the large clockwork sentry.
CAST={'jumper':(2.36,.222,.187,.093),'warden':(1.94,.213,.129,.195),
      'magpie':(2.89,.1875,.178,.233)}

def unit(a):
    return a/np.linalg.norm(a,axis=-1,keepdims=True)
def rotation(a,b):
    # Shortest swing from a reference segment, without adding axial twist.
    a,b=unit(a),unit(b)
    x,y,z=np.cross(a,b)
    skew=np.array([[0,-z,y],[z,0,-x],[-y,x,0]])
    return np.eye(3)+skew+skew@skew/(1+a@b)
def orientation(a):
    u,s,v=np.linalg.svd(a)
    out=u@v
    assert np.abs(np.linalg.det(out)-1).max()<1.e-6
    return out
def move_to_knee(h,f,hip,shin,ankle):
    a=shin-hip;b=ankle-shin
    l1=np.linalg.norm(a);l2=np.linalg.norm(b)
    d=np.linalg.norm(f-h)
    assert abs(l1-l2)<d<l1+l2+1e-6,d
    x=(l1*l1-l2*l2+d*d)/(2*d)
    aim=unit(f-h)
    front=unit(np.array([0,0,1.])-aim*aim[2])
    return h+aim*x+front*np.sqrt(max(0,l1*l1-x*x))
def path(t,stride,contact,rise,x,bottom):
    # Ease to a brief hold at toe-off, then bring the foot over the floor.
    swing=np.clip((t-contact)/(1-contact),0,1)
    free=np.sin(np.pi*swing)
    heel=np.sin(2*np.pi*swing)*free
    g=np.zeros((len(t),3,4))
    a=.43*heel
    g[:,0,0]=1;g[:,1,1]=g[:,2,2]=np.cos(a)
    g[:,1,2]=-np.sin(a);g[:,2,1]=np.sin(a)
    g[:,0,3]=x
    g[:,1,3]=.002-(g[:,:,:3]@bottom.T)[:,1].min(axis=1)+rise*free**1.45
    # Match the slopes at the two ends of the loop. Braking is quicker
    # than a single cubic over the whole swing, to respect the leg reach.
    edge=.094
    half=contact*.5
    def coast(w):
        s=np.clip(w/edge,0,1)
        return s*(1-s+s*s/3)*edge
    v=np.clip((swing-edge)/(1-2*edge),0,1)
    extra=(1-contact)*edge/3
    g[:,2,3]=stride*np.where(t<=contact,half-t,
        -half-(1-contact)*coast(swing)+(2*half+2*extra)*v*v*(3-2*v)
        -(1-contact)*(edge/3-coast(1-swing)))
    return g

def generate(name):
    stride,duty,height,lateral=CAST[name]
    parts,clips=model(name)
    walk=clips['walk'].astype('f8')
    n=(len(walk)-1)*4
    t=np.arange(n+1)/n
    f=t*(len(walk)-1)
    i=np.minimum(f.astype(int),len(walk)-2)
    source=walk[i]+(walk[i+1]-walk[i])*(f-i)[:,None,None,None]
    source[:,:,:,:3]=orientation(source[:,:,:,:3])
    output=source.copy()
    legs=[]
    safe=np.zeros(n+1)
    for side,sign in [('r',-1),('l',1)]:
        keys=['thigh_'+side,'shin_'+side,'foot_'+side]
        a,b,c=map(list(parts).index,keys)
        phase=(t+(.5 if sign>0 else 0))%1
        foot=path(phase,stride,duty,height,lateral*sign,parts[keys[2]])
        hip,knee,ankle=[source[:,v,:,3] for v in (a,b,c)]
        leg=np.linalg.norm(knee-hip,axis=1)+np.linalg.norm(ankle-knee,axis=1)
        gap=foot[:,:,-1]-hip
        reach=np.sqrt((leg-.003)**2-gap[:,0]**2-gap[:,2]**2)
        safe=np.minimum(safe,gap[:,1]+reach)
        legs.append((a,b,c,phase,foot))
    # Smooth the small lowering of the pelvis periodically, staying below the
    # extension limit on both sides. Shift the torso and attachments as one unit.
    offset=safe[:-1]
    sigma=n*.046
    for _ in range(3):
        k=np.arange(-int(3*sigma),int(3*sigma)+1)
        w=np.exp(-.5*(k/sigma)**2);w/=sum(w)
        fitted=sum(np.roll(offset,x)*y for x,y in zip(k,w))
        offset=np.minimum(fitted,offset)
    offset=np.r_[offset,offset[0]]
    output[:,1:,1,3]+=offset[:,None]
    worst=0
    for a,b,c,phase,foot in legs:
        output[:,c]=foot
        for j in range(n+1):
            hip,knee,ankle=source[j,[a,b,c],:,3]
            h=output[j,a,:,3]
            f=foot[j,:,3]
            k=move_to_knee(h,f,hip,knee,ankle)
            output[j,b,:,3]=k
            for u,old,new in [(a,knee-hip,k-h),(b,ankle-knee,f-k)]:
                output[j,u,:,:3]=rotation(old,new)@source[j,u,:,:3]
                worst=max(worst,np.linalg.norm(output[j,u,:,:3].T@new-source[j,u,:,:3].T@old))
        for u in [a,b,c]:
            verts=parts[list(parts)[u]]
            m=output[:,u]
            lowest=(m[:,:,:3]@verts.T+m[:,:,3,None])[:,1].min()
            assert lowest>-.013,(name,u,lowest)
        p=phase<=duty
        assert np.ptp(output[p,c,2,3]+phase[p]*stride)<1e-6
        assert np.ptp(output[p,c,1,3])<1e-6
    assert np.abs(output[0]-output[-1]).max()<.001
    assert np.linalg.norm(np.diff(output[:,:,:,:3],axis=0),axis=(2,3)).max()<.17
    assert worst<.000001 and offset.min()>-.14
    print(name,'cycle',stride,'stance',round(stride*duty,3),'pelvis',round(offset.min(),4),
          'joint error',round(worst,8),'frames',n,flush=True)
    data=struct.pack('>IffHH',0x53545231,stride,duty,n,len(parts))+output.astype('>f4').tobytes()
    target=RES/'assets/frosttheatre/walk'
    target.mkdir(exist_ok=True)
    (target/(name+'.stride.gz')).write_bytes(gzip.compress(data,mtime=0))
if __name__=='__main__':
    for actor in CAST:generate(actor)
