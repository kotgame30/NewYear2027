package fw.theatre;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.phys.Vec3;
import static fw.theatre.Pilot.*;
import static fw.theatre.SnowPlay.at;

/** Reach both real levers from the central position, without injecting any room flags. */
final class BoxSeat {
    private static final BlockPos AMBER=at(60,13,-30),ICE=at(66,13,-30);
    private static int start;
    private static int mode(){
        int v=0;
        for(var b:new BlockPos[]{AMBER,ICE}){
            var s=w.getBlockState(b);
            if(!s.is(Blocks.LEVER)||!s.canSurvive(w,b))throw new IllegalStateException("Missing lever "+s);
            if(s.getValue(LeverBlock.POWERED))v+=b.equals(AMBER)?1:2;
        }
        return v;
    }
    private static void send(BlockPos b,int cue){
        if(!use(b,b.getCenter().add(0,0,-.36))||mode()!=cue)throw new IllegalStateException("Missed call "+cue+" got="+mode());
        log("regie call "+cue+" at="+(t-start));
    }
    static boolean seat(BlockPos b){
        if(!run.contains("loft"))return false;
        int d=SnowPlay.BASE.getZ()-b.getZ();
        if((d<=6&&b.getX()==at(35,0,0).getX()||d<5)&&b.getY()<=12&&
                (start==0||!at(63,12,-30).equals(b)))log("galleryTread "+t+" "+b.toShortString()+" feet="+p.position());
        if(!at(63,12,-30).equals(b))return false;
        stop();
        if(start==0){
            if(mode()!=0)throw new IllegalStateException("Booth already lit");
            start=t;
            log("regie arrived "+p.position());
        }
        int z=t-start;
        if(z==1)send(AMBER,1);
        if(z==73)send(ICE,2);
        if(z==141)send(ICE,0);
        if(z==170)send(AMBER,1);
        int target=z<1?0:z<73?1:z<141?2:z<170?0:z<=409?1:0;
        if(mode()!=target)throw new IllegalStateException("Gallery lighting at "+z+" expected "+target+" got "+mode());
        if(z==415){log("regie self release after 240 ticks");return false;}
        return true;
    }
}
