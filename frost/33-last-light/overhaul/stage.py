"""Prepare a private W11 play build from the two original authorized archives.
Never update an existing destination, user game profile, archive or save.
"""
import argparse,json,hashlib,sys,shutil,subprocess as sp,zipfile
from pathlib import Path as P

here=P(__file__).resolve().parent
jarNames=('Nocturne.jar','FrostLastLightDecor.jar')
pins={'FrostWar-0.9.13-W11-Guest.mrpack':'a672485480643817640b2fc0141e48fed0537aefbb2ea643e0ae594a6bba4652',
      'FrostWar-0.9.13-W11-Server-Setup.zip':'55f7b86d3cd6bf687ad8ccb7a9d719cd8513603d38304c33163b32cf488f979e'}
def digest(path,method='sha256'):
    with P(path).open('rb') as f:return hashlib.file_digest(f,method).hexdigest()
def require(ok,reason):
    if not ok:raise RuntimeError(reason)
def mrpack(origin,out,jars):
    with zipfile.ZipFile(origin) as old,zipfile.ZipFile(out,'x',zipfile.ZIP_DEFLATED) as new:
        for name in sorted(old.namelist()):
            if name=='modrinth.index.json':
                data=json.loads(old.read(name))
                data['name']='FROST WAR · Стекольщик · D03'
                data['versionId']='0.9.13-W11-D03-local'
                payload=(json.dumps(data,ensure_ascii=False,indent=2)+'\n').encode()
            elif name.startswith('overrides/mods/') and P(name).name in jars:
                payload=jars[P(name).name].read_bytes()
            else:payload=old.read(name)
            new.writestr(zipfile.ZipInfo(name),payload,compress_type=8)
    with zipfile.ZipFile(origin) as old,zipfile.ZipFile(out) as new:
        require(new.testzip() is None and sorted(new.namelist())==sorted(old.namelist()),'guest zip')
        replaced={n for n in new.namelist() if new.read(n)!=old.read(n)}
        require(replaced=={'modrinth.index.json',*('overrides/mods/'+j for j in jars)},replaced)
        for k in jars:
            require(new.read('overrides/mods/'+k)==jars[k].read_bytes(),k)
        return json.loads(new.read('modrinth.index.json'))['files']
def local_launcher(out):
    rt=out/'Server/runtime-return'
    deps=[*sorted((rt/'mods').glob('*.jar')),rt/'libraries/net/neoforged/neoforge/21.1.268/win_args.txt']
    require(len(deps)==25,'Incomplete W11 runtime')
    manifest=''.join(digest(x)+'  '+x.relative_to(rt).as_posix()+'\n' for x in deps)
    (out/'D03-checksums.txt').write_text(manifest,'ascii')
    shutil.copyfile(here/'Start-Glassier.cmd',out/'Start-Glassier.cmd')
    shutil.copyfile(here/'LaunchGlassier.java',out/'LaunchGlassier.java')
def initialize(dist,patch,out,seed,java):
    origin,server=[dist/x for x in pins]
    for name,pin in pins.items():require(digest(dist/name)==pin,'Expected W11 '+name)
    require(not out.exists(),'Use a new empty destination name')
    require(all(p!=out and p not in out.parents for p in (dist,patch,*([seed] if seed else []))),'Use separate folders')
    out.mkdir(parents=True)
    for name in ['BUILD.md','PLAY.md','CHANGELOG.md']:
        shutil.copyfile(here/name,out/name)
    kit=out/'Server'
    with zipfile.ZipFile(server) as z:z.extractall(kit)
    manifest=kit/'SHA256SUMS.txt'
    raw=manifest.read_bytes()
    jars={name:patch/name for name in jarNames}
    sha={k:digest(f) for k,f in jars.items()}
    for k,j in jars.items():
        prev=digest(kit/k).encode()
        require(raw.count(prev)==1,'W11 pin '+k)
        raw=raw.replace(prev,sha[k].encode())
        shutil.copyfile(j,kit/k)
    manifest.write_bytes(raw)
    guest=out/'Glassier-D03-Guest.mrpack'
    files=mrpack(origin,guest,jars)
    meta={'game':'Frost War W11','port':59313,'user_qa_mod':False,
        'base':pins,'mods':sha,'guest':digest(guest)}
    shutil.copyfile(here/'Start-Glassier.ps1',out/'Start-Glassier.ps1')
    (out/'D03-build.json').write_text(json.dumps(meta,indent=2)+'\n','utf8')
    if java:
        path=P(java).resolve()
        require(path.is_file() and path.name.lower()=='java.exe','Expected Java 21')
        (out/'java-local.txt').write_text(str(path)+'\n','utf8')
    if seed:
        # Reuse only the local license status, libraries and the signed-by-hash dependencies.
        # The world is prepared from the W11 archive, never copied from a live server.
        require('eula=true' in (seed/'eula.txt').read_text('utf-8-sig').splitlines(),'Local W11 acceptance not found')
        rt=kit/'runtime-return'
        rt.mkdir()
        (rt/'mods').mkdir()
        for name in ('eula.txt','frost-1211.marker'):shutil.copyfile(seed/name,rt/name)
        shutil.copytree(seed/'libraries',rt/'libraries')
        for f in files:
            path=f['path']
            require(path=='mods/'+P(path).name and digest(seed/path,'sha512')==f['hashes']['sha512'],'Unexpected W11 dependency '+path)
            shutil.copyfile(seed/path,rt/path)
        sp.run([shutil.which('pwsh') or 'powershell','-NonInteractive','-NoProfile','-File',str(out/'Start-Glassier.ps1'),'-PrepareOnly'],cwd=out,check=True)
        for k in jars:require(digest(rt/'mods'/k)==sha[k],k)
        with zipfile.ZipFile(guest) as z:
            names={P(n).name for n in z.namelist() if n.startswith('overrides/mods/')}|{P(f['path']).name for f in files}
            require(len(names)==24 and names=={p.name for p in (rt/'mods').glob('*.jar')},'Unexpected server-only mod')
            for n in z.namelist():
                if n.startswith('overrides/mods/'):require(z.read(n)==(rt/'mods'/P(n).name).read_bytes(),n)
        config=(rt/'server.properties').read_text('utf-8-sig').splitlines()
        require({'server-ip=127.0.0.1','server-port=59313','online-mode=true','enforce-secure-profile=true'}<=set(config),'Loopback')
        local_launcher(out)
        print('PASS 24 matching client/server mods | 127.0.0.1:59313')
    print(guest)
if __name__=='__main__':
    parser=argparse.ArgumentParser()
    parser.add_argument('w11',type=P)
    parser.add_argument('patch',type=P)
    parser.add_argument('out',type=P)
    parser.add_argument('--seed',type=P,help='Fresh prepared local W11 server with accepted EULA, never packaged')
    parser.add_argument('--java',type=P)
    a=parser.parse_args()
    initialize(a.w11.resolve(),a.patch.resolve(),a.out.resolve(),a.seed.resolve() if a.seed else None,a.java)
