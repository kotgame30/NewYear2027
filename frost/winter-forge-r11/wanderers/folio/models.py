"""Read the shipped meshes and texture atlases. Sample the Java animation curves for the offline viewer."""
from pack import *
from checks.pose import pose
import struct,gzip,base64,math,importlib
import numpy as np
dest=src/'release/LongNight'
action=['WARD','TOLL','CROSS','FADE','SCRIPT','FORGE','FAN','SCOPE']
other=['CUT','CRUSH','RIPOSTE','STAB','LEAP','INLAY','DRAW','BUTT']
named=['Парирование','Три звона','Затмение','Отражение','Три руны','Удар горна','Залп','Прицел']
alternate=['Выпад','Замах','Выпад','Кинжал','Прыжок','Смена камня','Тетива','Приклад']
lens={x:int(v)for x,v in re.findall(r'([A-Z]+)\(\d+,(\d+)\)',(here/'src/fw/wander/Move.java').read_text('utf8'))}
def b64(buf):return base64.b64encode(buf).decode()
def enc(buf):return b64(gzip.compress(buf,mtime=0,compresslevel=8))
def motion(i,kind):
    clips=[];frames=[]
    for j,(move,title) in enumerate(zip(['IDLE','IDLE',action[i],other[i]],['Покой','Шаг',named[i],alternate[i]])):
        part=lens[move]if j>=2 else 68
        n=part+10 if j>=2 else part
        clips.append([title,len(frames),n])
        for tick in range(n):
            t=tick-5
            m=move if j>=2 and 0<=t<part else 'IDLE'
            speed=(.8 if j==1 else 0)
            stride=2*math.pi*tick*(3 if i not in (5,7)else 4)/n
            aim=5 if i>=6 else 0
            aura=int((0 if t<14 else max(0,40-t))if move=='WARD' else max(0,91-t)if move=='TOLL'and t>=54 else 0)
            gem=0
            if i==6:
                gem=0 if move=='FAN'and t>=30 else 4 if move=='DRAW'and t<22 else 5
            if move=='INLAY'and t>=12:gem=1
            frames.append((m,34.8+tick,max(0,t),speed,stride,aim,gem,aura,False))
    poses=pose(kind,frames,with_color=True)
    order=list(poses[0])
    rig=importlib.import_module('art.'+kind).make()
    assert [b.key for b in rig.bones]==order
    values=[]
    for frame in poses:
        for name in order:
            xyz,scale,rot,alpha,tint=frame[name]
            values.extend([*xyz,*scale,*rot,alpha,tint])
    return clips,enc(np.asarray(values,dtype='<f4').tobytes()),order
def export():
    models=dest/'models'
    models.mkdir(exist_ok=True,parents=True)
    assert sha(home/jar)==js(home/(jar+'.json'))['sha256']
    summary=[]
    with zipfile.ZipFile(home/jar)as z:
        for i,k in enumerate(kinds):
            clips,poses,order=motion(i,k)
            mesh=z.read(path+'rig/'+k+'.bin')
            tex=z.read(path+'textures/entity/'+k+'.png')
            magic,count,pixels=struct.unpack_from('>IHH',mesh)
            assert magic==0x46574d31 and len(order)==count and pixels==512
            off=8;faces=0
            for key in order:
                size,=struct.unpack_from('>H',mesh,off);off+=2
                assert mesh[off:off+size].decode()==key;off+=size+26
                n,=struct.unpack_from('>H',mesh,off)
                off+=2+61*n;faces+=n
            assert off==len(mesh)
            output=models/(k+'.js')
            content=dump(dict(id=k,rig=enc(mesh),atlas=b64(tex),poses=poses,clips=clips))
            output.write_bytes(b'archiveModel('+content+b');\n')
            summary.append(dict(id=k,bones=count,faces=faces,frames=sum(x[2]for x in clips),payload=sha(output)))
            print(k,count,faces,len(content),flush=True)
    record(work/'motion-report.json',dict(sha256=sha(home/jar),models=summary))
if __name__=='__main__':export()
