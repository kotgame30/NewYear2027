"""Local installation. No jar upload, modification of a launcher or player profile."""
from lab import *
import struct

JAR='FrostNorthernAtlas.jar'
PATCHED={'northatlas/SkillData.class','northatlas/SkillEffects.class'}
def check_atlas(path):
    with zipfile.ZipFile(BASE/'mods'/JAR) as src,zipfile.ZipFile(path) as test:
        must(src.namelist()==test.namelist() and
             {k for k in src.namelist() if src.read(k)!=test.read(k)}==PATCHED,'Atlas drift')
        return [hashlib.sha256(test.read(k)).hexdigest() for k in sorted(PATCHED)]

def sha(path):
    with path.open('rb') as f:return hashlib.file_digest(f,'sha256').hexdigest()
def address_book(path,port):
    # A single local record. servers.dat uses uncompressed big-endian NBT.
    def val(t):
        b=t.encode('utf8')
        return struct.pack('>H',len(b))+b
    def st(k,v):return b'\x08'+val(k)+val(v)
    payload=(b'\x0a\x00\x00\x09'+val('servers')+b'\x0a\x00\x00\x00\x01'
             +st('name','FROST WAR  ·  04.1  /  Локальный тест')+st('ip','127.0.0.1:'+str(port))+b'\0\0')
    with allowed(path).open('xb') as f:f.write(payload)
def bindcheck(port):
    with socket.socket() as sock:sock.bind(('127.0.0.1',port))

def build(port=39640):
    validate()
    must(1024<port<65536 and not USE.exists(),'Use a new kit folder')
    bindcheck(port)
    tested=QA/'srv-combined-fix/mods'/JAR
    must(check_atlas(tested)==check_atlas(QA/'ui-combined/mods'/JAR),'Different tested patches')
    for client in (False,True):
        root=allowed(USE/('Guest' if client else 'Server'))
        root.mkdir(parents=True,exist_ok=False)
        populate('combined',root,client,port,False)
        cp(tested,root/'mods'/JAR)
        if client:
            address_book(root/'servers.dat',port)
        else:
            props=root/'server.properties'
            text=re.sub(r'(?m)^motd=.*$', 'motd=FROST WAR 04.1 - local combat test',props.read_text('utf8'))
            props.write_text(text,'utf8')
    args=check.JVM
    must(all(' ' not in item and '\n' not in item for item in args),'Unknown launch flags')
    java=Path(shutil.which('java')).resolve()
    must('version "21.' in subprocess.run([java,'-version'],capture_output=True,text=True).stderr,'Need Java 21')
    cmd=('@echo off\nsetlocal\ncd /d "%~dp0Server"\n'
         'if not exist "frost-1211.marker" exit /b 2\n'
         'if exist "mods\\SkillCheck.jar" exit /b 3\n'
         'findstr /x /c:"server-ip=127.0.0.1" server.properties >nul || exit /b 4\n'
         'findstr /x /c:"online-mode=true" server.properties >nul || exit /b 5\n'
         'findstr /x /c:"enforce-secure-profile=true" server.properties >nul || exit /b 6\n'
         'echo FROST WAR 04.1  127.0.0.1:'+str(port)+'   ^(stop to save and exit^)\n'
         'set "J21='+str(java)+'"\n'
         'if not exist "%J21%" set "J21=java"\n'
         '"%J21%" '+' '.join(args)+'\n'
         'if errorlevel 1 pause\n')
    (USE/'Start-Server.cmd').write_text(cmd,'ascii')
    manifest=inspect()
    (USE/'checked.json').write_text(json.dumps(manifest,ensure_ascii=False,indent=2)+'\n','utf8')

def inspect():
    srv=USE/'Server';guest=USE/'Guest'
    check_props(srv)
    port=int(re.search(r'(?m)^server-port=(\d+)$',(srv/'server.properties').read_text('utf8')).group(1))
    must(('127.0.0.1:'+str(port)).encode() in (guest/'servers.dat').read_bytes(),'Address mismatch')
    must(not (guest/'saves').exists() and not (srv/'saves').exists(),'No local play saves in this kit')
    old={x.name:sha(x) for x in (BASE/'mods').glob('*.jar')}
    pins=LOCK['compare']['combined']
    old.update({LOCK['bothSides'][v]['file']:sha(AUDIT/'modules'/LOCK['bothSides'][v]['file']) for v in pins})
    for k in pins:must(control.sha(srv/'mods'/LOCK['bothSides'][k]['file'])==LOCK['bothSides'][k]['sha512'],'Mod drift')
    classes=check_atlas(srv/'mods'/JAR)
    old[JAR]=sha(srv/'mods'/JAR)
    def table(root):
        must(not (root/'.qa-allow').exists() and not any(root.glob('*.ndjson')) and not (root/'qa-classes').exists(),'QA marker')
        files={x.name:sha(x) for x in (root/'mods').glob('*.jar')}
        must(len(files)==31 and files==old,'Bad playable mod list')
        files={x.relative_to(root).as_posix():sha(x) for x in (root/'tacz').rglob('*') if x.is_file() and 'tacz_default_gun' in x.parts}
        for key in ('hooks.csv','north.csv','mobspots.csv','config/bettercombat/server.json5','config/tacz-common.toml',
                    'config/tacz-pre.toml','config/tacz-server.toml'):
            files[key]=sha(root/key)
        return files
    a,b=table(srv),table(guest)
    must(a==b,'Server/client config drift: '+str([k for k in set(a)|set(b) if a.get(k)!=b.get(k)][:5]))
    manifest={'profile':'combined','base':LOCK['baseline']['release'],'port':port,'mods':old,'patch':dict(zip(sorted(PATCHED),classes)),
       'sharedAssets':len(a),'sharedDigest':hashlib.sha256(json.dumps(a,sort_keys=True).encode()).hexdigest(),
       'client':{x.relative_to(guest).as_posix():sha(x)for x in [guest/'options.txt',guest/'servers.dat',
                 guest/'config/tacz-client.toml',*(guest/'resourcepacks').glob('*.zip')]},
       'server':{x.relative_to(srv).as_posix():sha(x)for x in (srv/'Frost1211/datapacks/fw041').rglob('*') if x.is_file()}}
    print('Verified two identical sets of 31 mods,',len(a),'shared assets, port',port,flush=True)
    return manifest

def status(port):
    """Read the status response from our own loopback server without a login."""
    host=b'127.0.0.1'
    def var(n):
        return bytes([n]) if n<128 else bytes([128|(n&127)])+var(n>>7)
    def readvar(f):
        v=0
        for n in range(5):
            c=f.read(1)
            must(len(c)==1,'Incomplete server list reply')
            v|=(c[0]&127)<<(n*7)
            if c[0]<128:return v
        raise ValueError('Invalid status length')
    def send(s,data):s.sendall(var(len(data))+data)
    with socket.create_connection(('127.0.0.1',port),timeout=10) as s,s.makefile('rb') as f:
        send(s,var(0)+var(767)+var(len(host))+host+struct.pack('>H',port)+var(1))
        send(s,var(0))
        length=readvar(f)
        must(0<length<2097152 and readvar(f)==0,'Missing status')
        count=readvar(f)
        must(0<count<=length,'Corrupt status')
        info=json.loads(f.read(count))
        send(s,var(1)+struct.pack('>q',4101))
        must(readvar(f)==9 and readvar(f)==1 and f.read(8)==struct.pack('>q',4101),'Missing pong')
    must(info['version']['protocol']==767 and info['players']['online']==0,'Unexpected version or player joined')
    return dict(online=0,port=port,protocol=767,pong=True,version=info['version']['name'],
        signed=bool(info.get('enforcesSecureChat',False)),local="FROST WAR 04.1" in str(info['description']))

def start_clean(label,server=USE/'Server'):
    root=allowed(server)
    check_props(root)
    must(not any((root/'Frost1211/playerdata').glob('*')) and not (root/'mods/SkillCheck.jar').exists(),'Pristine profile only')
    must(re.fullmatch(r'[a-z0-9-]+',label),'Bad label')
    log=allowed(QA/(label+'.log'))
    flags=re.search(r'(?m)^"%J21%" (.+)$',(USE/'Start-Server.cmd').read_text('ascii')).group(1)
    must(flags==' '.join(check.JVM),'Unexpected server flags')
    port=int(re.search(r'(?m)^server-port=(\d+)$',(root/'server.properties').read_text('utf8')).group(1))
    bindcheck(port)
    # Exercise the actual Windows entry point. The console is private and
    # accepts only list, save-all and stop. No credentials or external endpoint.
    assert root==USE/'Server'
    with log.open('xb') as f:
        p=subprocess.Popen([os.environ['COMSPEC'],'/d','/c','Start-Server.cmd'],cwd=USE,stdin=subprocess.PIPE,stdout=f,stderr=subprocess.STDOUT,
                        creationflags=getattr(subprocess,'CREATE_NO_WINDOW',0))
        start=time.monotonic()
        text=''
        try:
            while p.poll() is None and time.monotonic()-start<360:
                text=log.read_text('utf8','ignore')
                if all(k in text for k in ('Done (','THEATRE CAMPAIGN READY','FROST BEAVER READY','FROST WALRUS READY','LUCKY INTEGRATED READY')):
                    time.sleep(6)
                    observed=status(port)
                    print(observed,flush=True)
                    (QA/(label+'-ping.json')).write_text(json.dumps(observed,ensure_ascii=False)+'\n','utf8')
                    p.stdin.write(b'list\nsave-all flush\n');p.stdin.flush()
                    time.sleep(3)
                    break
                time.sleep(1)
        finally:
            if p.poll() is None:p.stdin.write(b'stop\n');p.stdin.flush()
            p.wait(timeout=180)
    text=log.read_text('utf8','ignore')
    must(not p.returncode and 'THEATRE CAMPAIGN READY' in text and 'FROST WALRUS READY' in text and
        'All dimensions are saved' in text and 'SkillCheck' not in text and 'FATAL' not in text,'Campaign preflight failed')
    print(label,'OK',round(time.monotonic()-start,1),'s',flush=True)

if __name__=='__main__':
    command,*args=sys.argv[1:]
    if command=='build':build(*map(int,args))
    elif command=='run':start_clean(*args)
    elif command=='check':
        m=inspect()
        must(m==json.loads((USE/'checked.json').read_text('utf8')),'Manifest drift')
    else:raise SystemExit('build [port] | run log-slug | check')
