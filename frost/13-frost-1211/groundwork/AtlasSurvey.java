package groundwork;

import java.util.Arrays;

/** Sparse contour pixels: only observed floor blocks, aligned with the old six-block sketch grid. */
final class AtlasSurvey {
    static final int WIDTH=(AtlasFolio.RADIUS*2+1)*AtlasFolio.TILE, HALF=WIDTH/2;
    static final int FLOOR_PIXELS=WIDTH*WIDTH, LIMIT=4096, RADIUS=5;
    static final String KEY="survey";

    static int point(long dx,long dz,int floor){
        if(dx<-HALF || dx>=HALF || dz<-HALF || dz>=HALF || Math.abs((long)floor)>AtlasFolio.RADIUS)return -1;
        return (floor+AtlasFolio.RADIUS)*FLOOR_PIXELS+((int)dz+HALF)*WIDTH+(int)dx+HALF;
    }
    static int floor(int p){return p/FLOOR_PIXELS-AtlasFolio.RADIUS;}
    static int x(int p){return p%WIDTH;}
    static int z(int p){return p%FLOOR_PIXELS/WIDTH;}
    static boolean valid(int[] data){
        if(data.length==0 || data.length>LIMIT)return false;
        int previous=-1,cap=FLOOR_PIXELS*(AtlasFolio.RADIUS*2+1);
        for(int p:data){if(p<=previous || p>=cap)return false;previous=p;}
        return true;
    }
    static int[] merge(int[] previous,int[] discovered){
        if(discovered.length==0 || previous.length>=LIMIT)return previous;
        int[] next=Arrays.copyOf(previous,Math.min(LIMIT,previous.length+discovered.length));
        int size=previous.length;
        for(int key:discovered){
            if(size==LIMIT)break;
            if(key<0 || key>=FLOOR_PIXELS*(AtlasFolio.RADIUS*2+1) || Arrays.binarySearch(previous,key)>=0)continue;
            boolean found=false;
            for(int i=previous.length;i<size;i++)if(next[i]==key){found=true;break;}
            if(!found)next[size++]=key;
        }
        if(size==previous.length)return previous;
        Arrays.sort(next,0,size);
        return Arrays.copyOf(next,size);
    }
    private AtlasSurvey(){}
}
