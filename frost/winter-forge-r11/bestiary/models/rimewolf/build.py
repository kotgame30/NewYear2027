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
        default=takes['idle']['frames'][0][b.key]
        b.org=tuple(default[:3]);b.rot=tuple(default[3:6]);b.default_scale=default[6:9]
    model,texture=r.bake()
    for name in LOOPS:
        f=takes[name]['frames']
        assert f[0]==f[-1],name
    for p,data in [('textures/entity/rimewolf.png',texture),('rig/rimewolf.bin',model),('animations/rimewolf.json',json.dumps(takes,separators=(',',':')).encode('ascii'))]:
        dest=out/p
        dest.parent.mkdir(parents=True,exist_ok=True)
        dest.write_bytes(data)
    print('poses',sum(len(t['frames']) for t in takes.values()))
if __name__=='__main__':build()
