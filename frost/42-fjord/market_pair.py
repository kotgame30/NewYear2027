"""Upgrade a verified 0.9.14 pair without importing any test saves."""
import hashlib,json,sys,zipfile
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'40-white-forest/tools'))
from package import merge,sha
base,build,out=map(Path,sys.argv[1:])
old='FrostBases-0.6.1.jar'
new='FrostBases-0.9.0.jar'
market='FrostMarket.jar'
mods={k:build/k for k in (new,market)}
prefix='FrostWar-0.9.15-'
out.mkdir(exist_ok=False)
def artifact(p):return dict(file=p.name,bytes=p.stat().st_size,sha256=sha(p))
m=json.loads((base/'FrostWar-0.9.14-manifest.json').read_bytes())
assert m['version']=='0.9.14'
m.update(version='0.9.15',base='v0.9.14')
m['mods']=[a for a in m['mods'] if a['file']!=old]+[artifact(p) for p in mods.values()]
assert len(m['mods'])==28
for a in m['artifacts']:
 p=base/a['file'];assert sha(p)==a['sha256'].lower()
guest=out/(prefix+'Guest.mrpack')
server=out/(prefix+'Server-Setup.zip')
def drop(z,k):z.filelist.remove(z.NameToInfo.pop(k))
with zipfile.ZipFile(base/'FrostWar-0.9.14-Guest.mrpack')as z:
 drop(z,'overrides/mods/'+old)
 meta=json.loads(z.read('modrinth.index.json'))
 meta.update(versionId='0.9.15',name='FROST WAR · Инженерия и торговля',summary='Четыре подземелья, FrostBases 0.9.0 и торговая площадь.')
 merge(z,guest,{'modrinth.index.json':json.dumps(meta,ensure_ascii=False,indent=2).encode(),**{'overrides/mods/'+k:v for k,v in mods.items()}})
with zipfile.ZipFile(base/'FrostWar-0.9.14-Server-Setup.zip')as z:
 drop(z,old)
 pins=[s for s in z.read('SHA256SUMS.txt').decode().splitlines() if s and not s.endswith('  '+old)]
 pins.extend(sha(v)+'  '+k for k,v in mods.items())
 changes={**mods,'SHA256SUMS.txt':('\n'.join(pins)+'\n').encode()}
 for k in ('server.ps1','Start-DeepWinter.ps1','README.md'):
  s=z.read(k).decode('utf-8-sig').replace('runtime-fjord-four','runtime-fjord-market').replace('39781','39785')
  if k.endswith('ps1'):
   assert s.count(old)==1
   s=s.replace(old,new+"','"+market)
   if k=='server.ps1':
    assert s.count("'-Dfrost.fjord=true'")==1
    s=s.replace("'-Dfrost.fjord=true'","'-Dfrost.fjord=true' '-Dfrost.market.place=true'")
  else:
   s=s.replace('0.9.14','0.9.15').replace('FROST WAR · Белый лес','FROST WAR · Инженерия и торговля')
   s+='\nFrostBases 0.9.0 и FrostMarket 0.1.0 включены в обе поставки. Доска рядом со спавном. Для новой установки не переносите старую версию FrostBases или каталог модов предыдущего сервера.\n'
  changes[k]=s.encode()
 merge(z,server,changes)
with zipfile.ZipFile(guest)as a,zipfile.ZipFile(server)as b:
 assert not a.testzip() and not b.testzip()
 assert len(pins)==18 and old not in b.namelist() and 'overrides/mods/'+old not in a.namelist()
 for row in pins:
  h,k=row.split('  ')
  assert hashlib.sha256(a.read('overrides/mods/'+k)).hexdigest()==h.lower()==hashlib.sha256(b.read(k)).hexdigest()
 with b.open('Frost1211.zip') as f:assert hashlib.file_digest(f,'sha256').hexdigest()==m['world']['archiveSha256'].lower()
m['artifacts']=list(map(artifact,(guest,server)))
path=out/(prefix+'manifest.json')
path.write_text(json.dumps(m,indent=2,ensure_ascii=False)+'\n','utf8',newline='\n')
(out/'SHA256SUMS.txt').write_text(''.join(f'{sha(p)}  {p.name}\n' for p in [guest,server,path]),'ascii',newline='\n')
