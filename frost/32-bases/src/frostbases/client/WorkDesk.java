package frostbases.client;

import frostbases.*;
import java.util.function.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

/** Common stamped housings, socket spacing and low profile keys. */
abstract class WorkDesk<M extends AbstractContainerMenu> extends AbstractContainerScreen<M> {
    static final int PAPER=0xffffedc6, MUTED=0xffaec3c4, DARK=0xff151b20, FRAME=0xff0c1015,
        INK=0xff322819, ON=0xff9aebbd, HOT=0xffff915e, BRASS=0xffe6ad65;
    final int shell,edge;
    final Dials brass;
    private final ResourceLocation panel;
    final Inventory pack;
    int mouseX,mouseY;
    private String help="";
    private String enlarged;
    private final Dials.Reading reading=new Dials.Reading();
    private long showHelp;
    private long lastTip;
    private boolean pointed,drawn;
    WorkDesk(M menu,Inventory inv,Component title,EquipmentSeries finish){
        super(menu,inv,title);pack=inv;imageWidth=244;imageHeight=208;
        brass=Dials.of(finish);
        shell=brass.shade;
        edge=brass.edge;
        String face=menu instanceof PlantMenu p?switch(p.type){
            case FABRICATOR->"solder";case SHREDDER->"press";default->"charge";
        }:menu instanceof ReceiverMenu?"receiver":menu instanceof SupplyMenu m?m.lab()?"fill":"magazine":"mount";
        panel=brass.art(face);
    }
    void send(int action){if(minecraft.gameMode!=null)minecraft.gameMode.handleInventoryButtonClick(menu.containerId,action);}
    void mark(int action){minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK,.82f));send(action);}
    void pad(GuiGraphics g,int x,int y,int w,int h,int fill,int rim){
        g.fill(x,y,x+w,y+h,FRAME);g.fill(x+1,y+1,x+w-1,y+h-1,fill);
        g.fill(x+1,y+1,x+w-1,y+2,rim);g.fill(x+1,y+2,x+2,y+h-1,rim);
    }
    void writing(GuiGraphics g,String s,int x,int y,int w,int color){
        if(over(x,y,w,9) && font.width(s)>w)enlarged=s;
        Dials.line(g,font,s,x,y,w,color,false);
    }
    void scale(GuiGraphics g,int x,int y,int w,int value,int max,int tint){
        brass.bar(g,x,y,w,9,value,max,tint);
    }
    void plate(GuiGraphics g,String label){
        Dials.back(g,panel,0,0,imageWidth,imageHeight);
        writing(g,label,18,10,menu instanceof PlantMenu p && p.type!=PowerType.SHREDDER?121:207,PAPER);
    }
    void socket(GuiGraphics g,int x,int y,int fill){
        brass.slot(g,x-1,y-1,18,18,0);
    }
    void ghost(GuiGraphics g,ItemStack stack,int x,int y){
        if(stack.isEmpty())return;
        g.renderFakeItem(stack,x,y);
        g.pose().pushPose();g.pose().translate(0,0,180);
        g.fill(x,y,x+16,y+16,0x93262f31);g.pose().popPose();
    }
    abstract void draw(GuiGraphics g);
    @Override protected void renderBg(GuiGraphics g,float partial,int x,int y){
        if(drawn && (x!=mouseX || y!=mouseY))pointed=true;
        drawn=true;mouseX=x;mouseY=y;
        g.pose().pushPose();g.pose().translate(leftPos,topPos,0);
        draw(g);g.pose().popPose();
    }
    @Override protected void renderLabels(GuiGraphics g,int x,int y){}
    @Override public void render(GuiGraphics g,int x,int y,float partial){
        enlarged=null;
        super.render(g,x,y,partial);
        if(reading.ready(x,y) && enlarged!=null)
            g.renderTooltip(font,font.split(Component.literal(enlarged),211),x,y);
        else renderTooltip(g,x,y);
    }
    boolean over(int x,int y,int w,int h){return isHovering(x,y,w,h,mouseX,mouseY);}
    void tip(GuiGraphics g,String s){
        if(!pointed || s.isEmpty())return;
        long now=net.minecraft.Util.getMillis();
        if(!help.equals(s) || now-lastTip>240){help=s;showHelp=now+420;}
        lastTip=now;
        if(now>=showHelp)g.renderTooltip(font,font.split(Component.literal(s),202),mouseX,mouseY);
    }
    void key(int x,int y,int w,int h,IntSupplier action,Supplier<String> label,BooleanSupplier enabled,int color){
        latch(x,y,w,h,action,label,enabled,null,color);
    }
    void latch(int x,int y,int w,int h,IntSupplier action,Supplier<String> label,BooleanSupplier enabled,BooleanSupplier state,int color){
        addRenderableWidget(new Key(leftPos+x,topPos+y,w,h,action,label,enabled,state,color));
    }
    final class Key extends Button {
        private final Supplier<String> label;
        private final BooleanSupplier enabled,state;
        private final int tint;
        Key(int x,int y,int w,int h,IntSupplier action,Supplier<String> label,BooleanSupplier enabled,BooleanSupplier state,int tint){
            super(x,y,w,h,Component.literal(label.get()),b->send(action.getAsInt()),DEFAULT_NARRATION);
            this.label=label;this.enabled=enabled;this.state=state;this.tint=tint;
        }
        @Override public void renderWidget(GuiGraphics g,int x,int y,float partial){
            active=enabled.getAsBoolean();
            String s=label.get();
            if(!getMessage().getString().equals(s))setMessage(Component.literal(s));
            boolean high=active && isHoveredOrFocused(),lit=state!=null && state.getAsBoolean();
            int left=getX(),top=getY();
            top+=brass.key(g,left,top,width,height,active,high,lit,tint==HOT);
            int pad=state==null || width<50?0:13;
            if(pad>0)brass.bulb(g,left+9,top+height/2-1,lit?Dials.GREEN:Dials.OFF);
            else if(lit)g.fill(left+4,top+height-4,left+width-4,top+height-3,brass.highlight);
            int color=high || lit?PAPER:active?tint:0xffa4acac;
            Dials.rows(g,font,s,left+4+pad,top+1,width-8-pad,height-3,color,true);
        }
    }
}
