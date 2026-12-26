package shelterchecks;

import frostbases.RaidPolicy;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.*;

/** An ordinary two-cell vanilla object straddling a real, registered 3D boundary. */
final class PairedBoundaryQa {
    private static BlockPos door(BlockPos core,int height){return core.offset(-2,height,2);}
    private static BlockPos bed(BlockPos core,int radius){return core.offset(radius,0,3);}
    private static void check(boolean value,String what){if(!value)throw new AssertionError(what);}
    static void prepare(ServerLevel w,ServerPlayer guest,BlockPos core,int radius,int height){
        var lower=door(core,height);var foot=bed(core,radius);var head=foot.east();
        for(var pos:new BlockPos[]{lower.below(),lower,lower.above(),foot.below(),head.below(),foot,head})w.getChunkAt(pos);
        w.setBlockAndUpdate(lower.below(),Blocks.STONE_BRICKS.defaultBlockState());
        w.setBlockAndUpdate(foot.below(),Blocks.STONE_BRICKS.defaultBlockState());
        w.setBlockAndUpdate(head.below(),Blocks.STONE_BRICKS.defaultBlockState());
        var door=Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING,Direction.NORTH);
        var bed=Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING,Direction.EAST);
        // Install both halves quietly before the usual neighbor updates.
        check(w.setBlock(lower,door.setValue(DoorBlock.HALF,DoubleBlockHalf.LOWER),Block.UPDATE_CLIENTS),"boundary door lower");
        check(w.setBlock(lower.above(),door.setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER),Block.UPDATE_CLIENTS),"boundary door upper");
        check(w.setBlock(foot,bed.setValue(BedBlock.PART,BedPart.FOOT),Block.UPDATE_CLIENTS),"boundary bed foot");
        check(w.setBlock(head,bed.setValue(BedBlock.PART,BedPart.HEAD),Block.UPDATE_CLIENTS),"boundary bed head");
        check(!RaidPolicy.frozen(w,lower.above())&&!RaidPolicy.frozen(w,head),"online: boundary companions aren't private");
        // Ordinary legal entry while owner is online; restore closed before logout.
        guest.getInventory().setItem(guest.getInventory().selected,ItemStack.EMPTY);
        use(w,guest,lower.above());
        check(w.getBlockState(lower).getValue(DoorBlock.OPEN),"online guest opens boundary door from outside");
        use(w,guest,lower.above());
        check(!w.getBlockState(lower).getValue(DoorBlock.OPEN),"online guest closes boundary door");
    }
    private static void use(ServerLevel w,ServerPlayer p,BlockPos pos){
        p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,
            new BlockHitResult(Vec3.atCenterOf(pos).add(0,0,-.49),Direction.NORTH,pos,false));
    }
    static void verify(ServerLevel w,ServerPlayer guest,BlockPos core,int radius,int height){
        var lower=door(core,height);var upper=lower.above();var foot=bed(core,radius);var head=foot.east();
        check(RaidPolicy.frozen(w,lower)&&RaidPolicy.frozen(w,foot),"fixture interior halves truly offline");
        check(RaidPolicy.frozen(w,upper)&&RaidPolicy.frozen(w,head),"same physical paired object protected from outside");
        check(!RaidPolicy.frozen(w,head.east())&&!RaidPolicy.frozen(w,upper.above()),"no claim on neighboring external terrain");
        guest.getInventory().setItem(guest.getInventory().selected,ItemStack.EMPTY);
        use(w,guest,upper);
        check(!w.getBlockState(lower).getValue(DoorBlock.OPEN)&&!w.getBlockState(upper).getValue(DoorBlock.OPEN),"outside door interaction denied when owner offline");
        for(var external:new BlockPos[]{head,upper}){
            check(!guest.gameMode.destroyBlock(external),"guest break denied for external companion "+external);
            check(!w.destroyBlock(external,true),"world destroy denied before drop "+external);
            check(!w.setBlockAndUpdate(external,Blocks.AIR.defaultBlockState()),"direct mutation denied for companion "+external);
            check(!RaidPolicy.canMove(w,external,external.east()),"movement denied for external companion "+external);
        }
        w.explode(null,upper.getX()+.5,upper.getY()+.5,upper.getZ()+.5,2f,Level.ExplosionInteraction.TNT);
        check(w.getBlockState(lower).is(Blocks.OAK_DOOR)&&w.getBlockState(upper).is(Blocks.OAK_DOOR),"explosion does not orphan offline door");
        check(w.getBlockState(foot).is(Blocks.RED_BED)&&w.getBlockState(head).is(Blocks.RED_BED),"offline bed stays paired");
        System.out.println("FROSTBASES OK vanilla boundary door and bed: online entry, offline outside use, break/drop, world write, piston and explosion denied without expansion");
    }
}
