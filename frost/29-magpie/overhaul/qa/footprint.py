"""Read the exact W11 footprint in local theatre coordinates. No region writes."""
from site_scan import *
from functools import cached_property
from dataclasses import dataclass
import hashlib
BEFORE=(1662,68,-1597)
GROVE=(-429,68,-3308)
@dataclass
class Footprint:
    world:Path
    base:tuple=BEFORE
    @cached_property
    def coords(self):
        points=np.transpose(np.nonzero(layout()[1])).astype(np.int32)
        assert len(points)==1570758
        points-=np.array([64,96,64])
        # Southing is positive in the plot binary, northing is positive in the plans.
        points[:,2]*=-1
        return points
    @cached_property
    def world_coords(self):
        x,y,z=self.base
        return self.coords+np.array([x,y-68,z],np.int32)
    @cached_property
    def segments(self):
        cells=self.world_coords
        # All expected coordinates fit into signed 16-bit. Keep the integer access local.
        indices=((cells[:,0]>>4)<<16)+(cells[:,2]>>4)
        ix=indices.argsort(kind='stable')
        offsets=np.r_[0,np.flatnonzero(np.diff(indices[ix]))+1,len(ix)]
        return [(int(cells[ix[i],0]>>4),int(cells[ix[i],2]>>4),ix[i:j]) for i,j in zip(offsets,offsets[1:])]
    @staticmethod
    def spec(p):
        props=p.get('Properties',{})
        return str(p['Name'])+('['+','.join(f'{k}={props[k]}' for k in sorted(props))+']' if props else '')
    @cached_property
    def values(self):
        out=np.zeros(len(self.coords),dtype=np.int32)
        names={'<unset>':0}
        self.block_entities={}
        for x,z,index in self.segments:
            c=chunk(self.world,x,z)
            assert c and c['Status']=='minecraft:full',(self.world,x,z)
            pal={int(s['Y'])*16:list(map(self.spec,s['block_states']['palette'])) for s in c['sections'] if 'block_states' in s}
            local=self.world_coords[index]
            for y,_,arr in voxels(c):
                if y<-48 or y>84:continue
                match=((local[:,1]>>4)==(y>>4))
                if not np.any(match):continue
                keys=np.array([names.setdefault(m,len(names)) for m in pal[y]])
                out[index[match]]=keys[arr[tuple((local[match]&15).T)]]
            for b in c['block_entities']:
                key=tuple(int(b[k])-a for k,a in zip('xyz',self.base))
                i,j,d=key
                if -128<=j<24 and block(i,j+68,-d)!='skip':
                    assert key not in self.block_entities
                    self.block_entities[key]=b
        assert out.min()>0
        self.names=list(names)
        return out
    def compare(self,other):
        a,b=self.values,other.values
        names=sorted(set(self.names+other.names))
        ai=np.array([names.index(n) for n in self.names])[a]
        bi=np.array([names.index(n) for n in other.names])[b]
        return [(tuple(self.coords[i].tolist()),names[ai[i]],names[bi[i]]) for i in np.flatnonzero(ai!=bi)]
    @property
    def inventories(self):
        self.values
        return {k:b['StageInventory'].snbt() for k,b in self.block_entities.items() if 'StageInventory' in b}
    def cell_hash(self):
        # Exclude unused palette entries in segments extending outside the mask.
        ids=self.values
        used=np.unique(ids)
        keys=sorted(self.names[j] for j in used)
        lookup={k:i for i,k in enumerate(keys)}
        return hashlib.sha256('\n'.join(keys).encode()+b'\0'+
            np.array([lookup.get(n,0) for n in self.names],dtype='>u2')[ids].tobytes()).hexdigest()
    def fingerprint(self):
        ids=self.values
        keys=sorted(self.names)
        normalized=np.array([keys.index(v) for v in self.names],dtype='>u2')[ids]
        return hashlib.sha256('\n'.join(keys).encode()+b'\0'+normalized.tobytes()).hexdigest()
    def summary(self):
        print(self.world,self.fingerprint(),len(self.names),'materials',len(self.inventories),'stocks',Counter(str(b['id']) for b in self.block_entities.values()))
if __name__=='__main__':
    a=Footprint(Path(sys.argv[1]));a.summary()
    for path in sys.argv[2:]:
        b=Footprint(Path(path));b.summary()
        diff=a.compare(b)
        print(len(diff),'changes',Counter((i.split('[')[0],j.split('[')[0]) for _,i,j in diff).most_common(14))
