package magpieqa;

import net.minecraft.client.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.GameType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Open the issued book on a demo copy, hover its actual badge and click
 * it. No OS pointer input, change of personal marks or synthetic labels. */
final class AtlasCheck {
    static boolean wanted(){return Gallery.run.startsWith("studio")||Gallery.run.startsWith("cartograph");}
    private boolean hover;
    private int x,y,frames;
    private Throwable error;
    AtlasCheck(){if(wanted())NeoForge.EVENT_BUS.addListener(this::cursor);}
    private static Object read(Object o,String name)throws ReflectiveOperationException{
        var f=o.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(o);
    }
    private void cursor(ScreenEvent.Render.Pre e){
        if(!hover||!e.getScreen().getClass().getName().equals("northatlas.AtlasScreen"))return;
        try{
            var screen=e.getScreen();
            int[] p=((int[][])read(screen,"badges"))[1];
            if(p[0]<0||p[1]<0)return;
            x=p[0];y=p[1];
            e.setCanceled(true);
            screen.renderWithTooltip(e.getGuiGraphics(),x,y,e.getPartialTick());
            frames++;
        }catch(Throwable ex){error=ex;}
    }
    private int t;
    void tick(Gallery gallery,Minecraft m)throws Exception{
        if(error!=null)throw new IllegalStateException(error);
        var s=m.getSingleplayerServer();
        if(t++==0){
            s.execute(()->{
                var p=s.getPlayerList().getPlayers().getFirst();
                p.teleportTo(p.serverLevel(),-428.5,73,-3291.5,180,4);
                p.setGameMode(GameType.SURVIVAL);
            });
        }
        if(t==63){
            int slot=-1;
            for(int j=0;j<9;j++)
                if(BuiltInRegistries.ITEM.getKey(m.player.getInventory().getItem(j).getItem()).getPath().equals("northern_atlas"))slot=j;
            if(slot<0)throw new IllegalStateException("Neither a newly issued atlas nor a hotbar slot");
            m.player.getInventory().selected=slot;
            m.gameMode.useItem(m.player,InteractionHand.MAIN_HAND);
            hover=true;
        }
        if(t==105){
            if(frames<2)throw new IllegalStateException("Map pin did not appear "+m.screen);
            int[] a=((int[][])read(m.screen,"entrances"))[1];
            if(a[0]!=-429||a[1]!=68||a[2]!=-3308)throw new IllegalStateException("Old theatre pin");
            gallery.capture(m,"atlas");
            if(!m.screen.mouseClicked(x,y,0))throw new IllegalStateException("Pin click lost");
        }
        if(t==131){
            var screen=m.screen;
            if((int)read(screen,"zoom")!=4||Math.abs((double)read(screen,"ux")-25.075)>.0001||
                    Math.abs((double)read(screen,"uz")-43.925)>.0001)throw new IllegalStateException("Wrong atlas centre");
            gallery.capture(m,"atlas_detail");
            System.out.println("GALLERY ATLAS selected -429 68 -3308, zoom 4; real book and real click");
            hover=false;m.setScreen(null);
            System.out.println("GALLERY DONE");m.stop();
        }
    }
}
