"""Audit what the local Minecraft client and the running server actually did.
No expected timestamps, prewritten pass markers or scripted kills."""
from common import *
import collections,csv,re,statistics

def source(tag):
    def decode(line):
        try:return line.decode('utf8')
        except UnicodeDecodeError:return line.decode('cp1251','replace')
    return '\n'.join(decode(row)for row in (RUN/(tag+'.log')).read_bytes().splitlines())

def inspect(tag,strict=False):
    data=source(tag)
    lines=data.splitlines()
    current=None
    route={}
    loots={}
    events=[]
    band=None
    sectors=collections.Counter()
    seen_hp=[]
    actor=collections.Counter()
    special={}
    menus=json.loads((RUN/'before/deferred.json').read_text('utf8'))
    from demo import itinerary
    actual=RUN/tag/'itinerary.csv'
    tour=actual.exists() and actual.read_text('utf8').splitlines()==itinerary('tour')
    schedule=[row[0] for row in csv.reader(itinerary('tour' if tour else 'walk'))]
    rooms=[f'{z}{i+1}' for z,n in zip('ABCDE',(6,8,7,8,3)) for i in range(n)]
    for line in lines:
        if line.startswith('LYS ') and 'SCREEN' not in line:
            events.append(line.strip())
        if re.search(r'(?:BLUE TRACE mechanism|Distant Light relay step|BLUE TRACE E2 (?:active|victory)|TRACE control|LYNX action=|BLUE TRACE E1|BLUE TRACE(?: .*?)? basin )',line):
            events.append(line.split(']: ')[-1])
        if m:=re.search(r'^LYS (\d+) (\w+) REACHED (\d+) (.+?) hp=([\d.]+) duration=(\d+)$',line):
            t,name,i,where,hp,n=m.groups()
            if name in rooms:band=name[0]
            current='basin_cache_v1' if name=='floe' else name
            assert name not in route,name
            route[name]={'index':int(i),'tick':int(t),'seconds_since_last':int(n)/20,
                         'hp':round(float(hp),2),'position':where}
            sectors[band or 'A']+=int(n)
            seen_hp.append(float(hp))
        if m:=re.search(r'^LYS \d+ \w+ LOOT(.*)',line):
            assert current in menus and current not in loots,(current,line)
            loots[current]={slot:[name,int(count)]for slot,count,name in re.findall(r'(\d+)=(\d+) minecraft:(\w+)',m[1])}
            assert loots[current]==menus[current][3],(current,loots[current],menus[current][3])
        if m:=re.search(r'^LYS CASUALTY (guard\d+) (.+?) at .*?chief=(\w+) special=(\w+) player=(\w+)',line):
            site,kind,lead,tell,credit=m.groups()
            if credit=='true':actor[kind.rsplit('.',1)[-1]]+=1
            if lead=='true':special[site]={'kind':kind,'special':tell=='true','player':credit=='true'}
        if m:=re.match(r'^LYS \d+ \w+ (?:STATE .*? hp=|FOE .*? my=|HEALTH )([\d.]+)',line):
            seen_hp.append(float(m[1]))
    stamps=[(int(t),key)for t,key in re.findall(r'^LYS (\d+) (\w+) GO ',data,re.M)]
    start=stamps[0][0] if stamps else None
    outcome=re.search(r'^LYS (\d+) (\w+) FINISH (.+) won=(\w+)',data,re.M)
    end=int(outcome[1]) if outcome else 0
    details=re.search(r'^LYS \d+ \w+ JOURNEY (.*)$',data,re.M)
    measured={} if not details else {k:round(float(v),3) for k,v in re.findall(r'(\w+)=([\d.]+)',details[1])}
    gates=dict((k,int(v))for k,v in re.findall(r'BLUE TRACE mechanism (\w+) = (\d+)',data))
    echo=[int(n) for n in re.findall(r'Distant Light relay step (\d+)',data)]
    tells=collections.Counter(re.findall(r'LYNX action=(\w+)',data))
    sound=collections.Counter(re.findall(r'^LYS SOUND \S+ \d+ (\w+)',data,re.M))
    frames={k:int(n)for k,n in re.findall(r'^LYS RECORDED (\S+) (\d+) frames',data,re.M)}
    rate=[int(f)for f in re.findall(r' FPS=(\d+)',data)]
    fight_hp=[float(v)for v in re.findall(r' E2 FOE lamplighter .*? my=([\d.]+)',data)]
    def sec(pattern):
        x=re.search(r'\[(\d+):(\d+):(\d+)\] [^\n]*?'+pattern,data)
        return None if x is None else sum(k*int(v)for k,v in zip([3600,60,1],x.groups()))
    active=sec('BLUE TRACE E2 active');won=sec('BLUE TRACE E2 victory recorded')
    t0=sec('BLUE TRACE mechanism signal =')
    report={
        'path':'tour' if tour else 'walk',
        'input':tag,'mode':'automated local client, survival, single player',
        'sha256_log':hashlib.sha256((RUN/(tag+'.log')).read_bytes()).hexdigest(),
        'status':outcome[3] if outcome else 'running','victory':bool(outcome and outcome[4]=='true'),
        'location_at_exit':outcome[2] if outcome else None,
        'rooms':[name for name in route if name in rooms],'missing_rooms':sorted(set(rooms)-set(route)),
        'start':start,'end':end,'route_s':(end-start)/20 if start and end else None,'measured':measured,
        'seconds_by_sector':{k:round((v-(start if k=='A' else 0))/20,2)for k,v in sectors.items()},
        'signal_to_boss_s':(active-t0)%86400 if active and t0 else None,
        'boss_log_seconds':(won-active)%86400 if won and active else None,
        'boss_first_observed_hp':fight_hp[0] if fight_hp else None,'boss_min_sample_hp':min(fight_hp,default=None),
        'min_sample_hp':min(seen_hp,default=None),'client_fps_median':statistics.median(rate)if rate else None,
        'kills_credited_to_player':dict(actor),'officers':special,'actions':dict(tells),
        'mechanisms':gates,'relay':echo,'screens_opened':loots,'shots_recorded':frames,
        'recorded_audio_events':dict(sound),'route':route,
    }
    if start and 'E3' in route:
        report['seconds_to_egress']=(route['E3']['tick']-start)/20
    if 'D1exit'in route and 'E3'in route:
        report['return_s']=(route['D1exit']['tick']-route['E3']['tick'])/20
    impacts=[]
    for t,msg,attacker,raw,health,guard in re.findall(
            r'^LYS IMPACT (\d+) (\S+) (\S+) (\S+) (\S+) (\S+)',data,re.M):
        impacts.append(dict(t=int(t),cause=msg,source=attacker,raw=float(raw),damage=float(health),blocked=float(guard)))
    report['damage_events']=impacts
    out=RUN/tag
    if out.exists():
        (out/'journey.json').write_text(json.dumps(report,indent=2,ensure_ascii=False)+'\n','utf8')
        (out/'journey.log').write_text('\n'.join(events)+'\n','utf8')
    if strict:
        assert 'survival=SURVIVAL' in data and 'LYS DONE' in data and 'FINISH complete won=true' in data
        assert 'NORTH aborting' not in data and 'Blocked post' not in data
        assert 'All dimensions are saved' in data and ' DISPLACED ' not in data
        if not tour:assert set(rooms)<=route.keys()
        if actual.exists():assert actual.read_text('utf8').splitlines()==itinerary('tour' if tour else 'walk')
        assert list(route)==schedule
        assert 'D1exit'in route and 25<report['return_s']<200 and 'DIFFICULTY NORMAL'in data.upper()
        assert 'Distant Light E3 west stair connected to D1' in data
        assert 'NORTH GLASS paused' not in data and 'Using emergency return' not in data
        assert data.count('LYS ARM ')==1
        assert [row['index'] for row in route.values()]==list(range(len(schedule)))
        expected={'signal','cellar','handle','wheel','sluice','weight','short'}
        if not tour:expected.add('pump')
        assert expected<=gates.keys(),gates
        assert echo==[1,2,3,4],echo
        if not tour:assert set(menus)==set(loots),(loots.keys(),menus.keys())
        else:
            assert not loots and 'pump' not in gates
            assert route['D5']['tick']<route['echo4']['tick']<route['D5b']['tick']
        assert set(special)=={'guard14','guard27'} and all(v['player']for v in special.values()),special
        assert data.count('BLUE TRACE E2 active')==data.count('BLUE TRACE E2 victory recorded')==1
        assert measured.get('maxStep',0)<3 and len(actor)>=5 and rate
    print(tag,report['status'],len(report['rooms']),'rooms',len(loots),'menus',len(actor),'types',special,report['route_s'],'seconds',report['boss_log_seconds'],'boss')
    return report

def performance(before,after):
    runs=[]
    for tag in (before,after):
        log=source(tag)
        rows=[s.split()[2:]for s in log.splitlines() if s.startswith('LYS PERF ')]
        assert len(rows)==15 and all(int(row[1])>20 for row in rows)
        assert {row[0]for row in rows}>={"D2","Rail"}
        assert 'LYS DONE' in log and 'NORTH aborting' not in log
        runs.append(rows)
    out=RUN/after/'benchmark.csv'
    with out.open('w',encoding='utf8',newline='')as f:
        w=csv.writer(f)
        w.writerow(['tag','place','frames','mean_fps','median_draw_ms','p95_draw_ms','median_interval_ms','p95_interval_ms'])
        for tag,rows in zip((before,after),runs):
            print(tag,'fps, draw median, draw p95',*[round(statistics.median(float(s[k])for s in rows),3)for k in (2,3,4)])
            for row in rows:w.writerow([tag,*row])
    assert [s[0]for s in runs[0]]==[s[0]for s in runs[1]]

def exposure(tag):
    log=source(tag)
    assert 'LYS DONE' in log and 'NORTH GLOW' in log and 'NORTH GLASS paused' not in log
    assert 'NORTH aborting' not in log
    runs={}
    for s in log.splitlines():
        if not s.startswith('LYS PERF '):continue
        row=s.split()[2:]
        room,state,index=row[0].split('-')
        frames,fps,draw,p95,interval,hi=map(float,row[1:])
        assert frames>25 and state in ('lit','unlit')
        visits=runs.setdefault(room,[])
        assert len(visits)==int(index)
        visits.append((state,int(frames),fps,draw,p95,interval,hi))
    assert len(runs)==15 and {"D2","Rail"}<=runs.keys()
    diffs=[]
    with (RUN/tag/'exposure.csv').open('w',encoding='utf8',newline='')as f:
        out=csv.writer(f)
        out.writerow(['place','ordinal','state','frames','mean_fps','median_draw_ms','p95_draw_ms','median_interval_ms','p95_interval_ms'])
        for i,(name,visits)in enumerate(runs.items()):
            assert len(visits)==4 and [row[0]for row in visits]==(['lit','unlit','unlit','lit']if i%2==0 else ['unlit','lit','lit','unlit'])
            for j,row in enumerate(visits):out.writerow([name,j,*row])
            a=[v[2:]for v in visits if v[0]=='lit']
            b=[v[2:]for v in visits if v[0]=='unlit']
            diffs.append([statistics.mean(x)-statistics.mean(y)for x,y in zip(zip(*a),zip(*b))])
    data={'sites':len(runs),'frames':sum(v[1] for l in runs.values()for v in l),
          'lit_minus_unlit':dict(zip(['fps','median_draw_ms','p95_draw_ms','median_interval_ms','p95_interval_ms'],
               [round(statistics.median(col),4)for col in zip(*diffs)]))}
    (RUN/tag/'exposure.json').write_text(json.dumps(data,indent=2)+'\n','utf8')
    print(data)

if __name__=='__main__':
    if sys.argv[1]=='exposure':exposure(sys.argv[2])
    elif sys.argv[1]=='perf':performance(*sys.argv[2:])
    else:
        for tag in sys.argv[1:]:
            if tag!='--strict':inspect(tag,'--strict' in sys.argv)
