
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
      {"xx..xx...","x.xx..xxx","x..x..x.x","x..x.xxx.","xxx.x.x.x","..xx..x.x","...xxx.xx"},
      {"..xxxxx..","..x.x.x..","..xxxxx..","...xxx...",".xxxxxxx.",".xxxxxxx.","xxxxxxxxx"},
      {"xxxxxxxxx","x.xxxxx.x","x.xxxxx.x",".xxxxxxx.","...xxx...","....x....","..xxxxx.."},
      {"xxxxxxxx.","x......x.","x.xxxx.x.","x......x.","x.xxxx.x.","x......x.","xxxxxxxx."},
      {"....x....","...xxx...","..x.x.x..",".x..x..x.","x...x...x","....x....","..xxxxx.."}
    };
    private final AtlasPackets.View v;
    private final MapArt art; private final SkillPage skills=new SkillPage();
    private List<AtlasPackets.Pin> marks;
    private List<AtlasPackets.Pin> drawnMarks=List.of();
    private boolean selecting, editing, already;
    private int markX,markZ,markKind=1;
    private EditBox label;
    private int tab, selected;
    private int x,y,w,h, top,mx,my,ms, right;
    private int zoom=0;
    private double ux,uz;
    private boolean dragged;
    private final int[][] pin=new int[Sites.values().length][4];
    @SubscribeEvent public static void setup(FMLClientSetupEvent e){
        e.enqueueWork(()->{
            final byte[][] parts=new byte[4][];
            AtlasPackets.receiveDetail=d->{
                if(d.index()==0)java.util.Arrays.fill(parts,null);
                if(d.index()>=0&&d.index()<4&&d.pixels().length==AtlasPackets.PART)parts[d.index()]=d.pixels();
            };
            AtlasPackets.receive=p->{
            var mc=Minecraft.getInstance();
            if(mc.player==null)return;
            if(p.open()&&p.cells().length==AtlasData.SIZE*AtlasData.SIZE&&java.util.Arrays.stream(parts).allMatch(java.util.Objects::nonNull)){
                byte[] chart=new byte[AtlasData.DETAIL_LEN];
                for(int i=0;i<4;i++)System.arraycopy(parts[i],0,chart,i*AtlasPackets.PART,AtlasPackets.PART);
                java.util.Arrays.fill(parts,null);
                mc.setScreen(new AtlasScreen(new AtlasPackets.View(p.cells(),chart,p.seen(),p.x(),p.z(),p.here(),true,p.marks())));
            }

            else if(!p.open()&&mc.screen instanceof AtlasScreen atlas)atlas.marks=p.marks();};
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
    @Override public void removed(){art.close();}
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
            int top=tabY(i), edge=tabEnd(i);
            g.fill(left-1,top+2,edge+1,top+24,0xff252234);
            for(int j=0;j<22;j++){
                int tail=5-Math.min(5,Math.abs(j-10));
                int end=edge-tail;
                int color=0xff000000|MapArt.tone(RIBBON[i]&0xffffff,(j==0?22:j==21?-26:0)+(i==tab?13:0));
                g.fill(left,top+j,end,top+j+1,color);
                if(j%4==2)g.fill(left+4,top+j,left+5,top+j+1,0x77ffdca1);
            }
            glyph(g,TAB_SHAPES[i],left+9,top+7,1,i==tab?0xffffeabe:0xffe6d3ac);
        }
    }
    private boolean hit(double px,double py,int a,int b,int c,int d){return px>=a&&px<c&&py>=b&&py<d;}
    @Override public void render(GuiGraphics g,int px,int py,float partial){
        super.render(g,px,py,partial);
        g.fill(0,0,width,height,0x530c1020);
        g.fill(x+3,y+3,x+w+4,y+h+5,0xa010111c);
        g.fill(x,y,x+w,y+h,DARK);
        g.fill(x+4,top-1,x+w-4,y+h-4,0xff8d613e);
        g.fill(x+6,top+1,x+w-6,y+h-6,0xffc6a674);
        g.fill(x+8,top+2,x+w-8,y+h-9,0xffebd5a5);
        g.drawString(font,"Атлас Северных земель",x+12,y+7,LIGHT,false);
        g.drawString(font,TABS[tab],x+w-12-font.width(TABS[tab]),y+7,0xffe3c696,false);
        tabs(g,px,py);
        if(tab==0)chart(g,px,py);
        else if(tab==1)journal(g,px,py);
        else if(tab==4)skills.render(g,font,x+18,top+8,w-36,h-43,px,py);
        else g.drawCenteredString(font,tab==3?"Квесты и награды":TABS[tab],x+w/2,top+18,INK);
        for(int i=0;i<5;i++)if(tabHit(px,py,i))g.renderTooltip(font,Component.literal(i==3?"Квесты и награды":TABS[i]),px,py);
    }
    private double span(){return switch(zoom){case 0->AtlasData.SIZE;case 1->85;case 2->47;case 3->26;case 4->14;default->8;};}
    private void bound(){ux=Math.clamp(ux,0,AtlasData.SIZE-span());uz=Math.clamp(uz,0,AtlasData.SIZE-span());}
    private int pointX(double wx){return mx+(int)Math.round((((wx-AtlasData.WEST)/20)-ux)*ms/span());}
    private int pointZ(double wz){return my+(int)Math.round((((wz-AtlasData.NORTH)/20)-uz)*ms/span());}
    private boolean chartHit(double a,double b){return hit(a,b,mx,my,mx+ms,my+ms);}
    private void chart(GuiGraphics g,int px,int py){
        g.drawString(font,"Северные земли",mx,top+7,INK,false);
        g.fill(mx-2,my-2,mx+ms+2,my+ms+2,0xff977952);
        g.fill(mx-1,my-1,mx+ms+1,my+ms+1,0xff3a302a);
        g.enableScissor(mx,my,mx+ms,my+ms);
        art.render(g,mx,my,ms,ux,uz,span());
        if(v.here()){
            int a=pointX(v.x()),b=pointZ(v.z());
            g.fill(a-3,b-3,a+4,b+4,0xffeefaff); g.fill(a-2,b-2,a+3,b+3,0xff4cc6f6);
        }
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
        g.drawString(font,"С",mx+ms-12,my+5,0xfff9e7bc,false);
        g.fill(mx+ms-10,my+17,mx+ms-9,my+23,0xfff9e7bc);
        g.disableScissor();
        if(editing){editPanel(g,px,py);return;}
        int remaining=x+w-right-13;
        g.drawString(font,"Легенда",right,my+1,INK,false);
        g.drawString(font,"?",right,my+19,0xffb52c30,false);
        wrap(g,"Точка интереса",right+11,my+19,remaining-11,INK);
        portrait(g,Sites.GRINCH,right,my+42,1,true);
        wrap(g,"Знакомый НПС",right+11,my+42,remaining-11,INK);
        g.fill(right+1,my+66,right+7,my+72,0xff3a9dc1);
        wrap(g,"Ты на карте",right+11,my+65,remaining-11,INK);
        int b=my+ms;
        if(ms>=112){
            button(g,right,b-55,Math.min(remaining,103),14,selecting?"Укажи место":"+ Метка",px,py);
            if(!selecting&&ms>=155)wrap(g,"ПКМ по карте",right,b-68,remaining,FAINT);
            button(g,right,b-36,Math.min(remaining,85),14,"К себе",px,py);
            button(g,right,b-18,Math.min(remaining,85),14,"Вся карта",px,py);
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
        selecting=false;editing=true;already=existing!=null;
        markX=already?existing.x():AtlasData.WEST+(int)Math.floor((ux+(a-mx)/ms*span())*20);
        markZ=already?existing.z():AtlasData.NORTH+(int)Math.floor((uz+(b-my)/ms*span())*20);
        markKind=already?existing.kind():1;
        makeLabel(already?existing.label():"");
    }
    private void makeLabel(String text){
        int width=Math.max(50,x+w-right-13);
        label=new EditBox(font,right+2,my+53,width-4,15,Component.literal("Подпись метки"));
        label.setMaxLength(24);label.setValue(text);label.setHint(Component.literal("Подпись"));label.setFocused(true);
    }
    private void editPanel(GuiGraphics g,int px,int py){
        int width=x+w-right-13, ww=Math.min(width,100);
        g.drawString(font,already?"Изменить метку":"Новая метка",right,my+1,INK,false);
        marker(g,markKind,right+6,my+27,false);
        button(g,right+15,my+20,Math.max(30,ww-15),15,MARK_NAMES[markKind]+" ›",px,py);
        label.render(g,px,py,0);
        button(g,right,my+76,ww,14,"Сохранить",px,py);
        if(already)button(g,right,my+95,ww,14,"Удалить",px,py);
        button(g,right,my+(already?114:95),ww,14,"Отмена",px,py);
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
        g.drawCenteredString(font,s,a+c/2,b+3,INK);
    }
    private boolean seen(Sites s){return (v.seen()&s.bit())!=0;}
    private void journal(GuiGraphics g,int px,int py){
        var sites=Sites.values(); int split=x+w*48/100, row=Math.min(30,(h-55)/sites.length), start=top+31;
        g.drawString(font,"Встречено: "+Integer.bitCount(v.seen())+" / "+sites.length,x+15,top+10,INK,false);
        g.fill(split-3,top+6,split+1,y+h-11,0xffc8a576);
        for(int i=0;i<sites.length;i++){
            Sites s=sites[i];int b=start+i*row;boolean active=i==selected;
            if(active||hit(px,py,x+12,b,split-5,b+row-2))
                g.fill(x+12,b,split-5,b+row-2,active?0xffd4b481:0xffdfc494);
            portrait(g,s,x+16,b+(row-18)/2,2,seen(s));
            g.drawString(font,font.plainSubstrByWidth(seen(s)?s.name:"Неизвестный",split-x-48),x+39,b+(row-8)/2,seen(s)?INK:FAINT,false);
        }
        var s=sites[selected];boolean open=seen(s);
        int a=split+12, avail=x+w-a-16;
        portrait(g,s,a,top+13,4,open);
        wrap(g,open?s.name:"Неизвестный",a,top+54,avail,INK);
        if(open)wrap(g,s.bio,a,top+82,avail,INK);
        else wrap(g,"Биография откроется после встречи.",a,top+82,avail,FAINT);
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
        int variant=s.ordinal();String[] a=FACE[variant];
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
        if(tab==4&&skills.click(a,b,button))return true;
        if(button==0)for(int i=0;i<TABS.length;i++)if(tabHit(a,b,i)){boolean layout=(tab==4)!=(i==4);tab=i;editing=false;selecting=false;if(layout)init();return true;}
        if(tab==0&&editing){
            if(button==0&&a>=right&&a<right+Math.min(x+w-right-13,100)){
                if(b>=my+20&&b<my+35){markKind=markKind%5+1;return true;}
                if(b>=my+53&&b<my+68){label.mouseClicked(a,b,button);label.setFocused(true);return true;}
                if(b>=my+76&&b<my+90){editDone(markKind);return true;}
                if(b>=my+95&&b<my+109){if(already)editDone(0);else editing=false;return true;}
                if(already&&b>=my+114&&b<my+128){editing=false;return true;}
            }
            return true;
        }
        if(tab==0&&chartHit(a,b)&&(button==1||(selecting&&button==0))){editAt(a,b,findMark(a,b));return true;}
        if(button==0&&tab==0&&ms>=112&&a>=right&&a<right+103){
            if(b>=my+ms-55&&b<my+ms-41){selecting=!selecting;return true;}
            if(b>=my+ms-36&&b<my+ms-22&&v.here()){
                zoom=3;ux=(v.x()-AtlasData.WEST)/20.-span()/2;uz=(v.z()-AtlasData.NORTH)/20.-span()/2;bound();return true;
            }
            if(b>=my+ms-18&&b<my+ms-4){zoom=0;ux=uz=0;return true;}
        }
        if(button==0&&tab==0&&chartHit(a,b)){dragged=false;return true;}
        if(button==0&&tab==1&&a>=x+12&&a<x+w*48/100-5&&b>=top+31){
            int row=Math.min(30,(h-55)/Sites.values().length),i=(int)((b-top-31)/row);
            if(i>=0&&i<Sites.values().length){selected=i;return true;}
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
        if(tab==4&&skills.scroll(a,b,dy))return true;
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
