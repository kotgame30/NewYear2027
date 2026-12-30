"""Reproducible client/server overlay for the private TracksLab R11 pair. No launcher writes."""
import hashlib,sys,subprocess,os,shutil,json,re,zipfile,tempfile,copy
from pathlib import Path
if not __debug__: raise RuntimeError('Assertions required')
src=Path(__file__).resolve().parents[1]
root=Path(os.environ.get('WINTER_HOME','E:/NewYear2027')).resolve()
stage=Path(os.environ.get('WINTER_LAB','D:/NewYear2027-ForgeLab/R11')).resolve()
release=os.environ.get('WINTER_RELEASE','11')
assert release in ('11','12','13')
season=release!='11'
suffix=release if season else ''
base=Path(os.environ.get('WINTER_BASE',stage/('base'+suffix)))
out=Path(os.environ.get('WINTER_OUT',stage/('build'+suffix)))
lab=root/'TracksLab'
eye='FrostEye-1.0.0.jar'
pack='frostwar_winterforge.zip'
def js(p):return json.loads(Path(p).read_text('utf-8-sig'))
def dump(x):return json.dumps(x,ensure_ascii=False,separators=(',',':'),allow_nan=False).encode('utf-8')
def record(path,o):
    Path(path).write_text(json.dumps(o,ensure_ascii=False,indent=2,sort_keys=True)+'\n','utf8',newline='\n')
cfg=js(src/'tools'/{'11':'base.json','12':'season.json','13':'compass.json'}[release])
def code():
    sources={x.relative_to(src/'java'):x for x in (src/'java').rglob('*.java')}
    if season:sources.update({x.relative_to(src/'season'):x for x in (src/'season').rglob('*.java')})
    return [sources[x] for x in sorted(sources)]
defs=js(src/'assets/weapons.json')
def sha(p):
    with open(p,'rb') as f:return hashlib.file_digest(f,'sha256').hexdigest()
def classpath(jars=base):
    mc=Path(os.environ.get('WINTER_MC',Path(os.environ['APPDATA'])/'.minecraft/libraries'))
    loader=Path(os.environ.get('WINTER_LOADER',root/'CombatLab/test/libraries'))
    cp=[jars/k for k in cfg['baseline']]+[p for p in sorted((lab/'client/mods').glob('*.jar')) if p.name not in cfg['baseline']]
    cp.extend(mc/k for k in cfg['game'])
    cp.extend(loader/k for k in cfg['loader'])
    cp.append(mc/'com/google/guava/guava/32.1.2-jre/guava-32.1.2-jre.jar')
    gl=mc/'org/lwjgl'
    cp.extend(gl/k/'3.3.3'/(k+'-3.3.3.jar') for k in ['lwjgl','lwjgl-opengl','lwjgl-glfw'])
    return list(dict.fromkeys(cp))
def compile_java(files,dest,cp=None):
    if not files:return {}
    dest.mkdir(parents=True,exist_ok=True)
    argfile=dest.parent/(dest.name+'.args')
    argfile.write_text('-encoding UTF-8\n-proc:none\n--release 21\n-g:source,lines\n-cp "'+(';'.join(p.as_posix() for p in cp or classpath()))+'"\n-d "'+dest.as_posix()+'"\n'+'\n'.join('"'+f.as_posix()+'"' for f in files)+'\n','utf8')
    subprocess.run(['javac','-J-Dfile.encoding=UTF-8','-J-XX:ActiveProcessorCount=7','-Xmaxerrs','90','@'+str(argfile)],check=True)
    return {f.relative_to(dest).as_posix():f.read_bytes() for f in dest.rglob('*.class')}
def write(z,name,data):
    zi=zipfile.ZipInfo(name,(2026,12,30,0,0,0))
    zi.create_system=0;zi.external_attr=32
    z.writestr(zi,data,compress_type=zipfile.ZIP_DEFLATED,compresslevel=5)
def package(dest,add,original=None,drop=()):
    """Copy the existing compressed entries directly. No duplicate or superseded local file records."""
    dest.parent.mkdir(parents=True,exist_ok=True)
    tmp=dest.with_name(dest.name+'.tmp')
    with zipfile.ZipFile(tmp,'w')as z:
        if original:
            with zipfile.ZipFile(original)as prev:
                parts=sorted(prev.infolist(),key=lambda i:i.header_offset)
                assert len(parts)==len(prev.NameToInfo)
                for n,item in enumerate(parts):
                    k=item.filename
                    if k in add or k in drop:continue
                    assert not (k.startswith('META-INF/') and k.endswith(('.RSA','.SF','.DSA')))
                    end=parts[n+1].header_offset if n+1<len(parts)else prev.start_dir
                    child=copy.copy(item);child.header_offset=z.fp.tell()
                    prev.fp.seek(item.header_offset);z.fp.write(prev.fp.read(end-item.header_offset))
                    z.filelist.append(child);z.NameToInfo[k]=child
                z.start_dir=z.fp.tell()
        for k,b in sorted(add.items()):
            assert not k.startswith('/') and '..' not in k.split('/') and '\\' not in k
            write(z,k,b)
    os.replace(tmp,dest)
def add_atlas(common,gun):
    """R12 and R13 compile the same seasonal chapter viewer. Use this build's own textures."""
    if not season:return
    sys.path.insert(0,str(src))
    try:
        from atlas9.art import from_readers
    finally:
        sys.path.pop(0)
    sprites=from_readers(common.__getitem__,gun.__getitem__)
    assert len(sprites)==77 and not sprites.keys()&common.keys()
    common.update(sprites)
def production():
    assert not out.resolve().is_relative_to(lab.resolve()) and out.resolve()!=base.resolve()
    out.mkdir(parents=True,exist_ok=True)
    for k,v in cfg['baseline'].items():assert sha(base/k)==v,('Different baseline',k)
    with tempfile.TemporaryDirectory(dir=out,prefix='classes-') as td:
        files=code()
        add=compile_java(files,Path(td)/'compiled')
        assert all(k.startswith('fw/aware/')for k in add)
        print('Java',len(files),'sources',len(add),'classes',flush=True)
        from factory import resources
        with zipfile.ZipFile(base/eye)as orig:
            import classcheck
            classcheck.overlays(orig,add,release)
            common,gun=resources(src,orig,defs,dump)
            add_atlas(common,gun)
            if season:
                sys.path.insert(0,str(src))
                try:
                    from scene10.bake10 import build as scene_assets
                finally:
                    sys.path.pop(0)
                common.update(scene_assets(lambda key:common[key] if key in common else orig.read(key)))
            assert not common.keys()&add.keys()
            add.update(common)
            remove={k for k in orig.namelist() if '$' in k and k.endswith('.class') and k.split('$')[0]+'.class' in add and k not in add}
            assert classcheck.RETIRED<=set(orig.namelist())
            remove.update(classcheck.RETIRED)
            assert remove==classcheck.RETIRED,remove
        package(out/eye,add,base/eye,remove)
        package(out/pack,gun)
        meta={'release':release,'base':cfg['baseline'],'original':sha(base/eye),'installed':{k:sha(out/k) for k in (eye,pack)},
              'entries':sorted(add),'deleted':sorted(remove),'guns':sorted(gun)}
        record(out/'build.json',meta)
        print(len(add),'entries,',len(gun),'gun assets',meta['installed'])
if __name__=='__main__':production()
