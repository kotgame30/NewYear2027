"""Convert actual client position samples and the post-install block capture to map data."""
import csv,base64,json,math
from common import RUN

def heights():
    import numpy as np
    # Surface of the saved map above the tunnels. Include roofs, filter out trees/leaves.
    shot=np.load(RUN/'after'/'blocks.npz')
    materials=[str(k).split('[')[0] for k in shot['p']]
    terrain=np.array([k not in {'air','light','cave_air','short_grass','tall_grass','fern','rail','lever','glow_lichen'}
                        and not k.endswith(('_leaves','pine_log','spruce_log','holly_log')) for k in materials],dtype=np.bool_)
    a=shot['a'][:,54:354,56:416]
    assert a.shape==(152,300,360)
    block=terrain[a[::-1]]
    level=np.where(block.any(axis=0),183-block.argmax(axis=0),32)
    return base64.b64encode(level.reshape(150,2,180,2).mean(axis=(1,3)).round().astype(np.uint8).tobytes()).decode()

def track(tag,info):
    path=RUN/tag/'steps.csv'
    with path.open(encoding='ascii')as src:
        body=list(csv.DictReader(src))
    assert body and info['victory'] and int(body[0]['tick'])==100
    assert int(body[-1]['tick'])<=info['end']<int(body[-1]['tick'])+5
    rows=list(info['route'].values())
    steps=[]
    last=-1
    for i,r in enumerate(body):
        t,n=int(r['tick']),int(r['index'])
        assert t==100+5*i and last<=n<=len(rows)
        if n>0:assert rows[n-1]['tick']<t
        if n<len(rows):assert rows[n]['tick']>=t
        v=[float(r[k])for k in ('x','y','z','hp')]
        assert 3800<=v[0]<4160 and -266<=v[2]<34 and 32<v[1]<185 and 0<v[3]<=20
        steps.append([round(x,2)for x in v])
        last=n
    pins=[]
    for row in rows:
        t=row['tick']
        i=(t-100)//5
        v=[float(s) for s in row['position'].strip('()').split(',')]
        assert math.dist(v,steps[i][:3])<5 and len(v)==3
        pins.append([i,round(v[0],2),round(v[2],2)])
    rss=info['measured']
    return dict(steps=steps,pins=pins,distance=round(rss['length']),hpMin=rss['min'],height=heights(),
                seconds=round(info['route_s']),sha256=info['sha256_log'])
if __name__=='__main__':
    import sys
    for tag in sys.argv[1:]:
        data=track(tag,json.loads((RUN/tag/'journey.json').read_bytes()))
        print('Measured path',tag,len(data['steps']),'samples',len(data['pins']),'landmarks',data['distance'],'blocks')
