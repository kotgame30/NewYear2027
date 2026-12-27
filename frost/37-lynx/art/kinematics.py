"""Forward-kinematic checks on the actual serialized Bedrock files.
Use GeckoLib 4.9.6's pivot/axis signs and LynxClientPose's linear seek.
Local clearances are not a substitute for in-game terrain tests.
"""
from lamplighter import *
from itertools import product

SIGN=np.array([-1.,1.,1.])
EULER=np.array([-1.,-1.,1.])*pi/180
corner=np.array(list(product([0.,1.],repeat=3)))
def transform(pivot,d,deg):
    # Right-handed matrix product Rz Ry Rx at the exported bone pivot.
    n=len(d);m=np.repeat(np.eye(4)[None,:,:],n,axis=0)
    for k in (2,1,0):
        a,b=(k+1)%3,(k+2)%3
        r=np.repeat(np.eye(4)[None,:,:],n,axis=0)
        c=np.cos(deg[:,k]*EULER[k]);s=np.sin(deg[:,k]*EULER[k])
        r[:,a,a]=r[:,b,b]=c
        r[:,a,b]=-s;r[:,b,a]=s
        m=m@r
    p=np.asarray(pivot)*SIGN
    m[:,:3,3]=p+d*SIGN-m[:,:3,:3]@p
    return m
def apply(matrix,p):
    return matrix[:,:3,3]+matrix[:,:3,:3]@(np.asarray(p)*SIGN)
def sample(t,keys):
    if not keys:return np.zeros((len(t),3))
    stamps=sorted((float(a),v)for a,v in keys.items())
    x,y=zip(*stamps)
    return np.array([np.interp(t,x,z) for z in zip(*y)]).T
class ModelStudy:
    def __init__(self,src=TARGET,animation=None):
        g=json.loads(next(src.rglob('*.geo.json')).read_bytes())['minecraft:geometry'][0]
        self.bones={b['name']:b for b in g['bones']}
        self.anim={k.split('.')[-1]:v for k,v in json.loads((animation or next(src.rglob('*.animation.json'))).read_bytes())['animations'].items()}
        self.points={}
        for name,b in self.bones.items():
            assert not b.get('rotation')
            cubes=[]
            for c in b.get('cubes',[]):
                xyz=corner*np.array(c['size'])+np.array(c['origin'])
                xyz*=SIGN
                if c.get('rotation'):
                    m=transform(c['pivot'],np.zeros((1,3)),np.asarray(c['rotation'])[None,:])[0]
                    xyz=xyz@m[:3,:3].T+m[:3,3]
                cubes.append(xyz)
            if cubes:self.points[name]=np.concatenate(cubes)
    def pose(self,clip,phase):
        t=phase*self.anim[clip]['animation_length']
        ch=self.anim[clip]['bones']
        result={}
        def one(k):
            if k not in result:
                b=self.bones[k];values=ch.get(k,{})
                m=transform(b['pivot'],sample(t,values.get('position')),sample(t,values.get('rotation')))
                if b.get('parent'):m=one(b['parent'])@m
                result[k]=m
            return result[k]
        for k in self.bones:one(k)
        return result
    def vertices(self,pose,k):
        m=pose[k]
        return self.points[k]@m[:,:3,:3].transpose(0,2,1)+m[:,None,:3,3]
    def stride(self,clip,length,contact):
        # Sample ten times between successive authored keys, both feet, on a
        # level plane. Check actual soles, not the analytic target functions.
        phase=np.linspace(0,1,801)
        pose=self.pose(clip,phase)
        mins=[];slip=[];gap=[];peak=[]
        for shift,foot in ((0,'boot_l'),(.5,'boot_r')):
            k=(phase+shift)%1
            q=k<=contact
            allpoints=self.vertices(pose,foot)
            bottom=np.min(allpoints[:,:,1],axis=1)
            p=apply(pose[foot],self.bones[foot]['pivot'])
            mins.append(bottom.min());peak.append(bottom.max())
            gap.append(np.max(np.abs(bottom[q])))
            slip.append(np.ptp(p[q,2]/16-k[q]*length))
        return dict(stance_drift=float(max(slip)),floor_min=float(min(mins)/16),
                    stance_gap=float(max(gap)/16),step_peak=float(max(peak)/16))
    def clips(self):
        results={}
        for name,clip in self.anim.items():
            p=np.linspace(0.,1.,max(2,round(clip['animation_length']*60)+1))
            pose=self.pose(name,p)
            for m in pose.values():assert np.isfinite(m).all()
            # Independent frames at each physical pin must agree, including
            # the hand bearing, all seven links and the lantern eyelet.
            error=0.
            for k in ['bearing',*('link_'+str(i) for i in range(1,8)),'lantern']:
                b=self.bones[k]
                u=apply(pose[k],b['pivot']);v=apply(pose[b['parent']],b['pivot'])
                error=max(error,np.linalg.norm(u-v,axis=1).max())
            lantern=self.vertices(pose,'lantern')[:,:,1].min()/16
            boots=min(self.vertices(pose,k)[:,:,1].min() for k in ('boot_l','boot_r'))/16
            results[name]=dict(frames=len(p),pin_gap=float(error/16),lantern_y=float(lantern),boot_y=float(boots))
        return results

def plant():
    """Solve knees around low stance poses. The lamp eye and every chain
    link are kept as authored. Lift the pelvis only to clear a low swing.
    The original strike, landing and recovery instants are never rescaled."""
    m=ModelStudy()
    path=next(TARGET.rglob('*.animation.json'));asset=json.loads(path.read_bytes())
    for name in ('vault','rush','retrace','ascent','relay','flurry','plunge','volley','toll','pounce','exhaust'):
        data=asset['animations']['animation.lynx_lamplighter.'+name]
        bones=data['bones']
        clip=m.anim[name];duration=clip['animation_length']
        n=math.ceil(duration*(160 if name in ("rush","retrace","pounce") else 80))
        t=np.linspace(0,duration,n+1)
        pose=m.pose(name,t/duration)
        def put(bone,channel,values):
            bones.setdefault(bone,{})[channel]={str(round(float(time),7)):[round(float(q),6)for q in row] for time,row in zip(t,values)}
        def ease(v):
            # A short raised-cosine envelope avoids a sharp reversal where
            # two corners exchange floor contact. Never undershoot input.
            s=np.array([.066,.24,.388,.24,.066])
            return np.maximum(v,np.convolve(np.pad(v,(2,2),'edge'),s,'valid'))
        clear=m.vertices(pose,'lantern')[:,:,1].min(axis=1)
        lift=ease(np.maximum(0,.047-clear))
        if lift.max()>0:
            hips=sample(t,bones['pelvis']['position'])
            hips[:,1]+=lift
            put('pelvis','position',hips)
        for side in 'lr':
            thigh,shin,boot=[k+'_'+side for k in ('thigh','shin','boot')]
            ankle=apply(pose[boot],m.bones[boot]['pivot'])
            hip=apply(pose[thigh],m.bones[thigh]['pivot'])
            base=m.vertices(pose,boot)[:,:,1].min(axis=1)+lift
            if base.min()>=-.003:continue
            add=ease(np.maximum(0,.045-base))
            raw=[sample(t,bones.get(k,{}).get('rotation')) for k in (thigh,shin,boot)]
            assert all((r[:,1:]==0).all() for r in raw)
            toe=sum(raw)
            dy=hip[:,1]-ankle[:,1]-add
            z=ankle[:,2]-hip[:,2]
            a,b=math.hypot(6,.35),math.hypot(5,.35)
            bend=-np.arccos(np.clip((dy*dy+z*z-a*a-b*b)/(2*a*b),-1,1))
            # Pre-flex slightly before a hard change of direction, keeping
            # the heel trajectory and toe angle. This prevents a one-frame
            # knee snap where one sole corner replaces the other on contact.
            rate=np.radians(575.)*duration/n
            flex=-bend
            for i in range(1,len(flex)):flex[i]=max(flex[i],flex[i-1]-rate)
            for i in range(len(flex)-2,-1,-1):flex[i]=max(flex[i],flex[i+1]-rate)
            max_flex=np.arccos(np.clip((z*z+1.5**2-a*a-b*b)/(2*a*b),-1,1))
            bend=-np.minimum(max_flex,ease(flex))
            dy=np.sqrt(np.maximum(.001,a*a+b*b+2*a*b*np.cos(bend)-z*z))
            th=np.arctan2(-z,dy)-np.arctan2(b*np.sin(bend),a+b*np.cos(bend))-math.atan2(.35,6)
            sh=bend+math.atan2(.35,6)+math.atan2(.35,5)
            raw[0][:,0]=-np.degrees(th);raw[1][:,0]=-np.degrees(sh)
            raw[2]=toe-raw[0]-raw[1]
            for k,v in zip((thigh,shin,boot),raw):
                assert np.max(np.abs(v))<165,(name,k,np.max(np.abs(v)))
                put(k,'rotation',v)
    path.write_text(json.dumps(asset,separators=(',',':'))+'\n','utf8')

def run(strict=True):
    fly={}
    for version,src in (('w11',BASE),('current',TARGET)):
        m=ModelStudy(src)
        fly[version]=dict(clips=m.clips(),walk=m.stride('walk',1.14,.523),run=m.stride('run',2.10,.304))
        for k in ('walk','run'):
            info=fly[version][k];print(version,k, {u:round(v,5)for u,v in info.items()})
            if strict and version=='current':
                assert info['stance_drift']<.002 and info['stance_gap']<.007
                assert info['floor_min']>-.004 and info['step_peak']>.035
    current=fly['current']['clips'];n=sum(c['frames']for c in current.values())
    gap=max(c['pin_gap']for c in current.values())
    print('Lamplighter',len(current),'clips',n,'poses',round(gap,6),'max pin drift')
    if strict:
        assert gap<.000001
        for name,stats in current.items():
            assert stats['boot_y']>=-.002 and stats['lantern_y']>=-.002,(name,stats)
    (OUT.parents[2]/'motion.json').write_text(json.dumps(fly,indent=2)+'\n','utf8')
    return fly
if __name__=='__main__':plant();run()
