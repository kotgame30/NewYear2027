"""Flecked wrapping paper, foil, bone and dark carved wooden paws."""
from sculpt import *
class Painted(Rig):
    def atlas(self,faces):
        rng=np.random.default_rng(2412)
        flags={}
        for b in self.bones:
            for f in b.faces:
                flags[id(f)]=b.key
                rate=3.36 if b.key in ('body','lid','mask') else 2.94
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
            s=(x if abs(nz)>=abs(nx) else z)
            t=(y if abs(ny)<.7 else z)
            # Keep large pixel patches across face boundaries, plus small edge wear.
            if abs(ny)>=.7:s=x
            h=.643 if bone in ('body','lid') else .502
            I=(s+.041)//h;J=(t+.08)//h
            texel=np.sin(5.18*I+2.271*J+seed*3)+.79*np.cos(1.274*I+1.9*J)
            if f.mat in (PAPER,LAC,GARNET,OX):
                value+=texel*.096+.056*np.cos(pi*(I+J))+.041*np.sin(I*2.145)
                diffuse[:,:,2]+=3*np.cos(.93*I+2.911*J)
                if bone=='body':
                    value*=.874+.139*easev(y/7)
                    value*=1-.142*easev((y-7.9)/.7)
                if bone=='lid':value*=.87+.116*easev(y/2.95)
            elif f.mat.mode=='metal':
                value+=texel*.059+.038*np.cos(I*1.63)+.022*np.sin(J*3.48)
                if f.mat in (RIBBON,TAIL,KNOT):
                    diffuse[:,:,1]+=6*np.sin(I*6.911+J*2.231)
                    value*=1+.044*np.cos((s//.667)*2.138)
                    if bone=='body':value*=.971+.102*easev(y/8.9)
                    if bone.startswith('loop_'):value*=.883+.117*easev(y/4.5)
            elif f.mat.mode=='wood':
                value+=texel*.078+.081*np.sin(6.48*(s//.45)+.73*(t//1.05)+seed*4)
                value*=.85+.149*easev(y*(1 if bone.startswith('shin_') else .5))
            elif f.mat in (IVORY,VANILLA):
                value+=texel*.055
                value*=.77+.26*easev(abs(y)/1.824)
            elif bone=='throat':
                diffuse[:]=[34,8,19] if f.mat is THROAT else f.mat.rgb
                value=1+.088*texel+.038*np.cos(9*s+4*t)
                if f.mat is THROAT:value*=.842
            elif f.mat.mode!='light':
                value+=texel*.079
            else:
                value=1+(value-1)*.471
            rgb=np.clip(value[:,:,None]*diffuse,0,255).astype('uint8')
            left,top=f.uv
            atlas[top-1:top+f.h+1,left-1:left+f.w+1]=np.pad(rgb,((1,1),(1,1),(0,0)),mode='edge')
        out=io.BytesIO()
        Image.fromarray(atlas).save(out,format='PNG')
        return out.getvalue(),n
def easev(x):
    x=np.clip(x,0,1)
    return x*x*(3-2*x)
