"""Compile on Long Night. Optionally install only the R13 delta over the verified R12 + Winter Forge runtime."""
from rates import *
from pathlib import Path
import argparse,zipfile,subprocess,hashlib,shutil,os,tempfile,shlex
HERE=Path(__file__).resolve().parent
LAB=HERE.parents[2]/'EyeLab/Points/SeasonR12'
TRACKS=HERE.parents[2]/'TracksLab'
JARS={'northatlas':'FrostNorthernAtlas.jar','fw/aware':'FrostEye-1.0.0.jar','fw/trials':'FrostTrials.jar'}
def sha(f):
    with open(f,'rb') as fd:return hashlib.file_digest(fd,'sha256').hexdigest()
def save(f,data):
    f.parent.mkdir(parents=True,exist_ok=True)
    f.write_text(data,encoding='utf8')
def javac(dest,cp,files):
    dest.mkdir(parents=True,exist_ok=True)
    args=dest.parent/(dest.name+'.args')
    opts=['--release','21','-encoding','UTF-8','-proc:none','-g','-cp',cp,'-d',dest]+list(files)
    save(args,'\n'.join('"'+str(x).replace('\\','/')+'"' for x in opts))
    subprocess.run(['javac','-J-Dfile.encoding=UTF-8','@'+str(args)],check=True)
def main():
    parser=argparse.ArgumentParser()
    parser.add_argument('--base',type=Path,default=LAB/'baseline')
    parser.add_argument('--mods',type=Path,default=TRACKS/'client/mods')
    parser.add_argument('--out',type=Path,default=LAB/'build')
    parser.add_argument('--qa',action='store_true')
    parser.add_argument('--installed',type=Path,help='Read-only release R12 mods with Winter Forge. Retain all parallel edits.')
    parser.add_argument('--compile',action='store_true')
    args=parser.parse_args();base=args.base.resolve();out=args.out.resolve()
    if out in [args.mods.resolve(),base]:raise ValueError('Use a staging folder')
    sums=json.loads((HERE/'base.json').read_text('utf8'))
    for f,expected in sums.items():
        if sha(base/f)!=expected:raise ValueError('Changed upstream '+f)
    if args.installed:
        if out==args.installed.resolve():raise ValueError("Use a staging folder")
        for f,expected in json.loads((HERE/'r12-overlay.json').read_text('utf8')).items():
            if sha(args.installed/f)!=expected:raise ValueError("Unreviewed change in "+f)
    if sha(args.mods/'Frost-Private-Antique-Atlas-0.9.0.jar')!='c291260ca244eab5db20da8060538368a3a02762b35ecd6ff822ccc9d4051e98':
        raise ValueError('Check the installed field atlas API before building the map adapter')
    with zipfile.ZipFile(base/JARS['fw/aware']) as ar:tree,books,nodes=pricebook(ar)
    with tempfile.TemporaryDirectory(dir=out.parent,prefix='season-build-')as scratch:
        tmp=Path(scratch);prod=tmp/'main';src=HERE/'src'
        gen=tmp/'generated'/'northatlas/SeasonRates.java'
        save(gen,java_rates(nodes))
        upstream=(base/'eye.cp').read_text('utf-8-sig').split('"')[1].split(';')
        deps=[base/name for name in sums]+[q for q in args.mods.glob('*.jar') if q.name not in sums]+[Path(q) for q in upstream if '/libraries/' in q.replace('\\','/') and Path(q).exists()]
        with zipfile.ZipFile(next(args.mods.glob('create-*.jar'))) as cr:
            for n in cr.namelist():
                if n.startswith('META-INF/jarjar/') and n.endswith('.jar'):
                    path=out/'libraries'/Path(n).name
                    path.parent.mkdir(parents=True,exist_ok=True)
                    path.write_bytes(cr.read(n));deps.append(path)
        cp=os.pathsep.join(str(q)for q in deps)
        javac(prod,cp,[gen]+sorted(src.rglob('*.java')))
        out.mkdir(parents=True,exist_ok=True)
        for folder in ('main','qa'):
            if (out/folder).is_dir() and (out/'.season-output').exists():shutil.rmtree(out/folder)
        save(out/'.season-output','generated')
        shutil.copytree(prod,out/'main',dirs_exist_ok=True)
        save(out/'SeasonRates.java',gen.read_text('utf8'))
        save(out/'cp.txt',str(out/'main')+';'+cp)
        save(out/'nodes.json',fmt(nodes))
        save(out/'books.json',fmt(books))
        if args.qa and list((HERE/'qa').rglob('*.java')):
            javac(out/'qa',str(prod)+os.pathsep+cp,sorted((HERE/'qa').rglob('*.java')))
        if args.compile:return
        build={}
        for prefix,name in JARS.items():
            mods={p.relative_to(prod).as_posix():p.read_bytes()for p in (prod/prefix).rglob('*.class')}
            if args.installed:
                names13={'northatlas':{'Season','SkillData'},'fw/trials':set(),
                         'fw/aware':{'SeasonPage','SeasonProgress','FieldCompass','SurveyRoute','Loadout','mixin/FieldBearing'}}[prefix]
                mods={k:v for k,v in mods.items() if k[len(prefix)+1:-6].split('$')[0] in names13}
                assert {k[len(prefix)+1:-6].split('$')[0] for k in mods}==names13
            tops={s[:-6] for s in mods if '$' not in s}
            if prefix=='fw/aware' and not args.installed:
                mods.update({TREE:fmt(tree).encode(),BOOKS:fmt(books).encode()})
                for f in (HERE/'assets').rglob('*'):
                    if f.is_file():mods[f.relative_to(HERE).as_posix()]=f.read_bytes()
            updated=tmp/name;origin=(args.installed or base)/name
            if args.installed and not mods:
                shutil.copyfile(origin,updated)
                os.replace(updated,out/name)
                build[name]=sha(out/name)
                continue
            with zipfile.ZipFile(origin)as ar:
                names=ar.namelist()
                if prefix=='fw/aware':
                    mix=json.loads(ar.read('frosteye.mixins.json'))
                    if not args.installed:mix['mixins']+=['SeasonBrewingInput','SeasonBrewingOutput']
                    mix['client'].append('FieldBearing')
                    mods['frosteye.mixins.json']=fmt(mix).encode()
                assert not any(n.upper().endswith(('.RSA','.SF','.DSA')) for n in names)
                for n,data in list(mods.items()):
                    if n.startswith('assets/') and '/lang/' in n and n in names:
                        mods[n]=fmt({**json.loads(ar.read(n)),**json.loads(data)}).encode()
                # Copy unchanged local records byte-for-byte, so both streaming and central-directory
                # readers see exactly one copy of each entry, with no stale embedded class definitions.
                import copy
                with zipfile.ZipFile(updated,'w',compression=zipfile.ZIP_DEFLATED,compresslevel=5)as z:
                    entries=sorted(ar.infolist(),key=lambda i:i.header_offset)
                    for i,e in enumerate(entries):
                        if e.filename in mods or e.filename.endswith('.class') and e.filename.split('$')[0] in tops:continue
                        stop=entries[i+1].header_offset if i+1<len(entries) else ar.start_dir
                        ar.fp.seek(e.header_offset);data=ar.fp.read(stop-e.header_offset)
                        duplicate=copy.copy(e);duplicate.header_offset=z.fp.tell()
                        z.fp.write(data);z.filelist.append(duplicate);z.NameToInfo[e.filename]=duplicate
                    z.start_dir=z.fp.tell()
                    for n,data in sorted(mods.items()):
                        info=zipfile.ZipInfo(n,(2026,12,30,0,0,0));info.compress_type=zipfile.ZIP_DEFLATED
                        z.writestr(info,data)
            with zipfile.ZipFile(updated)as z:
                assert len(z.namelist())==len(set(z.namelist()))
                assert all(z.read(k)==v for k,v in mods.items())
                if os.environ.get('FW_FULL_VERIFY'):assert not z.testzip()
            os.replace(updated,out/name)
            build[name]=sha(out/name);print(name,len(mods),build[name][:16])
        save(out/'checksums.json',fmt(build))
if __name__=='__main__':main()
