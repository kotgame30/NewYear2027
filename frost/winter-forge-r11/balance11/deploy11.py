"""R13 balance patch. Verify the four targets, preserve a rollback set, never write to worlds."""
import os,shutil,sys,uuid,zipfile
from build import Path,lab,eye,pack,js,record,release,sha,stage,src
from deploy import fixed,lock_test
work=stage/'Balance11'
before=stage/'Scene10'
backup=work/'backup'
roam='FrostWanderers-1.0.0.jar'
old={eye:'a0fa32a7db5a568e888f682111bc988bf1a3df94060497cad46ca29bf024b56c',
     roam:'2b87052932c2fa14e2cf0f33143d859f8e0d9b042a2b619d0bbb8d1ef7dd83ed'}
sides=('client','server')
gun='dd801c6eefb9491bbe23c34f493fdf36cd0437e7d483142425e2a7890d43302d'
props='26ae5b57842ab5df35e6332adfc3fa878a92e41701a84b1538841c18682aa89a'
maps=('client/saves/Demo_World','client/saves/PointsQA1','server/Frost1211','server/SnowQA')
def targets():
    return [lab/side/'mods'/name for side in sides for name in old]
def target(p):
    fixed(p.parent,True)
    fixed(p)
    assert p.resolve()==p and p.stat().st_nlink==1 and p in targets(),p
def check(hashes,exclusive=False):
    assert __debug__ and release=='13' and work==Path('D:/NewYear2027-ForgeLab/R11/Balance11')
    assert lab==Path('E:/NewYear2027/TracksLab') and set(hashes)==set(old)
    fixed(work,True);fixed(lab,True)
    base=js(before/'baseline.json')
    assert js(before/'build.json')['sha256']==old[eye]
    for side in sides:
        expected={**base[side],**hashes}
        actual={p.name:sha(p) for p in (lab/side/'mods').glob('*.jar')}
        assert actual==expected,(side,actual.items()^expected.items())
        assert sha(lab/side/'tacz'/pack)==gun
        print(side,len(actual),'mods and gun pack verified')
    assert sha(lab/'server/server.properties')==props
    current={str(f):sha(f)for where in maps for f in (lab/where).rglob('*') if f.is_file()}
    assert len(current)==1027 and current==js(before/'worlds.json'),'World files changed'
    print(len(current),'world files and server.properties unchanged')
    for p in targets():
        target(p)
        if exclusive:lock_test(p)
def copy_verified(src,dst,digest):
    fixed(src)
    assert dst.resolve()==dst and not dst.exists()
    with src.open('rb') as f,dst.open('xb') as g:
        shutil.copyfileobj(f,g,2**20)
        g.flush()
        os.fsync(g.fileno())
    assert sha(dst)==digest
def baseline():
    check(old)
    backup.mkdir(exist_ok=True)
    fixed(backup,True)
    for k,v in old.items():
        dest=backup/k
        if not dest.exists():copy_verified(lab/'server/mods'/k,dest,v)
        assert sha(dest)==v and dest.stat().st_nlink==1
    print('Independent backups verified',backup)
def candidate():
    receipt=js(work/'build.json')
    files=receipt['files']
    assert set(files)==set(old) and receipt['base']==old
    for name,value in files.items():
        assert value!=old[name] and sha(work/name)==value and sha(backup/name)==old[name]
        with zipfile.ZipFile(work/name) as z:
            assert len(z.namelist())==len(set(z.namelist())) and z.testzip() is None
            assert not any('BalanceCheck' in k or 'BalanceProbe' in k or 'VolumeCheck' in k or 'AtlasCheck' in k for k in z.namelist())
    return files
def install(files):
    check(old,True)
    nonce=uuid.uuid4().hex
    copies={};done=[]
    try:
        for dst in targets():
            for kind,folder,expected in [('prior',backup,old),('new',work,files)]:
                tmp=dst.with_name(f'{dst.name}.{nonce}.{kind}.partial')
                copy_verified(folder/dst.name,tmp,expected[dst.name])
                copies[dst,kind]=tmp
        for dst in targets():
            target(dst)
            assert sha(dst)==old[dst.name]
            lock_test(dst)
            os.replace(copies[dst,'new'],dst)
            done.append(dst)
            assert sha(dst)==files[dst.name]
        check(files)
    except BaseException as e:
        errors=[]
        for dst in reversed(done):
            try:
                target(dst);lock_test(dst)
                assert sha(dst)==files[dst.name] and sha(copies[dst,'prior'])==old[dst.name]
                os.replace(copies[dst,'prior'],dst)
                assert sha(dst)==old[dst.name]
            except BaseException as err:errors.append((str(dst),str(err)))
        if errors:raise RuntimeError('Restore manually from '+str(backup)+str(errors)) from e
        raise
    finally:
        for tmp in copies.values():
            if tmp.is_file() and tmp.resolve()==tmp and tmp.stat().st_nlink==1:tmp.unlink()
def main(op):
    if op=='baseline':return baseline()
    assert op in ('check','install','status')
    files=candidate()
    if op=='install':install(files)
    else:check(files if op=='status' else old,op=='check')
    print(op,'OK',files)
if __name__=='__main__':main(*sys.argv[1:])
