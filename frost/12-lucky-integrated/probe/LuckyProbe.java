package luckyprobe;

import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import java.nio.file.Files;
import mod.lucky.common.drop.WeightedDropKt;
import mod.lucky.java.game.LuckyBlockEntityData;
import mod.lucky.neoforge.game.LuckyBlockEntity;
import mod.lucky.neoforge.ForgeLuckyRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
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
    private boolean running, checkingMap;
    private final java.util.Map<BlockPos,Integer> activation=new java.util.LinkedHashMap<>();
    private int activationTicks, sitesChecked, approachesChecked;
    private int[] mapDistricts;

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
            checkingMap=true;
            return;
        }
        running=true;
    }

    private void checkMap(net.minecraft.server.MinecraftServer server) throws Exception {
        var rows=Files.readAllLines(server.getWorldPath(LevelResource.ROOT).resolve("lucky-sites.tsv"));
        var nativeBlock=BuiltInRegistries.BLOCK.getValue(ResourceLocation.parse("lucky:lucky_block"));
        BlockPos floor=level.getSharedSpawnPos().below();
        if (!floor.equals(new BlockPos(1680,65,-1571))
                || level.getGameRules().getInt(net.minecraft.world.level.GameRules.RULE_SPAWN_RADIUS)!=0
                || level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_LOCATOR_BAR))
            throw new IllegalStateException("Expected a shared shelter spawn without player tracking");
        for (int x=-3;x<=3;x++) for (int z=-2;z<=2;z++) {
            var support=floor.offset(x,0,z);
            if (!level.getBlockState(support).isSolid() || !level.isEmptyBlock(support.above())
                    || !level.isEmptyBlock(support.above(2))) throw new IllegalStateException("Unsafe spawn "+support);
        }
        System.out.println("FROST SPAWN PASS shared 7x5 deck, radius zero and locator bar off");
        if(Boolean.getBoolean("luckysurvival.routes"))LuckyRoutes.check(level,floor.above(),rows);
        if(!level.getBlockState(floor).isSolid())throw new IllegalStateException("Spawn footing");
        player.setPos(floor.getX()+.5,floor.getY()+1,floor.getZ()+.5);
        if(player.gameMode.destroyBlock(floor))throw new IllegalStateException("Shelter break accepted");
        checkShelter(nativeBlock,floor);
        System.out.println("LUCKY SHELTER CHECK PASS center, edge and outside placement/break, native fill and TNT");
        var occupied=new java.util.HashSet<BlockPos>();
        var routes=new java.util.HashMap<String,BlockPos>();
        int[] districts=new int[8];
        for(String row:rows.subList(1,rows.size())){
            String[] f=row.split("\t");
            BlockPos point=new BlockPos(Integer.parseInt(f[0]),Integer.parseInt(f[1]),Integer.parseInt(f[2]));
            if(f.length!=8 || !occupied.add(point)|| !level.getWorldBorder().isWithinBounds(point) || !level.getBlockState(point).is(nativeBlock)
                || !(level.getBlockEntity(point) instanceof LuckyBlockEntity entity))throw new IllegalStateException("Missing, duplicate or out of bounds native block "+point);
            int luck=switch(f[3]){case "NORMAL"->0;case "FAVORABLE"->24;case "VOLATILE"->-18;default->999;};
            int stored=entity.components().getOrDefault(ForgeLuckyRegistry.INSTANCE.getLuckComponent().get(),0);
            if(stored!=luck)throw new IllegalStateException("Persisted luck mismatch "+point+" expected="+luck+" got="+stored);
            if(luck!=0 && !activation.containsValue(luck))activation.put(point,luck);
            if(Integer.parseInt(f[5])<2 || Integer.parseInt(f[7])<36
                || !level.isEmptyBlock(point.above()))throw new IllegalStateException("Persisted approach or headroom mismatch "+point);
            int dx=point.getX()-1680,dz=point.getZ()+1576;
            int range=Math.max(Math.abs(dx),Math.abs(dz));
            int district=(range>=460?4:0)+(dz<0?0:2)+(dx<0?0:1);
            if(district!=Integer.parseInt(f[6])||range<=48)throw new IllegalStateException("District mismatch");
            districts[district]++;
            if(range>=610 && !activation.containsKey(point)){
                String quadrant=(dx<0?"W":"E")+(dz<0?"N":"S");
                routes.putIfAbsent(quadrant,point);
            }
        }
        if(occupied.size()<250 || occupied.size()>350 || routes.size()<4 || level.getWorldBorder().getSize()!=1700
            || java.util.Arrays.stream(districts).min().orElse(0)<18)
            throw new IllegalStateException("Map count, coverage or border");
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
        var crafting=player.inventoryMenu;
        crafting.getCraftSlots().setItem(0,new ItemStack(Items.OAK_LOG));
        crafting.slotsChanged(crafting.getCraftSlots());
        var planks=crafting.getResultSlot().getItem();
        if(!planks.is(Items.OAK_PLANKS) || planks.getCount()!=4)throw new IllegalStateException("Vanilla planks recipe refused");
        for(var point:activation.keySet())level.setChunkForced(point.getX()>>4,point.getZ()>>4,true);
        sitesChecked=occupied.size();approachesChecked=reachable;mapDistricts=districts;
        activationTicks=50;
    }

    private void checkShelter(net.minecraft.world.level.block.Block lucky,BlockPos floor){
        BlockPos edge=null;
        for(int y=floor.getY()-10;y<=floor.getY()+10;y++){
            BlockPos point=new BlockPos(1693,y,-1576);
            if(level.getBlockState(point).is(Blocks.POLISHED_ANDESITE) && level.isEmptyBlock(point.above())
                && level.isEmptyBlock(point.above(2))){edge=point;break;}
        }
        if(edge==null)throw new IllegalStateException("No walkable marked east edge");
        BlockPos exposed=edge.east();
        var original=level.getBlockState(edge);
        player.setPos(exposed.getX()+1.5,edge.getY()+1,edge.getZ()+.5);
        if(player.gameMode.destroyBlock(edge) || !level.getBlockState(edge).equals(original))
            throw new IllegalStateException("Outside player broke the marked edge");
        placeAbove(edge);
        if(!level.isEmptyBlock(edge.above()))throw new IllegalStateException("Shelter placement accepted");
        level.setBlockAndUpdate(exposed,Blocks.OAK_PLANKS.defaultBlockState());
        level.setBlockAndUpdate(exposed.above(),Blocks.AIR.defaultBlockState());
        var result=placeAbove(exposed);
        if(!level.getBlockState(exposed.above()).is(Blocks.OAK_PLANKS))
            throw new IllegalStateException("Placement immediately outside blocked: "+result+" "+level.getBlockState(exposed.above()));
        player.setPos(exposed.getX()+1.5,edge.getY()+1,edge.getZ()+.5);
        if(!player.gameMode.destroyBlock(exposed.above()))throw new IllegalStateException("Break immediately outside blocked");
        for(var state:List.of(Blocks.AIR.defaultBlockState(),Blocks.FIRE.defaultBlockState(),Blocks.WATER.defaultBlockState())){
            if(level.setBlockAndUpdate(edge,state) || !level.getBlockState(edge).equals(original))
                throw new IllegalStateException("Direct runtime world write accepted in shelter");
        }
        level.explode(null,exposed.getX()+.5,exposed.getY()+.5,exposed.getZ()+.5,3.8f,Level.ExplosionInteraction.TNT);
        if(!level.getBlockState(edge).equals(original) || level.getBlockState(exposed).is(Blocks.OAK_PLANKS))
            throw new IllegalStateException("Explosion did not respect shelter edge");
        level.setBlockAndUpdate(exposed,Blocks.OAK_PLANKS.defaultBlockState());
        BlockPos block=new BlockPos(1740,floor.getY()+8,-1576);
        level.setBlockAndUpdate(block,lucky.defaultBlockState());
        String drop="type=fill,ID=air,pos=("+edge.getX()+","+edge.getY()+","+edge.getZ()+"),size=(2,1,1)";
        ((LuckyBlockEntity)level.getBlockEntity(block)).setData(new LuckyBlockEntityData(WeightedDropKt.dropsFromStrList(List.of(drop)),0));
        player.setPos(block.getX()+.5,block.getY(),block.getZ()+1.5);
        if(!player.gameMode.destroyBlock(block) || !level.getBlockState(edge).equals(original) || !level.isEmptyBlock(exposed)
            || !level.isEmptyBlock(block) || level.getBlockEntity(block)!=null)
            throw new IllegalStateException("Native Lucky Block fill did not respect shelter edge");
        var late=FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"LuckyProbeLate"));
        late.setPos(block.getX()+.5,block.getY(),block.getZ()-1.5);
        level.setBlockAndUpdate(exposed,Blocks.OAK_PLANKS.defaultBlockState());
        // Vanilla's destroyBlock may report success when the stale target is already air.
        late.gameMode.destroyBlock(block);
        if(!level.isEmptyBlock(block) || level.getBlockEntity(block)!=null || !level.getBlockState(exposed).is(Blocks.OAK_PLANKS))
            throw new IllegalStateException("A second player reopened the consumed Lucky Block");
        System.out.println("LUCKY DOUBLE CHECK PASS second player cannot reopen a consumed native block");
    }

    private net.minecraft.world.InteractionResult placeAbove(BlockPos target){
        var stack=new ItemStack(Items.OAK_PLANKS,1);
        player.setItemInHand(InteractionHand.MAIN_HAND,stack);
        return stack.useOn(new UseOnContext(player,InteractionHand.MAIN_HAND,
            new BlockHitResult(Vec3.atCenterOf(target).add(0,.5,0),Direction.UP,target,false)));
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
        if(activationTicks>0 && --activationTicks==0){
            for(var item:activation.entrySet()){
                BlockPos point=item.getKey();
                if(!(level.getBlockEntity(point) instanceof LuckyBlockEntity entity)||entity.getData().getLuck()!=item.getValue()){
                    System.err.println("LUCKY MAP CHECK FAIL · runtime native luck differs after ticking the saved chunk at "+point);
                    return;
                }
                level.setChunkForced(point.getX()>>4,point.getZ()>>4,false);
            }
            System.out.printf("LUCKY MAP CHECK PASS count=%d districts=%s farApproaches=%d, persisted luck on ticking chunks, spawn, border, edge/center break and placement, TNT, native fill, outside blocks and crafting%n",
                sitesChecked,java.util.Arrays.toString(mapDistricts),approachesChecked);
        }
        if(checkingMap){
            checkingMap=false;
            try{checkMap(event.getServer());}
            catch(Exception e){System.err.println("LUCKY MAP CHECK FAIL · "+e);e.printStackTrace();}
            return;
        }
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
