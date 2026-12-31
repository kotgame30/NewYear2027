"""Parametric fabric patterns, chipped paint and contact shading for the UV islands."""
from sculpt import *
class WinterRig(Rig):
    def atlas(self,faces):
        rng=np.random.default_rng(411)
        flags={}
        for b in self.bones:
            for f in b.faces:
                flags[id(f)]=b.key
                rate=5 if f.mat is scarf else (2.65 if b.key=='pail' else 1.53)
                f.w=max(1,round(f.w*rate/1.5))
                f.h=max(1,round(f.h*rate/1.5))
        n=512
        while 1:
            x=y=row=0
            for f in sorted(faces,key=lambda v:-v.h):
                if x+f.w+2>n:x=0;y+=row;row=0
                f.uv=(x+1,y+1)
                x+=f.w+2;row=max(row,f.h+2)
            if y+row<=n:break
            n*=2
        atlas=np.zeros((n,n,3),'uint8')
        for f in faces:
            bone=flags[id(f)]
            yy,xx=np.mgrid[0:f.h,0:f.w]
            # Bilinear interpolation of bone-local coordinates gives the collar a
            # continuous snowflake pattern all the way round the turn of the neck.
            u=(xx[:,:,None]+.5)/f.w;v=(yy[:,:,None]+.5)/f.h
            a,b,c,d=np.asarray(f.ps)
            pp=(1-v)*(a*(1-u)+b*u)+v*(d*(1-u)+c*u)
            x,y,z=pp.transpose(2,0,1)
            diffuse=np.array(f.mat.rgb,dtype=float)*np.ones_like(pp)
            seed=rng.random()
            value=rng.uniform(-.058,.058,xx.shape)+1+(.5-seed)*.065
            nx,ny,nz=f.normal
            value+=.021*np.sin(np.floor(x*.67+z*.91)*2+np.floor(y)*7+seed*3)
            value*=f.light
            if f.mat is scarf:
                if bone=='cowl':
                    s=8.6*np.arctan2(x,z)+3.0
                    t=y
                    value*=1-.15*np.exp(-y*y*6)
                elif bone=='flap':
                    s=-y+.52;t=x
                else:
                    nseg=5.01 if bone.startswith('banner')else 4.42
                    s=int(bone[-1])*nseg-x+.12;t=y
                # One motif every 6.7 model units, red thread and oat wool.
                a1=np.floor((s%6.7)*5).astype(int);b1=np.floor((t+.1)*5).astype(int)
                edge=a1<6
                j=np.abs(b1)
                k=np.abs(a1-19)
                motif=(j<=7)&(k<=7)&(((j<2)&(k<2))|((j<=1)&(k>=3))|((k<=1)&(j>=3))|((abs(j-k)<=1)&(j<=5)&(j>=3)))
                yy2=np.floor(t*5);xx2=np.floor(s*5)
                value*=.953+.085*((xx2+np.abs((yy2%6)-3))%2)
                value*=np.where(np.abs(t)>1.65,.78,1.)
                diffuse[edge|motif]=[255,226,194]
            elif f.mat.mode=='snow':
                value=1+(value-1)*.84
                # Painted occlusion under the raised details
                if bone=='drift':
                    value*=.85+.15*np.minimum(1,y/9)
                    value*=1-.08*np.exp(-((y-10.07)**2+x*x)*.28)
                if bone=='chest':
                    value*=1-.19*easev((y-5.8)/3)
                    value*=1-.09*np.exp(-((y-5.65)**2+x*x)*.35)
                    value*=1-.045*easev((1.6-y)/1.5)
                if bone=='head':
                    value*=1-.27*easev((y-7.3)/2)
                    value*=1-.18*easev((2.3-y)/2.3)
                    value*=1-.14*np.exp(-((y-4.45)**2+x*x)*.51)*(z>5)
                    value*=1-.08*np.exp(-((y-6.1)**2+(np.abs(x)-3.5)**2)*.34)*(z>5)
                value*=1-.02*(np.cos(x//1.2*6.86+y//1.2*3.1+z//1.4*7.23))
            elif f.mat.mode=='wood':
                value+=np.cos(5*xx+seed*22+yy//3)*.06
            elif f.mat.mode=='metal' and bone in ('pail','handle'):
                phase=np.floor(np.arctan2(z,x)*17)
                streak=2*np.sin(phase*1.17+1.6)+np.sin(y*1.75+phase*.75)+np.sin(x*5.7+y*3.1+z)
                rust=(streak>2.66)&(y<7.7)
                value*=.99+.11*np.sin(phase*1.24)+.05*np.sin(xx-yy+seed)
                diffuse[rust]=[110,68,57]
                if f.h>2 and f.w>2:value[(xx==0)|(yy==0)]*=1.067
            rgb=np.clip(value[:,:,None]*diffuse,0,255).astype('uint8')
            left,top=f.uv
            atlas[top-1:top+f.h+1,left-1:left+f.w+1]=np.pad(rgb,((1,1),(1,1),(0,0)),mode='edge')
        out=io.BytesIO()
        Image.fromarray(atlas).save(out,format='PNG')
        return out.getvalue(),n
def easev(x):
    x=np.clip(x,0,1)
    return x*x*(3-2*x)
