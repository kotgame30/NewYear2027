"""Gingerbread witch. Piece space faces +Z. One block is 24 carving units."""
from portrait import *
from hat import make_hat

def plum(c='632049'):return Dye(c,'plum')
def linen(c='c12933'):return Dye(c,'linen')
def shoe(c='4b291e'):return Dye(c,'boot')
def rad(a,x,z,y):
    return (x*sin(radians(a)),y,z*cos(radians(a)))
def rotate(a,x,y,z):return turn(axis((0,a,0)),(x,y,z))
def pipe(p,q,r,m,w=.365):
    p.beam(m,q,r,w,w,up=(0,0,1))
def glaze(p,c,size,green=False):
    # Faceted glass lights are painted on both sides, including the horizon
    # reflection, the lacquered base and the small off-axis white glint.
    cols=['bd2024','77021a','490418','700017','900323','300316','940223','c82736','fe3036']
    if green:cols=['124320','2a5918','427515','5d971a','276913','11381f','184317','256317','5f9421']
    n=14 if not green else 9
    for j in range(8):
        def pt(i,k):
            a=(k/8-.5)*pi*.868
            return add(c,mul(rad((i+.5)*360/n,cos(a),cos(a),sin(a)),size))
        for i in range(n):
            fa=[pt(i-1,j),pt(i,j),pt(i,j+1),pt(i-1,j+1)]
            i0=i if i<n/2 else i-n
            col=cols[j]
            if j in [3,4,5] and i0%4==0:col=cols[5]
            if i0 in [-1,0] and j in [4,5,6]:col=cols[2 if j==4 else 3] if green else ['bd0323','ed0e2e','f84233'][j-4]
            if i0==-1 and j==5:col='c2f35b' if green else 'ff6650'
            if abs(i0)>2 and j in (1,4,6):col=cols[(i*3+j)%7]
            m=Dye(col,'glass',1,.29)
            p.face(m,fa,sub(mid(fa),c))
    for k in (-1,1):
        p.box(Dye(cols[1],'glass'),add(c,(0,k*.962*size,0)),(.424*size,.038*size,.427*size))
    pos=add(c,mul((-.389,.506,.815),size))
    p.box(hot('fbff94' if green else 'fffbd5',.936),pos,(.327*size,.276*size,.089*size),(-26,-23,0))
    p.loft(metal('c68621'),[(.913*size,.762*size,.762*size),(size,.865*size,.865*size),
       (size*1.306,.789*size,.789*size),(1.344*size,.627*size,.627*size)],10,at=c)
def purse(p,s,key):
    link=p.bone('charm_'+key,(s,0,3.719 if key=='near' else 2.199))
    link.box(metal('ca8035'),(0,.034,.477),(.574,.618,.974),b=.086)
    link.beam(metal('da9337'),(0,.388,0),(1.05 if key=='near' else 2.272,-2.34,1.99),.183,.187)
    glaze(link,(1.373 if key=='near' else 2.85,-3.96 if key=='near' else -3.436,2.438),1.287,True)

def skirt(p):
    # A striped petticoat under the open plum coat.
    under=p.bone('petticoat')
    # angular surface parameter is measured across the hem, vertical from waist down
    for i in range(42):
        a,b=(i-.5)*360/42,(i+.5)*360/42
        def lining(t,a):return rad(a,3.961+t*9.39,3.415+5.838*t,-t*(18.88+.419*sin(radians(3*a))))
        for j,(u,v) in enumerate([(0,.518),(.518,.953),(.953,1)]):
            col=linen('8c192a' if i%2 else 'da9f8c') if j<2 else sugar('f5cec0')
            pts=[lining(u,a),lining(v,a),lining(v,b),lining(u,b)]
            under.face(col,pts,rad(a,1,1,0),1 if j else .91)
            back=[(x*.975,y,z*.975)for x,y,z in pts]
            under.face(plum('38162a'),back,rad(a,-1,-1,0))
            if j==2:under.face(sugar('ce977f'),[pts[1],pts[2],back[2],back[1]],(0,-1,0))
    apron=p.bone('apron')
    def apron_point(a,t):
        x=(a-.5)*2
        return (x*(2.94+2.216*t),-t*(14.223+.37*(abs(x)<.57)),4.71+5.747*t-.932*x*x)
    for i in range(11):
        u,v=i/11,(i+1)/11
        for j,(a,b) in enumerate([(0,.346),(.346,.731),(.731,.777),(.777,.939),(.939,1)]):
            ps=[apron_point(u,a),apron_point(v,a),apron_point(v,b),apron_point(u,b)]
            apron.face(linen('bb2836') if (i%2 and j<2) or j==3 else sugar('ffe4cc'),ps,(0,0,1),.967+.034*(i%3))
            if j==4:pipe(apron,ps[2],ps[3],sugar('ffdfc5'),.281)
    for u in (.132,.38,.62,.868):
        pt=add(apron_point(u,.856),(0,0,.065))
        for i,j in [(-1,0),(1,0),(0,-1),(0,1)]:
            apron.box(sugar('ffe8cf'),add(pt,(i*.502,j*.487,-.207*j)),(.484,.526,.133),(-23,0,0))
    # Rich damson velvet in separate flared gores with a woven diagonal grain.
    for s,k in ((-1,'r'),(1,'l')):
        for panel,(a,b,n) in enumerate([(21.3,53,9),(53,94,9),(94,142,8),(142,180,7)]):
            piece=p.bone('panel_'+k+str(panel))
            def place(v,t,d=0):
                deg=(a+(b-a)*v)+(-3.9+.44*t if not panel else -.218)*((1-v)**3)
                ang=radians(deg)
                end=18.852+3.517*cos(ang)**2+.81*sin(ang*5)+.52*cos(ang*7)
                drape=.368*cos(v*2*pi)+1.407*(not panel)
                w=4.994+13.225*t+(drape+d)*t
                depth=4.582+6.89*t+(drape+d)*t
                return (s*sin(ang)*w,-t*end,cos(ang)*depth)
            def square(l,r,t,u,col,d=0):
                Q=[place(l,t,d),place(r,t,d),place(r,u,d),place(l,u,d)]
                piece.face(col,Q,rad(s*(a+b)*.5,1,1,0))
                if not d:
                    inside=[(x*.981,y,z*.976) for x,y,z in Q]
                    piece.face(plum('381433'),inside,rad(s*(a+b)*.5,-1,-1,0))
                    if u==1:piece.face(sugar('ddbbad'),[Q[2],Q[3],inside[3],inside[2]],(0,-1,0))
                    if l==0:piece.face(plum('421332'),[Q[0],Q[3],inside[3],inside[0]],(-s,0,1))
                    if r==1:piece.face(plum('53203e'),[Q[1],Q[2],inside[2],inside[1]],(s,0,-1))
            for j in range(n):
                u,v=j/n,(j+1)/n
                for m,(c0,c1) in enumerate([(0,.247),(.247,.541),(.541,.691),(.691,.958),(.958,1)]):
                    col=plum(['531437','651841','792050','72204b','631b44','6c1a47'][(j+panel*2)%6])
                    square(u,v,c0,c1,sugar('f4d0c0') if m==4 else col)
                A,B=place(u,1),place(v,1)
                pipe(piece,A,B,sugar('efd0c2'),.284)
            # Ivory diamond and branch embroidery expands with the skirt.
            grid=['.....#.....','....###....','.....#.....','.##..#..##.','..#..#..#..','...#.#.#...','....###....',
                  '.....#.....','#....#....#','.##..#..##.','..#..#..#..','..#..#..#..']
            if panel in (0,2):
                for v,row in enumerate(grid):
                    for j,stitch in enumerate(row):
                        if stitch!='#':continue
                        square(j/11,(j+1)/11,.644+v*.0265,.644+(v+1)*.0265,sugar('ffeadb'),.155)
            else:
                for j in [1,4,7]:
                    for x,y in [(-1,0),(0,-1),(1,0),(0,1)]:
                        square((j+x*.57)/n,(j+x*.57+.57)/n,.866+.029*y,.896+.029*y,sugar(),.112)
            if panel==0:
                for j in range(9):square(0,.108,j*.053,(j+1)*.053,sugar('ffdbcc'),.126)
                # Chamfered cracker pockets, holes and crisp sugary lip.
                center=place(.617,.351,.984)
                M=axis((-18,s*34,s*21))
                def snap(x,y,z):return add(center,turn(M,(x,y,z)))
                def bx(c,x,y,z,w,h,d,b=0):piece.box(c,snap(x,y,z),(w,h,d),(-18,s*34,s*21),b)
                bx(biscuit('b45f22'),0,0,0,4.261,4.247,1.296,.202)
                bx(biscuit('e69546'),0,.011,.677,4.019,4.015,.309,.139)
                for x in [-1.23,0,1.23]:
                    for y in [-.983,.358]:
                        if x==0 and y<0:continue
                        bx(biscuit('92421b'),x,y,.835,.344,.441,.104)
                for x in [-1.05,0,1.05]:bx(biscuit('813610'),x,-1.944,.78,.115,.47,.12)
                bx(sugar('f6dfbd'),0,1.883,.218,4.444,.632,1.77,.122)
                for x in [-1.477,.11,1.628]:bx(sugar(),x,1.416,.998,.761,.733,.36,.069)


def tunic(p):
    p.loft(plum('5e153d'),[(-1,8.52,7.44),(1,8.536,7.644),(6.68,12.681,8.24),(8.353,10.869,7.3),(9.025,5.722,5.742)],10)
    p.loft(biscuit('7a3a22'),[(7.245,4.114,4.332),(10.61,4.765,4.832,1.04)],7)
    for s in (-1,1):
        p.beam(linen('ffdcc5'),(s*.337,.314,3.994),(s*.769,7.214,4.052),.587,.433)
        p.beam(linen('962735'),(s*.407,.314,3.97),(s*.877,7.134,4.024),1.013,.301)
        for i in range(5):p.box(sugar('e5b29f'),(s*(1.284+.389*i),1.341+i*.62,3.951-.107*i),(.395,.667,.389),(0,14*s,s*15))
        lapel=p.bone('lapel_'+('l' if s>0 else 'r'),(s*2.561,9.134,3.44),(0,18*s,s*34))
        lapel.box(plum('742450'),(0,-1.69,0),(3.811,5.122,1.541),(-4,0,0),b=.247)
        lapel.box(sugar('efc8b7'),(0,-4.21,.248),(4.285,.622,1.43),b=.101)
        for d in (-1,1):
            lapel.box(sugar('ffe0cd'),(d*1.911,-1.672,.311),(.514,5.478,1.24),(-4,0,0),b=.067)
            for i in (-1,1):lapel.box(sugar('fee8d2'),(d*1.37,-2.61+i*.938,1.038),(.636,.679,.191))
def belt(p):
    p.loft(shoe('65351c'),[(-1.06,9.98,9.181),(-.86,10.488,9.647),(.857,10.498,9.659),(1.073,10.134,9.21)],14)
    for i in range(12):
        a=i*30
        p.box(shoe('784527'),rad(a,5.028,4.698,0),(.754,1.999,.481),(0,a,0),.079)
    for s in [-1,1]:
        p.box(metal('efac4b'),(0,1.073*s,4.924),(2.98,.464,.653),b=.067)
        p.box(metal('daa055'),(1.295*s,0,4.924),(.457,2.233,.653),b=.061)
    p.box(metal('fabf5f'),(-.862,0,5.235),(1.066,.274,.486),b=.065)
    charms=[(1.916,'near'),(3.416,'far')]
    for x,k in charms:purse(p,x,k)

def bell(p):
    # Sleeve bells open towards -Y. Patterned inner and outer surfaces meet at the cuff.
    def ring(a,t,d=0):
        return rad(a,2.234+.433*t+3.035*t**2+d,2.522+.519*t+1.425*t**2+d,-t*(9.056-.458*cos(radians(a))))
    for i in range(18):
        A=i*20-10;B=A+20
        def row(u,v,c,inc=0):
            p.face(c,[ring(A,u,inc),ring(A,v,inc),ring(B,v,inc),ring(B,u,inc)],rad(A+10,1,1,0))
        c=plum(['711d4c','632045','6c1a41','521236'][i%4])
        row(0,.35,c)
        row(.35,.642,c)
        for j in range(5):
            row(.642+.059*j,.701+.059*j,sugar('ffe3cf') if (i%6,j) in [(0,2),(1,1),(1,3),(2,2),(2,4),(3,3),(4,1),(5,0)] else c)
        row(.937,1,sugar('f8dac3'))
        p.face(sugar('f3cdb3'),[ring(A,1),ring(B,1),ring(B,1,-.606),ring(A,1,-.606)],(0,-1,0))
        for u,v in [(0,.35),(.35,.642),(.642,1)]:
            p.face(plum('391329'),[ring(A,u,-.606),ring(A,v,-.606),ring(B,v,-.606),ring(B,u,-.606)],rad(A+10,-1,-1,0))
        p.face(c,[ring(B,0),ring(A,0),(0,1.17,0)],(0,1,0))

def wrist(p):
    p.loft(shoe('773517'),[(0,3.461,3.462),(-6.951,3.216,3.216),(-9.42,3.159,3.187)],8)
    p.loft(sugar('f3d9b8'),[(-7.321,3.832,3.832),(-7.535,4.651,4.654),(-9.017,4.677,4.677),(-9.35,4.055,4.178)],10)
    for j in range(6):
        p.box(sugar('ffe6c9'),rad(j*60,2.042,2.046,-8.329),(.679,1.151,.568),(0,j*60,0))
def mitten(p,s):
    p.box(linen('73132c'),(0,.037,-.59),(4.177,3.938,2.877),b=.593)
    if s<0:
        p.box(linen('9a1f3a'),(-1.114,-.323,.601),(2.597,3.491,2.246),(0,5,7),.283)
        p.box(linen('822039'),(.918,.189,.524),(1.422,3.816,1.762),(0,0,7),.281)
        for j in range(3):p.box(linen(['a72134','9c2239','942039'][j]),(-.835,-1.228+j*1.076,1.036),(2.711,1.141,1.398),(0,-5,9),.139)
        p.box(linen('ab2136'),(1.366,1.455,1.004),(1.91,1.561,1.812),(0,-9,15),.19)
    else:
        p.box(linen('951b35'),(-1.083,-.416,.769),(2.522,2.272,2.404),(0,4,-21),.226)
        p.box(sugar('f2cfa0'),(-1.372,-.129,1.841),(.665,.897,.319),(0,0,30))
        p.box(linen('9f243f'),(.833,1.214,.671),(3.13,1.771,2.06),(-6,-18,-16),.351)
        for i in range(3):
            p.box(linen(['ab2439','951c35','7e182c'][i]),(.487+i*.786,-.247+i*.291,1.161-i*.498),
                  (1.285,3.124-i*.217,1.274),(-9,-12,6),.132)

def cane(p):
    def section(x,y,a):
        return [add((x,y,0),turn(axis((0,0,a)),(cos((j+.5)*pi/4)*1.107,0,sin((j+.5)*pi/4)*1.107)))for j in range(8)]
    def segment(a,b,white):
        for i in range(8):
            c=sugar('ffeac7') if white else linen('bb1526')
            j=(i+1)%8
            f=(a[i],a[j],b[j],b[i])
            p.face(c,f,sub(mid(f),mid(a+b)),1.052 if i==1 else 1)
    draft=section(0,-22.269,0)
    def cap(row,v):
        for i in (0,2,4,6):p.face(linen('9d1021'),[mid(row),row[i],row[i+1],row[(i+2)%8]],v)
    cap(draft,(0,-1,0))
    for j in range(16):
        nxt=[(x,y+(x*.944 if j<15 else 0),z)for x,y,z in section(0,-22.269+1.814*(j+1),0)]
        segment(draft,nxt,j%2==1)
        draft=nxt
    for j in range(7):
        a=(j+1)*30
        nxt=section(-2.836+2.836*cos(radians(a)),6.755+2.836*sin(radians(a)),a)
        segment(draft,nxt,j%2==1)
        draft=nxt
    cap(draft,(1,-1,0))

def ornament(p):
    glaze(p,(0,-7.545,0),3.015)
    for x in (-.43,.43):
        p.box(metal('c08528'),(x,-2.717,0),(.125,3.333,.154))
    p.hoop(metal('e0a03a'),(0,-3.39,.062),.443,.098,.165,n=8)
    p.beam(metal('956528'),(-.391,-1.233,0),(-.306,0,0),.155)
    p.beam(metal('956528'),(.43,-1.211,0),(-.237,0,0),.156)
    p.line(bark('472526'),[(.214,-3.951,0),(1.282,-3.218,0),(2.975,-3.003,.267)],.117)
    f=p.bone('fuse',(2.975,-3.003,.267))
    for i in range(4):f.box(hot('ffbe20'),ZERO,(.122,1.796-.27*(i%2),.147),(0,0,i*45))
    f.box(hot('fffac2'),ZERO,(.357,.357,.351))
    for i in range(7):
        t=f.bone('flash_'+str(i))
        t.box(hot('ffbf39' if i%2 else 'fff6ae'),ZERO,(.098,.393,.104))


def boot(p):
    p.box(shoe('3f2622'),(0,1.108,-1.109),(3.261,2.216,1.901),b=.103)
    p.loft(shoe('512923'),[(1.279,3.636,3.841),(2.57,3.962,4.421,.099),(4.663,3.991,4.268),
              (6.661,4.151,4.469,-.297)],8,square=.423)
    p.box(shoe('4e2c29'),(0,1.375,2.189),(3.849,2.451,5.04),b=.321)
    p.box(shoe('392023'),(0,.419,2.622),(3.708,.838,5.1),b=.129)
    p.box(shoe('633728'),(0,1.799,4.743),(3.044,2.697,1.804),(32,0,0),.286)
    p.box(shoe('754331'),(0,2.631,5.067),(2.859,.786,1.806),(32,0,0),.127)
    p.loft(sugar('d5af97'),[(5.019,4.783,5.148),(6.331,4.576,4.747,-.306)],8)
    for i in range(7):
        a=i*360/7
        p.box(sugar('e2bf9e'),rad(a,2.079,2.331,4.945+.271*sin(a)),(.698,1.119,.621),(0,a,0),.073)

def make():
    model=Witch('witch')
    root=model.root
    waist=root.bone('waist',(0,28,0))
    skirt(waist)
    belt(waist)
    chest=waist.bone('chest')
    tunic(chest)
    head=chest.bone('head',(0,11.067,2.137))
    paint_face(head)
    make_hat(head.bone('hat',(0,6.17,0)))
    for s,k in ((-1,'r'),(1,'l')):
        p=root.bone('upper_'+k)
        bell(p)
        p=root.bone('lower_'+k)
        wrist(p)
        mitten(root.bone('glove_'+k),s)
        for seg in ['thigh_','shin_']:
            root.bone(seg+k).loft(shoe('573122'),[(0,4.18,4.126),(-12,3.682,3.644)],7)
        boot(root.bone('boot_'+k))
    cane(root.bone('cane'))
    ornament(root.bone('ball'))
    for i in range(23):
        node=root.bone('spark_'+str(i))
        col=['ff7c15','ee192a','fffbbf','ffbf3e','ffc447','ffcf90','ff2043'][i%7]
        node.box(hot(col),ZERO,(.27,.64,.27))
    return model
