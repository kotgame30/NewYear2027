"""Small kit additions on the 46 original bones. Contact-constrained cyclic gait.
The original chain, all combat tracks and eye/face geometry are retained.
"""
from wardrobe import Swatch
from rigstudy import *
BASE=V/'boss/resources/assets/frostlynx'
TARGET=OUT.parents[2]/'FrostLynx/assets/frostlynx'
SWATCH=Swatch(BASE/'textures/entity/lynx_lamplighter.png')

def write(p,data):
    q=TARGET/p.relative_to(BASE);q.parent.mkdir(parents=True,exist_ok=True)
    q.write_text(json.dumps(data,separators=(',',':'))+'\n','utf8')

def geometry():
    p=next(BASE.rglob('*.geo.json'));doc=json.loads(p.read_bytes())
    bones=doc['minecraft:geometry'][0]['bones'];by={b['name']:b for b in bones}
    assert len(bones)==46
    def add(b,c,x,y,z,w,h,d,angle=0,template=None):
        uv={}
        for side in ['north','south','west','east','up','down']:
            pigment={'brass':('gold','umber'),'iron':('steel','ink'),'wool':('snow','canvas'),
                     'oxide':('mint','teal'),'fire':('glow','gold')}.get(c,(c,c))
            sample=pigment[0] if side=='up' else pigment[1] if side in ('down','east') else c
            # Keep the entire face within the chosen source texel at all distances.
            uv[side]={'uv':(SWATCH.texel(sample)+.17).tolist(),'uv_size':[.66,.66]}
        box={'origin':[round(a-b*.5,4)for a,b in zip((x,y,z),(w,h,d))],'size':[w,h,d],'uv':uv}
        if template is not None:
            box.update({k:by[b]['cubes'][template][k]for k in ('pivot','rotation')})
        elif angle:box.update(pivot=[x,y,z],rotation=[0,0,angle])
        by[b]['cubes'].append(box)
    # Three brass locks on a crossbelt. In the client their centres light
    # one at a time as the party lands distinct recovery counters.
    add('coat','leather',-2.85,22.58,-3.53,1.52,5.08,.61,-21)
    for i in range(3):
        x,y=-3.48+i*.63,24.25-i*1.68
        add('coat','brass',x,y,-3.929,1.302,1.302,.35,45)
        add('coat','iron',x,y,-4.112,.87,.87,.205,45)
        k='clasp'+str(i)
        b={'name':k,'parent':'coat','pivot':[x,y,-4.12],'cubes':[]}
        bones.append(b);by[k]=b
        add(k,'fire',x,y,-4.264,.69,.69,.226,45)
        add(k,'glow',x-.065,y+.081,-4.394,.25,.25,.117)
    # Keep fingers wrapped over the original bearing. Stitch detail ends short
    # of the articulated knuckles and the first chain link.
    for i in range(3):
        add('grip','umber',14.06+1.23*i,26.027,-6.025,1.037,.51,.22)
        add('grip','brass',14.048+1.23*i,26.079,-6.148,.427,.213,.13)
    for sign in (-1,1):
        for j in range(3):
            add('scarf_1','wool',-13.76+j*.547,28.92+sign*.621,4.031,.252,.573,.153,template=0)
        if sign>0:add('scarf_1','wool',-14.56,28.92,4.504,.239,3.126,.985,template=0)
        add('scarf_0','wool',-8.52+sign*.22,28.65,2.822,.189,3.088,1.02,template=0)
    # The lamp, its cage and its flame stay exactly as supplied in W11.
    original=json.loads(p.read_bytes())['minecraft:geometry'][0]['bones']
    for bone in original:
        if bone['name'] in ('lantern','flame'):assert bone==by[bone['name']]
    write(p,doc)
    print('Lamplighter:',len(bones),'bones,',sum(len(b.get('cubes',[]))for b in bones),'cuboids')

def solve(phase,stride,contact,rise):
    # A two-bone digitigrade leg in the sagittal plane, including both bind
    # offsets. z=0 is the plane below the hip. The foot travels backwards
    # exactly one block per world block until lift-off; Hermite swing matches
    # the planted velocity at both ends.
    def foot(q):
        half=contact*stride*8
        if q<=contact:return 16*q*stride-half,.047,0.
        u=(q-contact)/(1-contact)
        z=half*(1-2*u*u*(3-2*u))+16*stride*(1-contact)*u*(1-u)*(1-2*u)
        h=sin(pi*u)**2
        return z,.047+rise*h,-min(15,9*rise)*h*sin(2*pi*u)
    feet=[foot((phase+shift)%1)for shift in (0,.5)]
    a,b=math.hypot(6,.35),math.hypot(5,.35)
    hip=-.38+.112*cos(4*pi*phase)
    for z,h,_ in feet:
        cap=sqrt((a+b-.088)**2-z*z)+h-11
        hip=(hip+cap-math.hypot(hip-cap,.29))*.5
    joints={'pelvis':[.046*cos(2*pi*phase),hip,0.]}
    for side,(z,h,toe) in zip('lr',feet):
        dy=11+hip-h
        bend=-math.acos((dy*dy+z*z-a*a-b*b)/(2*a*b))
        thigh=math.atan2(-z,dy)-math.atan2(b*sin(bend),a+b*cos(bend))-math.atan2(.35,6)
        shin=bend+math.atan2(.35,6)+math.atan2(.35,5)
        joints['thigh_'+side]=[math.degrees(thigh),0,0]
        joints['shin_'+side]=[math.degrees(shin),0,0]
        joints['boot_'+side]=[toe-math.degrees(thigh+shin),0,0]
    return joints

def gait():
    p=next(BASE.rglob('*.animation.json'));doc=json.loads(p.read_bytes())
    animations=doc['animations']
    for name,length,contact,rise in [('walk',1.14,.523,.91),('run',2.10,.304,1.98)]:
        clip=animations['animation.lynx_lamplighter.'+name]
        bones=clip['bones']
        pts=sorted({0.,1.,contact,contact+.5 if contact<.5 else contact-.5,*[i/80 for i in range(81)]})
        for i,q in enumerate(pts):
            stamp=str(round(q*clip['animation_length'],7))
            for joint,v in solve(q,length,contact,rise).items():
                channel='position' if joint=='pelvis' else 'rotation'
                if i==0:bones[joint][channel]={}
                # solve() works in local right-handed Y/Z coordinates. The
                # GeckoLib Bedrock decoder negates X and Y rotations. Export
                # inverse signs here, before interpolation by the client.
                if channel=='rotation':v=[-v[0],-v[1],v[2]]
                bones[joint][channel][stamp]=[round(f,6)for f in v]
        print('IK',name,len(pts),'keys,',length,'blocks/cycle')
    write(p,doc)

if __name__=='__main__':geometry();gait()
