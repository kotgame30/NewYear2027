"""Reset a disposable QA world only. No user profiles or live sessions as destinations."""
from build import RT,HERE,disposable,PORT
from snapshot import snapshot
import shutil,socket,json,sys
from pathlib import Path
def restore(src,target):
    if not __debug__:raise SystemExit('Run Python without -O')
    folder=HERE.parents[3]/'runs'
    src=src.resolve(strict=True);target=target.resolve()
    if target==folder/'server/Frost1211':
        disposable()
        with socket.socket() as test:test.bind(('127.0.0.1',PORT))
    else:
        assert target in {folder/'gallery/saves/Grove_World',folder/'gallery/saves/Demo_World'}
        assert (folder/'gallery/gallery.qa').is_file()
    assert src!=target and src.name=='Frost1211'
    assert json.loads(json.dumps(snapshot(src)))==json.loads((HERE.parent/'initial.json').read_bytes())
    # Keep regions already identical. Do not copy session locks or user profiles.
    personal={'playerdata','stats','advancements'}
    for p in target.rglob('*'):
        if p.is_file():
            f=src/p.relative_to(target)
            assert p.resolve().is_relative_to(target)
            if not f.exists() or p.name=='session.lock' or set(p.relative_to(target).parts)&personal:p.unlink()
    for f in src.rglob('*'):
        if f.is_file() and f.name!='session.lock' and not set(f.relative_to(src).parts)&personal:
            p=target/f.relative_to(src)
            assert p.resolve().is_relative_to(target)
            if p.exists() and p.stat().st_size==f.stat().st_size and p.stat().st_mtime_ns==f.stat().st_mtime_ns:continue
            p.parent.mkdir(parents=True,exist_ok=True)
            shutil.copy2(f,p)
    print('W11 fixture restored')
if __name__=='__main__':
    restore(Path(sys.argv[1]) if len(sys.argv)>1 else RT.parent/'fixture/Frost1211',RT/'Frost1211')
