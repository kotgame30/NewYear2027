package luckyprobe;

import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import java.nio.file.Files;
import mod.lucky.common.drop.WeightedDropKt;
import mod.lucky.java.game.LuckyBlockEntityData;
import mod.lucky.neoforge.game.LuckyBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@Mod("luckysurvivalprobe")
public final class LuckyProbe {
    private ServerLevel level;
    private FakePlayer player;
    private int stage, rounds, items, mobs, effects, explosions, structures, buildings, taken;
    private BlockPos target;
    private boolean running;

    public LuckyProbe() {
        NeoForge.EVENT_BUS.addListener(this::start);
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::entity);
        NeoForge.EVENT_BUS.addListener(this::effect);
        NeoForge.EVENT_BUS.addListener(this::explode);
    }

    private void start(ServerStartedEvent event) {
        if(!Boolean.getBoolean("luckysurvival.probe") && !Boolean.getBoolean("luckysurvival.mapcheck"))return;
        level=event.getServer().overworld();
        player=FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"LuckyProbe"));
        if(Boolean.getBoolean("luckysurvival.mapcheck")){
            event.getServer().execute(()->{
                try{checkMap(event.getServer());}
                catch(Exception e){throw new IllegalStateException("LUCKY MAP CHECK FAIL",e);}
            });
            return;
        }
        running=true;
    }

    private void checkMap(net.minecraft.server.MinecraftServer server) throws Exception {
        var rows=Files.readAllLines(server.getWorldPath(LevelResource.ROOT).resolve("lucky-sites.tsv"));
        var nativeBlock=BuiltInRegistries.BLOCK.getValue(ResourceLocation.parse("lucky:lucky_block"));
        var occupied=new java.util.HashSet<BlockPos>();
        var routes=new java.util.HashMap<String,BlockPos>();
        for(String row:rows.subList(1,rows.size())){
            String[] f=row.split("\t");
            BlockPos point=new BlockPos(Integer.parseInt(f[0]),Integer.parseInt(f[1]),Integer.parseInt(f[2]));
            if(!occupied.add(point)|| !level.getBlockState(point).is(nativeBlock)
                || !(level.getBlockEntity(point) instanceof LuckyBlockEntity entity)
                || entity.getData().getLuck()!=switch(f[3]){case "NORMAL"->0;case "FAVORABLE"->24;case "VOLATILE"->-18;default->999;}
                || Integer.parseInt(f[5])<2)throw new IllegalStateException("Persisted block type, tier or access mismatch");
            int dx=point.getX()-1680,dz=point.getZ()+1576;
            if(Math.abs(dx)>650 && Math.abs(dz)>650) {
                String quadrant=(dx<0?"W":"E")+(dz<0?"N":"S");
                routes.putIfAbsent(quadrant,point);
            }
        }
        if(occupied.size()<250 || routes.size()<3 || level.getWorldBorder().getSize()!=2400)
            throw new IllegalStateException("Map count, coverage or border");
        BlockPos floor=level.getSharedSpawnPos().below();
        if(!level.getBlockState(floor).isSolid())throw new IllegalStateException("Spawn footing");
        player.setPos(floor.getX()+.5,floor.getY()+1,floor.getZ()+.5);
        if(player.gameMode.destroyBlock(floor))throw new IllegalStateException("Shelter break accepted");
        int reachable=0;
        for(BlockPos point:routes.values()){
            for(var side:List.of(BlockPos.ZERO.north(),BlockPos.ZERO.east(),BlockPos.ZERO.south(),BlockPos.ZERO.west())){
                BlockPos near=walking(point.offset(side)),far=walking(point.offset(side.multiply(2)));
                if(near==null || far==null || Math.abs(near.getY()-point.getY())>1 || Math.abs(far.getY()-near.getY())>1)continue;
                player.setPos(far.getX()+.5,far.getY(),far.getZ()+.5);
                player.setPos(near.getX()+.5,near.getY(),near.getZ()+.5);
                if(!player.gameMode.destroyBlock(point))throw new IllegalStateException("Far native block break refusal");
                reachable++;
                break;
            }
        }
        if(reachable<3)throw new IllegalStateException("Far approaches unavailable");
        BlockPos outside=routes.values().iterator().next().above(5);
        level.setBlockAndUpdate(outside,Blocks.OAK_PLANKS.defaultBlockState());
        player.setPos(outside.getX()+.5,outside.getY(),outside.getZ()+1.5);
        if(!player.gameMode.destroyBlock(outside))throw new IllegalStateException("Vanilla break outside shelter refused");
        var victim=FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"LuckyProbeTwo"));
        victim.setInvulnerable(false);
        victim.setPos(player.getX()+1,player.getY(),player.getZ());
        if(!victim.hurtServer(level,level.damageSources().playerAttack(player),3))
            throw new IllegalStateException("Outside PvP refused");
        victim.invulnerableTime=0;
        victim.setPos(floor.getX()+.5,floor.getY()+1,floor.getZ()+1.5);
        if(victim.hurtServer(level,level.damageSources().playerAttack(player),3))
            throw new IllegalStateException("Shelter PvP accepted");
        System.out.printf("LUCKY MAP CHECK PASS count=%d farApproaches=%d, spawn, border, protected shelter, outside blocks/PvP%n",occupied.size(),reachable);
    }

    private BlockPos walking(BlockPos xz){
        int y=level.getChunk(xz.getX()>>4,xz.getZ()>>4).getHeight(
            net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,xz.getX()&15,xz.getZ()&15)+1;
        BlockPos at=new BlockPos(xz.getX(),y,xz.getZ());
        if(level.getBlockState(at.below()).is(Blocks.SNOW))at=at.below();
        if(!level.getBlockState(at.below()).isSolid()
            || !(level.isEmptyBlock(at)||level.getBlockState(at).is(Blocks.SNOW)) || !level.isEmptyBlock(at.above()))return null;
        return at;
    }

    private void tick(ServerTickEvent.Post event) {
        if(!running)return;
        if(++stage%12!=1)return;
        if(target!=null) {
            int solid=0;
            for(BlockPos pos:BlockPos.betweenClosed(target.offset(-5,0,-5),target.offset(5,8,5)))
                if(!level.getBlockState(pos).isAir() && !level.getBlockState(pos).is(Blocks.SHORT_GRASS))solid++;
            if(solid>=10)structures++;
        }
        if(rounds==72 && stage<72*12+101)return;
        if(rounds==72) {
            running=false;
            boolean ok=buildings==rounds && taken==rounds && items>0 && mobs>0 && structures>0
                && effects>0 && explosions>0;
            System.out.printf("LUCKY PROBE %s attempts=%d placed=%d broken=%d itemEntities=%d mobs=%d worldChanges=%d explosions=%d effects=%d%n",
                ok?"PASS":"FAIL",rounds,buildings,taken,items,mobs,structures,explosions,effects);
            return;
        }
        int x=256+(rounds%10)*24,z=256+(rounds/10)*24;
        rounds++;
        target=new BlockPos(x,-60,z);
        level.getChunkAt(target);
        var block=BuiltInRegistries.BLOCK.getValue(ResourceLocation.parse("lucky:lucky_block"));
        if(block==null || block==Blocks.AIR)throw new IllegalStateException("Author Lucky Block registry ID missing");
        player.setPos(x+.5,-60,z+1.5);
        if(level.setBlockAndUpdate(target,block.defaultBlockState()))buildings++;
        if(rounds>70){
            level.setChunkForced(x>>4,z>>4,true);
            String fixture=rounds==71?"type=entity,ID=tnt,NBTTag=(Fuse=30b)":
                "type=effect,ID=speed,duration=15,amplifier=0,target=player";
            ((LuckyBlockEntity)level.getBlockEntity(target)).setData(
                new LuckyBlockEntityData(WeightedDropKt.dropsFromStrList(List.of(fixture)),0));
        }
        if(player.gameMode.destroyBlock(target) && !level.getBlockState(target).is(block))taken++;
    }

    private void entity(EntityJoinLevelEvent event) {
        if(!running || event.getLevel()!=level || target==null || !event.getEntity().blockPosition().closerThan(target,24))return;
        if(event.getEntity() instanceof ItemEntity)items++;
        if(event.getEntity() instanceof Mob)mobs++;
    }
    private void effect(MobEffectEvent.Added event) {
        if(running && event.getEntity().level()==level && target!=null && event.getEntity().blockPosition().closerThan(target,24))effects++;
    }
    private void explode(ExplosionEvent.Detonate event) {
        if(running && event.getLevel()==level)explosions++;
    }
}
