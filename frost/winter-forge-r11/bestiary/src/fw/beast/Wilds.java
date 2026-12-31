package fw.beast;

import java.lang.reflect.*;
import java.util.*;
import java.nio.file.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import weather2.ServerTickHandler;
import weather2.weathersystem.storm.WeatherObjectParticleStorm;

/** Optional encounters only use ticking chunks, never tickets, worldgen or a forced reload. */
final class Wilds {
    static boolean snowstorm(ServerLevel l,BlockPos at){
        var weather=ServerTickHandler.getWeatherManagerFor(l);
        if(weather!=null)for(var o:weather.getStormObjects())
            if(o instanceof WeatherObjectParticleStorm s && !s.isDead && s.pos!=null
                && s.getType()==WeatherObjectParticleStorm.StormType.SNOWSTORM && s.getIntensity()>0
                && Math.hypot(s.pos.x-at.getX(),s.pos.z-at.getZ())<s.getSize())return true;
        return false;
    }
    static void natural(FinalizeSpawnEvent e){
        if(e.getEntity().getType()!=EntityType.ENDERMAN||e.getSpawnType()!=MobSpawnType.NATURAL)return;
        if(e.getLevel() instanceof ServerLevel l&&l.dimension()==Level.OVERWORLD
            &&!snowstorm(l,e.getEntity().blockPosition()))e.setSpawnCancelled(true);
    }

    private static final Map<ServerLevel,Boolean> campaign=new WeakHashMap<>();
    static boolean campaign(ServerLevel l){
        if(l.dimension()!=Level.OVERWORLD)return false;
        return campaign.computeIfAbsent(l,w->{
            Path flag=w.getServer().getWorldPath(LevelResource.ROOT).resolve("fjord.campaign");
            try{return Files.isRegularFile(flag)&&Files.readString(flag).strip().equals("fjord-v1");}
            catch(java.io.IOException ex){Bestiary.LOG.error("Campaign marker",ex);return false;}
        });
    }
    // Same package-private FrostBases service used by R13's existing wanderers.
    private static Method lookup,at,reserved;
    private static Field store;
    private static boolean failed;
    static boolean reserved(ServerLevel l,BlockPos pos){
        if(!l.getWorldBorder().isWithinBounds(pos)||l.getWorldBorder().getDistanceToBorder(pos.getX()+.5,pos.getZ()+.5)<3)return true;
        if(!campaign(l))return false;
        int x=pos.getX(),z=pos.getZ();
        BlockPos hub=l.getSharedSpawnPos();
        if(Math.hypot(x-hub.getX(),z-hub.getZ())<198||
            x>=3736&&x<=4230&&z>=-348&&z<=32 || x>=-515&&x<=-239&&z>=-3476&&z<=-3204 ||
            x>=2036&&x<=2347&&z>=-2931&&z<=-2625 || x>=-209&&x<=277&&z>=500&&z<=1002)return true;
        if(failed)return true;
        try{
            if(lookup==null){
                Class<?> c=Class.forName("frostbases.ShelterService");
                lookup=c.getDeclaredMethod("forLevel",Level.class);
                store=c.getDeclaredField("store");
                at=store.getType().getDeclaredMethod("at",BlockPos.class);
                reserved=c.getDeclaredMethod("reserved",BlockPos.class);
                for(AccessibleObject o:List.of(lookup,store,at,reserved))o.setAccessible(true);
            }
            Object service=lookup.invoke(null,l);
            return service==null || (boolean)reserved.invoke(service,pos)||at.invoke(store.get(service),pos)!=null;
        }catch(ReflectiveOperationException|RuntimeException ex){
            failed=true;Bestiary.LOG.error("FrostBases unavailable, no bonus encounters or block changes",ex);return true;
        }
    }
    static boolean loaded(ServerLevel l,BlockPos p){
        return l.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4)!=null &&
            l.isPositionEntityTicking(p)&&l.getWorldBorder().isWithinBounds(p);
    }
    static boolean clear(ServerLevel l,Entity e,Vec3 from,Vec3 to){
        return loaded(l,BlockPos.containing(to))&&l.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,e)).getType()==HitResult.Type.MISS;
    }
    static BlockPos surface(ServerLevel l,BlockPos col){
        if(!loaded(l,col))return null;
        var p=l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,col);
        if(l.getBlockState(p.below()).is(Blocks.SNOW))p=p.below();
        if(p.getY()<=l.getMinBuildHeight()||p.getY()>=l.getMaxBuildHeight()-4)return null;
        var ground=l.getBlockState(p.below());
        if(!(ground.is(Blocks.SNOW_BLOCK)||ground.is(BlockTags.DIRT)||ground.is(BlockTags.ICE)
              ||ground.is(BlockTags.BASE_STONE_OVERWORLD)||ground.is(BlockTags.SAND)))return null;
        return p;
    }
    static boolean allowed(ServerLevel l){
        return l.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)&&l.getDifficulty()!=Difficulty.PEACEFUL;
    }
    static void encounter(LevelTickEvent.Post event){
        if(!(event.getLevel() instanceof ServerLevel l)||l.dimension()!=Level.OVERWORLD||
            l.getGameTime()%200!=0 || l.players().isEmpty()||!allowed(l))return;
        if(campaign(l)&&groundwork.Integrated.freezes(l))return;
        for(var player:l.players()){
            if(!Bestiary.valid(player)||reserved(l,player.blockPosition()))continue;
            boolean storm=snowstorm(l,player.blockPosition());
            if(!storm&&l.random.nextInt(6)!=0)continue;
            if(storm&&l.random.nextInt(3)==0)continue;
            boolean spawnShade=storm&&l.random.nextInt(4)!=0;
            if(!l.getEntitiesOfClass(Mob.class,player.getBoundingBox().inflate(64),m->
                spawnShade?m.getType()==EntityType.ENDERMAN:m instanceof Candle).isEmpty())continue;
            for(int j=0;j<12;j++){
                double a=l.random.nextDouble()*2*Math.PI;
                int r=spawnShade?26+l.random.nextInt(11):13+l.random.nextInt(13);
                var p=surface(l,player.blockPosition().offset((int)(Math.cos(a)*r),0,(int)(Math.sin(a)*r)));
                if(p==null||Math.abs(p.getY()-player.getY())>9||reserved(l,p)
                    ||l.hasNearbyAlivePlayer(p.getX(),p.getY(),p.getZ(),spawnShade?24:9))continue;
                if(spawnShade&&!snowstorm(l,p))continue;
                if(!spawnShade){
                    boolean woods=false;
                    for(int i=0;i<14&&!woods;i++){
                        var near=p.offset(l.random.nextInt(11)-5,2+l.random.nextInt(4),l.random.nextInt(11)-5);
                        if(loaded(l,near))woods=l.getBlockState(near).is(BlockTags.LEAVES)||l.getBlockState(near).is(BlockTags.LOGS);
                    }
                    if(!woods&&l.random.nextInt(8)!=0)continue;
                }
                Mob visitor=spawnShade?EntityType.ENDERMAN.create(l):Bestiary.CANDLE.get().create(l);
                if(visitor==null)break;
                visitor.moveTo(p.getX()+.5,p.getY()+(spawnShade?.17:.87),p.getZ()+.5,l.random.nextFloat()*360,0);
                if(!l.noCollision(visitor)||l.containsAnyLiquid(visitor.getBoundingBox())||!visitor.checkSpawnObstruction(l))continue;
                visitor.finalizeSpawn(l,l.getCurrentDifficultyAt(p),MobSpawnType.EVENT,null);
                if(l.addFreshEntity(visitor)){
                    Bestiary.play(visitor,spawnShade?"appear":"ignite",spawnShade?31:58);
                    l.sendParticles(spawnShade?ParticleTypes.SNOWFLAKE:ParticleTypes.SMALL_FLAME,visitor.getX(),visitor.getY()+.4,visitor.getZ(),14,.28,.45,.28,.013);
                    break;
                }
            }
        }
    }
}
