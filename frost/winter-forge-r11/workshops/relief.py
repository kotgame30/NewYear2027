"""Overview in 16-block cells. Interpolate cells for which Minecraft has not yet generated heights."""
from survey import *
def overview(world):
    h=np.full((345,345),np.nan)
    for f in (world/'region').glob('*.mca'):
        _,rx,rz,_=f.name.split('.')
        b=f.read_bytes()
        for i in range(1024):
            x=int(rx)*32+i%32;z=int(rz)*32+i//32
            ix=x+67;iz=z+271
            if min(ix,iz)<0 or max(ix,iz)>=345:continue
            chunk=payload(b,x,z)
            if not chunk:continue
            data=zlib.decompress(chunk)
            for key in [b'OCEAN_FLOOR_WG',b'OCEAN_FLOOR',b'WORLD_SURFACE']:
                k=data.find(key+b'\x00\x00\x00\x25')
                if k<0:continue
                a=k+len(key)+4
                longs=np.frombuffer(data[a:a+296],dtype='>u8')
                values=indices(longs,9,256)-65
                if np.median(values)>-60:h[iz,ix]=np.median(values)
                break
    print('surveyed cells',np.isfinite(h).sum())
    holes=np.isnan(h)
    a=np.where(holes,65,h)
    for k in range(180):
        p=np.pad(a,1,mode='edge')
        a[holes]=((p[1:-1,:-2]+p[1:-1,2:]+p[2:,1:-1]+p[:-2,1:-1])*.25)[holes]
    (work/'terrain.bin').write_bytes(np.clip(a,0,255).astype('uint8').tobytes())
    print('range',a.min(),a.max())
if __name__=='__main__':overview(demo)
