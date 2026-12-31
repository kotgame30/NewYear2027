"""Cinnamon face, expressive sugar brows, icing locks and a crooked grin."""
from patina import *

def biscuit(c):return Dye(c,'biscuit')
def sugar(c='ffead8'):return Dye(c,'icing')
def cheek(c):return Dye(c,'face')
def paint_face(p):
    # Octagonal face with a broad uninterrupted brow and flat cheek planes.
    def ring(y,x,z,f):
        return [(a*x,y,b*z+f) for a,b in
           ((-.77,1),(.77,1),(1,.58),(1,-.63),(.65,-1),(-.65,-1),(-1,-.63),(-1,.58))]
    p.solid(cheek('b5652b'),[ring(-2,2.38,2.54,.21),ring(-.11,3.54,3.05,.08),
        ring(2.84,3.68,3.19,0),ring(5.58,3.56,3,0)])
    for s,k in ((-1,'r'),(1,'l')):
        p.box(cheek('a85a20'),(s*3.363,.11,-.04),(1.6,2.35,.969),(9,14*s,-s*28),b=.29)
        p.box(metal('e89633'),(s*3.68,-.82,.33),(.51,.536,.44),b=.095)
        # Recessed red candy eyes, with the upper eyelids cut to the scowl.
        eye=p.bone('eye_'+k,(s*1.63,1.27,3.106),(0,0,s*13))
        eye.box('773615',ZERO,(2.118,1.71,.32),b=.145)
        eye.box('351217',(0,.016,.166),(1.876,1.41,.138),b=.055)
        eye.box('631522',(-s*.166,-.063,.263),(1.106,1.218,.17),b=.079)
        eye.box(hot('c8091c',.91),(-s*.168,-.088,.355),(.937,.937,.097),b=.037)
        eye.box(hot('ff1323'),(-s*.128,-.167,.402),(.65,.579,.055))
        eye.box(hot('6f0610'),(-s*.046,-.057,.466),(.181,.573,.073))
        eye.box(hot('fff6e3'),(-.264,.122,.52),(.201,.201,.057))
        eye.box(hot('ffb901'),(.137,-.317,.49),(.13,.129,.062))
        brow=p.bone('brow_'+k,(s*1.65,2.534,3.42))
        brow.beam(sugar('d2c4cd'),(-s*1.361,-.777,.158),(s*1.26,.647,.066),.476,1.171,tip=1.99)
        brow.beam(sugar('fff4e8'),(-s*1.293,-.682,.33),(s*1.299,.811,.144),.354,1.001,tip=2.21)
        brow.beam(sugar('faf0eb'),(s*.83,.724,.025),(s*2.016,.516,-.418),.94,.97,tip=.237)
        p.beam(cheek('cd7633'),(s*.865,-.217,3.083),(s*2.812,.263,2.878),.636,.949,tip=.96)
        p.beam(cheek('8d421b'),(s*.98,-.28,3.299),(s*1.868,-.82,3.123),.163,.165)
        for i,(X,Y) in enumerate([(2.81,.16),(2.649,-.086),(2.543,-.287),(2.22,.196)]):
            p.box(sugar('ffd898'),(s*X,Y,3.327-.093*(X-2.37)),(.283+.021*(i%2),.289,.246),(0,s*14,-s*6))
        for i in range(5):
            p.box(sugar('f3c996'),(s*(.612+.481*i),3.597+.228*i,3.189),(.489,.433,.148),(0,0,9*s))
        p.box(sugar('fbd490'),(s*1.161,3.439,3.206),(.279,.206,.161))
    # A bent extruded nose narrows along Z, with a second baked facet below it.
    def tip(z,x,y,h):
        return [(X*x,y+Y*h,z)for X,Y in [(-1,-.49),(-1,.38),(-.539,1),(.54,1),(1,.38),(1,-.49),(.51,-1),(-.51,-1)]]
    p.solid(cheek('c47632'),[tip(3.013,1.02,.459,1.059),tip(4.451,.966,.25,.899),
           tip(7.598,.609,-1.702,.437),tip(9.598,.494,-2.253,.231)])
    for s in (-1,1):
        p.box(cheek('ab571f'),(s*.801,-.173,3.664),(.867,.645,1.028),(-19,16*s,0),b=.162)
    # The line of upper teeth stays fixed as the lower jaw drops away.
    p.prism('34131b',[(-2.01,-.705),(-1.409,-1.081),(.161,-1.304),(1.857,-1.102),
        (1.163,-2.251),(.03,-2.459),(-1.419,-1.746)],3.142,.458)
    p.beam('3e180f',(-2.034,-.651,3.087),(-.656,-1.444,3.287),.132,.188)
    p.beam('3e180f',(.368,-1.453,3.209),(1.83,-1.084,3.248),.156,.22)
    for i in range(5):
        x=-.94+.41*i
        p.box(sugar('f0d7b6'),(x,-1.452-.081*cos(x*2)-.078*x,3.377),(.387,.284+(i==0)*.105,.13),(0,0,-6))
    jaw=p.bone('jaw',(0,-1.21,.38))
    jaw.box('4a1515',(0,-.872,2.362),(2.342,.622,1.27),b=.275)
    jaw.box('b33243',(.238,-.829,2.954),(1.497,.294,.575),b=.115)
    jaw.loft(cheek('b3632a'),[(-2.961,1.124,1.16,3.34,.16),(-2.747,1.919,1.711,3.033),
       (-1.145,4.582,4.71,.773),(-.412,5.321,4.898,.276)],8)
    for s in (-1,1):
        jaw.beam(cheek('b66527'),(s*2.091,.262,2.482),(s*.866,-1.483,2.997),.662,1.031,tip=.588)
        for i in (0,1,2):
            jaw.box(sugar('ffdc9c'),(s*(1.983-.333*i),-.79-.36*i,2.794+.117*i),
                    (.356+.055*(i%2),.453,.581),(0,0,12*s))
    # Broad locks of piped sugar, with a second tier behind the ears.
    for i in range(-4,5):
        a=i*pi/7
        u,w=sin(a),-cos(a)
        color=['b3a5ab','c7bbc7','d8c8c0'][i%3]
        lock=p.bone('lock_'+str(i+4),(u*2.932,3.38,w*2.29),(0,-degrees(a),0))
        length=9.95+1.046*cos(a*3)-.675*(i%3)
        lock.loft(sugar(color),[(-length,1.294,1.148,-4.371),(-length*.61,2.454,1.726,-2.892),
             (-2.382,2.672,2.21,-1.311),(1.67,2.142,1.984,-.404)],6,square=.465)
        lock.beam(sugar('dbd1d2'),(.491,-1.834,-2.191),(.581,-length+.381,-4.883),.885,.536,tip=.53)
    for s,k in ((-1,'r'),(1,'l')):
        lock=p.bone('temple_'+k,(s*2.896,3.956,1.973))
        for j,(sx,sy,sz,c) in enumerate([(1.141,-9.434,2.099,'e3d6d5'),(2.876,-8.017,.612,'d9cbd0'),
                           (4.11,-7.285,-1.36,'b6acb6'),(3.423,-5.195,.021,'e2d5d4'),(1.697,-6.927,1.597,'fff1e0')]):
            bx=s*(.129+j*.157)
            lock.beam(sugar(c),(bx,.24,.191-j*.259),(s*sx,sy,sz),1.461,1.78,tip=.786 if j!=4 else .551,twist=11*s,n=5)
