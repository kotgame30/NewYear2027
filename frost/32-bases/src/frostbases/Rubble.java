package frostbases;

import java.util.UUID;
import net.minecraft.core.*;
import net.minecraft.core.particles.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.*;

/** Inert ruins. No item, block entity, fuel, fluid, fire, signal, drops or moving
 * fragments. New work never extends beyond a validated old root, even for smoke. */
final class Rubble extends Block {
    static final IntegerProperty MATERIAL=IntegerProperty.create("remnant",0,3);
    static final IntegerProperty HEIGHT=IntegerProperty.create("profile",0,2);
    static final BooleanProperty HOT=BooleanProperty.create("smoking");
    private static final VoxelShape HEAP=box(0,0,0,16,3,16);
    private static final VoxelShape STUMP=box(0,0,0,16,8,16);
    Rubble(){
        super(Properties.of().noLootTable().noOcclusion().strength(.85f,2).sound(SoundType.TUFF)
            .pushReaction(PushReaction.BLOCK).isSuffocating((s,l,p)->false).isViewBlocking((s,l,p)->false));
        registerDefaultState(defaultBlockState().setValue(MATERIAL,0).setValue(HEIGHT,0)
            .setValue(Equipment.FACING,Direction.NORTH).setValue(HOT,false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){
        b.add(MATERIAL,HEIGHT,Equipment.FACING,HOT);
    }
    @Override protected VoxelShape getShape(BlockState state,BlockGetter w,BlockPos at,CollisionContext ctx){
        return switch(state.getValue(HEIGHT)){case 0->HEAP;case 1->STUMP;default->Shapes.block();};
    }
    @Override public ItemStack getCloneItemStack(BlockState s,net.minecraft.world.phys.HitResult hit,
        LevelReader w,BlockPos p,net.minecraft.world.entity.player.Player player){return ItemStack.EMPTY;}
    @Override protected void tick(BlockState state,ServerLevel w,BlockPos p,RandomSource random){
        if(state.getValue(HOT))w.setBlock(p,state.setValue(HOT,false),Dissolve.FLAGS);
    }
    @Override public void animateTick(BlockState s,Level level,BlockPos p,RandomSource random){
        if(!s.getValue(HOT) || random.nextInt(3)==0)return;
        double x=p.getX()+.27+.46*random.nextDouble(),y=p.getY()+switch(s.getValue(HEIGHT)){
            case 0->.24;case 1->.59;default->1.025;},z=p.getZ()+.27+.46*random.nextDouble();
        level.addParticle(random.nextInt(6)==0?ParticleTypes.CAMPFIRE_COSY_SMOKE:ParticleTypes.LARGE_SMOKE,
            x,y,z,.004,.046,.006);
        if(random.nextBoolean())level.addParticle(ParticleTypes.ASH,x,y,z,0,.03,0);
    }
    static int material(BlockState s){
        String key=BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
        if(key.contains("glass"))return 3;
        if(s.getBlock() instanceof PowerBlock || key.contains("copper") || key.contains("iron") ||
                key.contains("steel") || key.contains("composite") || key.contains("blast"))return 2;
        if(key.contains("planks") || key.contains("log") || key.contains("wood") || key.contains("stem") ||
                key.contains("wool") || key.contains("timber") || key.contains("cladding"))return 1;
        return 0;
    }
    static BlockState wreck(ServerLevel w,BlockPos pos,BlockState original,UUID operation){
        BlockState air=Blocks.AIR.defaultBlockState();
        if(Dissolve.trim(original.getBlock()) || !Dissolve.loaded(w,pos.below()))return air;
        var below=w.getBlockState(pos.below());
        boolean pier=below.getBlock() instanceof Rubble && below.getValue(HEIGHT)==2;
        // Never place a pile on top of a future victim, an inventory, falling
        // material or a non-solid support. A second course can stand on a pier.
        if(!pier && (below.hasBlockEntity() || below.getBlock() instanceof FallingBlock ||
                BuildLedger.get(w,pos.below())!=null || !below.isFaceSturdy(w,pos.below(),Direction.UP)))return air;
        long seed=net.minecraft.util.Mth.getSeed(pos)^operation.getLeastSignificantBits();
        var random=RandomSource.create(seed);
        int material=material(original),profile=0;
        boolean machine=original.getBlock() instanceof PowerBlock;
        boolean wall=!machine && material!=3 && original.isCollisionShapeFullBlock(w,pos);
        if(!wall){
            if(pier || random.nextInt(100)<(machine?24:60))return air;
        }else if(pier){
            var foot=w.getBlockState(pos.below(2));
            boolean upright=!(foot.getBlock() instanceof Rubble);
            profile=upright && random.nextInt(100)<45?2:random.nextBoolean()?0:1;
        }
        else{
            boolean stack=BuildLedger.get(w,pos.above())!=null;
            int roll=random.nextInt(100);
            if(roll<(stack?15:44))return air;
            profile=stack && roll>=63?2:stack && roll>=39?1:0;
        }
        Direction facing=Direction.from2DDataValue(random.nextInt(4));
        return FrostBases.RUBBLE.get().defaultBlockState().setValue(MATERIAL,material)
            .setValue(Equipment.FACING,facing).setValue(HEIGHT,profile)
            .setValue(HOT,material!=3 && (machine || random.nextInt(3)==0));
    }
}
