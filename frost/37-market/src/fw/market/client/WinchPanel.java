package fw.market.client;

import com.google.gson.*;
import java.util.*;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.*;
import com.mojang.math.Axis;
import static fw.market.client.MarketScreen.Part;

/** Three windows in the same timber frame. The labels are the contents
 * of this exact serial, including the receipt after collection. */
final class WinchPanel extends ServicePanel {
    private static final ResourceLocation ART=MarketScreen.art("lift");
    private static final int IVORY=0xfff9e8c2,GOLD=0xffffcf76,INK=0xff302014,MINT=0xff8ce6cb;
    private static final String[] LANES={"Зелёная","Голубая","Лиловая"};
    private final JsonObject data;
    private final String state,caption,subtitle;
    private final Font font=Minecraft.getInstance().font;
    private final long began=Util.getMillis();
    private final Map<String,ItemStack> icons=new HashMap<>();
    private double seconds;
    WinchPanel(String caption,String subtitle,JsonObject data){
        this.data=data;this.caption=caption;this.subtitle=subtitle;state=str("mode");
    }
    static String label(JsonObject cell){
        var fallback=cell.get("label").getAsString();
        if(!cell.has("lang"))return fallback;
        var key=cell.get("lang").getAsString();
        return net.minecraft.network.chat.Component.translatableWithFallback(key,fallback).getString();
    }
    private int num(String k){return data.has(k)?data.get(k).getAsInt():0;}
    private String str(String k){return data.has(k)?data.get(k).getAsString():"";}
    private boolean yes(String k){return data.has(k)&&data.get(k).getAsBoolean();}
    private int timeLeft(){return Math.max(0,(int)Math.ceil(num("duration")/20.-seconds));}
    private boolean picked(){return state.equals("loaded")&&yes("choose");}
    private void text(GuiGraphics g,String value,int mid,int top,int span,int colour){
        if(font.width(value)>span)value=font.plainSubstrByWidth(value,span-8)+"…";
        g.drawString(font,value,mid-font.width(value)/2,top,colour,false);
    }
    private void plate(GuiGraphics g,int x,int y,int w,int h,int u,int v,int tw,int th){
        g.blit(ART,x,y,w,h,2f*u,2f*v,tw*2,th*2,800,800);
    }
    private void strip(GuiGraphics g,int x,int y,int w,int h,int n,boolean heated){
        int from=246+n*38;
        plate(g,x,y,12,h,0,from,12,36);plate(g,x+12,y,w-24,h,12,from,226,36);
        plate(g,x+w-12,y,12,h,238,from,12,36);
        if(heated){
            g.fillGradient(x+2,y+2,x+w-2,y+h-5,0x53ffbc4c,0x11ffdd98);
            g.fill(x+8,y+1,x+w-8,y+2,0xffffda8b);
        }
    }
    private void sample(GuiGraphics g,String key,int x,int y,int size,boolean foil){
        String id=(foil?"!":"")+key;
        var item=icons.computeIfAbsent(id,k->{
            var b=BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(key)).orElse(Items.BARRIER);
            var stack=new ItemStack(b);
            if(foil)stack.set(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE,true);
            return stack;
        });
        var pose=g.pose();pose.pushPose();pose.translate(x-size*.5,y-size*.5,12);pose.scale(size/16f,size/16f,1);
        g.renderItem(item,0,0);pose.popPose();
    }
    private void wheel(GuiGraphics g,int mid,int y,int size,double spin){
        var pose=g.pose();pose.pushPose();pose.translate(mid,y,1);
        pose.mulPose(Axis.ZP.rotationDegrees((float)spin));plate(g,-size/2,-size/2,size,size,257,246,40,40);pose.popPose();
    }
    void render(GuiGraphics g,int x,int y,boolean close){
        hover="";seconds=(Util.getMillis()-began)*.001;
        plate(g,0,0,400,246,0,0,400,246);
        text(g,"×",379,17,14,close?0xffffffff:IVORY);
        if(state.equals("freight")){freight(g,x,y);return;}
        String title=switch(state){
            case "loaded"->picked()?"Выбери одну корзину":"Вагонетка прибыла";
            case "approach"->"Твой груз поднимается";
            case "queue"->"Путь занят";
            case "receipt","delivered"->"Получено в инвентарь";
            case "survey"->"Три штольни";
            default->caption;
        };
        String desc=switch(state){
            case "survey" -> "Одна связка на всю шахту";
            case "rounds" -> (num("phase")==3?"Обход сдан   ·   +":"За полный обход   ·   ")+Math.max(1,num("points"))+" очк. навыков";
            case "receipt" -> "№ "+num("serial")+(yes("regular")?"   ·   смена свободна":"   ·   новая партия через "+subtitle);
            case "cache","delivered","loaded","approach"->"Партия № "+num("serial");
            case "queue"->"Другая бригада у лебёдки";
            default -> "Смена "+num("shift")+"   ·   осталось "+subtitle;
        };
        text(g,title,200,15,259,IVORY);
        text(g,desc,200,28,259,yes("taken")?MINT:GOLD);
        if(state.equals("survey")){survey(g);return;}
        if(state.equals("rounds")){
            int stage=num("phase"),count=stage==3?3:num("steps");
            for(int i=0;i<3;i++){
                int x0=85+i*115;
                sample(g,i<count?"minecraft:lantern":"minecraft:iron_bars",x0,77,24,i<count);
                text(g,i<count?"Есть отметка":"Засечка  "+(i+1),x0,108,97,INK);
            }
            text(g,switch(stage){
                case 0->"Три забоя. Проверишь, что там за камнем скребётся?";
                case 1->"Пройди по трём путям до стрелочных приборов.";
                case 2->"Все три на месте. Сдавай журнал, сменщик!";
                default->"Записал эхо. Давай послушаем, куда пустить тротил.";
            },200,138,344,IVORY);
            if(stage==1)text(g,"Обойдено  "+count+" / 3    ·    потом вернись к Бобру",200,168,325,GOLD);
            return;
        }
        var rows=data.getAsJsonArray("items");
        if(rows!=null)for(int lane=0;lane<3;lane++){
            int i=rows.size()==1?lane-1:lane;
            int x0=85+lane*115;
            if(i<0||i>=rows.size()){
                text(g,yes("taken")?"—":"·",x0,108,97,INK);continue;
            }
            boolean hot=x>=x0-54&&x<x0+54&&y>=48&&y<(picked()?169:123);
            var row=rows.get(i).getAsJsonObject();
            String id=row.get("item").getAsString(),name=label(row);
            int amount=row.get("count").getAsInt();
            if(hot)hover=name+" × "+amount;
            int lift=hot&&picked()?3:0;
            if(picked()||state.equals("loaded")||state.equals("cache")){
                double rise=Math.min(1,seconds*3.4-lane*.15);
                lift-=(int)Math.round(12*Math.pow(1-Math.max(0,rise),3));
            }
            g.fill(x0-17,96,x0+17,99,0x8c03090a);g.fill(x0-12,94,x0+12,100,0x9403090a);
            sample(g,id,x0-3,76-lift,32,row.get("foil").getAsBoolean());
            if(amount>0)g.drawString(font,"×"+amount,x0+14,84-lift,hot?0xffffffff:GOLD,true);
            String label=switch(id){
                case "minecraft:redstone"->"Редстоун";
                case "minecraft:amethyst_shard"->"Аметист";
                case "minecraft:clay_ball"->"Глина";
                default->name;
            };
            text(g,label,x0,108,97,INK);
        }
        String error=str("err");
        String line=switch(state){
            case "select"->"Гудок слышен издалека. На шум идут и мертвецы.";
            case "queue"->"Свисток чужой бригады. Путь скоро освободится.";
            case "approach"->"Можно отойти. Груз останется у Бобра.";
            case "loaded","cache"->"Оставишь здесь — Бобёр придержит груз.";
            case "delivered"->"В этой штольне больше нечего брать.";
            default->"";
        };
        if(yes("taken")&&!yes("regular")){
            wheel(g,109,155,28,Math.min(seconds,1)*90);
            text(g,state.equals("delivered")?"Тайник опустел":"Партия разгружена",209,150,192,MINT);
        }
        if(!line.isBlank()||!error.isBlank())text(g,error.isBlank()?line:error,200,181,300,error.isBlank()?IVORY:0xffffa477);
    }
    private void freight(GuiGraphics g,int x,int y){
        int loads=num("loads");var rows=data.getAsJsonArray("items");int count=rows.size();boolean depot=yes("depot"),done=loads==(1<<count)-1;
        text(g,done?(count==2?"Заказ выполнен":"Подъёмник заправлен"):caption,200,15,262,IVORY);
        text(g,done?(count==2?"Распродажа у Бобра":"По одному рейсу каждому"):(depot?"Приём у шахты":"Сдать у Бобра")+"   ·   "+Integer.bitCount(loads)+" из "+count,200,28,270,done?MINT:GOLD);
        wheel(g,46,24,24,done?seconds*46:Integer.bitCount(loads)*45);
        wheel(g,354,24,24,done?-seconds*46:-Integer.bitCount(loads)*45);
        for(int i=0;i<count;i++){
            int cx=(count==2?142:85)+115*i;
            boolean supplied=(loads&(1<<i))!=0,hot=Math.abs(x-cx)<52&&y>51&&y<128;
            var cell=rows.get(i).getAsJsonObject();
            String item=cell.get("item").getAsString();
            int have=cell.get("have").getAsInt(),n=cell.get("count").getAsInt(),price=cell.get("pay").getAsInt();
            if(hot)hover=label(cell)+" × "+n+"    +"+price+" мон.";
            int pop=hot&&!supplied?3:0;
            g.fill(cx-15,95,cx+15,99,0x99081b26);
            sample(g,item,cx-3,76-pop,30,false);
            g.drawString(font,"×"+n,cx+12,82-pop,GOLD,true);
            text(g,cell.get("short").getAsString(),cx,108,102,INK);
            if(supplied){
                boolean own=cell.get("ours").getAsBoolean();
                text(g,own?"Твои   +"+price+" мон.":"Доставлено",cx,123,105,MINT);
                if(!done){
                    wheel(g,cx,152,28,45+Math.min(seconds,.6)*70);
                    g.fill(cx-9,151,cx-4,154,MINT);
                    for(int j=0;j<10;j++)g.fill(cx-5+j,154-j,cx-2+j,157-j,MINT);
                }
            }else{
                text(g,"В сумке "+have+" / "+n,cx,123,104,have>=n?MINT:GOLD);
                if(!depot&&have>=n)text(g,"К Бобру   +"+price,cx,149,105,GOLD);
            }
        }
        if(done&&count==2&&(!depot||num("saleLeft")==0))text(g,num("saleLeft")>0?"Банки у Бобра: "+num("saleLeft"):"Распродажа завершена",200,149,290,MINT);
        if(done&&count==3&&(yes("used")||!depot)){
            text(g,yes("used")?"Твой рейс уже запущен":"У Бобра   ·   весь груз без угля",200,149,290,MINT);
        }
        String error=str("err");
        String status=done?(count==2?"Одна банка за монету, пока есть запас.":"Обычная смена остаётся у тебя."):(count==2?"Каждая партия оплачивается отдельно.":"Соберём всё — каждому по рейсу за счёт шахты.");
        text(g,error.isEmpty()?status:error,200,181,345,error.isEmpty()?IVORY:0xffffae80);
    }
    private void survey(GuiGraphics g){
        int mark=num("marked");
        for(int i=0;i<3;i++){
            int x=85+115*i;
            int dye=i==0?0xffb7e553:i==1?0xff67e4fe:0xffcd93ff;
            for(int k=0;k<=i;k++)g.fill(x-2+6*k-3*i,52,x+2+6*k-3*i,56,dye);
            boolean struck=(num("sampled")&(1<<i))!=0,hot=i==mark;
            int depth=hot?(int)(Math.min(1,seconds*2)*4):0;
            sample(g,hot?"minecraft:lantern":struck?"minecraft:rail":"minecraft:iron_pickaxe",x,77-depth,24,hot);
            text(g,LANES[i],x,108,95,INK);
            if(hot&&struck){
                for(int j=0;j<7;j++){
                    int h=(int)(2+7*Math.abs(Math.sin(seconds*14+j*2.4))*Math.max(0,1-seconds));
                    g.fill(x-12+4*j,98-h,x-10+4*j,98,0xfff7bf5e);
                }
            }
        }
        text(g,yes("railBusy")?"Сначала пропусти вагонетку.":str("message"),200,139,337,IVORY);
        if(num("selected")<0&&mark<0)text(g,"После взрыва пройти сможет только подрывник.",200,164,309,GOLD);
        if(num("selected")<0&&mark>=0)text(g,"Остальные ходы останутся закрыты.",200,184,275,GOLD);
    }
    void button(GuiGraphics g,Part p,boolean hot,boolean disabled){
        if(hot&&picked()&&p.y()<200){
            int cell=(p.x()-31)/115;
            var rows=data.getAsJsonArray("items");
            if(cell>=0&&cell<rows.size()){
                var row=rows.get(cell).getAsJsonObject();
                hover=label(row)+" × "+row.get("count").getAsInt();
            }
        }else if(hot&&!p.tip().isBlank())hover=p.tip();
        int x=p.x(),y=p.y(),w=p.w(),h=p.h(),cx=x+w/2;
        int ink=disabled?0xffa4a89e:hot?0xffffffff:IVORY;
        if(y>=200){
            strip(g,x,y,w,h,p.kind().equals("primary")?1:2,hot);text(g,p.text(),cx,y+7,w-14,ink);
        }else if(state.equals("freight")){
            strip(g,x,y,w,h,p.kind().equals("primary")?1:0,hot);
            text(g,p.text(),cx,y+(h-9)/2,w-14,ink);
        }else if(state.equals("select")){
            boolean hand=x<100,empty=str("coal").isBlank();
            strip(g,x,y,w,h,hand?0:1,hot);
            if(hand)wheel(g,x+24,y+16,27,hot?seconds*69:24);
            else sample(g,empty?"minecraft:coal":str("coal"),x+23,y+16,16,false);
            text(g,p.text(),cx+12,y+5,w-44,ink);
            text(g,hand?"1 из 3 · тихо":empty?"Нужен уголь":"Весь груз · уголь ×1",cx+13,y+18,w-46,hand?MINT:GOLD);
        }else if(picked()){
            strip(g,x,140,w,29,hot?1:0,hot);
            text(g,"Забрать",cx,149,w-21,ink);
        }else if(state.equals("survey")&&y<100){
            if(hot)g.fill(x+8,119,x+w-8,121,0xffffdf8e);
        }else{
            int left=timeLeft();
            boolean check=state.equals("approach")||state.equals("queue");
            strip(g,x,y,w,h,(check&&left>0||yes("railBusy"))?0:1,hot);
            String label=check&&left>0?"До прибытия   "+left+" с":p.text();
            if(state.equals("queue")&&left>0)label="Рельсы заняты   "+left+" с";
            text(g,label,cx,y+(h-10)/2,w-38,ink);
        }
    }
}
