"""Cross-check an opt-in pair of walkers using the saved W11 ledger and coordinates."""
from pathlib import Path as P
import csv, hashlib, json, math, re, statistics
import nbtlib

def sha(path):return hashlib.sha256(path.read_bytes()).hexdigest()

def validate(saved,mode,partner):
    if mode.endswith('leave') or 'fall' in mode:
        assert not partner and saved['noClearEvent']
        for k in ('levelHash','scoreboardHash'):assert re.fullmatch('[a-f0-9]{64}',saved[k])
        flags=saved['scores']
        assert all(flags[k]==1 for k in ('vent','heat','solved')) and flags['gateTravel']==36
        assert flags.get('cleared',0)==0
        if saved.get('noLedgerFile'):
            assert 'members' not in saved and 'at' not in saved
            return
    else:assert not saved.get('noLedgerFile')
    members=saved['members']
    assert len({tuple(m['id']) for m in members})==len(members)
    if mode.endswith('leave') or 'fall' in mode:
        assert saved['at']==0 and saved['round']==1 and not any(m['clears'] for m in members)
    elif mode.startswith('second'):
        assert saved['at']>0 and saved['round']==2 and [m['clears'] for m in members]==[2]
    else:
        assert saved['at']>0 and saved['round']==1
        assert [m['clears'] for m in members]==[1]*(2 if partner else 1)
    if saved['at']>0:
        assert sum(m['id']==saved['first'] for m in members)==1
    if partner:assert sum(m['id']==[0,413030,0,24] for m in members)==1

def ledger(save,folder,build):
    f=save/'data/frost_expeditions.dat'
    mode=build['mode']
    saved={}
    if mode.endswith('leave') or 'fall' in mode:
        # A fresh W11 profile need not write the history ledger before its
        # first victory. Never assume a fictional history for an absent file.
        state=save/'data/scoreboard.dat'
        select={'llglass':{'vent','heat','solved','gateTravel','mirror1','mirror2','drain'},'llposts':{'cleared'}}
        scores={str(k['Name']):int(k['Score']) for k in nbtlib.load(state)['data']['PlayerScores']
                if k['Name'] in select.get(k['Objective'],set())}
        logs=(folder/'run.log').read_text('utf8',errors='replace')
        saved.update(noLedgerFile=not f.exists(),noClearEvent='W11 clear glass' not in logs,scores=scores,
                     levelHash=sha(save/'level.dat'),scoreboardHash=sha(state))
    if f.exists():
        a=nbtlib.load(f)['data']['glass']
        saved.update(round=int(a['round']),at=int(a['at']),sourceHash=sha(f),
                     members=[dict(id=list(map(int,m['id'])),clears=int(m['clears'])) for m in a['members']],
                     first=list(map(int,a.get('first',[]))))
    (folder/'participation.json').write_text(json.dumps(saved,indent=2)+'\n','utf8')
    validate(saved,build['mode'],build.get('partner',False))

def pair(folder,legs,data,stats):
    assert 'D03 ALLY FAIL' not in data and 'D03 ALLY start' in data
    assert 'rules=12 sha=301441699731b6bd6a95ee67ff3720138b9471010e942175536b48f8fc65f2cd' in data
    assert 'D03 ALLY crossed' in data and 'D03 ALLY PASS' in data
    assert stats['trophy']==1 and stats['landed']>stats['boss']>=1 and stats['min']>0
    assert len(re.findall(r'^D03 ALLY transition ',data,re.M))==2
    assert re.findall(r'^D03 ALLY transport (\S+) ',data,re.M)==['aurora:down','aurora:escape']
    assert 'D03 ALLY loadout hp=20.0 armor=20 sword=1 minecraft:diamond_sword active=[]' in data
    raw=folder/'partner.csv'
    with raw.open(encoding='ascii') as f:rows=list(csv.DictReader(f))
    steps=list(dict.fromkeys(r['stage'] for r in rows))
    assert steps==list(legs)
    t0=0
    gaps=[];jumps=[];foot=0
    for i,r in enumerate(rows):
        t=int(r['time'])
        assert 1<=t-t0<=2
        t0=t
        p=[float(r[k]) for k in ('x','y','z')]
        host=[float(r[k]) for k in ('hostX','hostY','hostZ')]
        assert 0<float(r['hp'])<=20 and all(math.isfinite(x) for x in p+host)
        gaps.append(math.dist(p,host))
        if i>0:
            length=math.dist(p,old)
            if length>2.9:
                jumps.append((t,old,p))
            else:foot+=length
        if i==0:assert math.dist(p,[2169.5,69,-2675.5])<.3
        old=p
    assert len(jumps)==2 and foot>600
    for (_,a,b),c,d in zip(jumps,[[2195.5,141,-2831.5],[2168.5,65,-2802.5]],
                             [[2195.5,103,-2831.5],[2168.5,141,-2782.5]]):
        assert math.dist(a,c)<4 and math.dist(b,d)<1
    assert any(r['arena']=='1' and r['stage']=='boss' for r in rows)
    assert rows[-1]['arena']=='0' and math.dist(old,[2168.5,141,-2782.5])<4
    return dict(**stats,samples=len(rows),separationMedian=round(statistics.median(gaps),2),
                travel=round(foot,1),changes=jumps,steps=steps,trace=sha(raw))
