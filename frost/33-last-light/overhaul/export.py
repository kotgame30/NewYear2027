"""Private source bundle + delta. Validate from the extracted archive and a disposable Git index."""
from pathlib import Path as P
import argparse, os, sys, json, zipfile, subprocess as sp, tempfile
from stage import digest, require, jarNames, pins

here=P(__file__).resolve().parent
repo=here.parents[2]
scope='frost/33-last-light'
extra=('frost/34-three-trials/checks/AfterLight.java','frost/35-return/checks/ReturnGlass.java')
base=json.loads((here/'baseline.json').read_text('utf8'))['base']

def git(*parts,env=None):
    return sp.check_output(['git',*parts],cwd=repo,env=env)
def export(lab,out,dist=None):
    require(not out.exists(),'Choose a new private destination')
    require(P(git('rev-parse','--show-toplevel').decode().strip()).resolve()==repo,'Wrong worktree')
    require(not git('status','--porcelain','--',scope),'Commit local D03 sources first')
    head=git('rev-parse','HEAD').decode().strip()
    files=git('diff','--name-only',base,head).decode().splitlines()
    require(bool(files) and all(f.startswith(scope+'/') for f in files),'Unexpected changes outside D03')
    out.mkdir(parents=True)
    pack=out/'D03-source.zip'
    diff=out/'D03-from-W11.patch'
    git('archive','--format=zip','-o',str(pack),head,'--',scope,*extra)
    diff.write_bytes(git('diff','--no-ext-diff','--no-textconv','--binary','--full-index',base,head,'--',scope))
    with tempfile.TemporaryDirectory(dir=out) as d:
        d=P(d)
        env={**os.environ,'GIT_INDEX_FILE':str(d/'scratch-index')}
        git('read-tree',base,env=env)
        git('apply','--cached','--check',str(diff),env=env)
        git('apply','--cached',str(diff),env=env)
        git('diff','--cached','--quiet','--exit-code',head,'--',env=env)
        with zipfile.ZipFile(pack) as z:
            require(z.testzip() is None,'Damaged ZIP')
            require(all(f in z.namelist() for f in extra),'W11 tests not included')
            require(not any(f.endswith(('.jar','.class','.dat','.mca','.log','.mrpack','.exe')) for f in z.namelist()),'Runtime in source archive')
            z.extractall(d)
        rt=lab/'setup/runtime-return'
        for script in ('build_d03.py','verify.py','checks/run.py'):
            sp.run([sys.executable,'overhaul/'+script,rt,d/'rebuild'],cwd=d/scope,check=True)
        for k in jarNames:require(digest(d/'rebuild'/k)==digest(lab/'patch'/k),'Archive build mismatch '+k)
        # The QA mod is built separately and is deliberately absent from the player kit.
        verify_script="""import sys,os
from pathlib import Path as P
sys.path.insert(0,'overhaul')
import build_d03 as b
from stage import mrpack,jarNames
rt,root=map(P,sys.argv[1:3])
cp=b.cp(rt,P(os.environ['APPDATA'])/'.minecraft/libraries')
for key,path in [('client','overhaul/qa'),('server','overhaul/qa/server')]:
    target=root/('qa-'+key)
    target.mkdir()
    b.compile_java(sorted(P(path).glob('*.java')),cp,target)
if len(sys.argv)>3:
    mrpack(P(sys.argv[3]),root/'rebuilt.mrpack',{k:root/'rebuild'/k for k in jarNames})
"""
        extra_args=[]
        if dist:
            pack_name=next(k for k in pins if k.endswith('.mrpack'))
            original=dist/pack_name
            require(digest(original)==pins[pack_name],'Unexpected guest source')
            extra_args.append(original)
        sp.run([sys.executable,'-c',verify_script,rt,d,*extra_args],cwd=d/scope,check=True)
        proof_files=[pack,diff,*[lab/'patch'/f for f in jarNames]]
        if dist:
            delivered=lab/'delivery/Glassier-D03-Guest.mrpack'
            require(digest(delivered)==digest(d/'rebuilt.mrpack'),'Guest differs from source reconstruction')
            proof_files.append(delivered)
    about=dict(base=base,head=head,scope=scope,changed=len(files),unchanged_tests=extra,
        appliedExactly=True,builtTests=['client','server'],guestVerified=bool(dist),
        sha256={k.name:digest(k) for k in proof_files})
    (out/'source.json').write_text(json.dumps(about,indent=2)+'\n','utf8')
    print('PASS archive, isolated patch check, binary rebuild, W11 & D03 tests',head,len(files))

if __name__=='__main__':
    a=argparse.ArgumentParser()
    a.add_argument('lab',type=P)
    a.add_argument('out',type=P)
    a.add_argument('--dist',type=P,help='Also reconstruct and compare the guest with the supplied W11 archives')
    args=a.parse_args()
    export(args.lab.resolve(),args.out.resolve(),args.dist.resolve() if args.dist else None)
