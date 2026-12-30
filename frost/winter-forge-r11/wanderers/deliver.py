"""Verify the R13 stage-7 installation, its final game captures and checks.
Package only the separate mod and its instructions. Never ship saves or QA code.
"""
from install import *
from urllib.parse import unquote
dest=src/'release/LongNight'
runs=work/'runs'
bundle='FrostWar-R13-Wanderers.zip'
digest='2b87052932c2fa14e2cf0f33143d859f8e0d9b042a2b619d0bbb8d1ef7dd83ed'
server={'PolarMarch':77,'PolarSave':11,'PolarReturn':15,'PolarSurvey':4,'PolarGroup':30,
        'PolarFight':37,'PolarGuard':49,'PolarIce':14,'PolarKite':11,'PolarEdge':5}
def log_at(name,side='server',clean=False):
    base=runs/name
    info=js(base/'input.json')
    assert info['live'] and info['sha']==digest and info['side']==side
    assert info['mods']==js(work/'initial.json')[side]
    if clean:assert info['qa']==digest and info['classes']==[]
    log=(base/'console.txt').read_text('utf8','replace')
    assert 'WANDER FAIL'not in log and 'WANDER MISS'not in log and '/FATAL]'not in log
    assert not any('/ERROR]'in l and 'frostwanderers'in l.lower() for l in log.splitlines())
    if side=='server':assert 'All dimensions are saved'in log
    return log
def test_evidence():
    suites={}
    for name,value in server.items():
        log=log_at(name)
        checks=[x[12:] for x in log.splitlines() if x.startswith('WANDER PASS ')]
        assert len(checks)==value and ('WANDER END '+str(value))in log,(name,len(checks))
        suites[name]=value
    assert sum(suites.values())==253
    startup=log_at('PolarLoad',clean=True)
    roll=log_at('PolarMarch')
    group=log_at('PolarGroup')
    fight=log_at('PolarFight')
    assert group.count('WANDER EXPLORER ')==10 and 'no unearned codices'in group and 'all eight moved on actual terrain'in group
    assert 'WANDER PASS all three original icebound mobs now roam'in log_at('PolarIce')
    live=log_at('PolarLink/server',clean=True)
    net=log_at('PolarLink/client','client')
    for s in ['joined','done','bolt-0','bolt-1','bolt-2','reflection']:
        assert (runs/'PolarLink'/('seen-'+s)).is_file()and 'WANDER LINK '+s in net
    roster=[]
    for d,move in zip(data(),['WARD','TOLL','CROSS','FADE','SCRIPT','FORGE','DRAW','SCOPE'],strict=True):
        tag=d['id'];key=tag.upper()
        assert d['title']+' · в резерве' in startup and 'Summoned new '+d['title'] in live
        assert 'WANDER MANY '+key+' at 'in group
        assert 'WANDER COMBAT '+key+' 'in fight
        walk=re.search(r'WANDER WALK '+key+r' moved=([\d.]+).*?active=true',roll)
        assert walk and float(walk[1])>1
        assert f"WANDER PASS drop {key} expected={d['item']} got=[1 {d['item']}]" in roll
        assert f"WANDER PASS read -> specialization + blueprint #{d['chapter']} {d['weapon']}" in roll
        assert f"WANDER PASS duplicate preserved #{d['chapter']}" in roll
        for s in ['actor-'+tag,'bar-'+tag,'move-'+tag+'-'+move,'drop-'+d['item'].split(':')[1]]:
            assert (runs/'PolarLink'/('seen-'+s)).is_file()and 'WANDER LINK '+s in net,s
        roster.append(dict(name=d['title'],entity=mod+':'+tag,move=move,chapter=d['chapter'],book=d['book'],
                           weapon=d['weapon'],drop=d['item'],count=1,patrolDistance=round(float(walk[1]),3)))
    fields=[]
    for job,idx,tags in [
        ('PolarTrail01',2,{'trail':'direction','encounter':'dancer-CROSS-8','drop':'codex','picked':'holding','reading':'atlas'}),
        ('PolarTrail02',1,{'hint':'direction','wave':'bell-TOLL-18','paladin':'codex','reward':'holding','unlocked':'unlocked'})]:
        text=log_at(job,'client')
        d=data()[idx]
        for cue in ['WANDER DONE','WANDER PASS picked up '+d['item'],'consumed book and opened atlas by client packet',
                    'actual atlas on client fw.aware.LabScreen','WANDER PASS one epic codex','WANDER PASS roaming step']:
            assert cue in text,cue
        sample=re.search(r'WANDER PASS natural spawn '+d['id'].upper()+r' at .*? distance ([\d.]+) t=(\d+)',text)
        assert sample and 35<float(sample[1])<86 and 380<=int(sample[2])<480
        for tag,shot in tags.items():
            assert sha(runs/job/'screenshots'/(shot+'.png'))==sha(dest/'views'/('field-'+tag+'.png'))
        fields.append(dict(job=job,book=d['book'],tick=int(sample[2]),distance=round(float(sample[1]),3),
                           pickedUp=True,used=True,openedAtlas=True))
    return dict(server=suites,total=sum(suites.values()),roster=roster,naturalEncounters=fields,
                network=dict(run='PolarLink',actors=8,bars=8,signatureMoves=8,differentDrops=8,reflection=True,projectiles=3))
def media_checks():
    motion=js(work/'motion-report.json')
    checks=js(work/'proof/checks.json')
    assert len(checks)==32 and all(all(x>0 for x in key['padding'])for key in checks)
    assert motion['sha256']==digest and [v['id']for v in motion['models']]==kinds
    page=(dest/'index.html').read_text('utf8')
    assert not re.search(r'(?:href|src)="https?://',page)
    frames=js(work/'captures.json')
    shoot=frames['job']
    assert 'WANDER DONE'in log_at(shoot,'client') and len(frames['samples'])==16
    for m,d in zip(motion['models'],data(),strict=True):
        k=m['id']
        assert d['src'] in page and d['title']in page and d['item'] in page and (proof/d['src']).is_file()
        assert sha(dest/'models'/(k+'.js'))==m['payload']
        for variant in ('','-move'):
            file=k+variant+'.png'
            name,checksum=frames['samples'][file]
            assert sha(dest/'views'/file)==sha(runs/shoot/'screenshots'/name)==checksum
    film='FrostWar-Wanderers.mp4'
    assert 'WANDER DONE'in log_at('PolarReel','client')
    clip=js(runs/'PolarReel/shots.json')
    assert digest==clip['sha'] and clip['length']==47.75 and clip['width']==1920 and clip['height']==1080
    assert [s['id']for s in clip['steps']]==kinds and min(s['peak'] for s in clip['steps'])>0
    assert sha(dest/film)==sha(runs/'PolarReel'/film)and (runs/'PolarReel/cut.log').stat().st_size==0
    assert sum(v['faces'] for v in motion['models'])==38289 and sum(v['bones']for v in motion['models'])==374
    assert sum(v['frames'] for v in motion['models'])==1924
    for q in re.findall(r'(?:href|src)="([^"]+)"',page.partition('<script')[0]):
        if q.startswith(('#','data:')):continue
        assert (dest/unquote(q.split('#')[0])).is_file(),q
    for file in [dest/'Guide.md',src/'docs/Странники.md',src/'README.md']:
        read=file.read_text('utf8')
        if file==src/'README.md':read=read.split('## Странники Долгой ночи')[1].split('## Сборка редких')[0]
        for q in re.findall(r'\]\(([^)]+)\)',read):
            if q in ('SHA256SUMS.txt','../release/LongNight/Proof.json'):continue
            assert (file.parent/unquote(q.split('#')[0])).is_file(),q
    shutil.copyfile(work/'proof/gallery.png',dest/'Preview.png')
    return dict(poses=len(checks),models=motion['models'],video=clip,stills=shoot)
def distribute():
    assert verify(True)==digest==js(work/'added.json')['sha256']
    count=unchanged()
    initial=js(work/'initial.json')
    dependencies=[eye,'FrostBases-0.9.0.jar','LuckyGroundwork.jar']
    pre={k:initial['server'][k] for k in dependencies}
    assert pre=={k:initial['client'][k] for k in dependencies}
    info=dict(release='R13',stage=7,java=21,minecraft='1.21.1',neoforge='21.1.268',bothSides=True,mod=mod,
              add={'mods/'+jar:digest},replace=[],remove=[],testedWith=pre,campaign='Frost1211')
    proof_data=dict(build=info,unchangedWorldFiles=count,previousMods={s:len(initial[s])for s in names},**test_evidence())
    text=(here/'Установка.md').read_bytes()
    contents={'mods/'+jar:(home/jar).read_bytes(),'Установка.md':text,'checks.json':dump(info)}
    package(dest/bundle,contents)
    with zipfile.ZipFile(dest/bundle)as z:
        assert len(z.infolist())==3 and set(z.namelist())==set(contents) and z.testzip()is None
        for name,value in contents.items():
            assert not (Path(name).is_absolute()or '..'in Path(name).parts)and z.read(name)==value
        assert z.read('mods/'+jar)==(lab/'client/mods'/jar).read_bytes()==(lab/'server/mods'/jar).read_bytes()
    record(dest/'Proof.json',{**proof_data,'art':media_checks(),'zip':sha(dest/bundle)})
    checks=dest/'SHA256SUMS.txt'
    hashes={q.relative_to(dest).as_posix():sha(q)for q in sorted(dest.rglob('*'))if q.is_file()and q!=checks}
    checks.write_text(''.join(f'{v}  {q}\n'for q,v in hashes.items()),encoding='utf8')
    for row in checks.read_text('utf8').splitlines():
        v,s=row.split('  ',1);assert sha(dest/s)==v
    print('Release verified',digest,proof_data['total'],'server checks',len(hashes),'files',sha(dest/bundle))
if __name__=='__main__':distribute()
