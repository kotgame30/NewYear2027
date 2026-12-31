"""Joint-local texels for the worn wool, porous ice, rusty metal and the trapper's fur."""
from sculpt import *
class Painted(Rig):
    def atlas(self,faces):
        rng=np.random.default_rng(411)
        flags={}
        for b in self.bones:
            for f in b.faces:
                flags[id(f)]=b.key
                rate=4.65 if b.key in ('head','rifle','whistle') else 2.95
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
            if bone=='rifle':s,t=y,z
            pale=f.mat in (fur,fur2,linen)
            crease=f.mat in (coat,fern,lapel,dusk,flap,cap,cap2,fold,scarf,tassel,knuckle,felt,pants,cocoa)
            if f.mat.mode=='cloth':
                # Broad woven blocks aligned in joint-local space across the UV seams.
                ds=(.579 if pale else .81)
                I=(s+.044)//ds;J=(t+.1)//ds
                big=np.sin(5.154*I+2.271*J+1.178*z//3)+.79*np.cos(1.274*I+1.9*J)
                value+=big*(.097 if pale else .065)
                if pale:
                    value+=.064*np.cos(pi*(I+J))+.049*np.sin(I*5.91)
                elif crease:
                    value+=.043*np.cos(I*1.63)+.022*np.sin(J*3.48)
                    if f.mat in (coat,fern,lapel,flap,dusk):
                        value+=.036*np.sin(I*2.235+J*.75)
                        diffuse[:,:,1]+=3*np.cos(s//1.21*1.67+t//1.44*3.845)
                if bone=='chest':
                    value*=1-.24*easev((y-10.73)/2.919)
                    value*=1-.243*np.exp(-((y-8.951-.79*x)**2)*.416)*(z>2.41)*(z<3.667)
                if bone.startswith(('sleeve','arm','thigh','shin','panel','tail','gusset')):
                    value*=1-.186*easev((y+3.4)/3.41)
                if bone.startswith(('panel','tail','gusset')):
                    value*=1-.129*np.exp(-.4*((s%2.11)-.34)**2)
                    fray=(y<-8.59)&(rng.random(x.shape)+np.sin(s*3.16+t*1.62)>1.9)
                    diffuse[fray]=[109,103,84]
                if f.mat is thread:value+=.12
                if bone.startswith('hand'):value*=.964+.046*np.sin(8*t)
            elif f.mat.mode=='wood':
                value+=.047*np.cos(4*s+.3*np.sin(1.43*t))
                value+=.071*np.sin(6.48*(s//.436)+.73*(t//1.05)+seed*4)
                value+=.044*np.cos(4.09*t+7.13*s)
                if bone=='rifle':
                    streak=np.sin(6.692*s+np.floor(t*1.29)*.65)+np.cos(t*1.623+3.149*s)+rng.random(x.shape)
                    worn=streak>2.535
                    diffuse[worn]=[139,112,95]
                    frost=((t<-9.03)&(s>-.611)&(rng.random(x.shape)>.37))|((t>7.183)&(t<12)&(s>.042)&(rng.random(x.shape)>.57))
                    diffuse[frost]=[178,184,203]
            elif f.mat.mode=='metal':
                if f.mat in (barrel,bright,rust,lock):
                    oxide=np.sin(s*5.81+t*3.61)+np.cos(t*2.26+5.681*s)+rng.random(x.shape)
                    diffuse[oxide>1.873]=[129,81,62]
                    diffuse[oxide>2.586]=[147,100,66]
                    if bone=='rifle':
                        icy=(s>.807)&(rng.random(x.shape)>.35)&(t<17.2)
                        diffuse[icy]=[168,172,196]
                value+=.094*np.cos(t*2.16+s*4.74)+.056*np.sin(6.58*s+1.342*t)
                if f.h>2 and f.w>2:value[(xx==0)|(yy==0)]*=1.162
            elif f.mat.mode=='stone' and bone=='head':
                value*=1-.32*easev((y-2.67)/1.44)
                value+=.06*np.cos(4.489*(s//.617)+1.93*(t//.674))
            elif f.mat.mode=='snow':
                value=1+(value-1)*.84
                diffuse[:,:,2]+=3
            rgb=np.clip(value[:,:,None]*diffuse,0,255).astype('uint8')
            left,top=f.uv
            atlas[top-1:top+f.h+1,left-1:left+f.w+1]=np.pad(rgb,((1,1),(1,1),(0,0)),mode='edge')
        out=io.BytesIO()
        Image.fromarray(atlas).save(out,format='PNG')
        return out.getvalue(),n
def easev(x):
    x=np.clip(x,0,1)
    return x*x*(3-2*x)
