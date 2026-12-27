"""Repeat the cooperative and solo runs with steak. Observe total remaining durability."""
from convoy import report
from common import RUN,json,sys
from telemetry import source,inspect
import re

def measure(tag='campReturn'):
    trace=report(tag,'after')
    result={'tag':tag,'sha256_log':trace['sha256_log'],'pilots':trace['pilots'],
            'posts':trace['posts'],'egress_s':trace['egress_s'],'total_s':trace['total_s'],
            'points':trace['points'],'gear':{}}
    gear(result,2)
    save('camp',result)
    print('PASS conventional food and exactly one spare iron sword and shield each')

def gear(result,people):
    tag=result['tag']
    tools=4-people
    for t,who,stage,pack in re.findall(r'^LYS (\d+) \S+ KIT ([12]) (\w+) (.+)$',source(tag),re.M):
        held={pair.split('=')[0]:int(pair.split('=')[1]) for pair in pack.split()}
        if stage=='start':assert held['gold']==0
        assert min(held.values())>=0
        if stage=='start':
            assert held['steak']==24 and held['sword']==tools*250 and held['shield']==tools*336
            assert held['armor']==825
        else:assert int(t)==result['points'][stage]['tick']
        slots=result['gear'].setdefault(who,{})
        assert stage not in slots
        slots[stage]=dict(tick=int(t),**held)
    assert set(result['gear'])==set('12'[:people])
    for n,slots in result['gear'].items():
        assert list(slots)==['start','A6','B8','C7','threshold','E2','D1exit']
        assert slots['D1exit']['tick']==result['points']['D1exit']['tick']
        for field in ('sword','steak','shield','armor'):
            values=[info[field]for info in slots.values()]
            assert 0<=values[-1]<values[0] and values==sorted(values,reverse=True),(n,field,values)
        print('Pilot',n,slots['D1exit'])
def save(name,result):
    (RUN/(name+'.json')).write_text(json.dumps(result,indent=2)+'\n','ascii')

def solo(tag='campAlone'):
    assert (RUN/tag/'client.sha256').read_bytes().splitlines()==(RUN/'stage/SHA256SUMS.txt').read_bytes().splitlines()
    trace=inspect(tag,True)
    result={'tag':tag,'sha256_log':trace['sha256_log'],'gear':{},
            'total_s':trace['route_s'],'points':trace['route'],'measured':trace['measured']}
    gear(result,1)
    events=re.findall(r'^LYS (\d+) (\w+) RATION (\w+)$',source(tag),re.M)
    assert events and all(e[-1]=='beef'for e in events)
    result['eating']=events
    use=result['gear']['1']['start']['steak']-result['gear']['1']['D1exit']['steak']
    assert 0<use<=len(events)
    print('PASS solo with unenchanted iron, two spare swords and shields, steaks used',use)
    save('camp-solo',result)
if __name__=='__main__':
    if sys.argv[1:2]==['solo']:solo(*sys.argv[2:])
    else:measure(*sys.argv[1:])
