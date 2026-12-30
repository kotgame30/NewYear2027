package fw.market.client;

import com.google.gson.JsonObject;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import static fw.market.client.MarketScreen.Part;

/** A dry fitting. The silhouette on the right follows the swatch,
 * the one on the left always shows the last confirmed appearance. */
final class FittingPanel extends ServicePanel {
    private static final ResourceLocation ART=MarketScreen.art("workshop/try_on");
    private static final int CREAM=0xffffeed2,GOLD=0xffffce7e,INK=0xff291c28,
        MINT=0xff98e8d2,ALERT=0xffffb48a,STITCH=0xff926953;
    private static final ItemStack[] SAMPLE={ItemStack.EMPTY,new ItemStack(Items.RAW_COPPER),new ItemStack(Items.COD),new ItemStack(Items.BREAD)};
    private final String title,status,mode;
    private final JsonObject data;
    private final Font font=Minecraft.getInstance().font;
    private final long opened=Util.getMillis();
    private double angle=-14,frame;
    private int aim;
    FittingPanel(String title,String message,JsonObject data){
        this.data=data;this.title=title;this.status=message;
        this.mode=data.get("mode").getAsString();
    }
    private int num(String key){return data.has(key)?data.get(key).getAsInt():0;}
    private boolean flag(String key){return data.has(key)&&data.get(key).getAsBoolean();}
    private int swatch(int i){return data.getAsJsonArray("swatches").get(i).getAsInt();}
    private void text(GuiGraphics g,String value,int mid,int top,int width,int col){
        if(font.width(value)>width)value=font.plainSubstrByWidth(value,width-7)+"…";
        g.drawString(font,value,mid-font.width(value)/2,top,col,false);
    }
    private void patch(GuiGraphics g,int x,int y,int w,int h,int u,int v,int tw,int th){
        g.blit(ART,x,y,w,h,2f*u,2f*v,tw*2,th*2,800,1040);
    }
    private static int focus(int x,int y){
        if(x>=84&&x<145&&y>=61&&y<127)return y<=84?3:y<=105?2:1;
        if(x>=233&&x<379&&y>=54&&y<167&&(y-54)%42<29)return 3-(y-54)/42;
        return 0;
    }
    @Override boolean hit(Part p,int x,int y){
        return mode.equals("seam")&&p.x()==233&&focus(x,y)==3-(p.y()-54)/42;
    }
    void render(GuiGraphics g,int x,int y,boolean close){
        boolean dye=mode.equals("dye"),seam=mode.equals("seam");
        hover="";double now=(Util.getMillis()-opened)*.001;
        aim=focus(x,y);
        double turn=-14;
        if(dye&&y>=50&&y<=157&&x>=22&&x<248){
            turn=Math.clamp((x-(x<136?77:193))*2.2,-115,115);
            hover=x<136?"Твоя ткань":"Примерка · без оплаты";
        }else if(!seam)turn+=Math.sin(now*1.14)*6;
        angle+=(turn-angle)*(1-Math.exp(-11*Math.clamp(now-frame,0,.1)));frame=now;
        patch(g,0,0,400,246,0,dye?0:274,400,246);
        text(g,title,192,19,166,GOLD);
        text(g,"×",379,18,14,close?ALERT:CREAM);
        String note=status;
        if(dye){
            text(g,flag("worn")?"На спине":"В руке",77,44,77,CREAM);
            text(g,"Образец",193,44,76,GOLD);
            WorkRenderer.mannequin(g,77,150,92,num("old"),angle,flag("sewn"),flag("actual"),0);
            WorkRenderer.mannequin(g,193,150,92,swatch(num("option")),angle,flag("sewn"),true,0);
            text(g,"Выбор ткани",322,38,108,GOLD);
            text(g,num("cash")+" мон.",353,151,53,CREAM);
            if(note.isBlank())note="Работа · "+num("price")+" мон.     Занято "+num("filled")+" из "+num("slots")+"     Вещи останутся внутри";
        }else if(seam){
            WorkRenderer.mannequin(g,111,156,111,num("old"),-6,false,true,aim);
            text(g,"Где разойдётся шов?",301,37,156,GOLD);
            if(note.isBlank())note="Набьём до отказа. Какая из трёх строчек лопнет первой?";
        }else{
            int choice=num("choice");
            WorkRenderer.mannequin(g,111,156,111,num("old"),angle,true,true,0);
            if(choice==0){
                text(g,"Куда пойдём?",301,37,152,GOLD);
                note="Выбери вылазку. От мастерской отойди на 48 блоков.";
            }else{
                text(g,choice==1?"Вскрой руду":choice==2?"Поймай рыбу":"Открой лаки-блок",295,50,157,GOLD);
                var pose=g.pose();pose.pushPose();pose.translate(280,68,0);pose.scale(2,2,1);
                g.renderItem(SAMPLE[choice],0,0);pose.popPose();
                text(g,choice==1?"Уголь или сырая руда":choice==2?"Любая свежая рыба":"Хлеб или слиток железа",294,111,162,CREAM);
                text(g,"В рюкзак · от 48 блоков",294,127,162,MINT);
                text(g,num("step")==0?"Вылазка впереди":"Теперь клади в карман",294,143,162,CREAM);
                note="Вернись с добычей. Соболь проверит, сколько прибавилось.";
            }
        }
        text(g,note,200,179,339,note.startsWith("Готово")?MINT:status.isBlank()?CREAM:ALERT);
    }
    void button(GuiGraphics g,Part p,boolean hot,boolean disabled){
        int x=p.x(),y=p.y(),w=p.w(),h=p.h();
        boolean patch=x==270;
        int choice=(y-53)/28;
        boolean picked=patch&&choice==num("option");
        int idx=hot?2:!disabled&&(picked||p.kind().equals("primary"))?0:1;
        patch(g,x,y,9,h,idx*132,246,9,28);
        patch(g,x+9,y,w-18,h,idx*132+9,246,111,28);
        patch(g,x+w-9,y,9,h,idx*132+120,246,9,28);
        int color=disabled?0xffbec2c2:idx==2?INK:CREAM;
        if(patch){
            g.fill(x+7,y+6,x+25,y+21,INK);g.fill(x+7,y+5,x+24,y+19,0xff000000|swatch(choice));
            for(int i=9;i<=22;i+=4)g.fill(x+i,y+7,x+i+2,y+8,CREAM);
            if(picked)text(g,"✓",x+w-11,y+8,11,hot?INK:GOLD);
        }
        if(x==233){
            int k=3-(y-54)/42;
            if(mode.equals("seam")){
                var z=g.pose();z.pushPose();z.translate(0,0,203);
                int ty=y+h/2;
                int u=k==3?124:113,v=k==3?76:k==2?102:114;
                int col=hot?GOLD:STITCH;
                for(int i=0;i<100;i+=4){
                    int j=v+(ty-v)*i/100;
                    g.fill(u+i,j,u+i+2,j+1,col);
                }
                g.fill(u-1,v-1,u+2,v+2,hot?CREAM:STITCH);
                z.popPose();
            }else g.renderItem(SAMPLE[k],x+9,y+6);
        }
        int pad=patch?19:mode.equals("route")&&x==233?18:0;
        text(g,p.text(),x+(w+pad)/2,y+(h-9)/2,w-pad-16,color);
        if(hot&&!p.tip().isBlank())hover=p.tip();
    }
}
