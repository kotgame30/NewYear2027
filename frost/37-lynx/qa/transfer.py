"""Verify W11 to revision migration without replacing the old save."""
from common import RUN
from telemetry import source
from verify import W11,digest
import re,json,math,sys

STAGES={'takenW11':'stock','checkpointW11':'handover','checkpointAfter':'restore','checkpointAgain':'restored','openAfter':'reopen'}
def check():
    logs={}
    for tag,case in STAGES.items():
        data=source(tag)
        assert f'LYS COMPLETE {case}'in data and 'LYS FAILED'not in data and 'All dimensions are saved'in data
        assert 'Using emergency return'not in data and 'Blocked post'not in data
        assert 'BLUE TRACE E2 victory recorded'not in data and 'BLUE TRACE E1 admitted'not in data
        logs[tag]=digest((RUN/(tag+'.log')).read_bytes())
    for tag in ('takenW11','openAfter'):
        path=RUN/(tag+'.snbt')
        assert len(path.read_bytes().splitlines())==6 and digest(path.read_bytes())==W11['stockW11.snbt']
    def parse(tag):
        data=source(tag)
        flags={k:int(v)for k,v in re.findall(r' HANDOFF flag (\S+) (-?\d+)',data)}
        mobs={k:dict(uuid=u,hp=float(hp),max=float(top),lead=lead=='true') for k,u,hp,top,lead in
              re.findall(r' HANDOFF mob (\w+) ([-\w]+) ([\d.]+) ([\d.]+) (true|false)',data)}
        assert set(mobs)=={'guard13','guard14','guard15','guard26','guard27','guard28','guard29'}and len(flags)>12
        return dict(flags=flags,mobs=mobs)
    previous=parse('checkpointW11')
    fresh=parse('checkpointAfter')
    again=parse('checkpointAgain')
    assert fresh['mobs']==again['mobs']
    assert again['flags']==dict(fresh['flags'],dl_echo=1)
    assert set(fresh['flags'])-set(previous['flags'])=={'dl_works_3','dl_works_exit_1'}
    for k,v in previous['flags'].items():assert fresh['flags'][k]==v,k
    scale={'guard13':(15,11.9),'guard14':(25,29.5),'guard15':(18,15),'guard26':(25,17.9),
           'guard27':(23,26.5),'guard28':(23,17.9),'guard29':(12,11.9)}
    for k,(old,top) in scale.items():
        a,b=previous['mobs'][k],fresh['mobs'][k]
        assert a['uuid']==b['uuid']and not a['lead']and a['max']==old and b['max']==top
        assert b['lead']==(k in ('guard14','guard27'))
        assert math.isclose(a['hp']/a['max'],b['hp']/b['max'],abs_tol=.00001)
    assert 'Distant Light relay step 1'in source('checkpointAfter')
    summary=dict(logs=logs,before=previous,after=fresh,reload=again,inventories=W11['stockW11.snbt'])
    (RUN/'transfer.json').write_text(json.dumps(summary,indent=2)+'\n','ascii')
    print('PASS W11 checkpoint transfer',len(previous['flags']),'original flags, seven tracked health ratios through both restarts and six inventories')
if __name__=='__main__':check()
