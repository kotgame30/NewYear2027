package bench;

import java.nio.file.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.scores.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.bus.api.EventPriority;
import com.mojang.authlib.GameProfile;
import fw.trials.*;

@Mod("d03bench")
public class GlassBench {
    static final int[][] stores={{2096,-2856},{2111,-2849},{2096,-2824},{2096,-2823},{2111,-2813},{2097,-2808},{2098,-2808},{2121,-2813},{2125,-2813},{2145,-2814}};
    static final String[] tables={"maintenance","provisions","salvage","provisions","maintenance","provisions","salvage","south_supplies","south_medical","south_cache"};
    final Stations stations=new Stations();
    final Posts posts=new Posts();
    final Hinge hinge=new Hinge();
    final Weathering weather=new Weathering();
    final Duet duet=new Duet();
    final List<ServerPlayer> players=new ArrayList<>();
    final Set<ChunkPos> tickets=new HashSet<>();
    ServerLevel w;int tick;boolean finished;int hits;
    final String mode=System.getProperty("d03.bench","");
    final boolean restart=Boolean.getBoolean("d03.restart");
    final boolean rolled=mode.equals("rollold")||mode.equals("rollnext");
    static final UUID boss=UUID.nameUUIDFromBytes("fwnocturne--1".getBytes(java.nio.charset.StandardCharsets.UTF_8));
    public GlassBench(){
        if(!Files.isRegularFile(Path.of(".d03-bench"))||!Path.of("").toAbsolutePath().normalize().equals(Path.of(System.getProperty("d03.test","")).toAbsolutePath()))return;
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,this::tick);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent e)->{
            if(e.getEntity() instanceof Defender p&&e.getBlocked()&&e.getBlockedDamage()>0)p.blocked++;
        });
    }
    void check(boolean ok,String line){
        if(!ok)throw new AssertionError(line);
        System.out.println("BENCH PASS "+tick+" "+line);
    }
    void load(int x,int z,int r){
        for(int i=-r;i<=r;i++)for(int j=-r;j<=r;j++){
            var c=new ChunkPos((x>>4)+i,(z>>4)+j);
            if(tickets.add(c)){w.setChunkForced(c.x,c.z,true);w.getChunk(c.x,c.z);}
        }
    }
    static final class Defender extends FakePlayer{
        Defender(ServerLevel w,int n){super(w,new GameProfile(new UUID(413030L,n),"D03Test"+n));}
        @Override public void teleportTo(ServerLevel level,double x,double y,double z,float yaw,float pitch){moveTo(x,y,z,yaw,pitch);}
        boolean vulnerable,scald;
        int contacts,blocked,taken;
        @Override public boolean isInvulnerableTo(net.minecraft.world.damagesource.DamageSource s){
            return !vulnerable&&!(scald&&s.is(net.minecraft.world.damagesource.DamageTypes.HOT_FLOOR));
        }
        @Override public boolean hurt(net.minecraft.world.damagesource.DamageSource s,float amount){
            if(scald&&s.is(net.minecraft.world.damagesource.DamageTypes.HOT_FLOOR)){
                invulnerableTime=0;contacts++;
                System.out.println("BENCH STEAM "+getName().getString()+" T="+level().getGameTime()+" power="+amount);
            }
            boolean received=super.hurt(s,amount);
            if(received&&vulnerable)taken++;
            return received;
        }
        void guard(int ticks){
            stopUsingItem();invulnerableTime=0;
            setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND,new ItemStack(Items.SHIELD));
            startUsingItem(net.minecraft.world.InteractionHand.OFF_HAND);
            useItemRemaining-=ticks;
        }
    }
    void guest(int n){
        var p=new Defender(w,n);
        p.setGameMode(GameType.SURVIVAL);
        p.setInvulnerable(true);
        p.setPos(2168.5,69,-2675.5+n);w.addNewPlayer(p);players.add(p);
        p.addTag("aurora_init");
    }
    void move(double x,double y,double z){
        int i=0;
        for(var p:players){p.setPos(x,y,z+(i++-1)*.84);p.setOnGround(true);p.setDeltaMovement(Vec3.ZERO);}
    }
    int value(String obj,String key){
        var b=w.getScoreboard();var s=b.getPlayerScoreInfo(ScoreHolder.forNameOnly(key),b.getObjective(obj));
        return s==null?0:s.value();
    }
    void set(String key,int v){
        var b=w.getScoreboard();b.getOrCreatePlayerScore(ScoreHolder.forNameOnly(key),b.getObjective("llglass")).set(v);
    }
    void stores(){
        for(int i=0;i<stores.length;i++){
            int[] p=stores[i];var b=(BarrelBlockEntity)w.getBlockEntity(new BlockPos(p[0],103,p[1]));
            if(b==null||b.getLootTable()==null||!b.getLootTable().location().toString().equals("aurora:cache/"+tables[i])||b.getLootTableSeed()!=0)
                throw new AssertionError("cache "+i);
        }
        check(true,"10 unopened caches, table + seed");
    }
    void opened(boolean first){
        var p=players.getFirst();
        int opened=0;
        boolean half=Boolean.getBoolean("d03.half");
        for(int i=0;i<stores.length;i++){
            int[] at=stores[i];
            var b=(BarrelBlockEntity)w.getBlockEntity(new BlockPos(at[0],103,at[1]));
            if(half&&i%2==1){
                if(b==null||b.getLootTable()==null||!b.getLootTable().location().toString().equals("aurora:cache/"+tables[i])||b.getLootTableSeed()!=0)
                    throw new AssertionError("unopened cache changed "+i);
                continue;
            }
            if(!first&&b.getLootTable()!=null)throw new AssertionError("cache regenerated");
            if(first)b.unpackLootTable(p);
            if(b.getLootTable()!=null||b.isEmpty())throw new AssertionError("empty "+at[0]+","+at[1]);
            opened++;
        }
        if(half)check(opened==5,"five rolled and five sealed W11 caches");
        else check(opened==10,first?"vanilla opened ten caches on W11":"all ten rolled caches loaded after upgrade");
    }
    Map<Integer,ItemStack> slots(){
        Map<Integer,ItemStack> all=new TreeMap<>();
        for(int i=0;i<stores.length;i++){
            int[] p=stores[i];var bin=(BarrelBlockEntity)w.getBlockEntity(new BlockPos(p[0],103,p[1]));
            if(bin==null||bin.getLootTable()!=null||bin.getContainerSize()!=27)throw new AssertionError("Unexpected barrel "+i);
            for(int j=0;j<27;j++)if(!bin.getItem(j).isEmpty())all.put(27*i+j,bin.getItem(j).copy());
        }
        return all;
    }
    void well(){
        check(value("llglass","well")==1,"glass available only after successful preflight");
        int cover=0;
        for(int[] row:new int[][]{{-2827,4},{-2826,5},{-2825,6},{-2824,6},{-2823,5},{-2822,3},{-2819,3},{-2818,4},{-2817,3}}){
            int z=row[0],y=z<-2820?140:102;
            for(int x=2168-row[1];x<=2168+row[1];x++){
                var top=new BlockPos(x,y,z);
                boolean optical=y==140&&x>=2166&&x<=2170&&z>=-2826&&z<=-2823;
                if(!w.getBlockState(top).is(optical?Blocks.LIGHT_BLUE_STAINED_GLASS:Blocks.GLASS)||w.getBlockState(top).getCollisionShape(w,top).isEmpty())throw new AssertionError("opening "+top);
                for(int h=90;h<y;h++)if(!w.getBlockState(new BlockPos(x,h,z)).isAir())throw new AssertionError("aperture "+x+" "+h+" "+z);
                cover++;
            }
        }
        check(cover==87,"87 clear, walkable glass floor blocks, 2 levels");
        for(int x=2165;x<=2171;x++)for(int y=103;y<107;y++)if(!w.getBlockState(new BlockPos(x,y,-2821)).is(Blocks.GLASS))
            throw new AssertionError("side window "+x+" "+y);
        check(true,"28 sealed panels at wet gallery");
        var p=players.getFirst();
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(Items.DIAMOND_PICKAXE));
        check(!p.gameMode.destroyBlock(new BlockPos(2168,140,-2823))&&!p.gameMode.destroyBlock(new BlockPos(2168,102,-2818)),"both skylights are protected");
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,ItemStack.EMPTY);
    }
    void footprints()throws Exception{
        int valid=0;
        try(var r=new java.io.BufferedReader(new java.io.InputStreamReader(fw.ll.Nocturne.class.getResourceAsStream("/assets/fwnocturne/posts.txt")))){
            for(String line:r.lines().toList()){
                int[] row=Arrays.stream(line.split(" ")).mapToInt(Integer::parseInt).toArray();
                var id=new String[]{"snap","pot","bird","ink","prism"}[row[1]];
                var type=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(net.minecraft.resources.ResourceLocation.parse("fwnocturne:"+id));
                var box=type.getDimensions().makeBoundingBox(row[2]+.5,row[3],row[4]+.5);
                w.getChunk(row[2]>>4,row[4]>>4);
                if(w.getBlockCollisions(null,box).iterator().hasNext())throw new AssertionError("post "+valid+" at "+line);
                valid++;
            }
        }
        check(valid==168,"all 168 W11 spawn boxes clear of block collisions");
    }
    void stairs(){
        var p=players.getFirst();
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(Items.DIAMOND_PICKAXE));
        for(int[] xyz:new int[][]{{2168,68,-2676},{2168,104,-2726},{2168,137,-2767},{2175,131,-2759},{2161,113,-2737},{2164,69,-2681},{2168,140,-2783}}){
            var b=new BlockPos(xyz[0],xyz[1],xyz[2]);
            var before=w.getBlockState(b);
            boolean broke=p.gameMode.destroyBlock(b);
            check(!broke&&!before.isAir()&&w.getBlockState(b)==before,"cannot mine "+b);
        }
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,ItemStack.EMPTY);
    }
    void lamps(boolean on){
        for(int x=2256;x<=2258;x++)
            if(!w.getBlockState(new BlockPos(x,150,-2841)).is(on?Blocks.OCHRE_FROGLIGHT:Blocks.POLISHED_BLACKSTONE))throw new AssertionError("lamp "+x+" on="+on);
        check(true,"3 vent lights "+on);
    }
    void rails(){
        int tests=0;
        for(int y:new int[]{74,82})for(int j=0;j<48;j++){
            if(j==0||j==47||j==35||j==36)continue;
            double a=Math.toRadians(3.75+j*7.5);
            for(double h:new double[]{.5,1.42}){
                double x=2168.5+25.9*Math.sin(a),z=-2831.5-25.9*Math.cos(a);
                if(!w.getBlockCollisions(players.getFirst(),new AABB(x-.10,y+h-.03,z-.10,x+.10,y+h+.03,z+.10)).iterator().hasNext())throw new AssertionError("rail "+x+","+y+","+z);
                tests++;
            }
        }
        check(tests==176,"176 solid samples on both balcony rails");
    }
    int count(ServerPlayer p,Item item){return p.getInventory().countItem(item);}
    static Object field(Object o,String k)throws Exception{
        var f=(o instanceof Class<?> c?c:o.getClass()).getDeclaredField(k);f.setAccessible(true);return f.get(o);
    }
    void expire()throws Exception{
        var entries=(Map<?,?>)field(field(field(Returns.class,"live"),"data"),"entries");
        var state=field(entries.get(Dungeon.GLASS),"round");
        var f=state.getClass().getDeclaredField("readyAt");f.setAccessible(true);
        check(f.getLong(state)>System.currentTimeMillis()+5300000,"original 90 minute W11 clock");
        f.setLong(state,1L);
    }
    void tick(ServerTickEvent.Post e){
        if(finished||++tick<15)return;
        try{
            w=e.getServer().overworld();
            if(!e.getServer().isDedicatedServer()||!"127.0.0.1".equals(e.getServer().getLocalIp())||e.getServer().getPlayerCount()!=0)throw new IllegalStateException("loopback copy must be empty");
            if(tick==15){
                load(2168,-2832,2);load(2198,-2832,1);load(2257,-2841,1);
                for(var b:stores)load(b[0],b[1],0);
                if(rolled){
                    // Two disposable forks of exactly the same ten opened W11 barrels.
                    // Invoke the unmodified W11 site restoration twice, without touching any slot.
                    guest(1);
                    var work=new HashSet<ChunkPos>();
                    new fw.ll.Rekindle().chunks(w,work);
                    for(var pos:work)load(pos.getMinBlockX(),pos.getMinBlockZ(),0);
                    return;
                }
                if(!mode.equals("upgrade"))stores();
                guest(1);
                if(mode.equals("open")||mode.equals("upgrade")){
                    move(2257.5,146,-2837.5);return;
                }
                guest(2);guest(3);
                check(Returns.active(w),"W11 active");
                if(mode.equals("posting")||mode.equals("postOld")){posts.tick(this);return;}
                if(restart){move(2257.5,146,-2837.5);return;}
                stairs();move(2257.5,146,-2837.5);
            }
            if(rolled){
                if(tick==50){
                    opened(false);
                    var site=new fw.ll.Rekindle();
                    check(site.loaded(w),"W11 site live");
                    var before=slots();
                    site.restore(w,2);
                    var next=slots();
                    var retained=before.entrySet().stream().filter(e0->ItemStack.matches(e0.getValue(),next.get(e0.getKey()))).count();
                    check(retained==before.size(),"all original occupied slots retained "+retained);
                    check(next.size()>before.size(),"authored restock on unused slots only "+next.size());
                    site.restore(w,2);
                    var twice=slots();
                    check(next.size()==twice.size()&&next.entrySet().stream().allMatch(e0->ItemStack.matches(e0.getValue(),twice.get(e0.getKey()))),"second dispatch cannot duplicate");
                    opened(false);
                }
                if(tick==75){lamps(false);end();}
                return;
            }
            if(mode.equals("posting")||mode.equals("postOld")){posts.tick(this);return;}
            if(mode.startsWith("weather")){weather.tick(this);return;}
            if(mode.startsWith("piston")){Steps.tick(this);return;}
            if(mode.equals("bounds")){
                if(tick==50){Bounds.run(this);end();}
                return;
            }
            if(mode.equals("keepers")){Keepers.tick(this);return;}
            if(mode.equals("probes")){stations.tick(this);return;}
            if(mode.equals("open")||mode.equals("upgrade")){
                boolean first=mode.equals("open");
                if(tick==42){
                    opened(first);
                    if(!first)well();
                    if(first){set("vent",1);set("heat",1);set("mirror1",1);set("mirror2",2);}
                    else check(value("llglass","vent")==1&&value("llglass","heat")==1&&value("llglass","mirror1")==1&&value("llglass","mirror2")==2,"mid-run W11 checkpoint survived upgrade");
                }
                if(tick==68){lamps(true);end();}
                return;
            }
            if(restart){
                if(tick==50){
                    check(Returns.round(w,Dungeon.GLASS)==2,"second run persisted");
                    check(value("llglass","atRest")==1,"dormant pose restored after cooldown and restart");
                    check(value("llglass","sunWest")==0&&value("llglass","sunSouth")==0&&value("llglass","sunEast")==0,"no stale sunlight");
                    well();lamps(false);stores();end();
                }
                return;
            }
            if(tick==40){
                check(w.getEntity(boss)==null&&value("llglass","atRest")==1,"dormant lens without early actor");
                well();footprints();lamps(false);set("vent",1);}
            if(tick==55){lamps(true);set("vent",0);}
            if(tick==70){lamps(false);set("vent",1);set("heat",1);set("solved",1);set("gateTravel",36);move(2168.5,141,-2825.5);}
            if((mode.equals("duet")||mode.equals("mixed"))&&tick>=90){duet.tick(this);return;}
            if(tick==100){
                rails();
                move(2188.5,65,-2831.5);
            }
            if(tick==114){
                check(w.getEntity(boss)==null&&players.stream().noneMatch(p->p.getTags().contains("aurora_arena")),"direct arena arrival denied");
                for(var p:players)p.addTag("aurora_init");
            }
            if(tick>=115&&tick<188)move(Math.max(2188.5,2204-Math.max(0,tick-131)*.58),65,-2831.5);
            if(tick==175)check(players.stream().allMatch(p->p.getTags().contains("aurora_arena")),"three players admitted through east threshold");
            if(tick==188)check(value("llglass","atRest")==0,"no dormant image during active encounter");
            if(mode.startsWith("hinge")&&tick>=188){hinge.tick(this);return;}
            if(mode.equals("drills")&&tick>=188){
                if(tick==188)Drills.shield(this);
                if(tick==189)Drills.after(this);
                if(tick==191)Drills.panes(this);
                if(tick==194)move(2168.5,141,-2820.5);
                if(tick==236){
                    check(w.getEntity(boss)==null,"party wipe despawns boss");
                    check(value("llglass","atRest")==1,"dormant pose after wipe");
                    check(value("llglass","silver0")+value("llglass","silver1")+value("llglass","silver2")==0,"all mirrors repaired");
                    check(value("llglass","gateTravel")==36&&value("llglass","solved")==1,"shortcut remains solved");
                    for(var p:players)p.addTag("aurora_init");
                }
                if(tick>=240&&tick<306)move(Math.max(2188.5,2204-Math.max(0,tick-248)*.58),65,-2831.5);
                if(tick==313){
                    check(w.getEntity(boss) instanceof LivingEntity a&&a.isAlive()&&a.getHealth()==320,"fresh glazier after walking back");
                    stores();end();
                }
                return;
            }
            if(tick==188){
                check(w.getEntity(boss) instanceof LivingEntity,"single live glazier");
                set("sunWest",1);set("sunSouth",1);set("sunEast",1);
            }
            if(tick>188&&tick<420&&tick%14==0&&w.getEntity(boss) instanceof LivingEntity a&&a.isAlive()){
                var player=players.get(hits%2);
                if(player.hasLineOfSight(a)&&a.hurt(w.damageSources().playerAttack(player),37))hits++;
            }
            if(tick==460){
                check(value("llposts","cleared")==1&&hits>=2,"controlled group kill");
                check(value("llglass","atRest")==0,"no image after victory");
                var a=players.get(0);var b=players.get(1);var c=players.get(2);
                check(count(a,Items.SPYGLASS)+count(b,Items.SPYGLASS)==1,"one W11 trophy between contributors");
                check(count(a,Items.POTION)==1&&count(b,Items.POTION)==1&&c.getInventory().isEmpty(),"group receipt and idle exclusion");
                stores();expire();
            }
            if(tick==685){
                check(Returns.round(w,Dungeon.GLASS)==1,"occupied room delays restore");
                move(2178,69,-2675);
            }
            if(tick==1040){
                check(Returns.round(w,Dungeon.GLASS)==2,"empty room restored");
                check(value("llglass","vent")==0&&value("llglass","heat")==0&&value("llglass","solved")==0&&value("llposts","cleared")==0,"all main locks reset");
                check(value("llglass","mirror1")==1&&value("llglass","mirror2")==2,"second lens pair");
                stores();move(2257.5,146,-2837.5);
            }
            if(tick==1075){
                lamps(false);
                check(value("llglass","sunWest")==0&&value("llglass","sunSouth")==0&&value("llglass","sunEast")==0,"new round clears optional stations");
                end();
            }
        }catch(Throwable failure){failure.printStackTrace();System.out.println("BENCH FAIL "+tick);end();}
    }
    void end(){
        finished=true;
        for(var p:players)p.discard();
        tickets.forEach(c->w.setChunkForced(c.x,c.z,false));
        System.out.println("BENCH END");
    }
}
