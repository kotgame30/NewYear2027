"""Measure the guard's paired shield and lamp from the exact game archive.
The solver's local matrix and each authored socket must locate the same pin.
Surface distances are for the lens centre, never a proof for every garment.
"""
from common import *
from verify import digest
import numpy as np
import struct,io

SCALE=np.array([.97*1.19,.97,.97],dtype=float)
PINS={'RArm':('RSleeve',[-.382,1.205,0]),'RGlove':('RArm',[-.382,.957,0]),
      'Link0':('RGlove',[-.382,.824,0]),'Link1':('Link0',[-.382,.757,0]),
      'Link2':('Link1',[-.382,.690,0]),'Lantern':('Link2',[-.382,.623,0]),
      'LArm':('LSleeve',[.382,1.205,0]),'LGlove':('LArm',[.382,.957,0]),
      'Buckler':('LGlove',[.382,.976,.215])}

def decode(raw):
    b=io.BytesIO(raw)
    def number():return struct.unpack('>i',b.read(4))[0]
    def string():return b.read(struct.unpack('>H',b.read(2))[0]).decode('ascii')
    names=[string() for i in range(number())]
    number()
    def array(size):return np.frombuffer(b.read(size*4),dtype='>f4').astype(float)
    verts=array(number()*11).reshape(-1,11)
    faces=verts[np.frombuffer(b.read(4*number()),dtype='>i4')].reshape(-1,4,11)
    assert np.all(faces[:,:,10]==0) and np.all(np.ptp(faces[:,:,8],axis=1)==0)
    quads={s:faces[faces[:,0,8]==n,:,:3]for n,s in enumerate(names)}
    clips={}
    for _ in range(number()):
        label=string()
        u=array(number()*15*len(names)).reshape(-1,len(names),15)
        clips[label]=dict(zip(names,u.transpose(1,0,2)))
    tracks={}
    for _ in range(number()):
        label=string()
        start,step=number(),number()
        track=array(number()*3).reshape(-1,3)
        assert np.isfinite(track).all()
        tracks[label]=[start,step,len(track),digest(track.astype('>f4').tobytes())]
    assert not b.read()
    return quads,clips,tracks

def transform(frames,point):
    return frames[:,:12].reshape(-1,3,4)@np.r_[point,1.]

def distance(a,b):
    return np.linalg.norm((a-b)*SCALE,axis=-1).max()

def clearance(pose,quads):
    # Minimum distance from the animated lens centre to every other bone's
    # conservative local axis-aligned box, transformed back to bind space.
    # Convert to a world-space lower bound with the smallest singular value.
    lens=transform(pose['Lantern'],[-.382,.458,0])
    gaps={}
    for name,q in quads.items():
        if name=='Lantern' or not len(q):continue
        matrix=pose[name][:,:12].reshape(-1,3,4)
        m=matrix[:,:,:3]
        p=np.linalg.solve(m,(lens-matrix[:,:,3])[:,:,None])[:,:,0]
        closest=np.clip(p,q.min((0,1)),q.max((0,1)))
        bound=np.linalg.svd(m*SCALE[None,:,None],compute_uv=False)[:,2]
        gap=np.linalg.norm(closest-p,axis=1)*bound
        gaps[name]=float(gap.min())
    return gaps

def check(raw):
    quads,clips,tracks=decode(raw)
    out={}
    for name,pose in clips.items():
        gaps=clearance(pose,quads)
        lamps=pose['Lantern']
        # Height is affine on a face so testing its corners is sufficient.
        floor=float(np.min(lamps[:,4:8]@np.c_[quads['Lantern'].reshape(-1,3),
                         np.ones(quads['Lantern'].shape[0]*4)].T)*SCALE[1])
        assert floor>=0,name
        pins={}
        for child,(parent,bind) in PINS.items():
            pins[child]=float(max(distance(transform(pose[j],bind),pose[child][:,12:])for j in (parent,child)))
        assert max(pins.values())<.000003,(name,pins)
        shield=transform(pose['Buckler'],[.384,1.016,.345])*SCALE
        out[name]=dict(frames=len(lamps),pin_gaps=pins,min_y=floor,clearance=gaps,
                       shield_reach=float(np.max(shield[:,2])))
    return out,clips,tracks

def audit():
    path='assets/frostlynxlab/watchman'
    proof={}
    original=None
    for name,folder,suffix in [('W11',BASE/'mods',''),('guard',RUN/'stage',''),('chief',RUN/'stage','_chief')]:
        with zipfile.ZipFile(folder/'FrostLynxLab.jar')as pack:raw=pack.read(path+suffix+'.bin')
        clips,frames,tracks=check(raw)
        assert set(tracks)=={'bash','sweep'}
        if name!='W11':assert tracks==proof['W11']['tracks']
        if name=='W11':original=frames
        else:
            assert set(frames)-set(original)==({'ward'}if name=='chief'else set())
            for key,actors in original.items():
                assert all(np.array_equal(frames[key][part],values) for part,values in actors.items())
        if name=='chief':
            for part in ('RArm','RGlove','Link0','Link1','Link2','Lantern'):
                assert np.array_equal(frames['ward'][part],original['sweep'][part])
            assert clips['ward']['shield_reach']>.68
        checks=sum(c['frames']for c in clips.values())
        worst=max(max(c['pin_gaps'].values())for c in clips.values())
        nearest=min((v,key,bone)for key,c in clips.items()for bone,v in c['clearance'].items())
        assert nearest[0]>.12
        proof[name]=dict(sha256=digest(raw),poses=checks,max_pin_gap=worst,
                         nearest_box=nearest,clips=clips,tracks=tracks)
        print(name,checks,'poses. Max pin gap',round(worst,9),'min Y',round(min(c['min_y']for c in clips.values()),5),
              'clearance',nearest)
    (RUN/'grip.json').write_text(json.dumps(proof,indent=2,sort_keys=True)+'\n','ascii')
    return proof
if __name__=='__main__':audit()
