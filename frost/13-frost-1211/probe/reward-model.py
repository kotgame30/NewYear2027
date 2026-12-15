"""Exact expectations under shuffled originals + i.i.d. WildLuck. Optional JAR + original site TSV."""
from collections import Counter
from pathlib import Path
import sys
from zipfile import ZipFile

# This calculation assumes a single capped row and no conditional locations.
path = Path(__file__).resolve().parents[1] / 'groundwork' / 'lucky-integrated.properties'
mix = (196,43,49)
if __name__=="__main__" and len(sys.argv)>1:
    if len(sys.argv)!=3: raise SystemExit('reward-model.py [LuckyGroundwork.jar lucky-sites.tsv]')
    with ZipFile(sys.argv[1]) as jar:
        rules = jar.read('lucky-integrated.properties').decode('utf-8')
    sites = Path(sys.argv[2]).read_text(encoding='utf-8').splitlines()[1:]
    colours = Counter(line.split('\t')[3] for line in sites)
    mix = tuple(colours[name] for name in ('NORMAL','FAVORABLE','VOLATILE'))
    assert sum(mix)==len(sites)==288
    print('Original sites:',mix)
else:
    rules = path.read_text(encoding='utf-8')
settings = dict(line.split('=', 1) for line in rules.splitlines()
                if line.strip() and not line.startswith('#'))
rows = {k.split('.')[-1]: v.split('|') for k,v in settings.items() if k.startswith('lucky.outcome.') and v!='off'}
assert all(row[1]=='any' and (key=='diamond_echo' or row[5]=='0') for key,row in rows.items())
weights = {k:tuple(map(int,v[0].split(','))) for k,v in rows.items()}
denom = tuple(map(sum,zip(*weights.values())))
assert len(denom)==3
cap = int(rows['diamond_echo'][5])
assert cap > 0
rare = weights['diamond_echo']
assert all(d>r for d,r in zip(denom,rare))
bonus_keys = [k for k,v in rows.items() if v[6]=='yes']
assert settings['wild.original-bonus-percent']==settings['wild.new-bonus-percent']
extra_chance = int(settings['wild.new-bonus-percent'])/100
coins = int(settings['coin.per-thousand'])/1000
fireworks = int(settings['firework.percent'])/100
wild=(.5,.2,.3)

def trial(dist,p):
    return [a*(1-p)+b*p for a,b in zip(dist+[0],[0]+dist)]
def potential(counts,omit=-1):
    dist=[1]
    for c,n in enumerate(counts):
        for _ in range(n-(omit==c)): dist=trial(dist,rare[c]/denom[c])
    return dist

def totals(counts,extra=0):
    # Given M other potential diamond successes in a uniform shuffle,
    # this success is kept with probability min(1,cap/(M+1)).
    kept=[]
    for c,n in enumerate(counts):
        prob=sum(mass*min(1,cap/(m+1)) for m,mass in enumerate(potential(counts,c)))
        kept.append(n*rare[c]/denom[c]*prob)
    other=[n-k for n,k in zip(counts,kept)]
    dist=potential(counts)
    pw=sum(f*p/d for f,p,d in zip(wild,rare,denom))
    for _ in range(extra):
        unspent=sum(dist[:cap])
        for c,f in enumerate(wild):
            other[c]+=f*(1-unspent*rare[c]/denom[c])
        dist=trial(dist,pw)
    result={k:sum(n*w/(d-r) for n,w,d,r in zip(other,ws,denom,rare)) for k,ws in weights.items()}
    result["diamond_echo"]=sum(min(cap,m)*mass for m,mass in enumerate(dist))
    n=sum(counts)+extra
    assert abs(sum(result.values())-n)<1e-8
    result.update(bonus=sum(result[k] for k in bonus_keys)*extra_chance, coins=n*coins,
                  fireworks=n*fireworks, cap_probability=sum(dist[cap:]))
    return result

if __name__=="__main__":
    first=totals((30,0,0))
    original=totals(mix)
    allsites=totals(mix,96)
    print("                      gold30    mix288    all384  +96only")
    for k in first:
        print(f"{k:20s}{first[k]:9.5f} {original[k]:9.5f} {allsites[k]:9.5f} {allsites[k]-original[k]:9.5f}")
