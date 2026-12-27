"""Static, collision-matched upper rail. Two wound cables, post, ferrule, brass head."""
from loom import *
def write():
    root=RES/'assets/frosttheatre'
    for k in ('blockstates','models/block','textures/block'):(root/k).mkdir(parents=True,exist_ok=True)
    file='frosttheatre:block/rope_guard'
    variants={'axis=x':{'model':file},'axis=z':{'model':file,'y':90}}
    (root/'blockstates/rope_guard.json').write_text(json.dumps({'variants':variants},indent=2)+'\n',encoding='utf8',newline='\n')
    parts=[]
    def bar(x0,y0,z0,x1,y1,z1,tile):
        parts.append({'from':[x0,y0,z0],'to':[x1,y1,z1],
                      'faces':{f:{'texture':'#'+tile} for f in ('north','south','east','west','up','down')}})
    bar(0,10,7,16,12,9,'rope')
    bar(0,4.125,7.25,16,5.625,8.75,'rope')
    bar(6.7,0,6.7,9.3,12.25,9.3,'post')
    for h in (.5,3.8,9.75):bar(6.4,h,6.4,9.6,h+1.05,9.6,'gilt')
    bar(6.18,12.25,6.18,9.82,13.4,9.82,'gilt')
    bar(6.95,13.4,6.95,9.05,13.94,9.05,'stud')
    textures={'rope':file,'particle':file,'gilt':'minecraft:block/cut_copper','stud':'minecraft:block/gold_block','post':'minecraft:block/stripped_dark_oak_log'}
    (root/'models/block/rope_guard.json').write_text(json.dumps({'ambientocclusion':True,'textures':textures,'elements':parts},indent=2)+'\n',encoding='utf8',newline='\n')
    def part(tag,b):return struct.pack('>I',len(b))+tag+b+struct.pack('>I',zlib.crc32(tag+b))
    colors=[bytes.fromhex(k) for k in ['694023','975027','c28039','e19f4e','b16c37','764020']]
    raw=b''.join(b'\0'+b''.join(colors[((x+y//2)%4)+2*(y%4==0)] for x in range(16)) for y in range(16))
    png=b'\x89PNG\r\n\x1a\n'+part(b'IHDR',struct.pack('>IIBBBBB',16,16,8,2,0,0,0))+part(b'IDAT',zlib.compress(raw,9))+part(b'IEND',b'')
    (root/'textures/block/rope_guard.png').write_bytes(png)
if __name__=='__main__':write()
