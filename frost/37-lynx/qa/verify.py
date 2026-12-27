"""Fail closed on any inventory, loot/seed, reward code or container delta."""
from common import *
import re
import collections
import nbtlib
import numpy as np
W11={
    'storage.json':'953f87b6a4914c99d35d2826e5f092aac8e531ae97005ae49a880a0248462034',
    'lucky.json':'7120cee956875833ba04c81bafc1b5d64cc5f488083328f17ee96f41cd97d6f4',
    'stockW11.snbt':'1221e4eae2194d0c1e914ed4481f115fa9bd9d1c4249d0459756b472034754d7'
}
def digest(b):return hashlib.sha256(b).hexdigest()
def load(p):return json.loads(p.read_bytes())
def terrain(start,end):
    a,b=(np.load(path/'blocks.npz') for path in (start,end))
    lookup={name:i for i,name in enumerate(a['p'])}
    before=a['a'];after=b['a']
    cells=np.where(before!=np.array([lookup.get(n,65535) for n in b['p']],dtype='u2')[after])
    y,z,x=cells
    location=np.column_stack([x+3744,y+32,z-320])
    assert len(x)>0 and np.all(location>=[3786,32,-301]) and np.all(location<=[4178,183,-16])
    def counts(source,array):
        names=[str(k).split('[')[0] for k in source['p']]
        return collections.Counter(names[i] for i in array[cells])
    old=counts(a,before);new=counts(b,after)
    # The only non-additive changes must equal every cell in the documented
    # E3 profile, including old material, direction bits and hanging lamps.
    with zipfile.ZipFile(RUN/'stage/BlueTrace.jar') as jar:
        raw=jar.read('evacuation.map')
    assert digest(raw)=='ec3f50bb135c6f9015e8b12c5b627cc550faa6c76c240d5277569135156ab597'
    allowed=set()
    pa,pb=a['p'],b['p']
    for entry in raw.decode('ascii').splitlines():
        xx,yy,zz,orig,finish=entry.split()
        i,j,k=map(int,(xx,yy,zz))
        assert 4045<=i<=4052 and 65<=j<=80 and -135<=k<=-82
        where=j-32,k+320,i-3744
        was,now=str(pa[before[where]]),str(pb[after[where]])
        assert orig==was.split('[')[0] and finish.split('[')[0]==now.split('[')[0],(entry,was,now)
        if '['in finish:
            assert set(finish.split('[')[1][:-1].split(','))<=set(now.split('[')[1][:-1].split(',')),entry
        assert (i,j,k) not in allowed
        allowed.add((i,j,k))
    assert len(allowed)==1817
    edited=[tuple(v)for v in location if tuple(v) in allowed]
    for v,idx in zip(location,before[cells]):
        if tuple(v) not in allowed:assert str(pa[idx]).split('[')[0] in ('air','light','snow'),(v,pa[idx])
    for v in location:
        assert not (4084<=v[0]<=4127 and -105<=v[2]<=-63 and 71<=v[1]<=75),v
    return {'changed':len(y),'from':dict(old),'to':dict(new),'evacuation_drawing':digest(raw),'evacuation_changes':len(edited),
            'min':location.min(axis=0).tolist(),'max':location.max(axis=0).tolist()}
def inv(start,stock):
    rows=[nbtlib.parse_nbt(x) for x in stock.decode().splitlines()]
    targets={tuple(v[:3]):v[-1] for v in load(start/'deferred.json').values()}
    assert len(rows)==len(targets)==6
    for r in rows:
        loc=tuple(map(int,(r['x'],r['y'],r['z'])))
        planned=targets.pop(loc)
        found={str(int(item['Slot'])):[str(item['id']).split(':')[-1],int(item['count'])] for item in r['Items']}
        assert len(found)==len(r['Items']) and found==planned,(loc,found,planned)
    assert not targets
def modules(first,second):
    result={};matched=[]
    allowed=set('Trace Lynx LynxClient Watch HoundRig LynxLab Patrol PatrolVisual SluiceCombat SnowHound WatchmanCombat NorthAssets NorthRender'.split())
    protected=re.compile(r'loot|treasure|supplies|thaw|watch\$record|stash|reward|chest|restock|payout|returns|journal',re.I)
    out=RUN/'stage'
    for name in sorted(first):
        if not (name.startswith('mods/') or name.endswith('.csv')):continue
        if first[name]==second[name]:
            matched.append(name);continue
        assert name in ['mods/'+x+'.jar' for x in ('BlueTrace','FrostNorth','FrostLynxLab','FrostLynx')],name
        mod=out/P(name).name
        assert digest(mod.read_bytes())==second[name],('server sample is stale',name)
        with zipfile.ZipFile(BASE/name) as a,zipfile.ZipFile(mod) as b:
            old={k for k in a.namelist() if not k.endswith('/')}
            new={k for k in b.namelist() if not k.endswith('/')}
            assert old<=new,(name,old-new)
            diff=(new-old)|{k for k in old if a.read(k)!=b.read(k)}
            for k in diff:
                assert not protected.search(k),(name,k)
                if k in old and k.endswith('.class'):
                    assert k.rsplit('/',1)[1].split('$')[0].split('.')[0] in allowed,(name,k)
            result[name]={'sha256':second[name],'unchanged_protected':{k:digest(b.read(k)) for k in sorted(old) if protected.search(k)}}
    assert len(result)==4 and len([n for n in matched if n.endswith('.jar')])==20
    return result,matched
def verify(finish='after',test='stockReturn'):
    start=RUN/'before';end=RUN/finish
    summary={}
    for f in ('storage.json','lucky.json','types.json','chunks.json','deferred.json'):
        raw=(start/f).read_bytes()
        assert raw==(end/f).read_bytes(),f
        if f in W11:assert digest(raw)==W11[f]
        summary[f]={'records':len(json.loads(raw)),'sha256':digest(raw)}
    state=load(start/'progress.json');other=load(end/'progress.json')
    assert all(other[k]==v for k,v in state.items())
    added={k:other[k] for k in other.keys()-state.keys()}
    assert all(k.startswith('dl_works_') for k in added)
    summary['added_save_keys']=added
    summary['blocks']=terrain(start,end)
    summary['modules'],summary['unchanged']=modules(load(start/'hashes.json'),load(end/'hashes.json'))
    if test!='-':
        stock=(RUN/'stockW11.snbt').read_bytes()
        assert digest(stock)==W11['stockW11.snbt']
        inv(start,stock)
        for tag in ('stockW11b',test,test+'b'):
            assert stock==(RUN/(tag+'.snbt')).read_bytes(),tag
        summary['six_inventory_opens']={'sha256':digest(stock),'files':['stockW11','stockW11b',test,test+'b']}
    (end/'comparison.json').write_text(json.dumps(summary,ensure_ascii=False,indent=2,sort_keys=True)+'\n','utf8')
    print('PASS',finish,summary['storage.json']['records'],'storage records,',summary['lucky.json']['records'],'lucky,',
          len(summary['unchanged']),'unchanged jars/csv,',summary['blocks']['changed'],'cells,',test)
if __name__=='__main__':verify(*sys.argv[1:])
