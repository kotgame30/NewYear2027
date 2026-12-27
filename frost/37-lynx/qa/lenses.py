"""Read-only photometry of the native 1280x720 captures. No image rewriting.
Measure in a disc around the projected centre of the original W11 glass.
"""
from common import *
import numpy as np
from PIL import Image
import csv,math,re
from telemetry import source
# Centroids in blocks from W11 north.bin and vanilla lantern collision shapes.
fixtures={'A1b':(3851.5,126.4925,-59.5,.47),'A4b':(3828.5,132.589,-119.5,.474),
          'B3b':(3942.5,145.21875,-148.5,.376),'C5b':(3922.5,81.28125,-167.5,.376),
          'E2b':(4105.5,74,-63.5,.952),
          'Rail':(4048.54,76.360832,-187.46098,.374786)}
def project(row,lens):
    x,y,z,yaw,pitch=map(float,row[1:])
    a,b=map(math.radians,(yaw,pitch))
    s,c=math.sin(a),math.cos(a);t,h=math.sin(b),math.cos(b)
    r=np.array([-c,0,-s]);u=np.array([-s*t,h,c*t]);v=np.array([-s*h,-t,c*h])
    point=np.array(lens[:3])-[x,y+1.62,z]
    zdepth=np.dot(v,point);assert zdepth>.1
    scale=360/math.tan(math.radians(37))/zdepth
    return [640+np.dot(point,r)*scale,360-np.dot(point,u)*scale,lens[3]*scale]

def read(file):
    with Image.open(file)as im:
        assert im.size==(1280,720)
        return np.asarray(im,dtype='i2')[:,:,:3]
def run(tag,strict):
    log=source(tag)
    assert 'LYS DONE' in log and 'NORTH GLOW' in log
    assert 'NORTH GLASS paused' not in log and 'NORTH aborting' not in log
    dirs=RUN/tag
    rows={r[0]:r for f in ('study.csv','relay-light.csv')for r in csv.reader((HERE/f).read_text('utf8').splitlines())}
    result={}
    for k,target in [(k,k)for k in fixtures]+[('Occluded','A1b'),('Extinguished','E2b')]:
        x,y,w=project(rows[target],fixtures[target])
        yy,xx=np.ogrid[:720,:1280]
        rsq=((xx-x)**2+(yy-y)**2)/w**2
        core=rsq<.25**2
        halo=(rsq>.61**2)&(rsq<1.22**2)
        assert np.any(core) and np.any(halo)
        delta=read(dirs/(k+'.png'))-read(dirs/(k+'-off.png'))
        center=np.maximum(0,delta[core]).mean(0)
        edge=np.maximum(0,delta[halo]).mean(0)
        def triple(v):return [round(float(x),2)for x in v]
        result[k]=dict(xy_width_px=triple((x,y,w)),core_RGB_gain=triple(center),halo_RGB_gain=triple(edge))
        print(k,'centre',triple(center),'edge',triple(edge),triple((x,y,w)))
        if k=='Rail':
            # The glass in masonry6 is wider in Z. A bright corner post
            # alone would pass a circular test while leaving one pane dark.
            # Select the actual lit texels in the off image, no metal or snow.
            old=read(dirs/'Rail-off.png')
            panes={}
            for face,x1,x2 in [('west',732,805),('south',893,980)]:
                raw=old[300:390,x1:x2]
                visible=(raw[:,:,0]>206)&(raw[:,:,1]>122)&(raw[:,:,2]<225)
                gain=delta[300:390,x1:x2][visible].mean(0)
                panes[face]=dict(pixels=int(visible.sum()),mean_RGB_delta=triple(gain))
                if strict:assert visible.sum()>3000 and gain[1]>5 and gain[2]>12,(face,gain)
            result[k]['panes']=panes
            print('Rectangular glass',panes)
        if strict:
            if k in ('Occluded','Extinguished'):
                assert max(center)<4 and np.mean(edge)<3,k
            else:
                assert np.mean(center)>4 and np.mean(edge)>2.0,k
                assert edge[0]>edge[2]+2,k
    (dirs/'lenses.json').write_text(json.dumps(result,ensure_ascii=False,indent=2)+'\n','utf8')
def actors(tag):
    log=source(tag)
    assert 'LYS DONE' in log and 'NORTH GLASS paused' not in log and 'NORTH aborting' not in log
    result={}
    for line in log.splitlines():
        if not line.startswith('LYS HAND '):continue
        name,dx,dy,dz,sx,sy=line.split()[2:]
        subject,pose=name.split('-')
        assert re.fullmatch('watchman(_chief)?|lamplighter',subject)
        assert pose in ('20','42','58') and name not in result
        x,y=map(lambda a:round(float(a)),(sx,sy))
        assert 8<x<1272 and 8<y<712 and .22<float(dy)<1.3
        frame=read(RUN/tag/('cast-'+name+'.png'))
        r,g,b=map(float,frame[y-7:y+8,x-7:x+8].mean((0,1)))
        if subject=='lamplighter':
            assert b>180 and b-r>50 and g>160,name
            test='blue in view'
        elif pose=='20':
            assert r>165 and g>130 and r-b>48,name
            test='amber in view'
        else:
            assert max(r,g,b)<125,name
            test='behind body / shield'
        result[name]=dict(relative_xyz=list(map(float,(dx,dy,dz))),position_px=[x,y],
                          centre_RGB=[round(v,1)for v in (r,g,b)],test=test)
    assert len(result)==9
    (RUN/tag/'carried.json').write_text(json.dumps(result,indent=2)+'\n','utf8')
    print('PASS 9 carried sources in the posed inspection. Blue, amber and covered.')
if __name__=='__main__':
    run(sys.argv[1],'--strict'in sys.argv)
    if '--cast' in sys.argv:actors(sys.argv[sys.argv.index('--cast')+1])
