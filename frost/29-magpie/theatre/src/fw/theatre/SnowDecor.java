package fw.theatre;

import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Registered exactly once by Theatre. One non-ticking anchor per prop; empty
 * collision proxies have no persistent data, timers, handlers or tickers. */
public final class SnowDecor {
    private static final String MOD="frosttheatre";
    private static final DeferredRegister<Block> BLOCKS=DeferredRegister.create(Registries.BLOCK,MOD);
    private static final DeferredRegister<BlockEntityType<?>> TYPES=DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE,MOD);
    private static final DeferredHolder<Block,Anchor> ANCHOR=BLOCKS.register("stage_prop",Anchor::new);
    private static final DeferredHolder<Block,Rope> ROPE=BLOCKS.register("rope_guard",Rope::new);
    private static final DeferredHolder<Block,Cell> CELL=BLOCKS.register("prop_cell",Cell::new);
    private static final DeferredHolder<BlockEntityType<?>,BlockEntityType<Prop>> TYPE=TYPES.register("stage_prop",
            ()->BlockEntityType.Builder.of(Prop::new,ANCHOR.get()).build(null));
    private static final int FLAGS=Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE;
    private static final IntegerProperty INDEX=IntegerProperty.create("cell",0,SnowCollision.TOTAL-1);
    public static void register(IEventBus mod){BLOCKS.register(mod);TYPES.register(mod);}
    static BlockEntityType<Prop> type(){return TYPE.get();}

    /** Feet are placed at block bottom center. Yaw 0,90,180,-90 = south,west,north,east. */
    public static boolean place(ServerLevel level,BlockPos feet,String id,int yaw,float scale){
        SnowRig rig=Objects.requireNonNull(SnowRig.find(id),"Unknown prop: "+id);
        if(yaw%90!=0||!Float.isFinite(scale)||scale<=0||scale>4)
            throw new IllegalArgumentException("Invalid placement "+id+" yaw="+yaw+" scale="+scale);
        int turn=Math.floorMod(yaw/90,4);
        var here=level.getBlockState(feet);
        if(here.is(ANCHOR.get()) && level.getBlockEntity(feet) instanceof Prop existing){
            if(existing.rig==rig&&existing.turn==turn&&existing.scale==scale){
                existing.installCells(level);
                return true; // do not reset saved motion
            }
            return false;
        }
        // Never clear masonry, inventory blocks or a neighbouring anchor.
        if(!here.isAir()&&!here.is(CELL.get()))return false;
        if(here.is(CELL.get())){
            com.mojang.logging.LogUtils.getLogger().warn("SNOW_PROP_CONFLICT model={} base={} covers proxy of {}",
                rig.code,feet,origin(level,feet));
        }
        if(!level.setBlock(feet,ANCHOR.get().defaultBlockState(),FLAGS))return false;
        if(!(level.getBlockEntity(feet) instanceof Prop prop))throw new IllegalStateException("Missing prop "+id);
        prop.configure(rig,turn,scale);
        String start=rig.motion();
        if(rig.code.equals("04_03"))start="drop_return";
        prop.motion=rig.clips.get(start);
        long phase=prop.motion==null?0:prop.motion.repeats()?
            Math.floorMod(feet.asLong()^(feet.asLong()>>19),(int)Math.ceil(prop.motion.ticks())):100;
        prop.since=level.getGameTime()-phase;
        prop.installCells(level);
        prop.sync();
        return true;
    }

    /** One update at cue time. Non-looping clips retain their final pose. Empty name restores rest. */
    public static boolean play(ServerLevel level,BlockPos feet,String clip){
        if(!level.isLoaded(feet)||!(level.getBlockEntity(feet) instanceof Prop p)||p.rig==null)return false;
        SnowRig.Clip chosen=p.rig.clips.get(clip);
        if(chosen==null&&!clip.isEmpty())return false;
        if(chosen==p.motion && (chosen==null||chosen.repeats()))return true;
        p.motion=chosen;
        p.since=level.getGameTime();
        p.sync();
        return true;
    }

    /** Saved clip is both the shutter state and animation clock. Reload never
     * replays the cue. A late chunk packet includes the current start tick. */
    public static boolean project(ServerLevel level,BlockPos feet,boolean on,boolean animate){
        if(!level.isLoaded(feet)||!(level.getBlockEntity(feet) instanceof Prop p)
                ||p.rig==null||!p.rig.code.equals("02_03"))return false;
        var active=p.rig.clips.get("power_on");
        var inactive=p.rig.clips.get("power_off");
        if(active==null||inactive==null)return false;
        if(on==(p.motion==active)&&animate)return true;
        // Match the iris aperture when the operator leaves mid-beat. Reversing
        // a partly lit projector must never flash one frame at full brightness.
        long elapsed=0;
        SnowRig.Clip chosen=on?active:inactive;
        if(animate&&(p.motion==active||p.motion==inactive)){
            double phase=Math.clamp(p.age(0)/p.motion.ticks(),0.,1.);
            elapsed=Math.round((1-phase)*chosen.ticks());
        }
        p.motion=on?active:(animate?inactive:null);
        p.since=level.getGameTime()-(animate?elapsed:100);
        p.sync();
        return true;
    }

    static BlockPos origin(BlockPos pos,int n){
        return pos.offset(-SnowCollision.dx(n),-SnowCollision.dy(n),-SnowCollision.dz(n));
    }
    /** Resolves a hit on any physical part of the object to its single feet block. */
    public static BlockPos origin(Level level,BlockPos pos){
        var s=level.getBlockState(pos);
        return s.getBlock() instanceof Cell?origin(pos,s.getValue(INDEX)):pos;
    }

    public static final class Prop extends BlockEntity {
        SnowRig rig;
        StageCache cache;
        SnowCollision collision;
        int turn;
        float scale=1;
        SnowRig.Clip motion;
        long since;
        int bill,shutters;
        AABB bounds;
        Prop(BlockPos pos,BlockState state){
            super(type(),pos,state);
            bounds=new AABB(pos);
        }
        void configure(SnowRig model,int rotation,float size){
            if(rig==model&&turn==rotation&&scale==size)return;
            rig=model;turn=rotation;scale=size;
            collision=new SnowCollision(model,rotation,size);
            double radius=model.extent*size;
            if(model.code.equals("02_03"))radius=Math.max(radius,throwLength()+1);
            bounds=new AABB(.5-radius,-.25,.5-radius,.5+radius,model.height*size+radius,.5+radius).move(worldPosition);
        }
        double throwLength(){
            return worldPosition.getY()>=36 ? 7 : 8;
        }
        private BlockPos cell(int n){
            return worldPosition.offset(SnowCollision.dx(n),SnowCollision.dy(n),SnowCollision.dz(n));
        }
        void installCells(ServerLevel level){
            for(int n:collision.slots)if(n!=SnowCollision.ROOT){
                BlockPos pos=cell(n);
                BlockState state=level.getBlockState(pos);
                if(state.isAir()){
                    level.setBlock(pos,CELL.get().defaultBlockState().setValue(INDEX,n),FLAGS);
                }else if(!state.is(CELL.get())||state.getValue(INDEX)!=n){
                    com.mojang.logging.LogUtils.getLogger().warn("SNOW_PROP_CONFLICT model={} base={} cell={} occupied by {}",
                        rig.code,worldPosition,pos,state);
                }
            }
        }
        void releaseCells(ServerLevel level){
            if(collision==null)return;
            for(int n:collision.slots)if(n!=SnowCollision.ROOT){
                BlockPos pos=cell(n);
                if(!level.isLoaded(pos))continue;
                BlockState s=level.getBlockState(pos);
                if(s.getBlock() instanceof Cell && s.getValue(INDEX)==n)
                    level.setBlock(pos,Blocks.AIR.defaultBlockState(),FLAGS);
            }
        }
        void sync(){
            setChanged();
            level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),Block.UPDATE_CLIENTS);
        }
        double age(float partial){return level==null?0:(level.getGameTime()-since)+(double)partial;}
        private void write(CompoundTag tag){
            if(rig==null)return;
            if(bill!=0)tag.putInt("Playbill",bill);
            if(shutters!=0)tag.putInt("Shutters",shutters);
            tag.putString("Model",rig.id);tag.putInt("Turn",turn);tag.putFloat("Scale",scale);
            tag.putString("Clip",motion==null?"":motion.name());tag.putLong("Since",since);
        }
        @Override protected void saveAdditional(CompoundTag tag,HolderLookup.Provider access){
            super.saveAdditional(tag,access);
            write(tag);
            if(cache!=null)cache.save(tag,access);
        }
        @Override protected void loadAdditional(CompoundTag tag,HolderLookup.Provider access){
            super.loadAdditional(tag,access);
            SnowRig model=SnowRig.find(tag.getString("Model"));
            float size=tag.getFloat("Scale");
            if(model==null||!(size>0&&size<=4))return;
            configure(model,tag.getInt("Turn")&3,size);
            motion=rig.clips.get(tag.getString("Clip"));
            since=tag.getLong("Since");
            bill=tag.getInt("Playbill");
            shutters=tag.getInt("Shutters")&3;
            if(tag.contains("StageInventory",10)){
                cache=StageCache.read(this,tag,access);
                motion=null; // No surviving viewers on a new chunk load.
            }
        }
        @Override public CompoundTag getUpdateTag(HolderLookup.Provider access){
            var tag=new CompoundTag();write(tag);return tag;
        }
        @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){
            return ClientboundBlockEntityDataPacket.create(this);
        }
    }

    private abstract static class Fixture extends Block {
        Fixture(){
            super(Properties.of().noOcclusion().dynamicShape().noLootTable().noTerrainParticles()
                    .strength(-1,3600000).pushReaction(PushReaction.BLOCK).forceSolidOff()
                    .isSuffocating((s,l,p)->false).isViewBlocking((s,l,p)->false).isValidSpawn((s,l,p,t)->false));
        }
        @Override protected RenderShape getRenderShape(BlockState state){return RenderShape.INVISIBLE;}
        @Override protected VoxelShape getBlockSupportShape(BlockState s,BlockGetter view,BlockPos pos){return Shapes.empty();}
        @Override protected VoxelShape getOcclusionShape(BlockState s,BlockGetter view,BlockPos pos){return Shapes.empty();}
        @Override protected VoxelShape getShape(BlockState s,BlockGetter view,BlockPos pos,CollisionContext ctx){
            return shape(s,view,pos,true);
        }
        @Override protected VoxelShape getCollisionShape(BlockState s,BlockGetter view,BlockPos pos,CollisionContext ctx){
            return shape(s,view,pos,false);
        }
        private VoxelShape shape(BlockState s,BlockGetter view,BlockPos pos,boolean outline){
            int n=this instanceof Cell?s.getValue(INDEX):SnowCollision.ROOT;
            var feet=n==SnowCollision.ROOT?pos:origin(pos,n);
            if(!(view instanceof Level level)||!level.isLoaded(feet))return Shapes.empty();
            if(level.getBlockEntity(feet) instanceof Prop prop&&prop.collision!=null&&(outline||!prop.collision.outlineOnly))
                return prop.collision.shape(n,prop.motion,prop.age(0));
            return Shapes.empty();
        }
    }
    /** A real, narrow balustrade on the stair pitches, drawn by the static chunk mesh.
     * The top rope joins the underlying fence. No invisible full cube or block entity. */
    private static final class Rope extends Block {
        private static final net.minecraft.world.level.block.state.properties.EnumProperty<net.minecraft.core.Direction.Axis> AXIS=
                net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_AXIS;
        private static final VoxelShape X=Block.box(0,0,6,16,14,10),Z=Block.box(6,0,0,10,14,16);
        Rope(){
            super(Properties.of().noOcclusion().noLootTable().noTerrainParticles().strength(-1,3600000)
                    .pushReaction(PushReaction.BLOCK).forceSolidOff().isSuffocating((s,l,p)->false)
                    .isViewBlocking((s,l,p)->false).isValidSpawn((s,l,p,t)->false));
        }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){
            builder.add(AXIS);
        }
        @Override protected VoxelShape getShape(BlockState s,BlockGetter view,BlockPos pos,CollisionContext ctx){
            return s.getValue(AXIS)==net.minecraft.core.Direction.Axis.X?X:Z;
        }
    }
    private static final class Cell extends Fixture {
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){
            builder.add(INDEX);
        }
    }
    private static final class Anchor extends Fixture implements EntityBlock {
        @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state){return new Prop(pos,state);}
        @Override protected void onRemove(BlockState old,Level level,BlockPos pos,BlockState next,boolean piston){
            if(level instanceof ServerLevel server&&!old.is(next.getBlock())&&!server.restoringBlockSnapshots
                    &&level.getBlockEntity(pos) instanceof Prop prop)prop.releaseCells(server);
            super.onRemove(old,level,pos,next,piston);
        }
    }
    private SnowDecor(){}
}
