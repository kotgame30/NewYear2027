from .kit import *
def make():
    r=Rig("round")
    b=r.root
    b.beam(white,(0,0,-6),(0,0,2),.53,.61,1.42,n=6)
    b.beam(hot('a8e8ff'),(0,0,1.61),(0,0,4.81),1.41,1.32,.04,n=6)
    b.beam(hot('6fcdff',1,.38),(0,0,2),(0,0,-13),2.02,2.1,.04,n=6)
    return r
