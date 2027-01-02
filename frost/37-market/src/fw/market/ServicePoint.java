package fw.market;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Physical contact on the actual rotated prop. Shared by the site manifest,
 * client input prediction and the moving part the player sees. This is not
 * permission to open a service. Each server desk validates its own action. */
public enum ServicePoint {
    NONE(""), COUNTER("counter"), WRAP("gift"), LETTER("post"), STOVE("stove"),
    LINE("line"), DIVE("dive"), DRIVE("drive"), SIGNAL("semaphore");
    final String key;
    ServicePoint(String key){this.key=key;}

    public static ServicePoint at(SiteFrame f,BlockPos pos,BlockState state){
        if(f==null||f.mode().equals("off")||!f.anchor().closerThan(pos,24))return NONE;
        if(Semaphore.handle(f,pos,state))return SIGNAL;
        if(BenchService.surface(f,pos,state)){
            if(!f.id().equals("grinch"))return COUNTER;
            return f.source(pos).getX()-f.origin().getX()==2?WRAP:LETTER;
        }
        if("walrus".equals(f.id())&&Lifeline.hit(f,pos,state))return state.is(Blocks.CHEST)?DIVE:LINE;
        if("yeti".equals(f.id())&&state.is(Blocks.CAMPFIRE)&&Banya.grate(f,pos))return STOVE;
        if("beaver".equals(f.id())&&state.is(Blocks.STRIPPED_SPRUCE_LOG)&&pos.equals(f.local(5,0,5)))return DRIVE;
        return NONE;
    }
}
