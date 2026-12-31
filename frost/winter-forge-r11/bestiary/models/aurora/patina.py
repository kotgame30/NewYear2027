"""Polar light, brushed snow and bands of colour under opal ice."""
from pathlib import Path
import sys
if not (Path(__file__).parent/'art/mesh.py').is_file():
    sys.path.insert(0,str(Path(__file__).resolve().parents[3]/'wanderers'))
from art.mesh import *

LIT=('opal','quill','aurora','silver','rime','mist','violet','floe')
def milk(c='e7eeff'):return Dye(c,'rime',1,.319)
def lace(c='adbce0'):return Dye(c,'silver',1,.398)
def night(c='182951'):return Dye(c,'sky',1,.324)
def rim(c='d2edff',t=.916):return Dye(c,'floe',t,.716)
def dust(c='88dfff'):return Dye(c,'mist',.837,.918)
def tint(f,uv):
    f.mapuv=uv

class Aurora(Rig):
    def atlas(self,faces):
        for f in faces:
            a,b,c,d=f.ps
            rate={'opal':1.556,'quill':1.542,'aurora':1.518,'rime':1.86,'silver':1.963,'light':1.98,'sky':1.63,'floe':1.48,'mist':1.44,'violet':1.78}.get(f.mat.mode,1.56)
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
        rng=np.random.default_rng(202713)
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
        px=np.array([getattr(f,'mapuv',((0.,0.),)*4)for f in faces])[index]
        S,T=((px[:,0]*(1-U[:,None])+px[:,1]*U[:,None])*(1-V[:,None])+
             (px[:,3]*(1-U[:,None])+px[:,2]*U[:,None])*V[:,None]).T
        edge=(u==0)|(u==w[index]-1)|(v==0)|(v==h[index]-1)
        gain=1+.069*point+.052*cluster+.024*patina
        sky=typ=='sky'
        gain[sky]+=(.081*cluster+.048*point+.056*patina)[sky]
        white=(typ=='rime')|(typ=='silver')
        # A painted rim on the white mask stays visible under the moon.
        gain[white]=(1+.046*point+.057*cluster+.037*patina+.038*edge)[white]
        gain[white]*=1-.174*np.maximum(0,-normal[white,1])-.074*abs(normal[white,0])
        gain[typ=='light']=1
        for layer,colors in (
             ('opal',[(12,22,54),(27,43,87),(48,81,153),(73,136,188),(90,193,217),(122,245,219)]),
             ('quill',[(13,21,55),(24,38,86),(46,61,136),(87,98,195),(127,130,238),(197,137,255)]),
             ('aurora',[(11,23,56),(27,42,87),(56,83,151),(78,121,199),(111,167,229),(153,209,255)])):
            a=typ==layer
            t=np.clip(T[a]+.033*cluster[a]+.017*point[a]+.033*patina[a]+.027*np.sin(S[a]*9.21+patina[a]*3),0,1.0)
            for channel in range(3):
                dye[a,channel]=np.interp(t,[0,.312,.535,.744,.874,1.],[c[channel]for c in colors])
            strength=np.maximum(0,(t-.627)*2.68)
            shiver=(point[a]+.62*cluster[a]>.781)*strength
            dye[a]+=np.outer(shiver,[62.,54.,42.])
            # Side facets and a narrow backlit leading edge on each feather.
            band=np.clip((.137-np.minimum(S[a],1-S[a]))*7.33,0,1)
            dye[a]+=np.outer(band*strength,[46.,32.,29.])
            gain[a]=1.057+.073*point[a]+.054*cluster[a]+.047*patina[a]
        g=typ=='violet'
        if np.any(g):
            blend=(.5+.5*np.cos((T[g]-.231)*tau*2.813+point[g]*.46+.367*cluster[g]))[:,None]
            dye[g]=np.array([153,127,244])+(np.array([101,231,218])-np.array([153,127,244]))*blend
            gain[g]*=.601+.448*np.minimum(1,T[g]*2.71)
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
