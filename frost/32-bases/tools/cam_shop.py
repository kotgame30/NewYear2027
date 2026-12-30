"""Born on the bell shaft. One item model, three cam bodies and moving brass links.
Run after the other model generators. No images or sprites are read."""
import json
from surfaces import resolve
from pathlib import Path
import struct
import zlib

ASSETS=Path(__file__).resolve().parents[1]/'resources/assets/frostbases'
STYLES={'standard':('234047','667575','b1b8a2','db992f'),
        'despicable':('213050','3864a0','efb520','ffdf54'),
        'phineas':('412a59','7b5184','ebdab0','30d5c6')}
def draw(name,colors):
    def chunk(t,a):
        return struct.pack('>I',len(a))+t+a+struct.pack('>I',zlib.crc32(t+a))
    pix=bytearray()
    for y in range(32):
        pix.append(0)
        for x in range(32):
            rgb=bytes.fromhex(colors[(y//8)*4+x//8])
            shade=(20 if y%8==0 else -22 if y%8==7 else 0)+(8 if x%8==0 else -10 if x%8==7 else 0)
            shade+=(((x*71+y*17)^((x+y*5)*17))%13)-6
            pix+=bytes(min(255,max(c+shade,0)) for c in rgb)
    data=b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',32,32,8,2,0,0,0))+chunk(b'IDAT',zlib.compress(pix,9))+chunk(b'IEND',b'')
    (ASSETS/f'textures/block/power/cam_{name}.png').write_bytes(data)

def cub(x,y,z,u,v,w,c):
    a,b=c%4*4,c//4*4
    uv=[a+.15,b+.15,a+3.85,b+3.85]
    return dict(**{'from':[round(t,4) for t in (x,y,z)]},to=[round(t,4) for t in (u,v,w)],
                faces={d:dict(texture='#metal',uv=uv) for d in ('up','down','north','south','east','west')})
def wheel(x,y,z,r):
    out=[]
    for a,b,w in [(-.94,-.66,.53),(-.66,-.32,.84),(-.32,.32,1),(.32,.66,.84),(.66,.94,.53)]:
        out.append(cub(x-w*r,y+a*r,z,x+w*r,y+b*r,z+r*.53,4))
    out.append(cub(x-r*.42,y-r*.42,z-r*.13,x+r*.42,y+r*.42,z+.01,5))
    out.append(cub(x-r*.15,y-r*.15,z-r*.24,x+r*.15,y+r*.15,z-.02,6))
    for i,j in [(0,1),(1,0),(0,-1),(-1,0)]:
        out.append(cub(x+r*(i*.7-.11),y+r*(j*.7-.11),z-r*.07,x+r*(i*.7+.11),y+r*(j*.7+.11),z+.04,7))
    out.append(cub(x-r*.32,y+r*.9,z+.04,x+r*.32,y+r*1.29,z+r*.48,5))
    return out

def save(path,name,parts,item=False):
    metal='frostbases:block/power/cam_'+name
    data=dict(ambientocclusion=False,textures={'particle':metal,'metal':metal},elements=resolve(parts))
    if item:
        data['gui_light']='front'
        data['display']={
            'gui':dict(rotation=[20,151,-14],translation=[0,0,0],scale=[1.11]*3),
            'ground':dict(rotation=[0,0,0],translation=[0,3,0],scale=[.43]*3),
            'fixed':dict(rotation=[0,180,0],translation=[0,0,0],scale=[.9]*3)}
        for left in ('left','right'):
            data['display']['firstperson_'+left+'hand']=dict(rotation=[-12,156,12],translation=[.5,2,.8],scale=[.54]*3)
            data['display']['thirdperson_'+left+'hand']=dict(rotation=[50,168,0],translation=[0,2,.8],scale=[.4]*3)
        from iron_service import centre_icon
        centre_icon(data['display'],data['elements'])
    (ASSETS/'models'/f'{path}.json').write_text(json.dumps(data,ensure_ascii=False,separators=(',',':'))+'\n','utf8')

def build():
    for k,style in STYLES.items():
        draw(k,[*style,'be742c','f8cc6c','263039','4c2b21','f3e8b6','c05629','972e20','406756','704636','201e23','a5c1c6','ec9c17'])
        body=[cub(10,2.4,11.31,14.55,7,14.4,0),cub(10.85,3.8,9.55,14.38,6.52,11.45,1),
              cub(10.47,2.8,10.18,14.82,3.76,11.84,2),cub(11.9,4.4,7.88,13,5.67,10,7)]
        if k=='phineas':
            body+= [cub(13.45,6.52,10,14.53,7.93,11.8,3),cub(13.25,7.9,9.85,14.73,8.27,11.93,5)]
        elif k=='despicable':
            body+=[cub(10.51,6.48,10.2,14.51,7.02,11.8,2),cub(11,7,10.3,14,7.55,11.9,3)]
        else:
            body+=[cub(13.57,5,9.61,14.94,7.22,11,0),cub(13.54,6.27,9.54,14.94,6.77,9.68,3)]
        handle=[cub(12.32,2.9,8.3,12.7,4.82,8.69,6),cub(11.43,3.14,7.64,13.68,3.58,8.57,3),
                cub(11.43,1.68,7.64,13.68,2.12,8.57,3),cub(11.43,2.12,7.64,11.88,3.14,8.57,5),
                cub(13.24,2.12,7.64,13.68,3.14,8.57,5),cub(13.7,3.14,8,14.61,3.6,8.31,10)]
        for key,data in [('cam',body),('wheel',wheel(12.45,5.04,8,1.48)),('pull',handle)]:
            save(f'block/power/{k}_bell_{key}',k,data)
    parts=[cub(3,3,8.75,13,13,11.8,0),cub(2,4,8.6,14,12,11,1),
           cub(1.38,5.6,8.4,2.6,10.4,11.4,2),cub(13.4,5.6,8.4,14.62,10.4,11.4,2),
           cub(7.1,7.1,5,8.9,8.9,13,6),cub(7.7,2.9,6.75,8.25,5.2,7.32,2)]
    parts+=wheel(8,8.35,5.29,4.55)
    for x in (4,11.2):
        parts.extend([cub(x,2,6.1,x+.8,6.15,8.74,4),cub(x-.61,4.7,5.7,x+1.41,6.6,8.48,2)])
    parts.extend([cub(4,1.55,6.07,12,2.45,8.7,5),cub(6,1.23,5.5,10,2.82,6.17,9)])
    save('item/escapement','standard',parts,True)

if __name__=='__main__':build()
