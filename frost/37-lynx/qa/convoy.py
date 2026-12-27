"""Check both pilots took the ordinary entrance, operated the locks and fought."""
import collections,re,json,sys
from common import RUN,BASE
from demo import itinerary
from telemetry import source
from verify import digest

def report(tag,version):
    data=source(tag)
    lines=data.splitlines()
    expected=itinerary('walk',version)
    assert 'All dimensions are saved'in data and 'LYS COMPLETE convoy'in data
    assert 'LYS FAILED'not in data and 'Using emergency return'not in data
    assert (RUN/(tag+'.csv')).read_text('utf8').splitlines()==expected
    for line in (RUN/(tag+'.sha256')).read_text('ascii').splitlines():
        h,f=line.split('  ')
        assert digest(((RUN/'stage'if version=='after' else BASE/'mods')/f).read_bytes())==h
    assert data.count(' SURVIVAL')>=2 and data.count(' ARM ')==2
    assert re.search(r' BEGIN normal stages=\d+',data,re.I)
    points={}
    for m in re.finditer(r'^LYS (\d+) (\w+) PAIR_POINT (\d+) \(([^)]+)\) \(([^)]+)\) hp=([\d.]+)/([\d.]+) actor=([12])$',data,re.M):
        tick,name,index,left,right,hp1,hp2,n=m.groups()
        assert name not in points and int(index)==len(points)
        def vec(row):return [round(float(z),2)for z in row.split(', ')]
        points[name]=dict(tick=int(tick),index=int(index),actor=int(n),positions=[vec(left),vec(right)],
                          operator_hp=float(hp1),partner_hp=float(hp2))
    names=[s.split(',')[0]for s in expected]
    assert list(points)==names
    start=int(re.search(r'^LYS (\d+) Trail BEGIN',data,re.M)[1])+30
    pilots=[]
    for line in lines:
        if not (line.startswith('LYS ')and ' PILOT 'in line):continue
        row=dict(v.split('=')for v in line.split()[5:])
        player={k:(v=='true'if v in ('true','false')else round(float(v),3))for k,v in row.items()}
        assert player['peak']<3 and player['low']>0 and player['contacts']>0
        assert player['entered'] and player['won'] and player['bossHits']>0 and player['blockedTicks']>0
        pilots.append(player)
    assert len(pilots)==2
    assert len(re.findall(r'^LYS \d+ \w+ MENU ',data,re.M))==6
    assert data.count('BLUE TRACE E2 victory recorded')==data.count('BLUE TRACE E2 active')==1
    assert data.count('BLUE TRACE E1 admitted')==2
    assert set('signal cellar handle pump wheel sluice weight short'.split())<=set(re.findall('BLUE TRACE mechanism (\\w+) =',data))
    kills=re.findall(r'^LYS \d+ \w+ POST (\w+) (\w+) (\w+) lead=(\w+) special=(\w+)',data,re.M)
    specials={k:[name,who,trigger=='true']for k,name,who,on,trigger in kills if on=='true'}
    if version=='after':
        assert re.findall('Distant Light relay step ([0-9])',data)==list('1234')
        assert set(specials)=={'guard14','guard27'}
    assert len({k for k,*v in kills})==len(kills)
    contacts=collections.Counter(who for k,name,who,on,trigger in kills)
    damage=collections.Counter()
    for person,cause,attacker,hit,blocked in re.findall(r'^LYS \d+ \w+ IMPACT (\w+) (\w+) (\w+) ([\d.]+) ([\d.]+)',data,re.M):
        damage[attacker]+=float(hit)
    sky=dict(tag=tag,sha256_log=digest((RUN/(tag+'.log')).read_bytes()),start=start,
        total_s=(points[names[-1]]['tick']-start)/20,egress_s=(points['E3']['tick']-start)/20,
        pilots=pilots,specials=specials,posts=contacts,damage={k:round(v,2)for k,v in damage.items()},points=points)
    # Landmarks refer to the operating player. This is the same input
    # algorithm and same number of participants in both builds.
    last=start
    spans={}
    for title,key in [('approach_tower','A6'),('barracks','B8'),('waterworks','C7'),('ravine','threshold'),
                      ('airlock','E1'),('court','E2'),('to_west_stair','E3'),('evacuation','D1exit')]:
        if key not in points:continue
        end=points[key]['tick']
        spans[title]=(end-last)/20
        last=end
    assert last==points[names[-1]]['tick']
    sky['portions_s']=spans
    print(tag,len(points),'landmarks',sky['total_s'],'seconds',contacts)
    return sky
def compare(test,control=None):
    measure={'revision':report(test,'after')}
    if control:
        measure['W11']=report(control,'before')
        measure['egress_difference_s']=round(measure['revision']['egress_s']-measure['W11']['egress_s'],2)
    (RUN/'convoy.json').write_text(json.dumps(measure,indent=2)+'\n','utf8')
if __name__=='__main__':compare(*sys.argv[1:])
