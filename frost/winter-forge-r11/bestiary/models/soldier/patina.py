"""Maple grain, scuffed lacquer, frost and patinated brass in joint-local coordinates."""
from sculpt import *
class Painted(Rig):
    def atlas(self,faces):
        rng=np.random.default_rng(411)
        flags={}
        for b in self.bones:
            for f in b.faces:
                flags[id(f)]=b.key
                rate=5 if b.key in ('shako','head','jaw','chest','key','musket') else 3.45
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
            if f.mat.mode=='wood':
                s=x if abs(nz)>=abs(nx) else z
                if abs(ny)>.85:s=x+.18*z
                t=y if abs(ny)<.85 else z
                if bone=='musket':s,t=y,z
                width=1.09 if bone in ('head','shako') else 1.39
                planks=np.floor((s+.05)/width)
                seam=((s+.05)%width)<.12
                value+=np.cos(8.71*planks+1.6)*.051
                value+=np.sin(11*s+np.sin(t*1.12+s*2.7)*.43)*.048
                value+=np.cos(5.34*s+.4*t)*.03
                value-=.12*seam
                bright=f.mat in (maple,maple2,ivory,fur)
                if bone=='head' and f.mat in (maple,maple2,rosy):
                    value*=1-.17*easev((y-4.16)/1.52)
                    value*=1-.09*easev((1.1-y)/1.17)
                    value*=1-.134*np.exp(-((y-3.07)**2+x*x)*.6)*(z>3)
                elif bone=='shako':
                    value*=1-.24*np.exp(-(x*x+(y-4.51)**2)*.28)*(z>3)
                elif bone=='chest':
                    value*=1-.21*easev((y-8.67)/1.93)
                    value*=1-.22*np.exp(-(np.minimum.reduce([abs(y-q) for q in (4.11,6.17,8.2)])**2)*3)*(abs(x)<3)*(z>2.25)
                elif bone.startswith(('boot','skirt','shin','sleeve','thigh','arm')):
                    value*=1-.132*easev((y+1.95)/2)
                if f.mat in (red,scarlet,navy,blue,boot,rosy,indigo):
                    pits=np.sin(1.26*s+1.73*t+seed*3)+.8*np.cos(2.143*t-4.24*s)+.57*np.sin(8.17*s+3.46*t)
                    chips=(pits+rng.random(x.shape)*.93>3.013)
                    diffuse[chips]=[182,113,80] if f.mat not in (blue,navy,indigo,boot) else [126,93,82]
                    edgechip=(xx==0)|(xx==f.w-1)|(yy==0)|(yy==f.h-1)
                    value+=.235*edgechip*(rng.random(x.shape)>.883)
                    if bone=='head' and f.mat is rosy:
                        diffuse[(x>3.74)&(y<2.62)&(rng.random(x.shape)>.37)]=[225,157,122]
                    if bone=='shako':
                        pat=np.sin(4*z+2.7*y)+np.sin(y*5.2-z*1.26)+rng.random(x.shape)*2.12
                        wear=(abs(nx)>.7)&(y<3.6)&(y>1.17)&(z<.38)&(pat>2.31)
                        diffuse[wear]=[148,124,111]
                    if bone.startswith('boot_'):
                        ice=(y<(-1.32+.17*np.sin(z*1.44)))&(y>-2.14)&(rng.random(x.shape)>.63)
                        diffuse[ice]=[170,188,225]
            elif f.mat.mode=='metal':
                s=x if abs(nz)>.55 else z
                value+=.06*np.cos(3*s+1.8*y+seed)+.061*np.sin(1.39*s-2.683*y+3*seed)
                value+=.046*np.sin(9.092*s+1.223*y)
                if f.h>2 and f.w>2:
                    value[(xx==0)|(yy==0)]*=1.108
                    value[(xx==f.w-1)|(yy==f.h-1)]*=.922
                if bone=='key':
                    value*=1-.157*np.exp(-((y+.62)**2+(x-.37)**2)*.38)
            elif f.mat.mode=='light':value*=.99
            rgb=np.clip(value[:,:,None]*diffuse,0,255).astype('uint8')
            left,top=f.uv
            atlas[top-1:top+f.h+1,left-1:left+f.w+1]=np.pad(rgb,((1,1),(1,1),(0,0)),mode='edge')
        out=io.BytesIO()
        Image.fromarray(atlas).save(out,format='PNG')
        return out.getvalue(),n
def easev(x):
    x=np.clip(x,0,1)
    return x*x*(3-2*x)
