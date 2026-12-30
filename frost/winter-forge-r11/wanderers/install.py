"""Add one new jar to the two audited R13 mod directories. Never replace an existing file.
Usage: python -B wanderers/install.py check | install | status
Uses the external pre-change manifests in WAND_WORK, no world writes, no automatic launches.
"""
from pack import *
from deploy import lock_test
import uuid
from datetime import datetime,timezone

names=('client','server')
old_eye='ae8f97de23c386f4c8bfc93cd5d13f511f6c6d51882998d5b0a0efadfb25c8e3'
guns='dd801c6eefb9491bbe23c34f493fdf36cd0437e7d483142425e2a7890d43302d'
props='26ae5b57842ab5df35e6332adfc3fa878a92e41701a84b1538841c18682aa89a'
def audit(path):
    stamp=js(home/(jar+'.json'))
    assert stamp['file']==jar and stamp['sha256']==sha(path) and stamp['eye']==old_eye
    for name,value in stamp['inputs'].items():assert sha(here/name)==value,name
    with zipfile.ZipFile(path) as z:
        assert len(z.namelist())==len(set(z.namelist()))==stamp['entries'] and z.testzip() is None
        for key,b in assets(False).items():
            assert z.read(key)==b
        for name in z.namelist():
            assert name.startswith(('META-INF/','pack.mcmeta','assets/frostwanderers/','data/','fw/wander/'))
            assert not any(b in name for b in ['EncounterQA','Proof','FrameWriter','Film','Stage','Wild','RoadClient','Gallery','Test'])
            if name.endswith('.class') and '/client/' not in name:
                assert b'net/minecraft/client/' not in z.read(name),name
        for key in [*kinds,'arrow','round','sword']:
            assert z.read('assets/frostwanderers/rig/'+key+'.bin').startswith(b'FWM1')
            assert z.read('assets/frostwanderers/textures/entity/'+key+'.png')[1:4]==b'PNG'
    return stamp['sha256']
def unchanged():
    reference=js(work/'maps.json')
    locations=['client/saves/Demo_World','client/saves/PointsQA1','server/Frost1211','server/SnowQA']
    listing={str(p):sha(p)for folder in locations for p in (lab/folder).rglob('*') if p.is_file()}
    assert listing==reference and len(reference)==1027,"Maps changed since initial audit"
    assert sha(lab/'server/server.properties')==props
    print(len(listing),'world files and server.properties unchanged')
    return len(listing)
def verify(want,exclusive=False):
    key=audit(home/jar)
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
                f.write((home/jar).read_bytes());f.flush();os.fsync(f.fileno())
            assert sha(tmp)==digest
        for tmp,dst in stages:
            # On Windows rename fails if the destination has appeared in between.
            os.rename(tmp,dst);placed.append(dst)
            if interrupt:raise InterruptedError("rehearsal")
            assert sha(dst)==digest
        if directory==lab:verify(True)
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
def refresh():
    # A revision of our own addition only, pinned to the preceding successful
    # installation receipt and a verified local copy of that exact archive.
    old=js(work/'added.json')
    before=old['sha256']
    previous=work/'history'/before/jar
    assert sha(previous)==before
    digest=audit(home/jar)
    assert digest!=before
    base=js(work/'initial.json')
    dirs=[lab/n/'mods' for n in names]
    assert lab.resolve()==Path('E:/NewYear2027/TracksLab')and old['added']==[str(d/jar)for d in dirs]
    for side,mods in zip(names,dirs):
        assert {k.name:sha(k)for k in mods.glob('*.jar')}=={**base[side],jar:before}
        assert sha(lab/side/'tacz/frostwar_winterforge.zip')==guns
        live=mods/jar
        assert live.resolve(strict=True)==live and live.stat().st_nlink==1
        lock_test(live);lock_test(mods/eye)
    unchanged()
    label=uuid.uuid4().hex
    scratch=[];replaced=[]
    track=work/'history'/before/'installed.json'
    if not track.exists():record(track,old)
    assert js(track)==old
    try:
        for folder in dirs:
            tmp=folder/(jar+'.'+label+'.partial')
            with tmp.open('xb')as f:
                scratch.append(tmp);f.write((home/jar).read_bytes());f.flush();os.fsync(f.fileno())
            assert sha(tmp)==digest
        for tmp in scratch:
            live=tmp.parent/jar
            assert sha(live)==before
            lock_test(live);os.replace(tmp,live);replaced.append(live)
        assert verify(True)==digest
        new={**old,'sha256':digest,'previous_jar':before,'updated':datetime.now(timezone.utc).isoformat()}
        record(work/('added-'+label+'.json'),new)
        os.replace(work/('added-'+label+'.json'),work/'added.json')
    except BaseException:
        for dest in reversed(replaced):
            assert sha(dest)==digest
            tmp=dest.parent/(jar+'.'+label+'.restore')
            with tmp.open('xb')as f:f.write(previous.read_bytes());f.flush();os.fsync(f.fileno())
            assert sha(tmp)==before
            os.replace(tmp,dest)
        raise
    finally:
        for tmp in scratch:
            if tmp.is_file()and tmp.resolve()==tmp and tmp.stat().st_nlink==1:tmp.unlink()
    print('Revised only this installation',before,'=>',digest)
def launch(mode='check'):
    if mode=='refresh':return refresh()
    assert mode in ('check','install','status')
    digest=verify(mode=='status',mode=='install')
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
