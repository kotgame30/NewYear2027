"""Compare two live editions with the same scripted input policy.
The measured interval is the server fight, not setup or world loading.
A defeat is recorded as such. Human completion speed is not inferred.
"""
from common import *
from telemetry import source,inspect
from demo import itinerary
import re
pairs={'trade':('tradeOld','rawReturn'),'defend':('defendOld','shieldReturn'),'duet':('pairOld','pairNew')}
def arena(tag,mode):
    text=source(tag)
    assert 'All dimensions are saved' in text and 'LYS COMPLETE '+mode in text and 'LYS FAILED'not in text
    assert 'OK real start at 210' in text
    m=re.findall(r'LYS (\d+) ARENA_RESULT (\w+) (won|loss) ticks=(\d+)',text)
    assert len(m)==1 and m[0][1]==mode
    status=m[0][2]
    walkers=[]
    for s in text.splitlines():
        if ' WALKER_RESULT ' not in s:continue
        row=dict(x.split('=',1)for x in s.split()[4:])
        walkers.append({k:(v=='true'if v in ('true','false') else round(float(v),3))for k,v in row.items()})
    assert len(walkers)==(2 if mode=='duet' else 1)
    assert all(w['peak']<3 and w['hits']>=2 and w['swings']>=w['hits']for w in walkers)
    if mode=='trade':
        assert all(w['block']==0 for w in walkers)
    else:
        assert all(w['block']>0 and w['durability']>0 for w in walkers)
    if status=='won':
        assert all(w['counted'] and w['min']>0 for w in walkers)
    if status=='loss':assert any(w['min']==0 for w in walkers)
    result=dict(tag=tag,outcome=status,ticks=int(m[0][3]),seconds=int(m[0][3])/20,players=walkers)
    print(tag,status,result['seconds'],'s health',[w['hp']for w in walkers],'hits',[w['hits'] for w in walkers])
    return result
def compare():
    data={}
    for mode,(a,b)in pairs.items():
        first=arena(a,mode);second=arena(b,mode)
        data[mode]=dict(W11=first,revision=second)
        if first['outcome']==second['outcome']:data[mode]['difference_s']=round(second['seconds']-first['seconds'],3)
    (RUN/'arena.json').write_text(json.dumps(data,indent=2)+'\n','utf8')
    return data
def client(before,after):
    a=inspect(before);b=inspect(after,True)
    assert (RUN/before/'itinerary.csv').read_text('utf8').splitlines()==itinerary('walk','before')
    assert a['status'] in ('complete','death','timeout','stuck')
    assert 'survival=SURVIVAL' in source(before) and source(before).count('LYS ARM ')==1
    assert 'DIFFICULTY NORMAL' in source(before).upper()
    common={}
    for point in a['route']:
        if point not in b['route']:continue
        def at(r):
            row=r['route'][point]
            return dict(seconds=(row['tick']-r['start'])/20,hp=row['hp'])
        common[point]=dict(W11=at(a),revision=at(b))
    def subset(r):
        return {key:r.get(key)for key in ('input','sha256_log','status','location_at_exit','route_s','seconds_to_egress','return_s','measured','boss_log_seconds','start','end')}
    data=dict(W11=subset(a),revision=subset(b),same_landmarks=common)
    (RUN/'paces.json').write_text(json.dumps(data,indent=2)+'\n','utf8')
    print(len(common),'shared landmarks')
if __name__=='__main__':
    compare()
    if len(sys.argv)>1:client(*sys.argv[1:])
