package lynx.qa;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import fw.trials.Dungeon;
import fw.trials.Returns;

/** Test the unmodified W11 dormant -> restored -> saved -> revealed transition
 * in both editions. Uses the migration entry with no recipient and no award.
 * No injection, deletion or transfer of items into the active inventories. */
final class CacheCheck {
    private static final BlockPos HUB=new BlockPos(3910,98,-242);
    static void park(FjordTest test)throws Exception{
        int t=test.tick;
        if(t<155){test.stock();return;}
        if(t==155){
            test.check(test.targets.size()==6&&new HashSet<>(test.targets).size()==6,"six distinct original stores");
            test.check(Returns.round(test.w,Dungeon.LYNX)==1,"round one before migration");
            Returns.legacy(test.w,Dungeon.LYNX,null,ItemStack.EMPTY);
        }
        if(t==390){
            test.check(Returns.round(test.w,Dungeon.LYNX)==1,"occupied reservoir blocks the change of shift");
            test.a.discard();
        }
        if(t>390&&t<587){
            if(Returns.round(test.w,Dungeon.LYNX)!=1)throw new AssertionError("early change of shift");
            return;
        }
        if(t<587||Returns.round(test.w,Dungeon.LYNX)!=2)return;
        test.check(test.w.getBlockEntity(HUB)==null&&
                    (test.w.getBlockState(HUB).is(Blocks.PACKED_ICE)||test.w.getBlockState(HUB).is(Blocks.OCHRE_FROGLIGHT)),
                   "C2 chest retracted into ice");
        test.check(!test.flags().containsKey("basin_cache_v1"),"second challenge available");
        for(var pos:test.targets)if(!pos.equals(HUB)){
            test.check(test.w.getBlockEntity(pos)instanceof BarrelBlockEntity,"same barrel "+pos);
            test.storage(pos);
        }
        Files.writeString(Path.of("inventory.snbt"),test.output.toString());
        test.done();
    }
    static void unseal(FjordTest test)throws Exception{
        int t=test.tick;
        if(t==10){
            test.check(Returns.round(test.w,Dungeon.LYNX)==2,"round two after restart");
            test.check(test.w.getBlockEntity(HUB)==null,"chest not exposed by restart");
        }
        if(t<70||t>=130){test.stock();return;}
        if(t%10!=0)return;
        List<BlockPos> lights=new ArrayList<>();
        for(int x=-3;x<=3;x+=3)for(int z=-3;z<=3;z+=3){
            var foot=HUB.offset(x,0,z);
            if(test.w.getBlockState(foot).is(Blocks.OCHRE_FROGLIGHT))lights.add(foot);
        }
        test.check(lights.size()==1,"single visible second-round ice step "+(t-60)/10);
        var at=lights.getFirst();test.say("ICE2 "+at.toShortString());
        test.move(test.a,at.getX()+.5,at.getY()+1,at.getZ()+.5);
    }
}
