package privateatlas;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import static privateatlas.FolioScreen.Pane;
import static privateatlas.Stationery.*;

/** The drawing and the guide in the hand use the same ordered steps. No interpolation across gaps. */
final class GuideInk {
    static void fit(Chart c,Trail path,int from,int to,int dx,int dz,int ribbon){
        if(path.size()==0)return;
        int l=Integer.MAX_VALUE,t=Integer.MAX_VALUE,r=Integer.MIN_VALUE,b=Integer.MIN_VALUE;
        for(int i=from;i<=to;i++){
            var p=path.point(i);
            l=Math.min(l,p.getX());r=Math.max(r,p.getX());t=Math.min(t,p.getZ());b=Math.max(b,p.getZ());
        }
        int height=c.h;c.h-=ribbon;
        c.fit(l+dx-3,t+dz-3,r+dx+4,b+dz+4);
        c.h=height;c.cz+=ribbon*.5/c.scale;
    }
    static void fitPlan(Chart c,Survey s){
        if(s==null||s.cells.isEmpty())return;
        int l=Integer.MAX_VALUE,t=Integer.MAX_VALUE,r=Integer.MIN_VALUE,b=Integer.MIN_VALUE;
        for(var p:s.cells.keySet()){
            l=Math.min(l,p.getX());r=Math.max(r,p.getX());t=Math.min(t,p.getZ());b=Math.max(b,p.getZ());
        }
        c.fit(l-2,t-2,r+3,b+3);
        c.scale=Math.min(c.cave?24:6,Math.max(.25,Math.min((c.w-50.0)/(r-l+5),(c.h-44.0)/(b-t+5))));
    }
    static void pickFloor(FolioScreen ui,int x,int z){
        var map=ui.plan();var c=ui.cave;
        var at=map.view().source(new BlockPos(x,c.level,z));
        if(map.cells.containsKey(at)){
            ui.overview=false;ui.follow=false;c.center(x+.5,z+.5);c.scale=Math.max(c.scale,8);return;
        }
        for(var p:map.cells.keySet())if(p.getX()==x&&p.getZ()==z){
            c.level=map.view().level(p.getY());ui.overview=false;ui.follow=false;
            c.center(x+.5,z+.5);c.scale=Math.max(c.scale,8);return;
        }
    }
    static void overview(FolioScreen ui){
        var s=ui.plan();if(s==null)return;
        var g=ui.g;var c=ui.cave;var view=s.view();
        var levels=view.floors;
        int left=c.x+c.w,right=c.x;
        BlockPos here=null,second=s.entrance;
        var player=Minecraft.getInstance().player;
        if(!ui.proof&&!ui.client.away&&s.cells.containsKey(Survey.band(player.blockPosition())))here=Survey.band(player.blockPosition());
        if(ui.isLive()&&ui.page().journal.size()>0){
            var j=ui.page().journal;var gate=Survey.band(j.trail().point(j.entry()));
            if(s.cells.containsKey(gate))second=gate;
        }
        for(int i=0;i<levels.size();i++){
            int floor=levels.get(i),k=levels.size()==1?1:i*3/(levels.size()-1);
            int fill=switch(k){case 0->0xff396777;case 1->0xff548e83;case 2->0xff9b9665;default->0xffbd9862;};
            for(var e:view.drawing.cells.entrySet()){
                var p=e.getKey();if(p.getY()!=floor||(e.getValue()&Survey.DROP)!=0)continue;
                int x=c.sx(p.getX()),y=c.sy(p.getZ());
                int east=Math.max(x+1,c.sx(p.getX()+1)),end=Math.max(y+1,c.sy(p.getZ()+1));
                if(east<c.x||end<c.y||x>c.x+c.w||y>c.y+c.h)continue;
                left=Math.min(left,x);right=Math.max(right,east);
                int bits=e.getValue();
                int finish=Byte.toUnsignedInt(view.drawing.features.getOrDefault(p,(byte)0))>>4;
                int tint=finish>=1&&finish<=4?0xffcca566:finish==Survey.TIMBER?0xffa17148:
                    finish==Survey.COURT?0xff779b86:fill;
                g.fill(x,y,east,end,(bits&Survey.WATER)!=0?0xff398fc1:(bits&Survey.LAVA)!=0?0xffc85134:tint);
                if(c.scale<1.5)continue;
                if((bits&1)!=0)g.fill(x,y,east,y+1,LIGHT);
                if((bits&2)!=0)g.fill(east-1,y,east,end,LIGHT);
                if((bits&4)!=0)g.fill(x,end-1,east,end,LIGHT);
                if((bits&8)!=0)g.fill(x,y,x+1,end,LIGHT);
            }
        }
        if(left>right||c.h<164||c.w<450)return;
        var font=Minecraft.getInstance().font;
        int mid=c.x+c.w/2;
        var name=Stationery.fit(font,s.title,c.w/2);
        int half=font.width(name)/2+10;
        BookArt.plate(g,mid-half,c.y+3,half*2,15,0xe41b3844);
        center(g,font,name,mid,c.y+7,0xfff0d9aa);
        // Put magnifications in unused margins only. The global north and scale do not change.
        if(here==null||left-c.x<136||c.x+c.w-right<155)return;
        int w=Math.min(214,Math.min(left-c.x-37,c.x+c.w-right-53));
        int h=Math.min(Math.min(190,w+10),c.h-64);
        if(w<112||h<105)return;
        boolean origin=second!=null&&second.distSqr(here)>144;
        if(!origin){
            var anchor=here;
            second=s.cells.keySet().stream().filter(p->(s.cells.get(p)&Survey.DROP)==0)
                .max(Comparator.comparingDouble(anchor::distSqr)).orElse(null);
            if(second==null||second.distSqr(here)<144)return;
            // Shift to the centre of a patch of known floor instead of the extreme corner.
            double x=0,z=0,count=0;
            for(var p:s.cells.keySet())if(p.distSqr(second)<=100){x+=p.getX();z+=p.getZ();count++;}
            if(count>0){
                var mean=new BlockPos((int)Math.round(x/count),second.getY(),(int)Math.round(z/count));
                second=s.cells.keySet().stream().filter(p->(s.cells.get(p)&Survey.DROP)==0)
                    .min(Comparator.comparingDouble(mean::distSqr)).orElse(second);
            }
        }
        inset(ui,s,here,true,"Твоё место",c.x+(left-c.x-w)/2,c.y+(c.h-h)/2,w,h);
        inset(ui,s,second,false,origin?"Начало пути":"Дальний участок",
            right+(c.x+c.w-right-w-21)/2,c.y+(c.h-h)/2,w,h);
    }
    private static void inset(FolioScreen ui,Survey s,BlockPos at,boolean self,String label,int x,int y,int w,int h){
        var c=ui.cave;var g=ui.g;var f=Minecraft.getInstance().font;
        boolean hot=ui.over(x,y,w,h);
        int ink=hot?GOLD:self?0xff9ddace:0xffdcc492;
        int ax=c.sx(at.getX()+.5),ay=c.sy(at.getZ()+.5);
        if(!c.contains(ax,ay))return;
        int ex=self?x+w:x,ey=Math.clamp(ay,y+26,y+h-14);
        int steps=Math.max(1,(int)Math.ceil(Math.hypot(ex-ax,ey-ay)/6));
        for(int i=1;i<steps;i++){
            int u=ax+(ex-ax)*i/steps,v=ay+(ey-ay)*i/steps;
            g.fill(u,v,u+1,v+1,ink);
        }
        outline(g,ax-9,ay-9,19,19,ink);
        BookArt.plate(g,x,y,w,h,0xf31c3740);
        outline(g,x+2,y+2,w-4,h-4,ink);
        for(int a:new int[]{x+2,x+w-3})for(int b:new int[]{y+2,y+h-3}){
            circle(g,a,b,3,0xff3c4140);circle(g,a,b,2,ink);circle(g,a,b,1,0xff785b39);
        }
        center(g,f,label,x+w/2,y+8,ink);
        g.fill(x+9,y+21,x+w-9,y+22,0x886a9189);
        var lens=new Chart(true);lens.frame(x+6,y+24,w-12,h-30);
        lens.level=s.view().level(at.getY());
        lens.center(at.getX()+.5,at.getZ()+.5);
        lens.scale=Math.clamp(Math.floor(lens.h/16.0),6,13);
        g.enableScissor(lens.x,lens.y,lens.x+lens.w,lens.y+lens.h);
        Blueprint.draw(g,lens,s,ui.client,false,null);
        if(self)lens.self(g);
        else{
            int mx=lens.sx(at.getX()+.5),my=lens.sy(at.getZ()+.5);
            circle(g,mx,my,7,DARK);icon(g,FLAG,mx-4,my-4,GOLD);
        }
        g.disableScissor();
        ui.hit(self?"lensSelf":"lensFar",x,y,w,h,"Рассмотреть на плане",()->{
            ui.overview=false;ui.follow=self;ui.needsFit=false;
            c.center(lens.cx,lens.cz);c.level=lens.level;c.scale=Math.max(10,lens.scale);
        });
    }
    static String hint(FolioClient v){
        var trail=v.following();if(trail==null)return "";
        if(v.advising())return v.advice.caption();
        var player=Minecraft.getInstance().player;
        int i=v.step,dir=v.heading();var p=trail.point(i);
        double distance=Math.hypot(p.getX()+.5-player.getX(),p.getZ()+.5-player.getZ());
        int bend=Guide.nextBend(trail,i,dir);
        int target=distance>3?i:bend;
        int rise=trail.point(target).getY()-player.getBlockY();
        String height=rise==0?"":rise>0?" · выше на "+rise:" · ниже на "+(-rise);
        int edge=Math.clamp(dir>0?i:i+1,0,trail.last());
        if(trail.steps.get(edge).edge()==Trail.BREAK)return "Между точками нет следа"+height;
        if(distance>3)return (i==0||i==trail.last()?"К началу":"К следу")+" · "+Math.round(distance)+" бл."+height;
        var note=trail.signs.get(i);
        if(note!=null)return note.caption()+height;
        var warn=Trail.warning(trail.steps.get(edge).edge());
        if(!warn.isBlank())return warn+height;
        int count=Math.abs(bend-i)+(int)Math.round(distance);
        return (trail.signs.containsKey(bend)?Trail.LEGEND[trail.signs.get(bend).type()]:
            bend==(dir>0?trail.last():0)&&v.path().sealed()?"К печати":Guide.turn(trail,bend,dir))+
            (count>0?" · "+count+(count==1?" шаг":count>=2&&count<=4?" шага":" шагов"):"")+height;
    }
    static boolean onFloor(FolioScreen ui,BlockPos p){
        return !ui.below||ui.overview||ui.plan()==null||ui.plan().view().footLevel(p)==ui.cave.level;
    }
    private static int x(Chart c,BlockPos p,int dx){return c.sx(p.getX()+dx+.5);}
    private static int y(Chart c,BlockPos p,int dz){return c.sy(p.getZ()+dz+.5);}
    private static void mark(FolioScreen ui,BlockPos p,int dx,int dz,int icon,int color,String label){
        if(!onFloor(ui,p))return;
        var c=ui.chart();int a=x(c,p,dx),b=y(c,p,dz);
        if(!c.contains(a,b))return;
        circle(ui.g,a,b,7,0xfffceac0);circle(ui.g,a,b,6,color);icon(ui.g,icon,a-4,b-4,WHITE);
        if(ui.over(a-7,b-7,15,15))ui.tip=label+" · Y "+p.getY();
    }
    static void draw(FolioScreen ui){
        var c=ui.chart();var g=ui.g;var v=ui.client;var edit=ui.walk;
        boolean editing=ui.pane==Pane.COURSE;
        var r=ui.visiblePath();
        boolean active=r!=null&&r.id().equals(v.guide)&&!ui.proof&&v.following()!=null;
        Trail path=editing?edit.source:r!=null&&r.exact()?r.course():null;
        if(path==null||path.size()==0){
            if(ui.readOnly()||ui.pane!=Pane.MAP)return;
            var j=ui.page().journal;var trail=j.trail();
            if(ui.below&&ui.plan()!=null&&(ui.plan().entrance!=null||trail.size()>0)){
                var p=ui.isLive()&&trail.size()>0?Survey.band(trail.point(j.entry())):ui.plan().entrance;
                if(p==null)return;
                if(ui.plan().cells.containsKey(p)&&(ui.overview||ui.plan().view().level(p.getY())==c.level)){
                    int a=x(c,p,0),b=y(c,p,0);
                    if(c.contains(a,b)){circle(g,a,b,6,DARK);icon(g,FLAG,a-4,b-4,GOLD);
                        if(ui.over(a-7,b-7,15,15))ui.tip="Начало осмотра";}
                }
            }
            int from=Math.max(j.entry(),trail.size()-768);
            for(int i=from;i<trail.size();i++){
                var p=trail.point(i);if(!onFloor(ui,p))continue;
                int a=x(c,p,0),b=y(c,p,0);
                if(!c.contains(a,b))continue;
                if(c.scale>=1.5&&(!ui.below||ui.overview||v.steps.isEmpty()))
                    g.fill(a-1,b-1,a+1,b+1,ui.below?0xd7f7cc7d:0xd38c522e);
                if(i>from&&trail.steps.get(i).uncertain()&&!trail.steps.get(i-1).uncertain()&&c.scale>=4)
                    mark(ui,p,0,0,BREAK,RED,Trail.warning(trail.steps.get(i).edge()));
            }
            for(var e:trail.signs.tailMap(from).entrySet())mark(ui,trail.point(e.getKey()),0,0,Trail.ICONS[e.getValue().type()],TEAL,e.getValue().caption());
            return;
        }
        int dx=editing?edit.dx:0,dz=editing?edit.dz:0;
        int first=editing?edit.from:0,last=editing?edit.to:path.last();
        boolean sealed=r!=null&&r.sealed();
        int dir=active?v.heading():1;
        int color=ui.below?0xffffd775:0xffa43c29;
        var notes=editing?edit.signs:path.signs;
        for(int pass=0;pass<2;pass++)for(int i=1;i<path.size();i++){
            var p=path.point(i-1);var q=path.point(i);
            if(!onFloor(ui,p)||!onFloor(ui,q))continue;
            int a=x(c,p,dx),b=y(c,p,dz),u=x(c,q,dx),w=y(c,q,dz);
            if(!c.contains(a,b)&&!c.contains(u,w)||a==u&&b==w)continue;
            var step=path.steps.get(i);
            if(step.edge()==Trail.BREAK||Math.max(Math.abs(u-a),Math.abs(w-b))>c.scale*6+1)continue;
            boolean muted=i<=first||i>last||active&&(dir>0?i<v.step:i>v.step+1);
            boolean risk=step.uncertain();
            int ink=muted?0xb4798178:risk?step.edge()==Trail.WATER?0xff3194b6:0xffd56427:color;
            if(pass==0){if(!muted)line(g,a,b,u,w,c.scale>=3?4:2.35f,ui.below?0xff142f3c:0xfff5e1b2);}
            else{
                line(g,a,b,u,w,c.scale>=3?2.1f:1.25f,ink);
                if(c.scale>=4&&!muted)circle(g,u,w,1,ink);
                if(c.scale>=4&&!muted&&i%9==0)arrow(g,u,w,Math.atan2(w-b,u-a)+dir*Math.PI/2,.56f,ui.below?DARK:ink,ui.below?ink:GOLD);
                if(risk&&!muted&&c.scale>=3&&path.steps.get(i-1).edge()!=step.edge())
                    mark(ui,q,dx,dz,BREAK,RED,Trail.warning(step.edge()));
            }
        }
        if(!sealed)mark(ui,path.point(first),dx,dz,FLAG,TEAL,"Начало");
        mark(ui,path.point(last),dx,dz,sealed?19:25,RED,sealed?"Печать":"Конец");
        for(var e:notes.entrySet())if(e.getKey()>=first&&e.getKey()<=last){
            var sign=e.getValue();
            mark(ui,path.point(e.getKey()),dx,dz,Trail.ICONS[sign.type()],sign.type()==2||sign.type()==5?RED:BLUE,sign.caption());
        }
        if(active||editing){
            int k=editing?edit.index:v.step;var p=path.point(k);
            int a=x(c,p,dx),b=y(c,p,dz);
            if(c.contains(a,b)&&onFloor(ui,p)){
                int size=editing?9:7;
                outline(g,a-size-1,b-size-1,2*size+3,2*size+3,DARK);
                outline(g,a-size,b-size,2*size+1,2*size+1,GOLD);
                if(active){
                    int next=Guide.nextBend(path,k,dir);
                    var q=path.point(next);int u=x(c,q,dx),w=y(c,q,dz);
                    if(onFloor(ui,q)&&Math.hypot(u-a,w-b)>12&&c.contains(u,w))
                        arrow(g,u,w,Math.atan2(w-b,u-a)+Math.PI/2,.76f,DARK,GOLD);
                }
            }else if(active)c.offscreen(g,path.stop(k));
        }
    }
    static void scrub(FolioScreen ui,double x){
        var c=ui.land;int end=ui.walk.source.last();
        int n=Math.clamp((int)Math.round((x-c.x-6)*end/(c.w-13)),0,end);
        if(n!=ui.walk.index)ui.walk.select(n,true);
    }
    static void ribbon(FolioScreen ui){
        var c=ui.land;var e=ui.walk;var trail=e.source;
        int a=c.x+6,b=c.y+c.h-21,w=c.w-12,span=Math.max(1,trail.high-trail.low);
        var g=ui.g;int end=trail.last();
        g.fill(a-1,b-1,a+w+1,b+19,0xff795e40);g.fill(a,b,a+w,b+18,0xffecd9b0);
        g.fill(a+e.from*(w-1)/end,b,a+e.to*(w-1)/end+1,b+18,0xffaac2ae);
        int prev=-1;
        for(int i=0;i<trail.size();i++){
            int x=a+i*(w-1)/end,y=b+15-12*(trail.point(i).getY()-trail.low)/span;
            if(prev<0||trail.steps.get(i).edge()==Trail.BREAK)prev=y;
            int left=i==0?x:a+(i-1)*(w-1)/end;
            g.fill(left,Math.min(prev,y),x+1,Math.max(prev,y)+1,TEAL);prev=y;
            if(e.signs.containsKey(i))g.fill(x-1,b+1,x+2,b+5,RED);
        }
        int x=a+e.index*(w-1)/end;
        g.fill(x-1,b,x+2,b+18,RED);circle(g,x,b+1,3,DARK);circle(g,x,b+1,2,GOLD);
        int i=Math.clamp((int)Math.round((ui.mx-a)*(double)end/(w-1)),0,end);
        ui.hit("ordinal",a,b,w,18,"Шаг "+(i+1)+" · Y "+trail.point(i).getY()+" · ← → точнее",()->e.select(i,true));
    }
}
