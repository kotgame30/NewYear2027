from forge import *
V=D.parent/'31-lynx-fjord'
SRC=V/'mobs/src/resources/assets/frostlynxlab'
class Reader(io.BytesIO):
    def i(self):return struct.unpack('>i',self.read(4))[0]
    def s(self):return self.read(struct.unpack('>H',self.read(2))[0]).decode('ascii')
    def array(self,n,k=1):return np.frombuffer(self.read(n*k*4),dtype='>f4').reshape(n,k)
class Rig:
    def __init__(self,key):
        self.raw=(SRC/(key+'.bin')).read_bytes()
        b=Reader(self.raw)
        self.names=[b.s()for i in range(b.i())]
        self.stop=b.tell()
        self.lit=b.i()
        self.mesh=b.array(b.i(),11)
        self.indices=np.frombuffer(b.read(b.i()*4),dtype='>i4')
        self.tail=b.tell()
        self.poses={}
        for i in range(b.i()):
            name=b.s()
            self.poses[name]=b.array(b.i(),len(self.names)*15).reshape(-1,len(self.names),15)
    def points(self,name):
        return self.mesh[self.mesh[:,8]==self.names.index(name),:3]
    def check(self,keys):
        for k in keys:
            q=self.points(k)
            if len(q):print(k,*[r.round(3) for r in (q.min(0),q.max(0))])
        for c in ('walk','run','idle','hover'):
            if c not in self.poses:continue
            u=self.poses[c]
            print(c,len(u))
            for k in keys:
                if not any(w in k for w in ('Foot','palm','talon','toe2')):continue
                q=u[:,self.names.index(k),12:]
                print(k, 'stance',np.round(q[::max(1,len(q)//8),1:],2).tolist())
def hound():
    b=Reader((SRC/'hound.hnd').read_bytes())
    b.i()
    for _ in range(b.i()):
        k=b.s();parent=b.i();q=b.array(b.i(),8)[:,:3]
        if len(q) and parent<10:print(k,q.min(0).round(3),q.max(0).round(3))
if __name__=='__main__':
    for k,j in [('watchman',['Head','RGlove','Lantern','Coat','Buckler','RFoot']),('ice',['Head','Chest','L Front.talon']),('toad',['Sluice','Back','Skull','FL_palm']),('moth',['Head','ForeL1','HindL2','Abdomen'])]:
        print(k);Rig(k).check(j)
    hound()
    g=json.loads(next(V.rglob('*.geo.json')).read_bytes())['minecraft:geometry'][0]
    for b in g['bones']:
        if b['name'] in ('head','grip','scarf_0','lantern','coat','boot_l'):
            c=b['cubes'];print(b['name'],len(c),c[0]['origin'],c[0]['size'],str(c[0]['uv'])[:84])
