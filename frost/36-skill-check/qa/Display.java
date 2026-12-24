package qa.skills;

import static qa.skills.Probe.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.PacketDistributor;
import java.nio.file.*;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.server.level.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.ClientTickEvent;
@Mod("skillcheck")
public class Display{
    boolean opened;
    int wait,t;
    static String id(String key){return "shots/"+name+"-"+key+".png";}
    static void log(String s){System.out.println("P01UI "+s);}
    static void shot(Minecraft m,String key)throws Exception{
        log(key+" "+m.getWindow().getGuiScaledWidth()+"x"+m.getWindow().getGuiScaledHeight()+" "+m.screen);
        try(var im=Screenshot.takeScreenshot(m.getMainRenderTarget())){im.writeToFile(Path.of(id(key)));}
    }
    void click(Minecraft m,int tab)throws Exception{
        var screen=m.screen;
        if(screen==null||!screen.getClass().getName().equals("northatlas.AtlasScreen")){log("not in atlas "+screen);return;}
        int width=m.getWindow().getGuiScaledWidth(),height=m.getWindow().getGuiScaledHeight();
        int w=Math.min(440,width-45),h=Math.min(306,height-15);
        int x=(width-w-26)/2+w+6,y=(height-h)/2+25+tab*Math.min(29,(h-40)/5)+10;
        log("hit "+tab+" "+screen.mouseClicked(x,y,0));
    }
    static final String PACKETS = "northatlas.SkillPackets";
    static final String DATA = "northatlas.SkillData";
    volatile boolean equipped, unequipped, confirmed;
    int lateFrames;
    volatile Throwable broken;

    void keys(Minecraft m) {
        var all = m.options.keyMappings;
        var rows = new ArrayList<Map<String,Object>>();
        for (var k : all) {
            var conflicts = new ArrayList<String>();
            for (var other : all) {
                if (k!=other && !k.isUnbound() && (k.same(other) || k.hasKeyModifierConflict(other)))
                    conflicts.add(other.getName());
            }
            rows.add(Map.of("name", k.getName(), "binding", k.getKey().getName(),
                    "default", k.getDefaultKey().getName(), "category", k.getCategory(),
                    "modifier", k.getKeyModifier().name(), "context", k.getKeyConflictContext().getClass().getName(),
                    "active", k.isConflictContextAndModifierActive(), "conflicts", conflicts));
        }
        row("keys","entries",rows);
    }

    int x,y,dx,dy;
    void grid(Minecraft m)throws Exception {
        var skills=field(m.screen,"skills");
        int width=(int)field(skills,"w");
        int height=(int)field(skills,"card");
        dx=(width-15+8)/2;
        dy=height+(int)field(skills,"gap");
        x=(int)field(skills,"x")+dx/2;
        y=(int)field(skills,"top")+height/2;
        row("layout","w",m.getWindow().getGuiScaledWidth(),"h",m.getWindow().getGuiScaledHeight(),
            "width",width,"row",height,"active",Arrays.stream(m.options.keyMappings)
                .filter(k->!k.isUnbound()&&k.isConflictContextAndModifierActive())
                .map(KeyMapping::getName).toList());
    }

    void state(String when) throws Exception {
        row("packet","phase",when,"points",field(PACKETS,"points"),
                "levels",field(PACKETS,"levels"),"status",field(PACKETS,"purchaseState"));
    }

    void buy(int expected) throws Exception {
        var request = construct(PACKETS+"$Buy", new Class[]{int.class,int.class}, 0, expected);
        PacketDistributor.sendToServer((CustomPacketPayload)request);
    }

    void action(Minecraft m) throws Exception {
        if (broken!=null) throw new IllegalStateException("Integrated server setup failed",broken);
        var server=m.getSingleplayerServer();
        if (t==14) {
            m.setScreen(null);
            m.options.guiScale().set(name.startsWith("compact-")?3:2);
            m.resizeDisplay();
            keys(m);
            server.execute(()->{
                try {
                    var p=server.getPlayerList().getPlayers().getFirst();
                    p.setInvulnerable(true);
                    var item=BuiltInRegistries.ITEM.get(ResourceLocation.parse("frostwar:northern_atlas"));
                    var inv=p.getInventory();
                    inv.setItem(inv.selected,new ItemStack(item));
                    inv.setChanged();
                    p.inventoryMenu.broadcastChanges();
                    // Seed only this disposable demo with enough points to exercise all 16 purchases and stale/unequipped requests.
                    var sig=new Class[]{ServerPlayer.class};
                    var db=call(DATA,"of",sig,p);
                    var skills=call(db,"player",sig,p);
                    Arrays.fill((int[])field(skills,"levels"),0);
                    @SuppressWarnings("unchecked")
                    var quests=(Set<String>)field(skills,"quests");
                    for(int i=0;i<64;i++)quests.add("qa.skill."+i);
                    call(PACKETS,"send",new Class[]{ServerPlayer.class,int.class},p,0);
                    row("server","active",call(DATA,"active",sig,p),"atlas",p.getMainHandItem().is(item));
                    equipped=true;
                }catch(Throwable failure){broken=failure;}
            });
        }
        if (t==30&&!equipped){t--;return;}
        if (t==42) {
            m.setScreen(null);
            state("before");
            row("atlas","use",m.gameMode.useItem(m.player,InteractionHand.MAIN_HAND).toString());
        }
        if (t==72) {
            row("screen","id",m.screen==null?"null":m.screen.getClass().getName());
            shot(m,"map");
            click(m,4);
        }
        if (t==90) {
            grid(m);
            state("preclick");
            shot(m,"before");
            row("click","ok",m.screen!=null && m.screen.mouseClicked(x,y,0));
        }
        if (t==98) state("afterclick");
        if (t==112) {state("accepted");shot(m,"bought");buy(0);}
        if (t==130) {state("repeat");}
        // Select every card once using the live card geometry at the requested GUI scale.
        if (t>=132 && t<252 && m.screen!=null) {
            int page=(t-132)/30, frame=(t-132)%30;
            if (frame==0 && page>0) {
                for (int i=0;i<2;i++) m.screen.mouseScrolled(x,y,0,-1);
            }
            if (frame>=3 && frame<=12 && frame%3==0) {
                int cell=frame/3-1;
                if(page!=0 || cell!=0) row("card","index",page*4+cell,
                        "ok",m.screen.mouseClicked(x+(cell%2)*dx,y+(cell/2)*dy,0));
            }
            if (frame==25) {
                // Capture a completed response, not a local frame racing the integrated server.
                int points=(int)field(PACKETS,"points"), expected=60-page*4;
                if(points>expected && lateFrames<60) {
                    if(lateFrames==0)row("pending","page",page,"points",points);
                    lateFrames++;
                    t--;
                    return;
                }
                if(lateFrames>0)row("resumed","page",page,"ticks",lateFrames,"points",points);
                lateFrames=0;
                state("page"+page);shot(m,"page"+page);
            }
        }
        if (t==254) {
            m.setScreen(null);
            m.player.getInventory().selected=(m.player.getInventory().selected+1)%9;
        }
        if (t==268) {
            server.execute(()->{
                var a=server.getPlayerList().getPlayers().getFirst();
                a.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.STICK));
                a.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
                a.inventoryMenu.broadcastChanges();
                unequipped=a.getMainHandItem().is(Items.STICK)&&a.getOffhandItem().isEmpty();
            });
        }
        if (t==285) {
            if(!unequipped||!m.player.getMainHandItem().is(Items.STICK)){t--;return;}
            row("hand","stick",true,"serverUnequipped",unequipped);
            buy(1);
        }
        if (t==306) {
            state("no-atlas");
            server.execute(()->{
                try{
                    var p=server.getPlayerList().getPlayers().getFirst();
                    var db=call(DATA,"of",new Class[]{ServerPlayer.class},p);
                    var skills=call(db,"player",new Class[]{ServerPlayer.class},p);
                    row("authoritative","ranks",field(skills,"levels"),"active",call(DATA,"active",new Class[]{ServerPlayer.class},p));
                    confirmed=true;
                }catch(Throwable failure){broken=failure;}
            });
        }
        if (t==310&&!confirmed){t--;return;}
        if (net.neoforged.fml.ModList.get().isLoaded("keepitsecret")) {
            veil(m);
        } else if(t==316){end();m.stop();}
    }
    void veil(Minecraft m)throws Exception {
        var server=m.getSingleplayerServer();
        var tile=new net.minecraft.core.BlockPos(1696,244,-1568);
        var cache="com.github.cakilgan.keepitsecret.net.ClientRuleCache";
        if(t==317||t==387||t==424||t==467) {
            int frame=t;
            server.execute(()->{
                try{
                    var p=server.getPlayerList().getPlayers().getFirst();
                    var w=p.serverLevel();
                    if(frame==317){
                        for(var q:net.minecraft.core.BlockPos.betweenClosed(tile.offset(-6,-1,-4),tile.offset(6,-1,12)))
                            w.setBlock(q,net.minecraft.world.level.block.Blocks.STONE_BRICKS.defaultBlockState(),3);
                        p.teleportTo(w,1696.5,244,-1567.5,0,0);
                        w.getEntitiesOfClass(net.minecraft.world.entity.npc.Villager.class,
                                new net.minecraft.world.phys.AABB(tile.south(8)).inflate(1.0)).stream()
                            .filter(v->v.isNoAi()&&v.hasCustomName()&&v.getCustomName().getString().equals("Караул"))
                            .forEach(net.minecraft.world.entity.Entity::discard);
                        var mob=net.minecraft.world.entity.EntityType.VILLAGER.create(w);
                        mob.setNoAi(true);
                        mob.setCustomName(net.minecraft.network.chat.Component.literal("Караул"));
                        mob.setCustomNameVisible(true);
                        mob.setPos(1696.5,244,-1559.5);
                        w.addFreshEntity(mob);
                    }
                    if(frame==387||frame==467){
                        var wall=frame==387?net.minecraft.world.level.block.Blocks.STONE_BRICKS:net.minecraft.world.level.block.Blocks.AIR;
                        for(var q:net.minecraft.core.BlockPos.betweenClosed(tile.offset(-3,0,4),tile.offset(3,3,4)))
                            w.setBlock(q,wall.defaultBlockState(),3);
                    }
                    if(frame==317||frame==424){
                        for(var key:List.of("MOBS","PLAYERS")){
                            @SuppressWarnings("unchecked")
                            var id=(GameRules.Key<GameRules.BooleanValue>)field(
                                "com.github.cakilgan.keepitsecret.rules.KeepItSecretGameRules",key);
                            server.getGameRules().getRule(id).set(frame==424,server);
                        }
                    }
                }catch(Throwable failure){broken=failure;}
            });
        }
        if(t==375||t==414||t==455||t==492){
            row("names","tick",t,"server",field(cache,"SERVER_RULES"),
                    "mobs",field(cache,"HIDE_MOB_NAMES"),"players",field(cache,"HIDE_PLAYER_NAMES"));
            shot(m,"tag"+t);
        }
        if(t==502){end();m.stop();}
    }
    void tick(ClientTickEvent.Post e){
        Minecraft m=Minecraft.getInstance();
        if(name.isEmpty()||!m.isDemo())return;
        if(wait==0){
            m.options.pauseOnLostFocus=false;
            org.lwjgl.glfw.GLFW.glfwHideWindow(m.getWindow().getWindow());
        }
        if(Files.exists(Path.of("stop.qa"))){m.stop();return;}
        if(++wait>4800){fail(new IllegalStateException("Timeout"));m.stop();return;}
        if(wait>70&&m.screen instanceof net.minecraft.client.gui.screens.TitleScreen&&!opened){opened=true;m.createWorldOpenFlows().openWorld("Demo_World",m::stop);return;}
        if(m.screen instanceof net.minecraft.client.gui.screens.DemoIntroScreen)m.setScreen(null);
        if(m.player==null||m.level==null||m.getSingleplayerServer()==null)return;
        t++;
        try{action(m);}catch(Throwable x){fail(x);m.stop();}
    }
    void input(net.neoforged.neoforge.client.event.ScreenEvent.MouseButtonPressed.Pre e) {
        if (e.getScreen().getClass().getName().equals("northatlas.AtlasScreen"))
            row("extra-input","tick",t);
    }
    public Display(){
        if(armed()){
            NeoForge.EVENT_BUS.addListener(this::tick);
            NeoForge.EVENT_BUS.addListener(this::input);
        }
    }
}
