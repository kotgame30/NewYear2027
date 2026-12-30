"""Build the standalone integration against the actual installed NeoForge pair. No QA classes or other mods are bundled."""
import argparse, os, subprocess, tempfile, zipfile, hashlib
from pathlib import Path
src=Path(__file__).resolve().parents[1]
# Canonical resource line endings, including on Windows after an autocrlf checkout.
WINDOWS_TEXT={'pack.mcmeta','route.properties','META-INF/neoforge.mods.toml',
    'assets/frostdeath/blockstates/cairn.json','assets/frostdeath/blockstates/counter.json',
    *('assets/frostdeath/models/block/'+n+'.json' for n in ('cairn','counter','parcel'))}
def resource(path,name):
    data=path.read_bytes()
    if path.suffix in ('.json','.toml','.rules','.mcmeta','.properties','.txt'):
        data=data.replace(b'\r\n',b'\n')
        if name in WINDOWS_TEXT:data=data.replace(b'\n',b'\r\n')
    return data
def jars(c,s):
    def one(base,name):
        matches=list(base.rglob(name))
        if len(matches)!=1:
            raise RuntimeError(f"Expected one {name} in {base}")
        return matches[0]
    core=[one(c,"neoforge-21.1.268-client.jar"),one(c,"client-1.21.1-*-srg.jar"),
          one(s,"neoforge-21.1.268-server.jar"),one(s,"neoforge-21.1.268-universal.jar"),
          one(s,"server-1.21.1-*-srg.jar")]
    return [*core,*(k for k in sorted(s.rglob("*.jar")) if k not in core),
            *(k for k in sorted((c/'org/lwjgl').rglob("*.jar")) if "natives" not in k.name)]
def compile_jar(jdk,cp,files,folders,target):
    target.parent.mkdir(parents=True,exist_ok=True)
    with tempfile.TemporaryDirectory(dir=target.parent) as tmp:
        tmp=Path(tmp)
        classes=tmp/"classes";classes.mkdir()
        args=tmp/"inputs.txt"
        path=os.pathsep.join(str(j.resolve().as_posix()) for j in cp)
        if any('"' in str(p) or '\n' in str(p) for p in cp+list(files)):
            raise ValueError("Unsupported class path character")
        args.write_text('\n'.join(['--release','21','-encoding','UTF-8','-proc:none','-cp','"'+path+'"','-d',
                                   '"'+classes.resolve().as_posix()+'"',*['"'+f.resolve().as_posix()+'"' for f in files]]),encoding="utf-8")
        javac=jdk/'bin'/('javac.exe' if os.name=='nt' else 'javac')
        subprocess.run([javac,'-J-XX:ActiveProcessorCount=4','-J-Xmx1050m','-J-Dfile.encoding=UTF-8','@'+str(args)],check=True)
        with zipfile.ZipFile(tmp/'new.jar','w') as archive:
            for d in [classes,*folders]:
                for f in sorted(d.rglob('*'),key=lambda p:tuple(part.lower() for part in p.parts)):
                    if f.is_file():
                        name=f.relative_to(d).as_posix()
                        if name in archive.NameToInfo or f.is_symlink():raise ValueError(name)
                        if d==classes and target.name=='FrostDeath.jar' and not name.startswith('frostdeath/'):
                            raise ValueError("A compile-time declaration leaked into the runtime")
                        i=zipfile.ZipInfo(name,(2026,12,28,0,0,0))
                        i.create_system=0
                        archive.writestr(i,resource(f,i.filename),zipfile.ZIP_DEFLATED)
        os.replace(tmp/'new.jar',target)
    print(target.name,hashlib.sha256(target.read_bytes()).hexdigest())
if __name__=="__main__":
    p=argparse.ArgumentParser()
    for flag in ['jdk','client','server','corpse','travel','union','tacz','output']:p.add_argument('--'+flag,type=Path,required=True)
    p.add_argument('--cash-api',type=Path,help="Optional actual API 1 file for independent verification")
    p.add_argument('--example',action='store_true',help="Also compile and exercise the separate skill subscriber")
    a=p.parse_args()
    if hashlib.sha256(a.corpse.read_bytes()).hexdigest()!='3733d86452b9ac572e924c2946e15e6b7052cc8fc990911f1c79b36ac3651b9f':
        raise ValueError("Expected the pinned, unmodified Corpse NeoForge 1.21.1-1.1.22")
    cp=jars(a.client,a.server)+[a.corpse,a.travel,a.union,a.tacz]
    for f in [*cp,*([a.cash_api] if a.cash_api else [])]:
        if not f.is_file():raise FileNotFoundError(f)
    a.output.mkdir(parents=True,exist_ok=True)
    artifact=a.output/'FrostDeath.jar'
    with tempfile.TemporaryDirectory(dir=a.output) as scratch:
        signature=a.cash_api
        if not signature:
            signature=Path(scratch)/'signature-only.jar'
            compile_jar(a.jdk,[],[src/'compileOnly/fw/market/api/CashDesk.java'],[],signature)
        compile_jar(a.jdk,[*cp,signature],sorted((src/'src').rglob('*.java')),[src/'resources'],artifact)
        if a.example:
            demo=Path(scratch)/'observer.jar'
            compile_jar(a.jdk,[*cp,artifact],sorted((src/'example').glob('*.java')),[],demo)
            java=a.jdk/'bin'/('java.exe' if os.name=='nt' else 'java')
            classpath=os.pathsep.join(str(p.resolve()) for p in [artifact,demo,*cp])
            options=Path(scratch)/'example.args'
            options.write_text('-cp\n"'+classpath.replace(chr(92),'/')+'"\nexample.RouteObserverCheck\n',encoding='utf-8')
            subprocess.run([java,'-Dfile.encoding=UTF-8','@'+str(options)],check=True)
