from pathlib import Path
import json
from sculpt import make
from motion import clips
here=Path(__file__).parent
import sys
out=Path(sys.argv[1])
def build():
    r=make()
    model,texture=r.bake()
    takes=clips(r)
    for name in ('idle','chase','wave','lure'):
        f=takes[name]['frames']
        assert f[0]==f[-1],name
    for p,data in [('textures/entity/snowman.png',texture),('rig/snowman.bin',model),('animations/snowman.json',json.dumps(takes,separators=(',',':')).encode('ascii'))]:
        dest=out/p
        dest.parent.mkdir(parents=True,exist_ok=True)
        dest.write_bytes(data)
    print('poses',sum(len(t['frames']) for t in takes.values()))
if __name__=='__main__':build()
