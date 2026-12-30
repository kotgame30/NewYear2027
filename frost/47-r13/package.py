"""Build from frozen R13 campaign template, never from a played save."""
from pathlib import Path
import json,zipfile,hashlib,sys,gzip
here=Path(__file__).resolve().parent
t,main,out=map(Path,sys.argv[1:])
out.mkdir(exist_ok=True)
def digest(f,h='sha256'):
 with f.open('rb') as stream:return hashlib.file_digest(stream,h).hexdigest()
pins=json.loads((main/'manifest.json').read_text())
def checked(side,name):
 f=t/side/name
 assert digest(f)==pins[side][str(Path(side)/name)],f
 return f
with zipfile.ZipFile(next((t/'Winter/dist').glob('*.mrpack'))) as old:
 index=json.loads(old.read('modrinth.index.json'))
 configs=[x for x in old.namelist() if '/config/' in x]
index.update(name='FROST WAR R13 Main',versionId='0.9.17',summary='Northern Atlas, Winter Forge and four dungeons')
downloads={x['path']:x for x in index['files']}
inventory={}
for side,num in [('client',60),('server',43)]:
 inv=inventory[side]={}
 for f in (t/side/'mods').glob('*.jar'):
  name='mods/'+f.name
  inv[name]=digest(checked(side,name))
  if name in downloads:assert digest(f,'sha512')==downloads[name]['hashes']['sha512']
 assert len(inv)==num
 assert all(name in inv for name,x in downloads.items() if x['env'][side]=='required')
assert inventory['server'].items()<=inventory['client'].items()
assert set(inventory['client'])-set(downloads)-set(inventory['server'])=={'mods/FrostInventory-1.0.0.jar'}
client=out/'FrostWar-0.9.17-Guest.mrpack'
server=out/'FrostWar-0.9.17-Server-Setup.zip'
with zipfile.ZipFile(client,'w',8,compresslevel=2) as c,zipfile.ZipFile(server,'w',8,compresslevel=2) as s:
 c.writestr('modrinth.index.json',json.dumps(index))
 s.writestr('mods.lock.json',json.dumps([dict(path=n,url=x['downloads'][0],sha512=x['hashes']['sha512']) for n,x in downloads.items() if n in inventory['server']],indent=2))
 for n in sorted(set(inventory['client'])-set(downloads)):
  shared=n in inventory['server']
  c.write(t/'client'/n,('overrides/' if shared else 'client-overrides/')+n)
  if shared:s.write(t/'server'/n,n)
 for x in configs:
  prefix,n=x.split('/',1)
  if prefix!='server-overrides':c.write(checked('client',n),x)
  if prefix!='client-overrides':s.write(checked('server',n),n)
 for n in ['hooks.csv','north.csv','mobspots.csv','tacz/frostwar_winterforge.zip']:
  assert digest(checked('client',n))==digest(checked('server',n))
  c.write(t/'client'/n,'overrides/'+n)
  s.write(t/'server'/n,n)
 for n in ['resourcepacks/BlueWatch-Pixel.zip','resourcepacks/FrostWar-Controls-04.1.zip','options.txt']:
  f=main/'client'/n
  if n=='options.txt':
   opts=((t/'client'/n).read_text().replace('soundCategory_master:0.0','soundCategory_master:0.5').replace(chr(10),chr(13)+chr(10)).encode())
   assert hashlib.sha256(opts).hexdigest()==pins['client'][str(Path('client')/n)]
   c.writestr('client-overrides/'+n,opts)
  else:
   assert digest(f)==pins['client'][str(Path('client')/n)]
   c.write(f,'client-overrides/'+n)
 s.write(here/'Start.ps1','Start.ps1')
 s.writestr('Start-Server.cmd','@echo off\r\ncd /d "%~dp0"\r\npwsh -NoProfile -File Start.ps1\r\npause\r\n')
 s.writestr('server.properties','server-ip=127.0.0.1\nserver-port=25565\nonline-mode=true\nlevel-name=Frost1211\nspawn-protection=0\nview-distance=8\nsimulation-distance=6\nmotd=FROST WAR R13 Main\n')
 for f in sorted((t/'server/Frost1211').rglob('*')):
  if not f.is_file() or f.name=='level.dat_old':continue
  n=f.relative_to(t/'server').as_posix()
  assert not set(f.parts)&{'playerdata','stats','advancements','session.lock'}
  if f.name=='level.dat':assert b'\x0a\x00\x06Player' not in gzip.decompress(f.read_bytes())
  s.write(checked('server',n),n)
for pack in [client,server]:
 with zipfile.ZipFile(pack) as z:assert not z.testzip() and len(z.namelist())==len(set(z.namelist()))
manifest=out/'FrostWar-0.9.17-manifest.json'
manifest.write_text(json.dumps(inventory,indent=2,sort_keys=True))
(out/'SHA256SUMS.txt').write_text(''.join(digest(x)+'  '+x.name+'\n' for x in [client,server,manifest]))
