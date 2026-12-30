package fw.aware;

import com.google.gson.*;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.*;
import com.tacz.guns.api.item.builder.*;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.client.gui.GunRefitScreen;
import com.tacz.guns.client.input.*;
import com.tacz.guns.inventory.GunSmithTableMenu;
import com.tacz.guns.resource.pojo.data.gun.Bolt;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.io.*;
import java.util.*;

@EventBusSubscriber(modid="frosteye")
public final class ArmoryView {
    static final int X=1737,Y=285,Z=-1572;
    static final String[] benches={"gun_smith_table","ammo_workbench","attachment_workbench"};
    static volatile int next=0,scene=-1,serverTick;
    static int seen=-1,frame,clock,fail;
    static boolean started,stopping;
    static volatile boolean failed;
    static JsonObject guns;
    static List<String> ids;
    static Set<String> allParts=new LinkedHashSet<>();
    static void log(String s){System.out.println("R8 VIEW "+s);}
    static ResourceLocation id(String key){return ResourceLocation.parse("tacz:"+key);}
    static List<String> list(JsonObject ob,String key){
        return ob.getAsJsonArray(key).asList().stream().map(JsonElement::getAsString).toList();
    }
    static void block(ServerPlayer p,int x,int y,int z,Block block){
        p.serverLevel().setBlock(new BlockPos(X+x,Y+y,Z+z),block.defaultBlockState(),2);
    }
    static void lane(ServerPlayer p)throws Exception{
        var l=p.serverLevel();
        for(var rule:List.of(GameRules.RULE_DOMOBSPAWNING,GameRules.RULE_NATURAL_REGENERATION,GameRules.RULE_DAYLIGHT,GameRules.RULE_WEATHER_CYCLE))
            l.getGameRules().getRule(rule).set(false,p.getServer());
        l.setWeatherParameters(90000,0,false,false);l.setDayTime(5650);
        for(int x=-16;x<=16;x++)for(int z=-6;z<=30;z++){
            block(p,x,-1,z,Math.abs(x)==5?Blocks.POLISHED_DEEPSLATE:Math.abs(x)<=4&&z<3?Blocks.SPRUCE_PLANKS:Blocks.SNOW_BLOCK);
            if(Math.abs(x)==16||z==30){
                for(int y=0;y<6;y++)block(p,x,y,z,y==5?Blocks.SNOW_BLOCK:y==0?Blocks.DEEPSLATE_BRICKS:Blocks.STONE_BRICKS);
            }
        }
        // The back wall is a separate, evenly lit inspection bay for the native refit preview.
        for(int x=-14;x<=14;x++)for(int y=0;y<9;y++){
            int i=Math.abs(x);
            block(p,x,y,-5,i==6||i==11?Blocks.STRIPPED_SPRUCE_LOG:i==5||i==10?Blocks.POLISHED_ANDESITE:
                i>6?Blocks.SNOW_BLOCK:y==6?Blocks.SMOOTH_STONE:Blocks.WHITE_CONCRETE);
        }
        for(int x:new int[]{-6,6}){
            block(p,x,3,-4,Blocks.SPRUCE_FENCE);
            block(p,x,2,-4,Blocks.LANTERN);
        }
        var random=new Random(19);
        for(int side:new int[]{-1,1}){
            for(int z=3;z<30;z+=6){
                int x=5*side;
                for(int y=0;y<=1;y++)block(p,x,y,z,y==0?Blocks.DEEPSLATE_TILES:Blocks.DEEPSLATE_TILE_WALL);
                block(p,x,2,z,Blocks.LANTERN);
            }
            for(int z=0;z<30;z+=4){
                int x=side*(8+random.nextInt(5)),h=6+random.nextInt(7);
                for(int y=0;y<h;y++)block(p,x,y,z,Blocks.SPRUCE_LOG);
                for(int y=h/3;y<=h;y++){
                    int r=(h-y+1)/3+(y%2==0?1:0);
                    for(int i=-r;i<=r;i++)for(int j=-r;j<=r;j++){
                        if(Math.abs(i)+Math.abs(j)>r+1||y<h&&i==0&&j==0)continue;
                        var pos=new BlockPos(X+x+i,Y+y,Z+z+j);
                        l.setBlock(pos,Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true),2);
                        l.setBlock(pos.above(),Blocks.SNOW.defaultBlockState(),2);
                    }
                }
            }
        }
        for(int x:new int[]{-3,0,3}){
            int z=x==0?13:x<0?8:18;
            block(p,x,0,z,Blocks.SPRUCE_FENCE);block(p,x,1,z,Blocks.TARGET);
            block(p,x,2,z,Blocks.SNOW);
            for(int i=-1;i<=1;i++)for(int y=0;y<3;y++)block(p,x+i,y,z+1,Blocks.STRIPPED_SPRUCE_LOG);
            for(int i=-1;i<=1;i++)block(p,x+i,3,z+1,Blocks.SNOW);
        }
        p.setGameMode(GameType.SURVIVAL);p.setInvulnerable(true);
        p.connection.teleport(X+.5,Y,Z+.5,0,.53f);
        try(var in=ArmoryView.class.getResourceAsStream("/r8-fixture.json")){
            guns=JsonParser.parseReader(new InputStreamReader(in,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject("guns");
        }
        ids=new ArrayList<>(guns.keySet());
        for(var k:ids)for(var field:List.of("kit","options"))allParts.addAll(list(guns.getAsJsonObject(k),field));
    }
    static void equip(ServerPlayer p,int index){
        p.closeContainer();p.getInventory().clearContent();
        p.connection.teleport(X+.5,Y,Z+.5,0,.53f);
        if(index>=ids.size()){
            var table=id(benches[index-ids.size()]);
            p.openMenu(new SimpleMenuProvider((i,bag,player)->new GunSmithTableMenu(i,bag,table),
                Component.translatable("tacz.block."+table.getPath()+".name")),buf->buf.writeResourceLocation(table));return;
        }
        String k=ids.get(index);var spec=guns.getAsJsonObject(k);
        var data=TimelessAPI.getCommonGunIndex(id(k)).orElseThrow().getGunData();
        boolean chambered=data.getBolt()!=Bolt.OPEN_BOLT;
        var item=GunItemBuilder.create().setId(id(k)).setFireMode(data.getFireModeSet().getFirst())
            .putAllVirtualAttachment(com.tacz.guns.util.DefaultGunAttachments.defaults(id(k)))
            .setAmmoInBarrel(chambered).setAmmoCount(data.getAmmoAmount()-(chambered?1:0)).build(p.registryAccess());
        IGun held=(IGun)item.getItem();
        for(String name:list(spec,"kit"))held.installAttachment(p.registryAccess(),item,AttachmentItemBuilder.create().setId(id(name)).build());
        held.setCurrentAmmoCount(item,com.tacz.guns.util.AttachmentDataUtils.getAmmoCountWithAttachment(item,data)-(chambered?1:0));
        p.setItemSlot(EquipmentSlot.MAINHAND,item);
        p.getInventory().setItem(9,AmmoItemBuilder.create().setId(data.getAmmoId()).setCount(24).build());
        int slot=10;
        for(String name:list(spec,"options"))p.getInventory().setItem(slot++,AttachmentItemBuilder.create().setId(id(name)).build());
        p.getInventory().setChanged();p.inventoryMenu.broadcastChanges();
    }
    @SubscribeEvent public static void server(ServerTickEvent.Post event){
        var srv=event.getServer();if(srv.isDedicatedServer()||srv.getPlayerCount()==0||stopping||failed)return;
        try{
            var p=srv.getPlayerList().getPlayers().getFirst();serverTick++;
            if(serverTick==33)lane(p);
            if(serverTick<100||scene==next||next>=ids.size()+3)return;
            equip(p,next);scene=next;
        }catch(Throwable bad){bad.printStackTrace();failed=true;}
    }
    static void press(Minecraft m,KeyMapping key,int code){
        m.setWindowActive(true);
        m.keyboardHandler.keyPress(m.getWindow().getWindow(),key.getKey().getValue(),0,code,0);
    }
    static void snap(Minecraft m,String name){
        Screenshot.grab(new File(System.getProperty("fw.view")),name+".png",m.getMainRenderTarget(),c->{});
    }
    static void expect(boolean ok,String name){if(!ok)fail++;log((ok?"OK ":"FAIL ")+name);}
    static void keys(Minecraft m){
        var map=new TreeMap<String,List<String>>();
        for(var key:m.options.keyMappings)map.computeIfAbsent(key.saveString(),v->new ArrayList<>()).add(key.getName());
        for(var e:map.entrySet())if(e.getKey().matches("key.keyboard.[a-z]"))log("KEY "+e);
        for(var key:new KeyMapping[]{RefitKey.REFIT_KEY,FireSelectKey.FIRE_SELECT_KEY}){
            var value=key.saveString();
            expect(!key.isUnbound()&&map.get(value).size()==1,"binding "+value+" "+map.get(value));
        }
    }
    static void clear(Minecraft m){
        if(m.screen!=null){m.screen.onClose();m.setScreen(null);}
        if(m.player!=null&&m.player.containerMenu!=m.player.inventoryMenu)m.player.closeContainer();
    }
    @SubscribeEvent public static void client(ClientTickEvent.Post event){
        var m=Minecraft.getInstance();if(stopping)return;
        m.options.pauseOnLostFocus=false;
        try{
            if(!started&&m.screen instanceof TitleScreen&&m.getOverlay()==null){
                started=true;org.lwjgl.glfw.GLFW.glfwHideWindow(m.getWindow().getWindow());keys(m);
                if(Boolean.getBoolean("fw.fresh"))m.createWorldOpenFlows().createFreshLevel("Demo_World",
                    net.minecraft.server.MinecraftServer.DEMO_SETTINGS,
                    net.minecraft.world.level.levelgen.WorldOptions.DEMO_OPTIONS,
                    net.minecraft.world.level.levelgen.presets.WorldPresets::createNormalWorldDimensions,m.screen);
                else m.createWorldOpenFlows().openWorld("Armory"+System.getProperty("fw.pass"),()->m.stop());
                return;
            }
            if(!started)return;
            if(failed||++clock>3400)throw new IllegalStateException("Timeout, scene "+scene);
            if(m.level!=null&&m.screen!=null&&m.screen.isPauseScreen()&&!(m.screen instanceof GunRefitScreen))m.setScreen(null);
            if(m.player==null||scene<0)return;
            if(next>=ids.size()+3){
                if(++frame>22){stopping=true;log("COMPLETE failures="+fail);m.stop();}return;
            }
            if(scene!=next)return;
            if(seen!=scene){seen=scene;frame=0;}
            m.gui.getChat().clearMessages(false);m.getToasts().clear();m.setWindowActive(true);
            int t=++frame;
            if(scene>=ids.size()){
                String bench=benches[scene-ids.size()];
                if(t==9){
                    var move=MouseHandler.class.getDeclaredMethod("onMove",long.class,double.class,double.class);
                    move.setAccessible(true);
                    move.invoke(m.mouseHandler,m.getWindow().getWindow(),26d,32d);
                }
                if(t==18){expect(m.player.containerMenu instanceof GunSmithTableMenu&&m.screen!=null,bench);snap(m,bench);}
                if(t==24){clear(m);next++;frame=0;}return;
            }
            String k=ids.get(scene);var spec=guns.getAsJsonObject(k);
            if(t==4){clear(m);m.setScreen(null);}
            if(t<32)return;
            var stack=m.player.getMainHandItem();
            if(!(stack.getItem() instanceof IGun held)||!held.getGunId(stack).equals(id(k)))throw new IllegalStateException("Expected "+k+" got "+stack);
            var modes=list(spec,"modes");
            if(t==33){expect(held.getFireMode(stack)==FireMode.fromName(modes.getFirst()),"initial "+k);snap(m,k+"-hand");}
            if(modes.size()>1){
                if(t==36)press(m,FireSelectKey.FIRE_SELECT_KEY,1);
                if(t==38)press(m,FireSelectKey.FIRE_SELECT_KEY,0);
                if(t==60)expect(held.getFireMode(stack)!=FireMode.fromName(modes.getFirst()),"switch "+k+" to "+held.getFireMode(stack));
            }
            if(t==63)AimKey.onAimControllerPress(true);
            if(t==86){
                var op=com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator.fromLocalPlayer(m.player);
                float ads=op.getClientAimingProgress(1);
                expect(op.isAim()&&ads>.98f,"aim "+k+" progress="+ads);
                snap(m,k+"-aim");
            }
            if(t==88){
                AimKey.onAimControllerPress(false);
                com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator.fromLocalPlayer(m.player).aim(false);
            }
            if(t==105){
                m.player.setYRot(180);m.player.yRotO=180;m.player.setXRot(-3);m.player.xRotO=-3;
            }
            if(t==110){
                expect(com.tacz.guns.util.InputExtraCheck.isInGame()&&!held.hasAttachmentLock(stack),
                    "refit input "+k+" focus="+m.isWindowActive()+" grabbed="+m.mouseHandler.isMouseGrabbed()+" lock="+held.hasAttachmentLock(stack));
                press(m,RefitKey.REFIT_KEY,1);
            }
            if(t==112)press(m,RefitKey.REFIT_KEY,0);
            if(t==132){
                expect(m.screen instanceof GunRefitScreen,"refit "+k+" "+(m.screen==null?"none":m.screen.getClass().getName()));
                snap(m,k+"-kit");
            }
            if(t==138){clear(m);next++;frame=0;}
        }catch(Throwable bad){stopping=true;bad.printStackTrace();log("FAILED "+bad);m.stop();}
    }
}
