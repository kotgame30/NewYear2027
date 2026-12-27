"""Follow the centre shaft of each moving wheel to the authored cliff or structural post.
Reads the packed, shipped boxes. A square inside the hub's inscribed circle stays inside
the rotated hub over the entire cycle, so contact does not rely on any particular frame.
"""
from clearance import parts,transform,BUNDLE,np
from survey import block
import gzip

anchors={
    (43,19,10):{(43,19,16):'blue_ice'},
    (30,-3,14):{(30,-3,15):'tuff'},
    (57,-9,10):{(61,-9,14):'cobbled_deepslate'},
    (88,14,17):{(86,14,24):'stripped_dark_oak_wood',(90,14,22):'tuff'},
    (64.99,22,11):{(65,22,12):'stripped_dark_oak_wood'},
    (78.01,22,11):{(78,22,12):'stripped_dark_oak_wood'},
    (71.5,20.5,9):{(71,21,12):'stripped_dark_oak_wood'}
}
def blocks():
    patch={}
    for name in ('inlay','vaults'):
        with gzip.open(BUNDLE/(name+'.tsv.gz'),'rt',encoding='utf8') as f:
            for line in f:
                x,y,d,old,new=line.strip().split('\t')
                patch[int(x),int(y),int(d)]=new.split('[')[0]
    return patch

def connection(wheel,support):
    u,v,moving=wheel
    assert u[3:6]==(0,0,0) and u[9]==1 and u[10]&127 in (1,3)
    hub=moving[(moving[:,:3]<0).all(axis=1)&(moving[:,3:6]>0).all(axis=1)]
    h=hub[hub[:,2].argmin()]
    r=min(-h[0],-h[1],h[3],h[4])*.7071
    assert r>.35
    low=v+[-r,-r,-h[5]]
    high=v+[r,r,-h[2]]
    p,centre,fixed=support
    assert p[3:6]==(0,0,0) and p[9]==1 and p[10]&127==0
    a=np.vstack([low,centre+fixed[:,[0,1,5]]*[1,1,-1]])
    b=np.vstack([high,centre+fixed[:,[3,4,2]]*[1,1,-1]])
    overlap=(np.minimum(b[:,None],b)-np.maximum(a[:,None],a)).min(axis=2)
    # Strictly positive overlap in three dimensions. Coincident surfaces do not count.
    live=np.zeros(len(a),bool)
    live[0]=True
    while True:
        touch=live|(overlap[live]>.001).any(axis=0)
        if np.array_equal(touch,live):break
        live=touch
    assert live[1] and overlap[0,1]>.04, v
    return a[live],b[live],overlap[0,1]

def check():
    patch=blocks()
    model={key:{} for key in anchors}
    for ref,_,p,boxes in parts():
        center,_=transform(ref,p,0)
        key=tuple(round(float(n),2) for n in center)
        if key in model:
            moving=bool(p[10]&127)
            assert moving not in model[key]
            model[key][moving]=(p,center,boxes)
    total=0
    for key,targets in anchors.items():
        a,b,hub=connection(model[key][True],model[key][False])
        for pos,material in targets.items():
            assert patch.get(pos,block(*pos))==material,(key,pos)
            low=np.array(pos)-[.5,0,.5]
            contact=(np.minimum(b,low+1)-np.maximum(a,low)).min(axis=1).max()
            assert contact>.03,(key,pos,contact)
            print(f'{key} hub={hub:.3f} support={contact:.3f} {material} {pos}')
            total+=1
    print(f'PASS {len(anchors)} continuous shafts, {total} solid anchors')
if __name__=='__main__':check()
