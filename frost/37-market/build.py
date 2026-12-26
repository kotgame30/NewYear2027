"""Compile against an installed Minecraft 1.21.1 / NeoForge 21.1.268 pair, without running a client."""
import argparse, os, subprocess, tempfile, zipfile
from pathlib import Path
src=Path(__file__).resolve().parent
cli=argparse.ArgumentParser()
for name in ('jdk','server','client','mods','out'): cli.add_argument(name,type=Path)
cli.add_argument('--check',action='store_true')
a=cli.parse_args()
neo=Path('net/neoforged/neoforge/21.1.268')
cp=[a.client/neo/'neoforge-21.1.268-client.jar',a.client/'net/minecraft/client/1.21.1-20240808.144430/client-1.21.1-20240808.144430-srg.jar',
    a.server/neo/'neoforge-21.1.268-server.jar',a.server/neo/'neoforge-21.1.268-universal.jar',a.server/'net/minecraft/server/1.21.1-20240808.144430/server-1.21.1-20240808.144430-srg.jar']
cp.extend(x for x in sorted(a.server.rglob('*.jar')) if not any(t in x.as_posix() for t in ('net/minecraft/server/','neoforged/neoforge/21.1.268')))
cp.extend(x for x in (a.client/'org/lwjgl').rglob('*.jar') if 'natives' not in x.name)
cp.extend(x for x in a.mods.glob('*.jar') if not x.name.lower().startswith('frostmarket'))
cp.extend(x for mod in ('travelersbackpack','geckolib') for x in (a.server.parent/'mods').glob(mod+'*.jar') if x not in cp)
assert all(f.is_file() for f in cp)
a.out.mkdir(parents=True,exist_ok=True)
with tempfile.TemporaryDirectory(dir=a.out) as temp:
    tmp=Path(temp)
    classes=tmp/'classes'
    arg=tmp/'args.txt'
    files=sorted((src/'src').rglob('*.java'))
    arg.write_text('-cp "'+os.pathsep.join(x.resolve().as_posix() for x in cp)+'"',encoding='utf8')
    subprocess.run([a.jdk/'bin/javac','--release','21','-encoding','UTF-8','-proc:none','-Xmaxerrs','120','@'+str(arg),'-d',classes,*files],check=True)
    if not a.check:
        with zipfile.ZipFile(a.out/'FrostMarket.jar','w',zipfile.ZIP_DEFLATED) as z:
            for d in (classes,src/'resources'):
                for path in sorted(d.rglob('*')):
                    if path.is_file(): z.write(path,path.relative_to(d).as_posix())
