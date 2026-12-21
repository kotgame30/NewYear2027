package groundwork;

/** Rasterizes observed floor only. No interpolation between disconnected samples. */
final class AtlasSurveyArt {
    static byte[] raster(int[] points,int floor,int size){
        return raster(points,floor,size,0,0,AtlasSurvey.WIDTH);
    }

    static byte[] raster(int[] points,int floor,int size,int x0,int z0,int span){
        var pixels=new boolean[size*size];
        for(int p:points){
            if(AtlasSurvey.floor(p)!=floor)continue;
            int x=AtlasSurvey.x(p)-x0,z=AtlasSurvey.z(p)-z0;
            if(x<0 || z<0 || x>=span || z>=span)continue;
            int sx=x*size/span,sz=z*size/span;
            int ex=Math.max(sx+1,(x+1)*size/span),ez=Math.max(sz+1,(z+1)*size/span);
            for(int y=sz;y<ez;y++)for(int col=sx;col<ex;col++)pixels[y*size+col]=true;
        }
        byte[] art=new byte[pixels.length];
        for(int y=0;y<size;y++)for(int x=0;x<size;x++){
            int i=y*size+x;
            if(pixels[i])art[i]=(byte)(x>0 && y>0 && x<size-1 && y<size-1
                && pixels[i-1] && pixels[i+1] && pixels[i-size] && pixels[i+size]?1:2);
        }
        return art;
    }
    private AtlasSurveyArt(){}
}
