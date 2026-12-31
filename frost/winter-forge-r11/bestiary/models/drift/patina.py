"""Paint the snowpack, clear ice fringe and wind-rounded powder in model space."""
from pathlib import Path
import sys
if not (Path(__file__).parent/'art/mesh.py').is_file():
    sys.path.insert(0,str(Path(__file__).resolve().parents[3]/'wanderers'))
from art.mesh import *

class Drift(Rig):
    def atlas(self,faces):
        for f in faces:
            a,b,c,d=f.ps
            rate={'snow':.982,'fir':1.54,'ice':1.11,'glint':1.32,'coal':1.087,'bud':1.717}.get(f.mat.mode,1.41)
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
        rng=np.random.default_rng(202711)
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
        gain=1+.057*point+.052*cluster+.021*patina
        normal=np.array([f.normal for f in faces])[index]
        # Continuous grain under the digital snow. The colour transitions are
        # quantised in texel space. Low ledges pick up bounce from blue ice.
        powder=(typ=='snow')|(typ=='bud')
        P=np.array([f.ps for f in faces])[index]
        a=U[:,None];b=V[:,None]
        xyz=(P[:,0]*(1-a)+P[:,1]*a)*(1-b)+(P[:,3]*(1-a)+P[:,2]*a)*b
        large=np.floor(xyz*.417)
        bank=np.sin(large[:,0]*3.873+large[:,1]*2.799+large[:,2]*.637)
        value=1+.044*point+.036*cluster+.016*patina+.016*bank
        cap=(normal[:,1]>.62)&powder
        value[cap]+=.022
        low=(typ=='snow') & (normal[:,1]<.41)
        tint=np.clip((6.34-xyz[:,1])*.075,0,.65)*(1.+.102*cluster)
        dye[low]+=tint[low,None]*np.array([-26,-13,4])
        # Gentle contact shadows along adjacent steps in the main body.
        take=typ=='snow'
        pts=xyz[take]+normal[take]*.139
        shade=np.zeros(len(pts))
        for lo,hi in self.ledges:
            margin=np.maximum(lo-pts,pts-hi)
            touch=np.maximum(0,1.0-np.maximum(margin,0).sum(axis=1)/2.19)
            diff=np.abs(np.sum((np.abs(pts-(hi+lo)/2)-(hi-lo)/2)*normal[take],axis=1))
            same=(np.abs(diff-.139)<.018)&(np.sum(margin<=0,axis=1)>=2)
            shade=np.maximum(shade,touch*(~same))
        value[take]*=1-.132*shade
        gain[powder]=value[powder]
        dye[powder]+=np.array([-13.,-11.,1.])
        # Warmer, sunward highlights along the high banks and a cooler penumbra
        # on surfaces turned away from the apricot light.
        sun=np.maximum(0,(normal[:,0]*.37-normal[:,2]*.74+normal[:,1]*.825))
        dye[cap]+=np.array([18.,9.,0.])
        dye[powder]+=np.outer(sun[powder],np.array([11.,4.,0.]))
        dye[powder]+=np.outer(np.maximum(0,-normal[powder,0]),np.array([-10.,-7.,0.]))
        # Icy facets have an individually shaded, luminous lower lip.
        ice=typ=='ice'
        code=np.array([getattr(f.mat,'depth',1.) for f in faces])[index]
        rel=np.clip(-xyz[:,1]/code,0,1)
        ramp=np.clip(rel+.056*cluster+.042*point,0,1)
        dye[ice]=np.stack([np.interp(ramp[ice],[0,.32,.71,.926,1.],[83,101,124,145,167]),
                           np.interp(ramp[ice],[0,.32,.71,.926,1.],[102,138,178,215,232]),
                           np.interp(ramp[ice],[0,.32,.71,.926,1.],[172,208,240,255,255])],axis=1)
        gain[ice]=(1+point*.045+cluster*.037)[ice]
        gain[typ=='light']=1
        gain[typ=='coal']=(1+.122*point+.092*cluster)[typ=='coal']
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
