package frostbases.client;

import frostbases.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import static frostbases.AccessMenu.*;
import static frostbases.AccessMenu.Dial.*;
import static frostbases.AccessMenu.Page.*;

@EventBusSubscriber(modid=FrostBases.ID,value=Dist.CLIENT)
public final class AccessScreen extends AbstractContainerScreen<AccessMenu> {
    private static final int PAPER=0xfffff1d7, INK=0xff12151b, PALE=0xffb5c5c6, GREEN=0xffabef96,
        RED=0xffffa281, COPPER=0xffffbc67;
    private static final int PITCH=35;
    private final int accent,base;
    private final ResourceLocation panel;
    private Page built;
    private int confirm=-1, ticks;

    @SubscribeEvent public static void register(RegisterMenuScreensEvent e) {
        e.register(FrostBases.ACCESS.get(),AccessScreen::new);
    }
    private AccessScreen(AccessMenu menu,Inventory inv,Component title) {
        super(menu,inv,title);
        imageWidth=280; imageHeight=218;
        panel=ResourceLocation.fromNamespaceAndPath(FrostBases.ID,"textures/gui/access/"+menu.series.getSerializedName()+".png");
        accent=switch(menu.series) { case STANDARD->0xffffd477; case DESPICABLE->0xffffce46; case PHINEAS->0xff68efdf; };
        base=switch(menu.series) { case STANDARD->0xff465042; case DESPICABLE->0xff314f7b; case PHINEAS->0xff674474; };
    }
    private static String t(String id,Object... args) { return Component.translatable("door.frostbases."+id,args).getString(); }
    private int v(Dial d) { return menu.read(d); }
    private boolean ready() { return v(LIT)>0; }
    private String selected() {
        int i=v(SELECTED);
        return i>=0 && i<menu.names.size()?menu.names.get(i):"";
    }
    private String duration() {
        int n=v(REMAIN);
        return n==0?t("none"):n<0?t("always"):n>=60?t("minutes",(n+59)/60):t("seconds",n);
    }
    private void label(GuiGraphics g,String s,int x,int y,int width,int col) {
        if (s.isEmpty()) return;
        float scale=Math.min(1,(float)width/font.width(s));
        g.pose().pushPose();
        g.pose().translate(x+(width-font.width(s)*scale)/2,y+(1-scale)*4,0);
        g.pose().scale(scale,scale,1);
        g.drawString(font,s,0,0,col,false);
        g.pose().popPose();
    }
    private void push(int id) {
        if (id==-1) { onClose(); return; }
        if ((id==REKEY || id==CLEAR) && confirm!=id) { confirm=id; ticks=50; return; }
        confirm=-1;
        if (minecraft!=null && minecraft.gameMode!=null)
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId,id);
    }
    private void button(int id,int x,int y,int w,int h) { addRenderableWidget(new Key(id,x,y,w,h)); }
    @Override protected void init() {
        super.init();
        buttons();
    }
    @Override protected void containerTick() {
        super.containerTick();
        if (built!=menu.page()) buttons();
        if (ticks>0 && --ticks==0) confirm=-1;
    }
    private void buttons() {
        clearWidgets();
        built=menu.page();
        confirm=-1;
        button(-1,246,10,20,19);
        switch(built) {
            case MANAGE -> {
                button(NAME,146,37,110,18);
                if(menu.type==PowerType.LOCK)button(REVERSE,146,55,110,15);
                if(menu.type==PowerType.SECRET)button(LINK_FRAME,146,55,110,15);
                button(PREV,23,71,22,20); button(NEXT,235,71,22,20);
                button(SHORT,23,94,53,20); button(LONG,78,94,53,20);
                button(ALWAYS,133,94,67,20); button(REVOKE,202,94,55,20);
                button(ISSUE,23,122,113,21); button(REKEY,139,122,118,21);
                if (menu.type.electric()) {
                    button(SET,23,146,79,21); button(CLEAR,105,146,73,21); button(FACADE,181,146,76,21);
                } else if (menu.type==PowerType.SECRET) {
                    button(FACADE,23,146,132,21); button(KNOCK,158,146,99,21);
                } else button(FACADE,23,146,234,21);
            }
            case KEYPAD, PROGRAM, REPEAT -> {
                for (int i=1;i<=9;i++) button(i,27+38*((i-1)%3),68+25*((i-1)/3),35,23);
                button(ERASE,27,143,35,23); button(0,65,143,35,23); button(APPLY,103,143,35,23);
                if (built==KEYPAD) button(START,149,139,105,27);
                else button(BACK,149,139,105,27);
            }
            case RELAY -> {
                for (int i=0;i<12;i++) button(TURN+i,27+i%4*PITCH,60+i/4*PITCH,PITCH,PITCH);
            }
            case REMOTE -> {
                button(PREV,23,82,27,29); button(NEXT,230,82,27,29);
                button(RELEASE,67,129,146,32);
            }
        }
        setFocused(null);
    }
    @Override public boolean keyPressed(int key,int scan,int mods) {
        if (built==KEYPAD || built==PROGRAM || built==REPEAT) {
            if (key>=48 && key<=57) { push(key-48); return true; }
            if (key>=320 && key<=329) { push(key-320); return true; }
            if (key==257 || key==335) { push(APPLY); return true; }
            if (key==259) { push(ERASE); return true; }
        }
        return super.keyPressed(key,scan,mods);
    }
    private String caption(int id) {
        if (id<0) return "×";
        if (id<10) return ""+id;
        if (id==confirm) return t("confirm");
        return switch(id) {
            case PREV -> "◀"; case NEXT -> "▶";
            case SHORT -> t("minutes",v(SHORT_TIME)); case LONG -> t("minutes",v(LONG_TIME));
            case ALWAYS -> t("always"); case REVOKE -> t("revoke");
            case NAME -> t("label."+v(LABEL))+"  ·  "+mark(v(STAMP)); case ISSUE -> t("issue"); case REKEY -> t("rekey");
            case SET -> t(v(PROGRAMMED)==0?"code_new":"code_edit"); case CLEAR -> t("clear");
            case BACK -> t("back"); case ERASE -> "←"; case APPLY -> "OK";
            case REVERSE -> v(HINGE)==0?"Петли  ◀":"Петли  ▶";
            case LINK_FRAME -> "Связать с рамкой";
            case KNOCK -> t("knock."+v(RHYTHM));
            case FACADE -> v(OPEN)>0?t("close_first"):menu.type==PowerType.SECRET?
                t("facade",t("skin."+v(STYLE))):t("finish."+v(STYLE))+" ›";
            case START -> v(RETRY_IN)>0?t("wait",v(RETRY_IN)):t("start");
            case RELEASE -> t(v(OPEN)>0?"close":"open");
            default -> t("rotate",id-TURN+1);
        };
    }
    private boolean available(int id) {
        if (id==PREV || id==NEXT) return menu.names.size()>1;
        if (id>=SHORT && id<=REVOKE) return !menu.names.isEmpty() && (id!=REVOKE || v(REMAIN)!=0);
        if (id==FACADE || id==KNOCK || id==REVERSE || id==LINK_FRAME) return v(OPEN)==0;
        if (id==START) return v(RETRY_IN)==0;
        if (id==RELEASE) return v(TARGET)>0;
        if (id==SET || id==CLEAR) return ready() && (id!=CLEAR || v(PROGRAMMED)>0);
        if (id>=0 && id<10 || id==APPLY || id==ERASE) {
            if (built==KEYPAD && (v(PROGRAMMED)==0 || v(BLOCKED)>0)) return false;
            return id==APPLY?v(DIGITS)==4:id==ERASE?v(DIGITS)>0:v(DIGITS)<4;
        }
        return true;
    }
    @Override protected void renderLabels(GuiGraphics g,int mx,int my) {}
    @Override public void render(GuiGraphics g,int mx,int my,float partial) {
        super.render(g,mx,my,partial);
        renderTooltip(g,mx,my);
    }
    private void rule(GuiGraphics g,int y) {
        g.fill(22,y,258,y+1,0xff12161e); g.fill(22,y+1,258,y+2,0xff515259);
    }
    @Override protected void renderBg(GuiGraphics g,float delta,int mx,int my) {
        g.pose().pushPose(); g.pose().translate(leftPos,topPos,0);
        g.blit(panel,0,0,0f,0f,imageWidth,imageHeight,imageWidth,imageHeight);
        label(g,title.getString(),38,16,197,PAPER);
        String foot="",detail="";
        switch(menu.page()) {
            case MANAGE -> {
                label(g,!menu.type.electric()?t("no_fe"):t(ready()?"powered":"unpowered"),22,42,120,ready()?GREEN:RED);
                label(g,t("personal"),24,59,119,accent);
                label(g,menu.names.isEmpty()?t("nearby"):selected()+"  ·  "+duration(),47,77,185,PAPER);
                rule(g,117);
                foot=t(menu.type!=PowerType.SECRET?"single":v(RHYTHM)==7?"frame_tip":v(RHYTHM)>0?"knock_tip":"feather_tip");
                detail=t(menu.type==PowerType.SECRET?"cover_hint":"finish_hint");
            }
            case KEYPAD,PROGRAM,REPEAT -> {
                boolean keypad=menu.page()==KEYPAD;
                String digits="● ".repeat(v(DIGITS))+"○ ".repeat(4-v(DIGITS));
                label(g,digits,27,47,111,accent);
                label(g,t(keypad?"enter":menu.page()==PROGRAM?"new":"repeat"),145,47,112,PAPER);
                if (keypad) {
                    label(g,t("module"),145,76,112,accent);
                    label(g,t("module_cost"),145,93,112,PAPER);
                    label(g,t("one_pass"),145,109,112,PALE);
                    foot=v(BLOCKED)>0?t("wait",v(BLOCKED)):v(PROGRAMMED)>0?t("pin_help"):t("not_set");
                    detail=t("risk");
                } else {
                    label(g,t("four"),144,77,113,PAPER);
                    label(g,t("secret"),144,101,113,PALE);
                    foot=t("private"); detail=t("pin_help");
                }
            }
            case RELAY -> {
                label(g,t("connect"),20,41,240,accent);
                g.fill(16,75,27,80,COPPER); g.fill(167,145,176,150,GREEN);
                label(g,t("source"),15,49,56,COPPER);
                label(g,t("finish"),135,166,45,GREEN);
                label(g,t("moves"),179,71,76,PALE);
                label(g,""+v(TURNS),179,87,76,v(TURNS)<4?RED:PAPER);
                label(g,t("clock"),179,110,76,PALE);
                label(g,t("seconds",v(TIME)),179,126,76,v(TIME)<10?RED:PAPER);
                foot=t("turn"); detail=t("interrupt");
            }
            case REMOTE -> {
                label(g,t("wired"),20,46,240,accent);
                if (menu.names.isEmpty()) label(g,t("no_gates"),30,93,220,PAPER);
                else {
                    label(g,(v(SELECTED)+1)+" / "+menu.names.size(),30,64,220,PALE);
                    label(g,t("label."+v(LABEL))+"  ·  "+mark(v(STAMP)),51,85,178,PAPER);
                    label(g,t(v(TARGET)==0?"lost":v(OPEN)>0?"opened":"closed"),51,100,178,v(TARGET)==0?RED:GREEN);
                }
                foot=t("circuit"); detail=t("private");
            }
        }
        rule(g,176);
        int note=v(NOTE);
        label(g,note>0?t("note."+note):foot,19,182,242,note>0?COPPER:accent);
        label(g,detail,19,195,242,PALE);
        g.pose().popPose();
    }
    private void track(GuiGraphics g,int i,int x,int y,boolean hot) {
        boolean charged=(v(TRACE)&(1<<i))!=0;
        int col=charged?GREEN:COPPER;
        g.fill(x,y,x+35,y+35,INK);
        g.fill(x+1,y+1,x+34,y+34,hot?accent:0xff625a50);
        g.fill(x+2,y+2,x+33,y+33,hot?base:0xff2e3439);
        g.fill(x+5,y+5,x+30,y+30,charged?0xff304435:0xff252729);
        int mask=menu.track(i);
        for (int d=0;d<4;d++) if ((mask&(1<<d))!=0) {
            int a=x+(d==2?0:14),b=y+(d==3?0:14),c=x+(d==0?35:21),e=y+(d==1?35:21);
            g.fill(a,b,c,e,0xff784d2d);
            g.fill(a+(d%2),b+(1-d%2),c-(d%2),e-(1-d%2),col);
        }
        g.fill(x+12,y+12,x+23,y+23,0xff141922);
        g.fill(x+13,y+13,x+22,y+22,col);
        g.fill(x+15,y+15,x+20,y+20,charged?0xfffaffd5:0xff594330);
        g.fill(x+6,y+6,x+8,y+8,0xff998f7d);
        g.fill(x+27,y+27,x+29,y+29,0xff998f7d);
    }
    private final class Key extends Button {
        private final int id;
        Key(int id,int x,int y,int w,int h) {
            super(leftPos+x,topPos+y,w,h,Component.literal(caption(id)),b->push(id),DEFAULT_NARRATION);
            this.id=id;
        }
        @Override protected void renderWidget(GuiGraphics g,int mx,int my,float partial) {
            int x=getX(),y=getY(),w=getWidth(),h=getHeight();
            active=available(id);
            boolean hot=active && isHoveredOrFocused();
            if (id>=TURN) { track(g,id-TURN,x,y,hot); return; }
            int face=!active?0xff252931:id==confirm && id>=0 || id<0?0xff864535:base;
            int edge=!active?0xff44464a:hot?accent:0xff938679;
            g.fill(x+1,y,x+w-1,y+h,INK);
            g.fill(x,y+1,x+w,y+h-1,INK);
            g.fill(x+1,y+1,x+w-1,y+h-1,edge);
            g.fill(x+2,y+2,x+w-2,y+h-2,face);
            g.fill(x+2,y+2,x+w-2,y+3,0x33ffffff);
            g.fill(x+2,y+h-4,x+w-2,y+h-2,0x47000000);
            String s=caption(id);
            if (!s.equals(getMessage().getString())) setMessage(Component.literal(s));
            label(g,s,x+5,y+(h-8)/2,w-10,!active?0xff929291:hot?accent:PAPER);
        }
    }
}
