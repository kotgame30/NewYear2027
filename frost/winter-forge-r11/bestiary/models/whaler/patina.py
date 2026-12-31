"""Pixel patina for icy canvas, tarred rope, kelp and oxidised iron."""
from pathlib import Path
import sys
if not (Path(__file__).parent/'art/mesh.py').is_file():
    sys.path.insert(0,str(Path(__file__).resolve().parents[3]/'wanderers'))
from art.mesh import *

class Whaler(Rig):
    def atlas(self,faces):
        for f in faces:
            a,b,c,d=f.ps
            rate={'oil':1.39,'kelp':1.48,'brine':1.97,'rust':2.54,'metal':2.04,'light':1.47,'boot':1.21,'rope':1.49,'snow':1.83,'glass':1.84,'wool':1.642}.get(f.mat.mode,1.35)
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
        rng=np.random.default_rng(202712)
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
        normal=np.array([f.normal for f in faces])[index]
        p,q,r,s=np.array([f.ps for f in faces])[index].transpose(1,0,2)
        xyz=(p*(1-U[:,None])+q*U[:,None])*(1-V[:,None])+(s*(1-U[:,None])+r*U[:,None])*V[:,None]
        X,Y,Z=xyz.T
        edge=(u==0)|(u==w[index]-1)|(v==0)|(v==h[index]-1)
        gain=1+.088*point+.069*cluster+.028*patina
        # The weave becomes more worn along creases. The shoulder faces the
        # light from the crack in the ice, so folds grow colder in the hollows.
        wax=typ=='oil'
        gain[wax]+=(.081*cluster+.052*point+.034*edge+.031*patina)[wax]
        gain[wax]+=np.sin(.6*X+Z*.73+cluster*.3)[wax]*.044
        gain[wax]*=1-.145*np.maximum(-normal[wax,1],0)
        dye[wax,2]+=np.maximum(0,(point+cluster*.68)*14)[wax]
        gloss=wax&(cluster+point*.69>1.174)
        dye[gloss]+=np.array([3,5,21])
        rust=typ=='rust'
        rough=typ=='metal'
        gain[rust|rough]+=(.109*edge+.074*point+.053*patina)[rust|rough]
        verdigris=rust&(cluster+point*.797+.333*patina<-.823)
        dye[verdigris]=np.array([133,79,47])*(1.34+.316*point[verdigris,None])
        dye[rust&(cluster+point*.439>1.24)]=[144,166,182]
        gain[typ=='brine']+=(.07*point+.088*cluster+.044*edge)[typ=='brine']
        g=typ=='kelp'
        gain[g]+=(.128*cluster+.071*point+.127*patina)[g]
        gain[typ=='rope']+=(.066*point+.059*cluster+.049*patina)[typ=='rope']
        gain[typ=='wool']+=(.078*(-1.)**(u//2)+.052*cluster)[typ=='wool']
        g=typ=='boot'
        gain[g]+=(.12*cluster+.054*point+.075*patina+.071*edge)[g]
        dye[g]+=np.array([-2,1,7])
        gain[typ=='snow']=(1+.024*point+.062*cluster)[typ=='snow']
        gain[typ=='light']=1
        gain[typ=='glass']=(1+.054*point+.069*cluster+.059*patina)[typ=='glass']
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
