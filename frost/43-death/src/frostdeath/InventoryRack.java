package frostdeath;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import static frostdeath.WinterPlate.*;

/** The straps occupy the margin above the inventory. No phantom player slots or movable stacks. */
final class InventoryRack {
    private InventoryRack(){}
    private static Wire.Harness state;
    private static int[] clocks={};
    private static InventoryScreen pending;
    private static int reply;
    static void receive(Wire.Harness next){
        state=next;
        clocks=next.bags().stream().mapToInt(Wire.Load::ticks).toArray();
    }
    static void receive(Wire.Watch watch){
        if(state!=null&&watch.token().equals(state.token())&&clocks.length==watch.remaining().size())
            for(int i=0;i<clocks.length;i++)clocks[i]=watch.remaining().get(i);
    }
    static void tick(Minecraft mc){
        if(mc.player==null||mc.level==null){state=null;pending=null;clocks=new int[0];return;}
        if(pending!=null&&(mc.screen!=pending||--reply<=0))pending=null;
        if(!mc.isPaused()&&mc.level.tickRateManager().runsNormally())
            for(int i=0;i<clocks.length;i++)if(clocks[i]>0)clocks[i]--;
    }
    static boolean requested(InventoryScreen screen){
        if(pending!=screen)return false;
        pending=null;return true;
    }
    private record Rack(int x,int y,int step,int h){
        int at(double mx,double my){
            if(mx<x||mx>=x+3*step||my<y||my>=y+h)return -1;
            return (int)(mx-x)/step;
        }
    }
    private static Rack panel(InventoryScreen screen){
        var client=Minecraft.getInstance();
        if(state==null||state.bags().isEmpty()||client.player==null||!client.player.isAlive()||
           !screen.getMenu().getCarried().isEmpty()||screen.getGuiTop()<24)return null;
        // Keep the frame within the inventory while JEI owns both side strips.
        int step=Math.min(79,(screen.getXSize()-4)/3),h=Math.min(31,screen.getGuiTop()-5);
        if(step<55||screen.width<3*step+10)return null;
        int x=Math.clamp(screen.getGuiLeft()+screen.getXSize()/2-3*step/2,5,screen.width-3*step-5);
        return new Rack(x,screen.getGuiTop()-h-4,step,h);
    }
    private static String label(Wire.Unit item){
        if(!item.name().isBlank())return item.name();
        var key=ResourceLocation.tryParse(item.icon().split("@",2)[0]);
        return key==null?"Груз":BuiltInRegistries.ITEM.getOptional(key)
            .map(i->i.getDescription().getString()).orElse("Груз");
    }
    static void draw(ScreenEvent.Render.Post e){
        if(!(e.getScreen() instanceof InventoryScreen screen))return;
        var r=panel(screen);if(r==null)return;
        var g=e.getGuiGraphics();var f=Minecraft.getInstance().font;
        int hover=r.at(e.getMouseX(),e.getMouseY());
        int y=r.y,x=r.x,step=r.step,h=r.h;
        g.pose().pushPose();g.pose().translate(0,0,180);
        tile(g,x-2,y-1,3*step+4,h+2,0xff603a29,SHADE);
        for(int i=0;i<3;i++){
            int left=x+i*step;
            boolean held=i<state.bags().size();
            tile(g,left,y,step-1,h,held?hover==i?0xff355357:NIGHT:0xff243337,held?BRASS:IRON);
            int top=y+(h-16)/2;
            if(held){
                pack(g,left+3,top,1);
                String time=Wire.time(clocks[i]);
                int center=left+18+(step-18)/2;
                if(h>=25)g.drawString(f,"Груз "+(i+1),center-f.width("Груз "+(i+1))/2,y+5,GOLD,false);
                g.drawString(f,time,center-f.width(time)/2,h>=25?y+h-12:y+(h-8)/2,clocks[i]<1200?BAD:SNOW,false);
            }else{
                int mid=left+step/2;
                g.fill(mid-3,y+1,mid+4,y+h-1,0xff4c392d);
                tile(g,mid-6,top+3,12,10,0xff382e28,0xffa6865d);
                g.fill(mid-1,top+3,mid+1,top+9,0xffc09662);
            }
        }
        g.pose().popPose();
        if(hover<0)return;
        var lines=new ArrayList<Component>();
        if(hover>=state.bags().size()){
            lines.add(Component.literal("Свободное крепление"));
            lines.add(Component.literal("Здесь поместится ещё один мешок."));
        }else{
            var b=state.bags().get(hover);
            lines.add(Component.literal("§6Доставить за "+Wire.time(clocks[hover])));
            for(var i:b.visible())lines.add(Component.literal(label(i)+"  ×"+i.count()));
            if(b.size()>b.visible().size())lines.add(Component.literal("Ещё позиций · "+(b.size()-b.visible().size())));
            lines.add(Component.literal("§bЛКМ · посмотреть груз"));
        }
        g.renderComponentTooltip(f,lines,e.getMouseX(),e.getMouseY());
    }
    static void click(ScreenEvent.MouseButtonPressed.Pre e){
        if(e.getButton()!=0||!(e.getScreen() instanceof InventoryScreen screen))return;
        var r=panel(screen);if(r==null)return;
        int i=r.at(e.getMouseX(),e.getMouseY());
        if(i<0)return;
        e.setCanceled(true);
        if(i>=state.bags().size()||pending!=null)return;
        pending=screen;reply=60;
        PacketDistributor.sendToServer(new Wire.Intent(state.token(),Wire.STRAP,i,0));
    }
}
