"""W16. Build against a prepared, unmodified 0.9.12 runtime. No game files committed."""
from pathlib import Path
import argparse, os, re, subprocess as sp, sys, tempfile, zipfile, hashlib
root = Path(__file__).resolve().parent
frost = root.parent
lynx = frost/'31-lynx-fjord'
theatre = frost/'29-magpie'
glass = frost/'33-last-light'
units = {
    'FrostTrials': (root/'compat/src', 'fw/trials/', root/'compat/resources'),
    'FrostTheatre': (theatre/'theatre/src', 'fw/theatre/', theatre/'theatre/resources'),
    'BlueTrace': (lynx/'src/java', 'trace/', lynx/'src/resources'),
    'FrostLynx': (lynx/'boss/src', 'fw/lynx/', lynx/'boss/resources'),
    'FrostLynxLab': (lynx/'mobs/src/java', 'fw/lynxlab/', lynx/'mobs/src/resources'),
    'FrostNorth': (lynx/'north/src', 'fw/north/', lynx/'north/resources'),
    'FrostLastLightDecor': (glass/'src/decor', 'fw/orangery/', None),
    'Nocturne': (glass/'src/ll', 'fw/ll/', None),
}
parser=argparse.ArgumentParser()
parser.add_argument('runtime',type=Path)
parser.add_argument('out',type=Path)
parser.add_argument('--client',type=Path,default=Path(os.environ.get('APPDATA','~'))/'.minecraft/libraries')
parser.add_argument('--tests',action='store_true')
args=parser.parse_args()
rt=args.runtime.resolve()
out=args.out.resolve()
if rt in out.parents or rt==out: raise ValueError('Provide a separate staging directory')
out.mkdir(parents=True,exist_ok=True)
mods=rt/'mods'
lib=args.client.resolve()
neo=lib/'net/neoforged/neoforge/21.1.268'
cp=[neo/'neoforge-21.1.268-client.jar',neo/'neoforge-21.1.268-universal.jar',
    lib/'net/minecraft/client/1.21.1-20240808.144430/client-1.21.1-20240808.144430-srg.jar']
cp.extend(x for x in sorted((rt/'libraries').rglob('*.jar')) if not any(t in x.as_posix() for t in ('net/minecraft/server/','neoforged/neoforge/21.1.268')))
cp.extend(x for x in (lib/'org/lwjgl').rglob('*.jar') if 'natives' not in x.name)
cp.extend(x for x in mods.glob('*.jar') if x.stem not in units)
assert all(f.is_file() for f in cp)
def compile_java(files, folder):
    cmd=folder.parent/'cp.args'
    cmd.write_text('-cp "'+os.pathsep.join(x.as_posix() for x in cp)+'"',encoding='utf8')
    sp.run(['javac','--release','21','-encoding','UTF-8','-proc:none','@'+str(cmd),'-d',str(folder),*files],check=True)
with tempfile.TemporaryDirectory(dir=out) as tmp:
    classes=Path(tmp)/'classes'
    sources=[x for src,_,_ in units.values() for x in src.rglob('*.java')]
    compile_java(sources,classes)
    for name,(src,prefix,resources) in units.items():
        overlay={x.relative_to(classes).as_posix():x for x in (classes/prefix).rglob('*.class')}
        assert overlay, name
        if resources:
            overlay.update({x.relative_to(resources).as_posix():x for x in resources.rglob('*') if x.is_file()})
        with zipfile.ZipFile(out/(name+'.jar'),'w',8) as dest:
            if name != 'FrostTrials':
                with zipfile.ZipFile(mods/(name+'.jar')) as base:
                    for k in sorted(base.namelist()):
                        if k not in overlay and not k.endswith('/') and not (k.startswith(prefix) and k.endswith('.class')):
                            dest.writestr(zipfile.ZipInfo(k),base.read(k),compress_type=8)
            for k,x in sorted(overlay.items()):
                dest.writestr(zipfile.ZipInfo(k),x.read_bytes(),compress_type=8)
        cp.insert(0,out/(name+'.jar'))
        print(name,hashlib.sha256(cp[0].read_bytes()).hexdigest(),flush=True)
    if args.tests:
        sp.run([sys.executable, root/"check_assets.py"],check=True)
        suite=[*sorted((theatre/'checks').glob('*.java')),*sorted((lynx/'boss/tools').glob('*Smoke.java')),
               *sorted((lynx/'mobs/tools/checks').glob('*.java')),*sorted((root/'checks').rglob('*.java'))]
        target=Path(tmp)/'tests'
        cp.insert(0,target)
        compile_java(suite,target)
        for f in suite:
            body=f.read_text(encoding='utf8')
            if not re.search(r'static void main\s*\(',body):continue
            klass=re.search(r'package ([\w.]+);',body)[1]+'.'+f.stem
            print('test',klass,flush=True)
            params=[lynx/'data/hooks.csv'] if klass=='trace.TraceSmoke' else []
            sp.run(['java','-ea','@'+str(Path(tmp)/'cp.args'),klass,*params],check=True)
