"""Independent check of matched GL timestamp surveys in the isolated game.
'gpu' intervals span all commands of the phase, including driver or CPU wait.
They are an upper estimate, not the shader time or an estimate of uncapped FPS.
"""
from pathlib import Path as P
import argparse, csv, hashlib, json, math, re, statistics
from collections import defaultdict

def digest(f):
    with open(f,'rb') as r:return hashlib.file_digest(r,'sha256').hexdigest()
def get(f):return json.loads(f.read_text('utf8'))

METRICS=('interval','cpuFrame','gpuFrame','cpuBlocks','gpuBlocks','cpuParticles','gpuParticles')

def stats(sample):
    out={'frames':len(sample)}
    for key in METRICS:
        values=sorted(r[key] for r in sample if r[key]>0 or key!='interval')
        out[key]=[round(values[max(0,math.ceil(p*len(values))-1)]/1e6,5) for p in (.50,.95,.99,1)]
        if key=='interval':
            out.update(fps=round(1e9/statistics.mean(values),3),over33ms=sum(x>1e9/30 for x in values),
                       over50ms=sum(x>50e6 for x in values))
    return out

def image_pair(folder,log):
    # Both samples come from the same real GL pass. Read-only inspection in
    # native row order, with y inversion in the indices only. No rendered image.
    if __package__:from .alignment import WINDOWS
    else:from alignment import WINDOWS
    import numpy as np
    ctl=re.findall(r'^D03 OCCLUSION (before|after) (.+)$',log,re.M)
    assert [a for a,_ in ctl]==['before','after'] and ctl[0][1]==ctl[1][1]
    values=dict(field.split('=',1) for field in ctl[0][1].split())
    x,y,w,h=map(int,values['rect'].split(','))
    assert (x,y,w,h)==(155,54,480,326)
    assert 39<=int(values['at'])<48
    assert math.dist(list(map(float,values['camera'].split(','))),[2116.003,103.65781,-2841.08369])<.0001
    a,b,c,d=map(float,values['matrix'].split(','))
    raw=folder/'lamp.rgba-z'
    pixels=np.fromfile(raw,dtype=np.uint8).reshape((2,2,h,w,4))
    rgb=pixels[:,0,:,:,:3]
    assert np.array_equal(pixels[0,1],pixels[1,1]),'Particle-stage depth changed'
    z=pixels[0,1].view('<f4').astype(np.float64)[:,:,0]
    assert np.all((z>=0)&(z<=1))
    u=z*2-1
    dist=-(c-d*u)/(b*u-a)
    assert np.isfinite(dist).all() and dist.min()>0 and dist.max()>10
    result=dict(binary=digest(raw),sameDepth=int(z.size),geometry=values,
                brighter=int(np.greater(rgb[1],rgb[0]).any(axis=2).sum()),
                darker=int(np.less(rgb[1],rgb[0]).any(axis=2).sum()),points={})
    for key,(i,j,r) in WINDOWS.items():
        cy,cx=h-1-(j-y),i-x
        sy,sx=slice(cy-r,cy+r+1),slice(cx-r,cx+r+1)
        region=rgb[:,sy,sx,:]
        col=region.mean(axis=(1,2))
        depth=dist[sy,sx]
        assert depth.size==(r*2+1)**2
        lum=col@np.array([.2126,.7152,.0722])
        result['points'][key]=dict(signal=lum.round(3).tolist(),gain=round(float(lum[1]-lum[0]),3),
                                   changed=int(np.not_equal(*region).any(axis=2).sum()),count=int(depth.size),
                                   depth=[round(float(f(depth)),4) for f in (np.min,np.median,np.max)])
    return result

def inspect(lab,tag,stock):
    folder=lab/'proof'/tag
    file=folder/'frames.csv'
    build=get(folder/'build.json')
    assert build['mode']=='tourcost' and not build['probe'] and not build['resume'] and build['stock']==stock
    jar=lab/('setup/runtime-return/mods' if stock else 'patch')
    for key in ('Nocturne.jar','FrostLastLightDecor.jar'):assert build['mods'][key]==digest(jar/key)
    log=(folder/'run.log').read_text('utf8',errors='replace')
    assert 'D03 END ' in log and 'D03 FAIL' not in log and 'All dimensions are saved' in log
    bits=re.findall(r'^D03 CLOCKS GL bits=(\d+) fpsCap=60 size=1280x720$',log,re.M)
    assert len(bits)==1 and int(bits[0])>=32
    done=re.findall(r'^D03 CLOCKS DONE views=(\d+) read=(\d+) dropped=(\d+)$',log,re.M)
    assert len(done)==1 and int(done[0][2])==0
    views,frames,dropped=map(int,done[0])
    by=defaultdict(list)
    rows=[]
    with file.open(encoding='ascii') as f:
        reader=csv.DictReader(f)
        assert reader.fieldnames==['view','tick','index',*METRICS]
        for record in reader:
            name=record.pop('view');line={k:int(v) for k,v in record.items()}
            assert line['index']==len(rows)+1 and min(line.values())>=0
            assert bool(by[name])==(line['interval']!=0)
            start=160 if name=='portal' else 65
            assert start<=line['tick']<start+51
            for k in ('cpu','gpu'):
                assert line[k+'Frame']>=line[k+'Blocks']+line[k+'Particles']
            by[name].append(line);rows.append(line)
    assert set(by)==set('portal garden well gables wheel lower lampTrue alignMain lampGallery ignition sunbeam elm apex'.split())
    assert len(by)==views and len(rows)==frames and all(50<=len(a)<=330 for a in by.values())
    assert all((folder/(v+'.png')).stat().st_size>10000 for v in by)
    return dict(log=digest(folder/'run.log'),csv=digest(file),all=stats(rows),image=image_pair(folder,log),
                scenes={k:stats(group) for k,group in by.items()})

def run(lab,stock,revised):
    a=inspect(lab,stock,True);b=inspect(lab,revised,False)
    assert list(a['scenes'])==list(b['scenes'])
    for k,data in [(stock,a),(revised,b)]:
        print(k,{name:v['gain'] for name,v in data['image']['points'].items()})
        row=data['all']
        print(k,row['frames'],'frames',row['fps'],'FPS, ms p50/95')
        for metric in METRICS:print(metric,*row[metric][:2])
    return dict(units='ms',statistics=['p50','p95','p99','max'],resolution=[1280,720],cap=60,
                note='OpenGL timestamps. Includes all subscribers at a stage and command stalls. No estimate of uncapped FPS.',
                trials={stock:a,revised:b})

if __name__=='__main__':
    a=argparse.ArgumentParser()
    a.add_argument('lab',type=P)
    a.add_argument('stock')
    a.add_argument('revised')
    a.add_argument('--out',type=P)
    params=a.parse_args()
    records=run(params.lab,params.stock,params.revised)
    if params.out:params.out.write_text(json.dumps(records,indent=2)+'\n','utf8')
