"""Explicit local test installation for the existing Windows launcher. Does not launch it.
Never edit accounts or the currently selected profile. Add one new, unused entry only.
"""
import ctypes
import datetime
import uuid
import tempfile
from lab import MC, USE, must, Path, json, os, re, shutil, subprocess
from kit import inspect

NAME='FROST WAR - 04.1 Skills Lab'
ID='frostwar-skills-lab-041'
VERSION='neoforge-21.1.268'
def preserve_pairs(pairs):
    result=dict(pairs)
    must(len(result)==len(pairs),'Ambiguous keys in local launcher settings')
    return result

def decode(blob):
    return json.loads(blob.decode('utf-8-sig'),object_pairs_hook=preserve_pairs)

def patched(raw,entry):
    original=decode(raw)
    must(isinstance(original.get('profiles'),dict) and original['profiles'],'Expected existing installations')
    block=original['profiles']
    must(ID not in block and all(p.get('name')!=NAME for p in block.values()),'Profile exists')
    must(all(not p.get('gameDir') or Path(p['gameDir']).resolve()!=Path(entry['gameDir']).resolve()
             for p in block.values()),'Existing profile uses the same game directory')
    begin=re.match(rb'(?:\xef\xbb\xbf)?\s*\{\s*"profiles"\s*:\s*\{',raw)
    must(begin,'Unexpected profiles.json layout')
    line=b'\r\n' if b'\r\n' in raw else b'\n'
    value=json.dumps(entry,indent=2,ensure_ascii=True,separators=(',', ' : ')).encode('utf-8')
    insertion=line+b'    "'+ID.encode()+b'" : '+value.replace(b'\n',line+b'    ')+b','
    final=raw[:begin.end()]+insertion+raw[begin.end():]
    check=decode(final)
    must(check['profiles'].pop(ID)==entry and check==original,'Changed an existing field')
    return final

def closed():
    p=subprocess.run(['tasklist.exe','/FI','IMAGENAME eq MinecraftLauncher.exe','/FO','CSV','/NH'],
        capture_output=True,check=True,creationflags=subprocess.CREATE_NO_WINDOW)
    must(b'minecraftlauncher.exe' not in p.stdout.lower(),'Launcher running, leave profiles alone')

def install():
    must(os.name=='nt','Windows only')
    cfg=MC/'launcher_profiles.json'
    must(cfg.is_file() and cfg.resolve().parent==MC.resolve() and not cfg.is_symlink(),'Unexpected launcher path')
    versions=MC/'versions'/VERSION
    must(json.loads((versions/(VERSION+'.json')).read_text('utf8'))['id']==VERSION and
         (versions/(VERSION+'.jar')).is_file(),'Install the matching NeoForge version first')
    java=Path(shutil.which('java')).resolve()
    javaw=java.with_name('javaw.exe')
    must(javaw.is_file() and 'version "21.' in subprocess.run([java,'-version'],capture_output=True,text=True).stderr,'Need Java 21')
    closed()
    raw=cfg.read_bytes()
    stamp=datetime.datetime.now(datetime.timezone.utc).isoformat(timespec='milliseconds').replace('+00:00','Z')
    info=dict(name=NAME,created=stamp,lastUsed='1970-01-01T00:00:00.000Z',type='custom',icon='Furnace',
       lastVersionId=VERSION,gameDir=str((USE/'Guest').resolve()),javaDir=str(javaw),javaArgs='-Xms1G -Xmx6G -XX:+UseG1GC')
    out=patched(raw,info)
    must(inspect()==json.loads((USE/'checked.json').read_text('utf8')),'Check installation first')
    backup=cfg.with_name('launcher_profiles.fw041-'+uuid.uuid4().hex+'.backup.json')
    must(not backup.exists(),'Unexpected backup path')
    with tempfile.NamedTemporaryFile(dir=cfg.parent,suffix='.fw041.tmp',delete=False) as handle:
        handle.write(out)
        handle.flush()
        os.fsync(handle.fileno())
        temp=Path(handle.name)
    try:
        closed()
        must(temp.read_bytes()==out and cfg.read_bytes()==raw,'Settings changed while preparing')
        replace=ctypes.WinDLL('kernel32',use_last_error=True).ReplaceFileW
        replace.restype=ctypes.c_int
        replace.argtypes=[ctypes.c_wchar_p]*3+[ctypes.c_uint32,ctypes.c_void_p,ctypes.c_void_p]
        if not replace(str(cfg),str(temp),str(backup),0,None,None):
            raise ctypes.WinError(ctypes.get_last_error())
        must(backup.read_bytes()==raw and cfg.read_bytes()==out,'Verify the local launcher backup')
    finally:
        if temp.exists() and temp.parent==cfg.parent and temp.name.endswith('.fw041.tmp'):temp.unlink()
    print('Local installation:',NAME,'Existing installations unchanged:',len(decode(raw)['profiles']),flush=True)
    print('Backup:',backup.name,flush=True)

if __name__=='__main__':
    import sys
    must(sys.argv[1:]==['add-test-profile'],'No implicit launcher changes')
    install()
