"""Paint chamfers, wax, oxidized bronze and ghost light for plate 09."""
from pathlib import Path
import sys
if not (Path(__file__).parent/'art/mesh.py').is_file():
    sys.path.insert(0,str(Path(__file__).resolve().parents[3]/'wanderers'))
from art.mesh import *

class Candle(Rig):
    def atlas(self,faces):
        for f in faces:
            a,b,c,d=f.ps
            rate={'wax':2.13,'metal':3.44,'brass':2.97,'ghost':1.32,'flame':1.03,'light':1.75}.get(f.mat.mode,2.4)
            f.w=max(1,round(rate*max(length(sub(a,b)),length(sub(c,d)))))
            f.h=max(1,round(rate*max(length(sub(a,d)),length(sub(b,c)))))
        for size in (512,1024,2048):
            x=y=row=0
            for f in sorted(faces,key=lambda v:-v.h):
                if x+f.w+2>size:y+=row;x=row=0
                f.uv=(x+1,y+1)
                row=max(row,f.h+2);x+=f.w+2
            if y+row<=size:break
        else:raise ValueError('atlas packing failed')
        rng=np.random.default_rng(202709)
        w,h=np.array([(f.w,f.h)for f in faces]).T
        x,y=np.array([f.uv for f in faces]).T
        index=np.repeat(np.arange(len(faces)),w*h)
        v,u=np.divmod(np.arange(len(index))-(np.cumsum(w*h)-w*h)[index],w[index])
        U=(u+.5)/w[index];V=(v+.5)/h[index]
        typ=np.array([f.mat.mode for f in faces])[index]
        dye=np.array([f.mat.rgb for f in faces],dtype=float)[index]
        def shadefield(scale):
            cols=(w+scale-1)//scale
            count=cols*((h+scale-1)//scale)
            return rng.uniform(-1,1,count.sum())[(np.cumsum(count)-count)[index]+cols[index]*(v//scale)+u//scale]
        point=shadefield(1);cluster=shadefield(2);patina=rng.uniform(-1,1,len(faces))[index]
        gain=1+.031*point+.032*cluster+.026*patina
        edge=(u==0)|(u==w[index]-1)|(v==0)|(v==h[index]-1)
        # Sparse verdigris in recessed brass, scratches in the raised rim.
        old=typ=='brass'
        metal=(typ=='metal')|old
        gain[metal]+=(.053*edge+.064*cluster+.055*point+.048*patina)[metal]
        fleck=old & (point+cluster*.81+patina*.48>1.386)
        dye[fleck]=.34*dye[fleck]+.66*np.array([54,103,88])
        gain[(typ=='metal')&(cluster+.54*point>1.29)]+=.083
        gain[typ=='light']=1
        gain[typ=='wax']= (1+.024*point+.022*cluster+.015*patina)[typ=='wax']
        gain[typ=='flame']= (1+.019*point)[typ=='flame']
        gain[typ=='ghost']= (1+.059*point+.04*cluster+.014*patina)[typ=='ghost']
        gain*=np.array([f.light for f in faces])[index]
        tex=np.zeros((size,size,3),'uint8')
        tex[y[index]+v,x[index]+u]=np.clip(dye*gain[:,None],1,255).astype('uint8')
        for left,top,width,height in zip(x,y,w,h):
            part=tex[top-1:top+height+1,left-1:left+width+1]
            part[:,0]=part[:,1];part[:,-1]=part[:,-2]
            part[0]=part[1];part[-1]=part[-2]
        out=io.BytesIO()
        Image.fromarray(tex).save(out,format='PNG')
        return out.getvalue(),size
