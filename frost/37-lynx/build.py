"""Recompile only the four Blue Watch modules against a private W11 installation."""
from pathlib import Path
import tempfile,re,sys
sys.path.insert(0,str(Path(__file__).resolve().parent/'qa'))
from common import *
D=HERE.parent
V=D.parent/'31-lynx-fjord'
UNITS={'BlueTrace':('src/java','trace','src/resources'),
       'FrostNorth':('north/src','fw/north','north/resources'),
       'FrostLynxLab':('mobs/src/java','fw/lynxlab','mobs/src/resources'),
       'FrostLynx':('boss/src','fw/lynx','boss/resources')}
def run():
    if sys.flags.optimize:raise RuntimeError('checks require Python without -O')
    RUN.mkdir(exist_ok=True)
    if not (BASE/'Frost1211/fjord.campaign').is_file():raise RuntimeError('W11 baseline missing')
    links=[f for f in cp() if f.stem not in UNITS]
    with tempfile.TemporaryDirectory(dir=RUN) as work:
        w=P(work);out=w/'classes'
        stage=w/'stage';stage.mkdir()
        generated=w/'generated'
        env={**os.environ,'LYNX_GENERATED':str(generated),'PYTHONUTF8':'1'}
        for name in ('pass','wardrobe','lamplighter','kinematics','sfx','egress'):
            sp.run([sys.executable,'-B',D/'art'/(name+'.py')],env=env,check=True)
        assert all((generated/name).is_dir() for name in UNITS)
        src=[s for folder,_,_ in UNITS.values() for s in sorted((V/folder).rglob('*.java'))]
        compile_java(V,out,src,links)
        sums=[]
        for name,(folder,pkg,res) in UNITS.items():
            f=stage/(name+'.jar')
            add={x.relative_to(out).as_posix():x for x in (out/pkg).rglob('*.class')}
            assert add
            for path in [V/res,D/'resources'/name,generated/name]:
                for item in sorted(path.rglob('*')):
                    if item.is_file():add[item.relative_to(path).as_posix()]=item
            with zipfile.ZipFile(BASE/'mods'/f.name) as base, zipfile.ZipFile(f,'w') as dest:
                data={k:base.read(k) for k in base.namelist() if not k.endswith('/') and not k.endswith('.class')}
                for k,s in add.items():
                    raw=s.read_bytes()
                    if k in data and raw.replace(b'\r\n',b'\n')==data[k].replace(b'\r\n',b'\n'):continue
                    data[k]=raw
                for k,raw in sorted(data.items()):
                    dest.writestr(zipfile.ZipInfo(k,(2026,12,26,0,0,0)),raw,8)
                delta=[k for k in data if k not in base.namelist() or data[k]!=base.read(k)]
                print(name,len(data),'changed',len(delta),delta[:7],flush=True)
            links.insert(0,f)
            sums.append(hashlib.sha256(f.read_bytes()).hexdigest()+'  '+f.name)
        (stage/'SHA256SUMS.txt').write_text('\n'.join(sums)+'\n','ascii')
        if '--test' in sys.argv:
            from glasscheck import check as verify_lanterns
            verify_lanterns(stage)
            from economy import verify as verify_awards
            verify_awards(stage)
            checks=[*sorted((V/'boss/tools').glob('*Smoke.java')),*sorted((V/'mobs/tools/checks').glob('*.java')),
                    *(D.parent/'34-three-trials/checks').rglob('Mechanisms.java'),D.parent/'35-return/checks/ReturnWatch.java',
                    *sorted((D/'checks').glob('*.java'))]
            target=w/'tests'
            compile_java(D,target,checks,links)
            args=w/'cp.args'
            args.write_text('-cp "'+os.pathsep.join(p.as_posix() for p in (target,*links))+'"','utf8')
            for f in checks:
                body=f.read_text('utf8')
                if not re.search(r'static void main\s*\(',body):continue
                klass=re.search(r'package ([\w.]+);',body)[1]+'.'+f.stem
                print('TEST',klass,flush=True)
                params=[V/'data/hooks.csv'] if klass=='trace.TraceSmoke' else []
                sp.run(['java','-XX:ActiveProcessorCount=3','-ea','@'+str(args),klass,*params],check=True)
        if '--recheck' in sys.argv:
            for file in sorted(stage.iterdir()):
                candidate=RUN/'stage'/file.name
                if not candidate.is_file() or file.read_bytes()!=candidate.read_bytes():
                    raise RuntimeError(f'Different binary {file.name}. Keep the previous stage for inspection.')
            print('REPRODUCED',len(sums),'modules and SHA-256 list',flush=True)
            return
        # No stale diagnostic output can enter a bundle. Publish locally only
        # after all four archives, tests and checksums completed.
        for folder in (generated,stage):
            target=RUN/folder.name
            assert not target.is_symlink() and target.resolve().parent==RUN.resolve()
            shutil.copytree(folder,target,dirs_exist_ok=True)
        print('READY',RUN/'stage',flush=True)
if __name__=='__main__':run()
