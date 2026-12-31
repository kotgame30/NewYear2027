"""CC0 source recording cuts, pitch, layering and short spatial tails for the R13 sound bank."""
from pathlib import Path
import numpy as np, soundfile as sf, io,zipfile,json,hashlib
from functools import lru_cache
roles='idle alert attack hurt death move special'.split()
# Layers: recording, playback speed, relative level, delay (ms), offset (ms).
score={
'snowman':'54:.72+g11:.77:.4 55:.78+73:.74:.4 57:.74+23:.9 54:1.4+g5:.88 56:.62+65:.77:.6:115 55:1.27 54:.66+97:.76',
'soldier':'28:1.4+73:1:.3 82+27:1.2:.7:55 63+62:1.18:.45:38 99:1.3+76:1.5:.66 64:1.3+31:1.4:.6:113+98:1:.55:260 98:1.27+82:1:.3 26:1.2+77:1.1:.6:64',
'keeper':'m5:.98+55:.65:.44 86:.9+83:.75:.5:95 62:.77+14:.78:.39:27 m11:.87+56:1:.45 m17:.85+32:.75:.4:314 54:1.09+98:.88:.4 87:.88+26:.76:.46:97',
'mimic':'96:.93+g15:.7:.3 96:1.2+g23:.69:.8:80 76:1.4+45:1.48:.48 g9:.77+99:.96 g21:.8+97:1.18:.75:137 57:1.29 14:.93+65:.89',
'rimewolf':'d:.82 d:1.07+m9:.78:.32 d:1.34+23:1.19:.65 m15:1.45+d:1.23:.44 m21:1.16+d:.95:.47:90 56:1.34 d:.94+55:.9:.53',
'blizzard':'h:.6:1:0:440 h:.8+46:.63:.4 45:.9+h:1.35:.54 h:1.52:1:0:315 h:.68+21:.64:.28:106 46:.87 h:1.4:1:0:530+45:.54:.55',
'bear':'m5:.56+d:.56:.54 m17:.7+d:.61:.65:67 m19:.6+66:.75:.7 m11:.66+d:.7:.6 m21:.56+64:.74:.55:460 65:.7+57:.78:.5 99:.6+68:.81:.7:62',
'raven':'r c:1.1+f:1.15:.45 c:.85+27:1.5:.38:75 r:1.34 c:.76+f:.75:.64:70 f:1.3 26:1.38+f:1.1:.64',
'candle':'1:1.35+h:1.76:.17 0:1.51+2:1.34:.48:165 45:1.41+20:1.62:.45 18:1.57 46:1.22+1:1.17:.51 2:1.7 2:1.36+1:1.68:.65:136',
'witch':'g23:.94+g11:1.07:.75:250 g21:1.12+16:1.26:.41 g17:.99+73:1.28:.67 g33:1.18 g21:.88+19:.82:.74:228 98:1.54 14:1.31+16:1.12:.9:60',
'drift':'58:.83+54:.84:.45 59:.66+57:.81:.72 67:.76+56:.93:.71 58:1.21+55:.86:.56 57:.66+59:1.3:.71:164+58:1.49:.6:261 59:1.23 54:.7+58:1.21:.57:72',
'whaler':'m7:.73+71:.69:.65 35:.76+27:.91:.68 31:.69+72:.93:.84:36 m13:.74+72:1.03:.7 m17:.65+71:.74:.89:183 71:1.23 26:.67+36:.72:.62:100',
'aurora':'h:1.52+f:1.23:.66 h:1.21:1:0:181+0:1.42:.34 f:.87+h:1.73:.72:60 h:1.87+17:1.2:.5 h:1.03+18:.97:.55:210 f:.84 2:1.37+f:1.34:.62',
'crystal':'17:1.43+83:1.43:.6 16:1.32+0:1.61:.53 19:1.38+g13:1.55:.56 15:1.28 16:.81+18:1.42:.67:84 82:1.56+15:1.56:.3 17:.96+22:1.25:.63'}
sources={'':'100-cc0-sfx','g':'goblins-sound-pack','m':'monster-sound-effects-pack','h':'ghost','d':'dog-growl','r':'crow','c':'crow-caw','f':'large-wings-flap'}
def build(d):
 out={};events={};rate=32000
 @lru_cache(None)
 def raw(key):
    k=key[0] if key[0].isalpha() else ''
    name=sources[k]
    if k in ('','g','m','f'):
        with zipfile.ZipFile(d/(name+'.zip')) as z:
            p=io.BytesIO(z.read(z.namelist()[0 if k=='f' else int(key[len(k):])]))
    else:p=d/(name+('.ogg' if k in ('r','d') else '.wav'))
    a,s=sf.read(p,always_2d=True);a=a.mean(axis=1);a-=a.mean()
    a=a[np.where(abs(a)>.032*abs(a).max())[0][0]:]
    return a,s
 for mob,line in score.items():
    for role,notes,limit in zip(roles,line.split(),[1.13,1.3,.82,.48,1.72,.24,.89],strict=True):
        y=np.zeros(int(rate*limit))
        for note in notes.split('+'):
            key,*args=note.split(':');speed,gain,delay,off=list(map(float,args))+[1,1,0,0][len(args):]
            x,s=raw(key);x=x[int(s*off/1000):]
            i=int(delay*rate/1000);a=np.interp(np.arange(len(y)-i)*speed*s/rate,np.arange(len(x)),x,right=0)
            a*=np.minimum(1,np.arange(len(a))/120)
            y[i:]+=gain*a/max(.001,np.max(abs(a)))
        if mob in ('blizzard','aurora','candle','crystal','keeper'):
            for offset,wet in [(1953,.18),(4291,.12)]:y[offset:]+=y[:-offset]*wet
        y=y[:np.where(abs(y)>.006*abs(y).max())[0][-1]+620]
        y*=np.minimum(1,np.arange(len(y))[::-1]/min(len(y)*.29,2600))
        y*=min(.85/abs(y).max(),.135/np.sqrt(np.mean(y*y)))
        buf=io.BytesIO();sf.write(buf,y,rate,format='OGG',subtype='VORBIS')
        data=buf.getvalue();a,s=sf.read(io.BytesIO(data));assert a.ndim==1 and .015<len(a)/s<2 and .01<max(abs(a))<1.1
        path='voice/'+mob+'/'+role
        out['sounds/'+path+'.ogg']=data
        events[mob+'.'+role]={'sounds':['frostbestiary:'+path]}
 assert len(events)==98
 out['sounds.json']=json.dumps(events,indent=2).encode()
 out['SOUNDS.txt']=('CC0 1.0 https://creativecommons.org/publicdomain/zero/1.0/\nEdits: trimming, pitch, mixing, reverb, mono Vorbis.\n'+'\n'.join(author+' https://opengameart.org/content/'+slug for author,slug in zip(['rubberduck','artisticdude','Ogrebane','Ogrebane','bonebrah','fvcalderan','zeroisnotnull','AntumDeluge'],sources.values()))).encode()
 return out
