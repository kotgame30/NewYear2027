"""Report *observed* contact movement in the game client, including the hard cases.
Filters are the same on W11 and D03. Do not mix this with timing benchmarks.
"""
import argparse,csv,gzip,hashlib,json,math,re,statistics as stats
from pathlib import Path as P

def digest(f):
    with open(f,'rb') as r:return hashlib.file_digest(r,'sha256').hexdigest()
def summarize(rows):
    if not rows:return {'n':0}
    out=dict(n=len(rows),actors=len(set(r['actor'] for r in rows)))
    forward=sum(r['move'] for r in rows)
    # Weighted by root travel. Tiny per-frame displacement does not dominate.
    out.update(travel=round(forward,4),
               along=round(sum(abs(r['axial']) for r in rows)/forward,5),
               xy=round(sum(r['slip'] for r in rows)/forward,5),
               median=round(stats.median(r['slip'] for r in rows),5),
               tail95=round(sorted(r['slip'] for r in rows)[math.ceil(len(rows)*.95)-1],5))
    return out

def report(folder):
    log=folder/'run.log'
    src=folder/'support.csv.gz'
    run=log.read_text('utf8',errors='ignore')
    assert 'D03 END ' in run and 'D03 FAIL' not in run
    count=re.findall(r'^D03 GROUNDING visible=(\d+) pairs=(\d+) contacts=(\d+)$',run,re.M)
    assert len(count)==1
    visible,pairs,n=map(int,count[0])
    rows=[]
    with gzip.open(src,'rt',encoding='ascii') as f:
        for record in csv.DictReader(f):
            v={k:(s if k=='clip' else int(s) if k in ('render','actor','kind','foot','level') else float(s)) for k,s in record.items()}
            rows.append(v)
            assert all(math.isfinite(x) for k,x in v.items() if k!='clip')
            assert v['kind'] in (0,1,4,5) and v['clip'] in ('walk','run','rush','hunt')
            assert 0<v['dt'] and .0049<v['move']<.801
            assert v['level'] in (0,1)
            assert abs(math.hypot(v['footDX'],v['footDZ'])-v['slip'])<.000002
            assert abs(v['forward'])<=v['move']+.000002 and abs(v['axial'])<=v['slip']+.000002
    assert len(rows)==n and n>0 and pairs>0 and visible>=pairs
    solid=[r for r in rows if r['level']]
    flat=[r for r in solid if abs(r['dy'])<.01 and r['dt']<=1.65]
    ahead=[r for r in flat if abs(r['turn'])<=3 and r['forward']>=.95*r['move']]
    turning=[r for r in flat if abs(r['turn'])>3]
    out={'log':digest(log),'trace':digest(src),'visible':visible,'pairs':pairs,
         'all':summarize(rows),'solid':summarize(solid),'level':summarize(flat),
         'ahead':summarize(ahead),'turns':summarize(turning)}
    out['byModel']={}
    for i in (0,1,4,5):
        out['byModel'][str(i)]={key:summarize([r for r in sample if r['kind']==i]) for key,sample in (('all',rows),('solid',solid),('ahead',ahead),('turns',turning))}
    return out
def compare(base,stock,revised):
    out={}
    files=[]
    for tag in [stock,revised]:
        folder=base/'proof'/tag
        build=json.loads((folder/'build.json').read_text('utf8'))
        assert build['feet'] and build['stock']==(tag==stock) and not build['resume']
        assert 'film' not in build['mode']
        files.append(build)
        src=base/('setup/runtime-return/mods' if tag==stock else 'patch')
        for jar in ['Nocturne.jar','FrostLastLightDecor.jar']:
            assert digest(src/jar)==build['mods'][jar]
        run=(folder/'run.log').read_text('utf8',errors='ignore')
        assert 'D03 COMPLETE ' in run
        if tag==revised:assert 'D03 SOLES layout=quaternion' in run
        else:assert 'D03 SOLES layout=quaternion' not in run
        out[tag]=report(folder)
        print(tag,out[tag]['ahead'],out[tag]['turns'])
    assert files[0]['probe']==files[1]['probe'] and files[0]['mode']==files[1]['mode']
    return out

if __name__=='__main__':
    a=argparse.ArgumentParser()
    a.add_argument('lab',type=P)
    a.add_argument('original')
    a.add_argument('revised')
    a.add_argument('--out',type=P)
    args=a.parse_args()
    data=compare(args.lab,args.original,args.revised)
    if args.out:args.out.write_text(json.dumps(data,indent=2)+'\n','utf8')
