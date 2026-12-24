from pathlib import Path as P
import numpy as np, nbtlib as n, zlib, io,struct,time,sys,functools
world=P('../Lynx-Build/release0911/Campaign/runtime-fjord/Frost1211')
r5=P('../LastLight-Aurora/Nocturne-R5/Game')
src=r5/'saves/LastLight-Nocturne'
@functools.lru_cache(maxsize=10)
def reg(base,i,j):return (base/'region'/f'r.{i}.{j}.mca').read_bytes()
def chunk(base,x,z):
 a=reg(base,x//32,z//32)
 off=(x%32+32*(z%32))*4
 st=int.from_bytes(a[off:off+3],'big')*4096
 if st==0:return
 k=int.from_bytes(a[st:st+4],'big')
 assert a[st+4]==2
 return n.File.parse(io.BytesIO(zlib.decompress(a[st+5:st+4+k])))
def unpack(a,bits,N=4096):
 if a is None:return np.zeros(N,np.uint16)
 c=64//bits
 return ((np.array(a,dtype='>i8').astype(np.uint64)[:,None]>>np.arange(c,dtype=np.uint64)*bits)&((1<<bits)-1)).ravel()[:N].astype(np.uint16)
def pack(arr,nb):
 w=64//nb;y=np.zeros(((arr.size+w-1)//w)*w,dtype=np.uint64);y[:arr.size]=arr.ravel()
 return n.LongArray(np.bitwise_or.reduce(y.reshape(-1,w)<<(np.arange(w,dtype=np.uint64)*nb),axis=1).view(np.int64))
def status(c):
 h=c.get('Heightmaps',{}).get('MOTION_BLOCKING_NO_LEAVES')
 if h is None:return -1
 return int(np.median(unpack(h,9,256)))-64
if __name__=='__main__':
 for i,j in [(2020,-3630),(2150,-2830),(-620,-1660)]:
  print(i,j)
  for z in range(j//16-10,j//16+11,2):
   print(z*16,' '.join('%3d'%status(chunk(world,x,z) or {}) for x in range(i//16-13,i//16+14,2)))
 print(chunk(world,125,-222).keys())
 print(str(chunk(world,125,-222)['sections'][7]['biomes'])[:180])