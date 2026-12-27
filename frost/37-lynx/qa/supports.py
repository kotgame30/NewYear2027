"""Broad-phase support survey of attachments in distant.bin.

These are visual bounds. A connected component touching a block or an old
prop still needs visual judgement for bolts, hangers, poles and irregular
geometry. Check all new prop groups, including the silent state of each.
"""
from collision import OUT,V,NORTH,models,transform,csv,np
from common import RUN,json,sys
from verify import digest
from collections import defaultdict,deque

def derive(root=OUT,alternate=False):
    result={}
    for folder,sheet,bank,group in ((root,root/'distant.csv','distant',6),
                                   (NORTH,V/'data/north.csv','north',1)):
        mesh=models(folder,bank)
        for row in csv.reader(sheet.read_text('utf-8-sig').splitlines()):
            if not row or row[0].startswith('#'):continue
            ident,k,x,y,z,yaw,flag,alt,action,*scale=row
            if alternate and bank=='distant' and alt and alt!='-':k=alt
            k=k.replace('.glb','')
            mat=transform(k,x,y,z,yaw,scale)
            parts,rest,bounds=mesh[k]
            points=[]
            for (bone,faces),r in zip(parts,rest):
                v=faces[:,4:].reshape(-1,5)[:,:3].astype(float)
                v=(v@r[:,:3].T+r[:,3])@mat[:3,:3].T+mat[:3,3]
                if v.size:points.append(v.reshape(-1,4*group,3))
            p=np.concatenate(points)
            assert ident not in result
            result[ident]=dict(model=k,low=p.min(1),high=p.max(1),mid=mat[:3,3],
                               box=np.array([p.min((0,1)),p.max((0,1))]),stock=group==1)
    return result

def calc(root=OUT,tol=.012,alternate=False):
    volume=np.load(RUN/'after'/'blocks.npz')
    labels=list(map(str,volume['p']))
    kinds=[s.split('[')[0]for s in labels]
    keep=np.array([k not in {'air','light','barrier','cave_air','water','bluetrace:decor_hull','void_air','rail','snow_layer','ladder','redstone_wire','glow_lichen'}for k in kinds])
    bounds=np.zeros((len(labels),2,3))
    bounds[:,1,:]=1
    for i,(id,s)in enumerate(zip(kinds,labels)):
        if id=='snow':bounds[i,1,1]=int(s.split('=')[1][0])/8
        if id=='chain':
            bounds[i,0]=.397;bounds[i,1]=.603
            bounds[i,:,'xyz'.index(s.split('=')[1][0])]=[0,1]
        if id.endswith('_slab')and'double'not in s:
            bounds[i,0 if 'type=top'in s else 1,1]=.5
        if id in ('lantern','soul_lantern'):
            bounds[i,0]=[.31,.0625 if 'hanging=false'in s else .25,.31]
            bounds[i,1]=[.69,.55 if 'hanging=false'in s else 1,.69]
    blocks=volume['a'].transpose(2,0,1)
    shift=np.array([3744,32,-320])
    props=derive(root,alternate)
    tags=list(props)
    world=np.array([v['box']for v in props.values()])
    edges=defaultdict(set)
    anchor={}
    nearest={}
    for name,q in props.items():
        if q['stock']:continue
        lo,hi=q['box']
        u=np.floor(lo-.7).astype(int);v=np.ceil(hi+.7).astype(int)
        section=blocks[tuple(slice(i,j)for i,j in zip(u-shift,v-shift))]
        ix=np.nonzero(keep[section])
        pos=np.asarray(ix).T+u
        cat=section[ix]
        bh=pos+bounds[cat,1]
        bl=pos+bounds[cat,0]
        def gap(a,b):
            if not len(a):return 10.,-1
            near=np.flatnonzero(((b>lo-.7)&(a<hi+.7)).all(1))
            if not len(near):return 10.,-1
            diff=np.maximum(a[near,None,:]-q['high'],q['low']-b[near,None,:]).max(2)
            i=np.argmin(diff.min(1))
            return float(diff[i].min()),near[i]
        cost,j=gap(bl,bh)
        ident=kinds[cat[j]]+' '+','.join(map(str,pos[j])) if j!=-1 else 'none'
        if cost<tol:anchor[name]=ident
        near=np.flatnonzero(((world[:,1]>lo-.7)&(world[:,0]<hi+.7)).all(1))
        for index in near:
            label=tags[index]
            if label==name:continue
            other=props[label]
            distance,_=gap(other['low'],other['high'])
            if distance<cost:cost,ident=distance,label
            if distance<=tol:
                if other['stock']:anchor.setdefault(name,'W11 '+label)
                else:edges[name].add(label)
        nearest[name]=(round(cost,3),ident)
    reached={n:[n,why]for n,why in anchor.items()}
    active=deque(anchor.keys())
    while active:
        n=active.popleft()
        for other in sorted(edges[n]):
            if other not in reached:
                active.append(other)
                reached[other]=[other]+reached[n]
    missing=[n for n in props if not props[n]['stock'] and n not in reached]
    print('Anchors',len(anchor),'connections',len(reached)-len(anchor),'no match',len(missing))
    for n in missing:
        print(n,props[n]['model'],props[n]['mid'].round(2).tolist(),nearest[n])
    return dict(connections=reached,unattached=missing,tolerance=tol,
                sha256_mesh=digest((root/'distant.bin').read_bytes()))
def run(root=OUT,destination=RUN):
    # The moving cloth and the folded version must both fit the arms.
    modes={state:calc(root,alternate=bool(i))for i,state in enumerate(('before','after'))}
    for mode in modes.values():
        assert not mode['unattached'] and len(mode['connections'])==294
        for n in (134,138,131,135,0,126,92,8,31,32,55):
            chain=mode['connections']['dl_'+str(n)]
            assert chain[-1].startswith(('spruce_log','waxed_cut_copper','dark_oak_wood'))
        for i in range(283,294,2):
            assert mode['connections']['dl_'+str(i)][-1].startswith('W11 suspension')
    (destination/'supports.json').write_text(json.dumps(modes,indent=2)+'\n','ascii')
    return modes
if __name__=='__main__':run()
