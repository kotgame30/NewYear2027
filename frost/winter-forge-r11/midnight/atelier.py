"""Compile decor from the current local dungeon meshes, in metres relative to the spawn."""
import math,io,struct,zipfile,sys,json,tempfile
from collections import Counter,defaultdict
from pathlib import Path
import numpy as np
here = Path(__file__).resolve().parent
sys.path.insert(0,str(here.parent/'tools'))
from build import compile_java,package
import snowreader,stagereader
jar='FrostMidnight-1.0.0.jar'
def load(path,key,archive,base):
 with zipfile.ZipFile(path/archive) as z:
  f=io.BytesIO(z.read('assets/'+base+'.bin'))
 def read(fmt):return struct.unpack('>'+fmt,f.read(struct.calcsize('>'+fmt)))
 def i():return read('I')[0]
 def string():return f.read(read('H')[0]).decode()
 def floats(n):return np.frombuffer(f.read(4*n),'>f4').astype(np.float32)
 assert i()==0x4e544831
 result={}
 for _ in range(i()):
  name=string();n=i();parts=[]
  for _ in range(n):
   s=string();parts.append(floats(i()*24).reshape(-1,24))
  rest=floats(12*n).reshape(n,3,4)
  for _ in range(i()):
   s=string();f.seek(i()*n*48,1)
  box=np.array(read('6f'))
  for a,m in zip(parts,rest):
   a[:,:3]=a[:,:3]@m[:,:3].T
   p=a[:,4:].reshape(-1,4,5)[:,:,:3]
   p[:]=p@m[:,:3].T+m[:,3]
  q=np.concatenate(parts)
  if key=='O':
   tex='patina' if name.startswith('d03_') else 'north' if name.startswith(('lean_','green_')) or name in ('workshop_lamp','oven_lamp','chandelier','nightpost','sconce','dome_lantern') else 'winter'
  else:tex=base.split('/')[1]
  result[key+'.'+name]=(base.split('/')[0]+':textures/'+tex+'.png',q)
 return result
def models(path):
 r=load(path,'N','FrostNorth.jar','fwnorth/north')
 r.update(load(path,'D','FrostNorth.jar','fwnorth/distant'))
 r.update(load(path,'O','FrostLastLightDecor.jar','fwlastlightdecor/north'))
 for module,archive,prefix in [(snowreader,'Snowroot.jar','W'),(stagereader,'FrostTheatre.jar','T')]:
  r.update({prefix+'.'+k[:5 if prefix=='T' else len(k)]:v for k,v in module.read(path/archive).items()})
 return r
def rot(yaw):
 c,s=math.cos(math.radians(yaw)),math.sin(math.radians(yaw))
 return np.array([[c,0,-s],[0,1,0],[s,0,c]])
class Decor:
 def __init__(self,path):
  self.models=models(path)
  self.parts=defaultdict(list)
  self.used=Counter()
  self.locations=[]
 def add(self,texture,q,phase=-1,color=0xffffff):
  assert np.isfinite(q).all()
  a=np.zeros((len(q),25),np.float32)
  a[:,:4]=q[:,:4];a[:,5:]=q[:,4:]
  a.view(np.uint32)[:,4]=color|0xff000000
  p=q[:,4:].reshape(-1,5)[:,:3]
  x,y,z=p.mean(0)
  sector=0 if phase>=0 or max(abs(x),abs(z+6))<11 else (1 if x<0 else 2)+(2 if z<-10 else 0)
  self.parts[texture,phase,sector].append(a)
 def prop(self,key,x,y,z,yaw=0,s=1,glow=False):
  tex,q=self.models[key]
  m=rot(yaw)@np.diag(np.broadcast_to(s,(3,)))
  a=q.copy()
  p=a[:,4:].reshape(-1,4,5)[:,:,:3]
  p[:]=p@m.T+(x,y,z)
  a[:,:3]=a[:,:3]@np.linalg.inv(m)
  a[:,:3]/=np.maximum(.00001,np.linalg.norm(a[:,:3],axis=1)[:,None])
  if glow:a[:,3]=1
  self.add(tex,a)
  self.used[key]+=1;self.locations.append([key,x,y,z,yaw,s])
 def stick(self,A,B,r,color,glow=False,phase=-1):
  a,b=np.array(A),np.array(B)
  d=b-a;d=d/np.linalg.norm(d)
  t=np.cross(d,[1,0,0] if abs(d[0])<.9 else [0,0,1])
  t=t/np.linalg.norm(t);v=np.cross(d,t)
  u,w=r*t,r*v
  ring=[u+w,-u+w,-u-w,u-w]
  def face(points,normal):
   q=[*normal,float(glow)]
   for p,uv in zip(points,[(.2,.2),(.8,.2),(.8,.8),(.2,.8)]):q.extend((*p,*uv))
   return q
  faces=[face([a+p for p in ring[::-1]],-d),face([b+p for p in ring],d)]
  for i,N in enumerate((v,-t,-v,t)):
   p,q=ring[i],ring[(i+1)%4]
   faces.append(face((a+p,a+q,b+q,b+p),N))
  self.add('minecraft:textures/block/white_concrete.png',np.array(faces),phase,color)
 def chain(self,A,B,sag,n,step=0):
  a,b=np.array(A),np.array(B);start=a
  for i in range(1,n+1):
   t=i/n;end=a+(b-a)*t-[0,4*sag*t*(1-t),0]
   self.stick(start,end,.029,0xae6a27)
   if i<n:
    r=.09 if i%3 else .135
    self.stick(end,end-[0,.084,0],.035,0xab772e)
    self.stick(end-[0,.072,0],end-[0,.072+2*r,0],r,[0xffed99,0xffad43,0xfff0cf][i%3],True,(i+step)%4)
   start=end
 def export(self,fn):
  buf=io.BytesIO();buf.write(struct.pack('>II',0x53515731,len(self.parts)))
  total=0
  for (tex,phase,zone),parts in sorted(self.parts.items()):
   q=np.concatenate(parts)
   points=q[:,5:].reshape(-1,5)[:,:3]
   buf.write(struct.pack('>H',len(tex))+tex.encode())
   buf.write(struct.pack('>i6fI',phase,*points.min(0),*points.max(0),len(q)))
   buf.write(q.byteswap().tobytes());total+=len(q)
  print(len(self.used),'models',sum(self.used.values()),'props',total,'quads',len(self.parts),'groups')
  (fn.parent/'inventory.json').write_text(json.dumps(dict(models=self.used,locations=self.locations),ensure_ascii=False))
  fn.write_bytes(buf.getvalue())
def build(mods,output,cp):
 import details
 output.mkdir(exist_ok=True)
 d=Decor(mods);details.place(d)
 file=output/'plaza.bin';d.export(file)
 meta=b'modLoader="javafml"\nloaderVersion="[4,)"\nlicense="All rights reserved"\n[[mods]]\nmodId="frostmidnight"\nversion="1.0.0"\ndisplayName="FROST WAR | Midnight Square"\ndescription="Winter square, R13.2. Client scenery."\n'
 with tempfile.TemporaryDirectory(dir=output)as td:
  classes=compile_java([here/'Midnight.java'],Path(td)/'c',cp)
  package(output/jar,{**classes,'META-INF/neoforge.mods.toml':meta,'assets/frostmidnight/plaza.bin':file.read_bytes()})
 print(jar,(output/jar).stat().st_size)
