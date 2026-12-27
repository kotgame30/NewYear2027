"""Preserve one finished QA profile in place for a real W11 90-minute return test.
This never edits the saved NBT. The client must be closed. Existing targets are refused.
"""
import json,re,time,os,subprocess as sp
from datetime import datetime,timezone
from pathlib import Path as P
import nbtlib
from hashlib import sha256

def utc(t):
    return datetime.fromtimestamp(t/1000,timezone.utc).isoformat()

def fingerprint(game):
    world=game/'saves/Demo_World'
    assert game.resolve()==game and world.resolve()==world
    assert (game/'.d03').is_file() and (world/'.d03-test').is_file()
    ledger=world/'data/frost_expeditions.dat'
    record=nbtlib.load(ledger)['data']['glass']
    assert int(record['round'])==1 and int(record['at'])>0
    return dict(at=int(record['at']),deadlineUTC=utc(int(record['at'])),
                ledgerSHA256=sha256(ledger.read_bytes()).hexdigest(),
                levelSHA256=sha256((world/'level.dat').read_bytes()).hexdigest())

def keyOf(box,tag):
    assert re.fullmatch('[a-zA-Z0-9_-]+',tag)
    old=json.loads((box/'proof'/tag/'clock.json').read_text('utf8'))
    assert old['tag']==tag
    key=old.get('profile','restClient')
    assert key in ('restClient','restV') and (box/key).resolve().parent==box
    return key

def hold(box,tag,key='restClient'):
    assert key in ('restClient','restV')
    box=box.resolve()
    assert re.fullmatch('[a-zA-Z0-9_-]+',tag) and (box/'setup/runtime-return/frost-1211.marker').is_file()
    game=box/'client'
    target=box/key
    out=box/'proof'/tag
    assert not target.exists() and not (out/'clock.json').exists()
    assert game.parent==target.parent==box and game.is_dir() and not game.is_symlink()
    env={**os.environ,'D03_DIR':str(game)}
    q="""Get-CimInstance Win32_Process -Filter "name='java.exe' or name='javaw.exe'"|Where-Object {$_.CommandLine -like '*'+$env:D03_DIR+'*'}|Select-Object -ExpandProperty ProcessId"""
    assert not sp.check_output(['powershell','-NoProfile','-NonInteractive','-Command',q],env=env,creationflags=sp.CREATE_NO_WINDOW).strip()
    log=(out/'run.log').read_text('utf8',errors='ignore')
    assert all(v in log for v in ('D03 COMPLETE ','D03 END ','All dimensions are saved')) and 'D03 FAIL' not in log
    assert len(json.loads((out/'inventory.json').read_text('utf8')))==11
    build=json.loads((out/'build.json').read_text('utf8'))
    assert not build['stock'] and not build['resume'] and 'steam' in build['mode']
    for name in ['Nocturne.jar','FrostLastLightDecor.jar']:
        assert build['mods'][name]==sha256((game/'mods'/name).read_bytes()).hexdigest()
    info=fingerprint(game)
    now=time.time_ns()//1000000
    assert 0<info['at']-now<=5400000
    proof=dict(tag=tag,profile=key,heldMs=now,heldUTC=utc(now),**info)
    game.rename(target)
    assert info==fingerprint(target)
    (out/'clock.json').write_text(json.dumps(proof,indent=2)+'\n','utf8')
    print(tag,'retained unedited until',info['deadlineUTC'])

def verify(box,tag):
    assert re.fullmatch('[a-zA-Z0-9_-]+',tag)
    info=fingerprint(box/keyOf(box,tag))
    old=json.loads((box/'proof'/tag/'clock.json').read_text('utf8'))
    assert all(old[k]==v for k,v in info.items())
    now=time.time_ns()//1000000
    assert now>info['at'],'W11 still resting until '+info['deadlineUTC']
    return dict(**old,openedMs=now,openedUTC=utc(now),ageMs=5400000+now-info['at'])

if __name__=='__main__':
    import sys
    import argparse
    parser=argparse.ArgumentParser()
    parser.add_argument('box',type=P)
    parser.add_argument('tag')
    parser.add_argument('--hold',choices=('restClient','restV'),default='restClient')
    args=parser.parse_args()
    hold(args.box,args.tag,args.hold)
