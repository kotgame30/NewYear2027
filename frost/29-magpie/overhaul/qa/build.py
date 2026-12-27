"""Theatre-only build against unmodified W11 jars. Run at the checkout root."""
from pathlib import Path
import tempfile, hashlib, subprocess, zipfile, os, sys
HERE=Path(__file__).resolve().parent
if not __debug__ or Path.cwd().resolve()!=HERE.parents[3]:
    raise SystemExit('Run from this isolated checkout root with Python checks enabled')
BASE=HERE.parents[1]
RT=Path('runs/server').resolve()
LIB=Path(os.environ['APPDATA'])/'.minecraft/libraries'
NEO=LIB/'net/neoforged/neoforge/21.1.268'
OUT=Path('runs/build').resolve()
ORIG=Path('runs/before/FrostTheatre.jar').resolve()
PORT=39312  # Outside the Windows ephemeral range, local bind only.
PLAY_ONLY=RT/'theatre.play'
def disposable():
    if RT!=HERE.parents[3]/'runs/server' or not (RT/'magpie.qa').is_file() or PLAY_ONLY.exists():
        raise SystemExit('This is not a disposable QA server. Use a new isolated checkout.')
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def compile_java(files,classes,extra=()):
    deps=[*extra,NEO/'neoforge-21.1.268-client.jar',NEO/'neoforge-21.1.268-universal.jar',
          LIB/'net/minecraft/client/1.21.1-20240808.144430/client-1.21.1-20240808.144430-srg.jar']
    deps.extend(p for p in (RT/'libraries').rglob('*.jar') if not any(k in p.as_posix() for k in ('net/minecraft/server/','neoforged/neoforge/21.1.268')))
    deps.extend(p for p in (LIB/'org/lwjgl').rglob('*.jar') if 'natives' not in p.name)
    deps.extend(p for p in (RT/'mods').glob('*.jar') if p.name not in ('FrostTheatre.jar','MagpieQA.jar'))
    arg=classes.parent/'lib.args'
    arg.write_text('-cp "'+os.pathsep.join(p.as_posix() for p in deps)+'"',encoding='utf8')
    subprocess.run(['javac','-J-XX:ActiveProcessorCount=4','--release','21','-proc:none','-encoding','UTF-8','@'+str(arg),'-d',classes,*sorted(files)],check=True)
    return arg
def write(z,name,data):
    z.writestr(zipfile.ZipInfo(name),data,compress_type=8)
def theatre(folder):
    assert sha(ORIG)=='d3ddf4c6fb8555c71e216b92b6d7015e440b1bf66721753bc5bd30a8e1656df2'
    classes=folder/'out'
    compile_java((BASE/'theatre/src').rglob('*.java'),classes)
    res=BASE/'theatre/resources'
    # Only expose an artifact after all integrity checks have passed.
    jar=folder/ORIG.name
    with zipfile.ZipFile(ORIG) as original,zipfile.ZipFile(jar,'w') as z:
        files={p.relative_to(root).as_posix():p for root in (classes,res) for p in root.rglob('*') if p.is_file()}
        for name in sorted(original.namelist()):
            if name not in files and not name.startswith('fw/theatre/') and not name.endswith('/'):write(z,name,original.read(name))
        for name,p in sorted(files.items()):
            data=p.read_bytes()
            if p.suffix in ('.toml','.json','.mcmeta','.tsv','.trace','.txt'):
                data=data.replace(b'\r\n',b'\n')
                if name in original.namelist() and original.read(name).replace(b'\r\n',b'\n')==data:data=original.read(name)
            write(z,name,data)
    with zipfile.ZipFile(ORIG) as a,zipfile.ZipFile(jar) as b:
        for name in ('snow.bin.gz','snow.tsv','casting.tsv','fw/theatre/Trophies.class','fw/theatre/Encore.class'):
            assert a.read(name)==b.read(name),name
        # The glow is a separate layer. Never replace a W11 fixture, texture, or animation.
        retained=[name for name in a.namelist() if name.endswith(('.png','.trace','.rig'))]
        assert len(retained)==19
        for name in retained:assert a.read(name)==b.read(name),name
    src=BASE/'theatre/src/fw/theatre/StageCache.java'
    old=src.read_text('utf8').replace('w.getSeed()^SnowPlay.stockKey(prop.getBlockPos()).asLong()','w.getSeed()^prop.getBlockPos().asLong()')
    assert hashlib.sha256(old.encode('utf8')).hexdigest()=='2dcaf974e3574f2b768aec01dc04a2a5fb3dec7a5dbf2d1b64a993cd2e721764'
    final=OUT/ORIG.name
    os.replace(jar,final)
    print(sha(final),final)
    return final
def qa(folder,tag):
    classes=folder/'audit'
    src=HERE/tag
    compile_java(list(src.rglob('*.java')),classes,[ORIG])
    with zipfile.ZipFile(folder/(tag+'.jar'),'w') as z:
        for f in classes.rglob('*.class'):write(z,f.relative_to(classes).as_posix(),f.read_bytes())
        write(z,'META-INF/neoforge.mods.toml',b'''modLoader="javafml"
loaderVersion="[4,)"
license="Private QA"
[[mods]]
modId="magpieqa"
version="1.0"
displayName="Magpie isolated QA"
''')
    os.replace(folder/(tag+'.jar'),OUT/(tag+'.jar'))
if __name__=='__main__':
    if not __debug__ or RT!=HERE.parents[3]/'runs/server' or not (RT/'magpie.qa').is_file():
        raise SystemExit('Run at isolated checkout root, after stage.py init, without -O')
    if len(sys.argv)>1 and sys.argv[1:] not in (['client'],['dedicated']):
        raise SystemExit('build.py [client|dedicated]')
    OUT.mkdir(parents=True,exist_ok=True)
    with tempfile.TemporaryDirectory(dir=OUT) as tmp:
        folder=Path(tmp)
        if len(sys.argv)>1:qa(folder,sys.argv[1])
        else:theatre(folder)
