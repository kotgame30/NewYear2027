"""One-off verification matrix. Pin a build for the duration, do not use any production worlds."""
from trial import *
import traceback
basic=[('Smith','Smith','Record',555),('Restore','Reopen','Record',44),('Melee','RimeMelee','Sharp',107),('Detail','RimeDetail','Touch',52),
       ('Rites','RimeLore','Rites',74),('Gunners','Gunsteel','Gun',44),('Archers','RimeBow','Hunt',33)]
old=[('Points','points','Book',566),('Books','points','Book',132),('Rain','Wind,Bows,Rune','Rain',66),('Shots','Guns','Scope',46),
     ('Skills','Oaths,Steel','Oath',87),('Camp','Camp,Alchemy,Forge,Ghost','Camp',117),('Relics','Relics,Trail','Night',89),
     ('Spells','Ice,Spirits','Rift',45),('Supplies','Supplies','Food',16),('Reading','Volumes','Library',547),
     ('Ember','Pyre','Ember',20),('Vows','Debt','Bank',37)]
new=[('Season','season','Calendar',1398 if release=='13' else 1080),('Calendar','season','Calendar',5),('Training','SeasonForge','Paths',731),('Progress','SeasonWake','Paths',84)]
def run(prefix,slot,part):
    assert re.fullmatch('[A-Za-z0-9]+',prefix) and part in ('basic','old','new','full')
    if part in ('old','new'):assert (part=='new')==season
    jobs={'basic':basic,'old':old,'new':new,'full':basic+(new if season else old)}[part]
    pinned=js(out/'build.json')
    assert pinned['release']==release
    report=result(prefix+'Matrix')
    errors=[];totals={}
    for name,mode,world,minimum in jobs:
        label=prefix+name
        print('BEGIN',label,flush=True)
        assert js(out/'build.json')==pinned
        try:
            server(label,mode,slot,prefix+world)
            folder=stage/'tests'/label
            ip=js(folder/'input.json')
            assert ip['assets']==pinned['installed'] and ip['mode']==mode
            total=int(re.search(r'TOTAL pass=(\d+) fail=0',(folder/'summary.txt').read_text('utf8')).group(1))
            assert total>=minimum,(label,minimum,total)
            totals[label]=total
        except Exception as exc:
            traceback.print_exc()
            print('FAILED',label,str(exc),flush=True);errors.append(label)
        record(report/'checks.json',dict(tests=totals,failures=errors,version=release,part=part,assets=pinned['installed'],expected=len(jobs)))
    assert not errors,errors
    print('MATRIX',prefix,release,len(totals),sum(totals.values()),flush=True)
if __name__=='__main__':run(*sys.argv[1:])
