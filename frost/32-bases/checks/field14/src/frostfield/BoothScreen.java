package frostfield;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** A pocket viewing stand. It uses exactly one detached machine at a time. */
public final class BoothScreen extends Screen {
    private static final int PAPER=0xFFEEE5CC,INK=0xFF172E32,TRIM=0xFFC68745,SEAL=0xFFF9C574,
        CREAM=0xFFFFF3D0,COAT=0xFF205052,PALE=0xFFB7D6CB,MUTED=0xFF345357;
    private static int selected;
    private static boolean muted;
    private int x,y,w,h,aside,vx,vy,vw,vh,low,where,who;
    private float turn,pitch,zoom,panX,panY;
    private boolean chapters,panning,shifted;
    private long started;
    private boolean done,compact,dragging,detail;
    private Projector projector;
    private Takes.Take take;
    private float picture=-1,displayed;
    private boolean frozen;
    private GuiGraphics g;
    private record Spot(int x,int y,int w,int h,String id,Runnable call){
        boolean has(double px,double py){return px>=x && px<x+w && py>=y && py<y+h;}
    }
    private final List<Spot> spots=new ArrayList<>();

    public BoothScreen(){super(Component.literal("Сценки в мастерской"));}
    BoothScreen(String key){this();int id=Takes.locate(key);if(id>=0)selected=id;}
    private void rect(int x,int y,int w,int h,int c){g.fill(x,y,x+w,y+h,c);}
    private void text(int x,int y,String s,int color){g.drawString(font,s,x,y,color,false);}
    private void middle(int x,int y,int area,String s,int color){
        FieldFace.line(g,font,x+2,y,area-4,s,color,true);
    }
    private void button(int x,int y,int w,int h,String id,String name,int c,Runnable click){
        var b=new Spot(x,y,w,h,id,click);spots.add(b);
        boolean over=b.has(where,who);
        if(c==PAPER)FieldFace.paper(g,x,y,w,h,false,over);
        else FieldFace.cap(g,x,y,w,h,c,over || c==SEAL);
        middle(x,y+(h-8)/2,w,name,over || c==PAPER || c==SEAL?INK:CREAM);
    }
    @Override public boolean isPauseScreen(){return true;}
    @Override protected void init(){
        TestField.entered();
        w=Math.min(612,width-8);
        h=Math.min(363,height-8);
        x=(width-w)/2;y=(height-h)/2;
        compact=w<440 || h<270;
        aside=Math.clamp(w/3,103,178);
        low=y+h-(compact?62:58);
        vx=x+aside+10;vy=y+45;
        vw=x+w-6-vx;vh=low-vy-21;
        if(projector==null)select(selected);
    }
    private void select(int id){
        chapters=false;
        selected=Math.floorMod(id,Takes.ALL.size());take=Takes.ALL.get(selected);
        detail=Projector.feature(take.key())!=null;
        resetPose();replay();
    }
    private void resetPose(){
        turn=take.turn();panX=panY=0;dragging=panning=false;
        pitch=switch(take.key()){
            case "teeth"->35;case "pit"->37;
            case "moon","gnome"->9;case "paper"->6;case "air"->3;
            case "drill","scope","snow","chime","fizz"->7;
            case "stamp","bolt","salute","watch","drawer","peek","escape","curtain","pennant"->5;
            case "gauge","taste","misfire","mishap","helper","idea","turbo"->7;
            case "truce","note","clockwork","revenge"->3;
            default->12;
        };
        zoom=detail?1:switch(take.key()){
            case "gate"->.95f;case "pit","push"->.73f;case "teeth"->.94f;
            case "spring","drawer","peek","truce","escape","note","core"->.98f;default->1f;
        };
    }
    private void replay(){
        if(projector!=null)projector.close();
        picture=-1;displayed=0;frozen=false;
        projector=new Projector(take);started=-1;done=false;
    }
    // Freeze the pose the player actually saw. A still never re-triggers a clip.
    // The global sound manager (other devices, music and the world) is untouched.
    private void still(){
        if(done){
            replay();
            picture=0;
        }else if(!frozen)picture=displayed;
        else picture=Math.min(take.length(),(float)Math.floor(picture)+1);
        frozen=true;
        projector.close();
    }
    private void exhibit(){
        var row=Stops.lookup(Stops.CATALOGUE,take.device());
        int column=switch(take.series()){case STANDARD->1;case DESPICABLE->2;case PHINEAS->3;};
        onClose();
        if(Street.active()){
            var b=Street.lookup(take.device());
            if(b!=null)Street.jump(b,column);else minecraft.setScreen(new StreetScreen());
        }else FieldScreen.fromBooth(row,column);
    }
    private void chapter(int step){
        int next=Math.floorMod(Takes.chapter(selected)+step,Takes.CHAPTERS.size());
        select(Takes.first(next));
    }
    private void back(){minecraft.setScreen(Street.active()?new StreetScreen():new FieldScreen());}
    @Override public void tick(){
        if(!FieldTravel.available(minecraft))onClose();
    }
    @Override public void removed(){
        if(projector!=null)projector.close();
        projector=null;
        super.removed();
    }
    @Override public void render(GuiGraphics gg,int mx,int my,float delta){
        if(projector==null || !FieldTravel.available(minecraft))return;
        g=gg;spots.clear();where=mx;who=my;
        rect(0,0,width,height,0xA30A191E);
        rect(x+2,y+3,w,h,0x92000000);
        FieldFace.frame(g,x,y,w,h);
        int right=x+w-6;
        button(x+6,y+6,compact?67:92,17,"dir",Street.active()?"‹ Улица":compact?"‹ Меню":"‹ К разделам",COAT,this::back);
        button(right-18,y+6,18,17,"close","×",0xFF833D2E,this::onClose);
        int quiet=compact?43:94;
        button(right-20-quiet,y+6,quiet,17,"quiet",muted?(compact?"Тихо":"Звук выключен"):
            (compact?"Звук":"Звук включён"),muted?0xFF89472D:COAT,()->{muted=!muted;replay();});
        int a=x+(compact?79:106);
        int reserve=compact?0:45;
        FieldFace.recess(g,a,y+6,right-quiet-24-a,17);
        if(!compact){
            FieldFace.reel(g,a+2,y+5,18,false);
            FieldFace.reel(g,a+20,y+5,18,true);
        }
        FieldFace.line(g,font,a+reserve+3,y+11,right-quiet-32-a-reserve,
            (selected+1)+" / "+Takes.ALL.size()+"   "+take.title(),CREAM,false);
        int section=Takes.chapter(selected);
        button(x+6,y+27,15,16,"prevSet","‹",COAT,()->chapter(-1));
        button(x+aside-9,y+27,15,16,"nextSet","›",COAT,()->chapter(1));
        button(x+22,y+27,aside-32,16,"sections",chapters?"Все разделы":Takes.CHAPTERS.get(section)+(compact?"":"  ▾"),
            chapters?SEAL:0xFF305F61,()->chapters=!chapters);
        int first=Takes.first(section);
        int count=section+1<Takes.CHAPTERS.size()?Takes.first(section+1)-first:Takes.ALL.size()-first;
        int total=chapters?Takes.CHAPTERS.size():count;
        int bh=Math.min(29,(vh+(chapters?18:0))/total);
        String hover=null;
        for(int i=0;i<total;i++){
            int n=chapters?Takes.first(i):first+i,dy=vy+i*bh;
            if(chapters){
                String label=Takes.CHAPTERS.get(i);
                button(x+6,dy,aside,bh-1,"section"+i,label,section==i?SEAL:PAPER,()->select(n));
                if(font.width(label)>aside-3 && spots.getLast().has(mx,my))hover=label;
                continue;
            }
            var row=Takes.ALL.get(n);
            var button=new Spot(x+6,dy,aside,bh-1,"line"+i,()->select(n));spots.add(button);
            FieldFace.paper(g,x+6,dy,aside,bh-1,false,n==selected || button.has(mx,my));
            if(n==selected)FieldFace.lamp(g,x+7,dy+(bh-10)/2,9,3);
            FieldFace.line(g,font,x+19,dy+(bh-9)/2,aside-23,row.title(),INK,false);
            if(font.width(row.title())>aside-23 && button.has(mx,my))hover=row.title();
        }
        int small=compact?19:29;
        int end=right;
        button(end-small,y+27,small,16,"plus","+",COAT,()->zoom(.2f));
        button(end-2*small-1,y+27,small,16,"minus","−",COAT,()->zoom(-.2f));
        int lens=compact?43:79;
        String view=detail?(compact?"Целиком":"Общий вид"):(compact?"Крупно":"Крупный план");
        button(end-2*small-lens-2,y+27,lens,16,"lens",view,detail?0xFF98612B:COAT,
            ()->{detail=!detail;resetPose();});
        int labelWidth=vw-2*small-lens-7;
        FieldFace.line(g,font,vx+2,y+31,labelWidth,take.label(),PALE,false);
        if(mx>=vx && mx<vx+labelWidth && my>=y+27 && my<vy && font.width(take.label())>labelWidth)
            hover=take.label();
        // Dark enamel camera box, two inspection lamps and four alignment marks.
        int inner=switch(take.series()){case DESPICABLE->0xFF273E50;case PHINEAS->0xFF453A55;default->0xFF304842;};
        rect(vx,vy,vw,vh,0xFF0C1C1E);rect(vx+1,vy+1,vw-2,vh-2,inner);
        for(int j=13;j<vw-9;j+=19)rect(vx+j,vy+1,1,vh-2,0x11B9DBEA);
        for(int j=11;j<vh-4;j+=19)rect(vx+1,vy+j,vw-2,1,0x11B9DBEA);
        for(int j=0;j<2;j++)for(int k=0;k<2;k++){
            rect(vx+(j==0?4:vw-11),vy+(k==0?4:vh-5),7,1,SEAL);
            rect(vx+(j==0?4:vw-5),vy+(k==0?4:vh-11),1,7,SEAL);
        }
        if(started<0)started=Util.getMillis();
        float t=picture>=0?picture:Math.min(take.length(),(Util.getMillis()-started)*.02f);
        displayed=t;done=t>=take.length();
        projector.draw(g,vx+1,vy+1,vw-2,vh-2,t,turn,pitch,zoom,panX,panY,muted || frozen,detail);
        int rail=vy+vh+2;
        if(!chapters){
            var row=Stops.lookup(Stops.CATALOGUE,take.device());
            var onStreet=Street.active()?Street.lookup(take.device()):null;
            String name=onStreet!=null?"К стенду  ·  "+onStreet.number():Street.active()?"К указателю":"К стенду  ·  "+row.code();
            button(x+6,rail,aside,16,"exhibit",name,0xFF305F61,this::exhibit);
            if(spots.getLast().has(mx,my))hover=onStreet!=null?onStreet.title()+" · "+onStreet.location():"К прибору той же серии";
        }
        int hold=compact?62:83;
        button(vx,rail,hold,16,"still",done?"В начало":frozen?"Кадр +1":"Стоп-кадр",
            frozen?SEAL:0xFF774734,this::still);
        if(spots.getLast().has(mx,my))hover="Останови движение, затем жми по одному кадру. «Повторить» вернёт звук.";
        int lenWidth=compact?37:68;
        int line=vx+hold+5,len=vw-hold-lenWidth-10;
        rect(line,rail+6,len,4,MUTED);
        rect(line,rail+6,Math.round(len*t/take.length()),4,0xFF4F9B8C);
        for(var cue:take.sounds()){
            int u=line+len*cue.at()/take.length();
            rect(u,rail+4,cue.personal()?2:1,8,cue.personal()?SEAL:PALE);
            if(my>=rail && my<=rail+16 && Math.abs(mx-u)<=3)
                hover=cue.personal()?"Личная запись":"Звук механизма";
        }
        int thumb=line+Math.round(len*t/take.length());
        rect(thumb-1,rail+2,3,12,CREAM);
        String time=(int)t+" / "+take.length();
        middle(line+len+4,rail+4,lenWidth,compact?Integer.toString((int)t):time,PALE);
        String explain=projector.missing?"Эта реплика есть в отдельном звуковом наборе. Проверь, включён ли он в настройках ресурсов.":take.caption();
        var rows=font.split(Component.literal(explain),w-20);
        for(int i=0;i<Math.min(3,rows.size());i++)g.drawString(font,rows.get(i),x+10,low+2+10*i,CREAM,false);
        int by=y+h-24;
        button(x+6,by,compact?43:76,18,"prev","‹ Назад",COAT,()->select(selected-1));
        button(x+(compact?51:84),by,compact?63:101,18,"start","Повторить",done?SEAL:0xFF396B59,this::replay);
        button(x+(compact?116:187),by,compact?53:77,18,"next","Далее ›",COAT,()->select(selected+1));
        int left=x+(compact?173:272);
        String hint="ЛКМ · поворот     ПКМ · сдвиг     Колесо · масштаб";
        if(font.width(hint)>right-left-3)hint="ЛКМ поворот  ПКМ сдвиг  Колесо ±";
        if(font.width(hint)>right-left-3)hint="ЛКМ поворот  ПКМ сдвиг";
        if(font.width(hint)>right-left-3)hint="Как крутить?";
        middle(left,by+5,right-left,hint,PALE);
        if(mx>=left && mx<right && my>=by && my<by+18)
            hover="Тяни левой кнопкой для поворота, правой для сдвига. Щёлкни правой, чтобы вернуть вид.";
        if(rows.size()>3 && my>=low && my<by && mx>=x && mx<right)
            g.renderComponentTooltip(font,List.of(Component.literal(take.title()),Component.literal(explain)),mx,my);
        else if(hover!=null)g.renderTooltip(font,Component.literal(hover),mx,my);
    }
    private void zoom(float d){zoom=Math.clamp(zoom+d,.46f,2.38f);}
    private boolean viewport(double a,double b){return a>=vx && b>=vy && a<vx+vw && b<vy+vh;}
    @Override public boolean mouseClicked(double a,double b,int button){
        if(button==0)for(var cell:spots)if(cell.has(a,b)){cell.call.run();return true;}
        if(viewport(a,b)){
            if(button==1){panning=true;shifted=false;}
            else if(button==0)dragging=true;
            else if(button==2){detail=!detail;resetPose();}
            return true;
        }
        return super.mouseClicked(a,b,button);
    }
    @Override public boolean mouseDragged(double a,double b,int button,double dx,double dy){
        if(panning && button==1){
            if(Math.abs(dx)+Math.abs(dy)>.02)shifted=true;
            panX=Math.clamp(panX+(float)dx/vw,-.72f,.72f);
            panY=Math.clamp(panY+(float)dy/vh,-.72f,.72f);
            return true;
        }
        if(dragging && button==0){turn+=dx*.83f;pitch=Math.clamp(pitch-(float)dy*.72f,-83f,83f);return true;}
        return super.mouseDragged(a,b,button,dx,dy);
    }
    @Override public boolean mouseReleased(double a,double b,int button){
        if(button==1 && panning){
            if(!shifted){detail=Projector.feature(take.key())!=null;resetPose();}
            panning=false;
            return true;
        }
        if(button==0)dragging=false;
        return super.mouseReleased(a,b,button);
    }
    @Override public boolean mouseScrolled(double a,double b,double horizontal,double wheel){
        if(viewport(a,b))zoom((float)wheel*.14f);
        else if(wheel!=0)select(selected+(wheel<0?1:-1));
        return true;
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(key==InputConstants.KEY_ESCAPE){if(chapters)chapters=false;else back();return true;}
        if(key==InputConstants.KEY_PERIOD){still();return true;}
        if(key==InputConstants.KEY_TAB){chapters=!chapters;return true;}
        if(TestField.OPEN.matches(key,scan)){onClose();return true;}
        if(key==InputConstants.KEY_SPACE || key==InputConstants.KEY_RETURN){replay();return true;}
        if(key==InputConstants.KEY_LEFT || key==InputConstants.KEY_RIGHT){select(selected+(key==InputConstants.KEY_LEFT?-1:1));return true;}
        if(key==InputConstants.KEY_PAGEUP || key==InputConstants.KEY_PAGEDOWN){chapter(key==InputConstants.KEY_PAGEUP?-1:1);return true;}
        return super.keyPressed(key,scan,mods);
    }
    public boolean choose(String id){
        if(!Boolean.getBoolean("frostbases.clientCheck"))return false;
        for(var cell:spots)if(cell.id.equals(id))
            return mouseClicked(cell.x+cell.w*.5,cell.y+cell.h*.5,0);
        return false;
    }
    /** The throw-away screenshot fixture can hold a pose without touching a player. */
    public boolean hold(String name,int tick){
        if(!Boolean.getBoolean("frostbases.clientCheck"))return false;
        int n=Takes.locate(name);
        if(n<0)return false;
        if(n!=selected)select(n);
        picture=tick;return true;
    }
}
