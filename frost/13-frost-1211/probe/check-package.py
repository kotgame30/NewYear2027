"""Verify the shipped map against actual saved block palettes. Requires nbtlib 2.0.4."""
import nbtlib,zipfile,zlib,io,collections,pathlib,json,hashlib,sys
out=pathlib.Path(sys.argv[1])
with zipfile.ZipFile(out/'FrostWar-0.8.2-Server-1.21.1.zip') as archive:
 buf=archive.read("Frost1211.zip")
 assert hashlib.sha256(buf).hexdigest()==archive.read("world.sha256").decode().strip().lower()
 jar=archive.read('LuckyGroundwork.jar')
 assert hashlib.sha256(jar).hexdigest()==archive.read("SHA256SUMS.txt").decode().split()[0].lower()
world=zipfile.ZipFile(io.BytesIO(buf))
assert all('luckygroundwork_atlases' not in name for name in world.namelist())
with zipfile.ZipFile(out/'FrostWar-0.8.2-Guest-1.21.1.mrpack') as m:
 assert jar==m.read('overrides/mods/LuckyGroundwork.jar')==(out/'FrostWar-0.8.2-NeoForge-1.21.1.jar').read_bytes()
 print(json.loads(m.read('modrinth.index.json'))['dependencies'])
with zipfile.ZipFile(io.BytesIO(jar)) as j:
 recipe=json.loads(j.read('data/luckygroundwork/recipe/field_atlas.json'))
 assert recipe['result']=={'id':'luckygroundwork:field_atlas','count':1}
 assert json.loads(j.read('data/luckygroundwork/advancement/recipes/misc/field_atlas.json'))['rewards']['recipes']==['luckygroundwork:field_atlas']
 assert sorted(item['item'] for item in recipe['ingredients'])==['minecraft:book','minecraft:ink_sac','minecraft:paper']
 assert j.read('assets/luckygroundwork/textures/item/field_atlas.png').startswith(b'\x89PNG')
 for name in ['AtlasScreen','AtlasPaper','AtlasItem','AtlasNetwork','AtlasLibrary']:
  assert 'groundwork/'+name+'.class' in j.namelist()
 for t in ['lucky_block','aurora_block','eclipse_block']:
  model=json.loads(j.read('assets/luckygroundwork/blockstates/'+t+'.json'))['variants']['']['model'].split(':')[1]
  path=json.loads(j.read('assets/luckygroundwork/models/'+model+'.json'))['textures']['all'].split(':')[1]
  assert j.read('assets/luckygroundwork/textures/'+path+'.png').startswith(b'\x89PNG')
def chunk(b,x,z):
 i=(x%32+32*(z%32))*4
 start=int.from_bytes(b[i:i+3],'big')*4096
 size=int.from_bytes(b[start:start+4],'big')
 assert b[start+4]==2
 return nbtlib.File.parse(io.BytesIO(zlib.decompress(b[start+5:start+4+size])))
import gzip
data=nbtlib.File.parse(io.BytesIO(gzip.decompress(world.read('Frost1211/level.dat'))))['Data']
print(data['Version']['Name'],[int(data['Spawn'+k]) for k in 'XYZ'],int(data['BorderSize']))
assert data['Version']['Name']=='1.21.1' and int(data['BorderSize'])==1700
assert all(p not in name.split('/') for name in world.namelist() for p in ('playerdata','logs','stats','advancements','lucky-integrated.nbt'))
groups=collections.defaultdict(list)
for row in world.read('Frost1211/lucky-sites.tsv').decode().splitlines()[1:]:
 x,y,z,tier,biome,a,d,w=row.split('\t')
 groups[int(x)//512,int(z)//512].append((int(x),int(y),int(z),tier,int(d)))
tiers=collections.Counter()
districts=collections.Counter()
used=set()
for (rx,rz),rows in groups.items():
 region=world.read(f'Frost1211/region/r.{rx}.{rz}.mca')
 for x,y,z,t,d in rows:
  assert (x,y,z) not in used
  used.add((x,y,z))
  c=chunk(region,x//16,z//16)
  s=next(s for s in c['sections'] if s['Y']==y//16)['block_states']
  p=s['palette']
  bits=max(4,(len(p)-1).bit_length())
  index=(y%16)*256+(z%16)*16+x%16
  word,slot=divmod(index,64//bits)
  name=str(p[(int(s['data'][word])>>(slot*bits))&((1<<bits)-1)]['Name'])
  assert name=='luckygroundwork:'+dict(NORMAL='lucky_block',FAVORABLE='aurora_block',VOLATILE='eclipse_block')[t],(t,name)
  tiers[name]+=1;districts[d]+=1
print(tiers,districts);assert len(used)==288 and len(districts)==8 and min(districts.values())==36
print('PASS clean zip, guest/server JAR and actual region blocks')
