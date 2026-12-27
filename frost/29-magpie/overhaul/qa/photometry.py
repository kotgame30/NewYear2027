"""Measure only existing, registered 1280x720 in-game PNGs. No colour grading or image output."""
from build import OUT,sha,Path
from optics import view
import json,re,subprocess,sys
import numpy as np
LAB=OUT.parent
PROBES=[('glow',670,389),('stairs',659,382),('sconce',560,385),('lanterns',595,349),('azure',1020,220),('print',650,377)]
BANDS=(0,25,48,72,90,120)
def shot(ff,tag,key,passName=None):
    assert tag.isalnum()
    log=(LAB/(tag+'.log')).read_text('utf8',errors='replace')
    assert 'GALLERY DONE' in log
    position=re.search(r'^GALLERY '+key+r' camera=([^\r\n]+?) fps=',log,re.M)[1]
    root=LAB/'gallery/shots'/tag
    if passName is not None:root=root/'pair'/passName
    file=root/(key+'.png')
    assert view(tag,key,passName)['sha256']==sha(file)
    rgb=subprocess.check_output([ff,'-v','error','-i',file,'-f','rawvideo','-pix_fmt','rgb24','-'])
    return np.frombuffer(rgb,dtype=np.uint8).reshape((720,1280,3)).astype(np.int16),position,sha(file)
def mixed(ff,tag):
    """Check that the two lights in the wardrobe retain distinct glass colours from either side."""
    rows=[]
    for key in ('print','paper'):
        lit,pos,a=shot(ff,tag,key,'on')
        unlit,pos2,b=shot(ff,tag,key,'off')
        diff=lit-unlit
        assert pos==pos2 and diff.min()>=-1
        row,col=np.ogrid[:720,:1280]
        r,g,blue=unlit.transpose((2,0,1))
        cabinet=(col>535)&(col<713)&(row>261)&(row<475)
        warm=cabinet&(r>=95)&(g>=72)&(blue>=37)&(g>=r*.69)&(g<=r*.94)&(blue>g*.39)&(blue<g*.65)
        cool=(blue-r>50)&(blue>95)&(g>85)
        assert warm.sum()>=3000 and cool.sum()>=430 and not (warm&cool).any()
        def channels(mask):
            return dict(pixels=int(mask.sum()),original=np.median(unlit[mask],0).tolist(),
                        glass=np.median(lit[mask],0).tolist(),gain=np.median(diff[mask],0).tolist())
        amber,azure=channels(warm),channels(cool)
        rr,gg,bb=amber['glass']
        assert rr>=gg+20 and gg>=bb+20 and min(amber['gain'])>=40
        rr,gg,bb=azure['gain']
        assert bb>=gg+3 and gg>=rr+9 and rr>=3
        assert azure['glass'][2]>azure['glass'][1]>azure['glass'][0]
        rows.append(dict(id=key,camera=pos,enabled=a,disabled=b,warm=amber,cold=azure))
        print('Paired glass',key,amber['glass'],azure['glass'])
    return rows
def compare(ff,bright,dim):
    same=dim=='paired'
    assert (same or dim.startswith('dim')) and bright.startswith(('studio','wick','meter'))
    data=dict(effect=bright,control=dim,radii=list(BANDS),bandWidth=18,measures=[])
    for key,x,y in PROBES+([('tallow',656,333)] if same else []):
        lit,pos,a=shot(ff,bright,key,'on' if same else None)
        unlit,pos2,b=shot(ff,bright if same else dim,key,'off' if same else None)
        assert pos==pos2,(pos,pos2)
        diff=lit-unlit
        if same:
            # One additive pass. Negative deltas might indicate animation or another renderer.
            assert diff.min()>=-1,(key,diff.min())
            if key=='tallow':
                row,col=np.ogrid[:720,:1280]
                weights=(np.maximum(diff[:,:,1]-30,0).astype(float))**2
                weights[(np.abs(row-y)>128)|(np.abs(col-x)>128)]=0
                assert weights.sum()>5000
                x=int(round((weights*col).sum()/weights.sum()))
                y=int(round((weights*row).sum()/weights.sum()))
        rr=np.hypot(*np.ogrid[-y:720-y,-x:1280-x])
        median=np.array([np.median(diff[(rr>=r)&(rr<=r+18)],0) for r in BANDS])
        print(key,median.astype(int).tolist())
        pane=[]
        if key=='lanterns':
            # Spectator inside opaque masonry. The light must not leak through the wall.
            assert abs(median).max()<=4
        elif key=='azure':
            assert np.all(median[0]>[12,50,73])
            assert np.all(median[:4,2]>median[:4,1]) and np.all(median[:4,1]>median[:4,0])
            assert np.all(np.diff(median[:,2])<0) and median[-1,2]<12
        else:
            assert np.all(median[0]>[48,28,8])
            # Glass and scatter have different colours. A red value of 255
            # cannot grow, so RGB deltas on the pane cannot measure its hue.
            # Segment the original glass independently of the overlay. Verify
            # absolute chromatic order and brightness drop at all 3 inner radii.
            model=same and key in ('print','tallow')
            if model:
                red,green,blue=unlit.transpose((2,0,1))
                panes=(red>=95)&(green>=72)&(blue>=37)&(green>=red*.69)&(green<=red*.94)&(blue>green*.39)&(blue<green*.65)
                for radius in BANDS[:3]:
                    mask=panes&(rr>=radius)&(rr<=radius+18)
                    assert mask.sum()>=100,(key,radius)
                    base=np.median(unlit[mask],0)
                    glass=np.median(lit[mask],0)
                    assert glass[0]>=glass[1]>glass[2]+20 and np.all(glass>base+[26,20,10]),(key,glass,base)
                    pane.append(dict(radius=radius,pixels=int(mask.sum()),original=base.tolist(),glass=glass.tolist()))
                assert np.all(np.diff([sum(band['glass']) for band in pane])<0)
                assert pane[0]['glass'][1]>=150 and pane[0]['glass'][0]>=210
                assert np.all(np.diff(median[3:,1])<0) and np.all(np.diff(median[3:,2])<0)
            rim=median[3:5] if model else median[:4]
            assert np.all(rim[:,0]>rim[:,1]) and np.all(rim[:,1]>rim[:,2])
            assert np.all(np.diff(median[:,0])<0) and median[-1,0]<(28 if key in ("print","tallow") else 7)
        data['measures'].append(dict(id=key,x=x,y=y,camera=pos,enabled=a,disabled=b,medianRGB=median.tolist(),glassBands=pane))
    if same:data['mixedPairs']=mixed(ff,bright)
    folder=LAB/'verified'
    folder.mkdir(exist_ok=True)
    (folder/('lamps-'+bright+'.json')).write_text(json.dumps(data,indent=2)+'\n','ascii')
    print('PASS',len(data['measures'])-2,'warm glows, 1 soul lantern, smooth radial falloff and 1 hidden light. Same frame',same)
if __name__=='__main__':compare(*sys.argv[1:])
