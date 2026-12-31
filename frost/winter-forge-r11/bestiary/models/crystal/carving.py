"""Faceted solids with optical edges, smoky quartz and a five-point fan."""
from patina import *

def panel(node,mat,verts,uv,normal,gain=1):
    if dot(cross(sub(verts[1],verts[0]),sub(verts[2],verts[0])),normal)<0:
        verts=verts[::-1];uv=uv[::-1]
    if len(verts)==3:
        # Put the longest edge along the diagonal of the UV rectangle.
        j=max(range(3),key=lambda i:length(sub(verts[i],verts[i-1])))
        verts=verts[j:]+verts[:j]
        uv=uv[j:]+uv[:j]
    node.face(mat,verts,value=gain)
    node.faces[-1].mapuv=tuple(uv)+(uv[-1],)*(4-len(uv))

def shard(node,mat,spine,twist=0,wires=0,up=(0,0,1)):
    """spine is a sequence of centre, width, depth and colour coordinate.
    A pointed section is modelled by a single vertex, preserving sharp tips."""
    u=unit(sub(spine[-1][0],spine[0][0]))
    side=unit(cross(u,up))
    fwd=unit(cross(side,u))
    t=radians(twist)
    x=add(mul(side,cos(t)),mul(fwd,sin(t)))
    z=add(mul(side,-sin(t)),mul(fwd,cos(t)))
    rings=[]
    for p,w,d,v in spine:
        rings.append([add(p,add(mul(x,w*i/2),mul(z,d*j/2))) for i,j in [(1,1),(-1,1),(-1,-1),(1,-1)]])
    for h,(a,b) in enumerate(zip(rings,rings[1:])):
        p,w,d,v=spine[h]
        pt,wt,dt,vt=spine[h+1]
        for j in range(4):
            k=(j+1)%4
            face=[a[j],a[k],b[k],b[j]]
            tex=[(0,v),(1,v),(1,vt),(0,vt)]
            if not wt:
                face=face[:3]
                tex=[(0,v),(1,v),(.5,vt)]
            gain=[1.055,.798,.777,.811][j]
            if mat.mode=='amethyst' and not wt:gain*=1.125
            panel(node,mat,face,tex,sub(mid(face),lerp(p,pt,.54)),gain)
            if wires and (not wt or j in (0,1,3)):
                node.beam(thread('d6f1ff' if not wt else 'e6d6ff',.731),a[j],lerp(a[j],b[j],.778 if not wt and mat.mode=='glass' else .966 if not wt else 1),
                          wires*.845 if wt else wires,tip=1 if wt else .215)
            if not wt and wires:
                node.beam(thread('bad8ff',.735),a[j],a[k],wires*.774)
    for end,sign in [(0,-1),(-1,1)]:
        if spine[end][1]:
            v=spine[end][3]
            panel(node,mat,rings[end],[(0,v),(1,v),(1,v),(0,v)],mul(u,sign))

def geode(body):
    p=body.bone('geode',(0,9.86,-10.14))
    # Eight major facets, with slipped cleavage faces at the shoulders.
    cut=[(-.316,1),(.335,1.018),(.969,.329),(1,-.314),(.592,-.904),(-.346,-.99),(-.998,-.213),(-.924,.327)]
    rings=[]
    rng=random.Random(1442)
    for j,(z,w,h,k) in enumerate([(-7.93,3.719,3.23,.176),(-6.172,7.16,6.12,.255),
          (-2.333,8.818,7.384,.067),(2.283,8.163,7.264,-.052),
          (5.837,6.422,5.963,-.857),(8.015,4.611,3.96,-1.141)]):
        ring=[]
        for i,(x,y) in enumerate(cut):
            a=0 if j==0 or j==5 else 1
            q=rng.uniform(-.435,.451)*a
            t=rng.uniform(-1.02,1.06)*a
            ring.append((x*w+q*.993,k+y*h+rng.uniform(-.324,.335),z+t*.585))
        rings.append(ring)
    hues=['796499','4b407a','3a2f5c','2e2847','241d3f','362649','482e67','674787']
    def face(ps,paint,gain):
        # The longitudinal coordinate continues between the quartz faces.
        uv=[(v[2]+v[0]*.39,v[1]) for v in ps]
        panel(p,Dye(paint,'smoke',1,.461),ps,uv,mid(ps),gain)
    edge=thread('e8ddff',.62)
    for j,(a,b) in enumerate(zip(rings,rings[1:])):
        for i in range(8):
            k=(i+1)%8
            A,B,C,D=a[i],a[k],b[k],b[i]
            paint=hues[i]
            if j==2 and i==6:paint='493868'
            if j==3 and i==7:paint='685086'
            if j==3 and i==6:paint='5b397a'
            if j==2 and i==7:paint='4c3968'
            if j==2 and i==0:paint='ad90be'
            if j==2 and i==1:paint='423457'
            if j>=4 and i not in (0,7):paint='36284f'
            flip=(i+j)%2==0
            aa,bb=([A,B,C],[A,C,D]) if flip else ([B,C,D],[B,D,A])
            face(aa,paint,rng.uniform(.822,1.098))
            face(bb,paint,rng.uniform(.768,1.262))
            if i in (0,1,7,6) and j in (1,2,3):
                p.beam(edge,A,D,.033 if i!=6 else .023)
                if i!=6:p.beam(edge,A,B,.026)
                if (i+j)%3==0:
                    p.beam(thread('f4ddff',.41),A if flip else B,C if flip else D,.021)
    for t in (rings[0],rings[-1]):
        for i in range(8):face([mid(t),t[i],t[(i+1)%8]],hues[i],.875)
    # Tiny inclusions catching the purple shaft of light inside the geode.
    for j,i,dist,size,colour in [(3,6,.303,.453,'c56aff'),(2,7,.678,.541,'ffd0fb'),
                                 (2,6,.46,.217,'b355ff'),(3,0,.32,.334,'f8e9ff'),
                                 (1,2,.48,.384,'c896ff'),(1,1,.6,.293,'fabafa')]:
        a,b=rings[j],rings[j+1]
        u=lerp(a[i],b[(i+1)%8],dist)
        p.box(Dye(colour,'spark',.745,.742),u,(size,size,size),(-12,23,9))
    return p

FAN=[
 ((-2.85,9.55,2.77),(-4.553,13.533,-.032),1.491,1.39,5),
 ((-1.153,9.904,3.661),(-1.305,16.076,.027),1.756,1.64,4),
 ((.296,9.442,3.452),(2.854,17.787,1.614),1.723,1.564,14),
 ((1.904,9.501,3.531),(5.466,14.346,2.007),1.346,1.301,8),
 ((3.396,9.173,3.876),(6.273,12.232,3.151),1.057,.94,16)]
def crown(body):
    for i,(base,end,w,d,t) in enumerate(FAN):
        p=body.bone('shard_'+str(i),base)
        vector=sub(end,base)
        v=1-w*.921/length(vector)
        shard(p,Dye('ffffff','amethyst',.916,.819),
             [(ZERO,w*.89,d*.861,0),(mul(vector,v),w,d,.784),(vector,0,0,1)],t,.048)
        # Interleaved rock collar occludes the root even when the fan closes.
        p.beam(plate('423266'),mul(vector,-.063),mul(vector,.094),w*.971,d*.954,twist=t,tip=1.074)
