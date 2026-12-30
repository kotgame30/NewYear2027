package frostdeath;

import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.*;
import org.lwjgl.glfw.GLFW;
import static frostdeath.WinterPlate.*;
import static frostdeath.Contraband.Action;

/** A steel parts bin, an order slip and, after a quote, the two real destinations.
 * No draft is money. No price or item is accepted from a local preview. */
final class JobSheet {
    private static final int PLATE=0xff263538,LIGHT=0xff495957,RUBBER=0xff141e20,
        CREAM=0xfff3e5c4,RULE=0xffc7b788,PRINT=0xff382e24,LEAD=0xff58473a,
        GREEN=0xff215b46,ORANGE=0xff974324,FRAME=0xff121716,RIVET=0xff98876a,
        RED=0xff84392a,BLUE=0xff153e43;
    private static final ItemStack TAG=new ItemStack(Items.TRIPWIRE_HOOK);
    private final TrailScreen s;
    private GuiGraphics g;
    private boolean ledger,deposit,reopenBid;
    private int bid;
    private int pledge,cap,cols=1,pageLines,px,py,pw,ph,tx,ty,tw,th;
    // The server sends the ordered receipt in one piece. The owner's leftovers
    // are a separate fold, never mixed into pagination of what changes hands.
    private int seam,paidCursor,restCursor;
    private boolean restFold;
    private void indexBill(){
        seam=0;restFold=false;paidCursor=0;
        if(!receipted()&&s.mode()!=Wire.VERIFY)return;
        int n=0;
        for(var row:lines()){
            if(row.has(Wire.REST))break;
            n++;
        }
        if(n==0||n==lines().size())return;
        for(int i=n;i<lines().size();i++)if(!lines().get(i).has(Wire.REST))return;
        seam=n;restCursor=n;
        if(s.selected>=n)s.select(0);
    }
    private int from(){return restFold?seam:0;}
    private int through(){return seam!=0&&!restFold?seam:lines().size();}
    private void fold(){
        if(seam==0)return;
        if(restFold)restCursor=s.selected;else paidCursor=s.selected;
        restFold=!restFold;
        s.enterPage();select(restFold?restCursor:paidCursor);s.reset();
    }
    private int focus=-1,scope,first,desired,mode;
    private record Choice(int count,int cost,int size,int family,String item,String kind,String where,String state){
        boolean same(Wire.Line v){
            return cost==v.cost()&&size==v.portion()&&item.equals(v.icon())&&kind.equals(v.name())&&
                where.equals(v.source())&&state.equals(v.result());
        }
    }
    private final Map<Integer,Choice> last=new LinkedHashMap<>();
    JobSheet(TrailScreen screen){s=screen;}
    static boolean basket(int mode){
        return mode==Wire.PRICE||mode==Wire.PUBLIC||mode==Wire.REDEEM||mode==Wire.FIXED;
    }
    boolean supports(){
        return switch(s.mode()){
            case Wire.PRICE,Wire.FIXED,Wire.REDEEM,Wire.PUBLIC,Wire.VERIFY,Wire.SETTLED,
                 Wire.DESK,Wire.REPORTS,Wire.JOB,Wire.STOP_JOB,Wire.STUB->true;
            default->false;
        };
    }
    void remember(){
        if(s.page==null||!basket(s.mode())||s.page.counterScope()==0)return;
        reopenBid=deposit;
        bid=pledge;
        focus=s.row()==null?-1:s.row().key();
        first=s.scroll;desired=s.n;scope=s.page.counterScope();mode=s.mode();
        last.clear();
        for(var item:s.page.lines()){
            int n=s.cart.getOrDefault(item.key(),0);
            if(n>0)last.put(item.key(),new Choice(n,item.cost(),item.portion(),item.family(),
                item.icon(),item.name(),item.source(),item.result()));
        }
    }
    void update(){
        deposit=false;pledge=0;indexBill();
        if(!basket(s.mode())||s.row()==null){if(s.mode()!=Wire.VERIFY)scope=0;return;}
        if(scope==0||mode!=s.mode()||s.page.counterScope()!=scope){
            if(paying()&&lines().size()==1&&s.max(s.row())>0)s.setAmount(s.row(),s.n);
            return;
        }
        // A server refresh may compact the source list. Never transfer an intent
        // to the item that slid into the old screen position. Drop changed totals.
        int next=-1;
        for(int i=0;i<lines().size();i++){
            var item=lines().get(i);var draft=last.get(item.key());
            if(item.key()==focus)next=i;
            if(draft!=null&&draft.same(item)&&draft.count<=s.max(item))s.cart.put(item.key(),draft.count);
        }
        s.scroll=first;s.select(next>=0?next:0);
        if(next>=0)s.change(desired);
        if(reopenBid&&work()&&last.size()==s.cart.size()){
            cap=maxBid(s.subtotal());
            if(cap>0){deposit=true;change(bid);}
        }
        s.reveal=true;
    }
    private List<Wire.Line> lines(){return s.page.lines();}
    private int maxBid(int cost){return s.page.funds()<0?cost-1:Math.min(s.page.funds(),cost);}
    private boolean paying(){return s.mode()==Wire.REDEEM||s.mode()==Wire.PUBLIC;}
    private boolean receipted(){return s.mode()==Wire.SETTLED;}
    private boolean work(){return s.mode()==Wire.REDEEM&&s.page.permits(Action.WORK)&&s.subtotal()>0;}
    private boolean news(){return s.mode()==Wire.REPORTS;}
    private boolean desk(){return s.mode()==Wire.DESK||news();}
    private boolean job(){return s.mode()==Wire.JOB||s.mode()==Wire.STOP_JOB;}
    private boolean fixed(){return s.mode()==Wire.FIXED;}
    private void check(Action a,Map<Integer,Integer> items,int tender){
        if(s.page.permits(a))s.send(Wire.CHECK,a.ordinal(),tender,items);
    }
    private void close(){s.onClose();}
    private void undo(){s.send(Wire.BACK,0,0);}
    private void buttons(String id,int x,int w,String name,boolean active,boolean on,Runnable action){
        s.button(id,x,s.foot,w,20,name,active,on,action);
    }
    private void select(int slot){
        if(!lines().isEmpty())s.select(Math.clamp(slot,from(),through()-1));
        s.reveal=true;
    }
    private void shift(int delta){
        if(pageLines<1)return;
        int goal=Math.clamp(s.scroll-from()+delta*pageLines,0,Math.max(0,through()-from()-1));
        s.scroll=from()+goal/pageLines*pageLines;
        s.reveal=false;s.reset();
    }
    private void change(int n){pledge=Math.clamp(n,0,cap);}
    boolean scroll(double x,double y,int d,boolean shift){
        if(d==0)return false;
        if(deposit)change(pledge+d*(shift?10:1));
        else if(basket(s.mode())&&x>=px&&s.row()!=null&&!fixed()&&!s.row().has(Wire.SPECIAL))
            s.change(s.n+d*(shift?8:1));
        else if(pageLines>0)shift(-d);
        s.reset();return true;
    }
    private void acceptRow(Wire.Line item){
        if(item==null||s.sent||news())return;
        if(desk()){
            if(!item.has(Wire.CLOSED_ROW))s.send(Wire.OPEN,item.key(),0);
        }else if(!fixed()&&basket(s.mode())&&!item.has(Wire.SPECIAL)&&!item.has(Wire.INCLUDED)){
            if(s.cart.containsKey(item.key())&&s.cart.get(item.key())==s.n)s.setAmount(item,0);
            else if(s.cart.size()<Wire.BASKET&&s.max(item)>0)s.setAmount(item,s.n);
        }
    }
    boolean key(int key){
        if(key==GLFW.GLFW_KEY_ESCAPE&&news()){undo();return true;}
        if(key==GLFW.GLFW_KEY_ESCAPE&&restFold){fold();return true;}
        if(key==GLFW.GLFW_KEY_ESCAPE&&deposit){deposit=false;s.enterPage();s.reset();return true;}
        if(deposit){
            if(key==GLFW.GLFW_KEY_LEFT||key==GLFW.GLFW_KEY_RIGHT){change(pledge+(key==GLFW.GLFW_KEY_LEFT?-1:1));return true;}
            return false;
        }
        if(key==GLFW.GLFW_KEY_ESCAPE&&(s.mode()==Wire.VERIFY||s.mode()==Wire.STUB)){undo();return true;}
        if(s.row()==null||s.sent)return false;
        if(key==GLFW.GLFW_KEY_SPACE&&!s.focusedControl()&&(desk()||basket(s.mode()))){
            acceptRow(s.row());s.reset();return true;
        }
        if(key==GLFW.GLFW_KEY_PAGE_UP||key==GLFW.GLFW_KEY_PAGE_DOWN){
            select(s.selected+(key==GLFW.GLFW_KEY_PAGE_UP?-pageLines:pageLines));s.reset();return true;
        }
        if(key==GLFW.GLFW_KEY_UP||key==GLFW.GLFW_KEY_DOWN||key==GLFW.GLFW_KEY_LEFT||key==GLFW.GLFW_KEY_RIGHT){
            int d=(key==GLFW.GLFW_KEY_UP||key==GLFW.GLFW_KEY_LEFT)?-1:1;
            if(key==GLFW.GLFW_KEY_UP||key==GLFW.GLFW_KEY_DOWN)select(s.selected+d*cols);
            else if(cols>1&&!TrailScreen.hasShiftDown())select(s.selected+d);
            else if(basket(s.mode()))s.change(s.n+d);
            s.reset();return true;
        }
        return false;
    }
    private void fill(int x,int y,int w,int h,int color){if(w>0&&h>0)g.fill(x,y,x+w,y+h,color);}
    private void groove(int x,int y,int w,int h,int fill){
        tile(g,x,y,w,h,fill,FRAME);
        this.fill(x+1,y+1,w-2,1,0x9905090b);
        this.fill(x+1,y+h-1,w-2,1,0xff556260);
    }
    private void slip(int x,int y,int w,int h){
        Kit.note(g,x,y,w,h,true);
    }
    private void rule(int x,int y,int w){for(int i=0;i<w-3;i+=5)fill(x+i,y,3,1,RULE);}
    private void box(String title){
        int x=s.x,y=s.y,w=s.w,h=s.h;
        Kit.machine(g,x,y,w,h,s.mode()==Wire.PUBLIC?2:s.mode()==Wire.REDEEM?1:0);
        int right=x+w-28;
        if(s.ticks>0){
            String stamp=Wire.time(s.ticks);
            int size=s.len(stamp)+11;
            groove(right-size,y+7,size,13,RUBBER);
            s.right(stamp,right-5,y+9,s.ticks<1200?BAD:CREAM);
            s.help(right-size,y+6,size,14,s.mode()==Wire.REDEEM||job()?"До продажи. Считается только твоё время в выживании.":"Оставшийся срок этой партии.");
            right-=size+4;
        }
        if(basket(s.mode())&&!deposit){
            String view=ledger?(paying()?"Полка":"Лоток"):"Список";
            int size=s.len(view)+12;
            s.button("layout",right-size,y+6,size,15,view,false,true,()->{ledger=!ledger;s.reveal=true;s.enterPage();});
            s.help(right-size,y+6,size,15,"Поменять вид, сохранив выбор.");
            right-=size+5;
        }
        s.label(title,x+26,y+9,right-x-29,CREAM);
        s.button("close",x+w-23,y+6,16,15,"×",false,true,this::close);
        s.help(x+w-23,y+6,16,15,"Закрыть · Esc");
        for(int a=0;a<4;a++)for(int j=0;j<3;j++)
            fill(x+12+a*7-j,s.foot-5+j,4,1,a%2==0?BRASS:FRAME);
        s.tipSpace(y+24,s.foot-5);
    }
    private void pager(int x,int y,int w,String title){
        int base=from(),nw=through()-base;
        if(s.reveal&&pageLines>0){s.scroll=base+(s.selected-base)/pageLines*pageLines;s.reveal=false;}
        s.scroll=base+Math.min(Math.max(0,s.scroll-base)/pageLines,(Math.max(0,nw-1)/pageLines))*pageLines;
        int end=x+w;
        if(nw>pageLines){
            var n=((s.scroll-base)/pageLines+1)+"/"+((nw+pageLines-1)/pageLines);
            int k=s.len(n)+6;
            s.button("prev",end-34-k,y,16,14,"‹",false,s.scroll>base,()->shift(-1));
            String key=n;
            s.right(key,end-17-k+3+s.len(key),y+3,MUTE);
            s.button("next",end-16,y,16,14,"›",false,s.scroll-base+pageLines<nw,()->shift(1));
            end-=36+k;
        }
        if(seam>0&&s.mode()==Wire.VERIFY){
            String toggle=restFold?"К выдаче":"Остаток · "+(lines().size()-seam);
            if(end-x<96)toggle=restFold?"К чеку":"Ещё "+(lines().size()-seam);
            int size=Math.min(end-x-3,s.len(toggle)+12);
            if(size>0){
                s.button("switch",end-size,y,size,14,toggle,false,true,this::fold);
                s.help(end-size,y,size,14,restFold?"Показать содержимое заказа.":"Что не входит в выдачу. Решение не изменится.");
                end-=size+2;
            }
        }
        if(end-x>36)s.label(title,x+2,y+3,end-x-5,GOLD);
    }
    private void count(int x,int y,int n){
        if(n<=1)return;
        g.pose().pushPose();g.pose().translate(0,0,218);
        String t=n>=1000?(n/1000)+"k":""+n;
        fill(x-s.len(t)-2,y-1,s.len(t)+3,9,0xc6111817);
        s.right(t,x,y,SNOW);
        g.pose().popPose();
    }
    private void image(Wire.Line v,int x,int y,int size){
        if(desk()&&(v.has(Wire.CARRIER_ROW)||v.icon().equals("minecraft:lantern"))){
            g.pose().pushPose();g.pose().translate(x,y,0);g.pose().scale(size/16f,size/16f,1);
            if(v.has(Wire.CARRIER_ROW))pack(g,0,0,1);else lantern(g,0,0);
            g.pose().popPose();return;
        }
        var stack=s.icon(v);
        if(size==16)g.renderItem(stack,x,y);
        else{
            g.pose().pushPose();g.pose().translate(x,y,0);
            g.pose().scale(size/16f,size/16f,1);
            g.renderItem(stack,0,0);g.pose().popPose();
        }
    }
    private boolean chosen(Wire.Line v){return s.cart.containsKey(v.key())||v.has(Wire.INCLUDED)||fixed();}
    private int glow(Wire.Line v){
        if(v.has(Wire.WORN_OUT))return BAD;
        if(v.has(Wire.SOLD))return GOLD;
        if(v.has(Wire.REST))return MUTE;
        if(v.has(Wire.INCLUDED))return 0xff8adcd8;
        if(chosen(v))return MINT;
        if(v.has(Wire.CLOSED_ROW))return BAD;
        if(v.has(Wire.SPECIAL))return 0xffc7a6e2;
        return s.rarity(v);
    }
    private String location(Wire.Line v){
        if(receipted()||s.mode()==Wire.VERIFY||desk()||job()||s.mode()==Wire.STUB)return v.hint();
        if(v.has(Wire.INCLUDED))return v.has(Wire.COIN)?"В опечатанном мешке":"Вся предметная доля";
        if(fixed())return "Вся партия";
        if(v.has(Wire.SPECIAL))return v.has(Wire.CLOSED_ROW)?"Заявка закрыта":"Вместо всей доли";
        if(v.has(Wire.CLOSED_ROW))return paying()?"Без ставки":v.has(Wire.RESTRICTED)?"Только хозяину":"Не войдёт в долю";
        if(chosen(v))return "В лотке ×"+s.cart.getOrDefault(v.key(),0);
        if(v.has(Wire.NO_COST))return "Бесплатно";
        if(paying())return v.cost()+" мон."+(v.portion()>1?" за "+v.portion()+" шт.":" за шт.");
        int fit=s.max(v);
        return fit==0?"Убери часть из лотка":fit==v.count()?"Вся стопка":"До "+fit+" шт.";
    }
    private void row(int i,int x,int y,int w,int h,boolean icon){
        var v=lines().get(i);
        boolean hover=s.over(x,y,w,h),hot=s.selected==i;
        int edge=hot?GOLD:hover?SNOW:FRAME;
        int color=hover?0xff455957:hot?0xff315756:chosen(v)?0xff233e38:v.has(Wire.SOLD)?0xff47342a:RUBBER;
        if(icon){
            Kit.pocket(g,x,y,w,hot?2:hover?1:chosen(v)?6:v.has(Wire.CLOSED_ROW)?7:0);
            if(hot||hover)g.renderOutline(x,y,w,h,edge);
            int ax=x+(w-16)/2,ay=y+(h-16)/2;
            if(v.has(Wire.WORN_OUT))Kit.mark(g,x+1,y+h-9,false,true,BAD);
            if(v.has(Wire.INSIDE))fill(x+1,y+1,2,h-2,0xffa97754);
            image(v,ax,ay,16);
            count(x+w-2,y+h-9,v.count());
            if(chosen(v)||v.has(Wire.CLOSED_ROW)||v.has(Wire.SPECIAL)||v.has(Wire.SOLD)||v.has(Wire.REST)){
                fill(x+1,y+1,6,6,RUBBER);
                fill(x+2,y+2,4,4,glow(v));
            }
        }else{
            tile(g,x,y,w,h,color,edge);
            fill(x+1,y+2,2,h-4,glow(v));
            image(v,x+5,y+(h-16)/2,16);
            String n=v.count()>1?"×"+v.count():"";
            int nw=s.len(n);
            var head=s.name(v);
            if(v.has(Wire.INCLUDED)&&s.len(head)>w-31-nw)head=v.has(Wire.COIN)?"Монеты":"Патроны";
            s.label(head,x+25,y+(h-18)/2,w-31-nw,SNOW);
            s.right(n,x+w-4,y+(h-18)/2,GOLD);
            s.label(v.has(Wire.PARKED)?"На стойке":location(v),x+25,y+(h-18)/2+10,w-29,glow(v));
        }
        String info=s.name(v)+" ×"+v.count()+"\n"+location(v);
        if(!v.source().isBlank())info+="\n"+v.source();
        if(!v.result().isBlank()&&!v.result().equals(location(v)))info+="\n"+v.result();
        s.help(x,y,w,h,info+"\n"+v.detail());
        s.hit("row-"+v.key(),x,y,w,h,()->{
            if(TrailScreen.hasShiftDown()&&basket(s.mode())){select(i);acceptRow(v);}
            else select(i);
        });
    }
    private void list(String title,int top,int height,boolean grid){
        int w=tw-6,cell=tw<168?21:23;
        cols=grid?Math.max(1,w/cell):1;
        int pitch=grid?cell:height>=137?25:22;
        int count=Math.max(1,(height-17)/pitch);
        pageLines=count*cols;
        s.visible=pageLines;
        pager(tx,top,tw,title);
        int start=tx+3+(grid?(w-cols*cell)/2:0);
        int y=top+17;
        groove(tx,top+15,tw,height-15,0xff1a2829);
        for(int i=0;i<pageLines;i++){
            int index=s.scroll+i;
            int x=start+(i%cols)*cell,k=y+(i/cols)*pitch;
            if(index<through())row(index,x,k,grid?cell-1:w,pitch-1,grid);
            else if(grid){
                Kit.pocket(g,x,k,cell-1,5);
            }
        }
        if(!grid&&through()-from()<count&&s.mode()!=Wire.STUB&&!(s.mode()==Wire.VERIFY&&s.page.permits(Action.WORK))){
            // The dark lining continues under the list, with a folded receipt in the case.
            int a=y+(through()-from())*pitch+2;
            if(top+height-a>17){
                fill(tx+8,a,tw-16,1,0xff314344);
                for(int j=0;j<4;j++)fill(tx+10+7*j,a+5,4,2,LIGHT);
            }
        }
    }
    private void tray(int x,int y,int w,int h,String title,boolean extras){
        int bg=extras?0xff473529:0xff1e3f36,ink=extras?GOLD:MINT;
        groove(x,y,w,h,bg);
        s.label(title,x+5,y+4,w-10,ink);
        int at=x+5,icons=0,more=0;
        for(var v:lines()){
            if(receipted()||s.mode()==Wire.VERIFY){
                if(v.has(Wire.REST)||v.has(Wire.SOLD)!=extras)continue;
            }else if(!chosen(v)||v.has(Wire.INCLUDED)!=extras)continue;
            if(at+18>x+w-12){more++;continue;}
            if(h>=32){
                image(v,at,y+14,16);
                int n=basket(s.mode())?s.cart.getOrDefault(v.key(),v.count()):v.count();
                count(at+16,y+22,n);
                s.help(at,y+13,17,18,s.name(v)+" ×"+n+"\n"+(basket(s.mode())?"Перейти к вещи":v.hint()));
                final int slot=lines().indexOf(v);
                s.hit("trace-"+v.key(),at,y+13,17,18,()->select(slot));
            }
            at+=19;icons++;
        }
        if(h>=32&&icons==0)s.label(extras?"Нет":"Пусто",x+5,y+18,w-10,MUTE);
        if(h>=32&&more>0)s.right("+"+more,x+w-4,y+18,ink);
    }
    private int share(){
        // In the special rifle case all points buy the magazine. Sealed money
        // does not change the point budget, even in a mixed parcel.
        if(s.mode()==Wire.PRICE&&lines().stream().anyMatch(a->a.has(Wire.INCLUDED)&&!a.has(Wire.COIN)))return s.page.budget();
        return s.subtotal();
    }
    private String total(){
        int cost=share();
        if(paying())return s.cart.isEmpty()?"Ничего не выбрано":cost==0?"Бесплатно":"К оплате · "+Wire.coins(cost);
        if(fixed())return "Изъятие учтено";
        return cost==0?"Выбери добычу":cost>=s.page.budget()?"Вся доля выбрана":"В лотке · "+s.cart.size();
    }
    /** Same-price stack fragments contribute to one bid. Never advertise cash for a
     * fraction of a coin. The server independently re-quotes everything at confirmation. */
    private boolean canSell(){
        if(!s.page.permits(Action.SELL))return false;
        int available=s.page.budget()-s.subtotal();
        Map<Integer,Integer> stock=new HashMap<>();
        Map<Integer,Wire.Line> groups=new HashMap<>();
        for(var row:s.page.lines()){
            if(row.has(Wire.SPECIAL)||row.has(Wire.CLOSED_ROW))continue;
            int left=row.count()-s.cart.getOrDefault(row.key(),0);
            if(left<=0)continue;
            stock.merge(row.family(),left,Integer::sum);
            groups.putIfAbsent(row.family(),row);
        }
        for(var row:groups.values()){
            int need=row.variable();
            boolean coin=need>0&&stock.get(row.family())>=need;
            if(coin){
                int kept=s.sum(row.family());
                if(TrailScreen.price(row,kept+need)-TrailScreen.price(row,kept)<=available)return true;
            }
        }
        return false;
    }
    // Each compartment is one real lot line. A public price is per portion. No
    // names, original container locations or order references on a shared shelf.
    private void rack(){
        boolean open=s.mode()==Wire.PUBLIC;
        int tileH=Math.clamp((th-21)/Math.min(3,lines().size()),33,49);
        int height=th-17;
        int nr=Math.max(1,height/tileH);
        cols=tw>=206&&lines().size()>=nr*2?2:1;
        s.visible=pageLines=nr*cols;
        pager(tx,ty,tw,open?"В продаже · "+lines().size():"Можно вернуть · "+lines().size());
        int top=ty+16,box=tw/cols;
        int a=open?0xff30231b:0xff16292a,b=open?0xff57402b:0xff233a3b,c=open?0xffb88754:0xff628481;
        groove(tx,top,tw,th-16,a);
        int bottom=ty+th-2;
        for(int y=top+7;y<bottom;y+=8){
            fill(tx+2,y,tw-4,2,open?0xff442f21:0xff172c2f);
            fill(tx+2,y+2,tw-4,1,0x55252019);
        }
        int shown=0;
        for(int row=0;row<nr;row++){
            int y=top+row*tileH;
            if(row>0&&row*cols+s.scroll>=lines().size())break;
            int base=y+tileH-6;
            for(int col=0;col<cols;col++){
                int i=s.scroll+row*cols+col;
                if(i>=lines().size())break;
                var v=lines().get(i);
                int x=tx+3+col*box,w=box-6,h=tileH-9;
                boolean selected=s.selected==i,over=s.over(x,y+2,w,h);
                if(selected||over)tile(g,x,y+2,w,h,selected?open?0xff644931:0xff265052:b,selected?GOLD:SNOW);
                int size=Math.min(32,h-3),ix=x+3,iy=base-2-size;
                fill(ix+1,base-3,size-2,2,0x99321f17);
                image(v,ix,iy,size);count(ix+size,iy+size-9,v.count());
                int lx=x+size+7,lw=w-size-10,ly=y+3+(h-(h>=33?30:19))/2;
                s.label(s.name(v),lx,ly,lw,SNOW);
                int n=s.cart.getOrDefault(v.key(),0);
                if(h>=33){
                    String where=v.has(Wire.INSIDE)?"Из рюкзака":v.has(Wire.PACK)?"Корпус":v.hint();
                    s.label(v.result().isEmpty()?where:v.result(),lx,ly+10,lw,MUTE);
                    ly+=11;
                }
                String label=v.has(Wire.CLOSED_ROW)?"Нет ставки":v.has(Wire.NO_COST)?"Бесплатно":
                    v.cost()+" мон."+(v.portion()>1?" / "+v.portion()+" шт.":"");
                int tag=Math.min(lw,s.len(label)+5);
                fill(lx-1,ly+9,tag,11,open?0xfff0ce84:0xffc4ded3);
                s.label(label,lx+1,ly+11,tag-3,PRINT);
                if(n>0&&lw-tag>s.len("×"+n)+2)s.right("×"+n,lx+lw,ly+11,MINT);
                int slot=i;
                s.hit("row-"+v.key(),x,y+2,w,h,()->{select(slot);if(TrailScreen.hasShiftDown())acceptRow(v);});
                s.help(x,y+2,w,h,s.name(v)+" ×"+v.count()+"\n"+v.detail()+"\n"+(n>0?"К выдаче ×"+n:"Выбрать предмет"));
                shown++;
            }
            fill(tx+1,base,tw-2,5,b);fill(tx+2,base,tw-4,1,c);
            for(int i=0;i<2;i++){
                int x=i==0?tx+4:tx+tw-6;
                fill(x,base+1,2,2,RUBBER);fill(x,base+1,1,1,BRASS);
            }
        }
        int band=top+((shown+cols-1)/cols)*tileH;
        int rest=bottom-band;
        if(rest>31){
            int span=tw-20;
            int block=band+Math.min(8,(rest-31)/2);
            String header=open?"Общий остаток":"Только для тебя";
            s.label(header,tx+9,block,span,open?GOLD:MINT);
            String desc=open?"Кто первым подтвердит покупку, тот и получит вещь.":
                work()?"Работу можно начать без денег. Готовые этапы сохранятся.":
                    "Пока идёт личный срок, остальные эту вещь не увидят.";
            int rows=bottom-block-11-(!open&&bottom-block>=56?20:0);
            s.wrap(desc,tx+9,block+11,span,rows/10,MUTE);
            if(!open&&bottom-block>=56){
                s.button("history",tx+9,bottom-19,span,16,"Что уже забрали",false,true,()->s.send(Wire.HISTORY,0,0));
            }
        }
    }
    private void stub(){
        int a=px+8,b=py+8,w=pw-16,bt=py+ph-10;
        list("Выбыло · "+lines().size(),ty,th,false);
        var v=s.row();
        paperTitle(v,b,ph>=132);
        b+=ph>=132?31:23;
        s.label("Уже забрали ×"+v.count(),a,b,w,RED);
        rule(a,b+12,w);
        s.wrap(v.hint(),a,b+17,w,2,PRINT);
        if(bt-b>=50)s.wrap("В счёт выкупа не входит. Платить за эту часть не придётся.",a,b+40,w,(bt-b-40)/10,LEAD);
        int start=s.x+9,span=s.w-18;
        buttons("dismiss",start,span/2-2,"Закрыть",false,true,this::close);
        buttons("back",start+span/2,span-span/2,"К стойке",true,true,this::undo);
    }
    private void stock(){
        if(paying()&&!ledger){rack();item(s.row());return;}
        boolean fixed=fixed();
        boolean included=lines().stream().anyMatch(a->a.has(Wire.INCLUDED));
        int bottom=th>=149?37:0;
        int intake=th-bottom;
        list((paying()?"На полке":fixed?"В сейфе":"В мешке")+" · "+lines().size(),ty,intake,!ledger);
        if(bottom>0){
            int b=ty+intake+3,w=tw;
            if(included&&lines().stream().allMatch(a->a.has(Wire.INCLUDED)||a.has(Wire.CLOSED_ROW))){
                tray(tx,b,w,34,"Получу за доставку",true);
            }else if(included){
                int split=w/2+2;
                tray(tx,b,split-1,34,"Заберу",false);
                tray(tx+split,b,w-split,34,"С пломбой",true);
            }else tray(tx,b,w,34,fixed?"Довезено":paying()?"К выдаче":"Заберу",false);
        }
        item(s.row());
    }
    private void paperTitle(Wire.Line item,int top,boolean large){
        int x=px+7;
        int size=large?25:18;
        int w=pw-size-22;
        fill(x-1,top-1,size+2,size+2,0xffb49a67);
        fill(x,top,size,size,0xff3d4342);
        image(item,x+1,top+1,size-2);
        String n=s.name(item);
        if(s.len(n)>w)s.wrap(n,x+size+6,top+1,w,2,PRINT);
        else s.label(n,x+size+6,top+(size-8)/2,w,PRINT);
        s.help(x-1,top-2,pw-11,size+2,n+" ×"+item.count()+"\n"+item.detail());
    }
    private void item(Wire.Line v){
        int x=px+7,w=pw-14,y=py+8,bottom=py+ph-8;
        boolean large=ph>=148;
        paperTitle(v,y,large);
        y+=large?31:22;
        String count=total();
        int used=share();
        s.label(count,x,y,w,used==0?LEAD:RED);
        int slack=w-s.len(count)-7;
        if(!paying()&&!fixed()&&s.page.budget()>0&&s.page.budget()<=8&&slack>=5*s.page.budget()){
            for(int i=1;i<=s.page.budget();i++){
                fill(x+w-(s.page.budget()-i+1)*5,y+1,4,6,i<=used?GREEN:0xffbda274);
                if(i>used)fill(x+w-(s.page.budget()-i+1)*5+1,y+2,2,4,CREAM);
            }
        }
        rule(x,y+11,w);
        y+=15;
        if(fixed()||v.has(Wire.INCLUDED)){
            s.label(location(v),x,y,w,GREEN);
            s.wrap(v.has(Wire.INCLUDED)?v.detail():"Сейф уже вскрыт. Забери всю партию без второй платы.",x,y+13,w,Math.max(1,(bottom-y-13)/10),LEAD);
            return;
        }
        if(v.has(Wire.SPECIAL)){
            boolean open=s.page.permits(Action.APPLY)&&s.cart.isEmpty()&&!v.has(Wire.CLOSED_ROW);
            s.label(location(v),x,y,w,RED);
            s.wrap(s.cart.isEmpty()?v.detail():"Убери обычные вещи из лотка. Матрица займёт всю долю.",
                x,y+12,w,Math.max(1,(bottom-y-33)/10),PRINT);
            s.button("apply",x,bottom-18,w,18,"Подать заявку",true,open,()->check(Action.APPLY,Map.of(v.key(),1),0));
            return;
        }
        if(v.has(Wire.CLOSED_ROW)||s.max(v)==0){
            String explanation=s.max(v)==0&&!v.has(Wire.CLOSED_ROW)?"Убери из лотка часть вещей и попробуй снова.":v.detail();
            s.label(v.has(Wire.CLOSED_ROW)?location(v):"Не помещается",x,y,w,RED);
            s.wrap(explanation,x,y+13,w,Math.max(1,(bottom-y-13)/10),PRINT);
            return;
        }
        if(paying()&&v.count()==1){
            boolean chosen=s.cart.containsKey(v.key());
            String caption=chosen?"К выдаче ×1":"На полке ×1";
            String detail=v.result().isEmpty()?v.detail():v.result()+" · "+v.detail();
            int rows=(bottom-y-36)/10;
            if(rows>0)s.wrap(detail,x,y,w,rows,LEAD);
            s.label(caption,x,bottom-31,w,GREEN);
            s.button(chosen?"remove":"add",x,bottom-18,w,18,chosen?"Убрать из заказа":"В заказ",!chosen,
                chosen||s.cart.size()<Wire.BASKET,()->s.setAmount(v,chosen?0:1));
            return;
        }
        boolean single=v.count()==1;
        int base=bottom-(single?18:37);
        if(base-y>=25){
            String category=!v.result().isBlank()?v.result():v.has(Wire.INSIDE)||v.has(Wire.PACK)?v.source():v.hint()+" · ×"+v.count();
            s.label(category,x,y,w,v.has(Wire.WORN_OUT)?RED:LEAD);
            if(base-y>=38){
                int room=(base-y-25)/10;
                String why=v.has(Wire.PACK)||v.has(Wire.INSIDE)?v.source():v.detail();
                String offer=why.split("\\n",2)[0];
                if(offer.length()<why.length())s.wrap(offer,x,y+12,w,room,PRINT);
                else if(paying()||fixed()||v.has(Wire.PACK)||v.has(Wire.INSIDE))s.wrap(why,x,y+12,w,room,LEAD);
                else s.label(location(v),x,y+12,w,LEAD);
            }
            s.help(x,y,w,base-y-12,v.source()+"\n"+v.detail());
        }
        int delta=s.increment(v,s.n);
        String cost=v.has(Wire.NO_COST)?"Бесплатно":delta==0?"В той же порции":paying()?Wire.coins(delta):"до "+s.max(v)+" шт.";
        if(base-y>=10)s.label("×"+s.n+" из "+v.count()+" · "+cost,x,base-11,w,GREEN);
        if(!single)s.stepper(x,base,w,v);
        if(single&&s.cart.containsKey(v.key())){
            s.button("remove",x,bottom-18,w,18,"Убрать из лотка",false,true,()->s.setAmount(v,0));
        }else if(s.cart.containsKey(v.key())){
            int half=w/2;
            s.button("remove",x,bottom-18,half-1,18,"Убрать",false,true,()->s.setAmount(v,0));
            s.button("add",x+half,bottom-18,w-half,18,"Изменить",false,s.cart.get(v.key())!=s.n,()->s.setAmount(v,s.n));
        }else s.button("add",x,bottom-18,w,18,"В лоток ×"+s.n,true,s.cart.size()<Wire.BASKET,()->s.setAmount(v,s.n));
    }
    private void totals(){
        int x=s.x+9,w=s.w-18,h=w/2;
        boolean allowed=s.page.permits(Action.TAKE);
        if(fixed()){
            buttons("back",x,h-2,"К стойке",false,true,this::undo);
            buttons("review",x+h,w-h,"Забрать всё",true,allowed,()->check(Action.TAKE,Map.of(),0));
            return;
        }
        if(paying()){
            int money=s.subtotal();
            boolean privateSale=s.mode()==Wire.REDEEM;
            boolean selected=!s.cart.isEmpty(),funds=money==0||s.page.funds()<0||money<=s.page.funds();
            boolean possible=lines().size()<=Wire.BASKET&&lines().stream().noneMatch(r->r.has(Wire.CLOSED_ROW));
            boolean entire=possible&&lines().stream().allMatch(r->s.cart.getOrDefault(r.key(),0)==r.count());
            int a=Math.min(88,w/4);
            buttons("all",x,a-2,entire?"Очистить":"Выбрать всё",false,possible,()->{
                s.cart.clear();
                if(!entire)for(var r:lines())s.cart.put(r.key(),r.count());
                s.select(s.selected);
            });
            s.help(x,s.foot,a-2,20,"Выбрать все доступные стопки в этой партии.");
            int b=privateSale?(w-a)/2:Math.min(96,(w-a)/2);
            if(privateSale){
                int max=maxBid(money);
                String work=money>0?"Отработать "+s.page.durationFor(money):"Отработать";
                if(max>0&&money>0)work="Взнос и работа";
                buttons("work",x+a,b-2,work,!funds&&selected,work(),()->{
                    if(max<=0)check(Action.WORK,s.cart,0);
                    else{cap=max;deposit=true;pledge=0;s.enterPage();}
                });
                s.help(x+a,s.foot,b-2,20,work()?"Можно без монет. Взнос сокращает работу. Сначала увидишь расчёт.":"Добавь в лоток то, что хочешь вернуть.");
            }else buttons("back",x+a,b-2,"К стойке",false,true,this::undo);
            var accept=privateSale?Action.REDEEM:Action.BUY;
            int edge=x+a+b;
            String name=!selected?(privateSale?"Выкупить":"Купить"):!funds?"Не хватает "+(money-s.page.funds())+" мон.":
                money==0?"Забрать":(privateSale?"Вернуть за ":"Купить за ")+money;
            buttons("review",edge,w-a-b,name,true,selected&&funds&&s.page.permits(accept),()->check(accept,s.cart,0));
            if(!funds)s.help(edge,s.foot,w-a-b,20,"В наличии "+Wire.coins(s.page.funds())+". "+
                (privateSale?"Возьми работу у Доминика или выбери меньше.":"Уменьши выбор."));
            return;
        }
        boolean empty=s.cart.isEmpty(),included=lines().stream().anyMatch(a->a.has(Wire.INCLUDED));
        boolean full=lines().stream().allMatch(a->a.has(Wire.CLOSED_ROW)||s.cart.getOrDefault(a.key(),0)==a.count());
        boolean sale=canSell();
        boolean special=s.page.permits(Action.APPLY)&&empty&&lines().stream().anyMatch(a->a.has(Wire.SPECIAL)&&!a.has(Wire.CLOSED_ROW));
        if(sale&&empty){
            buttons("sell",x,h-2,"Оценить для продажи",false,true,()->check(Action.SELL,Map.of(),0));
            s.help(x,s.foot,h-2,20,"Скупщик предложит цену за доступные вещи. Ты увидишь, что уйдёт, до расчёта.");
        }else if(sale&&!empty&&!full&&s.page.permits(Action.MIXED)){
            buttons("mixed",x,h-2,"Вещи и продажа…",false,true,()->check(Action.MIXED,s.cart,0));
            s.help(x,s.foot,h-2,20,"Оставь выбранные вещи себе. Скупщик оценит то, что ещё помещается в долю.");
        }else if(special){
            buttons("special",x,h-2,"К заявке",false,true,()->{
                for(int i=0;i<lines().size();i++)if(lines().get(i).has(Wire.SPECIAL)){select(i);break;}
            });
        }else buttons("back",x,h-2,"К стойке",false,true,this::undo);
        boolean valid=allowed&&(!empty||included);
        String action="Проверить выдачу";
        if(empty&&included){
            int cash=0,ammo=0;
            for(var item:lines())if(item.has(Wire.INCLUDED)){
                if(item.has(Wire.COIN))cash+=item.count();else ammo+=item.count();
            }
            action=ammo==0?Wire.takeCoins(cash)+"…":cash==0?"Взять "+ammo+" патронов…":"Монеты и патроны…";
        }
        buttons("review",x+h,w-h,action,true,valid,()->check(Action.TAKE,s.cart,0));
        s.help(x+h,s.foot,w-h,20,valid?"Проверить состав. После подтверждения изменить выбор уже нельзя.":"Сначала сложи в лоток вещи, которые хочешь унести.");
    }
    // The paint, bevels and handles correspond to the three bays in ShopDecor.
    private void benchIcon(int type,int left,int top){
        if(type>=JobPlan.IN&&type<JobPlan.TRAY){
            fill(left,top+3,16,12,0xff603c28);fill(left+1,top+4,14,9,0xffbd834e);
            for(int i=0;i<3;i++)fill(left+1+i*6,top+2,2,13,0xffe6af6b);
            fill(left+2,top+5,12,1,0xff8f5a37);
            fill(left+4,top+6,8,7,0xff16504f);
            int k=type-JobPlan.BIN;
            if(k==2)for(int i=0;i<2;i++)fill(left+6+i*3,top+7,1,5,CREAM);
            else if(k==1)for(int i=0;i<3;i++)fill(left+7-i,top+8+i,1+i*2,1,CREAM);
            else{fill(left+6,top+7,4,5,CREAM);fill(left+5,top+8,6,3,CREAM);}
            return;
        }
        if(type==JobPlan.TRAY){
            fill(left,top+6,16,8,FRAME);
            for(int i=0;i<3;i++){
                fill(left+1+i*5,top+4,4,7,i==1?0xffacc4c4:0xffe69935);
                fill(left+2+i*5,top+6,2,3,FRAME);
            }
            return;
        }
        if(type>=JobPlan.WHEEL){
            fill(left+3,top+1,10,14,0xff0c1517);fill(left+1,top+3,14,10,0xff0c1517);
            fill(left+4,top+4,8,8,0xffbcc2b9);fill(left+6,top+6,4,4,0xff26353c);
            fill(left+7,top+7,2,2,GOLD);return;
        }
        fill(left,top+14,16,2,0xff0d1719);
        if(type!=2){
            int color=type==0?0xff38867f:0xffae5932;
            if(type==0){
                for(int j=0;j<4;j++)fill(left+2+j*3,top+6-(j==1||j==2?2:0),2,3,0xffbecdc9);
                fill(left+2,top+8,12,5,0xff93a2a3);fill(left+4,top+5,8,6,0xffbcc2b9);
                fill(left+7,top+8,2,3,RUBBER);
            }else{
                fill(left+3,top+5,10,7,0xff878984);fill(left+5,top+3,6,11,0xffafafa6);
                fill(left+8,top+4,3,8,0xffd0cfc5);
                fill(left+1,top+7,4,6,color);fill(left+11,top+7,4,6,color);
            }
            fill(left,top+12,16,3,color);
            fill(left+1,top+12,13,1,type==0?0xff8adbc9:0xffffac6c);
        }else{
            fill(left+1,top+2,14,4,0xffbc5136);
            fill(left+2,top+5,2,8,0xffad442a);fill(left+12,top+5,2,8,0xffad442a);
            fill(left+7,top+5,2,3,0xff909895);fill(left+5,top+8,6,1,0xffc7cfca);
            fill(left+6,top+10,4,2,0xffd3834a);fill(left+1,top+12,14,2,0xffb3bbb2);
            fill(left+9,top+2,4,3,CREAM);fill(left+10,top+3,1,1,RUBBER);
            fill(left+2,top+3,6,1,BRASS);
        }
    }
    private void contribution(){
        int x=px+8,y=py+9,w=pw-16,b=py+ph-10;
        int debt=Math.max(0,s.subtotal()-pledge);
        String minutes=s.page.durationFor(debt);
        s.label("Наряд на работу",x,y,w,RED);
        rule(x,y+12,w);
        s.label("Выкуп · "+Wire.coins(s.subtotal()),x,y+18,w,PRINT);
        s.label("В наличии · "+(s.page.funds()<0?"—":Wire.coins(s.page.funds())),x,y+31,w,LEAD);
        int k=Math.clamp(pw/8,17,22),cy=Math.min(y+59,b-46);
        if(cy>y+50)s.label("Внести сейчас",x,cy-12,w,PRINT);
        s.button("none",x,cy,k,18,"«",false,pledge>0,()->change(0));
        s.button("down",x+k+1,cy,k,18,"−",false,pledge>0,()->change(pledge-1));
        s.button("up",x+w-k*2-1,cy,k,18,"+",false,pledge<cap,()->change(pledge+1));
        s.button("most",x+w-k,cy,k,18,"»",false,pledge<cap,()->change(cap));
        s.center(""+pledge,x+w/2,cy+5,PRINT);
        s.help(x,cy,w,18,"Колесо или стрелки меняют взнос. Крайние кнопки ставят ноль или максимум.");
        if(b-cy>=56)s.wrap(debt==0?"Заберёшь всё сразу.":"Остаток · "+Wire.coins(debt),x,cy+23,w,(b-cy-38)/10,LEAD);
        s.help(x,b-15,w,18,debt==0?"Можешь оплатить заказ целиком и сразу получить вещи.":
            "Время по чеку за неоплаченные монеты. Попадания по метке и правильная сортировка сокращают работу.");
        rule(x,b-13,w);
        s.label(debt==0?"Всё оплачиваю · 0 с":"По чеку · "+minutes,x,b-8,w,GREEN);
        int cx=tx+5,cy2=ty+7,cw=tw-10;
        s.label("Работа в гараже",cx,cy2,cw,GOLD);
        int room=th-20,strip=Math.min(38,(room-4)/3);
        for(int i=0;i<3;i++){
            int t=cy2+14+i*strip;
            groove(cx-1,t,cw+2,strip-2,RUBBER);
            benchIcon(i==0?3:i==1?0:2,cx+3,t+(strip-18)/2);
            String action=switch(i){case 0->"Разгрузка";case 1->"Обработка";default->"Посадка";};
            String hint=switch(i){case 0->"Сверяй знаки";case 1->"Выбирай станок";default->"Попади в риску";};
            s.label(action,cx+24,t+(strip-21)/2,cw-27,SNOW);
            s.label(hint,cx+24,t+(strip-21)/2+10,cw-27,MUTE);
        }
        if(room-3*strip>27)s.wrap("Точная работа идёт быстрее. Этапы сохраняются.",cx,cy2+16+3*strip,cw,2,MINT);
        int start=s.x+9,span=s.w-18;
        buttons("edit",start,span/2-2,"К вещам",false,true,()->{deposit=false;s.enterPage();});
        buttons("confirm",start+span/2,span-span/2,debt==0?"Проверить выкуп":"Проверить наряд",true,true,
            ()->{if(debt==0)check(Action.REDEEM,s.cart,0);else check(Action.WORK,s.cart,pledge);});
    }
    // Left half of an accepted order: one slot remains visible even on short screens.
    // The stamps and seconds are a snapshot of committed work, released by the server.
    private void stations(Wire.MachiningSlip state,int top,int space,boolean cancel){
        if(space<33)return;
        int x=tx+3,width=tw-6;
        int line=top+3;
        boolean large=space>=67;
        int pad=large?15:0;
        var task=state.task();
        boolean current=state.station()>=0;
        int[] path=task.car()?new int[]{8}:task.dock()?new int[]{3,4+task.part()}:
            current?new int[]{7,task.part()==1?1:0,2}:new int[]{0,1,2};
        int cell=width/path.length;
        if(large){
            String progress=state.seconds()+" / "+state.total()+" с";
            int lo=x+s.len("По чеку")+8,hi=x+width-s.len(progress)-5;
            s.label("По чеку",x,line,Math.max(1,width-s.len(progress)-5),GOLD);
            s.right(progress,x+width-1,line,SNOW);
            if(hi>lo+10){
                fill(lo,line+3,hi-lo,4,FRAME);
                fill(lo,line+3,(int)((long)(hi-lo)*state.seconds()/state.total()),4,cancel?ORANGE:MINT);
            }
        }
        int y=line+pad,h=space-pad-4;
        for(int i=0;i<path.length;i++){
            int left=x+i*cell,w=(i==path.length-1?width-i*cell:cell)-1;
            int unit=path[i];
            boolean doing=task.car()||unit==state.next();
            boolean done=!doing&&(task.dock()?state.next()!=3:current?
                state.next()==2||i==0&&state.next()!=7:i<state.next());
            int bar=i==0?0xff38867f:i==1?0xffdf8d3c:0xffc55033;
            groove(left,y,w,h,doing?cancel?0xff552f26:0xff2b4748:RUBBER);
            fill(left+2,y+2,w-4,2,bar);
            int mid=left+w/2;
            if(h>=41)benchIcon(unit,mid-8,y+4);
            String label=new JobPlan(unit,task.part(),false).place();
            String mark=done?"Готово":doing?cancel?"Сброс":"Сейчас":"Далее";
            int textY=h>=41?y+22:y+Math.max(5,(h-18)/2);
            s.label(label,mid-Math.min(w-6,s.len(label))/2,textY,w-6,SNOW);
            s.label(mark,mid-Math.min(w-6,s.len(mark))/2,textY+10,w-6,doing?GOLD:done?MINT:MUTE);
            s.help(left,y,w,h,new JobPlan(task.car()?task.station():unit,task.part(),false).prompt());
        }
    }
    private void jobNote(Wire.MachiningSlip state,int x,int y,int width,int last,boolean cancel){
        if(state==null||cancel){
            s.wrap(s.page.hint(),x,y,width,Math.max(1,(last-y-1)/10),cancel?RED:PRINT);
            return;
        }
        if(state.station()>=0){
            var task=state.task();
            rule(x,y,width);y+=5;
            s.label(task.place()+" · "+state.nextSeconds()+" с",x,y,width,GREEN);y+=12;
            int n=s.len(task.task())<=width?1:2;
            if(last-y>=n*10+12){s.wrap(task.task(),x,y,width,n,PRINT);y+=n*10+2;}
            if(last-y>=28)s.wrap(task.prompt(),x,y,width,Math.min(4,(last-y-16)/10),LEAD);
            s.help(x,y-12,width,Math.max(14,last-y),task.task()+". "+task.prompt());
            if(last-y>=10)s.label("Зачёт · "+state.credit()+" с",x,last-8,width,RED);
            return;
        }
        var piece=Fitting.of(state.piece());
        String what=switch(state.next()){case 0->piece.cut;case 1->"Снять заусенцы";default->piece.press;};
        String place=switch(state.next()){case 0->"Камнерез";case 1->"Точило";default->"Пресс";};
        rule(x,y,width);y+=5;
        s.label("№"+(state.next()+1)+" · "+place,x,y,width,GREEN);y+=11;
        int n=s.len(what)>width?2:1;
        s.wrap(what,x,y,width,n,PRINT);y+=n*10+2;
        s.label("Цикл · "+state.nextSeconds()+" с",x,y,width,LEAD);y+=11;
        if(last-y>=32){
            String help=state.next()==2?"Опусти рычаг красного пресса.":"Нажми ПКМ на станке и побудь рядом до конца цикла.";
            int count=Math.min(3,(last-y-12)/10);
            if(s.len(help)<(width-20)*count)s.wrap(help,x,y,width,count,LEAD);
        }
        String balance="Осталось · "+Wire.duration(state.total()-state.seconds());
        if(last-y>=9){rule(x,last-12,width);s.label(balance,x,last-8,width,RED);}
    }
    private void tickets(){
        var v=s.row();
        int x=px+8,w=pw-16,y=py+8,last=py+ph-10;
        boolean desk=desk(),open=s.mode()==Wire.JOB,stop=s.mode()==Wire.STOP_JOB;
        boolean quote=s.mode()==Wire.VERIFY;
        boolean parked=receipted()&&lines().stream().anyMatch(a->a.has(Wire.PARKED));
        boolean handover=quote&&!restFold&&s.page.permits(Action.WORK);
        boolean sold=lines().stream().anyMatch(a->a.has(Wire.SOLD));
        boolean rest=lines().stream().anyMatch(a->a.has(Wire.REST));
        String title=news()?"Грузы на дороге":desk?"У стойки":job()?"По наряду":sold?"Вещи и продажа":rest?"Состав и остаток":handover?"Вернёшь за работу":"К выдаче";
        if(seam>0)title=restFold?"Остаток · "+(lines().size()-seam):sold?"Вещи и продажа":handover?"За работу":"К выдаче · "+seam;
        int h=th;
        var work=s.page.bench();
        if(work!=null&&th>=81){
            int min=Math.min(96,Math.max(46,17+lines().size()*26));
            h=Math.max(46,Math.min(th-36,Math.max(min,th-84)));
        }else if(!desk&&!job()&&!restFold&&th>=110&&(through()>1||!handover))h-=36;
        list(title,ty,h,false);
        if(work!=null&&h<th){
            stations(work,ty+h,th-h,stop);
        }else if(h<th){
            int a=sold?tw/2:tw;
            tray(tx,ty+h+2,a-1,34,parked?"На стойке":receipted()?"Моё":handover?"Верну":"Заберу",false);
            if(sold)tray(tx+a,ty+h+2,tw-a,34,receipted()?"Продано":"Продам",true);
        }
        if(handover&&through()==1&&th>=112){
            int left=tx+8,edge=ty+51,size=tw-16;
            boolean compact=th<132;
            s.label("Твой наряд",left,edge,size,GOLD);
            for(int i=0;i<3;i++){
                int k=edge+12+i*(compact?15:19);
                int color=i==0?0xff50b5b4:i==1?0xffd7a747:0xffe77655;
                int right=left+(compact?11:22);
                fill(left,k+2,3,10,color);
                if(!compact){
                    g.pose().pushPose();g.pose().translate(left+5,k,0);g.pose().scale(.89f,.89f,1);
                    benchIcon(i==0?3:i==1?0:2,0,0);
                    g.pose().popPose();
                }
                s.label(i==0?"Ящики по знакам":i==1?"Детали у станков":"Ускорение за точность",right,k+3,size-right+left,SNOW);
            }
        }
        paperTitle(v,y,ph>148);y+=ph>148?32:24;
        String status=desk||job()?s.page.hint():v.hint();
        if(desk){
            s.label(v.hint(),x,y,w,GREEN);y+=14;rule(x,y-3,w);
            s.wrap(v.detail(),x,y,w,Math.max(1,(last-y-13)/10),PRINT);
            if(last-y>40)s.label(news()?v.result():v.icon().equals("minecraft:compass")?"Для всех":v.has(Wire.PUBLIC_ROW)?"Открытая полка":"Лично тебе",x,last-8,w,LEAD);
        }else if(job()){
            if(!s.page.preview().isBlank()){s.label(s.page.preview(),x,y,w,GREEN);y+=12;}
            jobNote(work,x,y,w,last,stop);
        }else{
            String total=restFold?"Вне этого заказа":s.page.stow();
            if(s.len(total)>w&&total.startsWith("Всего "))total=total.substring(6);
            int extra=s.len(total)>w?10:0;
            last-=extra;
            int usable=last-y;
            s.label(v.hint()+" ×"+v.count(),x,y,w,v.has(Wire.REST)?LEAD:v.has(Wire.SOLD)?ORANGE:GREEN);y+=12;
            String detail=v.has(Wire.PARKED)?"Заказ хранится до получения. Доплаты нет.":
                handover?"Стрелка покажет место работы. Сверяй знаки и метки. Точность сокращает время.":
                s.page.permits(Action.APPLY)?s.page.hint():v.detail();
            String tally=s.page.preview();
            int rows=tally.isBlank()?0:s.len(tally)<=w?1:2;
            if(restFold){tally="";rows=0;}
            int filled=y;
            if(usable>=42+rows*10)filled=s.wrap(detail,x,y,w,Math.min(3,(usable-33-10*rows)/10),v.has(Wire.WORN_OUT)?RED:LEAD);
            if(receipted()&&!restFold&&last-20-10*rows-filled>=25){
                String mark=parked ? "ОТЛОЖЕНО":s.page.permits(Action.APPLY)?"ЗАЯВКА":"ПРОВЕДЕНО";
                int at=filled+(last-20-10*rows-filled)/2-8,k=s.len(mark)+18;
                int start=x+w-k;
                g.pose().pushPose();g.pose().translate(start,at,0);g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(-3f));
                g.renderOutline(0,0,k,17,0xff658672);
                g.renderOutline(2,2,k-4,13,0xffa0ab80);
                fill(7,0,4,1,CREAM);fill(k-8,16,2,1,CREAM);
                s.text(mark,9,5,0xff4a765c);g.pose().popPose();
            }
            if(usable>=30+rows*10&&rows>0)s.wrap(tally,x,last-18-10*rows,w,rows,LEAD);
            rule(x,last-16,w);
            s.wrap(total,x,last-10,w,extra>0?2:1,restFold?LEAD:RED);
            if(!restFold)s.help(x,last-13,w,14+extra,s.page.stow()+"\n"+s.page.hint());
        }
        int start=s.x+9,span=s.w-18,half=span/2;
        if(news()){
            int k=Math.min(span/4,96);
            buttons("back",start,k-2,"К стойке",false,true,this::undo);
            buttons("refresh",start+k,k-2,"Обновить",false,true,()->s.send(Wire.REOPEN,0,0));
            boolean allowed=!v.has(Wire.CLOSED_ROW);
            String label=allowed?"Спросить за "+v.variable()+" мон.":"Сводка получена";
            buttons("ask",start+k*2,span-2*k,label,true,allowed,()->s.send(Wire.ACCEPT,v.key(),1));
            s.help(start+k*2,s.foot,span-2*k,20,allowed?"Уходит только монета из инвентаря. Кошелёк останется закрытым.":"Обнови список, когда будет новая сводка.");
        }else if(desk){
            int left=Math.min(89,span/4);
            buttons("dismiss",start,left-2,"Закрыть",false,true,this::close);
            half=Math.max(left+99,span*3/5);
            buttons("history",start+left,half-left-2,"Что уже забрали",false,true,()->s.send(Wire.HISTORY,0,0));
            buttons("open",start+half,span-half,s.page.action(),true,!v.has(Wire.CLOSED_ROW),()->acceptRow(v));
        }else if(open){
            int a=span/3;
            buttons("back",start,a-2,"К стойке",false,true,this::undo);
            buttons("quitJob",start+a,a-2,"Отменить…",false,s.page.allowed()!=0,()->s.send(Wire.DECLINE,0,0));
            buttons("resume",start+2*a,span-2*a,s.page.action(),true,true,()->s.send(Wire.ACCEPT,0,0));
        }else if(restFold&&quote){
            buttons("returnQuote",start,span,"К заказу",true,true,this::fold);
        }else if(stop||quote){
            buttons(stop?"back":"edit",start,half-2,stop?"Оставить заказ":"Изменить выбор",false,true,this::undo);
            buttons(stop?"yes":"confirm",start+half,span-half,s.page.action(),true,true,()->s.send(Wire.ACCEPT,0,0));
        }else{
            if(seam>0)buttons("switch",start,half-2,restFold?"К выданному":"Что осталось · "+(lines().size()-seam),false,true,this::fold);
            else if(parked)buttons("inventory",start,half-2,"Открыть инвентарь",false,true,s::openPack);
            else s.label("Заказ закрыт",start+6,s.foot+6,half-8,MINT);
            buttons("dismiss",start+half,span-half,"Готово",true,true,this::close);
        }
    }
    /** With no personal tickets there is no order slip to fill out. Hang a small field
     * guide in its place. Never replace a server warning or draw a pretend price. */
    private void quietDesk(){
        int l=s.x+10,y=s.top+4,h=s.bottom-y-3;
        int paper=Math.min(229,(s.w-24)/2),left=s.w-26-paper;
        int r=l+left+6;
        groove(l,y,left,h,0xff142c31);
        for(int i=1;i<left/9;i++)
            fill(l+i*9,y+3,1,h-6,0x0c87b2ae);
        // Blue cairn with a cold ember, the same silhouette as the player's marker.
        int cx=l+left/2,by=y+34;
        fill(cx-24,by-1,48,3,0xff0d2025);
        tile(g,cx-17,by-6,34,6,0xff39535c,SHADE);
        tile(g,cx-13,by-10,26,6,0xff556970,SHADE);
        fill(cx-16,by-6,12,1,ICE);fill(cx+7,by-6,7,1,SNOW);
        fill(cx-12,by-10,24,1,0xffa8d7dc);
        fill(cx+3,by-9,1,4,0xff344750);
        fill(cx-8,by-14,16,5,0xff19727d);
        fill(cx-6,by-19,4,8,0xff22c1cd);
        fill(cx-5,by-22,2,6,0xff56e4fa);
        fill(cx+1,by-24,4,13,0xff57dce9);
        fill(cx+3,by-27,2,4,0xff68e4ed);
        fill(cx-3,by-16,7,6,0xff98f7f8);
        fill(cx-1,by-15,3,5,SNOW);
        fill(cx-10,by-26,1,2,ICE);fill(cx+10,by-18,2,2,SNOW);
        s.center("Свои вещи",cx,y+40,0xffa0e8f3);
        s.wrap("Найди голубой огонь, нажми по нему правой кнопкой и выбери «Вернуть как было».",l+8,y+56,left-16,(h-79)/10,SNOW);
        fill(l+7,y+h-20,left-14,1,LIP);
        String key=net.minecraft.network.chat.Component.keybind(Wire.KEY).getString();
        String opt="Журнал следов  ·  "+key;
        if(s.len(opt)<=left-12)s.center(opt,cx,y+h-14,GOLD);
        else s.label("Журнал  ·  "+key,l+7,y+h-14,left-14,GOLD);
        slip(r,y,paper,h);
        cx=r+paper/2;
        pack(g,cx-16,y+3,2);
        s.center("Трофеи с боя",cx,y+40,RUST);
        rule(r+8,y+51,paper-16);
        s.wrap("У оранжевой метки выбери «Унести мешок». Донеси его до стойки. В пути груз могут отнять.",r+9,y+56,paper-18,(h-79)/10,PRINT);
        rule(r+8,y+h-20,paper-16);
        s.center("Пока нечего выдавать",cx,y+h-14,TEAL);
    }
    void render(GuiGraphics graphics,int mx,int my){
        g=graphics;s.prepare(g,mx,my);
        int height=s.height,width=s.width;
        s.w=Math.min(width-8,486);
        s.h=Math.min(height-8,Math.min(251,Math.max(214,Math.round(height*.81f))));
        s.x=(width-s.w)/2;
        s.y=height-s.h-Math.min(11,Math.max(4,(height-s.h)/4));
        s.top=s.y+27;s.foot=s.y+s.h-29;s.bottom=s.foot-4;
        String title=switch(s.mode()){
            case Wire.SETTLED -> s.page.title();
            case Wire.STUB -> "Мои потери · последние 12 партий";
            case Wire.DESK -> "Доминик · Приёмка";
            case Wire.VERIFY -> s.page.permits(Action.WORK)?"Наряд на работу":"Проверка заказа";
            case Wire.REDEEM -> "Личный выкуп";
            case Wire.PUBLIC -> "Открытая полка";
            default -> "Доминик · "+s.page.title();
        };
        fill(s.x-1,s.y+3,s.w+3,s.h-3,0x56301a0d);
        box(title);
        if(lines().isEmpty()){
            if(desk()&&!news()&&s.page.feedback()==Wire.Page.INFO&&s.w>=304&&s.h>=210)quietDesk();
            else s.wrap(s.page.hint(),s.x+15,s.top+14,s.w-30,4,MUTE);
            if(s.mode()==Wire.STUB||news())buttons("back",s.x+9,s.w-18,"К стойке",true,true,this::undo);
            else if(desk()){
                int size=(s.w-18)/2;
                buttons("history",s.x+9,size-1,"Что уже забрали",false,true,()->s.send(Wire.HISTORY,0,0));
                buttons("dismiss",s.x+9+size,size,"Закрыть",true,true,this::close);
            }else buttons("dismiss",s.x+9,s.w-18,"Закрыть",true,true,this::close);
            return;
        }
        tx=s.x+9;ty=s.top;
        pw=Math.clamp((s.w-20)*42/100,149,201);
        px=s.x+s.w-pw-9;
        tw=px-tx-8;
        s.tipColumn(tx-2,px-3);
        boolean warn=s.page.feedback()==Wire.Page.ATTENTION;
        boolean banner=warn||receipted()||s.mode()==Wire.VERIFY||paying()||desk();
        int a=s.h>=208?22:14;
        if(!deposit&&banner){
            int x=tx,w=s.w-18;
            String value=paying()&&!warn?(s.page.funds()>=0?"Есть "+Wire.coins(s.page.funds())+" · ":"")+
                (s.mode()==Wire.REDEEM?"До продажи идёт только твоё время в игре.":"Купить может любой. Товар общий.") : s.page.hint();
            if(desk()&&!news()&&!warn)value="Выбери, за чем пришёл. Срок указан у каждой партии.";
            if(restFold&&!warn)value="Здесь вещи, которые остались после выбора.";
            else if(s.mode()==Wire.VERIFY&&s.page.permits(Action.WORK))
                value="Забери вещи у стойки, когда закончишь работу.";
            int n=s.len(value)>w-13&&a>=21?2:1;
            int dh=4+n*10;
            groove(x,ty,w,dh,warn?0xff542b24:receipted()?GREEN:RUBBER);
            s.wrap(value,x+5,ty+3,w-10,n,warn?0xffffc4a0:receipted()?SNOW:MUTE);
            ty+=dh+3;
        }
        th=s.bottom-ty;
        py=ty+2;ph=th-2;
        slip(px,py,pw,ph);
        if(s.mode()==Wire.STUB)stub();
        else if(deposit)contribution();
        else if(basket(s.mode())){stock();totals();}
        else tickets();
    }
}
