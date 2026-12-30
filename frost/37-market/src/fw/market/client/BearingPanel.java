package fw.market.client;

import com.google.gson.JsonObject;
import com.mojang.math.Axis;
import fw.market.CatalogIcon;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import static fw.market.client.MarketScreen.Part;

/** A bench compass and illustrated postal tabs. The needle reads a bearing from
 * the central board, not the mouse, a living actor or a live GPS position. */
final class BearingPanel extends ServicePanel {
    private static final ResourceLocation ART=MarketScreen.art("bearings");
    private static final List<String> PLACES=List.of("grinch","sable","beaver","crow","yeti","walrus");
    private static final String[] NAMES={"Север","Северо-восток","Восток","Юго-восток","Юг","Юго-запад","Запад","Северо-запад"};
    private static final int PAPER=0xffffedc6,BRASS=0xffffc365,INK=0xff432118,JAM=0xff802322;
    private final JsonObject data;
    private final String title;
    private final Font font=Minecraft.getInstance().font;
    private final ItemStack from,to;
    private final int index,tick;

    // A copy of the bearing just read on the square, private to this client.
    // It has no destination coordinates. Walking sideways will not correct it.
    private record Course(String id,String name,int notch,long readAt){}
    private static Course slip;
    static void forget(){slip=null;}
    private static float relative(int notch,float yaw){
        return net.minecraft.util.Mth.wrapDegrees((float)(notch*5.625)-180-yaw);
    }
    static String pocket(GuiGraphics g,Font font,int mx,int my){
        var c=slip;
        if(c==null)return null;
        var game=Minecraft.getInstance();var p=game.player;
        if(p==null||game.level==null||game.level.dimension()!=net.minecraft.world.level.Level.OVERWORLD)return null;
        long age=game.level.getGameTime()-c.readAt;
        if(age<0||age>36000){forget();return null;}
        float angle=relative(c.notch,p.getYRot());
        boolean straight=Math.abs(angle)<=3;
        int light=straight?0xff9afcd4:0xffe9bd72;
        // Eighteen pixels of inlay between the bottom two seams of the purse.
        blit(g,161,165,18,18,26,46,134,134);
        g.fill(168,165,172,167,light);g.fill(169,166,171,168,light);
        var pose=g.pose();pose.pushPose();
        pose.translate(170,174,0);
        pose.mulPose(Axis.ZP.rotationDegrees(angle));
        g.fill(-1,-6,1,6,0xff301e24);g.fill(-1,1,1,5,0xffb5c6cb);
        g.fill(-2,-4,2,-1,0xff92262c);g.fill(-1,-6,1,-1,0xffff6d50);
        g.fill(-1,-1,1,1,0xffffdd95);pose.popPose();
        String text=c.name+" · от доски";
        int room=109;
        float scale=Math.min(1,room/(float)Math.max(1,font.width(text)));
        pose.pushPose();
        pose.translate(Math.round(238-font.width(text)*scale*.5f),170,0);
        pose.scale(scale,scale,1);g.drawString(font,text,0,0,light,false);pose.popPose();
        Postmark.desk(g,c.id,298,166,16);
        if(mx<159||mx>=316||my<164||my>=184)return "";
        String course=NAMES[((c.notch+4)/8)&7];
        return "От площади · "+course+"\nСтрелка хранит исходный курс.";
    }

    BearingPanel(String title,String vendor,JsonObject data){
        this.title=title;this.data=data;
        index=Math.max(0,PLACES.indexOf(txt("site")));tick=num("tick")&63;
        from=data.has("in")?CatalogIcon.stack(txt("in")):ItemStack.EMPTY;
        to=data.has("out")?CatalogIcon.stack(txt("out")):ItemStack.EMPTY;
        SignNeedle.point(tick);
        var level=Minecraft.getInstance().level;
        if(level!=null&&PLACES.contains(txt("site")))slip=new Course(txt("site"),vendor,tick,level.getGameTime());
    }
    private int num(String k){return data.has(k)?data.get(k).getAsInt():0;}
    private String txt(String k){return data.has(k)?data.get(k).getAsString():"";}
    private void label(GuiGraphics g,String s,int x,int y,int room,int c){
        float scale=Math.min(1,room/(float)Math.max(1,font.width(s)));
        var pose=g.pose();pose.pushPose();
        pose.translate(Math.round(x-font.width(s)*scale*.5f),y+Math.round(4*(1-scale)),0);
        pose.scale(scale,scale,1);g.drawString(font,s,0,0,c,false);pose.popPose();
    }
    private static void blit(GuiGraphics g,int x,int y,int w,int h,int u,int v,int tw,int th){
        g.blit(ART,x,y,w,h,2f*u,2f*v,tw*2,th*2,800,680);
    }
    private void slot(GuiGraphics g,int x,int tx,ItemStack stack,int qty,int mx,int my){
        g.renderItem(stack,x-8,174);label(g,"×"+qty,tx,178,23,INK);
        if(Math.abs(x-mx)<15&&Math.abs(my-182)<15)
            hover=stack.getHoverName().getString()+" × "+qty+(num("left")>0?"\nНа обе лавки осталось партий · "+num("left"):"");
    }
    @Override void render(GuiGraphics g,int mx,int my,boolean close){
        hover="";blit(g,0,0,400,225,0,0,400,225);
        SignNeedle.keep();
        label(g,title,93,23,94,PAPER);
        label(g,NAMES[((tick+4)/8)&7],93,195,120,BRASS);
        label(g,"С",93,56,12,0xffff8067);label(g,"Ю",93,163,12,PAPER);
        label(g,"З",40,109,12,PAPER);label(g,"В",146,109,12,PAPER);
        double heading=SignNeedle.angle(Util.getMillis());
        var pose=g.pose();pose.pushPose();
        pose.translate(93,113,0);pose.mulPose(Axis.ZP.rotationDegrees((float)heading));
        blit(g,-7,-45,14,90,331,232,16,106);pose.popPose();
        var player=Minecraft.getInstance().player;
        if(player!=null){
            double a=Math.toRadians(180+player.getYRot());
            int x=(int)Math.round(93+Math.sin(a)*71),y=(int)Math.round(113-Math.cos(a)*71);
            g.fill(x-3,y-3,x+4,y+4,0xff1a1b24);g.fill(x-2,y-2,x+3,y+3,0xff60efde);
            g.fill(x-1,y-1,x+1,y+1,PAPER);
        }
        if(Math.hypot(mx-93,my-113)<77)
            hover="Стрелка над доской укажет путь\nБирюзовая точка — твой взгляд\nКурс останется в кошельке";
        label(g,txt("sign"),235,35,102,JAM);
        blit(g,181,50,108,54,108*(index%3),230+54*(index/3),108,54);
        label(g,txt("band"),235,109,102,INK);
        var lines=font.split(Component.literal(txt("task")),109);
        for(int i=0;i<lines.size();i++){
            var row=lines.get(i);
            g.drawString(font,row,235-font.width(row)/2,126+i*10,INK,false);
        }
        if(!from.isEmpty()&&!to.isEmpty()){
            label(g,num("left")>0?"Ещё партий · "+num("left"):"Обмен",235,159,106,JAM);
            slot(g,194,217,from,num("qty"),mx,my);slot(g,275,253,to,num("get"),mx,my);
        }else{
            blit(g,181,160,108,36,353,282,46,23);
            label(g,"Спроси на месте",235,174,90,PAPER);
        }
        label(g,"Жители",337,18,59,PAPER);
        label(g,"×",379,18,12,close?0xffff724c:PAPER);
    }
    @Override void button(GuiGraphics g,Part p,boolean hot,boolean disabled){
        int x=p.x(),y=p.y(),w=p.w(),h=p.h();
        if(x<160){
            blit(g,x,y,w,h,353,hot?256:230,46,23);
            Postmark.letter(g,x+10,y+4,hot);
            label(g,p.text(),x+w/2+8,y+5,w-38,hot?PAPER:BRASS);
            if(hot)hover=p.tip();
            return;
        }
        boolean selected=p.kind().equals("primary"),back=y>=190;
        int k=disabled?3:selected?2:hot?1:0;
        blit(g,x,y,w,h,353,230+26*k,46,23);
        if(!back){
            Postmark.desk(g,PLACES.get(Math.clamp((y-38)/25,0,5)),x+6,y+2,19);
        }
        label(g,p.text(),back?x+w/2:x+53,y+(h-8)/2,back?w-15:w-31,
            disabled?0xffafa08e:selected?PAPER:hot?0xffb5ffdd:BRASS);
        if(hot)hover=p.tip();
    }
}
