package frostfield;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Optional directory. The two columns follow the actual order and sides.
 * The world, rather than a menu tab, is the default place to try a device. */
public final class StreetScreen extends Screen {
    private static final int PAPER=0xFFEEE1C4,DARK=0xFF142D32,INK=0xFF243E40,TEAL=0xFF235956,
        PALE=0xFFB6DFD5,GOLD=0xFFFFC267,WHITE=0xFFFFF3D9,MARK=0xFF9A462A;
    private static final int ROWS=7;
    // The approach is before 01 even though its numbers were appended.
    // Index buttons by the permanent number and page in walking order.
    private static final List<Street.Bay> ROAD=Street.ALL.stream().sorted(
        java.util.Comparator.comparingInt(Street.Bay::z).reversed().thenComparingInt(Street.Bay::id)).toList();
    private void focusNumber(int id){
        var b=Street.ALL.get(id);
        first=b.tour()?0:Math.clamp(ROAD.indexOf(b)/2-2,0,endRow());
    }
    private int first;
    private String number="";
    private static final String[] FAST={"На слух","Улица","Сейф","Турели","Воздух","Пайка","Гаджеты","Серии"};
    private static final int[] LANDINGS={80,0,3,22,30,60,64,72};
    private int mx,my;
    private final FieldFace.Plates samples=new FieldFace.Plates();
    private final List<Hit> pages=new ArrayList<>();
    private final List<Hit> actions=new ArrayList<>();
    private record Hit(int x,int y,int w,int h,Runnable fn){
        boolean has(double px,double py){return px>=x && px<x+w && py>=y && py<y+h;}
    }
    public StreetScreen(){
        super(Component.literal("Испытательная улица"));
        var state=Street.view();
        if(state!=null && state.current()>=0)focusNumber(state.current());
    }
    @Override public boolean isPauseScreen(){return true;}
    private static int endRow(){return Street.ALL.size()/2-ROWS;}
    private void label(GuiGraphics gg,int x,int y,int w,String text,int color){
        FieldFace.line(gg,font,x+1,y,w-2,text,color,true);
    }
    private boolean box(GuiGraphics gg,int x,int y,int w,int h,String text,int bg,int fg,Runnable action){
        var hit=new Hit(x,y,w,h,action);actions.add(hit);
        boolean hover=hit.has(mx,my);
        FieldFace.cap(gg,x,y,w,h,bg,hover);
        if(!text.isEmpty())label(gg,x+2,y+(h-9)/2,w-4,text,hover?INK:fg);
        return hover;
    }
    private void turn(int n){actions.clear();pages.clear();number="";first=Math.clamp(first+n,0,endRow());}
    private Street.Bay typed(){
        if(number.isEmpty())return null;
        int n=Integer.parseInt(number);
        return n>0 && n<=Street.ALL.size()?Street.ALL.get(n-1):null;
    }
    private void revise(String next){
        actions.clear();pages.clear();number=next;
        var target=typed();
        if(target!=null)focusNumber(target.id());
        else if(number.isEmpty()){
            var view=Street.view();
            if(view!=null && view.current()>=0)focusNumber(view.current());
        }
    }
    private void book(Street.Bay b){
        minecraft.pushGuiLayer(new frostbases.client.ManualScreen(FieldFace.Plates.topic(b)));
    }
    private void go(Street.Bay b){onClose();Street.jump(b,0);}
    private void numbered(){
        var target=typed();
        if(target!=null)go(target);
    }
    @Override public void tick(){
        if(!Street.active() || !FieldTravel.available(minecraft))onClose();
    }
    @Override public void render(GuiGraphics gg,int x,int y,float dt){
        this.mx=x;this.my=y;actions.clear();pages.clear();
        var view=Street.view();
        if(view==null)return;
        var target=typed();
        var active=view.current()<0?ROAD.getFirst():Street.ALL.get(view.current());
        int w=Math.min(width-12,586),h=Math.min(height-10,394),left=(width-w)/2,top=(height-h)/2;
        int bottom=top+h,end=left+w,half=(w-20)/2;
        boolean small=h<275;
        int head=small?54:60,foot=small?57:86;
        int step=Math.max(14,(h-head-foot)/ROWS);
        gg.fill(0,0,width,height,0x99091214);
        FieldFace.frame(gg,left-4,top-4,w+8,h+8);
        FieldFace.recess(gg,left+6,top+4,w-102,18);
        FieldFace.lamp(gg,left+9,top+7,11,number.isEmpty()?1:2);
        int axis=left+w/2;
        gg.fill(axis-2,top+head-9,axis+2,top+head+ROWS*step-2,0xff927345);
        String heading=number.isEmpty()?"ПОЛИГОН   /   "+active.number()+"  "+active.title():
            target!=null?target.number()+"   "+target.title()+"   ·   Enter":
            number.equals("0")?"0 _     Введи вторую цифру":number+"   Введи номер от 1 до "+Street.ALL.size();
        String record=view.results()[active.id()];
        boolean hasScore=number.isEmpty() && record!=null && !record.isBlank();
        if(hasScore){
            String lead=active.number()+"  "+active.title()+"    ·    ";
            heading=(font.width(lead+record)<=w-126?lead:active.number()+"   ·   ")+record;
        }
        label(gg,left+22,top+9,w-122,heading,hasScore?GOLD:WHITE);
        box(gg,end-95,top+6,25,16,"‹",TEAL,WHITE,()->turn(-ROWS));
        var lo=ROAD.get(first*2);var hi=ROAD.get((first+ROWS)*2-1);
        label(gg,end-70,top+10,37,lo.id()>hi.id()?"Вход":lo.number()+"–"+hi.number(),PALE);
        box(gg,end-33,top+6,25,16,"›",TEAL,WHITE,()->turn(ROWS));
        int shortcut=(w-14-2*(FAST.length-1))/FAST.length;
        for(int i=0;i<FAST.length;i++){
            int index=LANDINGS[i];
            box(gg,left+7+i*(shortcut+2),top+24,shortcut,15,FAST[i],INK,GOLD,()->go(Street.ALL.get(index)));
        }
        label(gg,left+6,top+head-12,half,"◀    СЛЕВА",GOLD);
        label(gg,left+14+half,top+head-12,half,"СПРАВА    ▶",GOLD);
        var hover=target==null?active:target;
        for(int j=0;j<ROWS*2;j++){
            var b=ROAD.get(first*2+j);
            int bx=left+7+(j%2)*(half+6),by=top+head+(j/2)*step;
            boolean selected=(number.isEmpty()?active:target)==b;
            if(j%2==0){
                int y0=by+step/2-2;
                gg.fill(axis-2,y0-2,axis+2,y0+2,(active.row()==b.row())?GOLD:PALE);
            }
            var hit=new Hit(bx,by,half,step-2,()->go(b));
            actions.add(hit);
            pages.add(new Hit(bx,by,half,step-2,()->book(b)));
            boolean hot=hit.has(mx,my);
            if(hot && target==null)hover=b;
            int no=half>185?32:22;
            int paper=bx+no;
            FieldFace.recess(gg,bx,by,no+2,step-2);
            FieldFace.paper(gg,paper,by,half-no,step-2,selected,hot);
            int colour=selected && !hot?WHITE:INK;
            int yl=by+(step-10)/2;
            if(no>22)FieldFace.lamp(gg,bx+2,by+(step-11)/2,9,selected?2:hot?1:0);
            label(gg,bx+no-22,yl,21,b.number(),selected?GOLD:WHITE);
            int size=step>=21 && half>=175?Math.min(27,step-6):0;
            int pad=size>0?size+11:7;
            if(size>0)samples.draw(gg,b,view.finishes()[b.id()],paper+7,by+(step-2-size)/2,size);
            label(gg,paper+pad,yl,half-no-pad-8,b.title(),colour);
        }
        int name=bottom-foot;
        if(!small){
            label(gg,left+5,name+1,w-10,hover.location()+"    /    "+(Street.district(hover.row())==9?"Стенд · ":"")+hover.finishName(view.finishes()[hover.id()]),GOLD);
            if(font.width(hover.shortText())<=w-14)label(gg,left+5,name+15,w-10,hover.shortText(),WHITE);
            else{
                var a=hover.shortText();
                int cut=a.lastIndexOf(' ',a.length()/2+5);
                if(cut<=0)label(gg,left+5,name+15,w-10,a,WHITE);
                else{
                    label(gg,left+5,name+12,w-10,a.substring(0,cut),WHITE);
                    label(gg,left+5,name+22,w-10,a.substring(cut+1),WHITE);
                }
            }
        }
        int base=bottom-53,span=(w-18)/3;
        if(!number.isEmpty()){
            // A typed number previews a different bay. Never leave the
            // previous bay's reset or role switches under that heading.
            if(target!=null){
                box(gg,left+7,base,span,16,"К стенду "+target.number(),TEAL,WHITE,this::numbered);
                box(gg,left+9+span,base,span,16,"Открыть книгу",INK,GOLD,()->book(target));
            }
            box(gg,left+11+span*2,base,span,16,"Сбросить номер",MARK,WHITE,()->revise(""));
        }else controls(gg,active,view,left,w,base);
        box(gg,left+7,bottom-34,span,15,"Сценки",INK,WHITE,()->minecraft.setScreen(new BoothScreen()));
        box(gg,left+9+span,bottom-34,span,15,"Реплики",INK,WHITE,()->minecraft.setScreen(new ReplyShelf(this)));
        box(gg,left+11+span*2,bottom-34,span,15,"Вернуться",INK,WHITE,this::onClose);
        label(gg,left+3,bottom-14,w-6,w>=430?"ЛКМ  ·  перейти      ПКМ  ·  открыть книгу      01–92 и Enter  ·  по номеру":"ЛКМ — перейти   ПКМ — книга   01–92 и Enter",PALE);
    }
    private void controls(GuiGraphics gg,Street.Bay active,Street.Panel view,int left,int w,int base){
        boolean dummy=active.key().equals("dummy"),horn=active.key().equals("horn");
        int count=active.lane()?6:horn?5:4;
        boolean raid=Street.visitorAt(active,view.roles()[active.id()]);
        for(int j=0;j<count;j++){
            final int n=j<4 || horn?j:j+1;
            String caption=switch(n){
                case 3->w/count<83?(raid?"Хозяин":"Чужой"):(raid?"Стать хозяином":"Стать чужим");
                case 4->minecraft.level!=null &&
                    minecraft.level.getBlockEntity(active.device()) instanceof frostbases.PowerNode unit &&
                    (unit.dial()&7)==7?"Отбой":"Вызов";
                case 5->dummy?"Очередь":"Забег";
                case 6->dummy?"Укрытие":"Поперёк";
                default->Street.CONTROL[n];
            };
            int start=left+7+(w-12)*j/count,finish=left+7+(w-12)*(j+1)/count;
            box(gg,start,base,finish-start-2,16,caption,n<4?TEAL:n==6?INK:MARK,n==6?GOLD:WHITE,()->{
                onClose();FieldTravel.use(p->Street.action(p,active,n));
            });
        }
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(button==1)for(var hit:pages)if(hit.has(x,y)){hit.fn.run();return true;}
        if(button==0)for(var hit:actions)if(hit.has(x,y)){hit.fn.run();return true;}
        return super.mouseClicked(x,y,button);
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
        if(dy==0)return false;
        turn(dy<0?2:-2);return true;
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(TestField.OPEN.matches(key,scan)){onClose();return true;}
        int digit=key>=48 && key<=57?key-48:key>=320 && key<=329?key-320:-1;
        if(digit>=0){
            revise((number.length()>=2?"":number)+digit);
            return true;
        }
        if(key==259 && !number.isEmpty()){revise(number.substring(0,number.length()-1));return true;}
        if(key==261 && !number.isEmpty()){revise("");return true;}
        if(key==268 || key==269){turn(key==268?-endRow():endRow());return true;}
        if(key==257 || key==335){numbered();return true;}
        if(key==266 || key==267){turn(key==266?-ROWS:ROWS);return true;}
        return super.keyPressed(key,scan,mods);
    }
}
