"""Audit only the changes following the protected stair and shatter fixes.
One actor-registration class, the tree, three fittings and separately named static conservatory props.
No changes to existing lamps or animations. No new trigger, loot or logic through placements.
"""
from pathlib import Path as P
import argparse,io,json,hashlib,struct,sys,zipfile
sys.path.insert(0,str(P(__file__).parent.resolve()))
from payout import inspect
from boundary import digest

def h(raw):return hashlib.sha256(raw).hexdigest()

def bank(raw):
    f=io.BytesIO(raw)
    def uint(n=4):return int.from_bytes(f.read(n),'big')
    def key():return f.read(uint(2)).decode('utf8')
    assert f.read(4)==b'NTH1'
    models={}
    for _ in range(uint()):
        begin=f.tell()
        name=key(); count=uint()
        q=0;lit=[]
        for _ in range(count):
            bone=key()
            n=uint()
            q+=n
            data=f.read(96*n)
            if name in ('d03_culvert','d03_hot_wall','d03_steam_pipe'):
                for j in range(0,len(data),96):
                    if struct.unpack_from('>f',data,j+12)[0]:
                        lit.append((bone,h(data[j:j+96])))
        pose=f.tell()
        f.seek(48*count,1)
        n=uint()
        for _ in range(n):
            key();f.seek(48*count*uint(),1)
        end=f.tell()
        f.seek(24,1)
        assert name not in models
        models[name]=dict(mesh=h(raw[begin:f.tell()]),clips=n,bones=count,quads=q,
                          transforms=h(raw[pose:end]),lit=lit)
    assert f.tell()==len(raw)
    return models

def checked_registration(left,right,k):
    a=left.read(k);b=right.read(k)
    assert h(a)=='4c548f746bb2f803af7b9f060152f82d97ac9ac5e9b72103f307fd33a615daa0'
    assert h(b)=='b972421883e22320cad7764cadf7b37abe134520ea663fde95e3746c6d947768'
    before=inspect(P(left.filename),'Nocturne');after=inspect(P(right.filename),'Nocturne')
    diff=sorted(k for k in before if before[k]!=after[k])
    assert before.keys()==after.keys()
    assert [s.split('(')[0].split()[-1] for s in diff]==['spawn','tick']
    assert any('ServerLevel.areEntitiesLoaded:' in s for s in after[diff[1]])
    assert any('ServerLevel.tryAddFreshEntityWithPassengers:' in s for s in after[diff[0]])
    assert any('ServerLevel.addFreshEntity:' in s for s in after[diff[0]])
    return dict(pre=h(a),post=h(b),methods=diff)

def decor(left,right):
    prefix='assets/fwlastlightdecor/'
    a,b=[bank(f.read(prefix+'north.bin')) for f in (left,right)]
    assert list(b)[:len(a)]==list(a)
    changed={k for k in a if b[k]!=a[k]}
    assert changed=={'flare_0','flare_1','flare_2','winter_elm','d03_hot_wall','d03_culvert',
                     'd03_truss_roof','d03_steam_pipe','d03_snow_flare_0','d03_snow_flare_1','d03_snow_flare_2','d03_root_collar'},changed
    for name in changed:
        x,y=a[name],b[name]
        for field in ('bones','clips','transforms','lit'):assert x[field]==y[field],(name,field)
        if not name.startswith('d03_'):assert x['quads']==y['quads']
    new=set(b)-set(a)
    assert new=={'d03_orangery_'+s for s in ('pier','light','bow','roof','box','hips','willow','thyme')},new
    assert all(b[n]['clips']==0 and b[n]['bones']==1 for n in new)
    loc,other=[f.read(prefix+'placements.csv') for f in (left,right)]
    assert other.startswith(loc) and loc.endswith(b'\n')
    added=[s.split(',') for s in other[len(loc):].decode('utf8').splitlines()]
    assert len(added)==34 and {r[1] for r in added}==new
    for i,r in enumerate(added):
        assert len(r)==10 and r[0]=='d03_'+str(i+436) and all(t=='' for t in r[6:9])
        x,y,z=map(float,r[2:5])
        assert 2234<=x<=2256 and 146<=y<148 and -2827<=z<=-2821
    lights={k:len(a[k]['lit']) for k in ('d03_hot_wall','d03_culvert','d03_steam_pipe')}
    return dict(unchanged=len(a)-len(changed),changed=sorted(changed),added=sorted(new),anchors=len(added),
                original=len(loc.splitlines()),total=len(other.splitlines()),meshes=len(b),fittings=lights,
                extraQuads=sum(m['quads'] for k,m in b.items() if k.startswith('d03_')))

def compare(old,new):
    report={}
    for name in ('Nocturne.jar','FrostLastLightDecor.jar'):
        with zipfile.ZipFile(old/name) as left,zipfile.ZipFile(new/name) as right:
            a,b=left.namelist(),right.namelist()
            assert len(a)==len(b)==len(set(a)) and set(a)==set(b)
            changes=sorted(k for k in a if left.read(k)!=right.read(k))
            detail={}
            if name=='Nocturne.jar':
                assert changes==['fw/ll/Nocturne.class']
                detail=checked_registration(left,right,changes[0])
            else:
                assert changes==['assets/fwlastlightdecor/'+k for k in ('north.bin','placements.csv')]
                detail=decor(left,right)
            report[name]=dict(source=digest(old/name),release=digest(new/name),identicalEntries=len(a)-len(changes),
                              entries=changes,detail=detail)
    return report

if __name__=='__main__':
    a=argparse.ArgumentParser()
    a.add_argument('old',type=P)
    a.add_argument('new',type=P)
    a.add_argument('--out',type=P)
    args=a.parse_args()
    result=compare(args.old,args.new)
    if args.out:args.out.write_text(json.dumps(result,indent=2)+'\n','utf8')
    for jar,v in result.items():print(jar,v['identicalEntries'],v['detail'])
