"""Read the actual client models and path data. Test new decoration faces
against a .6 x 1.8 player sampled every tick in the timed passes, and at
five-tick intervals plus linear subdivisions when recording.
Conservative rest-pose AABBs for triangles/rectangles, no prediction of AI.
The underside of boots and ground trim up to 5.5 cm are excluded.
"""
from collision import OUT,models,transform,math,csv,np
from common import *
from verify import digest
from collections import Counter

def track(name):
    with (RUN/name/'steps.csv').open()as f:
        rows=list(csv.DictReader(f))
    delta=np.diff([int(r['tick']) for r in rows])
    assert len(delta)>0 and delta[0] in (1,5) and np.all(delta==delta[0]),name
    return np.array([[float(r[k])for k in ('x','y','z')]for r in rows]),int(delta[0])
def segment(tags):
    for tag in tags:
        base,gap=track(tag)
        if gap==1:
            yield base
            continue
        t=np.arange(gap)/gap
        points=(base[:-1,None,:]*(1-t[None,:,None])+base[1:,None,:]*t[None,:,None]).reshape(-1,3)
        yield np.concatenate((points,base[-1:]))
def path(root):return root/'generated/FrostNorth/assets/fwnorth'

def inspect(folder,tags):
    bank=models(folder,'distant')
    atlas=np.load(RUN/'after'/'blocks.npz')
    labels=[s.split('[')[0]for s in atlas['p']];blocks=atlas['a']
    tracks=np.concatenate(list(segment(tags)))
    inventory=Counter()
    framing=Counter()
    contact=[]
    high=[]
    floors=[]
    checked=0
    for line in csv.reader((folder/'distant.csv').read_text('utf-8-sig').splitlines()):
        if not line or line[0].startswith('#'):continue
        ident,k,x,y,z,yaw,flag,alt,action,*scale=line
        parts,rest,bounds=bank[k]
        mat=transform(k,x,y,z,yaw,scale)
        ends=np.sort(bounds@mat[:3,:3].T+mat[:3,3],axis=0)
        inventory[k]+=1
        if k in ('dl_pointer','dl_finger','dl_water_sill'):
            a,b,c=np.floor(mat[:3,3]).astype(int).tolist()
            support=labels[blocks[b-1-32,c+320,a-3744]]
            assert support not in ('air','light','barrier','cave_air','lantern','water'),(ident,k,support)
            if k=='dl_pointer':high.append([ident,a,b,c,support])
            else:floors.append([ident,a,b,c,round(float(ends[1,1]-b),3)])
        checked+=1
        near=((tracks+[.30,1.8,.30]>ends[0])&(tracks+[-.30,.055,-.30]<ends[1])).all(1)
        hardware=k in ('dl_pointer','dl_finger','dl_water_sill')
        if not near.any() and not hardware:continue
        samples=tracks[near,:];lo=samples+[-.30,.055,-.30];hi=samples+[.30,1.8,.30]
        for (bone,faces),matrix in zip(parts,rest):
            points=faces[:,4:].reshape(-1,4,5)[:,:,:3]
            p=points@matrix[:,:3].T+matrix[:,3]
            g=p@mat[:3,:3].T+mat[:3,3]
            low,highs=g.min(axis=1),g.max(axis=1)
            if hardware:
                vertices=g.reshape(-1,3)
                ix,iy,iz=np.floor(vertices).astype(int).T
                touched=blocks[iy-32,iz+320,ix-3744]
                for i,n in zip(*np.unique(touched,return_counts=True)):
                    block=labels[i]
                    if block!='air':
                        assert k=='dl_pointer',(ident,k,block)
                        if block!='snow':
                            d=vertices[touched==i,1]-float(y)
                            assert block==support and np.all((d>=-.005)&(d<=.001)),(ident,d)
                    framing[k+'/'+block]+=int(n)
            if not len(samples):continue
            hit=((hi[:,None,:]>low)&(lo[:,None,:]<highs)).all(2).any(1)
            if hit.any():
                contact.append(dict(prop=ident,key=k,bone=bone,count=int(hit.sum()),at=np.round(samples[hit][0],3).tolist()))
    return dict(models=len(bank),placements=checked,samples=len(tracks),contacts=contact,
                posts=high,trim=floors,marker_vertices=dict(framing),sha256_bin=digest((folder/'distant.bin').read_bytes()),
                sha256_csv=digest((folder/'distant.csv').read_bytes()),
                recordings={key:digest((RUN/key/'steps.csv').read_bytes())for key in tags})

def report(root,tags):
    result=inspect(path(root),tags)
    print(result['placements'],'placements',result['samples'],'sampled positions',result['contacts'][:5])
    assert len(result['posts'])==6 and len(result['trim'])==17
    assert max(r[-1] for r in result['trim'])<=.055,result['trim']
    assert not result['contacts']
    (root/'clearance.json').write_text(json.dumps(result,indent=2)+'\n','ascii')
if __name__=='__main__':report(RUN,sys.argv[1:])
