package fw.beast;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityMobGriefingEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/** R13 workshop routes, from workshops/sites.py and Hut.outside. Only the two
 * broken fence sections out in each yard are weak. Never the posts or houses. */
@EventBusSubscriber(modid="frostbestiary")
public final class HuntLandmarks extends SavedData {
    private record Yard(int x,int y,int z,int quarter,int side,int front){
        BlockPos at(int u,int v,int height){
            for(int i=0;i<quarter;i++){int temp=u;u=-v;v=temp;}
            return new BlockPos(x+u,y+height,z+v);
        }
    }
    private static final Yard[] yards={
        new Yard(-632,68,-3944,2,1,6),new Yard(552,79,-3704,3,-1,6),
        new Yard(2376,103,-3864,0,-1,6),new Yard(3192,63,-3672,3,-1,5),
        new Yard(-520,64,-1768,0,1,5),new Yard(872,78,-2296,3,1,6),
        new Yard(2456,68,-1720,2,1,6),new Yard(3960,66,-1848,1,1,6),
        new Yard(-120,66,-280,3,-1,6),new Yard(984,67,600,1,-1,6),
        new Yard(2600,96,-584,2,-1,5),new Yard(2904,69,216,0,-1,6)
    };
    private static final Map<BlockPos,Yard> breakable=new HashMap<>();
    static {
        for(Yard y:yards)for(int i=4;i<=5;i++)breakable.put(y.at(i*y.side,y.front,1),y);
    }
    static Vec3 post(Mob m,int index){
        if(m.level().dimension()!=Level.OVERWORLD)return null;
        for(Yard y:yards){
            BlockPos center=y.at(0,0,0);
            if(!center.closerThan(m.blockPosition(),29))continue;
            BlockPos dest=y.at(6*Math.floorMod(index,3)-6,y.front+2,1);
            if(m.level().hasChunkAt(dest)&&!Bestiary.protectedAt((ServerLevel)m.level(),dest))
                return Vec3.atBottomCenterOf(dest);
        }
        return null;
    }
    // A replacement spruce fence at a broken site belongs to the player. Keep
    // this small exception list across restarts. No region files are scanned.
    private final Set<Long> changed=new HashSet<>();
    private static final SavedData.Factory<HuntLandmarks> FACTORY=new SavedData.Factory<>(
        HuntLandmarks::new,(tag,registry)->{
            var data=new HuntLandmarks();
            for(long id:tag.getLongArray("retired"))if(breakable.containsKey(BlockPos.of(id)))data.changed.add(id);
            return data;
        });
    private static HuntLandmarks get(ServerLevel l){
        return l.getDataStorage().computeIfAbsent(FACTORY,"frostbestiary_fences");
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider registry){
        tag.putLongArray("retired",changed.stream().mapToLong(Long::longValue).toArray());
        return tag;
    }
    static void retire(LevelAccessor level,BlockPos pos){
        if(!(level instanceof ServerLevel l)||l.dimension()!=Level.OVERWORLD||!breakable.containsKey(pos))return;
        HuntLandmarks d=get(l);
        if(d.changed.add(pos.asLong()))d.setDirty();
    }
    @SubscribeEvent public static void place(BlockEvent.EntityPlaceEvent e){
        retire(e.getLevel(),e.getPos());
        if(e instanceof BlockEvent.EntityMultiPlaceEvent multi)
            for(var snap:multi.getReplacedBlockSnapshots())retire(e.getLevel(),snap.getPos());
    }
    @SubscribeEvent public static void remove(BlockEvent.BreakEvent e){
        retire(e.getLevel(),e.getPos());
    }
    // Keep the explosion against entities and the standard death path, but
    // disable terrain damage and the vanilla Enderman's stray block pickup.
    @SubscribeEvent public static void terrain(EntityMobGriefingEvent e){
        if(!(e.getEntity() instanceof Mob mob)||!(mob.level() instanceof ServerLevel))return;
        String kind=Bestiary.kind(mob);
        if("blizzard".equals(kind)||"mimic".equals(kind))e.setCanGrief(false);
    }
    static boolean weak(ServerLevel l,BlockPos pos,BlockState block){
        if(l.dimension()!=Level.OVERWORLD||block.hasBlockEntity()||!block.getFluidState().isEmpty())return false;
        if(block.is(BlockTags.LEAVES)&&block.getBlock() instanceof LeavesBlock)
            return !block.getValue(LeavesBlock.PERSISTENT);
        if(!block.is(Blocks.SPRUCE_FENCE)||!Wilds.campaign(l))return false;
        Yard y=breakable.get(pos);
        if(y==null || get(l).changed.contains(pos.asLong()))return false;
        BlockPos hitch=y.at(y.side*6,y.front,1);
        BlockPos over=pos.above();
        return l.hasChunkAt(hitch)&&l.getBlockState(hitch).is(Blocks.COBBLESTONE_WALL)
            &&(l.getBlockState(over).isAir()||l.getBlockState(over).is(Blocks.SNOW));
    }
}
