"""R13 additive deployment. Stage 7 must already be present on both sides."""
from legend import *
from deploy import lock_test
import uuid
from datetime import datetime,timezone

names=('client','server')
old_eye='ae8f97de23c386f4c8bfc93cd5d13f511f6c6d51882998d5b0a0efadfb25c8e3'
guns='dd801c6eefb9491bbe23c34f493fdf36cd0437e7d483142425e2a7890d43302d'
props='26ae5b57842ab5df35e6332adfc3fa878a92e41701a84b1538841c18682aa89a'
def current():
    return {side:{k.name:sha(k) for k in (lab/side/'mods').glob('*.jar')} for side in names}

locations=['client/saves/Demo_World','client/saves/PointsQA1','server/Frost1211','server/SnowQA']
def maps():
    return {str(p):sha(p)for folder in locations for p in (lab/folder).rglob('*')if p.is_file()}

def baseline():
    assert not (work/'initial.json').exists()
    previous=stage/'Wanderers7'
    old=js(previous/'initial.json')
    actor=js(previous/'added.json')['sha256']
    for side in names:old[side]['FrostWanderers-1.0.0.jar']=actor
    actual=current()
    assert old==actual
    before=maps()
    assert before==js(previous/'maps.json')
    record(work/'initial.json',actual)
    record(work/'maps.json',before)
    print('Stage 7 confirmed, baseline saved')
def unchanged():
    reference=js(work/'maps.json')
    locations=['client/saves/Demo_World','client/saves/PointsQA1','server/Frost1211','server/SnowQA']
    listing={str(p):sha(p)for folder in locations for p in (lab/folder).rglob('*') if p.is_file()}
    assert listing==reference and len(reference)==1027,"Maps changed since initial audit"
    assert sha(lab/'server/server.properties')==props
    print(len(listing),'world files and server.properties unchanged')
    return len(listing)
def check(want,exclusive=False):
    key=verify()
    assert os.name=='nt' and lab.resolve()==Path('E:/NewYear2027/TracksLab')
    baseline=js(work/'initial.json')
    for side in names:
        mods=lab/side/'mods'
        assert mods.resolve(strict=True)==mods
        actual={p.name:sha(p) for p in mods.glob('*.jar')}
        expected=baseline[side].copy()
        assert jar not in expected and expected[eye]==old_eye
        if want:expected[jar]=key
        assert actual==expected,(side,actual.items()^expected.items())
        assert sha(lab/side/'tacz/frostwar_winterforge.zip')==guns
        if exclusive:lock_test(mods/eye)
        print(side,len(actual),'mods verified')
    return key
def put(directory,digest,interrupt=False):
    assert os.name=='nt'
    receipt=str(uuid.uuid4())
    stages=[];placed=[]
    try:
        for side in names:
            mods=directory/side/'mods'
            dst=mods/jar
            tmp=mods/(jar+'.'+receipt+'.partial')
            assert dst.resolve()==dst and tmp.resolve()==tmp and not dst.exists()
            with tmp.open('xb') as f:
                stages.append((tmp,dst))
                f.write(artifact.read_bytes());f.flush();os.fsync(f.fileno())
            assert sha(tmp)==digest
        for tmp,dst in stages:
            # On Windows rename fails if the destination has appeared in between.
            os.rename(tmp,dst);placed.append(dst)
            if interrupt:raise InterruptedError("rehearsal")
            assert sha(dst)==digest
        if directory==lab:check(True)
    except BaseException:
        for dst in reversed(placed):
            if dst.resolve()==dst and dst.stat().st_nlink==1 and sha(dst)==digest:dst.unlink()
        raise
    finally:
        for tmp,dst in stages:
            if tmp.is_file() and tmp.resolve()==tmp and tmp.stat().st_nlink==1:tmp.unlink()
    return dict(timestamp=datetime.now(timezone.utc).isoformat(),sha256=digest,added=[str(k)for k in placed],changed=[],removed=[])
def rehearse(digest):
    with tempfile.TemporaryDirectory(dir=work,prefix='exercise-')as d:
        folder=Path(d)
        for side in names:(folder/side/'mods').mkdir(parents=True)
        try:put(folder,digest,True)
        except InterruptedError:pass
        else:raise AssertionError
        assert not any(p.is_file()for p in folder.rglob('*'))
        put(folder,digest)
        assert all(sha(folder/s/'mods'/jar)==digest for s in names)
    print("Transaction and interrupted transaction OK")
def launch(mode='check'):
    if mode=='baseline':return baseline()
    assert mode in ('check','install','status')
    digest=check(mode=='status',mode=='install')
    n=unchanged()
    print('release',digest)
    if mode=='status':return
    rehearse(digest)
    if mode=='install':
        receipt=work/'added.json'
        assert not receipt.exists()
        result=put(lab,digest)
        record(receipt,{**result,'worldFiles':n,'previous':'initial.json','properties':props})
        print('Only added:',result['added'])
if __name__=='__main__':launch(*sys.argv[1:])
