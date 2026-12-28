"""Verify the assembled port directions, independently of the art generators.

Run with Python 3.10+ from anywhere. Reads the actual blockstates and the
extremities of their baked cuboids. No hand-maintained directional parts table.
"""
from functools import lru_cache
from itertools import product
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1] / 'resources' / 'assets' / 'frostbases'
DIR = {'down': (0,-1,0), 'up': (0,1,0), 'north': (0,0,-1), 'south': (0,0,1),
       'west': (-1,0,0), 'east': (1,0,0)}
NAME = {v:k for k,v in DIR.items()}
SERIES = ('standard','despicable','phineas')


def turn(vector, rx, ry):
    x,y,z = vector
    assert rx % 90 == ry % 90 == 0
    for _ in range((rx//90)%4):
        y,z = z,-y
    for _ in range((ry//90)%4):
        x,z = -z,x
    return x,y,z


def enabled(condition, state):
    for k,value in condition.items():
        if k == 'AND':
            if not all(enabled(c,state) for c in value):
                return False
        elif k == 'OR':
            if not any(enabled(c,state) for c in value):
                return False
        elif state[k] not in value.split('|'):
            return False
    return True


@lru_cache(None)
def ends(path):
    assert path.startswith('frostbases:')
    src = ROOT / 'models' / (path.split(':')[1]+'.json')
    elements = json.loads(src.read_bytes())['elements']
    found = set()
    # Air ports are hollow rings. Count the rim, not the empty lumen.
    margin = 1 if '_duct_' in path else 4
    for box in elements:
        for axis in range(3):
            for sign,edge,value in ((-1,'from',0),(1,'to',16)):
                if abs(box[edge][axis]-value) > .001:
                    continue
                if any(box['from'][j]>=16-margin or box['to'][j]<=margin for j in range(3) if j!=axis):
                    continue
                assert 'rotation' not in box, (path,box)
                found.add(tuple(sign if axis==j else 0 for j in range(3)))
    return found


def assembled(parts,state):
    out=[]
    for part in parts:
        if not enabled(part.get('when',{}), state):
            continue
        model=part['apply']
        # The jacket and its latches do not carry the flow.
        if model['model'].endswith(('_sleeve','_strap','_band')):
            continue
        for direction in ends(model['model']):
            out.append(NAME[turn(direction,model.get('x',0),model.get('y',0))])
    return sorted(out)


def check(name):
    parts=json.loads((ROOT/'blockstates'/(name+'.json')).read_bytes())['multipart']
    failures=[]
    count=0
    for series,mask,sleeve in product(SERIES,range(64),('false','true')):
        required=sorted(d for i,d in enumerate(DIR) if mask & (1<<i))
        state={d:str(d in required).lower() for d in DIR}
        state.update(series=series,sleeve=sleeve)
        for mode in (('live','cold','low') if name=='cable' else ('idle',)):
            state['line']=mode
            visible=assembled(parts,state)
            count+=1
            if required!=visible:
                failures.append((series,mask,required,visible))
    print(name,count,'states,',len(failures),'errors,',
          len(set((a,b) for a,b,*_ in failures)),'different wrong shapes')
    for error in failures[:2]:
        print('  requested and rendered',error)
    return not failures


if __name__=='__main__':
    ok=[check(name) for name in ('cable','duct')]
    if not all(ok):
        raise SystemExit(1)
