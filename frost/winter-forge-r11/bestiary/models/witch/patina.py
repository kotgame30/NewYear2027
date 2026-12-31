"""Paint the cut edges of the pastry, velvet nap, scuffed boots and glaze."""
from pathlib import Path
import sys
if not (Path(__file__).parent/'art/mesh.py').is_file():
    sys.path.insert(0,str(Path(__file__).resolve().parents[3]/'wanderers'))
from art.mesh import *

class Witch(Rig):
    def atlas(self,faces):
        for f in faces:
            a,b,c,d=f.ps
            rate={'biscuit':1.39,'icing':1.44,'face':2.8,'berry':2.,'metal':2.14,'light':1.07,'boot':1.42,'plum':1.127,'linen':1.21}.get(f.mat.mode,1.52)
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
        rng=np.random.default_rng(202710)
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
        gain=1+.063*point+.052*cluster+.022*patina
        edge=(u==0)|(u==w[index]-1)|(v==0)|(v==h[index]-1)
        gain+=np.where(typ=='metal',.101*edge+.059*point+.053*patina,0.)
        gain+=np.where((typ=='biscuit')|(typ=='face'),-.038*edge+.034*cluster+.036*point,0.)
        gain+=np.where((typ=='biscuit')&(point+.43*cluster<-.99),-.091,0.)
        gain+=np.where(typ=='plum',.062*patina+.047*cluster+.039*point+.028*edge,0.)
        gain+=np.where(typ=='boot',.054*point+.069*cluster,0.)
        gain[typ=='icing']= (1+.025*point+.031*cluster+.031*patina)[typ=='icing']
        gain[typ=='light']=1
        gain[typ=='glass']= (1+.043*point+.058*cluster+.044*patina)[typ=='glass']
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
