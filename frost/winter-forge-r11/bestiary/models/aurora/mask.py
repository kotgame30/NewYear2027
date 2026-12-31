"""Carved snow-owl mask. Coordinates in a plane perpendicular to the gaze."""
from patina import *
def plaque(p,s,m,corners,z,d=.754):
    p.prism(m,[(s*x,y)for x,y in corners],z,d)
def slab(p,s,m,a,b,c,d,z,t):
    plaque(p,s,m,[a,b,c,d],z,t)
def crystal(p,s,pts,z,d,outer,inner,edge=.112):
    coords=[(s*x,y)for x,y in pts]
    ox,oy=mid(coords)
    center=(ox,oy,z)
    a=[(x,y,z-d*.5)for x,y in coords]
    b=[(v[0],v[1],z+d*.5-edge)for v in a]
    c=[(x+(ox-x)*edge*.567,y+(oy-y)*edge*.567,z+d*.5)for x,y in coords]
    for i in range(len(a)):
        j=(i+1)%len(a)
        n=sub(mid((a[i],a[j])),center)
        p.face(outer,[a[i],a[j],b[j],b[i]],n,.94)
        p.face(inner,[b[i],b[j],c[j],c[i]],add(n,(0,0,d)),1.132)
    p.face(outer,a,(0,0,-1))
    p.face(inner,c,(0,0,1))
def face(mantle):
    p=mantle.bone('mask',(.595,-4.51,8.185))
    # A dark shield behind the cut openings. Side plates turn up just behind
    # the brows, with a second layer of separate small crystalline tips.
    p.box(night('142249'),(0,1.539,-1.272),(14.948,7.088,5.363),b=1.334)
    p.box(night('253e72'),(0,3.126,-2.631),(12.641,5.496,5.705),b=.779)
    p.box(night('1d2950'),(0,-1.342,-.531),(8.941,4.489,3.952),b=.921)
    for s,k in ((-1,'L'),(1,'R')):
        dark=lace('8595c4')
        cool=lace('a9b5df')
        blue=milk('b9c9f3')
        cream=milk('d7e2ff')
        tip=milk('edf5ff')
        slab(p,s,dark,(.081,-5.671),(7.292,-1.19),(8.617,4.673),(0,3.36),1.041,2.426)
        slab(p,s,night('0d1733'),(.452,-2.911),(5.615,-1.472),(6.067,3.048),(.243,1.481),2.529,1.064)
        slab(p,s,night('101c3d'),(1.02,-2.263),(5.913,-1.287),(6.216,2.863),(1.392,.417),3.117,.426)
        # Recessed lower eyelid. A strip disappears under the brow on a blink.
        slab(p,s,Dye('204161','sky',1,.47),(1.301,-1.994),(4.697,-1.646),(4.912,-1.321),(1.291,-1.542),3.419,.329)
        eye=p.bone('eye_'+k,(3.218*s,-.63,3.567))
        slab(eye,s,hot('25a7a5'),(-.942,-.81),(.923,-.807),(1.045,.883),(-.993,.263),0,.237)
        slab(eye,s,hot('52f9d1'),(-.865,-.707),(.837,-.714),(.868,.762),(-.862,.286),.129,.157)
        slab(eye,s,hot('acffe0'),(-.477,-.484),(.476,-.486),(.478,.57),(-.493,.253),.226,.074)
        eye.box(hot('e7fff8'),(-.173*s,-.218,.298),(.461,.43,.075))
        # Layered cheeks, cut in the stepped silhouette of the concept.
        crystal(p,s,[(5.246,.17),(9.071,1.069),(11.126,7.068),(5.036,4.14)],1.073,3.078,dark,blue)
        crystal(p,s,[(4.647,-1.617),(7.766,-.857),(8.497,4.979),(4.437,2.284)],2.5,2.579,dark,cool)
        crystal(p,s,[(3.241,-2.94),(6.231,-2.274),(6.23,.461),(4.74,.256)],2.928,1.046,dark,blue)
        crystal(p,s,[(.213,-5.967),(2.581,-3.612),(4.923,-1.742),(.856,-1.876)],3.191,1.197,dark,blue)
        slab(p,s,cream,(1.084,-3.357),(4.734,-2.931),(5.127,-1.421),(1.29,-1.796),3.735,.391)
        slab(p,s,cool,(1.094,-4.76),(2.568,-3.617),(4.327,-2.884),(1.242,-3.141),3.739,.427)
        crystal(p,s,[(.356,-5.761),(1.656,-3.871),(1.361,.516),(.032,.016)],3.953,1.097,dark,cream)
        # A three-pronged comb at the upper edge of each ear.
        fin=p.bone('ear_'+k,(6.508*s,3.281,2.572))
        crystal(fin,s,[(-2.01,-.924),(1.088,-.252),(.533,3.371),(-1.089,3.043)],.117,1.366,dark,blue)
        crystal(fin,s,[(-.493,-.208),(2.367,1.612),(2.78,4.187),(.958,3.691)],.387,1.173,cool,cream)
        crystal(fin,s,[(1.279,-.013),(3.851,1.04),(4.766,4.194),(2.441,3.602)],-.183,1.256,cool,cream)
        plaque(p,s,lace('9cacdd'),[(4.983,.228),(5.323,1.82),(7.766,2.838),(7.276,1.167)],3.819,.291)
        # The lower outline of the brow is what gives the eyes their angle.
        h=p.bone('brow_'+k,(0,-.263,4.082))
        for pts in [
             [(.102,-.861),(1.823,-.339),(3.419,4.583),(1.57,3.982)],
             [(1.448,-.557),(5.798,1.225),(5.645,3.177),(1.816,1.786)],
             [(3.481,1.926),(7.083,3.147),(7.476,5.298),(4.095,4.083)],
             [(6.133,3.291),(9.072,4.21),(9.917,6.544),(6.296,5.051)]]:
            crystal(h,s,pts,.104,1.131,cool,cream)
        crystal(h,s,[(.045,-.494),(1.476,-.639),(1.976,1.465),(.036,1.231)],.167,.863,cool,tip)
        slab(h,s,tip,(1.483,-.552),(5.626,1.205),(5.633,1.482),(1.71,-.102),.692,.137)
        slab(h,s,tip,(4.23,1.679),(7.116,2.964),(7.126,3.224),(4.439,2.116),.679,.204)
        slab(h,s,tip,(6.969,3.371),(9.035,4.118),(9.317,4.727),(7.161,3.929),.726,.128)
        crystal(h,s,[(2.937,2.223),(4.915,2.969),(5.739,5.526),(3.988,5.039)],-.357,.87,cool,blue)
    p.box(milk('d0ddff'),(0,-.485,4.129),(2.294,3.651,1.436),b=.271)
    # Dark triangular beak with a raised keel down the middle.
    beak=p.bone('bill',(0,-2.477,4.58))
    a=(-.748,.14,.132);b=(.748,.14,.132);c=(0,-3.67,.852);d=(0,-.429,1.19)
    for i,(u,v) in enumerate([(a,c),(c,b),(b,a)]):
        beak.face(night(['213458','122446','516598'][i]),[u,v,d],(0,0,1))
    beak.face(night('101d38'),[a,b,c],(0,0,-1))
    beak.beam(lace('849ed4'),d,c,.12,.083,tip=.086)
    return p
