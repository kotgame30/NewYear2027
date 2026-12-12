package groundwork;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import mod.lucky.java.game.LuckyBlockEntityData;
import mod.lucky.neoforge.game.LuckyBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ChunkResult;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@Mod("luckygroundwork")
public final class Groundwork {
    private static final int CX=1680, CZ=-1576, BORDER=2400, PROTECTED=13, LUCK_BUFFER=48;
    private static final long SEED=20270101L;
    private static final TicketType SURVEY_TICKET=new TicketType(TicketType.NO_TIMEOUT,false,TicketType.TicketUse.LOADING);
    private static final Set<Block> SURFACES=Set.of(Blocks.GRASS_BLOCK,Blocks.DIRT,Blocks.PODZOL,Blocks.SNOW_BLOCK,
        Blocks.STONE,Blocks.ANDESITE,Blocks.GRANITE,Blocks.DIORITE,Blocks.SAND,Blocks.GRAVEL,Blocks.COARSE_DIRT);
    private static final int[][] SIDES={{1,0},{-1,0},{0,1},{0,-1}};
    private final List<Cell> grid=new ArrayList<>();
    private final List<String> rows=new ArrayList<>();
    private final Set<BlockPos> chosen=new HashSet<>();
    private final EnumMap<Tier,Integer> counts=new EnumMap<>(Tier.class);
    private final Map<String,Integer> biomes=new TreeMap<>();
    private boolean active, preparing;
    private int index, completed;
    private final List<Pending> pending=new ArrayList<>();
    private final Map<ChunkPos,Integer> tickets=new HashMap<>();
    private ServerLevel level;
    private Path manifest;
    private Block luckyBlock;
    private enum Tier { NORMAL, FAVORABLE, VOLATILE }
    private record Cell(int x,int z,Tier tier) {}
    private record Pending(Cell cell,int attempt,int x,int z,CompletableFuture<ChunkResult<ChunkAccess>> chunk) {}

    public Groundwork(){
        NeoForge.EVENT_BUS.addListener(this::start);
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::breakBlock);
        NeoForge.EVENT_BUS.addListener(this::place);
        NeoForge.EVENT_BUS.addListener(this::use);
        NeoForge.EVENT_BUS.addListener(this::damage);
        NeoForge.EVENT_BUS.addListener(this::explode);
        NeoForge.EVENT_BUS.addListener(this::join);
    }

    private void start(ServerStartedEvent event){
        level=event.getServer().overworld();
        manifest=event.getServer().getWorldPath(LevelResource.ROOT).resolve("lucky-sites.tsv");
        if(level.getSeed()!=SEED){System.out.println("LUCKY MAP WRONG SEED");return;}
        luckyBlock=BuiltInRegistries.BLOCK.getValue(ResourceLocation.parse("lucky:lucky_block"));
        if(Files.isRegularFile(manifest)){active=true;return;}
        if(!Boolean.getBoolean("luckysurvival.prepare"))return;
        var rng=new Random(SEED);
        for(int z=-8;z<=8;z++)for(int x=-8;x<=8;x++) {
            if(x==0 && z==0)continue;
            int ring=Math.max(Math.abs(x),Math.abs(z)), mix=Math.floorMod(x*11+z*13,17);
            Tier tier=ring<3?Tier.NORMAL:mix%5==1?Tier.FAVORABLE:mix%5==2?Tier.VOLATILE:Tier.NORMAL;
            grid.add(new Cell(CX+x*138+rng.nextInt(31)-15,CZ+z*138+rng.nextInt(31)-15,tier));
        }
        for(int d:new int[]{58,82,108})for(var side:SIDES)
            grid.add(new Cell(CX+d*side[0],CZ+d*side[1],Tier.NORMAL));
        rows.add("x\tfeet-y\tz\ttier\tbiome\tapproaches");
        pavilion(event.getServer());
        preparing=true;
    }

    private void tick(ServerTickEvent.Post event){
        if(!preparing)return;
        if(completed==grid.size()){
            preparing=false;
            if(chosen.size()<250){System.out.println("LUCKY MAP INCOMPLETE "+chosen.size());return;}
            try{
                event.getServer().saveEverything(false,true,true);
                var scratch=Files.createTempFile(manifest.getParent(),"lucky-sites-",".tmp");
                Files.write(scratch,rows);
                Files.move(scratch,manifest,StandardCopyOption.ATOMIC_MOVE);
            } catch(IOException e){throw new IllegalStateException("Could not save generated map",e);}
            active=true;
            System.out.printf("LUCKY MAP READY %s / %s tiers=%s biomes=%s%n",chosen.size(),grid.size(),counts,biomes);
            return;
        }
        while(index<grid.size() && pending.size()<8)pending.add(schedule(grid.get(index++),0));
        for(int i=pending.size()-1;i>=0;i--){
            Pending work=pending.get(i);
            if(!work.chunk.isDone())continue;
            var ready=work.chunk.join().orElse(null);
            LevelChunk chunk=ready instanceof LevelChunk full?full:ready instanceof ImposterProtoChunk proxy?proxy.getWrapped():null;
            boolean placed=chunk!=null && placeSite(work.cell,work.x,work.z,chunk);
            release(new ChunkPos(work.x,work.z));
            if(placed || work.attempt==4){
                pending.remove(i);
                completed++;
                if(completed%40==0)System.out.println("LUCKY SURVEY "+completed+" / "+grid.size()+" accepted="+chosen.size());
            }else pending.set(i,schedule(work.cell,work.attempt+1));
        }
    }

    private Pending schedule(Cell cell,int attempt){
        int[][] offsets={{0,0},{1,0},{-1,0},{0,1},{0,-1}};
        int x=(cell.x>>4)+offsets[attempt][0],z=(cell.z>>4)+offsets[attempt][1];
        var source=level.getChunkSource();
        var pos=new ChunkPos(x,z);
        if(tickets.merge(pos,1,Integer::sum)==1)source.addTicketWithRadius(SURVEY_TICKET,pos,0);
        // On the server thread this API waits for generation despite its return type.
        var chunk=CompletableFuture.supplyAsync(()->source.getChunkFuture(x,z,ChunkStatus.FULL,true)).thenCompose(value->value);
        return new Pending(cell,attempt,x,z,chunk);
    }

    private void release(ChunkPos pos){
        if(tickets.merge(pos,-1,Integer::sum)==0){
            level.getChunkSource().removeTicketWithRadius(SURVEY_TICKET,pos,0);
            tickets.remove(pos);
        }
    }

    private boolean placeSite(Cell cell,int chunkX,int chunkZ,LevelChunk chunk){
        int baseX=chunkX<<4,baseZ=chunkZ<<4;
        if(Math.abs(baseX-CX)>BORDER/2-20 || Math.abs(baseZ-CZ)>BORDER/2-20)return false;
        for(int n=0;n<100;n++){
                    int x=baseX+3+(n*17+2)%10,z=baseZ+3+(n*17+n/10)%10;
                    if(inSquare(new BlockPos(x,0,z),LUCK_BUFFER))continue;
                    BlockPos pos=surface(chunk,x,z);
                    if(pos==null || chosen.stream().anyMatch(old->old.distSqr(pos)<14*14))continue;
                    int approaches=0;
                    for(int[] side:SIDES){
                        BlockPos near=surface(chunk,x+side[0],z+side[1]),far=surface(chunk,x+side[0]*2,z+side[1]*2);
                        if(near!=null && far!=null && Math.abs(near.getY()-pos.getY())<=1 && Math.abs(far.getY()-near.getY())<=1)approaches++;
                    }
                    if(approaches<2)continue;
                    chunk.setBlockState(pos,luckyBlock.defaultBlockState(),Block.UPDATE_KNOWN_SHAPE);
                    int luck=switch(cell.tier){case NORMAL->0;case FAVORABLE->24;case VOLATILE->-18;};
                    var entity=(LuckyBlockEntity)chunk.getBlockEntity(pos);
                    entity.setData(new LuckyBlockEntityData(List.of(),luck));
                    entity.setChanged();
                    if(cell.tier!=Tier.NORMAL){
                        Block trim=cell.tier==Tier.FAVORABLE?Blocks.CYAN_WOOL:Blocks.ORANGE_WOOL;
                        chunk.setBlockState(pos.below(),trim.defaultBlockState(),Block.UPDATE_KNOWN_SHAPE);
                    }
                    chosen.add(pos);
                    counts.merge(cell.tier,1,Integer::sum);
                    chunk.markUnsaved();
                    String biome=chunk.getNoiseBiome(x>>2,pos.getY()>>2,z>>2).unwrapKey()
                        .map(key->key.location().getPath()).orElse("unknown");
                    biomes.merge(biome,1,Integer::sum);
                    rows.add(x+"\t"+pos.getY()+"\t"+z+"\t"+cell.tier+"\t"+biome+"\t"+approaches);
                    return true;
        }
        return false;
    }

    private BlockPos surface(LevelChunk chunk,int x,int z){
        int y=chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x&15,z&15)+1;
        BlockPos top=new BlockPos(x,y,z);
        if(chunk.getBlockState(top.below()).is(Blocks.SNOW))top=top.below();
        if(!SURFACES.contains(chunk.getBlockState(top.below()).getBlock()))return null;
        var feet=chunk.getBlockState(top);
        if((!feet.isAir() && !feet.is(Blocks.SNOW)) || !chunk.getBlockState(top.above()).isAir())return null;
        return top;
    }

    private int height(int x,int z){
        return level.getChunk(x>>4,z>>4).getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x&15,z&15)+1;
    }

    private void pavilion(net.minecraft.server.MinecraftServer server){
        int y=height(CX,CZ);
        for(int x=-9;x<=9;x++)for(int z=-8;z<=8;z++){
            set(x,y-1,z,Math.abs(x)==9 || Math.abs(z)==8?Blocks.STONE_BRICKS:Blocks.SPRUCE_PLANKS);
            for(int dy=0;dy<6;dy++)set(x,y+dy,z,Blocks.AIR);
        }
        for(int x:new int[]{-4,4})for(int z:new int[]{-3,3})for(int dy=0;dy<4;dy++)set(x,y+dy,z,Blocks.STRIPPED_SPRUCE_LOG);
        for(int x=-5;x<=5;x++)for(int z=-4;z<=4;z++)set(x,y+4,z,x%2==0?Blocks.RED_WOOL:Blocks.WHITE_WOOL);
        for(int x:new int[]{-3,3})for(int z:new int[]{-2,2})set(x,y+3,z,Blocks.SHROOMLIGHT);
        for(int[] side:SIDES){
            int step=y-1;
            for(int d=8;d<=17;d++){
                int dx=d*side[0],dz=d*side[1];
                int land=height(CX+dx,CZ+dz)-1;
                step+=Integer.signum(land-step);
                for(int w=-1;w<=1;w++){
                    set(dx+w*side[1],step,dz+w*side[0],d<=PROTECTED?Blocks.POLISHED_ANDESITE:Blocks.GRAVEL);
                    set(dx+w*side[1],step+1,dz+w*side[0],Blocks.AIR);
                    set(dx+w*side[1],step+2,dz+w*side[0],Blocks.AIR);
                }
            }
        }
        level.setDefaultSpawnPos(new BlockPos(CX,y,CZ+5),180);
        level.getGameRules().getRule(GameRules.RULE_SPAWN_RADIUS).set(0,server);
        level.getWorldBorder().setCenter(CX+.5,CZ+.5);
        level.getWorldBorder().setSize(BORDER);
    }

    private void set(int x,int y,int z,Block block){
        level.setBlockAndUpdate(new BlockPos(CX+x,y,CZ+z),block.defaultBlockState());
    }
    private static boolean inSquare(BlockPos p,int radius){
        return Math.abs(p.getX()-CX)<=radius && Math.abs(p.getZ()-CZ)<=radius;
    }
    private boolean shelter(net.minecraft.world.level.LevelAccessor world,BlockPos pos){
        return active && world==level && inSquare(pos,PROTECTED);
    }
    private boolean buffer(net.minecraft.world.level.LevelAccessor world,BlockPos pos){
        return active && world==level && inSquare(pos,LUCK_BUFFER);
    }
    private void breakBlock(BlockEvent.BreakEvent e){
        if(shelter(e.getLevel(),e.getPos()) || buffer(e.getLevel(),e.getPos()) && e.getState().is(luckyBlock))e.setCanceled(true);
    }
    private void place(BlockEvent.EntityPlaceEvent e){
        if(shelter(e.getLevel(),e.getPos()) || buffer(e.getLevel(),e.getPos()) && e.getPlacedBlock().is(luckyBlock))e.setCanceled(true);
    }
    private void use(PlayerInteractEvent.RightClickBlock e){
        if(shelter(e.getLevel(),e.getPos()))e.setCanceled(true);
    }
    private void damage(LivingIncomingDamageEvent e){
        if(e.getEntity() instanceof ServerPlayer && shelter(e.getEntity().level(),e.getEntity().blockPosition())
            || e.getSource().getEntity() instanceof ServerPlayer attacker && shelter(attacker.level(),attacker.blockPosition()))
            e.setCanceled(true);
    }
    private void explode(ExplosionEvent.Detonate e){
        e.getAffectedBlocks().removeIf(pos->shelter(e.getLevel(),pos));
    }
    private void join(PlayerEvent.PlayerLoggedInEvent e){
        if(active && e.getEntity() instanceof ServerPlayer p)
            p.sendSystemMessage(Component.literal("Выживание открыто. Жёлтый блок «?» может помочь или устроить ловушку. Вне укрытия действует PvP."));
    }
}
