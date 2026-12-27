"""Temporary P01 extensions compiled only in lab/QA. Requires the reviewed 04.1 input files."""
from lab import *
import tempfile
import guard,credit

def prepare_fixed(profile,side,label=''):
    r=mk(profile,side,label)
    patch(r)
    return r

def patch(r):
    must(QA in r.parents and not (r/'before-xp.jar').exists(),'Not an unmodified QA copy')
    lib=BASE/'libraries'
    client=r.name.startswith('ui-')
    guard.build(r,lib,client)
    credit.build(r,lib,client)
    with zipfile.ZipFile(r/'mods/FrostNorthernAtlas.jar') as patched,zipfile.ZipFile(BASE/'mods/FrostNorthernAtlas.jar') as original:
        changed=[n for n in patched.namelist() if patched.read(n)!=original.read(n)]
        must(patched.namelist()==original.namelist() and set(changed)=={'northatlas/SkillData.class','northatlas/SkillEffects.class'},'Only the two checked fixes allowed')
    print('Patched QA atlas',r.name,flush=True)

def java_set(root,name,files):
    must(root.parent==QA and re.fullmatch('[a-zA-Z0-9-]+',name),'Not a lab copy or invalid label')
    must(all(re.fullmatch('[A-Z][a-zA-Z0-9]*',k) and (HERE/(k+'.java')).is_file() for k in files),'Unknown probe')
    client=root.name.startswith('ui-')
    def extended(folder,lib,mode,libs):
        must(mode==client,'Side mismatch')
        with tempfile.TemporaryDirectory(dir=root)as tmp:
            src=Path(tmp)
            for original in P01.glob('*.java'):
                body=original.read_text('utf8')
                if original.name=='Trial.java' and not client:
                    marker='                start();'
                    # Inject just after the safety checks, before the stock P01 tests.
                    inject='\n'.join('                    extra.add(new '+klass+'());' for klass in files)
                    if files:
                        must(body.count(marker)==1,'Unknown Trial hook')
                        body=body.replace(marker,marker+'\n                if(name.equals("'+name+'")){\n'+inject+'\n                    return;\n                }')
                        body=body.replace('tick>3200','tick>6100')
                if original.name=='Display.java' and client and files:
                    if files[0]=='Controls':
                        body=body.replace('public Display(){','public Display(net.neoforged.bus.api.IEventBus mod){ mod.addListener(Controls::register);')
                    must(len(files)==1,'One client suite')
                    body=body.replace('try{action(m);}', 'try{'+files[0]+'.step(this,m,t);}')
                if original.name=='Handover.java' and 'Transfer' in files:
                    # W11 was never installed on this baseline. Exercise just atlas and ranks.
                    body=body[:body.index('        if(!initial){')]+body[body.index('        var mark=pins'):]
                if original.name=='Interactions.java':
                    body=body.replace('"frosttheatre","frostlynx"', '"rimewild","frostwitchvisual","snowroot","frosttheatre","frostlynx"')
                if original.name=='Shots.java':
                    # Give the real-time server clock a chance to settle after loading the map.
                    body=body.replace('case 50->act("cancel")','case 56->act("cancel")')
                (src/original.name).write_text(body,'utf8')
            shutil.copytree(P01/'resources',src/'resources')
            # check.compile_probe includes Probe.java on both sides. Append extra package-private
            # code to its compilation unit via javac's source path using explicit input files.
            script=(P01/'check.py').read_text('utf8')
            script=script.replace('if len(extra)==3:', "if any((root/'mods').glob('ars_nouveau-*.jar')) and len(extra)>=3:")
            script=script.replace("    extra = []","    extra = [HERE/(cls+'.java') for cls in "+repr(files)+"]",1)
            (src/'custom_check.py').write_text(script,'utf8')
            for klass in files:
                cp(HERE/(klass+'.java'),src/(klass+'.java'))
            if client and any(k in files for k in ('Controls','Transitions','Reentry')):
                shutil.copyfile(HERE/'ArmoryView.java',src/'ArmoryView.java')
                script=script.replace(repr(files),repr(files+['ArmoryView']))
                (src/'custom_check.py').write_text(script,'utf8')
            if any(cls in files for cls in ('Actions','CampaignWalk')):
                cp(HERE/'Reach.java',src/'Reach.java')
                script=script.replace(repr(files),repr(files+['Reach']))
                (src/'custom_check.py').write_text(script,'utf8')
            builder=local_module('custom_check',src/'custom_check.py')
            builder.compile_probe(folder,lib,mode,libs)
    check.compile_probe=extended
    check.play(root,name,client,BASE/'libraries')

if __name__=='__main__':
    mode,*args=sys.argv[1:]
    if mode=='fixed':
        prepare_fixed(*args)
    if mode=='patch':
        patch(allowed(QA/args[0]))
    if mode=='compile':
        root=allowed(QA/args[0])
        check.check_root(root,root.name.startswith('ui-'))
        def compile_only(folder,name,client,lib):
            check.compile_probe(folder,MC/'libraries',client,lib)
        check.play=compile_only
        java_set(root,'compile-only',args[1:])
    if mode=='run':
        java_set(allowed(QA/args[0]),args[1],args[2:])
