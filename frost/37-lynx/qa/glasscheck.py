"""Verify the glass request against the owner's pristine W11 archives."""
from common import *
import io,struct,csv
import numpy as np

def patrol(data):
    b=io.BytesIO(data)
    def i():return struct.unpack('>i',b.read(4))[0]
    def s():return b.read(struct.unpack('>H',b.read(2))[0]).decode('ascii')
    names=[s()for _ in range(i())];id=names.index('Lantern')
    lit=i()
    mesh=np.frombuffer(b.read(i()*44),dtype='>f4').reshape(-1,11)
    ix=np.frombuffer(b.read(i()*4),dtype='>i4')
    face=ix[mesh[ix,8]==id]
    assert len(face)==624 and len(face)%4==0
    # Match the indexed draw stream including normals, UVs and lighting bits.
    return mesh[face].tobytes()+(face>=lit).tobytes()

def boss(data):
    bones=json.loads(data)['minecraft:geometry'][0]['bones']
    by={b['name']:b for b in bones}
    return json.dumps([by[k]for k in ('lantern','flame')],sort_keys=True).encode()

def fixture_set(patch):
    """Fingerprint all new lamp assemblies, separate from W11's resources.
    Use the 132 original pole/lantern quads where the trailing cloth was
    later made an independent, animated object. Include every pose, all
    atlas UVs, emission flags, attachment transforms and camera-side wicks.
    """
    base='assets/fwnorth/'
    wicks=patch.read(base+'wicks.csv')
    keys={r[0]for r in csv.reader(wicks.decode('ascii').splitlines())if r[0].startswith('dl_')}
    data=io.BytesIO(patch.read(base+'distant.bin'))
    def n():return struct.unpack('>i',data.read(4))[0]
    def string():return data.read(struct.unpack('>H',data.read(2))[0]).decode('ascii')
    assert n()==0x4e544831
    values={}
    for _ in range(n()):
        key=string()
        length=n()
        parts=[(string(),data.read(n()*96))for _ in range(length)]
        rest=data.read(48*length)
        clips=[(string(),data.read(n()*48*length))for _ in range(n())]
        data.read(24)
        if key not in keys:continue
        if key=='dl_windsafe':
            assert len(parts)==1 and parts[0][0]=='base' and len(parts[0][1])>=132*96
            parts=[('base',parts[0][1][:132*96])]
        h=hashlib.sha256(rest)
        for part,raw in parts+clips:
            h.update(part.encode());h.update(raw)
        values[key]=h.hexdigest()
    assert not data.read(1) and set(values)==keys and len(keys)==17
    layout=list(csv.reader(patch.read(base+'distant.csv').decode('ascii').splitlines()))
    # Control, model, XYZ, rotation, scale and alternates. The piece of
    # cloth that shared the same pole has a separate clip in the new mesh.
    roots=[r[:8]+r[9:]for r in layout if r[1] in keys or r[7] in keys]
    for f in ('wicks.csv','textures/amber.png','textures/distant.png'):
        values[f]=hashlib.sha256(patch.read(base+f)).hexdigest()
    return hashlib.sha256(json.dumps([values,roots],sort_keys=True).encode()).hexdigest()

def check(stage,report=None):
    results={}
    def compare(key,left,right):
        assert len(left)>0 and left==right,key
        results[key]=hashlib.sha256(left).hexdigest()
    for mod,files in [('FrostNorth',['fwnorth/north.bin','fwnorth/textures/north.png']),
                      ('FrostLynxLab',['frostlynxlab/textures/entity/watchman.png']),
                      ('FrostLynx',['frostlynx/textures/entity/lynx_lamplighter.png'])]:
        with zipfile.ZipFile(BASE/'mods'/(mod+'.jar'))as ref,zipfile.ZipFile(stage/(mod+'.jar'))as patch:
            for path in files:
                compare(path,ref.read('assets/'+path),patch.read('assets/'+path))
            if mod=='FrostLynxLab':
                key='assets/frostlynxlab/watchman'
                src=patrol(ref.read(key+'.bin'))
                for k in ('','_chief'):
                    compare('watchman'+k,src,patrol(patch.read(key+k+'.bin')))
            elif mod=='FrostLynx':
                key='assets/frostlynx/geo/entity/lynx_lamplighter.geo.json'
                compare('lamplighter',boss(ref.read(key)),boss(patch.read(key)))
            elif mod=='FrostNorth':
                # Measured directly in the last revision before moving cloth.
                h=fixture_set(patch)
                assert h=='56d9ee0639d6757a3fd8aa554c0ad632a2878e2621326793557f7084ae5a7653'
                results['revision_38_light_assemblies']=h
                rows=list(csv.reader(patch.read('assets/fwnorth/wicks.csv').decode('ascii').splitlines()))
                assert all(len(r)==9 and r[8] in ('warm','ice','watch')and .13<float(r[5])<1.01 and .13<float(r[7])<1.1 for r in rows)
                assert {r[0]for r in rows}>={'keep_lamp_on','post_lamp_lit','pendant_lit','dl_car'}
                assert not any('off' in r[0] for r in rows)
                assert not any(k.startswith('assets/minecraft/')for k in patch.namelist())
                assert sum(r[8]=='watch'for r in rows)==1
                elongated={r[0]for r in rows if abs(float(r[7])-float(r[5]))>.002}
                assert elongated=={'masonry6','shore_frame'},elongated
    if report:report.write_text(json.dumps(results,indent=2,sort_keys=True)+'\n','ascii')
    print('PASS: W11 meshes, atlas, both guard lanterns and the lamplighter,',len(rows),'light anchors')
def original_blocks():
    def lamps(folder):
        cells={}
        with np.load(RUN/folder/'blocks.npz')as survey:
            blocks=survey['a']
            for i,label in enumerate(survey['p']):
                if not str(label).startswith('lantern['):continue
                for y,z,x in np.stack(np.where(blocks==i),axis=-1):
                    cells[(int(x)+3744,int(y)+32,int(z)-320)]=str(label)
        return cells
    # Match the protected region in Trace and the loaded sections in FrostGlass.
    # A vanilla sea_lantern is a solid cube and is not one of these fixtures.
    def local(q):return 3786<=q[0]<4179 and -301<=q[2]<-15
    before=lamps('before');after=lamps('after')
    assert set(before.items())<=set(after.items())
    span={p:s for p,s in before.items()if local(p)}
    extra={p:s for p,s in after.items()if p not in before}
    assert len(span)==638 and len(before)==649
    assert len(extra)==17 and all(map(local,extra))
    assert all(64<=p[1]<176 for p in after if local(p))
    def rows(data):return [[*p,label]for p,label in sorted(data.items())]
    steady=rows(span)
    h=lambda v:hashlib.sha256(json.dumps(v,sort_keys=True,separators=(',',':')).encode()).hexdigest()
    assert h(steady)==h(rows({p:after[p]for p in span}))
    report=dict(count=len(steady),outside=len(before)-len(span),retained_sha256=h(steady),retained=steady,added=rows(extra))
    (RUN/'lanterns.json').write_text(json.dumps(report,separators=(',',':'))+'\n','ascii')
    print('PASS unchanged',len(steady),'original fixtures in pass,',len(before)-len(span),'outside. Extra fixtures',len(extra))
if __name__=='__main__':
    check(RUN/'stage',RUN/'glass.json')
    original_blocks()
