from .kit import *
mint=hot('69ffd5')
def starlight(b,at=0):
    b.beam(hot('aefce7'),(0,0,at),(0,0,at+27.14),.32,.29)
    for j in range(3):
        roll=j*120
        b.prism(mint,[(0,0),(0,1.56),(1.58,2.95),(0,5.21)],0,.27,(90,0,roll),(0,0,at+.08))
    b.beam(mint,(0,0,at+26),(0,0,at+30.23),2.21,2.11,.02,n=6)
    b.beam(white,(0,0,at+25.89),(0,0,at+30.36),1.01,1.38,.05,n=6)
    for s,k in sides:
        b.beam(hot('caffec'),(0,0,at+27.61),(0,s*1.83,at+25.03),.66,.47,.45)
    b.beam(hot('68ffbf',1,.26),(0,0,at+24.74),(0,0,at+30.48),2.81,2.62,.02,n=6)
def make():
    r=Rig('arrow');starlight(r.root,-14.5);return r
