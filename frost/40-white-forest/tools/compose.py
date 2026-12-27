"""Assemble only the southwest Anvil records for the pristine campaign installer."""
from relief import *
from collections import defaultdict, Counter
import uuid,sys,hashlib
from nbtlib import String as S, Int as I, Byte as B, Long as L, Double as F, List, Compound as C
def tagged(name):
    u=uuid.uuid5(uuid.NAMESPACE_DNS,'snowroot.r3.'+name)
    return n.IntArray(np.frombuffer(u.bytes,dtype='>i4'))
def poslong(x,y,z):
    k=((x&0x3ffffff)<<38)|((z&0x3ffffff)<<12)|(y&0xfff)
    return L(k-2**64 if k>=2**63 else k)
def actor(a):
    x,y,z=a['at'];x+=X;y+=Y;z+=Z
    kind=a['mob']
    ent=C(id=S(kind if ':' in kind else 'rimewild:'+kind),Pos=List[F]([x,y,z]),Motion=List[F]([0,0,0]),
        Rotation=List[n.Float]([a['yaw'],0]),PersistenceRequired=B(1),OnGround=B(1),Air=n.Short(300),Fire=n.Short(-1),
        Tags=List[S](['whiteforest',a['label']]),UUID=tagged(a['label']),Invulnerable=B(0),
        RWHX=F(x),RWHY=F(y),RWHZ=F(z),RWFirst=B(1))
    if kind=='hushbell':ent['NoGravity']=B(1)
    if a.get('guide'):
        i,j,k=map(math.floor,a['guide'])
        ent['RWGuide']=poslong(i+X,j+Y,k+Z)
    if kind.endswith(':frost_witch'):
        ent.update(WitchHomeX=F(x),WitchHomeY=F(y),WitchHomeZ=F(z))
    return ent
def cache_box(a):
    x,y,z=a['at']
    return C(x=I(x+X),y=I(y+Y),z=I(z+Z),id=S('minecraft:barrel'),Items=List[C]([n.parse_nbt(q)for q in a['items']]))
def assemble(base,survey,cache,out):
    base=Path(base);out=Path(out);survey=Path(survey);cache=Path(cache)
    assert not out.exists() and base.name=='Frost1211' and survey.name=='Frost1211'
    assert not (base/'session.lock').exists() and not (base/'playerdata').exists()
    assert (survey/'fjord.campaign').is_file()
    g=Sculpt(cache);g.run()
    out.mkdir(parents=True)
    # Patches to previous campaign sites are still performed by the unmodified installer.
    # This file contains only the new relocations and preserves order, tier and chunk.
    lines=(base/'frost-outer-lucky.tsv').read_text('utf8').splitlines()
    pin={(int(x),int(y),int(z)):slot for slot,x,y,z in (line.split('\t')for line in lines)}
    moved=[]
    for row in g.lucky:
        idx=pin[tuple(row[:3])]
        assert row[0]//16==row[3]//16 and row[2]//16==row[5]//16
        moved.append('\t'.join(map(str,[idx,*row])))
    (cache/'luck.tsv').write_text('\n'.join(moved)+'\n','ascii')
    reg=Regions(base/'region');src=Regions(survey/'region')
    entities=Regions(base/'entities')
    bins=defaultdict(list)
    for a in g.design['chests']:
        e=cache_box(a);bins[int(e['x'])//16,int(e['z'])//16].append(e)
    party=defaultdict(list)
    for a in g.design['actors']:
        t=actor(a);x,y,z=map(float,t['Pos'])
        party[math.floor(x/16),math.floor(z/16)].append(t)
    for (cx,cz),team in sorted(party.items()):
        cur=entities.get(cx,cz)
        if cur is None:cur=n.File({'DataVersion':I(3955),'Position':n.IntArray([cx,cz]),'Entities':List[C]()})
        assert len(cur['Entities'])==0
        cur['Entities'].extend(team)
        entities.patch(cx,cz,cur)
    entities.save(out/'entities')
    altered=(g.blocks!=g.natural).any(0)
    chunk_mask=altered.reshape(COUNT,16,COUNT,16).any((1,3))
    # One generated, clean neighbour around the cut. Invalidate skylight at the seam.
    chunks=nd.maximum_filter(chunk_mask,3)
    assert not any([chunks[0].any(),chunks[-1].any(),chunks[:,0].any(),chunks[:,-1].any()])
    dropped=Counter();kept=Counter();items=0
    for r,j in np.argwhere(chunks):
        r,j=int(r),int(j)
        cx,cz=X0//16+j,Z0//16+r;sl=np.s_[:,16*r:16*(r+1),16*j:16*(j+1)]
        c=src.get(cx,cz)
        before,after=g.natural[sl],g.blocks[sl]
        g.palette.write(c,after,before)
        def changed(b):
            x,y,z=(int(b[k]) for k in 'xyz')
            return before[y+64,z&15,x&15]!=after[y+64,z&15,x&15]
        for kind in ('block_entities','block_ticks','fluid_ticks'):
            if kind not in c:continue
            for b in list(c[kind]):
                if changed(b):
                    if kind=='block_entities':dropped[str(b['id'])]+=1
                    c[kind].remove(b)
                elif kind=='block_entities':kept[str(b['id'])]+=1
        if (cx,cz) in bins:c['block_entities']=List[C](c['block_entities'])
        for b in bins.get((cx,cz),()):
            assert after[int(b['y'])+64,int(b['z'])&15,int(b['x'])&15]==g.b('barrel[facing=up,open=false]')
            c['block_entities'].append(b)
            items+=1
        reg.patch(cx,cz,c)
    assert items==9 and sum(map(len,party.values()))==96
    assert not any(dropped[name] for name in ('minecraft:bed','minecraft:furnace','minecraft:campfire'))
    reg.save(out/'region')
    report=dict(count=int(chunks.sum()),sites=moved,
                regions={f.name:len(v) for key,v in reg.changes.items() for f in [out/'region'/file_name(*key)]},
                actorChunks=len(party),saved=kept,displaced=dropped,
                alteredBlocks=int(np.count_nonzero(g.natural!=g.blocks)))
    (cache/'assembly.json').write_text(json.dumps(report,indent=2),'utf8')
    (out/'white-forest.campaign').write_text('white-forest-v1\n','ascii')
    print({k:v for k,v in report.items()if k!='sites'})
if __name__=='__main__':assemble(*sys.argv[1:])
