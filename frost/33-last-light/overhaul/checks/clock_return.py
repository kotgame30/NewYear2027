"""An explicitly interrupted QA run and a separate restart. Never mark the first run complete.
Retain real-time W11 return, proof of victory, saved ledger and unedited level identity.
"""
from pathlib import Path as P
import argparse, re, json, sys
sys.path.insert(0,str(P(__file__).resolve().parents[1]))
from checks.evidence import read, sha, fields
from checks.companion import validate
from verify import compare

def verify(lab,walk,home,baseline):
    p=lab/'proof'
    f=p/walk
    h=p/home
    old=read(f/'clock.json')
    first=p/old['tag']
    held=read(first/'clock.json')
    assert all(held[k]==old[k] for k in held)
    assert old['ageMs']==old['openedMs']+5400000-old['at']>5400000
    assert old['heldMs']<old['at']<old['openedMs']
    data=(f/'run.log').read_text('utf8',errors='replace')
    rejoined=(h/'run.log').read_text('utf8',errors='replace')
    raw=read(f/'outcome.json')
    assert sha(f/'run.log')==raw['log'] and sha(f/'inventory.json')==raw['inventory']
    identity=read(h/'home.json')
    label=identity.pop('source')
    # Preserve the original homeR proof. Its non-authoritative display label was
    # shadowed by a library coordinate in the old runner. Match the entire set
    # of hashes (level, ledger, walk log and inventory) plus position and HP.
    assert identity==raw
    if label!=walk:
        assert (walk,home)==('naturalR','homeR') and label==['org.slf4j','slf4j-api']
        assert raw['log']=='3fac7404e1ff705e5af25663a5482b901d7cd72839cd7f47dfc5db0c554c8161'
        assert raw['level']=='f48c4f3d2b9c34e7c0cb275df9584ce5ef509e2121f1ea6548e670533f9ae9d9'
    assert len(raw['level'])==64 and read(f/'participation.json')['sourceHash']==raw['ledger']
    assert 0<raw['hp']<=20 and (f/'failure.png').is_file()
    assert data.count('D03 FAIL ')==1 and 'D03 COMPLETE ' not in data and 'D03 CLOSED ' not in data
    assert 'D03 ELAPSED loaded=1' in data and int(re.search('ELAPSED loaded=1 now=(\\d+)',data).group(1))>=old['openedMs']
    assert all(data.count(k)==1 for k in ('D03 RESTORED OUTSIDE','D03 ROUND2 ','W11 ready glass round=2',
             'W11 clear glass round=2 shares=1 first=false','D03 FAIL stuck ','D03 END '))
    assert 'game=SURVIVAL' in data and 'All dimensions are saved' in data
    steps={k:fields(line) for k,line in re.findall(r'^D03 PASS (\w+) (.+)$',data,re.M)}
    assert list(steps)=='stairs vent lift heat drive valve return mirror1 mirror2 gate threshold boss'.split()
    assert all(steps['stairs'][k]==0 for k in ('v','h','gate','drain','cleared','kills','buds'))
    assert steps['stairs']['mirrors']==[1,2] and steps['boss']['cleared']==1
    line=re.search('^D03 FAIL (.+)$',data,re.M).group(1)
    assert 'escape ' in line and fields(line)['cleared']==1
    assert all(abs(a-b)<=.01 for a,b in zip(raw['position'],fields(line)['pos']))
    assert data.index('W11 clear glass round=2')<data.index('D03 FAIL stuck ')
    assert 'D03 FAIL' not in rejoined and 'All dimensions are saved' in rejoined
    assert 'D03 END ' in rejoined and 'D03 HOME entered' in rejoined
    assert 'D03 REJOIN' in rejoined and 'game=SURVIVAL' in rejoined
    complete='D03 HOME returned by W11' in rejoined
    if not complete:
        assert 'D03 PASS escape ' in rejoined and 'D03 COMPLETE ' in rejoined
    assert 'W11 clear glass' not in rejoined and 'W11 ready glass' not in rejoined
    assert read(f/'guest.json')==read(h/'guest.json')
    before=read(first/'build.json')['mods']
    mods=read(f/'build.json')['mods']
    if old.get('boundaryUpgrade'):
        from checks.boundary import compare_versions
        recorded=compare_versions(lab/'mediaMods',lab/'slope')
        assert json.loads(json.dumps(recorded))==old['boundaryUpgrade']
        for k,r in recorded.items():
            assert before[k]==r['capture'] and mods[k]==r['release']
    else:
        for k in ('Nocturne.jar','FrostLastLightDecor.jar'):assert before[k]==mods[k]
    base=p/baseline
    original=read(base/'inventory.json')
    assert read(base/'build.json')['stock'] and len(original)==11
    for d in [f,h]:
        run=read(d/'build.json')
        assert run['resume'] and not run['stock']
        for k in ('Nocturne.jar','FrostLastLightDecor.jar'):assert run['mods'][k]==mods[k]
        validate(read(d/'participation.json'),'secondclocksteam',False)
        compare(original,read(d/'inventory.json'))
    assert read(h/'participation.json')['at']==read(f/'participation.json')['at']
    assert read(h/'participation.json')['members']==read(f/'participation.json')['members']
    return dict(first=first.name,walk=walk,rejoin=home,expiredUTC=old['deadlineUTC'],openedUTC=old['openedUTC'],
        actualWaitMs=old['ageMs'],records=11,steps=steps,receipt=raw,walkCompleted=False,won=True,
        runnerLabel=label,labelMatches=(label==walk),identityVerifiedBy=['level','ledger','log','inventory','position','hp'],
        issue=line,afterRestart='W11 landing' if complete else 'walked to exit',rejoined=sha(h/'run.log'),end=read(h/'participation.json'))

if __name__=='__main__':
    a=argparse.ArgumentParser()
    a.add_argument('lab',type=P)
    a.add_argument('walk')
    a.add_argument('home')
    a.add_argument('baseline')
    a.add_argument('--out',type=P)
    args=a.parse_args()
    out=verify(args.lab,args.walk,args.home,args.baseline)
    if args.out:args.out.write_text(json.dumps(out,indent=2)+'\n','utf8')
    print(out['actualWaitMs'],out['walkCompleted'],out['won'],out['issue'],out['afterRestart'])
