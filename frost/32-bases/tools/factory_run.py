"""Print shop for the two laboratory series. Run after iron_shop, iron_moroz and trap_shop."""
import argparse
from tempfile import TemporaryDirectory
import factory_ink
import factory_dials
import factory_heroes as heroes
import factory_power as power
import factory_gates as gates
import factory_watch as watch
import factory_guard as guard
import factory_air as air
import factory_actors as actors
from factory_model import GRU,DOOF,Mould,Path,P,file,recoat,own,export,put,json
from collections import Counter


def groups():
    return [
        (heroes.hub,'core'),(heroes.safe,'vault'),(heroes.power,'generator turbo'),
        (gates.entrance,'hatch lock shutter'),(gates.small,'notices call remote escape'),
        (watch.camera,'lens periscope'),(watch.displays,'viewer patrol'),(watch.radio,'moth dispatch'),
        (watch.alarm,'trip bell beam watch geophone sequencer horn'),
        (guard.gun,'lancer ratchet squall dummy'),
        (guard.traps,'sentry snare drop_floor shove cut_gate paint_jet tines'),
        (air.ventilation,'blower duct damper grille'),(air.water,'sluice cistern diffuser'),
        (power.crank,'crank'),(power.roof,'solar wind'),(power.storage,'cell battery bank'),
        (power.wiring,'inlet cable distributor meter'),
        (power.workbench,'fabricator charger shredder lamp booster last_seal'),
    ]


def forge(base):
    src=P.ART/'models/block'
    root=base/'models/block'
    (base/'textures/block/power').mkdir(parents=True,exist_ok=True)
    factory_ink.draw(base)
    factory_dials.draw_scales(base)
    actors.make(root)
    count=Counter()
    for style in (GRU,DOOF):
        complete=set()
        for technique,names in groups():
            for kind in names.split():
                assert kind not in complete
                complete.add(kind)
                tool=Mould(style,kind)
                technique(tool)
                tool.bake(root,src)
                count[style]+=1
        # Some separate mounts and inventory pieces contain legacy castings
        # even if they do not receive new geometry. Never touch the actors.
        pattern=style+'_*.json'
        for folder in ('entrance','power','device',''):
            for path in sorted((src/folder).glob(pattern if folder else '*_'+style+'.json')):
                dst=root/path.relative_to(src)
                if dst.exists():continue
                kind=path.stem[len(style)+1:].split('_')[0] if folder else path.stem.split('_')[0]
                ob=json.loads(path.read_bytes())
                if 'elements' not in ob:continue
                before=json.dumps(ob)
                old=[e for e in ob['elements'] if not own(e)]
                if style==GRU:recoat(ob,old,kind)
                else:factory_dials.changes(ob,old,kind)
                if before!=json.dumps(ob):export(dst,ob)
    return count


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--check',action='store_true',help='validate the current resources only')
    parser.add_argument('--dry-run',action='store_true')
    args=parser.parse_args()
    with TemporaryDirectory(dir=Path(__file__).parent,prefix='press-') as name:
        base=Path(name)
        count=forge(base)
        changed=[]
        docs=list(sorted(f for f in base.rglob('*') if f.is_file()))
        for f in docs:
            dst=P.ART/f.relative_to(base)
            if dst.exists() and dst.read_bytes()==f.read_bytes():continue
            if 'standard' in dst.name:raise ValueError(dst)
            changed.append(dst.name)
            if not (args.check or args.dry_run):put(dst,f.read_bytes())
        print(dict(count),len(docs),'outputs,',len(changed),'changes')
        if args.check and changed:raise SystemExit('Out of date: '+str(changed[:12]))


if __name__=='__main__':main()
