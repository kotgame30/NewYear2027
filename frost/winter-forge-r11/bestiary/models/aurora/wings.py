"""Swept shoulders, wrists, layered ice vanes, and the two articulated trains."""
from patina import *

# One feather is a solid, with individual facets on the rim. UV here is the
# coordinate within that feather, independent of atlas rotation and packing.
def panel(p,material,points,normal,uv,light=1):
    if dot(cross(sub(points[1],points[0]),sub(points[2],points[0])),normal)<0:
        points=points[::-1];uv=uv[::-1]
    p.face(material,points,value=light)
    tint(p.faces[-1],uv)

def sheet(p,mat,rows,thick,lo=0,hi=1,lip=True):
    # rows are successive (inner,outer) pairs from root to the lighted tip
    ctr=mid([v for pair in rows for v in pair])
    rings=[];uv=[]
    for j,(a,b) in enumerate(rows):
        v=j/(len(rows)-1)
        w=thick*(1-.513*v)
        y=(0,w*.5,0)
        rings.append([add(a,y),add(b,y),sub(b,y),sub(a,y)])
        t=lo+(hi-lo)*v
        uv.append([(0,t),(1,t),(1,t),(0,t)])
    def quad(face,coords,factor=1):
        panel(p,mat,face,sub(mid(face),ctr),coords,factor)
    for j in range(len(rings)-1):
        for i in range(4):
            k=(i+1)%4
            face=[rings[j][i],rings[j][k],rings[j+1][k],rings[j+1][i]]
            coords=[uv[j][i],uv[j][k],uv[j+1][k],uv[j+1][i]]
            quad(face,coords,1.127 if i%2 else 1)
    quad(rings[0],uv[0],.89);quad(rings[-1],uv[-1],1.247)
    if lip:
        a,b=rows[-1]
        p.beam(rim('cfdeff' if mat.mode=='quill' else 'b2f6ff'),a,b,.123,thick*.65,up=(0,1,0))
        for i in range(2):
            c=rows[-2][i]
            d=rows[-1][i]
            p.beam(rim('ace5ff',.729),lerp(c,d,.236),d,.102,thick*.522,up=(0,1,0))

# Distances in shoulder space, positive on either side of the spine.
PINS=[(5.687,.112,6.374),(16.86,.517,6.482),(28.774,.686,6.861),(36.53,.825,6.624)]
EDGE=[(5.33,.142,7.739),(12.272,.406,8.48),(17.176,.58,7.348),
      (22.412,.582,7.108),(28.936,.682,7.517),(34.31,.69,7.744),
      (37.648,.813,7.981),(41.409,.995,7.856),(43.72,.996,7.987)]
# Each primary has its own reach, rake, breadth and ice colour.
PENNONS=[
 (5.788,5.483,-14.876,2.067,0),(7.7,9.273,-15.937,2.96,2),
 (9.849,12.827,-15.394,3.126,0),(11.681,16.494,-15.323,3.294,1),
 (13.988,19.817,-15.968,3.043,1),(16.83,23.765,-13.737,3.368,2),
 (19.281,26.895,-13.318,3.267,0),(21.967,30.117,-12.551,3.183,2),
 (24.422,32.848,-10.157,3.327,1),(27.696,35.694,-9.244,3.317,1),
 (31.651,38.163,-6.959,3.061,2),(34.261,40.571,-3.256,2.972,1),
 (37.598,42.202,1.029,1.947,0)]
COVERTS=[
 (5.18,7.226,-12.086,2.546,0),(6.994,10.513,-10.817,2.934,2),
 (8.885,14.334,-10.774,2.831,0),(11.306,18.271,-9.439,2.921,2),
 (13.437,21.417,-9.87,2.919,0),(16.22,25.221,-8.311,2.957,2),
 (18.813,28.257,-7.456,2.773,0),(21.833,31.643,-5.514,2.899,2),
 (25.311,34.239,-4.291,2.448,0),(28.946,36.313,-2.163,2.312,2),
 (32.356,38.228,-.268,1.971,0),(35.434,40.582,1.319,1.584,0)]

def mirror(pt,s):
    return (pt[0]*s,pt[1],pt[2])
def holder(x):
    return sum(x>=v[0] for v in PINS[1:])
def base_height(x):
    return .248+.29*sin((x-10)*.135)+.017*x
def wing(root,s,k):
    parts=[]
    last=ZERO
    q=root
    for i,org in enumerate(PINS):
        q=q.bone('spar_'+k+str(i),mirror(sub(org,last),s))
        parts.append(q);last=org
    def pos(j,x,y,z):return mirror(sub((x,y,z),PINS[j]),s)
    # The shoulder continues beneath the snow at each flexible joint.
    for j,n in enumerate(parts):
        h=PINS[j][0]
        end=PINS[j+1][0] if j+1<len(parts) else 42.413
        t=clamp01((h-24)/18)
        a=pos(j,h-1.397,base_height(h),5.074)
        b=pos(j,end+.722,base_height(end),5.073)
        n.beam(night('111f46'),a,b,5.683-2.66*t,2.614-1.24*t,up=(0,1,0),tip=.896)
        c0=pos(j,h-1.312,base_height(h)-.018,.261+.084*(h-5))
        c1=pos(j,end+.016,base_height(end)-.01,.26+.084*(end-5))
        n.beam(night('162656'),c0,c1,5.651-2.192*t,1.916-t,up=(0,1,0),tip=.761)
    # Stepped, snow-capped leading edge.
    for i,(a,b) in enumerate(zip(EDGE,EDGE[1:])):
        j=holder((a[0]+b[0])*.5)
        p=parts[j]
        d=unit(sub(b,a))
        A=pos(j,*add(a,mul(d,-.685)))
        B=pos(j,*add(b,mul(d,.493 if i!=7 else .064)))
        w=[3.881,3.172,2.648,2.513,2.648,3.647,4.382,3.834][i]
        p.beam(lace('9eaede'),A,B,w,2.012,up=(0,1,0),tip=.961)
        p.beam(milk('d2ddfa'),add(A,(0,.158,.325)),add(B,(0,.148,.329)),
               w*.793,2.053,up=(0,1,0),tip=.911 if i!=7 else .472)
        p.beam(milk('f6fcff'),add(A,(0,.34,w*.467)),add(B,(0,.34,w*.46)),
            .21,.883,up=(0,1,0),tip=.926 if i<7 else .566)
        if i==7:
            # Drop the hooked outside corner into the last translucent vane.
            p.beam(lace('c9d6f7'),add(B,(0,-.021,.312)),add(B,(.54*s,-.62,-4.245)),1.644,2.035,up=(0,1,0),tip=.378)
            p.beam(milk('edf4ff'),add(B,(.449*s,.188,.263)),add(B,(.673*s,-.267,-4.717)),.821,1.591,up=(0,1,0),tip=.396)
            p.beam(lace('b0c1f3'),add(A,(-.17*s,-.474,-1.342)),add(B,(-.415*s,-.55,-3.194)),2.145,1.431,up=(0,1,0),tip=.742)
        if i in (0,2,5):
            p.box(milk('d7e5ff'),lerp(A,B,.235),(1.744,2.454,2.566),(-3,-8*s,0),.119)
    # Broken snow chevrons in the dark leading bar and at the hooked tip.
    for x,z,w in [(12.62,4.141,2),(14.173,3.517,2),(15.476,2.949,2),(16.724,2.389,3),
                  (18.811,2.928,1),(19.503,3.53,2),(21.027,3.03,1),(21.682,3.692,2),
                  (22.984,4.295,3),(24.781,4.836,2),(25.456,4.178,1),(25.455,3.469,1),
                  (26.194,2.842,1),(26.767,3.482,1),(27.399,4.183,1),
                  (30.357,4.648,2),(31.676,5.112,1),(31.645,4.223,2)]:
        j=holder(x)
        for side in (-1,1):
            parts[j].box(lace('9caee2'),pos(j,x+.324*(w-1),base_height(x)+side*2.091,z+.795),(.729*w,.332,.851),(-side*40,0,0))
    for x,z,w in [(36.72,7.349,2),(37.361,6.818,2),(38.682,6.647,2),(39.69,7.239,2),
                (40.938,7.053,1),(39.71,5.919,2),(41.167,6.391,1),(41.597,5.19,1)]:
        j=holder(x)
        parts[j].box(lace('85bce5'),pos(j,x+.282*(w-1),.622,z+2.01),(.672*w,1.393,.396))
    for cover,spec in enumerate([PENNONS,COVERTS]):
        for i,(x,end,z,width,color) in enumerate(spec):
            j=holder(x)
            h=base_height(x)
            if cover:
                z+=[3.446,5.92,4.682,5.715,3.564,5.819,3.678,4.794,3.711,3.631,2.733,1.75][i]
                x-=1.43
                width*=.798
                end-=.207*i/5
            else:
                z+=[4.25,4.51,2.146,5.19,3.489,5.04,.739,4.232,3.87,2.626,4.736,3.21,1.618][i]
                x-=2.253
                width*=.794
                end-=.279*i/4
            j=holder(x+.346)
            start=(x,h-(1.024 if cover else 0),5.526-.063*max(x-21,0))
            q=parts[j].bone(('fan_' if cover else 'flight_')+k+str(i),pos(j,*start))
            # The near vanes lie over the primaries. Their distal corners trace
            # two different curves instead of forming a single scalloped sheet.
            dh=-(.94+.411*sin(i*.713)+(.291 if cover else 0))+.423*clamp01((i-8)/4)
            xdelta=end-x
            dz=z-start[2]
            tilt=min(.84,xdelta/(-dz+.29))
            dy=-.036*i+.198*cos(i)
            rows=[]
            for v in [0,.5,1.]:
                w=width*(.816+.184*v)
                cx=xdelta*v-.471*sin(pi*v)
                cy=dh*v-.481*sin(pi*v)+dy+(.271 if i%2==1 else -.149)*v
                cz=dz*v
                edge=w*(.116+.924*tilt)
                rows.append([mirror((cx+e*w,cy+e*.164,cz+e*edge),s)for e in (-1,1)])
            mat=Dye('ffffff',['opal','quill','aurora'][color],.894 if cover else 1,.726 if cover else .69)
            # Fine facets visible along the translucent trailing edge.
            sheet(q,mat,rows,.568 if cover else .819)
    return parts

def clamp01(x):return min(1,max(0,x))

# Separate splines. Bends occur at every strip joint, never through an image.
PATHS={
 'L':[(-3.21,-.97,-9.41),(-3.37,-1.23,-15.86),(-2.78,-1.69,-22.87),
      (-.88,-1.942,-29.838),(2.57,-1.73,-35.853),(6.96,-1.152,-41.174),
      (10.122,-.86,-47.916),(11.811,-.459,-54.472),(12.189,-.971,-59.181),(12.02,-1.773,-63.153)],
 'R':[(3.453,-.963,-9.927),(3.675,-.732,-17.817),(4.668,-1.013,-24.39),
      (7.262,-1.47,-31.164),(11.786,-1.613,-37.862),(16.139,-.981,-43.529),
      (19.861,-.346,-50.472),(21.843,-.459,-57.171),(22.58,-.935,-62.652),(22.85,-1.491,-67.843)]}
def tails(q,k):
    path=PATHS[k]
    prev=ZERO
    s=1 if k=='R' else -1
    for i,(a,b) in enumerate(zip(path,path[1:])):
        q=q.bone('train_'+k+str(i),sub(a,prev))
        prev=a
        d=sub(b,a)
        w=[1.548,1.247,1.131,1.521,1.342,1.119,.913,.612,.389,.072]
        def rib(t,l,r,h):
            origin=mul(d,t)
            slope=.231*d[0]
            return [add(origin,(-l,h,-slope)),add(origin,(r,h,slope))]
        rows=[rib(-.082,w[i]*.813,w[i],0),rib(1.047,w[i+1],w[i+1]*.924,-.234)]
        g=1./9
        sheet(q,Dye('ffffff','violet',.884,.734),rows,.573,g*i,g*(i+1),False)
        p0=rows[0][1]
        p1=rows[-1][1]
        q.beam(rim('a8c0ff',.821),p0,p1,.166,.343,tip=.82)
        if i<7:
            # Jagged pennants take their own motion from the previous segment.
            for j in [-1,1]:
                dest=add(d,(j*w[i+1]*1.116,-.719+(.514 if j==-1 else 0),-2.116-.774*(i%2)))
                t=add(mul(d,.41),(j*w[i]*.631,-.316,.136))
                width=1.156-.074*i
                sheet(q,Dye('ffffff',['quill','aurora','opal'][(i+j)%3],.814,.634),
                    [[add(t,(-width,0,0)),add(t,(width,0,0))],
                    [add(dest,(-width*.73,0,-.27)),add(dest,(width*.37,0,.261))]],.317,.548,1.,False)
        elif i==8:q.beam(rim(),(0,-.22,.21),add(d,(s*.14,-.38,-.787)),.496,.269,tip=.071)
