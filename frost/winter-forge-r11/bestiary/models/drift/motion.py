"""Squash, takeoff, drift and split. 24 units per block, degrees, 30 Hz."""
from sculpt import *
FPS=30
LENGTHS={'bounce':51,'land':57,'idle':105,'hide':62,'wake':64,'listen':78,
         'hop':42,'bud':75,'slam':69,'hurt':33,'split':87,'scatter':90,'gather':105}
LOOPS={'bounce','idle','hop'}
YAW=28.
OFF=.0001
def clamp(t):
    return min(1,max(0,t))
def ease(t,a,b):
    v=clamp((t-a)/(b-a))
    return v*v*(3-2*v)
def gate(t,a,b,c,d):
    return ease(t,a,b)-ease(t,c,d)
def peak(t,a,b,c):return gate(t,a,b,b,c)
def screen(x,y,z):
    return turn(axis((0,-YAW,0)),(x,y,z))
def at(q,v=ZERO):
    return add(q[:3],turn(axis(q[3:6]),tuple(x*y for x,y in zip(v,q[6:]))))
def bridge(a,b,width):
    x,y,z=sub(b,a)
    return (*a,degrees(atan2(z,hypot(x,y))),0,degrees(atan2(-x,y)),width,max(OFF,length((x,y,z))),width)
def matrix(q):
    mat=np.eye(4)
    mat[:3,:3]=np.array(axis(q[3:6]))*q[6:]
    mat[:3,3]=q[:3]
    return mat
def floor(model,f):
    # The lowest ice voxel governs contact. This keeps the bank grounded even
    # when the windward rim curls up or the snowpack squashes sideways.
    w={}
    low=100
    for b in model.bones[1:]:
        if b.key=='bud_0':break
        q=matrix(f[b.key])
        w[b.key]=q if b.parent==model.root else w[b.parent.key]@q
        if not b.faces:continue
        if not hasattr(b,'extrema'):
            b.extrema=np.unique([(*p,1.) for g in b.faces for p in g.ps],axis=0).T
        low=min(low,(w[b.key][1]@b.extrema).min())
    return low
def parabola(t,a,b):
    return max(0,1-((t-a)*2/(b-a)-1)**2)
def split_path(j):
    return [(-16.5,.04,1.93),(14.6,.04,-1.841),(.64,.04,5.786)][j]
def run_path(j):
    return [(-24.731,.04,-5.22),(22.91,.04,4.81),(-3.33,.04,12.531)][j]
def bud_at(bank,i):
    v=[(-17.125,10.377,5.499),(13.012,10.219,5.598),(1.426,8.118,13.691)][i]
    return at(bank,v)
FRAGMENTS=[(-12.332,8.296,1.885),(-10.763,5.817,.758),(-16.623,10.597,.42),(-17.128,8.827,.464),
    (-14.683,5.253,.624),(2.845,9.786,1.436),(5.369,10.922,.432),(1.786,5.911,.682),
    (-.13,7.979,.636),(13.407,7.332,1.021),(15.739,11.327,1.064),(11.042,5.329,.49)]
def pose(model,key,t):
    f={b.key:(*b.org,*b.rot,1,1,1)for b in model.bones}
    def setpart(k,xyz=None,rot=None,scale=1):
        a=f[k]
        f[k]=(*(a[:3] if xyz is None else xyz),*(a[3:6] if rot is None else rot),*((scale,)*3 if isinstance(scale,(int,float)) else scale))
    p=t*tau
    move=sin(.5*p)**2
    beat=sin(p)
    hero=loft=dip=rebound=quiet=0
    turn_y=roll=lean=shift=slip=0
    wave=tail=blink=focus=cry=0
    child=0
    vanish=0
    dust=None
    if key=='bounce':
        # The first and last samples are the apex. A grounded double beat
        # separates the landing from the next jump.
        loft=max(0,1-(min(t,1-t)/.289)**2)
        hero=1-gate(t,.015,.296,.722,.995)
        dip=peak(t,.223,.348,.551)*.325+.376*peak(t,.481,.649,.753)
        rebound=.061*peak(t,.329,.464,.596)+.194*peak(t,.668,.759,.95)
        blink=peak(t,.286,.335,.418)+.583*peak(t,.594,.651,.746)
        wave=.79*sin(3*p)*move
        tail=.712*sin(2*p)
        roll=-3.1*peak(t,.195,.38,.666)
        child=1
        dust=(.288,.53,1.05)
    elif key=='land':
        hero=1-ease(t,0,.285)
        loft=max(0,1-(t/.257)**2)
        dip=.442*peak(t,.195,.301,.449)+.085*peak(t,.44,.574,.754)
        rebound=.092*peak(t,.315,.442,.58)
        wave=gate(t,.104,.239,.36,.723)
        roll=-3.711*peak(t,.13,.342,.622)
        child=1-ease(t,.442,.884)
        tail=sin(2*p)*move
        blink=gate(t,.213,.302,.329,.455)
        dust=(.25,.586,1.2)
    elif key=='idle':
        rebound=.037*sin(p*2)+.016*sin(p*4)
        shift=.617*beat
        wave=.234*beat
        tail=.303*sin(p*2)
        focus=.47*move
        blink=peak(t,.276,.305,.342)+peak(t,.769,.806,.858)
    elif key=='hide':
        quiet=ease(t,.117,.717)
        dip=.112*peak(t,.409,.637,.887)
        shift=-.891*move
        wave=peak(t,.304,.676,.969)
        tail=sin(2*p)*move
    elif key=='wake':
        quiet=1-ease(t,.221,.622)
        dip=.133*peak(t,.12,.258,.495)+.105*peak(t,.617,.764,.927)
        rebound=.247*peak(t,.336,.541,.731)
        wave=-.712*move
        tail=1.617*sin(2*p)*move
        blink=peak(t,.681,.73,.789)
        cry=.41*peak(t,.365,.56,.713)
        dust=(.387,.497,.57)
    elif key=='listen':
        a=gate(t,.018,.213,.344,.529)
        b=gate(t,.352,.586,.729,.97)
        turn_y=-28.31*a+16.17*b
        roll=4.8*a-4.1*b
        lean=-2.6*a+2.7*b
        shift=-1.172*a+.91*b
        focus=a-.57*b
        tail=.97*sin(2*p)*move
        blink=peak(t,.361,.422,.47)
        rebound=.062*a+.098*b
    elif key=='hop':
        dip=.312*peak(t,.02,.155,.281)+.238*peak(t,.689,.779,.924)
        rebound=.141*peak(t,.194,.298,.529)
        loft=.557*parabola(t,.247,.731)
        lean=-5.839*peak(t,.023,.212,.45)+7.34*peak(t,.337,.649,.823)
        roll=-6.618*loft
        tail=sin(p*2)*move
        wave=.97*loft
        blink=peak(t,.122,.161,.242)+peak(t,.69,.767,.827)
        dust=(.718,.27,.745)
    elif key=='bud':
        child=ease(t,.126,.579)
        dip=.211*peak(t,.016,.195,.367)+.073*peak(t,.418,.544,.709)
        roll=3.12*peak(t,.218,.441,.693)
        wave=.749*move
        turn_y=-14.54*gate(t,.217,.437,.643,.966)
        tail=sin(2*p)*move
        shift=1.22*move
        focus=.94*move
        blink=peak(t,.22,.273,.354)
        cry=.43*peak(t,.281,.47,.697)
    elif key=='slam':
        dip=.451*peak(t,.014,.194,.302)+.459*peak(t,.624,.717,.841)
        rebound=.232*peak(t,.25,.345,.574)+.116*peak(t,.723,.832,.935)
        loft=1.17*parabola(t,.303,.683)
        hero=.681*gate(t,.224,.474,.509,.711)
        lean=9.518*peak(t,.415,.645,.769)
        roll=-4.31*move
        turn_y=-22.961*move
        slip=6.231*gate(t,.219,.639,.679,.986)
        child=1
        blink=peak(t,.125,.211,.277)+gate(t,.661,.702,.728,.798)
        focus=-1.401*move
        tail=1.127*sin(2*p)*move
        wave=-.817*sin(p*3)*move
        dust=(.676,.322,1.473)
    elif key=='hurt':
        a=peak(t,.018,.197,.582);b=peak(t,.221,.531,.93)
        child=1
        dip=.281*a+.086*peak(t,.606,.771,.931)
        rebound=.172*b
        slip=-3.971*a+.655*b
        shift=-1.671*a+.869*b
        roll=-7.739*a+3.638*b
        blink=gate(t,.036,.134,.31,.525)
        tail=-1.393*a+1.228*b
        wave=1.82*a-.746*b
        cry=.631*a
        dust=(.157,.619,.636)
    elif key=='split':
        child=1
        dip=.387*peak(t,.012,.159,.265)+.353*peak(t,.269,.371,.523)
        rebound=.271*peak(t,.16,.263,.416)
        wave=1.092*peak(t,.086,.238,.48)
        tail=1.231*move
        roll=3.054*peak(t,0,.222,.457)
        blink=peak(t,.081,.156,.246)
        cry=.818*peak(t,.149,.287,.415)
        vanish=ease(t,.298,.511)
        dust=(.317,.621,1.57)
    elif key=='scatter':
        vanish=1
    elif key=='gather':
        vanish=1-ease(t,.307,.616)
        child=ease(t,.34,.556)
        dip=.367*peak(t,.553,.721,.817)
        rebound=.144*peak(t,.713,.827,.967)
        hero=ease(t,.754,1)
        loft=max(0,1-((1-t)/.191)**2)
        tail=sin(3*p)*move
        blink=peak(t,.649,.719,.799)
        dust=(.392,.527,.726)
    # The thin outer crust flows outward a little later than the heavy core.
    mass=max(OFF,1-vanish)
    height=.95+.05*hero+rebound-dip-.494*quiet
    breadth=1.012+.053*hero-.302*rebound+.378*dip+.143*quiet
    depth=1+.014*hero-.295*rebound+.307*dip+.088*quiet
    setpart('bank',(shift,0,slip),(1.014+6.519*hero+lean,turn_y,8.448*hero+roll),
            (breadth*mass,height*mass,depth*mass))
    setpart('mantle',(.409*wave,.332*wave,-.386*wave),(1.038*wave,.814*wave,1.37*wave))
    setpart('ridge',(.244*tail,.622*wave+1.36*rebound,-.284*wave),(1.14*tail,-1.44*wave,.871*tail))
    setpart('spruce',rot=(-8.19*wave+3.431*tail,-5.281*tail,11.26*tail-21.17*dip+43*quiet))
    for j in range(2):
        name='rowan_'+str(j)
        setpart(name,rot=add(f[name][3:6],((6+j*3)*wave,0,-12.616*tail+3.712*j*wave)))
    # Squash and stretch the lips of the belly. Their roots stay inside the snow.
    for i in range(len(TIPS)):
        q='ice_'+str(i)
        phase=sin(i*1.91)
        exposed=clamp(loft*1.352)
        sy=.457+.543*exposed-.341*dip+.172*rebound+.133*wave*phase-.136*quiet
        setpart(q,rot=add(f[q][3:6],(3.43*tail*phase,0,4.35*wave)),scale=(1,sy,1))
    # Eyebrows and coal sit on one plane. They tuck into the face when hiding.
    for s,k in ((-1,'left'),(1,'right')):
        for label in ('eye_', 'brow_'):
            n=label+k
            x,y,z=f[n][:3]
            if label=='eye_':
                setpart(n,(x+.384*focus,y-.151*blink,z-1.024*quiet),scale=(1,1-.944*blink,1))
            else:
                setpart(n,(x,y-.849*blink+.378*focus*s,z-1.37*quiet),
                        (0,0,-s*20.17-11.31*focus*s+11.326*blink*s))
    setpart('mouth',add(f['mouth'][:3],(0,.32*cry,-1.346*quiet)),scale=(1+.249*cry,1+.553*cry-.634*blink,1))
    # Ground solve after posing the overhangs.
    ground=-floor(model,f)+.004
    raised=loft*(10.871+2.43*(key=='slam'))
    y=ground+raised
    y+=hero*(22.693-ground-10.871)
    y=max(y,ground)
    setpart('bank',(shift,y,slip),scale=f['bank'][6:])

    # A small head and twig arms ride on a soft neck of snow. When the
    # parent bursts, each child's feet follow a separate flight arc.
    for j in range(3):
        q='bud_'+str(j)
        anchor=bud_at(f['bank'],j)
        pos=add(anchor,screen(-6.87,1.538+.637*wave,0))
        pos=lerp(pos,screen(-22.48,31.073,2.986),hero if key!='slam' else 0)
        rot=(2+4*wave,-10+9*tail,11.337+7*tail-6.1*wave)
        size=child if j==0 else 0
        swing=wave+.738*tail
        squash=.46*dip
        tether=size
        face_y=[-42,-8,-24][j]
        end=screen(*split_path(j))
        away=screen(*run_path(j))
        if key=='split':
            start=[.299,.333,.376][j]
            stop=[.804,.927,.866][j]
            v=clamp((t-start)/(stop-start))
            # Shoulder, other flank, then the front break away in succession.
            off=[(-6.87,1.538+.637*wave,0),(6,2.16,1.83),(-2.39,1.817,6.37)][j]
            if j:
                size=ease(t,start-.143,start+.044)
                pos=add(anchor,screen(*mul(off,size)))
                rot=(0,face_y,(-14 if j==1 else 4))
            tether=size*(1-ease(t,start-.043,start+.059))
            launch=[(-22,13.3,1.74),(21,11.17,-1.3),(2,8.34,13.98)][j]
            u=ease(t,start-.047,start+.075)
            flight=4*v*(1-v)
            arc=add(lerp(screen(*launch),end,v),(0,[6.7,10.43,8.22][j]*flight,0))
            pos=lerp(pos,arc,u)
            rot=lerp(rot,(7*flight,face_y+[24,-19,7][j]*flight,[12,-13,9][j]*flight),u)
            squash=.276*peak(t,stop-.037,stop+.011,stop+.068)-.127*flight
            swing=(1-u)*swing+sin(2.5*tau*v)*flight
        if key in ('scatter','gather'):
            back=key=='gather'
            start=[.032,.106,.074][j]
            stop=[.46,.394,.508][j] if back else [.886,.974,.944][j]
            v=clamp((t-start)/(stop-start))
            steps=1 if back else [2,3,2][j]
            d=(v*steps)%1
            r=clamp((d-.126)/.78)
            arc=4*r*(1-r)
            side=[-1,1,-1][j]
            prog=v+(r-d)/steps
            jump=([12.2,9.3,14.861] if back else [7.6,4.841,8.482])[j]
            dest=screen(*[(-12.702,9.116,2.006),(6.781,6.274,-1.024),(-.637,5.738,6.23)][j])
            root=lerp(away,dest,prog) if back else lerp(end,away,prog)
            root=add(root,screen(2.134*side*arc*(1 if int(v*steps)%2==0 else -1),arc*jump,0))
            stride=sin(tau*d)*arc
            spin=(4.827*stride,face_y+side*(26 if not back else -41)*sin(pi*v),12.989*stride*side)
            blend=ease(t,stop-.161,stop+.059) if back else 0
            size=1-(1-size)*blend
            pos=lerp(root,pos,blend)
            rot=lerp(spin,rot,blend)
            squash+=(1-blend)*(.214*peak(d,0,.088,.21)-.113*arc+.19*peak(d,.848,.919,1))
            swing=(1-blend)*1.262*stride+blend*swing
            tether*=blend
            if back:tether*=ease(t,.365,.432)
        scale=max(OFF,size)
        setpart(q,pos,rot,tuple(scale*a for a in (1+.316*squash,1-squash,1+.242*squash)))
        setpart('head_'+str(j),rot=(5*swing,-9.6*swing,6.73*swing))
        for sign,label in ((-1,'left'),(1,'right')):
            setpart('hand_'+str(j)+'_'+label,rot=(13*swing,0,(-19*sign+8)*swing))
        link='bridge_'+str(j)
        if tether>.001:
            f[link]=bridge(anchor,at(f[q],(3.456 if j==0 else -3.288 if j==1 else 0,2.035,-.028)),tether)
        else:setpart(link,scale=OFF)
    # Loose snow follows the jump with a slight lag. The landing ring uses
    # separate grains so a new jump can start before the last grains settle.
    for i,(x,h,s) in enumerate(FRAGMENTS):
        offset=(t if t<.5 else t-1) if key=='bounce' else t-1 if key=='gather' else t
        a=offset*(1 if key=='bounce' else 1.21)
        part=1-ease(abs(a),.024,.191) if key in ('bounce','land','gather') else 0
        h=max(1.02*s,h-173*a*a-13*a)
        pos=screen(x+9*a*sin(i*1.73),h,1.23*sin(i*1.617))
        setpart('crumb_'+str(i),pos,(13+i*5+112*a,-17+3*i,(-1)**i*(16+3*i-181*a)),max(OFF,s*part))
    for j in range(22):
        name='crumb_'+str(12+j)
        if not dust:
            setpart(name,scale=OFF)
            continue
        start,duration,strength=dust
        phase=j*2.39996
        a=clamp(((t-start)/duration-.033*(j%4))/(.586+.062*((j*3)%6)))
        h=4*a*(1-a)
        r=(3.84 if key in ('split','gather') else 17.3)+a*(5.472+j%8)*strength
        if key=='gather':r=23-r
        v=h*(2.89+1.013*(j%4))*strength
        if key=='split':
            v+=h*(2.5+2.039*(j%6))+6*(1-a)
            r+=a*(.772*(j%9)+1.2)
        pos=screen(r*cos(phase),v+1.181,.82*r*sin(phase))
        if key=='slam':pos=add(pos,(0,0,slip))
        s=max(OFF,strength*(.532+.191*(j%4))*gate(a,0,.187,.529,1))
        setpart(name,pos,(142*a,16*j,82*(1-a)*(-1)**j),s)
    return {k:[round(float(x),6) for x in q] for k,q in f.items()}

def clips(rig):
    takes={}
    for k,n in LENGTHS.items():
        frames=[pose(rig,k,i/n) for i in range(n+1)]
        takes[k]=dict(fps=FPS,loop=k in LOOPS,frames=frames)
    # Fix transforms for parked, invisible grains at the cuts, too.
    names=list(takes)
    for k,next_key in zip(names,names[1:]+names[:1]):
        last=takes[k]['frames'][-1]
        first=takes[next_key]['frames'][0]
        for joint,q in last.items():
            if q!=first[joint]:
                assert max(q[6:])<=OFF and max(first[joint][6:])<=OFF,(k,joint,q,first[joint])
                last[joint]=first[joint]
    for k in LOOPS:
        last=takes[k]['frames'][-1]
        first=takes[k]['frames'][0]
        for joint,q in last.items():
            if q!=first[joint]:
                assert max(q[6:])<=OFF and max(first[joint][6:])<=OFF
                first[joint]=q
                takes[names[names.index(k)-1]]['frames'][-1][joint]=q
    return takes
