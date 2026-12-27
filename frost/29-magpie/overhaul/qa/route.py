from survey import *
from pathlib import Path
import collections
# Hand-authored itinerary. No straight-line shortcuts through adjacent sets.
order="""box in closet in check dolls springs dolls supply dolls check rags rubble rags bench master cut jump fly
stage2 up light1 east secret glass secret east screen east light2 duo low duo west back blind back west duo drop2
wardin coats wing board wing hidden mirror poster wing coats solo pass fake pass masks keys old keys masks drop3
machine desk booth view booth desk train cat hoist train desk guardcloth work rope work metal stone metal work hoist lift
orch pit orch tune guard deaf guard rest side rest shortcut store shortcut rest stageway ruin stageway step stage out""".split()
g=graph()
def walk(a,b):
    queue=[a];prev={a:None}
    for p in queue:
        if p==b:break
        for x in g[p]:
            if x not in prev:prev[x]=p;queue.append(x)
    out=[]
    while b!=a:out.append(b);b=prev[b]
    return out[::-1]
def balcony(key):
    from spans import spans
    s=spans[0 if key=='low' else 1]
    if key=='low':
        a=[(60,31,d) for d in range(19,17,-1)]
        b=[(112,35,33),(112,35,34),(112,35,35),(113,35,35),(114,35,35)]
    else:
        a=[(25,3,20),(26,3,20),(26,3,19),(26,3,18)]
        b=[(54,3,17),(54,3,18),(54,3,19),(54,3,20)]
    way=[rooms[key][:3],*a,*s.way(),*b]
    assert all(abs(u[0]-v[0])+abs(u[2]-v[2])==1 and abs(u[1]-v[1])<=1 for u,v in zip(way,way[1:]))
    return way[1:]+way[-2::-1]
def plan(dest,spans=False,reverse=False,stairs=False,loft=False):
    assert not loft or spans
    itinerary=order
    if reverse:
        itinerary=(' '.join(order).replace('stage2 up light1 east','stage2 up east')
                   .replace('low duo west back','low duo west light1 west back')).split()
    assert set(itinerary)==set(rooms)
    lines=[]
    prev=rooms['box'][:3]
    for k in itinerary:
        pt=rooms[k][:3]
        if stairs or k!='orch' or prev!=rooms['lift'][:3]:
            for p in walk(prev,pt):lines.append(('walk',*p))
        lines.append((k,*pt))
        if spans and k in ('low','stone'):
            branch=balcony(k)
            if loft and k=='stone':
                from boxwalk import walk as detour
                index=branch.index((35,5,7))+1
                branch[index:index]=detour()
            lines.extend(('walk',*p) for p in branch)
        prev=pt
    print(len(lines),'points including stops')
    dest.write_text('\n'.join(' '.join(map(str,line)) for line in lines)+'\n')
if __name__=='__main__':plan(Path('runs/server/route.txt'))
