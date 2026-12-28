package frostbases.client;

import frostbases.*;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;


/** The book is a local layer, never a remote control. The open server menu
 * keeps its own range, permissions and lifetime. No block scan or packet. */
@EventBusSubscriber(modid=FrostBases.ID,value=Dist.CLIENT)
public final class Handbook {
    private Handbook(){}
    static final KeyMapping OPEN=new KeyMapping("key.frostbases.guide",
        InputConstants.Type.KEYSYM,InputConstants.KEY_F7,"key.categories.frostbases");
    private static final SystemToast.SystemToastId FIRST=new SystemToast.SystemToastId(7200L);
    private static boolean greeted;
    public static String shortcut(){return OPEN.getTranslatedKeyMessage().getString();}
    @SubscribeEvent public static void register(RegisterKeyMappingsEvent event){event.register(OPEN);}
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        var mc=Minecraft.getInstance();
        if(mc.player==null || mc.level==null)return;
        if(!greeted && !Boolean.getBoolean("frostbases.field14") && mc.screen==null && mc.player.tickCount>106 && !mc.options.hideGui && !mc.player.isSpectator()){
            greeted=true;
            mc.getToasts().addToast(SystemToast.multiline(mc,FIRST,Component.literal("Книга механика"),
                Component.literal(shortcut()+"  ·  С чего начать свой дом")));
        }
        while(OPEN.consumeClick())if(mc.screen==null && mc.player.isAlive())open("");
    }
    private static String written(ItemStack stack){
        var b=stack.get(DataComponents.WRITTEN_BOOK_CONTENT);
        if(b==null)return null;
        return switch(b.title().raw()){
            case "Книга механика" -> "";
            case "Три убежища","Двор 13","Двор №13" -> yardAvailable()?"#yard":"";
            default -> null;
        };
    }
    static boolean yardAvailable(){
        var mc=Minecraft.getInstance();
        if(Boolean.getBoolean("frostbases.field14") || mc.player==null || !mc.hasSingleplayerServer() || !Boolean.getBoolean("frostbases.yard"))return false;
        var data=mc.player.getInventory().getItem(7).get(DataComponents.CUSTOM_DATA);
        return data!=null && data.copyTag().getBoolean("yard_badge");
    }
    // A printed heading carries just a local article key. Inspect the visible style
    // on demand. No ordinal offsets, reflection, commands or book data changes.
    private static String reference(Screen screen,String fallback){
        if(!(screen instanceof BookViewScreen book) || fallback==null)return fallback;
        var style=book.getClickedComponentStyleAt((book.width-192)/2+BookViewScreen.PAGE_TEXT_X_OFFSET+3,
                BookViewScreen.PAGE_TEXT_Y_OFFSET+5);
        var key=style==null?null:style.getInsertion();
        if(key==null || key.length()>48 || !key.matches("fb\\.#?[a-z_0-9]+"))return fallback;
        String id=key.substring(3);
        return id.startsWith("#yard") && !yardAvailable()?fallback:id;
    }
    private static String topic(Screen s){
        if(s instanceof InventoryScreen)return "";
        if(s instanceof BookViewScreen){
            var p=Minecraft.getInstance().player;
            if(p==null)return null;
            var found=written(p.getMainHandItem());
            return found!=null?found:written(p.getOffhandItem());
        }
        if(!(s instanceof AbstractContainerScreen<?> a))return null;
        var menu=a.getMenu();
        if(menu instanceof Panel x){
            String key=ManualIndex.key(x.view().model());
            return key.equals("vault") || x.view().style()==Panel.Style.RAID || x.view().style()==Panel.Style.BREACH?"vault":"core";
        }
        if(menu instanceof StationMenu x)return x.type.id();
        if(menu instanceof PowerMenu x)return x.type.id();
        if(menu instanceof FittingMenu x)return x.type.id();
        if(menu instanceof AccessMenu x)return x.type.id();
        if(menu instanceof PlantMenu x)return x.type.id();
        if(menu instanceof SupplyMenu x)return x.type.id();
        if(menu instanceof ReceiverMenu)return "finder";
        if(menu instanceof PrintMenu)return "impression";
        if(menu instanceof SabotageMenu)return "tuner";
        return null;
    }
    @SubscribeEvent public static void key(ScreenEvent.KeyPressed.Pre event){
        var s=event.getScreen();
        if(!OPEN.matches(event.getKeyCode(),event.getScanCode()) || s instanceof ManualScreen ||
                s.getFocused() instanceof net.minecraft.client.gui.components.EditBox)return;
        var topic=topic(s);
        if(topic!=null){event.setCanceled(true);open(reference(s,topic));}
    }
    @SubscribeEvent public static void add(ScreenEvent.Init.Post e){
        var parent=e.getScreen();
        var topic=topic(parent);
        if(topic!=null && parent.children().stream().noneMatch(w->w instanceof Ribbon))e.addListener(new Ribbon(parent,topic));
    }
    static AbstractButton ribbon(Screen s){return new Ribbon(s,java.util.Objects.requireNonNullElse(topic(s),""));}
    public static void open(String topic){
        var mc=Minecraft.getInstance();
        greeted=true;
        if(mc.level!=null && mc.player!=null && !(mc.screen instanceof ManualScreen))
            if(mc.screen==null)mc.setScreen(new ManualScreen(topic));else mc.pushGuiLayer(new ManualScreen(topic));
    }
    /** Narrow, visibly bound tab; stays out of normal slot and title bands.
     * Its position tracks the inventory's movable recipe panel. */
    private static final class Ribbon extends AbstractButton {
        final Screen parent;
        final String topic;
        Ribbon(Screen parent,String topic){
            super(0,0,20,24,Component.literal("Открыть книгу механика"));
            this.parent=parent;this.topic=topic;
            setTooltip(Tooltip.create(Component.literal((topic.isEmpty()?"Книга механика":"Как пользоваться")+"  ·  "+shortcut())));
            position();
        }
        private void position(){
            if(parent instanceof BookViewScreen){setPosition(Math.max(2,parent.width/2-114),42);return;}
            if(parent instanceof AbstractContainerScreen<?> p){
                int left=p.getGuiLeft();
                int top=p.getGuiTop();
                int x=left-20;
                if(parent instanceof InventoryScreen && left>parent.width/2-84)x=left+176;
                if(x<1 || x>parent.width-21)x=1;
                // Keep a narrow screen's active slots clear. F7 always works.
                setPosition(x,Math.max(3,Math.min(parent.height-26,top+6)));
            }
        }
        @Override public void onPress(){open(reference(parent,topic));}
        @Override protected void updateWidgetNarration(NarrationElementOutput n){defaultButtonNarrationText(n);}
        @Override protected void renderWidget(GuiGraphics g,int mx,int my,float delta){
            position();int x=getX(),y=getY();
            g.pose().pushPose();g.pose().translate(0,0,150);
            Folio.ribbon(g,x,y,isHoveredOrFocused());
            g.pose().popPose();
        }
    }
    static void book(GuiGraphics g,int x,int y){
        g.fill(x,y+1,x+15,y+11,0xff112a29);
        for(int i=0;i<2;i++){
            int a=x+i*7;
            g.fill(a+1,y+1,a+7,y+10,0xffcb9967);
            g.fill(a+1,y,a+7,y+9,0xfff7e3b2);
            g.fill(a+2,y+2,a+6,y+3,0xffb57242);
            g.fill(a+2,y+4,a+5,y+5,0xff84562f);
        }
        g.fill(x+7,y+1,x+8,y+11,0xffbf582d);
        g.fill(x+10,y-1,x+12,y+4,0xffc35631);
    }
}
