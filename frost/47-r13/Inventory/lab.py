from pathlib import Path
import os,json,re,subprocess as sp,shutil,sys,zipfile,time
base=Path(__file__).resolve().parent
game=base.parent/'client'
lab=base.parents[1]/'EyeLab/Points'
source=lab/'AlchemyR3/work/Client'
mc=Path(os.environ['APPDATA'])/'.minecraft'
records=json.loads((base/'mods.lock.json').read_text('utf8'))
def compile_jar(src,out,extra=()):
    cls=out.parent/(out.stem+'_classes')
    cls.mkdir(parents=True,exist_ok=False)
    cp=(lab/'compile.cp').read_text('utf-8-sig').strip().split('"')[1].split(';')
    cp=[x for x in cp if '/libraries/' in x]
    lw=mc/'libraries/org/lwjgl'
    cp += [str(lw/k/'3.3.3'/(k+'-3.3.3.jar')) for k in ['lwjgl','lwjgl-opengl','lwjgl-glfw']]
    cp += [str(base/'cache'/r['file']) for r in records]+list(map(str,extra))
    args=out.parent/(out.stem+'.cp')
    args.write_text('-cp "'+';'.join(cp).replace('\\','/')+'"','utf8')
    sp.run(['javac','--release','21','-proc:none','-encoding','UTF-8','@'+str(args),'-d',str(cls),*sorted(src.glob('**/*.java'))],check=True)
    with zipfile.ZipFile(out,'w',compression=zipfile.ZIP_DEFLATED) as z:
        for directory in [cls,src/'res']:
            for p in sorted(directory.rglob('*')):
                if p.is_file():
                    info=zipfile.ZipInfo(p.relative_to(directory).as_posix(),(2026,12,30,0,0,0))
                    z.writestr(info,p.read_bytes(),compress_type=zipfile.ZIP_DEFLATED)
def make_game(run,custom,live=False,stock=False):
    work=run/'client'
    work.mkdir(parents=True)
    if stock:
        with zipfile.ZipFile(base/'dist/FrostWar-TracksLab-Inventory.mrpack') as z:
            manifest=json.loads(z.read('modrinth.index.json'))
            for name in z.namelist():
                if name.startswith('overrides/') and not name.endswith('/'):
                    target=work/name.removeprefix('overrides/')
                    assert target.resolve().is_relative_to(work)
                    target.parent.mkdir(parents=True,exist_ok=True)
                    target.write_bytes(z.read(name))
            import hashlib
            for mod in manifest['files']:
                dest=work/mod['path']
                orig=next(p for p in [base/'cache'/dest.name,base.parents[1]/'CombatLab/rebuild-mods'/dest.name] if p.is_file())
                assert hashlib.sha512(orig.read_bytes()).hexdigest()==mod['hashes']['sha512']
                shutil.copyfile(orig,dest)
    else:
        for entry in ['mods','config','defaultconfigs','resourcepacks','tacz']:
            shutil.copytree(game/entry,work/entry)
        for f in ['options.txt','mobspots.csv','north.csv','hooks.csv']:
            shutil.copy2(game/f,work/f)
        if not live:
            for r in records:
                shutil.copyfile(base/'cache'/r['file'],work/'mods'/r['file'])
            if (base/'overlay').exists():
                shutil.copytree(base/'overlay',work,dirs_exist_ok=True)
            if custom:
                compile_jar(base/'src',run/'FrostInventory-1.0.0.jar')
                shutil.copy2(run/'FrostInventory-1.0.0.jar',work/'mods')
    if not os.getenv('QA_PLAIN'):
        compile_jar(base/os.getenv('QA_SUITE', 'qa' if custom else 'smoke'),run/'InventoryProbe.jar',[work/'mods/FrostInventory-1.0.0.jar'])
        shutil.copyfile(run/'InventoryProbe.jar',work/'mods'/'InventoryProbe.jar')
    options=(work/'options.txt').read_text('utf-8-sig')
    if stock:
        options+='tutorialStep:none\nonboardAccessibility:false\nsoundCategory_master:0.0\n'
    for key,v in [('renderDistance',4),('simulationDistance',5),('maxFps',60),('enableVsync','false'),('guiScale',int(os.getenv('QA_SCALE','3'))),('pauseOnLostFocus','false')]:
        options=re.sub('(?m)^'+key+':.*\n?', '', options).strip()+'\n'+key+':'+str(v)+'\n'
    (work/'options.txt').write_text(options,'utf8')
    prefix=(source/'demo.args').read_text('utf-8-sig').split('"--demo"')[0]
    assert '--launchTarget' in prefix and 'accessToken' not in prefix and '--gameDir' not in prefix
    args=['--demo','--username','InventoryQA','--accessToken','0','--version','neoforge-21.1.268','--gameDir',work.as_posix(),'--assetsDir',(mc/'assets').as_posix(),'--assetIndex','17','--width',os.getenv('QA_WIDTH','1440'),'--height',os.getenv('QA_HEIGHT','840')]
    (work/'qa.args').write_text(prefix+'\n'+'\n'.join('"'+s+'"' for s in args)+'\n','utf8')
    # A disposable QA world only, no user saves or credentials
    original=source/'saves/PointsQA1'
    save=work/'saves/InventoryTest'
    save.mkdir(parents=True)
    for name in 'level.dat data datapacks serverconfig lucky-integrated.nbt lucky-integrated.properties lucky-sites.tsv fjord.campaign frost-market.nbt frost-outer-lucky.tsv white-forest.campaign'.split():
        f=original/name
        if f.is_file():shutil.copy2(f,save/name)
        elif f.is_dir():shutil.copytree(f,save/name)
    for name in ['entities','region','poi']:
        (save/name).mkdir()
        f=original/name/'r.3.-4.mca'
        if f.is_file():shutil.copy2(f,save/name/f.name)
    return work
def run_client(run,work,properties=()):
    env=os.environ.copy()
    env['ALSOFT_DRIVERS']='null'
    with (run/'console.log').open('wb') as log:
        proc=sp.Popen(['java','-Dfile.encoding=UTF-8','-Dstdout.encoding=UTF-8','-Dstderr.encoding=UTF-8','-Dinv.qa='+run.as_posix(),*properties,'@qa.args'],cwd=work,env=env,stdout=log,stderr=sp.STDOUT,creationflags=sp.CREATE_NO_WINDOW)
        (run/'pid').write_text(str(proc.pid))
        try:proc.wait(210)
        except sp.TimeoutExpired:proc.kill();proc.wait();raise
    text=(run/'console.log').read_text('utf8','replace')
    print('Exit',proc.returncode,flush=True)
    lines=[x for x in text.splitlines() if 'INVENTORY TEST' in x]
    (run/'checks.log').write_text('\n'.join(lines)+'\n','utf8')
    print('\n'.join(lines[-18:]))
    assert proc.returncode==0 and 'INVENTORY TEST COMPLETE' in text and 'INVENTORY TEST FAIL' not in text
if __name__=='__main__':
    target=sys.argv[1]
    assert re.fullmatch('[a-z0-9-]+',target)
    run=base/'tests'/target
    run.mkdir(parents=True,exist_ok=False)
    mode=sys.argv[2] if len(sys.argv)>2 else 'full'
    work=make_game(run,mode!='smoke',mode=='live',mode=='pack')
    run_client(run,work,['-Dinv.mode='+mode])
