"""Small 1.21.1 Java Anvil reader/writer. Carries unrelated chunk records through verbatim."""
from __future__ import annotations
from pathlib import Path
import zlib, io, struct, os
import nbtlib as n
import numpy as np
from functools import lru_cache

def file_name(rx,rz):
    return f'r.{rx}.{rz}.mca'

def decode(raw):
    if raw[4]!=2:
        raise ValueError(f'Unsupported compression {raw[4]}')
    return n.File.parse(io.BytesIO(zlib.decompress(raw[5:])))

def encode(chunk):
    s=io.BytesIO()
    chunk.write(s)
    data=b'\x02'+zlib.compress(s.getvalue(),5)
    return struct.pack('>I',len(data))+data

class Regions:
    def __init__(self, base):
        self.base=Path(base)
        self.files={}
        self.changes={}
    def region(self,x,z):
        key=x//32,z//32
        if key not in self.files:
            f=self.base / file_name(*key)
            self.files[key]=f.read_bytes() if f.exists() else bytes(8192)
        return self.files[key]
    def raw(self,x,z):
        data=self.region(x,z)
        k=4*((z%32)*32+x%32)
        pos=int.from_bytes(data[k:k+3],'big')*4096
        if pos==0:return None
        size=struct.unpack_from('>I',data,pos)[0]+4
        if size>4096*data[k+3]:raise ValueError((x,z,'sectors'))
        return data[pos:pos+size]
    def get(self,x,z):
        raw=self.raw(x,z)
        if raw is not None:return decode(raw)
    def patch(self,x,z,chunk):
        self.changes.setdefault((x//32,z//32),{})[x%32+(z%32)*32]=encode(chunk)
    def save(self,out):
        dest=Path(out)
        assert dest.resolve()!=self.base.resolve()
        dest.mkdir(exist_ok=True,parents=True)
        for (rx,rz),mods in sorted(self.changes.items()):
            v=self.region(rx*32,rz*32)
            data=bytearray(4096)+bytearray(v[4096:8192])
            for i in range(1024):
                if i in mods:
                    record=mods[i]
                    struct.pack_into('>I',data,4096+4*i,1798320000)
                else:
                    record=self.raw(rx*32+i%32,rz*32+i//32)
                if record is None:continue
                ns=(len(record)+4095)//4096
                if ns>255:raise ValueError('Chunk too large')
                struct.pack_into('>I',data,i*4,len(data)//4096*256+ns)
                data+=record+bytes(ns*4096-len(record))
            tmp=dest / (file_name(rx,rz)+'.part')
            tmp.write_bytes(data)
            os.replace(tmp,dest/file_name(rx,rz))

@lru_cache(None)
def shifts(bits):
    return np.arange(64//bits,dtype=np.uint64)*bits

def unpack(data,bits,size):
    return ((np.asarray(data,dtype=np.uint64)[:,None]>>shifts(bits))&((1<<bits)-1)).ravel()[:size].astype(np.uint16)

def pack(idx,bits):
    width=64//bits
    flat=np.zeros((len(idx)+width-1)//width*width,np.uint64)
    flat[:len(idx)]=idx
    return n.LongArray(np.bitwise_or.reduce(flat.reshape(-1,width)<<shifts(bits),axis=1).view('i8'))

def state(label):
    name,_,suffix=label.partition('[')
    if name.startswith('#'):name='snowroot:'+name[1:]
    elif ':' not in name:name='minecraft:'+name
    c=n.Compound(Name=n.String(name))
    if suffix:
        c['Properties']=n.Compound({k:n.String(v) for k,v in (item.split('=') for item in suffix[:-1].split(','))})
    return c

def label(s):
    name=str(s['Name']).removeprefix('minecraft:').replace('snowroot:','#')
    if 'Properties' in s and s['Properties']:
        name+='['+','.join(f'{k}={v}' for k,v in sorted(s['Properties'].items()))+']'
    return name

class Palette:
    def __init__(self,labels=('air',)):
        self.states=[]
        self.ids={}
        for name in labels:
            assert self.id(name)==len(self.states)-1
    def add(self,entry):
        key=label(entry)
        if key not in self.ids:
            self.ids[key]=len(self.states)
            self.states.append(entry)
        return self.ids[key]
    def id(self,key):
        if key in self.ids:return self.ids[key]
        return self.add(state(key))
    def names(self):
        return [label(k).partition('[')[0] for k in self.states]
    def read(self,c):
        assert c['Status']=='minecraft:full' and c['DataVersion']==3955
        a=np.zeros((384,16,16),np.uint16)
        for s in c['sections']:
            y=(int(s['Y'])+4)*16
            if 'block_states' not in s:continue
            val=s['block_states']
            values=np.array([self.add(p) for p in val['palette']],dtype=np.uint16)
            if len(values)==1:a[y:y+16]=values[0]
            else:a[y:y+16]=values[unpack(val['data'],max(4,(len(values)-1).bit_length()),4096)].reshape(16,16,16)
        return a
    def write(self,c,arr,prior):
        c.pop('isLightOn',None)
        c.pop('Heightmaps',None)
        for s in c['sections']:
            s.pop('BlockLight',None)
            s.pop('SkyLight',None)
            y=(int(s['Y'])+4)*16
            if y<0 or y>=384:continue
            blocks=arr[y:y+16]
            if np.array_equal(blocks,prior[y:y+16]):continue
            ids,idx=np.unique(blocks.flatten(),return_inverse=True)
            val=n.Compound(palette=n.List[n.Compound]([self.states[int(i)] for i in ids]))
            if len(ids)>1:val['data']=pack(idx,max(4,(len(ids)-1).bit_length()))
            s['block_states']=val
        c['LastUpdate']=n.Long(0)
        c['InhabitedTime']=n.Long(0)
