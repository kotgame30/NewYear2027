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
        default=takes['hunt']['frames'][0][b.key]
        b.org=tuple(default[:3]);b.rot=tuple(default[3:6]);b.default_scale=default[6:9]
    # Let the tiny beads of frost catch light even under the ice in R13.
    lit={f.mat:f.mat.glow for b in r.bones for f in b.faces if f.mat.mode in ('glass','snow')}
    for dye in lit:dye.glow=255
    model,texture=r.bake()
    for dye,glow in lit.items():dye.glow=glow
    for name in LOOPS:
        f=takes[name]['frames']
        assert f[0]==f[-1],name
    for p,data in [('textures/entity/whaler.png',texture),('rig/whaler.bin',model),('animations/whaler.json',json.dumps(takes,separators=(',',':')).encode('ascii'))]:
        dest=out/p
        dest.parent.mkdir(parents=True,exist_ok=True)
        dest.write_bytes(data)
    print('poses',sum(len(t['frames']) for t in takes.values()))
if __name__=='__main__':build()
