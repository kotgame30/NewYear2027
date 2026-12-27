"""Validate lab observations and export a small set of non-personal evidence.
Use only our test-player runs. Do not copy complete game logs or profile contents.
"""
from build import OUT,HERE,sha,PORT
from pathlib import Path
import nbtlib,json,re,sys

LAB=OUT.parent
OUTBOX=LAB/'verified'
def profile(tag,origin=LAB):
    p=origin/(tag+'.profile.json')
    if not p.exists():return None  # Measurements before binary logging have only the log digest.
    data=json.loads(p.read_bytes())
    # The first wave used 59312, which can get claimed by an outgoing TCP link on Windows.
    if 'port' in data:assert data['port']==PORT
    assert set(data)-{'port'}=={'FrostTheatre.jar','FrostTrials.jar','FrostNorthernAtlas.jar','loaded','mode','instrumented'}
    assert data['mode'] in ('sprint','real time','clean','transfer')
    assert all(re.fullmatch('[a-f0-9]{64}',v) for k,v in data.items() if k.endswith('.jar') or k=='loaded')
    assert data['instrumented']==(data['mode'] in ('sprint','real time'))
    if data['mode']=='clean':assert data['loaded']==data['FrostTheatre.jar']
    return data

def casualty(tag):
    assert re.fullmatch(r'(?:base)?walker(?:lag\d+)?\d+',tag)
    log=LAB/(tag+'.log')
    lines=log.read_text('utf8',errors='replace').splitlines()
    death,=[l for l in lines if l.startswith('PILOT FAIL ')]
    assert death.startswith('PILOT FAIL death ') and ' deaths=1 ' in death
    events=[l for l in lines if l.startswith(('PILOT visit ','PILOT damage '))]
    assert 'hp=0.0' in events[-1]
    stock=OUTBOX/(tag+'-stock.txt')
    if stock.is_file():assert stock.read_text('utf8').strip().endswith('Match '+sha(HERE.parent/'initial.json'))
    return dict(id=tag,sha256=sha(log),profile=profile(tag),lastEvents=events[-7:]+[death],stockCompared=stock.is_file())

def proof(tag,origin=LAB):
    assert tag.isalnum()
    log=origin/(tag+'.log')
    lines=log.read_text('utf8',errors='replace').splitlines()
    assert not any('PILOT FAIL' in s or 'Encountered an unexpected exception' in s for s in lines)
    accepted=('PILOT verified ','PILOT revisit ','PILOT approach ','PILOT START ','PILOT END ','PILOT inventory ','PILOT gates=',
              'PILOT forest ','PILOT all 30 ','PILOT face ','PILOT brake ','PILOT fixtures ','PILOT damage ','PILOT use ',
              'SNOW BOOTH ','SNOW THEATRE READY ','SNOW FINISH ','SNOW USE ','SNOW WALK ','SNOW_LIFT ','STAGE BRAKE ',
              'SNOW TRAP contact=','THEATRE TRANSFER ','THEATRE RESTORE ','SNOW PREFLIGHT PASS ','SNOW BUILD ','W11 theatre round=',
              'W11 clear theatre ','THEATRE CLEAN ','THEATRE CLEAR ','ENCORE PHASE ')
    notes=[]
    for s in lines:
        msg=s.partition('/]: ')[2] or s
        if msg.startswith(accepted):notes.append(msg)
    finals=[s for s in notes if s.startswith('PILOT END ')]
    if not tag.startswith(('move','woods')):
        assert len(finals)==1 and ('deaths='+str(int(tag.startswith('revisit')))) in finals[0],tag
    assert any('SNOW WALK samples=1814 obstructions=0' in s for s in notes),tag
    if tag.startswith('move'):
        assert any('THEATRE TRANSFER checks=1570758' in s and s.endswith(' stocks=30') for s in notes)
        report=origin/(tag+'.out')
        if report.exists():
            checks=[s for s in report.read_text('utf8',errors='replace').splitlines() if s.startswith(('RESTORED ','TRANSFER PASS '))]
            assert len(checks)==2 and re.fullmatch(r'RESTORED 1570758 original cells [a-f0-9]{64}',checks[0])
            assert re.fullmatch(r'TRANSFER PASS 30/30 exact stocks, 139 relocated, 0 left, (154 flags, Step 1|259 flags, Step 3)',checks[1])
            notes.extend(checks)
    comparison=OUTBOX/(tag+'-stock.txt')
    if comparison.exists():
        statement=comparison.read_text('utf8').strip().splitlines()[-1]
        assert statement.startswith(('Match ','compare Round II 30 stocks PASS','Resumed from Step 1, all 259 flags, Step 3, 30 inventory records match'))
        notes.append(statement)
    if tag.startswith('returningdial'):
        assert 'PILOT verified 296 deck samples, both directions, including disconnection' in notes
        for action in ('parked above','offline rider sent to safe landing','arrived with empty deck','back upstairs','return via checkpoint'):
            assert 'PILOT verified '+action in notes
        assert comparison.is_file()
    if tag.startswith('stroke'):
        impacts=[s for s in notes if s.startswith('PILOT verified contact ')]
        assert impacts==[f'PILOT verified contact {actor} {action} hit={int(action=="stand")} blocked={int(action=="guard")}'
            for actor in ('CURTAIN','PROMPT','THREAD') for action in ('stand','guard','evade','push')]
        assert 'blocked=3 hits=3' in finals[0] and comparison.is_file()
        assert profile(tag,origin)['instrumented']
    if tag.startswith('treads'):
        tests=[line for line in notes if line.startswith('PILOT face ')]
        modern=any('PILOT face regie ' in row for row in tests)
        checks=(('upper',160,2360,18),('lower',86,1250,18),('regie',160,2280,324),('lower-open',86,1268,18)) if modern else (
            ('upper',160,2360,18),('lower',88,1278,18),('lower-open',88,1296,18))
        assert comparison.is_file()
        for row,(name,count,expected,diagonals) in zip(tests,checks,strict=True):
            assert row.startswith('PILOT face '+name+' ')
            data={k:int(v) for k,v in re.findall(r'(\w+)=(\d+)',row)}
            assert data['edges']==count and data['tested']==expected and data['diagonals']==diagonals
            assert data['tested']+data['obstructed']==count*15
            assert data['leaks']==data['trapped']==0
    if tag.startswith('casing'):
        for phrase in ('control piston outside theatre moved one block','indirect push into theatre blocked',
                       'lamp support survived','all 2662 blocks unchanged','real cache after explosion'):
            assert 'PILOT verified '+phrase in notes
        for reason in ('fluid placement','portal opening'):
            assert all('PILOT verified '+reason+' denied='+value in notes for value in ('true','false'))
        assert sum('PILOT verified TNT detonation removed no blocks' in s for s in notes)==2
        assert comparison.is_file()
    if tag.startswith('deadline'):
        assert notes.count('PILOT verified no reset with two occupants for 330 ticks')==1
        assert notes.count('PILOT verified no reset with one occupant for another 330 ticks')==1
        assert sum('PILOT verified empty hall reopened once after ticks=' in s for s in notes)==1
        assert 'natural hold round=2' in finals[0] and comparison.is_file()
        if 'probe' not in tag:
            source=nbtlib.load(OUTBOX/'partyspan10/frost_expeditions.dat')['data']['theatre']
            start,=[s for s in notes if s.startswith('PILOT START natural hold deadline=')]
            assert 'deadline='+str(int(source['at']))+' ' in start
            assert 'remaining_ms=' in start and int(start.split('remaining_ms=')[1])>4800
            assert not any('The game is sprinting' in s for s in lines)
    if tag.startswith('brake'):
        assert notes.count('PILOT verified braking after full return t=173')==1
        assert notes.count('PILOT verified 480 ticks, four warning lights, controls and rearms')==1
        assert sum(s.startswith('SNOW TRAP contact=true') and s.endswith('tick=38') for s in notes)==1
    if tag.startswith('sealsfull'):
        assert [int(re.search('centres=(\\d+)',s)[1]) for s in notes if s.startswith('PILOT gates=')]==[13,28,41,60,68,69]
        from snapshot import rows
        expected={','.join(row[1:4]) for row in rows('snow.tsv') if row[0]=='loot'}
        opened=[s.split()[3].removeprefix('anchor=') for s in notes if s.startswith('PILOT inventory ')]
        assert len(opened)==len(expected)==30 and set(opened)==expected
        assert 'PILOT all 30 physical inventory menus opened and closed' in notes
    if tag.startswith('forest'):
        assert sum('PILOT forest sector=' in s for s in notes)==8
        assert 'forest sectors=8 walked=177' in finals[0]
    if tag.startswith('fixtures'):
        assert sum('PILOT fixtures t=' in s and s.endswith('mismatch=0') for s in notes)==3
    if tag.startswith('aftershow'):
        current=2 if tag.startswith('aftershowsecond') else 1
        assert 'PILOT verified victory and checkpoint persisted' in notes
        assert any(v in notes for v in ['PILOT verified no early repeat','PILOT verified no early repeat, round '+str(current)])
        assert 'PILOT verified no second boss or exit lock' in notes
    return {'id':tag,'sha256':sha(log),'profile':profile(tag,origin),'evidence':notes}

def saved(tag):
    folder=OUTBOX/tag
    info=json.loads((OUTBOX/(tag+'.json')).read_bytes())
    rnd=info['round']
    assert rnd in (1,2) and info['first']==(rnd==1) and info['id']==tag
    def load(stem):return nbtlib.load(folder/(stem+'.dat'))['data']
    state=load('frost_snow_play')
    session=load('frost_expeditions')['theatre']
    awards=load('theatre_prizes')['Victories']
    assert len(set(state['Done']))==259 and 'victory' in state['Done']
    assert int(state['Step'])==3
    x,z=(1662,-1597) if tag.startswith('base') else (-429,-3308)
    assert int(state['Anchor'])==((x<<38)|((z&0x3ffffff)<<12)|68)
    assert int(session['round'])==rnd
    members=sorted(session['members'],key=lambda m:int(m['id'][-1]))
    # For an encore either the original pair returns, one player returns alone,
    # or the original solo champion comes back with a newcomer.
    assert info['players'] in (1,2)
    expected=[1]*info['players'] if rnd==1 else [2,info['players']]
    if tag.startswith('partyguest'):
        source=nbtlib.load(LAB/'old-win/data/frost_expeditions.dat')['data']['theatre']
        assert len(source['members'])==1 and int(source['members'][0]['clears'])==1
        assert tuple(map(int,source['first']))==tuple(map(int,session['first']))
        assert rnd==2 and info['players']==2
        expected=[2,1]
    assert [tuple(map(int,m['id'])) for m in members]==[(0,20270101,0,59312+i) for i in range(len(expected))]
    assert [int(m['clears']) for m in members]==expected
    assert len(awards)==1 and awards[0]['Delivered']
    stock=sha(HERE.parent/'initial.json' if rnd==1 else LAB/'second-round.json')
    suffix='Match '+stock if rnd==1 else 'compare Round II 30 stocks PASS'
    if tag.startswith('resume'):
        resume=json.loads((OUTBOX/(tag+'-save.json')).read_bytes())
        assert resume['sourceNBT']==stock and len(resume['previousFlags'])==154
        assert resume['stockHash']==resume['afterHash'] and resume['trace']==info['sha256']
        assert sorted(state['Done'])==resume['afterFlags']
        stock=resume['afterHash']
        suffix='Resumed from Step 1, all 259 flags, Step 3, 30 inventory records match the played W11 save'
    assert (folder/'stock.log').read_text('utf8').strip().endswith(suffix)
    assert info['sha256']==sha(LAB/(tag+'.log'))
    return dict(id=tag,profile=profile(tag),sha256=info['sha256'],anchor=[x,68,z],flags=len(set(state['Done'])),maskStep=int(state['Step']),
                round=int(session['round']),participantClears=[int(m['clears']) for m in members],legacyWinners=len(awards),
                stock=stock,hashes={p.name:sha(p) for p in sorted(folder.glob('*.dat'))})

def cases(tags):
    records=[]
    for tag in tags:
        sample=proof(tag)
        print(tag,len(sample['evidence']))
        records.append(sample)
    return records
def export(dest,tags,results,losses=()):
    assert dest.resolve().is_relative_to(LAB)
    bundle=dict(cases=cases(tags),saves=[saved(tag) for tag in results],losses=[casualty(tag) for tag in losses])
    dest.write_text(json.dumps(bundle,indent=2,ensure_ascii=False)+'\n','utf-8')
    print('PASS',len(tags),'cases',len(results),'closed saves')
if __name__=='__main__':
    import argparse
    parser=argparse.ArgumentParser()
    parser.add_argument('cases',nargs='+')
    parser.add_argument('--results',nargs='*',default=[])
    parser.add_argument('--losses',nargs='*',default=[])
    args=parser.parse_args()
    export(OUTBOX/'cases.json',args.cases,args.results,args.losses)
