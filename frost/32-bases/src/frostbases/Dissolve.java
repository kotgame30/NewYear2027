package frostbases;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import frostbases.api.ShelterEvents;

/** The seal never creates an explosion or calls destroyBlock. Snapshot entries are
 * candidates, rechecked in their own chunk at the instant of removal. */
final class Dissolve {
    private Dissolve(){}
    static final int FLAGS=Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    record Work(long packed,long serial){
        BlockPos at(){return BlockPos.of(packed);}
    }
    private record Writing(ServerLevel level,BlockPos root){}
    private static final ThreadLocal<Writing> CURRENT=new ThreadLocal<>();
    static boolean erasing(net.minecraft.world.level.Level w,BlockPos at){
        var call=CURRENT.get();
        return call!=null && call.level()==w && at.equals(call.root());
    }
    static boolean loaded(ServerLevel w,BlockPos p){
        return w.getWorldBorder().isWithinBounds(p) && !w.isOutsideBuildHeight(p) &&
            w.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4)!=null &&
            w.shouldTickBlocksAt(ChunkPos.asLong(p));
    }
    static boolean trim(Block block){
        return block==Blocks.TORCH || block==Blocks.SOUL_TORCH || block==Blocks.WALL_TORCH ||
            block==Blocks.SOUL_WALL_TORCH || block==Blocks.LANTERN || block==Blocks.SOUL_LANTERN ||
            block==Blocks.END_ROD || block instanceof WoolCarpetBlock;
    }
    private static boolean emptyAround(ShelterService service,BlockPos at,Set<BlockPos> assembly,boolean bodies){
        var w=service.world();
        // A loose drop or experience orb cannot prop up a building. Keep direct
        // supports for living entities, hanging decorations and vehicles.
        if(bodies && !w.getEntities((net.minecraft.world.entity.Entity)null,new AABB(at).expandTowards(0,1.19,0).inflate(.024),
                e->e.isAlive() && !e.isSpectator() &&
                    !(e instanceof net.minecraft.world.entity.item.ItemEntity) &&
                    !(e instanceof net.minecraft.world.entity.ExperienceOrb) &&
                    !(e instanceof net.minecraft.world.entity.projectile.Projectile)).isEmpty())return false;
        for(var direction:PowerGrid.SIDES){
            var near=at.relative(direction);
            if(assembly.contains(near))continue;
            if(!loaded(w,near))return false;
            BlockState other=w.getBlockState(near);
            if(other.isAir() || other.getBlock() instanceof Rubble)continue;
            if(!other.getFluidState().isEmpty())return false;
            if(other.getBlock() instanceof FallingBlock){
                if(direction==Direction.UP)return false;
                continue;
            }
            if(BuildLedger.masonry(other) && !trim(other.getBlock()))continue;
            if(other.is(Blocks.SNOW) && direction!=Direction.UP)continue;
            // Dry, player-placed vanilla foliage supports itself even if the last log goes.
            // Avoid touching natural canopies, modded leaves or neighbor-dependent trim.
            if(other.getBlock().getClass()==LeavesBlock.class && other.getValue(LeavesBlock.PERSISTENT) &&
                net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(other.getBlock()).getNamespace().equals("minecraft"))continue;
            if(other.getBlock() instanceof PowerBlock || other.getBlock() instanceof GateLeaf || other.getBlock() instanceof PowerFoot){
                if(direction==Direction.UP && (other.getBlock() instanceof GateBlock || other.getBlock() instanceof GateLeaf))return false;
                continue;
            }
            // Stable neighboring cubes, storage and protected anchors can stay.
            if(other.getBlock() instanceof Equipment || other.getBlock() instanceof Assembly ||
                other.getBlock() instanceof ChestBlock || other.getBlock() instanceof BarrelBlock ||
                other.is(Blocks.CRAFTING_TABLE) || other.is(Blocks.DIRT) || other.is(Blocks.GRASS_BLOCK) ||
                other.is(Blocks.BEDROCK))continue;
            // The neighboring block itself never joins the job. A solid,
            // independent neighbor or a floor-mounted part beside this cell
            // has no attachment here. Keep real supports and delicate machines.
            Block adjacent=other.getBlock();
            if(adjacent instanceof AbstractFurnaceBlock || adjacent instanceof DispenserBlock ||
                adjacent instanceof HopperBlock || adjacent instanceof ShulkerBoxBlock ||
                adjacent instanceof EnderChestBlock || adjacent instanceof NoteBlock ||
                adjacent instanceof BeaconBlock || other.is(Blocks.ENCHANTING_TABLE) ||
                adjacent instanceof CartographyTableBlock || adjacent instanceof LoomBlock)continue;
            if(direction!=Direction.UP && (adjacent instanceof DiodeBlock || adjacent instanceof RedStoneWireBlock ||
                adjacent instanceof CarpetBlock || adjacent instanceof BasePressurePlateBlock ||
                adjacent instanceof StandingSignBlock || adjacent instanceof BushBlock ||
                adjacent instanceof BaseRailBlock && !other.getValue(((BaseRailBlock)adjacent).getShapeProperty()).isAscending()))continue;
            if((adjacent instanceof LadderBlock || adjacent instanceof WallSignBlock || adjacent instanceof WallTorchBlock) &&
                other.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING)!=direction)continue;
            if(!other.hasBlockEntity() && other.isCollisionShapeFullBlock(w,near) && !other.isSignalSource() &&
                net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(adjacent).getNamespace().equals("minecraft") &&
                !other.is(Blocks.TNT) && !other.is(Blocks.MOVING_PISTON))continue;
            // Do not detach signs, torches, rails, neighboring wires, contraptions or unknown mod blocks.
            return false;
        }
        return true;
    }
    // The local drawing is a structural estimate. Never turn nearby occupants
    // or a protection event into a remotely readable sensor.
    static boolean preview(ShelterService s,Base b,Work work){
        return inspect(s,b,work,false)!=null;
    }
    private static Set<BlockPos> inspect(ShelterService s,Base b,Work work,boolean bodies){
        var w=s.world();
        BlockPos at=work.at();
        if(!loaded(w,at))return null;
        var stamp=BuildLedger.get(w,at);
        if(stamp==null || stamp.serial()!=work.serial() || stamp.part() || !b.id().equals(stamp.base()))return null;
        var state=w.getBlockState(at);
        if(!state.is(stamp.material()) || !state.getFluidState().isEmpty())return null;
        Set<BlockPos> unit=new LinkedHashSet<>();
        unit.add(at);
        if(state.getBlock() instanceof PowerBlock){
            if(!(w.getBlockEntity(at) instanceof PowerNode node) || !node.complete(w) || !b.owner().equals(node.owner()))return null;
            for(int i=1;i<node.type().cells();i++)unit.add(PowerFoot.other(state,at,i));
        } else if(!BuildLedger.masonry(state) || w.getBlockEntity(at)!=null)return null;
        for(var p:unit){
            if(!loaded(w,p) || s.store.at(p)!=b || !b.contains(p) || b.anchor(p) || s.reserved(p) ||
                RaidPolicy.held(w,p) || !emptyAround(s,p,unit,bodies))return null;
            var evidence=BuildLedger.get(w,p);
            if(evidence==null || evidence.serial()!=work.serial() || !b.id().equals(evidence.base()) ||
                evidence.part()==at.equals(p) || !w.getBlockState(p).is(evidence.material()))return null;
        }
        return unit;
    }
    private static boolean current(ShelterService s,Base b,Work work){
        return !b.detached() && s.store.at(work.at())==b && s.online(b) && s.world().getServer().isPvpAllowed();
    }
    static int take(ShelterService s,Base b,Work work,UUID operation,boolean debris,boolean burst){
        if(!current(s,b,work) || CURRENT.get()!=null)return 0;
        var w=s.world();
        var unit=inspect(s,b,work,true);
        if(unit==null)return 0;
        for(var p:unit)if(NeoForge.EVENT_BUS.post(new ShelterEvents.Dissolve(operation,b.id(),b.owner(),w,p)).isCanceled())return 0;
        if(!current(s,b,work) || !unit.equals(inspect(s,b,work,true)))return 0;
        var pos=work.at();
        var old=w.getBlockState(pos);
        var remains=Rubble.wreck(w,pos,old,operation);
        CURRENT.set(new Writing(w,pos));
        try {
            if(!w.setBlock(pos,remains,FLAGS))return 0;
        } finally {CURRENT.remove();}
        if(!remains.isAir() && remains.getValue(Rubble.HOT))
            w.scheduleTick(pos,remains.getBlock(),180+w.random.nextInt(240));
        if(debris)Collapse.dust(w,pos,old,burst);
        return unit.size();
    }
}
