"""Import isolated original sculpt and encounter design, never a world or region."""
import sys
import json
from anvil import *
D=Path(__file__).resolve().parents[1]
def main(source):
    source=Path(source)
    design=D/'design'
    design.mkdir(exist_ok=True)
    names=json.loads((source/'work/ids.json').read_text('utf8'))
    w=np.load(source/'work/field.npy')
    assert w.shape==(336,544,560) and names[:3]==['air','deepslate','#sentinel']
    # Cut the unused trial-world terrain away from the subterranean sculpture.
    # Retain the split stump, frozen stream and foreground under the approved trees.
    z,x=np.mgrid[-288:256,-256:304]
    raw=w[34:241]!=1 # -30..176
    lo=np.where(raw.any(0),raw.argmax(0)-30,255)
    hi=np.where(raw.any(0),176-raw[::-1].argmax(0),-96)
    upper=((x/46)**2+((z-56)/51)**2)<1
    extra=w[241:252] # thin vault at top of the descent
    roof=(extra!=1)&~np.isin(extra,[*range(13,19),*range(38,42),names.index('dirt'),names.index('snow_block'),*range(128,140)])
    hi=np.maximum(hi,np.where(upper & roof.any(0),187-roof[::-1].argmax(0),-96))
    grove=(x/28)**2+((z-103)/32)**2<1
    hi[grove]=238;lo[grove]=np.minimum(lo[grove],172)
    # Pivots and other non-visible cells need the same protection as the geometry.
    import scipy.ndimage as nd
    lo=nd.minimum_filter(lo,11)-5
    hi=nd.maximum_filter(hi,11)+5
    keep=hi>lo
    lo[~keep]=0;hi[~keep]=-1
    I=(w[2]==names.index('#pulse[beat=0]'))
    assert I.sum()==25 and np.all(keep[I])
    lo=lo.astype(np.int16);hi=hi.astype(np.int16)
    core=np.ones((280,)+hi.shape,np.uint8)
    for i,layer in enumerate(core,-36):
        mask=(lo<=i)&(hi>=i)
        layer[mask]=w[i+64][mask]
    np.savez_compressed(design/'sanctuary.npz',core=core,low=lo,high=hi,switches=I)
    ref=Regions(source/'Play/saves/WhiteForestR3/region')
    chests=[]
    for y,z,x in np.argwhere(w==names.index('barrel[facing=up,open=false]')):
        x,y,z=int(x)-256,int(y)-64,int(z)-288
        chest=next(k for k in ref.get(x//16,z//16)['block_entities'] if [int(k[s]) for s in 'xyz']==[x,y,z])
        content=[item.snbt() for item in chest['Items']]
        chests.append(dict(at=[x,y,z],items=content))
    meta=json.loads((source/'Proof/scene.json').read_text('utf8'))
    assert len(chests)==9 and len(meta['actors'])==96
    (design/'design.json').write_text(json.dumps(dict(labels=names,chests=chests,actors=meta['actors']),ensure_ascii=False,indent=2)+'\n','utf8')
if __name__=='__main__':main(sys.argv[1])
