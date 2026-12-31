"""Indexed feather fields, facet wear and jewellery for bestiary plate 08."""
from pathlib import Path
import sys
if not (Path(__file__).parent/'art/mesh.py').is_file():
    sys.path.insert(0,str(Path(__file__).resolve().parents[3]/'wanderers'))
from art.mesh import *

class Raven(Rig):
    def atlas(self,faces):
        for f in faces:
            a,b,c,d=f.ps
            rate={'flight':.986,'cover':1.13,'barb':1.461,'metal':3.51,'light':3.13,'stone':1.96}.get(f.mat.mode,1.416)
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
        rng=np.random.default_rng(202708)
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
        gain=1+.103*point+.079*cluster+.054*patina
        edge=(u==0)|(u==w[index]-1)|(v==0)|(v==h[index]-1)
        wear=typ=='metal'
        gain[wear]+=(.119*edge+.086*cluster+.036*point)[wear]
        gain[typ=='light']=1
        # Quills are painted in their own local space before rig posing. Broken
        # bands of petrol blue turn green only at the free tips of the primaries.
        for mode in ('flight','cover'):
            take=typ==mode
            if not np.any(take):continue
            R=np.array([getattr(f.mat,'span',1.)for f in faces])[index[take]]
            W=np.array([getattr(f.mat,'width',1.)for f in faces])[index[take]]
            p=np.array([f.ps for f in faces])[index[take]]
            a=U[take,None];b=V[take,None]
            coords=(p[:,0]*(1-a)+p[:,1]*a)*(1-b)+(p[:,3]*(1-a)+p[:,2]*a)*b
            tail=np.array([getattr(f.mat,'tail',False) for f in faces])[index[take]]
            coords[tail]=np.stack((-coords[tail,2],-coords[tail,0],coords[tail,1]),axis=1)
            t=coords[:,0]/R
            across=coords[:,1]/W
            row=np.clip(np.floor(1.7+across*3),0,2)
            band=t+.054*point[take]+.029*cluster[take]-.103*row
            if mode=='flight':
                col=np.select([band<.16,band<.334,band<.487,band<.605,band<.721,band<.836],[0,1,2,3,4,5],6)
                colors=np.array([[21,20,36],[28,28,51],[37,39,71],[41,47,83],[40,73,100],[36,109,119],[28,139,145]])
                col[t>=.932]=np.maximum(col[t>=.932],5)
            else:
                col=np.select([band<.15,band<.357,band<.556,band<.766],[0,1,2,3],4)
                colors=np.array([[21,20,36],[30,30,51],[40,41,73],[51,51,93],[67,67,125]])
            dye[take]=colors[col]*(dye[take]/219)
            gain[take]*=np.where(row==1,1.068,.982)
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
