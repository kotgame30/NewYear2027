"""Joint-local, pixel-painted guard hairs, twilight undercoat and translucent-looking facets."""
from sculpt import *
class Painted(Rig):
    def atlas(self,faces):
        rng=np.random.default_rng(2412)
        flags={}
        for b in self.bones:
            for f in b.faces:
                flags[id(f)]=b.key
                rate=(3.84 if b.key in ('head','jaw') or b.key.startswith(('ear','eye','crest')) else 2.28)
                f.w=max(1,round(f.w*rate/1.5))
                f.h=max(1,round(f.h*rate/1.5))
                if b.key.startswith(('upper','shin','wrist')):
                    # Local Y represents a whole segment, so sample at its in-game length.
                    a,c,d,e=f.ps
                    f.w=max(f.w,round(16*max(abs(a[1]-c[1]),abs(d[1]-e[1]))))
                    f.h=max(f.h,round(16*max(abs(c[1]-d[1]),abs(a[1]-e[1]))))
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
            if abs(ny)>=.7:s=x
            limb=bone.startswith(('upper','shin','wrist'))
            if limb:
                s=z if abs(nx)>.56 else x
                t=y*7
            scale=1.027 if bone.startswith(('head','ear','paw')) else 1.137
            if bone.startswith('crest'):scale=.55
            i=(s+.1)//scale;j=(t+.18)//scale
            fleck=np.cos(i*2.7+j*3.92)+.78*np.sin(i*1.886+j*2.45+seed)
            if f.mat.mode=='cloth':
                value=1+(value-1)*.753+.06*fleck+.036*np.sin(i*5.64+j*2.213)
                if f.mat in (WHITE,PEARL,LILAC,DOVE):value=1+(value-1)*.633
                if f.mat is RIBS:
                    # Stepped silver undercoat and a deep blue-black saddle.
                    level=(y+.356*fleck+.37*np.cos(i*2.19)+.17*np.sin(j))//1.075
                    table=np.array([[218,222,247],[187,200,231],[155,172,212],[131,151,192],
                                    [107,126,171],[80,98,144],[60,70,113],[48,56,89],[41,49,81],[38,46,77]])
                    diffuse=table[np.clip(level.astype(int)+5,0,len(table)-1)]
                if f.mat is BRUSH:
                    value+=.196*np.clip(-y/3,-1,1)
                    if bone=='brush_3':
                        diffuse[:]=[188,203,231]
                    elif bone=='brush_2':
                        diffuse[:]=[110,129,169]
                if f.mat is MASK:
                    value+=.073*np.sin(j*1.61)+.113*np.clip(-y*.5,-1,1)
                if limb:
                    if bone.startswith('upper'):
                        g=np.clip(np.floor((.53-y)*6+.43*fleck)/8,0,1)
                        diffuse=np.array([45,54,94])+(np.array([157,174,208])-np.array([45,54,94]))*g[:,:,None]
                    elif bone.startswith('shin'):value+=.14*(-y-.28)
                    else:
                        g=np.clip(np.floor((.064-y)*5+.31*fleck)/4,0,1)
                        diffuse=diffuse+(np.array([222,224,244])-diffuse)*g[:,:,None]
                if limb:value=1+(value-1)*.774
                if bone.startswith('paw'):value*=.831+.176*easev(y/2.42)
                if bone.startswith('ear') and f.mat is LILAC:value*=.95+.12*easev(y/4.731)
            elif bone.startswith('crest'):
                value+=.084*fleck+.083*np.sin(i*4.08+j*2.88)
                if f.mat is GLASS:diffuse[:,:,1]+=11*np.cos(5.5*i-1.773*j)
            elif f.mat.mode=='light':
                value=1+.56*(value-1)+.04*fleck
            rgb=np.clip(value[:,:,None]*diffuse,0,255).astype('uint8')
            left,top=f.uv
            atlas[top-1:top+f.h+1,left-1:left+f.w+1]=np.pad(rgb,((1,1),(1,1),(0,0)),mode='edge')
        out=io.BytesIO()
        Image.fromarray(atlas).save(out,format='PNG')
        return out.getvalue(),n
def easev(x):
    x=np.clip(x,0,1)
    return x*x*(3-2*x)
