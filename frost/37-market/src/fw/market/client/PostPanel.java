package fw.market.client;

import com.google.gson.*;
import com.mojang.math.Axis;
import java.util.*;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import static fw.market.client.MarketScreen.Part;

/** A box opened on a felt table, and the letters from the same workshop.
 * All artwork is local. Only the server knows what is behind a closed bow. */
final class PostPanel extends ServicePanel {
    private static final ResourceLocation ART=MarketScreen.art("post_box");
    private static final int CREAM=0xffffedc5,BRASS=0xffffce72,RED=0xff952d29,INK=0xff371d19,
        MINT=0xffa3efd9,ROSE=0xffffaa84;
    private final String state,title,sub;
    private final JsonObject data;
    private final Font font=Minecraft.getInstance().font;
    private final Map<String,ItemStack> icons=new HashMap<>();
    private final long began=Util.getMillis();
    private double t;
    PostPanel(String skin,String title,String sub,JsonObject data){
        this.title=title;this.sub=sub;this.data=data;
        state=skin.equals("stationery")?"letter":txt("mode");
    }
    private int num(String k){return data.has(k)?data.get(k).getAsInt():0;}
    private String txt(String k){return data.has(k)?data.get(k).getAsString():"";}
    private boolean flag(String k){return data.has(k)&&data.get(k).getAsBoolean();}
    private void centre(GuiGraphics g,String s,int x,int y,int room,int c){
        if(font.width(s)>room)s=font.plainSubstrByWidth(s,room-7)+"…";
        g.drawString(font,s,x-font.width(s)/2,y,c,false);
    }
    private void print(GuiGraphics g,String s,int x,int y,int width,int c){
        if(font.width(s)>width)s=font.plainSubstrByWidth(s,width-7)+"…";
        g.drawString(font,s,x,y,c,false);
    }
    private void blit(GuiGraphics g,int x,int y,int w,int h,int u,int v,int tw,int th){
        g.blit(ART,x,y,w,h,2f*u,2f*v,tw*2,th*2,800,1464);
    }
    private void box(GuiGraphics g,int k,int x,int y,int w,double spin){
        var pose=g.pose();pose.pushPose();pose.translate(x,y,0);
        pose.mulPose(Axis.ZP.rotationDegrees((float)spin));
        int h=w*58/64;blit(g,-w/2,-h/2,w,h,(k%6)*64,492+(k/6)*58,64,58);pose.popPose();
    }
    private void icon(GuiGraphics g,String key,int x,int y,int size){
        var item=icons.computeIfAbsent(key,id->new ItemStack(BuiltInRegistries.ITEM
            .getOptional(ResourceLocation.parse(id)).orElse(Items.PAPER)));
        var pose=g.pose();pose.pushPose();pose.translate(x-size*.5,y-size*.5,12);pose.scale(size/16f,size/16f,1);
        g.renderItem(item,0,0);pose.popPose();
    }
    private void stamp(GuiGraphics g,int x,int y,int w){
        blit(g,x-w/2,y-w/2,w,w,303,614,60,60);
    }
    private void ribbon(GuiGraphics g,Part p,int k){
        int w=p.w(),x=p.x(),y=p.y(),h=p.h();
        blit(g,x,y,10,h,159,611+k*32,10,28);
        blit(g,x+10,y,w-20,h,169,611+k*32,108,28);
        blit(g,x+w-10,y,10,h,277,611+k*32,10,28);
    }
    void render(GuiGraphics g,int x,int y,boolean close){
        hover="";t=(Util.getMillis()-began)/1000.;
        boolean letter=state.equals("letter");
        blit(g,0,0,400,246,0,letter?246:0,400,246);
        if(!letter){
            centre(g,title,201,23,240,BRASS);
            switch(state){
                case "counter"->counter(g);
                case "board"->ledger(g,x,y);
                default->sealed(g);
            }
        }else letter(g);
        if(close)stamp(g,379,22,22);
        centre(g,"×",379,18,14,letter&&!close?INK:CREAM);
    }
    private void counter(GuiGraphics g){
        boolean open=flag("open");int due=num("due"),available=num("cash");
        box(g,9,92,97,128,-4+1.4*Math.sin(t*2.35));
        centre(g,open?"Твой лоток отложен":due==0?"Первая за мой счёт":"По одной за смену",96,153,140,MINT);
        centre(g,"Девять свёртков",280,49,188,CREAM);
        centre(g,"В двух — хлопушка",280,65,188,BRASS);
        centre(g,"Забирай выигрыш сразу",280,85,188,CREAM);
        centre(g,"или рискни всем лотком.",280,97,188,CREAM);
        if(!txt("note").isEmpty())centre(g,txt("note"),279,155,194,ROSE);
        else if(open)centre(g,"Даже если потерял упаковку",279,155,194,MINT);
        else if(due>0)centre(g,"При себе · "+available+" мон.",279,155,194,available>=due?MINT:ROSE);
        else if(due==0)centre(g,"Сорвёшь ленту сам.",279,155,194,MINT);
        centre(g,"Посылки  /  припасы",282,182,174,BRASS);
    }
    private void sealed(GuiGraphics g){
        boolean trick=state.equals("trick"),old=state.equals("old"),laugh=state.equals("laugh");
        double rise=Math.min(1.,t*4);
        box(g,laugh?11:trick?10:9,200,100+(int)(14*(1-rise)),148,-3*Math.cos(t*2));
        if(laugh){
            for(int i=1;i<=27;i++){
                double v=Math.min(1,t*.74),speed=60+i%6*7;
                int x=200+(int)(Math.cos(i*6.7)*v*147);
                int y=94+(int)((i%5)*7-v*speed*3+v*v*300);
                if(y>34&&y<219)g.fill(x,y,x+2+i%4,y+2,i%3==0?BRASS:i%3==1?MINT:ROSE);
            }
        }
        centre(g,sub,200,165,310,trick||old?ROSE:CREAM);
        if(!old&&!laugh)centre(g,"Вскрывает получатель",200,216,240,MINT);
    }
    private void ledger(GuiGraphics g,int x,int y){
        int found=Integer.bitCount(num("mask")),left=9-found;
        boolean lost=txt("end").equals("lost"),paid=txt("end").equals("collected");
        var prizes=data.getAsJsonArray("items");
        centre(g,lost?"Хлопушка!":paid?"В инвентаре":left==2?"Все семь найдены":"В лотке · "+prizes.size(),301,45,145,lost?ROSE:MINT);
        blit(g,225,57,153,116,0,609,152,121);
        JsonObject focus=prizes.get(prizes.size()-1).getAsJsonObject();
        for(int i=0;i<prizes.size();i++){
            int u=247+i%4*36,v=79+i/4*32;
            var cell=prizes.get(i).getAsJsonObject();
            boolean hot=Math.abs(x-u)<15&&Math.abs(y-v)<14;
            if(hot){focus=cell;hover=WinchPanel.label(cell);}
            if(hot||i==prizes.size()-1&&!lost)g.fill(u-14,v+13,u+12,v+14,RED);
            int pop=(int)(7*Math.sin(Math.min(1,t*2.5)*Math.PI));
            icon(g,cell.get("item").getAsString(),u-1,v-1,hot?21:i==prizes.size()-1?19+pop:18);
            var pose=g.pose();pose.pushPose();pose.translate(0,0,205);
            g.drawString(font,""+cell.get("count").getAsInt(),u+5,v+3,CREAM,true);
            if(lost){g.fill(u-14,v-13,u+14,v+14,0xb7c58255);centre(g,"×",u,v-4,10,RED);}
            pose.popPose();
        }
        String desc=WinchPanel.label(focus)+" × "+focus.get("count").getAsInt();
        var lines=font.split(net.minecraft.network.chat.Component.literal(desc),137);
        for(int i=0;i<Math.min(lines.size(),2);i++){
            var line=lines.get(i);
            g.drawString(font,line,301-font.width(line)/2,lines.size()==1?141:136+i*11,lost?RED:INK,false);
        }
        if(lost)centre(g,"Выигрыш сгорел",301,157,140,RED);
        else if(paid)centre(g,"Всё твоё",301,157,140,0xff215745);
        String msg=txt("note");
        if(msg.isEmpty())msg=lost?"Сгорел только этот лоток":paid?"Получено · "+prizes.size()+" поз.":left==2?"Остались две хлопушки":"Ловушки · 2 из "+left;
        centre(g,msg,301,179,161,txt("note").isEmpty()?lost?ROSE:BRASS:ROSE);
    }
    private void cell(GuiGraphics g,Part p,boolean hot){
        int i=(p.x()-21)/65+3*((p.y()-42)/61);
        boolean last=i==num("last"),trap=i==num("snare"),open=(num("mask")&(1<<i))!=0;
        int x=p.x()+31,y=p.y()+28;
        double snap=last?Math.max(0,1-t*2.85):0;
        if(!open&&!trap){
            boolean done=!txt("end").isEmpty()||Integer.bitCount(num("mask"))==7;
            box(g,i,x,y-(hot?3:0),hot?68:done?48:61,hot?Math.sin(t*9)*3:0);
            if(hot)hover="Сорвать ленту\nХлопушка сожжёт весь лоток";
            return;
        }
        box(g,11,x,y+2,57,0);
        if(trap){
            stamp(g,x,y,33+(int)(snap*18));centre(g,"×",x,y-4,14,CREAM);return;
        }
        if(snap>0){
            int cy=y-(int)(30*(1-snap));
            blit(g,x-26,cy-15,52,32,303,671,56,40);
        }
        var order=data.getAsJsonArray("order");
        for(int n=0;n<order.size();n++)if(order.get(n).getAsInt()==i){
            var cell=data.getAsJsonArray("items").get(n+1).getAsJsonObject();
            icon(g,cell.get("item").getAsString(),x,y-3-(int)(9*Math.sin(snap*Math.PI)),22+(int)(7*snap));
            break;
        }
    }
    void button(GuiGraphics g,Part p,boolean hot,boolean disabled){
        if(state.equals("board")&&p.x()<220){cell(g,p,hot);return;}
        boolean primary=p.kind().equals("primary");
        int k=disabled?2:hot?0:primary?1:2;
        ribbon(g,p,k);
        String text=p.text();
        centre(g,text,p.x()+p.w()/2,p.y()+(p.h()-9)/2,p.w()-16,disabled?0xffbecbbd:k==0?INK:CREAM);
        if(hot&&!p.tip().isBlank())hover=p.tip();
        else if(hot&&font.width(text)>p.w()-16)hover=text;
    }

    private record Letter(String picture,String lead,String one,String two,String three,String reward,int total){}
    private static final Letter[] LETTERS={
        new Letter("chest","Сани перевернул. Трижды.","Вскрой три разных лаки-блока","в снегу. Начни после разговора.","Добычу можешь прикарманить.","1 очко навыков",3),
        new Letter("cooked_salmon","Ложку принеси свою.","У Моржа поймай треску или лосося.","Приготовь улов в печи.","Мне одну рыбу и хлеб.","Золотое яблоко и 4 стейка",3),
        new Letter("campfire","Сначала доски. Потом зад.","Уголь и еловое бревно в очаг.","Сядь на тёплую лавку.","Дай знать, если рассохнется.","1 очко навыков",3),
        new Letter("amethyst_shard","Дальний глаз за камень.","Положи осколок аметиста","на прилавок Ворона.","Труба за первый обмен.","Подзорная труба",1),
        new Letter("glow_ink_sac","Тут блестело. Где остальное?","По штучке. Осколок аметиста,","золотой самородок и светящийся","чернильный мешок. Заберу все.","2 очка навыков",3),
        new Letter("fishing_rod","Не подсекай, он думает.","Опусти поплавок в лунку у пирса.","Вытащи три рыбы. Старый башмак","уже здесь. Его обратно.","Удочка «Северный клёв»",3),
        new Letter("pufferfish","Хвосты считать умеешь?","Поймай три разных вида рыбы.","За повторы ус не отдам.","Лови на любом водоёме.","2 очка навыков",3),
        null,
        new Letter("leather","Посиди. Заодно подумай.","Осмотри рюкзак на станке.","Где разойдётся первым делом,","если набить камнями?","3 кожи и 4 нити",1),
        new Letter("rabbit_hide","Далеко за нитками ходишь?","Выбери вылазку. За 48 блоками","от мастерской сложи добычу","в рюкзак. Покажи, не заберу.","1 очко и доступ к расширению",2)
    };
    private void letter(GuiGraphics g){
        int q=num("q"),stage=num("phase");
        var a=LETTERS[q];
        boolean ready=stage==2,done=stage==3;
        icon(g,"minecraft:"+a.picture,82,91,46);
        centre(g,done?"Исполнено":ready?"Всё на месте":stage==4?"Подождёт":stage==0?"Лично в руки":"В работе",82,119,94,RED);
        int start=77-(a.total-1)*9;
        for(int i=0;i<a.total;i++){
            int x=start+i*18;
            if(i<num("step")||ready||done)stamp(g,x,67,13);
            else {g.fill(x-4,66,x+4,67,0x876f4c2b);g.fill(x,64,x+1,69,0x876f4c2b);}
        }
        print(g,title,163,32,161,RED);
        print(g,a.lead,163,49,201,INK);
        print(g,a.one,163,65,203,INK);print(g,a.two,163,80,203,INK);print(g,a.three,163,95,203,INK);
        String note=stage==4?(q==9?"Сначала надень рюкзак":"Сперва три рыбы у пирса"):sub;
        print(g,done?"Выдано":ready?"К выдаче":"За работу",163,120,190,0xff755539);
        print(g,a.reward,163,133,204,RED);
        if(!note.isBlank())centre(g,note,100,188,181,ROSE);
        if(done&&q!=9){stamp(g,263,163,34);}
    }
}
