"""Frost1211 workshop delta for one closed, matching world. Standard Python 3.10+."""
from pathlib import Path
from contextlib import contextmanager, ExitStack
from datetime import datetime
import hashlib, json, os, struct, sys, tempfile, uuid, zipfile, zlib, shutil

def check(ok,why):
    if not ok:raise RuntimeError(str(why))
def digest(b):return hashlib.sha256(b).hexdigest()
def safe(path):
    check(path.resolve(strict=True)==path and not path.is_symlink() and not getattr(path,'is_junction',lambda:False)(),path)
    return path
def location(b,k):
    i=k*4
    at=int.from_bytes(b[i:i+3],'big')*4096;size=b[i+3]*4096
    if not size and not at:return b''
    check(size>0 and at>=8192 and at+size<=len(b),'Invalid region header')
    return b[at:at+size]
def unpack(b,k):
    data=location(b,k)
    check(len(data)>5 and data[4]==2,'Requires local zlib chunk')
    size=int.from_bytes(data[:4],'big')
    check(2<size<=len(data)-4,'Invalid length')
    return zlib.decompress(data[5:4+size])
def replace(b,k,data):
    check(len(b)%4096==0,'Unaligned region')
    out=bytearray(b)
    body=struct.pack('>IB',len(data)+1,2)+data
    count=(len(body)+4095)//4096
    check(0<count<256,'External chunks unsupported')
    start=int.from_bytes(b[k*4:k*4+3],'big')if count<=b[4*k+3]else len(b)//4096
    out[4*k:4*k+4]=start.to_bytes(3,'big')+bytes([count])
    out[start*4096:(start+count)*4096]=body.ljust(count*4096,b'\0')
    check(unpack(out,k)==zlib.decompress(data),'Payload mismatch')
    check(all(location(b,j)==location(out,j) for j in range(1024) if j!=k),'Adjacent chunk changed')
    check(b[4096:8192]==out[4096:8192],'Timestamp table')
    return bytes(out)
@contextmanager
def locked(world):
    safe(world);safe(world/'region')
    check(safe(world/'fjord.campaign').read_text().strip()=='fjord-v1','Wrong campaign')
    check(digest(safe(world/'lucky-sites.tsv').read_bytes())=='eb83292d28018afc2e4cd38f23e3addcf725c5618fc087a86b92b4ba2c1aa216','Wrong map layout')
    # A clean, never-opened server copy has no session.lock yet. Acquire the
    # standard world lock there too. Windows removes our temporary file at close.
    lock=world/'session.lock'
    if os.path.lexists(lock):
        stream=safe(lock).open('r+b')
    else:
        stream=open(lock,'x+b',opener=lambda name,flags:os.open(name,flags|getattr(os,'O_TEMPORARY',0),0o600))
    with stream as fp:
        if os.name=='nt':
            import msvcrt
            msvcrt.locking(fp.fileno(),msvcrt.LK_NBLCK,1)
        else:
            import fcntl
            fcntl.lockf(fp.fileno(),fcntl.LOCK_EX|fcntl.LOCK_NB)
        yield
def plan(world,package):
    result={};seen=set();existing=0
    with zipfile.ZipFile(package)as z:
        places=json.loads(z.read('places.json'))
        check(len(places)==12 and z.testzip() is None,'Damaged patch')
        for p in places:
            x,y,t=p['center'];name=f'r.{x//512}.{t//512}.mca'
            check(name==p['region'] and name not in seen,'Unexpected region')
            seen.add(name)
            f=safe(world/'region'/name)
            check(f.is_file()and f.stat().st_nlink==1,f)
            b=f.read_bytes();k=x//16%32+32*(t//16%32)
            actual=digest(unpack(b,k))
            if actual==p['new']:
                existing+=1
                continue
            check(actual in (p['old'],p.get('previous')),f'{f}: site {p["id"]} changed or already explored, refusing to overwrite')
            data=z.read(str(p['id'])+'.z')
            check(digest(zlib.decompress(data))==p['new'],'Bad payload')
            result[f]=(digest(b),replace(b,k,data))
    check(existing in (0,12),'Incomplete earlier installation, check backups')
    return result
def commit(changes,folder,interrupt=0):
    # Backup first and stage every replacement before the first rename.
    folder.mkdir(parents=True,exist_ok=False)
    check(folder==folder.resolve(),folder)
    manifest=[];done=[]
    with ExitStack()as stack:
        stages={}
        for i,(path,(old,data))in enumerate(changes.items()):
            safe(path)
            check(digest(path.read_bytes())==old,'Region changed')
            backup=folder/(str(i)+'-'+path.name)
            shutil.copy2(path,backup)
            check(digest(backup.read_bytes())==old,'Bad backup')
            if path.parent not in stages:
                stages[path.parent]=Path(stack.enter_context(tempfile.TemporaryDirectory(prefix='.hearth-',dir=path.parent)))
            dest=stages[path.parent]/path.name
            with dest.open('xb')as fp:
                fp.write(data);fp.flush();os.fsync(fp.fileno())
            check(dest.read_bytes()==data,'Staging failed')
            manifest.append(dict(path=str(path),copy=backup.name,before=old,after=digest(data)))
        (folder/'manifest.json').write_text(json.dumps(manifest,indent=2,ensure_ascii=False),'utf8')
        try:
            for a in manifest:
                f=Path(a['path'])
                check(digest(f.read_bytes())==a['before'],f)
                os.replace(stages[f.parent]/f.name,f)
                done.append(a)
                check(digest(f.read_bytes())==a['after'],f)
                if len(done)==interrupt:raise InterruptedError('Test only')
            (folder/'verified.txt').write_text(str(len(done)),'utf8')
        except BaseException:
            for a in reversed(done):
                f=Path(a['path']);tmp=stages[f.parent]/f.name
                check(digest(f.read_bytes())==a['after'],f)
                shutil.copy2(folder/a['copy'],tmp)
                check(digest(tmp.read_bytes())==a['before'],tmp)
                os.replace(tmp,f)
            raise
def execute(worlds,package,root,write=False,interrupt=0):
    with ExitStack()as stack:
        changes={}
        for w in worlds:
            stack.enter_context(locked(w))
            updates=plan(w,package)
            print(w, len(updates),'regions pending')
            changes.update(updates)
        if changes and write:
            folder=root/(datetime.now().strftime('%Y%m%d-%H%M%S')+'-'+uuid.uuid4().hex[:8])
            commit(changes,folder,interrupt)
            for w in worlds:check(not plan(w,package),'Post-install check')
            print('Verified, backups at',folder)
            return folder
if __name__=='__main__':
    check(len(sys.argv)==3 and sys.argv[1]in ('check','install'),'apply.py check|install PATH_TO_FROST1211')
    w=Path(sys.argv[2]).absolute()
    execute([w],Path(__file__).with_name('places.zip'),w.parent/'HearthBackups',sys.argv[1]=='install')
