"""Audit production output, including unaffected models, loot tables, books and ammunition."""
from deploy11 import *
from build import out,code
import json,re

def differences(srcfile,previous,pattern):
    with zipfile.ZipFile(srcfile) as current,zipfile.ZipFile(previous) as base:
        assert len(current.namelist())==len(set(current.namelist())) and not current.testzip()
        assert set(base.namelist())<=set(current.namelist())
        changed=sorted(k for k in current.namelist() if k not in base.NameToInfo or base.read(k)!=current.read(k))
        assert changed and all(re.fullmatch(pattern,p) for p in changed),changed
        return changed

def main():
    assert release=='13' and sha(out/pack)==gun and js(out/'verified.json')['installed']==js(out/'build.json')['installed']
    srcs={eye:out/eye,roam:work/'wand/build'/roam}
    patterns={eye:r'fw/aware/(?:Atelier|NorthArms|AtlasShelf|ForgeBook|ForgeMelee|ForgeLore|ArrowFlight|SteelShot)(?:\$\w+)?\.class|assets/frosteye/forge/plans\.json',
              roam:r'fw/wander/(?:Kind|Walker|Tactics|Journey)(?:\$\w+)?\.class'}
    files={k:sha(p) for k,p in srcs.items()}
    for k in files:assert sha(backup/k)==old[k]
    assert files[eye]==js(out/'build.json')['installed'][eye]
    assert files[roam]==js(work/'wand/build'/(roam+'.json'))['sha256']
    diff={k:differences(p,backup/k,patterns[k]) for k,p in srcs.items()}
    with zipfile.ZipFile(backup/eye) as orig,zipfile.ZipFile(out/eye) as cur:
        f='assets/frosteye/forge/plans.json'
        a,b=[json.loads(z.read(f)) for z in [orig,cur]]
        assert b==js(src/'assets/weapons.json') and len(b)==21
        for x,y in zip(a,b,strict=True):
            assert x.keys()==y.keys()
            assert all(x[k]==v or k in ('damage','speed','tip','plus','count') for k,v in y.items())
            assert y['count']>0 and y['extra'] not in ('iron_ingot','amethyst_shard')
            assert y!=x,y['id']
    inputs=[*code(),src/'assets/weapons.json',*(src/'wanderers/src').rglob('*.java')]
    for name,p in srcs.items():
        dest=work/name
        if dest.exists() and sha(dest)==files[name]:continue
        if dest.exists():
            previous=js(work/'build.json')
            assert sha(dest)==previous['files'][name] and dest.stat().st_nlink==1 and dest.resolve()==dest
        temp=work/(name+'.'+uuid.uuid4().hex+'.tmp')
        copy_verified(p,temp,files[name])
        os.replace(temp,dest)
    record(work/'build.json',dict(files=files,base=old,changes=diff,sha256=files[eye],
          sources={p.relative_to(src).as_posix():sha(p) for p in inputs}))
    assert candidate()==files
    print('Staged',files, {k:len(v)for k,v in diff.items()})
if __name__=='__main__':main()
