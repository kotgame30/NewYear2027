"""Validate the sampled Survival client path against independent route receipts."""
from pathlib import Path as P
import csv, hashlib, re, math
from collections import defaultdict

def samples(folder,legs=None):
    raw=folder/'walk.csv'
    text=(folder/'run.log').read_text('utf8',errors='replace')
    assert 'D03 END ' in text and 'D03 FAIL' not in text
    saves=re.findall(r'^D03 PASS (\w+) .*?elapsed=(\d+) t=',text,re.M)
    if legs is not None:assert list(legs.keys())==[key for key,d in saves]
    with raw.open(encoding='ascii') as f:
        csvfile=csv.DictReader(f)
        assert csvfile.fieldnames==['tick','leg','x','y','z','yaw','hp']
        byleg=defaultdict(list)
        last=-1
        for line in csvfile:
            t=int(line['tick']);leg=line['leg']
            assert t>last and (last>=0 or t==0)
            x,y,z,yaw,hp=(float(line[k]) for k in ('x','y','z','yaw','hp'))
            assert all(math.isfinite(n) for n in (x,y,z,yaw,hp))
            assert 0<=hp<=20
            if t-last>2:assert leg.startswith('box') or prev.startswith('box')
            byleg[leg].append([x,y,z,t])
            last=t;prev=leg
    assert list(byleg.keys())[:len(saves)]==[key for key,d in saves]
    t=0
    for key,elapsed in saves:
        assert 0<=byleg[key][0][3]-t<=1
        t+=int(elapsed)
        assert t-byleg[key][-1][3]<=9 and t>=byleg[key][-1][3]
        if not key.startswith('box'):assert byleg[key][-1][3]==t
    if 'D03 COMPLETE ' in text:assert t==last
    return dict(byleg)
def inspect(folder,legs=None):
    path=samples(folder,legs)
    rows=[r for points in path.values() for r in points]
    return dict(sha256=hashlib.sha256((folder/'walk.csv').read_bytes()).hexdigest(),
                samples=len(rows),start=rows[0],end=rows[-1],steps=list(path))
