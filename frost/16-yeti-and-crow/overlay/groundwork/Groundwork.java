package groundwork;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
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
    private static final int CX=1680, CZ=-1576, BORDER=1700, PROTECTED=13, LUCK_BUFFER=48;
    private static final int DISTRICTS=8, PER_DISTRICT=36, MID=460;
    private static final String HEADER="x\tfeet-y\tz\ttier\tbiome\tapproaches\tdistrict\twalkable";
    private static final long SEED=20270101L;
    private static final TicketType<ChunkPos> SURVEY_TICKET = TicketType.create("frost_survey_ticket", java.util.Comparator.comparingLong(ChunkPos::toLong));
    private static final Set<Block> SURFACES=Set.of(Blocks.GRASS_BLOCK,Blocks.DIRT,Blocks.PODZOL,Blocks.SNOW_BLOCK,
        Blocks.STONE,Blocks.ANDESITE,Blocks.GRANITE,Blocks.DIORITE,Blocks.SAND,Blocks.GRAVEL,Blocks.COARSE_DIRT,
        Blocks.ICE,Blocks.PACKED_ICE);
    private static final int[][] SIDES={{1,0},{-1,0},{0,1},{0,-1}};
    private final List<String> rows=new ArrayList<>();
    private final Set<BlockPos> chosen=new HashSet<>();
    private final EnumMap<Tier,Integer> counts=new EnumMap<>(Tier.class);
    private final Map<String,Integer> biomes=new TreeMap<>();
    private boolean active, preparing;
    private final List<District> districts=new ArrayList<>();
    private int inspected, badSurface, badAccess, unavailable;
    private static ServerLevel protectedLevel;
    private ServerLevel level;
    private Path manifest;
    private enum Tier { NORMAL, FAVORABLE, VOLATILE }
    private record Pending(ChunkPos pos,CompletableFuture<ChunkResult<ChunkAccess>> chunk) {}
    private static final class District {
        final int id;
        final Deque<ChunkPos> candidates=new ArrayDeque<>();
        int placed;
        Pending pending;
        District(int id){this.id=id;}
    }

    public Groundwork(net.neoforged.bus.api.IEventBus modBus){
        Fortune.register(modBus);
        GreenMerchant.register(modBus);
        YetiBanschik.register(modBus);
        BathSeat.register(modBus);
        CrowHoarder.register(modBus);
        CrowCounter.register(modBus);
        AtlasItem.register(modBus);
        NeoForge.EVENT_BUS.addListener(this::start);
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::breakBlock);
        NeoForge.EVENT_BUS.addListener(this::place);
        NeoForge.EVENT_BUS.addListener(this::use);
        NeoForge.EVENT_BUS.addListener(this::damage);
        NeoForge.EVENT_BUS.addListener(this::explode);
        NeoForge.EVENT_BUS.addListener(this::join);
        new Integrated();
    }

    private void start(ServerStartedEvent event){
        level=event.getServer().overworld();
        manifest=event.getServer().getWorldPath(LevelResource.ROOT).resolve("lucky-sites.tsv");
        if(level.getSeed()!=SEED){System.out.println("LUCKY MAP WRONG SEED");return;}
        if(Files.isRegularFile(manifest)){
            try(var lines=Files.lines(manifest)){
                if(lines.findFirst().orElse("").equals(HEADER) && level.getWorldBorder().getSize()==BORDER){
                    protectedLevel=level;
                    active=true;
                    System.out.println("LUCKY SHELTER ACTIVE radius="+PROTECTED);
                }else System.out.println("LUCKY MAP MANIFEST OR BORDER MISMATCH");
            }catch(IOException failure){throw new IllegalStateException("Could not read the map manifest",failure);}
            return;
        }
        if(!Boolean.getBoolean("luckysurvival.prepare"))return;
        plan();
        rows.add(HEADER);
        pavilion(event.getServer());
        preparing=true;
    }

    private void plan(){
        var rng=new Random(SEED);
        for(int i=0;i<DISTRICTS;i++)districts.add(new District(i));
        var cells=new ArrayList<ChunkPos>();
        for(int z=(CZ-BORDER/2+24)>>4;z<=(CZ+BORDER/2-24)>>4;z+=3)
            for(int x=(CX-BORDER/2+24)>>4;x<=(CX+BORDER/2-24)>>4;x+=3){
                var cell=new ChunkPos(x,z);
                int cx=cell.getMiddleBlockX(),cz=cell.getMiddleBlockZ();
                if(!inSquare(new BlockPos(cx,0,cz),LUCK_BUFFER+12)
                    && Math.abs(Math.abs(cx-CX)-MID)>10 && Math.abs(Math.abs(cz-CZ)-MID)>10
                    && Math.abs(cx-CX)>9 && Math.abs(cz-CZ)>9)cells.add(cell);
            }
        Collections.shuffle(cells,rng);
        // Survey the nearest navigable terrain first so the first walks start at the shelter.
        cells.sort(Comparator.comparingInt(cell->ring(cell.getMiddleBlockX(),cell.getMiddleBlockZ())<190?0:1));
        for(ChunkPos cell:cells)districts.get(district(cell.getMiddleBlockX(),cell.getMiddleBlockZ())).candidates.add(cell);
    }

    private static int ring(int x,int z){return Math.max(Math.abs(x-CX),Math.abs(z-CZ));}
    private static int district(int x,int z){
        return (ring(x,z)>=MID?4:0)+(z<CZ?0:2)+(x<CX?0:1);
    }

    private void tick(ServerTickEvent.Post event){
        if(!preparing)return;
        if(districts.stream().allMatch(d->d.placed>=PER_DISTRICT || d.pending==null && d.candidates.isEmpty())){
            preparing=false;
            var totals=districts.stream().map(d->d.placed).toList();
            if(chosen.size()!=DISTRICTS*PER_DISTRICT || districtMinimum()!=PER_DISTRICT){
                System.out.printf("LUCKY MAP INCOMPLETE %s districts=%s inspected=%s surface=%s access=%s unavailable=%s%n",
                    chosen.size(),totals,inspected,badSurface,badAccess,unavailable);
                return;
            }
            try{
                rows.subList(1,rows.size()).sort(Comparator.naturalOrder());
                event.getServer().saveEverything(false,true,true);
                var scratch=Files.createTempFile(manifest.getParent(),"lucky-sites-",".tmp");
                Files.write(scratch,rows);
                Files.move(scratch,manifest,StandardCopyOption.ATOMIC_MOVE);
            } catch(IOException e){throw new IllegalStateException("Could not save generated map",e);}
            protectedLevel=level;
            active=true;
            System.out.printf("LUCKY MAP READY %s districts=%s tiers=%s biomes=%s inspected=%s surface=%s access=%s unavailable=%s%n",
                chosen.size(),totals,counts,biomes,inspected,badSurface,badAccess,unavailable);
            return;
        }
        for(District area:districts){
            if(area.placed>=PER_DISTRICT)continue;
            if(area.pending==null && !area.candidates.isEmpty())area.pending=schedule(area.candidates.removeFirst());
            Pending work=area.pending;
            if(work==null)continue;
            if(!work.chunk.isDone())continue;
            var ready=work.chunk.join().orElse(null);
            LevelChunk chunk=ready instanceof LevelChunk full?full:ready instanceof ImposterProtoChunk proxy?proxy.getWrapped():null;
            if(chunk==null)unavailable++;
            else if(placeSite(area.id,work.pos,chunk))area.placed++;
            level.getChunkSource().removeRegionTicket(SURVEY_TICKET,work.pos,0,work.pos);
            area.pending=null;
            if(++inspected%60==0)System.out.println("LUCKY SURVEY inspected="+inspected+" accepted="+chosen.size());
        }
    }

    private int districtMinimum(){return districts.stream().mapToInt(d->d.placed).min().orElse(0);}

    private Pending schedule(ChunkPos pos){
        var source=level.getChunkSource();
        source.addRegionTicket(SURVEY_TICKET,pos,0,pos);
        // On the server thread this API waits for generation despite its return type.
        var chunk=CompletableFuture.supplyAsync(()->source.getChunkFuture(pos.x,pos.z,ChunkStatus.FULL,true)).thenCompose(value->value);
        return new Pending(pos,chunk);
    }

    private static Tier tier(int x,int z){
        if(ring(x,z)<230)return Tier.NORMAL;
        int mix=Math.floorMod((x>>4)*11+(z>>4)*13,17);
        return mix%5==1?Tier.FAVORABLE:mix%5==2?Tier.VOLATILE:Tier.NORMAL;
    }

    private boolean placeSite(int area,ChunkPos cell,LevelChunk chunk){
        int baseX=cell.getMinBlockX(), baseZ=cell.getMinBlockZ();
        BlockPos[][] floors=new BlockPos[16][16];
        for(int z=0;z<16;z++)for(int x=0;x<16;x++)floors[x][z]=surface(chunk,baseX+x,baseZ+z);
        boolean foundSurface=false;
        for(int n=0;n<100;n++){
            int x=3+(n*17+2)%10,z=3+(n*17+n/10)%10;
            BlockPos pos=floors[x][z];
            if(pos==null || inSquare(pos,LUCK_BUFFER)|| district(pos.getX(),pos.getZ())!=area)continue;
            foundSurface=true;
            int approaches=0;
            for(int[] side:SIDES){
                int dx=side[0],dz=side[1];
                if(step(chunk,pos,floors[x+dx][z+dz]) && step(chunk,floors[x+dx][z+dz],floors[x+2*dx][z+2*dz]))approaches++;
            }
            if(approaches<2)continue;
            int access=connected(chunk,floors,x,z);
            if(access<36)continue;
            Tier tier=tier(pos.getX(),pos.getZ());
            chunk.setBlockState(pos,Fortune.state(tier.ordinal()),false);
            if(tier!=Tier.NORMAL){
                Block trim=tier==Tier.FAVORABLE?Blocks.CYAN_WOOL:Blocks.ORANGE_WOOL;
                chunk.setBlockState(pos.below(),trim.defaultBlockState(),false);
            }
            if(!chosen.add(pos))throw new IllegalStateException("Duplicate site");
            counts.merge(tier,1,Integer::sum);
            chunk.setUnsaved(true);
            String biome=chunk.getNoiseBiome(pos.getX()>>2,pos.getY()>>2,pos.getZ()>>2).unwrapKey()
                .map(key->key.location().getPath()).orElse("unknown");
            biomes.merge(biome,1,Integer::sum);
            rows.add(pos.getX()+"\t"+pos.getY()+"\t"+pos.getZ()+"\t"+tier+"\t"+biome+"\t"+approaches+"\t"+area+"\t"+access);
            return true;
        }
        if(foundSurface)badAccess++;else badSurface++;
        return false;
    }

    private static int connected(LevelChunk chunk,BlockPos[][] floors,int x,int z){
        var todo=new ArrayDeque<Integer>();
        var visited=new BitSet(256);
        todo.add(x+16*z);visited.set(x+16*z);
        while(!todo.isEmpty()){
            int current=todo.removeFirst(),cx=current%16,cz=current/16;
            for(int[] side:SIDES){
                int nx=cx+side[0],nz=cz+side[1],index=nx+16*nz;
                if(nx<0 || nx>15 || nz<0 || nz>15 || visited.get(index)
                    || !step(chunk,floors[cx][cz],floors[nx][nz]))continue;
                todo.add(index);visited.set(index);
            }
        }
        return visited.cardinality();
    }

    private static boolean step(LevelChunk chunk,BlockPos a,BlockPos b){
        if(a==null || b==null || Math.abs(a.getY()-b.getY())>1)return false;
        if(a.getY()==b.getY())return true;
        return chunk.getBlockState((a.getY()<b.getY()?a:b).above(2)).isAir();
    }

    static BlockPos surface(LevelChunk chunk,int x,int z){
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
        return world instanceof Level l && protects(l,pos);
    }
    // Permit a single audited block write, never a general opening in spawn protection.
    private record DockWrite(Level level,BlockPos pos,net.minecraft.world.level.block.state.BlockState state){}
    private static final ThreadLocal<DockWrite> MERCHANT_DOCK_WRITE=new ThreadLocal<>();
    static void setMerchantDockBlock(ServerLevel level,BlockPos pos,net.minecraft.world.level.block.state.BlockState state){
        if(!protects(level,pos) || MERCHANT_DOCK_WRITE.get()!=null)throw new IllegalStateException("Invalid merchant dock edit");
        MERCHANT_DOCK_WRITE.set(new DockWrite(level,pos.immutable(),state));
        try {level.setBlockAndUpdate(pos,state);}
        finally {MERCHANT_DOCK_WRITE.remove();}
    }
    public static boolean isMerchantDockWrite(Level level,BlockPos pos,net.minecraft.world.level.block.state.BlockState state){
        DockWrite permit=MERCHANT_DOCK_WRITE.get();
        return permit!=null && permit.level()==level && permit.pos().equals(pos) && permit.state()==state;
    }

    public static boolean protects(Level world,BlockPos pos){
        return world==protectedLevel && inSquare(pos,PROTECTED);
    }
    private void breakBlock(BlockEvent.BreakEvent e){
        if(shelter(e.getLevel(),e.getPos()))e.setCanceled(true);
    }
    private void place(BlockEvent.EntityPlaceEvent e){
        if(shelter(e.getLevel(),e.getPos()))e.setCanceled(true);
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
        if(active && !Integrated.operational() && e.getEntity() instanceof ServerPlayer p)
            p.sendSystemMessage(Component.literal("Ломай жёлтые блоки «?». Каменные дорожки отмечают край укрытия. За ними свободная стройка и PvP."));
    }
}
