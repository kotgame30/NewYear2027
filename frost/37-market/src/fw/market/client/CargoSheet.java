package fw.market.client;

import com.google.gson.JsonObject;
import fw.market.CatalogIcon;
import fw.market.Foma;
import java.util.*;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import com.mojang.blaze3d.systems.RenderSystem;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import fw.market.client.MarketScreen.Part;

/** One actual offer per interaction. Never sends the client a stack or an authority to settle. */
final class CargoSheet {
    private static final ResourceLocation PAPER=MarketScreen.art("road_book");
    private static final int LIGHT=0xffffedbb,BROWN=0xff4b2c26, INK=0xff342723, RED=0xff8a271e,
        GREEN=0xff16574c, GOLD=0xffffcd68, STEEL=0xffb3bfbe;
    private static final Vector4f[] centres={new Vector4f(),new Vector4f(),new Vector4f(),new Vector4f(),new Vector4f(),new Vector4f()};
    private static long projected;
    private static final Matrix4f frame=new Matrix4f();
    static void mark(Matrix4f local){
        frame.set(RenderSystem.getProjectionMatrix()).mul(RenderSystem.getModelViewMatrix()).mul(local);
        for(int i=0;i<6;i++)frame.transform(centres[i].set((i%3-1)*.55f,i<3?1.06f:1.50f,2.035f,1));
        projected=Util.getMillis();
    }
    private final JsonObject data;
    private final Font font=Minecraft.getInstance().font;
    private final Map<String,ItemStack> icons=new HashMap<>();
    private final long displayed=Util.getMillis();
    static final int width=196,height=244;
    private final String name,category,kind,answer,warning,note;
    private final int money,cost,was,lots,stock,counterBid;
    private final boolean done,agreed,flex,more,seven;
    private final List<net.minecraft.util.FormattedCharSequence> title;
    private int slots;
    String hover="";
    CargoSheet(JsonObject data,List<Part> parts){
        this.data=data;
        name=s("name");category=s("category");kind=s("kind");answer=s("answer");warning=s("warning");note=s("note");
        money=n("balance");cost=n("cost");was=n("was");lots=n("lots");stock=n("stock");done=b("complete");agreed=b("agreed");
        counterBid=data.has("counterBid")?n("counterBid"):0;
        flex=parts.stream().anyMatch(p->p.key().equals("ask"));more=parts.stream().anyMatch(p->p.key().equals("more"));
        seven=parts.stream().filter(p->p.kind().equals("sample")).count()>6;
        var caption=Component.literal(name);
        var split=font.split(caption,137);
        title=split.size()>3?font.split(caption,128):split;
    }
    private String s(String key){return MarketScreen.local(data.get(key).getAsString());}
    private boolean b(String key){return data.get(key).getAsBoolean();}
    private int n(String key){return data.get(key).getAsInt();}
    // A receipt must not inherit Enter on checkout or restore a spent bid.
    boolean same(CargoSheet old){return !done&&old!=null&&!old.done&&s("offer").equals(old.s("offer"))&&lots==old.lots;}
    // Submitted positions come from the same model/view/projection as the shelf.
    // They never grant an action. A hit can only select a genuine shelf slot. The glove compartment is separate.
    private final int[] lx=new int[6],ly=new int[6];
    private int hot=-1,span;
    void layout(){slots=0;hot=-1;}
    void aim(int screenW,int screenH,float left,float top,float scale,int mx,int my){
        hot=-1;
        if(Util.getMillis()-projected>200)return;
        for(int i=0;i<6;i++){
            Vector4f v=centres[i];
            if(v.w<=.1f)return;
            lx[i]=Math.round((screenW*.5f*(1+v.x/v.w)-left)/scale);
            ly[i]=Math.round((screenH*.5f*(1-v.y/v.w)-top)/scale);
        }
        int spacing=Math.min(Math.min(lx[1]-lx[0],lx[2]-lx[1]),ly[0]-ly[3]);
        if(spacing<13)return;
        span=Math.clamp((int)(spacing*.46f),6,36);
        if(mx<width&&mx>=0&&my>=0&&my<height)return;
        for(int i=0;i<6;i++)if(Math.abs(mx-lx[i])<=span&&Math.abs(my-ly[i])<=span){hot=i;break;}
    }
    boolean hit(Part p){return hot>=0&&p.kind().equals("sample")&&p.key().equals("rack"+hot);}
    boolean close(int x,int y){return x>=167&&x<184&&y>=12&&y<28;}
    Part at(Part p){
        if(p.kind().equals("sample"))return seven?p.at(8+26*slots++,33,24,26):p.at(9+30*slots++,32,28,28);
        return switch(p.key()){
            case "bid"->p.at(58,130,48,17);
            case "ask"->p.at(109,130,70,17);
            case "less"->p.at(63,106,18,17);
            case "plus"->p.at(105,106,18,17);
            case "all"->p.at(128,106,51,17);
            case "private"->p.at(44,211,141,21);
            case "more"->p.at(140,12,24,16);
            case "terms"->p.at(more?94:112,12,more?44:51,16);
            case "reserve","checkout"->p.at(16,172,163,20);
            default->p;
        };
    }
    private void draw(GuiGraphics g,String value,int x,int y,int color){
        g.drawString(font,value,x,y,color,false);
    }
    private void centre(GuiGraphics g,String value,int x,int y,int w,int color){
        int len=font.width(value);
        if(len<=w){draw(g,value,x+(w-len)/2,y,color);return;}
        float k=Math.max(.79f,w/(float)len);
        var pose=g.pose();pose.pushPose();pose.translate(x,y+1,0);pose.scale(k,k,1);
        draw(g,k*len>w?shorten(value,(int)(w/k)):value,0,0,color);pose.popPose();
    }
    private String shorten(String text,int w){
        return font.width(text)>w?font.plainSubstrByWidth(text,w-6)+"…":text;
    }
    private void text(GuiGraphics g,String value,int x,int y,int w,int color,int mx,int my){
        String visible=shorten(value,w);draw(g,visible,x,y,color);
        if(mx>=x&&mx<x+w&&my>=y-1&&my<y+10&&!visible.equals(value))hover=value;
    }
    private void item(GuiGraphics g,String id,int x,int y,int size){
        var icon=icons.computeIfAbsent(id,CatalogIcon::stack);
        if(icon.isEmpty()){draw(g,"?",x+5,y+4,INK);return;}
        var p=g.pose();p.pushPose();p.translate(x,y,0);
        p.scale(size/16f,size/16f,1);g.renderItem(icon,0,0);p.popPose();
    }
    private void name(GuiGraphics g,int mx,int my){
        int x=41,y=80,w=137;
        item(g,s("item"),16,y,20);
        // The ruled space is 24 px high. A third line keeps the item visible
        // next to a large batch count without shrinking the bitmap font.
        int lines=title.size();
        int top=lines>2?78:lines==2?81:86;
        for(int i=0;i<Math.min(lines,3);i++)
            g.drawString(font,title.get(i),x,top+i*(lines>2?8:10),INK,false);
        if(lines>3)draw(g,"…",x+w-8,94,INK);
        if(mx>=16&&mx<x+w&&my>=78&&my<102)hover=name+"\n"+s("detail");
    }
    boolean complete(){return done;}
    private void counter(GuiGraphics g,int x,int y){
        draw(g,"Партий",17,111,INK);
        centre(g,Integer.toString(lots),x,y,22,INK);
    }
    private void changes(GuiGraphics g,int x,int y,int w,int mx,int my){
        if(done||stock==0){centre(g,"У тебя "+money+" мон.",x,y,w,GREEN);return;}
        if(!warning.isEmpty()){
            String line=money+" мон. · "+warning;
            if(font.width(line)<=w)centre(g,line,x,y,w,RED);
            else{
                centre(g,"У тебя "+money+" мон.",x,y-5,w,BROWN);
                centre(g,warning,x,y+5,w,RED);
            }
            if(mx>=x&&mx<x+w&&my>=y-6&&my<y+14)hover=warning;
            return;
        }
        if(kind.equals("swap")){
            text(g,"У тебя "+n("owned")+" из "+n("wanted")+" шт.",x,y,w,GREEN,mx,my);return;
        }
        int after=money+(kind.equals("stock")?-cost:cost);
        String label=money+"  →  "+after+" мон.";
        centre(g,label,x,y,w,GREEN);
        if(mx>=x&&mx<x+w&&my>=y-2&&my<y+11)hover="Россыпью "+n("pocket")+" · В кошельках "+(money-n("pocket"))+
            (s("source").isBlank()?"":"\n"+s("source"));
    }
    private void bargain(GuiGraphics g,int x,int y,int w,int mx,int my){
        if(stock==0){
            centre(g,"Пополнение через "+s("next"),x,y+5,w,BROWN);return;
        }
        if(flex){
            draw(g,"Торг "+n("bidLeft"),17,135,BROWN);
            return;
        }
        if(kind.equals("swap")){
            item(g,s("askedItem"),x,y,17);
            int a=20;
            text(g,"За "+s("asks"),x+a,y+5,w-a,INK,mx,my);
        }else if(counterBid>0){
            centre(g,"Ты "+counterBid+"  ·  Фома "+cost+" мон.",x,y+5,w,BROWN);
            if(mx>=x&&mx<x+w&&my>=y&&my<y+17)
                hover=answer+"\nДо торга "+was+" мон. за "+lots+" п.";
        }else if(agreed||cost!=was){
            String old=was+" мон.";
            int l=Math.min(font.width(old),w/2);
            draw(g,old,x,y+5,RED);g.fill(x,y+9,x+l,y+10,RED);
            centre(g,agreed?"Цена принята":"Скидка",x+l+4,y+5,w-l-4,GREEN);
            if(agreed&&mx>=x&&mx<x+w&&my>=y&&my<y+17)hover=answer;
        }else centre(g,n("bidLeft")==0?"Торг окончен":"По бирке",x,y+5,w,BROWN);
    }
    private void notice(GuiGraphics g,int x,int y,int w,int mx,int my){
        boolean refused=!answer.isBlank()&&!agreed&&counterBid==0;
        String line=!note.isBlank()?note:stock==0?(b("personal")?"Твой заказ сохранён":b("reservable")?"Можно заказать отдельно":"Партия разобрана"):
            counterBid>0?"Встречная цена · запас общий":agreed?"Твоя цена · запас общий":
            refused?answer:kind.equals("swap")?"Без доплаты":kind.equals("order")?"Фома покупает у тебя":"Общий запас";
        if(done){
            // Keep both the stamp and its motion clear of checkout above and orders below.
            int drop=(int)(2*Math.max(0,1-(Util.getMillis()-displayed)/165f));
            y+=drop;
            g.fill(x-2,y-2,x+w+2,y+10,0xff235447);
            if(font.width(line)>w)line=line.replace("Готово  ·  ","");
        }
        boolean rejected=refused&&note.isBlank()&&stock>0;
        if(rejected&&font.width(line)>w)line="Отказ · осталось попыток "+n("bidLeft");
        boolean negative=b("error")||rejected;
        centre(g,line,x,y,w,done?LIGHT:negative?RED:BROWN);
        if(mx>=x&&mx<x+w&&my>=y-2&&my<y+10){
            if(!note.isBlank())hover=note;
            else if(stock>0&&!answer.isBlank())hover=answer;
            else if(font.width(line)>w)hover=line;
        }
    }
    private void heading(GuiGraphics g,Foma f,int mx,int my){
        int sec=f==null?0:f.leavesIn();
        if(sec<=0){draw(g,"ФОМА",43,17,GOLD);return;}
        // The last 51 px before the shift tab, even on a two-page manifest.
        int rim=sec<=4?0xffffa06b:GOLD;
        g.fill(42,12,91,28,rim);
        g.fill(41,13,92,27,rim);
        g.fill(42,13,91,27,sec<=4?0xff812d1e:0xff412c21);
        g.fill(45,15,52,16,rim);g.fill(45,24,52,25,rim);
        for(int i=0;i<3;i++){
            g.fill(46+i,16+i,51-i,17+i,rim);
            g.fill(46+i,23-i,51-i,24-i,rim);
        }
        g.fill(48,19+sec%2,49,20+sec%2,LIGHT);
        centre(g,sec+" с",54,16,34,LIGHT);
        if(mx>=41&&mx<92&&my>=12&&my<28)
            hover="До закрытия торговли · "+sec+" с"+(f.roadside()?"\nНа обочине Фома может подождать.":"");
    }
    void render(GuiGraphics g,int mx,int my,Foma f){
        hover="";
        g.blit(PAPER,0,0,width,height,0f,0f,width,height,width,height);
        int x=167,y=12;
        boolean hot=close(mx,my);
        g.fill(x,y,x+17,y+16,hot?0xff963521:0xff452727);
        centre(g,"×",x,y+4,17,LIGHT);
        String cargo=b("empty")?"Груз разобран":category;
        {
            heading(g,f,mx,my);
            text(g,cargo,16,67,97,category.startsWith("Редк")?RED:BROWN,mx,my);
            String units="Запас "+stock+" / "+n("capacity");
            draw(g,units,178-font.width(units),67,stock>0?GREEN:RED);
            name(g,mx,my);
            if(stock>0)counter(g,82,111);
            else centre(g,b("empty")?"В багажнике пусто":"Эту партию разобрали",16,111,163,RED);
            bargain(g,17,130,160,mx,my);
            changes(g,16,156,163,mx,my);
            notice(g,16,195,163,mx,my);
        }
    }
    private void brackets(GuiGraphics g,int x,int y,int w,int h,int gold){
        for(int i=0;i<2;i++)for(int j=0;j<2;j++){
            g.fill(x+i*(w-6),y+j*(h-1),x+i*(w-6)+6,y+j*(h-1)+1,gold);
            g.fill(x+i*(w-1),y+j*(h-6),x+i*(w-1)+1,y+j*(h-6)+6,gold);
        }
    }
    boolean label(GuiGraphics g,Part p,int screenWidth,float left,float top,float scale){
        if(!hit(p))return false;
        int available=Math.round((screenWidth-left)/scale)-width-12;
        if(available<115)return false;
        String[] parts=p.tip().split("\\n",4);
        String product=parts[0],value=parts.length<2?"":parts[1];
        int w=Math.clamp(Math.max(font.width(product),font.width(value))+22,112,Math.min(260,available));
        int x=Math.max(width+6,Math.round((screenWidth*.5f-left)/scale)-w/2),y=8-Math.round(top/scale);
        x=Math.min(x,Math.round((screenWidth-left)/scale)-w-5);
        var pose=g.pose();pose.pushPose();pose.translate(0,0,250);
        g.fill(x+2,y+2,x+w+2,y+30,0x77231b19);
        g.fill(x,y,x+w,y+28,0xff483124);
        g.fill(x+1,y+1,x+w-1,y+27,0xffffe7b9);
        g.fill(x+4,y+11,x+10,y+17,0xffb68751);
        g.fill(x+5,y+12,x+9,y+16,0xff39222b);
        centre(g,product,x+14,y+4,w-17,INK);
        centre(g,value,x+14,y+16,w-17,p.max()==0?RED:GREEN);
        pose.popPose();
        return true;
    }
    void sample(GuiGraphics g,Part p,boolean hover){
        int x=p.x(),y=p.y(),w=p.w(),h=p.h();
        boolean selected=p.color()==1,sold=p.max()==0;
        if(hit(p)){
            int a=lx[hot]-span,b=ly[hot]-span;
            brackets(g,a-1,b-1,span*2+2,span*2+2,0xdf171619);
            brackets(g,a,b,span*2,span*2,0xffffda8d);
        }
        if(hover||selected)g.fill(x+1,y+1,x+w-1,y+h-1,hover?0xff774a29:0xff563626);
        else if(p.key().equals("rack4"))g.fill(x+1,y+1,x+w-1,y+h-1,0xff796755);
        if(hover||selected)brackets(g,x,y,w,h,hover?0xffffe8a7:0xffefb748);
        if(p.key().equals("rack6")){
            g.fill(x+1,y+1,x+w-1,y+h-1,hover?0xff793932:0xff492b2c);
            for(int i=3;i<w-3;i+=4)g.fill(x+i,y+1,x+i+2,y+2,0xffffbd85);
        }
        if(p.key().equals("rack2"))g.fill(x+5,y+1,x+w-5,y+2,GOLD);
        if(p.key().equals("rack4"))g.fill(x+5,y+1,x+w-5,y+2,0xff86d8be);
        if(p.key().equals("rack5"))g.fill(x+5,y+1,x+w-5,y+2,0xffe98a60);
        int size=hover?22:20;
        item(g,p.text(),x+(w-size)/2,y+(h-size)/2-1,size);
        var pose=g.pose();pose.pushPose();pose.translate(0,0,190);
        if(sold){
            g.fill(x+1,y+1,x+w-1,y+h-1,0xaa2b1915);
            centre(g,"Нет",x,y+h/2-4,w,0xffffc9aa);
        }else{
            String count=Integer.toString(p.max());int a=x+w-font.width(count)-3;
            g.fill(a-1,y+h-10,x+w-1,y+h-1,0xe219181b);
            draw(g,count,a,y+h-9,selected?GOLD:LIGHT);
        }
        pose.popPose();
    }
    void button(GuiGraphics g,Part p,boolean hot){
        int x=p.x(),y=p.y(),w=p.w(),h=p.h();
        boolean primary=p.kind().equals("primary"),disabled=p.action()<0;
        boolean head=p.key().equals("terms")||p.key().equals("more"),tag=p.key().equals("private");
        int paper=hot?0xffffdda0:0xffebc991,ink=disabled?0xff766452:INK;
        if(head||tag){
            if(hot)g.fill(x,y,x+w,y+h,0xff75422a);
            int c=tag?(b("ready")?0xffa5eed4:b("personal")?GOLD:LIGHT):LIGHT;
            centre(g,p.text(),x,y+(h-8)/2,w,c);
            return;
        }
        int fill=disabled?0xffd3b88c:primary?hot?0xff20695d:0xff174a43:paper;
        g.fill(x+1,y,x+w-1,y+h,disabled?0xffb89b72:primary?0xff17312c:0xff885431);
        g.fill(x,y+1,x+w,y+h-1,disabled?0xffb89b72:primary?0xff17312c:0xff885431);
        g.fill(x+1,y+1,x+w-1,y+h-1,fill);
        if(!disabled){
            g.fill(x+2,y+1,x+w-2,y+2,primary?0xff6fa787:0xffffe8b3);
            g.fill(x+2,y+h-2,x+w-2,y+h-1,primary?0xff102f2e:0xffcc9560);
        }
        String action=done&&p.key().equals("checkout")?p.text().replace("Купить за","Ещё за"):p.text();
        centre(g,action,x+2,y+(h-8)/2,w-4,primary&&!disabled?LIGHT:ink);
    }
}
