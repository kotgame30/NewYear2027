"""Reference model measurements. Compose the same ZYX local transforms as the game renderer."""
from survey import *
def transforms(name,clip,bone,n=321,at=None,overlay=""):
    groups={};tracks={};active=False;size=0
    vec=lambda txt:np.array(txt.split(','),dtype=float)
    for l in ((RES/f'assets/frosttheatre/{name}.trace').read_text('utf8')+overlay).splitlines():
        p=l.split('|')
        if p[0]=='g':groups[p[1]]=p[2],vec(p[3])
        if p[0]=='a':
            active=p[1]==clip
            if active:size=float(p[2]);tracks={}
        if p[0]=='k' and active:tracks.setdefault(p[1],[]).append((p[2],np.stack([vec(x) for x in p[3:]])))
    def evalbone(key,t):
        out=np.eye(4)
        if key=='-':return out
        parent,pivot=groups[key]
        out[:3,3]=pivot-(groups[parent][1] if parent!='-' else 0)
        for action,k in tracks.get(key,[]):
            v=np.array([np.interp(t,k[:,0],col) for col in k[:,1:].T])
            part=np.eye(4)
            if action=='position':part[:3,3]=v
            if action=='scale':part[:3,:3]=np.diag(v)
            if action=='rotation':
                for i in [2,1,0]:
                    a=math.radians(v[i]);c,s=math.cos(a),math.sin(a)
                    m=np.eye(4)
                    x=(i+1)%3;y=(i+2)%3
                    m[x,x]=m[y,y]=c;m[x,y]=-s;m[y,x]=s
                    part=part@m
            out=out@part
        return evalbone(parent,t)@out
    assert size>0
    return np.stack([evalbone(bone,t) for t in (np.linspace(0,size,n) if at is None else at*size)])
def measure():
    for name,b in (('ragling','paw_0'),('threader','foot_0'),('prompter','sole_0'),('curtain','shoe_-1')):
        m=transforms(name,'walk',b)
        sy,sz=(.125,1.42/16) if name=='curtain' else (1.5/16,1.5/16)
        f=m[:,1,3]*sy;z=m[:,2,3]*sz
        dz=np.gradient(z)*(len(f)-1)
        low=f<=f.min()+.029;step=low&(dz<-.025)
        print(name,'height %.3f-%.3f,'% (f.min(),f.max()),'excursion %.3f, contact %.3f, median pitch %.4f, travel %.4f'%(np.ptp(z),np.mean(step),np.median(-dz[step]),np.ptp(z)*2))
        print('  z',z[::20].round(2),' y',f[::20].round(2))


# Contact length, duty ratio and individual stance starts measured in the approved rigs.
# m/cycle x duty is the desired stance displacement. Only walking tracks change.
PROFILE={
    'ragling':(.84,.262,[('hip_'+str(i),'paw_'+str(i),v) for i,v in enumerate((.984,.478,.284,.784))],.698),
    'threader':(.98,.393,[('leg_'+str(i),'foot_'+str(i),v) for i,v in enumerate((.406,.906,.469,.969))],.594),
    'prompter':(.72,.492,[('leg_-1','sole_0',0),('leg_1','sole_1',.5)],.584),
    'curtain':(1.00,.492,[('hip_-1','shoe_-1',0),('hip_1','shoe_1',.5)],.60)}
def make(name):
    lines=(RES/f'assets/frosttheatre/{name}.trace').read_text('utf8').splitlines()
    parent={};keyframes={};size=0;active=False
    for line in lines:
        r=line.split('|')
        if r[0]=='g':parent[r[1]]=r[2]
        if r[0]=='a':
            active=r[1]=='walk'
            if active:size=float(r[2])
        elif active and r[0]=='k':
            keyframes.setdefault(r[1],{})[r[2]]=np.array([row.split(',') for row in r[3:]],float)
    stride,duty,legs,contact=PROFILE[name]
    unit=(1.42 if name=='curtain' else 1.5)/16
    N=96
    phase=np.linspace(0,1,N+1)
    def row(key,act,data):
        def txt(n):return ('%.6f'%n).rstrip('0').rstrip('.') if abs(n)>1e-7 else '0'
        return '|'.join(['k',key,act,*[','.join(map(txt,[phase[j]*size,*values])) for j,values in enumerate(data)]])
    cut={};max_shim=0
    for hip,foot,start in legs:
        keys=[foot]
        while keys[-1]!=hip:keys.append(parent[keys[-1]])
        u=(phase-start)%1
        swing=(u-duty)/(1-duty)
        r=start+np.where(u<=duty,u*contact/duty,contact+swing*(1-contact))
        r=(-r if name=='threader' else r)%1
        # The client's parent follows the torso, not the retimed leg. Correct in the local hip frame.
        top=parent[hip]
        a=transforms(name,'walk',top,at=phase)
        b=transforms(name,'walk',top,at=r)
        f=transforms(name,'walk',foot,at=r)[:,:,3]
        delta=(np.linalg.inv(a)-np.linalg.inv(b))@f[:,:,None]
        goal=f.copy()
        sample=(start+np.linspace(.025,contact-.025,38))%1
        mid=transforms(name,'walk',foot,at=(-sample if name=='threader' else sample)%1)[:,:3,3].mean(axis=0)
        # Interpolate back to the original airborne arc with continuous tangents on both sides.
        pressed=u<=duty
        end=np.where(u<(1+duty)/2,u,u-1)
        ramp=np.clip(np.where(pressed,0,np.minimum(u-duty,1-u))/.146,0,1)
        fade=1-ramp*ramp*(3-2*ramp)
        goal[:,0]=f[:,0]+fade*(mid[0]-f[:,0])
        goal[:,2]=f[:,2]+fade*(mid[2]+(duty*.5-end)*stride/unit-f[:,2])
        goal[:,1]=np.maximum(f[:,1],mid[1])
        goal[pressed,1]=mid[1]
        delta+=np.linalg.inv(a)@(goal-f)[:,:,None]
        shim=delta[:,:3,0]
        max_shim=max(max_shim,np.linalg.norm(shim,axis=1).max()*unit)
        for key in keys:
            tracks={}
            for act,k in keyframes[key].items():
                tracks[act]=np.stack([np.interp(r*size,k[:,0],col) for col in k[:,1:].T],axis=1)
            if key==hip:tracks={'correction':shim,**tracks}
            cut[key]=tracks
    out=['a|walk|'+str(size)]
    for key,channels in keyframes.items():
        if key in cut:
            out.extend(row(key,'position' if act=='correction' else act,data) for act,data in cut[key].items())
        else:
            for act,k in channels.items():
                out.append('|'.join(['k',key,act,*[','.join(map(str,v)) for v in k]]))
    overlay='\n'.join(out)+'\n'
    # Sample between keys. Check drift in world space over the planted part of each stride.
    metrics=[]
    for hip,foot,start in legs:
        p=np.linspace(.012,duty-.012,101)
        f=transforms(name,'walk',foot,at=(start+p)%1,overlay=overlay)
        base=transforms(name,'walk',foot,at=(start+p)%1)
        z=f[:,2,3]*unit+p*stride;old=base[:,2,3]*unit+p*stride
        sy=.125 if name=='curtain' else 1.5/16
        metrics.append((np.ptp(old),np.ptp(z),np.ptp(f[:,1,3])*sy))
    summary=np.array(metrics).max(axis=0)
    print(name,'raw %.5f planted %.5f vertical %.5f hip shift %.5f'%(summary[0],summary[1],summary[2],max_shim))
    assert np.isfinite(summary).all() and summary[1]<.004 and summary[2]<.005
    dest=RES/'assets/frosttheatre/walk'
    dest.mkdir(exist_ok=True)
    (dest/(name+'.trace.gz')).write_bytes(gzip.compress(overlay.encode(),mtime=0))
if __name__=='__main__':
    if 'raw' in sys.argv:measure()
    else:
        for actor in PROFILE:make(actor)
