"""Build one private test folder. Local jars only. No installation, user accounts or world downloads."""
import argparse
import json
from pathlib import Path
import re
import shutil

import check
import guard
import credit
from integrity import PINS, sha, check_profile, bundle, require


def prepare(name, root, server, stage, stock, w11, demo=None, experience=False):
    spec = PINS['profiles'][name]
    client = demo is not None
    target = root/(('xp-' if experience else '')+('ui-' if client else 'srv-')+name)
    require(not target.exists() and root.is_dir(), 'Use a fresh destination')
    require(all(p not in target.parents for p in (server, stage, demo, stock, w11) if p),
            'Destination must be separate from source inputs')
    src = server/'mods' if spec['base']=='orig' else stage
    base = bundle(stock if spec['base']=='orig' else w11)
    extras = []
    for key in spec['both']+(spec['client'] if client else []):
        pin = PINS['packages'][key]
        path = root/'modules'/pin['file']
        require(path.is_file() and sha(path)==pin['sha512'], 'Check '+path.name)
        extras.append(path)
    if client:
        require((demo/'saves/Demo_World/level.dat').is_file() and not (demo/'versions').exists(),
                'Provide only a disposable demo directory')
        require('soundCategory_master:0.0' in (demo/'options.txt').read_text('utf-8-sig').splitlines(),
                'Use a muted copy')
        target.mkdir()
        (target/'shots').mkdir()
        shutil.copytree(demo/'saves/Demo_World',target/'saves/Demo_World',
                        ignore=shutil.ignore_patterns('session.lock','*.log','screenshots'))
        shutil.copytree(demo/'resourcepacks',target/'resourcepacks')
        for n in ['hooks.csv','mobspots.csv','north.csv','options.txt']:
            if (demo/n).is_file():
                shutil.copy2(demo/n,target/n)
        (target/'mods').mkdir()
        for filename in base['downloaded'] | base['included']:
            path = src/filename
            shutil.copy2(path if path.is_file() else server/'mods'/filename,target/'mods')
        (target/'.qa-allow').touch()
    else:
        check.replay.PORT = 39540+list(PINS['profiles']).index(name)
        check.replay.prepare(server,src,target)
    for path in extras:
        shutil.copy2(path,target/'mods')
    if spec.get('config'):
        template = root/'srv-melee/config/bettercombat/server.json5'
        text = template.read_text('utf8')
        for prop,flag in spec['config'].items():
            text,n = re.subn('("'+prop+r'"\s*:\s*)(true|false)',lambda m:m.group(1)+json.dumps(flag),text)
            require(n==1,'Unknown Better Combat settings')
        settings = target/'config/bettercombat/server.json5'
        settings.parent.mkdir(parents=True,exist_ok=True)
        settings.write_text(text,'utf8')
    check_profile(target,base,{**spec,'guard':False},client)
    if spec['guard']:
        guard.build(target,server/'libraries' if client else target/'libraries',client)
    check_profile(target,base,spec,client)
    if experience:
        credit.build(target,server/'libraries' if client else target/'libraries',client)
        check_profile(target,base,spec,client,experience=True)
    print(target.name,'ready')


if __name__ == '__main__':
    a = argparse.ArgumentParser(description=__doc__)
    a.add_argument('name',choices=list(PINS['profiles']))
    for arg in ('root','server','stage','stock','w11'):
        a.add_argument(arg,type=lambda value:Path(value).resolve())
    a.add_argument('--experience',action='store_true')
    a.add_argument('--demo',type=lambda value:Path(value).resolve())
    prepare(**vars(a.parse_args()))
