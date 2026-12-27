"""Lower tree clearance. Project the possible player centres from the stepped W11 island.
Each X/Z interval ends at a half-width boundary. Its collision support is constant.
Block coordinates here are relative to the centre, not to the entrance of the campaign.
"""
import math,sys,hashlib,json
from pathlib import Path as P
import numpy as np
from collections import Counter
from zipfile import ZipFile
here=P(__file__).parent.resolve()
sys.path.insert(0,str(here.parent))
from audit import chunks
from checks.clearance import bank,overlap
centre=np.array([2168.5,65.,-2831.5])
def surface(rt):
    points={}
    for chunk in chunks(rt/'Frost1211'):
        x0=16*int(chunk['xPos'])-2168;z0=16*int(chunk['zPos'])+2832
        if x0>10 or x0+16< -10 or z0>10 or z0+16< -10:continue
        for sec in chunk['sections']:
            if int(sec['Y'])!=4:continue
            entries=sec['block_states']
            pal=entries['palette']
            data=list(map(int,entries.get('data',[])))
            bits=max(4,(len(pal)-1).bit_length());width=64//bits
            for x in range(x0,x0+16):
                for z in range(z0,z0+16):
                    if max(abs(x),abs(z))>10:continue
                    layers=[]
                    for h in range(8):
                        i=x-x0+16*(z-z0)+256*h
                        tile=str(pal[(data[i//width]>>(bits*(i%width)))&((1<<bits)-1) if data else 0]['Name']).split(':')[-1]
                        layers.append(tile)
                    points[x,z]=layers
    assert len(points)==441
    return points

def spaces(tiles):
    marks=sorted({x+.5+p for x in range(-10,10) for p in [-.3,.3]})
    intervals=[((b+a)/2,(b-a)/2,[math.floor((a+b)/2+.5+w) for w in [-.29999,.29999]])
               for a,b in zip(marks,marks[1:])]
    for x,dx,ix in intervals:
        for z,dz,iz in intervals:
            if math.hypot(x,z)>8.62:continue
            levels={0}
            for i in set(ix):
                for j in set(iz):
                    a=tiles[i,j]
                    for h,t in enumerate(a[1:],1):
                        if t not in ('air','light'):
                            assert t in ('barrier','deepslate_tiles','deepslate_bricks','snow_block'),(i,j,h,t)
                            levels.add(h)
            h=max(levels)
            # The barrier cap at Y=69 is two blocks above the last accessible
            # tread, with no neighbouring step. Limit the claim to walk + jump.
            if h<=2:yield x,h,z,dx,dz

def models(mods):
    with ZipFile(mods/'FrostLastLightDecor.jar') as f:
        prefix='assets/fwlastlightdecor/'
        bankData=bank(f.read(prefix+'north.bin'))
        lines=f.read(prefix+'placements.csv').decode('utf-8-sig').splitlines()
    for row in lines:
        key,name,x,y,z,yaw,flag,alt,motion,scale=(row.split(',')+['']*4)[:10]
        x,y,z=map(float,(x,y,z))
        if abs(x-centre[0])>10 or abs(z-centre[2])>10 or y>71:continue
        if not (name in ('winter_elm','d03_heartwood','d03_snowdrop','d03_root_collar','elm_arm','d03_hoarfrost','d03_snow_branch')
                or name.startswith(('flare_','d03_snow_flare_','d03_mantle'))):continue
        angle=math.radians(float(yaw));c,s=math.cos(angle),math.sin(angle)
        mat=np.array([[c,0,s],[0,1,0],[-s,0,c]])*float(scale or 1)
        mesh=bankData[name]@mat+([x,y,z]-centre)
        yield key,name,mesh[mesh[:,:,1].min(1)<5.4]

def check(rt,mods):
    tiles=surface(rt)
    sites=np.array(list(spaces(tiles)))
    labels=['visual','body','jump']
    query=[(1.09,1.8,.125),(.125,1.80,.299),(1.62,3.00,.125)]
    centers=np.vstack([sites[:,:3]+[0,(lo+hi)/2,0] for lo,hi,pad in query])
    half=np.vstack([np.column_stack((sites[:,3]+pad,np.full(len(sites),(hi-lo)/2),sites[:,4]+pad)) for lo,hi,pad in query])
    reported={}
    for key,name,mesh in models(mods):
        if not len(mesh):continue
        lo,hi=mesh.min(1),mesh.max(1)
        ids=np.where(((centers+half>=lo.min(0))&(centers-half<=hi.max(0))).all(1))[0]
        ids=ids[np.where((centers[ids,0]**2+centers[ids,2]**2)<=(np.hypot(*np.transpose(mesh[:,:,(0,2)].reshape(-1,2))).max()+1)**2)[0]]
        for j in range(0,len(ids),80):
            keep=ids[j:j+80]
            left,right=centers[keep]-half[keep],centers[keep]+half[keep]
            small=mesh[np.all((lo<=right.max(0))&(hi>=left.min(0)),1)]
            if not len(small):continue
            for index in keep[overlap(small,centers[keep],half[keep])]:
                label=labels[index//len(sites)]
                row=sites[index%len(sites)]
                reported.setdefault(key+' '+name,{}).setdefault(label,[]).append(row.round(3).tolist())
    exact=np.array([[2165.70,68.62,-2831.8492]])-centre
    blocked=[k for k,n,m in models(mods) if len(m) and overlap(m,exact,np.full((1,3),.125))]
    totals={label:sum(len(v.get(label,[])) for v in reported.values()) for label in labels}
    timber={label:sum(len(v.get(label,[])) for k,v in reported.items() if not k.endswith((' d03_heartwood',' d03_snowdrop'))) for label in labels}
    return dict(cells=len(sites),intervals=query,atFailure=blocked,contacts=totals,
                timber=timber,models=reported)
if __name__=='__main__':
    report=check(P(sys.argv[1]),P(sys.argv[2]))
    if len(sys.argv)>3 and not sys.argv[3].startswith('--'):P(sys.argv[3]).write_text(json.dumps(report,indent=2)+'\n','utf8')
    print(report['cells'],report['contacts'],report['atFailure'],'hard roots + bole',report['timber'])
    for k,v in report['models'].items():print(k,{name:len(rows) for name,rows in v.items()})
    if '--strict' in sys.argv:
        assert report['cells']==836 and not report['atFailure']
        assert not report['contacts']['visual'] and not report['contacts']['jump'] and not any(report['timber'].values())
