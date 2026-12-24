from inspect_site import *
import zipfile,hashlib
c=P('Campaign/Frost1211')
assert (c/'fjord.campaign').read_bytes()==(world/'fjord.campaign').read_bytes()
d=n.load(c/'level.dat')['Data']
for k in ('SpawnX','SpawnY','SpawnZ','BorderCenterX','BorderCenterZ','BorderSize','GameType','Difficulty'):
 assert d[k]==n.load(world/'level.dat')['Data'][k],k
assert 'file/aurora' in d['DataPacks']['Enabled']
for k in ['doMobSpawning','keepInventory','doDaylightCycle']:assert d['GameRules'][k]==n.load(world/'level.dat')['Data']['GameRules'][k]
print('spawn, border, modes + game rules unchanged')
@functools.lru_cache(maxsize=300)
def tile(i,j):
 a=chunk(c,i,j);assert a['Status']=='minecraft:full',(i,j)
 return read(a)
def lookup(x,y,z):
 return pal[tile(x//16,z//16)[y+64,z%16,x%16]]['Name'].split(':')[-1]
r=P('assets/fwnocturne')
rows=(r/'posts.txt').read_text().splitlines();assert len(rows)==168
print('post distribution',Counter(line.split()[1] for line in rows))
for line in rows:
 _,i,x,y,z=map(int,line.split())
 assert lookup(x,y,z) not in ['stone','snow_block','barrier','deepslate_bricks'],(line,lookup(x,y,z))
for line in (r/'glass.txt').read_text().splitlines():
 i,x,y,z=map(int,line.split())
 assert lookup(x,y,z)=='barrier',(i,x,y,z)
print('three mirrors OK')
for z in range(62,151):
 for x in range(22,27):
  y=140-((z-62)//11*9+min(9,(z-62)%11))
  assert lookup(X+x,y,Z+z) in ['stone_brick_stairs','spruce_planks','stone_bricks']
  assert all(lookup(X+x,y+k,Z+z)=='air' for k in (1,2,3))
for x,y,z in [(2168,141,-2783),(2168,69,-2676),(2195,141,-2832),(2195,103,-2832),(2180,65,-2832)]:
 assert lookup(x,y,z) in ['air','light'],(x,y,z,lookup(x,y,z))
 assert lookup(x,y-1,z)!='air'
print('stairs, lift and entry OK')
l=(c/'frost-outer-lucky.tsv').read_text().splitlines()
assert len(l)==2727
for a,b in zip(l,(world/'frost-outer-lucky.tsv').read_text().splitlines()):
 if a!=b:
  k,x,y,z=map(int,a.split());u,i,v,j=map(int,b.split())
  assert (k,x,z)==(u,i,j)
  assert lookup(x,y,z) in ('lucky_block','aurora_block','eclipse_block') and lookup(x,y+1,z)=='air' and lookup(x,y-1,z)!='air'
print('outer lucky sites OK')
p=(P('assets/fwlastlightdecor/placements.csv').read_text().splitlines())
assert len(p)==1766
for before,after in zip((r5/'placements.csv').read_text().splitlines(),p):
 a,b=before.split(','),after.split(',')
 assert a[:2]==b[:2] and a[3]==b[3] and a[5:]==b[5:] and abs(float(a[2])+X-float(b[2]))<.00001 and abs(float(a[4])+Z-float(b[4]))<.00001
print('1766 model anchors OK')
assert len(list(P('Campaign/mods').glob('*.jar')))==18
for u in P('Campaign/mods').glob('*.jar'):
 assert (P('Client/mods')/u.name).read_bytes()==u.read_bytes()
 if u.name not in ['FrostNorthernAtlas.jar','Nocturne.jar','FrostLastLightDecor.jar']:
  assert (world.parent/'mods'/u.name).read_bytes()==u.read_bytes()
assert not list((c/'playerdata').glob('*.dat'))
print('all 18 mods match, no QA players')
