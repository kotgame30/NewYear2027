"""Wool, worn metal, birch grain and windward frost, in bone-local coordinates."""
from sculpt import *
class Painted(Rig):
    def atlas(self,faces):
        rng=np.random.default_rng(2412)
        flags={}
        for b in self.bones:
            for f in b.faces:
                flags[id(f)]=b.key
                rate=4.176 if b.key in ('mask','hood','wrap') else (2.952 if b.key.startswith('silk_') else 2.26)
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
            if abs(ny)>=.7:s=x
            if abs(ny)>=.7:s=x
            width=.426 if bone in ('mask','hood') else .616 if bone.startswith(('boot','silk','wrap','hand','arm')) else .729
            i=(s+.017)//width;j=(t+.219)//width
            xgr=np.sin(i*3.916+j*2.761+seed)+.726*np.cos(1.684*i-2.61*j)
            value+=.061*xgr
            cloth=f.mat in (CLOTH,COAL,WEFT,PATCH)
            if cloth:
                value+=.075*np.cos(i*1.632)+.061*np.sin(j*1.31+i*4.68)
                if bone in ('hood','chest'):
                    value*=.997+.058*np.cos(6.735*seed)
                fray=rng.random(x.shape)+.09*np.cos(1.73*i)
                if bone.startswith(('front_','back_','wing_','side_')):
                    value*=.824+.196*easev(-y/17)
                    cold=easev((-y-8.166)/17.156)
                    diffuse+=cold[:,:,None]*[9,11,14]
                    fray+=.055*cold
                    value*=1+.105*np.cos(.943*i+.511*j)
                frost=(fray>1.063)&(ny>-.34)
                diffuse[frost]=[114,122,147]
                if bone.startswith('sleeve_'):
                    diffuse[(y<-13.46)&(fray>.767)]=[151,161,188]
                    diffuse[(y>.37)&(fray>.451)]=[163,176,208]
                if bone=='hood':
                    diffuse[(y>10.42)&(fray>.853)&(ny>-.15)]=[107,119,155]
                if bone.startswith('front_'):
                    # Varying amounts of snow caught at the opened seams.
                    edge=(-y-13.45-.944*np.maximum(0,-x-1.6)+.832*xgr)
                    dry=(edge>2.31)&(fray>.897)
                    diffuse[dry]=[97,102,128]
            elif f.mat in (CARMINE,WINE,WOOL,BLOOD):
                value+=.027*np.cos(i*2.18)+.063*np.sin(1.988*j)
                value*=.931+.076*np.cos(t*2.735)
                diffuse[:,:,2]+=3*np.cos(i*1.885+j)
            elif f.mat.mode=='wood':
                value+=.051*np.sin(i*2.729)+.077*np.sin(i*1.033+j*.733)
                if bone.startswith(('thigh','shin','arm','hand','sleeve')):
                    value+=.084*np.sin(7*s+.45*t)
                if bone=='mask':
                    value+=.051*np.sin(i*.931+j*.271)
                    value*=1-.117*easev((y-.246)/2.79)
                    if f.mat is BIRCH:
                        knot=(rng.random(x.shape)>.954)&(xgr<.27)
                        diffuse[knot]=[149,139,135]
                if bone.startswith('boot'):value*=.842
            elif f.mat.mode=='metal':
                value+=.074*np.cos(i*2.612+j*4.219)
                if f.h>2 and f.w>2:value[(xx==0)|(yy==0)]*=1.143
            elif f.mat.mode=='snow':
                value=1+(value-1)*.52
            rgb=np.clip(value[:,:,None]*diffuse,0,255).astype('uint8')
            left,top=f.uv
            atlas[top-1:top+f.h+1,left-1:left+f.w+1]=np.pad(rgb,((1,1),(1,1),(0,0)),mode='edge')
        out=io.BytesIO()
        Image.fromarray(atlas).save(out,format='PNG')
        return out.getvalue(),n
def easev(x):
    x=np.clip(x,0,1)
    return x*x*(3-2*x)
