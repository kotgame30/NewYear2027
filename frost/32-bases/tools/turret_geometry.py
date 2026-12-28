"""Bake only exposed faces inside a single rigid group, before UV resolution.

All steel, enamel, stencil and lamp islands in these weapons are opaque.
Never cut across a joint. Rotated plates, single sheets, and partly exposed
faces remain unchanged, so smooth poses do not reveal a hole.
"""
from surfaces import PLANES,cut


def covered(box,side,solids):
    axis,end,u,v=PLANES[side]
    lo,hi=box['from'],box['to']
    level=(lo,hi)[end][axis]
    i,j=abs(u)-1,abs(v)-1
    pieces=[(lo[i],lo[j],hi[i],hi[j])]
    for a,b in solids:
        if not (a[axis]<=level<=b[axis] and (b[axis]>level if end else level>a[axis])):continue
        if a[i]>=hi[i] or a[j]>=hi[j] or b[i]<=lo[i] or b[j]<=lo[j]:continue
        pieces=[q for r in pieces for q in cut(r,(a[i],a[j],b[i],b[j]))]
        if not pieces:return True
    return False


def neighbours(p,solids):
    lo,hi=p['from'],p['to']
    return [(a,b) for a,b in solids if a[0]<=hi[0] and a[1]<=hi[1] and a[2]<=hi[2]
            and b[0]>=lo[0] and b[1]>=lo[1] and b[2]>=lo[2]]


def exterior(parts):
    # A stepped mould can omit a face between two successive slices. Accept
    # such slices as occluders only if every opening is itself sealed by the
    # other accepted slices. Start over if removal uncovers another opening.
    solids={i:(p['from'],p['to']) for i,p in enumerate(parts)
            if 'rotation' not in p and len(p['faces'])>=4
            and all(a<b for a,b in zip(p['from'],p['to']))}
    while True:
        remove=[]
        for i in solids:
            p=parts[i]
            holes=PLANES.keys()-p['faces'].keys()
            if holes:
                near=neighbours(p,solids.values())
                if not all(covered(p,h,near) for h in holes):remove.append(i)
        if not remove:break
        for i in remove:del solids[i]
    out=[]
    for p in parts:
        if 'rotation' in p:
            out.append(p)
            continue
        near=neighbours(p,solids.values())
        faces={s:f for s,f in p['faces'].items() if not covered(p,s,near)}
        if faces:out.append({**p,'faces':faces})
    return out


def trim(groups):
    for k,p in groups.items():
        if len(p)>=4:groups[k]=exterior(p)
