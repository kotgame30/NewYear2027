from pathlib import Path
import json
from sculpt import make, LIT
from motion import clips, LOOPS
here=Path(__file__).parent
import sys
out=Path(sys.argv[1])
def build():
    r=make()

    takes=clips(r)
    for b in r.bones:
        default=takes['lurk']['frames'][0][b.key]
        b.org=tuple(default[:3]);b.rot=tuple(default[3:6]);b.default_scale=default[6:9]
    # The crystall markings in the atlas supply their own light at night.
    lit={f.mat:f.mat.glow for b in r.bones for f in b.faces if f.mat.mode in LIT}
    for dye in lit:dye.glow=255
    model,texture=r.bake()
    for dye,glow in lit.items():dye.glow=glow
    for name in LOOPS:
        f=takes[name]['frames']
        assert f[0]==f[-1],name
    for p,data in [('textures/entity/crystal.png',texture),('rig/crystal.bin',model),('animations/crystal.json',json.dumps(takes,separators=(',',':')).encode('ascii'))]:
        dest=out/p
        dest.parent.mkdir(parents=True,exist_ok=True)
        dest.write_bytes(data)
    print('poses',sum(len(t['frames']) for t in takes.values()))
if __name__=='__main__':build()
