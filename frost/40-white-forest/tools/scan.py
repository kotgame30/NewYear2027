from anvil import *
import json,sys
from collections import Counter
X0,Z0=-320,384
COUNT=46
def scan(survey,cache):
    cache=Path(cache)
    cache.mkdir(exist_ok=True,parents=True)
    ref=Regions(Path(survey)/'region')
    pal=Palette()
    mat=np.zeros((384,16*COUNT,16*COUNT),np.uint16)
    be=[];starts=[];types=Counter();biomes=Counter()
    for r in range(COUNT):
        for j in range(COUNT):
            cx,cz=X0//16+j,Z0//16+r
            c=ref.get(cx,cz)
            if str(c['Status'])!='minecraft:full': raise ValueError((cx,cz,c['Status']))
            assert int(c['xPos'])==cx and int(c['zPos'])==cz
            mat[:,r*16:r*16+16,j*16:j*16+16]=pal.read(c)
            for k in c['block_entities']:
                be.append([str(k['id']),int(k['x']),int(k['y']),int(k['z'])])
                types[str(k['id'])]+=1
            for k,v in c['structures']['starts'].items():
                if v['id']!='INVALID':starts.append([k,cx,cz])
            for s in c['sections']:
                if s['Y']==5 and 'biomes' in s:biomes.update(map(str,s['biomes']['palette']))
    names=pal.names()
    ign=np.array([k in ('air','void_air','cave_air','snow','vine','beehive','dead_bush','lily_of_the_valley','moss_carpet','pink_petals','poppy','grass','dandelion','sweet_berry_bush','pumpkin','sugar_cane','lilac','peony','rose_bush','sunflower','kelp','kelp_plant','lily_pad') or any(s in k for s in ('leaves','log','branch','berry','mushroom','sapling','fern','flower','grass','bluebells','foxglove','blue_rose','lucky','vine','bush','sprout','roots','tall_grass','pinecone','ginger_plant','wild_ginger','lupine','_rose','nightshade','moss_carpet','elder_wing','moss_campion','bee_nest')) for k in names])
    ign[[i for i,k in enumerate(names) if k in ('grass_block','dirt','coarse_dirt')]]=False
    height=(319-np.argmax(~ign[mat[::-1]],axis=0)).astype(np.int16)
    top=mat[height+64,*np.indices(height.shape)]
    print(types,biomes,Counter(k for k,_,_ in starts))
    print(Counter(np.asarray(names)[top].ravel()).most_common(24))
    np.save(cache/'ground.npy',mat)
    np.save(cache/'top.npy',height)
    (cache/'ground.json').write_text(json.dumps(dict(labels=[label(k) for k in pal.states],entities=be,starts=starts),indent=1))
if __name__=='__main__':scan(*sys.argv[1:])
