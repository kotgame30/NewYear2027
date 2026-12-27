"""The west emergency stair joins D1 on the west side of the D8 latch.
The restoration is strictly confined to a narrow strip through the W11 shell.
Each cell carries the expected old block. No replacement by broad material tag.
"""
from pathlib import Path
import hashlib,sys,os,json
D=Path(__file__).resolve().parents[1]
OUT=Path(os.environ.get('LYNX_GENERATED',D.parents[1]/'runs/generated'))
SOURCE=D/'art/evacuation.txt'
STEPS=(96,100,112,115,120,123,128)
ARCH=(88,95,101,110,116,122,128,134)
LAMPS=(91,98,105,114,119,125,132)
def feet(d):return 67+sum(d>=s for s in STEPS)
def walls(d):
    wide=91<=d<=94 or 101<=d<=110
    return (4046 if wide else 4047,4052 if wide or 120<=d<=127 else 4051)
def height(d):return 3 if d==135 else 5 if 101<=d<=110 or 120<=d<=127 else 4
def plan():
    nodes={}
    for d in range(87,136):
        y=feet(d);z=-d
        left,right=walls(d)
        h=height(d)
        arch=d in ARCH
        for x in range(left,right+1):
            wall=x in (left,right)
            for j in range(-1,h+1):
                cell=x,y+j,z
                if j==-1:
                    if wall:material='deepslate_tiles'
                    elif d in STEPS:material='waxed_oxidized_cut_copper'
                    elif d in (87,94,110,119,128,135):material='polished_deepslate'
                    elif x==4049:material='spruce_planks' if 100<=d<128 else 'polished_deepslate'
                    elif d>118:material='dark_oak_planks'
                    else:material='cracked_deepslate_bricks' if (d+x)%7==0 else 'deepslate_bricks'
                elif j==h:
                    material=('stripped_spruce_log[axis=x]'if arch else
                              'waxed_oxidized_cut_copper'if d>=120 else 'deepslate_tiles')
                elif wall:
                    if arch:material='spruce_log'
                    elif j==0:material='polished_deepslate'
                    elif j==h-1:material='dark_oak_planks' if d>=99 else 'deepslate_tiles'
                    elif d>=120 and (d not in (123,127,131)) and 1<=j<=2:
                        material='light_blue_stained_glass'
                    elif 100<=d<=110 and 1<=j<=3 and x>4049:
                        material='blue_ice' if d in (102,105,109)else 'packed_ice'
                    elif d in (93,108,119,127,133)and j==2:material='shroomlight'
                    elif d in (90,97,103,109,113,117,127,133):material='stripped_spruce_log'
                    elif d>=120:material='spruce_planks'
                    else:material='deepslate_bricks'if (x+j+d)%11 else 'cracked_deepslate_bricks'
                elif d in LAMPS and x==4049 and j==h-1:
                    material='lantern[hanging=true]'
                elif d in (102,105,109)and x==4051 and j==0:
                    material='polished_deepslate'
                else:material='air'
                # The west face of the roof meets a shoulder of raw rock.
                # Retain this buttress. It is not in the inner walkway.
                if x==4047 and d==124 and 72<=y+j<=73:continue
                nodes[cell]=material
    # Seal the old fall into the natural cave with a five-panel fence.
    # A turn marker faces the exit ramp on the east side of the grille.
    for z in range(-86,-81):
        for y in range(65,69):
            nodes[4045,y,z]='spruce_log' if z in (-86,-82) else (
                'stripped_spruce_log[axis=z]' if y==68 else 'iron_bars[north=true,south=true]')
    return nodes
def key(cells):
    return hashlib.sha256('\n'.join('%s,%s,%s'%k for k in sorted(cells)).encode()).hexdigest()
NAMES='air cobbled_deepslate deepslate deepslate_bricks spruce_log spruce_leaves snow_block snow'.split()
def survey():
    import numpy as np
    path=D.parents[1]/'runs/before'
    state=np.load(path/'blocks.npz')
    grid=state['a']
    palette=[a.split('[')[0]for a in state['p']]
    cells=plan()
    values=[]
    for x,y,z in sorted(cells):
        assert 4045<=x<=4052 and 65<=y<=80 and -135<=z<=-82
        block=palette[grid[y-32,z+320,x-3744]]
        assert block in NAMES,(x,y,z,block)
        values.append(str(NAMES.index(block)))
    for row in json.loads((path/'storage.json').read_bytes()):
        assert tuple(row['pos'])not in cells
    SOURCE.write_text(key(cells)+'\n'+'\n'.join(''.join(values[i:i+88])for i in range(0,len(values),88))+'\n','ascii')
def restore_plan():
    digest,*rows=SOURCE.read_text('ascii').splitlines()
    cells=plan()
    assert digest==key(cells) and len(''.join(rows))==len(cells)
    return {k:(NAMES[int(v)],cells[k])for k,v in zip(sorted(cells),''.join(rows))}
def emit():
    out=OUT/'BlueTrace/evacuation.map'
    out.parent.mkdir(exist_ok=True,parents=True)
    records=restore_plan()
    out.write_bytes(''.join(f'{x} {y} {z} {old} {new}\n' for (x,y,z),(old,new) in records.items()).encode('ascii'))
    print('Evacuation walk',len(records),'checked positions,',sum(a!=b.split('[')[0] for a,b in records.values()),'edits')
if __name__=='__main__':
    if '--survey' in sys.argv:survey()
    else:emit()
