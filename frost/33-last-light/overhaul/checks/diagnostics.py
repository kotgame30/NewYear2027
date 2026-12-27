"""Summarise existing and unexpected startup errors without reprinting URLs or identities."""
from pathlib import Path as P
from collections import Counter
import argparse,hashlib,json,re

def summary(folder,record):
    log=folder/('server.log' if record['server'] else 'run.log')
    assert hashlib.sha256(log.read_bytes()).hexdigest()==record['logSHA256']
    lines=log.read_text('utf8',errors='replace').splitlines()
    result=Counter()
    timeout_at=-80
    for i,line in enumerate(lines,1):
        if '/ERROR]' in line or '/FATAL]' in line:
            if 'DataMapLoader/' in line and 'modid:example' in line:result['example dimension map']+=1
            elif 'antiqueatlas/' in line and 'auto-register a standard texture set' in line:result['atlas biome sets']+=1
            elif 'YggdrasilServicesKeyInfo' in line and 'Failed to request yggdrasil public key' in line:result['Mojang key request error']+=1
            else:raise ValueError((folder.name,i,'unreviewed error'))
        elif '/WARN]' in line:
            result['all warnings']+=1
            if 'Error loading class:' in line and ('fieldguide' in line or 'ScheduledForRemoval' in line):
                result['optional mixin classes']+=1
            if 'weather2' in line and 'model:' in line:result['weather2 item model']+=1
            if 'DUMMY block entity' in line:result['dummy entities']+=1
            if 'was marked as removed already' in line:result['cancelled spawns']+=1
            if 'UUID of added entity already exists: Actor[' in line:result['rejected actor UUID']+=1
            if 'overloaded' in line:result['server lag notifications']+=1
            if 'minecraft/VanillaPackResourcesBuilder' in line and "Assets URL 'union:" in line:
                result['union resource scheme']+=1
                continue
            if re.search(r'd03|fwnocturne|fwlastlightdecor|fw\.ll\.|fw\.or\.|aurora|nocturne',line,re.I):
                raise ValueError((folder.name,i,'review D03 warning'))
        elif 'Exception:' in line or 'Caused by:' in line:
            if 'HTTP response code: 402' in line and 'cosmet' in line:result['cosmetics HTTP 402']+=1
            elif re.fullmatch(r'com\.mojang\.authlib\.exceptions\.MinecraftClientException: Failed to read from https://(?:api\.minecraftservices\.com/publickeys|sessionserver\.mojang\.com/session/minecraft/profile/[0-9a-f]{32}(?:\?unsigned=(?:true|false))?) due to Read timed out',line):
                result['Mojang HTTP timeout']+=1
                timeout_at=i
            elif line=='Caused by: java.net.SocketTimeoutException: Read timed out' and 0<i-timeout_at<=15:
                result['Mojang timeout cause']+=1
                timeout_at=-80
            else:raise ValueError((folder.name,i,'unreviewed exception'))
        if re.search(r'BlockPos\{x=2[012]\d\d, y=\d+, z=-2[78]\d\d\}',line) and '/WARN]' in line:
            raise ValueError((folder.name,i,'review local position'))
    assert any('All dimensions are saved' in line for line in lines),folder.name
    return dict(result)

if __name__=='__main__':
    a=argparse.ArgumentParser()
    a.add_argument('index',type=P,nargs='+')
    a.add_argument('--out',type=P)
    args=a.parse_args()
    reports={}
    for index in args.index:
        for tag,test in json.loads(index.read_text('utf8'))['tests'].items():
            reports[tag]=summary(index.parent/tag,test)
    for k in sorted(set(k for d in reports.values() for k in d)):
        print(k,dict(Counter(d.get(k,0) for d in reports.values())))
    if args.out:args.out.write_text(json.dumps(reports,indent=2,sort_keys=True)+'\n','utf8')
