package frostdeath;

import org.lwjgl.glfw.GLFW;
import static frostdeath.WinterPlate.*;
import net.minecraft.client.*;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

@Mod(value="frostdeath",dist=Dist.CLIENT)
public final class Client {
    private static final KeyMapping KEY=new KeyMapping(Wire.KEY,GLFW.GLFW_KEY_Y,"key.categories.frostdeath");
    private static volatile Wire.Bearing needle;
    private static java.util.Map<Integer,Integer> carriers=java.util.Map.of();
    private static final java.util.Map<Integer,Long> lifts=new java.util.HashMap<>();
    static double lift(AbstractClientPlayer actor,float partial){
        Long since=lifts.get(actor.getId());
        if(since==null)return 0.;
        double tick=actor.level().getGameTime()-since+partial;
        return tick>=0&&tick<10?Math.sin(tick*Math.PI/10)*(1-tick/10):0.;
    }
    static void straps(Wire.Packs packs){
        var count=new java.util.HashMap<Integer,Integer>();
        for(int id:packs.ids())count.merge(id,1,(n,one)->Math.min(3,n+one));
        var world=Minecraft.getInstance().level;
        if(world!=null){
            long now=world.getGameTime();
            lifts.entrySet().removeIf(e->!count.containsKey(e.getKey())||e.getValue()+10<now);
            count.forEach((id,n)->{if(n>count(id))lifts.put(id,now);});
        }
        carriers=java.util.Map.copyOf(count);
    }
    static boolean sealed(int id){return count(id)>0;}
    static int count(int id){return carriers.getOrDefault(id,0);}
    public Client(IEventBus mod) {
        mod.addListener(Straps::register);
        mod.addListener((EntityRenderersEvent.RegisterRenderers e)->e.registerEntityRenderer(FrostDeath.SCENE.get(),ShopView::new));
        mod.addListener((RegisterKeyMappingsEvent event)->event.register(KEY));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e)->{
            Minecraft mc=Minecraft.getInstance();
            InventoryRack.tick(mc);Booth.poll(mc);Machining.tick(mc);DirectionView.poll(mc);PowerAudio.poll(mc);
            if(mc.player==null){needle=null;carriers=java.util.Map.of();lifts.clear();return;}
            while(KEY.consumeClick())if(mc.screen==null&&mc.player.isAlive())
                PacketDistributor.sendToServer(new Wire.Intent(Wire.NONE,Wire.LIST,-1,0));
        });
        NeoForge.EVENT_BUS.addListener(InventoryRack::draw);
        NeoForge.EVENT_BUS.addListener(InventoryRack::click);
        NeoForge.EVENT_BUS.addListener(this::hud);
    }
    static void open(Wire.Page page) {
        var mc=Minecraft.getInstance();
        if(mc.player==null||!mc.player.isAlive())return;
        if(page.mode()==Wire.CLOSED){
            if(mc.screen instanceof TrailScreen)mc.setScreen(null);
            if(!page.hint().isEmpty())mc.player.displayClientMessage(Component.literal(page.hint()),true);
        }else if(mc.screen instanceof TrailScreen screen)screen.update(page);
        else if(mc.screen==null||mc.screen instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen inv&&InventoryRack.requested(inv))mc.setScreen(new TrailScreen(page));
    }
    static void bearing(Wire.Bearing state){needle=state;}
    static String shortcut(){
        String key=KEY.getTranslatedKeyMessage().getString();
        return KEY.matches(GLFW.GLFW_KEY_Y,0)&&!key.equalsIgnoreCase("Y")?"Y / "+key:key;
    }
    private void hud(RenderGuiEvent.Post event){
        var m=Minecraft.getInstance();
        var n=needle;
        if(m.player==null||m.screen!=null||m.options.hideGui||n==null||!m.player.isAlive())return;
        var g=event.getGuiGraphics();
        String key=shortcut();
        int y=7;
        if(n.loaded()){
            int packs=1+n.action()/10;
            String badge="Груз за спиной ×"+packs;
            int w=Math.min(g.guiWidth()-10,Math.max(m.font.width(n.way())+m.font.width(key)+55,m.font.width(badge+"   "+n.time())+45));
            int x=(g.guiWidth()-w)/2;
            g.fill(x+1,y+2,x+w+1,y+32,0x77091116);
            g.fill(x,y,x+w,y+30,0xed13232c);
            g.fill(x,y,x+w,y+1,BRASS);
            g.fill(x,y+29,x+w,y+30,BRASS);
            g.fill(x+1,y+1,x+23,y+29,0xff293a3e);
            pack(g,x+4,y+7,1);
            g.drawString(m.font,badge,x+27,y+4,packs==3?BAD:GOLD,false);
            g.drawString(m.font,n.time(),x+w-6-m.font.width(n.time()),y+4,n.time().startsWith("0:")?BAD:SNOW,false);
            if(n.action()%10==1)arrow(g,x+31,y+20,Math.toRadians(n.parcelAngle()-m.player.getYRot()));
            else blink(g,x+31,y+20,MINT);
            g.drawString(m.font,m.font.plainSubstrByWidth(n.way(),w-51-m.font.width(key)),x+40,y+16,n.action()%10==2?MINT:SNOW,false);
            g.drawString(m.font,key,x+w-6-m.font.width(key),y+16,MUTE,false);
            y+=32;
        }
        if(n.label().isEmpty())return;
        int w=Math.min(g.guiWidth()-12,m.font.width(n.label())+m.font.width(key)+40);
        int x=(g.guiWidth()-w)/2;
        g.fill(x,y,x+w,y+18,0xe0122029);
        g.fill(x+1,y+17,x+w-1,y+18,BRASS);
        g.fill(x+w-14-m.font.width(key),y+3,x+w-3,y+15,IRON);
        g.drawString(m.font,m.font.plainSubstrByWidth(n.label(),w-m.font.width(key)-37),x+21,y+5,n.mood()==2?GOLD:SNOW,false);
        g.drawString(m.font,key,x+w-8-m.font.width(key),y+5,GOLD,false);
        if(n.mood()!=1)lantern(g,x+2,y+1);
        else arrow(g,x+10,y+9,Math.toRadians(n.angle()-m.player.getYRot()));
    }
    private static void arrow(GuiGraphics g,int cx,int cy,double a) {
        double dx=Math.sin(a),dy=-Math.cos(a);
        for(int z=-5;z<=6;z++){
            int width=z<0?0:Math.min(3,6-z);
            for(int i=-width;i<=width;i++) {
                int x=cx+(int)Math.round(dx*z+dy*i),y=cy+(int)Math.round(dy*z-dx*i);
                g.fill(x,y,x+2,y+2,z<0?0xff75abba:i<0?0xffd98245:0xfffee19f);
            }
        }
    }
}
