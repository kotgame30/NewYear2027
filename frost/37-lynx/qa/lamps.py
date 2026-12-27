"""Survey centres of lit panes in their resting poses, with the W11 offsets.
The active mechanism animation is captured separately by the real client.
"""
from collision import *
from collections import Counter

def wicks():
    anchors=list(csv.reader((OUT/'wicks.csv').read_text('utf8').splitlines()))
    for directory,key,path in ((NORTH,'north',BASE/'north.csv'),(OUT,'distant',OUT/'distant.csv')):
        bank=models(directory,key)
        for line in csv.reader(path.read_text('utf-8-sig').splitlines()):
            if not line or line[0].startswith('#'):continue
            ident,k,x,y,z,yaw,flag,alt,action,*scale=line
            name=k.replace('.glb','')
            mat=transform(name,x,y,z,yaw,scale)
            for variant in [name]+([alt]if alt and alt!='-'else[]):
                parts,rest,bounds=bank[variant]
                for nom,part,a,b,c,w,h,depth,tone in anchors:
                    if variant!=nom:continue
                    local=rest[[p[0]for p in parts].index(part)]
                    p=mat[:3,:3]@(local@np.array([float(a),float(b),float(c),1]))+mat[:3,3]
                    yield ident,variant,part,flag,tone,*p

def audit(folder):
    g=np.load(RUN/folder/'blocks.npz');palnew=[s.split('[')[0]for s in g['p']];blocks=g['a']
    allowed={'air','light','barrier','bluetrace:decor_hull','cave_air'}
    types=Counter();outside=[];rows=[]
    for row in wicks():
        x,y,z=map(math.floor,row[-3:])
        kind=palnew[blocks[y-32,z+320,x-3744]]
        types[kind]+=1
        rows.append([*row,kind])
        if kind not in allowed:outside.append((row[1],x,y,z,kind))
    print(len(rows),'placements,',types,'opaque',outside[:10])
    with (RUN/folder/'lenses.csv').open('w',encoding='utf8',newline='')as f:
        writer=csv.writer(f)
        writer.writerow(['id','model','bone','condition','tone','x','y','z','block'])
        writer.writerows(rows)
    assert not outside
if __name__=='__main__':audit(sys.argv[1]if len(sys.argv)>1 else 'after')
