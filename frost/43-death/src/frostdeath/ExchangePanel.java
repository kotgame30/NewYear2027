package frostdeath;

import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.*;
import org.lwjgl.glfw.GLFW;
import static frostdeath.WinterPlate.*;
import static frostdeath.Contraband.Action;

/** Field details, immediate rations, hand-offs and the challenge post. Counter business lives in JobSheet. */
final class ExchangePanel {
    private final TrailScreen s;
    private static final int ROW=26;
    private int paper;
    private boolean hand,hide,quick,details;
    private boolean atFire(){return (mode()==Wire.PROMPT||mode()==Wire.GROUND||mode()==Wire.MINE)&&s.row()!=null;}
    boolean inField(){return atFire()&&!details;}
    void expand(boolean value){details=value;s.reveal=true;s.enterPage();}
    private boolean carrying(){return mode()==Wire.CARRIER||mode()==Wire.PROMPT||mode()==Wire.GROUND||mode()==Wire.MINE;}
    private boolean header(){return mode()==Wire.PEOPLE||mode()==Wire.DRILL||mode()==Wire.PROPOSAL;}
    private int mode(){return s.mode();}
    ExchangePanel(TrailScreen screen){s=screen;}
    boolean handles(){return switch(mode()){
        case Wire.PROMPT,Wire.QUICK,Wire.CARRIER,Wire.GROUND,Wire.MINE,Wire.PEOPLE,Wire.PROPOSAL,
             Wire.CONTEST,Wire.DRILL,Wire.DELIVERY->true;
        default->false;
    };}
    void select(){hand=false;quick=false;}
    void reset(){select();hide=false;details=false;}
    private boolean modal(){return hand||hide||quick;}
    private void back(){reset();s.enterPage();}
    boolean scroll(double x,double y,int d,boolean shift){
        if(modal())return true;
        if(x>=paper&&mode()==Wire.QUICK){
            s.change(s.n+d*(shift?8:1));
        }else s.scroll=Math.clamp(s.scroll-d*(shift?s.visible:1),0,Math.max(0,s.page.lines().size()-s.visible));
        return true;
    }
    boolean key(int key){
        if(key==GLFW.GLFW_KEY_ESCAPE&&details){expand(false);return true;}
        if(key==GLFW.GLFW_KEY_ESCAPE&&modal()){back();return true;}
        if(key==GLFW.GLFW_KEY_ESCAPE&&(mode()==Wire.PEOPLE||mode()==Wire.QUICK)){
            s.send(Wire.BACK,0,0);return true;
        }
        if(!modal()&&s.row()!=null&&(key==GLFW.GLFW_KEY_LEFT||key==GLFW.GLFW_KEY_RIGHT)&&
            mode()==Wire.QUICK){
            s.change(s.n+(key==GLFW.GLFW_KEY_LEFT?-1:1));return true;
        }
        return modal();
    }
    private static String time(int ticks){return Wire.time(ticks);}
    private String tag(){
        return switch(mode()){
            case Wire.PROMPT,Wire.QUICK,Wire.CARRIER,Wire.GROUND,Wire.MINE,Wire.PEOPLE-> "НА ДОСТАВКУ";
            case Wire.PROPOSAL->"НА ДОСТАВКУ";
            case Wire.CONTEST->"ЛИЧНОЕ ВРЕМЯ";
            case Wire.DRILL->"УЧЕБНЫЙ СТЕНД";
            default->"БЕЛЫЙ СЛЕД";
        };
    }
    private String status(){
        return switch(mode()){
            case Wire.PROMPT,Wire.GROUND,Wire.CARRIER,Wire.MINE->s.page.stow();
            case Wire.QUICK->s.page.preview();
            case Wire.CONTEST->"Точка спора · за воротами";
            default->"";
        };
    }
    private String badge(){
        if(mode()==Wire.PROMPT||mode()==Wire.QUICK){
            var flag=s.priority>0?"Только тебе · "+time(s.priority):"Открыто всем";
            return s.page.preview().startsWith("Повтор")?s.page.preview()+"  ·  "+flag:flag;
        }
        if(carrying()&&s.page.preview().startsWith("Повтор"))return s.page.preview();
        return "";
    }
    private int ribbon(int x,int y,int w){
        if(header())return y;
        var g=s.g;
        tile(g,x,y,w,16,WELL,IRON);
        String right=badge(),left=status();
        boolean urgent=s.priority>0&&s.priority<201;
        if(!right.isEmpty())s.right(right,x+w-5,y+4,urgent?BAD:ICE);
        int start=x+6,avail=w-14-s.len(right);
        s.label(left,start,y+4,avail,GOLD);
        return y+19;
    }
    private String rowTag(Wire.Line v){
        if(header())return v.hint();
        if(mode()==Wire.CONTEST)return "Под печатью";
        if(v.has(Wire.SPECIAL))return v.has(Wire.CLOSED_ROW)?"Заявка закрыта":"Вся доля · заявка";
        if(v.has(Wire.INCLUDED))return "Уже в выдаче";
        if(v.has(Wire.COIN))return mode()==Wire.QUICK?"Сразу в карман":v.result();
        if(v.has(Wire.NO_COST))return "Бесплатно";
        if(v.has(Wire.RESTRICTED))return "Только хозяину";
        if(carrying()&&v.variable()>0)return v.has(Wire.INSIDE)?"Из рюкзака · до "+v.variable():v.result();
        if(v.has(Wire.CLOSED_ROW))return "Не войдёт в долю";
        if(carrying()&&!v.has(Wire.PACK)&&!v.has(Wire.INSIDE))return "Под печатью";
        return v.has(Wire.INSIDE)?"Из рюкзака":v.has(Wire.PACK)?"Без содержимого":v.hint();
    }
    private int color(Wire.Line v){
        if(v.has(Wire.INCLUDED))return MINT;
        if(v.has(Wire.CLOSED_ROW))return BAD;
        if(v.has(Wire.SPECIAL))return 0xffe6c1ff;
        if(v.has(Wire.SOLD)||v.has(Wire.COIN)||v.has(Wire.PUBLIC_ROW))return GOLD;
        if(v.has(Wire.REST))return MUTE;
        if(s.cart.containsKey(v.key())||carrying()&&v.variable()>0)return MINT;
        return s.rarity(v);
    }
    private void row(int index,int x,int y,int w){
        var v=s.page.lines().get(index);
        var g=s.g;int mark=color(v);
        boolean picked=index==s.selected,over=s.over(x,y,w,ROW-1);
        tile(g,x,y,w,ROW-1,picked?PINE:over?IRON:WELL,picked?GOLD:over?ICE:IRON);
        g.fill(x+1,y+1,x+3,y+ROW-2,picked?GOLD:mark);
        tile(g,x+5,y+2,20,20,NIGHT,picked?BRASS:LIP);
        g.renderItem(s.icon(v),x+7,y+4);
        int amount=s.cart.getOrDefault(v.key(),0);
        String count=header()&&!v.has(Wire.INCLUDED)?"":amount>0?amount+"/"+v.count():"×"+v.count();
        int end=x+w-5;
        s.label(s.name(v),x+29,y+3,w-39-s.len(count),SNOW);
        if(!count.isEmpty())s.right(count,end,y+3,amount>0?MINT:GOLD);
        s.label(rowTag(v),x+29,y+14,w-33,mark);
        s.hit("row-"+v.key(),x,y,w,ROW-1,()->s.select(index));
        if(over)s.explain(s.name(v)+(header()?"":"  ×"+v.count())+"\n"+v.hint()+(v.source().isEmpty()?"":" · "+v.source())+"\n"+v.detail());
    }
    private void tray(int x,int y,int w,int h){
        int count=s.page.lines().size();
        int visible=Math.max(1,h/ROW);
        boolean scroll=count>visible;
        s.visible=scroll?Math.max(1,(h-18)/ROW):visible;
        if(s.reveal&&s.selected>=s.scroll+s.visible)s.scroll=s.selected-s.visible+1;
        s.reveal=false;
        s.scroll=Math.clamp(s.scroll,0,Math.max(0,count-s.visible));
        int end=Math.min(count,s.scroll+s.visible);
        for(int i=s.scroll;i<end;i++)row(i,x,y+(i-s.scroll)*ROW,w);
        if(scroll){
            int yy=y+h-17;
            s.button("prev",x,yy,22,17,"‹",false,s.scroll>0,()->s.select(Math.max(0,s.scroll-s.visible)));
            s.button("next",x+w-22,yy,22,17,"›",false,end<count,()->{
                s.scroll=Math.min(count-s.visible,end);s.select(end);
            });
            s.center((s.scroll+1)+"–"+end+" из "+count,x+w/2,yy+4,MUTE);
        }else if(count*ROW+51<=h){
            stamp(x,y+count*ROW+4,w,h-count*ROW-4);
        }
    }
    private void stamp(int x,int y,int w,int h){
        var g=s.g;
        tile(g,x,y,w,h,WELL,IRON);
        int cy=y+h/2-5;
        int a=x+w/6,b=x+w/2,c=x+w-w/6;
        int current=mode()==Wire.PROMPT||mode()==Wire.MINE||mode()==Wire.GROUND||mode()==Wire.QUICK?a:
            mode()==Wire.CARRIER||mode()==Wire.PEOPLE||mode()==Wire.PROPOSAL?b:c;
        for(int xx=a+14;xx<c-12;xx+=5)if(Math.abs(xx-b)>12)
            g.fill(xx,cy,xx+3,cy+1,xx<current?MINT:LIP);
        for(int cx:new int[]{a,b,c}){
            tile(g,cx-11,cy-11,22,22,cx==current?IRON:NIGHT,cx==current?GOLD:LIP);
            if(cx==b)pack(g,cx-8,cy-8,1);
            else g.renderItem(new ItemStack(cx==a?Items.LANTERN:Items.BARREL),cx-8,cy-8);
            String text=cx==a?"Огонь":cx==b?"Груз":"Стойка";
            s.center(WhiteText.label(text),cx,cy+14,cx==current?GOLD:MUTE);
        }
    }
    private void info(int x,int y,int w,int h,Wire.Line v){
        int last=y+h;
        if(mode()==Wire.PROPOSAL&&v.has(Wire.INCLUDED)){
            s.label("В гараже ×"+v.count(),x,y,w,TEAL);
            s.wrap("При гибели уронишь груз. Срок доставки не изменится.",x,y+14,w,(h-14)/10,INK);
            return;
        }
        if(header()||mode()==Wire.CONTEST){
            s.wrap(v.hint(),x,y,w,1,TEAL);
            s.wrap(v.detail(),x,y+14,w,(last-y-15)/10,INK);
            return;
        }
        if(carrying()){
            String stage=v.has(Wire.CLOSED_ROW)?"Закрыто":v.has(Wire.SPECIAL)?"Отдельная заявка":
                mode()==Wire.MINE?"Вернётся тебе":v.variable()>0?"Можно взять до "+v.variable()+" шт.":v.result();
            s.label(stage,x,y,w,v.has(Wire.CLOSED_ROW)?RUST:TEAL);
            String grade=v.has(Wire.COIN)?"Монеты идут отдельно":v.has(Wire.SPECIAL)?"Вся доля":v.hint();
            s.label(grade,x,y+13,w,INK);
            if(!v.source().isEmpty())s.label(v.source(),x,y+26,w,NOTE);
            s.wrap(v.detail(),x,y+40,w,(last-y-40)/10,INK);
            return;
        }
        int limit=s.max(v);
        if(limit==0||v.has(Wire.CLOSED_ROW)){
            s.label(v.has(Wire.RESTRICTED)?"Только хозяину":v.cost()>s.page.budget()?"Не войдёт в долю":"Нет места в лотке",x,y,w,RUST);
            s.wrap(v.has(Wire.CLOSED_ROW)?v.detail():"Уменьши выбор. "+v.detail(),x,y+14,w,(h-14)/10,NOTE);
            return;
        }
        String grade=v.has(Wire.INSIDE)?"Отдельно, без рюкзака":v.has(Wire.PACK)?
            "Рюкзак без вещей":v.hint();
        int bottom=last-40;
        if(bottom-y>=26)s.label(grade,x,y,w,TEAL);
        String explain=v.detail();
        if(bottom>y+35)s.wrap(explain,x,y+12,w,(bottom-y-26)/10,NOTE);
        s.help(x,y,w,bottom-y-12,explain);
        int delta=s.increment(v,s.n);
        String total=v.has(Wire.NO_COST)?"Бесплатно":
            v.has(Wire.COIN)?"Монеты идут отдельно":delta==0?"Уже в порции":"Можно взять до "+limit+" шт.";
        s.label(total,x,bottom-12,w,INK);
        s.stepper(x,bottom,w,v);
        s.button("instant",x,last-20,w,20,"Взять ×"+s.n,true,true,()->{
            if(v.has(Wire.DANGER)){quick=true;s.enterPage();}
            else s.send(Wire.TAKE,v.key(),s.n);
        });
    }
    private void check(Action a,Map<Integer,Integer> items,int tender){
        s.send(Wire.CHECK,a.ordinal(),tender,items);
    }
    private void option(String id,int x,int w,String label,boolean primary,boolean enable,Runnable go){
        s.button(id,x,s.foot,w,22,label,primary,enable,go);
    }
    void checkout(int x,int w){
        int mid=w/2,third=w/3;
        var v=s.row();
        switch(mode()){
            case Wire.PROPOSAL->{
                boolean live=s.priority>0;
                option("back",x,mid-2,live?"Отклонить":"Закрыть",false,true,()->{
                    if(s.priority>0)s.send(Wire.BACK,0,0);else s.onClose();
                });
                String accept=live?s.page.action()+" · "+((s.priority+19)/20)+" с":"Время вышло";
                option("yes",x+mid,w-mid,accept,true,live,()->s.send(Wire.ACCEPT,0,0));
                s.help(x+mid,s.foot,w-mid,22,live?"Время на ответ. Не отходи от курьера.":"Попроси курьера предложить груз ещё раз.");
            }
            case Wire.DRILL->{
                option("dismiss",x,mid-2,"Закрыть",false,true,s::onClose);
                option("open",x+mid,w-mid,s.page.action(),true,!v.has(Wire.CLOSED_ROW),()->s.send(Wire.OPEN,v.key(),0));
            }
            case Wire.PROMPT,Wire.GROUND,Wire.MINE->{
                boolean rations=mode()==Wire.PROMPT&&s.page.lines().stream().anyMatch(a->a.variable()>0);
                if(rations){
                    boolean direct=v.variable()>0&&!v.has(Wire.SPECIAL)&&s.page.lines().stream().noneMatch(r->r.has(Wire.SPECIAL));
                    String caption=direct?v.has(Wire.COIN)?Wire.takeCoins(v.variable()):"Взять ×"+v.variable():"Взять сразу…";
                    if(w>=230&&direct){
                        int first=Math.max(third,Math.min(w-140,s.len(caption)+12));
                        int last=Math.max(third,Math.min(w-first-56,s.len(s.page.action())+10));
                        option("quick",x,first-2,caption,true,true,()->s.send(Wire.TAKE,v.key(),v.variable()));
                        option("split",x+first,w-first-last-2,"Припасы…",false,true,()->s.send(Wire.RATIONS,0,0));
                        option("send",x+w-last,last,s.page.action(),true,true,()->{
                            if(s.page.allowed()==0)s.onClose();else s.send(Wire.SEND,0,1);
                        });
                        return;
                    }
                    option("quick",x,mid-2,"Припасы…",false,true,()->s.send(Wire.RATIONS,0,0));
                    s.help(x,s.foot,mid-2,22,"Монеты и небольшая порция припасов. Остальной груз пока останется у огня.");
                }else option("cancel",x,mid-2,"Оставить здесь",false,true,s::onClose);
                option("send",x+mid,w-mid,s.page.action(),true,true,()->{
                    if(s.page.allowed()==0)s.onClose();else s.send(Wire.SEND,0,1);
                });
                s.help(x+mid,s.foot,w-mid,22,mode()==Wire.MINE?"Верни своё бесплатно. Если нет места, остаток будет ждать у огня.":
                    "Забираешь остаток под печатью. Для выдачи доберись до стойки. При гибели груз выпадет.");
            }
            case Wire.QUICK->{
                option("back",x,mid-2,"К грузу",false,true,()->s.send(Wire.BACK,0,0));
                int left=Math.max(0,s.page.budget()-s.priceFor(v,s.n));
                s.label(v.has(Wire.COIN)?"Доля сохранится":left==0?"Вся доля":"Часть доли",x+mid+3,s.foot+7,w-mid-6,GOLD);
            }
            case Wire.CARRIER->{
                option("drop",x,third-2,"Спрятать",false,true,()->{hide=true;s.enterPage();});
                option("give",x+third,third-2,"Передать…",false,true,()->s.send(Wire.GIVE,0,0));
                option("route",x+2*third,w-2*third,"К приёмке",true,true,s::onClose);
                s.help(x+third,s.foot,third-2,22,"Передай человеку рядом или верни груз прежнему хозяину.");
            }
            case Wire.PEOPLE->{
                option("back",x,mid-2,"Назад",false,true,()->s.send(Wire.BACK,0,0));
                option("pass",x+mid,w-mid,v.has(Wire.NO_COST)?"Вернуть хозяину":"Передать…",true,true,()->{hand=true;s.enterPage();});
            }
            case Wire.CONTEST->{
                boolean stop=s.page.permits(Action.INTERRUPT),finish=s.page.permits(Action.FINISH);
                option("dismiss",x,mid-2,"Закрыть",false,true,s::onClose);
                if(stop||finish)option("contest",x+mid,w-mid,s.page.action(),true,true,
                    ()->check(stop?Action.INTERRUPT:Action.FINISH,Map.of(),0));
                else s.label(s.ticks>0?"Срок ещё идёт":"Окно закрыто",x+mid,s.foot+7,w-mid,MUTE);
            }
        }
    }
    private void confirm(int x,int y,int w,int h){
        var v=s.row();
        int half=w/2;
        String title=hand?"Передача · "+s.name(v):hide?"Оставить тайник?":"Закрыть заявку на оружие?";
        String detail=hand?v.detail():hide?"Мешок останется на земле рядом. Его может забрать любой. Метки не будет. Срок останется прежним.":
            "Заберёшь припасы ×"+s.n+". После этого подать заявку на особое оружие уже нельзя.";
        ticket(s.g,x,y,w,h);
        s.g.renderItem(new ItemStack(hand?Items.LEAD:hide?Items.BARREL:Items.IRON_SWORD),x+10,y+6);
        s.label(title,x+32,y+10,w-43,INK);
        s.wrap(detail,x+11,y+35,w-22,Math.max(2,(h-58)/10),NOTE);
        option("edit",x,half-2,"Назад",false,true,this::back);
        option("confirm",x+half,w-half,hand?v.hint():hide?"Да, спрятать":"Да, взять припасы",true,true,()->{
            if(hand)s.send(Wire.PASS,v.key(),0);
            else if(hide)s.send(Wire.DROP,0,0);
            else s.send(Wire.TAKE,v.key(),s.n,Map.of(v.key(),s.n));
        });
    }
    void draw(){
        int x=s.x+12,w=s.w-24;
        String tag=tag();
        String timer=switch(tag){
            case "ДО ПРОДАЖИ" -> "Часы выкупа идут только в твоём выживании. Потом невыкупленное сможет купить любой.";
            case "НА СРЫВ","ЛИЧНОЕ ВРЕМЯ" -> "Срок вмешательства считается по участию прежнего хозяина. Удержание заявки ограничено отдельно.";
            default -> "Общий срок доставки с учётом перехватов. После него остаток заберёт прежний хозяин бесплатно.";
        };
        s.caption(s.page.title(),tag,s.ticks,s::onClose,timer);
        int start=ribbon(x,s.top,w);
        if(atFire())s.button("shrink",x+w-71,start,71,18,"Свернуть",false,true,()->expand(false));
        if(modal()){confirm(x,start,w,s.foot-start-7);return;}
        int lines=2;
        if(s.foot-start>187&&!carrying())lines=3;
        int y=Math.max(atFire()?start+21:0,s.wrap(s.page.hint(),x+1,start+1,w-(atFire()?78:2),lines,
            mode()==Wire.CARRIER&&s.page.feedback()==Wire.Page.ATTENTION?BAD:MUTE)+4);
        if(s.row()==null){
            tile(s.g,x,y,w,s.foot-y-7,WELL,IRON);
            int center=x+w/2;
            int cy=(y+s.foot-7)/2;
            String empty=mode()==Wire.PEOPLE?"Рядом никого нет":"На стойке пока пусто";
            empty=WhiteText.label(empty);
            int offset=center-(s.len(empty)+23)/2;
            pack(s.g,offset,cy-8,1);
            s.text(empty,offset+23,cy-4,SNOW);
            option("dismiss",x+w/4,w/2,"Готово",true,true,s::onClose);
            return;
        }
        int h=s.foot-y-6;
        int list=Math.clamp(w/2+3,124,w-144);
        paper=x+list+7;
        int width=w-7-list;
        tray(x,y,list,h);
        ticket(s.g,paper,y,width,h);
        s.ticketHeader(paper,y,width,s.row());
        info(paper+8,y+34,width-16,h-40,s.row());
        checkout(x,w);
    }
}
