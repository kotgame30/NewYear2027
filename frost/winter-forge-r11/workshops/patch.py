"""Produce a guarded Anvil delta for the matching Frost1211 map. Never edit a region in place."""
from hearth import *
import hashlib,zipfile,shutil
def digest(b):return hashlib.sha256(b).hexdigest()
def pack(ids,bit):
    a=ids.ravel().astype('uint64')
    assert a.max()<(1<<bit)
    w=64//bit
    a=np.pad(a,(0,(-len(a))%w)).reshape((-1,w))
    a=(a<<np.arange(0,w*bit,bit,dtype='uint64')).sum(1)
    return n.LongArray(a.view('int64'))
def point(x,y,z):
    return {'x':n.Int(x),'y':n.Int(y),'z':n.Int(z)}
def rotate(b,r):
    block,props=b
    def apply(t):
        if t in dirs:return dirs[(dirs.index(t)+r)%4]
        if t in ('x','z')and r%2==1:return 'x'if t=='z'else 'z'
        return t
    return state(block,**{apply(k):apply(v)for k,v in props})
def art(b):
    block,props=b
    d=n.Compound(Name=n.String('minecraft:'+block))
    if props:d['Properties']=n.Compound({k:n.String(v)for k,v in props})
    return d
def cache(h,spot):
    contents=[n.Compound(id=n.String('minecraft:'+name),count=n.Int(count),Slot=n.Byte(slot)) for slot,name,count in h.caches[spot]]
    return n.Compound(id=n.String('minecraft:chest'),**point(*xyz(h.site,*spot)),Items=n.List[n.Compound](contents),
         CustomName=n.String(json.dumps({'text':h.title,'italic':False,'color':'gold'},ensure_ascii=False)))
def asraw(d):
    buf=io.BytesIO()
    d.write(buf);return buf.getvalue()
def apply(raw,h):
    d=n.File.parse(io.BytesIO(raw))
    assert asraw(d)==raw and d['Status']=='minecraft:initialize_light' and not d.get('isLightOn')
    assert not d['block_entities'] and not d['InhabitedTime'] and not d['entities'] and not d['structures']['starts']
    assert d['DataVersion']==3955
    YY=h.site[1];r=h.site[3];palette=blocks(d)
    states={};added={};be=[];locations=[];written=set()
    for spot,b in h.map.items():
        X,Y,Z=xyz(h.site,*spot)
        assert X//16==d['xPos'] and Z//16==d['zPos']
        key=Y//16;tag=palette[key]
        if key not in states:
            states[key]=layers(tag)
            added[key]={}
        data=states[key]
        oldid=data[Y%16,Z%16,X%16]
        old=name(tag['palette'][int(oldid)])
        if old.endswith('_ore') and Y<YY:continue
        assert old in CLEAR or old in GROUND,(X,Y,Z,old)
        if old=='air'and b[0]=='air':continue
        real=rotate(b,r)
        if real not in added[key]:
            s=art(real)
            if s not in tag['palette']:tag['palette'].append(s)
            added[key][real]=tag['palette'].index(s)
        data[Y%16,Z%16,X%16]=added[key][real]
        written.add((X,Y,Z))
        if b[0]=='chest':
            be.append(cache(h,spot))
            locations.append([X,Y,Z])
        elif b[0].endswith('_wall_banner'):
            design={'herbs':('rhombus','magenta'),'forge':('triangle_bottom','orange'),'hunt':('cross','lime'),'rifle':('circle','light_blue')}
            symbol,color=design[h.t]
            patterns=n.List[n.Compound]([n.Compound(pattern=n.String('minecraft:'+pattern),color=n.String(shade))
                for pattern,shade in [(symbol,color),('border','black'),('triangles_bottom','light_gray')]])
            be.append(n.Compound(id=n.String('minecraft:banner'),**point(X,Y,Z),patterns=patterns))
        elif b[0]=='birch_wall_sign':
            from wear import notes
            def msg(rows):return n.Compound(messages=n.List[n.String]([n.String(json.dumps({'text':row},ensure_ascii=False))for row in rows]),
                color=n.String('black'),has_glowing_text=n.Byte(0))
            be.append(n.Compound(id=n.String('minecraft:sign'),**point(X,Y,Z),front_text=msg(notes[h.id]),
                                back_text=msg(['']*4),is_waxed=n.Byte(1)))
        elif b[0]in ('furnace','blast_furnace','smoker','brewing_stand'):
            be.append(n.Compound(id=n.String('minecraft:'+b[0]),**point(X,Y,Z),Items=n.List[n.Compound]()))
    for y,arr in states.items():
        tag=palette[y]
        tag['data']=pack(arr,max(4,(len(tag['palette'])-1).bit_length()))
        assert np.array_equal(arr,layers(tag))
    d['block_entities']=n.List[n.Compound](be)
    # Vanilla primes missing runtime maps from the finished block states on load.
    # Preserve the WG maps (pre-features terrain) for neighbouring worldgen.
    for k in list(d['Heightmaps']):
        if not k.endswith('_WG'):del d['Heightmaps'][k]
    for k in ('block_ticks','fluid_ticks'):
        for j in reversed(range(len(d[k]))):
            t=d[k][j]
            if tuple(int(t[a]) for a in 'xyz')in written:del d[k][j]
    result=asraw(d)
    assert asraw(n.File.parse(io.BytesIO(result)))==result
    return result,locations,len(written)
def archive(target):
    assert not target.exists()
    verify(work/'original/Demo_World')
    meta=[]
    with zipfile.ZipFile(target,'x')as z:
        for i,s in enumerate(sites):
            x,y,t,r,trade,v,title=s;cx=x//16;cz=t//16;f=region(cx,cz)
            before=(work/'original/Demo_World/region'/f).read_bytes()
            raw=zlib.decompress(payload(before,cx,cz))
            h=Hut(i)
            after,stores,count=apply(raw,h)
            meta.append(dict(id=i+1,name=title,kind=trade,variant=v,center=[x,y,t],facing=dirs[r],region=f,
                             arrival=list(xyz(s,0,1,h.d+1)),chests=stores,changed=count,old=digest(raw),new=digest(after)))
            z.writestr(str(i+1)+'.z',zlib.compress(after,9))
        z.writestr('places.json',json.dumps(meta,indent=2,ensure_ascii=False).encode())
    return meta
def transfer(source,dest,package):
    from apply import replace
    assert not dest.exists() and dest.resolve().is_relative_to(Path(os.environ['TEMP']).resolve()/'WinterHearth30')
    shutil.copytree(source,dest,ignore=shutil.ignore_patterns('session.lock'))
    with zipfile.ZipFile(package)as z:
        for a in json.loads(z.read('places.json')):
            f=dest/'region'/a['region']
            x,y,t=a['center']
            b=f.read_bytes();data=z.read(str(a['id'])+'.z')
            assert digest(zlib.decompress(payload(b,x//16,t//16)))==a['old']
            assert digest(zlib.decompress(data))==a['new']
            f.write_bytes(replace(b,x//16%32+32*(t//16%32),data))
    print('staged',dest)
if __name__=='__main__':
    job=sys.argv[1]
    assert re.fullmatch('[A-Za-z0-9]+',job)
    package=work/(job+'.zip')
    meta=archive(package)
    print(sum(a['changed']for a in meta),sum(len(a['chests'])for a in meta),digest(package.read_bytes()))
    transfer(work/'original/Demo_World',Path(os.environ['TEMP'])/'WinterHearth30'/job,package)
