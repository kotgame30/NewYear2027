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
    private final int accent;
    private final Dials brass;
    private final ResourceLocation panel;
    private Page built;
    private int confirm=-1, ticks;
    private final net.minecraft.world.item.ItemStack jumper=AccessMenu.jumper();
    private final int[] tracks=new int[12];
    private final long[] turned=new long[12];

    private boolean carrying(){
        return minecraft!=null && minecraft.player!=null && minecraft.player.getMainHandItem().is(jumper.getItem());
    }

    @SubscribeEvent public static void register(RegisterMenuScreensEvent e) {
        e.register(FrostBases.ACCESS.get(),AccessScreen::new);
    }
    private AccessScreen(AccessMenu menu,Inventory inv,Component title) {
        super(menu,inv,title);
        imageWidth=280; imageHeight=218;
        brass=Dials.of(menu.series);
        panel=brass.art("lock");
        accent=brass.highlight;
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
        Dials.line(g,font,s,x,y,width,col,true);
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
        addRenderableWidget(Handbook.ribbon(this));
        built=menu.page();
        java.util.Arrays.fill(tracks,0);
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
            case BACK -> t("back"); case ERASE -> "←"; case APPLY -> "Ввод";
            case REVERSE -> v(HINGE)==0?"Петли  ◀":"Петли  ▶";
            case LINK_FRAME -> "Связать с рамкой";
            case KNOCK -> t("knock."+v(RHYTHM));
            case FACADE -> v(OPEN)>0?t("close_first"):menu.type==PowerType.SECRET?
                t("facade",t("skin."+v(STYLE))):t("finish."+v(STYLE))+" ›";
            case START -> v(RETRY_IN)>0?t("wait",v(RETRY_IN)):carrying()?t("start"):"Нет модуля";
            case RELEASE -> t(v(OPEN)>0?"close":"open");
            default -> t("rotate",id-TURN+1);
        };
    }
    private boolean available(int id) {
        if (id==PREV || id==NEXT) return menu.names.size()>1;
        if (id>=SHORT && id<=REVOKE) return !menu.names.isEmpty() && (id!=REVOKE || v(REMAIN)!=0);
        if (id==FACADE || id==KNOCK || id==REVERSE || id==LINK_FRAME) return v(OPEN)==0;
        if (id==START) return v(RETRY_IN)==0 && carrying() && ready();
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
        Dials.back(g,panel,0,0,imageWidth,imageHeight);
        label(g,title.getString(),38,16,197,PAPER);
        String foot="",detail="";
        switch(menu.page()) {
            case MANAGE -> {
                boolean electric=menu.type.electric();
                brass.bulb(g,31,46,electric?ready()?Dials.GREEN:Dials.RED:Dials.AMBER);
                label(g,!electric?"Ручной засов":t(ready()?"powered":"unpowered"),40,42,100,electric && !ready()?RED:GREEN);
                label(g,t("personal"),24,59,119,accent);
                brass.slip(g,46,71,188,20);
                label(g,menu.names.isEmpty()?"Нужен игрок в 10 блоках":selected()+"  ·  "+duration(),50,77,179,0xff402f21);
                rule(g,117);
                foot=t(menu.type!=PowerType.SECRET?"single":v(RHYTHM)==7?"frame_tip":v(RHYTHM)>0?"knock_tip":"feather_tip");
                detail=t(menu.type==PowerType.SECRET?"cover_hint":"finish_hint");
            }
            case KEYPAD,PROGRAM,REPEAT -> {
                boolean keypad=menu.page()==KEYPAD;
                // Only the number of accepted digits is sent to this screen.
                g.fill(27,40,138,63,INK);
                for(int i=0;i<4;i++){
                    brass.bulb(g,41+27*i,50,i<v(DIGITS)?Dials.GREEN:Dials.OFF);
                    g.fill(36+27*i,57,47+27*i,58,i<v(DIGITS)?GREEN:0xff546162);
                }
                label(g,keypad && v(PROGRAMMED)==0?"Код отключён":t(keypad?"enter":menu.page()==PROGRAM?"new":"repeat"),145,47,112,PAPER);
                String help="Четыре цифры и «Ввод». Можно с клавиатуры.";
                if (keypad) {
                    boolean module=carrying();
                    brass.slip(g,146,69,110,58);
                    brass.slot(g,151,76,20,20,module?2:0);
                    g.renderFakeItem(jumper,153,78);
                    label(g,"Перемычка",173,77,78,0xff874623);
                    label(g,module?"В руке":"Нужна в руке",173,88,78,module?0xff205440:0xff9a3925);
                    label(g,t("one_pass"),149,107,104,0xff352e24);
                    foot=!ready()?t("unpowered"):v(BLOCKED)>0?t("wait",v(BLOCKED)):
                        module && v(RETRY_IN)==0?"Вставь модуль и соедини дорожки.":
                        v(PROGRAMMED)>0?help:"Для обхода возьми «Перемычку».";
                    detail=module?t("risk"):v(PROGRAMMED)>0?"Для обхода нужен модуль «Перемычка».":"Снова нажми ею на запертую дверь.";
                } else {
                    label(g,t("four"),144,77,113,PAPER);
                    label(g,t("secret"),144,101,113,PALE);
                    foot=t("private"); detail=help;
                }
            }
            case RELAY -> {
                label(g,"Нажатие поворачивает звено вправо",20,41,240,accent);
                g.fill(16,75,27,80,COPPER); g.fill(167,145,176,150,GREEN);
                brass.bulb(g,19,77,v(TRACE)!=0?Dials.GREEN:Dials.AMBER);
                brass.bulb(g,174,147,Dials.OFF);
                label(g,t("source"),15,49,56,COPPER);
                label(g,t("finish"),135,166,45,GREEN);
                label(g,t("moves"),179,68,76,PALE);
                brass.counter(g,font,Integer.toString(v(TURNS)),187,82,60,v(TURNS)<4);
                label(g,"Секунды",179,109,76,PALE);
                brass.counter(g,font,Integer.toString(v(TIME)),187,123,60,v(TIME)<10);
                brass.bulb(g,217,152,v(TIME)<10 || v(TURNS)<4?Dials.RED:Dials.GREEN);
                foot=v(TRACE)==0?"Поверни верхнее левое звено ко входу.":"Веди зелёную дорожку к выходу.";
                detail=t("interrupt");
            }
            case REMOTE -> {
                label(g,t("wired"),20,46,240,accent);
                if (menu.names.isEmpty()) label(g,t("no_gates"),30,93,220,PAPER);
                else {
                    label(g,(v(SELECTED)+1)+" / "+menu.names.size(),30,64,220,PALE);
                    brass.slip(g,54,78,172,20);
                    label(g,t("label."+v(LABEL))+"  ·  "+mark(v(STAMP)),58,84,164,0xff402e21);
                    brass.bulb(g,94,109,v(TARGET)==0?Dials.RED:v(OPEN)>0?Dials.GREEN:Dials.AMBER);
                    label(g,t(v(TARGET)==0?"lost":v(OPEN)>0?"opened":"closed"),102,105,86,v(TARGET)==0?RED:GREEN);
                }
                foot=t("circuit"); detail=t("private");
            }
        }
        int note=v(NOTE);
        label(g,note>0?t("note."+note):foot,19,182,242,note>0?COPPER:accent);
        label(g,detail,19,195,242,PALE);
        g.pose().popPose();
    }
    private void track(GuiGraphics g,int i,int x,int y,boolean hot) {
        boolean charged=(v(TRACE)&(1<<i))!=0;
        int col=charged?GREEN:COPPER;
        brass.part(g,x,y,218,79,35,35);
        if(hot)g.fill(x+5,y+5,x+30,y+30,0x33ffeeae);
        int mask=menu.track(i);
        // A quarter-turn follows the acknowledged contact. No prediction of
        // a move, the solution or whether a pending rotation will be accepted.
        long now=net.minecraft.Util.getMillis();
        if(mask!=tracks[i]){
            turned[i]=tracks[i]==0?0:now;
            tracks[i]=mask;
        }
        float travel=1-Math.clamp((now-turned[i])/118f,0f,1f);
        if(travel>0){
            g.pose().pushPose();
            g.pose().translate(x+17.5f,y+17.5f,0);
            g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(-90*travel*travel));
            g.pose().translate(-x-17.5f,-y-17.5f,0);
        }
        for (int d=0;d<4;d++) if ((mask&(1<<d))!=0) {
            int a=x+(d==2?0:14),b=y+(d==3?0:14),c=x+(d==0?35:21),e=y+(d==1?35:21);
            g.fill(a,b,c,e,0xff784d2d);
            g.fill(a+(d%2),b+(1-d%2),c-(d%2),e-(1-d%2),col);
        }
        if(travel>0)g.pose().popPose();
        brass.bulb(g,x+17,y+17,charged?Dials.GREEN:Dials.OFF);
        if(hot){
            // Short ticks show the clockwise turn's destination contacts.
            for(int d=0;d<4;d++)if((mask&(1<<d))!=0){
                int dx=d==3?14:d==1?-14:0,dy=d==0?14:d==2?-14:0;
                g.fill(x+16+dx,y+16+dy,x+19+dx,y+19+dy,0xfffff8ba);
            }
        }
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
            if(id>=0 && id<=9){brass.digit(g,font,id,x,y,active,hot);return;}
            boolean state=id==RELEASE && v(TARGET)>0 && v(OPEN)>0 || id==ALWAYS && v(REMAIN)<0;
            boolean caution=id<0 || id==confirm || id==REVOKE;
            y+=brass.key(g,x,y,w,h,active,hot,state,caution);
            String s=caption(id);
            if(!s.equals(getMessage().getString()))setMessage(Component.literal(s));
            int pad=0;
            if(id==RELEASE){
                brass.toggle(g,x+9,y+5,state);
                pad=22;
            }else if(id==START){
                brass.bulb(g,x+12,y+13,active?Dials.AMBER:Dials.RED);
                pad=14;
            }
            Dials.rows(g,font,s,x+pad+4,y+1,w-pad-8,h-3,!active?0xff9fa9aa:hot?accent:PAPER,true);
        }
    }
}
