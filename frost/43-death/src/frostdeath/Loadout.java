package frostdeath;

import static frostdeath.WinterPlate.*;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.*;

/** Vanilla spatial memory is useful even without the names. The separate tray is for real loose drops. */
final class Loadout {
    private final TrailScreen s;
    private static final String[] LABEL={"Ботинки","Поножи","Нагрудник","Шлем","Вторая рука","Рюкзак","Шея","Левое кольцо","Правое кольцо"};
    private final Map<Integer,Integer> grid=new HashMap<>();
    private final List<Integer> tray=new ArrayList<>();
    private int pitch,per=8;
    int first,ticketX;
    Loadout(TrailScreen screen){s=screen;}
    private static final int CORD=0xff171b16,HEM=0xff556451,LINING=0xff1a2a24;
    private void cloth(){
        int x=s.x,y=s.y,w=s.w,r=x+w;
        Kit.kit(s.g,x,y,w,s.h);
        s.label(s.page.title(),x+69,y+13,w-142,SNOW);
        s.button("close",r-31,y+9,19,16,"×",false,true,s::onClose);
        s.help(r-31,y+9,19,16,"Закрыть · Esc");
        s.tipSpace(s.top,s.foot-17);
    }
    private boolean done(){return s.mode()==Wire.DONE;}
    void render(GuiGraphics graphics,int mx,int my){
        s.prepare(graphics,mx,my);
        if(parcel()){counter();return;}
        s.w=Math.min(508,s.width-12);
        s.h=Math.min(261,s.height-10);
        s.x=(s.width-s.w)/2;
        s.y=s.height-s.h-Math.min(11,Math.max(4,(s.height-s.h)/3));
        s.top=s.y+32;s.foot=s.y+s.h-32;s.bottom=s.foot-3;
        cloth();
        draw();
    }
    // A held delivery without home slots is picked up at the desk. The armour
    // board remains available for an owner's recoverable equipment.
    private boolean parcel(){
        return !s.page.lines().isEmpty()&&s.page.lines().stream().allMatch(v->v.has(Wire.PARCEL));
    }
    private void counter(){
        var g=s.g;
        var rows=s.page.lines();
        boolean issued=done();
        int size=rows.size();
        boolean crowded=!issued&&rows.stream().anyMatch(a->a.has(Wire.LEFT));
        boolean full=crowded&&rows.stream().allMatch(a->a.has(Wire.NO_ROOM));
        s.w=Math.min(440,s.width-12);
        s.h=Math.min(Math.max(222,178+Math.min(3,size)*26),s.height-10);
        s.x=(s.width-s.w)/2;
        s.y=s.height-s.h-Math.min(11,Math.max(4,(s.height-s.h)/3));
        s.foot=s.y+s.h-31;s.top=s.y+29;s.bottom=s.foot-3;
        int x=s.x+10,y=s.top,w=s.w-20,h=s.foot-y-24;
        int note=Math.min(181,Math.max(117,(w-8)*43/100)),wide=w-note-7;
        ticketX=x+wide+7;
        s.tipColumn(x,ticketX-3);s.tipSpace(y,s.foot-19);
        Kit.machine(g,s.x,s.y,s.w,s.h,1);
        s.label(s.page.title(),s.x+26,s.y+9,s.w-60,SNOW);
        s.button("close",s.x+s.w-23,s.y+6,16,15,"×",false,true,s::onClose);
        s.help(s.x+s.w-23,s.y+6,16,15,"Закрыть · Esc");
        int pitch=h>=151?26:24;
        per=Math.max(1,(h-20)/pitch);
        s.visible=per;
        turn(0);
        int page=first/per+1,total=(size-1)/per+1;
        s.label("Стопок · "+size,x+2,y+5,wide-(total>1?76:3),issued?MINT:GOLD);
        if(total>1){
            var n=page+" / "+total;
            int width=Math.max(30,s.len(n)+4);
            buttonPage(x+wide-width-36,y,-1);buttonPage(x+wide-18,y,1);
            s.center(n,x+wide-18-width/2,y+5,SNOW);
        }
        tile(g,x,y+19,wide,h-19,NIGHT,SHADE);
        for(int i=first;i<Math.min(first+per,size);i++){
            int at=i,j=y+20+(i-first)*pitch;
            var v=rows.get(i);
            boolean focus=s.selected==i,over=s.over(x+1,j,wide-2,pitch-1);
            tile(g,x+1,j,wide-2,pitch-1,focus?PINE:over?IRON:WELL,focus?GOLD:over?MUTE:NIGHT);
            Kit.pocket(g,x+4,j+(pitch-20)/2,19,focus?2:issued?6:1);
            g.renderItem(s.icon(v),x+6,j+(pitch-16)/2);
            String qty="×"+v.count();
            s.label(s.name(v),x+27,j+(pitch-18)/2,wide-35-s.len(qty),SNOW);
            s.right(qty,x+wide-5,j+(pitch-18)/2,GOLD);
            String place=full?"На хранении":!issued&&v.has(Wire.NO_ROOM)?"Не поместится":v.result();
            s.label(place,x+27,j+(pitch-18)/2+10,wide-31,full?GOLD:v.has(Wire.LEFT)&&!issued?BAD:MINT);
            s.hit("item-"+v.key(),x+1,j,wide-2,pitch-1,()->s.select(at));
            s.help(x+1,j,wide-2,pitch-1,s.name(v)+" ×"+v.count()+"\n"+v.result()+"\n"+v.detail());
        }
        int tail=y+20+Math.min(per,size-first)*pitch;
        int tailHeight=y+h-tail;
        if((crowded||issued)&&tailHeight>=26)bagView(x+6,tail+4,wide-12,tailHeight-7);
        else if(!issued&&!crowded&&tailHeight>=27&&rows.size()>1)
            s.wrap("Выбери стопку, чтобы забрать часть.",x+7,tail+6,wide-14,(tailHeight-6)/10,MUTE);
        card(ticketX,y,note,h);
        tile(g,x,s.foot-20,w,16,LINING,HEM);
        blink(g,x+7,s.foot-12,crowded?BAD:MINT);
        s.label(s.page.hint(),x+15,s.foot-16,w-19,SNOW);
        s.help(x,s.foot-20,w,16,s.page.hint());
        if(issued){receipt(x,s.foot,w);return;}
        int button=Math.min(156,w/2);
        s.label(crowded?s.page.preview():"Без доплаты",x+5,s.foot+7,w-button-9,crowded?GOLD:MINT);
        if(full){
            s.button("inventory",x+w-button,s.foot,button,22,"Открыть инвентарь",true,true,s::openPack);
            s.help(x+w-button,s.foot,button,22,"Заказ останется здесь. После сортировки нажми ПКМ по стойке.");
        }else{
            s.button("stow",x+w-button,s.foot,button,22,crowded?"Взять сколько влезет":"Забрать всё",true,true,()->s.send(Wire.STOW,0,0));
            s.help(x+w-button,s.foot,button,22,"Забрать в свободные ячейки.\n"+s.page.stow());
        }
    }
    private void bagView(int x,int y,int w,int h){
        var player=net.minecraft.client.Minecraft.getInstance().player;
        if(player==null)return;
        var bag=player.getInventory();
        int cells=0;
        for(int i=0;i<36;i++)if(!bag.getItem(i).isEmpty())cells++;
        int side=Math.min(11,Math.min((w-6)/9,(h-1)/4));
        int colour=cells==36?GOLD:MUTE;
        if(side<6||w-side*9<48){
            s.label("Инвентарь · "+cells+" / 36",x+2,y+2,w-4,colour);
            if(h>=20){
                int dx=Math.max(2,(w-5)/36);
                for(int i=0;i<36;i++){
                    int l=x+2+i*dx;
                    s.g.fill(l,y+14,l+dx-1,y+18,bag.getItem((i+9)%36).isEmpty()?LIP:BRASS);
                }
            }
            return;
        }
        int label=x+side*9+5;
        int line=y+(h-4*side)/2;
        for(int i=0;i<36;i++){
            int l=x+i%9*side,t=line+i/9*side+(i>=27?1:0);
            var stack=bag.getItem((i+9)%36);
            tile(s.g,l,t,side,side,WELL,stack.isEmpty()?LIP:i>=27?BRASS:IRON);
            if(stack.isEmpty())continue;
            float k=(side-2)/16f;
            var pose=s.g.pose();pose.pushPose();pose.translate(l+1,t+1,0);pose.scale(k,k,1);
            s.g.renderItem(stack,0,0);pose.popPose();
            s.help(l,t,side,side,stack.getHoverName().getString()+" ×"+stack.getCount());
        }
        int span=x+w-label;
        if(span>=59)s.label("Инвентарь",label,y+h/2-10,span,MUTE);
        s.label(cells+" / 36",label,y+h/2+1,span,colour);
    }
    private void receipt(int x,int y,int width){
        // Keep the result and counts next to the button, out of the vanilla toast column.
        int h=22,r=x+width,button=Math.min(128,width/3);
        tile(s.g,x,y,width-button-4,h,LINING,CORD);
        s.label(s.page.preview(),x+5,y+7,width-button-14,MINT);
        s.help(x,y,width-button-4,h,s.page.preview()+"\n"+s.page.hint());
        s.button("dismiss",r-button,y,button,h,"Готово",true,true,s::onClose);
    }
    private void result(int x,int y,int w,int h,Wire.Line v){
        int l=x+7,end=y+h-7;
        tile(s.g,l,end-22,w-14,21,0xffddd8b0,TEAL);
        s.center("ВЫДАНО",x+w/2,end-15,TEAL);
        int room=end-y-71;
        s.label("Получено ×"+v.count(),l,y+34,w-14,TEAL);
        s.wrap(v.result(),l,y+47,w-14,Math.max(1,Math.min(2,room/10)),INK);
        if(room>=44&&!v.has(Wire.PARCEL))s.wrap("Было · "+v.source(),l,y+72,w-14,(room-25)/10,NOTE);
        s.help(l,y+34,w-14,end-y-58,s.name(v)+" ×"+v.count()+"\n"+v.source()+" → "+v.result()+"\n"+v.detail());
    }
    private void index(){
        grid.clear();tray.clear();
        for(int i=0;i<s.page.lines().size();i++){
            int cell=s.page.lines().get(i).cell();
            if(cell<0||cell>44||grid.putIfAbsent(cell,i)!=null)tray.add(i);
        }
    }
    void reveal(int i){
        index();int n=tray.indexOf(i);
        if(n>=0&&(n<first||n>=first+per))first=n/per*per;
    }
    void turn(int by){first=Math.clamp(first+by*per,0,Math.max(0,(tray.size()-1)/per*per));}
    private void empty(GuiGraphics g,int x,int y,int cell){
        boolean hot=cell>=0&&cell<9;
        if(hot)s.label(String.valueOf(cell+1),x+4,y+4,10,LIP);
        if(cell<36||cell>44)return;
        Kit.empty(g,x+(pitch-16)/2,y+(pitch-16)/2,cell);
    }
    private void slot(int x,int y,int cell){cell(x,y,cell,grid.getOrDefault(cell,-1));}
    private void cell(int x,int y,int cell,int index){
        var g=s.g;
        int size=pitch-1;
        var v=index<0?null:s.page.lines().get(index);
        boolean active=index==s.selected&&v!=null;
        boolean hover=s.over(x,y,size,size);
        boolean conflict=!done()&&v!=null&&(v.has(Wire.CROWDED)||v.has(Wire.LEFT));
        Kit.pocket(g,x,y,size,active?2:hover?1:conflict?7:v==null?3:done()?6:4);
        if(active)g.renderOutline(x,y,size,size,GOLD);
        else if(hover)g.renderOutline(x,y,size,size,ICE);
        if(v==null){
            empty(g,x,y,cell);
            if(hover){
                String t=cell<9?"Пояс "+(cell+1):cell<36?"Ячейка "+(cell-8):LABEL[cell-36];
                s.explain(t+" · пусто");
            }
            return;
        }
        var image=s.icon(v);
        int a=x+(pitch-16)/2,b=y+(pitch-16)/2;
        g.renderItem(image,a,b);
        if(v.count()>1)g.renderItemDecorations(net.minecraft.client.Minecraft.getInstance().font,image,a-1,b-1,""+v.count());
        g.pose().pushPose();g.pose().translate(0,0,225);
        if(v.variable()>0){
            int life=Math.min(13,Math.max(1,(v.variable()-1)*13/1000));
            int u=x+(pitch-13)/2;
            g.fill(u-1,y+size-5,u+14,y+size-2,CORD);
            g.fill(u,y+size-4,u+life,y+size-3,life<3?BAD:life<7?GOLD:MINT);
        }
        if(v.has(Wire.ACTIVE))g.fill(x+3,y+size-2,x+size-3,y+size,GOLD);
        if(v.has(Wire.ENCHANTED))g.fill(x+2,y+2,x+4,y+4,0xffd7a3ff);
        if(conflict||v.has(Wire.CLOSED_ROW)){
            g.fill(x+size-6,y,x+size,y+6,RUST);
            g.fill(x+size-4,y+1,x+size-2,y+3,GOLD);g.fill(x+size-4,y+4,x+size-2,y+5,GOLD);
        }
        g.pose().popPose();
        s.hit("item-"+v.key(),x,y,size,size,()->s.select(index));
        if(hover)s.explain(s.name(v)+"  ×"+v.count()+"\n"+v.source()+" → "+v.result()+"\n"+v.detail());
    }
    void draw(){
        var g=s.g;
        int x=s.x+11,y=s.top;
        pitch=s.w>=468?22:s.w>=405?20:s.w>=346?18:17;
        boolean narrow=s.w<386;
        int vest=2*pitch+(narrow?4:28),ox=x+vest+6;
        int left=vest+6+9*pitch,cap=s.foot-20;
        ticketX=x+left+7;
        int right=s.x+s.w-11-ticketX;
        s.tipColumn(s.x+6,ticketX-1);
        s.label(narrow?"Броня":"Снаряжение",x,y+1,vest+3,GOLD);
        s.text("Инвентарь",ox,y+1,MUTE);
        if(done())s.right("Получено",ox+pitch*9-1,y+1,MINT);
        else if(s.page.lines().stream().anyMatch(v->v.has(Wire.CROWDED)))
            s.right("!  Занято",ox+pitch*9-1,y+1,BAD);
        else s.right("До гибели",ox+pitch*9-1,y+1,ICE);
        int a=y+13;
        tile(g,x-2,a-2,vest+4,pitch*5+3,0xff233029,LINING);
        if(!narrow)body(g,x+pitch+14,a+2*pitch-25);
        int[] cells={40,41,42,43,44};
        for(int i=0;i<4;i++)slot(x,a+i*pitch,39-i);
        for(int i=0;i<cells.length;i++)slot(x+vest-pitch,a+i*pitch,cells[i]);
        for(int i=9;i<36;i++)slot(ox+i%9*pitch,a+(i/9-1)*pitch,i);
        int belt=a+3*pitch+13;
        s.label("Пояс",ox,belt-11,49,MUTE);
        if(s.page.lines().stream().anyMatch(v->v.has(Wire.ACTIVE)))
            s.right("Золотая риска · в руке",ox+pitch*9-1,belt-11,GOLD);
        for(int i=0;i<9;i++)slot(ox+i*pitch,belt,i);
        int spare=Math.max(belt+pitch+4,a+5*pitch+2);
        if(!tray.isEmpty()){
            per=Math.max(2,(left-84)/pitch);
            turn(0);
            s.label("Ещё",x,spare+5,28,GOLD);
            buttonPage(x+27,spare,-1);
            for(int j=0;j<per&&first+j<tray.size();j++)cell(x+48+j*pitch,spare,-1,tray.get(first+j));
            buttonPage(x+left-19,spare,1);
            s.help(x,spare,25,18,"Без прежнего места, под печатью или из рюкзака. Стопок "+tray.size()+".");
        }else if(!done()){
            int free=cap-spare;
            if(free>=10)s.wrap(s.page.hint(),x,spare+1,left,Math.max(1,free/10),MUTE);
        }
        card(ticketX,y,right,cap-y);
        boolean legacy=s.page.action().equals("В инвентарь");
        int width=s.w-22;
        if(done()){
            tile(g,x,s.foot-16,width,15,LINING,HEM);
            blink(g,x+8,s.foot-9,MINT);
            s.label(s.page.hint(),x+17,s.foot-13,width-21,SNOW);
            receipt(x,s.foot,width);return;
        }
        int split=legacy?width:Math.min(width/2,179);
        boolean stow=legacy||s.over(x+width-split,s.foot,split,22);
        var summary=stow?s.page.stow():s.page.preview();
        tile(g,x,s.foot-16,width,15,LINING,HEM);
        blink(g,x+8,s.foot-9,summary.contains("Останется")?BAD:MINT);
        s.label(summary,x+17,s.foot-13,width-21,SNOW);
        s.help(x,s.foot-16,width,15,summary+"\n"+s.page.hint());
        if(!legacy){
            s.button("restore",x,s.foot,width-split-3,22,s.page.action(),true,true,()->s.send(Wire.ALL,0,0));
            s.help(x,s.foot,width-split-3,22,"Сначала займём прежние места. Новая экипировка останется на тебе.\n"+s.page.preview());
        }
        s.button("stow",x+width-split,s.foot,split,22,"В инвентарь",legacy,true,()->s.send(Wire.STOW,0,0));
        s.help(x+width-split,s.foot,split,22,"Ничего не надевать. Сложить в свободные ячейки.\n"+s.page.stow());
    }
    private void buttonPage(int x,int y,int step){
        s.button(step>0?"next":"prev",x,y,18,18,step>0?"›":"‹",false,
            step>0?first+per<tray.size():first>0,()->turn(step));
    }
    private void card(int x,int y,int width,int h){
        var v=s.row();
        boolean packet=v!=null&&v.has(Wire.PARCEL);
        if(packet)Kit.note(s.g,x,y,width,h,true);else ticket(s.g,x,y,width,h);
        if(v==null)return;
        s.ticketHeader(x,y,width,v);
        if(done()){result(x,y,width,h,v);return;}
        int left=x+8,w=width-15,end=y+h-7;
        int yy=y+35;
        boolean blocked=v.has(Wire.CLOSED_ROW);
        s.label(blocked?"Под печатью":packet?"В стопке · "+v.count():w<100?v.source():"Было · "+v.source(),left,yy,w,NOTE);
        if(packet&&s.page.lines().stream().allMatch(row->row.has(Wire.NO_ROOM))){
            boolean detail=v.has(Wire.PACK)||v.variable()>0||v.has(Wire.ENCHANTED);
            s.wrap(detail?v.detail():"Только для тебя. Без доплаты.",left,yy+13,w,Math.max(1,(end-yy-41)/10),NOTE);
            tile(s.g,left,end-23,w,21,0xffebcc9d,RUST);
            s.center("ОТЛОЖЕНО",left+w/2,end-16,RUST);
            s.help(left,y+32,w,end-y-32,"Хранится на стойке до получения.\n"+v.detail());
            return;
        }
        int after=s.wrap(v.result().equals(v.source())?(w<98?"Туда же":"На прежнее место"):v.result(),left,yy+12,w,2,v.has(Wire.CROWDED)||v.has(Wire.LEFT)||blocked?RUST:TEAL);
        int room=end-(blocked?0:v.count()>1?40:21);
        if(room-after>=13){
            String msg=packet&&!v.has(Wire.PACK)&&v.variable()==0&&!v.has(Wire.ENCHANTED)?
                (v.has(Wire.NO_ROOM)?"Останется в заказе.":v.count()>1?"Колесо меняет количество.":"Без доплаты."):blocked||v.has(Wire.PACK)||v.variable()>0||v.has(Wire.ENCHANTED)?v.detail():
                v.has(Wire.CROWDED)?"Новая вещь останется на месте.":v.detail().isBlank()?
                "В стопке "+v.count():v.detail();
            if(w<90)msg=msg.replace("С вещами. ","").replace("инструментов ","инстр. ").replace("Прочность ","Ресурс ").replace(" из ","/");
            s.wrap(msg,left,after+4,w,(room-after-3)/10,NOTE);
        }
        s.help(left,y+32,w,room-y-32,v.source()+" → "+v.result()+"\n"+v.detail());
        if(blocked)return;
        if(v.count()>1){
            if(w<82){
                s.button("minus",left,end-39,16,17,"−",false,s.n>1,()->s.change(s.n-1));
                s.center(""+s.n,left+w/2,end-34,INK);
                s.button("plus",left+w-16,end-39,16,17,"+",false,s.n<s.max(v),()->s.change(s.n+1));
            }else s.stepper(left,end-39,w,v);
        }
        s.button("take",left,end-20,w,20,(w<99?"Взять ×":"Забрать ×")+s.n,false,true,()->s.send(Wire.TAKE,v.key(),s.n));
        s.help(left,end-20,w,20,packet?"Забрать часть этой стопки. Остальное останется у приёмщика.":"Вернуть только выбранную вещь. Полностью занятые ячейки не заменяются.");
    }
}
