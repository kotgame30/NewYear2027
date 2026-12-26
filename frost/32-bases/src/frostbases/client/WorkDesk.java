package frostbases.client;

import frostbases.*;
import java.util.function.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

/** Common stamped housings, socket spacing and low profile keys. */
abstract class WorkDesk<M extends AbstractContainerMenu> extends AbstractContainerScreen<M> {
    static final int PAPER=0xffffedc6, MUTED=0xffaec3c4, DARK=0xff151b20, FRAME=0xff0c1015,
        INK=0xff322819, ON=0xff9aebbd, HOT=0xffff915e, BRASS=0xffe6ad65;
    final int shell,edge;
    final Inventory pack;
    int mouseX,mouseY;
    private String help="";
    private long showHelp;
    private long lastTip;
    private boolean pointed,drawn;
    WorkDesk(M menu,Inventory inv,Component title,EquipmentSeries finish){
        super(menu,inv,title);pack=inv;imageWidth=244;imageHeight=208;
        shell=switch(finish){case STANDARD->0xff384950;case DESPICABLE->0xff344a67;case PHINEAS->0xff453953;};
        edge=switch(finish){case STANDARD->0xff82989a;case DESPICABLE->0xffffc945;case PHINEAS->0xffc7adc7;};
    }
    void send(int action){if(minecraft.gameMode!=null)minecraft.gameMode.handleInventoryButtonClick(menu.containerId,action);}
    void mark(int action){minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK,.82f));send(action);}
    void pad(GuiGraphics g,int x,int y,int w,int h,int fill,int rim){
        g.fill(x,y,x+w,y+h,FRAME);g.fill(x+1,y+1,x+w-1,y+h-1,fill);
        g.fill(x+1,y+1,x+w-1,y+2,rim);g.fill(x+1,y+2,x+2,y+h-1,rim);
    }
    void bolt(GuiGraphics g,int x,int y){
        g.fill(x,y,x+5,y+5,FRAME);g.fill(x+1,y,x+4,y+4,edge);g.fill(x+1,y+2,x+4,y+3,DARK);
    }
    void writing(GuiGraphics g,String s,int x,int y,int w,int color){
        String value=font.width(s)>w?font.plainSubstrByWidth(s,w-7)+"…":s;
        g.drawString(font,value,x,y,color,false);
    }
    void scale(GuiGraphics g,int x,int y,int w,int value,int max,int tint){
        g.fill(x,y,x+w,y+8,FRAME);
        int level=max>0?Math.clamp((int)((long)(w-2)*value/max),0,w-2):0;
        g.fill(x+1,y+1,x+1+level,y+7,tint);g.fill(x+1,y+1,x+1+level,y+2,0x55ffffff);
        for(int i=1;i<10;i++)g.fill(x+w*i/10,y+1,x+w*i/10+1,y+(i==5?7:4),FRAME);
    }
    void plate(GuiGraphics g,String label){
        pad(g,0,0,imageWidth,imageHeight,shell,edge);
        pad(g,7,5,230,17,0xff293238,0xff4c5a5d);
        bolt(g,11,11);bolt(g,228,11);
        writing(g,label,22,10,menu instanceof PlantMenu p && p.type!=PowerType.SHREDDER?114:202,PAPER);
        if(menu instanceof ReceiverMenu rx && rx.post())return;
        pad(g,35,115,174,86,0xff586365,edge);
        for(int i=0;i<2;i++){
            int x=i==0?11:216;
            if(menu instanceof ReceiverMenu){
                if(i==0){bolt(g,16,193);continue;}
                bolt(g,221,122);bolt(g,221,162);
                for(int j=0;j<4;j++)g.fill(217,133+j*6,229,136+j*6,FRAME);
                continue;
            }
            bolt(g,x+3,119);bolt(g,x+3,192);
            for(int j=0;j<7;j++){
                int y=134+j*7;g.fill(x,y+1,x+13,y+4,edge);g.fill(x,y,x+13,y+3,FRAME);
            }
        }
        for(var slot:menu.slots)socket(g,slot.x,slot.y,slot.container==pack?0xff2b3539:DARK);
    }
    void socket(GuiGraphics g,int x,int y,int fill){
        g.fill(x-1,y-1,x+17,y+17,FRAME);g.fill(x,y,x+17,y+17,edge);g.fill(x,y,x+16,y+16,fill);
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
        super.render(g,x,y,partial);renderTooltip(g,x,y);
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
        addRenderableWidget(new Key(leftPos+x,topPos+y,w,h,action,label,enabled,color));
    }
    final class Key extends Button {
        private final Supplier<String> label;
        private final BooleanSupplier enabled;
        private final int tint;
        Key(int x,int y,int w,int h,IntSupplier action,Supplier<String> label,BooleanSupplier enabled,int tint){
            super(x,y,w,h,Component.literal(label.get()),b->send(action.getAsInt()),DEFAULT_NARRATION);
            this.label=label;this.enabled=enabled;this.tint=tint;
        }
        @Override public void renderWidget(GuiGraphics g,int x,int y,float partial){
            active=enabled.getAsBoolean();
            String s=label.get();
            if(!getMessage().getString().equals(s))setMessage(Component.literal(s));
            boolean high=active && isHoveredOrFocused();
            int left=getX(),top=getY();
            pad(g,left,top,width,height,high?tint:active?0xff283134:0xff22282d,high?PAPER:active?tint:0xff4f5a5d);
            int size=font.width(s);
            writing(g,s,left+Math.max(3,(width-size)/2),top+(height-8)/2,width-5,high?INK:active?tint:0xff8a9192);
        }
    }
}
