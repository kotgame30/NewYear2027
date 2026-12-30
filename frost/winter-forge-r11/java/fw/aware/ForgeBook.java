package fw.aware;

import static fw.aware.Atelier.*;
import static fw.aware.NorthArms.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.*;
import net.minecraft.world.item.*;
import org.lwjgl.glfw.GLFW;

/** The index has three leaves of seven chapters. All recipe state comes from the server. */
final class ForgeBook extends Screen {
    static final int W=610,H=328,L=149,M=342;
    static final int INK=0xff0d121d,BASE=0xff171f2d,EDGE=0xff354358,BRASS=0xffc7a263,PALE=0xffffe4a6,
        TEXT=0xffe6edf2,MUTE=0xff98adbc,ICE=0xff85c4ec,GOOD=0xff8cdfbe,BAD=0xffff9e8d;
    ForgeWire.Page msg;
    int index,hoverX,hoverY,confirm,age,submitted=-1,notice,bookMode;
    float scale,ox,oy,yaw,previousYaw;
    boolean dawn,drag,held,saveFailed;
    ForgeBook(ForgeWire.Page p){
        super(Component.literal("Северная кузница"));
        msg=p;index=p.index();dawn=test(cell(),AWAKE);
    }
    static void open(ForgeWire.Page p){
        var m=Minecraft.getInstance();
        if(m.player==null||p.index()<1||p.index()>plans.length)return;
        if(m.screen instanceof ForgeBook f){
            if(f.msg.ticket()!=p.ticket()&&p.note()==0&&p.kind()==0)f.select(p.index());
            f.msg=p;f.submitted=f.age;f.notice=f.age+85;f.confirm=0;
            if(p.note()==14)f.dawn=true;
        }else if(p.note()==0&&p.kind()==0&&m.screen==null)m.setScreen(new ForgeBook(p));
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void removed(){
        if(minecraft!=null&&minecraft.getConnection()!=null)ForgeWire.Request.send(4,index,msg.ticket());
    }
    int cell(){return msg.entries()[index-1];}
    int op(){
        return !test(cell(),CRAFTED)?FORGE:!test(cell(),CARRY)?REPLACE:AWAKEN;
    }
    @Override public void tick(){
        age++;
        if(confirm>0)--confirm;
        if(!drag&&!held){previousYaw=yaw;yaw+=.34f;}
        if(age%85==0&&msg.kind()==0&&confirm==0)ForgeWire.Request.send(0,index,msg.ticket());
        if(minecraft.player==null||!minecraft.player.isAlive())onClose();
    }
    @Override protected void init(){
        int pixel=(int)Math.floor(minecraft.getWindow().getGuiScale());
        int usable=Math.max(1,(int)Math.floor(Math.min((minecraft.getWindow().getWidth()-12.)/W,(minecraft.getWindow().getHeight()-12.)/H)));
        scale=(float)Math.min(usable,Math.max(1,pixel))/Math.max(.5f,(float)minecraft.getWindow().getGuiScale());
        scale=Math.min(scale,Math.min((width-4f)/W,(height-4f)/H));
        ox=(width-W*scale)/2;oy=(height-H*scale)/2;
    }
    int X(double x){return Mth.floor((x-ox)/scale);}
    int Y(double y){return Mth.floor((y-oy)/scale);}
    boolean hit(int x,int y,int w,int h){return hoverX>=x&&hoverY>=y&&hoverX<x+w&&hoverY<y+h;}
    void box(GuiGraphics g,int x,int y,int w,int h,int fill,int edge){
        g.fill(x,y,x+w,y+h,edge);g.fill(x+1,y+1,x+w-1,y+h-1,fill);
    }
    void text(GuiGraphics g,String s,int x,int y,int color){
        g.drawString(font,s,x,y,color,false);
    }
    void label(GuiGraphics g,String s,int x,int y,int color,int w){
        if(font.width(s)>w)s=font.plainSubstrByWidth(s,w-7)+"…";text(g,s,x,y,color);
    }
    void center(GuiGraphics g,String s,int x,int y,int color){text(g,s,x-font.width(s)/2,y,color);}
    void button(GuiGraphics g,String s,int x,int y,int w,int h,boolean enabled,boolean primary){
        boolean hot=enabled&&hit(x,y,w,h);
        box(g,x,y,w,h,!enabled?0xff1a2532:primary?hot?0xfffce4aa:0xffe2b974:hot?0xff34465d:0xff223044,
           !enabled?EDGE:hot?0xfffceec6:primary?PALE:0xff52647c);
        center(g,s,x+w/2,y+(h-8)/2,!enabled?0xff758696:primary?INK:hot?PALE:TEXT);
    }
    int paragraph(GuiGraphics g,String str,int x,int y,int w,int tint,int max){
        int n=0;
        for(var l:font.split(Component.literal(str),w)){
            if(n++==max)break;g.drawString(font,l,x,y,tint,false);y+=11;
        }return y;
    }
    static String two(int n){return (n<10?"0":"")+n;}
    static int dark(int c,float k){return 0xff000000|IronDance.mix(INK,c,k);}
    void track(GuiGraphics g,int x,int y,int w,int filled,int max,int tint){
        for(int i=0;i<max;i++){
            int u=x+i*w/max;
            g.fill(u,y,x+(i+1)*w/max-2,y+3,i<filled?tint:EDGE);
        }
    }
    void shelf(GuiGraphics g){
        int first=((index-1)/7)*7+1;
        text(g,"Специализации",13,46,MUTE);
        for(int j=0;j<7;j++){
            int i=first+j;var p=plan(i);
            int b=msg.entries()[i-1],y=62+31*j;boolean own=i==index;
            boolean hot=hit(9,y,L-17,30);
            int tint=0xff000000|p.color();
            g.fill(9,y,L-8,y+29,own?dark(tint,.21f):hot?0xff243146:0xff182232);
            if(own)g.fill(9,y,12,y+29,tint);
            text(g,two(i),16,y+5,own?tint:MUTE);
            String book=p.book().name();
            if(i==4)book="Алхимик";
            label(g,book,33,y+5,own?TEXT:MUTE,104);
            int color=test(b,AWAKE)?PALE:test(b,CRAFTED)?GOOD:test(b,BOOK)?ICE:MUTE;
            text(g,test(b,AWAKE)?"✦":test(b,CRAFTED)?"+":test(b,BOOK)?"·":"–",19,y+16,color);
            label(g,p.name(),33,y+16,own?tint:TEXT,104);
        }
        button(g,"‹",10,289,26,24,msg.kind()==0&&first>1,false);
        button(g,"›",L-35,289,26,24,msg.kind()==0&&first<15,false);
        center(g,((index-1)/7+1)+"  /  3",L/2,297,MUTE);
    }
    void stage(GuiGraphics g,Plan a,int tint,float partial){
        int cx=(L+M)/2,cy=152;
        g.fillGradient(L+1,36,M,281,dark(a.dark(),.28f),0xff101724);
        float t=age+partial;
        for(int j=0;j<88;j++){
            float v=(j*31.7f+t*(.16f+.042f*(j%3)))%217;
            int x=L+9+(j*151)%(M-L-18),y=267-(int)v;
            int c=dark(tint,.15f+.22f*(1+Mth.sin(j*.72f+t*.052f)));
            g.fill(x,y,x+1,y+1,c);
            if(j%13==0){g.fill(x-1,y,x+2,y+1,c);g.fill(x,y-1,x+1,y+2,c);}
        }
        for(int j=0;j<120;j++){
            float a1=(j/120f)*6.283185f;
            int u=cx+(int)(Mth.cos(a1)*76),v=cy+(int)(Mth.sin(a1)*76);
            int r=j%10==0?2:1;
            g.fill(u,v,u+r,v+r,dark(tint,r==2?.54f:.23f));
        }
        center(g,dawn?"✦  Пробуждение":"Обычная ковка",cx,47,dawn?PALE:MUTE);
        center(g,"Зажми ЛКМ и вращай",cx,243,MUTE);
        g.flush();
        var ps=g.pose();
        ps.pushPose();ps.translate(cx,cy,160);
        float h=held||drag?yaw:Mth.lerp(partial,previousYaw,yaw);
        float heading=19+27*Mth.sin(h*.024f);
        if(held||drag)heading=yaw;
        if(index==11){
            ps.translate(-31,0,0);
            IronDance.sample(ps,g.bufferSource(),11,145,heading,-17,dawn,t);
            ps.translate(62,0,0);
            IronDance.sample(ps,g.bufferSource(),22,145,heading,17,dawn,t);
        }else IronDance.sample(ps,g.bufferSource(),index,151,heading,a.gun()?17:index==18?9:index==5?0:-14,dawn,t);
        ps.popPose();g.flush();
        button(g,dawn?"Показать основу":"Показать пробуждение",L+17,257,M-L-34,20,msg.kind()==0,false);
        int y=285;for(var l:font.split(Component.literal("«"+a.lore()+"»"),M-L-18)){
            if(y>313)break;g.drawString(font,l,cx-font.width(l)/2,y,MUTE,false);y+=11;
        }
    }
    void coin(GuiGraphics g,Item item,int amount,int x,int y,int flag){
        var it=new ItemStack(item);
        boolean ok=test(cell(),flag);
        boolean hot=hit(x,y,72,23);
        box(g,x,y,72,23,hot?0xff30445b:0xff162031,ok?0xff568675:0xff654651);
        g.renderItem(it,x+4,y+3);
        text(g,"× "+amount,x+25,y+8,ok?GOOD:BAD);
    }
    void details(GuiGraphics g,Plan a,int tint){
        int x=M+12,w=W-M-24;
        int b=cell(),kind=op(),why=reason(a,b,kind);
        boolean working=msg.kind()>0;
        text(g,a.book().name(),x,46,tint);
        String name=a.name();
        float k=Math.min(1.47f,(w-5f)/font.width(name));
        g.pose().pushPose();g.pose().translate(x,60,0);g.pose().scale(k,k,1);text(g,name,0,0,TEXT);g.pose().popPose();
        text(g,a.type(),x,78,MUTE);
        g.fill(x,92,x+w,93,EDGE);
        text(g,a.passive(),x,100,tint);
        int y=paragraph(g,AuroraArms.bind(a.tip()),x,113,w,TEXT,5)+4;
        text(g,"✦ "+a.awakening(),x,y,PALE);
        paragraph(g,AuroraArms.bind(a.plus()),x,y+12,w,0xffc7cfda,3);
        g.fill(x,204,x+w,205,EDGE);
        int need=a.need(),max=a.requiredRanks(),n=Math.min(known(b),need),r=Math.min(ranks(b),max);
        text(g,test(b,BOOK)?"Чертёж открыт":"Чертёж закрыт",x,213,test(b,BOOK)?GOOD:BAD);
        text(g,"Навыки  "+n+"/"+need,x+110,213,n>=need?GOOD:MUTE);
        text(g,"Ранги  "+r+"/"+max,x+185,213,r>=max?GOOD:MUTE);
        track(g,x+110,224,61,n,need,tint);track(g,x+185,224,55,r,max,PALE);
        boolean awaken=kind==AWAKEN;
        coin(g,awaken?Items.DIAMOND:Items.IRON_INGOT,awaken?a.diamonds():a.iron(),x,234,awaken?GEMS:INGOTS);
        coin(g,Items.AMETHYST_SHARD,a.shards(),x+83,234,CRYSTAL);
        coin(g,awaken?Items.GOLD_INGOT:a.focus(),awaken?a.gold():a.count(),x+166,234,awaken?SUN:CATALYST);
        String line=why==0?"Материалы готовы":NOTES[why];
        int color=why==0?GOOD:why==10?PALE:MUTE;
        if(why==4)line="Для ковки изучи "+need+" разных навыка";
        if(why==8&&index==11)line="Положи оба клинка в инвентарь";
        if(why==9)line="Для пробуждения набери ранги · "+r+" из "+max;
        if(test(b,AWAKE)&&kind==AWAKEN&&n>=need&&r<max){line="Верни ранги для пробуждения · "+r+" из "+max;color=PALE;}
        if(why==6){
            Item focus=!test(b,awaken?GEMS:INGOTS)?awaken?Items.DIAMOND:Items.IRON_INGOT:
                !test(b,CRYSTAL)?Items.AMETHYST_SHARD:awaken?Items.GOLD_INGOT:a.focus();
            line="Не хватает • "+focus.getDescription().getString();
        }
        if(msg.note()>0&&notice>age){line=NOTES[msg.note()];color=msg.note()>=13&&msg.note()<16?GOOD:BAD;}
        if(confirm>0){line="Старое клеймо погаснет. Подтверди ещё раз";color=BAD;}
        if(working){line="Не закрывай окно до конца ковки";color=PALE;}
        for(int j=0;j<3;j++)if(hit(x+j*83,234,72,23)){
            Item mat=j==0?awaken?Items.DIAMOND:Items.IRON_INGOT:j==1?Items.AMETHYST_SHARD:awaken?Items.GOLD_INGOT:a.focus();
            line=mat.getDescription().getString();color=TEXT;
        }
        label(g,line,x,266,color,w);
        String btn=working?"Ковка…":switch(kind){
            case AWAKEN->n<need?"Оружие спит":test(b,AWAKE)?(r>=max?"✦  Пробуждено":"Пробуждение спит"):"Пробудить";
            case REPLACE->confirm>0?"Сменить клеймо":"Выковать заново";
            default->index==11?"Выковать пару":"Выковать";
        };
        button(g,btn,x,284,w-4,29,!working&&why==0,true);
        if(working)g.fill(x+2,307,x+2+Math.min(w-8,(w-8)*(age-submitted)/LENGTH),311,PALE);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float part){
        hoverX=X(mx);hoverY=Y(my);
        Plan a=plan(index);int tint=0xff000000|a.color();
        g.fill(0,0,width,height,0xab060912);
        var ps=g.pose();
        ps.pushPose();ps.translate(ox,oy,0);ps.scale(scale,scale,1);
        box(g,0,0,W,H,INK,BRASS);box(g,3,3,W-6,H-6,BASE,EDGE);
        g.fillGradient(4,4,W-4,36,0xff26364e,0xff161e2d);
        g.fill(4,35,W-4,36,BRASS);g.fill(L,36,L+1,H-4,EDGE);g.fill(M,36,M+1,H-4,EDGE);
        text(g,"✦",14,16,PALE);
        ps.pushPose();ps.translate(29,13,0);ps.scale(1.31f,1.31f,1);text(g,"Северная кузница",0,0,PALE);ps.popPose();
        int size=HandView.size();
        button(g,"−",L+12,9,21,20,size>1,false);
        button(g,"+",M-33,9,21,20,size<3,false);
        center(g,"Оружие в руке   "+size+"/3",(L+M)/2,16,ICE);
        boolean ready=test(cell(),TABLE);
        text(g,ready?"Кузнечный стол рядом":"Shift + ПКМ по столу пустой рукой",M+12,17,ready?GOOD:MUTE);
        button(g,"×",W-31,9,20,20,true,false);
        shelf(g);stage(g,a,tint,part);details(g,a,tint);
        if(hit(L+9,7,M-L-18,24)){
            String tip=saveFailed?"Размер изменён до выхода из игры":"Масштаб оружия от первого лица";
            box(g,L+3,34,M-L-6,19,INK,EDGE);
            center(g,tip,(L+M)/2,40,saveFailed?BAD:TEXT);
        }
        ps.popPose();
    }
    void select(int i){
        if(msg.kind()!=0||i==index)return;
        index=Math.clamp(i,1,21);yaw=previousYaw=0;drag=held=false;dawn=test(cell(),AWAKE);
        confirm=0;notice=0;
    }
    void start(){
        if(msg.kind()>0||reason(plan(index),cell(),op())!=0)return;
        int k=op();
        if(k==REPLACE&&confirm<=0){confirm=75;return;}
        ForgeWire.Request.send(k,index,msg.ticket());confirm=0;
    }
    @Override public boolean mouseClicked(double mx,double my,int button){
        hoverX=X(mx);hoverY=Y(my);
        if(button!=0)return false;
        if(hit(W-31,9,20,20)){onClose();return true;}
        if(hit(L+12,9,21,20)||hit(M-33,9,21,20)){
            int next=HandView.size()+(hoverX<L+34?-1:1);
            if(next>=1&&next<=3)saveFailed=!HandView.choose(next);
            return true;
        }
        if(msg.kind()>0)return true;
        if(hit(10,289,26,24)&&index>7)select(index-7);
        else if(hit(L-35,289,26,24)&&index<=14)select(index+7);
        else if(hit(9,62,L-17,217))select((index-1)/7*7+1+(hoverY-62)/31);
        else if(hit(M+12,284,W-M-28,29))start();
        else if(hit(L+17,257,M-L-34,20))dawn=!dawn;
        else if(hit(L+1,36,M-L-1,218)){
            if(!held)yaw=19+27*Mth.sin(yaw*.024f);
            drag=held=true;
        }
        return true;
    }
    @Override public boolean mouseReleased(double x,double y,int button){drag=false;return true;}
    @Override public boolean mouseDragged(double x,double y,int b,double dx,double dy){
        if(drag&&b==0)yaw+=dx*1.52f/scale;
        return drag;
    }
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double scroll){
        if(scroll!=0)select(index+(scroll>0?-1:1));return true;
    }
    @Override public boolean keyPressed(int k,int scan,int mods){
        if(k==GLFW.GLFW_KEY_LEFT||k==GLFW.GLFW_KEY_UP){select(index-1);return true;}
        if(k==GLFW.GLFW_KEY_RIGHT||k==GLFW.GLFW_KEY_DOWN){select(index+1);return true;}
        if(k==GLFW.GLFW_KEY_SPACE){dawn=!dawn;return true;}
        if(minecraft.options.keyInventory.matches(k,scan)){onClose();return true;}
        return super.keyPressed(k,scan,mods);
    }
}
