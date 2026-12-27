"""Light centres of the unmodified vanilla lanterns inside D03 (W11), never the terrain outside."""
from audit import chunks
import sys
from pathlib import Path

def belongs(x,y,z):
    x-=2144;z+=2832
    if not 52<=y<=182:return False
    if y<=126:
        if -57<=x<=141 and -35<=z<=59:return True
    elif -27<=x<=151 and -47<=z<=52 or 12<=x<=36 and 52<=z<=62:return True
    def lift(z):
        a=max(0,min(z-62,88))
        return 140-min(72,(a//11)*9+min(9,a%11))
    if 62<=z<=150 and abs(x-24)<=3 and abs(y-lift(z))<=4:return True
    if 151<=z<=158 and abs(x-24)<=2 and 65<=y<=72:return True
    if 150<=z<=153 and 19<=x<=29 and 65<=y<=78:return True
    for u in (1,3,5,7):
        t=62+11*u;lat=(x-24)*(1 if u in (1,5) else -1)
        if t-2<=z<=t and 3<=lat<=8 and lift(t)-(32 if lat==8 else 3)<=y<=lift(t)+4:return True
    return False

def positions(world):
    points=[]
    for chunk in chunks(world):
        for s in chunk['sections']:
            states=s.get('block_states')
            if not states:continue
            pal=states['palette']
            lights={i for i,b in enumerate(pal) if str(b['Name']) in ('minecraft:lantern','minecraft:soul_lantern')}
            if not lights:continue
            data=list(map(int,states.get('data',[])))
            bits=max(4,(len(pal)-1).bit_length());width=64//bits
            for i in range(4096):
                entry=(data[i//width]>>(bits*(i%width)))&((1<<bits)-1) if data else 0
                if entry not in lights:continue
                x=int(chunk['xPos'])*16+i%16
                y=int(s['Y'])*16+i//256
                z=int(chunk['zPos'])*16+i//16%16
                if belongs(x,y,z):
                    points.append((x,y,z))
    assert len(set(points))==len(points)>300
    return ''.join('%d %d %d\n'%xyz for xyz in sorted(points)).encode('ascii')

if __name__=='__main__':
    data=positions(Path(sys.argv[1])/'Frost1211')
    print(len(data.splitlines()),'W11 lanterns')
    if len(sys.argv)>2:Path(sys.argv[2]).write_bytes(data)
