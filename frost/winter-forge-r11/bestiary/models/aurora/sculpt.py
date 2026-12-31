"""Aurora · The Long Night. Coordinates are 1/24 of a block; flight is +Z."""
from wings import *
from mask import face
ICE=30
def keel(p):
    # Low, tapered body. There is no neck. The wing sockets and tail roots
    # run into a single keel, covered by overlapping indigo scales.
    p.loft(night('142548'),[(-14.581,2.26,1.138),(-11.791,7.838,3.669),
        (-7.611,11.316,5.363),(-3.384,15.913,6.148),(2.329,17.521,6.335),
        (6.824,17.937,6.213),(9.879,12.437,5.787),(10.713,5.031,4.217)],8,(90,0,0),square=.428)
    for s in (-1,1):
        p.beam(night('273967'),(s*2.568,-1.288,-6.753),(s*7.223,-1.042,6.914),5.113,3.539,tip=.927,up=(0,1,0))
        p.beam(night('18265b'),(s*2.713,1.418,-6.077),(s*6.267,1.611,6.133),5.653,3.147,tip=1.067,up=(0,1,0))
        p.beam(night('304a85'),(s*2.113,1.573,8.871),(s*2.606,2.114,-7.009),3.861,2.813,tip=.283,up=(0,1,0))
        p.beam(night('17264a'),(s*1.013,-2.324,-11.936),(s*4.413,-1.898,-2.742),2.413,1.841,tip=1.436,up=(0,1,0))
        for i in range(3):
            p.beam(night('324e90'),(s*(1.042+1.238*i),.948,8.974-i*.48),
                   (s*(1.421+1.64*i),3.265,4.014-i*.804),2.613,1.733,tip=.534,up=(0,1,0))
    p.box(night('365391'),(0,1.643,7.58),(8.59,3.295,5.673),(9,0,0),.617)
    p.box(night('274687'),(0,2.387,8.145),(5.151,2.481,4.832),(5,0,0),.318)
    for s in (-1,1):
        for i in range(4):
            p.box(lace('9dc4fb'),(s*(i+.48)*.723,1.216+.519*i,10.812-.236*i),
                   (.753,.716,.726),(-11,0,0))
            p.box(lace('8fa0dc'),(s*(i+.48)*.71,-3.302,-7.619+.837*i),
                   (.737,.35,1.184),(-3,0,0))
            p.box(lace('8ba9e0'),(s*(i+.48)*.68,-3.321,-7.578-.738*i),
                   (.776,.311,.962),(-4,0,0))
        for i in range(3):
            p.box(lace('97b8e3'),(s*(i+.475)*.769,3.461,-2.827+.773*i),
                (.832,.338,1.031),(6,0,0))
    p.beam(night('1a2e65'),(0,-1.708,-14.5),(0,-2.261,-6.588),2.396,1.256,tip=2.916,up=(0,1,0))

def make():
    model=Aurora('aurora')
    body=model.root.bone('body')
    keel(body)
    face(body)
    for s,k in ((-1,'L'),(1,'R')):
        wing(body,s,k)
        tails(body,k)
    for i in range(ICE):
        p=model.root.bone('flake_'+str(i))
        p.box(dust(['9ce7ff','a5c3ff','75dfee','a5fff6','d3dbff'][i%5]),ZERO,(1,1,1))
    return model
