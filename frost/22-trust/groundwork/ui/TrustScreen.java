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
    private static final String[] CHOICES={"","Довериться","Предать"};
    private static final String[] RESULTS={"","Вы доверились друг другу","Вы предали напарника",
        "Напарник предал вас","Вы оба выбрали предательство"};
    private static final String[] EFFECTS={"","Каждому достанется награда и ранний выход.",
        "Ценная награда и преимущество на выходе — ваши.",
        "Вы выйдете позже, без дополнительной награды.",
        "Вы оба выйдете позже, без дополнительных наград."};
    private final Panel[] panels=new Panel[7];
    private static final long SEAL_DELAY_MS=330;
    private int lastDraft;
    private long readyAt,reviewAt;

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
        panels[0]=addRenderableWidget(new Panel(1,11,45,142,121));
        panels[1]=addRenderableWidget(new Panel(2,159,45,142,121));
        panels[2]=addRenderableWidget(new Panel(10,38,172,236,22));
        panels[3]=addRenderableWidget(new Panel(20,38,172,236,22));
        for(int i=0;i<3;i++) panels[4+i]=addRenderableWidget(new Panel(21+i,11+98*i,98,94,94));
        sync();
    }

    private boolean hasPrize() { return menu.outcome()==1 || menu.outcome()==2; }

    private void sync() {
        int phase=menu.phase(),draft=menu.choice();
        if(draft!=lastDraft) {
            lastDraft=draft;
            readyAt=Util.getMillis()+SEAL_DELAY_MS;
        }
        panels[0].show(phase==0,1,CHOICES[1]);
        panels[1].show(phase==0,2,CHOICES[2]);
        panels[2].show(phase==0,10+draft,draft==0?"Выберите, как поступить":
            draft==1?"Подтвердить доверие":"Подтвердить предательство");
        if(Util.getMillis()<readyAt)panels[2].active=false;
        boolean result=phase==2 && menu.outcome()!=0 && menu.reward()==0;
        panels[3].show(result && !hasPrize(),20,"Встать в очередь");
        for(int i=0;i<3;i++) {
            var stack=menu.option(i);
            panels[4+i].show(result && hasPrize(),21+i,stack.isEmpty()?"":menu.label(i)+" ×"+stack.getCount());
        }
    }

    private void act(Panel panel) {
        // A delayed update must never turn a preview click into a commitment.
        int shown=panel.action;
        sync();
        if(!panel.visible || !panel.active || panel.action!=shown || minecraft.gameMode==null)return;
        if(shown==1 || shown==2) {
            if(shown==lastDraft)return;
            readyAt=Util.getMillis()+SEAL_DELAY_MS;
        }
        // A double-click on the last seal could otherwise hit a newly opened prize card underneath.
        if(shown==11 || shown==12)reviewAt=Util.getMillis()+500;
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
            active=show && !menu.paused() && id!=10 && !label.isEmpty()
                && (id<20 || Util.getMillis()>=reviewAt);
            action=id;
            if(visible && !getMessage().getString().equals(label))setMessage(Component.literal(label));
        }
        @Override protected void renderWidget(GuiGraphics g,int mx,int my,float dt) {
            boolean hot=active && isHoveredOrFocused();
            g.pose().pushPose();
            g.pose().translate(getX(),getY(),0);
            if(action==1 || action==2) decision(g,action,hot);
            else if(action>=21) prize(g,action-21,hot);
            else {
                int accent=action==12?RED:action==11?GREEN:GOLD;
                int top=action==12?0xff813747:action==11?0xff19685d:0xff775331;
                g.fill(0,0,getWidth(),22,active?accent:LINE);
                g.fillGradient(1,1,getWidth()-1,21,hot?SNOW:active?top:0xff223a46,hot?accent:INK);
                text(g,getMessage().getString(),getWidth()/2,7,222,hot?INK:active?SNOW:MUTED);
                if(action==11 || action==12) {
                    long delay=Math.max(0,readyAt-Util.getMillis());
                    int w=(int)((getWidth()-2)*(SEAL_DELAY_MS-delay)/SEAL_DELAY_MS);
                    if(delay>0 && w>0)g.fill(1,19,1+w,21,accent);
                }
            }
            g.pose().popPose();
        }
    }

    @Override public void render(GuiGraphics g,int mx,int my,float dt) {
        sync();
        super.render(g,mx,my,dt);
        for(int i=0;i<3;i++) {
            Panel p=panels[4+i];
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
        boolean waiting=phase==1 || phase>=3;
        sky(g,waiting?152:42);
        for(int x:new int[]{7,304})for(int y:new int[]{7,216})star(g,x,y,GOLD);
        heading(g,"ИСПЫТАНИЕ ДОВЕРИЕМ",10,GOLD);
        text(g,"Ваш напарник — "+title.getString(),MID,29,270,SNOW);
        if(phase==2 && menu.outcome()!=0) result(g);
        else if(waiting) waiting(g,phase);
        String note=switch(phase) {
            case 0 -> "После подтверждения решение нельзя изменить.";
            case 2 -> hasPrize()?"Награду вы получите при выходе.":"Стартовые условия выживания сохранены.";
            default -> "Открыть снова — ПКМ по кафедре.";
        };
        if(menu.paused())note="Пауза. Ждём возвращения участников.";
        text(g,note,MID,204,278,menu.paused()?GOLD:MUTED);
        g.pose().popPose();
    }

    private void decision(GuiGraphics g,int id,boolean hot) {
        boolean trust=id==1,selected=menu.choice()==id;
        int accent=trust?GREEN:RED;
        int edge=trust?0xff34776e:0xff86505b;
        int tint=trust?0xff143d43:0xff482735;
        int glow=trust?0xff236659:0xff843748;
        g.fill(0,0,142,121,selected?GOLD:hot?accent:edge);
        g.fillGradient(1,1,141,120,selected||hot?glow:tint,0xff0a1a28);
        if(selected) {
            g.fill(2,2,140,3,BRASS);
            g.fill(2,118,140,119,BRASS);
        }
        // The small diamond marks the reversible draft, the lower seal commits it.
        diamond(g,13,12,5,selected?GOLD:edge);
        diamond(g,13,12,4,INK);
        if(selected)diamond(g,13,12,2,GOLD);
        emblem(g,71,3,trust,2);
        text(g,CHOICES[id],71,35,130,accent);
        g.fill(9,46,133,47,edge);
        text(g,"Вам доверились",71,51,132,GREEN);
        text(g,trust?"Обоим по награде":"Ценный приз только вам",71,61,132,SNOW);
        text(g,trust?"Оба выйдете раньше":"Высший приоритет выхода",71,71,132,SNOW);
        g.fill(9,82,133,83,edge);
        text(g,"Вас предали",71,86,132,RED);
        text(g,trust?"Вы без награды":"Оба без награды",71,96,132,SNOW);
        text(g,trust?"Вы выйдете позже":"Оба выйдете позже",71,106,132,SNOW);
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

    private void waiting(GuiGraphics g,int phase) {
        int choice=menu.choice();
        if(phase==4) {
            g.fillGradient(132,57,180,136,BRASS,GOLD);
            g.fillGradient(135,60,177,136,0xff294f5c,INK);
            g.fill(129,55,183,58,GOLD);
            g.fill(126,52,186,55,SNOW);
            star(g,MID,68,GREEN);
            heading(g,Integer.toString(menu.seconds()),86,SNOW);
            g.fillGradient(136,113,176,136,0x0045d4cb,0xff8cffe5);
            text(g,"Скоро ваш выход",MID,163,280,GOLD);
            text(g,"За воротами вы сами выберете путь.",MID,179,280,SNOW);
        } else {
            emblem(g,MID,54,phase==3 || choice!=2,5);
            int pulse=(int)(Util.getMillis()/420%5);
            for(int i=0;i<5;i++)diamond(g,MID+(i-2)*13,143,2,i==pulse?GOLD:LINE);
            text(g,phase==1?"Решение запечатано":"Вы в очереди на выход",MID,163,278,GOLD);
            String detail=phase==1?(choice==1?"Вы доверились. ":choice==2?"Вы предали. ":"")+"Ждём завершения выбора.":
                menu.reward()>0?"Награда отложена для вас.":"Дождитесь сигнала у ворот.";
            text(g,detail,MID,179,282,SNOW);
        }
    }

    // A cold ridge and a moving band of light carry through all stages of the ceremony.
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
