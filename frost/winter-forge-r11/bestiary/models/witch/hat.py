"""Frost War · A gingerbread roof on the crown of the witch's head."""
from art.mesh import *

_BAKE = ('a4562d','ad572c','99431e','a14c26','b15d2e','a55227','a95428')
_CREAM = ('fff1e0','f8e2d9','ffebd8','ffe6d8')
_BURL = Dye('5f2819','biscuit')


def _cookie(index=0):
    return Dye(_BAKE[index % len(_BAKE)],'biscuit')


def _sugar(index=0):
    return Dye(_CREAM[index % len(_CREAM)],'icing')


# The pastry itself leans over the face. Keep the rig origin at the hairline.
_skew = axis((-7.3,0,19.5))
_align = tuple(zip(*axis((0,18,-3))))


def _point(p):
    return turn(_align,turn(_skew,p))


def _transform(mesh,start,origin=ZERO):
    for f in mesh.faces[start:]:
        f.ps = [sub(_point(v),origin) for v in f.ps]
        f.normal = _point(f.normal)


def _brim(hat):
    # The long scalloped front edge is flatter than the back of the biscuit.
    edge = [
        (-16.25,.25,5.63),(-14.53,.125,7.44),(-12.52,.092,8.48),
        (-10.21,.079,9.117),(-7.74,.043,9.48),(-5.272,.031,9.657),
        (-2.718,.029,9.71),(-.236,.05,9.77),(2.341,.091,9.697),
        (4.71,.122,9.579),(7.143,.136,9.32),(9.71,.133,8.824),
        (11.93,.105,7.603),(13.617,.174,5.695),
        (13.764,.023,2.025),(13.60,-.046,-1.7),(12.687,-.108,-5.158),
        (10.295,-.185,-7.849),(7.014,-.263,-9.348),(3.139,-.143,-9.87),
        (-.86,-.061,-10.16),(-4.748,-.151,-10.037),(-8.824,-.129,-9.607),
        (-12.387,-.164,-8.302),(-14.924,-.218,-6.277),(-16.272,-.211,-3.69),
        (-16.744,-.096,-.275),(-16.712,.024,2.888)
    ]
    n=len(edge)
    def ring(r,d):
        return [(-1.28+(x+1.28)*r,.13+(y-.13)*r+d,z*r) for x,y,z in edge]
    rings = [ring(.326,-1.736),ring(.842,-1.568),ring(.968,-1.412),
             ring(.997,-1.147),ring(1,-.143),ring(.978,.001),ring(.36,.012)]
    for i in range(n):
        j=(i+1)%n
        center=(-1.28,0,0)
        for k,(A,B) in enumerate(zip(rings,rings[1:])):
            m = [_BURL,Dye('733118','biscuit'),_cookie(i+5),_cookie(i),_cookie(i+3),_cookie(i+4)][k]
            q=[A[i],A[j],B[j],B[i]]
            normal = (0,-1,0) if k<2 else ((0,1,0) if k>3 else sub(mid(q),center))
            hat.face(m,q,normal,.91 if k==1 else 1)
        for r,y,m in [(rings[0],-1.6,_BURL),(rings[-1],.124,_cookie(i+3))]:
            hat.face(m,(r[i],r[j],(-1.28,y,0)),(0,y,0))
    # A piped, faceted glaze drapes over the edge rather than floating off it.
    glaze=[ring(.916,.003),ring(.924,.128),ring(1.002,.154),ring(1.012,.077),
           ring(1.012,-.674),ring(1.007,-.779),ring(.992,-.789)]
    def corner(i,k):
        p=glaze[k][i%n]
        return add(p,(0,.053*sin(13*i+1.2) if k<4 else .123*cos(17*i),0))
    for i in range(n):
        for k in range(len(glaze)-1):
            q=[corner(i,k),corner(i+1,k),corner(i+1,k+1),corner(i,k+1)]
            normal=(0,1,0) if k<=2 else ((0,-1,0) if k>=4 else sub(mid(q),(-1.28,0,0)))
            hat.face(_sugar(i*3),q,normal,1.055 if k==2 else .984)
    drops=[2.09,3.994,2.38,1.173,3.153,1.37,1.051,1.93,1.118,2.444,1.504,2.94,2.13,2.864,
           1.434,2.37,3.28,1.183,2.015,2.595,1.876,1.223,2.365,3.133,2.109,1.189,1.55,1.883]
    down=turn(tuple(zip(*_skew)),(0,-1,0))
    for i,h in enumerate(drops):
        # The icing fell vertically while the brim was tilted.
        at=lerp(corner(i,3),corner(i+1,3),.143 if i<14 else .317)
        tangent=unit(sub(corner(i+1,3),corner(i,3)))
        out=unit(cross(tangent,(0,1,0)))
        stem=add(add(at,mul(down,.231)),mul(out,-.021))
        w=.689+.207*(.5+.5*sin(i*3.47))
        tip=add(stem,mul(down,h))
        hat.beam(_sugar(i+1),stem,tip,w,.59,tip=.772+.1*(i%2),up=out)
        if i%3==0:
            hat.beam(_sugar(i),add(stem,mul(down,-.029)),add(stem,mul(down,.924)),w+.237,.651,tip=.924,up=out)


def _crown(hat):
    # Four lapped courses of baked roof tiles and bands of piped decoration.
    # Rows are ordered bottom to top. The overlap creates a dark brown undercut.
    rows=[
        (-1.069,-.378,9.468,7.428,-1.097,4.223,7.199,5.669,0),
        (-1.138,3.787,7.851,6.067,-1.031,6.924,5.48,4.496,1),
        (-1.099,6.117,6.051,5.24,-1.238,9.804,3.785,3.327,2),
        (-1.256,9.135,4.268,3.75,-2.015,12.286,2.594,2.326,3),
    ]
    n=24
    for x,y,w,d,X,Y,W,D,k in rows:
        def point(i,f=0,depth=0,relief=0):
            a=(i-.5)*tau/n
            def signed(v):
                return copysign(abs(v)**.845,v)
            s,c=signed(sin(a)),signed(cos(a))
            notch=0 if k<=1 else (.521 if (i-1)%4 in (0,1) else 0)
            return (x+f*(X-x)+(w+f*(W-w)+depth)*s,
                    y+f*(Y-y)+(1-f)*notch+relief,.173*k+(d+f*(D-d)+depth)*c)
        for i in range(n):
            def face(level,top,m,normal=None,value=1):
                q=[point(i,*level),point(i+1,*level),point(i+1,*top),point(i,*top)]
                if normal is None:normal=sub(mid(q),(x,mid(q)[1],.173*k))
                hat.face(m,q,normal,value)
            face((0,-.896,-.085),(0,.021,-.085),_BURL,(0,-1,0))
            face((0,.021,-.085),(.074,.042),_cookie(i+2*k),value=.812)
            face((.074,.042),(1,0),_cookie(i+2*k))
            # The vertical biscuit edges have a narrow, darker seam on each course.
            a=point(i,.123,.039)
            b=point(i,1,.002)
            out=unit(sub(a,(x,a[1],.173*k)))
            hat.beam(Dye('71321a','biscuit'),a,b,.046,.048,up=out,tip=.613)
            if k==0:
                face((.754,.026),(.761,.185),_sugar(i),(0,-1,0),.884)
                face((.761,.185),(.92,.182),_sugar(i))
                face((.92,.182),(.934,.016),_sugar(i),(0,1,0))
                # Pixel-aligned four-petal crosses set into alternate panels.
                if i%2==0:
                    def glyph(a,b,g,h):
                        def p(t,u):
                            return lerp(point(i,t,.054),point(i+1,t,.054),u)
                        q=[p(a,g),p(a,h),p(b,h),p(b,g)]
                        hat.face(_sugar(i),q,sub(mid(q),(x,mid(q)[1],.173*k)))
                    for s,t in [(0,1),(1,0),(2,1),(1,2)]:
                        glyph(.348+t*.106,.348+(t+1)*.106,.167+s*.222,.167+(s+1)*.222)
            elif k>=2:
                face((.032,.016),(.041,.206),_sugar(i),(0,-1,0),.882)
                face((.041,.206),(.18,.179),_sugar(i+1))
                face((.18,.179),(.185,-.09),_sugar(i+1),(0,1,0))
                if i%4==0:
                    hat.beam(_sugar(i),point(i,.18,.114),point(i,.255,.087),.283,.174,up=out)
            if k==3:
                hat.face(_cookie(i),[point(i,1),point(i+1,1),(X,Y,.173*k)],(0,1,0))

def _scroll(curl):
    # The taper sweeps around the inside of a hook. Build each elbow separately
    # so the pastry can overhang the next section like a folded biscuit.
    path=[(-1.962,10.87,.56,2.447),(-2.205,12.113,.689,2.557),
          (-3.842,12.689,.739,2.257),(-4.883,13.147,.841,1.697),
          (-6.385,13.200,.921,1.662),(-7.629,12.688,1.037,1.317),
          (-8.645,11.634,1.106,1.077),(-9.213,10.138,1.183,.831),
          (-8.938,9.462,1.267,.683),(-8.221,8.947,1.282,.514),
          (-7.485,9.163,1.301,.36),(-6.928,10.04,1.367,.302)]
    for j,(A,B) in enumerate(zip(path,path[1:])):
        def section(i,s,delta):
            u,v,z,r=path[i]
            p=path[max(0,i-1)]
            q=path[min(len(path)-1,i+1)]
            a,b,h=unit((q[0]-p[0],q[1]-p[1],0))
            return [(u+b*r*s*l+a*delta,v-a*r*s*l+b*delta,z+r*s*d)for l,d in
                    [(-1,-.563),(-1,.563),(-.636,1),(.54,1),(1,.571),(1,-.571),(.569,-1),(-.561,-1)]]
        a=section(j,1,-.063)
        b=section(j+1,.995,.067)
        curl.solid(_cookie(j+2),[a,b],Dye('79351a','biscuit'))
        if j in (1,2,3,4,5,6,8):
            c=section(j,1.092,-.041)
            d=section(j,1.125,.327)
            curl.solid(_cookie(j+3),[c,d],Dye('843d1e','biscuit'))
        if j in (1,2,3,4,5):
            for i in ([3,4,5] if j in (1,2) else [4]):
                w=[a[i],a[i+1],b[i+1],b[i]]
                norm=unit(sub(mid(w),mid(a+b)))
                top=[add(pt,mul(norm,.189 if j<4 else .18-.033*(j-3)))for pt in w]
                curl.solid(_sugar(i+j),[w,top])


def _holly(hat):
    # Folded leaves. Each half has a distinct ridge and saw-toothed margins.
    def leaf(base,tip,w,spin):
        vec=unit(sub(tip,base))
        side=unit(cross((0,0,1),vec))
        depth=unit(cross(vec,side))
        side=add(mul(side,cos(spin)),mul(depth,sin(spin)))
        depth=unit(cross(vec,side))
        stem=lerp(base,tip,.587)
        stem=add(stem,mul(depth,.319))
        for sign in (-1,1):
            contour=[base]
            for t,h in [(.15,.834),(.282,.679),(.434,1.219),(.562,.736),(.726,.987),(.787,.564)]:
                p=lerp(base,tip,t)
                contour.append(add(p,mul(side,w*h*sign)))
            contour.append(tip)
            for i,(p,q) in enumerate(zip(contour,contour[1:])):
                dye=Dye(('2d5522','387426','295a1a','59872a','2c6326')[(i+sign)%5],'leaf')
                bottom=[add(r,mul(depth,-.244))for r in (stem,p,q)]
                hat.face(dye,[stem,p,q],depth,1.094 if sign<0 else .914)
                hat.face(dye,bottom,mul(depth,-1),.756)
                hat.face(dye,[p,q,bottom[2],bottom[1]],sub(mid([p,q]),stem),.816)
        hat.beam(Dye('1f421b','leaf'),base,stem,.118,.145,up=depth)
        hat.beam(Dye('254818','leaf'),stem,tip,.116,.14,up=depth,tip=.23)
    leaf((-4.886,2.001,7.665),(-10.526,3.407,6.835),1.197,.319)
    leaf((-4.729,2.033,7.539),(-1.914,4.868,6.571),.914,-.399)
    leaf((-5.063,1.912,7.214),(-7.182,4.165,5.876),.867,-.199)
    def berry(center,r,twist):
        berry=Dye('bd1325','berry')
        rot=axis((12,twist,11))
        def point(x,y,z):
            return add(center,mul(turn(rot,(x,y,z)),r))
        def ring(z,w):
            return [point(w*cos(tau*(i+.5)/8),w*sin(tau*(i+.5)/8),z) for i in range(8)]
        hh=[ring(-.882,.617),ring(-.464,.978),ring(.269,1.015),ring(.841,.629)]
        hat.solid(berry,hh,Dye('d91928','berry'))
        for i in (0,1,2,3):
            q=[hh[2][i],hh[2][i+1],hh[3][i+1],hh[3][i]]
            offset=mul(unit(sub(mid(q),center)),.01)
            hat.face(Dye('eb2631','berry'),[add(v,offset)for v in q],offset)
        hat.face(Dye('ff9592','berry'),[point(x,y,.854)for x,y in [(-.32,.121),(-.079,.121),(-.079,.343),(-.32,.343)]],(0,0,1))
    berry((-4.364,2.825,7.955),1.048,9)
    berry((-5.839,1.359,8.153),1.046,17)
    berry((-3.162,1.458,8.739),1.079,-8)


def make_hat(hat):
    """Populate an existing hat node and leave a single zero-rotation curl joint."""
    start=len(hat.faces)
    _brim(hat)
    _crown(hat)
    _holly(hat)
    _transform(hat,start)
    pivot=_point((-2.081,11.541,.726))
    curl=hat.bone('curl',pivot)
    _scroll(curl)
    _transform(curl,0,pivot)
