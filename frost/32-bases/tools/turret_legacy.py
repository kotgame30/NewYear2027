"""Recast only the four older turret families.

Full release builds use the same refit through iron_guard, iron_armour and
factory_guard. Run this file separately to change the weapons without touching
any of the ventilation assemblies or the other laboratory equipment.
"""
from argparse import ArgumentParser
import json
from pathlib import Path
from tempfile import TemporaryDirectory
import turret_service as desk
import turret_carriages as guns
from turret_geometry import trim

KINDS=('lancer','dummy','ratchet','squall')
ROOT=Path(__file__).resolve().parents[1]/'resources/assets/frostbases'


def refit(m,show):
    desk.finish(m)
    desk.pedestal(m)
    desk.swivel(m)
    guns.refit(m)
    trim(m.parts)
    return [*show,'switch']


def fittings(m):
    """Second operation in each laboratory. The precision parts on the
    moving axes are identical to the northern casting, tooling differs."""
    single=m.kind in ('lancer','dummy')
    keep={'head','note'} if single else {'head'} if m.kind=='ratchet' else set()
    for key in list(m.parts):
        if key not in keep:del m.parts[key]
    m.kit=[(key,q) for key,q in m.kit if key in keep]
    b=m.part('body').b
    if m.lab:
        # Copper link and two unequal pulleys on the left side.
        b(.27,2.52,4.22,.81,3.37,11.27,'copper',west='spring')
        for z,r in ((4.99,.91),(10.16,.68)):
            b(.16,2.93-r,z-r,.92,2.93+r,z+r,'violet',west='tube_i')
    else:
        for x in (2.31,13.21):
            b(x,.46,1.14,x+.48,1.21,7.66,'slate',north='steelblue')
    m.part('yaw')
    if m.lab:
        x=2.48 if not single else 3.57
        b(x-.34,5.87,6.39,x+.34,9.34,6.97,'copper',north='tube_i')
    elif single:
        b(6.56,4.92,4.12,9.44,5.57,5.23,'slate',north='warning')
    if single:
        m.part('carriage')
        for s in (-1,1):
            x=8+s*1.94
            if m.lab:
                b(x-.44,9.71,1.61,x+.44,10.29,4.75,'violet',north='prism',east='tube_i',west='tube_i')
            else:
                b(x-.47,9.17,2.21,x+.47,10.83,5.23,'ocean',east='jet_wing',west='jet_wing')
        if not m.lab:
            m.part('head')
            for x in (5.16,10.29):
                b(x,7.96,4.46,x+.55,9.52,8.73,'steelblue',north='redfin',east='jet_wing',west='jet_wing')
        return
    if m.kind=='ratchet':
        for key,x in (('left',5.5),('right',10.5)):
            m.part(key,True)
            if m.lab:
                b(x-.52,11.79,3.37,x+.52,13.71,5.31,'copper',north='spring')
                b(x-.41,12.96,3.11,x+.41,13.56,5.46,'mint' if x<8 else 'aqua')
            else:
                b(x-.52,11.46,3.29,x+.52,13.62,5.88,'slate',north='slot')
                b(x-.63,13.31,3.63,x+.63,13.92,6.96,'steelblue',up='jet_wing')
        m.part('tray',True)
        b(4.66,7.51,3.03,6.62,8.16,4.23,'ink' if m.lab else 'midnight',north='prism' if m.lab else 'exhaust')
        return
    m.part('head')
    if m.lab:
        m.valve(5.42,7.88,12.17,14.93,1.29,'juice')
        b(6.36,12.87,7.16,9.73,14.51,8.86,'violet',north='tube_i')
        b(9.51,12.68,6.38,11.66,13.89,9.37,'copper',up='spring')
        for x in (4.34,11.11):
            b(x-.41,8.16,3.67,x+.62,11.84,4.33,'aqua',north='tube_i')
            for y in (8.76,10.84):b(x-.56,y,3.47,x+.81,y+.47,4.49,'copper')
    else:
        for x in (4.44,10.31):
            m.rail(x,12.76,5.31,x+1.25,14.03,9.38,'ocean')
            b(x+.18,13.76,6.24,x+1.07,14.41,9.26,'redfin',up='jet_wing')
        b(6.07,12.89,5.69,9.93,13.98,9.51,'steelblue',north='exhaust',up='gplate')


def bake(out):
    import make_power as power
    import iron_guard,iron_armour,iron_polar,iron_shop
    from factory_model import Mould,GRU,DOOF
    import factory_guard
    import iron_cast  # register worker and glove islands
    src=power.ART
    dst=out/'models/block'
    polar=iron_polar.POWER
    try:
        # Leave the source theatre library in place for neutral inventory poses.
        power.ART=out
        iron_polar.POWER=dst/'power'
        iron_armour.install(iron_shop.Press,KINDS)
        for series in (GRU,DOOF):
            for kind in KINDS:
                m=iron_shop.Press(series,kind)
                show=iron_guard.weapon(m)
                bars=[] if kind!='squall' else [v for dy in (-2.41,2.41)
                       for v in power.move(m.parts['louver'],dy=dy)]
                iron_shop.save(m,show,extras=bars)
                mould=Mould(series,kind)
                factory_guard.gun(mould)
                for key in m.parts:mould.part(key)
                mould.bake(dst,dst)
    finally:
        iron_polar.POWER=polar
        power.ART=src


def inspect(out):
    from make_power import ART,SERIES
    from surfaces import resolve
    paths=[]
    forms={}
    for path in sorted(out.rglob('*.json')):
        rel=path.relative_to(out)
        s,k,key=path.stem.split('_',2)
        assert s in SERIES and k in KINDS and rel.parent.as_posix()=='models/block/power',rel
        data=json.loads(path.read_bytes())
        assert data['elements'] and resolve(data['elements'])==data['elements'],rel
        for ref in data['textures'].values():
            assert (ART/'textures'/(ref.split(':')[1]+'.png')).is_file(),ref
        for part in data['elements']:
            assert part['faces'],rel
            for face in part['faces'].values():
                assert face['texture'][1:] in data['textures'],rel
                assert len(face['uv'])==4 and all(0<=q<=16 for q in face['uv']),rel
        forms.setdefault((s,k),set()).add(key)
        paths.append(rel)
    for s in SERIES:
        for k in KINDS:
            old={v.stem.removeprefix(s+'_'+k+'_') for v in (ART/'models/block/power').glob(s+'_'+k+'_*.json')}
            assert old|{'switch'}==forms[s,k],(s,k,(old|{'switch'})^forms[s,k])
    return paths


def main():
    from atomic_art import put
    if not __debug__:raise SystemExit('Run without -O so validation remains enabled')
    parser=ArgumentParser(description=__doc__)
    parser.add_argument('--check',action='store_true',help='validate without installing')
    args=parser.parse_args()
    with TemporaryDirectory(dir=Path(__file__).resolve().parent,prefix='turret-cradle-') as name:
        out=Path(name)
        bake(out)
        paths=inspect(out)
        delta=[p for p in paths if not (ROOT/p).is_file() or (ROOT/p).read_bytes()!=(out/p).read_bytes()]
        print(len(paths),'models,',len(delta),'changed')
        if args.check:return int(bool(delta))
        for path in delta:
            (ROOT/path).parent.mkdir(parents=True,exist_ok=True)
            put(ROOT/path,(out/path).read_bytes())
    return 0


if __name__=='__main__':
    raise SystemExit(main())
