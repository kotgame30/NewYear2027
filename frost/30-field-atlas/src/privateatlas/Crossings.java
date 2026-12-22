package privateatlas;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import static privateatlas.Stationery.*;

/** The coloured dots are survey points. Keep the clickable signs off the trail wherever possible.
 * A group can only refer to one direction, and never creates new links between floors. */
final class Crossings {
    private static final int MINT=0xff93d8b2,CORAL=0xffff9a73;
    private static final int[][] OFFSETS={{16,0},{-16,0},{0,-16},{0,16},{13,-13},{-13,-13},{13,13},{-13,13},
        {23,0},{-23,0},{0,-23},{0,23},{19,-19},{-19,-19},{19,19},{-19,19},
        {30,0},{-30,0},{0,-30},{0,30},{28,13},{28,-13},{-28,13},{-28,-13},
        {36,-28},{36,28},{-36,-28},{-36,28},{0,45},{0,-45},
        {46,0},{-46,0},{46,-34},{46,34},{-46,-34},{-46,34},{0,60},{0,-60}};
    record Dot(int x,int y,BlockPos from,BlockPos to){}
    private static class Badge {
        final int ax,ay;
        int x,y,half;
        String caption="";
        Badge(int a,int b){ax=a;ay=b;}
        void label(String text){
            caption=text;half=text.isEmpty()?8:10+(Minecraft.getInstance().font.width(text)+1)/2;
        }
        boolean contains(double a,double b){return Math.abs(x-a)<=half&&Math.abs(y-b)<=8;}
    }
    static final class Sign extends Badge {
        final List<Dot> dots=new ArrayList<>();
        final boolean up;
        final int target;
        static final int ARRIVE=1,DEPART=2;
        int flow;
        Sign(Dot first,int number){
            super(first.x,first.y);target=number;
            dots.add(first);up=first.to.getY()>first.from.getY();
        }
        boolean grouped(){
            return dots.size()>1&&dots.stream().anyMatch(d->d.from.distSqr(dots.getFirst().from)>16);
        }
        int radius(){return half;}
        void title(boolean space){
            if(grouped()){label(target+" +");return;}
            if(!space||flow==0){label(String.valueOf(target));return;}
            label(switch(flow){case ARRIVE->"С яруса "+target;case DEPART->"На ярус "+target;default->"Ярус "+target;});
        }
        String hint(){
            if(grouped())return "Ярус "+target+" · переходов рядом "+dots.size()+". Нажми, чтобы различить их";
            String where=switch(flow){
                case ARRIVE->"Ты пришёл с яруса "+target;
                case DEPART->"След уходит на ярус "+target;
                default->"Переход на ярус "+target;
            };
            return where+" · нажми, чтобы посмотреть";
        }
    }
    final List<Sign> signs=new ArrayList<>();
    private final List<Badge> placed=new ArrayList<>();
    private Badge start,gap;
    private boolean collides(int x,int y,int r){
        for(var sign:placed)if(Math.abs(sign.x-x)<r+sign.half+3&&Math.abs(sign.y-y)<19)return true;
        return false;
    }
    private void position(Chart c,Survey s,Badge sign){
        var player=Minecraft.getInstance().player;
        int a=c.sx(player.getX()),b=c.sy(player.getZ());
        int px=c.readableX(a,b),py=c.readableY(a,b);
        int best=Integer.MAX_VALUE,r=sign.half;
        for(int i=0;i<OFFSETS.length;i++){
            int dx=OFFSETS[i][0],u=sign.ax+dx+Integer.signum(dx)*(r-8),v=sign.ay+OFFSETS[i][1];
            u=Math.clamp(u,c.x+r+2,c.x+c.w-r-3);
            if(v<c.y+10||v+10>=c.y+c.h||collides(u,v,r))continue;
            if(Math.abs(u-sign.ax)<r+5&&Math.abs(v-sign.ay)<13)continue;
            if(Math.abs(u-px)<r+13&&Math.abs(v-py)<21)continue;
            if(u+r>c.x+c.w-31&&v<c.y+114||c.w>=202&&u-r<c.x+42&&v<c.y+58)continue;
            if(v<c.y+34&&Math.abs(u-c.x-c.w/2)<r+65||v<c.y+54&&u+r>c.x+c.w/2-65&&u-r<c.x+c.w/2+134)continue;
            int score=i;
            if(start!=null&&Math.abs(u-start.ax)<r+6&&Math.abs(v-start.ay)<16
                ||gap!=null&&Math.abs(u-gap.ax)<r+6&&Math.abs(v-gap.ay)<16)score+=140;
            for(var link:signs)if(Math.abs(u-link.ax)<r+4&&Math.abs(v-link.ay)<12){score+=110;break;}
            for(int j=-1;j<=1;j++){
                int block=c.blockX(u+j*(r-3));
                var foot=new BlockPos(block,c.level,c.blockZ(v));
                if(s.cells.containsKey(foot))score+=22;
                else if(s.cells.containsKey(new BlockPos(block,c.level,c.blockZ(v-10)))
                    ||s.cells.containsKey(new BlockPos(block,c.level,c.blockZ(v+10))))score+=16;
                else if(s.cells.containsKey(foot.above())||s.cells.containsKey(foot.below()))score+=8;
            }
            for(var p:s.notes.keySet())if(p.getY()==c.level&&Math.abs(c.sx(p.getX()+.5)-u)<r+6&&Math.abs(c.sy(p.getZ()+.5)-v)<14){
                score+=100;break;
            }
            if(score<best){best=score;sign.x=u;sign.y=v;}
            if(score==i)break;
        }
        if(best!=Integer.MAX_VALUE){placed.add(sign);return;}
        if(r>8){sign.label("");position(c,s,sign);}
        else sign.half=0;
    }
    private Badge endpoint(Chart c,PlanView view,BlockPos foot,String title){
        if(view.footLevel(foot)!=c.level)return null;
        int x=c.sx(foot.getX()+.5),y=c.sy(foot.getZ()+.5);
        if(!c.contains(x,y))return null;
        var mark=new Badge(x,y);mark.label(c.w>=220?title:"");return mark;
    }
    void layout(Chart c,Survey source,List<Integer> floors,FolioClient live){
        signs.clear();placed.clear();start=gap=null;
        if(source==null)return;
        var view=source.view();
        var plan=view.drawing;
        var flow=new HashMap<Survey.Link,Integer>();
        if(live!=null){
            // Only the first foot in the WHOLE chain is an origin. Floor changes are
            // attributed to actual surveyed links, never to matching projected positions.
            if(live.steps.size()>=2)start=endpoint(c,view,live.steps.getFirst(),live.cut?"Предел возврата":
                live.origin==Expedition.Origin.LIMIT?"Отрезок":"Начало");
            if(!live.faded.isEmpty())gap=endpoint(c,view,live.faded.getLast(),"");
            for(int i=1;i<live.steps.size()&&!plan.links.isEmpty();i++){
                var a=live.steps.get(i-1);var b=live.steps.get(i);
                int from=view.footLevel(a),to=view.footLevel(b);
                if(from==to||from!=c.level&&to!=c.level)continue;
                var low=view.project(Survey.band(from<to?a:b));
                var high=view.project(Survey.band(from<to?b:a));
                var edge=new Survey.Link(low,high);
                flow.merge(edge,to==c.level?Sign.ARRIVE:Sign.DEPART,(x,y)->x|y);
            }
        }
        for(var link:plan.links){
            var p=link.from().getY()==c.level?link.from():link.to().getY()==c.level?link.to():null;
            if(p==null)continue;
            int u=c.sx(p.getX()+.5),v=c.sy(p.getZ()+.5);
            if(!c.contains(u,v))continue;
            var dot=new Dot(u,v,p,link.other(p));
            Sign group=null;
            for(var sign:signs){
                var first=sign.dots.getFirst();
                if(first.to.getY()!=dot.to.getY())continue;
                if(first.from.distSqr(p)<=16||Math.hypot(u-first.x,v-first.y)<13){group=sign;break;}
            }
            if(group==null){
                group=new Sign(dot,floors.indexOf(dot.to.getY())+1);
                signs.add(group);
            }
            else if(group.dots.stream().noneMatch(d->d.from.equals(p)))group.dots.add(dot);
            group.flow|=flow.getOrDefault(link,0);
        }
        // Prefer the active route on a busy page. A badge that cannot fit leaves
        // its true anchor and remains available by hovering the ink itself.
        signs.sort((a,b)->Boolean.compare(b.flow!=0,a.flow!=0));
        if(start!=null)position(c,plan,start);
        if(gap!=null)position(c,plan,gap);
        for(var sign:signs){
            sign.title(c.w>=265&&signs.size()<=8);
            position(c,plan,sign);
        }
    }
    Sign hit(double x,double y,boolean anchor){
        for(var s:signs)if(s.half>0&&s.contains(x,y))return s;
        for(var s:signs)if(anchor||s.half==0)
            for(var d:s.dots)if(Math.hypot(x-d.x,y-d.y)<=4)return s;
        return null;
    }
    // Thin ticks distinguish a caption leader from the walkable, solid gold stroke.
    private static void leader(GuiGraphics g,int ax,int ay,Badge mark,int ink){
        double dx=mark.x-ax,dy=mark.y-ay,length=Math.hypot(dx,dy);
        for(int i=4;i<length-6;i+=5){
            double a=i/length,b=(i+2.6)/length;
            line(g,ax+a*dx,ay+a*dy,ax+b*dx,ay+b*dy,2.4f,0xbb112d39);
            line(g,ax+a*dx,ay+a*dy,ax+b*dx,ay+b*dy,1,ink);
        }
    }
    private static void tag(GuiGraphics g,Badge mark,int symbol,int ink,boolean hot){
        if(mark.half==0)return;
        int r=mark.half,x=mark.x-r,y=mark.y-8;
        BookArt.plate(g,x,y,2*r+1,17,hot?ink:0xf21a3440);
        icon(g,symbol,x+4,y+4,hot?DARK:ink);
        if(!mark.caption.isEmpty())text(g,Minecraft.getInstance().font,mark.caption,x+16,y+5,hot?DARK:WHITE);
    }
    private void endpoint(FolioScreen ui,Badge mark,boolean old){
        if(mark==null)return;
        var g=ui.g;int ink=old?CORAL:Blueprint.PATH;
        boolean hot=mark.half>0&&mark.contains(ui.mx,ui.my)||Math.hypot(ui.mx-mark.ax,ui.my-mark.ay)<5;
        if(mark.half>0)leader(g,mark.ax,mark.ay,mark,hot?ink:WHITE);
        circle(g,mark.ax,mark.ay,4,DARK);
        if(old)icon(g,BREAK,mark.ax-4,mark.ay-4,ink);
        else{circle(g,mark.ax,mark.ay,3,ink);circle(g,mark.ax,mark.ay,1,DARK);}
        tag(g,mark,old?BREAK:FLAG,ink,hot);
        String hint=old?ui.client.origin.reason+" · конец серого следа. Проверь этот участок сам":
            ui.client.cut?"После разрыва вернуться по следу можно только до флажка":
            ui.client.origin==Expedition.Origin.LIMIT?"Начало доступного отрезка · более ранние шаги стёрлись":
            "Начало следа · сюда ведёт золотая линия";
        if(hot)ui.tip=hint;
        if(mark.half>0)ui.hit(old?"breakPoint":"startPoint",mark.x-mark.half,mark.y-8,2*mark.half+1,17,hint,
            ()->ui.focusFoot(old));
    }
    void endpoints(FolioScreen ui){
        endpoint(ui,gap,true);endpoint(ui,start,false);
    }
    void draw(GuiGraphics g,Sign hot){
        for(var s:signs)for(var d:s.dots){
            int col=s==hot||s.flow!=0?Blueprint.PATH:MINT;
            if(s.half>0&&(d==s.dots.getFirst()||s==hot))leader(g,d.x,d.y,s,MINT);
            circle(g,d.x,d.y,2,DARK);circle(g,d.x,d.y,1,col);
        }
        for(var s:signs)tag(g,s,s.up?16:17,MINT,s==hot);
    }
    boolean pick(FolioScreen ui,double x,double y){
        var s=hit(x,y,ui.isLive());if(s==null)return false;
        Chart c=ui.cave;
        ui.follow=false;
        if(s.grouped()){
            int minX=Integer.MAX_VALUE,maxX=Integer.MIN_VALUE,minZ=minX,maxZ=maxX;
            for(var d:s.dots){
                minX=Math.min(minX,d.from.getX());maxX=Math.max(maxX,d.from.getX());
                minZ=Math.min(minZ,d.from.getZ());maxZ=Math.max(maxZ,d.from.getZ());
            }
            c.center((minX+maxX+1)*.5,(minZ+maxZ+1)*.5);
            c.scale=15;
            ui.here=null;ui.tell("Нажми на нужную стрелку · ярус "+s.target,false);
        }else{
            var at=s.dots.getFirst().to;
            c.level=at.getY();c.center(at.getX()+.5,at.getZ()+.5);
            ui.here=at;ui.noticeEnd=0;
        }
        signs.clear();
        return true;
    }
}
