"""Indigo chitin, smoky quartz and amethyst. Facet and texel coordinates
are independent, so colour bands stay continuous across a bend."""
from pathlib import Path
import sys
if not (Path(__file__).parent/'art/mesh.py').is_file():
    sys.path.insert(0,str(Path(__file__).resolve().parents[3]/'wanderers'))
from art.mesh import *

LIT=('amethyst','glass','enamel','ray','spark')
def plate(c='332952'):
    return Dye(c,'shell',1,.29)
def flint(c='58457b'):
    return Dye(c,'basalt',1,.36)
def thread(c='d2c3ff',a=.72):
    return Dye(c,'ray',a,.74)

class Crystal(Rig):
    def atlas(self,faces):
        for f in faces:
            a,b,c,d=f.ps
            rate={'amethyst':2.36,'shell':2.456,'basalt':1.81,'light':1.35,
                  'smoke':1.429,'glass':2.042,'enamel':2.785,'ray':.86}.get(f.mat.mode,1.98)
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
        rng=np.random.default_rng(202714)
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
        gain=1+.093*point+.052*cluster+.059*patina
        armor=(typ=='shell')|(typ=='basalt')
        gain[armor]+=(.063*cluster+.042*point+.056*patina+.023*edge)[armor]
        # Violet light on the upper edge and a cooler, almost black belly.
        gain[armor]*=np.clip(.811+.404*normal[armor,1]-.084*normal[armor,0],.52,1.416)
        gain[typ=='light']=1
        g=typ=='smoke'
        # Internal reflections in the dark geode. A thin seam of amethyst is
        # visible through the left and rear facets at glancing angles.
        A,B,C=T[g],S[g],patina[g]
        wave=np.cos(A*1.193+B*.231)+.666*np.sin(B*1.59-A*.49+C)
        flash=np.exp(-((A+1.48*np.cos(.48*B)+.881)**2)*.713)
        value=.833+.122*point[g]+.131*cluster[g]+.142*C+.084*wave
        gain[g]=value
        dye[g]+=np.outer(flash*np.clip(1+wave*.5+cluster[g],0,1.6),[22.,-4.,41.])
        stripe=np.exp(-((A-.225*B-1.6-.521*cluster[g])**2)*.582)
        ref=(wave+point[g]+.73*cluster[g]>2.056)*(.62+.53*(normal[g,1]>.19))
        dye[g]+=np.outer(stripe*(1.04+.409*point[g]),[74.,50.,54.])
        dye[g]+=np.outer(ref,[57.,32.,58.])
        # Each prism has four painted faces, a highlight along the original
        # cleavage plane, and a sharply faceted cap.
        for layer,keys,colors in (
          ('amethyst',[0,.127,.319,.526,.739,.81,1],
           [(164,81,233),(223,147,255),(148,76,237),(94,66,201),(80,111,225),(112,176,253),(192,241,255)]),
          ('glass',[0,.33,.62,.862,1],
           [(39,30,87),(78,78,145),(132,148,220),(179,208,255),(223,246,255)]),
          ('enamel',[0,.233,.46,.66,.845,1],
           [(89,68,146),(179,148,239),(123,99,205),(152,154,245),(183,206,255),(225,243,255)])):
            a=typ==layer
            t=np.clip(T[a]+.033*cluster[a]+.012*point[a]+.014*patina[a],0,1.)
            for c in range(3):
                dye[a,c]=np.interp(t,keys,[v[c] for v in colors])
            strength=np.clip((.19-np.minimum(S[a],1-S[a]))*4.5,0,1)
            dye[a]+=np.outer(strength,[27.,24.,30.])
            glint=point[a]+cluster[a]*.7>1.23
            dye[a]+=np.outer(glint,[53.,39.,34.])
            if layer=='amethyst' or layer=='enamel':
                # Cool, narrow specular plane and a reflected violet band.
                cut=np.clip((.246-S[a])*4.75,0,1)
                gleam=np.maximum(0,(point[a]*.39+cluster[a]*.5+.72*np.sin(t*23+patina[a]*5+S[a]*2)-.672))
                dye[a]+=np.outer(cut,[24.,27.,28.])+np.outer(gleam,[61.,42.,39.])
            gain[a]=1.03+.086*point[a]+.071*cluster[a]+.067*patina[a]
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
