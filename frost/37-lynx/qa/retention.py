"""Compare repeat inventories against the pristine W11 behavior, not a new kit list."""
from common import *
from verify import inv,digest,W11
from telemetry import source
import nbtlib,re

PROBES=['parkW11','unsealW11','savedW11','parkLynx','unsealLynx','savedLynx']
def position(row):return tuple(int(row[c])for c in 'xyz')
def slots(row):return {int(v['Slot']):v for v in row['Items']}
def inspect():
    root=RUN/'before'
    stock=(RUN/'stockW11.snbt').read_bytes()
    assert digest(stock)==W11['stockW11.snbt']
    inv(root,stock)
    raw={}
    for i,name in enumerate(PROBES):
        stage=('park','unseal','reopen')[i%3]
        log=source(name)
        assert 'LYS COMPLETE '+stage in log and 'All dimensions are saved'in log and 'LYS FAILED'not in log
        if stage=='park':
            assert 'occupied reservoir blocks the change of shift'in log and 'C2 chest retracted'in log
        raw[name]=(RUN/(name+'.snbt')).read_bytes()
    assert raw['parkW11']==raw['parkLynx']
    second=raw['unsealW11']
    assert second==raw['unsealLynx']==raw['savedW11']==raw['savedLynx']
    prior=raw['parkW11'].splitlines()
    assert len(prior)==11 and prior[:6]==stock.splitlines()
    assert prior[6:]==second.splitlines()[:5]
    def read(b):
        rows=[nbtlib.parse_nbt(line)for line in b.decode().splitlines()]
        records={position(r):r for r in rows}
        assert len(rows)==len(records)==6
        return records
    a,b=read(stock),read(second)
    assert a.keys()==b.keys()
    held=0;fill=0;info={}
    key={tuple(row[:3]):name for name,row in json.loads((root/'deferred.json').read_bytes()).items()}
    for p,r in a.items():
        before=slots(r);after=slots(b[p])
        assert r['id']==b[p]['id']and all(after[i]==item for i,item in before.items())
        assert len(after)==len(b[p]['Items'])
        if key[p]=='hatch':assert before==after=={}
        info[key[p]]=dict(pos=p,preserved=sorted(before),added_by_w11=sorted(after.keys()-before.keys()))
        held+=len(before);fill+=len(after)-len(before)
    assert held==19
    def signals(tag):return re.findall(r'LYS \d+ ICE2 (.*)',source(tag))
    steps=signals('unsealW11')
    assert steps==signals('unsealLynx')and len(steps)==len(set(steps))==6
    summary=dict(parked_sha256=digest(raw['parkW11']),second_sha256=digest(second),
        slots_held=held,w11_filled=fill,containers=info,second_path=steps,tests=PROBES)
    (RUN/'repeat.json').write_text(json.dumps(summary,indent=2)+'\n','utf8')
    print('PASS repeat',held,'stacks preserved,',fill,'empty slots filled identically by W11, C2 stow/restore and B7 unchanged')
    return summary

if __name__=='__main__':inspect()
