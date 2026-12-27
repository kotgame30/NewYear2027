"""Fork the client's interrupted E2 save. Let the boss defeat the player,
request a real Survival respawn, then compare the shared mechanisms on disk.
No save is written or edited by the probe. Minecraft saves the test fork.
"""
from common import *
from telemetry import source
from verify import digest
from demo import itinerary
import re,nbtlib
MAIN=GAME/'saves/Demo_World'
FORK=GAME/'saves/LynxPass'
KEY=RUN/'interrupted.json'

def switches(path):
    route=nbtlib.load(path/'data/bluetrace_route.dat')['data']
    journal=nbtlib.load(path/'data/frostlynx_trace.dat')['data']
    names='signal upgate handle descend wheel sluice weight short arena'.split()
    assert set(names)<=set(route) and all(route[n]>0 for n in names)
    assert not int(journal['paid'])
    return {k:int(v)for k,v in sorted(route.items())}

def fork(prior='saveCourt'):
    assert (GAME/'.lys-owned').is_file()and (MAIN/'.lys-owned').is_file()
    assert 'FINISH court_saved'in source(prior)and 'All dimensions are saved'in source(prior)
    assert not FORK.exists()and not KEY.exists()
    assert (GAME/'route.csv').read_text('utf8').splitlines()==itinerary('halt')
    assert itinerary('halt')[int((GAME/'progress.txt').read_text('ascii'))].startswith('E2,')
    status=switches(MAIN)
    shutil.copytree(MAIN,FORK,ignore=shutil.ignore_patterns('session.lock'))
    assert status==switches(FORK)
    files=['level.dat','data/bluetrace_route.dat','data/frostlynx_trace.dat']
    before={n:digest((MAIN/n).read_bytes())for n in files}
    assert before=={n:digest((FORK/n).read_bytes())for n in files}
    KEY.write_text(json.dumps(dict(tag=prior,sha256=before,flags=status),indent=2)+'\n','ascii')
    print('Copied the interrupted save to an independent client slot.',len(status),'flags')

def check(tag='fallAtE2'):
    data=json.loads(KEY.read_bytes())
    summary=source(tag)
    assert 'LYS DONE'in summary and 'LYS FAILED'not in summary and 'All dimensions are saved' in summary
    assert (RUN/tag/'client.sha256').read_bytes().splitlines()==(RUN/'stage/SHA256SUMS.txt').read_bytes().splitlines()
    assert not re.search(r'LYS ARM |BLUE TRACE E2 victory recorded|DISPLACED|Using emergency return',summary)
    assert summary.count('BLUE TRACE E1 admitted')==summary.count('BLUE TRACE E2 active')==1
    assert 'FINISH respawned won=false'in summary and 'reset=true'in summary
    lines=[s for s in summary.splitlines()if s.startswith('LYS ')]
    marks={}
    for word in ('HOLD','FALL','RESPAWN','REVIVE','CHECKPOINT'):
        selected=[s for s in lines if (' '+word+' ')in s]
        assert len(selected)==1,(word,selected)
        marks[word]=selected[0]
    ticks=[int(s.split()[1])for s in marks.values()]
    assert ticks==sorted(ticks)
    hits=[s for s in lines if 'IMPACT ' in s and ' lamplighter 'in s]
    assert hits
    state=switches(FORK)
    assert all(state[key]==value for key,value in data['flags'].items()if not key.startswith('spent_'))
    assert (RUN/tag/'fallen.png').stat().st_size>10000 and (RUN/tag/'finish.png').stat().st_size>10000
    record=dict(tag=tag,sha256_log=digest((RUN/(tag+'.log')).read_bytes()),interrupted=data,events=marks,
                boss_contacts=hits,after=state,paid=False,victory=False)
    (RUN/'respawn.json').write_text(json.dumps(record,ensure_ascii=False,indent=2)+'\n','utf8')
    print('PASS real death and respawn from an interrupted solo save, no boss pass or victory.',marks['CHECKPOINT'])

if __name__=='__main__':{'fork':fork,'check':check}[sys.argv[1]](*sys.argv[2:])
