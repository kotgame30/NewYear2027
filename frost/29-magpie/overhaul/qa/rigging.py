"""Audit the structural connections of the 37 moving room headers and 23
side studies. Room bases use bottom centres, so only horizontal axes round.
"""
from joinery import *
from sidewalls import STUDIES,make
from clearance import parts,transform
import hashlib

def panes(src=None):
    records=[]
    for a,i,v,boxes in parts(src):
        if (v[10]&127)>1:continue
        for b in boxes:
            w,h,d=b[3:6]-b[:3]
            if int(b[6]) in (16,17) and h>=.304 and .144<=w<=.82 and d>=.155:
                records.append(struct.pack('>hhh10fBB6fBB',*a,*v[:12],*b[:6],*map(int,b[6:])))
    return len(records),hashlib.sha256(b''.join(sorted(records))).hexdigest()

# Client panes before fitting the new beams. Hash includes motion and geometry.
PANE_DIGEST='a3664518ca5aad8b71804f9f68a37bf90c061355f5adb3fc89c7cd11805e70cd'
@lru_cache(None)
def finishing():
    changes={}
    for file in ('inlay','vaults'):
        with gzip.open(BUNDLE/(file+'.tsv.gz'),'rt',encoding='utf8') as f:
            for line in f:
                x,y,d,previous,paint=line.strip().split('\t')
                changes[int(x),int(y),int(d)]=paint.split('[')[0]
    return changes

def solid(x,y,d):
    value=finishing().get((x,y,d))
    return value if value is not None else block(x,y,d)

def model(a,p,t=0):
    c,m=transform(a,(*p.params,0),t)
    b=np.asarray(p.boxes)
    return (b[:,:3]+b[:,3:6])*.5@m.T+c,(b[:,3:6]-b[:,:3])*.5@abs(m).T
def connected(k,c,r,root):
    # Small tolerance allows for hand-cut bevels. At least one piece in
    # every connected component needs a physical bearing on the structure.
    edges=(abs(c[:,None,:]-c[None,:,:])<=r[:,None,:]+r[None,:,:]+.009).all(-1)
    linked=list(root)
    seen=set(root)
    for i in linked:
        for j in np.flatnonzero(edges[i]):
            if j not in seen:
                linked.append(int(j))
                seen.add(int(j))
    assert len(linked)==len(c),(k,'unmounted',sorted(set(range(len(c)))-seen)[:8])

def surrounding(c,r):
    lo=np.floor((c-r).min(0)+[.5,0,.5]-.01).astype(int)
    hi=np.floor((c+r).max(0)+[.5,0,.5]+.01).astype(int)
    entries=[]
    for p in itertools.product(*(range(u,v+1) for u,v in zip(lo,hi))):
        b=solid(*p)
        if b not in ('air','cave_air','skip') and not b.startswith('frosttheatre:'):entries.append((p,b))
    return np.asarray([a for a,b in entries])+[0,.5,0],[b for a,b in entries]

def validate(k,fixtures):
    a=anchor(k)
    frames=len(fixtures)>1 and any(p.params[10] for p in fixtures)
    supported=0
    for t in (np.arange(24)/24 if frames else [0]):
        offsets=[model(a,p,t) for p in fixtures]
        moved=np.concatenate([np.full(len(p.boxes),bool(p.params[10])) for p in fixtures])
        c,r=[np.vstack(v) for v in zip(*offsets)]
        walls,materials=surrounding(c,r)
        overlaps=(r[:,None,:]+.5-abs(c[:,None,:]-walls[None,:,:])).min(-1)
        roots=set()
        for i,j in zip(*np.where(overlaps>=-1.e-6)):
            depth=overlaps[i,j]
            v=materials[j]
            assert depth<.113 and v not in ('lantern','soul_lantern','chain','lever','stone_button'),(k,v,i,depth)
            if moved[i]:assert depth<.02,(k,'moving part',v,i,depth)
            else:roots.add(int(i))
        assert roots,(k,'no support')
        connected(k,c,r,roots)
        supported+=1
    return supported

if __name__=='__main__':
    assert panes()==(67,PANE_DIGEST)
    print('PASS 67 decorative pane geometries, positions and animations unchanged')
    headers=0
    for act in ACTS:
        for k in act:
            items=sets[anchor(k)]
            start=len(items)
            header(k)
            headers+=validate(k,items[start:])
    assert headers==37*24
    print('PASS 37 headers x 24 samples connected to a physical support')
    make()
    samples=sum(validate(k,v) for k,v in STUDIES.items())
    print('PASS',len(STUDIES),'miniature studies',samples,'static and moving samples')
