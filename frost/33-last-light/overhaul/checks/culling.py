"""Verify the actual bytecode camera guard contains every authored falloff volume."""
from pathlib import Path as P
import argparse,zipfile,subprocess as sp,re,json

def test(folder):
    jar=folder/'FrostLastLightDecor.jar'
    ops=sp.check_output(['javap','-p','-classpath',str(jar),'-c','fw.orangery.Afterglow']).decode('utf8',errors='replace')
    draw=ops.split('static void draw(',1)[1]
    matches=re.findall(r'// Field net/minecraft/world/phys/Vec3\.([xyz]):D\s+\d+:\s+ldc2_w\s+#\d+\s+// double (-?[0-9.]+)d\s+\d+:\s+dcmp[gl]\s+\d+:\s+if(\w+)\s+\d+',draw)[:6]
    assert [a+c for a,b,c in matches]==['xlt','xgt','ylt','ygt','zlt','zle'],matches
    box=[float(b) for a,b,c in matches]
    def fits(point,margin):
        return all(box[i*2]<=point[i]-margin and box[i*2+1]>=point[i]+margin for i in range(3))
    with zipfile.ZipFile(jar) as f:
        pre='assets/fwlastlightdecor/'
        vanilla=[tuple(int(t)+.5 for t in s.split()) for s in f.read(pre+'lanterns.txt').splitlines()]
        lamps=[]
        for line in f.read(pre+'placements.csv').decode('utf-8-sig').splitlines():
            p=line.split(',')
            if p[1] in ('sconce','chandelier','workshop_lamp','oven_lamp','nightpost'):
                lamps.append((tuple(float(t) for t in p[2:5]),float(p[9])))
    clipped=[v for v in vanilla if not fits(v,36.5)]
    # Allow for local source offsets verified independently in GlassAssets.
    outside=[p for p,s in lamps if not fits(p,44+3*s)]
    early=[p for p in vanilla if p[2]>-2694]
    assert len(lamps)==279 and len(vanilla)==393 and len(early)==8
    return dict(guard=box,fixtures=len(lamps),vanilla=len(vanilla),
                earlyLights=early,excludedEarly=sum(not fits(v,0) for v in early),
                clippedBlocks=len(clipped),clippedFittings=len(outside))

if __name__=='__main__':
    a=argparse.ArgumentParser()
    a.add_argument('patch',type=P)
    a.add_argument('--previous',type=P)
    a.add_argument('--out',type=P)
    args=a.parse_args()
    current=test(args.patch)
    print(current)
    assert current['clippedBlocks']==current['clippedFittings']==current['excludedEarly']==0
    data={'release':current}
    if args.previous:
        data['previous']=test(args.previous)
        assert data['previous']['excludedEarly']==8
        print('early stair lights in range: 0/8 -> 8/8')
    if args.out:args.out.write_text(json.dumps(data,indent=2)+'\n','utf8')
