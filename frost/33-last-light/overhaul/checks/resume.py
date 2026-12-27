"""Identify the same closed, disposable W11 save at disconnect and before restart."""
from pathlib import Path as P
import hashlib, json, re
import nbtlib

def sha(file):
    with open(file,'rb') as src:return hashlib.file_digest(src,'sha256').hexdigest()

def snapshot(save):
    save=save.absolute()
    assert save.resolve()==save and (save/'.d03-test').is_file()
    assert save.name=='Demo_World' and (save.parents[1]/'.d03').is_file()
    rows={}
    total=0
    for f in sorted(save.rglob('*')):
        assert f.resolve().is_relative_to(save) and not f.is_symlink()
        if not f.is_file():continue
        rel=f.relative_to(save).as_posix()
        rows[rel]=sha(f)
        total+=f.stat().st_size
    level=nbtlib.load(save/'level.dat')['Data']
    p=level['Player']
    assert int(p['playerGameType'])==0 and int(level['Difficulty'])==2
    assert any(v['id']=='minecraft:diamond_sword' for v in p['Inventory'])
    assert any(v['id']=='minecraft:shield' for v in p['Inventory'])
    return dict(files=len(rows),bytes=total,level=rows['level.dat'],board=rows['data/scoreboard.dat'],
                sha256=hashlib.sha256(json.dumps(rows,sort_keys=True,separators=(',',':')).encode()).hexdigest(),
                coordinates=list(map(float,p['Pos'])),hp=float(p['Health']),slots=len(p['Inventory']),
                mode='SURVIVAL',difficulty='NORMAL')

def seal(save,folder):
    state=snapshot(save)
    info=json.loads((folder/'participation.json').read_text('utf8'))
    assert info['noClearEvent'] and info['levelHash']==state['level'] and info['scoreboardHash']==state['board']
    with (folder/'closed.json').open('x') as out:out.write(json.dumps(state,indent=2)+'\n')

def verify(lab,save,old,out):
    assert re.fullmatch('[a-zA-Z0-9_-]+',old)
    folder=lab/'proof'/old
    before=json.loads((folder/'build.json').read_text('utf8'))
    assert before['mode'].endswith('leave') and not before['stock']
    closed=json.loads((folder/'closed.json').read_text('utf8'))
    current=snapshot(save)
    assert closed==current,'Interrupted save changed before re-entry'
    receipt=dict(source=old,containers=sha(folder/'inventory.json'),log=sha(folder/'run.log'),**current)
    (out/'reopen.json').write_text(json.dumps(receipt,indent=2)+'\n','utf8')
    print('Reopening',current['files'],'unchanged save files',current['sha256'],flush=True)

def result(folder):
    receipt=json.loads((folder/'reopen.json').read_text('utf8'))
    assert re.fullmatch('[a-zA-Z0-9_-]+',receipt['source'])
    parent=folder.parent/receipt['source']
    closed=json.loads((parent/'closed.json').read_text('utf8'))
    assert all(receipt[k]==v for k,v in closed.items())
    assert sha(parent/'run.log')==receipt['log'] and sha(parent/'inventory.json')==receipt['containers']
    before=json.loads((parent/'inventory.json').read_text('utf8'))
    assert len(before)==11 and before==json.loads((folder/'inventory.json').read_text('utf8'))
    assert 'D03 DISCONNECT ' in (parent/'run.log').read_text('utf8',errors='replace')
    return receipt
