"""Build the two Last Light mods only. Requires W11, Python >=3.11 and JDK 21."""
from pathlib import Path as P
from zipfile import ZipFile, ZipInfo
import os, subprocess as sp, tempfile, argparse, json, hashlib
here=P(__file__).resolve().parent
src=here.parent
lock=json.loads((here/'baseline.json').read_text('utf8'))['hashes']
def cp(rt,lib):
    neo=lib/'net/neoforged/neoforge/21.1.268'
    files=[neo/'neoforge-21.1.268-client.jar',neo/'neoforge-21.1.268-universal.jar',
           lib/'net/minecraft/client/1.21.1-20240808.144430/client-1.21.1-20240808.144430-srg.jar']
    files+=[x for x in sorted((rt/'libraries').rglob('*.jar')) if not any(t in x.as_posix() for t in ('net/minecraft/server/','neoforged/neoforge/21.1.268'))]
    files+=[x for x in sorted((lib/'org/lwjgl').rglob('*.jar')) if 'natives' not in x.name]
    files+=sorted((rt/'mods').glob('*.jar'))
    for f in files:
        if not f.is_file():raise FileNotFoundError(f)
    return files
def compile_java(files,libs,d):
    args=d/'compile.args'
    args.write_text('-cp "'+os.pathsep.join(x.as_posix() for x in libs)+'"',encoding='utf8')
    sp.run(['javac','--release','21','-encoding','UTF-8','-proc:none','@'+str(args),'-d',d,*files],check=True)
    return args
def digest(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def build(rt,out,lib):
    if rt==out or rt in out.parents:raise ValueError('Use separate output directory')
    out.mkdir(exist_ok=True,parents=True)
    units={'Nocturne':('ll','fw/ll/','fwnocturne'),'FrostLastLightDecor':('decor','fw/orangery/','fwlastlightdecor')}
    with tempfile.TemporaryDirectory(dir=out) as folder:
        d=P(folder)
        libs=cp(rt,lib)
        for jar in [*units,'FrostTrials']:
            name=f'mods/{jar}.jar'
            if digest(rt/name)!=lock[name]:raise ValueError('Expected original W11 '+name)
        compile_java([f for source,_,_ in units.values() for f in sorted((src/'src'/source).glob('*.java'))],libs,d)
        import collection,rigging
        rigging.build(rt/'mods/Nocturne.jar',d/'generated/assets/fwnocturne')
        collection.build(rt/'mods/FrostLastLightDecor.jar',d/'generated/assets/fwlastlightdecor')
        from lanterns import positions
        (d/'generated/assets/fwlastlightdecor/lanterns.txt').write_bytes(positions(rt/'Frost1211'))
        for jar,(_,prefix,namespace) in units.items():
            name=jar+'.jar'
            overlay={x.relative_to(d).as_posix():x.read_bytes() for x in (d/prefix).rglob('*.class')}
            for root in [here/'resources',d/'generated']:
                for f in (root/'assets'/namespace).rglob('*'):
                    if not f.is_file():continue
                    data=f.read_bytes()
                    # The verified Windows W11 build stored subtitles and sounds.json
                    # with CRLF. Keep their jar bytes stable after a fresh Git archive.
                    if root==here/'resources' and f.suffix in ('.json','.txt'):
                        data=data.replace(b'\r\n',b'\n')
                        if f.suffix=='.json':data=data.replace(b'\n',b'\r\n')
                    overlay[f.relative_to(root).as_posix()]=data
            with ZipFile(rt/'mods'/name) as z,ZipFile(out/name,'w',8) as w:
                if jar=='Nocturne':
                    config='fwnocturne.approach.json'
                    meta='META-INF/neoforge.mods.toml'
                    overlay[config]=(here/'resources'/config).read_bytes().replace(b'\r\n',b'\n')
                    overlay[meta]=z.read(meta)+b'\n[[mixins]]\nconfig="fwnocturne.approach.json"\n'
                for k in sorted(z.namelist()):
                    if k not in overlay and not k.endswith('/') and not k.startswith(prefix):w.writestr(ZipInfo(k),z.read(k),compress_type=8)
                for k,v in sorted(overlay.items()):w.writestr(ZipInfo(k),v,compress_type=8)
            print(name,digest(out/name))
if __name__=='__main__':
    p=argparse.ArgumentParser()
    p.add_argument('runtime',type=P)
    p.add_argument('output',type=P)
    p.add_argument('--client',type=P,default=P(os.environ.get('APPDATA','~'))/'.minecraft/libraries')
    args=p.parse_args()
    build(args.runtime.resolve(),args.output.resolve(),args.client.resolve())
