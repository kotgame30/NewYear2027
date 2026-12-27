"""Verify the same client across two normal save-and-exit boundaries."""
from common import *
from demo import itinerary
from telemetry import source,inspect
from math import dist
import re
def vec(text):
    return [float(s) for s in text.strip('()').split(', ')]
def check(halt='saveRelay',again='saveCourt',back='backHome'):
    results={};logs=[]
    modes=['halt','reenter','recover']
    statuses=['relay_saved','court_saved','complete']
    steps=itinerary('halt')
    def limit(name):return next(i for i,s in enumerate(steps) if s.startswith(name+','))
    expected=[steps[:limit('echo3')],steps[limit('echo3'):limit('E2')],itinerary('recover')]
    staged=(RUN/'stage/SHA256SUMS.txt').read_text('ascii').splitlines()
    for i,tag in enumerate((halt,again,back)):
        log=source(tag);logs.append(log)
        assert 'LYS FAILED'not in log and 'All dimensions are saved' in log and 'LYS DONE'in log
        assert 'DISPLACED'not in log and 'Using emergency return' not in log
        assert 'NORTH GLASS paused' not in log and 'NORTH aborting' not in log
        assert log.count('LYS ARM ')==(1 if i==0 else 0)
        assert log.count('Distant Light E3 west stair connected')==(1 if i==0 else 0)
        assert (RUN/tag/'client.sha256').read_text('ascii').splitlines()==staged
        assert (RUN/tag/'itinerary.csv').read_text('utf8').splitlines()==itinerary(modes[i])
        item=inspect(tag)
        assert item['status']==statuses[i] and item['measured']['maxStep']<3
        assert list(item['route'])==[r.split(',')[0] for r in expected[i]]
        start=vec(re.search(r'DIFFICULTY \w+ start=(\([^)]+\))',log)[1])
        finish=re.search(r'PAUSE .*? at (\([^)]+\))',log)
        results[tag]=dict(start=start,finish=vec(finish[1])if finish else None,
                          log=item['sha256_log'],status=item['status'],seconds=item['route_s'],
                          reached=list(item['route']),supplies=item['measured'],victory=item['victory'])
    assert dist(results[halt]['finish'],results[again]['start'])<1.6
    assert dist(results[back]['start'],[4076.5,72.,-83.5])<2
    assert re.findall('Distant Light relay step ([0-9])',logs[0])==['1','2']
    assert re.findall('Distant Light relay step ([0-9])',logs[1])==['3','4']
    for i,log in enumerate(logs):
        assert log.count('BLUE TRACE E2 victory recorded')==int(i==2)
        assert log.count('BLUE TRACE E2 active')==int(i!=0)
        assert log.count('BLUE TRACE E1 admitted')==int(i!=0)
    assert results[back]['victory'] and not results[again]['victory']
    (RUN/'reentry.json').write_text(json.dumps(results,indent=2)+'\n','utf8')
    print('PASS two save boundaries, partial relay, ejection after interrupted boss, E3-D1 exit and new E1 admission')
if __name__=='__main__':check(*sys.argv[1:])
