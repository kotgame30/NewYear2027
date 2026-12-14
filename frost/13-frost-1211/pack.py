"""Build local distributions from an unplayed, stopped 1.21.1 fixture. No dependency JARs."""
from pathlib import Path
import hashlib, json, sys, zipfile

root = Path(__file__).resolve().parent
world = Path(sys.argv[1]).resolve()
out = Path(sys.argv[2]).resolve()
out.mkdir(parents=True, exist_ok=True)
jar = root / 'LuckyGroundwork.jar'
digest = lambda data: hashlib.sha256(data).hexdigest().upper()
if digest(jar.read_bytes()) != (root / 'SHA256SUMS.txt').read_text().split()[0]:
    raise SystemExit('Mod digest mismatch')
if world.name != 'Frost1211' or not (world / 'level.dat').is_file():
    raise SystemExit('Wrong world')
manifest = (world / 'lucky-sites.tsv').read_text().splitlines()
if len(manifest) != 289 or len(set(manifest)) != 289:
    raise SystemExit('Incomplete map')
files = []
for f in sorted(world.rglob('*')):
    if not f.is_file() or f.name in ('session.lock','level.dat_old'):
        continue
    rel = f.relative_to(world)
    if rel.as_posix() == 'serverconfig/readme.txt':
        continue
    if f.is_symlink() or f.suffix not in ('.dat','.mca','.tsv') or any(
        part in ('playerdata','players','stats','advancements','logs','serverconfig','datapacks') for part in rel.parts
    ) or f.name.startswith(('lucky-integrated','luckygroundwork_atlases')):
        raise SystemExit('Unexpected or played world file: '+str(rel))
    files.append(f)

def add(z, name, data):
    z.writestr(zipfile.ZipInfo(name, date_time=(2000,1,1,0,0,0)),data,compress_type=zipfile.ZIP_DEFLATED)

from io import BytesIO
buf = BytesIO()
with zipfile.ZipFile(buf, 'w') as archive:
    for f in files:
        add(archive,'Frost1211/'+f.relative_to(world).as_posix(),f.read_bytes())
bundle = out/'FrostWar-0.8.2-Server-1.21.1.zip'
with zipfile.ZipFile(bundle,'w') as archive:
    for name in ['README.md','LuckyGroundwork.jar','SHA256SUMS.txt','Start-Frost.cmd','server.ps1']:
        data = (root/name).read_bytes()
        if name.endswith(('cmd','ps1')):
            data = data.replace(b'\r\n',b'\n').replace(b'\n',b'\r\n')
        add(archive,name,data)
    add(archive,'Frost1211.zip',buf.getvalue())
    add(archive,'world.sha256',digest(buf.getvalue())+'\n')
index = {'formatVersion':1,'game':'minecraft','versionId':'0.8.2','name':'FROST WAR 1.21.1',
         'files':[], 'dependencies':{'minecraft':'1.21.1','neoforge':'21.1.268'}}
profile = out/'FrostWar-0.8.2-Guest-1.21.1.mrpack'
with zipfile.ZipFile(profile,'w') as archive:
    add(archive,'modrinth.index.json',json.dumps(index,indent=2))
    add(archive,'overrides/mods/LuckyGroundwork.jar',jar.read_bytes())
for file in [profile,bundle]:
    with zipfile.ZipFile(file) as check:
        if check.testzip() is not None:
            raise SystemExit('Broken ZIP')
    print(digest(file.read_bytes()),file.name)
