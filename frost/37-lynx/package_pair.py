"""Produce a private local W11 copy. No publishing or launcher interaction."""
from pathlib import Path
import tempfile,sys,re
sys.path.insert(0,str(Path(__file__).resolve().parent/'qa'))
from common import *
from verify import digest
DELIVERY=RUN/'delivery'
STAGE=RUN/'stage'
NAMES=('BlueTrace.jar','FrostNorth.jar','FrostLynxLab.jar','FrostLynx.jar')
PREFIX='FrostWar-Lynx-W11'
SETUP=PREFIX+'-Server-Setup.zip'
GUEST=PREFIX+'-Guest.mrpack'
OVERLAY=PREFIX+'-Overlay.zip'
PINNED_GUEST='a672485480643817640b2fc0141e48fed0537aefbb2ea643e0ae594a6bba4652'
PINNED_SETUP='55f7b86d3cd6bf687ad8ccb7a9d719cd8513603d38304c33163b32cf488f979e'
def sha(p):
    with p.open('rb') as f:return hashlib.file_digest(f,'sha256').hexdigest()
def pairs(data):
    return {f:h for h,f in (s.split(None,1) for s in data.decode('utf-8-sig').splitlines() if s.strip())}
def sums(names):return ''.join(h+'  '+n+'\n' for n,h in names.items()).encode('utf8')
def zipinfo(n,method=zipfile.ZIP_STORED):
    z=zipfile.ZipInfo(n,(2026,12,26,0,0,0));z.compress_type=method
    return z
def prepare(units,src,dst,guest):
    with zipfile.ZipFile(src) as z,zipfile.ZipFile(dst,'w') as bundle:
        assert not len(z.namelist())-len(set(z.namelist()))
        changes={('overrides/mods/' if guest else '')+k:b for k,b in units.items()}
        for k in changes:
            assert digest(z.read(k))==sha(BASE/'mods'/P(k).name),('not the W11 pair',k)
        if guest:
            manifest=json.loads(z.read('modrinth.index.json'))
            manifest.update(name='FROST WAR · Рысь — Дальний огонь',versionId='0.9.13-W11-lynx-local',
                            summary='Локальная сборка W11 для проверки Синего дозора.')
            changes['modrinth.index.json']=(json.dumps(manifest,ensure_ascii=False,indent=2)+'\n').encode()
        else:
            name='SHA256SUMS.txt'
            pins=pairs(z.read(name))
            assert next(iter(pins))=='LuckyGroundwork.jar' and all(k in pins for k in units)
            assert all(digest(z.read(k))==h.lower() for k,h in pins.items())
            pins.update({k:digest(b) for k,b in units.items()})
            changes[name]=sums(pins)
            for k in ('Start-DeepWinter.ps1','server.ps1','README.md'):
                data=z.read(k)
                assert b'39487' in data and b'runtime-return' in data
                changes[k]=data.replace(b'39487',b'59311').replace(b'runtime-return',b'runtime-lynx')
            changes['README.md']=('# Рысь · Дальний огонь\n\nЛокальная ревизия W11. Распакуйте в пустую папку. Используйте клиент '+GUEST+' и адрес 127.0.0.1:59311. Включите BlueWatch-Pixel. Вход в заставу на 3856 124 −64. В штатное прохождение не входят тестовые боты.\n\n').encode()+changes['README.md']
        assert set(changes)<=set(z.namelist())
        for info in z.infolist():
            k=info.filename
            assert not P(k).is_absolute() and '..' not in P(k).parts
            dstinfo=zipinfo(k,info.compress_type)
            if k in changes:bundle.writestr(dstinfo,changes[k])
            else:
                with z.open(info) as r,bundle.open(dstinfo,'w') as w:shutil.copyfileobj(r,w,1024*1024)
    with zipfile.ZipFile(src) as z,zipfile.ZipFile(dst) as bundle:
        assert bundle.namelist()==z.namelist()
        for k in bundle.namelist():
            with bundle.open(k) as r:
                check=hashlib.file_digest(r,'sha256').hexdigest()
            if k in changes:assert digest(changes[k])==check
            else:
                with z.open(k) as r:assert hashlib.file_digest(r,'sha256').hexdigest()==check,k
        if not guest:
            with bundle.open('Frost1211.zip') as f:assert hashlib.file_digest(f,'sha256').hexdigest()==bundle.read('world.sha256').decode('utf-8-sig').strip().lower()
        print('VERIFIED',dst.name,len(bundle.namelist())-len(changes),'original entries, changed',sorted(changes))
def run():
    if sys.flags.optimize:raise RuntimeError('use Python without -O')
    stage=pairs((STAGE/'SHA256SUMS.txt').read_bytes())
    units={n:(STAGE/n).read_bytes() for n in NAMES}
    assert {k:digest(b) for k,b in units.items()}==stage
    inbound=FW/'pairFinal'
    client=inbound/'FrostWar-0.9.13-W11-Guest.mrpack'
    server=inbound/'FrostWar-0.9.13-W11-Server-Setup.zip'
    assert sha(client)==PINNED_GUEST and sha(server)==PINNED_SETUP
    with tempfile.TemporaryDirectory(dir=RUN) as w:
        tmp=P(w)
        prepare(units,client,tmp/GUEST,True)
        prepare(units,server,tmp/SETUP,False)
        with zipfile.ZipFile(tmp/OVERLAY,'w') as z:
            for n,b in units.items():z.writestr(zipinfo('mods/'+n),b)
            z.writestr(zipinfo('SHA256SUMS.txt'),sums({'mods/'+n:h for n,h in stage.items()}))
        with zipfile.ZipFile(tmp/OVERLAY)as z:assert z.testzip() is None
        files=(GUEST,SETUP,OVERLAY)
        (tmp/'SHA256SUMS.txt').write_bytes(sums({k:sha(tmp/k) for k in files}))
        if not DELIVERY.exists():init(DELIVERY)
        assert not DELIVERY.is_symlink() and (DELIVERY/'.lys-owned').is_file() and DELIVERY.resolve().parent==RUN.resolve()
        for n in (*files,'SHA256SUMS.txt'):(tmp/n).replace(DELIVERY/n)
        print('LOCAL ONLY',DELIVERY)
if __name__=='__main__':run()
