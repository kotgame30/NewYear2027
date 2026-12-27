"""Measure real photographs at the same relative lens location as the supplied
example. The two sources have different dimensions. Do not crop or retouch.
"""
from common import *
from lenses import fixtures,project,source,read
import csv,re,base64,numpy as np
from verify import digest

FRAMING={
    'RailSide':('Rail','D2 · у водопада сбоку'),
    'RailLong':('Rail','D2 · на перилах вдоль моста'),
    'PostDusk':('A1b','A1 · южная застава'),
    'LoftDusk':('A4b','A4 · подвес в оружейной'),
    'PumpDusk':('C5b','C5 · цепь у труб'),
}
def measure(tag='glassVale',strict=False):
    bank=RUN/tag
    rows=list(csv.reader((HERE/'lens-notes.csv').read_text('ascii').splitlines()))
    assert [a[0]for a in rows]==list(FRAMING)
    text=source(tag)
    measured={v[0]:list(map(float,v[1:]))for v in re.findall(
        r'LYS SHOT (\w+) \(([-.\d]+), ([-.\d]+), ([-.\d]+)\)',text)}
    assert 'LYS DONE' in text and 'NORTH GLASS paused' not in text
    from provenance import matched
    assert matched(bank/'client.sha256',('39','38'))
    report={'source':tag,'sha256_log':digest((RUN/(tag+'.log')).read_bytes()),
            'reference':{'resolution':[757,505],'marker_px':[414,202]},
            'game':{'resolution':[1280,720],'time_of_day':13230},'frames':{}}
    target=np.array([414/757,202/505])
    Y,X=np.ogrid[:720,:1280]
    for row in rows:
        key=row[0]
        anchor,label=FRAMING[key]
        x,y,w=project(row,fixtures[anchor])
        dx,dy=np.abs(np.array([x/1280,y/720])-target)
        assert max(dx,dy)<.005
        assert np.max(np.abs(np.array(measured[key])-np.array(row[1:4],float)))<.02,key
        d=((X-x)**2+(Y-y)**2)/w**2
        core=d<.25**2
        ring=(d>.64**2)&(d<1.10**2)
        paths=[bank/(key+ext+'.png')for ext in ('-off','')]
        off,on=map(read,paths)
        # Mean signed per-channel change, including falling brightness.
        gain=on-off
        # The projected source includes a full-height opaque corner post
        # when looking diagonally through both faces. Test brightness on
        # glass using a mask derived from the unmodified lamp in OFF only.
        r0,g0,b0=off.transpose(2,0,1)
        glass=(d<.60**2)&(r0>180)&(g0>100)&(r0>b0+25)
        def rgb(data,area):return [round(float(v),3) for v in data[area].mean(0)]
        result=report['frames'][key]=dict(camera_xyz=measured[key],light=anchor,
            projection_px=[round(v,3)for v in (x,y,w)],sha256=[digest(f.read_bytes())for f in paths],
            core=rgb(on,core),centre_delta=rgb(gain,core),halo_delta=rgb(gain,ring),
            pane_pixels=int(glass.sum()),pane=rgb(on,glass),pane_delta=rgb(gain,glass))
        print(key,'centre',result['core'],'gain',result['centre_delta'],'ring',result['halo_delta'])
        if strict:
            r,g,b=result['pane']
            assert result['pane_pixels']>1500 and r>200 and g>170 and r>b+50,(key,result)
            assert result['pane_delta'][1]>10 and result['pane_delta'][2]>15,(key,result)
            assert result['core'][0]>result['core'][2]+15,(key,result)
            assert np.mean(result['centre_delta'])>3 and np.mean(result['halo_delta'])>1.5,(key,result)
    (bank/'sunset.json').write_text(json.dumps(report,indent=2)+'\n','ascii')
    return report

def shots(tag,dest=None):
    report=measure(tag,True)
    result=[]
    for key,(_,label) in FRAMING.items():
        paths=[]
        for ext in ('-off',''):
            p=RUN/tag/(key+ext+'.png')
            if dest:
                shutil.copyfile(p,dest/'refs'/p.name)
                paths.append('refs/'+p.name)
            else:paths.append('data:image/png;base64,'+base64.b64encode(p.read_bytes()).decode('ascii'))
        result.append(dict(key=key,title=label,pictures=paths))
    return result

if __name__=='__main__':measure(sys.argv[1],'--strict'in sys.argv)
