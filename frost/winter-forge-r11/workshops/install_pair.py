"""Private TracksLab installer. Requires local snapshots, completed rehearsals and game evidence."""
from audit import *
from wear import notes
from apply import plan
import apply as installer
def review(job,viewer,slot):
    root=Path(os.environ['TEMP'])/'WinterHearth30'
    live=root/'sandboxes'/slot/'client/saves'/('Rime'+viewer)
    log=(work.parent/'tests'/viewer/'console.txt').read_text('utf8','replace')
    assert 'RIME DONE' in log and 'All dimensions are saved' in log and 'AssertionError' not in log
    assert all(f'RIME HEARTH {i}0 at' in log for i in range(1,13))
    tested=root/job
    audit(live,True)
    with zipfile.ZipFile(work/(job+'.zip'))as z:
        for i,s in enumerate(sites):
            cx,cz=s[0]//16,s[2]//16
            b=(tested/'region'/region(cx,cz)).read_bytes()
            assert payload(b,cx,cz)==z.read(str(i+1)+'.z')
            d=getchunk(live,s)
            ents=d['block_entities']
            signs=[b for b in ents if b['id']=='minecraft:sign']
            flags=[b for b in ents if b['id']=='minecraft:banner']
            assert len(flags)==len(signs)==1 and len(flags[0]['patterns'])==3
            assert all(k in str(v)for k,v in zip(notes[i],signs[0]['front_text']['messages']))
            for ty in ['WORLD_SURFACE','MOTION_BLOCKING_NO_LEAVES','OCEAN_FLOOR','MOTION_BLOCKING']:
                assert indices(d['Heightmaps'][ty],9,256)[136]-65>=s[1]+4
def snapshot(w):
    return {f.relative_to(w).as_posix():digest(f.read_bytes())for f in w.rglob('*')if f.is_file()}
def run(job,viewer,slot):
    assert __debug__ and sys.flags.optimize==0
    review(job,viewer,slot)
    worlds=(demo,points)
    file=work/(job+'.zip')
    paths={'region/'+region(s[0]//16,s[2]//16) for s in sites}
    start={}
    for w in worlds:
        original=work/'original'/w.name
        manifest=json.loads((original.parent/(w.name+'.json')).read_text())
        assert snapshot(original)==manifest
        start[w]=snapshot(w)
        assert start[w]==manifest,('Save drift',w)
        edit=plan(w,file)
        assert len(edit)==12 and {p.relative_to(w).as_posix() for p in edit}==paths
        assert all(data==(Path(os.environ['TEMP'])/'WinterHearth30'/job/'region'/p.name).read_bytes() for p,(before,data) in edit.items())
    folder=execute(worlds,file,work/'backups',True)
    manifest=json.loads((folder/'manifest.json').read_text('utf8'))
    assert len(manifest)==24
    for a in manifest:
        assert digest((folder/a['copy']).read_bytes())==a['before']
        assert digest(Path(a['path']).read_bytes())==a['after']
    for w in worlds:
        after=snapshot(w)
        assert set(after)==set(start[w]) and {k for k in after if after[k]!=start[w][k]}==paths
        audit(w)
        (folder/(w.name+'-after.json')).write_text(json.dumps(after))
    print('Pair verified. Only 12 target chunks per matching save changed.')
if __name__=='__main__':run(*sys.argv[1:])
