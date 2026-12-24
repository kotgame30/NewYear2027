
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
    private static final String[] TABS={"Карта","НПС","Достижения","Квесты","Навыки"};
    private static final int[] RIBBON={0xffa03e35,0xff427e9d,0xff628441,0xffa57630,0xff526991};
    private static final int INK=0xff4a3529, LIGHT=0xffffeac2, FAINT=0xff80664b, DARK=0xff25283b;
    private static final String[] MARK_NAMES={"","Лагерь","Тайник","Опасность","Ресурсы","Ориентир"};
    private static final int[] MARK_COLORS={0,0xffd89855,0xff69c6ac,0xffed665c,0xff99cee5,0xffedd482};
    private static final String[][] MARK_SHAPES={
      {},{"....x....","...xxx...","..xx.xx..","..xx.xx..",".xx...xx.","xx.....xx","xxxxxxxxx"},
      {".........",".xxxxxxx.","x...x...x","xxxxxxxxx","x..xxx..x","x...x...x",".xxxxxxx."},
      {"....x....","...x.x...","..x.x.x..","..x.x.x..",".x.....x.",".x..x..x.","xxxxxxxxx"},
      {"....x....","...xxx...","..xx.xx..",".xx...xx.","..xx.xx..","...xxx...","....x...."},
      {".x.......",".xxxxxx..",".x.xxxxx.",".xxxxxx..",".x.......",".x.......",".x......."}
    };
    private static final String[][] TAB_SHAPES={
      {"..xxxx.......",".x....xxx....","x..x.....xxxx","x..x..x.x...x","x..x....x.x.x","x..x.x..xxx.x","xx.x..x.x.x.x",".xxx....x...x","...xx.x.x..xx","....xxxxxxxx.","......xxx...."},
      {"....xxxxx....","...xxxxxxx...","...xx.x.xx...","...xxxxxxx...","....xxxxx....",".....xxx.....","....xxxxx....","...xxxxxxx...","..xxxxxxxxx..",".xxxxxxxxxxx.",".xxxxxxxxxxx."},
      {"..xxxxxxxxx..","xxxxxx.xxxxxx","x.xxxxxxx.x.x","x.xxxxxxx.x.x",".xxxxxxxxxxx.","...xxxxxxx...","....xxxxx....",".....xxx.....",".....xxx.....","...xxxxxxx...","..xxxxxxxxx.."},
      {"..xxxxxxxx...","..xxxxxxxxxx.","..xx.....xxx.","..xxxxxxx.xx.","..xx.....xx..","..xxxxxxx.x..","..xx.....xx..","..xxxxxxx.x..","..xx.....xx..",".xxxxxxxxxx..","xxxxxxxxxx..."},
      {".....xxx.....",".....x.x.....",".....xxx.....","......x......","...xxxxxxx...","..xx..x..xx..",".xx...x...xx.","..x..xxx..x..","xxx..x.x..xxx","x.x..xxx..x.x","xxx.......xxx"}
    };
    private final AtlasPackets.View v;
    private final MapArt art; private final SkillPage skills=new SkillPage();private final QuestPage quests=new QuestPage();
    private List<AtlasPackets.Pin> marks;
    private List<AtlasPackets.Pin> drawnMarks=List.of();
    private boolean editing, already; private int marksOffset;
    private int markX,markZ,markKind=1;
    private EditBox label;
    private int tab, selected;
    private int x,y,w,h, top,mx,my,ms, right;
    private int zoom=0;
    private double ux,uz;
    private boolean dragged;
    private final int[][] pin=new int[Sites.values().length][4];
    private static byte[] chart, cells, assembling;
    private static int nextPart;
    private static void acceptDetail(AtlasPackets.Detail packet){
        int index=packet.index();
        if(index==AtlasPackets.INITIAL||index==AtlasPackets.PATCH){
            if(assembling!=null || index==AtlasPackets.PATCH && chart==null)
                throw new IllegalArgumentException("Missing atlas snapshot");
            chart=AtlasPackets.apply(chart,packet);
            return;
        }
        if(index!=nextPart||packet.pixels().length!=AtlasPackets.PART)
            throw new IllegalArgumentException("Out of order atlas fragment");
        if(index==0)assembling=new byte[AtlasData.DETAIL_LEN];
        System.arraycopy(packet.pixels(),0,assembling,index*AtlasPackets.PART,AtlasPackets.PART);
        if(++nextPart==4){chart=assembling;assembling=null;nextPart=0;}
    }
    @SubscribeEvent public static void setup(FMLClientSetupEvent e){
        e.enqueueWork(()->{
            QuestPackets.receiveOpen=p->{
                var mc=Minecraft.getInstance();
                if(mc.player!=null&&p.npc()<Sites.values().length)mc.setScreen(new QuestDialog(p.npc(),p.entity()));
            };
            AtlasPackets.receiveDetail=AtlasScreen::acceptDetail;
            AtlasPackets.receive=p->{
                var mc=Minecraft.getInstance();
                if(mc.player==null)return;
                if(!p.open()){
                    if(mc.screen instanceof AtlasScreen atlas)atlas.marks=p.marks();
                    return;
                }
                if(p.cells().length==AtlasData.SIZE*AtlasData.SIZE)cells=p.cells();
                else if(p.cells().length!=0)throw new IllegalArgumentException("Incomplete atlas grid");
                if(chart==null||cells==null||assembling!=null)throw new IllegalArgumentException("Incomplete atlas");
                mc.setScreen(new AtlasScreen(new AtlasPackets.View(cells,chart,p.seen(),p.x(),p.z(),p.here(),true,p.marks())));
            };
        });
    }
    AtlasScreen(AtlasPackets.View view){ super(Component.literal("Атлас Северных земель"));v=view;art=new MapArt(view);marks=view.marks();
        if(v.here()){
            zoom=3;ux=(v.x()-AtlasData.WEST)/20.-span()/2;
            uz=(v.z()-AtlasData.NORTH)/20.-span()/2;bound();
        }
    }
    @Override protected void init(){
        w=Math.min(440,width-45);h=Math.min(306,height-15);
        x=(width-w-26)/2;y=(height-h)/2;top=y+22;
        mx=x+13;my=top+20;
        ms=Math.min(w*62/100,h-59);right=mx+ms+14;
        if(editing)makeLabel(label==null?"":label.getValue());
    }
    @SubscribeEvent public static void onLogout(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut event){
        chart=cells=assembling=null;nextPart=0;
        SkillPackets.resetClient();QuestPackets.resetClient();
        MapArt.resetSession();
    }
    @Override public boolean isPauseScreen(){return false;}
    private int tabY(int i){return y+25+i*Math.min(29,(h-40)/5);}
    private int tabEnd(int i){return x+w+(i==tab?27:22);}
    private boolean tabHit(double px,double py,int i){return hit(px,py,x+w-2,tabY(i),tabEnd(i)+1,tabY(i)+22);}
    private void glyph(GuiGraphics g,String[] rows,int a,int b,int scale,int rgb){
        for(int j=0;j<rows.length;j++)for(int i=0;i<rows[j].length();i++)if(rows[j].charAt(i)=='x')
            g.fill(a+i*scale,b+j*scale,a+(i+1)*scale,b+(j+1)*scale,rgb);
    }
    private void tabs(GuiGraphics g,int px,int py){
        int left=x+w-4;
        for(int i=0;i<5;i++){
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
        g.drawString(font,font.plainSubstrByWidth("Атлас Северных земель",Math.max(5,w-50-font.width(TABS[tab]))),x+34,y+7,LIGHT,false);
        g.drawString(font,TABS[tab],x+w-16-font.width(TABS[tab]),y+7,0xffffd18a,false);
        tabs(g,px,py);
        if(tab==0)chart(g,px,py);
        else if(tab==1)journal(g,px,py);
        else if(tab==3)quests.render(g,font,x+14,top+9,w-28,h-42,px,py);
        else if(tab==4)skills.render(g,font,x+18,top+8,w-36,h-43,px,py);
        else {
            g.fill(x+24,top+18,x+w-24,top+19,0xffb78d57);
            int a=x+w/2, b=top+30;
            g.fill(a-15,b,a+15,b+24,0xff93643c);
            g.fill(a-14,b+1,a+14,b+23,DARK);
            glyph(g,TAB_SHAPES[2],a-6,b+6,1,0xffffd486);
            g.drawCenteredString(font,"Достижения",a,b+33,INK);
            g.drawCenteredString(font,"Пока здесь пусто.",a,b+49,FAINT);
        }
        for(int i=0;i<5;i++)if(tabHit(px,py,i))g.renderTooltip(font,Component.literal(i==3?"Квесты и награды":TABS[i]),px,py);
    }
    private double span(){return switch(zoom){case 0->AtlasData.SIZE;case 1->85;case 2->47;case 3->26;case 4->14;default->8;};}
    private void bound(){ux=Math.clamp(ux,0,AtlasData.SIZE-span());uz=Math.clamp(uz,0,AtlasData.SIZE-span());}
    private int pointX(double wx){return mx+(int)Math.round((((wx-AtlasData.WEST)/20)-ux)*ms/span());}
    private int pointZ(double wz){return my+(int)Math.round((((wz-AtlasData.NORTH)/20)-uz)*ms/span());}
    private boolean chartHit(double a,double b){return hit(a,b,mx,my,mx+ms,my+ms);}
    // Separate from the NPC discovery bits and personal, editable pins.
    private final int[][] entrances={{3856,124,-64},{1662,68,-1597},{2168,141,-2783}};
    private final String[] bosses={"Рысь","Сорока","Стекольщик"};
    private final String[] places={"Синий дозор · Вход","Театр под снегом · Касса","Оранжерея последнего света · Вход"};
    private final int[][] badges={{-99,-99},{-99,-99},{-99,-99}};
    private int dungeonWidth(){return (x+w-12-right-3)/2;}
    private int dungeonAt(double a,double b){
        for(int i=0;i<entrances.length;i++){
            int left=i==2?right:right+i*(dungeonWidth()+3); int top=my+ms-(i==2?70:53);
            if(ms>=(i==2?130:112)&&hit(a,b,left,top,i==2?x+w-12:left+dungeonWidth(),top+14))return i;
            int[] p=badges[i];
            if(chartHit(a,b)&&hit(a,b,p[0]-6,p[1]-6,p[0]+7,p[1]+7))return i;
        }
        return -1;
    }
    private void dungeonIcon(GuiGraphics g,int i,int a,int b,boolean hot){
        int edge=hot?0xffffedaa:0xffc09659;
        int ink=i==0?0xff91ecff:i==1?0xffffb3ac:0xff9affd4;
        g.fill(a-5,b-6,a+6,b+6,edge);
        g.fill(a-6,b-5,a+7,b+5,edge);
        g.fill(a-5,b-5,a+6,b+5,i==0?0xff153349:i==1?0xff522438:0xff143d3d);
        String[] glyph=i==0?new String[]{"#.....#","##...##","#######","#.###.#",".......",".##.##.","...#..."}:
          i==2?new String[]{"...#...","..###..",".##..#.","#.#...#",".#..##.","..###..","...#..."}:new String[]{"...###.","..#####",".##.#.#",".####..","###....","##.....","#......"};
        for(int j=0;j<7;j++)for(int k=0;k<7;k++)if(glyph[j].charAt(k)=='#')
            g.fill(a-3+k,b-3+j,a-2+k,b-2+j,ink);
    }
    private void dungeonPins(GuiGraphics g,int px,int py){
        for(int i=0;i<entrances.length;i++){
            int[] p=badges[i],site=entrances[i];
            int a=pointX(site[0]+.5),b=pointZ(site[2]+.5);
            p[0]=p[1]=-99;
            if(!chartHit(a,b))continue;
            int u=Math.clamp(a,mx+7,mx+ms-8),r=Math.clamp(b,my+7,my+ms-8);
            search:for(int step=0;step<40;step++){
                int k=(step+3)/4*15;
                int tx=u+(step%4==1?-k:step%4==2?k:0),tz=r+(step%4==3?-k:step%4==0?k:0);
                if(!chartHit(tx-7,tz-7)||!chartHit(tx+7,tz+7))continue;
                for(int[] q:pin)if(chartHit(q[2],q[3])&&Math.abs(q[0]-tx)<13&&Math.abs(q[1]-tz)<13)continue search;
                for(var m:drawnMarks)if(Math.abs(pointX(m.x()+.5)-tx)<12&&Math.abs(pointZ(m.z()+.5)-tz)<12)continue search;
                var pl=Minecraft.getInstance().player;
                if(v.here()&&pl!=null&&Math.abs(pointX(pl.getX())-tx)<14&&Math.abs(pointZ(pl.getZ())-tz)<14)continue;
                u=tx;r=tz;break;
            }
            p[0]=u;p[1]=r;
            int len=Math.max(Math.abs(u-a),Math.abs(r-b));
            for(int j=0;j<len;j++){
                int xx=a+(u-a)*j/len,zz=b+(r-b)*j/len;
                g.fill(xx,zz,xx+1,zz+1,0xffffd795);
            }
            dungeonIcon(g,i,u,r,dungeonAt(px,py)==i);
        }
    }
    private void chart(GuiGraphics g,int px,int py){
        g.drawString(font,"Северные земли",mx,top+7,INK,false);
        if(!editing){
            String hint="ПКМ по карте • поставить метку";
            int left=mx+font.width("Северные земли")+12,end=x+w-14;
            if(end-left<45)left=mx;
            int hintW=Math.max(1,end-left),full=font.width(hint);
            float scale=Math.min(1f,(float)hintW/full);
            g.pose().pushPose();
            g.pose().translate(end-full*scale,top+7+(9-9*scale)/2,0);
            g.pose().scale(scale,scale,1);
            g.drawString(font,hint,0,0,FAINT,false);
            g.pose().popPose();
        }
        QuestPage.frame(g,mx-4,my-4,mx+ms+4,my+ms+4,0xffa8783f,0xff2b2931);
        g.enableScissor(mx,my,mx+ms,my+ms);
        art.render(g,mx,my,ms,ux,uz,span());

        for(var s:Sites.values()){
            int i=s.ordinal();int a=pointX(s.x+.5),b=pointZ(s.z+.5);pin[i][0]=a;pin[i][1]=b;pin[i][2]=a;pin[i][3]=b;
            if(!chartHit(a,b))continue;
            for(int j=0;j<i;j++){
                if(!chartHit(pin[j][2],pin[j][3]))continue;
                if(Math.abs(pin[j][0]-pin[i][0])<12&&Math.abs(pin[j][1]-pin[i][1])<12){
                    pin[i][1]=pin[j][1]+12;j=-1;
                }
            }
            int q=pin[i][1]; if(q!=b)g.fill(a,b,a+1,q,0xffd5b879);
            if(seen(s)){g.fill(a-5,q-5,a+6,q+6,0xff47362e); portrait(g,s,a-4,q-4,1,true);}
            else {
                g.fill(a-4,q-5,a+5,q+6,0xd0312935);
                g.drawCenteredString(font,"?",a,q-4,0xffff5a50);
            }
        }
        drawnMarks=new ArrayList<>();
        for(var mark:marks){
            int a=pointX(mark.x()+.5),b=pointZ(mark.z()+.5);
            if(!chartHit(a,b))continue;
            drawnMarks.add(mark);
            marker(g,mark.kind(),a,b,hoverMark(mark,px,py));
        }
        if(editing){
            int a=pointX(markX+.5),b=pointZ(markZ+.5);
            if(chartHit(a,b))marker(g,markKind,a,b,true);
        }
        dungeonPins(g,px,py);
        if(ms>=90)compass(g,mx+ms-21,my+23);
        if(v.here()){
            var player=Minecraft.getInstance().player;
            double angle=player==null?Math.PI:Math.toRadians(player.getYRot());
            int a=pointX(player==null?v.x():player.getX()),b=pointZ(player==null?v.z():player.getZ());
            if(chartHit(a,b))playerArrow(g,a,b,-Math.sin(angle),Math.cos(angle));
        }
        g.disableScissor();
        QuestPage.corners(g,mx-4,my-4,mx+ms+4,my+ms+4);
        if(editing){editPanel(g,px,py);return;}
        mapSidebar(g,px,py);
        int dungeon=dungeonAt(px,py);
        if(dungeon>=0){
            int[] q=entrances[dungeon];
            List<Component> info=new ArrayList<>();
            info.add(Component.literal("§6"+bosses[dungeon]+" §7· §f"+places[dungeon]));
            info.add(Component.literal("§bX "+q[0]+"   Y "+q[1]+"   Z "+q[2]));
            info.add(Component.literal("§eЛКМ §7· Приблизить вход"));
            g.renderComponentTooltip(font,info,px,py);
            return;
        }
        var marked=findMark(px,py);if(marked!=null){
            g.renderTooltip(font,Component.literal(marked.label().isBlank()?MARK_NAMES[marked.kind()]:marked.label()),px,py);return;
        }
        for(int i=pin.length-1;i>=0;i--){
            var s=Sites.values()[i];int[] a=pin[i];
            if(chartHit(a[2],a[3])&&chartHit(px,py)&&hit(px,py,a[0]-5,a[1]-5,a[0]+6,a[1]+6)){
                g.renderTooltip(font,Component.literal(seen(s)?s.name:"Неизвестная точка"),px,py);break;
            }
        }
    }
    private void mapButton(GuiGraphics g,int a,int b,int c,String label,int px,int py,boolean enabled){
        boolean hot=enabled&&hit(px,py,a,b,a+c,b+14);
        QuestPage.frame(g,a,b,a+c,b+14,0xffa27542,enabled?(hot?0xff416671:0xff2e4657):0xff655c51);
        String s=font.plainSubstrByWidth(label,Math.max(1,c-8));
        g.drawString(font,s,a+(c-font.width(s))/2,b+3,enabled?0xffffebc2:0xffc7b89d,false);
    }
    private void mapPanel(GuiGraphics g,int a,int b,int r,int end,String title){
        QuestPage.frame(g,a,b,r,end,0xffa5753d,0xffeddbb6);
        QuestPage.frame(g,a+1,b+1,r-1,b+17,0xffb98a4f,DARK);
        g.drawString(font,font.plainSubstrByWidth(title,Math.max(1,r-a-14)),a+7,b+5,0xffffe8b3,false);
    }
    private int legendHeight(){return ms>=184?81:ms>=163?69:59;}
    private int marksTop(){return my+legendHeight()+5;}
    private int marksBottom(){return my+ms-(ms>=130?72:54);}
    private int marksRows(){return Math.max(0,(marksBottom()-marksTop()-22)/14);}
    private void mapSidebar(GuiGraphics g,int px,int py){
        int end=x+w-12,remaining=end-right, b=my+ms;
        if(remaining<20||ms<112)return;
        mapPanel(g,right,my,end,my+legendHeight(),"Легенда");
        int a=right+10,t=my+25;
        g.drawString(font,"?",a+2,t,0xffa03b34,false);
        g.drawString(font,font.plainSubstrByWidth("Точка интереса",remaining-28),a+14,t,INK,false);
        portrait(g,Sites.GRINCH,a,t+12,1,true);
        g.drawString(font,font.plainSubstrByWidth("Знакомый НПС",remaining-28),a+14,t+13,INK,false);
        playerArrow(g,a+4,t+29,0,-1);
        g.drawString(font,font.plainSubstrByWidth("Ты на карте",remaining-28),a+14,t+26,INK,false);
        if(legendHeight()>=81){
            marker(g,1,a+4,t+43,false);
            g.drawString(font,font.plainSubstrByWidth("Твоя метка",remaining-28),a+14,t+39,INK,false);
        }
        if(marksBottom()-marksTop()>=22){
            mapPanel(g,right,marksTop(),end,marksBottom(),"Мои метки");
            int rows=marksRows(),start=marksTop()+21;
            marksOffset=Math.clamp(marksOffset,0,Math.max(0,marks.size()-rows));
            if(marks.isEmpty()&&rows>0)g.drawString(font,"Пока нет меток",a,start+3,FAINT,false);
            for(int i=0;i<rows&&i+marksOffset<marks.size();i++){
                var m=marks.get(i+marksOffset);int yy=start+i*14;
                if(i%2==1)g.fill(right+4,yy,end-5,yy+13,0x24ad7a44);
                marker(g,m.kind(),a+2,yy+6,false);
                String label=m.label().isBlank()?MARK_NAMES[m.kind()]:m.label();
                g.drawString(font,font.plainSubstrByWidth(label,remaining-27),a+12,yy+3,INK,false);
            }
            if(rows>0&&marks.size()>rows){
                int travel=rows*14,thumb=Math.max(6,travel*rows/marks.size());
                int yy=start+(travel-thumb)*marksOffset/(marks.size()-rows);
                g.fill(end-5,start,end-4,start+travel,0xffc7aa7e);
                g.fill(end-6,yy,end-4,yy+thumb,0xff89603b);
            }
        }

        for(int i=0;i<entrances.length;i++){
            if(i==2){
                if(ms>=130){
                    mapButton(g,right,b-70,remaining,bosses[i],px,py,true);
                    if(remaining>=font.width(bosses[i])+30)dungeonIcon(g,i,right+9,b-63,dungeonAt(px,py)==i);
                }
                continue;
            }
            int l=right+i*(dungeonWidth()+3);
            mapButton(g,l,b-53,dungeonWidth(),bosses[i],px,py,true);
            if(dungeonWidth()>=font.width(bosses[i])+30)dungeonIcon(g,i,l+8,b-46,dungeonAt(px,py)==i);
        }
        mapButton(g,right,b-36,remaining,"К себе",px,py,v.here());
        mapButton(g,right,b-18,remaining,"Вся карта",px,py,true);
    }
    private void compass(GuiGraphics g,int a,int b){
        for(int yy=-15;yy<=15;yy++)for(int xx=-15;xx<=15;xx++){
            int d=xx*xx+yy*yy;
            if(d<=232&&d>=100)g.fill(a+xx,b+yy,a+xx+1,b+yy+1,
                d>202?0xff392a23:d>162?0xffb68347:d>129?0xffe6ba71:0xe32b2e3a);
            else if(d<100)g.fill(a+xx,b+yy,a+xx+1,b+yy+1,0xda282531);
        }
        for(int i=-10;i<=10;i++){
            int size=(10-Math.abs(i))/4;int v=i<0?0xffffe5a5:0xff9a754c;
            g.fill(a-size,b+i,a+size+1,b+i+1,v);
            if(i%2==0)g.fill(a+i,b-size,a+i+1,b+size+1,0xffbf9457);
        }
        g.fill(a-1,b-1,a+2,b+2,0xffffe6ad);
        g.drawString(font,"Ю",a-font.width("Ю")/2,b+14,0xffffe7bc,false);
        g.drawString(font,"З",a-19,b-4,0xffffe7bc,false);
        g.drawString(font,"В",a+14,b-4,0xffffe7bc,false);
        g.drawString(font,"С",a-font.width("С")/2,b-18,0xffffe7b6,false);
    }
    private void playerArrow(GuiGraphics g,int a,int b,double dx,double dy){
        for(int yy=-8;yy<=8;yy++)for(int xx=-8;xx<=8;xx++){
            double f=xx*dx+yy*dy,s=xx*(-dy)+yy*dx;
            double extent=Math.abs(s);
            boolean outline=f>=-4.8&&f<=7&&extent<=(7-f)*0.46&&f>=-5.0+extent*.45;
            if(!outline)continue;
            boolean fill=f>=-3.1&&f<=5.2&&extent<=(5.5-f)*.44&&f>=-3.8+extent*.55;
            g.fill(a+xx,b+yy,a+xx+1,b+yy+1,fill?(s<0?0xff86efff:0xff39c7f7):0xff173d5e);
        }
    }
    private void marker(GuiGraphics g,int kind,int a,int b,boolean selected){
        int fill=selected?0xff654b3f:0xff342c36;
        g.fill(a-5,b-5,a+6,b+5,fill);
        g.fill(a-2,b+5,a+3,b+6,fill);g.fill(a-1,b+6,a+2,b+7,fill);
        glyph(g,MARK_SHAPES[kind],a-4,b-4,1,MARK_COLORS[kind]);
    }
    private boolean hoverMark(AtlasPackets.Pin p,double x,double y){
        int a=pointX(p.x()+.5),b=pointZ(p.z()+.5);
        return hit(x,y,a-5,b-5,a+6,b+7);
    }
    private AtlasPackets.Pin findMark(double a,double b){
        if(!chartHit(a,b))return null;
        for(int i=drawnMarks.size()-1;i>=0;i--){
            var p=drawnMarks.get(i);if(hoverMark(p,a,b))return p;
        }
        return null;
    }
    private void editAt(double a,double b,AtlasPackets.Pin existing){
        editing=true;already=existing!=null;
        markX=already?existing.x():AtlasData.WEST+(int)Math.floor((ux+(a-mx)/ms*span())*20);
        markZ=already?existing.z():AtlasData.NORTH+(int)Math.floor((uz+(b-my)/ms*span())*20);
        markKind=already?existing.kind():1;
        makeLabel(already?existing.label():"");
    }
    private int editorWidth(){return Math.min(256,w-24);}
    private int editorHeight(){return Math.min(166,h-35);}
    private int editorX(){return x+(w-editorWidth())/2;}
    private int editorY(){return top+(h-23-editorHeight())/2;}
    private int kindWidth(){return (editorWidth()-24)/5;}
    private int actionWidth(){return (editorWidth()-24-(already?10:5))/(already?3:2);}
    private int actionY(){return editorY()+editorHeight()-30;}
    private void makeLabel(String text){
        label=new EditBox(font,editorX()+16,editorY()+editorHeight()-59,editorWidth()-32,14,Component.literal("Подпись метки"));
        label.setBordered(false);
        label.setTextColor(0xfff8e6c6);
        label.setTextColorUneditable(0xffd9c6a9);
        label.setMaxLength(24);label.setValue(text);label.setHint(Component.literal("Необязательно"));label.setFocused(true);
    }
    private void editPanel(GuiGraphics g,int px,int py){
        int a=editorX(),b=editorY(),ww=editorWidth(),hh=editorHeight(),r=a+ww,d=b+hh;
        g.fill(x+8,top+2,x+w-8,y+h-9,0x55211c25);
        QuestPage.frame(g,a,b,r,d,0xffb67d42,0xffefdbb3);
        QuestPage.frame(g,a+2,b+2,r-2,b+23,0xffbe9253,DARK);
        QuestPage.corners(g,a,b,r,d);
        g.drawString(font,already?"Изменить метку":"Новая метка",a+12,b+8,LIGHT,false);
        String coordinates="X "+markX+" / Z "+markZ;
        if(font.width(coordinates)+118<ww)g.drawString(font,coordinates,r-12-font.width(coordinates),b+8,0xffdfbf8a,false);
        int selectY=b+29,cell=kindWidth();
        for(int k=1;k<=5;k++){
            int left=a+12+(k-1)*cell,rr=left+cell-3;
            boolean selected=markKind==k,hover=hit(px,py,left,selectY,rr,selectY+33);
            QuestPage.frame(g,left,selectY,rr,selectY+33,selected?0xffc48d46:0xff9f7647,selected?0xff35505a:hover?0xffeed9ac:0xffd8be8c);
            marker(g,k,(left+rr)/2,selectY+11,selected);
            String name=font.plainSubstrByWidth(MARK_NAMES[k],Math.max(1,rr-left-4));
            g.drawString(font,name,(left+rr-font.width(name))/2,selectY+22,selected?LIGHT:INK,false);
            if(hover&&!name.equals(MARK_NAMES[k]))g.renderTooltip(font,Component.literal(MARK_NAMES[k]),px,py);
        }
        int fy=b+hh-64;
        if(fy>=selectY+43)g.drawString(font,"Подпись метки",a+13,fy-12,INK,false);
        QuestPage.frame(g,a+12,fy+2,r-12,fy+21,0xffbd9255,0xff292e43);
        label.render(g,px,py,0);
        int yy=actionY(),width=actionWidth();
        editButton(g,a+12,yy,width,"Сохранить",0xff31565e,px,py);
        editButton(g,a+17+width,yy,width,"Отмена",0xff625648,px,py);
        if(already)editButton(g,a+22+2*width,yy,width,"Удалить",0xff7c463d,px,py);
    }
    private void editButton(GuiGraphics g,int x,int y,int w,String label,int base,int px,int py){
        boolean hover=hit(px,py,x,y,x+w,y+18);
        int fill=hover?0xff000000|MapArt.tone(base&0xffffff,22):base;
        QuestPage.frame(g,x,y,x+w,y+18,0xffa87b43,fill);
        String s=font.plainSubstrByWidth(label,Math.max(1,w-8));
        g.drawString(font,s,x+(w-font.width(s))/2,y+5,LIGHT,false);
    }
    private void editDone(int k){
        PacketDistributor.sendToServer(new AtlasPackets.Edit(new AtlasPackets.Pin(markX,markZ,k,k==0?"":label.getValue())));
        editing=false;
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(editing){
            if(key==256){editing=false;return true;}
            if(key==257||key==335){editDone(markKind);return true;}
            if(label.keyPressed(key,scan,mods))return true;
        }
        return super.keyPressed(key,scan,mods);
    }
    @Override public boolean charTyped(char c,int modifiers){
        return editing&&label.charTyped(c,modifiers)||super.charTyped(c,modifiers);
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
        if(button==0)for(int i=0;i<TABS.length;i++)if(tabHit(a,b,i)){boolean layout=(tab==4)!=(i==4);tab=i;editing=false;if(layout)init();return true;}
        if(tab==0&&editing){
            if(button==0){
                int left=editorX(),top=editorY(),cell=kindWidth(),yy=actionY(),ww=actionWidth();
                for(int k=1;k<=5;k++){
                    int cx=left+12+(k-1)*cell;
                    if(hit(a,b,cx,top+29,cx+cell-3,top+62)){markKind=k;return true;}
                }
                if(label.mouseClicked(a,b,button)){label.setFocused(true);return true;}
                if(hit(a,b,left+12,yy,left+12+ww,yy+18)){editDone(markKind);return true;}
                if(hit(a,b,left+17+ww,yy,left+17+2*ww,yy+18)){editing=false;return true;}
                if(already&&hit(a,b,left+22+2*ww,yy,left+22+3*ww,yy+18)){editDone(0);return true;}
            }
            return true;
        }
        if(tab==0&&button==0&&dungeonAt(a,b)>=0){
            int[] site=entrances[dungeonAt(a,b)];
            zoom=4;ux=(site[0]+.5-AtlasData.WEST)/20.-span()/2;
            uz=(site[2]+.5-AtlasData.NORTH)/20.-span()/2;
            bound();dragged=true;return true;
        }
        if(tab==0&&chartHit(a,b)&&button==1){editAt(a,b,findMark(a,b));return true;}
        if(button==0&&tab==0&&ms>=112&&a>=right&&a<x+w-12){

            if(b>=my+ms-36&&b<my+ms-22&&v.here()){
                var player=Minecraft.getInstance().player;
                double x=player==null?v.x():player.getX(),z=player==null?v.z():player.getZ();
                zoom=3;ux=(x-AtlasData.WEST)/20.-span()/2;uz=(z-AtlasData.NORTH)/20.-span()/2;bound();return true;
            }
            if(b>=my+ms-18&&b<my+ms-4){zoom=0;ux=uz=0;return true;}
        }
        if(button==0&&tab==0&&chartHit(a,b)){dragged=false;return true;}
        if(button==0&&tab==1&&a>=x+14&&a<dossierSplit()-7&&b>=dossierTop()){
            int row=dossierRow(),i=(int)((b-dossierTop())/row);
            if(i<Sites.values().length&&b<dossierTop()+(i+1)*row-4){selected=i;return true;}
        }
        return super.mouseClicked(a,b,button);
    }
    @Override public boolean mouseReleased(double a,double b,int button){
        if(tab==0&&button==0&&!editing&&!dragged&&chartHit(a,b)){
            var mark=findMark(a,b);if(mark!=null){editAt(a,b,mark);return true;}
            for(int i=pin.length-1;i>=0;i--){int[] p=pin[i];var s=Sites.values()[i];
                if(seen(s)&&chartHit(p[2],p[3])&&hit(a,b,p[0]-5,p[1]-5,p[0]+6,p[1]+6)){
                    tab=1;selected=i;return true;
                }
            }
        }
        return super.mouseReleased(a,b,button);
    }
    @Override public boolean mouseScrolled(double a,double b,double dx,double dy){
        if(tab==3&&quests.scroll(a,b,dy))return true;
        if(tab==4&&skills.scroll(a,b,dy))return true;
        if(tab==0&&!editing&&dy!=0&&marksRows()>0&&hit(a,b,right,marksTop(),x+w-12,marksBottom())){
            marksOffset=Math.clamp(marksOffset+(dy>0?-1:1),0,Math.max(0,marks.size()-marksRows()));
            return true;
        }
        if(tab==0&&!editing&&dy!=0&&chartHit(a,b)){
            double bx=(a-mx)/ms,bz=(b-my)/ms;
            double wx=ux+bx*span(),wz=uz+bz*span();
            zoom=Math.clamp(zoom+(dy>0?1:-1),0,5);ux=wx-bx*span();uz=wz-bz*span();bound();return true;
        }
        return super.mouseScrolled(a,b,dx,dy);
    }
    @Override public boolean mouseDragged(double a,double b,int btn,double dx,double dy){
        if(tab==0&&!editing&&btn==0&&chartHit(a,b)){dragged=true;ux-=dx*span()/ms;uz-=dy*span()/ms;bound();return true;}
        return super.mouseDragged(a,b,btn,dx,dy);
    }
}
