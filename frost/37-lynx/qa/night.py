"""Separate real E2 contacts from the reproducible target-acquisition fixture."""
from common import *
from telemetry import source
from verify import digest
import re,collections
def night(tag):
    data=source(tag)
    lines=data.splitlines()
    active=next(i for i,row in enumerate(lines)if 'BLUE TRACE E2 active'in row)
    finish=next(i for i,row in enumerate(lines)if 'BLUE TRACE E2 victory recorded'in row)
    assert active<finish
    targets=collections.defaultdict(dict)
    samples=[]
    for row in lines[active+1:finish]:
        found=re.fullmatch(r'LYS (\d+) E2 IMPACT (\w+) (\w+) (\w+) ([\d.]+) ([\d.]+)',row)
        if not found:continue
        tick,p,cause,who,loss,shield=found.groups()
        samples.append([int(tick),p,cause,who,float(loss),float(shield)])
        key=cause if who=='world'else who
        item=targets[p].setdefault(key,dict(events=0,damage=0,blocked=0))
        item['events']+=1
        item['damage']+=float(loss);item['blocked']+=float(shield)
    for player in targets.values():
        for item in player.values():
            item['damage']=round(item['damage'],3);item['blocked']=round(item['blocked'],3)
    assert 'LYS COMPLETE convoy' in data
    proof=dict(tag=tag,sha256_log=digest((RUN/(tag+'.log')).read_bytes()),
               contacts=targets,hits=samples,modules=dict())
    for line in (RUN/(tag+'.sha256')).read_text('ascii').splitlines():
        h,k=line.split('  ');proof['modules'][k]=h
    return proof
def compare(probe,after):
    summary={'fix':night(after)}
    # The first discovery was a random overnight encounter in a local
    # development version. A fresh reproduction may lack this recording.
    if (RUN/'twins03.log').is_file():summary['observation']=night('twins03')
    if (RUN/'twinsW11.log').is_file() and 'LYS COMPLETE convoy' in source('twinsW11'):
        summary['campaign']=night('twinsW11')
    for key in ('visitorsOld',probe):
        evidence=source(key)
        assert 'All dimensions are saved'in evidence and 'LYS COMPLETE visitors'in evidence
        assert 'LYS FAILED'not in evidence
        lines=[s for s in evidence.splitlines()if s.startswith('LYS ')and ' OK 'in s]
        if key=='visitorsOld':
            assert any('W11 overnight interference reproduced'in row for row in lines)
        else:
            for check in ('preexisting pursuit released','no simultaneous night aggro','outside courtyard unchanged',
                          'attacked monster can fight back','normal target restored after exit','visitor can walk'):
                assert any(check in row for row in lines)
        summary[key]=dict(log_sha256=digest((RUN/(key+'.log')).read_bytes()),checks=lines)
    for kind in ('observation','campaign','fix'):
        if kind in summary:print(kind,'direct E2 hits',dict(summary[kind]['contacts']))
    (RUN/'night.json').write_text(json.dumps(summary,indent=2)+'\n','ascii')
if __name__=='__main__':compare(*sys.argv[1:])
