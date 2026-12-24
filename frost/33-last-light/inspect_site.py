from read import *
X,Z=2144,-2832
g=P('demo/saves/TerrainStage')
def scan(g=g):
 A=np.zeros((384,288,352),np.uint16)
 for i in range(-6,16):
  for j in range(-7,11):
   c=chunk(g,X//16+i,Z//16+j)
   assert str(c['Status'])=='minecraft:full'
   A[:,112+j*16:128+j*16,96+i*16:112+i*16]=read(c)
 return A
if __name__=='__main__':
 A=original();N=scan();ns=names()
 skip=np.array([any(v in b for v in ['air','leaves','log','flower','vine','beehive','fern','berry','sapling','mushroom','branch','roots','tall_grass','short_grass','lucky']) or b=='snow' for b in ns])
 ground=319-np.argmax(~skip[N[::-1]],axis=0)
 print('  ',''.join(str(x).rjust(4) for x in range(-64,181,12)))
 for j in range(-72,162,12):print(str(j).rjust(3),''.join(str(ground[112+j,96+x]).rjust(4) for x in range(-64,181,12)))
 for z,x in np.argwhere(np.isin(N, np.where([('luckygroundwork' in str(b)) for b in pal])[0]).any(0)):
  i,j=x-96,z-112;print('lucky',i,j,ground[z,x],str(ns[N[ground[z,x]+64:ground[z,x]+67,z,x]]),[(l,str(ns[v]))for l,v in enumerate(A[:,128+j,96+i],-64)if v and l>136][:5] if j<128 and i<224 else '')
 print('top types',Counter(ns[N[ground+64,*np.indices(ground.shape)]].ravel()).most_common(12))