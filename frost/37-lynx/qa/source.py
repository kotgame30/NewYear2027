"""Make a local source handoff. Build the actual ZIP in a fresh temporary directory.
The four game modules, client, server and captures live outside the Git archive.
"""
from common import *
import tempfile

SCOPE=['frost/31-lynx-fjord','frost/37-lynx','frost/34-three-trials/checks/Mechanisms.java',
       'frost/35-return/checks/ReturnWatch.java']
ORIGIN='e683b3e'
def git(*args):
    return sp.check_output(['git',*args],cwd=ROOT)
def make():
    assert ROOT.name and (ROOT/'.git').exists()
    assert not git('status','--porcelain','--',*SCOPE).strip(),'commit the scoped source first'
    sha=git('rev-parse','HEAD').decode().strip()
    origin=git('rev-parse',ORIGIN).decode().strip()
    assert git('merge-base',origin,sha).decode().strip()==origin
    prefix='FrostWar-Lynx-'
    with tempfile.TemporaryDirectory(dir=RUN) as scratch:
        work=P(scratch);package=work/(prefix+'Source.zip')
        unpack=work/'checkout'
        patch=work/(prefix+'Integration.patch')
        git('archive','--format=zip','--output='+str(package),sha,'--',*SCOPE)
        patch.write_bytes(git('diff','--binary','--full-index',origin,sha,'--',*SCOPE[:2]))
        assert patch.stat().st_size>10000 and package.stat().st_size>500000
        # The alternate index lives beneath this scratch directory. The
        # check does not apply the patch to an index, tree or shared checkout.
        git_env={**os.environ,'GIT_INDEX_FILE':str(work/'scope.index')}
        sp.run(['git','read-tree',origin],env=git_env,cwd=ROOT,check=True)
        sp.run(['git','apply','--cached','--check',patch],env=git_env,cwd=ROOT,check=True)
        with zipfile.ZipFile(package)as z:
            assert z.testzip()is None
            files=[p for p in z.namelist()if not p.endswith('/')]
            assert len(files)==len(set(files))
            for name in files:
                assert any(name==root or name.startswith(root+'/') for root in SCOPE),name
                assert not name.lower().endswith(('.log','.jar','.zip','.mca','.dat','.mp4')),name
                assert (unpack/name).resolve().is_relative_to(unpack.resolve())
            for path in SCOPE[2:]:assert path in files
            z.extractall(unpack)
        stage=unpack/'runs'/'stage'
        shutil.copytree(RUN/'stage',stage)
        # Compilation and checks run on the extracted copy, not the worktree.
        log=RUN/'source-build.log'
        with log.open('wb') as out:
            result=sp.run([sys.executable,'-B',unpack/'frost/37-lynx/build.py','--test','--recheck'],cwd=unpack,
                          stdout=out,stderr=sp.STDOUT,creationflags=sp.CREATE_NO_WINDOW)
        result.check_returncode()
        assert b'REPRODUCED 4 modules' in log.read_bytes()
        manifest=dict(commit=sha,base=origin,scope=SCOPE,files=len(files),changed=len(git('diff','--name-only',origin,sha,'--',*SCOPE).splitlines()))
        for item in (patch,package):
            manifest[item.name]=hashlib.sha256(item.read_bytes()).hexdigest()
            item.replace(RUN/item.name)
        record=RUN/(prefix+'Source.json')
        record.write_text(json.dumps(manifest,indent=2)+'\n','ascii')
    print('PASS archive',len(files),'source files, reproducible JARs',sha)
if __name__=='__main__':make()
