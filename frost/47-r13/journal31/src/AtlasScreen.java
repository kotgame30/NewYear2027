
package northatlas;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.EditBox;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

@EventBusSubscriber(modid=AtlasMod.ID,value=Dist.CLIENT)
public final class AtlasScreen extends Screen {
    private static final int[] VISIBLE={1,3,4};
    private static final String[] TABS={"","НПС","","Квесты","Навыки"};
    private static final int[] RIBBON={0xffa03e35,0xff427e9d,0xff628441,0xffa57630,0xff526991};
    private static final int INK=0xff4a3529, LIGHT=0xffffeac2, FAINT=0xff80664b, DARK=0xff25283b;
    private static final String[][] TAB_SHAPES={
      {"..xxxx.......",".x....xxx....","x..x.....xxxx","x..x..x.x...x","x..x....x.x.x","x..x.x..xxx.x","xx.x..x.x.x.x",".xxx....x...x","...xx.x.x..xx","....xxxxxxxx.","......xxx...."},
      {"....xxxxx....","...xxxxxxx...","...xx.x.xx...","...xxxxxxx...","....xxxxx....",".....xxx.....","....xxxxx....","...xxxxxxx...","..xxxxxxxxx..",".xxxxxxxxxxx.",".xxxxxxxxxxx."},
      {"..xxxxxxxxx..","xxxxxx.xxxxxx","x.xxxxxxx.x.x","x.xxxxxxx.x.x",".xxxxxxxxxxx.","...xxxxxxx...","....xxxxx....",".....xxx.....",".....xxx.....","...xxxxxxx...","..xxxxxxxxx.."},
      {"..xxxxxxxx...","..xxxxxxxxxx.","..xx.....xxx.","..xxxxxxx.xx.","..xx.....xx..","..xxxxxxx.x..","..xx.....xx..","..xxxxxxx.x..","..xx.....xx..",".xxxxxxxxxx..","xxxxxxxxxx..."},
      {".....xxx.....",".....x.x.....",".....xxx.....","......x......","...xxxxxxx...","..xx..x..xx..",".xx...x...xx.","..x..xxx..x..","xxx..x.x..xxx","x.x..xxx..x.x","xxx.......xxx"}
    };
    private final AtlasPackets.View v;
    private final TripPage journeys=new TripPage();
    private final SkillPage skills=new SkillPage();
    private final QuestPage quests=new QuestPage();
    private int tab=1,selected,x,y,w,h,top;
    private static final net.minecraft.client.KeyMapping KEY=new net.minecraft.client.KeyMapping("key.frostwar.journal",295 /* F6 */,"key.categories.inventory");
    @SubscribeEvent public static void registerKey(net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent event){event.register(KEY);}
    @SubscribeEvent public static void tick(net.neoforged.neoforge.client.event.ClientTickEvent.Post event){
        while(KEY.consumeClick()){
            var mc=Minecraft.getInstance();
            if(mc.screen==null&&mc.player!=null&&mc.player.isAlive()&&mc.getConnection()!=null){
                PacketDistributor.sendToServer(new AtlasPackets.Request());
            }
        }
    }
    @SubscribeEvent public static void setup(FMLClientSetupEvent e){
        e.enqueueWork(()->{
            QuestPackets.receiveOpen=p->{
                var mc=Minecraft.getInstance();
                if(mc.player!=null&&p.npc()<Sites.values().length)mc.setScreen(new QuestDialog(p.npc(),p.entity()));
            };
            AtlasPackets.receive=p->{
                var mc=Minecraft.getInstance();
                if(p.open()&&mc.player!=null&&mc.screen==null)mc.setScreen(new AtlasScreen(p));
            };
        });
    }
    AtlasScreen(AtlasPackets.View view){super(Component.literal("Атлас Северных земель"));v=view;}
    @Override protected void init(){
        w=Math.min(440,width-45);h=Math.min(306,height-15);
        x=(width-w-26)/2;y=(height-h)/2;top=y+22;
    }
    @SubscribeEvent public static void onLogout(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut event){
        SkillPackets.resetClient();QuestPackets.resetClient();
    }
    @Override public boolean isPauseScreen(){return false;}
    private int tabY(int i){return y+25+(i==1?0:i-2)*Math.min(29,(h-40)/3);}
    private int tabEnd(int i){return x+w+(i==tab?27:22);}
    private boolean tabHit(double px,double py,int i){return i>0&&i!=2&&hit(px,py,x+w-2,tabY(i),tabEnd(i)+1,tabY(i)+22);}
    private void glyph(GuiGraphics g,String[] rows,int a,int b,int scale,int rgb){
        for(int j=0;j<rows.length;j++)for(int i=0;i<rows[j].length();i++)if(rows[j].charAt(i)=='x')
            g.fill(a+i*scale,b+j*scale,a+(i+1)*scale,b+(j+1)*scale,rgb);
    }
    private void tabs(GuiGraphics g,int px,int py){
        int left=x+w-4;
        for(int i:VISIBLE){
            int yy=tabY(i),edge=tabEnd(i);
            boolean a=i==tab,over=tabHit(px,py,i);
            int cloth=RIBBON[i]&0xffffff;
            g.fill(left-1,yy+2,edge+1,yy+24,0xff232237);
            for(int j=0;j<22;j++){
                int cut=Math.max(0,5-Math.abs(j-10)),r=edge-cut;
                int t=j<3?25:j>=19?-27:(j%3==0?3:0);
                g.fill(left,yy+j,r,yy+j+1,0xff000000|MapArt.tone(cloth,t+(a?13:over?9:0)));
                if(j%4==2)g.fill(left+4,yy+j,left+5,yy+j+1,0x77ffdca1);
                if(a){
                    int rim=j<=2?0xffffd58a:0xffe8b96a;
                    if(j==0||j==21)g.fill(left,yy+j,r,yy+j+1,rim);
                    else g.fill(r-1,yy+j,r,yy+j+1,rim);
                }
            }
            g.fill(left,yy+2,left+2,yy+20,0x44000000);
            int ix=left+(edge-left-13)/2+1;
            glyph(g,TAB_SHAPES[i],ix+1,yy+7,1,0xff50372a);
            glyph(g,TAB_SHAPES[i],ix,yy+6,1,a?0xffffeabe:0xffead7b2);
        }
    }
    private void drawBook(GuiGraphics g){
        int r=x+w,b=y+h;
        g.fill(x+3,y+3,r+4,b+5,0xa010111c);
        g.fill(x,y,r,b,0xff191c2e);
        g.fill(x+2,y+1,r-2,b-2,0xff31354a);
        g.fill(x+4,y+3,r-4,top-1,0xff20243a);
        g.fill(x+5,y+3,r-5,y+4,0xffbb8949);
        g.fill(x+5,top-3,r-5,top-2,0xffd2a767);
        g.fill(x+4,top-1,r-4,b-4,0xff89613e);
        g.fill(x+6,top+1,r-6,b-6,0xffd0ae79);
        g.fill(x+8,top+2,r-8,b-9,0xffeed8ac);
        // Sparse stable paper grain; text and all hitboxes remain unmodified.
        int seed=0x30451;
        int pw=w-20,ph=h-36;
        if(pw>10&&ph>10)for(int i=0;i<Math.min(320,pw*ph/310);i++){
            seed=seed*1664525+1013904223;
            int ax=x+10+Math.floorMod(seed,pw);
            seed=seed*1664525+1013904223;
            int ay=top+5+Math.floorMod(seed,ph);
            g.fill(ax,ay,ax+1+(i%3),ay+1,i%2==0?0x14fff6d8:0x107e4a24);
        }
        g.fill(x+8,top+3,x+9,b-10,0xffd8b785);
        g.fill(r-9,top+3,r-8,b-10,0xffd8b785);
        for(int dx:new int[]{-1,1})for(int dy:new int[]{-1,1}){
            int ox=dx>0?x:r-1,oy=dy>0?y:b-1;
            for(int j=0;j<13;j++)for(int i=0;i<13;i++){
                if((i>=4&&j>=4)||(i==0&&j==0))continue;
                int c=(i==0||j==0||i==12||j==12)?0xff654327:(i==1||j==1)?0xfffbd998:(i==3||j==3)?0xff996138:0xffce9a56;
                int sx=ox+i*dx,sy=oy+j*dy;g.fill(sx,sy,sx+1,sy+1,c);
            }
        }
        int a=x+19,cy=y+11;
        g.fill(a-5,cy,a+6,cy+1,0xffe9bf77);g.fill(a,cy-5,a+1,cy+6,0xffe9bf77);
        for(int d=-3;d<=3;d++){g.fill(a+d,cy+d,a+d+1,cy+d+1,0xffe9bf77);g.fill(a+d,cy-d,a+d+1,cy-d+1,0xffe9bf77);}
        g.fill(x+28,y+6,x+29,y+16,0xff946638);
    }
    private boolean hit(double px,double py,int a,int b,int c,int d){return px>=a&&px<c&&py>=b&&py<d;}
    @Override public void render(GuiGraphics g,int px,int py,float partial){
        super.render(g,px,py,partial);
        g.fill(0,0,width,height,0x530c1020);
        drawBook(g);
        {
        g.drawString(font,font.plainSubstrByWidth("Атлас Северных земель",Math.max(5,w-50-font.width(TABS[tab]))),x+34,y+7,LIGHT,false);
        g.drawString(font,TABS[tab],x+w-16-font.width(TABS[tab]),y+7,0xffffd18a,false);
        }
        tabs(g,px,py);
        if(tab==1)journal(g,px,py);
        else if(tab==3)quests.render(g,font,x+14,top+9,w-28,h-42,px,py);
        else if(tab==4)skills.render(g,font,x+18,top+8,w-36,h-43,px,py);
        for(int i:VISIBLE)if(tabHit(px,py,i))g.renderTooltip(font,Component.literal(i==3?"Квесты и награды":TABS[i]),px,py);
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(KEY.matches(key,scan)){onClose();return true;}
        return super.keyPressed(key,scan,mods);
    }
    private void button(GuiGraphics g,int a,int b,int c,int d,String s,int px,int py){
        g.fill(a,b,a+c,b+d,hit(px,py,a,b,a+c,b+d)?0xffc8ae7e:0xffd8be8d);
        g.drawString(font,s,a+(c-font.width(s))/2,b+3,INK,false);
    }
    private boolean seen(Sites s){return (v.seen()&s.bit())!=0;}
    private static final String[] NPC_AREAS={"Торговый навес у спавна","Лесная баня","Вышка с прилавком ворона","Рыбацкий пирс","Шахта с тремя проходами","Мастерская у спавна"};
    private int dossierSplit(){return x+w*38/100;}
    private int dossierTop(){return top+28;}
    private int dossierRow(){return Math.max(12,Math.min(43,(y+h-14-dossierTop())/Sites.values().length));}
    private void journal(GuiGraphics g,int px,int py){
        var sites=Sites.values();
        int split=dossierSplit(),a=dossierTop(),row=dossierRow(),base=x+14,rr=split-7;
        g.drawString(font,"Встречено: "+Integer.bitCount(v.seen())+" / "+sites.length,base+2,top+9,INK,false);
        g.fill(base+1,top+21,rr,top+22,0xffbb955a);
        g.fill(split-2,top+10,split-1,y+h-14,0xffb18c60);
        for(int i=0;i<sites.length;i++){
            int b=a+i*row,end=b+row-4,n=Math.max(6,Math.min(row-10,32));
            Sites npc=sites[i];boolean active=i==selected,known=seen(npc);
            boolean hover=hit(px,py,base,b,rr,end);
            int outline=active?0xffba8644:hover?0xffac8656:0xff9f7d54;
            int fill=active?(known?0xff31535b:0xff6f6356):hover?0xfff0deb5:0xffe6cfa4;
            QuestPage.frame(g,base,b,rr,end,outline,fill);
            int ix=base+5,iy=b+(end-b-n)/2;
            g.fill(ix-1,iy-1,ix+n+1,iy+n+1,active?0xffd7ad66:0xff967753);
            if(known)QuestArt.portrait(g,i,ix,iy,n,n);
            else silhouette(g,ix,iy,n);
            int tx=ix+n+6,max=Math.max(5,rr-tx-5);
            String name=known?npc.name:"Неизвестный";
            boolean details=end-b>=35&&max>=52;
            float nameScale=Math.min(1f,max/(float)Math.max(1,font.width(name)));
            g.pose().pushPose();
            g.pose().translate(tx,details?b+9:b+(end-b-8*nameScale)/2,0);
            g.pose().scale(nameScale,nameScale,1);
            g.drawString(font,name,0,0,active?LIGHT:known?INK:FAINT,false);
            g.pose().popPose();
            if(details)g.drawString(font,known?"Встречен":"Не встречен",tx,b+22,active?0xffe8c890:FAINT,false);
        }
        Sites npc=sites[selected];boolean known=seen(npc);
        int sx=split+8,sr=x+w-14,sy=top+11,sw=sr-sx;
        int sceneH=Math.max(34,Math.min((sw-6)/2,(y+h-sy)*53/100)),sb=sy+sceneH;
        QuestPage.frame(g,sx,sy,sr,sb,0xffa26e37,DARK);
        if(known)QuestArt.scene(g,selected,sx+3,sy+3,sw-6,sceneH-6);
        else {
            g.fill(sx+3,sy+3,sr-3,sb-3,0xff4b4948);
            int n=Math.min(48,sceneH-12);
            silhouette(g,(sx+sr-n)/2,sy+(sceneH-n)/2,n);
        }
        QuestPage.corners(g,sx,sy,sr,sb);
        String title=known?npc.name:"Неизвестный";
        int pw=Math.min(sw-10,font.width(title)+28),pl=(sx+sr-pw)/2;
        QuestPage.frame(g,pl,sb-13,pl+pw,sb+8,0xffba8644,0xff25283b);
        g.drawCenteredString(font,font.plainSubstrByWidth(title,pw-9),(sx+sr)/2,sb-7,0xffffedc0);
        int bx=sx+10,by=sb+18,br=sr-10;
        String where=known?NPC_AREAS[selected]:"Место встречи неизвестно";
        g.drawString(font,font.plainSubstrByWidth(where,Math.max(1,br-bx-11)),bx+9,by,FAINT,false);
        g.fill(bx+2,by+1,bx+5,by+6,0xffb28649);g.fill(bx+1,by+2,bx+6,by+5,0xffb28649);
        g.fill(bx,by+15,br,by+16,0xffbb955a);
        g.drawString(font,"Биография",bx,by+23,INK,false);
        QuestPage.fit(g,font,known?npc.bio:"Биография откроется после встречи.",bx,by+38,br-bx,Math.max(8,y+h-by-51),known?INK:FAINT);
    }
    private static void silhouette(GuiGraphics g,int x,int y,int n){
        if(n<4)return;
        g.fill(x,y,x+n,y+n,0xff635e5b);
        int head=Math.max(2,n*4/9),left=x+(n-head)/2,top=y+n/6;
        g.fill(left,top,left+head,top+head,0xff9b9490);
        g.fill(x+n/6,y+n*6/9,x+n-n/6,y+n-1,0xff9b9490);
        g.fill(x+n/4,y+n*5/9,x+n-n/4,y+n*8/9,0xff9b9490);
    }
    private void wrap(GuiGraphics g,String s,int a,int b,int width,int c){
        if(width<14)return;
        for(var line:font.split(Component.literal(s),width)){
            g.drawString(font,line,a,b,c,false);b+=11;
            if(b>y+h-14)break;
        }
    }
    private static final String[][] FACE={
      {"..rrrr...","..rrrrw..",".wwwrwww.",".ggggggg.",".gegggeg.",".ggggggg.","..gdddg..","...ggg...","..rrrrr.."},
      {"...ww....","..wwww...","..wwwww..",".wwwwwww.",".wbeebww.",".wwbbbww.",".wwwbwww.","..wwwww..","...www..."},
      {"..kkkk...","..kkkkk..",".kkkkkkk.",".kkkeekk.",".kkkpppk.",".kkkkkpp.","..kkkk...","..rrrr...","..rrrrr.."},
      {"..llll...","..lllll..",".gglllg..",".ggggggg.",".gegggeg.",".ggpppgg.",".wpgggpw.",".w.ggg.w.","..ggggg.."},
      {"..yyyy...","..yyyyy..",".yyyyyyy.",".dgggggd.",".gegggeg.",".ggddggg.",".ggpwpgg.","..gwwgg..","..rrrrr.."}
    };
    private static void portrait(GuiGraphics g,Sites s,int x,int y,int q,boolean color){
        int variant=s.ordinal();if(color){if(s==Sites.SABLE&&q==1)QuestArt.mapSable(g,x,y,q*9,q*9);else QuestArt.portrait(g,variant,x,y,q*9,q*9);return;}if(s==Sites.SABLE){silhouette(g,x,y,q*9);return;} String[] a=FACE[variant];
        for(int j=0;j<a.length;j++)for(int i=0;i<a[j].length();i++){
            char b=a[j].charAt(i);if(b=='.')continue;
            int c=!color?0xff7c7b7f:switch(b){
                case 'g'->switch(variant){case 0->0xff829647;case 3->0xff9a7a69;default->0xff89583b;};
                case 'r'->0xffa33938;case 'e'->variant==2?0xffebbb63:0xff382721;case 'w'->0xffe6ddc9;
                case 'l'->0xff597886;case 'y'->0xffc18c31;case 'k'->0xff343b50;case 'p'->0xff9e8d7f;
                case 'b'->0xff91a9b5;default->0xff543830;
            };
            g.fill(x+i*q,y+j*q,x+(i+1)*q,y+(j+1)*q,c);
        }
    }
    @Override public boolean mouseClicked(double a,double b,int button){
        if(tab==3&&quests.click(a,b,button))return true;
        if(tab==4&&skills.click(a,b,button))return true;
        if(button==0)for(int i:VISIBLE)if(tabHit(a,b,i)){boolean layout=(tab==4)!=(i==4);tab=i;if(layout)init();return true;}
        if(button==0&&tab==1&&a>=x+14&&a<dossierSplit()-7&&b>=dossierTop()){
            int row=dossierRow(),i=(int)((b-dossierTop())/row);
            if(i<Sites.values().length&&b<dossierTop()+(i+1)*row-4){selected=i;return true;}
        }
        return super.mouseClicked(a,b,button);
    }
    @Override public boolean mouseScrolled(double a,double b,double dx,double dy){
        if(tab==3&&quests.scroll(a,b,dy))return true;
        if(tab==4&&skills.scroll(a,b,dy))return true;
        return super.mouseScrolled(a,b,dx,dy);
    }
}
