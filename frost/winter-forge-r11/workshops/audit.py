from patch import *
from collections import deque
from apply import check,execute
def route(h):
    ok={'air','snow','gray_carpet','white_carpet','green_carpet','cyan_carpet','red_carpet','purple_carpet','dirt_path'}
    def passable(x,y,z):
        return h.at(x,y,z)in ok and h.at(x,y+1,z)in ok and h.at(x,y-1,z)not in ok-{'dirt_path'}
    entry=(0,1,h.d+1)
    assert passable(*entry)
    queue=deque([entry]);path={entry}
    while queue:
        x,y,z=queue.popleft()
        for u,v in [(0,1),(0,-1),(-1,0),(1,0)]:
            if max(abs(x+u),abs(z+v))>7:continue
            for b in [y,y-1,y+1]:
                loc=x+u,b,z+v
                if loc not in path and passable(*loc):
                    path.add(loc);queue.append(loc)
    assert any(z==7 and abs(x)<3 for x,y,z in path),h.id
    assert (0,1,0)in path,h.id
    if h.id in (4,6):
        assert (-1,1,1)in path and h.at(-1,0,1)=='spruce_trapdoor'
        assert all(h.at(-1,b,1)=='ladder' for b in (-1,-2,-3))
        assert all(passable(0,-3,z)for z in (-1,0,1))
        path.add((0,-3,-1))
    for px,py,pz in h.caches:
        assert any(abs(x-px)+abs(z-pz)==1 and abs(y-py)<=1 for x,y,z in path),(h.title,px,py,pz)
    return len(path)
def audit(world,played=False):
    for i,site in enumerate(sites):
        h=Hut(i)
        access=route(h)
        d=getchunk(world,site)
        if played:assert d['Status']=='minecraft:full',(site,d['Status'])
        entities={(int(v['x']),int(v['y']),int(v['z'])):v for v in d['block_entities']}
        grid={y:(layers(sec),sec['palette']) for y,sec in blocks(d).items()}
        changes=Counter()
        for spot,entry in h.map.items():
            x,y,z=xyz(site,*spot);ary,pal=grid[y//16]
            b=name(pal[int(ary[y%16,z%16,x%16])])
            if b!=entry[0] and not b.endswith('_ore'):changes[entry[0],b]+=1
            if entry[0]=='chest':
                chest=entities[x,y,z]
                assert b=='chest' and chest['id']=='minecraft:chest'
                assert h.title in chest['CustomName'] and len(chest['Items'])==2
                assert all(k['id'].startswith('minecraft:') for k in chest['Items'])
        if not played:assert not changes,changes
        print(i+1,access,'nodes',len(h.caches),'caches',dict(changes))
def exercise(job):
    package=work/(job+'.zip')
    test=Path(os.environ['TEMP'])/'WinterHearth30'/('rehearsal'+job)
    src=work/'original/PointsQA1'
    with zipfile.ZipFile(package)as z:places=json.loads(z.read('places.json'))
    (test/'region').mkdir(parents=True)
    for k in ('session.lock','fjord.campaign','lucky-sites.tsv'):shutil.copyfile(src/k,test/k)
    for item in places:shutil.copyfile(src/'region'/item['region'],test/'region'/item['region'])
    def files():return {f.name:digest(f.read_bytes())for f in (test/'region').glob('*')}
    old=files()
    try: execute([test],package,work/'rehearsal',True,interrupt=5)
    except InterruptedError:pass
    else:raise AssertionError('Expected test interruption')
    assert files()==old
    execute([test],package,work/'rehearsal',True)
    now=files()
    assert len(set(old.values())-set(now.values()))==12
    execute([test],package,work/'rehearsal',True)
    assert files()==now
    audit(test)
if __name__=='__main__':exercise(sys.argv[1])
