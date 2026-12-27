"""Build the 0.9.16 client/server pair from the verified release and pinned upstream inputs."""
from pathlib import Path
import hashlib,json,sys,zipfile
D=Path(__file__).resolve().parent
sys.path.insert(0,str(D.parent/'40-white-forest/tools'))
from package import merge,sha
from combat_build import build,datapack
base,mods,lib,mc,out=[Path(x).resolve() for x in sys.argv[1:]]
out.mkdir(exist_ok=False)
src=D/'combat'
def js(v):return (json.dumps(v,ensure_ascii=False,indent=2)+'\n').encode()
def config(path):return path.read_text('utf8').replace('\n','\r\n').encode('utf8')
def artifact(p):return dict(file=p.name,bytes=p.stat().st_size,sha256=sha(p))
m=json.loads((base/'FrostWar-0.9.15-manifest.json').read_bytes())
for a in m['artifacts']:assert sha(base/a['file'])==a['sha256'].lower()
m.update(version='0.9.16',base='v0.9.15')
extra=json.loads((D/'combat-lock.json').read_bytes())
lock=json.loads((D.parents[1]/'docs/skills-04/selection.json').read_bytes())
assert {a['sha512'] for a in extra}=={v['sha512'] for k,v in lock['bothSides'].items() if k!='PJjgzyOy'}
for a in extra:
 p=mods/a['file']
 assert hashlib.sha512(p.read_bytes()).hexdigest()==a['sha512']
 m['mods'].append(artifact(p))
atlas='FrostNorthernAtlas.jar'
prefix='FrostWar-0.9.16-'
server=out/(prefix+'Server-Setup.zip')
guest=out/(prefix+'Guest.mrpack')
import io
with zipfile.ZipFile(base/'FrostWar-0.9.15-Server-Setup.zip')as z:
 with zipfile.ZipFile(io.BytesIO(z.read(atlas)))as orig:
  buf=io.BytesIO()
  merge(orig,buf,build(orig,mods,lib,mc))
 binary=buf.getvalue()
 h=hashlib.sha256(binary).hexdigest()
 next(a for a in m['mods'] if a['file']==atlas).update(bytes=len(binary),sha256=h)
 pins=[s if not s.endswith('  '+atlas) else h+'  '+atlas for s in z.read('SHA256SUMS.txt').decode().splitlines()]
 assert h+'  '+atlas in pins
 cfg={k:config(src/Path(k).name) for k in ['bettercombat/server.json5','tacz-common.toml','tacz-pre.toml','tacz-server.toml']}
 changes={atlas:binary,'SHA256SUMS.txt':('\n'.join(pins)+'\n').encode(),'mods.lock.json':js(json.loads(z.read('mods.lock.json'))+extra),**{'fw041/'+k:v for k,v in datapack(mods).items()},**{'config-defaults/'+k:v for k,v in cfg.items()}}
 for k in ['Start-DeepWinter.ps1','server.ps1','README.md']:
  s=z.read(k).decode('utf-8-sig').replace('runtime-fjord-market','runtime-fjord-combat').replace('39785','39786').replace('0.9.15','0.9.16')
  if k=='server.ps1':
   i=s.index("    foreach($csv")
   s=s[:i]+'''    if(!(Test-Path 'Frost1211/datapacks/fw041')){Copy-Item -Recurse -LiteralPath "$root/fw041" -Destination 'Frost1211/datapacks/fw041'}
'''+s[i:]
  if k=='README.md':s='Арсенал TaCZ готовится автоматически при запуске. Используйте новый профиль.\n\n'+s
  changes[k]=s.encode()
 merge(z,server,changes)
with zipfile.ZipFile(base/'FrostWar-0.9.15-Guest.mrpack')as z:
 meta=json.loads(z.read('modrinth.index.json'))
 meta.update(versionId='0.9.16',name='FROST WAR · Боевой арсенал',summary='Better Combat, три модели TaCZ, торговля и четыре подземелья.')
 for a in extra:
  meta['files'].append(dict(path='mods/'+a['file'],hashes={k:a[k] for k in ('sha1','sha512')},env=dict(client='required',server='required'),downloads=[a['url']],fileSize=a['size']))
 cfg['tacz-client.toml']=config(src/'tacz-client.toml')
 changes={'modrinth.index.json':js(meta),'overrides/mods/'+atlas:binary,**{'overrides/config/'+k:v for k,v in cfg.items()}}
 f='resourcepacks/FrostWar-Controls-04.1.zip'
 buf=io.BytesIO()
 with zipfile.ZipFile(buf,'w')as lang:
  for x in sorted((src/'lang').rglob('*')):
   if x.is_file():lang.writestr(zipfile.ZipInfo(x.relative_to(src/'lang').as_posix(),(2026,12,27,0,0,0)),x.read_bytes())
 changes['overrides/'+f]=buf.getvalue()
 opts=(src/'options.txt').read_text('utf8')
 changes['overrides/options.txt']=('\n'.join(s for s in opts.splitlines() if s.startswith(('key_key.tacz.','version:','lang:','resourcePacks:')))+'\n').encode()
 merge(z,guest,changes)
with zipfile.ZipFile(guest)as a,zipfile.ZipFile(server)as b:
 assert not a.testzip() and not b.testzip() and len(m['mods'])==32
 for row in pins:
  h,k=row.split('  ')
  assert hashlib.sha256(a.read('overrides/mods/'+k)).hexdigest()==h.lower()==hashlib.sha256(b.read(k)).hexdigest()
 with b.open('Frost1211.zip')as f:assert hashlib.file_digest(f,'sha256').hexdigest()==m['world']['archiveSha256'].lower()
m['artifacts']=list(map(artifact,(guest,server)))
path=out/(prefix+'manifest.json')
path.write_bytes(js(m))
(out/'SHA256SUMS.txt').write_text(''.join(f'{sha(p)}  {p.name}\n' for p in [guest,server,path]),'ascii',newline='\n')
