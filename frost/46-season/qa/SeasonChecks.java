package fw.aware;

import northatlas.*;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import static northatlas.Season.*;
import static fw.aware.SeasonProgress.*;
import static fw.aware.Chapters.*;
import com.mojang.authlib.GameProfile;
import java.io.*;
import java.util.*;
import java.nio.file.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.*;
import net.minecraft.network.protocol.*;
import net.minecraft.server.*;
import net.minecraft.server.level.*;
import net.minecraft.server.network.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.*;

/** Injected only into a disposable local lab. No production players or network connections. */
@EventBusSubscriber(modid="frosteye")
public final class SeasonChecks {
    static MinecraftServer server;
    static ServerLevel level;
    static int tick,pass,fail,warm,waited;
    // Loading a chunk synchronously doesn't mean its entities or block entities have started ticking.
    // Wait for the same simulation boundary a connected player has before measuring any scenario.
    static boolean readyArea(){
        if(++waited>900)throw new IllegalStateException("Lab chunks never began ticking");
        if(waited==1){
            level=server.overworld();
            for(int x=10;x<=13;x++)for(int z=9;z<=12;z++)level.setChunkForced(x,z,true);
        }
        for(int x=10;x<=13;x++)for(int z=9;z<=12;z++){
            var chunk=level.getChunkSource().getChunkNow(x,z);
            if(chunk==null||!chunk.getFullStatus().isOrAfter(net.minecraft.server.level.FullChunkStatus.ENTITY_TICKING)
                    ||!level.isPositionEntityTicking(new BlockPos(x*16+8,124,z*16+8))){
                warm=0;return false;
            }
        }
        if(++warm<10)return false;
        note("Ready after "+waited+" ticks at "+level.getGameTime());
        return true;
    }
    static String task=System.getProperty("fw.case","points");
    static boolean done;
    static StringBuilder report=new StringBuilder();
    static final List<ServerPlayer> actors=new ArrayList<>();
    static final Map<Integer,Integer> cues=new TreeMap<>();
    static final String run=System.getProperty("fw.summary","");
    static final Path copy=Path.of(System.getProperty("fw.readback"));
    static final boolean restoring=Boolean.getBoolean("fw.restore");
    static final List<String> messages=new ArrayList<>();
    static void watch(Packet<?> packet){
        if(packet instanceof net.minecraft.network.protocol.game.ClientboundSystemChatPacket msg
            &&msg.content().getString().contains("✦"))messages.add(msg.content().getString());
    }
    static void notices()throws Exception{
        var a=fresh(79);messages.clear();
        Season.notifyChanges(a);Season.notifyChanges(a);
        test(messages.size()==1&&messages.getLast().contains("Сезонный путь"),"intro once",messages.toString());
        SeasonFixture.discover(a,1);Season.notifyChanges(a);Season.notifyChanges(a);
        test(messages.size()==2&&messages.getLast().contains("Знакомства"),"personal source once",messages.toString());
        Season.data(a).putInt("first",7);Season.notifyChanges(a);Season.notifyChanges(a);
        test(messages.size()==3&&messages.getLast().contains("+12")&&messages.getLast().contains("Свободно 16"),"instant +12",messages.toString());
        var legacy=fresh(89);SeasonFixture.fund(legacy,80);var n=Season.data(legacy);
        n.putInt("lastAward",80);n.putInt("lastLimit",12);Season.notifyChanges(legacy);Season.notifyChanges(legacy);
        test(messages.size()==4&&messages.getLast().contains("Свободно 80")&&!messages.getLast().contains("+")
            &&!n.contains("lastLimit")&&SeasonFixture.reload(legacy),"old wallet no new credit",messages.toString());
    }
    static void test(boolean v,String name,Object actual){
        if(v)pass++;else fail++;
        report.append(v?"OK ":"FAIL ").append(name).append(" = ").append(actual).append('\n');
    }
    static void note(String text){report.append(text).append('\n');}
    static void finish()throws Exception{
        done=true;note("Cues "+cues);note("TOTAL pass="+pass+" fail="+fail);
        Files.writeString(Path.of(run),report);
    }
    static ServerPlayer actor(int number,double x,double z)throws Exception {
        var profile=new GameProfile(UUID.nameUUIDFromBytes(("R12."+server.getWorldData().getLevelName()+"/"+number).getBytes()),"Atlas"+number);
        var cookie=CommonListenerCookie.createInitial(profile,false);
        var p=new ServerPlayer(server,level,profile,cookie.clientInformation());
        p.connection=new ServerGamePacketListenerImpl(server,new Connection(PacketFlow.SERVERBOUND),p,cookie) {
            public void send(Packet<?> packet,PacketSendListener callback){watch(packet);}
            public void send(Packet<?> packet){watch(packet);}
        };
        p.moveTo(x,124,z,0,0);level.addNewPlayer(p);p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        p.setOnGround(true);p.getFoodData().setFoodLevel(13);actors.add(p);p.getInventory().clearContent();
        p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(160);p.setHealth(160);
        return p;
    }
    static void tile(double x,int y,double z,Block block){
        level.setBlock(BlockPos.containing(x,y,z),block.defaultBlockState(),2|16);
    }
    static void setup()throws Exception{
        level=server.overworld();level.getGameRules().getRule(GameRules.RULE_RANDOMTICKING).set(0,server);level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,server);
        level.getGameRules().getRule(GameRules.RULE_NATURAL_REGENERATION).set(false,server);
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,server);level.setDayTime(17000);
        level.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false,server);level.setWeatherParameters(6000,0,false,false);

        for(int x=166;x<=216;x++)for(int z=159;z<=196;z++)tile(x,123,z,Blocks.SNOW_BLOCK);

        suite();finish();
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void tick(ServerTickEvent.Post e){
        if(!"season".equals(System.getProperty("fw.armory"))||done||!e.getServer().isDedicatedServer())return;
        try{
            server=e.getServer();
            if(tick==0&&!readyArea())return;
            if(++tick==16)setup();
        }catch(Throwable bad){
            StringWriter sw=new StringWriter();bad.printStackTrace(new PrintWriter(sw));test(false,"exception",sw);
            bad.printStackTrace();
            try{finish();}catch(Exception io){throw new RuntimeException(io);}
        }
    }
    static boolean learn(ServerPlayer p,int i){
        if(i<9)return SurvivalSkills.learn(p,i,Codex.rank(p,i));
        if(i<=27)return Melee.learn(p,i);
        if(i<=39)return FirearmSkills.learn(p,i,Codex.rank(p,i));
        if(i<=75)return Codex.learn(p,i);
        if(i<=90)return Stealth.learn(p,i,Stealth.paid(p,i));
        if(i<=105)return Alchemy.learn(p,i-90);
        if(i<=116)return Codex.defend(p,i,Codex.rank(p,i));
        if(i>=159&&i<=170)return Archery.learn(p,i,Codex.rank(p,i));
        return false;
    }

    static ServerPlayer fresh(int id)throws Exception{
        var p=actor(id,176.5+id%10,174.5+id%5);
        if(!SeasonProgress.active(p))throw new AssertionError("not in survival");
        SeasonProgress.prepare(p);return p;
    }
    static void seen(ServerPlayer p,boolean yes){
        for(var b:books)if(b.id()==143)Alchemy.state(p).putBoolean("tome",yes);
        else Codex.data(p).putBoolean("read."+Codex.bookKey(b.id()),yes);
    }
    static void acquire(ServerPlayer p,int id,int count){
        var r=SeasonRates.get(id);
        if(r==null||count>r.prices().length)throw new AssertionError("cost model "+id);
        while(rankOf(p,id)<count){
            int now=rankOf(p,id);
            if(r.req().length>0){
                int[][] g=r.req()[0];
                for(int[][] alt:r.req())if(testEdges(p,alt)){g=alt;break;}
                for(var entry:g)acquire(p,entry[0],entry[1]);
            }
            if(now>0)for(var entry:r.extra())acquire(p,entry[0],entry[1]);
            int before=AtlasPoints.balance(p);
            boolean ok=r.group()>=140?purchase(p,id,now):learn(p,id);
            if(!ok||rankOf(p,id)!=now+1)throw new AssertionError("buy id="+id+" rank="+now+" free="+before+" gate="+r.gate()+" inv="+Codex.invested(p,Codex.read(p)));
            test(before-AtlasPoints.balance(p)==r.prices()[now],"debit id="+id+" step="+now,before-AtlasPoints.balance(p));
            purchased.add(id*10+now);
        }
    }
    static boolean testEdges(ServerPlayer p,int[][] alt){for(var q:alt)if(rankOf(p,q[0])<q[1])return false;return true;}
    static Set<Integer> purchased=new HashSet<>();
    static void learnGroup(ServerPlayer p,int group,int school){
        for(int i=0;i<SeasonRates.SIZE;i++){
            var r=SeasonRates.get(i);
            if(r!=null&&r.group()==group&&(school<0||school==r.school()))acquire(p,i,r.prices().length);
        }
    }
    static void fill(ServerPlayer p,int goal){
        for(int id:new int[]{0,1,76,77,78,79,91,9,10,106,107,40,58,70,64,28,29,159,46,52,2,3,4,5,6,7,8}){
            int paid=Codex.invested(p,Codex.read(p));
            if(paid>=goal)break;
            if(SeasonRates.get(id).req().length==0)for(int j=0;j<SeasonRates.get(id).prices().length&&Codex.invested(p,Codex.read(p))<goal;j++)acquire(p,id,j+1);
        }
    }
    static ServerPlayer funded(int id)throws Exception{
        var p=fresh(id);SeasonFixture.fund(p,80);return p;
    }
    static void study()throws Exception{
        int ii=20;
        for(int key:SeasonPlan.BRANCHES){
            for(int school=0;school<(key==3?6:1);school++){
                var p=funded(ii++);int choice=key==3?300+school:key;
                learnGroup(p,key,key==3?school:-1);
                int[] a=ranks(p);int spent=SeasonPlan.price(a);
                test(spent==80-AtlasPoints.balance(p)&&SeasonPlan.ordinary(a)==spent,"paid branch "+choice,spent);
                var reset=SeasonPlan.plan(a,choice,null);
                test(reset!=null&&reset.refund()==SeasonPlan.invested(a,choice),"branch preview "+choice,reset.refund());
                test(SeasonFixture.reload(p),"archive branch "+choice,spent);
            }
        }
        for(var b:books){
            var p=funded(ii++);
            for(var e:b.nodes()[0].req()[0])acquire(p,e[0],e[1]);
            fill(p,b.gate());
            test(!purchase(p,b.id(),0),"reader lock "+b.id(),AtlasPoints.balance(p));
            seen(p,true);
            int before=AtlasPoints.balance(p);
            learnGroup(p,b.id(),-1);
            int[] a=ranks(p);
            int cost=SeasonPlan.invested(a,b.id());
            test(cost==b.price()&&before-AtlasPoints.balance(p)>=cost&&80-AtlasPoints.balance(p)==SeasonPlan.price(a),"book price "+b.id(),cost);
            test(SeasonPlan.count(a,false)==1&&Codex.invested(p,Codex.read(p))==80-AtlasPoints.balance(p)-cost,"excludes tree from gate "+b.id(),cost);
            var reset=SeasonPlan.plan(a,b.id(),null);
            test(reset.refund()==b.price()&&reset.dependent()==0,"book refund "+b.id(),reset.refund());
            test(SeasonFixture.reload(p),"archive book "+b.id(),cost);
        }
        int[] totals={38,72,48,161,48,50,48,42,26,31,26,27,27,24};
        for(int i=0;i<totals.length;i++){
            int group=i<8?SeasonPlan.BRANCHES[i]:300+i-8;
            test(SeasonPlan.total(group)==totals[i],"tree price "+group,SeasonPlan.total(group));
        }
        int expected=0;
        for(int i=0;i<SeasonRates.SIZE;i++){var r=SeasonRates.get(i);if(r!=null)expected+=r.prices().length;}
        test(purchased.size()==expected,"all ranks reached",purchased.size()+"/"+expected);
    }
    static void economy()throws Exception{
        var p=fresh(1);var n=Season.data(p);
        test(AtlasPoints.balance(p)==3,"start",AtlasPoints.balance(p));
        SeasonFixture.discover(p,63);
        test(AtlasPoints.balance(p)==9,"six NPC",AtlasPoints.balance(p));
        for(int i=0;i<10;i++)test(SeasonFixture.record(p,i)&&!SeasonFixture.record(p,i),"quest once "+i,Season.quest(i));
        for(int i=10;i<14;i++){SeasonFixture.npcQuest(p,i);test(!SeasonFixture.record(p,i),"side quest "+i,Season.quest(i));}
        int[] a=snapshot(p);
        test(a[EARNED]==29&&a[FREE]==29&&a[14]==12&&a[15]==8,"npc+story+errands",Arrays.toString(a));
        acquire(p,1,3);
        test(AtlasPoints.balance(p)==25&&snapshot(p)[SPENT]==4,"spent only once",snapshot(p)[FREE]);
        for(int i=0;i<40;i++)groundwork.QuestBridge.luckyOpened.accept(p);
        test(snapshot(p)[22]==3&&n.getInt("lucky")==25,"25 lucky",n.getInt("lucky"));
        for(int i=0;i<8;i++){
            var site=Season.SITES[i];level.getChunk(site.x()>>4,site.z()>>4);int height=level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,site.x(),site.z());
            int actual=task.equals("campaign")?height:site.y();
            if(task.equals("campaign"))test(Math.abs(height-site.y())<=6,"landmark "+site.name(),site.x()+" "+height+" "+site.z());
            p.moveTo(site.x()+.5,actual,site.z()+.5,0,0);p.setOnGround(true);visit(p,n);visit(p,n);
        }
        p.moveTo(176.5,124,170.5,0,0);
        test(snapshot(p)[16]==8,"sites",n.getInt("sites"));
        var guest=fresh(86);var guestLedger=Season.data(guest);
        int[] sampleDistances={623,2096,1808,1923,930,1984,1742,1530};
        int[] compass={4,0,7,6,5,4,3,2};
        for(int i=0;i<8;i++){
            var site=Season.SITES[i];double cx=site.x()+.5,cz=site.z()+.5;
            test(site.octant(1680.5,-1570.5)==compass[i]&&site.distance(1680.5,-1570.5)==sampleDistances[i],
                 "field atlas direction and campaign distance "+i,site.name());
            test(site.near(cx+26,cz)&&site.near(cx-26,cz)&&site.near(cx,cz+26)&&site.near(cx,cz-26)
                &&!site.near(cx+26.001,cz)&&!site.near(cx,cz-26.001),"radius "+i,site.name());
            SurveyRoute.openHeld(guest,i);
            var height=task.equals("campaign")?level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,site.x(),site.z()):site.y();
            guest.moveTo(cx+26.1,height,cz,0,0);guest.setOnGround(true);visit(guest,guestLedger);
            guest.moveTo(cx,site.y()-17,cz,0,0);guest.setOnGround(true);visit(guest,guestLedger);
            guest.moveTo(cx,height,cz,0,0);guest.setOnGround(false);visit(guest,guestLedger);
            if(task.equals("campaign")){guest.moveTo(cx,height-4,cz,0,0);guest.setOnGround(true);visit(guest,guestLedger);}
            test(snapshot(guest)[16]==i,"menu, distance, height and flight cannot grant "+i,snapshot(guest)[16]);
            guest.moveTo(cx,height,cz,0,0);guest.setOnGround(true);visit(guest,guestLedger);visit(guest,guestLedger);
            test(snapshot(guest)[16]==i+1&&snapshot(guest)[EARNED]==4+i&&snapshot(p)[16]==8,
                "two players, first personal visit only "+i,snapshot(guest)[16]);
        }
        guest.moveTo(179.5,124,170.5,0,0);
        test(SeasonFixture.reload(guest)&&snapshot(guest)[SITES_MASK]==255,"site mask persists",true);
        var h=new CompoundTag();p.getPersistentData().put("frosthonors:personal",h);
        for(int i=0;i<30;i++){
            var q=fw.honors.Goal.ALL[i];h.putInt(q.saveKey(false),q.max);syncHistory(p);
            int want=0;for(int g:HONORS)if(i+1>=g)want++;
            test(snapshot(p)[19]==want,"honor "+(i+1),snapshot(p)[19]);
        }
        for(int i=0;i<110;i++)addKill(p,n,"minecraft:score"+i,i<27);
        test(snapshot(p)[20]==5,"battles capped",snapshot(p)[20]);
        for(int i=0;i<4;i++)test(spread(n,p.blockPosition(),100),"single-camp allowance "+i,i);
        test(!spread(n,p.blockPosition(),101)&&spread(n,p.blockPosition().east(16),101)&&spread(n,p.blockPosition(),1901),"farm window",true);
        for(int i=0;i<8;i++)SeasonProgress.brew(p,i,-1);
        for(var food:List.of(Items.BREAD,Items.BAKED_POTATO,Items.COOKED_COD,Items.COOKED_CHICKEN,Items.PUMPKIN_PIE))
            food(p,new ItemStack(food));
        for(var item:List.of(Items.IRON_HELMET,Items.IRON_CHESTPLATE,Items.IRON_LEGGINGS,Items.IRON_BOOTS))
            SeasonProgress.craft(new PlayerEvent.ItemCraftedEvent(p,new ItemStack(item),new SimpleContainer(9)));
        test(snapshot(p)[21]==3,"crafted distinct products",snapshot(p)[CRAFT]);
        bit(p,n,"craft",20);bit(p,n,"hidden",3);bit(p,n,"first",15);bit(p,n,"second",15);syncHistory(p);
        test(n.getBoolean("great")&&SeasonScroll.item(p,true)>=0,"first great scroll",SeasonScroll.item(p,true));
        p.getInventory().clearContent();syncHistory(p);
        test(SeasonScroll.item(p,true)<0,"only one free scroll",true);
        test(snapshot(p)[EARNED]==80,"all categories",Arrays.toString(snapshot(p)));
        int[] info=snapshot(p);
        test(info[FREE]==76&&info[SPENT]==4&&TOTAL==80,"80 immediately",Arrays.toString(info));
        for(int d:new int[]{-1,0,1,2,3,4,5,6,7,8,9,10,99})
            test(SeasonFixture.r12(p,d,76),"R12 day "+d+" ignored",info[FREE]);
        var late=fresh(2);SeasonFixture.fund(late,80);
        test(AtlasPoints.balance(late)==80,"late entrant",AtlasPoints.balance(late));
        test(SeasonFixture.reload(p),"full wallet persistence",info[FREE]);
    }

    static void guards()throws Exception{
        var p=funded(4);seen(p,true);acquire(p,92,1);acquire(p,100,1);
        test(!Transmute.learnRank(p),"global gate under 8",Codex.invested(p,Codex.read(p)));
        fill(p,8);test(Transmute.learnRank(p),"global gate at 8",Codex.invested(p,Codex.read(p)));
        acquire(p,8,1);acquire(p,6,1);acquire(p,147,1);
        acquire(p,106,1);acquire(p,107,1);acquire(p,114,1);fill(p,20);
        test(!Codex.defend(p,144,0)&&!purchase(p,144,0),"two specializations max",SeasonPlan.count(ranks(p),false));
        var mage=funded(5);seen(mage,true);
        for(int i:new int[]{156,157})for(int[] edge:node(i).req()[0])acquire(mage,edge[0],edge[1]);
        fill(mage,30);acquire(mage,156,1);
        test(!Codex.learn(mage,157)&&!purchase(mage,157,0),"one legendary max",SeasonPlan.count(ranks(mage),true));
        var old=fresh(6);SeasonFixture.old(old);SeasonProgress.prepare(old);int[] x=snapshot(old);
        test(x[EARNED]==9&&x[SPENT]==7&&x[FREE]==2,"migration repriced, QA receipts ignored",Arrays.toString(x));
        SeasonProgress.prepare(old);test(SeasonFixture.reload(old)&&Arrays.equals(x,snapshot(old)),"migration idempotent",true);
    }
    static void scrolls()throws Exception{
        var p=funded(7);seen(p,true);acquire(p,41,1);acquire(p,9,2);acquire(p,85,1);acquire(p,78,2);acquire(p,83,1);fill(p,22);learnGroup(p,151,-1);
        test(Loadout.edit(p,41,-1,0)&&Loadout.edit(p,85,-1,1),"bind two",Arrays.toString(Loadout.read(p)));
        var inv=p.getInventory();var menu=new LabMenu(21,inv,null);p.containerMenu=menu;
        var before=snapshot(p);int paid=before[SPENT];
        new Loadout.Request(21,4,-12,0).handle(p);
        var c=menu.confirm;
        test(c!=null&&c.plan().dependent()>0&&c.plan().bindings()==1,"preview cascade",c.plan().refund());
        new Loadout.Request(21,4,-13,c.token()).handle(p);
        test(snapshot(p)[SPENT]==paid&&menu.confirm!=null,"no scroll",paid);
        inv.add(new ItemStack(SeasonScroll.SMALL.get()));inv.add(new ItemStack(SeasonScroll.GREAT.get()));
        new Loadout.Request(20,4,-13,c.token()).handle(p);
        new Loadout.Request(21,4,-13,c.token()-1).handle(p);
        new Loadout.Request(21,999,-13,c.token()).handle(p);
        test(snapshot(p)[SPENT]==paid&&SeasonScroll.item(p,false)>=0,"bad signature, scope or menu",paid);
        SeasonScroll.combat(p);new Loadout.Request(21,4,-13,c.token()).handle(p);
        test(snapshot(p)[SPENT]==paid&&SeasonScroll.item(p,false)>=0,"recent damage",paid);
        Season.data(p).remove("recentFight");new Loadout.Request(21,4,-13,c.token()).handle(p);
        var after=snapshot(p);int due=paid-c.plan().refund();
        test(after[SPENT]==due&&after[FREE]==80-due&&SeasonScroll.item(p,false)<0,"exact branch refund",Arrays.toString(after));
        test(Loadout.get(p,0)==41&&Loadout.get(p,1)<0&&rankOf(p,151)==0&&Codex.known(p,151),"book kept / affected slot only",Arrays.toString(Loadout.read(p)));
        new Loadout.Request(21,4,-13,c.token()).handle(p);
        new Loadout.Request(21,999,-12,0).handle(p);var now=SeasonScroll.snapshot(p,menu);
        new Loadout.Request(21,999,-13,now[NONCE]).handle(p);
        test(now[COOL]>43195&&now[COOL]<=43200&&snapshot(p)[SPENT]==due&&SeasonScroll.item(p,true)>=0,"shared 12h cooldown & replay",now[COOL]);
        Season.data(p).remove("resetReady");new Loadout.Request(21,999,-13,now[NONCE]).handle(p);
        test(snapshot(p)[SPENT]==0&&AtlasPoints.balance(p)==80&&SeasonPlan.price(ranks(p))==0&&SeasonScroll.item(p,true)<0,"great reset",Arrays.toString(snapshot(p)));
        test(Arrays.stream(books).allMatch(b->Codex.known(p,b.id())),"all 21 books retained",true);
        test(SeasonFixture.reload(p),"reset saved",true);
        p.containerMenu=p.inventoryMenu;
        var nbt=p.saveWithoutId(new CompoundTag());NbtIo.writeCompressed(nbt,copy);
    }
    static void production()throws Exception{
        var p=fresh(71);var d=Season.data(p);
        var pos=p.blockPosition().east(3);
        level.setBlockAndUpdate(pos,Blocks.BREWING_STAND.defaultBlockState());
        var be=(net.minecraft.world.level.block.entity.BrewingStandBlockEntity)level.getBlockEntity(pos);
        var menu=(net.minecraft.world.inventory.BrewingStandMenu)be.createMenu(50,p.getInventory(),p);
        p.containerMenu=menu;
        var ready=new ItemStack(Items.POTION);ready.set(net.minecraft.core.component.DataComponents.POTION_CONTENTS,
            new net.minecraft.world.item.alchemy.PotionContents(net.minecraft.world.item.alchemy.Potions.HEALING));
        var water=new ItemStack(Items.POTION);water.set(net.minecraft.core.component.DataComponents.POTION_CONTENTS,
            new net.minecraft.world.item.alchemy.PotionContents(net.minecraft.world.item.alchemy.Potions.AWKWARD));
        be.setItem(0,ready);
        menu.clicked(0,0,net.minecraft.world.inventory.ClickType.PICKUP,p);
        test(d.getCompound("potions").isEmpty()&&menu.getCarried().is(Items.POTION),"no credit for stored potion",true);
        menu.setCarried(water);menu.clicked(0,0,net.minecraft.world.inventory.ClickType.PICKUP,p);
        be.setItem(1,ready.copy());
        be.setItem(4,new ItemStack(Items.BLAZE_POWDER));
        menu.setCarried(new ItemStack(Items.SUGAR));menu.clicked(3,0,net.minecraft.world.inventory.ClickType.PICKUP,p);
        test(be.getPersistentData().contains("frosteye:season_brew"),"stand input signed",be.getPersistentData());
        p.containerMenu=p.inventoryMenu;
        for(int i=0;i<405;i++)net.minecraft.world.level.block.entity.BrewingStandBlockEntity.serverTick(level,pos,level.getBlockState(pos),be);
        var pot=d.getCompound("potions");
        test(pot.size()==1&&pot.contains("minecraft:swiftness"),"vanilla brew while menu closed",pot+" "+be.getItem(0));
        test(!be.getPersistentData().contains("frosteye:season_brew"),"brew marker cleared",true);
        var kiln=p.blockPosition().south(2);
        level.setBlockAndUpdate(kiln,Blocks.DEEPSLATE_DIAMOND_ORE.defaultBlockState());
        var pick=new ItemStack(Items.IRON_PICKAXE);
        p.setItemInHand(InteractionHand.MAIN_HAND,pick);
        var ore=level.getBlockState(kiln);
        Block.dropResources(ore,level,kiln,null,p,pick);
        test((snapshot(p)[CRAFT]&4)!=0,"actual diamond drop",d.getInt("craft"));
        var machine=pos.east();var create=net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse("create:shaft"));
        var snap=net.neoforged.neoforge.common.util.BlockSnapshot.create(level.dimension(),level,machine);
        level.setBlockAndUpdate(machine,create.defaultBlockState());
        var place=new net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent(snap,Blocks.SNOW_BLOCK.defaultBlockState(),p);
        SeasonProgress.place(place);kinetics(p,d);
        test(!d.contains("placed"),"bought shaft alone cannot count",d.getCompound("placed"));
        SeasonProgress.craft(new PlayerEvent.ItemCraftedEvent(p,new ItemStack(create),new SimpleContainer(9)));
        SeasonProgress.place(place);kinetics(p,d);
        test((snapshot(p)[CRAFT]&16)==0&&!d.getCompound("placed").isEmpty(),"static shaft",d.getCompound("placed"));
        var shaft=(com.simibubi.create.content.kinetics.base.KineticBlockEntity)level.getBlockEntity(machine);
        shaft.setSpeed(32);kinetics(p,d);
        test((snapshot(p)[CRAFT]&16)!=0,"rotating placed shaft",shaft.getSpeed());
        var mob=new Zombie(level);mob.moveTo(p.getX()+1,124,p.getZ(),0,0);level.addFreshEntity(mob);
        mob.setTarget(p);test(SeasonScroll.danger(p)>0,"aggro before first hit",SeasonScroll.danger(p));
        mob.setTarget(null);
        mob.getPersistentData().putBoolean(INVALID,true);
        test(!battle(p,mob)&&snapshot(p)[KILLS]==0,"spawner excluded",0);
        mob.getPersistentData().remove(INVALID);mob.addTag("fw_summon");
        test(!battle(p,mob)&&snapshot(p)[KILLS]==0,"summon excluded",0);
        mob.removeTag("fw_summon");
        mob.hurt(p.damageSources().playerAttack(p),1000);
        test(snapshot(p)[KILLS]==1,"actual kill",snapshot(p)[KILLS]);
        test(SeasonScroll.danger(p)>0,"15 second lock",SeasonScroll.danger(p));
        var historic=fresh(78);SeasonFixture.legacyAliases(historic);SeasonProgress.prepare(historic);
        test(snapshot(historic)[SPENT]==5&&SeasonPlan.price(ranks(historic))==5,"legacy fall and cold charged once",snapshot(historic)[SPENT]);
        historic.getInventory().add(new ItemStack(SeasonScroll.GREAT.get()));
        var historicMenu=new LabMenu(51,historic.getInventory(),null);historic.containerMenu=historicMenu;
        SeasonScroll.request(historic,historicMenu,999,false,0);
        var record=SeasonScroll.snapshot(historic,historicMenu);
        SeasonScroll.request(historic,historicMenu,999,true,record[NONCE]);
        test(snapshot(historic)[SPENT]==0&&SeasonFixture.scoutOnly(historic)&&snapshot(historic)[FREE]==record[FREE]+5,
            "legacy refund and independent map trait",Arrays.toString(snapshot(historic)));
        historic.containerMenu=historic.inventoryMenu;
        var partner=fresh(72);
        bit(partner,Season.data(partner),"first",15);
        for(int j=0;j<36;j++)partner.getInventory().setItem(j,new ItemStack(Items.STONE,64));
        syncHistory(partner);
        test(snapshot(partner)[PENDING]==1&&SeasonScroll.item(partner,true)<0,"full inventory queues scroll",true);
        partner.getInventory().setItem(22,ItemStack.EMPTY);syncHistory(partner);
        test(snapshot(partner)[PENDING]==0&&SeasonScroll.item(partner,true)==22,"free slot releases single scroll",true);
        var user=funded(73);acquire(user,97,1);
        var inv=user.getInventory();inv.add(new ItemStack(SeasonScroll.SMALL.get()));
        var bag=Alchemy.state(user);bag.put("bag0",new ItemStack(Items.POTION).save(user.registryAccess()));
        var opened=new LabMenu(53,inv,null);user.containerMenu=opened;
        SeasonScroll.request(user,opened,6,false,0);
        int[] a=SeasonScroll.snapshot(user,opened);
        test(a[ALLOWED]==5&&a[NONCE]!=0,"reject non-empty alchemy bag",a[ALLOWED]);
        SeasonScroll.request(user,opened,6,true,a[NONCE]);
        test(SeasonScroll.item(user,false)>=0&&bag.contains("bag0"),"blocked action kept item and contents",true);
        bag.remove("bag0");
        var old=opened.confirm;
        opened.confirm=new SeasonScroll.Confirmation(old.token(),level.getGameTime()-1,old.plan(),old.slots());
        SeasonScroll.request(user,opened,6,true,a[NONCE]);
        test(opened.confirm==null&&SeasonScroll.item(user,false)>=0,"expired confirmation",true);
        user.containerMenu=user.inventoryMenu;
        if(task.equals("campaign")){
            var under=new BlockPos(32,135,752);
            level.getChunkAt(under);
            test(white(level,under)&&!white(level,under.above(18)),"White Forest column clipping",level.getBlockState(new BlockPos(32,-64,752)));
        }
    }
    static void market()throws Exception{
        var player=fresh(74);
        var shops=Class.forName("fw.market.Shops");
        var vendors=Class.forName("fw.market.ShopRole");
        var catalog=Class.forName("fw.market.ShopCatalog");
        var offer=Class.forName("fw.market.ShopCatalog$Offer");
        var query=shops.getDeclaredField("catalog");query.setAccessible(true);
        var merchant=vendors.getDeclaredField("CROW");merchant.setAccessible(true);
        var list=catalog.getDeclaredMethod("active",vendors,long.class);list.setAccessible(true);
        var id=offer.getDeclaredMethod("id");id.setAccessible(true);
        var exchange=shops.getDeclaredMethod("exchange",fw.market.Bag.class,offer);exchange.setAccessible(true);
        for(int shift=0;shift<4;shift++){
            var items=(java.util.List<?>)list.invoke(query.get(null),merchant.get(null),(long)shift);
            int found=0;
            for(var item:items){
                String k=(String)id.invoke(item);
                if(!k.endsWith("_oblivion"))continue;
                found++;
                boolean all=k.endsWith("greater_oblivion");
                var wanted=all?SeasonScroll.GREAT.get():SeasonScroll.SMALL.get();
                var poor=fw.market.Bag.of(player);
                test(exchange.invoke(null,poor,item)!=null&&poor.balance()==0&&poor.count(new ItemStack(wanted))==0,"reject empty purse "+k,shift);
                var bag=fw.market.Bag.of(player);
                bag.credit(50);
                test(exchange.invoke(null,bag,item)==null&&bag.balance()==(all?26:42)&&bag.count(new ItemStack(wanted))==1,"merchant price "+k+" shift "+shift,bag.balance());
            }
            test(found==2,"two scrolls in the shop",found);
        }
    }
    static void dungeonAwards()throws Exception{
        var a=fresh(75);var guest=fresh(76);
        for(int i=1;i<=27;i++){
            groundwork.QuestBridge.luckyOpened.accept(a);
            if(i==2||i==3||i==9||i==10||i==24||i==25||i==27)
                test(snapshot(a)[22]==(i<3?0:i<10?1:i<25?2:3),"lucky #"+i,snapshot(a)[22]);
        }
        for(int k=0;k<3;k++){
            for(int i=1;i<=3;i++){
                fw.trials.SeasonDungeons.record(a,k,i);
                SeasonProgress.syncHistory(a);
                var state=snapshot(a);
                test(state[17]==4*(k+1)&&state[18]==k+(i>=2?1:0),"personal clear "+k+"/"+i,state[17]+" + "+state[18]);
                test(snapshot(guest)[17]==0&&snapshot(guest)[18]==0,"no proximity award "+k+"/"+i,true);
            }
        }
        // Exercise the Long Night boss hook at the actual entry point, not just milestone bits.
        if(task.equals("campaign")){
            var chronicle=Class.forName("fw.snowroot.Chronicle");
            var award=chronicle.getDeclaredMethod("award",ServerPlayer.class,String.class);award.setAccessible(true);
            a.moveTo(32.5,135,752.5,0,0);
            award.invoke(null,a,"memory");syncHistory(a);
            test((snapshot(a)[HIDDEN]&1)!=0,"White Forest personal memory",snapshot(a)[HIDDEN]);
            long time=level.getGameTime();
            for(int i=0;i<3;i++){
                ((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(time+i+1);
                award.invoke(null,a,"mistress");award.invoke(null,a,"mistress");
                syncHistory(a);
                var state=snapshot(a);
                test(state[17]==16&&state[18]==(i>0?4:3),"White Forest personal clear "+(i+1),state[17]+" + "+state[18]);
            }
            var board=a.getScoreboard();var drain=board.getObjective("llglass");
            if(drain==null)throw new AssertionError("Missing world objective llglass");
            a.moveTo(2095.5,104,-2826.5,0,0);
            var score=board.getOrCreatePlayerScore(net.minecraft.world.scores.ScoreHolder.forNameOnly("drain"),drain);
            score.set(0);visit(a,Season.data(a));test(snapshot(a)[HIDDEN]==1,"steam before valve",true);
            score.set(1);visit(a,Season.data(a));visit(a,Season.data(a));test(snapshot(a)[HIDDEN]==3&&snapshot(a)[23]==2,"steam after valve",true);
        }
    }
    static void guardsInDungeons()throws Exception{
        if(!task.equals("campaign"))return;
        var p=fresh(83);var c=new String[]{"frostlynxlab","frosttheatre","fwnocturne","rimewild"};
        BlockPos[] centers={new BlockPos(3960,68,-160),new BlockPos(-429,68,-3308),new BlockPos(2095,104,-2826),new BlockPos(32,135,752)};
        int total=0;
        for(int i=0;i<4;i++){
            int accepted=0,all=0;var pos=centers[i];
            if(i==1&&!fw.trials.SeasonWins.inside(level,pos)){
                outer:for(int y=1;y<54;y+=2)for(int z=-40;z<=40;z+=2)for(int x=-40;x<=40;x+=2){
                    var next=centers[i].offset(x,y,z);
                    if(fw.trials.SeasonWins.inside(level,next)){pos=next;break outer;}
                }
            }
            level.getChunkAt(pos);
            boolean inside=i==3?white(level,pos):fw.trials.SeasonWins.inside(level,pos);
            test(inside,"site active "+c[i],pos.toString());
            p.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);
            for(var key:net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.keySet()){
                if(!key.getNamespace().equals(c[i]))continue;
                var t=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(key);
                if(!(t.create(level) instanceof Mob mob))continue;
                if(Melee.dungeonBoss(mob))continue;
                mob.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);
                boolean result=battle(p,mob);all++;if(result)accepted++;
                note("guard "+key+" "+mob.getClass().getName()+" "+t.getCategory()+" NoAI="+mob.isNoAi()+" ambient="+DefenseTargets.ambient(mob)+" -> "+result);
                boolean enemy=switch(i){
                    case 1->key.getPath().endsWith("_trial");
                    case 3->!key.getPath().equals("snowhare");
                    default->true;
                };
                test(result==enemy,"credit "+key,result);
                var stray=(Mob)t.create(level);
                p.moveTo(176.5,124,170.5,0,0);stray.moveTo(176.5,124,170.5,0,0);
                test(!battle(p,stray),"off site "+key,true);
                p.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);
                test(!battle(p,mob),"duplicate blocked "+key,true);
            }
            test(accepted>0,"dungeon credit "+c[i],accepted+"/"+all);
            total+=accepted;
            var surface=new Zombie(level);surface.moveTo(p.getX()+1,p.getY(),p.getZ(),0,0);
            battle(p,surface);test(snapshot(p)[DEEP]==total,"vanilla does not increase dungeon counter "+i,total);
        }
        test(total==22&&snapshot(p)[DEEP]==total,"dungeon count",snapshot(p)[DEEP]);
        for(int k=0;k<3;k++){
            var nativeActor=(Mob)net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(net.minecraft.resources.ResourceLocation.parse("rimewild:spinner")).create(level);
            nativeActor.moveTo(p.getX(),p.getY(),p.getZ(),0,0);
            int before=snapshot(p)[DEEP];
            kill(new net.neoforged.neoforge.event.entity.living.LivingDeathEvent(nativeActor,p.damageSources().playerAttack(p)));
            test(snapshot(p)[DEEP]==before+1&&((snapshot(p)[BATTLE]&16)!=0)==(k==2),"dungeon threshold "+k,snapshot(p)[DEEP]);
        }
    }
    static void roles()throws Exception{
        int[] budgets={50,56,60,64,67,71,72,80};
        String[] names={"Nomad","Unyielding","Alchemist","Northern archer","Sniper","Pyromancer","Necromancer","Melee plus Berserker"};
        for(int i=0;i<budgets.length;i++){
            int max=budgets[i];
            var p=fresh(100+i);SeasonFixture.fund(p,max);seen(p,true);
            switch(i){
                case 0->{learnGroup(p,0,-1);learnGroup(p,147,-1);}
                case 1->{learnGroup(p,7,-1);learnGroup(p,144,-1);}
                case 2->{learnGroup(p,6,-1);learnGroup(p,143,-1);}
                case 3->{learnGroup(p,11,-1);learnGroup(p,171,-1);}
                case 4->{learnGroup(p,2,-1);acquire(p,1,1);acquire(p,2,1);acquire(p,77,1);learnGroup(p,172,-1);}
                case 5->{learnGroup(p,3,3);learnGroup(p,3,4);learnGroup(p,156,-1);}
                case 6->{
                    learnGroup(p,3,4);
                    acquire(p,76,3);acquire(p,77,2);acquire(p,81,2);acquire(p,83,2);acquire(p,85,2);
                    acquire(p,0,3);acquire(p,1,2);acquire(p,106,3);
                    learnGroup(p,157,-1);
                }
                default->{
                    learnGroup(p,1,-1);
                    test(AtlasPoints.balance(p)==8&&SeasonPlan.total(145)==14,"unaffordable "+names[i],86);
                    continue;
                }
            }
            int[] a=ranks(p);
            test(SeasonPlan.count(a,false)==1&&snapshot(p)[SPENT]==max&&AtlasPoints.balance(p)==0&&SeasonPlan.price(a)==max,"complete role "+names[i],max);
            test(!learn(p,i==0?76:9)&&snapshot(p)[SPENT]==max&&AtlasPoints.balance(p)==0,"overdraft rejected "+i,AtlasPoints.balance(p));
            var reset=SeasonPlan.plan(a,SeasonPlan.ALL,Loadout.read(p));
            test(reset.refund()==max&&SeasonFixture.reload(p),"full preview role "+i,reset.refund());
        }
    }
    static void suite()throws Exception{
        if(restoring){
            var p=actor(7,177,170);var n=NbtIo.readCompressed(copy,NbtAccounter.unlimitedHeap());p.load(n);SeasonProgress.prepare(p);
            test(AtlasPoints.balance(p)==80&&snapshot(p)[SPENT]==0,"persisted after restart",Arrays.toString(snapshot(p)));
            test(SeasonScroll.remaining(Season.data(p).getLong("resetReady"))>0&&SeasonScroll.item(p,true)<0&&SeasonScroll.item(p,false)<0,"time and inventory persisted",true);
            test(Arrays.stream(books).allMatch(b->Codex.known(p,b.id())),"books survived restart",true);
            var notified=fresh(79);messages.clear();Season.notifyChanges(notified);
            test(messages.isEmpty()&&snapshot(notified)[EARNED]==16,"no notices on restart",messages.toString());
            var active=fresh(1);test(snapshot(active)[EARNED]==80&&snapshot(active)[SPENT]==4&&snapshot(active)[FREE]==76,"stored sources",Arrays.toString(snapshot(active)));
            return;
        }
        economy();guards();scrolls();study();production();market();dungeonAwards();notices();guardsInDungeons();roles();
    }
}
