from inspect_site import *
import math,random,shutil
out=P('Campaign/Frost1211')
if not out.exists():shutil.copytree(world,out)
A=original();N=scan();ns=names();M=N.copy()
dtop=319-np.argmax(~np.array([any(v in b for v in ['air','leaves','log','flower','vine','beehive','fern','berry','sapling','mushroom','branch','roots','tall_grass','short_grass','bluebells','foxglove','blue_rose','lucky']) or b=='snow' for b in ns])[N[::-1]],axis=0)
luck={tuple(x) for x in np.argwhere(np.isin(N,np.where(['luckygroundwork' in str(b) for b in pal])[0]).any(0))}
stone=block('stone');snow=block('snow_block');dust=block('snow',layers='1')
slate=block('deepslate_bricks');slab=block('polished_deepslate');rock=block('andesite')
wood=block('spruce_log',axis='y');plank=block('spruce_planks');fir=block('spruce_leaves',distance='1',persistent='true',waterlogged='false')
lamp=block('lantern',hanging='false',waterlogged='false');copper=block('oxidized_cut_copper')
stairs=block('stone_brick_stairs',facing='north',half='bottom',shape='straight',waterlogged='false')
brick=block('stone_bricks');cobble=block('cobbled_deepslate')
z,x=np.mgrid[-112:176,-96:256]
def rect(a,b,c,d):
 return np.hypot(np.maximum(0,np.maximum(a-x,x-c)),np.maximum(0,np.maximum(b-z,z-d)))
D=np.minimum.reduce([np.hypot(x-24,z)-33,rect(-26,-23,14,16),rect(44,-10,71,10),rect(50,-38,119,48),rect(114,-46,149,51),rect(13,20,35,62)])
und=np.minimum.reduce([rect(-56,-31,17,29),rect(10,-34,61,36),rect(50,-34,140,58)])
rng=random.Random(492)
def blend(v):
 r=np.clip(v,0,1);return r*r*(3-2*r)
wave=1.5*np.sin(x*.31+z*.11)+1.4*np.cos(z*.44-x*.26)+1.7*np.sin(z*.23)
f=blend(1-(D+wave*blend(D/10))/(29+4*np.sin(z*.19)))
target=140+np.maximum(0,wave+1.6)*blend(D/7)
h=np.maximum(np.rint(target*f+dtop*(1-f)),np.rint(dtop+(np.maximum(dtop,123)-dtop)*blend(1-und/28))).astype(int)
# A single continuous paved climb with wide landings every nine risers.
def grade(t):
 a=max(0,min(t-62,88));return 140-min(72,(a//11)*9+min(9,a%11))
gradev=np.array([grade(t) for t in range(-112,176)])[:,None]
dist=np.hypot(np.maximum(0,abs(x-24)-3),np.maximum(0,np.maximum(62-z,z-150)))
w=blend(1-dist/19)
h=np.rint(h*(1-w)+gradev*w).astype(int)
core=(D<.1);mask=(f>.001)|(und<28)|(w>.001)
# Blend the actual outer lip of each terrace into the sampled original relief.
top=319-np.argmax(~np.isin(ns[A[::-1]],['air','spruce_log','snow','spruce_leaves','light','barrier']),axis=0)
r,j=np.nonzero(core)
lip=h.copy();lip[r,j]=np.clip(top[r+16,j],130,156)
near=core.copy()
for step in range(1,20):
 sums=np.zeros_like(h);cnt=np.zeros_like(h)
 for shift in [(0,1),(0,-1),(1,0),(-1,0)]:
  sums+=np.roll(lip*near,shift,(0,1));cnt+=np.roll(near,shift,(0,1))
 ring=~near&(cnt>0)
 lip[ring]=np.rint(sums[ring]/cnt[ring]).astype(int)
 near|=ring
 adjust=(lip-140)*blend(1-step/19)+wave*min(1,step/9)*blend(1-step/19)
 take=ring&(dist>6)
 h[take]+=np.rint(adjust[take]).astype(int)
 h[take]=np.maximum(h[take],np.where(und[take]<=0,125,65))

for r,j in np.argwhere(mask):
 i,t=j-96,r-112;y=h[r,j];old=dtop[r,j];c=M[:,r,j]
 if und[r,j]<=0:
  c[116:187]=A[116:187,t+128,i+96]
 if core[r,j]:
  c[187:]=A[187:,t+128,i+96]
  if und[r,j]>0:c[64+min(old-3,105):187]=stone
  continue
 if y==old and D[r,j]>7 and dist[r,j]>7:continue
 start=min(old-2,y-2)
 if und[r,j]<=0:start=max(123,start);y=max(123,y)
 c[start+64:]=0
 c[start+64:y+63]=stone
 c[y+63]=rock if rng.random()<.3 else stone
 c[y+64]=snow
 if dist[r,j]>2 and D[r,j]>2 and rng.random()<.64:c[y+65]=dust
# Restore carved sublevels above y122 and the roof of the workshop.
sel=~np.isin(ns,['air','stone','spruce_log','snow_block','snow','spruce_leaves'])
for r,j in np.argwhere((und<=0)&~core):
 i,t=j-96,r-112
 q=A[:,t+128,i+96]
 if sel[q[187:194]].any():M[187:194,r,j]=q[187:194]
# Remove cut crowns on the forest margin, leaving intact native trees.
log=np.where(np.char.endswith(ns,'_log'))[0]
leaf=np.where(np.char.endswith(ns,'_leaves'))[0]
from collections import deque
def cleanup():
 for r,j in np.argwhere(mask & ~core):
  c=M[:,r,j];y=int(h[r,j])+65
  if y<384 and c[y]==dust and c[y-1]==0:c[y]=air
cleanup()
# Stone and copper parapets and beacons visible from the valley.
for t in range(62,151):
 y=grade(t);r=t+112
 for i in range(-3,4):
  c=M[:,r,120+i];c[y+65:]=air;c[y+60:y+64]=slate
  c[y+64]=stairs if grade(t+1)<y else (plank if t%11==6 else brick)
  if abs(i)==3:
   c[y+64:y+66]=slate;c[y+66]=slab
   if (t-62)%11==0:c[y+66:y+68]=[copper,lamp]
   elif t%5!=0:c[y+67]=dust
for t in range(151,159):
 for i in range(-2,3):
  c=M[:,112+t,120+i];c[132:]=0;c[129:132]=stone;c[132]=rng.choice([rock,brick,brick])
# Snow fir groups on the new shoulders, never planted through an existing crown.
for k in range(670):
 i=rng.randrange(-72,181);t=rng.randrange(-75,144);r,j=t+112,i+96
 if not mask[r,j] or D[r,j]<6 or dist[r,j]<5 or (r,j) in luck:continue
 y=int(h[r,j])+64
 if M[y,r,j]!=snow or M[y+2:y+19,r-3:r+4,j-3:j+4].any():continue
 ht=rng.randint(7,15)
 for v in range(ht,2,-1):
  rad=min(3,(ht-v+1)//3+int(v%3==1))
  for dz in range(-rad,rad+1):
   for dx in range(-rad,rad+1):
    if abs(dx)+abs(dz)>rad+1 or (r+dz,j+dx) in luck:continue
    c=M[:,r+dz,j+dx]
    if not c[y+v]:
     c[y+v]=fir
     if not c[y+v+1]:c[y+v+1]=dust
 M[y+1:y+ht,r,j]=wood
# Release the planters and bridge the entry rim. Old terrain had covered flowers.
ns=names()
for t in range(34,63):
 for i in range(10,39):
  c=M[:,112+t,96+i]
  if 13<=i<=35:
   for y in range(141,166):
    if ns[c[y+64]] in ('stone','snow_block','spruce_leaves','snow'):c[y+64]=air
   if i in (13,14,18,19,29,30,34,35) and not c[205]:c[205]=dust
  elif i<13 and t>40:
   alt=141+int(1.3*(13-i))+int(math.sin(t*.43))
   c[alt+64:]=0;c[204:alt+64]=rock;c[alt+64]=snow
# Naturalize abrupt cut faces with strata. No changes inside the build envelope.
for r,j in np.argwhere(mask & ~core):
 y=int(h[r,j])+64
 c=M[:,r,j]
 if c[y]!=snow or dist[r,j]<=3:continue
 edge=int(h[r-1:r+2,j-1:j+2].min())
 if y-64-edge<2:continue
 for m in range(max(187,64+edge),y):
  if c[m]==stone and rng.random()<.54:c[m]=rock if (m+int(wave[r,j]))%7<5 else cobble
# Projecting, lantern-lit landings at alternating ends of the paired flights.
for u in (1,3,5,7):
 t=62+11*u
 sign=1 if u in (1,5) else -1
 y=64+grade(t)
 for o in range(-2,1):
  for lateral in range(3,9):
   i=24+lateral*sign;c=M[:,t+112+o,96+i]
   c[y:]=air;c[y-3:y+1]=[slate,slate,wood,plank]
   if lateral==8 or o in (-2,0) and lateral>3:
    c[y+1]=slab
    if lateral==8 and o!= -1:c[y+2:y+4]=[copper,lamp]
   if lateral==8:
    for k in range(y-4,max(y-32,64),-1):
     if c[k] not in (0,dust,fir):break
     c[k]=wood
# Gate at the bottom, aligned to the first riser.
for i in [20,28]:
 for t in (151,152):
  c=M[:,t+112,96+i];c[132:]=0
  c[129:139]=[stone,stone,slate,slab,slab,copper,wood,wood,wood,copper]
for i in range(19,30):
 for t in (150,151,152,153):
  c=M[:,t+112,96+i];c[139:]=0
  c[139:142]=[plank,copper,snow]
  if i in (20,28) and t in (150,153):c[138]=block('lantern',hanging='true',waterlogged='false')
  if i==24 and t in (150,153):c[139]=block('ochre_froglight')

# Ease down the eastern shoulder before it reaches the south garden.
for r,j in np.argwhere((x>=148)&(x<169)&(z>=-24)&(z<=49)):
 i,t=j-96,r-112
 w=min(1,(169-i)/9,(t+24)/8,(49-t)/8)
 if w<=0:continue
 y=min(int(h[r,j]) if not core[r,j] else int(lip[r,j]),int(139+.29*(i-148)+.62*wave[r,j]+max(0,14-t)*.39))
 c=M[:,r,j]
 if core[r,j] and any(k not in [air,snow,stone,dust] and ns[k] not in ('spruce_log','spruce_leaves','snow','snow_block','stone') for k in c[204:]):continue
 y=round((h[r,j] if not core[r,j] else lip[r,j])*(1-w)+w*y)
 if y<119:continue
 h[r,j]=y;c[y+64:]=0;c[y+63]=rock;c[y+64]=snow
 if rng.random()<.54:c[y+65]=dust
# Prune orphaned crowns at the transition where the snowy forest was cut.
nn=names()
V=M[132:262,14:277,14:294]
leaves=np.isin(V,np.where(np.char.endswith(nn,'_leaves'))[0])
reach=np.isin(V,np.where(np.char.endswith(nn,'_log')|np.char.endswith(nn,'_wood'))[0])
for step in range(6):
 nxt=np.zeros_like(leaves)
 for axis in range(3):nxt|=np.roll(reach,1,axis)|np.roll(reach,-1,axis)
 reach|=leaves&nxt
orphans=leaves&~reach&(mask[14:277,14:294][None,:,:])
orphans[:76]&=(~core[14:277,14:294])[None,:,:]
V[orphans]=0
for y in range(1,len(V)):
 V[y][(V[y-1]==0)&np.isin(V[y],np.where(nn=='snow')[0])&mask[14:277,14:294]]=0
print('orphan leaves',orphans.sum())

# Preserve the registered tile and type of every lucky block.
index=(world/'frost-outer-lucky.tsv').read_text().splitlines();moves=[]
for ix,line in enumerate(index):
 key,a,b,d=map(int,line.split());r=d-Z+112;j=a-X+96
 if (r,j) not in luck:continue
 old=N[b+64,r,j];assert 'luckygroundwork' in str(pal[old])
 c=M[:,r,j]
 if c[b+64]==old and not c[b+65]:continue
 y=64+int(h[r,j])
 if core[r,j]:y=max(k for k in range(175,235) if c[k] not in [air,dust])
 c[y+1:]=0;c[y+1]=old
 index[ix]=f'{key}\t{a}\t{y+1-64}\t{d}'
 moves.append((key,a,b,d,y+1-64))
assert len(index)==2727
(out/'frost-outer-lucky.tsv').write_text('\n'.join(index)+'\n')
print('moved',moves)
def serialize(c):
 s=io.BytesIO();c.write(s);data=b'\x02'+zlib.compress(s.getvalue(),5);return len(data).to_bytes(4,'big')+data
def save_records(base,records):
 for (i,j),changes in records.items():
  prev=reg(world,i,j);data=bytearray(prev[:8192])
  for k in range(1024):
   off=int.from_bytes(prev[4*k:4*k+3],'big')*4096;size=prev[4*k+3]*4096
   if k not in changes and not size:continue
   b=changes.get(k,prev[off:off+size]);pages=(len(b)+4095)//4096
   data[4*k:4*k+4]=struct.pack('>I',len(data)//4096*256+pages)
   data+=b+bytes(pages*4096-len(b))
  (base/'region'/f'r.{i}.{j}.mca').write_bytes(data)
from collections import defaultdict
records=defaultdict(dict);changed=0
for i in range(-6,16):
 for t in range(-7,11):
  sl=np.s_[:,112+t*16:128+t*16,96+i*16:112+i*16]
  u,v=X//16+i,Z//16+t
  a=M[sl];b=N[sl]
  if not np.any(a!=b):continue
  changed+=np.sum(a!=b)
  c=chunk(g,u,v)
  for s in c['sections']:
   y=int(s['Y'])*16+64
   s.pop('BlockLight',None);s.pop('SkyLight',None)
   if not 0<=y<384 or np.array_equal(a[y:y+16],b[y:y+16]):continue
   vals,idx=np.unique(a[y:y+16],return_inverse=True)
   bs=n.Compound(palette=n.List[n.Compound]([pal[k] for k in vals]))
   if len(vals)>1:bs['data']=pack(idx,max(4,(len(vals)-1).bit_length()))
   s['block_states']=bs
  for k in ('Heightmaps','isLightOn'):c.pop(k,None)
  def same(p):
   coord=(int(p['y'])+64,int(p['z'])%16,int(p['x'])%16)
   return a[coord]==b[coord]
  for k in ('block_entities','block_ticks','fluid_ticks'):
   if k in c:c[k]=n.List[n.Compound]([p for p in c[k] if same(p)])
  for y,r,j in np.argwhere(np.isin(a,np.where(ns=='barrel')[0]) & (a!=b)):
   c['block_entities'].append(n.Compound(id=n.String('minecraft:barrel'),x=n.Int(u*16+j),z=n.Int(v*16+r),y=n.Int(y-64),Items=n.List[n.Compound]()))
  records[u//32,v//32][u%32+32*(v%32)]=serialize(c)
save_records(out,records)
print('blocks',changed,'chunks',sum(map(len,records.values())))
print('stair',[(t,grade(t))for t in (62,73,84,150)])
for line in (r5/'placements.csv').read_text().splitlines():
 p=line.split(',');i,t=int(float(p[2])//1),int(float(p[4])//1)
 if D[t+112,i+96]>0 and float(p[3])>=125:print('outside',p[:5])
