"""Assemble original trace excerpts with input fingerprints for the local viewer."""
from common import *
from telemetry import source
import csv,re
from verify import W11,digest
from retention import PROBES
from transfer import STAGES

def ridge_report(updated='ridgeReturn'):
    from demo import itinerary
    plan=itinerary('ridge')
    report={}
    for tag in ('ridge0',updated):
        log=source(tag)
        assert log.count('LYS ARM ')==1 and 'survival=SURVIVAL'in log and 'DIFFICULTY NORMAL'in log
        assert 'LYS DONE'in log and 'All dimensions are saved'in log and ' DISPLACED 'not in log
        assert 'BLUE TRACE mechanism 'not in log and 'BLUE TRACE E1 admitted'not in log
        assert 'BLUE TRACE E2 active'not in log and 'LYS FAILED'not in log
        stamp=RUN/tag/'itinerary.csv'
        if stamp.exists():assert stamp.read_text('utf8').splitlines()==plan
        milestones=re.findall(r'^LYS (\d+) (\w+) REACHED \d+ \(([^)]+)\)',log,re.M)
        names=[name for _,name,_ in milestones]
        wanted=[r.split(',')[0] for r in plan]
        assert names==(wanted if tag=='ridge0'else wanted[:-1]),names
        st=re.search(r'^LYS (\d+) \w+ FINISH (\w+) won=false$',log,re.M)
        assert st and st[2]==('complete'if tag=='ridge0'else'cliff_closed')
        trace=re.search(r'^LYS \d+ \w+ JOURNEY elapsed=(\d+) length=(\S+) maxStep=(\S+)',log,re.M)
        assert trace and float(trace[3])<1.0 and int(st[1])-int(trace[1])==100
        report[tag]=dict(sha256_log=digest((RUN/(tag+'.log')).read_bytes()),condition=st[2],
                         distance=float(trace[2]),max_step=float(trace[3]),
                         route=[dict(at=int(t),label=n,xyz=list(map(float,q.split(', '))))for t,n,q in milestones])
    cliffs=source('cliffReturn')
    falls=source('fallReturn')
    for n,total in [(1,35708),(4,37030)]:
        assert 'CLIFF closed maxDrop='+str(n)+' space='+str(total)in cliffs
    assert 'CLIFF open maxDrop=10' in cliffs
    assert 'DROP landed' in falls and 'OK unauthorized return after actual fall, no progress'in falls
    return report

def ledger(target,solo,tour,cast,film,ridge,stock):
    checks=target/'survey'
    checks.mkdir()
    (checks/'ridge-check.json').write_text(json.dumps(ridge_report(ridge),indent=2)+'\n','ascii')
    for part in ('before','after'):
        (checks/part).mkdir()
        for name in ['blocks.npz','chunks.json','hashes.json','deferred.json','lucky.json','progress.json','types.json','storage.json']:
            f=RUN/part/name
            if name in W11:assert digest(f.read_bytes())==W11[name]
            shutil.copyfile(f,checks/part/name)
        assert not any((checks/part).rglob('*.mca'))
    for tag in ('stockW11','stockW11b',stock,stock+'b'):
        f=RUN/(tag+'.snbt')
        assert digest(f.read_bytes())==W11['stockW11.snbt']
        shutil.copyfile(f,checks/f.name)
    for tag in [*PROBES,'takenW11','openAfter']:
        f=RUN/(tag+'.snbt')
        shutil.copyfile(f,checks/f.name)
    data=HERE.parents[1]/'31-lynx-fjord/data'
    for name in ('hooks.csv','points.json','mobspots.csv','north.csv'):
        if name.endswith('.csv'):
            assert (data/name).read_text('utf-8-sig')==(BASE/name).read_text('utf-8-sig')
        shutil.copyfile(data/name,checks/name)
    for name in ('after/lenses.csv','generated/catalog.json','generated/motion.json','generated/BlueTrace/evacuation.map','FrostWar-Lynx.json','FrostWar-Lynx-Lanterns.json'):
        shutil.copyfile(RUN/name,checks/P(name).name)
    for tag in (solo,tour,'w11Again','soloReturn','tourReturn'):
        for f in ('journey.json','journey.log','itinerary.csv'):
            shutil.copyfile(RUN/tag/f,checks/(tag+'-'+f))
    for tag in ('ridge0',ridge,'w11Again'):
        shutil.copyfile(RUN/tag/'finish.png',checks/(tag+'-end.png'))
    for f in ('shots.csv','study.csv','relay-light.csv','lens-notes.csv','film.csv','edit.csv','lamp-cuts.csv'):
        shutil.copyfile(HERE/f,checks/f)
    assert (HERE/'film.csv').read_text('ascii').splitlines()==(RUN/film/'flight.csv').read_text('ascii').splitlines()
    meta={}
    for p in (RUN/'before',RUN/'after',RUN/'stage',RUN/'delivery'):
        meta[p.name]={file.name:digest(file.read_bytes())for file in p.glob('*')if file.is_file()and file.name!='.lys-owned'and file.suffix not in ('.zip','.mrpack')}
    proofs={'shiftReturn':'rearm','shiftReturnb':'again','liftReturn':'lift','liftingReturn':'lifting',
            'cliffReturn':'cliff','fallReturn':'fall','limitsReturn':'limits','groupReturn':'group','shortReturn':'group',
            'conflictReturn':'conflict','escapeW11':'escape','escape33':'escape','tradeOld':'trade','rawReturn':'trade',
            'awardsW11':'awards','awardsNew':'awards',
            'defendOld':'defend','shieldReturn':'defend','pairOld':'duet','pairNew':'duet',
            'stockW11':'stock','stockW11b':'reopen','frost01':'icebench',stock:'stock',stock+'b':'reopen'}
    proofs.update(STAGES)
    repeat=json.loads((RUN/'camp.json').read_bytes())['tag']
    assert repeat=='campReturn'
    proofs[repeat]='convoy'
    shutil.copyfile(RUN/(repeat+'.csv'),checks/(repeat+'.csv'))
    proofs.update(visitorsOld='visitors',visitorsReturn='visitors',windReturn='wind')
    for i,tag in enumerate(PROBES):proofs[tag]=('park','unseal','reopen')[i%3]
    for team in json.loads((RUN/'convoy.json').read_bytes()).values():
        if isinstance(team,dict)and 'pilots'in team:
            label=team['tag']
            assert re.fullmatch('[a-zA-Z0-9-]+',label)
            proofs[label]='convoy'
            for ext in ('.csv',):
                f=RUN/(label+ext)
                shutil.copyfile(f,checks/f.name)
    all_lines=[]
    for tag in [*proofs,'ridge0',ridge,'w11Again',cast,film,'soloReturn','tourReturn',solo,tour]:
        f=RUN/(tag+'.log')
        text=source(tag)
        assert 'LYS FAILED'not in text
        if tag in proofs:
            stamp=RUN/(tag+'.sha256')
            original=set(PROBES[:3])|{'stockW11','stockW11b','visitorsOld','takenW11','checkpointW11','escapeW11','tradeOld','defendOld','pairOld','twinsW11','awardsW11'}
            rows=stamp.read_text('ascii').splitlines()
            from provenance import matched,FILES
            if tag in original:assert rows==[digest((BASE/'mods'/n).read_bytes())+'  '+n for n in FILES],tag
            elif tag in ('twinsFinal','campReturn'):assert matched(stamp,('38','39'))
            else:assert matched(stamp,('39',))
            shutil.copyfile(stamp,checks/stamp.name)
            assert 'LYS COMPLETE '+proofs[tag] in text and 'All dimensions are saved'in text,tag
        elif tag in ('w11Again','soloReturn','tourReturn',solo,tour):assert 'FINISH 'in text and 'All dimensions are saved'in text,tag
        else:assert 'LYS DONE'in text,tag
        meta[tag]={'sha256_log':digest(f.read_bytes())}
        all_lines.append('['+tag+']')
        for s in text.splitlines():
            if s.startswith('LYS ') and re.search(r' (?:OK |SHARE |AWARD_HIT |WALL |PRESS |RATION |HANDOFF |D5 OTHER |CLIFF |DROP |resumed lift|REACHED |HAND |COMPLETE |FINISH |JOURNEY |FOCUS |VIEW_STATE |RECORDED |DONE|E2 defeated|WALKER_RESULT|ARENA_RESULT|PAUSE |KIT |FALL |RESPAWN |REVIVE |CHECKPOINT |PAIR_POINT |RIM |ICE2 |MENU |PILOT |POST guard(?:14|27) |CASUALTY guard(?:14|27) )',s):
                all_lines.append(s)
            if 'LYNX resume landing' in s:all_lines.append(s.split(']: ')[-1])
    for tag in ('guardCopy','cleanReturn','cleanReturnb'):
        stamp=RUN/(tag+'.sha256')
        assert stamp.read_bytes().splitlines()==(RUN/'stage/SHA256SUMS.txt').read_bytes().splitlines()
        log=source(tag)
        assert 'All dimensions are saved'in log and 'BLUE TRACE E2 ready'in log
        meta[tag]={'sha256_log':digest((RUN/(tag+'.log')).read_bytes())}
        shutil.copyfile(stamp,checks/stamp.name)
        all_lines.append('['+tag+']')
        for s in log.splitlines():
            if any(k in s for k in ('BLUE TRACE E2 ready','All dimensions are saved','Distant Light installed')):
                all_lines.append(s.split(']: ')[-1])
    (checks/'events.log').write_text('\n'.join(all_lines)+'\n','utf8')
    (checks/'inputs.json').write_text(json.dumps(meta,sort_keys=True,indent=2)+'\n','utf8')
    print('Survey',len(proofs),'server cases and',len(all_lines),'event lines')
