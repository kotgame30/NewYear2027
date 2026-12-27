"""Survey the saved, fully generated test area. No writes to region files."""
from survey import *
import re
world=Path("runs/server/Frost1211")
def voxels(c):
    for s in c['sections']:
        if 'block_states' not in s:continue
        y=int(s['Y'])*16
        bs=s['block_states']
        names=[str(p['Name']) for p in bs['palette']]
        if len(names)==1:ar=np.zeros(4096,dtype='i')
        else:
            bits=max(4,(len(names)-1).bit_length());width=64//bits
            values=np.array(bs['data'],dtype=np.int64).view(np.uint64)
            ar=((values[:,None]>>np.arange(0,width*bits,bits,dtype=np.uint64)[None,:])&((1<<bits)-1)).reshape(-1)[:4096]
        yield y,names,ar.reshape(16,16,16).transpose(2,0,1)
def scout():
    a=np.zeros((336,160,400),dtype='uint16')
    names={'missing':0}
    be=[]
    for cx in range(-35,-14):
        for cz in range(-220,-195):
            c=chunk(world,cx,cz)
            if not c or c['Status']!='minecraft:full':continue
            u=cx*16+560;v=cz*16+3520
            be.extend([(int(b['x']),int(b['y']),int(b['z']),str(b['id'])) for b in c['block_entities']])
            for y,pal,arr in voxels(c):
                if not -64<=y<96:continue
                a[u:u+16,y+64:y+80,v:v+16]=np.array([names.setdefault(t,len(names)) for t in pal])[arr]
    print('full',np.count_nonzero(a[:,0,:])//256,'be',Counter(q[3] for q in be))
    np.savez('runs/terrain.npz',volume=a,names=np.array(list(names)),be=np.array(be))
def rank():
    v=np.load('runs/terrain.npz')
    arr=v['volume'];names=list(map(str,v['names']))
    code=(ROOT/'theatre/src/fw/theatre/SnowBuild.java').read_text('utf8')
    accept=set(re.findall('"([a-z0-9_]+)"',code[code.index('String> STONE'):code.index('private static boolean terrain')]))
    def ok(key):
        if ':' not in key:return False
        ns,b=key.split(':')
        return ns in {'windswept','create','minecraft'} and (b in accept or b.endswith(('_ore','_sapling','_leaves')) or b in ('birch_log','spruce_log','oak_log'))
    good=np.array([ok(k) for k in names])
    missing=(arr[:,0,:]==0)
    print('bad',[(k,int(c)) for k,c in zip(names,np.bincount(arr.reshape(-1))) if not ok(k) and c>0][:28])
    # Ignore canopies when measuring height. Water and glacial ice are not land.
    ground=np.array([k.split(':')[-1] in {'grass_block','dirt','coarse_dirt','gravel','stone','podzol','snow_block','sand','packed_ice','clay','moss_block','ice','water'} for k in names])
    above=ground[arr[:,120:,:]]
    height=95-above[:,::-1,:].argmax(axis=1)
    wet=np.isin(arr[np.arange(len(arr))[:,None],height+64,np.arange(400)[None,:]], [i for i,k in enumerate(names) if k.endswith((':water',':ice'))])
    forbid=np.transpose(np.nonzero(~good[arr]&~missing[:,None,:]))+np.array([-560,-64,-3520])
    be=np.array([[int(t) for t in row[:3]] for row in v['be']])
    lucky=np.array([list(map(int,r.split('\t')[1:])) for r in (world/'frost-outer-lucky.tsv').read_text().splitlines()])
    forbid=forbid[forbid[:,1]>=-47]
    raw=layout()[1]
    underground=raw[48:192,:160,59:164]!=0
    roof=63-underground[:,::-1,:].argmax(axis=1)
    roof[~underground.any(axis=1)]=-90
    result=[]
    rejects=Counter()
    for u in range(25,207):
        for t in range(102,355):
            x=u-560;z=t-3520
            if height[u,t] not in range(64,74) or wet[u,t]:continue
            # A walkable apron faces south at ground Y=67.
            patio=height[u-6:u+7,t+11:t+21]
            facade=height[u-23:u+10,t-10:t+14]
            if abs(patio.mean()-67)>3.9 or patio.max()>76 or patio.min()<62 or facade.max()>84 or facade.min()<61:continue
            if missing[u-22:u+129,t-99:t+45].any():continue
            if wet[u-6:u+7,t+9:t+19].any():continue
            if np.any((lucky[:,0]>=x-23)&(lucky[:,0]<=x+128)&(lucky[:,2]>=z-100)&(lucky[:,2]<=z+16)&(lucky[:,1]<65)):continue
            if np.any((abs(lucky[:,0]-x+7)<19)&(abs(lucky[:,2]-z)<20)):continue
            if len(be) and np.any((be[:,0]>=x-22)&(be[:,0]<=x+126)&(be[:,2]>=z-99)&(be[:,2]<=z+15)&(be[:,1]<=57)&(be[:,1]>=-45)):continue
            if len(forbid):
                rel=forbid-[x,0,z]
                q=rel[(rel[:,0]>=-22)&(rel[:,0]<=128)&(rel[:,2]>=-99)&(rel[:,2]<=44)]
                wh=q[raw[q[:,0]+64,q[:,1]+96,64-q[:,2]]!=0]
                if len(wh):
                    for i,j,k in wh[:4]:rejects[names[arr[u+i,j+64,t+k]]]+=1
                    continue
            gap=height[u-16:u+128,t-99:t+6][:,::-1]-roof
            if gap.min()<=0:continue
            deck=height[u-15:u+127,t-99:t+4]
            score=(np.mean(abs(height[u-3:u+4,t+13:t+18]-67))*1.6+np.sum(gap<=2)*.004+np.mean(abs(patio-67))+np.mean(abs(facade-67))*.48+max(facade.max()-72,0)*.24
                   +max(65-deck.min(),0)*.32+np.mean(wet[u-15:u+127,t-99:t+4])*4)
            result.append((round(float(score),3),x,z,int(facade.min()),int(facade.max()),int(patio.min()),int(patio.max()),int(deck.min())))
    print('candidates',len(result),'rejects',rejects)
    picked=[]
    for candidate in sorted(result):
        if all(math.dist(k[1:3],candidate[1:3])>=3 for k in picked):picked.append(candidate)
        if len(picked)>12:break
    print(*picked,sep='\n')
if __name__=='__main__':
    if 'reuse' not in sys.argv:scout()
    rank()
