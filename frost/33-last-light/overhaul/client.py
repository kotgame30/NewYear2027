"""Materialize the verified private W11 guest in a separate, new game directory.
No launcher/account files. All dependencies come from the already staged local runtime.
"""
from pathlib import Path as P
import argparse,json,hashlib,zipfile,tempfile,re
from stage import digest, require, pins, jarNames

def install(base,check=False):
    base=base.resolve()
    guest=base/'Glassier-D03-Guest.mrpack'
    runtime=base/'Server/runtime-return'
    meta=json.loads((base/'D03-build.json').read_text('utf8'))
    require(meta['base']==pins and meta['guest']==digest(guest) and meta['user_qa_mod'] is False,'Expected local D03 bundle')
    target=base/'Client'
    require(not target.is_symlink() and target.resolve().parent==base,'Unexpected client path')
    if check:require(target.is_dir(),'Client not staged')
    else:
        require(not target.exists(),'Client directory exists. Never update a used profile')
        require(not (base/'D03-client.json').exists(),'A client was already created for this bundle')
    locked={}
    for line in (base/'D03-checksums.txt').read_text('ascii').splitlines():
        sha,k=line.split('  ',1)
        if k.startswith('mods/'):
            require(re.fullmatch(r'mods/[a-zA-Z0-9._+-]+\.jar',k) and not k.startswith('mods/D03'),k)
            locked[k]=sha
    require(len(locked)==24 and set(meta['mods'])==set(jarNames),'Expected 24 approved mods')
    for jar in jarNames:require(locked['mods/'+jar]==meta['mods'][jar],jar)
    with zipfile.ZipFile(guest) as pack, tempfile.TemporaryDirectory(dir=base,prefix='guest-') as tmp:
        index=json.loads(pack.read('modrinth.index.json'))
        require(index['dependencies']=={'minecraft':'1.21.1','neoforge':'21.1.268'},'Client loader mismatch')
        require(pack.testzip() is None and len(pack.namelist())==len(set(pack.namelist())),'Invalid guest')
        expected={}
        def add(key,source):
            require(key not in expected and (key in locked or key in ('north.csv','resourcepacks/BlueWatch-Pixel.zip')),key)
            h=hashlib.sha256(source).hexdigest()
            if key in locked:require(locked[key]==h==digest(runtime/key),key)
            if key=='north.csv':require(h==digest(runtime/key),key)
            slot=(target if check else P(tmp))/key
            if check:
                require(slot.is_file() and h==digest(slot),'Client changed '+key)
            else:
                slot.parent.mkdir(parents=True,exist_ok=True)
                with slot.open('xb') as f:f.write(source)
                require(digest(slot)==h,'Write failed '+key)
            expected[key]=h
        for n in pack.namelist():
            if n=='modrinth.index.json':continue
            require(n.startswith('overrides/'),'Unexpected guest path')
            add(n.removeprefix('overrides/'),pack.read(n))
        for dep in index['files']:
            key=dep['path']
            require(key in locked and digest(runtime/key,'sha512')==dep['hashes']['sha512'],'Missing verified dependency')
            add(key,(runtime/key).read_bytes())
        require(len(expected)==26 and locked.items()<=expected.items(),'Incomplete client')
        if not check:
            require(not target.exists(),'Client directory now in use')
            P(tmp).rename(target)
        require(not (set(p.name for p in (target/'mods').iterdir())-{P(k).name for k in locked}), 'Unexpected client mods')
    if not check:
        receipt={'game':index['dependencies'],'source':meta['guest'],'sha256':expected}
        with (base/'D03-client.json').open('x',encoding='utf8') as f:json.dump(receipt,f,indent=2,sort_keys=True)
    else:
        require(json.loads((base/'D03-client.json').read_text('utf8'))['sha256']==expected,'Receipt changed')
    print('PASS 24 matching server and client mods, north.csv, resource pack. No launcher profile changes.')

if __name__=='__main__':
    a=argparse.ArgumentParser()
    a.add_argument('base',type=P)
    a.add_argument('--check',action='store_true')
    install(**vars(a.parse_args()))
