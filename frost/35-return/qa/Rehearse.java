package audit;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.scores.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.bus.api.EventPriority;
import com.mojang.authlib.GameProfile;
import fw.trials.*;

@Mod("traceaudit")
@SuppressWarnings({"unchecked","deprecation","rawtypes"})
public class Rehearse {
    ServerLevel w;
    int tick,step,at,successes;
    boolean finished;
    String test=System.getProperty("rehearse","");
    List<ServerPlayer> players=new ArrayList<>();
    Set<ChunkPos> tickets=new HashSet<>();
    ServerPlayer leader,second,observer,helper,drop,leaver;
    void print(String s){System.out.println("W11QA "+tick+" "+s);}
    void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);print(msg);}
    void next(){at=tick;step++;successes=0;}
    void load(int x,int z){
        for(int i=-2;i<=2;i++)for(int j=-2;j<=2;j++){
            var c=new ChunkPos((x>>4)+i,(z>>4)+j);
            if(tickets.add(c)){w.setChunkForced(c.x,c.z,true);w.getChunk(c.x,c.z);}
        }
    }
    void end(){
        finished=true;
        for(var p:players)p.discard();
        tickets.forEach(c->w.setChunkForced(c.x,c.z,false));
        System.out.println("W11QA END "+test);
    }
    static String id(Entity e){return BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString();}
    static UUID uid(int n){return new UUID(1194756L,n);}
    ServerPlayer guest(int n){
        // The default fake packet listener discards teleport packets. Move this
        // synthetic body to the requested point for floor and clearance tests.
        var p=new FakePlayer(w,new GameProfile(uid(n),"ReturnQA"+n)){
            // FakePlayer always returns OptionalInt.empty. Exercise the real
            // provider and server container here. No client window is involved.
            @Override public OptionalInt openMenu(net.minecraft.world.MenuProvider provider,
                    java.util.function.Consumer<net.minecraft.network.RegistryFriendlyByteBuf> writer){
                if(!test.equals("mechanisms")||provider==null)return OptionalInt.empty();
                var menu=provider.createMenu(1,getInventory(),this);
                if(menu==null)return OptionalInt.empty();
                containerMenu=menu;
                return OptionalInt.of(1);
            }
            @Override public void teleportTo(ServerLevel level,double x,double y,double z,float yaw,float pitch){
                moveTo(x,y,z,yaw,pitch);
            }
        };
        p.setGameMode(GameType.SURVIVAL);
        p.setInvulnerable(true);
        p.setPos(1680+n,67,-1571);
        w.addNewPlayer(p);
        p.addTag("aurora_init");
        players.add(p);
        return p;
    }
    void party(){
        if(test.startsWith("solo")||test.startsWith("legacy")){
            leader=second=guest(test.contains("late")?8:1);return;
        }
        leader=guest(1);second=guest(test.startsWith("repeat")?4:2);observer=guest(3);
        if(test.equals("crew")){
            helper=guest(4);drop=guest(5);leaver=guest(6);return;
        }
        if(!test.startsWith("repeat"))for(int i=0;i<36;i++)leader.getInventory().setItem(i,new ItemStack(Items.COBBLESTONE,64));
    }
    static Object field(Object o,String k)throws Exception{
        var f=(o instanceof Class c?c:o.getClass()).getDeclaredField(k);f.setAccessible(true);return f.get(o);
    }
    int score(String obj,String key){
        var sb=w.getScoreboard();var v=sb.getPlayerScoreInfo(ScoreHolder.forNameOnly(key),sb.getObjective(obj));return v==null?0:v.value();
    }
    LivingEntity find(String id){
        for(Entity e:w.getAllEntities())if(e instanceof LivingEntity mob&&id(e).equals(id)&&mob.isAlive())return mob;
        return null;
    }
    void approach(double x,double y,double z,boolean north){
        for(int i=0;i<players.size();i++){
            var p=players.get(i);
            p.setPos(x+(north?(i%3)*.75-.75:0),y,z+(north?-(i/3):i*.75-.75));p.setOnGround(true);
        }
    }
    void assault(LivingEntity a,int t){
        if(t%12!=0||a==null)return;
        var p=successes==0||a.getHealth()>35?leader:second;
        if(test.equals("crew"))p=switch(successes){case 0->leaver;case 1->drop;case 2->helper;default->p;};
        if(!p.hasLineOfSight(a)){print("blocked "+a.position());return;}
        float damage=successes==0?16:a.getHealth()<=35?50:Math.min(70,a.getHealth()-16);
        if(test.equals("crew")&&successes<3)damage=16;
        float hp=a.getHealth();
        if(a.hurt(w.damageSources().playerAttack(p),damage)){
            if(test.equals("crew")){
                if(p==leaver)p.setPos(-429.5,68,-1593.5);
                if(p==drop)p.discard();
            }
            successes++;print("STRIKE "+id(a)+" by "+p.getName().getString()+" "+hp+" -> "+a.getHealth());
        }
    }
    void inventory(){
        for(var p:players){
            var inv=p.getInventory();
            print(p.getName().getString()+" items "+inv.items.stream().filter(s->!s.isEmpty()&&!s.is(Items.COBBLESTONE)).toList());
        }
    }
    // Export only the private, anonymized view that the simulated visitor
    // receives. The same codec is consumed by the client-only display probe.
    void supplies(ServerPlayer p){
        var kinds=new HashSet<>();
        for(var item:p.getInventory().items)if(item.is(Items.POTION))
            kinds.add(item.get(net.minecraft.core.component.DataComponents.POTION_CONTENTS));
        check(kinds.size()==3&&count(p,"minecraft:potion")==3,"three personal provisions");
    }
    void archive(String key,ServerPlayer p)throws Exception{
        var server=w.getServer();
        var dispatcher=server.getCommands().getDispatcher();
        var source=p.createCommandSourceStack();
        check(dispatcher.execute("dungeons chat",source)==1,"journal command available");
        var type=Class.forName("fw.trials.Journal");
        var viewType=Class.forName("fw.trials.Journal$View");
        var returns=field(Returns.class,"live");
        var pages=new ArrayList<>();
        long now=System.currentTimeMillis();
        for(var d:Dungeon.values()){
            var page=call(type,"page",new Class[]{Returns.class,Dungeon.class,ServerPlayer.class,long.class},returns,d,p,now);
            pages.add(page);
            if((int)field(page,"state")==4)throw new AssertionError("Dormant controller "+d);
        }
        var ctor=viewType.getDeclaredConstructor(boolean.class,int.class,boolean.class,List.class);ctor.setAccessible(true);
        var db=field(returns,"data");
        var codec=(net.minecraft.network.codec.StreamCodec)field(viewType,"CODEC");
        var view=ctor.newInstance(false,call(db,"waiting",new Class[]{UUID.class},p.getUUID()),fw.theatre.Encore.pending(w,p),pages);
        var buf=new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(),server.registryAccess());
        try{
            codec.encode(buf,view);
            byte[] binary=new byte[buf.readableBytes()];buf.getBytes(0,binary);
            var name=java.nio.file.Path.of("views");java.nio.file.Files.createDirectories(name);
            if(!view.equals(codec.decode(buf))||buf.readableBytes()!=0)throw new AssertionError("Bad view codec");
            java.nio.file.Files.write(name.resolve(test+"-"+key+".bin"),binary);
        }finally{buf.release();}
    }
    void scenario()throws Exception{
        int t=tick-at;
        switch(step){
            case 0 -> {
                load(4105,-86);load(4105,-118);
                party();archive("before",second);next();
            }
            case 1 -> {
                if(t<60)break;
                approach(4105.5,72,Math.min(-90.5,-117.5+(t-60)*.78),true);
                var route=trace.Trace.class.getDeclaredMethod("route",ServerPlayer.class);
                route.setAccessible(true);
                for(var p:players)route.invoke(field(trace.Trace.class,"live"),p);
                if(t==101){
                    for(var p:players)print("Lynx "+p.position()+" "+p.getTags());
                    check(players.stream().allMatch(p->p.getTags().contains("trace_admit")),"Lynx valid crossings");
                    next();
                }
            }
            case 2 -> {
                var a=find("frostlynx:lamplighter");
                assault(a,t);
                if(leader.getTags().contains("trace_lynx_won")||second.getTags().contains("trace_lynx_won")){
                    print("LYNX won");next();
                }else if(t>600)throw new AssertionError("Lynx did not finish "+a);
            }
            case 3 -> {
                if(test.equals("crew")){
                    if(t==30){
                        check(count(leader,"frostlynx:lynx_stash")==1&&count(leader,"minecraft:diamond")==2,"only leader awarded trophy");
                        check(count(helper,"minecraft:potion")==1&&count(second,"minecraft:potion")==1,"active players received shares");
                        check(observer.getInventory().isEmpty()&&leaver.getInventory().isEmpty(),"idle and withdrawal excluded");
                        check(drop.isRemoved(),"disconnected user absent");
                        drop=guest(5);
                    }
                    if(t==85){
                        check(count(drop,"minecraft:golden_carrot")==6&&count(drop,"minecraft:potion")==1,"disconnected helper paid after return");
                        check(count(drop,"minecraft:diamond")==0&&count(second,"minecraft:diamond")==0,"no bonus for finisher or disconnect");
                        archive("rejoin",drop);end();
                    }
                    break;
                }
                if(t==50){inventory();load(2178,-2832);load(2205,-2832);approach(2204,65,-2831.5,false);next();}
            }
            case 4 -> {
                if(t<21)break;
                approach(Math.max(2188.5,2204-(t-21)*.58),65,-2831.5,false);
                if(t==60){
                    for(var p:players)print("glass "+p.position()+" "+p.getTags());
                    check(players.stream().allMatch(p->p.getTags().contains("aurora_arena")),"Glass valid crossings");next();
                }
            }
            case 5 -> {
                var a=find("fwnocturne:glazier");
                assault(a,t);
                if(score("llposts","cleared")==1){print("GLASS won");next();}
                else if(t>600)throw new AssertionError("Glass did not finish "+a);
            }
            case 6 -> {
                if(t==60){
                    inventory();archive("finale",second);load(-326,-3371);
                    approach(-326.5,-31,-3370.5,true);next();
                }
            }
            case 7 -> {
                var knot=find("frosttheatre:knot");
                if(knot!=null){
                    second.setPos(knot.getX()+1.3,-31,knot.getZ()+.5);
                    if(second.canInteractWithEntity(knot,0)&&second.hasLineOfSight(knot)){
                        second.attack(knot);
                        if(knot.isRemoved())print("KNOT");
                    }
                }
                var a=find("frosttheatre:magpie");
                if(a!=null&&a.getY()< -29.8&&t%11==0){
                    leader.setPos(a.getX()+1.5,-31,a.getZ()+.85);
                    if(a.hurt(w.damageSources().playerAttack(leader),45))print("PUNISH");
                }
                if(a==null&&t>100){print("THEATRE finish");next();}
                else if(t>1800)throw new AssertionError("Theatre did not finish");
            }
            case 8 -> {
                if(t==70){
                    inventory();supplies(second);archive("after",second);
                    if(test.startsWith("legacy")){
                        check(count(leader,"minecraft:spyglass")==1&&count(leader,"minecraft:diamond")==2,"only previously trophy-less glass has new first reward");
                        check(count(leader,"stitch:scissors")+count(leader,"frostlynx:lynx_stash")==0,"no historical trophy cloned");
                        check(count(leader,"minecraft:golden_carrot")==18,"all first personal rewards for late solo");
                        end();break;
                    }
                    if(test.startsWith("solo")){
                        boolean novice=test.contains("late");
                        check(players.size()==1,"only one body");
                        check(novice?count(leader,"minecraft:golden_carrot")==18:count(leader,"minecraft:cooked_beef")==9,"solo full set");
                        check(count(leader,"minecraft:diamond")==0&&count(leader,"minecraft:spyglass")==0,"solo no more first trophy");
                        end();break;
                    }
                    check(observer.getInventory().isEmpty(),"Idle bystander has no mail");
                    check(!second.getInventory().isEmpty(),"Assistant has loot");
                    if(test.startsWith("repeat")){
                        supplies(leader);
                        check(count(leader,"minecraft:cooked_beef")==9,"veteran ordinary kits only");
                        check(count(second,"minecraft:golden_carrot")==18,"first personal clear x3 late arrival");
                        check(players.stream().allMatch(p->count(p,"stitch:scissors")+count(p,"minecraft:spyglass")+count(p,"frostlynx:lynx_stash")+count(p,"minecraft:diamond")==0),"no duplicate trophies or enhanced kits");
                    }
                    end();
                }
            }
        }
    }

    BlockPos floe=new BlockPos(3910,98,-242),ice=new BlockPos(2095,104,-2827);
    BlockPos vent=new BlockPos(2258,103,-2832),shortcut=new BlockPos(2206,103,-2832);
    BlockPos store=new BlockPos(2096,103,-2856);
    int index=0;
    int round(Dungeon d){return Returns.round(w,d);}
    int count(ServerPlayer p,String s){return p.getInventory().items.stream().filter(a->!a.isEmpty()&&BuiltInRegistries.ITEM.getKey(a.getItem()).toString().equals(s)).mapToInt(ItemStack::getCount).sum();}
    void backup(BlockPos pos,int index)throws Exception{
        if(!w.getBlockState(pos).is(pos==floe?Blocks.CHEST:Blocks.BARREL))
            w.setBlock(pos,(pos==floe?Blocks.CHEST:Blocks.BARREL).defaultBlockState(),18);
        var c=(net.minecraft.world.Container)w.getBlockEntity(pos);
        c.setItem(0,new ItemStack(Items.CLAY_BALL,index));c.setChanged();
    }
    void hidden(BlockPos pos,int index,Dungeon site){
        var c=(net.minecraft.world.Container)w.getBlockEntity(pos);
        var item=c.getItem(0);
        check(item.is(Items.CLAY_BALL)&&item.getCount()==index,site+" customer deposit restored");
        check(!c.getItem(10).isEmpty()&&!c.getItem(16).isEmpty(),site+" replay kit");
    }
    void stores(boolean before)throws Exception{
        int props=0,blue=0,green=0,total=0;
        var snow=Class.forName("fw.theatre.SnowPlay");
        var catalogue=(Map<BlockPos,Integer>)field(snow,"caches");
        for(var pos:catalogue.keySet()){
            w.getChunkAt(pos);
            var prop=w.getBlockEntity(pos);
            var c=(net.minecraft.world.Container)field(prop,"cache");
            inspect(c,++total,pos,before);
            props++;
        }
        var file=w.getServer().getServerDirectory().resolve("hooks.csv");
        for(var line:java.nio.file.Files.readAllLines(file)){
            var a=line.split(",");
            if(a.length<7)continue;
            var p=new BlockPos(Integer.parseInt(a[1]),Integer.parseInt(a[2]),Integer.parseInt(a[3]));
            w.getChunkAt(p);
            if(a[4].equals("chest")){
                var pos=p.below(2);
                if(before&&w.getBlockState(pos).is(Blocks.DEEPSLATE_TILES))w.setBlock(pos,Blocks.BARREL.defaultBlockState(),18);
                inspect((net.minecraft.world.Container)w.getBlockEntity(pos),++total,p,before);
                blue++;
            }
        }
        for(int[] xy:(int[][])field(Class.forName("fw.ll.Rekindle"),"STORES")){
            var pos=new BlockPos(xy[0],103,xy[1]);w.getChunkAt(pos);
            var c=(net.minecraft.world.Container)w.getBlockEntity(pos);
            inspect(c,++total,pos,before);
            green++;
        }
        check(props==30&&blue==4&&green==10,"stores "+(before?"prepared":"restored")+" "+props+"+"+blue+"+"+green);
    }
    void inspect(net.minecraft.world.Container box,int id,BlockPos pos,boolean before){
        if(box==null)throw new AssertionError("Missing container "+pos);
        if(before){
            box.setItem(2,new ItemStack(Items.CLAY_BALL,id));
            box.setItem(10,ItemStack.EMPTY);
            box.setItem(16,new ItemStack(Items.QUARTZ,id));
            box.setChanged();
        }else if(!box.getItem(2).is(Items.CLAY_BALL)||box.getItem(2).getCount()!=id||
                box.getItem(10).isEmpty()||!box.getItem(16).is(Items.QUARTZ)||box.getItem(16).getCount()!=id)
            throw new AssertionError("Wrong supply or overwritten deposit "+pos+" "+box.getItem(2)+" "+box.getItem(10)+" "+box.getItem(16));
        if(test.equals("series")&&!before){
            stockVariants.computeIfAbsent(pos,k->new HashSet<>()).add(box.getItem(10).getItem());
            if(step<60){
                box.setItem(10,ItemStack.EMPTY);
                box.setChanged();
            }
        }
    }
    void gates()throws Exception{
        int closed=0,blocked=0;
        var file=w.getServer().getServerDirectory().resolve("hooks.csv");
        for(var line:java.nio.file.Files.readAllLines(file)){
            var a=line.split(",");
            if(a.length<7||!a[4].equals("gate"))continue;
            var p=new BlockPos(Integer.parseInt(a[1]),Integer.parseInt(a[2]),Integer.parseInt(a[3]));
            for(int i=-1;i<=1;i++)for(int y=0;y<3;y++){
                var pos=p.offset(a[6].equals("z")?i:0,y,a[6].equals("x")?i:0);
                if(w.getBlockState(pos).is(Blocks.BARRIER))closed++;
                if(!w.getBlockState(pos).getCollisionShape(w,pos).isEmpty())blocked++;
                else print("open "+a[0]+" "+pos);
            }
        }
        check(blocked==63,"blue gates blocked "+blocked+" barriers "+closed);
        int silver=0,solid=0;
        for(var pane:(List<List<BlockPos>>)field(Class.forName("fw.ll.Nocturne"),"panes")){
            check(score("llglass","silver"+silver++)==0,"silver online");
            for(var pos:pane){
                if(w.getBlockState(pos).getCollisionShape(w,pos).isEmpty())throw new AssertionError("missing pane "+pos);
                solid++;
            }
        }
        check(silver==3&&solid>0,"all mirrors solid "+solid);
    }
    void recovery()throws Exception{
        int t=tick-at;
        switch(step){
            case 0->{
                load(3910,-242);load(2095,-2827);
                leader=guest(1);
                leader.setPos(3915.5,99,-241.5);
                check(round(Dungeon.LYNX)==1,"round before expiry");
                backup(floe,4);backup(ice,5);
                stores(true);
                var c=(net.minecraft.world.Container)w.getBlockEntity(store);
                check(c!=null,"workshop cache found");
                c.setItem(0,new ItemStack(Items.CLAY_BALL,6));c.setChanged();
                for(var pos:List.of(vent,shortcut))w.setBlock(pos,Blocks.AIR.defaultBlockState(),18);
                var cl=Class.forName("fw.ll.Nocturne");
                var f=cl.getDeclaredMethod("glass",ServerLevel.class,int.class,boolean.class);f.setAccessible(true);
                for(int i=0;i<3;i++)f.invoke(null,w,i,true);
                next();
            }
            case 1->{
                if(t==135){
                    inventory();
                    check(count(leader,"frostlynx:lynx_stash")==1,"Lynx trophy delivered");
                    check(count(leader,"minecraft:spyglass")==1,"prism delivered");
                    check(count(leader,"stitch:scissors")==1,"scissors delivered");
                    check(count(leader,"minecraft:diamond")==6,"exact enhanced kit x3");supplies(leader);
                }
                if(t==390){
                    check(round(Dungeon.GLASS)==2&&round(Dungeon.THEATRE)==2,"empty zones rotate independently");
                    check(round(Dungeon.LYNX)==1&&w.getBlockState(floe).is(Blocks.CHEST),"occupied zone intact");
                    check(w.getBlockState(vent).is(Blocks.BARRIER)&&w.getBlockState(shortcut).is(Blocks.PACKED_ICE),"gate and ice restored");
                    check(score("llglass","solved")==0&&score("llglass","heat")==0&&score("llglass","vent")==0&&score("llposts","cleared")==0,"glass locks reset");
                    check(score("llglass","mirror1")==1&&score("llglass","mirror2")==2,"lenses varied");
                    check(score("llglass","silver1")==0,"mirror restored");
                    check(w.getBlockState(ice).is(Blocks.PACKED_ICE),"steam reservoir sealed");
                    hidden(store,6,Dungeon.GLASS);
                    archive("blocked",leader);
                    leader.setPos(-489,68,-1599);
                    next();
                }
            }
            case 2->{
                if(t==205){leader.setPos(3915.5,99,-241.5);}
                if(t==300){
                    check(round(Dungeon.LYNX)==1,"entry during warmup cancels");
                    leader.setPos(-489,68,-1599);
                    next();
                }
            }
            case 3->{
                if(t>600)throw new AssertionError("Lynx did not restore");
                if(round(Dungeon.LYNX)<2)break;
                check(w.getBlockState(floe).is(Blocks.PACKED_ICE),"lake frozen");
                check(w.getBlockState(new BlockPos(4105,72,-113)).is(Blocks.BARRIER),"E1 solid");
                var snow=Class.forName("fw.theatre.SnowPlay");
                var gates=(Map<?,?>)field(snow,"gates");
                int closed=0;
                for(var loc:gates.values())if(w.getBlockState((BlockPos)loc).is(Blocks.IRON_BARS))closed++;
                check(!gates.isEmpty()&&closed==gates.size(),"theatre gates "+closed+"/"+gates.size());
                stores(false);gates();
                check(count(leader,"minecraft:diamond")==6,"no duplicate during reset");
                var steam=Class.forName("fw.ll.SteamLine");
                var open=steam.getDeclaredMethod("open",ServerLevel.class,ServerPlayer.class);open.setAccessible(true);
                open.invoke(((Map<?,?>)field(steam,"active")).get(w),w,leader);
                hidden(ice,5,Dungeon.GLASS);
                next();
            }
            case 4->{
                int[][] path={{0,3},{3,3},{3,0},{3,-3},{0,-3},{0,0}};
                if(t<90){
                    int[] s=path[(t-1)/15];
                    leader.setPos(floe.getX()+s[0]+.5,99,floe.getZ()+s[1]+.5);
                    leader.setOnGround(true);
                }
                if(t==100){
                    check(w.getBlockState(floe).is(Blocks.CHEST),"C2 real six-step solve");
                    hidden(floe,4,Dungeon.LYNX);
                    check(count(leader,"minecraft:diamond")==6,"no second enhanced kit");
                    inventory();archive("reset",leader);end();
                }
            }
        }
    }

    List<?> marks,posts;
    Object reg;
    List<ChunkPos> work=new ArrayList<>();
    Set<String> seenposts=new HashSet<>();
    Object call(Object o,String key,Class<?>[] types,Object...args)throws Exception{
        var f=(o instanceof Class c?c:o.getClass()).getDeclaredMethod(key,types);
        f.setAccessible(true);return f.invoke(o,args);
    }
    void census()throws Exception{
        int t=tick-at;
        switch(step){
            case 0->{
                if(t>960)throw new AssertionError("reset timed out");
                if(t<80||Arrays.stream(Dungeon.values()).anyMatch(d->round(d)<3))break;
                for(var d:Dungeon.values())check(round(d)==3,"rotation 3 "+d);
                leader=guest(6);second=guest(7);
                reg=call(Class.forName("fw.lynxlab.LynxLab"),"state",new Class[]{ServerLevel.class},w);
                marks=(List<?>)field(reg,"marks");posts=(List<?>)field(Class.forName("fw.ll.Nocturne"),"posts");
                var keys=new LinkedHashSet<ChunkPos>();
                for(var s:marks)keys.add(new ChunkPos(BlockPos.containing((Vec3)field(s,"pos"))));
                for(var s:posts)keys.add(new ChunkPos(BlockPos.containing((Vec3)field(s,"p"))));
                var roommap=(Map<?,?>)field(Class.forName("fw.theatre.RoomFights"),"rooms");
                for(var room:roommap.values())for(var slot:(Object[])field(room,"cast")){
                    var pos=BlockPos.containing((Vec3)field(slot,"mark"));
                    for(int i:new int[]{-2,2})for(int j:new int[]{-2,2})keys.add(new ChunkPos(pos.offset(i,0,j)));
                }
                work.addAll(keys);print("chunk count "+keys.size()+" watch "+marks.size()+" glass "+posts.size());
                next();
            }
            case 1->{
                int stop=Math.min(t*3,work.size());
                while(index<stop){
                    var c=work.get(index++);
                    if(w.setChunkForced(c.x,c.z,true))tickets.add(c);
                }
                if(t*3>work.size()+144){
                    var rooms=(Map<?,?>)field(Class.forName("fw.theatre.RoomFights"),"rooms");
                    var actors=new HashSet<UUID>();
                    int all=0;
                    for(var room:rooms.values())for(var slot:(Object[])field(room,"cast")){
                        all++;
                        var entity=(Entity)field(slot,"actor");
                        if(entity==null||!entity.isAlive()||entity.isRemoved())print("CHECK SLOT "+field(slot,"key"));
                        else actors.add(entity.getUUID());
                    }
                    check(actors.size()==all&&all==190,"Theatre cast "+actors.size()+"/"+all);
                    var patrol=new HashMap<String,Integer>();int stale=0,alter=0;
                    for(Entity ent:w.getAllEntities()){
                        var meta=ent.getPersistentData();
                        if(!meta.contains("spot")||!id(ent).startsWith("frostlynxlab:"))continue;
                        var k=meta.getString("spot");patrol.merge(k,1,Integer::sum);
                        if(meta.getInt("fwShift")!=2)stale++;
                        for(var s:marks)if(field(s,"id").equals(k)){
                            var orig=(String)field(s,"kind");
                            if(orig.equals("hound")&&id(ent).contains("watchman")||orig.equals("watchman")&&id(ent).contains("hound"))alter++;
                        }
                    }
                    print("patrol "+patrol.size()+" old="+stale+" varied="+alter+" pending="+((List<?>)field(reg,"pending")).size());
                    for(var s:marks)if(!patrol.containsKey((String)field(s,"id")))print("CHECK POST "+s);
                    check(patrol.size()==250&&stale==0&&patrol.values().stream().allMatch(n->n==1),"Lynx 250 unique guards");
                    check(alter>0,"new patrols "+alter);
                    next();
                }
            }
            case 2->{
                int probe=0;
                for(Object s:posts){
                    UUID id=(UUID)field(s,"id");
                    if(w.getEntity(id) instanceof LivingEntity a&&a.isAlive()){
                        seenposts.add(id.toString());probe++;continue;
                    }
                    if(seenposts.contains(id.toString()))continue;
                    Vec3 v=(Vec3)field(s,"p");
                    leader.setPos(v.x,v.y+15,v.z);
                    if(t%100==0)print("glass "+seenposts.size()+" next "+s);
                    break;
                }
                if(t>850)throw new AssertionError("remaining glass "+seenposts.size());
                if(seenposts.size()<posts.size())break;
                int varied=0;
                for(Object s:posts){
                    Entity a=w.getEntity((UUID)field(s,"id"));
                    if(a!=null&&!field(a,"kind").equals(field(s,"kind")))varied++;
                }
                check(probe==posts.size()&&varied>0,"Glass "+probe+"/"+posts.size()+" varied "+varied);
                next();
            }
            case 3->{
                Object loop=field(Returns.class,"live");
                for(var d:Dungeon.values()){
                    double[] at=switch(d){
                        case THEATRE -> new double[]{-326.5,-31,-3370.5};
                        case LYNX -> new double[]{4105.5,72,-90.5};
                        case GLASS -> new double[]{2188.5,65,-2831.5};
                    };
                    leader.setPos(at[0],at[1],at[2]);
                    leader.getPersistentData().putInt("fw_visit_"+d.key,2);
                    call(loop,"arrive",new Class[]{ServerPlayer.class},leader);
                    check(leader.distanceToSqr(d.x+.5,d.y,d.z+.5)<64&&w.noCollision(leader),"previous visit safe "+d+" "+leader.position());
                }
                Object ledger=field(loop,"data");
                int folios=0;
                for(Object hist:((Map<?,?>)field(ledger,"entries")).values()){
                    for(Object m:List.copyOf(((Map<?,?>)field(hist,"pages")).values())){
                        var id=(UUID)field(m,"edition");if(id==null||(boolean)field(m,"spent"))continue;
                        var book=(ItemStack)call(Class.forName("fw.trials.Relics"),"folio",new Class[]{UUID.class},id);
                        var hand=net.minecraft.world.InteractionHand.MAIN_HAND;
                        second.setItemInHand(hand,book.copy());
                        second.setShiftKeyDown(false);second.getItemInHand(hand).use(w,second,hand);
                        check(!second.getItemInHand(hand).isEmpty()&&!(boolean)field(m,"spent"),"preview keeps book");
                        second.setShiftKeyDown(true);second.getItemInHand(hand).use(w,second,hand);
                        check(second.getItemInHand(hand).isEmpty()&&(boolean)field(m,"spent"),"transferred book consumed");
                        leader.setItemInHand(hand,book.copy());leader.setShiftKeyDown(true);
                        var res=leader.getItemInHand(hand).use(w,leader,hand);
                        check(res.getResult()==net.minecraft.world.InteractionResult.FAIL,"copied book rejected");
                        folios++;break;
                    }
                }
                check(folios>0,"tested editions "+folios);archive("received",second);
                end();
            }
        }
    }

    BlockHitResult pick(BlockPos target)throws Exception{
        load(target.getX(),target.getZ());
        var p=leader;
        for(int r:new int[]{2,1,3,4})for(int dz=r;dz>=-r;dz--)for(int dx=-r;dx<=r;dx++){
            if(Math.max(Math.abs(dx),Math.abs(dz))!=r)continue;
            for(int dy:new int[]{-1,-2,0,-3}){
                BlockPos foot=target.offset(dx,dy,dz);
                var shape=w.getBlockState(foot.below()).getCollisionShape(w,foot.below());
                if(shape.isEmpty())continue;
                p.setPos(foot.getX()+.5,foot.getY()-1+shape.max(Direction.Axis.Y)+.001,foot.getZ()+.5);
                p.setOnGround(true);
                if(!w.noCollision(p)||!p.canInteractWithBlock(target,0))continue;
                for(double y:new double[]{0,.25,-.25})for(double x:new double[]{0,.32,-.32})for(double z:new double[]{0,.32,-.32}){
                    var aim=target.getCenter().add(x,y,z);
                    var eye=p.getEyePosition();
                    if(eye.distanceToSqr(aim)>4.5*4.5)continue;
                    var ray=w.clip(new ClipContext(eye,aim,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
                    if(ray.getType()==HitResult.Type.BLOCK&&ray.getBlockPos().equals(target))return ray;
                }
            }
        }
        throw new AssertionError("Unreachable "+target+" "+w.getBlockState(target));
    }
    void press(BlockPos pos)throws Exception{
        var ray=pick(pos);
        var ev=new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock(
            leader,net.minecraft.world.InteractionHand.MAIN_HAND,ray.getBlockPos(),ray);
        NeoForge.EVENT_BUS.post(ev);
        print("input "+pos+" "+w.getBlockState(pos)+" from "+leader.position()+" handled="+ev.isCanceled());
    }
    boolean done(String name)throws Exception{
        return (boolean)call(Class.forName("fw.theatre.SnowPlay"),"done",new Class[]{String.class},name);
    }
    void mechanisms()throws Exception{
        int t=tick-at;
        var snow=Class.forName("fw.theatre.SnowPlay");
        var route=field(trace.Trace.class,"live");
        var flags=(Map<String,Integer>)field(field(route,"progress"),"flags");
        var light1=new BlockPos(-350,38,-3382);
        var light2=new BlockPos(-351,32,-3345);
        var mid=new BlockPos(-373,17,-3368);
        switch(step){
            case 0->{
                if(tick>880)throw new AssertionError("restore timeout");
                if(Arrays.stream(Dungeon.values()).anyMatch(d->round(d)<2))break;
                leader=guest(11);
                load(-351,-3382);load(-351,-3345);load(-373,-3368);
                call(snow,"complete",new Class[]{String.class},"jump");
                var rooms=(Map<?,?>)field(Class.forName("fw.theatre.RoomFights"),"rooms");
                for(String id:List.of("light1","light2","masks")){
                    var room=rooms.get(id);var f=room.getClass().getDeclaredField("finished");
                    f.setAccessible(true);f.set(room,true);
                }
                check(!done("masks")&&!done("lights")&&!done("rest"),"stage inputs rearmed");
                check((int)field(snow,"run")==2,"second cue");
                next();
            }
            case 1->{
                if(t==30||t==44||t==60)press(light1);
                if(t==45)check(!done("light1"),"early click denied");
                if(t==62)check(done("light1"),"first light on beat");
                if(t==75||t==116)press(light2);
                if(t==118)check(done("lights"),"second light on different beat");
                if(t==132)press(mid.east());
                if(t==140)check((int)field(field(snow,"book"),"mask")==0,"old mask opening rejected");
                if(t==149)press(mid);
                if(t==158)press(mid.east());
                if(t==167)press(mid.west());
                if(t==170){
                    check(done("masks"),"second poster solved");
                    press(new BlockPos(-414,16,-3387));
                    check(leader.containerMenu!=leader.inventoryMenu,"theatre side cache physically opens");
                    leader.closeContainer();
                    load(3929,-170);load(4136,-194);
                    next();
                }
            }
            case 2->{
                if(t==25){
                    check(flags.get("pressure_v1")==3&&flags.get("hoist_v1")==6,"rotated initial state");
                    flags.put("handle",1);press(new BlockPos(3927,78,-169));
                }
                if(t==38)press(new BlockPos(3931,78,-169));
                if(t==50){
                    check(flags.get("pressure_v1")==8,"pressure rerouted");
                    flags.put("sluice",1);press(new BlockPos(4140,84,-193));
                }
                if(t==65||t==80)press(new BlockPos(4132,84,-193));
                if(t==95)press(new BlockPos(4140,84,-193));
                if(t==111){
                    check(flags.get("hoist_v1")==4,"counterweight balanced");
                    load(2096,-2827);load(2112,-2827);load(2234,-2822);load(2258,-2832);
                    next();
                }
            }
            case 3->{
                var steam=Class.forName("fw.ll.SteamLine");
                if(t==25){
                    w.getScoreboard().getOrCreatePlayerScore(ScoreHolder.forNameOnly("heat"),w.getScoreboard().getObjective("llglass")).set(1);
                    var line=((Map<?,?>)field(steam,"active")).get(w);
                    call(line,"send",new Class[]{ServerLevel.class,ServerPlayer.class},w,leader);
                    check(score("llglass","purge")==196,"second steam travel");
                }
                if(t==40){
                    press(new BlockPos(2096,105,-2827));
                    check(score("llglass","drain")==0,"early steam denied");
                }
                if(t==90){
                    press(new BlockPos(2096,105,-2827));
                    check(score("llglass","drain")==1,"steam receiver live");
                }
                if(t==111||t==125||t==139){
                    leader.setPos(2233.5,103,-2823.5);
                    w.getServer().getCommands().performPrefixedCommand(w.getServer().createCommandSourceStack().withEntity(leader),
                        "function aurora:set_mirror"+(t==111?"2":"1"));
                    print("lenses "+score("llglass","mirror1")+" "+score("llglass","mirror2"));
                }
                if(t==212){
                    check(score("llglass","solved")==1&&score("llglass","gateTravel")==36,"optics fully open");
                    end();
                }
            }
        }
    }
    void legacy()throws Exception{
        if(tick==12){
            leader=guest(2);second=guest(1);
            leader.setPos(1680,67,-1571);
            if(!test.contains("restart"))for(var d:Dungeon.values())check(round(d)==1,"old campaign "+d);
        }
        if(tick==90){
            inventory();
            check(count(leader,"frostlynx:lynx_stash")==(!test.contains("restart")?1:0),"legacy owed delivery exactly once");
            check(count(leader,"stitch:scissors")==0&&count(leader,"minecraft:spyglass")==0&&count(leader,"minecraft:diamond")==0&&second.getInventory().isEmpty(),"no extra first or paid trophy");
        }
        if(tick==360){
            for(var d:Dungeon.values())check(round(d)==2,"old site reopened "+d);
            check(score("llposts","cleared")==0&&score("llglass","solved")==(test.contains("restart")?1:0),"glass locks match the saved state");
            if(test.contains("restart")){
                leader.discard();second.discard();players.clear();
                step=0;at=tick;
            }else end();
        }
        if(tick>360&&test.contains("restart"))scenario();
    }
    // Repeated restoration is the subject of this extra test. The nine main
    // sessions exercise real fights and the full empty-area guard separately.
    // No players spawned here. Only the disposable QA copy can call this code.
    final Map<BlockPos,Set<Item>> stockVariants=new HashMap<>();
    void series()throws Exception{
        if(step==0){
            check(w.players().isEmpty()&&round(Dungeon.LYNX)==1,"initial server empty");
            stores(true);
            next();
            return;
        }
        int expected=step+1;
        if(tick-at>650)throw new AssertionError("restore timeout on run "+expected);
        if(tick%5!=0)return;
        for(var site:Dungeon.values()){
            if(round(site)>expected)throw new AssertionError("duplicate restore "+site);
            if(round(site)!=expected)return;
        }
        check(w.players().isEmpty()&&!done("masks")&&!done("victory")&&!done("lights"),"theatre reset "+expected);
        var doors=(Map<?,?>)field(Class.forName("fw.theatre.SnowPlay"),"gates");
        if(doors.size()!=5)throw new AssertionError("missing theatre doors");
        for(var pos:doors.values())if(!w.getBlockState((BlockPos)pos).is(Blocks.IRON_BARS))
            throw new AssertionError("open theatre door "+pos);
        var route=field(trace.Trace.class,"live");
        var flags=(Map<String,Integer>)field(field(route,"progress"),"flags");
        check(flags.get("pressure_v1")==Rotation.pressure(expected)+1&&
            flags.get("hoist_v1")==Rotation.offset(expected)+4&&!flags.containsKey("weight"),"watch reset "+expected);
        check(score("llglass","mirror1")==Rotation.lens(expected,1)&&score("llglass","mirror2")==Rotation.lens(expected,2)&&
            score("llglass","gateTravel")==0&&score("llglass","solved")==0,"optics reset "+expected);
        stores(false);
        gates();
        if(expected==61){
            check(stockVariants.size()==44&&stockVariants.values().stream().allMatch(set->set.size()==3),
                "all supply variants across 60 restores");
            end();return;
        }
        var entries=(Map<?,?>)field(field(field(Returns.class,"live"),"data"),"entries");
        for(var site:Dungeon.values()){
            var state=field(entries.get(site),"round");
            if(!(boolean)call(state,"close",new Class[]{long.class},1L))throw new AssertionError("cannot close "+site);
            // Fast-forward the empty observation after the first real one.
            var f=state.getClass().getDeclaredField("empty");f.setAccessible(true);f.setInt(state,199);
        }
        next();
    }
    public Rehearse(){
        var requested=System.getProperty("fw.test.copy","");
        if(requested.isBlank()||!test.matches("[a-zA-Z0-9-]+"))return;
        if(!java.nio.file.Path.of("").toAbsolutePath().normalize().equals(java.nio.file.Path.of(requested).toAbsolutePath().normalize()))return;
        if(!java.nio.file.Files.isRegularFile(java.nio.file.Path.of(".qa-allow")))return;
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,this::tick);
    }
    void tick(ServerTickEvent.Post e){
        if(finished||++tick<10)return;
        try{
            w=e.getServer().overworld();
            if(!e.getServer().isDedicatedServer()||!"127.0.0.1".equals(e.getServer().getLocalIp())||e.getServer().getPlayerCount()!=0)throw new IllegalStateException("Requires empty loopback copy");
            if(test.equals("series"))series();else if(test.equals("mechanisms"))mechanisms();else if(test.startsWith("legacy"))legacy();else if(test.startsWith("census"))census();else if(test.startsWith("recovery"))recovery();else scenario();
        }catch(Throwable failure){failure.printStackTrace();System.out.println("W11QA FAIL "+test);end();}
    }
}
