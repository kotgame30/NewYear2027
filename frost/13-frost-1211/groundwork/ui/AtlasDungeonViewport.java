package groundwork;

/** Shared plan transform for drawing, hit testing, drag, locate, and zoom. */
final class AtlasDungeonViewport {
    private static final int SIZE=AtlasFolio.RADIUS*2+1;
    private static final int[] SCALES={SIZE,13,7};
    private int scale,u,v;
    int u(){return u;}
    int v(){return v;}
    int span(){return SCALES[scale];}
    private static int clamp(int n,int span){return Math.clamp(n,0,SIZE-span);}
    void reset(){scale=u=v=0;}
    void zoom(boolean closer,double fx,double fz){
        int old=span();
        scale=Math.clamp(scale+(closer?1:-1),0,SCALES.length-1);
        int delta=old-span();
        int sign=Integer.signum(delta);
        set(u+sign*(int)Math.round(Math.clamp(fx,0,1)*Math.abs(delta)),
            v+sign*(int)Math.round(Math.clamp(fz,0,1)*Math.abs(delta)));
    }
    void set(int x,int z){u=clamp(x,span());v=clamp(z,span());}
    void nudge(int dx,int dz){set(u+dx,v+dz);}
    void reveal(int column,int row){
        int x=column+AtlasFolio.RADIUS,z=row+AtlasFolio.RADIUS;
        set(x<u || x>=u+span()?x-span()/2:u,z<v || z>=v+span()?z-span()/2:v);
    }
    void fit(int x0,int z0,int x1,int z1){
        if(x0>x1 || z0>z1){reset();return;}
        int extent=Math.max(x1-x0,z1-z0)+3;
        scale=0;
        for(int i=1;i<SCALES.length;i++)if(SCALES[i]>=extent)scale=i;
        set((x0+x1+1-span())/2,(z0+z1+1-span())/2);
    }
    int tile(double pixel,int extent,boolean x){
        // Render boundaries are integer floor edges: the first painted pixel belongs to the new tile.
        int within=(int)Math.ceil((Math.floor(pixel)+1)*span()/extent)-1;
        return (x?u:v)+within-AtlasFolio.RADIUS;
    }
    int tileEdge(int tile,int extent,boolean x){
        return Math.floorDiv((tile+AtlasFolio.RADIUS-(x?u:v))*extent,span());
    }
    int blockCentre(int pixel,int extent,boolean x){
        return Math.floorDiv((2*(pixel-(x?u:v)*AtlasFolio.TILE)+1)*extent,2*span()*AtlasFolio.TILE);
    }
}
