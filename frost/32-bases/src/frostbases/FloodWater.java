package frostbases;

import java.util.UUID;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.fluids.FluidType;

/** Water under pressure. The engine renders the surface and handles swimming.
 * A separate flowing type cannot propagate, create a spring, be bucketed in
 * the room or contribute to a vanilla water source when a wall disappears. */
final class FloodWater extends Block implements EntityBlock {
    static final class Flow extends WaterFluid.Flowing {
        @Override public FluidType getFluidType(){return NeoForgeMod.WATER_TYPE.value();}
        @Override public Fluid getFlowing(){return this;}
        @Override public Fluid getSource(){return this;}
        @Override public boolean isSame(Fluid other){return other==this;}
        @Override public boolean isSource(FluidState state){return false;}
        @Override public boolean canConvertToSource(FluidState s,Level w,BlockPos p){return false;}
        @Override protected boolean canConvertToSource(Level level){return false;}
        @Override public Item getBucket(){return Items.AIR;}
        @Override public void tick(Level w,BlockPos pos,FluidState state){}
        @Override public Vec3 getFlow(BlockGetter w,BlockPos p,FluidState s){return Vec3.ZERO;}
        @Override public BlockState createLegacyBlock(FluidState state){return Blocks.AIR.defaultBlockState();}
        @Override public boolean canBeReplacedWith(FluidState state,BlockGetter w,BlockPos p,Fluid f,Direction d){return false;}
    }
    FloodWater(){
        super(Properties.of().noCollission().liquid().noOcclusion().noLootTable().strength(-1,3600000)
            .noTerrainParticles().pushReaction(PushReaction.BLOCK).isSuffocating((s,l,p)->false)
            .isViewBlocking((s,l,p)->false));
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState s){return new Cell(pos,s);}
    @Override protected RenderShape getRenderShape(BlockState s){return RenderShape.INVISIBLE;}
    @Override protected VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext ctx){return Shapes.empty();}
    @Override protected FluidState getFluidState(BlockState s){
        return FrostBases.FLOW.get().defaultFluidState().setValue(FlowingFluid.LEVEL,8);
    }
    @Override public ItemStack getCloneItemStack(BlockState s,HitResult hit,LevelReader w,BlockPos pos,
        net.minecraft.world.entity.player.Player player){return ItemStack.EMPTY;}
    // Orphan sweep is per cell and staggered. No ticking BE, ticket, map of
    // positions on the client or forced load of the pump's chunk.
    @Override protected void onPlace(BlockState s,Level w,BlockPos p,BlockState old,boolean moving){
        if(!w.isClientSide && !old.is(this))w.scheduleTick(p,this,30+Math.floorMod(p.hashCode(),90));
    }
    private static Sluice owner(ServerLevel w,BlockPos at,Cell cell){
        return w.getBlockEntity(cell.pump) instanceof PowerNode node && node.type()==PowerType.SLUICE &&
            node.station.sluice.owns(at,cell.cycle)?node.station.sluice:null;
    }
    @Override protected void neighborChanged(BlockState s,Level level,BlockPos pos,Block neighbor,BlockPos from,boolean moving){
        if(level instanceof ServerLevel w && w.getBlockEntity(pos) instanceof Cell cell && cell.pump!=null &&
                w.hasChunkAt(cell.pump)){
            var tank=owner(w,pos,cell);
            if(tank!=null)tank.boundary(pos,from);
        }
    }
    @Override protected void tick(BlockState state,ServerLevel w,BlockPos at,RandomSource random){
        if(w.getBlockEntity(at) instanceof Cell cell && cell.pump!=null && cell.cycle!=null &&
                (!w.hasChunkAt(cell.pump) || owner(w,at,cell)!=null)){
            w.scheduleTick(at,this,90+random.nextInt(90));
        }else if(!recede(w,at))w.scheduleTick(at,this,40);
    }
    private record Release(ServerLevel level,BlockPos cell){}
    private static final ThreadLocal<Release> RELEASING=new ThreadLocal<>();
    // The sole write allowed while the owner is offline is removing THIS
    // temporary cell. No bypass for a replacement, floor, seal or container.
    static boolean returning(Level w,BlockPos p,BlockState before,BlockState after){
        if(!(before.getBlock() instanceof FloodWater) || !after.is(Blocks.AIR))return false;
        Release r=RELEASING.get();
        return r!=null && r.level==w && r.cell.equals(p);
    }
    static boolean recede(ServerLevel w,BlockPos p){
        if(RELEASING.get()!=null || !w.hasChunkAt(p) || !(w.getBlockState(p).getBlock() instanceof FloodWater))return false;
        RELEASING.set(new Release(w,p));
        try{return w.setBlock(p,Blocks.AIR.defaultBlockState(),Dissolve.FLAGS);}
        finally{RELEASING.remove();}
    }
    static final class Cell extends BlockEntity {
        BlockPos pump;
        UUID cycle;
        Cell(BlockPos pos,BlockState state){super(FrostBases.PRESSURE.get(),pos,state);}
        void sign(BlockPos source,UUID token){pump=source.immutable();cycle=token;setChanged();}
        boolean from(BlockPos source,UUID token){return token!=null && token.equals(cycle) && source.equals(pump);}
        @Override protected void saveAdditional(CompoundTag t,HolderLookup.Provider lookup){
            super.saveAdditional(t,lookup);
            if(pump!=null && cycle!=null){t.putLong("source",pump.asLong());t.putUUID("cycle",cycle);}
        }
        @Override protected void loadAdditional(CompoundTag t,HolderLookup.Provider lookup){
            super.loadAdditional(t,lookup);
            if(t.hasUUID("cycle") && t.contains("source")){
                pump=BlockPos.of(t.getLong("source"));cycle=t.getUUID("cycle");
            }
        }
        @Override public void onLoad(){
            super.onLoad();
            if(level instanceof ServerLevel w)w.scheduleTick(worldPosition,getBlockState().getBlock(),30+Math.floorMod(worldPosition.hashCode(),90));
        }
    }
}
