"""Read-only final handoff cross-check. The index is local to this worktree.
Use after build, archived-source recompilation and generation of the local guide.
No connections, launcher access, world writes, saves or exports of user content.
"""
from pathlib import Path as P
import argparse, hashlib, json, re, subprocess as sp, functools
import zipfile

@functools.lru_cache(maxsize=None)
def digest(f):
    with open(f,'rb') as h:return hashlib.file_digest(h,'sha256').hexdigest()
def get(f):return json.loads(f.read_text('utf-8-sig'))

def main(lab,output=None,check=False):
    if not __debug__:raise SystemExit('Run with checks enabled')
    lab=lab.resolve()
    delivery=lab/'delivery';site=lab/'showcase';proof=lab/'proof';source=lab/'sources'
    rt=delivery/'Server/runtime-return'
    area=P(__file__).resolve().parents[1]
    repo=area.parents[2]
    base=get(area/'baseline.json')
    config=get(delivery/'D03-build.json')
    private=get(delivery/'D03-client.json')
    assert config['port']==59313 and not config['user_qa_mod']
    assert private['game']==dict(minecraft='1.21.1',neoforge='21.1.268') and len(private['sha256'])==26
    mods=config['mods']
    assert set(mods)=={'Nocturne.jar','FrostLastLightDecor.jar'}
    for lib in (delivery/'Client/mods',rt/'mods'):
        names={p.name for p in lib.iterdir() if p.suffix.lower()=='.jar'}
        assert len(names)==24 and not any('D03' in p for p in names)
        assert names=={P(k).name for k in private['sha256'] if k.startswith('mods/')}
        for name in names:assert digest(lib/name)==private['sha256']['mods/'+name]
    for k,v in private['sha256'].items():assert digest(delivery/'Client'/k)==v
    for name,v in mods.items():assert digest(lab/'patch'/name)==digest(rt/'mods'/name)==v
    for name in ('PLAY.md','BUILD.md','CHANGELOG.md'):
        assert (delivery/name).read_text('utf-8-sig')==(area/name).read_text('utf-8-sig')
    pack=delivery/'Glassier-D03-Guest.mrpack'
    assert digest(pack)==config['guest']
    with zipfile.ZipFile(pack) as z:
        assert z.testzip() is None
        for key,val in mods.items():
            assert hashlib.sha256(z.read('overrides/mods/'+key)).hexdigest()==val
    receipts=get(proof/'release-sessions.json')['tests']
    reviewed=get(proof/'offlineV/diagnostics.json')
    players=[];server=[];controls=[];files=set();captures={}
    assert set(receipts)<=set(reviewed)
    for tag,rec in receipts.items():
        assert rec['tag']==tag and re.fullmatch('[a-zA-Z0-9_-]+',tag)
        folder=proof/tag
        log=folder/('server.log' if rec['server'] else 'run.log')
        assert digest(log)==rec['logSHA256']
        files.add(log)
        if 'inventory' in rec:
            f=folder/'inventory.json';assert digest(f)==rec['inventory']['sha256']
            files.add(f)
        if 'trace' in rec:
            f=folder/'walk.csv';assert digest(f)==rec['trace']['sha256']
            files.add(f)
        if rec['stock'] or rec['mode'] in ('weatherProbe','hingeOld'):
            controls.append(tag);continue
        assert rec['mods']==mods and rec['rejectedActors']==0,tag
        assert not reviewed[tag].get('rejected actor UUID',0)
        if rec['server']:
            server.append(tag);assert rec['port'] in (39313,59313)
        else:
            players.append(tag)
            if 'guest' in rec:
                f=folder/'guest.json';assert digest(f)==rec['guest'] and get(f)==private['sha256']
            elif rec['mode']!='tourguard':raise AssertionError(tag+' lacks guest verification')
            if 'total' in rec:assert 'ledger' in rec and 'trace' in rec
        if 'captureSHA256' in rec:
            captures[tag]=rec['captureSHA256']
            assert digest(folder/'play.mp4')==captures[tag]==get(folder/'video-check.json')['sha256']
            files.add(folder/'play.mp4')
        for k,v in rec.get('shots',{}).items():assert digest(folder/(k+'.png'))==v
    proven={receipts[k]['mode'] for k in players+server}
    needed=set(('smoke fresh restart mixed duet posting pistonD03 weatherSafe hingeD03 keepers probes drills bounds '
        'rollnext upgrade tourguard gardensteamhuntfilm steam secondsteam').split())
    assert not needed-proven,needed-proven
    assert any('partner' in receipts[x] for x in players)
    assert any(receipts[x].get('partial') for x in server)
    # Retain separate manifests for observations made on previous builds.
    early=get(proof/'cache-source.json')['tests']['boxesT']
    assert early['historicalMenus'] and len(early['menus'])==11 and early['inventory']['items']==59
    assert digest(proof/'boxesT/run.log')==early['logSHA256']
    files.update((proof/'cache-source.json',proof/'boxesT/run.log',proof/'boxesT/menus.json',
                  proof/'homeR/redemption.json',proof/'naturalR/clock.json',proof/'crewY/partner.csv'))
    assert get(proof/'naturalR/clock.json')['ageMs']>5400000
    assert digest(proof/'crewY/partner.csv')==receipts['crewY']['partner']['trace']
    for name in ('MAP','LIGHT','index','QA','SOUNDS','LOOT','ART_DIRECTION','AUDIT','PLAY','CHANGELOG','BUILD','INTEGRATION'):
        html=site/(name+'.html')
        assert html.stat().st_size>500 and not re.search(r'@[a-zA-Z]+@',html.read_text('utf8')),name
        files.add(html)
    for stem in ('Glassier','Lanterns')+tuple(s for s in ('LastLight','Glow') if (site/(s+'.mp4')).exists()):
        meta=site/(stem+'.json');movie=site/(stem+'.mp4')
        reel=get(meta)
        assert digest(movie)==reel['sha256']
        if stem=='LastLight':
            assert len(reel['sources'])==3 and all(captures[k]==v for k,v in reel['sources'].items())
        if stem=='Glow':
            assert len(reel['sources'])==2 and len(reel['samples'])==len(reel['cuts'])*3
            assert reel['recipe']==digest(area/'qa/glow.json')
            for k,v in reel['sources'].items():
                assert k in receipts and digest(proof/k/'play.mp4')==v==get(proof/k/'video-check.json')['sha256']
                assert digest(proof/k/'lenses.csv')==reel['camera'][k]
                files.update((proof/k/'play.mp4',proof/k/'lenses.csv'))
        files.update((meta,movie))
    alignment=get(proof/'offlineU/alignment.json')
    files.add(proof/'offlineU/alignment.json')
    assert alignment['D03']['medianEdgeOffsetPx']<=2
    assert alignment['reference']['sha256']==digest(proof/'User-lantern.png')
    for key in ('W11','D03'):
        f=site/'stills'/key/'view-alignMain.png'
        assert digest(f)==alignment[key]['sha256'];files.add(f)
    files.update(proof.glob('offlineV/*.json'))
    files.update(delivery.glob('D03-*.json'))
    files.update(delivery.glob('Start-Glassier.*'))
    files.update((pack,delivery/'LaunchGlassier.java',delivery/'D03-checksums.txt',proof/'User-lantern.png',
                  proof/'media-sessions.json',proof/'release-sessions.json',proof/'newFilm/video-check.json'))
    for k in mods:files.add(lab/'patch'/k)
    archive=get(source/'source.json')
    assert archive['base']==base['base'] and archive['appliedExactly'] and archive['guestVerified']
    assert archive['head']==sp.check_output(['git','rev-parse','HEAD'],cwd=repo).decode().strip()
    assert not sp.check_output(['git','status','--porcelain','--',archive['scope']],cwd=repo)
    files.add(source/'source.json')
    for k,value in archive['sha256'].items():
        f=pack if k==pack.name else lab/'patch'/k if k in mods else source/k
        assert digest(f)==value
        files.add(f)
    final=dict(head=archive['head'],base=archive['base'],scope=archive['scope'],game=config['game'],
               address='127.0.0.1:59313',server=server,client=players,controls=controls,
               sha256={f.relative_to(lab).as_posix():digest(f) for f in sorted(files)})
    if output:
        if check:assert get(output)==final
        else:
            assert output.resolve().parent==source
            with open(output,'x',encoding='utf8') as f:f.write(json.dumps(final,indent=2)+'\n')
    print('PASS local handoff',len(files),'artifacts',len(players),'client trials',len(server),'server trials',len(controls),'comparisons')

if __name__=='__main__':
    a=argparse.ArgumentParser()
    a.add_argument('lab',type=P)
    a.add_argument('--output',type=P)
    a.add_argument('--check',action='store_true')
    main(**vars(a.parse_args()))
