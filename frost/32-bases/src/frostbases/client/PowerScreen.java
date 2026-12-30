package frostbases.client;

import frostbases.*;
import java.util.Locale;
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
import static frostbases.PowerMenu.Reading.*;
import static frostbases.PowerType.*;

/** Local faceplates. No position, machine identifier or remote switch requests on the client. */
@EventBusSubscriber(modid=FrostBases.ID, value=Dist.CLIENT)
public final class PowerScreen extends AbstractContainerScreen<PowerMenu> {
    private static final int PAPER=0xffffeed2, MUTED=0xffbbc5c5, INK=0xff11151b, ON=0xffb5e78a,
        RED=0xffff9576, GOLD=0xffffc262;
    private static final PowerMenu.Reading[] CONTACT_FLOW={WEST,TOP,EAST};
    private static final String[] NAMES={"left","top","right"};
    private final ResourceLocation panel;
    private static final ResourceLocation SIGNALS=art("signals");
    private final int accent;
    private final Dials brass;
    private final Dials.Hand[] hands={new Dials.Hand(),new Dials.Hand(),new Dials.Hand()};
    private boolean readingLoads;
    private int pointerX,pointerY;
    private String detail;
    private boolean plateText;
    private final Dials.Reading reading=new Dials.Reading();
    private void page(boolean second) {
        readingLoads=second;
        for (var w:children()) if (w instanceof Switch button && button.index>=0)
            button.active=button.visible=!readingLoads;
    }
    private static ResourceLocation art(String stem) {
        return ResourceLocation.fromNamespaceAndPath(FrostBases.ID,"textures/gui/power/"+stem+".png");
    }
    @SubscribeEvent public static void register(RegisterMenuScreensEvent event) {
        event.register(FrostBases.INSTRUMENT.get(), PowerScreen::new);
    }
    private PowerScreen(PowerMenu menu, Inventory inv, Component title) {
        super(menu,inv,title);
        imageWidth=264;
        imageHeight=menu.type.engine() ? 220 : 176;
        brass=Dials.of(menu.series);
        panel=brass.art(menu.type.engine()?"engine":"power");
        accent=brass.highlight;
    }

    private int v(PowerMenu.Reading key) { return menu.read(key); }
    private boolean armed() { return v(ENABLED)!=0; }
    private boolean shared() { return v(PRIVATE)==0; }
    private boolean closed(int i) { return (v(CONTACTS) & 1<<i)!=0; }
    private boolean wired(int i) { return (v(BRANCHES) & 1<<i)!=0; }
    private static String t(String key, Object... args) {
        return Component.translatable("power.frostbases."+key,args).getString();
    }
    private static String num(int n) { return String.format(Locale.ROOT,"%,d",n).replace(',', ' '); }
    private static String signed(int n) { return n>0 ? "+"+num(n) : num(n); }
    private static String percent(int a,int b) {
        if (b<=0 || a==0) return "0%";
        return a<b && (long)a*100<b ? "<1%" : (100L*a/b)+"%";
    }
    private String estimate() {
        if (!shared()) return t("private_tip");
        if (menu.type.storage() && !armed()) return t("battery_detached");
        if (v(TOTAL)==0) return t("none");
        int rate=v(NET_TENTHS);
        if(rate>0){
            int remaining=Math.max(0,v(TOTAL)-v(LEFT));
            return remaining==0?t("state.full"):t("charge_forecast",duration(remaining,rate));
        }
        if(rate==0)return v(LEFT)==0?t("state.empty"):
            v(RESERVED)>0 && v(USABLE)==0?t("reserve_active"):
            v(DEFICIT)>0?t("deficit",v(DEFICIT)):t("steady_forecast");
        if(v(RESERVED)>0) return v(USABLE)>0?
            t("reserve_forecast",duration(v(USABLE),-rate)):
            v(LEFT)>0?t("reserve_active_time",duration(v(LEFT),-rate)):t("state.empty");
        return v(LEFT)==0?t("state.empty"):t("autonomy",duration(v(LEFT),-rate));
    }
    private String duration(int fe,int rateTenths){
        long secs=Math.max(0,10L*fe/Math.max(1,rateTenths)/20);
        long mins=secs/60;
        return mins>=60?t("hours",mins/60,mins%60):mins>0?t("minutes",mins):t("forecast_seconds",secs);
    }
    private String trend(){
        int rate=v(NET_TENTHS);
        return (rate>0?"+":"")+String.format(Locale.ROOT,"%.1f",rate/10d).replace('.',',')+" FE/т";
    }
    private String hint() { return t("hint."+menu.state().name().toLowerCase(Locale.ROOT)); }
    private int signal() {
        return switch(menu.state()) {
            case OFF, CLOSED, SOURCE_OFF -> 3;
            case UNPLUGGED, ISOLATED, NO_SOURCE -> 1;
            case JAMMED, SHELTERED, TURN_HANDLE, COVERED, NIGHT, NO_FUEL, EMPTY, LOW, INSUFFICIENT, OVERSIZE -> 2;
            default -> 0;
        };
    }
    private void text(GuiGraphics g,String value,int x,int y,int max,int color,boolean center) {
        int start=center?x-max/2:x;
        if(plateText && pointerX>=start && pointerX<start+max && pointerY>=y && pointerY<y+9 && font.width(value)>max)detail=value;
        Dials.line(g,font,value,start,y,max,color,center);
    }
    private void label(GuiGraphics g,String s,int x,int y,int w,int color) { text(g,s,x,y,w,color,false); }
    private void middle(GuiGraphics g,String s,int x,int y,int w,int color) { text(g,s,x,y,w,color,true); }
    private void bar(GuiGraphics g,int x,int y,int w,int value,int total,int color) {
        brass.bar(g,x,y,w,10,value,total,color);
    }
    /** The amber section is the configured protected floor, even when it is
     * currently empty. The threshold is continuous rather than rounded to one
     * whole segment; the color of actual charge above it remains the usual green. */
    private void batteryReserveBar(GuiGraphics g,int x,int y,int w,int value,int total,int mode) {
        if(total<=0||mode<=0){bar(g,x,y,w,value,total,armed()?ON:MUTED);return;}
        int span=w-3, parts=25, left=x+2;
        int floor=left+(int)Math.round(span*Math.clamp(mode/4.0,0,1));
        int current=left+(int)Math.round(span*Math.clamp((double)value/total,0,1));
        g.fill(x,y,x+w,y+10,INK);
        for(int i=0;i<parts;i++){
            int a=left+i*span/parts,b=x+1+(i+1)*span/parts;
            if(b<=a)continue;
            g.fill(a,y+2,b,y+8,0xff39434a);
            int reserveEnd=Math.min(b,floor);
            if(reserveEnd>a)g.fill(a,y+2,reserveEnd,y+8,0xff60482d);
            int filled=Math.min(b,current);
            if(filled>a){
                int goldEnd=Math.min(filled,floor);
                if(goldEnd>a)g.fill(a,y+2,goldEnd,y+8,armed()?GOLD:0xffb49b73);
                int regularStart=Math.max(a,floor);
                if(filled>regularStart)g.fill(regularStart,y+2,filled,y+8,armed()?ON:MUTED);
                g.fill(a,y+2,filled,y+3,0x66ffffff);
            }
            g.fill(a,y+7,b,y+8,0x48000000);
        }
        if(floor>left&&floor<x+w-1){
            // High-contrast marker continues through the gap between segments.
            g.fill(floor,y+1,floor+1,y+9,PAPER);
        }
    }
    private void status(GuiGraphics g,int x,int width) {
        int index=signal();
        g.blit(SIGNALS,x,40,index*16f,0f,16,16,64,16);
        label(g,Component.translatable(PowerMenu.stateKey(menu.state())).getString(),x+18,44,width-18,
            index==0 ? ON : index==1 ? MUTED : index==2 ? GOLD : RED);
    }
    private void needle(GuiGraphics g,int x,int y,int n,int total) {
        brass.needle(g,x,y,7,hands[x<100?0:1].read(Dials.ratio(n,total)));
    }

    @Override protected void init() {
        super.init();
        addRenderableWidget(new Switch(-1,226,11,19,19));
        addRenderableWidget(new Switch(-2,159,11,62,19));
        if (menu.type.engine()) {
            addRenderableWidget(new Switch(0,164,58,77,26));
            addRenderableWidget(new Switch(7,164,113,77,14));
        }
        if (menu.type==INLET) {
            addRenderableWidget(new Switch(5,27,134,119,22));
            addRenderableWidget(new Switch(6,23,99,216,22));
        }
        if (menu.type==METER) addRenderableWidget(new Switch(5,24,134,95,22));
        if (menu.type.storage()) addRenderableWidget(new Switch(7,24,134,119,22));
        if (menu.type.storage() || menu.type.ambient() || menu.type==CRANK || menu.type==LAMP || menu.type==INLET) addRenderableWidget(new Switch(0,155,134,79,22));
        if (menu.type==DISTRIBUTOR)
            for (int i=0;i<3;i++) addRenderableWidget(new Switch(i+1,21+76*i,60,70,43));
        page(readingLoads);
    }
    @Override protected void renderLabels(GuiGraphics g,int mx,int my) {}
    static void units(GuiGraphics g,net.minecraft.client.gui.Font font,int mx,int my){
        g.renderComponentTooltip(font,java.util.List.of(
            Component.literal("FE — единица энергии").withStyle(net.minecraft.ChatFormatting.GOLD),
            Component.literal("FE/т — сколько за один такт."),
            Component.literal("Обычно в секунде 20 тактов."),
            Component.literal("Сравни выработку с расходом."),
            Component.literal("Избыток зарядит батарею.").withStyle(net.minecraft.ChatFormatting.GREEN)
        ),mx,my);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial) {
        detail=null;pointerX=mx-leftPos;pointerY=my-topPos;
        super.render(g,mx,my,partial);
        renderTooltip(g,mx,my);
        if(!reading.ready(mx,my))return;
        if(detail!=null){
            g.renderTooltip(font,font.split(Component.literal(detail),Math.min(width-35,220)),mx,my);
            return;
        }
        if(isHovering(50,9,105,24,mx,my) || readingLoads && !menu.type.engine() && isHovering(118,41,123,12,mx,my))
            units(g,font,mx,my);
        if (menu.type.engine() && isHovering(19,55,25,26,mx,my) && !menu.getSlot(0).hasItem())
            g.renderTooltip(font,Component.literal(t("fuel_tip")),mx,my);
        if(!readingLoads && menu.type.engine() && isHovering(164,113,77,14,mx,my))
            g.renderComponentTooltip(font,java.util.List.of(Component.literal(t("economy_help")),Component.literal(t("economy_fallback"))),mx,my);
        if(!readingLoads && menu.type.storage() && (isHovering(24,134,119,22,mx,my) || v(RESERVE_MODE)>0 && isHovering(22,75,220,10,mx,my)))
            g.renderComponentTooltip(font,java.util.List.of(Component.literal(t("reserve_help")),Component.literal(t("reserve_external"))),mx,my);
        if(!readingLoads && menu.type.storage() && isHovering(23,110,218,14,mx,my))
            g.renderComponentTooltip(font,java.util.List.of(Component.literal(t("battery_network_help")),Component.literal(t("battery_network_help_local"))),mx,my);
        if (!readingLoads && menu.type==METER && isHovering(20,103,219,16,mx,my))
            g.renderTooltip(font,Component.literal("Оценка запаса при отключении источников"),mx,my);
        if(!readingLoads && menu.type==METER && shared() && isHovering(20,58,224,28,mx,my))
            g.renderTooltip(font,font.split(Component.literal("Шкала общая для трёх стрелок. Самый большой поток задаёт её предел. Показания рядом даны в FE за такт."),205),mx,my);
        if(menu.type.engine() && (isHovering(16,129,26,26,mx,my) || isHovering(222,129,26,26,mx,my)))
            g.renderTooltip(font,Component.literal(mx<leftPos+132?"Остаток топлива в топке":"Мощность на выходе"),mx,my);
    }
    @Override protected void renderBg(GuiGraphics g,float partial,int mx,int my) {
        plateText=true;
        g.pose().pushPose();
        g.pose().translate(leftPos,topPos,0);
        Dials.back(g,panel,0,0,imageWidth,imageHeight);
        label(g,readingLoads?"Моя линия":title.getString(),52,12,103,PAPER);
        label(g,readingLoads?(menu.type.engine()?"Есть / нужно · FE/т":"Баланс питания"):t("head."+menu.type.id()),52,22,103,accent);
        if(menu.type.engine())brass.bar(g,18,115,142,10,v(FLOW),v(RATE_OUT),ON);
        if (readingLoads) ledger(g,mx-leftPos,my-topPos);
        else switch (menu.type) {
            case GENERATOR, TURBO -> generator(g);
            case CELL, BATTERY, BANK -> battery(g);
            case DISTRIBUTOR -> distributor(g);
            case SOLAR, WIND, CRANK -> auxiliary(g);
            case METER -> meter(g);
            case INLET -> inlet(g);
            case LAMP -> lamp(g);
            default -> {}
        }
        g.pose().popPose();
        plateText=false;
    }
    private String coreSupply(){
        return "Резерв ядра · "+v(CORE_DRAW)+" FE/т · ≈ "+(v(CORE_LEFT)/Math.max(1,20*v(CORE_DRAW)))+" с";
    }
    private void ledger(GuiGraphics g,int mx,int my) {
        boolean engine=menu.type.engine();
        if(engine){
            // Preserve the actual fuel slot and player inventory on both pages.
            middle(g,t("coal"),31,44,28,MUTED);
            needle(g,29,142,v(LEVEL),v(MAX));needle(g,235,142,v(FLOW),v(RATE_OUT));
            g.fill(46,39,243,115,0xff1a2327);
        }
        if (!shared()) {
            if(engine){
                middle(g,t("private"),144,55,186,PAPER);
                middle(g,"Отдели свой провод от чужой сети.",144,77,187,MUTED);
                middle(g,"Проверь стык тестером.",144,92,181,accent);return;
            }
            middle(g,t("private"),132,62,215,PAPER);
            middle(g,"Отдели свой провод от чужой сети.",132,81,215,MUTED);
            middle(g,"Тестер покажет твои контакты.",132,103,215,accent);
            middle(g,"Чужие показания закрыты.",132,141,215,MUTED);
            return;
        }
        if(!engine){
            label(g,"Куда уходит ток",23,43,105,accent);
            label(g,"Есть / нужно · FE за такт",119,43,121,MUTED);
        }
        int x0=engine?48:21,bar=engine?132:105,length=engine?37:67;
        int peak=1;
        String help=null;
        for(var group:PowerMenu.LOADS_SHOWN)peak=Math.max(peak,menu.load(group,false));
        for(var group:PowerMenu.LOADS_SHOWN){
            int need=menu.load(group,false),paid=menu.load(group,true);
            int k=group.ordinal(),y=engine?41+k*10:55+k*11;
            int color=need==0?MUTED:paid<need?RED:ON;
            if(mx>=x0 && mx<243 && my>=y-1 && my<y+10){
                help=switch(group){
                    case LIGHTS -> "Включённые лампы";
                    case DOORS -> "Замки, шлюзы и пульты";
                    case ALARM -> "Датчики, рупоры, реле и пост охраны";
                    case CAMERAS -> "Объективы, перископы и видеопосты";
                    case DEFENCE -> "Снегомёт, колба, затвор и печать";
                    case WORKSHOP -> "Заряд ядра и внешние машины";
                };
                g.fill(x0,y-1,243,y+9,0x4466bd95);
            } else if((k&1)==0)g.fill(x0,y-1,243,y+9,0x14e3e1cb);
            label(g,group.label,x0+3,y,78,need==0?MUTED:PAPER);
            g.fill(bar,y+1,bar+length+2,y+7,INK);
            int request=(int)Math.ceil((double)length*need/peak);
            if(request>0)g.fill(bar+1,y+2,bar+1+request,y+6,0xffa43e2f);
            int delivered=(int)Math.ceil((double)length*paid/peak);
            if(delivered>0)g.fill(bar+1,y+2,bar+1+delivered,y+6,paid<need?GOLD:ON);
            middle(g,num(paid)+" / "+num(need),209,y,61,color);
        }
        if(engine){
            String line=v(DEFICIT)>0?"Не хватает "+num(v(DEFICIT))+" FE/т":
                "Приход "+num(v(MADE))+"  ·  расход "+num(v(USED))+"  ·  запас "+signed(v(BALANCE));
            if(v(CORE_DRAW)>0)line=coreSupply();
            if(v(TOTAL)==0 && v(DEMAND)==0 && v(MADE)==0)line="Проверь выход слева или сзади";
            if(mx>=219 && mx<250 && my>=127 && my<=157 && v(TOTAL)>0)line=estimate();
            middle(g,help==null?line:help,131,105,220,help!=null?PAPER:v(DEFICIT)>0?RED:accent);
            return;
        }
        label(g,"Приход "+num(v(MADE))+"  ·  расход "+num(v(USED)),23,133,129,PAPER);
        label(g,t("net_average",trend()),153,133,90,v(NET_TENTHS)<0?GOLD:ON);
        if(help!=null){middle(g,help,132,147,218,accent);return;}
        if(v(CORE_DRAW)>0){middle(g,coreSupply(),132,147,218,GOLD);return;}
        middle(g,v(DEFICIT)>0?"Не хватает "+num(v(DEFICIT))+" FE/т · отключи часть приборов":
            v(TOTAL)==0?"Без источника эта линия погаснет":estimate(),132,147,218,v(DEFICIT)>0?RED:accent);
    }
    private void generator(GuiGraphics g) {
        int output=v(FLOW), level=v(LEVEL);
        middle(g,t("coal"),31,44,28,MUTED);
        status(g,49,116);
        middle(g,t("rates",output,v(RATE_OUT)),203,44,78,accent);
        label(g,t("portion",percent(level,v(MAX))),51,60,106,PAPER);
        bar(g,51,73,104,level,v(MAX),GOLD);
        boolean empty=menu.getSlot(0).getItem().isEmpty() && level==0;
        String first=empty ? t(armed() ? "fuel_empty":"fuel_start") : !armed() ? t("fuel_idle") :
            menu.state()==PowerNode.State.RUNNING ?
                t(v(BALANCE)<=0?"fuel_service":v(LIT)>0?"fuel_active":"fuel_storage") : hint();
        String second=empty ? t("fuel_tip") : menu.state()==PowerNode.State.UNPLUGGED || !armed() ?
            t("fuel_ports") : t("fuel_can",num(level));
        g.fill(22,87,242,88,0xff485056);
        middle(g,first,132,91,218,PAPER);
        if(v(ENGINE_PAUSED)!=0)second=t("economy_wait");
        else if(v(FUEL_ENERGY)>0 && v(FLOW)>0)
            second=t("fuel_forecast",duration(v(FUEL_ENERGY),v(FLOW)*10));
        middle(g,second,132,103,218,v(ENGINE_PAUSED)!=0?accent:MUTED);
        needle(g,29,142,level,v(MAX));
        needle(g,235,142,output,v(RATE_OUT));
    }
    private void battery(GuiGraphics g) {
        status(g,20,147);
        middle(g,t("rate",signed(v(FLOW))),204,44,78,accent);
        int reels=Math.max(5,Integer.toString(v(MAX)).length());
        int spacing=Math.min(11,83/reels);
        String reading=Integer.toString(v(LEVEL));
        String digits="0".repeat(Math.max(0,reels-reading.length()))+reading;
        brass.counter(g,font,digits,23,56,spacing*reels,false);
        label(g,"из "+num(v(MAX))+" FE",28+spacing*reels,61,163-spacing*reels,PAPER);
        middle(g,percent(v(LEVEL),v(MAX)),220,62,46,accent);
        batteryReserveBar(g,22,75,220,v(LEVEL),v(MAX),v(RESERVE_MODE));
        label(g,t("battery_rates",v(RATE_IN),v(RATE_OUT)),23,89,218,MUTED);
        String note=!armed()?t("battery_keep"):menu.state()==PowerNode.State.UNPLUGGED ?
            t("port."+menu.type.id()):signal()==2 ? hint() : t("battery_move");
        label(g,v(RESERVE_MODE)>0?t("reserve_local",num(Math.min(v(LEVEL),v(MAX)*v(RESERVE_MODE)/4))):note,23,101,218,v(RESERVE_MODE)>0?GOLD:PAPER);
        middle(g,shared()?t("battery_network_forecast",estimate()):estimate(),132,112,213,accent);
    }
    private void auxiliary(GuiGraphics g) {
        boolean hand=menu.type==CRANK;
        status(g,20,147);
        middle(g,t("rate",signed(v(FLOW))),204,44,78,accent);
        int level=hand?v(LEVEL):v(POTENTIAL);
        label(g,t(hand?"total":"potential",num(level),num(v(MAX))),23,62,145,PAPER);
        middle(g,percent(level,v(MAX)),147,77,43,accent);
        bar(g,22,75,100,level,v(MAX),armed()?ON:MUTED);
        brass.gauge(g,179,56,2,hands[0].read(Dials.ratio(level,v(MAX))));
        label(g,t("port."+menu.type.id()),23,92,218,MUTED);
        label(g,signal()==2 || !armed() ? hint() : t("tip."+menu.type.id()),23,108,218,PAPER);
        middle(g,hand ? t("hold") : estimate(),89,141,121,accent);
    }
    private void distributor(GuiGraphics g) {
        status(g,20,147);
        middle(g,t("limit",v(RATE_OUT)),203,44,80,accent);
        for (int i=0;i<3;i++) {
            int current=v(CONTACT_FLOW[i]);
            boolean bridge=(v(BYPASS) & 1<<i)!=0;
            String flow=!wired(i) ? t("no_wire") : bridge ? t("bridge") : !closed(i) ? t("open") : t("rate",num(current));
            middle(g,flow,56+76*i,109,70,bridge?GOLD:closed(i)&&wired(i)?PAPER:MUTED);
        }
        middle(g,t("bus",t(v(BACK)!=0?"link":"no_wire")),132,135,205,v(BACK)!=0 ? ON:GOLD);
        boolean reverse=v(WEST)<0 || v(TOP)<0 || v(EAST)<0;
        middle(g,t(v(BYPASS)!=0?"bridge_tip":reverse?"backfeed":"bypass"),132,147,207,v(BYPASS)!=0?GOLD:MUTED);
    }
    private void meter(GuiGraphics g) {
        status(g,20,144);
        if (!shared()) {
            middle(g,t("private"),132,70,212,PAPER);
            middle(g,t("private_tip"),132,88,212,MUTED);
            middle(g,t("standby"),182,141,109,MUTED);
            return;
        }
        middle(g,t("supply",v(LIT),v(LOADS)),199,44,92,accent);
        int extent=Math.max(1,Math.max(Math.abs(v(BALANCE)),Math.max(v(MADE),v(USED))));
        for (int i=0;i<3;i++) {
            int x=20+i*76;
            int flow=i==0?v(MADE):i==1?v(USED):Math.abs(v(BALANCE));
            String key=i==0?"in":i==1?"out":v(BALANCE)<0?"reserve_drop":"net";
            brass.gauge(g,x,59,0,hands[i].read(Dials.ratio(flow,extent)));
            label(g,t(key),x+25,61,48,MUTED);
            label(g,t("rate",num(flow)),x+25,74,48,i==0?ON:i==1?PAPER:accent);
        }
        label(g,v(TOTAL)>0?t("total",num(v(LEFT)),num(v(TOTAL))):t("no_storage"),23,90,173,PAPER);
        if (v(TOTAL)>0) middle(g,percent(v(LEFT),v(TOTAL)),221,90,42,accent);
        bar(g,22,102,220,v(LEFT),v(TOTAL),ON);
        middle(g,v(DEFICIT)>0?t("deficit",v(DEFICIT)):estimate()+" · "+trend(),132,114,213,v(DEFICIT)>0?GOLD:PAPER);
        middle(g,v(AUTOMATIC)==0 ? t("summary",v(ENGINES),v(BATTERIES)) :
            t(v(TOTAL)==0 ? "standby" : v(CUT)==1 ? "stop_shaft" : "spin_shaft"),182,135,113,accent);
        middle(g,t("threshold",v(LOW_MARK),v(HIGH_MARK)),182,147,113,MUTED);
    }
    private void inlet(GuiGraphics g) {
        status(g,20,147);
        middle(g,t("rate",num(v(FLOW))),204,44,78,accent);
        label(g,t(v(EXPORT)==1?"tap_out":"tap_in",v(RATE_IN)),23,62,151,PAPER);
        middle(g,t(v(BACK)==0 ? "rear_dark":v(EXPORT)==1?"rear_load":"rear_live"),206,62,70,v(BACK)==0?GOLD:ON);
        bar(g,22,75,220,v(FLOW),v(RATE_IN),ON);
        label(g,t("feed",v(LEVEL),v(MAX)),23,88,218,MUTED);
    }
    private void lamp(GuiGraphics g) {
        status(g,20,144);
        middle(g,t("lamp_draw",v(COST)),202,44,83,accent);
        g.fill(25,64,57,96,INK);
        for (int j=0;j<3;j++) for(int i=0;i<3;i++)
            brass.bulb(g,31+10*i,70+10*j,v(FLOW)>0?Dials.AMBER:Dials.OFF);
        label(g,t("rates",v(FLOW),v(COST)),66,69,166,PAPER);
        label(g,t("lamp_socket"),66,83,170,MUTED);
        middle(g,armed()?hint():t("lamp_line"),132,107,215,PAPER);
        middle(g,estimate(),89,141,121,accent);
    }
    private String caption(int id) {
        if (id==-2) return readingLoads?"К прибору":"Расход";
        if (id<0) return t("close");
        if(id==7)return menu.type.storage()?t("reserve_button",v(RESERVE_MODE)*25):t(v(ENGINE_AUTO)>0?"economy_on":"economy_off");
        if (id==6) return t(v(EXPORT)==1?"flow_out":"flow_in");
        if (id==5) return menu.type==INLET ? t("tap",v(RATE_IN)) : v(AUTOMATIC)==1?"Автоматика":"Вручную";
        if (id>0) return t(NAMES[id-1])+" · "+t(closed(id-1)?"yes":"no");
        return switch (menu.type) {
            case GENERATOR, TURBO -> t(armed()?"stop":"start");
            case CELL, BATTERY, BANK -> t(armed()?"battery_switch":"battery_auto");
            default -> t(armed()?"off":"on");
        };
    }
    private final class Switch extends Button {
        final int index;
        Switch(int id,int x,int y,int w,int h) {
            super(leftPos+x,topPos+y,w,h,Component.literal(caption(id)),button->{
                if (id==-2) page(!readingLoads);
                else if (id==-1) onClose();
                else if (minecraft!=null && minecraft.gameMode!=null && menu.getCarried().isEmpty())
                    minecraft.gameMode.handleInventoryButtonClick(menu.containerId,id);
            },DEFAULT_NARRATION);
            index=id;
        }
        @Override protected void renderWidget(GuiGraphics g,int mx,int my,float partial) {
            int x=getX(),y=getY(),w=getWidth(),h=getHeight();
            boolean hot=isHoveredOrFocused(), active=index>=1 && index<=3?closed(index-1):armed();
            boolean down=index==-2 && readingLoads || index==7 && (menu.type.storage()?v(RESERVE_MODE)>0:v(ENGINE_AUTO)>0)
                || index>=1 && index<=3 && active;
            int travel=brass.key(g,x,y,w,h,true,hot,down,index==-1);
            y+=travel;
            if (index==-1) {
                for (int j=0;j<8;j++) {
                    g.fill(x+5+j,y+5+j,x+7+j,y+7+j,PAPER);
                    g.fill(x+12-j,y+5+j,x+14-j,y+7+j,PAPER);
                }
                return;
            }
            String label=caption(index);
            if (!label.equals(getMessage().getString())) setMessage(Component.literal(label));
            if(index==-2){
                middle(g,label,x+w/2,y+h/2-4,w-8,hot?PAPER:accent);
                return;
            }
            if(index==7 && menu.type.storage()){
                brass.rotary(g,x+14,y+10,v(RESERVE_MODE)/4.0,true);
                middle(g,label,x+w/2+9,y+h/2-5,w-31,hot?PAPER:accent);
                return;
            }
            if (index==5 || index==6 || index==7) {
                if(h>=20){
                    boolean raised=index==6?v(EXPORT)==1:menu.type==INLET?v(FLOW)>0:v(AUTOMATIC)==1;
                    brass.bulb(g,x+11,y+h/2-1,raised?Dials.GREEN:Dials.AMBER);
                    middle(g,label,x+w/2+5,y+h/2-5,w-23,PAPER);
                }else middle(g,label,x+w/2,y+h/2-5,w-8,hot?PAPER:accent);
                return;
            }
            if (index==0) {
                int center=y+h/2;
                brass.toggle(g,x+3,center-11,active);
                middle(g,label,x+w/2+10,center-5,w-30,PAPER);
                return;
            }
            brass.bulb(g,x+11,y+10,!wired(index-1)?Dials.OFF:active?Dials.GREEN:Dials.RED);
            middle(g,t(NAMES[index-1]),x+40,y+6,44,PAPER);
            brass.slider(g,x+5,y+20,active);
            middle(g,active?"I":"O",x+53,y+23,23,active?ON:PAPER);
        }
    }
}
