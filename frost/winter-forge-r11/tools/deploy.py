"""Install the audited private release on the TracksLab pair. Does not launch the game.
Usage with the correct WINTER_RELEASE:
    python -B tools/deploy.py check
    python -B tools/deploy.py rehearse
    python -B tools/deploy.py install
    python -B tools/deploy.py status
    python -B tools/deploy.py restore YYYYMMDDThhmmssZ-xxxxxxxx
The versioned shop and all other jars are read-only guard conditions. No save access.
"""
from build import *
from verify import guard,audit,matrix
import uuid,ctypes
from datetime import datetime,timezone

names=('client','server')
paths=('mods/'+eye,'tacz/'+pack)
shop='config/frostmarket/shops.json'
history=root/'RelicLab/winter-forge/backups'
pair=os.environ.get('WINTER_PAIR','RebindNet'+release)
batch=os.environ.get('WINTER_MATRIX','Rebind'+release)
# Additional allowed starting point for the already installed R13 grip update.
# The separate manual archive remains applicable directly to the pinned R13 base.
solstice={paths[0]:'8dffd088bfa2d0e0a4fee07869e96f576c4dc11ea66856b1fd76f89631108031',
          paths[1]:'dd801c6eefb9491bbe23c34f493fdf36cd0437e7d483142425e2a7890d43302d'}
# Installed WinterForge builds with the updated bow. Only the JAR changes on these profiles.
nock={paths[0]:{'11':'48357e81655e210fe28956fabeee72b7ec2f90d0110fd1b05a16d761c1367916',
                '13':'950f00982d7216bc10a9605fad3f271ea11b9a6d95caae473ab13b79d8edd868'}.get(release),
      paths[1]:solstice[paths[1]]}
volumes={paths[0]:{'11':'a0d35a59076e9493fbb598224e3e68f743eaaf7e9eb8461a97ec1e4ed011c2b6',
                   '13':'15ec90710e72254042c776f6d9af2504aec3652994670898c874695d2ce4a7f1'}.get(release),
         paths[1]:nock[paths[1]]}
shelves={paths[0]:{'11':'97b5bc5dc9eb9b8d6d03c9a90fcc58ed8c457b81601a0e19bdfb459dc159ffef',
                   '13':'641c38f70ceaf26f9cd796c0eadcf2b97fbefdf38d4b81b09bf3d4294ae19a7b'}.get(release),
         paths[1]:volumes[paths[1]]}
# Workshop stages only changed the map. Their installed JAR is the Bindings edition.
bindings={paths[0]:{'11':'c2498a40190d7682cec1bfba3b1ed0db68be9ffe885984f8573e2a2a004c4b3f',
                    '13':'c7d52c775f8d314cefcb98f178754c8baeb72404a25a3fc90d511a6b06f98637'}.get(release),
          paths[1]:shelves[paths[1]]}
def previous(snap):
    if bindings[paths[0]] and all(snap[s].get(k)==v for s in names for k,v in bindings.items()):
        return bindings
    if shelves[paths[0]] and all(snap[s].get(k)==v for s in names for k,v in shelves.items()):
        return shelves
    if volumes[paths[0]] and all(snap[s].get(k)==v for s in names for k,v in volumes.items()):
        return volumes
    if nock[paths[0]] and all(snap[s].get(k)==v for s in names for k,v in nock.items()):
        return nock
    original={paths[0]:cfg['baseline'][eye],paths[1]:cfg.get('priorPack')}
    if release=='13' and all(snap[s].get(k)==v for s in names for k,v in solstice.items()):
        return solstice
    return original
def stamp():return datetime.now(timezone.utc).strftime('%Y%m%dT%H%M%SZ-')+uuid.uuid4().hex[:8]
def fixed(p,folder=False):
    guard(p.resolve()==p and (p.is_dir() if folder else p.is_file()) and not p.is_symlink() and not p.is_junction(),'Unsafe path '+str(p))
def put(p,d):
    with p.open('xb')as f:
        f.write((json.dumps(d,ensure_ascii=False,indent=2,sort_keys=True)+'\n').encode())
        f.flush();os.fsync(f.fileno())
def present(p):
    if not os.path.lexists(p):return None
    fixed(p)
    return sha(p)
def lock_test(path):
    if os.name!='nt':return
    from ctypes import wintypes as w
    kernel=ctypes.WinDLL('kernel32',use_last_error=True)
    create=kernel.CreateFileW
    create.argtypes=(w.LPCWSTR,w.DWORD,w.DWORD,w.LPVOID,w.DWORD,w.DWORD,w.HANDLE)
    create.restype=w.HANDLE
    close=kernel.CloseHandle
    close.argtypes=(w.HANDLE,);close.restype=w.BOOL
    handle=create(str(path),0x80000000 | 0x40000000,0,None,3,0x80,None)
    if handle==ctypes.c_void_p(-1).value:raise OSError(ctypes.get_last_error(),'Jar is in use or read-only: '+str(path))
    close(handle)
def check_paths(home,backups):
    if home==lab:
        guard(os.name=='nt' and root==Path('E:/NewYear2027')and lab==root/'TracksLab','Use official Windows workspace')
        guard(backups==history and backups.resolve()==history,'Wrong history')
        guard(base==stage/('base'+suffix)and out==stage/('build'+suffix),'Refusing custom source path')
    else:
        guard(home.parent.parent==stage/'deploy-check' and home.parent.name.startswith('case-')and backups==home.parent/'backups','Not a disposable directory')
    fixed(home,True)
    if backups.exists():fixed(backups,True)
    for s in names:
        for folder in ('mods','tacz'):fixed(home/s/folder,True)
def ready(home):
    for s in names:
        for k in set(paths)|{'mods/'+k for k in cfg['baseline']}:
            p=home/s/k
            if os.path.lexists(p):
                fixed(p);lock_test(p)
def scan(home,ignore=()):
    snap={}
    for s in names:
        side=home/s
        for d in (side,side/'mods',side/'tacz'):fixed(d,True)
        files=list((side/'mods').glob('*.jar'))+[side/shop]
        for p in (side/'tacz').iterdir():
            fixed(p,p.is_dir())
            if p==side/paths[1]or p in ignore:continue
            if p.is_file():files.append(p)
            else:
                guard(p.name=='tacz_default_gun','Unreviewed TaCZ pack '+str(p))
                # Fingerprint the unmodified gun assets as well, so they cannot silently drift.
                files.extend(x for x in p.rglob('*')if x.is_file())
        snap[s]={p.relative_to(side).as_posix():present(p)for p in sorted(files)}
        snap[s][paths[1]]=present(side/paths[1])
    return snap
def overview(snap):
    return {s:dict(mods=sum(k.startswith('mods/')for k in values),eye=values.get(paths[0]),gunpack=values.get(paths[1]),shop=values.get(shop))for s,values in snap.items()}
def book_tests(meta):
    label=os.environ.get('WINTER_BOOKS','RebindRead'+release)
    guard(re.fullmatch(r'[A-Za-z0-9_-]+',label),'Book test name')
    d=stage/'tests'/label
    info=js(d/'input.json')
    guard(info['assets']==meta['installed'] and info['mods'][eye]==info['assets'][eye] and info['mode']=='Volumes',label)
    guard('TOTAL pass=547 fail=0' in (d/'summary.txt').read_text('utf8') and
          'All dimensions are saved' in (d/'console.txt').read_text('utf8','replace'),label)
    legacy=os.environ.get('WINTER_BOOK_SAVE','RebindWorld'+release)
    guard(re.fullmatch(r'[A-Za-z0-9_-]+',legacy),'Save test name')
    d=stage/'tests'/legacy
    info=js(d/'input.json')
    guard(info['assets']==meta['installed'] and info['mods'][eye]==info['assets'][eye] and info['mode']=='LegacyVolumes',legacy)
    guard('TOTAL pass=85 fail=0' in (d/'summary.txt').read_text('utf8') and
          'All dimensions are saved' in (d/'console.txt').read_text('utf8','replace'),legacy)
    binding=os.environ.get('WINTER_CRAFT','RebindCraft'+release)
    guard(re.fullmatch(r'[A-Za-z0-9_-]+',binding),'Crafting test name')
    d=stage/'tests'/binding
    info=js(d/'input.json')
    guard(info['assets']==meta['installed'] and info['mods'][eye]==info['assets'][eye] and info['mode']=='Binding',binding)
    guard('TOTAL pass=401 fail=0' in (d/'summary.txt').read_text('utf8') and
          'All dimensions are saved' in (d/'console.txt').read_text('utf8','replace'),binding)
    return label,legacy,binding

def tested(meta):
    book_tests(meta)
    guard(re.fullmatch(r'[A-Za-z0-9_-]+',pair) and re.fullmatch(r'[A-Za-z0-9_-]+',batch),'Evidence name')
    guard(js(out/'verified.json')==meta,'Run verify.py')
    total=matrix(batch)
    d=stage/'tests'/pair
    guard('TOTAL pass=168 fail=0'in(d/'summary.txt').read_text('utf8'),'PvP evidence')
    guard('All dimensions are saved' in (d/'server.log').read_text('utf8','replace'),'PvP server shutdown')
    baseline={}
    for s,p in [('client','player'),('server','server'),('client','witness')]:
        info=js(d/p/'input.json')
        guard(info['assets']==meta['installed']and info['mods'][eye]==info['assets'][eye] and info['mode']=='duel',p)
        if s in baseline:guard(baseline[s]==info['mods'],'Players used different builds')
        baseline[s]=info['mods']
    print('Release R'+release, batch,total,pair,168)
    return baseline
def validate(packages,meta,after=False,verified=None):
    guard(meta['base']==cfg['baseline'],'Version mismatch in the build manifest')
    before=previous(packages)
    for s in names:
        d=packages[s];mods={k[5:]:v for k,v in d.items()if k.startswith('mods/')}
        want=dict(meta['base'])
        want[eye]=meta['installed'][eye] if after else before[paths[0]]
        for k,v in want.items():guard(mods.get(k)==v,('Version mismatch',s,k,mods.get(k)))
        if verified:
            expected={**verified[s],eye:want[eye]}
            guard(mods==expected,('Different runtime',s,[k for k in mods.keys()|expected.keys() if mods.get(k)!=expected.get(k)]))
        guard(d[paths[1]]==(meta['installed'][pack]if after else before[paths[1]]),('TaCZ pack conflict',s))
        guard(d[shop]==sha(base/shop),('Unexpected shop version',s))
def checked_copy(source,target,digest):
    fixed(source)
    guard(not os.path.lexists(target)and target.resolve()==target,target)
    with source.open('rb') as f,target.open('xb')as w:
        shutil.copyfileobj(f,w,1024*1024);w.flush();os.fsync(w.fileno())
    shutil.copystat(source,target)
    guard(present(target)==digest,('Copy mismatch',target))
def temporary(source,target,digest):
    scratch=target.parent/('.winter-'+uuid.uuid4().hex+'.tmp')
    try:
        checked_copy(source,scratch,digest)
        return scratch
    except BaseException:
        scratch.unlink(missing_ok=True)
        raise
def update(home,backups,before,after,source,mode,interrupt=None):
    check_paths(home,backups)
    guard(mode in ('install','restore')and(home!=lab or interrupt is None),mode)
    changes=[(s,k)for s in names for k in paths if before[s][k]!=after[s][k]]
    guard(changes,'Nothing changed')
    guard(all({k for k in before[s].keys()|after[s].keys() if before[s].get(k)!=after[s].get(k)}<=set(paths)for s in names),'Other files would change')
    ready(home)
    backup=backups/stamp()
    backup.mkdir(parents=True,exist_ok=False);fixed(backup,True)
    for s,k in changes:
        dest=backup/s/k;dest.parent.mkdir(parents=True,exist_ok=True)
        if before[s][k] is not None:checked_copy(home/s/k,dest,before[s][k])
    receipt=dict(mode=mode,id=backup.name,home=str(home),version=release,before=before,after=after,changed=changes)
    put(backup/'manifest.json',receipt)
    prepared={};done=[]
    try:
        for s,k in changes:
            if after[s][k]is not None:prepared[s,k]=temporary(source[s,k],home/s/k,after[s][k])
        guard(scan(home,prepared.values())==before,'External change during staging')
        ready(home)
        for s,k in changes:
            dest=home/s/k
            guard(present(dest)==before[s][k],('External change',dest))
            if before[s][k]is not None:lock_test(dest)
            if after[s][k]is None:
                # Restore retains even the added pack outside of the live tacz directory.
                guard(k==paths[1],k);os.rename(dest,backup/s/'retired.zip')
            elif before[s][k]is None:os.rename(prepared[s,k],dest)
            else:os.replace(prepared[s,k],dest)
            done.append((s,k))
            if interrupt==len(done):raise InterruptedError('Injected failure')
            guard(present(dest)==after[s][k],('Write mismatch',dest))
        final=scan(home)
        guard(final==after,'Unexpected post-install content')
        put(backup/'complete.json',dict(manifest=sha(backup/'manifest.json'),verified=overview(final)))
    except BaseException as ex:
        issues=[]
        for s,k in reversed(done):
            dest=home/s/k
            try:
                guard(present(dest)==after[s][k],('Changed during rollback',dest))
                if before[s][k]is None:os.rename(dest,backup/s/'cancelled.zip')
                else:
                    retry=temporary(backup/s/k,dest,before[s][k])
                    try:os.replace(retry,dest)
                    finally:retry.unlink(missing_ok=True)
                guard(present(dest)==before[s][k],dest)
            except BaseException as err:issues.append(str(err))
        put(backup/'aborted.json',dict(reason=str(ex),restored=len(done)-len(issues),issues=issues))
        if issues:raise RuntimeError((str(backup),issues))from ex
        raise
    finally:
        for p in prepared.values():p.unlink(missing_ok=True)
    print(mode,backup,len(done),'verified changes')
    return backup
def install(home,backups,meta,preflight=False,interrupt=None):
    check_paths(home,backups)
    reviewed=tested(meta) if home==lab else None
    snap=scan(home)
    validate(snap,meta,verified=reviewed)
    source={(s,k):out/Path(k).name for s in names for k in paths}
    target=copy.deepcopy(snap)
    for s,k in source:target[s][k]=meta['installed'][Path(k).name]
    validate(target,meta,True,reviewed)
    ready(home)
    if preflight:
        print('Ready',overview(snap));return
    return update(home,backups,snap,target,source,'install',interrupt)
def restore(home,backups,id):
    check_paths(home,backups)
    guard(re.fullmatch(r'\d{8}T\d{6}Z-[a-f0-9]{8}',id),id)
    archive=backups/id;fixed(archive,True)
    receipt=js(archive/'manifest.json')
    guard(receipt['id']==id and receipt['mode']=='install'and receipt['home']==str(home) and receipt['version']==release,'Incompatible backup')
    complete=(archive/'complete.json').exists()
    if complete:guard(js(archive/'complete.json')['manifest']==sha(archive/'manifest.json'),'Damaged receipt')
    before,after=receipt['before'],receipt['after']
    snap=scan(home);target=copy.deepcopy(snap);baseline=previous(before)
    source={(s,k):archive/s/k for s in names for k in paths}
    for s,k in source:
        v=before[s][k]
        guard(v==baseline[k],'Unknown original')
        if v!=after[s][k]:guard(present(source[s,k])==v,'Backup was changed')
        guard(snap[s][k]==after[s][k]or(not complete and snap[s][k]==v),('Refusing to overwrite newer version',s,k))
        for name,expected in cfg['baseline'].items():
            if name!=eye:guard(snap[s].get('mods/'+name)==expected,('Newer dependency',name))
        guard(snap[s][shop]==before[s][shop],'Changed shop version')
        target[s][k]=v
    return update(home,backups,snap,target,source,'restore')
def rehearse(meta):
    top=stage/'deploy-check';top.mkdir(exist_ok=True)
    fixed(top,True)
    with tempfile.TemporaryDirectory(dir=top,prefix='case-')as tmp:
        d=Path(tmp);guard(d.resolve().parent==top and d.name.startswith('case-'),d)
        home=d/'TracksLab';backups=d/'backups'
        for s in names:
            folder=home/s
            for k in ['mods/'+k for k in cfg['baseline']]+[shop]+([paths[1]] if cfg.get('priorPack') else []):
                dest=folder/k;dest.parent.mkdir(exist_ok=True,parents=True)
                shutil.copyfile(base/k.removeprefix('mods/'),dest)
            (folder/'tacz/tacz_default_gun').mkdir(parents=True)
            (folder/'tacz/tacz_default_gun/sentinel.json').write_bytes(b'{}')
            (folder/'mods/untouched.jar').write_bytes(b'SENTINEL')
            (folder/'untouched').write_bytes(b'keep')
        original=scan(home)
        def unchanged():
            guard(scan(home)==original and all((home/s/'untouched').read_bytes()==b'keep' for s in names),'Rehearsal data changed')
        false=copy.deepcopy(meta);false['base'][eye]='0'*64
        try:install(home,backups,false,True)
        except RuntimeError as err:guard('Version mismatch'in str(err),err)
        else:raise AssertionError('Changed base accepted')
        with (home/'client'/paths[0]).open('rb') as guard_file:
            try:ready(home)
            except OSError:pass
            else:raise AssertionError('Open jar accepted')
        unchanged()
        try:install(home,backups,meta,interrupt=3)
        except InterruptedError:pass
        else:raise AssertionError('Expected test interruption')
        unchanged()
        saved=install(home,backups,meta)
        validate(scan(home),meta,True)
        gun=home/'server'/paths[1];old=gun.read_bytes()
        gun.write_bytes(old+b'changed')
        try:restore(home,backups,saved.name)
        except RuntimeError as ex:guard('Refusing to overwrite'in str(ex),ex)
        else:raise AssertionError('Newer file accepted')
        gun.write_bytes(old)
        restore(home,backups,saved.name)
        unchanged()
        cases=[('solstice',solstice)] if release=='13' else []
        if nock[paths[0]]:cases.append(('nock',nock))
        if volumes[paths[0]]:cases.append(('volumes',volumes))
        if shelves[paths[0]]:cases.append(('shelves',shelves))
        if bindings[paths[0]]:cases.append(('Rebind6',bindings))
        for baseline,expected in cases:
            stable=stage/baseline/('build'+suffix)
            for s in names:
                for k,v in expected.items():
                    srcfile=stable/Path(k).name
                    guard(sha(srcfile)==v,srcfile)
                    shutil.copyfile(srcfile,home/s/k)
            original=scan(home)
            try:install(home,backups,meta,interrupt=1)
            except InterruptedError:pass
            else:raise AssertionError('Expected test interruption')
            unchanged()
            prior=install(home,backups,meta)
            guard(js(prior/'manifest.json')['changed']==[[s,paths[0]]for s in names],'Unexpected pack replacement')
            restore(home,backups,prior.name)
            unchanged()
        print('PASS wrong version, in-use jar, interrupted transfer, rollback, install, foreign update, recovery, previous build')
def main():
    mode=sys.argv[1]if len(sys.argv)>1 else 'check'
    if mode=='restore':return restore(lab,history,sys.argv[2])
    meta=audit()
    if mode=='rehearse':return rehearse(meta)
    if mode=='status':
        check_paths(lab,history)
        actual=scan(lab)
        validate(actual,meta,True,tested(meta));print('Installed',overview(actual));return
    guard(mode in ('check','install'),mode)
    return install(lab,history,meta,mode=='check')
if __name__=='__main__':main()
