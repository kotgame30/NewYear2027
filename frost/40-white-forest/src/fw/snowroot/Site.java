package fw.snowroot;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** One placement shared by the block collision map, server, models and atmospheric effects.
 * The invisible state strip stays below the bedrock cap when the ridge moves vertically. */
final class Site {
    private static final int[] DATA=Arrays.stream(Snowroot.rows("site.txt").getFirst().split("[|]"))
            .mapToInt(Integer::parseInt).toArray();
    static final int X=DATA[0],Y=DATA[1],Z=DATA[2];
    static final BlockPos ENTRANCE=new BlockPos(DATA[3],DATA[4],DATA[5]);
    static final Vec3 LAKE=world(.5,-15,66.5);
    static final int WIDTH=560,DEPTH=544;
    private static final short[] LIMITS=new short[WIDTH*DEPTH*2];
    static {
        try(var in=Snowroot.stream("bounds.bin")){
            for(int i=0;i<LIMITS.length;i++)LIMITS[i]=in.readShort();
            if(in.read()!=-1)throw new IOException("Unexpected bounds format");
        } catch(IOException ex){throw new UncheckedIOException(ex);}
        if((X&15)!=0||(Z&15)!=0)throw new IllegalStateException("Origin must align with the survey grid");
    }
    static Vec3 world(double x,double y,double z){return new Vec3(X+x,Y+y,Z+z);}
    static BlockPos block(int x,int y,int z){return new BlockPos(X+x,y==-62?-62:Y+y,Z+z);}
    static Vec3 local(Vec3 p){return p.subtract(X,Y,Z);}
    static int index(int x,int z){
        int a=x-X+256,b=z-Z+288;
        return a<0||b<0||a>=WIDTH||b>=DEPTH?-1:2*(b*WIDTH+a);
    }
    static boolean inside(int x,int y,int z){
        int n=index(x,z);
        return n>=0 && y>=LIMITS[n] && y<=LIMITS[n+1];
    }
    static boolean marked(Level world,int x,int z){
        if(world==null||world.dimension()!=Level.OVERWORLD||index(x,z)<0||!world.hasChunk(x>>4,z>>4))return false;
        return world.getBlockState(new BlockPos(x&-16,-64,z&-16)).is(Snowroot.of("sentinel"));
    }
    static boolean here(Level level,BlockPos p){
        int x=p.getX(),y=p.getY(),z=p.getZ();
        return (inside(x,y,z)||y==-62&&level!=null&&level.hasChunk(x>>4,z>>4)
                &&level.getBlockState(p).is(Snowroot.of("pulse"))) && marked(level,x,z);
    }
    static boolean visible(Level level, Vec3 eye){
        if(level==null||level.dimension()!=Level.OVERWORLD)return false;
        // Don't pop the treetop models into existence only as the visitor crosses the threshold.
        if(eye.y>Y+145 && eye.distanceToSqr(X+.5,Y+187,Z+102.5)<112*112)
            return marked(level,ENTRANCE.getX(),ENTRANCE.getZ());
        return here(level,BlockPos.containing(eye));
    }
    static float ambience(Level level,Vec3 eye){
        if(eye.y>Y+178) {
            double d=eye.distanceToSqr(X+.5,Y+185,Z+102.5);
            if(d>=31*31||!marked(level,ENTRANCE.getX(),ENTRANCE.getZ()))return 0;
            float t=(float)Math.clamp((31-Math.sqrt(d))/18,0,1);
            return t*t*(3-2*t);
        }
        return here(level,BlockPos.containing(eye))?1:0;
    }
    private Site(){}
}
