package fw.market.client;

import com.google.gson.JsonObject;
import org.joml.Quaternionf;
import fw.market.BoardBearing;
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
    private final int index;
    private final BoardBearing bearing;
    private boolean dragging;
    private long touchedUntil;

    BearingPanel(String title,JsonObject data){
        this.data=data;
        index=Math.max(0,PLACES.indexOf(txt("site")));
        bearing=new BoardBearing(data.get("bearing").getAsDouble());
        this.title=title+" · "+NAMES[bearing.wind()];
        from=data.has("in")?CatalogIcon.stack(txt("in")):ItemStack.EMPTY;
        to=data.has("out")?CatalogIcon.stack(txt("out")):ItemStack.EMPTY;
        SignNeedle.point(bearing);
    }
    private static boolean dial(int x,int y){
        return Math.hypot(x-93,y-113)<77;
    }
    boolean press(int x,int y){
        dragging=dial(x,y);
        return dragging;
    }
    boolean release(){
        boolean was=dragging;dragging=false;return was;
    }
    boolean drag(double pixels,boolean fine){
        if(!dragging)return false;
        turn(pixels*(fine?.02:1.6));
        return true;
    }
    void nudge(int direction,boolean fine){
        turn(direction*(fine?.01:.125));
    }
    // Only the player's hand turns their view. Never snap to the target or
    // change the vertical angle. Entity.turn scales its inputs by 0.15f.
    private void turn(double degrees){
        var game=Minecraft.getInstance();var p=game.player;
        if(p==null||game.getCameraEntity()!=p||p.isSleeping()||!Double.isFinite(degrees))return;
        p.turn(Math.clamp(degrees,-180.,180.)/.15f,0);
        touchedUntil=Util.getMillis()+2000;
    }
    private void sight(GuiGraphics g,float yaw){
        double a=Math.toRadians(BoardBearing.look(yaw));
        double error=bearing.error(yaw),miss=Math.abs(error);
        boolean aligned=miss<=.008;
        var pose=g.pose();pose.pushPose();
        pose.translate(93+Math.sin(a)*71,113-Math.cos(a)*71,0);
        g.fill(-4,-4,4,4,0xff1a1b24);
        g.fill(-3,-3,3,3,aligned?0xffaeffae:0xff60efde);
        g.fill(-1,-1,1,1,PAPER);pose.popPose();
        // On the rim even a single pixel may mean dozens of blocks at a
        // distant workshop. Look at the actual yaw for the final alignment.
        String hint=aligned?"Курс совпал":
            miss<.1?(error<0?"Shift + ←":"Shift + →"):
            miss<2?(error<0?"← Чуть левее":"Чуть правее →"):
            "Тяни вбок  ·  ← →";
        label(g,hint,93,195,119,aligned?0xffaeffae:BRASS);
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
        label(g,title,93,23,128,PAPER);
        label(g,"С",93,56,12,0xffff8067);label(g,"Ю",93,163,12,PAPER);
        label(g,"З",40,109,12,PAPER);label(g,"В",146,109,12,PAPER);
        double half=Math.toRadians(SignNeedle.angle(Util.getMillis()))*.5;
        var pose=g.pose();pose.pushPose();
        // Keep both half-angle components. Reconstructing cos from a rounded
        // float sine collapses nearby southbound headings onto due south.
        pose.translate(93,113,0);
        pose.mulPose(new Quaternionf(0,0,(float)Math.sin(half),(float)Math.cos(half)));
        blit(g,-7,-45,14,90,331,232,16,106);pose.popPose();
        var player=Minecraft.getInstance().player;
        if(player!=null)sight(g,player.getYRot());
        if(dial(mx,my)&&!dragging&&Util.getMillis()>=touchedUntil)
            hover="Красный конец — путь от доски.\nБирюзовая точка — твой взгляд.\nТяни вбок или нажимай ← →.\nС Shift поворот точнее.";
        label(g,txt("sign"),235,35,102,JAM);
        blit(g,181,50,108,54,108*(index%3),230+54*(index/3),108,54);
        label(g,txt("band"),235,109,102,INK);
        if(mx>=181&&mx<289&&my>=102&&my<120)hover="Дальность по прямой от доски.\nОбходы длиннее.";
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
        label(g,"Походы → ориентиры",235,189,125,BRASS);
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
