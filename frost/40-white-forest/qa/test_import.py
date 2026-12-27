"""Exercise the Java 21 backup importer on a copy of a played, old QA world only."""
from pathlib import Path
import sys,subprocess,shutil,hashlib,zipfile,json
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'tools'))
from anvil import Regions,Palette,n
def sha(f):
    with f.open('rb') as stream:return hashlib.file_digest(stream,'sha256').hexdigest()
def hashes(root):
    return {f.relative_to(root).as_posix():sha(f)for f in root.rglob('*')if f.is_file()}
def run(java,dist,sample,target):
    dist,sample,target=map(Path,(dist,sample,target))
    assert not target.exists() and not target.resolve().is_relative_to(sample.resolve())
    assert (sample/'fjord.campaign').exists() and not (sample/'white-forest.campaign').exists()
    assert (sample/'data/frostwar_northern_atlas_v1.dat').exists()
    original=hashes(sample)
    target.mkdir()
    setup=target/'new'
    with zipfile.ZipFile(next(dist.glob('*Server-Setup.zip')))as z:z.extractall(setup)
    index=(setup/'white-forest-map.tsv').read_text('ascii').splitlines()
    guards={}
    edits={}
    for line in index[1:]:
        if line.startswith('site'):continue
        kind,name,idx,old,new=line.split('\t')
        rx,rz=map(int,name.split('.')[1:3])
        x,z=rx*32+int(idx)%32,rz*32+int(idx)//32
        guards.setdefault(kind,{})[x,z]=new
        if new!=old:edits.setdefault(kind+'/'+name,set()).add((x,z))
    def attempt(root,expect):
        out=subprocess.run([java,'WhiteForestImport.java','--backup',root.resolve()],cwd=setup,capture_output=True,text=True,timeout=140)
        details=(out.stdout+out.stderr).strip()
        print(details[:450],flush=True)
        assert expect in details and out.returncode==(0 if expect=='OK.' else 2),details
    r=Regions(sample/'region')
    # Mark changed chunks in two private copies, one inside the new location and
    # one outside, but in the exact same region file.
    def mark(dest,x,z):
        chunk=r.get(x,z)
        if (x,z)==same:
            # A small wooden test shelter over an already visited chunk in our copy.
            assert chunk['Status']=='minecraft:full'
            p=Palette()
            before=p.read(chunk)
            blocks=before.copy()
            y=63+320-int((before[::-1,2:7,2:7]!=0).argmax(axis=0).min())+1
            assert y+4<len(blocks)
            assert not before[y:y+5,2:7,2:7].any()
            blocks[y,2:7,2:7]=p.id('spruce_planks')
            for i in [2,6]:
                for j in [2,6]:
                    blocks[y+1:y+4,i,j]=p.id('spruce_log[axis=y]')
            blocks[y+4,2:7,2:7]=p.id('dark_prismarine')
            p.write(chunk,blocks,before)
        chunk['InhabitedTime']=n.Long(int(chunk.get('InhabitedTime',0))+987654)
        clone=Regions(sample/'region')
        clone.patch(x,z,chunk)
        clone.save(dest/'region')
    x,z=2,53
    assert (x,z) in guards['region']
    same=next((x,z) for x in reversed(range(32))for z in range(32,64)
              if (x,z)not in guards['region']and r.raw(x,z) and r.get(x,z)['Status']=='minecraft:full')
    bad=target/'conflict'
    shutil.copytree(sample,bad)
    theatre=bad/'data/frost_snow_play.dat'
    assert theatre.is_file()
    theatre.rename(theatre.with_suffix('.notready'))
    partial=hashes(bad)
    attempt(bad,'Magpie Theatre ready')
    assert hashes(bad)==partial and not (setup/'runtime-white-forest').exists()
    theatre.with_suffix('.notready').rename(theatre)
    mark(bad,x,z)
    a=hashes(bad)
    attempt(bad,'Changed region chunk X=2 Z=53')
    result=setup/'runtime-white-forest/Frost1211'
    assert not result.parent.exists() and not any(setup.glob('white-forest-partial-*'))and hashes(bad)==a
    game=target/'backup'
    shutil.copytree(sample,game)
    mark(game,*same)
    inp=hashes(game)
    attempt(game,'OK.')
    after=hashes(result)
    untouched=set(inp)-set(edits)-{'session.lock','frost-outer-lucky.tsv'}
    assert all(inp[k]==after[k]for k in untouched)
    assert set(after)==(set(inp)-{'session.lock'})|set(edits)|{'white-forest.campaign'}
    for d,values in guards.items():
        dest=Regions(result/d);src=Regions(game/d)
        for (x,z),key in values.items():
            raw=dest.raw(x,z)
            assert ('-' if raw is None else hashlib.sha256(raw).hexdigest())==key,(x,z,d)
        for rx,rz in {(x//32,z//32)for x,z in values}:
            for x in range(rx*32,rx*32+32):
                for z in range(rz*32,rz*32+32):
                    if (x,z) not in values:assert dest.raw(x,z)==src.raw(x,z)
    installed=Regions(result/'region')
    assert installed.raw(*same)!=r.raw(*same)
    p=Palette();blockSet=p.read(installed.get(*same))
    assert (blockSet[:,2:7,2:7]==p.id('dark_prismarine')).sum()>=25
    assert inp==hashes(game)and hashes(sample)==original
    attempt(game,'Destination exists')
    assert after==hashes(result)
    report=dict(terrain=len(guards['region']),protectedRecords=sum(len(v)for v in guards.values()),
                unchangedFiles=len(untouched),uninitializedRejected=True,conflictRejected=True,existingRejected=True,atlasPreserved=True,
                testShelterChunk=same,sameRegionEditPreserved=True,sourceUnchanged=True)
    (target/'checks.json').write_text(json.dumps(report,indent=2),'utf8')
    print(report)
if __name__=='__main__':run(*sys.argv[1:])
