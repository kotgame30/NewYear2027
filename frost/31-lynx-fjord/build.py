from pathlib import Path as P
import sys,zipfile,subprocess,tempfile,os,hashlib
root=P(__file__).resolve().parent
jdk,base,out=map(lambda x:P(x).resolve(),sys.argv[1:4])
mc=P(os.environ['APPDATA'])/'.minecraft/libraries'
neo=mc/'net/neoforged/neoforge/21.1.268'
rt=base/'runtime-theatre'
cp=[neo/'neoforge-21.1.268-client.jar',neo/'neoforge-21.1.268-universal.jar',mc/'net/minecraft/client/1.21.1-20240808.144430/client-1.21.1-20240808.144430-srg.jar',rt/'mods/geckolib-neoforge-1.21.1-4.9.6.jar']
cp.extend(x for x in (rt/'libraries').rglob('*.jar') if not any(t in x.as_posix() for t in ('net/minecraft/server/','neoforged/neoforge/21.1.268')))
cp.extend(x for x in (mc/'org/lwjgl').rglob('*.jar') if 'natives' not in x.name)
out.mkdir(exist_ok=True,parents=True)
cache=P(tempfile.mkdtemp(dir=out))
def compile(name,src):
    classes=cache/name
    classes.mkdir()
    args=cache/'cp.args'
    args.write_text('-cp "'+os.pathsep.join(x.as_posix() for x in cp)+'"',encoding='utf8')
    subprocess.run([jdk/'javac.exe','--release','21','-encoding','UTF-8','-proc:none','@'+str(args),'-d',classes,*src],check=True)
    cp.insert(0,classes)
    args.write_text('-cp "'+os.pathsep.join(x.as_posix() for x in cp)+'"',encoding='utf8')
    return classes
for name,src,res in [('BlueTrace','src/java','src/resources'),('FrostLynx','boss/src','boss/resources'),('FrostLynxLab','mobs/src/java','mobs/src/resources'),('FrostNorth','north/src','north/resources')]:
    classes=compile(name,(root/src).rglob('*.java'))
    with zipfile.ZipFile(out/(name+'.jar'),'w',8) as z:
        for folder in (classes,root/res):
            for x in sorted(folder.rglob('*')):
                if x.is_file():z.write(x,x.relative_to(folder).as_posix())
atlas='FrostNorthernAtlas.jar'
assert hashlib.sha256((base/atlas).read_bytes()).hexdigest().upper()=='D1971E0E98EAB73492AE1EA83F3476C3EB2EB1D4E7E2063BCD93E933880E8A17'
cp.insert(0,base/atlas)
classes=compile('atlas',[root.parent/'21-wide-atlas/atlas/ui/AtlasScreen.java'])
with zipfile.ZipFile(base/atlas) as a,zipfile.ZipFile(out/atlas,'w') as b:
    for k in a.infolist():
        b.writestr(k,(classes/k.filename).read_bytes() if k.filename=='northatlas/AtlasScreen.class' else a.read(k))
tests=[root/'boss/tools'/(x+'Smoke.java') for x in ['Combat','Travel','Projection','Night']]
compile('tests',tests)
for t in tests: subprocess.run([jdk/'java.exe','@'+str(cache/'cp.args'),'fw.lynx.'+t.stem],check=True)

cp[:0]=[root/'mobs/src/resources',root/'src/resources']
mobtests=sorted((root/'mobs/tools/checks').glob('*.java'))
compile('more_tests',[root/'boss/tools/TraceSmoke.java',*mobtests])
for t in mobtests:
    subprocess.run([jdk/'java.exe','-ea','@'+str(cache/'cp.args'),'fw.lynxlab.'+t.stem],check=True)
subprocess.run([jdk/'java.exe','-ea','@'+str(cache/'cp.args'),'trace.TraceSmoke',root/'data/hooks.csv'],check=True)
