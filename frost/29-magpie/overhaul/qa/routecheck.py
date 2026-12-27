"""Verify complete runs from dedicated server traces. Extract a bounded local audit with no login logs."""
from survey import *
from build import OUT,HERE,sha
import re
LAB=OUT.parent
def received(trace,total):
    """Match actual losses to their resolving server event. The same raw
    power can be shared by different opponents. Only accept the paired event."""
    sources={'RAGLING_TRIAL_CONTACT':'pounce','RAGLING_TRIAL_CLAW_CONTACT':'claw',
             'THREADER_TRIAL_CONTACT':'thread','PROMPTER_TRIAL_CONTACT':'horn','CURTAIN_TRIAL_CONTACT':'sweep'}
    actors=collections.Counter()
    records=[]
    observed=trace.splitlines()
    for i,line in enumerate(observed):
        if not line.startswith('PILOT damage ') or 'block=false' not in line:continue
        row=re.fullmatch(r'PILOT damage (\d+) (\w+) ([\d.]+) lost=([\d.]+) block=false hp=([\d.]+)',line)
        assert row,line
        event=observed[i+1].partition('/]: ')[2]
        role=sources.get(event.partition(' ')[0])
        if event.startswith('SNOW TRAP contact=true '):role='carriage'
        if event.startswith('SNOW_ROOM contact='):role=event.split()[1].partition('=')[2]
        if event.startswith('THEATRE HIT doll='):role=['doll0','doll1','magpie'][int(event.split()[2][-1])]
        assert role and 0<float(row[4])<=float(row[3])+.001,(line,event)
        actors[role]+=1
        records.append(dict(at=int(row[1]),source=role,power=float(row[3]),lost=float(row[4]),health=float(row[5]),event=event))
    assert sum(actors.values())==total
    return dict(bySource=dict(actors),contacts=records)
def validate(tag):
    assert tag.isalnum()
    log=LAB/(tag+'.log')
    trace=log.read_text('utf8',errors='replace')
    def one(pattern):
        found=re.findall(pattern,trace)
        assert len(found)==1,(tag,pattern,len(found))
        return found[0]
    assert 'PILOT FAIL' not in trace and 'Encountered an unexpected exception' not in trace
    old=tag.startswith('base')
    party=1+int(tag.startswith('party'))
    count=int(one(r'PILOT START '+tag+r' points=(\d+) SURVIVAL'))
    assert one(r'SNOW WALK samples=(\d+) obstructions=0')=='1814'
    assert one(r'SNOW THEATRE READY .*?rooms=69 actors=65 props=139 signsRemoved=0 chests=30 anchor=BlockPos\{x=(-?\d+), y=68, z=(-?\d+)\}')==(('1662','-1597') if old else ('-429','-3308'))
    end=one(r'PILOT END route (.*)')
    metric={k:int(v) for k,v in re.findall(r'(\w+)=(\d+)',end)}
    revisit=tag.startswith('revisit')
    assert metric['stops']==69 and metric['deaths']==int(revisit)
    visits=[(int(t),key) for t,key in re.findall(r'PILOT visit (\d+) (\w+) pos=',trace)]
    assert set(k for _,k in visits)==set(rooms)
    assert visits[0][1]=='box' and visits[-1][1]=='out'
    if revisit:
        again=[t for t,k in visits if k=='box']
        assert len(again)==2
        death=int(one(r'PILOT revisit slain t=(\d+) .*?stops=24'))
        assert one(r'PILOT revisit returned after (\d+) ticks, same UUID, new QA gear')=='240'
        assert again[0]<death<again[1]-240
        assert set(k for t,k in visits if t>=again[1])==set(rooms)
        assert trace.count('SNOW_ROOM enter=west ' )>=2
    assert visits==sorted(visits) and visits[-1][0]<metric['t']
    solved=re.findall(r'SNOW SOLVED (\S+)',trace)
    targets={'jump','light1','light2','lights','masks','guard','rest','victory'}
    for row in rows('casting.tsv'):
        if row[0] in ('jump','guard'):continue
        targets.add('cast.'+row[0])
        targets.update('cast.'+row[0]+'.mob'+str(j) for j in range(len(row)-6))
    carried=[]
    if tag.startswith('resume'):
        save=json.loads((LAB/'verified'/(tag+'-save.json')).read_bytes())
        assert save['id']==tag and save['trace']==sha(log)
        assert save['stockHash']==save['afterHash'] and save['maskStep']==[1,3]
        assert set(save['afterFlags'])==targets and len(save['previousFlags'])==154
        assert set(save['previousFlags']).isdisjoint(solved)
        assert len(re.findall(r'SNOW USE mask[012] actor=',trace))==2
        assert not re.search(r'SNOW USE light[12] actor=',trace)
        carried=save['previousFlags']
        assert {k for k in carried if not k.startswith('cast.')}=={'jump','light1','light2','lights'}
    full=set(solved).union(carried)
    assert len(targets)==len(solved)+len(carried)==259 and full==targets,(targets-full,full-targets)
    gates=[k for k in solved if not k.startswith('cast.')]
    expected=['jump',*(['light2','light1'] if 'reverse' in tag else ['light1','light2']),'lights','masks','guard','rest','victory']
    assert gates==[key for key in expected if key not in carried]
    if 'stair' in tag:
        assert 'SNOW_LIFT arrived' not in trace and 'SNOW USE down' not in trace
        from route import walk
        points=[tuple(map(int,v)) for v in re.findall(r'PILOT stairs \d+ (-?\d+), (-?\d+), (-?\d+) feet=',trace)]
        assert len(points)==90 and points==[(x-429,y,-3308-d)for x,y,d in walk(rooms['lift'][:3],rooms['orch'][:3])]
    else:assert int(one(r'SNOW_LIFT arrived=0 passengers=(\d+)'))==party
    assert int(one(r'THEATRE CURTAIN end frames=0..36 players=(\d+)'))==party
    departures=re.findall(r'SNOW USE exit actor=(\d+)',trace)
    assert len(set(departures))==party and len(departures)==party
    round_,shares,first=one(r'W11 clear theatre round=(\d+) shares=(\d+) first=(\w+)')
    assert int(shares)==party
    boss=one(r'THEATRE CLEAN hits=\S+ remaining=0 (.*)')
    numbers={k:int(v) for k,v in re.findall(r'(\w+)=(\d+)',boss)}
    assert numbers['hp']==0
    for part in (0,1):assert 'THEATRE CUT doll='+str(part) in trace
    if party==2:
        assert int(one(r'PILOT partner exit .*?bossSwings=(\d+)'))>0
        assert int(one(r'PILOT partner exit .*?cutAttempts=(\d+)'))>0
    if 'span' in tag:
        assert 'SNOW USE flyrail actor=' in trace
        assert 'PILOT early click solved=false' in trace and 'PILOT late click and shutter off solved=false' in trace
        assert 'PILOT wrong key solved=false' in trace
    if 'loft' in tag:
        from boxwalk import walk as detour
        steps=[tuple(map(int,v)) for v in re.findall(r'PILOT galleryTread \d+ (-?\d+), (-?\d+), (-?\d+) feet=',trace)]
        assert steps==[(x-429,y,-3308-d) for x,y,d in detour()[:-1]],steps[:4]
        assert re.findall(r'PILOT regie call (\d+) at=(\d+)',trace)==[('1','1'),('2','73'),('0','141'),('1','170')]
        assert 'PILOT regie self release after 240 ticks' in trace
        assert trace.count('SNOW USE gallery_lights actor=')==4
    phase=None
    if not old:
        firstTick=int(one(r'ENCORE PHASE I depleted tick=\d+ world=(\d+)'))
        phase=int(one(r'ENCORE PHASE II tick=\d+ hp=84.0 world=(\d+)'))-firstTick
        assert phase==12,phase
    punches=[tuple(map(int,m)) for m in re.findall(r'ENCORE PUNISH tick=(\d+) cycle=(\d+) window=(\d+) used=(\d+)/(\d+)',trace)]
    assert len(punches)==numbers['punishes']
    assert all(1<=n<=2 and n<=m<=3 for _,_,_,n,m in punches)
    assert max(collections.Counter(w for _,_,w,_,_ in punches).values())<=2
    assert max(collections.Counter(c for _,c,_,_,_ in punches).values())<=3
    assert trace.count('THEATRE BEGIN actors=')==trace.count('THEATRE CLEAR victory')==1
    assert not re.search(r'THEATRE CLEAR (missing|empty)',trace)
    delay=re.search(r'lag([57])',tag)
    response={}
    if delay:
        for role,wait,cues,observed in re.findall(r'PILOT response (\w+) delay=(\d+) cues=(\d+) visible=(\d+)',trace):
            assert wait==delay[1] and role not in response and 0<=int(observed)<=int(cues)
            response[role]=dict(started=int(cues),afterDelay=int(observed))
        assert {'pounce','curtain_snap','string_line','sound_cone','elite0','elite1','knot0','knot1','dive','low'}<=set(response)
        assert response['low']['afterDelay']>=8
    samples=[]
    for line in trace.splitlines():
        content=line.partition('/]: ')[2] or line
        if content.startswith(('SNOW SOLVED ','SNOW USE ','SNOW THEATRE READY','SNOW FINISH ','SNOW WALK ','SNOW_LIFT arrived','W11 clear theatre ',
              'PILOT visit ','PILOT revisit ','PILOT regie ','PILOT galleryTread ','PILOT damage ','PILOT response ','PILOT stairs ','PILOT END ','PILOT START ','PILOT partner exit ','PILOT early click ','PILOT late click ','PILOT wrong key ','PILOT flyrail ',
              'THEATRE BEGIN ','THEATRE CURTAIN ','THEATRE CLEAN ','THEATRE CLEAR ','ENCORE PHASE ','ENCORE PUNISH ','THEATRE CUT ')):samples.append(content)
    folder=LAB/'verified'
    folder.mkdir(exist_ok=True)
    (folder/(tag+'.txt')).write_text('\n'.join(samples)+'\n',encoding='utf8')
    data=dict(id=tag,sha256=sha(log),players=party,round=int(round_),first=first=='true',steps=count,milestones=gates,progress=len(full),
              seconds20TPS=metric['t']/20,player=metric,phaseTicks=phase,boss=numbers,visits=visits)
    if carried:data['carried']=len(carried)
    data['damage']=received(trace,metric['hits'])
    if delay:data['response']=dict(delay=int(delay[1]),observations=response)
    (folder/(tag+'.json')).write_text(json.dumps(data,ensure_ascii=False,indent=2)+'\n',encoding='utf8')
    print(tag,'all 69, 259 flags,',party,'credits,',phase,'transition,',numbers['punishes'],'punishes,',metric['t'],'ticks.',flush=True)
    return data
if __name__=='__main__':
    for name in sys.argv[1:]:validate(name)
