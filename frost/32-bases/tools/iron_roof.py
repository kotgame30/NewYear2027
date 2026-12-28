"""Roof equipment. Bearings and solar hinges share the live renderer axes.
Only the swept upper rotor is magnified by the renderer. The support, slip
rings and alternator under it must retain their true one-block cross-section.
"""
import make_power as P
from iron_service import BASE, PREFIX, moving, attach, centre_icon, paired
from iron_chassis import cast
from iron_alloy import aliases
from iron_captions import note
from copy import deepcopy


def solar(m):
    b=m.box
    edge=cast(m,"rib")
    trim=m.choose("brass","edge","copper")
    # Two real journals almost tangent to the tilt axle, and separate oil seals.
    for x in (4.11,10.56):
        b(x,6.11,5.98,x+1.33,10.28,9.98,"steel",north=edge)
        b(x-.31,6.71,5.57,x+1.64,7.88,10.41,trim,north=cast(m,"foot"))
        b(x-.1,9.34,6.11,x+1.43,10.86,9.89,trim,north=cast(m,"bolt"))
    b(2.17,9.91,7.13,13.83,11.06,8.87,"steel",west=cast(m,"pin"),east=cast(m,"pin"))
    # Downward cable and side outlets remain completely exposed.
    for x in (1.51,12.88):
        b(x,2.24,2.4,x+1.61,6.29,4.36,"steel",north=cast(m,"corner"))
    b(4.36,6.68,11.01,11.64,7.76,13.88,"steel",up=cast(m,"grille"))
    if m.crew:
        m.chamfer(1.13,6.94,3.54,4.83,9.91,12.46,"shell",.68)
        b(1.47,7.45,3.42,4.18,9.53,4.34,"steel",north=cast(m,"grille"))
        b(10.47,6.89,4.33,14.01,8.81,10.82,"shell",up=cast(m,"plane"))
        b(10.78,7.28,4.07,13.83,8.52,5.41,"blue",north="clip")
    elif m.lab:
        for x in (3.33,10.95):
            b(x,6.69,3.61,x+1.72,9.17,6.91,"cyan")
            for y in (7.21,8.43):
                b(x-.33,y,3.37,x+2.05,y+.43,6.98,"copper")
        b(4.93,6.91,11.84,11.07,9.69,14.92,"ivory",south=note("outside"))
    else:
        b(1.78,6.67,4.26,4.37,8.51,12.01,"rifle",up=cast(m,"grille"))
        b(11.61,6.67,4.26,14.26,8.51,12.01,"rifle",up=cast(m,"grille"))
        b(4.01,6.69,3.36,12.01,7.93,5.47,"rifle",north="range_strip")
    b=m.part("act").box
    pv=cast(m,"sun")
    if m.crew:
        # A pair of independently framed curved wings on a shared hinge.
        for x in (.12,8.07):
            b(x+.51,13.34,3.74,x+7.31,13.49,12.26,"steel",up=pv)
            for z in (2.03,12.31):
                b(x+.34,12.82,z,x+7.48,13.76,z+1.69,"shell",up=cast(m,"lip"))
            for u in (x+.26,x+6.97):
                b(u,12.39,3.56,u+.55,13.55,12.44,"edge")
        b(7.43,11.39,1.66,8.57,13.72,14.32,"steel",up=edge)
        for z in (1.63,12.87):b(6.88,12.73,z,9.12,13.81,z+1.61,"edge",up="pin")
    elif m.lab:
        # Five tapered, individually edged vanes surround a porcelain centre.
        for i in range(5):
            x=.24+i*3.13
            inset=abs(2-i)*1.5
            z=.56+inset
            b(x+.09,12.76,z+.58,x+2.81,12.91,16-z-.58,"steel",up=pv)
            for a in (z-.28,15.18-z):
                b(x-.08,11.31,a,x+2.98,13.29,a+.73,"copper",up=cast(m,"wrap"))
        for x in (4.78,10.47):
            b(x,10.72,4.11,x+.75,11.63,11.89,"ivory",down=edge)
        m.collar(8,8,1.61,14.01,14.62,"copper",cast(m,"pin"))
    else:
        # Nine hard, square serviceable glass cassettes on a deep alpine rack.
        for i in range(3):
            for j in range(3):
                x,z=.47+i*5.07,.47+j*5.07
                b(x+.08,12.95,z+.08,x+4.66,13.09,z+4.66,"rifle",up=pv)
        for z in (.04,15.47):
            b(.23,11.21,z,15.77,13.34,z+.49,"rifle",north=cast(m,"lip"))
        for x in (.04,15.47):
            b(x,11.21,.11,x+.49,13.36,15.89,"steel",up=edge)
        for x in (.08,14.62):
            for z in (.08,14.62):b(x,11.34,z,x+1.3,13.51,z+1.3,"brass",up=cast(m,"bolt"))


def mast(m):
    m.h=32
    b=m.box
    edge=cast(m,"rib")
    lip=cast(m,"lip")
    trim=m.choose("brass","edge","copper")
    for x in (1.78,12.41):
        b(x,1.88,1.38,x+1.81,4.76,5.21,"steel",north=cast(m,"foot"))
        b(x+.21,4.56,1.94,x+1.6,11.17,3.37,"steel",north=edge)
        b(x-.08,10.49,1.52,x+1.89,12.27,5.61,trim,north=cast(m,"bolt"))
    b(3.21,11.33,1.74,12.79,12.87,4.42,"steel",north=lip)
    if m.crew:
        m.chamfer(1.08,11.94,2.09,14.92,16.49,13.81,"shell",.96)
        b(3.42,13.12,1.94,12.58,15.19,3.14,"steel",north=cast(m,"grille"))
        m.disc(8,14.11,1.33,1.81,2.34,"silver_stamp","edge",steps=7)
        for x in (3.81,10.11):
            b(x,15.13,5.48,x+2.08,23.34,10.36,"steel",north=edge)
            b(x-.32,21.79,5.12,x+2.4,23.88,10.61,"shell",north="clip")
        m.collar(8,8,3.19,28.96,31.23,"shell",cast(m,"grille"))
    elif m.lab:
        b(5.11,18.18,9.37,10.89,23.96,11.67,"ivory",south=cast(m,"plate"))
        for x,high in ((2.34,21.41),(11.74,26.89)):
            b(x,12.61,5.54,x+1.77,high,9.78,"cyan",north=cast(m,"wrap"))
            for y in (12.07,15.16,high-.91):
                b(x-.34,y,5.27,x+2.11,y+.95,10.14,"copper")
            b(min(x,8),high-.53,6.83,max(8,x+1.28),high+.69,8.64,"ivory",north=lip)
        b(5.41,16.33,4.96,6.64,30.73,6.46,"copper",north=edge)
        b(9.38,16.33,4.96,10.6,30.73,6.46,"steel",north=edge)
        for y in (18,24,30):b(4.97,y,4.71,11.02,y+.84,9.64,"copper",north="rib")
    else:
        b(2.41,5.83,1.49,5.92,9.94,4.24,"rifle",north=cast(m,"panel"))
        for x in (4.24,10.71):
            b(x,13.41,4.31,x+.97,31.98,6.77,"rifle",north=edge)
            for y in (16.88,27.56):b(x-.28,y,4.11,x+1.25,y+1.33,7.47,"brass",north="bolt")
        for y in range(16,31,3):
            b(4.52,y,9.03,11.48,y+.52,11.17,"steel",south=lip)
        for x in (4.49,10.77):
            b(x,13.63,9.13,x+.74,31.97,10.26,"rifle")
    m.part("tower")
    # This ring stays still below the expanded rotor, with real access panels.
    for x in (5.21,9.87):
        b(x,.81,4.94,x+.92,15.19,7.42,"steel",north=edge)
    for y in (2.16,9.21):
        b(5.31,y,5.78,10.69,y+3.46,6.38,m.choose("rifle","edge","ivory"),north=cast(m,"vane"))
    b(4.16,14.31,3.68,11.84,17.92,5.63,"steel",north=cast(m,"grille"))
    b(3.79,17.53,3.78,12.21,18.19,12.22,trim,north=lip)
    for x in (3.73,11.53):
        b(x,15.01,4.34,x+.74,17.48,11.66,"steel",west=cast(m,"grille"),east=cast(m,"grille"))


def impeller(m):
    """Three distinct rotors fixed to the real vertical drive axle. The two
    upper assemblies share only the seal and pin at the centre of rotation.
    """
    b=m.part("act").box
    trim=m.choose("brass","edge","copper")
    # Four-way rotational symmetry, including face UVs. The plates always face
    # away from the axle regardless of which cardinal bearing carries the cup.
    def around(i,x,y,z,X,Y,Z,c,art=None,turn=0,inside=None,edge=None):
        for j in range(i):
            x,z,X,Z=16-Z,x,16-z,X
        sides=("north","east","south","west")
        faces={sides[(i+j)%4]:v for j,v in enumerate((art,edge,inside,edge)) if v}
        b(x,y,z,X,Y,Z,c,axis="y",angle=turn,**faces)
    if m.crew:
        # Four hollow scoops. The inboard side is open, with two ends tied
        # through two offset spokes, and bright nodes at the bearing points.
        b(7.33,18.42,7.33,8.67,30.23,8.67,"steel",
          **{d:cast(m,"rib") for d in ("north","south","east","west")})
        for y in (20.81,26.86):
            b(6.83,y,6.83,9.17,y+1.31,9.17,"blue",
              **{d:cast(m,"corner") for d in ("north","south","east","west")})
        for i in range(4):
            around(i,7.47,21.11,1.24,8.53,21.77,8.19,"blue")
            around(i,7.53,27.17,1.07,8.47,27.83,8.19,"steel")
            around(i,6.12,20.44,.58,9.68,28.59,1.42,"shell",cast(m,"vane"),inside=cast(m,"plane"))
            for x,tilt in ((5.69,-22.5),(9.27,22.5)):
                around(i,x,20.46,.97,x+.77,28.62,3.08,"edge",cast(m,"rib"),tilt,
                       inside=cast(m,"rib"),edge=cast(m,"vane"))
            for y in (20.01,28.21):
                around(i,5.71,y,.47,10.09,y+.74,3.19,"blue",cast(m,"lip"),
                       inside=cast(m,"lip"),edge=cast(m,"lip"))
            around(i,7.72,21.22,1.29,8.28,27.63,1.87,"steel",inside=cast(m,"rib"))
            around(i,7.41,23.41,.33,8.47,25.39,.77,"steel",cast(m,"bolt"))
    elif m.lab:
        # A double helix made from nine opposed, alternating collector plates.
        # Each pair has its own axle attachment, including the end plates.
        for i in range(9):
            y=18.41+1.36*i
            d=abs(i-4)*.43
            a=(i%4-1)*22.5
            quarter=i//4
            def vane(x,X,c,art):
                z,Z=7.21,8.79
                for j in range(quarter):x,z,X,Z=z,16-X,Z,16-x
                b(x,y,z,X,y+1.18,Z,c,axis="y",angle=a,pivot=(8,y,8),
                  **({"west":art,"east":art} if quarter%2 else {"north":art,"south":art}))
            vane(.28+d,7.57,"lilac",cast(m,"wrap"))
            vane(8.43,15.72-d,"cyan","coil")
            vane(.09+d,.55+d,"copper","copper")
            vane(15.45-d,15.91-d,"copper","copper")
        b(7.29,18.08,7.29,8.71,30.64,8.71,"ivory",north=cast(m,"rib"))
    else:
        for i in range(4):
            for y in (19.24,28.11):
                around(i,7.66,y,.61,8.34,y+.64,8.17,"steel")
            around(i,6.51,18.11,.37,9.29,29.89,1.31,"pale",cast(m,"vane"),22.5,
                   inside=cast(m,"vane"),edge=cast(m,"rib"))
            for y in (17.91,27.94):
                around(i,6.44,y,.31,9.38,y+2.08,1.37,"knob",turn=22.5)
            # Narrow brass fillets bite into the red end caps at each spoke.
            for y in (19.8,27.71):
                around(i,6.42,y,.24,9.39,y+.46,1.43,"brass",cast(m,"lip"),22.5,cast(m,"lip"))
        b(7.37,18,7.37,8.63,30.16,8.63,"steel",north=cast(m,"rib"))
    for y in (18.12,29.73):
        m.collar(8,8,1.18,y,y+.87,trim,cast(m,"pin"),5)
    b(7.28,30.49,7.28,8.72,31.76,8.72,m.choose("knob","hot","cyan"),up=cast(m,"bolt"))


def compressed(items,key):
    out=deepcopy(items)
    for b in out:
        for v in [b["from"],b["to"]] + ([b["rotation"]["origin"]] if "rotation" in b else []):
            v[1]=round(v[1]*.73 + (0 if key=="body" else 23.36) - 15.36,4)
            if key=="act":
                # PowerRenderer expands the sweep around the drive shaft in
                # the world. Match that diameter in all item views as well.
                for axis in (0,2):v[axis]=round(8+2.2*(v[axis]-8),4)
    return out


def roof(Press):
    for series in P.SERIES:
        if series=="standard":continue
        def path(kind,key):return BASE/"power"/f"{series}_{kind}_{key}.json"
        s=Press(series,"solar")
        solar(s)
        kit=[]
        for key,pieces in s.parts.items():
            attach(path("solar",key),series,pieces)
            kit+=pieces
        attach(path("solar","kit"),series,kit)
        w=Press(series,"wind")
        mast(w)
        impeller(w)
        for key in ("body","tower"):attach(path("wind",key),series,w.parts[key])
        moving(path("wind","act"),series,w.parts["act"])
        # A wind kit is a vertically compressed view of all four real blocks.
        # Rebuild it from source to avoid leaving a second set of blades inside.
        origin=P.auxiliary(series,"wind")
        P.trim(origin)
        origin.parts["act"]=[]
        kit=P.closed(origin)
        fresh=[]
        for key,pieces in w.parts.items():
            fresh+=compressed(pieces,key)
        refs=dict(skin=PREFIX+series,particle=PREFIX+"chip_"+series,print=PREFIX+"print_"+series,
                  iron_case=PREFIX+"night_"+series,iron_mark=PREFIX+"iron_marks")
        refs.update(aliases(fresh))
        for b in fresh:
            for face in b["faces"].values():
                t=face["texture"]
                face["texture"]={"#skin":"#iron_case","#print":"#iron_mark"}.get(t,t)
        kit=fresh+kit
        view=paired(P.display("wind"))
        view["gui"]["rotation"][0]=16
        centre_icon(view,kit)
        P.write(path("wind","kit"),dict(ambientocclusion=False,textures=refs,display=view,elements=kit))
