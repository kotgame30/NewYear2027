
package groundwork;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.saveddata.SavedData;

final class BathHouse {
    static final UUID YETI_ID=UUID.fromString("6b7981ec-a013-4f16-80cc-c995c65ea344");
    static final BlockPos SEAT=new BlockPos(1659,65,-1567);
    private static final String DATA="frost_banya_v1";
    private static final String WARM_AT="FrostBanyaNextWarmth";
    private static final Factory FACTORY=new Factory();
    private static final class State extends SavedData{
        boolean built;
        static State load(CompoundTag tag,HolderLookup.Provider lookup){
            var s=new State();s.built=tag.getBoolean("built");return s;
        }
        @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider lookup){tag.putBoolean("built",built);return tag;}
    }
    private static final class Factory{
        final SavedData.Factory<State> values=new SavedData.Factory<>(State::new,State::load);
    }
    private static BlockPos p(int u,int v,int h){return new BlockPos(1655-v,65+h,-1569+u);}
    private static final BlockPos HEARTH=p(-2,2,0), SIGN=p(0,-4,2);
    private static void place(Map<BlockPos,BlockState> map,BlockPos pos,Block block){map.put(pos,block.defaultBlockState());}
    private static boolean ground(BlockState state){
        return state.is(Blocks.GRASS_BLOCK)||state.is(Blocks.DIRT)||state.is(Blocks.PODZOL)
            ||state.is(Blocks.COARSE_DIRT)||state.is(Blocks.ROOTED_DIRT)||state.is(Blocks.STONE)
            ||state.is(Blocks.GRAVEL)||state.is(Blocks.SNOW_BLOCK)||state.is(Blocks.STONE_BRICKS);
    }
    private static boolean natural(BlockState b,int y){
        return b.isAir()||b.is(Blocks.SNOW)||b.getBlock() instanceof LeavesBlock||b.getBlock() instanceof BushBlock
            ||b.is(Blocks.POWDER_SNOW)||(y<=64&&ground(b))
            ||net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(b.getBlock()).toString().equals("windswept:pinecone");
    }
    private static Map<BlockPos,BlockState> plan(){
        var m=new LinkedHashMap<BlockPos,BlockState>();
        for(int u=-4;u<=4;u++)for(int v=-3;v<=3;v++){
            place(m,p(u,v,-2),Blocks.COBBLESTONE);
            place(m,p(u,v,-1),Blocks.SPRUCE_PLANKS);
            for(int h=0;h<=3;h++){
                boolean corner=Math.abs(u)==4&&Math.abs(v)==3;
                boolean wall=Math.abs(u)==4||Math.abs(v)==3;
                place(m,p(u,v,h),corner?Blocks.STRIPPED_DARK_OAK_LOG:wall?(h==0?Blocks.DARK_OAK_PLANKS:Blocks.SPRUCE_PLANKS):Blocks.AIR);
            }
        }
        for(int u=-4;u<=4;u++)for(int v=-6;v<=-4;v++){
            place(m,p(u,v,-1),Blocks.SPRUCE_PLANKS);
            for(int h=0;h<=3;h++)place(m,p(u,v,h),Blocks.AIR);
        }
        for(int u:new int[]{-4,4}){
            place(m,p(u,-6,-2),Blocks.COBBLESTONE);
            for(int h=0;h<=3;h++)place(m,p(u,-6,h),Blocks.STRIPPED_SPRUCE_LOG);
            for(int v=-5;v<=-4;v++)m.put(p(u,v,0),Blocks.SPRUCE_FENCE.defaultBlockState().setValue(FenceBlock.EAST,true).setValue(FenceBlock.WEST,true));
            m.put(p(u==4?3:-3,-6,2),Blocks.LANTERN.defaultBlockState());
        }
        for(int v=-6;v<=4;v++)for(int u=-5;u<=5;u++){
            if(u==5&&v>=0)continue; // tuck the rear eave against existing pines
            int h=4+(5-Math.abs(u))/2;
            if(v==-3||v==3)for(int j=4;j<h;j++)place(m,p(u,v,j),Blocks.STRIPPED_SPRUCE_LOG);
            place(m,p(u,v,h),Math.abs(u)==5||v==-6||v==4?Blocks.DARK_OAK_PLANKS:Blocks.SPRUCE_PLANKS);
            if((Math.abs(u)+v+8)%3!=0)m.put(p(u,v,h+1),Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS,(Math.abs(v)+Math.abs(u))%2+1));
        }
        for(int u=-1;u<=1;u++)m.put(p(u,-7,-1),Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING,Direction.WEST));
        for(int h=0;h<2;h++)m.put(p(0,-3,h),Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING,Direction.EAST)
            .setValue(DoorBlock.HALF,h==0?DoubleBlockHalf.LOWER:DoubleBlockHalf.UPPER));
        for(int u:new int[]{-2,2}){
            m.put(p(u,-3,1),Blocks.GLASS_PANE.defaultBlockState().setValue(IronBarsBlock.NORTH,true).setValue(IronBarsBlock.SOUTH,true));
        }
        for(int v:new int[]{-1,1}){
            m.put(p(4,v,1),Blocks.GLASS_PANE.defaultBlockState().setValue(IronBarsBlock.EAST,true).setValue(IronBarsBlock.WEST,true));
        }
        for(int v=-1;v<=2;v++)m.put(p(3,v,0),Blocks.SPRUCE_SLAB.defaultBlockState());
        for(int v=0;v<=2;v++)place(m,p(2,v,0),Blocks.SPRUCE_STAIRS);
        for(int u=1;u<=3;u++)m.put(p(u,-4,0),Blocks.SPRUCE_SLAB.defaultBlockState());
        m.put(p(-2,-4,0),Blocks.CAULDRON.defaultBlockState());
        m.put(p(-1,1,3),Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING,true));
        place(m,p(-1,1,4),Blocks.SPRUCE_PLANKS);
        place(m,HEARTH.below(),Blocks.HAY_BLOCK);
        place(m,HEARTH,Blocks.CAMPFIRE);
        for(int h=1;h<=8;h++){
            place(m,p(-2,2,h),Blocks.AIR);
            for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){
                if(h==1&&d[1]==-1)continue;
                place(m,p(-2+d[0],2+d[1],h),h<4?Blocks.COBBLESTONE:Blocks.DEEPSLATE_BRICKS);
            }
        }
        place(m,p(-2,2,9),Blocks.AIR);
        m.put(SIGN,Blocks.SPRUCE_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING,Direction.EAST));
        return m;
    }
    static boolean ensure(ServerLevel level){
        level.getChunkAt(SEAT);
        if(!level.areEntitiesLoaded(ChunkPos.asLong(SEAT)))return false;
        var state=level.getDataStorage().computeIfAbsent(FACTORY.values,DATA);
        if(!state.built){
            var plan=plan();
            for(var entry:plan.entrySet()){
                var pos=entry.getKey();
                if(Groundwork.protects(level,pos)||level.getBlockEntity(pos)!=null)
                    throw new IllegalStateException("Bath meets a protected block: "+pos);
                var existing=level.getBlockState(pos);
                if(!existing.equals(entry.getValue())&&!natural(existing,pos.getY()))
                    throw new IllegalStateException("Bath site is not empty: "+pos+" "+existing);
            }
            plan.forEach((pos,block)->level.setBlock(pos,block,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE));
            if(level.getBlockEntity(SIGN) instanceof SignBlockEntity sign){
                var text=sign.getFrontText().setMessage(1,Component.literal("Баня Йети")).setMessage(2,Component.literal("Дверь открыта"));
                sign.setText(text,true);sign.setChanged();
            }
            state.built=true;state.setDirty();
        }
        var found=level.getEntity(YETI_ID);
        if(found==null){
            var yeti=YetiBanschik.TYPE.get().create(level);
            if(yeti==null)throw new IllegalStateException("Yeti entity could not be made");
            yeti.setUUID(YETI_ID);
            yeti.setCustomName(Component.literal("Йети-банщик"));
            yeti.moveTo(1659.76,65,-1566.5,-90,0);
            if(!level.addFreshEntity(yeti))throw new IllegalStateException("Yeti spawn rejected");
        }else if(!(found instanceof YetiBanschik))throw new IllegalStateException("Conflicting Yeti UUID");
        System.out.printf("FROST BANYA READY seat=%s fire=%s door=%s%n",SEAT,HEARTH,p(0,-3,0));
        return true;
    }

    static boolean sit(net.minecraft.server.level.ServerPlayer player,BlockPos pos){
        var level=player.serverLevel();
        if(pos.getY()!=65||pos.getZ()!=-1566||pos.getX()<1653||pos.getX()>1656||
           player.isSpectator()||player.isPassenger()||player.isShiftKeyDown()||!player.getMainHandItem().isEmpty()||
           player.distanceToSqr(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5)>20.25||
           !level.getBlockState(pos).is(Blocks.SPRUCE_SLAB)||!level.isEmptyBlock(pos.above()))return false;
        if(!level.getEntitiesOfClass(BathSeat.class,new net.minecraft.world.phys.AABB(pos),Entity->true).isEmpty())return false;
        var seat=BathSeat.TYPE.get().create(level);
        if(seat==null)return false;
        seat.moveTo(pos.getX()+.5,65.48,pos.getZ()+.5,180,0);
        if(!level.addFreshEntity(seat))return false;
        if(!player.startRiding(seat,true)){seat.discard();return false;}
        player.displayClientMessage(Component.literal("На полке тепло. Shift — встать."),true);
        if(Boolean.getBoolean("frost.previewTrace"))System.out.println("FROST BANYA SEATED");
        return true;
    }

    static void warmth(ServerLevel level){
        long now=level.getGameTime();
        if(now%20!=0||!level.hasChunkAt(HEARTH))return;
        var fire=level.getBlockState(HEARTH);
        if(!fire.is(Blocks.CAMPFIRE)||!fire.getValue(CampfireBlock.LIT))return;
        for(var player:level.players()){
            if(player.isSpectator()||player.getX()<1652.9||player.getX()>1657.85||player.getZ()<-1572.4||
               player.getZ()>-1565.6||player.getY()<64.9||player.getY()>67.1||
               now<player.getPersistentData().getLong(WARM_AT))continue;
            player.getPersistentData().putLong(WARM_AT,now+1800);
            if(!player.hasEffect(MobEffects.REGENERATION))player.addEffect(new MobEffectInstance(MobEffects.REGENERATION,120,0));
            player.displayClientMessage(Component.literal("Тепло бани"),true);
            level.sendParticles(ParticleTypes.CLOUD,player.getX(),player.getY()+.18,player.getZ(),4,.3,.14,.3,.012);
            if(Boolean.getBoolean("frost.previewTrace"))System.out.println("FROST BANYA WARMTH");
        }
    }
}
