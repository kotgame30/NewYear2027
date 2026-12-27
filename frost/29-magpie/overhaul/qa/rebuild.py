"""Replay a committed module in an empty temporary tree under runs/.
The W11 art, sounds, client libs and Java tools must already be on disk.
No server starts, no downloaded files, no changes to the playable copy.
"""
from pathlib import Path
import tempfile,sys,os,zipfile,subprocess,shutil,json
from build import HERE,BASE,OUT,RT,sha,ORIG
from stage import JARS,ROOT,LAB
from coordinates import PATCH

def replay(dest,art=True):
    module=BASE.relative_to(ROOT).as_posix()
    inputs=[module]+['frost/'+a[1] for a in PATCH]
    def git(*args):
        return subprocess.check_output(['git',*args],cwd=ROOT).decode('utf8').strip()
    assert not git('status','--porcelain','--',*inputs),'Commit the local module before testing the candidate'
    head=git('rev-parse','HEAD')
    assert dest.resolve()==dest and dest.parent==LAB/'verified'
    assert all(sha(ORIG.parent/k)==v for k,v in JARS.items())
    print('Rebuild',head,flush=True)
    records=dict(head=head,base=JARS,regenerated=art,checks=[])
    with tempfile.TemporaryDirectory(dir=LAB) as tmp:
        lab=Path(tmp)
        assert lab.resolve().is_relative_to(LAB)
        z=lab/'source.zip'
        git('archive','--format=zip','--output='+str(z),head,'--',*inputs)
        with zipfile.ZipFile(z) as package:
            package.extractall(lab)
        qa=HERE.relative_to(ROOT)
        res=lab/module/'theatre/resources'
        out=lab/'runs/build'
        local=lab/'runs/server'
        pre=lab/'runs/before'
        local.mkdir(parents=True)
        pre.mkdir()
        (local/'magpie.qa').touch()
        # The javac classpath is read-only. Link only closed library files in
        # our local lab. Private mods, inputs and new outputs are independent.
        for lib in (RT/'libraries').rglob('*.jar'):
            assert lib.resolve().is_relative_to(RT/'libraries') and not lib.is_symlink()
            new=local/lib.relative_to(RT)
            new.parent.mkdir(exist_ok=True,parents=True)
            try:os.link(lib,new)
            except OSError:shutil.copyfile(lib,new)
        (local/'mods').mkdir()
        for jar in (RT/'mods').glob('*.jar'):
            if jar.name not in (*JARS,'MagpieQA.jar'):shutil.copyfile(jar,local/'mods'/jar.name)
        for name in JARS:
            shutil.copyfile(ORIG.parent/name,pre/name)
            shutil.copyfile(pre/name,local/'mods'/name)
        def run(script):
            print('QA',script,flush=True)
            result=subprocess.run([sys.executable,'-B',qa/(script+'.py')],cwd=lab,stdout=subprocess.PIPE)
            print(result.stdout.decode('utf8','replace'),end='',flush=True)
            result.check_returncode()
            for s in result.stdout.decode('utf8','replace').splitlines():
                if s.startswith(('PASS','PLANT ','GRIP ','Theatre tests: ','Route sweep ','test fw.theatre.',
                       'jumper cycle ','warden cycle ','magpie cycle ','ragling raw ','threader raw ',
                       'prompter raw ','curtain raw ','faces ','97 anchor groups ')) or ' hub=' in s:
                    assert not any(b in s for b in ('\\','Users/','E:/','http://'))
                    records['checks'].append(s)
        def data():
            return {p.relative_to(res).as_posix():sha(p) for p in sorted(res.rglob('*')) if p.is_file()}
        before=data()
        if art:
            for name in ('loom','grotto','boxbuilder','balustrade','sets','halos','motion','strides'):run(name)
            after=data()
            assert before==after,sorted(k for k in before.keys()|after.keys() if before.get(k)!=after.get(k))
        records['resources']=before
        for name in ('clearance','bearings','rigging','boxcheck','joints','mooring','build','coordinates','regress'):run(name)
        checks=records['checks']
        assert 'Theatre tests: 24 executed 0 failed []' in checks
        assert 'PASS fixed ground marks, 2560 sector, wave and wire edge samples' in checks
        assert 'PASS crouch lock 5, release 9, impact 14, six steps, 1408 continuous poses' in checks
        assert 'PASS 7 continuous shafts, 8 solid anchors' in checks
        assert 'PASS 67 decorative pane geometries, positions and animations unchanged' in checks
        assert 'PASS 37 headers x 24 samples connected to a physical support' in checks
        assert 'PASS 1536 head positions, both switches in reach' in checks
        assert 'PASS 23 miniature studies 184 static and moving samples' in checks
        assert 'PASS 190 bays, 91 arches, 133 light frames, 8086 cuboids, 1501 poses, centre clearance 3.405' in checks
        assert 'PASS 43 heights, 4 sheaves, 387 boarding checks, 150 relief poses' in checks
        assert 'PASS 43 lift positions, invalid bases and double rows, 3024 bidirectional pointer samples' in checks
        assert 'Route sweep 41677 cuboids 2212 cells 0 potential contacts' in checks
        assert len([s for s in checks if s.startswith('PLANT ')])==5
        assert len([s for s in checks if s.startswith('GRIP ')])==3
        assert any(s.startswith('PASS: 8 rooms') for s in checks)
        records['jars']={}
        for name in JARS:
            digest=sha(out/name)
            assert digest==sha(OUT/name),(name,digest,sha(OUT/name))
            assert (out/name).read_bytes()==(OUT/name).read_bytes()
            records['jars'][name]=digest
    dest.parent.mkdir(exist_ok=True)
    dest.write_text(json.dumps(records,indent=2)+'\n','ascii')
    print('REBUILD PASS',len(before),'resources',len(JARS),'identical jars')
if __name__=='__main__':replay(LAB/'verified/rebuild.json')
