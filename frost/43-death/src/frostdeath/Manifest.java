package frostdeath;

import static frostdeath.WinterPlate.*;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;

final class Manifest {
    private final TrailScreen s;
    int ticketX;
    private static final int ROW=26;
    Manifest(TrailScreen screen){s=screen;}
    private boolean atSafe(){return s.mode()==Wire.VAULT||s.mode()==Wire.INSPECT;}
    private String safeUse(int cost){
        if(cost>=s.page.budget())return "Вся оставшаяся доля";
        if(!s.page.stow().isBlank())return s.page.stow();
        for(var row:s.page.lines()){
            if(row.has(Wire.CLOSED_ROW)||row.has(Wire.SPECIAL)||row.cost()<1)continue;
            if(row.cost()<=s.page.budget()-cost&&(row!=s.row()||row.count()>s.n))return "Останется место";
        }
        return "Замок закроется";
    }
    private String summary(Wire.Line v){
        if(atSafe()){
            int k=s.max(v);
            if(v.has(Wire.CLOSED_ROW))return "Под защитой";
            if(v.cost()<1)return "Только владельцу";
            return k<1?"Не поместится":s.mode()==Wire.INSPECT&&k==v.count()?"Вся стопка":("До "+k+" шт.");
        }
        if(v.has(Wire.REST))return "Владельцу · "+v.source();
        if(s.mode()==Wire.BOOK||s.mode()==Wire.DONE)return v.hint().isEmpty()?v.result():v.hint();
        if(s.review)return v.source();
        if(v.has(Wire.CLOSED_ROW)||s.mode()==Wire.LESSON)return "Не поместится";
        if(v.cost()<1)return v.hint();
        String type=v.has(Wire.PACK)||v.has(Wire.INSIDE)?v.source():v.hint();
        return type+(s.stock()?" · до "+s.max(v)+" шт.":"");
    }
    private void entry(int i,Wire.Line v,int x,int y,int w,int marginal){
        var g=s.g;
        int taken=s.cart.getOrDefault(v.key(),0);
        boolean closed=v.has(Wire.CLOSED_ROW)||s.mode()==Wire.LESSON||
            s.stock()&&v.cost()>s.page.budget();
        boolean selected=!s.review&&s.selected==i;
        boolean hover=s.over(x,y,w,ROW-1);
        int color=v.has(Wire.REST)?RIM:closed?BAD:taken>0||s.mode()==Wire.DONE?MINT:s.rarity(v);
        tile(g,x,y,w,ROW-1,selected?PINE:hover?IRON:WELL,selected?GOLD:hover?ICE:IRON);
        g.fill(x+1,y+1,x+3,y+ROW-2,selected?GOLD:color);
        tile(g,x+5,y+2,20,20,NIGHT,selected?LIP:IRON);
        g.renderItem(s.icon(v),x+7,y+4);
        String qty=s.mode()==Wire.BOOK?"":s.review?"×"+taken:otherwise(v,taken);
        s.label(s.name(v),x+29,y+3,w-38-s.len(qty),SNOW);
        if(!qty.isEmpty())s.right(qty,x+w-5,y+3,taken>0?MINT:GOLD);
        String price=s.review?marginal==0?"в порции":"к выдаче":"";
        s.label(summary(v),x+29,y+14,w-35-s.len(price),closed?BAD:selected?MINT:color);
        if(s.review)s.right(price,x+w-5,y+14,GOLD);
        if(!s.review)s.hit("row-"+v.key(),x,y,w,ROW-1,()->s.select(i));
        if(hover&&s.over(x,y,27,ROW-1)){
            String explanation=s.name(v)+(s.mode()==Wire.BOOK?"":"  ×"+v.count());
            if(!v.source().isBlank())explanation+="\n"+v.source()+(v.result().isEmpty()?"":" → "+v.result());
            s.explain(explanation+"\n"+v.detail());
        }
    }
    private String otherwise(Wire.Line v,int taken){return taken>0?taken+"/"+v.count():"×"+v.count();}
    // Never compact the visible rows. An unoffered compartment must look the same
    // whether it is empty, protected or full. Its contents never leave the server.
    private void compartments(int x,int y,int w,int h){
        var g=s.g;
        int pitch=Math.min(Math.min((w-6)/3,(h-6)/3),50);
        int size=pitch-3,ox=x+(w-pitch*3+3)/2,oy=y+(h-pitch*3+3)/2;
        boolean owner=s.mode()==Wire.INSPECT;
        tile(g,x,y,w,h,WELL,IRON);
        for(int cell=0;cell<9;cell++){
            int xx=ox+cell%3*pitch,yy=oy+cell/3*pitch;
            int k=-1;
            for(int j=0;j<s.page.lines().size();j++)if(s.page.lines().get(j).key()==cell){k=j;break;}
            int cx=xx+size/2,cy=yy+size/2;
            if(k<0){
                tile(g,xx,yy,size,size,NIGHT,IRON);
                if(owner)g.fill(cx-3,cy,cx+3,cy+1,LIP);
                else{
                    g.renderOutline(cx-4,cy-6,8,7,LIP);
                    tile(g,cx-6,cy-1,12,8,IRON,LIP);
                    g.fill(cx-1,cy+1,cx+1,cy+4,WELL);
                    s.help(xx,yy,size,size,"Закрытая ячейка. Повторное вскрытие не покажет новые вещи в этом рейде.");
                }
                continue;
            }
            final int i=k;
            var row=s.page.lines().get(i);
            boolean selected=i==s.selected,hover=s.over(xx,yy,size,size);
            int cap=s.max(row),ink=cap==0?(owner?MINT:BAD):owner?GOLD:MINT;
            tile(g,xx,yy,size,size,selected?PINE:hover?IRON:WELL,selected?GOLD:hover?ICE:LIP);
            if(selected)g.renderOutline(xx+2,yy+2,size-4,size-4,BRASS);
            g.renderItem(s.icon(row),cx-8,cy-13);
            String units=cap==0?"—":(owner&&cap<row.count()?"≤":"×")+cap;
            s.center(units,cx,cy+4,ink);
            s.hit("row-"+cell,xx,yy,size,size,()->s.select(i));
            if(hover)s.explain(s.name(row)+(owner?"  ×"+row.count():"")+"\n"+summary(row)+"\n"+row.detail());
        }
    }
    private void risk(Wire.Line v,int x,int y,int w,int last){
        int cap=s.max(v);
        s.label("В ячейке · "+v.count()+" шт.",x,y,w,NOTE);
        String risk=cap==0?"Забрать нельзя":cap==v.count()?"Могут забрать всё":"Могут унести до "+cap+" шт.";
        s.label(risk,x,y+14,w,cap==0?TEAL:RUST);
        if(cap>0){
            String keep="Останется не меньше "+(v.count()-cap)+" шт.";
            s.label(keep,x,y+27,w,TEAL);
        }
        int text=y+(cap>0?43:32);
        s.wrap(v.detail(),x,text,w,Math.max(1,(last-text)/10),NOTE);
        s.help(x,text,w,last-text,v.detail());
    }
    private void rows(int x,int y,int w,int h){
        var source=s.page.lines();
        var list=s.review?source.stream().filter(v->s.cart.containsKey(v.key())).toList():source;
        int count=list.size();
        s.visible=Math.max(1,h/ROW);
        boolean pages=count>s.visible;
        if(pages)s.visible=Math.max(1,(h-18)/ROW);
        if(s.reveal&&!s.review&&s.selected>=s.scroll+s.visible)s.scroll=s.selected-s.visible+1;
        s.reveal=false;
        s.scroll=Math.clamp(s.scroll,0,Math.max(0,count-s.visible));
        var portions=new HashMap<Integer,Integer>();
        for(int i=0;i<Math.min(count,s.scroll+s.visible);i++){
            Wire.Line v=list.get(i);
            int taken=s.cart.getOrDefault(v.key(),0);
            int total=portions.merge(v.family(),taken,Integer::sum);
            if(i<s.scroll)continue;
            int extra=TrailScreen.price(v,total)-TrailScreen.price(v,total-taken);
            entry(i,v,x,y+(i-s.scroll)*ROW,w,extra);
        }
        if(!pages&&s.mode()==Wire.LESSON&&count==1&&h>=108){
            int top=y+ROW+5;
            tile(s.g,x,top,w,h-ROW-6,WELL,IRON);
            int scale=Math.max(2,Math.min(5,(h-ROW-40)/16));
            s.g.pose().pushPose();s.g.pose().translate(x+w/2-8*scale,top+3,0);s.g.pose().scale(scale,scale,1);
            s.g.renderItem(s.icon(s.row()),0,0);s.g.pose().popPose();
            String limit="Не входит в эту долю";
            s.center(limit,x+w/2,y+h-27,MUTE);
            pips(s.g,x+w/2-Math.min(8,s.row().cost())*4,y+h-14,s.page.budget(),s.row().cost());
        }
        if(pages){
            int bottom=y+h;
            s.button("prev",x,bottom-18,23,17,"‹",false,s.scroll>0,()->s.scroll=Math.max(0,s.scroll-s.visible));
            s.button("next",x+w-23,bottom-18,23,17,"›",false,s.scroll+s.visible<count,()->s.scroll=Math.min(count-s.visible,s.scroll+s.visible));
            s.center((s.scroll+1)+"–"+Math.min(count,s.scroll+s.visible)+" из "+count,x+w/2,bottom-13,MUTE);
        }
    }
    private void display(Wire.Line v,int x,int y,int w,int h){
        var g=s.g;
        ticket(g,x,y,w,h);
        s.ticketHeader(x,y,w,v);
        int l=x+8,area=w-15,last=y+h-7;
        int yy=y+35;
        switch(s.mode()){
            case Wire.BOOK -> {
                s.label(v.hint(),l,yy,area,TEAL);
                boolean carried=v.has(Wire.CARRIER_ROW);
                int stop=last-20;
                s.wrap(v.detail(),l,yy+13,area,Math.max(1,(stop-yy-14)/10),INK);
                String act=switch(v.tone()){
                    case 2->v.name().contains("лимита")?"Разобрать":v.name().contains("свёрток")?"К грузу":"Открыть";
                    case 3->"Следить за сроком";case 5->"На стойку";case 6->"Осмотреть груз";
                    default->"Показать путь";
                };
                s.button("open",l,last-20,area,20,act,true,true,()->s.send(Wire.OPEN,v.key(),0));
            }
            case Wire.DONE -> {
                s.wrap(v.hint(),l,yy,area,2,TEAL);
                if(!v.source().isEmpty())s.label("Было · "+v.source(),l,yy+22,area,NOTE);
                s.label("Количество   ×"+v.count(),l,yy+36,area,INK);
                if(h>=139&&!v.result().isEmpty())s.wrap(v.result(),l,yy+50,area,2,NOTE);
                if(v.has(Wire.REST))stamp(l,last-21,area,"К ВОЗВРАТУ",NOTE);
                else stamp(l,last-21,area,"ВЫДАНО",TEAL);
            }
            case Wire.LOSSES -> {
                s.label(v.hint(),l,yy,area,RUST);
                s.wrap(v.detail(),l,yy+15,area,Math.max(1,(last-yy-16)/10),INK);
                s.help(l,yy,area,last-yy,v.hint()+". "+v.detail());
            }
            case Wire.LESSON -> {
                s.label("Эта вещь под защитой",l,yy,area,RUST);
                s.wrap(v.detail(),l,yy+14,area,Math.max(2,(h-79)/10),NOTE);
                stamp(l,last-20,area,"ВЫШЕ ЛИМИТА",RUST);
            }
            case Wire.INSPECT -> risk(v,l,yy,area,last);
            default -> purchase(v,l,yy,area,last);
        }
    }
    private void stamp(int x,int y,int width,String label,int ink){
        int w=s.len(label)+16;
        tile(s.g,x+(width-w)/2,y,w,18,0xffefd7a7,ink);
        s.center(label,x+width/2,y+5,ink);
    }
    private void purchase(Wire.Line v,int x,int y,int w,int last){
        int cap=s.max(v);
        boolean saved=s.cart.containsKey(v.key());
        if(v.cost()==0||cap<1){
            String line=atSafe()?summary(v):v.cost()==0?"Только владельцу":v.cost()>s.page.budget()?"Слишком крупная вещь":"Нет места в лотке";
            s.label(line,x,y,w,RUST);
            String reason=!atSafe()&&v.cost()>0?(v.cost()>s.page.budget()?"Вся доля меньше этой вещи. ":"Уменьши выбор. "):"";
            s.wrap(reason+v.detail(),x,y+14,w,Math.max(1,(last-y-14)/10),NOTE);
            s.help(x,y,w,last-y,reason+v.detail());
            return;
        }
        String src=v.has(Wire.INSIDE)?"Отдельно, без рюкзака":v.has(Wire.PACK)?"Без содержимого":v.hint();
        s.label(atSafe()?"Можно взять до "+cap+" шт.":src,x,y,w,TEAL);
        int cost=s.mode()==Wire.VAULT?TrailScreen.price(v,s.n):s.increment(v,s.n);
        int bottom=last-42;
        int lines=(bottom-y-26)/10;
        if(lines>=1)s.wrap(v.detail(),x,y+12,w,lines,NOTE);
        s.help(x,y,w,Math.max(1,bottom-y-12),v.detail());
        String total=atSafe()?safeUse(cost):cost==0?"Уже входит в порцию":"Можно взять до "+cap+" шт.";
        s.label(total,x,bottom-12,w,INK);
        s.help(x,bottom-13,w,12,atSafe()?v.detail():"Одинаковые вещи из разных отделений можно набрать в одну порцию.");
        s.stepper(x,bottom,w,v);
        if(s.mode()==Wire.VAULT){
            s.button("take",x,last-20,w,20,"Опечатать ×"+s.n,true,!v.has(Wire.CLOSED_ROW),()->s.send(Wire.TAKE,v.key(),s.n));
        }else if(saved){
            int k=w/2;
            s.button("remove",x,last-20,k-1,20,"Убрать",false,true,()->s.setAmount(v,0));
            s.button("add",x+k,last-20,w-k,20,"Изменить",false,s.cart.get(v.key())!=s.n,()->s.setAmount(v,s.n));
        }else s.button("add",x,last-20,w,20,"Добавить ×"+s.n,false,true,()->s.setAmount(v,s.n));
    }
    private void invoice(int x,int y,int w,int h){
        ticket(s.g,x,y,w,h);
        int l=x+8,width=w-16;
        s.text("К выдаче",l,y+11,INK);buckle(s.g,x+w-15,y+14);
        s.label("Позиций  "+s.cart.size(),l,y+36,width,NOTE);
        s.label("Всего вещей  "+s.cart.values().stream().mapToInt(Integer::intValue).sum(),l,y+50,width,TEAL);
        s.label(s.subtotal()>=s.page.budget()?"Вся доля выбрана":"Выбрана часть доли",l,y+62,width,NOTE);
        s.wrap("Невыбранное вернётся владельцу. Если места мало, груз останется целым.",l,y+78,width,Math.max(2,(h-85)/10),INK);
    }
    private void footer(int x,int w,int y){
        int end=x+w;
        switch(s.mode()){
            case Wire.PRICE -> {
                int budget=s.page.budget(),total=s.subtotal();
                if(s.review){
                    int half=w/2;
                    s.button("edit",x,y,half-2,22,"Изменить выбор",false,true,()->s.flip(false));
                    s.button("confirm",x+half,y,half,22,"Забрать выбранное",true,total>0&&total<=budget,()->s.send(Wire.STAMP,0,0));
                }else{
                    int button=Math.min(w/2,150);
                    int left=budget-total;
                    String info=left<=0?"Мешок полон":"В лотке · "+s.cart.size();
                    int tokens=Math.min(budget,8)*8;
                    if(w-button>tokens+s.len(info)+14){pips(s.g,x+3,y+7,total,budget);x+=tokens+5;}
                    s.label(info,x+4,y+7,end-button-x-5,GOLD);
                    s.button("review",end-button,y,button,22,s.page.action(),true,total>0&&left>=0,()->s.flip(true));
                    s.help(end-button,y,button,22,total>0?"Сверь количество и итог до выдачи.":"Сначала добавь хотя бы одну вещь.");
                }
            }
            case Wire.VAULT,Wire.INSPECT -> {
                int k=s.page.budget();
                String title=s.mode()==Wire.INSPECT?"Вещи остаются в сейфе":s.page.preview();
                int used=Math.max(0,TrailScreen.price(s.row(),s.mode()==Wire.INSPECT?s.max(s.row()):s.n));
                if(k>0&&w-122>s.len(title)+k*8){
                    pips(s.g,x+2,y+7,s.max(s.row())>0?Math.min(k,used):0,k);
                    x+=k*8+5;w-=k*8+5;
                }
                s.label(title,x+2,y+7,w-114,GOLD);
                if(s.mode()==Wire.VAULT)s.help(x,y,w-110,22,title+". Каждая пломба занимает одно крепление до передачи, снятия или выдачи в гараже.");
                s.button("dismiss",end-105,y,105,22,"Закрыть",false,true,s::onClose);
            }
            case Wire.BOOK -> {
                boolean dock=(s.page.allowed()&1)!=0,voice=(s.page.allowed()&2)!=0;
                int cols=(dock?1:0)+(voice?2:0)+2;
                int unit=w/cols,at=x;
                if(dock){
                    s.button("garage",at,y,unit-2,22,"Гараж",true,true,()->s.send(Wire.GARAGE,0,0));
                    s.help(at,y,unit-2,22,"Отметить дорогу к стойке или открыть её, если ты уже рядом.");
                    at+=unit;
                }
                s.button("history",at,y,unit-2,22,unit<80?"Потери":"Уже забрали",false,true,()->s.send(Wire.HISTORY,0,0));
                s.help(at,y,unit-2,22,"Твой список того, что уже забрали из груза или у огня.");
                at+=unit;
                if(voice){
                    boolean quiet=(s.page.allowed()&4)!=0;
                    s.button("voice",at,y,unit-2,22,quiet?"Со звуком":"Тишина",false,true,()->s.send(Wire.QUIET,0,0));
                    at+=unit;
                    s.button("skip",at,y,unit-2,22,"Дальше",false,true,()->s.send(Wire.SKIP,0,0));
                    s.help(at,y,unit-2,22,"Пропустить текущую реплику. На заказ и работу это не влияет.");
                    at+=unit;
                }
                s.button("hide",at,y,end-at,22,unit<78?"Скрыть":"Скрыть след",false,true,()->s.send(Wire.HIDE,0,0));
                s.help(at,y,end-at,22,"Скрывает выбранный след, сохраняя подсказку для груза. Вернуть направление можно клавишей "+Client.shortcut()+".");
            }
            case Wire.LOSSES -> {
                s.button("back",x,y,w/2-2,22,"К следам",true,true,()->s.send(Wire.BACK,0,0));
                s.button("dismiss",x+w/2,y,w-w/2,22,"Закрыть",false,true,s::onClose);
            }
            case Wire.LESSON -> {
                s.label("Разбор учебного боя",x+2,y+7,w/2-4,MUTE);
                s.button("ack",x+w/2,y,w-w/2,22,"Понятно",true,true,()->s.send(Wire.ACK,0,0));
            }
            default -> {
                int k=Math.min(107,w/3),first=-1;
                for(int i=0;i<s.page.lines().size();i++)if(s.page.lines().get(i).has(Wire.REST)){first=i;break;}
                boolean rest=first>=0;
                int b=rest?Math.min(101,w/3):0;
                s.label(s.page.preview(),x+3,y+7,w-k-b-9,MINT);
                if(rest){
                    int target=s.row().has(Wire.REST)?0:first;
                    s.button("switch",end-k-b-2,y,b-1,22,target==0?"Получено":"Владельцу",false,true,()->s.select(target));
                }
                s.button("dismiss",end-k,y,k,22,"Готово",true,true,s::onClose);
            }
        }
    }
    void draw(){
        int l=s.x+12,width=s.w-24,y=s.top;
        String note=s.review?"Проверь количество в каждой строке. Одна порция может включать вещи из разных мест.":s.page.hint();
        s.wrap(note,l,y,width,2,s.page.stow().equals("Внимание")?BAD:MUTE);
        int start=y+24,height=s.foot-start-7;
        if(s.row()==null){
            tile(s.g,l,start,width,height,WELL,IRON);
            int middle=l+width/2;
            String message=s.mode()==Wire.BOOK?"Нет открытых следов":s.mode()==Wire.LOSSES?"Пока ничего не забрали":"Сейф пуст";
            message=WhiteText.label(message);
            int offset=middle-(s.len(message)+23)/2,cy=start+height/2;
            s.g.renderItem(new net.minecraft.world.item.ItemStack(s.mode()==Wire.BOOK?net.minecraft.world.item.Items.COMPASS:
                s.mode()==Wire.LOSSES?net.minecraft.world.item.Items.PAPER:net.minecraft.world.item.Items.CHEST),offset,cy-8);
            s.text(message,offset+22,cy-4,SNOW);
            if(s.mode()==Wire.BOOK||s.mode()==Wire.LOSSES)footer(l,width,s.foot);
            else s.button("dismiss",l+width/3,s.foot,width/3,22,"Понятно",true,true,s::onClose);
            return;
        }
        int left=atSafe()?Math.min(164,Math.min(height,width*43/100)):width/2+2;
        ticketX=l+left+7;
        if(atSafe())compartments(l,start,left,height);
        else rows(l,start,left,height);
        int right=width-left-7;
        if(s.review)invoice(ticketX,start,right,height);
        else display(s.row(),ticketX,start,right,height);
        footer(l,width,s.foot);
    }
}
