package groundwork.ui;

import groundwork.TrustMenu;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** The clock animates the landscape only. All decisions and phase changes come from the server. */
@EventBusSubscriber(modid="luckygroundwork",value=Dist.CLIENT)
public final class TrustScreen extends AbstractContainerScreen<TrustMenu> {
    private static final int MID=156, INK=0xff07131e, GOLD=0xffffd991, BRASS=0xffa27747,
        SNOW=0xffeefaff, MUTED=0xffa9c5d5, GREEN=0xff7ff2d9, RED=0xffffa899, LINE=0xff335061;
    private static final String[] RESULTS={"","Вы дождались друг друга","Ты ушёл один",
        "Напарник ушёл","Вы оба ушли"};
    private static final String[] EFFECTS={"","Каждому достанутся припасы.",
        "Размер твоей доли определили часы.",
        "Малая доля за то, что ты остался.",
        "Дополнительных припасов у вас нет."};
    private final Panel[] panels=new Panel[4];
    private int lastPhase=-1;
    private long reviewAt;
    @SubscribeEvent
    public static void register(RegisterMenuScreensEvent event) {
        event.register(TrustMenu.TYPE.get(),TrustScreen::new);
    }

    public TrustScreen(TrustMenu menu,Inventory inventory,Component title) {
        super(menu,inventory,title);
        imageWidth=312;
        imageHeight=224;
    }

    @Override protected void init() {
        super.init();
        panels[0]=addRenderableWidget(new Panel(20,38,172,236,22));
        for(int i=0;i<3;i++)panels[1+i]=addRenderableWidget(new Panel(21+i,11+98*i,98,94,94));
        sync();
    }
    private boolean hasPrize() {return menu.outcome()>0&&menu.outcome()<4;}
    private void sync(){
        int phase=menu.phase();
        if(phase!=lastPhase){
            reviewAt=Util.getMillis()+500;
            lastPhase=phase;
        }
        boolean result=phase==2 && menu.outcome()!=0 && menu.reward()==0;
        panels[0].show(result && !hasPrize(),20,"К общему старту");
        for(int i=0;i<3;i++){
            var stack=menu.option(i);
            panels[1+i].show(result && hasPrize(),21+i,stack.isEmpty()?"":menu.label(i)+" ×"+stack.getCount());
        }
    }
    private void act(Panel panel){
        int shown=panel.action;
        sync();
        if(!panel.visible || !panel.active || panel.action!=shown || minecraft.gameMode==null)return;
        reviewAt=Util.getMillis()+450;
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId,shown);
    }
    private final class Panel extends Button {
        private int action;
        Panel(int id,int x,int y,int w,int h) {
            super(leftPos+x,topPos+y,w,h,Component.empty(),b->TrustScreen.this.act((Panel)b),DEFAULT_NARRATION);
            action=id;
        }
        void show(boolean show,int id,String label) {
            visible=show;
            active=show && !menu.paused() && !label.isEmpty()
                && Util.getMillis()>=reviewAt;
            action=id;
            if(visible && !getMessage().getString().equals(label))setMessage(Component.literal(label));
        }
        @Override protected void renderWidget(GuiGraphics g,int mx,int my,float dt) {
            boolean hot=active && isHoveredOrFocused();
            g.pose().pushPose();
            g.pose().translate(getX(),getY(),0);
            if(action>=21)prize(g,action-21,hot);
            else{
                g.fill(0,0,getWidth(),22,active?GOLD:LINE);
                g.fillGradient(1,1,getWidth()-1,21,hot?SNOW:active?0xff775331:0xff223a46,hot?GOLD:INK);
                text(g,getMessage().getString(),getWidth()/2,7,222,hot?INK:active?SNOW:MUTED);
            }
            g.pose().popPose();
        }
    }
    @Override public void render(GuiGraphics g,int mx,int my,float dt) {
        sync();
        super.render(g,mx,my,dt);
        for(int i=0;i<3;i++) {
            Panel p=panels[1+i];
            if(p.visible && p.isMouseOver(mx,my) && !menu.option(i).isEmpty())
                g.renderTooltip(font,menu.option(i),mx,my);
        }
    }

    @Override protected void renderLabels(GuiGraphics g,int mx,int my) {}

    @Override protected void renderBg(GuiGraphics g,float dt,int mx,int my) {
        g.pose().pushPose();
        g.pose().translate(leftPos,topPos,0);
        g.fill(-2,3,314,227,0x88030910);
        g.fill(0,0,312,224,INK);
        g.fillGradient(1,1,311,223,GOLD,BRASS);
        g.fillGradient(3,3,309,221,0xff153649,INK);
        int phase=menu.phase();
        sky(g,phase==1||phase==3?152:42);
        for(int x:new int[]{7,304})for(int y:new int[]{7,216})star(g,x,y,GOLD);
        heading(g,"ДВА ОБЕЩАНИЯ",10,GOLD);
        text(g,"Твой напарник — "+title.getString(),MID,29,270,SNOW);
        if(phase==2 && menu.outcome()!=0)result(g);
        else if(phase==0)rules(g);
        else waiting(g,phase);
        String note=phase<2?"Закрыть лист — Esc. Время идёт.":phase==2 && hasPrize()?
            "До старта "+menu.seconds()+" с. Без выбора достанется первый набор.":
            "Общий старт через "+menu.seconds()+" с";
        if(menu.paused())note="Пауза. Ждём возвращения участников.";
        text(g,note,MID,204,284,menu.paused()?GOLD:MUTED);
        g.pose().popPose();
    }
    private void rules(GuiGraphics g){
        emblem(g,62,48,true,2);
        emblem(g,250,48,false,2);
        heading(g,menu.seconds()+" с",59,SNOW);
        g.fill(30,83,282,84,LINE);
        text(g,"Если оба останетесь, припасы получит каждый.",MID,93,282,GREEN);
        text(g,"Ушёл один — оставшемуся достанется малая доля.",MID,107,282,SNOW);
        text(g,"Ушли оба — уйдёте с пустыми руками.",MID,121,282,RED);
        g.fill(30,137,282,138,LINE);
        text(g,"Чтобы уйти, присядь на меди и нажми ПКМ по двери.",MID,147,284,SNOW);
        text(g,"Смотри на неё и держи приседание четыре секунды.",MID,161,284,SNOW);
        text(g,"Позже доля ценнее. Дверь может закрыться раньше.",MID,179,284,GOLD);
    }
    private void result(GuiGraphics g) {
        int outcome=menu.outcome();
        text(g,RESULTS[outcome],MID,53,282,outcome==1?GREEN:RED);
        text(g,EFFECTS[outcome],MID,68,288,SNOW);
        if(hasPrize()) {
            text(g,"Выберите одну награду",MID,84,276,GOLD);
        } else {
            emblem(g,MID,87,false,4);
            text(g,"Путь на Север всё ещё открыт.",MID,153,282,GOLD);
        }
    }

    private void prize(GuiGraphics g,int i,boolean hot) {
        ItemStack stack=menu.option(i);
        g.fill(0,0,94,94,hot?GOLD:0xff617883);
        g.fillGradient(1,1,93,93,hot?0xff745434:0xff20475b,INK);
        if(stack.isEmpty())return;
        g.pose().pushPose();
        g.pose().translate(31,7,0);
        g.pose().scale(2f,2f,1);
        g.renderItem(stack,0,0);
        g.pose().popPose();
        text(g,"×"+stack.getCount(),47,42,82,GOLD);
        String name=menu.label(i);
        int split=name.lastIndexOf(' ');
        if(font.width(name)>86 && split>0) {
            text(g,name.substring(0,split),47,54,86,SNOW);
            text(g,name.substring(split+1),47,64,86,SNOW);
        } else text(g,name,47,59,86,SNOW);
        g.fill(6,76,88,89,hot?GOLD:0xff254956);
        text(g,"Выбрать",47,79,80,hot?INK:GREEN);
    }

    private void waiting(GuiGraphics g,int phase){
        emblem(g,MID,52,phase==3,5);
        int pulse=(int)(Util.getMillis()/420%5);
        for(int i=0;i<5;i++)diamond(g,MID+(i-2)*13,141,2,i==pulse?GOLD:LINE);
        text(g,phase==1?"Ты ушёл. Решение принято.":"Всё готово",MID,159,278,GOLD);
        String detail=phase==1?"Общий сигнал через "+menu.seconds()+" с":
            menu.reward()>0?"Припасы отложены для тебя.":"Все выйдут одновременно.";
        text(g,detail,MID,177,278,SNOW);
    }
    private void sky(GuiGraphics g,int base) {
        double clock=Util.getMillis()/1650.0;
        boolean wide=base>42;
        int span=wide?96:34;
        g.fillGradient(3,3,309,base,0xff071322,0xff21435a);
        for(int x=3;x<309;x+=3) {
            double wave=Math.sin(x*.038+clock)+.47*Math.sin(x*.068-clock);
            int y=(int)(span*(.61+.17*wave));
            int alpha=(int)(42+24*Math.sin(x*.07-clock));
            g.fillGradient(x,4,x+3,y,0x0038eabb,alpha<<24 | 0x0038eabb);
        }
        // Keep the text area clear of bright pixels.
        for(int i=1;i<=27;i++) {
            int x=13+(53*i)%284,y=7+((i*i+17*i)%(base-16));
            if(y<43 && Math.abs(x-MID)<103)continue;
            int color=Math.sin(clock*2+i)>.6?GOLD:0xff9ecacc;
            if(i%5==1)star(g,x,y,color);
            else g.fill(x,y,x+1,y+1,color);
        }
        for(int sign:new int[]{-1,1}) {
            int end=wide?154:74;
            for(int i=0;i<end;i+=2) {
                int x=sign<0?3+i:307-i;
                int a=(wide?57:22)-Math.abs(i-(wide?32:17));
                int b=(wide?45:13)-Math.abs(i-(wide?81:44));
                int h=Math.max(0,Math.max(a,b));
                if(h==0)continue;
                int y=base-h;
                g.fill(x,y,x+2,base,i>32?0xff264557:0xff2e5365);
                if(h>(wide?40:15))g.fill(x,y,x+2,y+2,0xff7ca5b0);
            }
            int[] heights=wide?new int[]{39,25,48,36,19,27,17,12,8}:new int[]{15,10,19,14,8,6};
            for(int i=0;i<heights.length;i++) {
                int x=sign<0?9:302;
                x-=sign*i*(wide?14:10);
                int h=heights[i];
                g.fill(x-1,base-h,x+1,base,INK);
                for(int d=2;d<h-1;d+=2) {
                    int w=Math.min(i==0?4:8,1+d/6+(d/2)%3);
                    g.fill(x-w,base-h+d,x+w+1,base-h+d+2,INK);
                }
            }
        }
        g.fill(3,base-1,309,base,LINE);
    }

    private static final String[] LANTERN={
        "......bbbb......",
        ".....bg..gb.....",
        ".....b....b.....",
        "....ttggggtt....",
        "...tmmmmmmmmt...",
        "..bggggggggggb..",
        "...tmboaaoobmt..",
        "...tmboaawobmt..",
        "...tmboawgabmt..",
        "...tmbawwwabmt..",
        "...tmbaawgabmt..",
        "...tmboaaobmmt..",
        "..bggggggggggb..",
        "...tmmmmmmmmt...",
        "....ttggggtt...."
    };
    private static final String[] SEAL={
        ".....bbb.bbb....",
        "...bgggg.gggb...",
        "..bgprrr..rrgb..",
        ".bgprrrr.rrrdgb.",
        ".gprrddd.ddrrrg.",
        "bgrrdrr..rrdrdgb",
        "bgrrdrrr...drdgb",
        "bgrrdrrrr..drdgb",
        ".bgrrddr..ddrgb.",
        ".bgdrrr..rrrdgb.",
        "..bgddd.ddddgb..",
        "...rggg.ggggr...",
        "..prrd....drrp..",
        "..rrd......drr..",
        ".rd..........dr."
    };

    private static void emblem(GuiGraphics g,int x,int y,boolean lantern,int scale) {
        String[] pattern=lantern?LANTERN:SEAL;
        for(int row=0;row<pattern.length;row++) {
            String line=pattern[row];
            for(int start=0,end;start<line.length();start=end) {
                char key=line.charAt(start);
                end=start+1;
                while(end<line.length() && line.charAt(end)==key)end++;
                if(key=='.')continue;
                int color=switch(key) {
                    case 'b' -> BRASS;
                    case 'g' -> GOLD;
                    case 't' -> GREEN;
                    case 'm' -> 0xff216260;
                    case 'w' -> 0xffffffe3;
                    case 'a' -> 0xffffaa39;
                    case 'o' -> 0xffba5225;
                    case 'p' -> 0xffff8c77;
                    case 'r' -> 0xffd03548;
                    default -> 0xff871e39;
                };
                g.fill(x+(start-8)*scale,y+row*scale,x+(end-8)*scale,y+(row+1)*scale,color);
            }
        }
    }

    private static void diamond(GuiGraphics g,int x,int y,int radius,int colour) {
        for(int dy=-radius;dy<=radius;dy++) {
            int half=radius-Math.abs(dy);
            g.fill(x-half,y+dy,x+half+1,y+dy+1,colour);
        }
    }

    private static void star(GuiGraphics g,int x,int y,int colour) {
        g.fill(x-3,y,x+4,y+1,BRASS);
        g.fill(x,y-3,x+1,y+4,BRASS);
        diamond(g,x,y,1,colour);
    }

    private void heading(GuiGraphics g,String value,int y,int colour) {
        g.pose().pushPose();
        g.pose().translate(MID,y,0);
        g.pose().scale(1.5f,1.5f,1);
        g.drawCenteredString(font,value,0,0,colour);
        g.pose().popPose();
    }

    private void text(GuiGraphics g,String value,int x,int y,int width,int colour) {
        int length=font.width(value);
        if(length<=width) {
            g.drawString(font,value,x-length/2,y,colour,false);
            return;
        }
        float scale=(float)width/length;
        g.pose().pushPose();
        g.pose().translate(x,y,0);
        g.pose().scale(scale,scale,1);
        g.drawString(font,value,-length/2,0,colour,false);
        g.pose().popPose();
    }
}
