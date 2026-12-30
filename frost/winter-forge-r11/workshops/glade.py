from survey import *
def terrain(d):
    if d['block_entities'] or d['structures']['starts'] or d['InhabitedTime'] or d['entities'] or d.get('isLightOn'):return
    hi=indices(d['Heightmaps']['WORLD_SURFACE'],9,256).reshape(16,16)-65
    if np.median(hi)<63 or np.min(hi)<55:return
    top=hi.max()
    field=np.full((top-50+1,16,16),5,dtype='int16')
    names=set()
    for y,tag in blocks(d).items():
        if y*16>top or y<3:continue
        vals=[name(v)for v in tag['palette']]
        names.update(vals)
        if any('luckygroundwork' in x for x in vals):return
        idx=np.array([0 if k in CLEAR else 1 if k in GROUND else 2 if k in ('ice','water','powder_snow','packed_ice') else 3 if k.endswith(('_leaves','_log','_wood'))else 4 for k in vals])
        a=max(y*16,50);b=min(y*16+16,top+1)
        field[a-50:b-50]=idx[layers(tag)[a-y*16:b-y*16]]
    # First non-plant solid cell of every column must be natural ground.
    hk=top-np.argmax(field[::-1]!=0,axis=0)
    zz,xx=np.indices((16,16))
    surface=field[hk-50,zz,xx]
    for x,z in [(8,8),(7,7),(8,7),(7,8)]:
        area=np.s_[z-5:z+6,x-5:x+6];inner=np.s_[z-4:z+5,x-4:x+5]
        H=hk[area];mid=int(np.median(hk[inner]))
        if mid<63 or (surface[area]!=1).any() or H.min()<mid-2 or H.max()>mid+2:continue
        patch=hk[inner]
        if patch.min()<mid-1 or patch.max()>mid+1:continue
        if np.min(field[mid-52:mid-51,z-5:z+6,x-5:x+6])==0:continue
        if np.max(hi[area]-H)>2:continue
        if (surface==3).sum()<5:continue
        y=next(v for v in d['sections']if int(v['Y'])==mid//16)
        biome=str(y['biomes']['palette'][0]).split(':')[-1]
        return x,mid,z,biome,np.round(H.std(),3),H.tolist()
targets=[(-415,-3970),(827,-3440),(2340,-3720),(3740,-3340),(-450,-1880),(1040,-2280),(2410,-1390),(3840,-1820),(-520,0),(1100,465),(2150,-230),(3080,575)]
def search():
    demo=work/'original/Demo_World'
    near=lucky(demo)
    spots=[]
    for x,z,s in json.loads((work/'regions.json').read_text()):
        if s!='initialize_light':continue
        X=x*16+8;Z=z*16+8
        dx=np.min(((near-(X,Z))**2).sum(1))**.5
        dist=min(math.hypot(X-i,Z-j)for i,j in targets)
        if dx>=19 and dist<710:spots.append((region(x,z),x,z,float(dx)))
    print('survey',len(spots),flush=True)
    prev=None;valid=[]
    for file,x,z,dx in sorted(spots):
        if file!=prev:
            b=(demo/'region'/file).read_bytes();prev=file
        payload0=zlib.decompress(payload(b,x,z))
        d=n.File.parse(io.BytesIO(payload0))
        e=terrain(d)
        if e is None:continue
        u,h,v,biome,slope,H=e
        X=x*16+u;Z=z*16+v
        valid.append([X,h,Z,biome,float(slope),round(float(np.min(((near-(X,Z))**2).sum(1))**.5),1),H])
    print(len(valid),Counter(v[3]for v in valid))
    (work/'forested.json').write_text(json.dumps(valid))
    for j,(i,k)in enumerate(targets):
        v=sorted(valid,key=lambda a:math.hypot(i-a[0],k-a[2])+a[4]*72)
        print(j,[(a[0],a[1],a[2],a[3],a[4])for a in v[:2]])

if __name__=='__main__':search()
