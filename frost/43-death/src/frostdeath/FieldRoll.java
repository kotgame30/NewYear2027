package frostdeath;

import net.minecraft.client.gui.GuiGraphics;
import org.lwjgl.glfw.GLFW;
import static frostdeath.WinterPlate.*;

/** Field-only interaction. No client-side inventory, costs or timer grants. */
final class FieldRoll {
    private static final int FADE=0xffc7ba9c,GOLDEN=0xfff3c07d;
    private static final int CELL=25;
    private final TrailScreen s;
    private int across=1;
    private int first;
    private boolean open;
    FieldRoll(TrailScreen screen){s=screen;}
    void reset(boolean preserve){first=0;if(!preserve)open=false;}
    private void toggle(){open=!open;s.reveal=true;s.enterPage();}
    private int pages(){return Math.max(1,(s.page.lines().size()+s.visible-1)/s.visible);}
    private int current(){return first/s.visible;}
    void page(int direction){
        int next=Math.clamp(current()+direction,0,pages()-1)*s.visible;
        if(next==first)return;
        int slot=s.selected-first;
        first=next;
        s.select(first+Math.clamp(slot,0,s.visible-1));s.reveal=false;
    }
    boolean key(int key){
        return switch(key){
            case GLFW.GLFW_KEY_LEFT,GLFW.GLFW_KEY_RIGHT,GLFW.GLFW_KEY_UP,GLFW.GLFW_KEY_DOWN,
                 GLFW.GLFW_KEY_HOME,GLFW.GLFW_KEY_END->{
                int delta=switch(key){
                    case GLFW.GLFW_KEY_LEFT -> -1;
                    case GLFW.GLFW_KEY_RIGHT -> 1;
                    case GLFW.GLFW_KEY_UP -> -across;
                    case GLFW.GLFW_KEY_DOWN -> across;
                    case GLFW.GLFW_KEY_HOME -> -Wire.MAX;
                    default -> Wire.MAX;
                };
                s.select(s.selected+delta);yield true;
            }
            case GLFW.GLFW_KEY_PAGE_UP,GLFW.GLFW_KEY_PAGE_DOWN->{page(key==GLFW.GLFW_KEY_PAGE_UP?-1:1);yield true;}
            default->false;
        };
    }
    private boolean fire(){return s.mode()==Wire.PROMPT;}
    private boolean now(Wire.Line v){return fire()&&v.variable()>0&&!v.has(Wire.SPECIAL);}
    private String consequence(Wire.Line v){
        if(s.mode()==Wire.MINE)return "Вернётся тебе бесплатно";
        if(v.has(Wire.CLOSED_ROW))return v.has(Wire.SPECIAL)?"Заявка закрыта":"Мало очков · "+v.cost()+" из "+s.page.budget();
        if(v.has(Wire.COIN))return now(v)?"Сразу · "+Wire.coins(v.variable()):v.result();
        if(v.has(Wire.INCLUDED))return "В гараже · вся доля";
        if(v.has(Wire.SPECIAL))return "Особая заявка · в гараже";
        if(v.has(Wire.PACK))return "В гараже · рюкзак без вещей";
        if(now(v))return "Сразу ×"+v.variable()+" · "+TrailScreen.price(v,v.variable())+" очк.";
        return v.result().equals("Зафиксировано")?"Из сейфа · выдача в гараже":"В гараже · "+v.cost()+" очк."+(v.portion()>1?" за "+v.portion():"");
    }
    private void slot(int i,int x,int y){
        var v=s.page.lines().get(i);
        var g=s.g;
        boolean over=s.over(x,y,24,24),picked=i==s.selected;
        boolean self=s.mode()==Wire.MINE,blocked=!self&&v.has(Wire.CLOSED_ROW);
        int color=now(v)||self?MINT:blocked?BAD:v.has(Wire.SPECIAL)?0xffd9b8ff:GOLDEN;
        Kit.pocket(g,x,y,24,picked?2:over?1:blocked?7:0);
        if(picked||over)g.renderOutline(x,y,24,24,picked?GOLD:SNOW);
        g.renderItem(s.icon(v),x+5,y+4);
        if(v.count()>1){
            var count=String.valueOf(v.count());
            g.pose().pushPose();g.pose().translate(0,0,205);
            g.fill(x+22-s.len(count)-1,y+12,x+22,y+21,0xc4151a14);
            s.right(count,x+22,y+13,SNOW);g.pose().popPose();
        }
        Kit.mark(g,x+1,y+1,now(v)||self,blocked,color);
        if(v.has(Wire.WORN_OUT))g.fill(x+4,y+21,x+13,y+22,BAD);
        s.hit("row-"+v.key(),x,y,24,24,()->s.select(i));
        if(over)s.explain(s.name(v)+" ×"+v.count()+" · "+v.source()+"\n"+consequence(v)+"\n"+v.detail());
    }
    void render(GuiGraphics g,int mx,int my){
        s.prepare(g,mx,my);
        var p=s.page;int total=p.lines().size();
        int w=s.w=Math.min(s.width-14,open?276:386);
        boolean compact=!open&&p.feedback()==Wire.Page.INFO&&s.len(p.hint())<=w-79;
        across=Math.max(2,(w-54)/CELL);
        int rows=open?Math.min(Math.max(1,(s.height-137)/CELL),Math.min(5,(total+across-1)/across)):1;
        s.visible=rows*across;
        if(s.reveal||s.selected<first||s.selected>=first+s.visible||first%s.visible!=0)first=s.selected/s.visible*s.visible;
        s.reveal=false;
        int h=s.h=(open?121:compact?94:104)+rows*CELL;
        int x=s.x=open?Math.min(16,(s.width-w)/3):(s.width-w)/2;
        int y=s.y=open?(s.height-h)/2:s.height-h-7;
        s.top=y+23;s.bottom=y+h-7;s.foot=s.bottom-22;
        if(!open)s.tipSpace(3,y-3);
        Kit.bag(g,x,y,w,h,open);
        int right=x+w-11,left=x+11;
        boolean priority=s.priority>0;
        var timer=priority?"Только тебе · "+Wire.time(s.priority):s.mode()==Wire.MINE?"Возврат":fire()?"Доступно всем":"Перехват";
        // Critical time stays at the left even when the vanilla toasts extend down the right.
        int tx=x+33,ty=y+10;
        int bw=open?54:58;
        int button=right-bw-(open?44:22);
        s.label(timer,tx,ty,button-tx-3,priority&&s.priority<220?0xffffbb9e:GOLD);
        s.help(tx,ty,s.len(timer),10,priority?"Только у тебя есть право взять груз. Когда срок выйдет, успеть сможет любой.":p.title());
        int more=tx+s.len(timer)+8;
        boolean topPage=open||w<354;
        if(topPage&&pages()>1){
            String leaf=(current()+1)+"/"+pages();
            if(button-more>=s.len(leaf)+3)s.right(leaf,button-5,ty,SNOW);else topPage=false;
        }else if(!open&&button-more>32){
            String name=p.title()+" · "+total;
            s.label(s.len(name)<=button-more-3?name:"×"+total,more,ty,button-more-3,SNOW);
        }
        s.button("layout",button,y+6,bw,16,open?"Полоса":"Сумка",false,true,this::toggle);
        s.help(button,y+6,bw,16,open?"Свернуть до одного ряда.":"Развернуть сумку и увидеть больше вещей.");
        s.button("close",right-15,y+6,16,16,"×",false,true,s::onClose);
        s.help(right-15,y+6,16,16,"Закрыть · Esc");
        int rack=y+(open?42:24);
        int cols=Math.min(across,total);
        int anchor=x+(w-cols*CELL)/2;
        if(cols<across&&!open){
            for(int i=left+5;i<anchor-6;i+=6)g.fill(i,rack+11,i+3,rack+12,0xff76624a);
            for(int i=right-8;i>=anchor+cols*CELL+6;i-=6)g.fill(i,rack+11,i+3,rack+12,0xff76624a);
        }
        for(int j=0;j<s.visible&&first+j<total;j++)slot(first+j,anchor+(j%across)*CELL,rack+j/across*CELL);
        if(pages()>1){
            int middle=rack+rows*CELL/2-9;
            s.button("prev",left,middle,16,18,"‹",false,current()>0,()->page(-1));
            s.button("next",right-16,middle,16,18,"›",false,current()+1<pages(),()->page(1));
        }
        String available=p.stow(),time=Wire.time(s.ticks);
        if(p.preview().startsWith("Повтор"))available=p.preview()+" · "+p.budget()+" очк.";
        int billY=open?y+25:rack+rows*CELL+15;
        String suffix=(!topPage&&pages()>1?(current()+1)+"/"+pages()+"  ·  ":"")+(open||s.width<371?"":"Доставка ")+time;
        if(s.len(available)+s.len(suffix)+6>right-left&&suffix.contains("Доставка "))suffix=suffix.replace("Доставка ","");
        s.right(suffix,right,billY,s.ticks<1200?BAD:FADE);s.help(right-s.len(suffix),billY,s.len(suffix),10,"До конца доставки · "+time);
        s.label(available,left,billY,right-left-s.len(suffix)-5,open?SNOW:MUTE);
        var picked=s.row();String cost=consequence(picked);
        int nameY=rack+rows*CELL+3;
        s.right(cost,right,nameY,s.mode()==Wire.MINE?MINT:picked.has(Wire.CLOSED_ROW)?BAD:now(picked)?MINT:GOLDEN);
        s.label(s.name(picked)+" ×"+picked.count(),left,nameY,right-left-s.len(cost)-7,SNOW);
        if(open){
            String moreInfo=picked.has(Wire.WORN_OUT)?"Почти сломано · "+picked.source():picked.source()+" · "+picked.hint();
            s.label(moreInfo,left,nameY+12,w-22,picked.has(Wire.WORN_OUT)?BAD:FADE);
        }
        int note=s.foot-23; // one clear line for an uneventful pickup
        if(p.feedback()!=Wire.Page.INFO)g.fill(left-2,note-1,right+2,s.foot-2,p.feedback()==Wire.Page.RECEIVED?0xff16312b:0xff47241c);
        int ink=p.feedback()==Wire.Page.RECEIVED?MINT:p.feedback()==Wire.Page.ATTENTION?BAD:0xffcfdec9;
        if(compact){
            note+=10;
            s.label(p.hint(),left+1,note+1,w-82,ink);
        }else s.wrap(p.hint(),left+1,note+1,w-81,2,ink);
        s.button("details",right-53,compact?note-3:note,53,compact?15:18,"Состав",false,true,()->s.panel.expand(true));
        s.help(right-53,note-3,53,21,"Открыть список, характеристики и условия доставки.");
        s.panel.checkout(left,w-22);
    }
}
