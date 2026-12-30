package frostdeath;

import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import org.lwjgl.glfw.GLFW;
import static frostdeath.WinterPlate.*;

/** The flat roll, the green provision pocket and the open red bag share one reversible draft. */
final class ParcelRoll {
    private final TrailScreen s;
    private Wire.Page page;
    private final Map<Integer,Integer> pocket=new LinkedHashMap<>();
    private final List<Tap> taps=new ArrayList<>();
    private record Tap(int x,int y,int width,int height,Runnable single){
        boolean over(double a,double b){return a>=x&&a<x+width&&b>=y&&b<y+height;}
    }
    private int first,per,columns,rightFirst,rightPer=1,quickPage,highlight=-1;
    private boolean quickFocus,overPocket;
    private boolean leaving,waive;
    private String problem="";
    private Wire.Line hover,flight;
    private int px,py,tx,ty,bagX,bagY,bagWidth,bagHeight;
    private long started;
    ParcelRoll(TrailScreen screen){s=screen;}
    boolean choose(){return s.mode()==Wire.FOLD;}
    private int cash(){return page.baseSeconds();}
    private int sealed(){return page.unitSeconds();}
    private int now(Wire.Line r){return pocket.getOrDefault(r.key(),0);}
    private int later(Wire.Line r){return s.cart.getOrDefault(r.key(),0);}
    private int left(Wire.Line r){return r.count()-now(r)-later(r);}
    private int tickWidth(){return Math.max(54,s.len(Wire.time(s.ticks))+9);}
    boolean retry(Wire.Page next){
        return page!=null&&s.page==page&&next.mode()==Wire.FOLD&&next.feedback()==Wire.Page.ATTENTION&&
            next.budget()==page.budget()&&page.lines().equals(next.lines())&&
            next.baseSeconds()==cash()&&next.unitSeconds()==sealed();
    }
    void update(boolean keep){
        if(!choose()){page=null;return;}
        page=s.page;flight=null;waive=false;highlight=-1;problem="";leaving=false;quickFocus=false;taps.clear();
        // Keep a reversible draft on a rejected click, never on a new visit or a changed lot.
        if(keep)return;
        first=rightFirst=quickPage=0;
        pocket.clear();
        for(var r:page.lines())if(r.variable()>0)pocket.put(r.key(),r.variable());
    }
    private Wire.Line row(int key){
        for(var r:page.lines())if(r.key()==key)return r;
        return null;
    }
    private Wire.Line selected(){return highlight<0?null:row(highlight);}
    private List<Wire.Line> chosen(){
        return page.lines().stream().filter(r->later(r)>0).toList();
    }
    // All values are illustrative. The server re-evaluates every physical row and merged family.
    private int used(){
        if(s.cart.size()==1&&row(s.cart.keySet().iterator().next()).has(Wire.ONLY_ONE))return page.budget();
        return s.subtotal();
    }
    private boolean single(){
        return !s.cart.isEmpty()&&row(s.cart.keySet().iterator().next()).has(Wire.ONLY_ONE);
    }
    private int room(Wire.Line r){
        if(r==null||r.has(Wire.CLOSED_ROW)||left(r)<=0)return 0;
        if(r.has(Wire.ONLY_ONE))return s.cart.isEmpty()?1:0;
        if(single()||r.cost()<=0)return 0;
        int n=s.sum(r.family());
        int usable=page.budget()-used()+TrailScreen.price(r,n);
        return Math.clamp(usable/r.cost()*r.portion()-n,0,left(r));
    }
    private int next(Wire.Line r){
        if(r==null||room(r)==0)return used();
        if(r.has(Wire.ONLY_ONE))return page.budget();
        int n=s.sum(r.family());
        return used()-TrailScreen.price(r,n)+TrailScreen.price(r,n+amount(r,false));
    }
    private int amount(Wire.Line r,boolean one){
        int q=one?1:net.minecraft.client.gui.screens.Screen.hasShiftDown()?r.count():r.portion();
        return Math.min(q,room(r));
    }
    private String obstacle(Wire.Line r){
        if(r.has(Wire.CLOSED_ROW))return r.has(Wire.RESTRICTED)?"Только для хозяина":"Не помещается в эту долю";
        if(left(r)==0)return now(r)>0?"Уже в кармане":"Уже в мешке";
        if(r.has(Wire.ONLY_ONE))return "Сначала освободи мешок";
        for(var a:chosen())if(a.has(Wire.ONLY_ONE)||page.budget()-used()+TrailScreen.price(a,s.sum(a.family()))>=r.cost())
            return "Освободи место · "+s.name(a);
        return "Вынь несколько вещей из мешка";
    }
    private void changed(Wire.Line r){
        highlight=r.key();leaving=false;waive=false;quickFocus=false;problem="";
    }
    private void edit(Wire.Line r,int q,int x,int y){
        changed(r);
        int old=later(r);
        int add=Math.min(q,room(r));
        if(q>0&&add<=0){problem=obstacle(r);return;}
        int n=Math.max(0,old+add);
        if(n==0)s.cart.remove(r.key());else s.cart.put(r.key(),n);
        if(n>old){
            rightFirst=Math.max(0,chosen().indexOf(r)/rightPer*rightPer);
            flight=r;started=System.nanoTime();px=x;py=y;
        }else{flight=null;rightFirst=Math.max(0,Math.min(rightFirst,(chosen().size()-1)/rightPer*rightPer));}
    }
    private void select(Wire.Line r,int x,int y,boolean one){
        if(r.has(Wire.CLOSED_ROW))return;
        if(left(r)<=0&&later(r)>0){edit(r,one?-1:-later(r),x,y);return;}
        if(r.variable()>0&&now(r)==0&&left(r)>0&&!one){
            pocket.put(r.key(),Math.min(left(r),r.variable()));changed(r);quickFocus=true;return;
        }
        if(left(r)==0&&now(r)>0){removeQuick(r,one);return;}
        int n=amount(r,one);
        edit(r,n==0?1:n,x,y);
    }
    private void removeQuick(Wire.Line r,boolean one){
        changed(r);
        quickFocus=true;
        if(one&&now(r)>1)pocket.put(r.key(),now(r)-1);else pocket.remove(r.key());
    }
    private void addQuick(Wire.Line r){
        if(now(r)>=r.variable()||left(r)==0)return;
        changed(r);quickFocus=true;
        pocket.put(r.key(),now(r)+1);
    }
    private void submit(){
        if(s.sent)return;
        if(s.cart.isEmpty()&&!leaving&&page.lines().stream().anyMatch(r->room(r)>0)){
            leaving=true;problem="Больше выбрать не получится";return;
        }
        var request=new LinkedHashMap<>(s.cart);
        pocket.forEach((k,n)->request.put(~k,n));
        s.send(Wire.SEND,0,1,request);
    }
    private void turn(int by){
        first=Math.clamp(first+by*per,0,Math.max(0,(page.lines().size()-1)/per*per));
        problem="";leaving=false;waive=false;
    }
    boolean key(int key){
        if(key==GLFW.GLFW_KEY_ESCAPE&&waive){waive=false;return true;}
        if(key==GLFW.GLFW_KEY_ESCAPE&&leaving){leaving=false;problem="";return true;}
        if(key==GLFW.GLFW_KEY_PAGE_DOWN||key==GLFW.GLFW_KEY_PAGE_UP){turn(key==GLFW.GLFW_KEY_PAGE_DOWN?1:-1);return true;}
        return false;
    }
    boolean right(double x,double y){
        for(var t:taps)if(t.over(x,y)){t.single.run();s.reset();return true;}
        return false;
    }
    boolean wheel(double x,double y,int d){
        if(hover!=null&&!hover.has(Wire.CLOSED_ROW)&&!hover.has(Wire.COIN)&&!hover.has(Wire.RESTRICTED)){
            if(overPocket){if(d>0)addQuick(hover);else removeQuick(hover,true);}
            else if(d<0&&later(hover)==0&&now(hover)>0)removeQuick(hover,true);
            else edit(hover,d,(int)x,(int)y);
        }else if(x>=bagX){
            rightFirst=Math.clamp(rightFirst-d*rightPer,0,Math.max(0,(chosen().size()-1)/rightPer*rightPer));
        }else turn(-d);
        return true;
    }
    static void stack(TrailScreen s,Wire.Line r,int n,int x,int y){
        var g=s.g;
        g.renderItem(s.icon(r),x,y);
        if(n>1){
            var v=String.valueOf(n);
            g.pose().pushPose();g.pose().translate(0,0,215);
            g.fill(x+18-s.len(v)-2,y+9,x+19,y+18,0xce101714);
            s.right(v,x+18,y+10,SNOW);g.pose().popPose();
        }
    }
    private void money(int x,int y,int n){
        if(n<1)return;
        s.g.renderItem(Assay.coinShape(),x,y);
        s.text("×"+n,x+16,y+5,GOLD);
        s.help(x,y,36,16,Wire.coins(n)+" · только из россыпи у огня");
    }
    private void cell(Wire.Line r,int x,int y,int step,boolean named,int width){
        var g=s.g;
        int n=left(r),area=step-2;
        boolean disabled=r.has(Wire.CLOSED_ROW),hot=s.over(x,y,width,area);
        int amountX=x+2,amountY=y+(area-16)/2;
        boolean picked=later(r)>0||now(r)>0;
        if(hot){hover=r;if(picked&&page.hint().isBlank()){highlight=r.key();quickFocus=later(r)==0;}}
        int shade=disabled?0xff242725:hot?0xff3d584e:picked?0xff192b27:0xff172220;
        tile(g,x,y,width,area,shade,hot?GOLD:disabled?0xff41433d:r.key()==highlight?MINT:0xff536258);
        if(n>0&&!disabled&&r.tone()>1)g.fill(x+1,y+1,x+width-1,y+2,rarity(r));
        stack(s,r,n>0?n:r.count(),amountX,amountY);
        if(n<=0||disabled){
            g.pose().pushPose();g.pose().translate(0,0,219);g.fill(x+1,y+1,x+(named?22:width-1),y+area-1,disabled?0x770e1818:0x510e1818);g.pose().popPose();
        }
        if(named){
            String name=s.name(r);
            String location=disabled&&r.has(Wire.RESTRICTED)?"Только хозяину":
                n>0?"":now(r)>0&&later(r)>0?"Взято":now(r)>0?"В кармане":"В мешке";
            int extra=s.len(location);
            boolean status=!location.isEmpty()&&extra+s.len(name)+51<=width;
            s.label(name,x+24,y+(area-8)/2,width-36-(status?extra+6:0),disabled?MUTE:SNOW);
            if(status)s.right(location,x+width-15,y+(area-8)/2,disabled?MUTE:now(r)>0?MINT:GOLD);
        }
        if(disabled||picked)Kit.mark(g,x+width-10,y+2,now(r)>0,disabled,disabled?MUTE:now(r)>0?MINT:GOLD);
        if(!disabled){
            s.hit("row-"+r.key(),x,y,width,area,()->select(r,amountX,amountY,false));
            taps.add(new Tap(x,y,width,area,()->select(r,amountX,amountY,true)));
        }
        if(hot)s.explain(s.name(r)+" ×"+r.count()+"\n"+r.detail()+(disabled?"":"\nПКМ — по одной. Shift — сколько войдёт."));
    }
    private int rarity(Wire.Line r){return s.rarity(r);}

    private void provisions(int x,int y,int w){
        var g=s.g;
        tile(g,x,y,w,49,0xff21463c,SHADE);
        g.fill(x+1,y+1,x+w-1,y+2,0xff649578);
        for(int i=4;i<w-6;i+=5)g.fill(x+i,y+45,x+i+2,y+46,0xff91ab78);
        s.text("В карман",x+8,y+7,MINT);
        money(x+w-40,y+3,cash());
        boolean pages=pocket.size()>(w-12)/23;
        int capacity=Math.max(1,(w-(pages?48:12))/23),index=0;
        int last=Math.max(0,(pocket.size()-1)/capacity);
        quickPage=Math.min(quickPage,last);
        if(pages){
            s.button("quickPrev",x+4,y+22,16,16,"‹",false,quickPage>0,()->quickPage--);
            s.button("quickNext",x+w-20,y+22,16,16,"›",false,quickPage<last,()->quickPage++);
        }
        int skip=quickPage*capacity;
        for(var e:pocket.entrySet()){
            if(skip-->0)continue;
            if(index>=capacity)break;
            var r=row(e.getKey());
            int a=x+(pages?24:6)+index*23,b=y+20;
            int n=e.getValue();
            boolean hot=s.over(a,b,21,21);
            tile(g,a,b,21,21,WELL,hot?GOLD:0xff6a9083);
            stack(s,r,n,a+2,b+2);
            if(hot){hover=r;overPocket=true;highlight=r.key();quickFocus=true;s.explain(s.name(r)+" ×"+n+"\nПолучишь сразу. Нажми, чтобы оставить у огня.\nКолесо меняет количество в кармане.");}
            s.hit("pocket-"+r.key(),a,b,21,21,()->removeQuick(r,false));
            taps.add(new Tap(a,b,21,21,()->removeQuick(r,true)));
            index++;
        }
        if(index==0)s.label(cash()==0?"Припасов нет":"Получишь сразу",x+8,y+25,w-16,MUTE);
        else if(index==1&&!pages&&w>131){
            var r=row(pocket.keySet().iterator().next());
            s.label(s.name(r)+" ×"+now(r),x+33,y+26,w-38,SNOW);
        }
    }
    private void leather(int x,int y,int w,int h){
        var g=s.g;
        int b=y+h;
        // A rolled rim in front of the interior, offset flaps, worn canvas and punched side tabs.
        g.fill(x+8,b-4,x+w-2,b+3,0x7706090a);
        for(int i=0;i<5;i++){
            int d=(4-i)*4;
            int color=new int[]{0xff24191b,0xff623125,0xffaa5034,0xffc15c38,0xff873522}[i];
            g.fill(x+8+d,y+2*i,x+w-8-d,y+10+i*2,color);
        }
        g.fill(x+16,y+7,x+w-16,y+24,0xff3d1a16);
        g.fill(x+10,y+10,x+w-10,y+19,0xff130f0e);
        for(int side:new int[]{x+1,x+w-11}){
            tile(g,side,y+30,10,h-41,0xff653322,0xff201814);
            g.fill(side+2,y+39,side+8,b-14,0xffad4829);
            tile(g,side-1,y+34,12,8,0xff3c251a,0xffbf9156);
            g.fill(side+4,y+33,side+6,y+39,GOLD);
        }
        Kit.bag(g,x+6,y+13,w-12,h-13,true);
        int mid=x+w/2;
        for(int i=mid-19;i<mid+19;i+=6)g.fill(i,y+10,i+3,y+11,0xff854e35);
        String warning=page.stow();
        String heading="В гараж";
        if(!warning.isEmpty()&&(sealed()>0||!s.cart.isEmpty())){
            heading+=" · "+warning;
            if(s.len(heading)>w-19)heading=warning;
            s.help(x+5,y+16,w-10,15,"До гаража · "+warning+". Передай или спрячь мешок, чтобы освободить крепление.");
        }
        s.center(heading,mid,y+21,heading.equals("В гараж")?PAPER:GOLD);
        // A solid sewn band keeps the ornament from crossing the numbers.
        g.fill(x+14,y+32,x+w-14,y+50,0xff3d201a);
        g.fill(x+15,y+49,x+w-15,y+50,0xff975439);
    }
    private void garage(){
        int x=bagX,y=bagY,w=bagWidth,h=bagHeight;
        leather(x,y,w,h);
        var g=s.g;
        int a=x+17,b=y+55,body=w-34;
        money(a,y+33,sealed());
        String time=page.preview();
        String timer=s.len("На путь  "+time)<body-47?"На путь  "+time:time;
        if(s.len(timer)<body-42)s.right(timer,a+body,y+37,PAPER);
        s.help(a+body-54,y+33,54,15,"На доставку после упаковки · "+time);
        var list=chosen();
        int slot=23,cols=Math.max(2,body/slot);
        rightPer=cols*Math.max(1,(h-87)/slot);
        rightFirst=Math.min(rightFirst,(Math.max(0,list.size()-1)/rightPer)*rightPer);
        if(list.isEmpty()){
            int middle=b+Math.max(0,(h-100)/2);
            if(h>=118){
                int cx=x+w/2;
                tile(g,cx-10,middle-8,20,20,0xff162420,0xff66584a);
                g.fill(cx-4,middle+1,cx+5,middle+3,BRASS);
                g.fill(cx-1,middle-2,cx+1,middle+6,BRASS);
                if(h>=132)s.center(sealed()>0?"Добавь вещи":"Выбери добычу",cx,middle+17,MUTE);
            }else s.center("Место для вещей",x+w/2,b+6,MUTE);
        }else for(int i=rightFirst;i<Math.min(rightFirst+rightPer,list.size());i++){
            int k=i-rightFirst;
            var r=list.get(i);int q=later(r);
            boolean named=list.size()<=Math.max(1,(h-87)/slot);
            int xx=a+(named?0:k%cols)*slot,yy=b+(named?k:k/cols)*slot;
            boolean hot=s.over(xx,yy,named?body:21,21);
            tile(g,xx,yy,21,21,0xff32251c,hot?GOLD:0xff8a6041);
            if(flight==r&&System.nanoTime()-started<165000000L){tx=xx+2;ty=yy+2;}
            else stack(s,r,q,xx+2,yy+2);
            if(named)s.label(s.name(r)+(q>1?" ×"+q:""),xx+26,yy+6,body-27,hot?GOLD:SNOW);
            if(hot){hover=r;highlight=r.key();quickFocus=false;s.explain(s.name(r)+" ×"+q+"\nВернуть к огню. ПКМ — убрать одну.");}
            s.hit("bag-"+r.key(),xx,yy,named?body:21,21,()->edit(r,-q,xx,yy));
            taps.add(new Tap(xx,yy,named?body:21,21,()->edit(r,-1,xx,yy)));
        }
        int by=y+h-30;
        if(list.size()>rightPer){
            s.button("bagPrev",a,by-4,17,14,"‹",false,rightFirst>0,()->rightFirst-=rightPer);
            s.button("bagNext",a+body-17,by-4,17,14,"›",false,rightFirst+rightPer<list.size(),()->rightFirst+=rightPer);
            s.center((1+rightFirst/rightPer)+" / "+((list.size()+rightPer-1)/rightPer),x+w/2,by-1,SNOW);
        }else{
            int cap=Math.max(1,page.budget()),taken=used();
            int preview=next(hover);
            boolean full=taken>=cap;
            String label=single()?"Весь мешок":full?"Мешок полон":"Вместимость";
            s.center(label,x+w/2,by-1,full?GOLD:MUTE);
            int bar=body-4;
            tile(g,a,by+12,body,8,0xff130f0e,0xff9f6840);
            if(taken>0)g.fill(a+2,by+14,a+2+bar*taken/cap,by+18,0xffe6b363);
            if(preview>taken)g.fill(a+2+bar*taken/cap,by+14,a+2+bar*preview/cap,by+18,0xff98e9c2);
            s.help(a,by-3,body,24,"Золотое — уже в мешке. Зелёное — место под выбранную вещь.");
        }
    }
    private void strip(int x,int y,int w,int h){
        var r=hover!=null?hover:selected();
        if(r==null)r=page.lines().stream().filter(a->room(a)>0).findFirst().orElse(null);
        Kit.note(s.g,x,y,w,h,false);
        if(waive){
            s.wrap("Всё останется хозяину. Отменить отказ нельзя.",x+7,y+6,w-14,2,RUST);
            int half=(w-15)/2;
            s.button("undoWaive",x+6,y+h-22,half,16,"Назад",false,true,()->waive=false);
            s.button("waive",x+w-6-half,y+h-22,half,16,"Отказаться",false,true,()->s.send(Wire.DECLINE,0,1));
            return;
        }
        boolean alert=!problem.isEmpty()||!page.hint().isBlank()&&highlight==-1;
        String clue=alert?(!problem.isEmpty()?problem:page.hint()):r==null?
            (sealed()>0?"Доставь монеты в гараж.":"Сразу получишь припасы.") :
            room(r)>0?r.has(Wire.ONLY_ONE)?"Займёт весь мешок":r.has(Wire.INSIDE)?"Отдельно от рюкзака":"Нажми, чтобы положить":
            obstacle(r);
        boolean quick=r!=null&&r.variable()>0&&(overPocket||hover==null&&quickFocus||later(r)==0&&now(r)>0);
        if(quick&&!alert)clue="Получишь на месте";
        boolean edit=quick||r!=null&&later(r)>0;
        if(!alert&&r!=null)s.label(s.name(r),x+8,y+6,w-16,INK);
        int cy=alert||r==null?y+7:y+19;
        s.wrap(clue,x+8,cy,w-16,edit&&!alert?1:2,alert?RUST:TEAL);
        if(edit&&!alert){
            var active=r;int bottom=y+h-21;
            if(r.count()==1&&(!quick||now(r)>0)){
                s.button("remove",x+6,bottom,w-12,16,quick?"Из кармана":"Убрать из мешка",false,true,()->{
                    if(quick)removeQuick(active,false);else edit(active,-1,x+6,bottom);
                });
                return;
            }
            int mid=x+w/2;
            s.button("less",x+6,bottom,24,16,"−",false,!quick||now(r)>0,()->{
                if(quick)removeQuick(active,true);else edit(active,-1,x+6,bottom);
            });
            s.center(quick?"Карман "+now(r):"В мешке "+later(r),mid,bottom+4,INK);
            s.button("more",x+w-30,bottom,24,16,"+",false,quick?now(r)<r.variable()&&left(r)>0:room(r)>0,()->{
                if(quick)addQuick(active);else edit(active,1,x+w-25,bottom);
            });
        }else if(!alert&&h>51){
            s.label("ПКМ · по одной",x+8,y+h-14,w-16,NOTE);
        }
    }
    void render(GuiGraphics g,int mx,int my){
        s.prepare(g,mx,my);hover=null;overPocket=false;taps.clear();
        int w=s.w=Math.min(page.lines().size()<=3?421:466,s.width-10);
        int h=s.h=Math.min(page.lines().size()<=3?232:260,s.height-12);
        int x=s.x=(s.width-w)/2,y=s.y=(s.height-h)/2;
        g.fillGradient(0,0,s.width,s.height,0x39101819,0x78141817);
        int lw=(w-7)*52/100,rw=w-lw-7,rx=x+lw+7;
        Kit.kit(g,x,y,lw,h);
        boolean compact=lw<191;
        if(!compact)s.label("У огня",x+66,y+11,lw-94,SNOW);
        if(compact)g.fill(x+31,y+8,x+65,y+21,0xff202b27);
        if(compact)s.text("У огня",x+34,y+10,SNOW);
        s.button("close",x+lw-23,y+7,15,15,"×",false,true,s::onClose);
        int ix=x+9,iw=lw-18;
        int top=y+50,step=25;
        int stripH=55,foot=y+h-31;
        int rows=Math.max(2,(foot-stripH-7-top)/step);
        boolean named=page.lines().size()<=rows;
        columns=named?1:Math.max(1,iw/step);per=rows*columns;
        first=Math.min(first,(Math.max(0,page.lines().size()-1)/per)*per);
        if(page.lines().size()>per){
            s.button("left",ix,y+31,18,15,"‹",false,first>0,()->turn(-1));
            s.button("right",ix+iw-18,y+31,18,15,"›",false,first+per<page.lines().size(),()->turn(1));
            s.center("Стопки  "+(first/per+1)+" / "+((page.lines().size()+per-1)/per),ix+iw/2,y+34,MUTE);
        }else s.label(page.lines().isEmpty()?"Россыпь монет":"Выбери добычу",ix,y+34,iw,GOLD);
        for(int n=0;n<per;n++){
            int xx=ix+(named?0:(iw-columns*step)/2+n%columns*step),yy=top+n/columns*step;
            if(first+n>=page.lines().size()){
                if(!named)Kit.pocket(g,xx,yy,23,3);
                continue;
            }
            cell(page.lines().get(first+n),xx,yy,step,named,named?iw:23);
        }
        if(page.lines().isEmpty())s.center("Только монеты",ix+iw/2,top+14,MUTE);
        int clock=s.priority>0?s.priority:s.ticks;
        if(s.priority<=0)waive=false;
        if(s.priority>0){
            int span=iw-tickWidth();
            int btn=Math.min(span,63);
            s.button("leaveLoot",ix,foot+5,btn,17,"Уступить",false,!waive,()->{waive=true;leaving=false;});
            if(span-btn>5+s.len("Приоритет"))s.text("Приоритет",ix+btn+5,foot+9,MUTE);
        }else s.label("До возврата",ix,foot+9,iw-tickWidth(),MUTE);
        s.right(Wire.time(clock),ix+iw,foot+9,clock<240?BAD:GOLD);
        if(s.priority>0)s.help(ix,foot,62,24,"Отказаться от всей добычи в пользу хозяина. Esc просто закроет окно.");
        int labelStart=s.priority>0?64:0;
        s.help(ix+labelStart,foot,iw-labelStart,24,s.priority>0?"Пока только ты можешь выбрать добычу. Затем хозяин сможет опередить тебя.":"Огонь скоро останется только хозяину.");
        provisions(rx+4,y,rw-8);
        bagX=rx;bagY=y+51;bagWidth=rw;bagHeight=h-82;
        garage();
        strip(ix,foot-stripH-3,iw,stripH);
        boolean haul=sealed()>0||!s.cart.isEmpty(),ok=haul||cash()>0||!pocket.isEmpty();
        String label=leaving?sealed()>0?"В гараж только монеты":"Взять только припасы":haul?"Забрать мешок":"Взять в карман";
        s.button("pack",rx+5,y+h-25,rw-10,24,label,true,ok&&!waive,this::submit);
        s.help(rx+5,y+h-25,rw-10,24,(haul&&!page.stow().isEmpty()?page.stow()+". ":"")+
            "Припасы получишь сразу. В гараже заберёшь всё из мешка одним действием.");
        if(flight!=null){
            float t=(System.nanoTime()-started)/165000000f;
            if(t<=1){
                g.pose().pushPose();g.pose().translate(0,0,320);
                g.renderItem(s.icon(flight),Math.round(px+t*(tx-px)),Math.round(py+t*(ty-py)-16*4*t*(1-t)));
                g.pose().popPose();
            }else flight=null;
        }
    }
}
