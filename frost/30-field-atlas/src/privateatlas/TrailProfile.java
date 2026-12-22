package privateatlas;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import static privateatlas.Stationery.*;

/** Horizontal axis is recorded step order. A break separates two independent, non-interpolated tracks.
 * Selecting a footprint affects only the view, never the guidance state or the server trail. */
final class TrailProfile {
    private int x,y,w,h;
    private BlockPos selected;
    private boolean older;
    private record Track(List<BlockPos> path,int x,int width,boolean prior){
        int last(){return path.size()-1;}
        int at(int u){return Math.clamp(Math.round((u-x-7)*(float)last()/(width-15)),0,last());}
        int screen(int i){return x+7+(int)Math.round((double)i*(width-15)/last());}
    }
    private static String steps(int n){
        int one=n%10,ten=n%100;
        return n+(ten>=11&&ten<=14?" шагов":one==1?" шаг":one>=2&&one<=4?" шага":" шагов");
    }
    void reset(){selected=null;}
    void layout(Chart c,int body){
        h=body<216?41:55;w=c.w-14;
        x=c.x+7;y=c.y+body-h-27;
        c.h=body-h-30;
    }
    void render(FolioScreen ui){
        var trail=ui.client.steps;var past=ui.client.faded;
        boolean old=past.size()>=2,fresh=trail.size()>=2;
        if(!old&&!fresh||ui.plan()==null)return;
        int split=!old?0:!fresh?w:Math.clamp((int)((long)w*past.size()/(trail.size()+past.size())),w/3,2*w/3);
        Track left=old?new Track(past,x,split,true):null;
        Track right=fresh?new Track(trail,x+split,w-split,false):null;
        var g=ui.g;var f=Minecraft.getInstance().font;var c=ui.cave;
        boolean hover=ui.over(x,y,w,h);
        Track active=hover?(ui.mx<x+split?left:right):older?left:right;
        if(hover&&old&&fresh&&Math.abs(ui.mx-x-split)<5)active=null;
        int pick=active==null?-1:hover?active.at(ui.mx):selected==null?-1:active.path.indexOf(selected);
        BlockPos here=pick<0?null:active.path.get(pick);
        if(here!=null&&ui.plan().view().footLevel(here)==c.level){
            int ax=c.sx(here.getX()+.5),ay=c.sy(here.getZ()+.5);
            if(c.contains(ax,ay)){
                g.enableScissor(c.x,c.y,c.x+c.w,c.y+c.h);
                outline(g,ax-7,ay-7,15,15,DARK);outline(g,ax-6,ay-6,13,13,active.prior?WHITE:GOLD);
                g.disableScissor();
            }
        }
        BookArt.slip(g,x,y,w,h,true);
        int min=Integer.MAX_VALUE,max=Integer.MIN_VALUE;
        if(old)for(var p:past){min=Math.min(min,p.getY());max=Math.max(max,p.getY());}
        if(fresh)for(var p:trail){min=Math.min(min,p.getY());max=Math.max(max,p.getY());}
        String caption=old?"До разрыва · "+steps(past.size()-1):ui.client.cut?"После разрыва":
            ui.client.origin==Expedition.Origin.LIMIT?"Последний отрезок":"Начало следа";
        String key=old?(fresh?"Сейчас · "+steps(trail.size()-1):"Путь не проверен"):steps(trail.size()-1)+"  ·  перепад "+(max-min);
        if(here!=null){
            caption=active.prior?"До разрыва · шаг "+(pick+1):pick==active.last()?"Конец следа":steps(active.last()-pick)+" назад";
            int rise=here.getY()-Minecraft.getInstance().player.getBlockY();
            key=rise==0?"На твоей высоте":(rise>0?"Выше на ":"Ниже на ")+Math.abs(rise)+" бл.";
        }
        if(here==null&&old&&f.width(key)+f.width(caption)+20>=w)caption="До разрыва";
        text(g,f,caption,x+7,y+5,WHITE);
        if(f.width(key)+f.width(caption)+20<w)text(g,f,key,x+w-7-f.width(key),y+5,GOLD);
        if(min==max){min--;max++;}
        int span=Math.max(2,max-min);
        if(old)draw(ui,left,min,span,active==left?pick:-1);
        if(fresh)draw(ui,right,min,span,active==right?pick:-1);
        if(old&&fresh){
            int a=x+split,b=y+(h+12)/2;
            icon(g,BREAK,a-4,b-4,0xfffa926f);
        }
    }
    private void draw(FolioScreen ui,Track t,int min,int span,int pick){
        var g=ui.g;int previous=0,bottom=y+h-7;
        for(int i=0;i<t.width-14;i++){
            int u=t.x+7+i;
            var p=t.path.get(t.at(u));
            int rise=(p.getY()-min)*(h-25)/span,point=bottom-rise;
            boolean highlight=ui.plan().view().footLevel(p)==ui.cave.level;
            int fill=t.prior?(highlight?0xff566165:0xff35464d):(highlight?0xff487c71:0xff365663);
            int edge=t.prior?(highlight?0xffd5cdba:0xff9aabae):(highlight?GOLD:0xff92bfcb);
            g.fill(u,point,u+1,bottom+3,fill);
            for(int k=bottom+2-i%8;k>point;k-=8)g.fill(u,k,u+1,k+1,0x44112528);
            g.fill(u,i==0?point:Math.min(point,previous),u+1,i==0?point+1:Math.max(point,previous)+1,edge);
            previous=point;
        }
        int stride=1;
        while((long)stride*(t.width-15)<10L*t.last())stride*=2;
        for(int i=0;i<t.last();i+=stride){
            int a=t.screen(i),b=bottom-(t.path.get(i).getY()-min)*(h-25)/span;
            g.fill(a,b-1,a+1,b+3,t.prior?0xffb7bfbb:0xfff0d7a5);
        }
        int end=bottom-(t.path.getLast().getY()-min)*(h-25)/span;
        circle(g,t.screen(t.last()),end,2,t.prior?0xffb7bfbb:GOLD);
        if(pick>=0){
            int cursor=t.screen(pick);
            g.fill(cursor,y+15,cursor+1,bottom+3,WHITE);
            circle(g,cursor,bottom-(t.path.get(pick).getY()-min)*(h-25)/span,2,WHITE);
        }
        ui.hit(t.prior?"pastPage":"tracePage",t.x,y,t.width,h,"",()->{
            if(t.path.size()>1&&ui.mx>=t.x+5&&ui.mx<t.x+t.width-5)focus(ui,t,t.at(ui.mx));
        });
    }
    private void focus(FolioScreen ui,Track t,int n){
        var p=t.path.get(n);
        if(ui.plan()==null||!ui.plan().cells.containsKey(Survey.band(p))){
            ui.tell("Здесь нет замера пола",true);return;
        }
        older=t.prior;selected=p;ui.follow=false;ui.here=null;ui.cave.level=ui.plan().view().footLevel(p);
        ui.cave.center(p.getX()+.5,p.getZ()+.5);
        ui.cave.scale=Math.max(ui.cave.scale,8);
    }
}
