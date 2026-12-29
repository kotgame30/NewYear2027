"""Compile against an installed Minecraft 1.21.1 / NeoForge 21.1.268 pair, without running a client."""
from pathlib import Path
import argparse, os, subprocess, tempfile, zipfile


def order(path):
    return path.as_posix().casefold()


def read_entry(path):
    data=path.read_bytes()
    if path.suffix in {'.csv','.tsv','.json','.toml','.txt'}:
        return data.replace(b'\r\n', b'\n')
    return data

src=Path(__file__).resolve().parent
cli=argparse.ArgumentParser()
for name in ('jdk','server','client','mods','out'): cli.add_argument(name,type=Path)
cli.add_argument('--check',action='store_true')
a=cli.parse_args()
neo=Path('net/neoforged/neoforge/21.1.268')
cp=[a.client/neo/'neoforge-21.1.268-client.jar',a.client/'net/minecraft/client/1.21.1-20240808.144430/client-1.21.1-20240808.144430-srg.jar',
    a.server/neo/'neoforge-21.1.268-server.jar',a.server/neo/'neoforge-21.1.268-universal.jar',a.server/'net/minecraft/server/1.21.1-20240808.144430/server-1.21.1-20240808.144430-srg.jar']
cp.extend(x for x in sorted(a.server.rglob('*.jar'),key=order) if not any(t in x.as_posix() for t in ('net/minecraft/server/','neoforged/neoforge/21.1.268')))
cp.extend(x for x in sorted((a.client/'org/lwjgl').rglob('*.jar'),key=order) if 'natives' not in x.name)
cp.extend(x for x in sorted(a.mods.glob('*.jar'),key=order) if not x.name.lower().startswith('frostmarket'))
for mod in ('travelersbackpack','geckolib'):
    if not any(x.name.lower().startswith(mod) for x in cp):
        cp.extend(sorted((a.server.parent/'mods').glob(mod+'*.jar'),key=order))
assert all(f.is_file() for f in cp)
a.out.mkdir(parents=True,exist_ok=True)
with tempfile.TemporaryDirectory(dir=a.out) as temp:
    tmp=Path(temp)
    classes=tmp/'classes'
    arg=tmp/'args.txt'
    files=sorted((src/'src').rglob('*.java'),key=order)
    # The source list may exceed Windows command-line limits in a deep checkout.
    classpath=os.pathsep.join(x.resolve().as_posix() for x in cp)
    arg.write_text('-cp "'+classpath+'"\n'+''.join('"'+x.as_posix()+'"\n' for x in files),encoding='utf8')
    subprocess.run([a.jdk/'bin/javac','--release','21','-encoding','UTF-8','-proc:none','-Xmaxerrs','120','@'+str(arg),'-d',classes],check=True)
    if not a.check:
        with zipfile.ZipFile(a.out/'FrostMarket.jar','w',zipfile.ZIP_DEFLATED) as z:
            for d in (classes,src/'resources'):
                for path in sorted(d.rglob('*'),key=order):
                    if not path.is_file():continue
                    name=path.relative_to(d).as_posix()
                    entry=zipfile.ZipInfo(name,date_time=(2026,12,28,0,0,0))
                    entry.create_system=3
                    entry.external_attr=0o100644<<16
                    z.writestr(entry,read_entry(path),compress_type=zipfile.ZIP_DEFLATED,compresslevel=9)
