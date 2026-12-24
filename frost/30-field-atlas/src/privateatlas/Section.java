package privateatlas;

import net.minecraft.client.gui.GuiGraphics;
import static privateatlas.Stationery.*;
import static privateatlas.ReliefField.NO_HEIGHT;

/** A straight cross-section through this page's measurements. Neither world queries nor a path finder. */
final class Section {
    private static final int LIMIT=1536;
    private static final String[] UPHILL={"восток","юго-восток","юг","юго-запад","запад","северо-запад","север","северо-восток"};
    private record Point(int x,int z){
        int sample(ReliefField h){return h.height(x>>3,z>>3);}
        int sx(Chart c){return c.sx(x+.5);}
        int sy(Chart c){return c.sy(z+.5);}
    }
    private Point from,to;
    private int[] heights;
    private int version=-1,low,high,distance;
    private boolean gaps;
    private int gx,gy,gw,gh;
    private String readout="";
    void reset(){from=to=null;heights=null;gw=gh=0;version=-1;readout="";placedScale=0;}
    boolean onPaper(double x,double y){return to!=null&&x>=gx&&y>=gy&&x<gx+gw&&y<gy+gh;}
    void place(FolioScreen ui,int x,int z){
        var b=new Point(x,z);
        var h=ui.layer().heights;
        if(b.sample(h)==NO_HEIGHT){
            ui.tell("Здесь ещё нет замера высоты",true);return;
        }
        if(from==null||to!=null){
            reset();from=b;ui.noticeEnd=0;return;
        }
        double d=Math.hypot(x-from.x,z-from.z);
        if(d>LIMIT){ui.tell("Предел разреза · "+LIMIT+" бл.",true);return;}
        if(d<8){ui.tell("Между точками нужно хотя бы 8 блоков",true);return;}
        to=b;ui.noticeEnd=0;reframe(ui.land);
    }
    // The map stays freely pannable. Refit the two pins only at placement and on a change
    // of page size. Preserve the reader's chosen zoom when growing the page again.
    private double desiredX,desiredZ,desiredScale,placedX,placedZ,placedScale;
    private int slipHeight(Chart c){
        // Keep the 1536-block north/south limit readable even on the smallest GUI.
        int maxSpan=(int)Math.ceil(Math.abs(to.z-from.z)*Chart.LAND[0]);
        return Math.max(42,Math.min(c.h<212?56:68,c.h-32-maxSpan));
    }
    void reframe(Chart c){
        if(from==null)return;
        if(placedScale==0||c.cx!=placedX||c.cz!=placedZ||c.scale!=placedScale){
            desiredX=c.cx;desiredZ=c.cz;desiredScale=c.scale;
        }
        var end=to==null?from:to;
        int pad=to==null?0:slipHeight(c)+8;
        double dx=end.x-from.x,dz=end.z-from.z;
        double zoom=desiredScale;
        if(to!=null)for(double scale:Chart.LAND){
            if(scale<zoom)continue;
            zoom=scale;
            if(Math.hypot(dx,dz)*scale>=24)break;
        }
        // Keep already-visible measurements still. If a pin would fall behind a tool,
        // nudge the view by the smallest distance before trying a smaller scale.
        for(int i=Chart.LAND.length-1;i>=0;i--){
            double v=Chart.LAND[i];if(v>zoom)continue;
            int u=c.w/2+(int)Math.round((from.x+.5-desiredX)*v);
            int k=c.h/2+(int)Math.round((from.z+.5-desiredZ)*v);
            int otherX=c.w/2+(int)Math.round((end.x+.5-desiredX)*v);
            int otherY=c.h/2+(int)Math.round((end.z+.5-desiredZ)*v);
            int x0=Math.min(u,otherX),x1=Math.max(u,otherX);
            int y0=Math.min(k,otherY),y1=Math.max(k,otherY);
            if(y1-y0>c.h-22-pad)continue;
            int lower=Math.clamp(0,11-y0,c.h-11-pad-y1);
            int upper=Math.clamp(0,11+pad-y0,c.h-11-y1);
            int shiftY=Math.abs(lower)<=Math.abs(upper)?lower:upper;
            int left=c.w>=202&&y0+shiftY<64?51:11;
            int right=y0+shiftY<117?37:11;
            if(x1-x0>c.w-left-right)continue;
            int shiftX=Math.clamp(0,left-x0,c.w-right-x1);
            c.scale=v;c.center(desiredX-shiftX/v,desiredZ-shiftY/v);
            placedX=c.cx;placedZ=c.cz;placedScale=v;return;
        }
    }
    String hint(FolioScreen ui){
        if(to!=null)return gaps?"Разрывы · нет замеров. ПКМ · закрыть":"Новый разрез · ЛКМ     ПКМ · закрыть";
        String message=from==null?"Выбери начало разреза":"Выбери конец разреза";
        if(!ui.hovered.isEmpty()||!ui.land.contains(ui.mx,ui.my))return message;
        int x=ui.land.blockX(ui.mx)>>3,z=ui.land.blockZ(ui.my)>>3;
        var field=ui.layer().heights;
        int h=field.height(x,z);
        if(h==NO_HEIGHT)return message;
        int a=field.height(x-1,z),b=field.height(x+1,z),c=field.height(x,z-1),d=field.height(x,z+1);
        if(Math.min(Math.min(a,b),Math.min(c,d))==NO_HEIGHT)return message;
        double slope=Math.hypot(b-a,d-c)/16;
        int i=Math.floorMod((int)Math.round(Math.atan2(d-c,b-a)*4/Math.PI),8);
        return message+(slope<.16?" · полого":(slope>.65?" · круто вверх на ":" · подъём на ")+UPHILL[i]);
    }
    private void measure(FolioClient.Layer layer){
        int dx=to.x-from.x,dz=to.z-from.z;
        distance=(int)Math.round(Math.hypot(dx,dz));
        int count=distance*2;
        heights=new int[count+1];gaps=false;
        low=Integer.MAX_VALUE;high=Integer.MIN_VALUE;
        for(int i=0;i<=count;i++){
            int x=from.x+(int)Math.floor(.5+i*(double)dx/count);
            int z=from.z+(int)Math.floor(.5+i*(double)dz/count);
            int v=layer.heights.height(x>>3,z>>3);
            heights[i]=v;
            if(v==NO_HEIGHT){gaps=true;continue;}
            low=Math.min(low,v);high=Math.max(high,v);
        }
        version=layer.version;
    }
    private void letter(FolioScreen ui,Point pt,String label){
        var c=ui.land;int x=pt.sx(c),y=pt.sy(c);
        if(!c.contains(x,y))return;
        BookArt.stud(ui.g,x,y,2);
        center(ui.g,net.minecraft.client.Minecraft.getInstance().font,label,x+1,y-3,WHITE);
    }
    void render(FolioScreen ui){
        var c=ui.land;var g=ui.g;
        if(from==null)return;
        if(to!=null){
            if(heights==null||ui.layer().version!=version)measure(ui.layer());
            if(heights[0]==NO_HEIGHT||heights[heights.length-1]==NO_HEIGHT){reset();return;}
            int x1=from.sx(c),z1=from.sy(c),x2=to.sx(c),z2=to.sy(c);
            int first=-1;
            for(int i=0;i<heights.length;i++){
                if(heights[i]==NO_HEIGHT)continue;
                if(first<0)first=i;
                if(i+1<heights.length&&heights[i+1]!=NO_HEIGHT)continue;
                double a=(double)first/(heights.length-1),b=(double)i/(heights.length-1);
                for(int pass=0;pass<2;pass++)line(g,x1+(x2-x1)*a,z1+(z2-z1)*a,x1+(x2-x1)*b,z1+(z2-z1)*b,
                    pass==0?4f:2f,pass==0?WHITE:TEAL);
                first=-1;
            }
            letter(ui,to,"Б");
        }
        letter(ui,from,"А");
    }

    /** The section is deliberately schematic. Relative heights only. A gap survives downsampling. */
    void paper(FolioScreen ui){
        if(to==null||heights==null)return;
        var g=ui.g;var c=ui.land;var font=net.minecraft.client.Minecraft.getInstance().font;
        gw=Math.min(326,c.w-80);gh=slipHeight(c);
        gx=c.x+Math.max(44,(c.w-gw)/2);gy=c.y+c.h-gh-6;
        if((from.sy(c)>gy-12||to.sy(c)>gy-12)&&Math.min(from.sy(c),to.sy(c))>c.y+gh+18)gy=c.y+7;
        BookArt.slip(g,gx,gy,gw,gh,false);
        int x=gx+10,y=gy+20,w=gw-20,h=gh-28;
        int span=Math.max(16,high-low),delta=heights[heights.length-1]-heights[0];
        String change=delta==0?"Б вровень с А":(delta>0?"Б выше на ":"Б ниже на ")+Math.abs(delta);
        String label="А — Б   "+distance+" бл.   ·   "+change;
        if(font.width(label)>w)label=distance+" бл. · "+change;
        String key="Перепад "+(high-low);
        if(font.width(key)+font.width(label)+8>=w)label=distance+" бл. · "+change;
        int x1=from.sx(c),z1=from.sy(c),dx=to.sx(c)-x1,dz=to.sy(c)-z1;
        double fraction=-1;
        boolean hover=onPaper(ui.mx,ui.my);
        if(hover){
            fraction=Math.clamp((double)(ui.mx-x)/(w-1),0,1);
        }else if(c.contains(ui.mx,ui.my)){
            double length2=(double)dx*dx+(double)dz*dz;
            double u=(ui.mx-x1)*(double)dx+(ui.my-z1)*(double)dz;
            if(length2>0&&u>=0&&u<=length2&&Math.hypot(ui.mx-x1-u/length2*dx,ui.my-z1-u/length2*dz)<6)
                fraction=u/length2;
        }
        int column=(int)Math.round(fraction*(w-1)),value=NO_HEIGHT,anchor=-1;
        for(int i=0;i<=3;i++)g.fill(x,y+i*h/3,x+w,y+i*h/3+1,0x44836439);
        int prev=-1;
        for(int j=0;j<w;j++){
            int start=j*heights.length/w,last=Math.max(start,(j+1)*heights.length/w-1);
            int peak=start,v=heights[start];boolean known=v!=NO_HEIGHT;
            for(int i=start+1;i<=last&&known;i++){
                known=heights[i]!=NO_HEIGHT;
                if(heights[i]>v){v=heights[i];peak=i;}
            }
            if(!known){prev=-1;continue;}
            if(j==column){value=v;anchor=peak;}
            int p=y+h-1-(v-low)*(h-2)/span;
            int shade=v<75?0xff70a497:v<100?0xffa9b775:v<128?0xffd4a266:0xffb5c3c4;
            g.fill(x+j,p,x+j+1,y+h,shade);
            // Diagonal hachures stop at each sampled height and never cross a missing column.
            for(int r=y+h-1-j%8;r>p;r-=8)g.fill(x+j,r,x+j+1,r+1,0x492c3526);
            g.fill(x+j,prev<0?p:Math.min(prev,p),x+j+1,prev<0?p+1:Math.max(prev,p)+1,0xff2a4b41);
            prev=p;
        }
        // Put the measurement in the header, so the pointer never covers the next slope.
        readout="";
        double along=anchor/(double)(heights.length-1);
        if(column>=0){
            g.fill(x+column,y-2,x+column+1,y+h,RED);
            g.fill(x+column-1,y-2,x+column+2,y,RED);
            if(value==NO_HEIGHT)readout="Не хватает замеров";
            else{
                int rise=value-heights[0];
                readout=Math.round(along*distance)+" бл. от А · "+(rise==0?"на уровне А":
                    (rise>0?"выше":"ниже")+" на "+Math.abs(rise)+" бл.");
            }
        }
        String info=readout.isEmpty()?label:readout;
        text(g,font,fit(font,info,w),x,gy+5,INK);
        if(font.width(key)+font.width(info)+8<w)text(g,font,key,x+w-font.width(key),gy+5,RED);
        if(value==NO_HEIGHT)return;
        // Show the actual sample used in this graph column. Never interpolate a gap.
        int px=x1+(int)Math.round(along*dx),pz=z1+(int)Math.round(along*dz);
        if(c.contains(px,pz)&&!onPaper(px,pz)&&Math.hypot(px-x1,pz-z1)>11&&Math.hypot(px-x1-dx,pz-z1-dz)>11){
            g.enableScissor(c.x,c.y,c.x+c.w,c.y+c.h);
            circle(g,px,pz,5,WHITE);circle(g,px,pz,4,DARK);circle(g,px,pz,3,GOLD);
            g.disableScissor();
        }
    }
}
