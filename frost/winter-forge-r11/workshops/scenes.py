from patch import *
def scenes(job):
    folder=Path(os.environ['TEMP'])/'WinterHearth30'/job
    rows=[]
    for i,site in enumerate(sites):
        h=Hut(i)
        X,Y,Z,r,t,v,title=site
        side=(1,-1,1,-1,-1,1,1,-1,-1,-1,1,1)[i]
        far=12 if t=='hunt' else 14
        angles=[(side*7.5,5.45,far+.7,0,4.35,0),(-side*5,3.5,far+1,0,4.55,1),(1.2,2.5,h.d-.73,-.6,2.05,-2.6),(-1.6,2.55,-h.d+.6,1,2.15,h.d-1)]
        if i==8:angles[1]=(-side*2.7,7.9,14.7,0,3.8,1)
        if i==7:
            angles[1]=(-7.5,5.45,14.7,0,4.35,0)
            angles.extend([(-6.3,4.3,12.4,0,4.2,0),(-4.3,4.3,13,0,4,0),(0,5.3,12,0,4.1,0),(1.3,5.4,11.7,0,4,0)])
        if i in (4,6):angles.append((-.83,-1.7,.85,.85,-2.16,-.15))
        for k,(dx,dy,dz,tx,ty,tz)in enumerate(angles):
            x,y,z=xyz(site,dx,dy,dz)
            a,b,c=xyz(site,tx,ty,tz)
            yaw=math.degrees(math.atan2(x-a,c-z))
            pitch=math.degrees(math.atan2(y-b,math.hypot(x-a,z-c)))
            row=[10*(i+1)+k, round(x+.5,3),round(y-1.62,3),round(z+.5,3),round(yaw,3),round(pitch,3),[11300,12600,12000,12000,12650 if i==7 else 12000,12600,12600,12600][k],X,Y,Z]
            for spot in h.caches:row+=xyz(site,*spot)
            rows.append(' '.join(map(str,row)))
    (folder/'hearth.txt').write_text('\n'.join(rows)+'\n')
if __name__=='__main__':scenes(sys.argv[1])
