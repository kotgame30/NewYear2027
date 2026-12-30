"""Independent TaCZ geometry, motions, texture atlases, and data. Referenced sounds are not packed here."""
from metal import *
import json
from pathlib import Path
KEYS={2:"caliber_seven",10:"whiteout",21:"polar_night"}
RIG={2:('pistol',14.03,4.01,5.61,12,2.4,1.05),10:('shotgun',28,3.98,7.23,12.4,5.07,1.03),21:('sniper',36.29,3.22,5.03,10.36,5.76,.97)}

class Tool:
    def __init__(self,m):
        self.m=m;self.id=m.id
    def box(self,x,y,w,h,d,c,z=0,r=0,e=0,bv=0):
        self.m.gun.append((self.m.section,x,y,z,w,h,d,c,r,e))
        self.m.box(x,y,w,h,d,c,z,r,e,min(bv,min(h,w)*.26))
    def bar(self,p,q,width,d,c,z=0,e=0):
        x,y=p;u,v=q;t=math.degrees(math.atan2(v-y,u-x))
        self.box((x+u)/2,(y+v)/2,hypot(x-u,y-v)+.04,width,d,c,z,t,e,.06)
    def path(self,pts,w,d,c,z=0,e=0):
        for i in range(1,len(pts)):self.bar(pts[i-1],pts[i],w,d,c,z,e)
    def circle(self,x,y,r,wd,d,c,z=0,n=12,e=0):
        a=spiro(x,y,r,r,n,180/n)
        for k in range(n):self.bar(a[k-1],a[k],wd,d,c if e else shade(c,1+(.081 if k%2 else -.05)),z,e)
    def gem(self,x,y,w,d,c,z=0):
        self.box(x,y,w*1.41,w*1.41,d,INK,z,45)
        self.box(x,y,w*1.13,w*1.13,d+.041,GOLD,z,45)
        self.box(x,y,w*.77,w*.77,d+.09,c,z,45,1)
        self.box(x-w*.14,y+w*.13,w*.21,w*.21,d+.13,MILK,z,45,1)
    def roll(self,x,y,w,h,d,c,angle,z=0,e=0):
        """One solid along the bore, rotatable around the bore axis in both renderers."""
        self.m.gun.append((self.m.section,x,y,z,w,h,d,c,(0,angle),e))
        tmp=Mesh(-1,c,c)
        tmp.box(x,y,w,h,d,c,z,e=e,bv=min(.062,w*.13,h*.11,d*.105))
        for col,em,pts in tmp.faces['core']:
            p=[]
            for a,b,q in pts:
                v,u=spin(b-y,q-z,angle);p.append((a,y+v,z+u))
            self.m.face(col,p,em)
    def tube(self,x,y,w,d,c,n=3):
        for k in range(4):
            self.roll(x,y,w+k*.003,d,d*.41424,shade(c,(1.13,1.056,.97,.86)[k]),k*45)
    def pin(self,x,y,w,d,c):
        self.box(x,y,w,w,d,SLATE,r=45)
        self.box(x,y,w*.76,w*.76,d+.084,c)
        self.box(x,y,w*.5,w*.135,d+.144,INK,r=30)
    def restore(self,part):self.part(part,*self.m.pivots[part])
    def part(self,name,x=0,y=0,z=0):self.m.part(name,x,y,z)
    def sight(self,x,X,y,Y,c):
        for s in (-1,1):
            self.box(x,(y+Y)/2,.72,Y-y,.33,SLATE,s*.62,bv=.07)
            self.box(x-.08,Y-.12,.74,.19,.21,c,s*.62,e=1)
        self.box(X,(y+Y)/2,.51,Y-y,.26,SLATE)
        self.box(X,Y-.07,.42,.18,.22,c,e=1)
    def grip(self,heavy=False,base=LEATHER,accent=OAK,tilt=-17):
        self.box(-.55,-.83,2.43,5.86,1.89,INK,r=tilt,bv=.15)
        self.box(-.57,-1,2.16,4.83,2.03,base,r=tilt,bv=.11)
        for j in range(6):
            x,y=spin(0,-2.04+j*.69,tilt)
            self.box(x-.55,y-1.05,1.95,.35,2.08,accent,r=tilt+5)
        self.box(-1.28,-3.65,2.78,.71,2.25,SLATE if heavy else BRONZE,r=tilt+9,bv=.09)
        self.path([(.24,-.58),(2.33,-.74),(3.13,.13),(3,1.97)],.31,.94,SLATE if heavy else GOLD)
        self.bar((1.35,1.11),(1.72,.09),.39,.47,MOON)
        self.gem(-.54,-1.37,.67,2.18,COPPER if heavy else SUN)
    def winter(self,x,y,d,r,c):
        for j in range(3):self.box(x,y,r*2,.19,d,c,r=j*60,e=1)
        self.box(x,y,.76,.76,d+.05,MILK,r=45,e=1)

def revolver(u):
    u.grip()
    u.box(.12,1.83,4.21,2.31,2.25,BRONZE,bv=.16)
    u.box(1.11,2.19,6,2.43,2.31,SLATE,bv=.16)
    u.bar((-1.34,.83),(-2.31,3.83),1.43,2.12,BRONZE)
    u.box(-.87,3.48,2.43,2.65,2.39,STEEL,bv=.15)
    u.box(-.82,3.91,.56,2.16,2.48,SUN,r=16)
    u.box(4.09,4.05,11.91,1.89,1.96,STEEL,bv=.11)
    u.tube(9.54,4.01,8.94,1.55,0x293345)
    u.box(5.41,4.94,13.18,.43,1.84,GOLD,bv=.067)
    u.box(8.51,2.99,7.91,.79,1.55,BRONZE,bv=.065)
    u.box(9.29,2.43,5.9,.45,1.11,GOLD)
    for k in range(4):u.box(6.41+k*1.29,4.2,.71,.44,2.04,INK,r=26)
    u.tube(12.64,4,1.38,2.63,SLATE)
    u.tube(13.45,4,.36,2.56,GOLD)
    u.tube(13.8,4,.48,1.97,STEEL)
    u.box(14.07,4,.12,1.24,1.27,BLACK)
    u.sight(-1.01,12.73,5.08,5.61,SUN)
    u.box(2.42,1.21,5.78,.73,2.31,GOLD,bv=.11)
    u.box(5.11,2.36,.71,2.41,2.21,STEEL,bv=.086)
    u.gem(5.4,2.32,.66,2.36,SUN)
    u.part('hammer',-1.67,3.59)
    u.path([(-1.76,3.6),(-2.25,4.49),(-3.16,4.66)],.49,1.07,GOLD)
    u.part('chamber',2.24,3.11)
    u.tube(2.39,3.11,4.28,3.61,0x66383a)
    u.box(2.29,3.11,4.09,2.34,3.82,0x9d542c,bv=.21)
    for k in range(3):
        u.box(2.31,2.24+.88*k,3.96,.28,3.92,SUN if k!=1 else 0xffb03e)
        u.box(2.31,2.24+.88*k,2.01,.12,3.96,BRONZE)
    for x in [.21,.6,4.11,4.48]:u.tube(x,3.11,.26,3.93,GOLD)
    u.box(2.37,3.11,1.47,1.59,4.04,INK,r=45,bv=.1)
    u.path([(1.83,3.57),(2.83,3.57),(2.16,2.37)],.22,4.11,SUN,e=1)
    u.part('awGun',2.31,3.11)
    u.box(8.96,3.65,6.12,.18,2.19,SUN,e=1)
    for j in range(3):u.box(8.41+j*1.09,3.57,.51,.5,2.24,PALE,r=45,e=1)
    u.box(.13,2.06,1.27,.23,2.51,SUN,r=43,e=1)
    u.part('core')

def shotgun(u):
    u.grip(True,0x283349,0x4c6981)
    u.box(-7.12,2.87,13.47,2.86,2.77,SLATE,bv=.31)
    u.bar((-2.09,2.31),(-12.93,-1.39),1.34,2.51,0x365877)
    u.box(-13.08,1.51,1.63,7.42,3.09,INK,r=-7,bv=.16)
    u.box(-12.27,1.62,.39,6.12,3.24,ICE,r=-7)
    u.box(-6.87,4.29,8.54,.87,2.88,0x6485a2,bv=.1)
    for k in range(3):u.box(-10.23+k*1.71,2.27,.68,2.26,2.84,MOON,r=-36)
    u.box(5.28,3.49,15.93,5.19,3.46,0x203149,bv=.23)
    u.box(4.51,4.41,14.4,2.77,3.64,0x436482,bv=.16)
    u.box(6.47,2.06,12.94,1.36,3.78,0x37536e,bv=.11)
    u.box(16.81,3.77,9.81,4.08,3.22,0x496780,bv=.23)
    u.tube(24.23,3.98,7.29,2.36,SLATE)
    u.tube(26.38,3.98,2.62,3.21,0x243650)
    u.tube(27.29,3.98,.59,3.3,ICE)
    u.box(28,3.98,.09,1.69,1.69,NIGHT)
    for k in range(6):
        u.box(12.78+1.54*k,4.44,.92,1.28,3.26,NIGHT,r=18)
        u.box(12.71+1.54*k,4.38,.54,.73,3.31,0x7ce5ff,r=18,e=1)
    for k in range(9):u.box(12.28+k*1.13,2.11,.64,1.84,3.67,INK,r=7)
    u.box(9.36,5.99,23.91,.59,3.26,INK)
    for j in range(17):u.box(-1.81+j*1.34,6.36,.88,.36,2.21,STEEL,bv=.07)
    u.sight(-1.51,20.54,6.39,7.23,0xa2e9ff)
    u.box(1.31,3.54,5.43,1.47,3.89,NIGHT)
    u.box(7.23,4.32,3.92,1.39,3.82,INK,bv=.09)
    for j in range(3):
        u.box(5.94+j*1.31,4.34,.68,1.06,3.91,0x81dffa,r=23,e=1)
        u.box(8.68+j*1.14,2.24,.61,1.21,3.92,MOON,r=24)
    u.winter(.81,3.72,4.18,1.13,0x9febff)
    u.box(6.18,1.03,7.78,1.78,3.66,STEEL,bv=.16)
    u.part('bolt',2.98,3.67)
    u.box(3.21,3.77,1.49,.62,5.04,MOON,bv=.14)
    u.part('magazine',6.73,-2.53)
    u.box(6.73,-.51,4.57,3.11,3.49,STEEL,bv=.21)
    u.box(6.73,-3.3,6.81,6.81,4.61,INK,bv=.23)
    u.box(6.73,-3.3,6.81,6.81,4.56,0x263346,r=45,bv=.23)
    u.circle(6.73,-3.3,4.15,1.12,4.86,0x45607a)
    u.circle(6.73,-3.3,3.23,.56,5.03,ICE)
    u.circle(6.73,-3.3,2.56,.23,4.96,MOON)
    u.winter(6.73,-3.3,5.33,2.21,0x89d7fe)
    u.gem(6.73,-3.3,.96,5.46,0x76ceff)
    u.part('awDrum',6.73,-3.3)
    for k in range(6):
        x,y=spin(0,3.31,60*k);u.box(6.73+x,-3.3+y,.67,.67,5.17,0xc0fbff,r=60*k+45,e=1)
    u.part('awGun',0,4)
    u.box(16.97,3.21,9.51,.21,3.97,0xa1eeff,e=1)
    u.box(-6.76,3.63,8.81,.22,2.94,0x97eaff,e=1)
    u.part('core')

def rifle(u):
    # Silver birch stock with a night-sky cheek rest, cobalt bolt and a fluted barrel.
    base=0x465484;ivory=0xbdcade;star=0xc6f4ff
    u.box(-10.49,1.31,9.42,3.8,2.48,base,bv=.22)
    u.bar((-14.61,-1.47),(-6.07,.62),2.65,2.51,0x354570)
    u.box(-14.97,.11,1.21,6.83,2.78,INK,r=-7,bv=.21)
    u.box(-14.23,.11,.44,6.19,2.91,MOON,r=-7)
    u.box(-10.61,3.36,8.17,.71,2.58,INK,bv=.13)
    u.bar((-6.88,1.82),(-1.32,.19),2.46,2.15,ivory)
    u.bar((-3.44,1),(.41,.44),2.5,2.07,base)
    u.bar((-.28,.48),(2.92,1.14),2.39,2.24,SLATE)
    u.path([(-.18,-.21),(.79,-1.58),(2.53,-1.53),(3.34,.38)],.36,.71,MOON)
    u.bar((1.28,.21),(1.54,-.84),.32,.35,GOLD)
    u.box(11.13,1.21,18.86,2.28,2.38,base,bv=.16)
    u.bar((7.13,.14),(19.86,.92),.51,2.46,ivory)
    u.box(6.23,.17,7.35,1.32,2.46,STEEL,bv=.11)
    u.box(5.23,1.14,10.03,1.26,2.53,0x252c51)
    u.tube(5.26,3.17,11.67,2.22,INK)
    u.tube(14.98,2.59,10.49,1.41,ivory)
    u.tube(21.54,3.22,25.69,1.31,0x324161)
    for x,w in [(10.42,1.32),(19.24,1.32),(21,.41),(25.92,.56),(29.51,.68)]:
        u.tube(x,3.22,w,1.71 if x>20 else 2.36,GOLD if w<.91 else STEEL)
    u.tube(32.78,3.22,6.91,2.31,0x363852)
    u.tube(35.81,3.22,.84,2.48,MOON)
    for j in range(5):u.box(30.42+j*1.04,3.24,.49,1.08,2.47,SLATE,r=-21)
    u.box(36.28,3.22,.12,1.29,1.26,NIGHT)
    for j in range(6):
        u.box(11.16+j*1.35,1.39,.49,.93,2.54,ivory,r=-36)
    u.path([(-13.47,-.81),(-11.68,1.27),(-10.37,.68),(-7.71,2.41),(-6.73,1.68)],.16,2.71,MOON)
    for x,y in [(-11.68,1.27),(-7.71,2.41),(-10.37,.68),(-13.47,-.81)]:u.box(x,y,.51,.51,2.77,star,r=45,e=1)
    u.part('bolt',1,3.11)
    u.tube(3.21,3.21,6.71,1.81,STEEL)
    u.box(1.47,3.26,1.14,1.32,3.39,MOON,bv=.19)
    u.box(1.47,2.49,.62,2.42,.63,MOON,2.01,r=-22)
    u.box(1.12,1.58,1.26,1.48,1.23,GOLD,2.64,r=21,bv=.27)
    u.part('core')
    u.box(3.58,4.14,7.63,.43,1.87,0x4f5b7f)
    for j in [0,6.73]:u.box(j,4.44,1.56,.36,1.7,SLATE)
    u.sight(-.85,26,3.61,5.03,star)
    u.gem(7.92,1.43,.93,2.67,star)
    u.part('magazine',5.09,.5)
    u.box(5.1,-.97,3.83,2.34,2.11,INK,r=4,bv=.17)
    u.box(5.18,-2.14,4.1,.63,2.36,STEEL,r=4,bv=.11)
    for k in range(3):u.box(4.09+k*1.06,-.93,.36,1.49,2.18,base,r=4)
    u.part('awGun',0,1.13)
    u.box(12.85,2.06,12.41,.2,2.57,star,e=1)
    u.box(24.68,3.22,10.39,.16,1.54,star,e=1)
    u.box(-10.47,2.91,7.61,.22,2.71,star,e=1)
    u.winter(5.09,-1.04,2.62,.76,star)
    u.part('preview',3.3,4.57)
    u.tube(3.54,6.61,11.38,1.52,SLATE)
    for x in [.69,5.63]:u.box(x,5.41,.84,2.06,1.59,INK)
    u.tube(-2.01,6.61,3.14,2.24,INK)
    u.tube(8.61,6.61,3.97,2.68,INK)
    u.tube(10.24,6.61,.34,2.77,MOON)
    u.tube(10.58,6.61,.09,1.64,star)
    u.box(3.36,7.34,1.91,1.67,2.17,INK,bv=.19)
    u.part('core')

def design(m):
    import checkering
    u=Tool(m)
    {2:revolver,10:shotgun,21:rifle}[m.id](u)
    if m.id==2:checkering.caliber(u)
    if m.id==10:checkering.whiteout(u)
    if m.id==21:checkering.polar(u)

def native(m,awake):
    """16px per native TaCZ model unit. All profiles are shared with the forge renderer."""
    i=m.id;key=KEYS[i]+('_dawn' if awake else '')
    kind,tip,bore,sight,rear,dx,scale=RIG[i]
    Y=4;Z=0
    def axis(x,y,z=0):return [round(z*scale,5),round(y*scale+Y,5),round(Z-x*scale,5)]
    bones={}
    def joint(name,parent,pivot,angles=None):
        d={'name':name,'pivot':pivot}
        if parent:d['parent']=parent
        if angles:d['rotation']=angles
        bones[name]=d
        return d
    joint('winter_socket_'+str(i),None,axis(0,0))
    joint('root',None,axis(0,0));joint('core','root',axis(0,0))
    joint('positioning',None,[0,0,0])
    # Model-space positions from the actual TaCZ / PlayerModel tool transform.
    # Register the trigger under the gripping fist and set the scale by the reach of the other forearm.
    trigger={2:(2.84,1.67,-.27),10:(3.85,2.19,-.98),21:(3.65,3.63,-.96)}[i]
    joint('thirdperson_hand','positioning',axis(*trigger))
    joint('ground','positioning',axis(tip*.31,-5.51 if i!=10 else -8.67))
    joint('fixed','positioning',axis(tip*.34,1,1.62),[0,90,0])
    joint('view',None,[0,0,0])
    back,drop,offset={2:(9.12,1.13,5.08),10:(9.17,2,5.16),21:(9.6,2.46,4.93)}[i]
    joint('idle_view','view',axis(-rear-back,sight+drop,dx+offset))
    joint('iron_view','view',axis(-rear+.76,sight))
    joint('refit_view','view',axis(tip*.34,1,20 if i==2 else 37),[0,89.9,0])
    joint('refit_scope_view','view',axis(3.21,6,16),[0,89.9,0])
    joint('camera',None,axis(-rear-back+1,sight+drop,dx+offset))
    joint('constraint','root',axis(tip-.6,sight))
    r_hold={2:(-.54,-1.13,.19),10:(-.58,-1.08,.12),21:(-.62,.22,.07)}[i]
    l_hold={2:(.19,-1.57,-1.3),10:(14.63,-.2,-.25),21:(14.03,.82,-.06)}[i]
    for side,contact in (('right',r_hold),('left',l_hold)):
        wrist=axis(*contact)
        joint(side+'_wrist','root',wrist)
        joint(side+'hand',side+'_wrist',wrist)
        joint(side+'hand_pos',side+'hand',wrist)
    joint('muzzle_flash','core',axis(tip+.64,bore))
    joint('muzzle_pos','core',axis(tip,bore))
    joint('shell','core',axis(2.62,bore,1.44))
    joint('scope_pos','core',axis(2.56 if i==21 else 2.8,4.59 if i==21 else sight-.5))
    # Six separate UVs per box, packed with a margin. Small-scale brushed-metal texture.
    img=Image.new("RGB",(1024,1024),(27,27,42));cmap={}
    v,u=np.mgrid[0:30,0:30]
    edge=np.minimum.reduce([u,v,29-u,29-v])
    def tint(color,face,emissive):
        k=(color,face,emissive)
        if k not in cmap:
            num=len(cmap)
            x=(num%32)*32;y=(num//32)*32
            assert y+32<=1024
            f=(.88,1.04,.94,1.06,1.15,.74)[face]
            rr,gg,bb=channels(color)
            matrix=np.asarray([rr,gg,bb],float)
            stroke=(v*173+v*v*71+color+face*19)%23/22.-.5
            noise=(u*19+v*113+u*v*187+color*11+face*41)%41/40.-.5
            warp=np.sin(.212*u+color*.803)*.62+np.cos(.196*v)*.47
            if emissive:
                luminance=1.07+.1*np.cos((v-15)*.223)+.04*noise
                highlights=(edge==0)*16
            else:
                enamel=rr>bb*1.14 and rr<175
                brass=rr>bb*1.29 and rr>=175
                # A continuous rolled rim, a faint cold reflection and a few individual nicks at exposed edges.
                bevel=.163*(v==0)+.077*(u==0)-.128*(v==29)-.115*(u==29)
                glint=.063*np.exp(-((v+u*.44-14.4+warp)/2.7)**2)
                brushed=.051*stroke+.061*noise+.046*np.sin((v+warp)*.41+.144*face)
                if enamel:brushed+=np.sin(v*1.7+warp*2)*.063
                luminance=(.998+bevel+brushed+glint+(.044 if brass else .017)*(v<4))*f
                highlights=((edge==0)&(noise>.25))*(13+stroke*15)+((v==1)&(noise>-.3))*5
                highlights+=((v+u//2+color%11==21)&(noise>.07)&(u<18))*5.2
            tile=matrix*luminance[:,:,None]+highlights[:,:,None]*np.array([.88,1,1.08])
            tile=np.rint(np.clip(tile,0,255)).astype(np.uint8)
            img.paste(Image.fromarray(np.pad(tile,((1,1),(1,1),(0,0)),mode='edge')),(x,y))
            cmap[k]={'uv':[x+1,y+1],'uv_size':[30,30]}
        return cmap[k]
    for part,x,y,z,w,h,d,c,r,e in m.gun:
        if part=='preview' or (part.startswith('aw') and not awake):continue
        if part not in bones:
            joint(part,'magazine' if part=='awDrum' and i==10 else 'core',axis(*m.pivots[part]))
        uv={name:tint(c,k,e) for k,name in enumerate(('north','east','south','west','up','down'))}
        box={'origin':axis(x+w*.5,y-h*.5,z-d*.5),'size':[round(s*scale,5) for s in (d,h,w)],'uv':uv}
        if isinstance(r,tuple):box.update(pivot=axis(x,y,z),rotation=[0,0,round(r[1],4)])
        elif r:box.update(pivot=axis(x,y,z),rotation=[round(-r,4),0,0])
        bones[part].setdefault('cubes',[]).append(box)
    geom={'format_version':'1.12.0','minecraft:geometry':[{'description':{
        'identifier':'geometry.winterforge.'+key,'texture_width':1024,'texture_height':1024,
        'visible_bounds_width':8,'visible_bounds_height':6,'visible_bounds_offset':[0,.3,0]
    },'bones':list(bones.values())}]}
    buf=io.BytesIO();img.save(buf,format="PNG")
    return geom,buf.getvalue()

def frames(*poses):return {str(p[0]):list(p[1:]) for p in poses}
def motion(i):
    # The static grip and moving tracks use separate local spaces.
    pistol=i==2;rifle=i==21
    A={}
    def seq(name,span,tracks,loop=False):
        A[name]={'animation_length':span,'bones':tracks}
        if loop:A[name]['loop']=loop
    def R(*p):return {'rotation':frames(*p)}
    def P(*p):return {'position':frames(*p)}
    def both(pos,ang):return {'position':frames(*pos),'rotation':frames(*ang)}
    zero=(0,0,0,0)
    right=left=([0,0,0],[0,0,0])
    grip=lambda a:{'position':a[0],'rotation':a[1],'scale':[1,1,1]}
    seq("static_idle",.25,{'righthand':grip(right),'lefthand':grip(left),'camera':{'rotation':[0,0,0]},
        'constraint':{'position':[0,0,0]},'root':{'position':[0,0,0],'rotation':[0,0,0]}},True)
    seq('static_bolt_caught',.1,{'hammer':{'rotation':[16,0,0]}} if pistol else {'bolt':{'position':[0,0,.62]}},True)
    draw=.53 if pistol else .75 if rifle else .7
    seq("draw",draw,{'root':both([(0,3,-14,2),(.18,1,-3,.82),(draw*.76,0,.57,-.15),(draw,0,0,0)],
       [(0,42,-19,52),(.18,18,-6,39),(draw*.65,-6,3,-9),(draw,0,0,0)])})
    seq("put_away",.42,{'root':both([zero,(.09,0,.23,0),(.42,3,-18,3)],[zero,(.12,-6,-2,-8),(.42,46,16,-56)])})
    kick=25 if pistol else 10 if rifle else 7
    back=2.14 if pistol else 3.11 if rifle else 2.36
    v=.49 if pistol else .66 if rifle else .29
    shot={'root':both([zero,(.037,.14,.62,back),(.11,0,.44,back*.51),(v*.68,0,-.077,-.12),(v,0,0,0)],
        [zero,(.05,-kick,-1.7,-3.1),(.101,-kick*.64,-.62,-1.5),(v*.64,2,.47,.86),(v,0,0,0)])}
    if pistol:
        shot.update(chamber=R(zero,(.069,0,0,46),(.19,0,0,52),(.33,0,0,0)),
           hammer=R(zero,(.027,-34,0,0),(.13,24,0,0),(.32,0,0,0)))
    elif not rifle:shot.update(bolt=P(zero,(.053,0,0,2.4),(.13,0,0,.14),(.21,0,0,0)))
    seq('shoot',v,shot)
    if rifle:
        seq('shoot_scope',.55,{'root':both([zero,(.045,0,0,1.94),(.55,0,0,0)],[zero,(.053,-3.1,0,0),(.55,0,0,0)])})
        seq('bolt',1.18,{'bolt':both([zero,(.19,0,0,0),(.36,0,0,3.98),(.58,0,0,3.98),(.83,0,0,0)],
              [zero,(.19,0,0,-54),(.83,0,0,-54),(1.01,0,0,0)]),
             'right_wrist':both([zero,(.13,-3,3.37,-1.18),(.37,-3.3,4.7,2.71),(.75,-3,4.12,-1.13),(1.02,0,0,0)],
              [zero,(.2,0,24,28),(.78,1,19,26),(1.04,0,0,0)]),
             'root':R(zero,(.25,-3,6,11),(.63,1,2,7),(1.18,0,0,0))})
    for k,name in enumerate(('reload_tactical','reload_empty')):
        t={2:2.08,10:3.09,21:2.99}[i]+k*({2:.29,10:.71,21:.61}[i])
        rate=lambda v:round(t*v,3)
        tracks={'root':both([zero,(rate(.16),-1.11,4.26,-6.12),(rate(.64),-.51,5.51,-7.61),(rate(.83),0,3.19,-4.93),(t,0,0,0)],
            [zero,(rate(.17),-12,-42,18 if pistol else 23),(rate(.56),-6,-37,13),(rate(.79),-10,-24,8),(t,0,0,0)])}
        if pistol:
            tracks['chamber']=both([zero,(rate(.11),0,0,0),(rate(.21),2.96,0,0),(rate(.64),2.96,0,0),(rate(.76),0,0,0)],
                [zero,(rate(.21),0,0,0),(rate(.36),0,0,150),(rate(.54),0,0,313),(rate(.71),0,0,360)])
            tracks['left_wrist']=both([zero,(rate(.2),3,-9,2),(rate(.36),5,-8,3),(rate(.55),2.81,3.69,-3),(rate(.66),3,3.55,-3.59),(rate(.91),0,0,0)],
                [zero,(rate(.33),23,32,-17),(rate(.66),-19,15,12),(t,0,0,0)])
            tracks['hammer']=R(zero,(rate(.72),0,0,0),(rate(.83),14,0,0),(rate(.93),0,0,0))
        else:
            tracks['magazine']=both([zero,(rate(.18),0,0,0),(rate(.29),1,-7,1),(rate(.4),3,-27,4),
                (rate(.51),6,-26,5),(rate(.62),1,-4,.42),(rate(.68),0,0,0)], [zero,(rate(.18),0,0,0),(rate(.36),19,11,36),
                  (rate(.53),12,2,-31),(rate(.68),0,0,0)])
            tracks['left_wrist']=both([zero,(rate(.17),-.31,-2.61,5.21),(rate(.38),1,-19,9),
                  (rate(.49),5,-18,10),(rate(.66),0,-3.21,6.14),(rate(.75),2,-4,6),(t,0,0,0)],
                  [zero,(rate(.18),-19,12,17),(rate(.42),13,-5,31),(rate(.71),-15,11,7),(t,0,0,0)])
            if k:tracks['bolt']=P(zero,(rate(.71),0,0,0),(rate(.81),0,0,2.87),(rate(.92),0,0,0))
        seq(name,t,tracks)
    for k,name in enumerate(('inspect','inspect_empty')):
        t=3.47 if pistol else 4.27
        # Extend the elbows before bringing the receiver across the field of view.
        reach=7.8 if pistol else 13.3 if rifle else 11.6
        tracks={'root':both([zero,(.31,-.27,1.74,-reach*.8),(.61,-1.37,3.19,-reach),
             (1.51,-1.55,3.77,-reach),(2.29,1,2.21,-reach*.79),(t-.55,2.5,2.31,-reach*.78),(t,0,0,0)],
            [zero,(.32,-8,-25,19),(.58,-10,-49,17),(1.41,-5,-63,12),(2.19,-10,-19,-10),(t-.58,-12,14,-16),(t,0,0,0)])}
        if pistol:tracks['chamber']=R(zero,(.63,0,0,0),(1.1,0,0,198),(1.55,0,0,360))
        seq(name,t,tracks)
    return {'format_version':'1.8.0','animations':A}

def facts(i):
    # Damage is specified per cartridge. TaCZ distributes shotgun damage among the pellets.
    ammo,cap,bolt,rpm,hits,damage,falloff,speed,head,acc,pitch,weight,wait={
      2:("9mm",7,"open_bolt",134,1,6.1,[(11,6.1),(26,4.4),(50,3.2),("infinite",2.4)],250,1.35,.27,2.52,1.66,2.08),
      10:("12g",12,"open_bolt",191,8,5.6,[(4,5.6),(8,4.2),(15,2.2),("infinite",.78)],170,1.12,2.1,2.03,4.2,3.09),
      21:("792x57",4,"manual_action",35,1,9.3,[(48,9.3),(80,8.4),(124,7.36),("infinite",5.5)],412,1.42,.066,4.03,4.12,2.99)
    }[i]
    empty=round(wait+{2:.29,10:.71,21:.61}[i],3)
    p={'ammo':'tacz:'+ammo,'ammo_amount':cap,'allow_ammo_unload':True,'extended_mag_ammo_amount':[cap]*3,
        'bolt':bolt,'rpm':rpm,'bullet':{'life':.86 if i!=10 else .57,'bullet_amount':hits,'damage':damage,'tracer_count_interval':0,
        'extra_damage':{'armor_ignore':0,'head_shot_multiplier':head,'damage_adjust':[{'distance':x,'damage':y} for x,y in falloff]},
        'speed':speed,'gravity':.119 if i!=21 else .095,'knockback':.053 if i==10 else .0,'friction':.036 if i==10 else .015,'ignite':False,'pierce':1},
        'reload':{'type':'magazine','feed':{'empty':round(empty*.79,3),'tactical':round(wait*.73,3)},
           'cooldown':{'empty':empty,'tactical':wait}},
        'draw_time':{2:.53,10:.7,21:.75}[i],'put_away_time':.42,'aim_time':{2:.15,10:.29,21:.34}[i],
        'sprint_time':.2,'bolt_action_time':1.18 if i==21 else 0,'weight':weight,
        'movement_speed':{'base':0,'aim':-.29 if i==2 else -.42,'reload':-.16},
        'fire_mode':['auto' if i==10 else 'semi'],
        'recoil':{'pitch':[{'time':t,'value':[round(pitch*x,3),round(pitch*y,3)]} for t,x,y in
            [(0,.75,1.05),(.054,.86,1.16),(.12,.34,.49),(.2,-.07,.03),(.31,0,0)]],
            'yaw':[{'time':t,'value':[-y,y]} for t,y in [(0,.43),(.048,.29),(.166,.076),(.32,0)]]},
        'inaccuracy':{'stand':3.51 if i==2 else 5.79,'move':4.63 if i==2 else 7.16,'sneak':2.9 if i==2 else 4.4,'lie':2.68,'aim':acc},
        'can_slide':False,'allow_attachment_types':['scope'] if i==21 else [],
        'melee':{'distance':2,'cooldown':1.17,'default':{'animation_type':'melee_stock' if i!=2 else 'melee_push','distance':0,'range_angle':54,
                  'damage':3 if i==2 else 4,'knockback':.76,'prep':.16}}}
    return p

def display(i,awake):
    key=KEYS[i];model=key+('_dawn' if awake else '')
    v={2:'deagle',10:'aa12',21:'kar98'}[i]
    base='tacz:'+v+'/'+v+'_'
    sounds={k:base+k for k in ('draw','put_away','shoot','shoot_3p')}
    extra={2:('reload_empty_magin','reload_magin','inspect_raise'),10:('reload_empty','reload_tactical','inspect'),
       21:('reload_clip_insert','reload_move','inspect_start')}[i]
    sounds.update(reload_empty=base+extra[0],reload_tactical=base+extra[1],inspect=base+extra[2],
        inspect_empty=base+extra[2],melee_push='tacz:melee_stock/melee_stock_01',melee_stock='tacz:melee_stock/melee_stock_02')
    if i==21:sounds['bolt']=base+'bolt'
    result={'model':'winterforge:gun/'+model,'texture':'winterforge:gun/uv/'+model,
        'slot':'winterforge:gun/slot/'+model,'hud':'winterforge:gun/hud/'+key,
        'animation':'winterforge:'+key,'ads_preset':'tacz:renew','state_machine':'tacz:default_state_machine_v2',
        'use_default_animation':'pistol' if i==2 else 'rifle','third_person_animation':'default',
        'transform':{'scale':{'thirdperson':[{2:.55,10:.45,21:.48}[i]]*3,'ground':[.49]*3,'fixed':[.87]*3}},
        'muzzle_flash':{'type':'renew','texture':'tacz:flash/common_muzzle_flash','scale':.69 if i==2 else .93,
            'smoke_scale':1.19,'initial_speed_scale':1.51,'smoke_particle_count':11},
        'iron_zoom':1.65 if i==21 else 1.16,'model_fov':60,'zoom_model_fov':31 if i==21 else 48,'sounds':sounds,
        'offhand_show':{'pos':[3,16,1],'rotate':[-88,-19,82],'scale':[.49]*3},
        'hotbar_show':{'0':{'pos':[-3,13,1],'rotate':[0,0,41],'scale':[.56]*3}}}
    if i==2:result['player_animator_3rd']='tacz:pistol_default.player_animation'
    else:result['shell']={'initial_velocity':[4,2,-1],'random_velocity':[1.4,1,2.1],
        'acceleration':[0,-12.1,0],'angular_velocity':[470,-963,102],'living_time':.91}
    return result

def archive(models,defs,dump):
    a='assets/winterforge/';d='data/winterforge/'
    g={'gunpack.meta.json':dump({'namespace':'winterforge','dependencies':{'minecraft':'[1.21.1]'}})}
    g[a+'gunpack_info.json']=dump({'version':'1.0.0','name':'pack.winterforge.name','desc':'pack.winterforge.desc',
         'authors':['NewYear2027'],'date':'2026-12-30','logo':'winterforge:textures/sigil.png'})
    lang={'pack.winterforge.name':'Северная кузница • R11','pack.winterforge.desc':'Три ствола мастеров Долгой ночи'}
    for i,key in KEYS.items():
        p=defs[i-1];m=models[i];k='winterforge.gun.'+key
        lang[k+'.name']=p['name'];lang[k+'.desc']=p['type']+' • '+p['passive']
        g[d+'index/guns/'+key+'.json']=dump({'name':k+'.name','tooltip':k+'.desc',
           'display':'winterforge:'+key+'_display','data':'winterforge:'+key+'_data','type':RIG[i][0],'sort':60+i})
        g[d+'data/guns/'+key+'_data.json']=dump(facts(i))
        if i==21:g[d+'tacz_tags/attachments/allow_attachments/'+key+'.json']=dump(['tacz:scope_98k'])
        g[a+'animations/'+key+'.animation.json']=dump(motion(i))
        g[a+'textures/gun/hud/'+key+'.png']=paint(m,(256,96),angles=(0,0,0),icon=True)
        for awake in (False,True):
            geo,tex=native(m,awake)
            kk=key+('_dawn' if awake else '')
            disp=key+'_dawn' if awake else key+'_display'
            g[a+'display/guns/'+disp+'.json']=dump(display(i,awake))
            g[a+'geo_models/gun/'+kk+'.json']=dump(geo)
            g[a+'textures/gun/uv/'+kk+'.png']=tex
            g[a+'textures/gun/slot/'+kk+'.png']=paint(m,(256,128),angles=(-7,10,9),icon=True,active=awake)
    for locale in ('ru_ru','en_us'):g[a+'lang/'+locale+'.json']=dump(lang)
    g[a+'textures/sigil.png']=paint(models[2],(128,128),angles=(-8,8,27),icon=True,active=True)
    return g
