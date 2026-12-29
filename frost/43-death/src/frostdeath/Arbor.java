package frostdeath;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.*;

/** Solid support under the animated trim. The gauge and compartments have
 * their own outlines, but never an inventory, redstone output or drops. */
final class Arbor extends Block {
    enum Part implements StringRepresentable {
        PRESS("press"), HEAD("head"), TRAY("tray");
        private final String key;
        Part(String key){this.key=key;}
        public String getSerializedName(){return key;}
    }
    static final EnumProperty<Part> PART=EnumProperty.create("part",Part.class);
    static final DirectionProperty FACE=BlockStateProperties.HORIZONTAL_FACING;
    private static final VoxelShape FRAME=box(.7,0,.7,15.3,16,15.3);
    private static final VoxelShape[] HEAD=new VoxelShape[4],TRAY=new VoxelShape[4];
    static {
        for(Direction d:Direction.Plane.HORIZONTAL){
            int k=d.get2DDataValue();
            HEAD[k]=oriented(d,.51,0,2.02,15.49,4.35,12.41);
            TRAY[k]=Shapes.or(oriented(d,.01,0,1.3,15.99,3.7,15.4),
                oriented(d,.05,3.7,1.28,15.95,6.11,2.94));
        }
    }
    private static VoxelShape oriented(Direction d,double ax,double ay,double az,double bx,double by,double bz){
        return switch(d){
            case NORTH->box(16-bx,ay,16-bz,16-ax,by,16-az);
            case WEST->box(16-bz,ay,ax,16-az,by,bx);
            case EAST->box(az,ay,16-bx,bz,by,16-ax);
            default->box(ax,ay,az,bx,by,bz);
        };
    }
    Arbor(){
        super(Properties.of().strength(-1f,3600000f).noOcclusion().noLootTable()
            .sound(SoundType.METAL).pushReaction(PushReaction.BLOCK));
        registerDefaultState(defaultBlockState().setValue(FACE,Direction.SOUTH).setValue(PART,Part.PRESS));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){
        builder.add(FACE,PART);
    }
    @Override protected BlockState rotate(BlockState state,Rotation rotation){
        return state.setValue(FACE,rotation.rotate(state.getValue(FACE)));
    }
    static boolean has(BlockState state,Part piece){
        return state.is(FrostDeath.PRESS.get())&&state.getValue(PART)==piece;
    }
    @Override protected VoxelShape getShape(BlockState state,BlockGetter world,BlockPos pos,CollisionContext ctx){
        int k=state.getValue(FACE).get2DDataValue();
        return switch(state.getValue(PART)){
            case PRESS->FRAME;
            case HEAD->HEAD[k];
            case TRAY->TRAY[k];
        };
    }
}
