package frostdeath;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.*;

/** A disposable access point. No inventory, owner, UUID or block entity is sent with the chunk. */
final class Cairn extends Block {
    private static final VoxelShape OUTLINE=Shapes.or(box(1,0,1,15,5,15),box(3,5,3,13,16,13));
    static final net.minecraft.world.level.block.state.properties.BooleanProperty SACK=
        net.minecraft.world.level.block.state.properties.BooleanProperty.create("sack");
    static final net.minecraft.world.level.block.state.properties.BooleanProperty DISPATCH=
        net.minecraft.world.level.block.state.properties.BooleanProperty.create("dispatch");
    private static final VoxelShape TIED=Shapes.or(box(.75,0,5,11,12.4,15.5),box(6.6,0,.7,15.8,15.6,8.5));
    @Override protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<Block,BlockState> builder){
        builder.add(SACK,DISPATCH);
    }
    Cairn(){
        super(Properties.of().strength(.35f,.7f).sound(SoundType.DEEPSLATE).noCollission().noOcclusion()
            .lightLevel(s->s.getValue(SACK)?0:9).noLootTable().replaceable().pushReaction(PushReaction.DESTROY));
        registerDefaultState(defaultBlockState().setValue(SACK,false).setValue(DISPATCH,false));
    }
    @Override protected VoxelShape getShape(BlockState state,BlockGetter world,BlockPos pos,CollisionContext ctx){return state.getValue(SACK)?box(2,0,2,14,12.8,13.2):state.getValue(DISPATCH)?TIED:OUTLINE;}
    @Override protected void onPlace(BlockState state,Level world,BlockPos pos,BlockState old,boolean moving){
        if(!world.isClientSide)world.scheduleTick(pos,this,80);
    }
    @Override protected void tick(BlockState state,ServerLevel world,BlockPos pos,RandomSource random){
        var service=FrostDeath.current;
        if(service==null)return;
        if(world!=service.server.overworld()||service.ledger.at(pos)==null||!Sites.ground(world,pos)&&!state.getValue(SACK))
            world.removeBlock(pos,false);
        else{
            var record=service.ledger.at(pos);
            if(state.getValue(DISPATCH)!=(Dispatch.phase(record)==Dispatch.READY)||state.getValue(SACK)!=Dispatch.ground(record))
                Sites.mark(world,record);
            world.scheduleTick(pos,this,100);
        }
    }
}
