"""Exercise the actual Atlas -> smithy route against a disposable R13 client."""
from deploy11 import *
from build import compile_java,classpath,package
from trial import place
sys.path.insert(0,str(src/'atlas9'))
import run9,re
def prepare(side,job):
    assert re.fullmatch('[a-zA-Z0-9_]{1,34}',job) and side=='client'
    assert Path(os.environ['WINTER_SANDBOX']).resolve()==work/'sandboxes'
    files=candidate()
    env=place(side,job)
    assert env==work/'sandboxes'/job/side and env.resolve()==env
    results=work/'runs'/job
    results.mkdir(parents=True)
    (results/'screenshots').mkdir()
    world=env/'saves'/('Legend'+job)
    shutil.copytree(lab/'client/saves/Demo_World',world,ignore=shutil.ignore_patterns('*.old','session.lock'))
    mods=env/'mods'
    for k in files:
        dest=mods/k
        assert dest.resolve()==dest and dest.stat().st_nlink==1 and sha(dest) in (old[k],files[k])
        shutil.copyfile(work/k,dest)
    assert {f.name:sha(f)for f in mods.glob('*.jar')}=={**js(before/'baseline.json')[side],**files}
    deps=[work/eye,*(j for j in classpath(mods) if j.name!=eye and j.is_file())]
    mc=Path(os.environ.get('WINTER_MC',Path(os.environ['APPDATA'])/'.minecraft/libraries'))
    for k in ['it/unimi/dsi/fastutil/8.5.12/fastutil-8.5.12.jar','org/openjdk/nashorn/nashorn-core/15.4/nashorn-core-15.4.jar']:
        if (mc/k).is_file() and mc/k not in deps:deps.append(mc/k)
    probe=run9.probe
    checks=compile_java([probe],results/'classes',deps)
    assert checks and all(k.startswith('fw/aware/AtlasCheck') for k in checks)
    package(mods/eye,checks,work/eye)
    record(results/'info.json',dict(files=files,probe=sha(probe),client=sha(mods/eye)))
    print('Client ready',results,flush=True)
    return env,results,world
if __name__=='__main__':
    run9.prepare=prepare
    run9.client(sys.argv[1],1728,1080)
