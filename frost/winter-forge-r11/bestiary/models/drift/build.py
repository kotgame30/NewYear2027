from pathlib import Path
import json
from sculpt import make
from motion import clips, LOOPS
here=Path(__file__).parent
import sys
out=Path(sys.argv[1])
def build():
    r=make()

    takes=clips(r)
    for b in r.bones:
        default=takes['bounce']['frames'][0][b.key]
        b.org=tuple(default[:3]);b.rot=tuple(default[3:6]);b.default_scale=default[6:9]
    # R13 uses full-bright normals only at 255. Preserve the painted contact
    # shadows on the snow instead of letting the low sun turn it grey.
    baked={f.mat:f.mat.glow for b in r.bones for f in b.faces if f.mat.mode in ('snow','ice','bud')}
    for dye in baked:dye.glow=255
    model,texture=r.bake()
    for dye,val in baked.items():dye.glow=val
    for name in LOOPS:
        f=takes[name]['frames']
        assert f[0]==f[-1],name
    for p,data in [('textures/entity/drift.png',texture),('rig/drift.bin',model),('animations/drift.json',json.dumps(takes,separators=(',',':')).encode('ascii'))]:
        dest=out/p
        dest.parent.mkdir(parents=True,exist_ok=True)
        dest.write_bytes(data)
    print('poses',sum(len(t['frames']) for t in takes.values()))
if __name__=='__main__':build()
