from snapshot import *
import struct,itertools,collections,math
from functools import lru_cache
import numpy as np
@lru_cache(None)
def layout():
    with gzip.open(RES/'snow.bin.gz') as f:
        read=lambda s:struct.unpack('>'+s,f.read(struct.calcsize('>'+s)))[0]
        names=[f.read(read('H')).decode().replace('minecraft:','') for _ in range(read('I'))]
        total=read('I')
        v=np.frombuffer(f.read(),dtype='>i2').reshape((total,4)).astype('int32')
        v[:,1]+=68
        v[:,2]*=-1
        arr=np.zeros((256,256,256),dtype='uint16')
        arr[v[:,0]+64,v[:,1]+96,v[:,2]+64]=v[:,3]
        return names,arr
def block(x,y,d):
    names,data=layout()
    return names[data[x+64,y+96,d+64]].split('[')[0]
rooms={r[4]:tuple(map(int,r[1:4]+r[5:7])) for r in rows('snow.tsv') if r[0]=='room'}
path={tuple(map(int,r[1:4])) for r in rows('snow.tsv') if r[0]=='path'}
def graph():
    edges={p:[] for p in path}
    for x,y,z in path:
        for i,k in ((1,0),(-1,0),(0,1),(0,-1)):
            for j in (0,-1,1):
                q=x+i,y+j,z+k
                if q in path:edges[x,y,z].append(q)
    return edges
def components():
    g=graph()
    visited=set()
    for p in sorted(path):
        if p in visited:continue
        queue=[p];visited.add(p)
        for t in queue:
            for v in g[t]:
                if v not in visited:visited.add(v);queue.append(v)
        yield queue
if __name__=='__main__':
    print('components',[(len(c),c[0],c[-1]) for c in components()][:19])
    print('off path',[k for k,p in rooms.items() if p[:3] not in path])
    for key in sys.argv[1:]:
        x,y,d,w,h=rooms[key]
        print(key,rooms[key],[block(x,y+i,d) for i in range(-1,15)])
        for k in range(d+h+1,d-h-2,-1):
            print(k,''.join(str(next((j for j in range(9) if block(i,y+j,k)!='air'),9)) for i in range(x-w-1,x+w+2)))
