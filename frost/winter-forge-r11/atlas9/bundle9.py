"""Collect verified stage-9 assets from isolated runs without modifying the game."""
from build import *
import run9
import argparse

work=stage/'Atlas9'
target=src/'release/Atlas9'
artifact=work/eye

def bundle(client,compact,server):
    build=js(work/'build.json')
    assert release=='13' and sha(artifact)==build['sha256']
    for name,digest in build['sources'].items():
        assert sha(src/name)==digest,name
    assert (out/'verified.json').is_file()
    tests={'release':release,'sha256':sha(artifact),'parent':build['parent'],'runs':{}}
    with zipfile.ZipFile(artifact) as a,zipfile.ZipFile(out/eye) as b:
        assert set(a.namelist())==set(b.namelist())
        assert all(a.read(k)==b.read(k) for k in a.namelist())
        assert not any('AtlasCheck' in k for k in a.namelist())
        tests['fullBuildEntries']=len(a.namelist())
        volumes=json.loads(a.read('assets/frosteye/chapters.json'))
        catalog=(src/'season/fw/aware/AtlasCatalog.java').read_text('utf8')
        counts={int(i):len(re.findall(r'"[^"]+"',m))-1 for i,m in re.findall(r'add\((\d+),([^;]+)\);',catalog)}
        assert len(counts)==len(volumes)==21
        nodes=0
        for volume in volumes:
            i=volume['id']
            for key in ('chapters/book','chapters/a','atlas9/cover','atlas9/weapon','atlas9/shadow'):
                assert 'assets/frosteye/textures/'+key+str(i)+'.png' in a.namelist()
            assert counts[i]==dict(legendary=0,epic=2,rare=3,uncommon=3)[volume['kind']]
            ids={n['id'] for n in volume['nodes']}
            for n in volume['nodes']:
                nodes+=1
                assert 'assets/frosteye/textures/chapters/i'+str(n['id'])+'.png' in a.namelist()
                assert all(e['from'] in ids and e['to'] in ids for e in n['edges'])
                assert 220<=n['x']<=1040 and 225<=n['y']<=702
            for delta in [0,176,222,482]:
                centers=[(n['x'],216+delta//10+round((n['y']-225)*(426+delta-delta//10)/477)) for n in volume['nodes']]
                for j,(x,y) in enumerate(centers):
                    assert y+81<739+delta
                    assert all(abs(y-y2)>=132 or abs(x-x2)>=285 for x2,y2 in centers[:j]),(i,centers)
        assert nodes==108
        tests['catalog']={'volumes':len(volumes),'nodes':nodes}
    audit=js(out/'verified.json')
    assert audit['installed'][eye]==sha(out/eye)
    tests['audit']=audit['totals']
    tests['ids']=build['entries']
    for key in (client,compact,server):
        folder=work/'runs'/key
        manifest=js(folder/'info.json')
        assert manifest['candidate']==tests['sha256']
        lines=(folder/'console.txt').read_text('utf8','replace').splitlines()
        assert not any('ATLAS9 FAIL' in s or '/FATAL]' in s for s in lines)
        if key==server:
            assert manifest['tested']==tests['sha256']
            checks=['W11 theatre round=', 'W11 watch round=', 'W11 glass round=', 'All dimensions are saved']
            assert all(any(c in s for s in lines) for c in checks)
        else:
            assert manifest['probe']==sha(run9.probe)
            assert 'ATLAS9 DONE' in lines
            checks=[s.removeprefix('ATLAS9 PASS ') for s in lines if s.startswith('ATLAS9 PASS ')]
            for name in run9.shots:
                frame=folder/'screenshots'/(name+'.png')
                assert frame.stat().st_size>5000
                if key==client:shutil.copyfile(frame,target/frame.name)
        tests['runs'][key]={'world':manifest['world'],'mods':1+len(manifest['mods']),'checks':checks}
    record(target/'checks.json',tests)
    archive=target/'FrostWar-R13-Atlas.zip'
    with zipfile.ZipFile(archive,'w',compression=zipfile.ZIP_STORED) as z:
        z.write(artifact,'mods/'+eye)
        for k in ['Атлас.md','checks.json']:z.write(target/k,k)
    with zipfile.ZipFile(archive) as z:
        assert z.testzip() is None
        with z.open('mods/'+eye) as f:
            assert hashlib.file_digest(f,'sha256').hexdigest()==sha(artifact)
    (target/'SHA256SUMS.txt').write_text(sha(archive)+'  '+archive.name+'\n'+sha(artifact)+'  mods/'+eye+'\n','ascii')
    print(archive, archive.stat().st_size, tests['sha256'])
if __name__=='__main__':
    args=argparse.ArgumentParser()
    for name in ('client','compact','server'):args.add_argument(name)
    opts=args.parse_args()
    bundle(opts.client,opts.compact,opts.server)
