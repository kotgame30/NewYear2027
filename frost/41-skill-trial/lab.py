"""04.1 / Private test kit. Only reads the base and builds fresh sibling copies."""
from pathlib import Path
import sys, os, re, json, shutil, socket, zipfile, subprocess, hashlib, time

HERE = Path(__file__).resolve().parent
REPO = HERE.parents[1]
P01 = REPO/'frost/36-skill-check/qa'
sys.path[:0] = [str(P01),str(REPO/'docs/skills-04')]
import check
import importlib.util
def local_module(name, file):
    desc = importlib.util.spec_from_file_location(name, file)
    obj = importlib.util.module_from_spec(desc)
    desc.loader.exec_module(obj)
    return obj

control = local_module('control', REPO/'docs/skills-04/verify.py')
LOCK = control.LOCK
ROOT, BASE, DIST, AUDIT = [Path(os.environ['FW041_'+k]).resolve() for k in ('ROOT','BASE','DIST','AUDIT')]
MC = Path(os.environ['APPDATA'])/'.minecraft'
QA = ROOT/'QA'
USE = ROOT/'Play'
run = subprocess.run
must = check.require
VANILLA_PORTS = {p:39641+i for i,p in enumerate(LOCK['compare'])}

def allowed(p):
    p = Path(p).resolve()
    inputs=(BASE,AUDIT,REPO,DIST,MC.resolve())
    must(ROOT!=ROOT.parent and all(ROOT!=x and x not in ROOT.parents and ROOT not in x.parents
                                  for x in inputs),'Use a new independent lab')
    must(ROOT in p.parents,'Unsafe output')
    return p

def cp(src, dst):
    dst = allowed(dst)
    dst.parent.mkdir(parents=True,exist_ok=True)
    shutil.copyfile(src,dst)

def validate():
    control.mapping()
    control.candidate_files(AUDIT/'modules')
    control.base_check(DIST, AUDIT/'stock/mods', BASE/'mods')
    must((BASE/'Frost1211/white-forest.campaign').exists() and not (BASE/'Frost1211/session.lock').exists(),'Require pristine White Forest template')
    check_props(BASE)
    for p in (BASE/'Frost1211/playerdata',BASE/'Frost1211/advancements',BASE/'Frost1211/stats'):
        must(not any(p.glob('*')),'Do not copy player data')
    print('Independent clean world verified')

def check_props(base):
    lines=(base/'server.properties').read_text('utf-8-sig').splitlines()
    props=set(lines)
    for k in ('server-ip','server-port','online-mode','enforce-secure-profile','enable-rcon','enable-query','level-name'):
        must(sum(bool(re.match(r'^\s*'+k+r'(?:\s|[:=])',line))for line in lines)==1,'Ambiguous '+k)
    must({'server-ip=127.0.0.1','online-mode=true','enforce-secure-profile=true','enable-rcon=false',
          'enable-query=false','level-name=Frost1211'} <= props,'Require loopback with existing login requirements')
    must('eula=true' in (base/'eula.txt').read_text('utf-8-sig').splitlines(),'Source must already be initialized')

def populate(profile, dst, client, port, demo=True):
    dst=allowed(dst)
    must(profile in LOCK['compare'] and dst.is_dir() and not list(dst.iterdir()),'Create an empty profile')
    check_props(BASE)
    if not client:
        for folder in ('config','libraries','Frost1211'):
            shutil.copytree(BASE/folder,dst/folder,ignore=shutil.ignore_patterns('session.lock','playerdata','advancements','stats','usercache.json','logs','ops.json'))
        for f in ('eula.txt','frost-1211.marker'):
            cp(BASE/f,dst/f)
        props,n=re.subn(r'(?m)^server-port=\d+$','server-port='+str(port),(BASE/'server.properties').read_text('utf-8-sig'))
        must(n==1,'Server port missing')
        (dst/'server.properties').write_text(props,'utf8')
        check_props(dst)
    else:
        with zipfile.ZipFile(next(DIST.glob('*.mrpack'))) as z:
            for n in z.namelist():
                if n.startswith('overrides/') and not n.endswith('/') and not n.startswith('overrides/mods/'):
                    f=allowed(dst/n[len('overrides/'):])
                    must(dst in f.parents,'Bad input path')
                    f.parent.mkdir(parents=True,exist_ok=True)
                    f.write_bytes(z.read(n))
        shutil.copytree(BASE/'config',dst/'config')
        if demo:
            shutil.copytree(BASE/'Frost1211',dst/'saves/Demo_World',ignore=shutil.ignore_patterns('session.lock','playerdata','advancements','stats'))
            (dst/'shots').mkdir()
            (dst/'options.txt').write_text('guiScale:2\ntutorialStep:none\nonboardAccessibility:false\nversion:3955\nrenderDistance:8\nsimulationDistance:5\nmaxFps:120\nenableVsync:false\nbiomeBlendRadius:1\nentityShadows:true\nfov:0.1\ngamma:0.51\npauseOnLostFocus:false\nsoundCategory_master:0.0\nlang:ru_ru\nresourcePacks:["vanilla","mod_resources","file/BlueWatch-Pixel.zip"]\n','utf8')
    for f in ('hooks.csv','north.csv','mobspots.csv'):
        cp(BASE/f,dst/f)
    for f in (BASE/'mods').glob('*.jar'):
        cp(f,dst/'mods'/f.name)
    for k in LOCK['compare'][profile]:
        pin=LOCK['bothSides'][k]
        src=AUDIT/'modules'/pin['file']
        must(control.sha(src)==pin['sha512'],'Pin mismatch: '+k)
        cp(src,dst/'mods'/src.name)
    must(len(list((dst/'mods').glob('*.jar')))==27+len(LOCK['compare'][profile]),'Bad manifest')
    if 'VhIOvcXP' in LOCK['compare'][profile]:
        source=(AUDIT/'srv-melee/config/bettercombat/server.json5').read_text('utf8')
        for k,b in LOCK['betterCombatTrial'].items():
            source,n=re.subn('("'+k+r'"\s*:\s*)(true|false)',lambda m:m[1]+json.dumps(b),source)
            must(n==1,'Invalid Better Combat config')
        f=dst/'config/bettercombat/server.json5'
        f.parent.mkdir(exist_ok=True,parents=True)
        f.write_text(source,'utf8',newline='\n')
    if 'ynVt8gti' in LOCK['compare'][profile]:
        import arsenal
        arsenal.apply(dst)
    if client:
        import guest
        guest.options(profile,dst,demo)
    print(dst.name,'prepared',profile,'guest' if client else 'dedicated',flush=True)

def mk(profile,side,label=''):
    must(profile in VANILLA_PORTS,'Unknown test profile')
    client=side=='ui'
    must(side in ('srv','ui') and re.fullmatch('[a-z0-9-]*',label),'invalid test name')
    folder=allowed(QA/(side+'-'+profile+label))
    folder.mkdir(parents=True,exist_ok=False)
    offset=0 if not label else 10+int(hashlib.sha256(label.encode()).hexdigest()[:4],16)%180
    populate(profile,folder,client,VANILLA_PORTS[profile]+offset)
    (folder/'.qa-allow').touch()
    return folder

if __name__=='__main__':
    args=sys.argv[1:]
    if args[0]=='verify':
        validate()
    elif args[0]=='make':
        mk(*args[1:])
    elif args[0]=='core':
        root=allowed(QA/args[1])
        check.play(root,args[2],root.name.startswith('ui-'),BASE/'libraries')
