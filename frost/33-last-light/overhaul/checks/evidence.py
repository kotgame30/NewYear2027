"""Cross-check local game proofs against release candidates. Does not launch Minecraft."""
from pathlib import Path as P
import argparse,hashlib,json,re,statistics as stats,sys
sys.path.insert(0,str(P(__file__).resolve().parents[1]))
from verify import compare

def read(p):return json.loads(p.read_text(encoding="utf-8-sig"))
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def fail(label,what):raise AssertionError(label+' '+str(what))
def fields(line):
    out={}
    for k,v in re.findall(r'([A-Za-z0-9]+)=(-?[.\d]+)(?= |$)',line):
        if k not in out:out[k]=float(v) if '.' in v else int(v)
    for k,raw in re.findall(r'(?<!\S)(mirrors|pos)=(-?[.\d]+(?:,-?[.\d]+| -?[.\d]+ -?[.\d]+))(?= |$)',line):
        out[k]=[int(v) if k=='mirrors' else float(v) for v in re.split('[, ]',raw)]
    return out

def facts(folder,lab,patch=None,prior=None):
    tag=folder.name
    build=read(folder/'build.json')
    server=(folder/'server.log').exists()
    logfile=folder/('server.log' if server else 'run.log')
    data=logfile.read_text('utf8',errors='replace')
    if server and 'mode' not in build:
        assert len(build)==24 and not any(k.startswith('D03') for k in build)
        assert all(t in data for t in ['Starting Minecraft server on 127.0.0.1:59313',
            'There are 0 of','file/aurora (world)','Saved the game','Stopping server','All dimensions are saved'])
        build={'mode':'smoke','mods':build}
    if server:
        port=build.get('port',59313)
        assert port in (39313,59313) and f'Starting Minecraft server on 127.0.0.1:{port}' in data
    info=build['mode']
    stock=build.get('stock',False) or info in ('stock','open','rollold','pistonOld','postOld')
    jars=('Nocturne.jar','FrostLastLightDecor.jar')
    mods={name:build['mods'][name] for name in jars}
    compare_folder=lab/'setup/runtime-return/mods' if stock else patch
    if info=='hingeOld':
        assert prior, 'Specify the pre-fix directory for the shatter comparison with --prior'
        compare_folder=prior
    if info=='weatherProbe':compare_folder=lab/'hinge'
    if compare_folder:
        for name,value in mods.items():
            if sha(compare_folder/name)!=value:fail(tag,'wrong build '+name)
    if any(t in data for t in ['Encountered an unexpected exception','D03 FAIL','BENCH FAIL','LAST LIGHT abort','Exception ticking world','Exception in server tick loop','D03 OCULUS skipped custom masonry'] if t!='D03 OCULUS skipped custom masonry' or info!='probes'):
        fail(tag,'inspect '+str(logfile))
    d=dict(tag=tag,mode=info,stock=stock,server=server,probe=build.get('probe',False),mods=mods,logSHA256=sha(logfile))
    denied=data.count('UUID of added entity already exists: Actor[')
    d['rejectedActors']=denied
    if mods['Nocturne.jar'] in ('ad575994a94a9674ed113659c21ee25a28a449000553458e9f0a3836577e529d',):
        assert denied==0,tag
    if server:d['port']=port
    if (folder/'participation.json').is_file():
        from checks.companion import validate
        d['ledger']=read(folder/'participation.json')
        validate(d['ledger'],info,build.get('partner',False))
    if (folder/'guest.json').is_file():
        parity=read(folder/'guest.json')
        assert len(parity)==26 and not stock and not server
        expectedGuest=dict(read(lab/'delivery'/'D03-client.json')['sha256'])
        if info=='steamcaches' and patch and patch.resolve()==(lab/'hinge').resolve():
            # A separate, historical menu inspection. Authenticate each patched JAR
            # against that archived build. The current delivery remains strict.
            for jar in jars:expectedGuest['mods/'+jar]=sha(patch/jar)
            d['historicalMenus']=True
        assert parity==expectedGuest
        assert all(build['mods'][P(key).name]==v for key,v in parity.items() if key.startswith('mods/'))
        d['guest']=sha(folder/'guest.json')
    if (folder/'inventory.json').exists():
        inv=read(folder/'inventory.json')
        d['inventory']=dict(count=len(inv),items=sum(len(v['Items']) for v in inv),sha256=sha(folder/'inventory.json'))
        if not server:
            expected='checks/W11-steam.json' if len(inv)==11 else 'baseline.json'
            source=read(P(__file__).resolve().parents[1]/expected)
            if 'caches' in info:
                from checks.views import inspect
                d['menus']=inspect(data,inv,folder)
                assert d['menus']==read(folder/'menus.json')
            elif info.startswith('second'):
                assert len(inv)==11
                def visible(rows):return [r for r in rows if r['pos']!=[2095,104,-2827]]
                compare(visible(source),visible(inv))
                assert len(visible(inv))==10
            else:compare(source if isinstance(source,list) else source['raw'],inv)
    if server:
        assert 'BENCH END' in data or (info=='smoke' and 'Done (' in data)
        d['tests']=[l for l in data.splitlines() if l.startswith('BENCH PASS ')]
        if info!='smoke':assert d['tests'],tag
        if info in ('postOld','posting'):
            samples=[fields(l) for l in re.findall(r'^BENCH POSTS (.+)$',data,re.M)]
            attempts=re.findall(r'^POST (\d+) (true|false)$',data,re.M)
            assert '49 distinct posts within reach' in data and '49 original live IDs kept' in data
            assert len(samples)>=10 and samples[0]['resident']==49 and samples[0]['ready']<49
            assert all(s['live']==s['stable']==s['ready']==s['ticking']==49 for s in samples if s['at']>=85)
            ok=[int(p) for p,r in attempts if r=='true']
            d['admission']=dict(samples=samples,added=len(ok),refused=len(attempts)-len(ok),unique=len(set(ok)))
            if info=='posting':
                assert len(set(ok))==len(ok)==49 and not denied
        if info in ('hingeOld','hingeD03'):
            rows=[]
            for line in re.findall(r'^BENCH HINGE (.+)$',data,re.M):
                row=fields(line.replace('open=28..67','first=28 last=67'))
                assert 'open=28..67 vulnerable=40' in line and row['vulnerable']==40
                assert 14<=row['hit']<=21
                assert row['backward']>.9 and row['keys']>4 if info=='hingeOld' else row['backward']<.001 and row['keys']<.001
                track=[fields(t) for t in re.findall(r"^BENCH TRACK mirror="+str(row['mirror'])+" (.+)$",data,re.M)]
                assert [v['tick'] for v in track]==list(range(12,30))
                assert max(0,max(s['forward']-e['forward'] for s,e in zip(track,track[1:])))<.001 if info=='hingeD03' else row['backward']>.9
                assert (float(track[16]['frame']),track[16]['tick'])==(42.,28)
                row['track']=track
                rows.append(row)
            assert [r['mirror'] for r in rows]==[0,1,2]
            d['hinges']=rows
        if info in ('weatherProbe','weatherSafe'):
            line=re.findall('^BENCH WEATHER (.+)$',data,re.M)
            assert len(line)==1 and line[0].startswith('blast=false')
            assert '4361 protected cells surveyed' in data
            assert 'engine blast destroyed external witness' in data and 'ordinary sand settled outside' in data
            assert 'ordinary dispenser outside supplied water' in data
            values=fields(line[0])
            assert all(k in values for k in ('water','lava','fall','altered'))
            if info=='weatherProbe':
                assert values['water']>0 and values['lava']>0 and values['fall']==1
            else:
                assert 'fire=false' in line[0] and not any(values[k] for k in ('water','lava','fall','altered'))
                assert 'no intrusion from gravity or fluids' in data
            if 'indirect sources are outside the volume' in data:
                assert all(k in data for k in ['both higher outside sources produced liquid',
                     'three unemptied dispenser buckets present exactly once','one recovered sand item and no misplaced block',
                     'ignition permitted on outside control only','native burn consumed only the outside plank',
                     'external fluid sources did not drain into stairwell'])
                values['indirect']=True
            d['weather']=values
        if info in ('pistonOld','pistonD03'):
            intact='false' if stock else 'true'
            assert f'BENCH APPROACH rail={intact} lamp={intact} clear={intact}' in data
            assert f'BENCH LATERAL sticky={intact} chain={intact} slime={intact}' in data
            assert 'outside piston actually moved its cargo' in data and 'normal border piston retracted' in data
            d['externalPistons']={'intact':not stock,'ordinaryOutsideWorks':True}
        if info in ('mixed','duet'):
            d['round']=re.findall(r'^BENCH DUET (.+)$',data,re.M)[-1]
            d['defence']=[fields(l) for l in re.findall(r'^BENCH DEFENCE (.+)$',data,re.M)]
            assert len(d['defence'])==2 and all('blocks' in r and 'hurt' in r for r in d['defence'])
            assert all(t in data for t in ['duo survived','one trophy for the duo','group credit for two combatants'])
            if info=='mixed':assert not d['defence'][1]['blocks']
        if info in ('open','upgrade','rollold','rollnext'):assert d['inventory']['count']==10
        if build.get('partial'):
            assert 'five rolled and five sealed W11 caches' in data and info in ('open','upgrade')
            d['partial']=True
        if info in ('rollold','rollnext'):
            prior=read(folder/'before.json')
            assert len(prior)==10 and len(inv)==10
            retained=sum(len(r['Items']) for r in prior)
            assert all(p['LootTable'] is None and p['Items'] for p in prior+inv)
            assert f'all original occupied slots retained {retained}' in data
            assert 'second dispatch cannot duplicate' in data
            d['restock']=dict(itemsBefore=retained,added=d['inventory']['items']-retained)
        if info=='smoke':
            assert d['inventory']['count']==10 and d['inventory']['items']==0
            compare(read(P(__file__).resolve().parents[1]/'baseline.json')['raw'],inv)
        return d
    assert 'D03 END ' in data,tag
    perf={n:fields(v) for n,v in re.findall('^D03 PERF (\\S+) (.+)$',data,re.M)}
    d['perf']=perf
    if build.get('feet'):
        from checks.support import report
        d['footwork']=report(folder)
    if 'film' in info:
        assert (folder/'play.mp4').is_file(),tag
        d['captureSHA256']=sha(folder/'play.mp4')
        if (folder/'video-check.json').is_file():
            movie=read(folder/'video-check.json')
            assert movie['sha256']==d['captureSHA256'] and len(movie['samples'])>=5
            d['movie']=dict(frames=movie['frames'],fps=movie['fps'],samples=len(movie['samples']))
    if info.startswith(('tour','cast')):
        d['shots']={f.stem:sha(f) for f in folder.glob('*.png')}
        if info=='tourcost':
            from checks.stages import inspect as timed_stages
            measurements=timed_stages(lab,tag,stock)
            d['timings']={key:measurements[key] for key in ('csv','all','image')}
            assert measurements['log']==d['logSHA256'] and len(measurements['scenes'])==13
        if info.startswith('tourtactics'):
            assert 'D03 TACTICS PASS panes=3' in data
            assert re.findall('^NOCTURNE SHATTER ([012]) ',data,re.M)==list('012')
            selected=dict(re.findall(r'^D03 TAKE (\w+) t=5 clip=(\w+)',data,re.M))
            opened=re.findall(r'^D03 TAKE (\w+) t=34 clip=breach .*glass=1$',data,re.M)
            assert selected==dict(stroke='sweep',ray='reflect',shard='reflect',strike='ram',silver='ram',facet='ram')
            assert opened==['strike','silver','facet']
            d['attacks']=selected
            d['shattered']=opened
        return d
    if info=='rootwalk':
        import csv,math
        assert 'D03 ROOT complete runs=8' in data and data.count('D03 ROOT pass ')==8
        assert len(re.findall(r'^D03 ROOT staged id=\d mode=SURVIVAL ',data,re.M))==8
        report=[fields(row) for row in re.findall(r'^D03 ROOT pass (.+)$',data,re.M)]
        assert [x['id'] for x in report]==list(range(8))
        path=folder/'root-walk.csv'
        with path.open(encoding='ascii') as f:raw=list(csv.DictReader(f))
        for i,v in enumerate(report):
            points=[r for r in raw if int(r['run'])==i]
            assert [int(r['tick']) for r in points]==list(range(v['duration']+1))
            assert all(float(r['health'])>0 for r in points)
            assert (folder/('root'+str(i)+'.png')).is_file()
            pts=[tuple(float(r[k]) for k in ('x','y','z')) for r in points]
            v['origin']=pts[0]
            assert math.dist(pts[-1],(2168.5,141,-2782.5))<1
            assert math.dist(pts[-2],(2168.5,65,-2802.5))<=3.75
            steps=[math.dist(a,b) for a,b in zip(pts,pts[1:-1])]
            assert max(steps)<=1.54 and abs(sum(steps)-v['length'])<.01 and sum(steps)>21
        assert math.dist(report[0]['origin'],(2165.70,67,-2831.85))<.04
        assert math.dist(report[1]['origin'],(2158.53,65,-2835.56))<.04
        d['rootExits']=report
        d['traceSHA256']=sha(path)
        return d
    if info=='regress':
        d['tests']=[l for l in data.splitlines() if l.startswith('D03 REGRESS OK ')]
        assert len(d['tests'])==21 and 'D03 PASS regression checks=21' in data,tag
        assert 'rail-ring 176/176' in data and 'native-glass-copper 4/4' in data
        assert len({l.split()[3] for l in d['tests']})==21
        return d
    resume=build.get('resume',False)
    if info=='reenter' and (folder/'reopen.json').is_file():
        from checks.resume import result
        d['reopened']=result(folder)
        assert resume and not stock and d['reopened']['hp']>0
    if info.startswith('second'):
        assert resume and 'D03 ROUND2' in data and 'game=SURVIVAL' in data
        if info.startswith('secondclock'):
            age=read(folder/'clock.json')
            old=read(folder.parent/age['tag']/'clock.json')
            assert all(age[k]==v for k,v in old.items())
            assert age['ageMs']>5400000 and age['heldMs']<age['at']<age['openedMs']
            assert 'D03 CLOSED round=1' not in data and 'D03 ELAPSED loaded=' in data
            assert int(re.search(r'D03 ELAPSED loaded=[12] now=(\d+)',data).group(1))>=age['openedMs']
            d['elapsedClock']=age
        else:assert 'D03 CLOSED round=1' in data
        staged=re.findall('^D03 RESTORED OUTSIDE (.+)$',data,re.M)
        assert len(staged)==1
        d['beforeEntry']=fields(staged[0])
        start=re.findall('^D03 ROUND2 (.+)$',data,re.M)[0]
        d['second']=fields(start)
        assert d['second']['mirrors']==[1,2] and all(d['second'][k]==0 for k in ('v','h','gate','drain','cleared','kills','buds'))
    else:assert ('D03 START SURVIVAL NORMAL' in data and 'effects=[]' in data) or (resume and 'D03 REJOIN' in data and 'game=SURVIVAL' in data)
    assert 'D03 COMPLETE' in data or ('leave' in info and 'D03 DISCONNECT' in data) or ('fall' in info and 'D03 RESPAWN' in data),tag
    if 'fall' in info:
        assert 'D03 FALL ' in data and 'D03 COMPLETE ' not in data and 'arena=false' in data
        d['respawn']=re.findall(r'^D03 RESPAWN .+$',data,re.M)[-1]
        assert all(s in d['respawn'] for s in ('v=1 h=1','gate=36','hp=20.0'))
    d['equipment']=re.findall('^D03 (?:START|EQUIPPED|REJOIN) .+$',data,re.M)
    d['contacts']=sorted(set(re.findall(r'D03 CONTACT fwnocturne:(\w+)',data)))
    d['keepers']=sorted(set(map(int,re.findall(r'D03 KEEPER (\d+)',data))))
    last=re.findall('^D03 KEEPER POSTS (.+)$',data,re.M)
    if last:d['keeperPosts']=fields(last[-1])
    d['sfx']=sorted(set(re.findall(r'^D03 SFX \d+ \d+ (\w+) .*resolved=true$',data,re.M)))
    assert not re.search('^D03 SFX .*resolved=false',data,re.M)
    passes=re.findall(r'^D03 PASS (\w+) (.+)$',data,re.M)
    d['legs']={k:fields(line) for k,line in passes}
    d['requiredTicks']=sum(v['elapsed'] for v in d['legs'].values())
    if (folder/'walk.csv').is_file():
        from checks.walks import inspect
        d['trace']=inspect(folder,d['legs'])
    if build.get('partner'):
        from checks.companion import pair
        assert 'ledger' in d and info=='steam' and 'guest' in d
        stats=fields(re.findall('^D03 ALLY PASS (.+)$',data,re.M)[-1])
        d['partner']=pair(folder,d['legs'],data,stats)
    d['waves']=re.findall(r'^NOCTURNE 5 (\w+) t=(\d+)',data,re.M)
    a=[int(t) for name,t in d['waves'] if name=='awaken']
    b=[int(t) for name,t in d['waves'] if name=='death']
    if b:
        d['bossTicks']=b[-1]-a[-1]
    d['supplies']=fields(re.findall('^D03 SUPPLIES (.+)$',data,re.M)[-1])
    bySource={}
    for tick,typ,raw,amount in re.findall(r'^D03 HURT tick=(\d+) src=([^ ]+) raw=([\d.]+) net=([\d.]+)$',data,re.M):
        item=bySource.setdefault(typ,{'hits':0,'raw':0.,'net':0.})
        item['hits']+=1
        item['raw']=round(item['raw']+float(raw),3)
        item['net']=round(item['net']+float(amount),3)
    d['bySource']=bySource
    if 'hits' in d['supplies']:
        stats=d['supplies']
        assert sum(a['hits'] for a in bySource.values())==stats['hits'],(tag,bySource,stats)
        assert abs(sum(a['net'] for a in bySource.values())-stats['damage'])<.001+.0005*stats['hits'],tag
    d['clicks']=re.findall(r'^D03 CLICK (\w+) .*SUCCESS',data,re.M)
    d['timedBlocks']=len(re.findall(r'^D03 SHIELD .*parry=true$',data,re.M))
    d['sunHits']=len(re.findall(r'^D03 SOLAR STUN',data,re.M))
    if not resume or info.startswith('second'):
        assert set(d['clicks'])>={'vent','heat','mirror1','mirror2'},tag
        assert d['legs']['vent']['v']==1 and d['legs']['heat']['h']==1
        assert d['legs']['mirror2']['gate']==36 and d['legs']['mirror2']['mirrors']==[2,3]
        if 'steam' in info:assert set(d['clicks'])>={'drive','valve'},tag
        if 'garden' in info:assert [int(x) for x in re.findall(r'^D03 PETAL \d+ total=(\d+)',data,re.M)]==[1,2,3]
    if 'D03 COMPLETE' in data:
        if 'steam' in info:assert d['inventory']['count']==11
        d['total']=fields(re.findall('^D03 COMPLETE (.+)$',data,re.M)[-1])
        assert d['total']['t']==d['requiredTicks'],(tag,d['total']['t'],d['requiredTicks'])
        assert d['legs']['escape']['cleared']==1 and d['legs']['escape']['gate']==36
        if 'steam' in info:assert d['legs']['escape']['drain']==1
        if 'garden' in info:assert d['legs']['escape']['buds']==3
        assert 'bossTicks' in d
    return d

def perf_summary(p,keys):
    samples=[p[k] for k in keys]
    count=sum(s['n'] for s in samples)
    return dict(frames=count,fps=round(count/sum(s['n']/s['fps'] for s in samples),2),
                over50=sum(s['long50'] for s in samples),over100=sum(s['lo'] for s in samples),
                **{k:round(stats.median(s[k] for s in samples),3) for k in ('frame50','frame95','frame99','cpu50','cpu95')})

def comparison(stock,after):
    assert stock['stock'] and not after['stock'] and stock['probe']==after['probe']
    assert bool('footwork' in stock)==bool('footwork' in after)
    a=stock['perf'];b=after['perf']
    keys=sorted(k for k in set(a)&set(b) if a[k]['n']>=24 and b[k]['n']>=24)
    assert len(keys)>=5
    return dict(stock=stock['tag'],revised=after['tag'],scenes=keys,
            W11=perf_summary(a,keys),D03=perf_summary(b,keys))

def main():
    parser=argparse.ArgumentParser()
    parser.add_argument('lab',type=P)
    parser.add_argument('tests',nargs='+')
    parser.add_argument('--out',type=P)
    parser.add_argument('--patch',type=P)
    parser.add_argument('--prior',type=P)
    parser.add_argument('--pair',nargs=2,action='append',default=[])
    parser.add_argument('--rolled',nargs=2)
    parser.add_argument('--partial',nargs=2)
    parser.add_argument('--restock',nargs=3)
    parser.add_argument('--second',nargs=2,action='append',default=[])
    a=parser.parse_args()
    res={}
    for t in a.tests:
        d=res[t]=facts(a.lab/'proof'/t,a.lab,a.patch,a.prior)
        print(t,d['mode'],d.get('requiredTicks'),d.get('bossTicks'),d.get('supplies',{}),len(d.get('tests',[])),d.get('contacts',[]))
    table=[]
    for one,two in a.pair:
        pair=comparison(res[one],res[two])
        print(len(pair['scenes']),pair['W11'],pair['D03'])
        table.append(pair)
    if a.rolled:
        before,after=a.rolled
        left,right=[read(a.lab/'proof'/t/'inventory.json') for t in [before,after]]
        assert len(left)==10 and all(v['Items'] for v in left)
        compare(left,right)
        print('Typed NBT identical on all rolled containers')
    if a.partial:
        before,after=a.partial
        assert all(res[t]['partial'] for t in (before,after)) and res[before]['stock'] and not res[after]['stock']
        left,right=[read(a.lab/'proof'/t/'inventory.json') for t in (before,after)]
        ref=read(P(__file__).resolve().parents[1]/'baseline.json')['raw']
        sealed=[v for v in left if v['LootTable']]
        rolled=[v for v in left if not v['LootTable']]
        assert len(sealed)==len(rolled)==5 and all(v['Items'] for v in rolled)
        compare([v for v in ref if v['pos'] in [s['pos'] for s in sealed]],sealed)
        assert sorted(v['pos'] for v in ref)==sorted(v['pos'] for v in left)
        compare(left,right)
        print('Typed NBT identical on a clean W11 upgrade with five open and five sealed barrels')
    if a.restock:
        import nbtlib
        original,old,new=a.restock
        assert res[old]['mode']=='rollold' and res[new]['mode']=='rollnext'
        path=a.lab/'proof'
        first=read(path/original/'inventory.json')
        one,two=[read(path/t/'inventory.json') for t in (old,new)]
        for t in (old,new):compare(first,read(path/t/'before.json'))
        compare(one,two)
        def keyed(rows):
            return {(tuple(row['pos']),int(item['Slot'])):item.snbt() for row in rows
                    for item in nbtlib.parse_nbt(row['nbt'])['Items']}
        assert keyed(first).items()<=keyed(two).items()
        assert len(keyed(first))==res[old]['restock']['itemsBefore']
        print('Two consecutive W11 restock calls, same slots and resulting typed NBT',len(keyed(first)),len(keyed(two)))
    for orig,revised in a.second:
        assert res[orig]['stock'] and not res[revised]['stock'] and all(res[t]['second'] for t in (orig,revised))
        before,after=[read(a.lab/'proof'/t/'inventory.json') for t in (orig,revised)]
        compare(before,after)
        print('Typed NBT identical on all 11 containers after repeated run')
    if a.out:a.out.write_text(json.dumps(dict(tests=res,comparisons=table),indent=2,ensure_ascii=False)+'\n','utf8')

if __name__=='__main__':main()
