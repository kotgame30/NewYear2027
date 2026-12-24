from geo import *
from collections import Counter
import json
pal=[];rev={}
def token(b):
 s=str(b['Name'])+str(b.get('Properties',''))
 if s not in rev:
  rev[s]=len(pal);pal.append(b)
 return rev[s]
def block(name,**props):
 b=n.Compound(Name=n.String('minecraft:'+name))
 if props:b['Properties']=n.Compound({k:n.String(str(v)) for k,v in props.items()})
 return token(b)
def read(c):
 a=np.zeros((384,16,16),np.uint16)
 if c is None:return a
 for s in c['sections']:
  if not 'block_states'in s:continue
  bs=s['block_states'];y=(int(s['Y'])+4)*16
  table=np.array([token(b) for b in bs['palette']],np.uint16)
  a[y:y+16]=table[unpack(bs.get('data'),max(4,(len(table)-1).bit_length()))].reshape((16,16,16))
 return a
air=block('air')
def original():
 A=np.zeros((384,256,320),np.uint16)
 for i in range(-6,14):
  for j in range(-8,8):A[:,(j+8)*16:(j+9)*16,(i+6)*16:(i+7)*16]=read(chunk(src,i,j))
 return A
def names():return np.array([str(b['Name']).split(':')[-1] for b in pal])
if __name__=='__main__':
 A=original();ns=names()
 sel=~np.isin(ns,['air','stone','spruce_log','snow_block','snow','spruce_leaves'])
 for y in range(50,201,10):
  z,x=np.where(sel[A[y+64:y+74]].any(0))
  if len(z):print(y,x.min()-96,x.max()-96,z.min()-128,z.max()-128)
 print('entrance')
 for j in range(40,100,4):
  col=A[:,128+j,96+24];print(j,np.where(col>0)[0].max()-64,ns[col[196:208]].tolist()[:2],ns[col[204]])
 print('source',len(pal))
 from zipfile import ZipFile
 z=ZipFile(r5/'mods/FrostLastLightDecor.jar');z2=ZipFile('../LastLight-Aurora/Glide12/build/FrostLastLightDecor.jar')
 print([k for k in z.namelist() if k not in z2.namelist() or z.read(k)!=z2.read(k)][:22])
 print(z.read("META-INF/neoforge.mods.toml").decode()[:250])
 print('world');g=P('demo/saves/Demo_World')
 for j in range(-187,-165,2):print(j*16,' '.join('%3d'%status(chunk(g,i,j) or {}) for i in range(124,152,2)))