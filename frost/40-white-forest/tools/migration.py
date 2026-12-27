"""Pin individual old/new Anvil records for the optional, offline world import."""
from hashlib import sha256
from pathlib import Path
import struct
def digest(b):
    return sha256(b).hexdigest()
def chunks(raw):
    if not raw:return ['-']*1024
    if len(raw)<8192 or len(raw)%4096:raise ValueError('bad region file')
    result=[]
    for i in range(1024):
        slot=struct.unpack_from('>I',raw,4*i)[0]
        if not slot:
            result.append('-')
            continue
        off=(slot>>8)*4096
        size=4+struct.unpack_from('>I',raw,off)[0]
        if off<8192 or off+size>len(raw) or size<5 or size>(slot&255)*4096:raise ValueError('bad record')
        result.append(digest(raw[off:off+size]))
    return result
def normalized(rows):
    return digest(('\n'.join(rows)+'\n').encode('ascii'))
def shift(lines,rows):
    for line in rows:
        f=line.split('\t')
        old='\t'.join(f[:4])
        assert len(f)==7 and lines.count(old)==1
        lines[lines.index(old)]='\t'.join([f[0],*f[4:]])
def make_index(old,updates,prior,extra):
    sites=old.read('Frost1211/frost-outer-lucky.tsv').decode('ascii').splitlines()
    shift(sites,prior.splitlines())
    before=normalized(sites)
    shift(sites,extra.splitlines())
    records=[]
    nterrain=nactors=0
    for target in sorted(k for k in updates if k.startswith('Frost1211/region/')):
        base=Path(target).name
        for tag in ('region','entities','poi'):
            name='Frost1211/'+tag+'/'+base
            orig=chunks(old.read(name) if name in old.namelist()else None)
            changed=chunks(updates[name].read_bytes())if name in updates else orig
            found={i for i in range(1024) if changed[i]!=orig[i]}
            if tag=='region':
                area=found
                nterrain+=len(area)
            else:
                if not found<=area:raise ValueError('record outside terrain footprint')
                if tag=='entities':nactors+=len(found)
            for i in sorted(area):
                records.append('\t'.join([tag,base,str(i),orig[i],changed[i]]))
    assert nterrain>0 and nactors>0 and len(records)==3*nterrain
    header='\t'.join(['fjord-v1',str(nterrain),str(nactors),normalized(old.read('Frost1211/lucky-sites.tsv').decode('ascii').splitlines()),before,normalized(sites)])
    index=('\n'.join([header,*['site\t'+s for s in extra.splitlines()],*records])+'\n').encode('ascii')
    source=Path(__file__).with_name('WhiteForestImport.java').read_text('utf8')
    assert source.count('DIGEST_OF_LAYOUT')==1
    return {'white-forest-map.tsv':index,'WhiteForestImport.java':source.replace('DIGEST_OF_LAYOUT',digest(index)).encode('utf8')}
