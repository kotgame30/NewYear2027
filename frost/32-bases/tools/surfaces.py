"""Remove competing pixels at bake time. Work in model space, before block rotations.
A hinge can move independently of the leaf and must be processed in its own file.
This never changes block bounds, pivots, collision, texture scale or UV orientation.
"""
from collections import defaultdict

# plane, low/high end, texture U and V axes. Vanilla block UVs have their V origin
# at the top. Using signed 1-based axes keeps negative zero out of the mapping.
PLANES = dict(west=(0,0,3,-2),east=(0,1,-3,-2),down=(1,0,1,-3),
              up=(1,1,1,3),north=(2,0,-1,-2),south=(2,1,1,-2))


def cut(rect, mask):
    x,y,r,b=rect
    X,Y,R,B=mask
    i,j,a,d=max(x,X),max(y,Y),min(r,R),min(b,B)
    if i>=a or j>=d:
        yield rect
        return
    if y<j: yield (x,y,r,j)
    if d<b: yield (x,d,r,b)
    if x<i: yield (x,j,i,d)
    if a<r: yield (a,j,r,d)


def aligned(elements):
    for i,element in enumerate(elements):
        if "rotation" in element: continue
        lo,hi=element["from"],element["to"]
        for side,face in element["faces"].items():
            if "uv" not in face or face.get("rotation",0):continue
            axis,end,u,v=PLANES[side]
            a,b=abs(u)-1,abs(v)-1
            yield (side,(lo,hi)[end][axis]),i,(lo[a],lo[b],hi[a],hi[b])


def crop(element, side, level, rect, fragment):
    axis,_,u,v=PLANES[side]
    lo,hi=element["from"][:],element["to"][:]
    lo[axis]=hi[axis]=level
    uv=element["faces"][side]["uv"]
    result=uv[:]
    for k,index in enumerate((u,v)):
        i=abs(index)-1
        lo[i],hi[i]=fragment[k],fragment[k+2]
        step=(uv[k+2]-uv[k])/(rect[k+2]-rect[k])
        a=(fragment[k]-rect[k])*step
        b=(rect[k+2]-fragment[k+2])*step
        if index<0:a,b=b,a
        result[k]=round(uv[k]+a,6)
        result[k+2]=round(uv[k+2]-b,6)
    return {**element,"from":lo,"to":hi,"faces":{side:{**element["faces"][side],"uv":result}}}


def resolve(elements):
    # Later pieces cover underlying sheets. Split only a genuinely shared area.
    # A model is also used to build the item mesh. Never mutate the shared source.
    masks=defaultdict(list)
    result=[{**e,"faces":e["faces"].copy()} for e in elements]
    for plane,i,rect in reversed(list(aligned(elements))):
        fragments=[rect]
        for mask in masks[plane]:
            fragments=[f for r in fragments for f in cut(r,mask)]
            if not fragments:break
        if fragments!=[rect]:
            side,level=plane
            del result[i]["faces"][side]
            result.extend(crop(elements[i],side,level,rect,f) for f in fragments)
        masks[plane].append(rect)
    return [e for e in result if e["faces"]]


if __name__=="__main__":
    import json
    from pathlib import Path
    root=Path(__file__).resolve().parents[1]/"resources/assets/frostbases/models/block"
    total=0
    for name in ("entrance","power"):
        for path in sorted((root/name).glob("*.json")):
            elements=json.loads(path.read_text(encoding="utf-8")).get("elements")
            if elements:
                total+=1
                if resolve(elements)!=elements: raise AssertionError(path)
    if total==0:raise ValueError("No workshop models found")
    print(f"{total} meshes have no overlapping aligned UV faces in the same model")
