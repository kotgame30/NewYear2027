"""Paired camera paths. Both tracks are real 20 Hz captures from the same
Minecraft build. Join frames vertically for a single seekable video clock.
The offline viewer draws either half, or a movable split, at original size.
"""
from common import *
from movie import FF,cuts,FPS
from lenses import fixtures,project
from replay import checksum
from telemetry import source
import contextlib,csv,math,numpy as np,re,tempfile

KEYS={'Rail':'Rail','Hatch':'A4b','Cots':'B3b','Drive':'C5b','Crown':'E2b','Lens':'A1b'}
SIZE=1280*720*3
def camera(params,i):
    a=np.asarray(params,dtype=float)
    u=i/a[10]
    return ['',*(a[:5]+(a[5:10]-a[:5])*(u*.42+.58*u*u*(3-2*u)))]

def read(reader):
    raw=reader.stdout.read(SIZE)
    assert len(raw)==SIZE
    return np.frombuffer(raw,dtype='uint8').reshape((720,1280,3))

def measure(a,b,spot):
    x,y,w=spot
    assert w>32 and w<x<1280-w and w<y<720-w
    # Compare independently captured frames. The sky, the flames, cloth,
    # mobs and particles advance normally. Do not mask differences by
    # replacing pixels or warping either projected view.
    l,r=round(x-w),round(x+w)
    t,d=round(y-w),round(y+w)
    Y,X=np.mgrid[t:d,l:r]
    q=((X-x)**2+(Y-y)**2)/(w*w)
    crop=b[t:d,l:r].astype('i2')
    core=q<.28**2
    halo=(q>.64**2)&(q<.96**2)
    delta=crop-a[t:d,l:r]
    m=crop[core]
    bright=np.mean((m[:,0]>180)&(m[:,1]>88)&(m[:,0]>m[:,2]+30))
    return [round(float(s),4)for s in (np.mean(delta[core]),np.mean(delta[halo]),bright,
                                        np.mean(m),np.mean(np.maximum(0,delta[core])))]

def build(on='filmCourt',off='glassDark'):
    expected=(RUN/'stage/SHA256SUMS.txt').read_bytes().splitlines()
    paths={r[0]:r[1:]for r in csv.reader((HERE/'film.csv').read_text('utf8').splitlines())if r[0]in KEYS}
    sessions={}
    for tag in (off,on):
        src=source(tag)
        assert 'LYS DONE'in src and 'All dimensions are saved'in src
        assert 'NORTH GLASS paused'not in src and 'NORTH aborting'not in src
        assert ('NORTH GLOW'in src)==(tag==on)
        assert (RUN/tag/'client.sha256').read_bytes().splitlines()==expected
        assert paths=={r[0]:r[1:]for r in csv.reader((RUN/tag/'flight.csv').read_text('utf8').splitlines())if r[0]in KEYS}
        sessions[tag]=checksum(RUN/(tag+'.log'))
    sequence,total=cuts(HERE/'lamp-cuts.csv',None,on)
    other,size=cuts(HERE/'lamp-cuts.csv',None,off)
    assert size==total and len(sequence)==len(other)==len(paths)==6
    stats=[]
    readings=[]
    target=RUN/'glasswalk.mp4'
    with tempfile.TemporaryDirectory(dir=RUN) as scratch:
        file=P(scratch)/target.name
        command=[FF,'-v','error','-nostdin','-f','rawvideo','-pix_fmt','rgb24','-s','1280x1440','-r',str(FPS),
                 '-i','pipe:0','-an','-filter_threads','1','-c:v','libx264','-threads','3','-preset','veryfast','-crf','15',
                 '-pix_fmt','yuv420p','-g',str(FPS),'-movflags','+faststart',str(file)]
        with sp.Popen(command,stdin=sp.PIPE,creationflags=sp.CREATE_NO_WINDOW)as writer:
            for c,e in zip(sequence,other):
                key=c['clip'][5:]
                start,end=c['start'],c['end']
                assert e['source_frames']==c['source_frames']==int(paths[key][10])
                values=[]
                with contextlib.ExitStack()as stack:
                    readers=[]
                    for tag in (off,on):
                        dec=[FF,'-v','error','-xerror','-nostdin','-threads','1','-ss',str(start/FPS),'-i',
                             RUN/tag/(c['clip']+'.mp4'),'-an','-frames:v',str(end-start),
                             '-filter_threads','1','-pix_fmt','rgb24','-f','rawvideo','pipe:1']
                        readers.append(stack.enter_context(sp.Popen(dec,stdout=sp.PIPE,creationflags=sp.CREATE_NO_WINDOW)))
                    for i in range(start,end):
                        spot=project(camera(paths[key],i),fixtures[KEYS[key]])
                        dark,lit=map(read,readers)
                        row=measure(dark,lit,spot)
                        values.append(row)
                        readings.append([len(readings),key,i,*[round(float(k),3)for k in spot],*row])
                        writer.stdin.write(dark.data);writer.stdin.write(lit.data)
                    for reader in readers:assert not reader.stdout.read(1) and reader.wait()==0
                a=np.asarray(values)
                active=int(np.sum(a[:,0]>3))
                record=dict(scene=key,at=c['at'],length=c['length'],gain_frames=active,
                            core_min_median_max=np.round(np.percentile(a[:,0],[0,50,100]),3).tolist(),
                            halo_min_median_max=np.round(np.percentile(a[:,1],[0,50,100]),3).tolist(),
                            dimmest_core=round(float(a[:,3].min()),3),largest_jump=round(float(np.max(np.abs(np.diff(a[:,3])))),3))
                print(record,flush=True)
                stats.append(record)
            writer.stdin.close();assert writer.wait()==0
        validation=sp.check_output([FF,'-v','error','-xerror','-nostdin','-threads','2','-i',file,'-progress','pipe:1','-f','null','-'],
                                   creationflags=sp.CREATE_NO_WINDOW).decode()
        assert int(re.findall(r'^frame=(\d+)',validation,re.M)[-1])==total==len(readings)
        file.replace(target)
    result=dict(on=on,off=off,sessions=sessions,fps=FPS,frames=total,scenes=stats,sha256=checksum(target))
    target.with_suffix('.json').write_text(json.dumps(result,indent=2)+'\n','ascii')
    with target.with_suffix('.csv').open('w',encoding='ascii',newline='')as f:
        out=csv.writer(f)
        out.writerow(['frame','scene','source_frame','x','y','width','core_signed','halo_signed','hot_fraction','lit_mean','core_positive'])
        out.writerows(readings)
    assert all(v['gain_frames']>=v['length']*.85 and v['core_min_median_max'][1]>5 for v in stats)
    print('PASS',total,'frame pairs. One shared video clock. Measured light in all six flights.')
if __name__=='__main__':build(*sys.argv[1:])
