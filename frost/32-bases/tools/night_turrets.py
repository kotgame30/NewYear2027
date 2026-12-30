"""Bake the two new turret families after iron_shop and factory_run.

Use Python's standard library. The inventory includes a neutral pose of every
mechanical group, but the chunk gets only its stationary pedestal.
"""
from argparse import ArgumentParser
import json
from math import radians
from pathlib import Path
from tempfile import TemporaryDirectory
import make_power as power
from atomic_art import put
from iron_alloy import aliases
from iron_moroz import limits, rotate, vertices
from iron_service import paired, centre_icon
from turret_ink import paint
from turret_mount import Casting, foundation, yaw
from turret_torch import jet
from turret_rail import rail
from turret_geometry import trim

ROOT=Path(__file__).resolve().parents[1]/'resources/assets/frostbases'
KINDS=('torchjet','railgun')
BASE='frostbases:block/power/'
SHARED='body sign_live sign_dark sign_low sign_off switch needle aim ready head yaw firing cool'
EXTRA={'torchjet':'lid upper lower valve fuel',
       'railgun':'bus latch sled charge1 charge2 charge3 charge4 charge5 charge6 charge7'}
PREVIEW={'torchjet':'lid upper lower valve fuel','railgun':'latch sled'}


def assembly(out,series,kind):
    m=Casting(series,kind)
    foundation(m)
    yaw(m)
    (rail if m.rail else jet)(m)
    trim(m.parts)
    keys=set(SHARED.split()+EXTRA[kind].split())
    assert set(m.parts)==keys,(series,kind,set(m.parts)^keys)
    shown='body sign_live switch yaw needle head cool '+PREVIEW[kind]
    kit=[e for key in shown.split() for e in m.parts[key]]+m.kit
    for name,elements in dict(m.parts,kit=kit).items():
        slots={'skin':BASE+'night_'+series,'turrets':BASE+'turret_works',
               'print':BASE+'iron_marks'}|aliases(elements)
        used={f['texture'][1:] for p in elements for f in p['faces'].values()}
        refs={'particle':BASE+'chip_'+series}|{k:slots[k] for k in sorted(used)}
        model=dict(ambientocclusion=False,textures=refs,elements=elements)
        if name=='kit':
            view=paired(power.display(kind))
            view['gui']['rotation']=[23,213 if m.rail else 203,0]
            model['display']=centre_icon(view,kit)
        power.write(out/'models/block/power'/f'{series}_{kind}_{name}.json',model)


def bake(out):
    paint(out)
    src=power.ART
    try:
        # Keep the older item-view and recipe generators outside this pass.
        power.ART=out
        for kind in KINDS:power.states(kind)
    finally:
        power.ART=src
    for kind in KINDS:
        for style in power.SERIES:assembly(out,style,kind)


def local_motion(name,points,lab,rail):
    if name=='valve':
        for v in points:
            for a in range(-109,2,2):
                yield rotate(v,2,(4.78 if lab else 5.21,10.49,2.1),radians(a))
    elif name in ('upper','lower'):
        side=1 if name=='upper' else -1
        for v in points:
            for a in range(0,87,2):
                yield rotate(v,0,(8,10+side*1.14,1.22),-side*radians(a))
    elif name=='latch':
        for v in points:
            for a in range(54):yield rotate(v,0,(8,12.41,8.35),radians(a))
    else:
        yield from points
        for x,y,z in points:
            if name=='cool':yield (x,y+1.51,z)
            if name=='sled':yield (x,y,z+.72)
            if name=='lid':yield (x,y-2.27,z)
            if name=='switch':yield (x,y-1.42,z)
            if name=='fuel':yield (x,8.25+(y-8.25)/4,z)
            if name=='bus':yield (x,y,12.12+(z-12.12)/7)
            if name=='needle' and rail:yield (x-2.52,y,z)
            elif name=='needle':
                for a in range(-74,75,2):yield rotate((x,y,z),2,(12.71,2.39,0),radians(a))


def check_pose(series,kind,name,model):
    foot=name in ('body','switch','lid','needle','aim','ready','bus') or name.startswith('sign_')
    turn=0 if foot else radians(36 if kind=='railgun' else 48)
    pitch=(0,0) if foot or name=='yaw' else (radians(-22),radians(26))
    for point in local_motion(name,set(vertices(model)),series=='phineas',kind=='railgun'):
        x,y,z=(v-c for v,c in zip(point,(8,10,8)))
        def check(axis,span):
            origin=(8,10,8)[axis]
            lo,hi=(v+origin for v in span)
            limit=14.9 if axis==2 and not foot else 16
            assert -.0001<=lo<=hi<=limit+.0001,(series,kind,name,point,axis,lo,hi)
        check(1,limits(y,-z,pitch))
        for depth in limits(z,y,pitch):
            check(0,limits(x,depth,(-turn,turn)))
            check(2,limits(depth,-x,(-turn,turn)))


def inspect(out):
    count=0
    wanted={Path('textures/block/power/turret_works.png')}
    for kind in KINDS:
        for sub in ('blockstates','models/item'):wanted.add(Path(sub,kind+'.json'))
        for series in power.SERIES:
            for key in ('kit '+SHARED+' '+EXTRA[kind]).split():
                path=Path('models/block/power',f'{series}_{kind}_{key}.json')
                wanted.add(path)
                obj=json.loads((out/path).read_bytes())
                for ref in obj['textures'].values():
                    rel=Path('textures',ref.split(':')[1]+'.png')
                    assert (out/rel).is_file() or (power.ART/rel).is_file(),ref
                assert obj['elements'],path
                if key!='kit':check_pose(series,kind,key,obj)
                for part in obj['elements']:
                    assert part['faces'],path
                    for face in part['faces'].values():
                        assert face['texture'][1:] in obj['textures'],path
                        assert len(face['uv'])==4 and all(0<=n<=16 for n in face['uv']),path
                        count+=1
    actual={p.relative_to(out) for p in out.rglob('*') if p.is_file()}
    assert actual==wanted,actual^wanted
    print(len(wanted),'files,',count,'faces verified')
    return sorted(wanted)


def main():
    if not __debug__:raise SystemExit('Run without -O so validation remains enabled')
    parser=ArgumentParser(description=__doc__)
    parser.add_argument('--check',action='store_true',help='validate without installing')
    args=parser.parse_args()
    with TemporaryDirectory(dir=Path(__file__).resolve().parent,prefix='turret-dies-') as name:
        out=Path(name)
        bake(out)
        docs=inspect(out)
        delta=[p for p in docs if not (ROOT/p).is_file() or (ROOT/p).read_bytes()!=(out/p).read_bytes()]
        print(len(delta),'changed')
        if args.check:return int(bool(delta))
        for path in sorted(delta,key=lambda p:p.suffix!='.png'):
            (ROOT/path).parent.mkdir(parents=True,exist_ok=True)
            put(ROOT/path,(out/path).read_bytes())
    return 0


if __name__=='__main__':
    raise SystemExit(main())
