package fw.wander;

import java.lang.reflect.*;
import java.nio.file.Files;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.util.FakePlayer;
import groundwork.Integrated;

/** R13 campaign boundary. Consult the live claims and the actual match clock.
 * No biome injection, no chunk tickets, no changes to any blocks. */
final class Frontier {
    private static final Map<ServerLevel,Boolean> ACTIVE=new WeakHashMap<>();
    static boolean campaign(ServerLevel l){
        if(l.dimension()!=Level.OVERWORLD)return false;
        return ACTIVE.computeIfAbsent(l,key->{
            var marker=key.getServer().getWorldPath(LevelResource.ROOT).resolve("fjord.campaign");
            try{return Files.isRegularFile(marker)&&Files.readString(marker).strip().equals("fjord-v1");}
            catch(java.io.IOException e){Wanderers.LOG.error("Unreadable campaign marker",e);return false;}
        });
    }
    // Same read-only FrostBases service used by FrostEye's camp placement check.
    // These members are package-private in the installed campaign.
    private static final class Claims {
        Method lookup,at,reserved,protectedPlayer;
        Field store;
        boolean failed;
        Claims(){
            try{
                var service=Class.forName("frostbases.ShelterService");
                lookup=service.getDeclaredMethod("forLevel",Level.class);
                store=service.getDeclaredField("store");
                at=store.getType().getDeclaredMethod("at",BlockPos.class);
                reserved=service.getDeclaredMethod("reserved",BlockPos.class);
                protectedPlayer=service.getDeclaredMethod("protectedPlayer",ServerPlayer.class);
                for(AccessibleObject member:List.of(lookup,at,store,reserved,protectedPlayer))member.setAccessible(true);
            }catch(ReflectiveOperationException|RuntimeException e){fail(e);}
        }
        void fail(Exception e){
            if(!failed)Wanderers.LOG.error("FrostBases bridge unavailable, roaming encounters suspended",e);
            failed=true;
        }
        boolean protectedAt(ServerLevel w,BlockPos pos,ServerPlayer player){
            if(failed)return true;
            try{
                var s=lookup.invoke(null,w);
                if(s==null)return true;
                if(player!=null&&(boolean)protectedPlayer.invoke(s,player))return true;
                return (boolean)reserved.invoke(s,pos)||at.invoke(store.get(s),pos)!=null;
            }catch(ReflectiveOperationException|RuntimeException e){fail(e);return true;}
        }
    }
    private static final Claims CLAIMS=new Claims();
    static boolean restricted(ServerLevel w,BlockPos p){
        if(!w.getWorldBorder().isWithinBounds(p)||w.getWorldBorder().getDistanceToBorder(p.getX()+.5,p.getZ()+.5)<5)return true;
        if(!campaign(w))return false;
        return landmark(w,p)||CLAIMS.protectedAt(w,p,null);
    }
    static boolean landmark(ServerLevel w,BlockPos p){
        int x=p.getX(),z=p.getZ();
        // Keep a margin around the four whole encounter sites, including buried approaches.
        var start=w.getSharedSpawnPos();
        return Math.hypot(x-start.getX(),z-start.getZ())<198||
            x>=3736&&x<=4230&&z>=-348&&z<=32 ||
            x>=-515&&x<=-239&&z>=-3476&&z<=-3204 ||
            x>=2036&&x<=2347&&z>=-2931&&z<=-2625 ||
            x>=-209&&x<=277&&z>=500&&z<=1002;
    }
    static boolean player(ServerPlayer p){
        if(!p.isAlive()||p.isRemoved()||p.isCreative()||p.isSpectator()||p instanceof FakePlayer||
           p.isSleeping()||p.connection==null||p.isChangingDimension())return false;
        var w=p.serverLevel();
        if(!campaign(w))return true; // explicit operator summons on a separate test map
        return !Integrated.freezes(w)&&Integrated.questAvailable(p)&&!landmark(w,p.blockPosition())
            &&!CLAIMS.protectedAt(w,p.blockPosition(),p);
    }
    static boolean loaded(ServerLevel w,BlockPos p,int margin){
        for(int i=-1;i<=1;i+=2)for(int j=-1;j<=1;j+=2){
            if(w.getChunkSource().getChunkNow((p.getX()+i*margin)>>4,(p.getZ()+j*margin)>>4)==null)return false;
        }
        return true;
    }
    // Chunks just outside simulation distance may be fully loaded and visible
    // but do not tick entities. Leave a buffer on patrols, even at distance 3.
    static boolean active(ServerLevel w,BlockPos pos,int margin){
        for(int i=-1;i<=1;i+=2)for(int j=-1;j<=1;j+=2){
            if(!w.isPositionEntityTicking(pos.offset(i*margin,0,j*margin)))return false;
        }
        return true;
    }
    static boolean clear(ServerLevel w,Vec3 a,Vec3 b){
        return w.clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,
                net.minecraft.world.phys.shapes.CollisionContext.empty())).getType()==HitResult.Type.MISS;
    }
    static boolean safeFloor(net.minecraft.world.level.block.state.BlockState floor){
        return floor.is(BlockTags.DIRT)||floor.is(BlockTags.SAND)||floor.is(BlockTags.BASE_STONE_OVERWORLD)
            ||floor.is(BlockTags.ICE)||floor.is(Blocks.SNOW_BLOCK)||floor.is(Blocks.GRAVEL)
            ||floor.is(Blocks.CLAY)||floor.is(Blocks.DIRT_PATH)||floor.is(Blocks.COARSE_DIRT);
    }
    // A non-null result is the actual top of the collision shape (including thin snow).
    static Vec3 surface(ServerLevel w,Kind k,int x,int z,boolean spawning){
        var column=new BlockPos(x,64,z);
        if(!loaded(w,column,3)||!active(w,column,spawning?4:1))return null;
        int y=w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);
        if(y<w.getMinBuildHeight()+2||y>w.getMaxBuildHeight()-6)return null;
        BlockPos at=new BlockPos(x,y,z);
        if(w.getBlockState(at.below()).is(Blocks.SNOW))at=at.below();
        var ground=w.getBlockState(at.below());
        if(!safeFloor(ground)||!ground.isFaceSturdy(w,at.below(),net.minecraft.core.Direction.UP)
            ||restricted(w,at))return null;
        var top=w.getBlockState(at);
        double snow=top.is(Blocks.SNOW)?(top.getValue(SnowLayerBlock.LAYERS)-1)/8.:0;
        var point=Vec3.atBottomCenterOf(at).add(0,snow+.002,0);
        var bounds=Wanderers.MOBS.get(k).get().getDimensions().makeBoundingBox(point);
        if(!w.noCollision(bounds)||w.containsAnyLiquid(bounds)||!w.isUnobstructed(null,net.minecraft.world.phys.shapes.Shapes.create(bounds)))return null;
        if(spawning){
            // Deliberately test the feet rather than the top of a canopy, roof or snow drift.
            for(int i=-1;i<=1;i+=2)for(int j=-1;j<=1;j+=2){
                var edge=at.offset(i,0,j);
                if(restricted(w,edge)||!w.getFluidState(edge.below()).isEmpty()||
                   Math.abs(w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x+i,z+j)-at.getY())>2)return null;
            }
        }
        return point;
    }
}
