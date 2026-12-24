from pathlib import Path as P
import shutil,json,hashlib,zipfile,sys
R=P(sys.argv[1]);base=P(sys.argv[2]);local=P(sys.argv[3])
S=R/'Setup';D=R/'dist'
S.mkdir(exist_ok=True);D.mkdir(exist_ok=True)
def digest(p,alg='sha256'):return hashlib.file_digest(p.open('rb'),alg).hexdigest()
def js(obj):return json.dumps(obj,indent=2,ensure_ascii=False).encode()
def write(z,p,d):z.writestr(p,d,compress_type=zipfile.ZIP_DEFLATED)
with zipfile.ZipFile(next(base.glob('*Server-Setup.zip'))) as z:
 z.extractall(S)
mods=[R/'bases/FrostBases-0.6.1.jar',R/'atlas/Frost-Private-Antique-Atlas-0.9.0.jar']+[local/'Campaign/mods'/k for k in ['Nocturne.jar','FrostLastLightDecor.jar','FrostNorthernAtlas.jar']]
for p in mods:shutil.copyfile(p,S/p.name)
extra=','.join("'"+p.name+"'" for p in mods[:-1])
for k in ['server.ps1','Start-DeepWinter.ps1']:
 p=S/k;s=p.read_text(encoding='utf-8-sig').replace("'FrostLynxLab.jar')","'FrostLynxLab.jar',"+extra+")").replace("([Uri]$mod.url).Host -ne 'cdn.modrinth.com'","([Uri]$mod.url).Host -notin @('cdn.modrinth.com','edge.forgecdn.net')").replace('runtime-fjord','runtime-lastlight')
 s=s.replace('            $sites=@(','''            Copy-Item -LiteralPath "$root/r.4.-6.mca" -Destination Frost1211/region -Force
            Copy-Item -LiteralPath "$root/aurora" -Destination Frost1211/datapacks -Recurse
            $sites=@(''')
 p.write_text(s,encoding='utf-8-sig')
shutil.copytree(P(__file__).parent/'aurora',S/'aurora',dirs_exist_ok=True)
shutil.copyfile(local/'Campaign/Frost1211/region/r.4.-6.mca',S/'r.4.-6.mca')
with zipfile.ZipFile(S/'Frost1211.zip') as z:old=z.read('Frost1211/frost-outer-lucky.tsv').decode().splitlines()
new=(local/'Campaign/Frost1211/frost-outer-lucky.tsv').read_text().splitlines()
diff=[a+'\t'+b.split('\t',1)[1] for a,b in zip(old,new,strict=True) if a!=b]
assert len(diff)==19 and all(a.split()[0]==b.split()[0] for a,b in zip(old,new))
(S/'lucky-moved.tsv').write_text('\n'.join(diff)+'\n')
(S/'SHA256SUMS.txt').write_text(''.join(f'{digest(p)}  {p.name}\n' for p in sorted(S.glob('*.jar'),key=lambda p:(p.name!='LuckyGroundwork.jar',p.name))))
lock=json.loads((S/'mods.lock.json').read_bytes())
with zipfile.ZipFile(next(base.glob('*.mrpack'))) as z,zipfile.ZipFile(D/'FrostWar-0.9.12-Guest.mrpack','w') as out:
 idx=json.loads(z.read('modrinth.index.json'))
 idx.update(versionId='0.9.12',name='FROST WAR 0.9.12',summary='Three dungeons, field atlas and FrostBases')
 for i,(slug,ver,url,sha) in enumerate([('antique-atlas','8.0.1','https://edge.forgecdn.net/files/6849/155/Antique%20Atlas-1.21.1-8.0.1-NeoForge.jar','b5b406b7b48fbdd68e66160a24145fc399f21e39f9f391120bb172e8180e45fc'),('unionlib','12.0.18','https://cdn.modrinth.com/data/EkkPwdCY/versions/apj1lnco/UnionLib-1.21.1-12.0.18-NeoForge-all.jar','c17d45e053844b1a5f6fa847f2658c0476a0770d476d3ffd3808ed877f8b6a96')]):
  p=R/f'{i}.jar';assert digest(p)==sha
  name=slug+'-'+ver+'.jar';h={a:digest(p,a) for a in ('sha1','sha512')}
  lock.append(dict(slug=slug,version=ver,url=url,file=name,size=p.stat().st_size,**h))
  idx['files'].append(dict(path='mods/'+name,hashes=h,env={'client':'required','server':'required'},downloads=[url],fileSize=p.stat().st_size))
 for k in z.namelist():
  if k!='modrinth.index.json' and not k.endswith('FrostNorthernAtlas.jar'):write(out,k,z.read(k))
 write(out,'modrinth.index.json',js(idx))
 for p in mods:write(out,'overrides/mods/'+p.name,p.read_bytes())
 write(out,'overrides/resourcepacks/BlueWatch-Pixel.zip',(local/'Client/resourcepacks/BlueWatch-Pixel.zip').read_bytes())
(S/'mods.lock.json').write_bytes(js(lock))
(S/'README.md').write_bytes((P(__file__).parent/'README.md').read_bytes())
with zipfile.ZipFile(D/'FrostWar-0.9.12-Server-Setup.zip','w',zipfile.ZIP_DEFLATED,compresslevel=2) as z:
 for p in S.rglob('*'):
  if p.is_file() and not p.relative_to(S).parts[0].startswith('runtime'):z.write(p,p.relative_to(S),compress_type=zipfile.ZIP_STORED if p.suffix in ('.zip','.jar','.mca') else zipfile.ZIP_DEFLATED)
for p in D.glob('*.*'):
 if p.suffix in ('.zip','.mrpack'):assert not zipfile.ZipFile(p).testzip()
print('ready')