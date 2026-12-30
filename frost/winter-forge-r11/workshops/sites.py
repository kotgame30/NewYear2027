from survey import *
# x, y (floor), z, clockwise quarter turns, craft, variant, name
sites=[
(-632,68,-3944,2,'forge',0,'Горн на краю зимы'),
(552,79,-3704,2,'herbs',0,'Лунный настой'),
(2376,103,-3864,0,'rifle',0,'Высотная пристрелка'),
(3192,63,-3672,3,'hunt',0,'Три следа'),
(-520,64,-1768,0,'hunt',1,'Лисья падь'),
(872,78,-2296,3,'rifle',1,'Старая гильза'),
(2456,68,-1720,2,'herbs',1,'Иней на стекле'),
(3960,66,-1848,1,'forge',1,'Кузня у перевала'),
(-120,66,-280,3,'herbs',2,'Полынный двор'),
(984,67,600,1,'forge',2,'Последние угли'),
(2600,96,-584,2,'hunt',2,'Пустой силок'),
(2904,69,216,0,'rifle',2,'Сломанный затвор')]
dims={'forge':(5,4),'herbs':(4,4),'rifle':(5,4),'hunt':(4,3)}
dirs=['south','west','north','east']
def turn(x,z,r):
    for _ in range(r%4):x,z=-z,x
    return x,z
def xyz(site,x,y,z):
    X,Y,Z,r=site[:4]
    dx,dz=turn(x,z,r)
    return X+dx,Y+y,Z+dz
def getchunk(w,site):
    cx=site[0]//16;cz=site[2]//16
    buf=payload((w/'region'/region(cx,cz)).read_bytes(),cx,cz)
    return n.File.parse(io.BytesIO(zlib.decompress(buf)))
def verify(w):
    pts=lucky(w)
    assert len({region(X//16,Z//16) for X,Y,Z,*_ in sites})==12
    for i,site in enumerate(sites):
        X,Y,Z,r,t,v,title=site
        assert min(math.hypot(X-i,Z-j)-s for i,j,s in ex)>40
        d=getchunk(w,site); assert d['Status']=='minecraft:initialize_light'
        u,h,b,biome,slope,H=terrain(d)
        assert (u,h,b)==(X%16,Y,Z%16)
        D=np.min(((pts-(X,Z))**2).sum(1))**.5
        R=min(math.hypot(X-a,Z-b)for a,_,b,*_ in sites if a!=X)
        assert D>=20 and R>=800
        print(i+1,t,dirs[r],round(D,1),round(R,1),'door',[H[7+k][7+j]-Y for j,k in (turn(0,f,r)for f in (5,6,7))], 'var',slope)
if __name__=='__main__':verify(work/'original/Demo_World')
