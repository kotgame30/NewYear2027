"""Read the installed Java 1.21.1 map back, without changing either world.
Run on the unplayed copy just prepared by Start-DeepWinter.ps1 -PrepareOnly.
"""
from pathlib import Path
from collections import Counter
import math, io, struct, uuid, hashlib, json, zipfile, gzip, sys
import numpy as np
from anvil import Regions,Palette,label,n,decode
from package import NAME,UPSTREAM,SERVER,GUEST,JARS,DIGEST,sha,WORLD,ADD,D
from relief import SITE,X,Y,Z,X0,Z0,COUNT,WINDOW,trail

def require(test,why):
    if not test:raise AssertionError(why)
def digest(data):
    return hashlib.sha256(data).hexdigest()
def changes(source,result,prefix):
    with zipfile.ZipFile(source)as a,zipfile.ZipFile(result)as b:
        ka=set(k for k in a.namelist()if not k.endswith('/'))
        kb=set(k for k in b.namelist()if not k.endswith('/'))
        require(ka<=kb and not b.testzip() and len(kb)==len(b.namelist()),'ZIP or loss: '+prefix)
        changed=set(kb-ka)
        for k in ka:
            x=a.getinfo(k);y=b.getinfo(k)
            if (x.CRC,x.file_size)!=(y.CRC,y.file_size):changed.add(k)
        return changed
def check_pack(parent,out,clean):
    a=out/(NAME+GUEST);b=out/(NAME+SERVER)
    for k in [GUEST,SERVER]:require(sha(parent/(UPSTREAM+k))==DIGEST[k],k)
    for s in (out/'SHA256SUMS.txt').read_text('ascii').splitlines():
        h,f=s.split('  ')
        require(sha(out/f)==h,f)
    require(changes(parent/(UPSTREAM+GUEST),a,'client')=={'modrinth.index.json',*['overrides/mods/'+k for k in JARS]},'extra client artifacts')
    ch=changes(parent/(UPSTREAM+SERVER),b,'server')
    require(ch==set([*JARS,WORLD,'white-forest-map.tsv','WhiteForestImport.java','Start-DeepWinter.cmd','Start-DeepWinter.ps1','server.ps1','README.md','world.sha256','SHA256SUMS.txt','lucky-moved.tsv']),'extra server artifacts: '+repr(ch))
    with zipfile.ZipFile(a)as client,zipfile.ZipFile(b) as server,zipfile.ZipFile(parent/(UPSTREAM+GUEST))as old:
        for index in ('files','dependencies'):
            require(json.loads(old.read('modrinth.index.json'))[index]==json.loads(client.read('modrinth.index.json'))[index],index)
        for f in server.namelist():
            require((clean/f).is_file() and sha(clean/f)==digest(server.read(f)),'installer changed: '+f)
        require(digest(server.read('white-forest-map.tsv')).encode() in server.read('WhiteForestImport.java'),'migration manifest')
        pins={}
        for line in server.read('SHA256SUMS.txt').decode('ascii').splitlines():
            h,k=line.split('  ')
            require(k not in pins,k)
            pins[k]=h
        require(set(pins)==set(k for k in server.namelist() if k.endswith('.jar')),'server manifest')
        png=sounds=gz=0
        for k,h in pins.items():
            src=client.read('overrides/mods/'+k)
            require(digest(src)==h==sha(clean/k)==sha(clean/'runtime-white-forest/mods'/k),k)
            if k not in JARS:continue
            with zipfile.ZipFile(io.BytesIO(src))as z:
                require(z.testzip()is None,k)
                require(not any('forestproof' in t.lower()or 'surveyterrain'in t.lower()or 'witchbattleqa'in t.lower() for t in z.namelist()),k+' QA')
                for t in z.namelist():
                    if t.endswith('.json'):json.loads(z.read(t))
                    if t.endswith('.png'):
                        require(z.read(t).startswith(b'\x89PNG\r\n\x1a\n'),t);png+=1
                    if t.endswith('.ogg'):
                        require(z.read(t).startswith(b'OggS'),t);sounds+=1
                    if t.endswith('.gz'):
                        require(bool(gzip.decompress(z.read(t))),t);gz+=1
                if k=='FrostWitch.jar':
                    from build import check_combat
                    check_combat({q:z.read(q) for q in z.namelist() if q.startswith('data/')})
                if k=='Snowroot.jar':
                    marked=set(q for q in z.namelist() if q.startswith('data/snowroot/advancement/'))
                    marks=json.loads((D/'design/marks.json').read_text('utf8'))
                    require(marked=={'data/snowroot/advancement/forest/'+m['id']+'.json'for m in marks},'marks')
                    for m in marks:
                        v=json.loads(z.read('data/snowroot/advancement/forest/'+m['id']+'.json'))
                        require(v['display']['announce_to_chat']==False and v['display']['title']['text']==m['title'],m['id'])
        raw=old.read('overrides/mods/FrostNorthernAtlas.jar')
        with zipfile.ZipFile(io.BytesIO(raw))as v,zipfile.ZipFile(clean/'FrostNorthernAtlas.jar')as updated:
            common=[k for k in v.namelist()if k!='frostwar-skills.mixins.json' and not k.endswith('/')and not k.startswith('northatlas/AtlasScreen')]
            for k in common:require(v.read(k)==updated.read(k),'unrelated atlas change: '+k)
        return dict(pairedJars=len(pins),unchangedJars=len(pins)-len(JARS),externalLocks=len(json.loads(client.read('modrinth.index.json'))['files']),
          oldAtlasFiles=len(common),marks=len(marked),png=png,ogg=sounds,gzip=gz,sha256={p.name:sha(p)for p in (a,b)})
def world_check(template,clean):
    root=clean/'runtime-white-forest/Frost1211'
    diff=changes(template/WORLD,clean/WORLD,'campaign')
    require(diff=={'Frost1211/white-forest.campaign',*['Frost1211/region/r.%s.%s.mca'%(a,b)for a in (-1,0)for b in (0,1)],*['Frost1211/entities/r.%s.1.mca'%a for a in (-1,0)]}, 'unexpected regions '+str(diff))
    require((clean/'world.sha256').read_text().strip()==sha(clean/WORLD),'map hash')
    require(sha(root/'region/r.4.-6.mca')==sha(template/'r.4.-6.mca'),'Glazier installation')
    require((root/'white-forest.campaign').read_text().strip()=='white-forest-v1','installer marker')
    level=n.load(root/'level.dat')['Data']
    require([int(level['Spawn'+k])for k in 'XYZ']==SITE['spawn'],'unexpected spawn')
    require(int(level['WorldGenSettings']['seed'])==20270101 and int(level['DataVersion'])==3955,'seed/version')
    with zipfile.ZipFile(template/WORLD)as old:
        require(digest(old.read('Frost1211/level.dat'))==sha(root/'level.dat'),'campaign data changed')
        before=old.read('Frost1211/frost-outer-lucky.tsv').decode('utf8').splitlines()
        for row in (clean/'lucky-moved.tsv').read_text('ascii').splitlines():
            k,x,y,z,nx,ny,nz=row.split('\t')
            require(int(x)//16==int(nx)//16 and int(z)//16==int(nz)//16,'lucky site chunk: '+k)
            idx=before.index('\t'.join([k,x,y,z]))
            before[idx]='\t'.join([k,nx,ny,nz])
        require((root/'frost-outer-lucky.tsv').read_text('utf8').splitlines()==before and len(before)==2727,'lucky ledger')
        require(digest(old.read('Frost1211/lucky-sites.tsv'))==sha(root/'lucky-sites.tsv'),'inner sites')
    return root,diff

def read_back(base,root,diff,clean):
    """Compare every record in the six touched regions. Unrelated records remain byte identical."""
    new={'region':Regions(root/'region'),'entities':Regions(root/'entities')}
    old={'region':Regions(base/'region'),'entities':Regions(base/'entities')}
    meta=json.loads((D/'design/design.json').read_text('utf8'))
    pal=Palette()
    changed=Counter();identical=0
    actors={};boxes={};chunks={}
    for s in sorted(diff):
        if not s.endswith('.mca'):continue
        _,kind,f=s.split('/')
        _,rx,rz,_=f.split('.')
        for q in range(1024):
            x=int(rx)*32+(q%32);z=int(rz)*32+(q//32)
            data=new[kind].raw(x,z)
            if data==old[kind].raw(x,z):
                if data:identical+=1
                continue
            require(data and X0//16<=x<X0//16+COUNT and Z0//16<=z<Z0//16+COUNT,(x,z,'unrelated record'))
            c=decode(data);changed[kind]+=1
            if kind=='entities':
                for ent in c['Entities']:
                    name=next(k for k in ent['Tags'] if k!='whiteforest')
                    vec=list(map(float,ent['Pos']))
                    require((int(vec[0]//16),int(vec[2]//16))==(x,z),'entity moved')
                    require(name not in actors and 'whiteforest' in ent['Tags'] and ent['PersistenceRequired']==1,name)
                    actors[str(name)]=(ent,vec)
            else:
                require((int(c['xPos']),int(c['zPos']))==(x,z),'invalid chunk')
                mat=pal.read(c);chunks[x,z]=mat
                for box in c['block_entities']:
                    pos=tuple(int(box[k])for k in 'xyz')
                    i,j,k=pos
                    if str(box['id'])=='minecraft:barrel' and (i-X,j-Y,k-Z) in [tuple(a['at'])for a in meta['chests']]:
                        require(pos not in boxes and label(pal.states[mat[j+64,k%16,i%16]])=='barrel[facing=up,open=false]',str(pos))
                        boxes[pos]=[it.snbt() for it in box['Items']]
    def block(x,y,z):
        return label(pal.states[chunks[x//16,z//16][y+64,z&15,x&15]])
    def cell(x,y,z):
        return block(x+X,-62 if y==-62 else y+Y,z+Z)
    require(len(actors)==len(meta['actors'])==96,'actor count')
    require(len(boxes)==len(meta['chests'])==9,'chest count')
    with zipfile.ZipFile(clean/'Snowroot.jar')as f:
        files='data/snowroot/'
        bounds=np.frombuffer(f.read(files+'bounds.bin'),dtype='>i2').reshape((544,560,2))
        motion=io.BytesIO(f.read(files+'shape.bin'))
        spots=f.read(files+'locations.txt').decode().splitlines()
        keys=f.read(files+'keys.txt').decode().splitlines()
        floors=np.frombuffer(f.read(files+'floors.bin'),dtype='>i2',offset=4).reshape(-1,3)
        scene=f.read(files+'scene.txt').decode().splitlines()
        models=struct.unpack('>i',f.read(files+'models.bin')[:4])[0]
    require(len(scene)==701 and models==137 and len(spots)==25 and len(keys)==25,'forest resource manifest')
    def cover(x,y,z):
        lo,hi=bounds[288+math.floor(z),256+math.floor(x)]
        return lo<=y+Y<=hi and block((math.floor(x)+X)&~15,-64,(math.floor(z)+Z)&~15)=='#sentinel'
    for a in meta['actors']:
        t=a['label'];entity,position=actors[t];x,y,z=a['at']
        ident=uuid.UUID(bytes=bytes(np.array(entity['UUID'],dtype='>i4')))
        require(ident==uuid.uuid5(uuid.NAMESPACE_DNS,'snowroot.r3.'+t) and entity['id'].split(':')[-1]==a['mob'].split(':')[-1],t)
        require(position==[x+X,y+Y,z+Z],t)
        require(cover(x,y,z) or (a['room']==1 and a['mob']=='snowhare'),('unmarked',t))
        if a['guide']:
            gx,gy,gz=map(math.floor,a['guide'])
            packed=(((gx+X)&0x3ffffff)<<38)|(((gz+Z)&0x3ffffff)<<12)|((gy+Y)&4095)
            require((int(entity['RWGuide'])&((1<<64)-1))==packed,('guide',t))
    for a in meta['chests']:
        x,y,z=a['at']
        require(boxes[x+X,y+Y,z+Z]==a['items'] and cover(x,y,z),('chest',a['at']))
    for row in keys:
        k,x,y,z,*_=row.split('|')
        require(cell(int(x),int(y),int(z))=='#pulse[beat=0]',k)
        require(cover(*map(float,_[:3])),('uncovered switch',k))
    for row in spots:
        k,x,y,z,*_=row.split('|')
        require(cover(float(x),float(y),float(z)),('respawn',k))
    # Every custom collision record, stationary and moving, must be anchored in a real block.
    def take(form):
        return struct.unpack('>'+form,motion.read(struct.calcsize('>'+form)))
    N,=take('i')
    anchored=0;embedded=0
    with np.load(D/'design/sanctuary.npz')as archive:core=archive['core']
    for _ in range(N):
        x,y,z=take('iii')
        u,m=(motion.read(take('H')[0])for j in range(2))
        expected=meta['labels'][core[y+36,z+288,x+256]]
        actual=cell(x,y,z)
        require(expected==actual,('altered collision cell',x,y,z,expected,actual))
        if expected=='#mount[beat=0]':anchored+=1
        else:
            # The survey contains the bases embedded in existing solid supports as well.
            # Do not replace these floors / wall blocks with hollow mount blocks.
            require(not m and expected.startswith(('#half','#slate','#lip','#cross','#stone','#organ','#rift','#rime','#root')),
                    ('unexpected fixed support',x,y,z))
            embedded+=1
        for k in range(16 if m else 1):
            motion.seek(take('i')[0]*24,1)
    require(not motion.read(1),'collision records')
    fx,fy,fz=floors.T.astype(int)
    lim=bounds[fz+288,fx+256]
    interior=(fz<=122)|(fy<8*183)
    in_bounds=((fy/8+Y)>=lim[:,0])&((fy/8+Y)<=lim[:,1])
    require(np.all(in_bounds[interior]),('out of envelope',floors[interior&~in_bounds][:5]))
    for x,z,y,dx,dz in trail():
        for i in (-1,0,1):
            a,b=x+dz*i,z-dx*i
            require(block(a,y-1,b)!='air'and block(a,y-2,b)!='air' and block(a,y,b)=='air' and block(a,y+1,b)=='air',('trail',a,y,b))
    for k in (clean/'lucky-moved.tsv').read_text('ascii').splitlines():
        v=list(map(int,k.split('\t')))
        if v[4]>=X0 and v[4]<X0+16*COUNT and v[6]>=Z0 and v[6]<Z0+16*COUNT:
            require(block(*v[4:]).startswith('luckygroundwork:'),('missing luck',k,block(*v[4:])))
    entry=SITE['entrance']
    dist={k:round(math.hypot(entry[0]-v[0],entry[2]-v[2]),1)for k,v in {'spawn':SITE['spawn'],**SITE['otherEntrances']}.items()}
    require(min(dist.values())>2900,'distance')
    return dict(distancesXZ=dist,changedChunks=dict(changed),unmodifiedRawRecords=identical,actors=len(actors),locations=len(spots),
          chests=len(boxes),switches=len(keys),physicalAnchors=anchored,structuralSupports=embedded,models=models,placements=len(scene),insideFooting=int(np.sum(in_bounds)),trailLength=len(trail())-1)
def main(upstream,distribution,setup,template,mapbase,report):
    check=check_pack(Path(upstream),Path(distribution),Path(setup))
    root,diff=world_check(Path(template),Path(setup))
    check.update(read_back(Path(mapbase),root,diff,Path(setup)))
    text=json.dumps(check,indent=2,ensure_ascii=False)
    print(text)
    Path(report).write_text(text+'\n','utf8')
if __name__=='__main__':main(*sys.argv[1:])
