package fw.theatre;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import static net.minecraft.world.level.block.Blocks.*;
import static fw.theatre.SnowPlay.at;

/** Optional interlock on the new rope walk. The original service passage is always
 * available. Both faces operate the same axle. No items, timers or extra rewards. */
final class FlyRail {
    static final int CENTRE=3;
    static final BlockPos HUB=at(40,6,7);
    static final BlockPos HOOK=at(54,3,24);
    static final BlockPos TWO=HUB.south(2).above(),ONE=HUB.north(2).above();
    private static final BlockState BARS=IRON_BARS.defaultBlockState()
        .setValue(CrossCollisionBlock.NORTH,true).setValue(CrossCollisionBlock.SOUTH,true);
    private FlyRail(){}
    static int initial(int round){
        return switch(Math.floorMod(round-1,4)){case 0->6;case 1->1;case 2->4;default->0;};
    }
    static int turn(int peg,boolean two){
        if(peg==CENTRE)return CENTRE;
        return Math.clamp(peg+(two?-2:1),0,6);
    }
    // The two walks and the operator gallery enter the rift. Recover a glider or
    // someone on a cable before they can land on a prop below another act.
    static boolean net(int x,int y,int d){
        if(y>=55||x<18||d>=14)return false;
        if(x>=58&&x<=114&&d>=7&&y>=27&&y<=41)return false;
        if(x>=24&&x<=56&&d>=5&&y>=2&&y<=11)return false;
        if(Booth.over(x,y,d))return false;
        return true;
    }
    static boolean input(BlockPos pos){return TWO.equals(pos)||ONE.equals(pos);}
    static BlockPos dial(int i){return HUB.above(4).north(i-CENTRE);}
    static void sync(ServerLevel w,int peg,boolean moved){
        for(int i=0;i<7;i++){
            BlockPos p=dial(i);
            Block lit=i==CENTRE?SEA_LANTERN:OCHRE_FROGLIGHT;
            var old=w.getBlockState(p);
            if(old.is(GRAY_CONCRETE)||old.is(OCHRE_FROGLIGHT)||old.is(SEA_LANTERN)||old.is(DARK_PRISMARINE)){
                var state=(i==peg?lit:i==CENTRE?DARK_PRISMARINE:GRAY_CONCRETE).defaultBlockState();
                if(state!=old)w.setBlock(p,state,18);
            }else throw new IllegalStateException("Unexpected counterweight dial at "+p);
        }
        for(int i=-1;i<=1;i++)for(int h=0;h<4;h++){
            var p=HUB.offset(0,h,i);
            var old=w.getBlockState(p);
            if(peg==CENTRE&&old.is(IRON_BARS))w.setBlock(p,AIR.defaultBlockState(),18);
            if(peg!=CENTRE&&old.isAir())w.setBlock(p,BARS,18);
        }
        if(!moved)return;
        Foley.LATCH.at(w,HUB,.83f,.73f+.085f*peg);
        if(peg==CENTRE){
            w.playSound(null,HUB,SoundEvents.IRON_DOOR_OPEN,SoundSource.BLOCKS,.74f,.74f);
            Foley.FLYRAIL.at(w,HUB.above(2),.68f,1.08f);
        }
    }
}
