"""Identify the approved art set. No source artwork is packaged or modified."""
from pathlib import Path
import hashlib, struct, json, sys

def sheet(documents):
    cards={}
    for area,count in [("Decor-",13),("Mobs-",5),("",5)]:
        path=documents/('FrostWar-Glazier-'+area+'Codex-20261222')/'inputs'
        files=sorted(path.glob('*.png'))
        assert len(files)==count,path
        for f in files:
            buffer=f.read_bytes()
            assert buffer[:8]==b'\x89PNG\r\n\x1a\n'
            cards[f.relative_to(documents).as_posix()]=dict(size=struct.unpack('>II',buffer[16:24]),sha256=hashlib.sha256(buffer).hexdigest())
    return json.dumps(cards,indent=2,ensure_ascii=False)+'\n'

if __name__=="__main__":
    docs=Path(sys.argv[1]) if len(sys.argv)>1 else Path.home()/'Documents'
    lock=Path(__file__).parents[1]/'references.json'
    data=sheet(docs)
    if '--create' in sys.argv and not lock.exists():
        lock.write_text(data,'utf8')
    assert lock.read_text('utf8')==data,'Different image set'
    print('PASS 23 approved D03 sheets')
