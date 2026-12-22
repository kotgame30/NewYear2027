package privateatlas;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import static privateatlas.Stationery.*;

/** The coloured dots are survey points. Keep the clickable signs off the trail wherever possible.
 * A group can only refer to one direction, and never creates new links between floors. */
final class Crossings {
    private static final int MINT=0xff93d8b2;
    private static final int[][] OFFSETS={{16,0},{-16,0},{0,-16},{0,16},{13,-13},{-13,-13},{13,13},{-13,13},
        {23,0},{-23,0},{0,-23},{0,23},{19,-19},{-19,-19},{19,19},{-19,19},
        {30,0},{-30,0},{0,-30},{0,30},{28,13},{28,-13},{-28,13},{-28,-13}};
    record Dot(int x,int y,BlockPos from,BlockPos to){}
    static final class Sign {
        final List<Dot> dots=new ArrayList<>();
        final boolean up;
        int x,y;
        Sign(Dot first){
            dots.add(first);up=first.to.getY()>first.from.getY();
        }
        boolean grouped(){return dots.size()>1;}
        int radius(){return grouped()?13:8;}
        String hint(){
            if(grouped())return (up?"Вверх":"Вниз")+" · переходов "+dots.size()+". Нажми, чтобы приблизить";
            return up?"Перейти на ярус выше":"Перейти на ярус ниже";
        }
    }
    final List<Sign> signs=new ArrayList<>();
    private boolean collides(int x,int y,int r,Sign self){
        for(var sign:signs){
            if(sign==self)break;
            if(Math.abs(sign.x-x)<r+sign.radius()+1&&Math.abs(sign.y-y)<17)return true;
        }
        return false;
    }
    private void position(Chart c,Survey s,Sign sign){
        var player=Minecraft.getInstance().player;
        int px=c.sx(player.getX()),py=c.sy(player.getZ());
        int best=Integer.MAX_VALUE,r=sign.radius();
        var home=sign.dots.getFirst();
        sign.x=home.x;sign.y=home.y;
        for(int i=0;i<OFFSETS.length;i++){
            int u=home.x+OFFSETS[i][0],v=home.y+OFFSETS[i][1];
            if(u<c.x+r||u+r>=c.x+c.w||v<c.y+9||v+9>=c.y+c.h)continue;
            int score=i;
            if(collides(u,v,r,sign))score+=500;
            if(Math.abs(u-px)<r+11&&Math.abs(v-py)<20)score+=160;
            if(v<c.y+32||v>c.y+c.h-32||u>c.x+c.w-39&&v<c.y+73)score+=80;
            // A narrow passage sometimes flickers between two bands. Keep both sets of dots clear.
            for(var dot:sign.dots)if(Math.abs(u-dot.x)<r+4&&Math.abs(v-dot.y)<12){score+=110;break;}
            for(int j=-1;j<=1;j++){
                var foot=new BlockPos(c.blockX(u+j*(r-3)),c.level,c.blockZ(v));
                if(s.cells.containsKey(foot))score+=25;
                else if(s.cells.containsKey(foot.above())||s.cells.containsKey(foot.below()))score+=13;
            }
            for(var p:s.notes.keySet())if(p.getY()==c.level&&Math.abs(c.sx(p.getX()+.5)-u)<r+6&&Math.abs(c.sy(p.getZ()+.5)-v)<14){
                score+=100;break;
            }
            if(score<best){best=score;sign.x=u;sign.y=v;}
            if(score==i)break;
        }
    }
    void layout(Chart c,Survey plan){
        signs.clear();if(plan==null)return;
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
                if(first.from.equals(p)||Math.hypot(u-first.x,v-first.y)<13){group=sign;break;}
            }
            if(group==null)signs.add(new Sign(dot));
            else if(group.dots.stream().noneMatch(d->d.from.equals(p)))group.dots.add(dot);
        }
        for(var sign:signs)position(c,plan,sign);
    }
    Sign hit(double x,double y){
        for(var s:signs)if(Math.abs(s.x-x)<=s.radius()&&Math.abs(s.y-y)<=8)return s;
        return null;
    }
    void draw(GuiGraphics g,Sign hot){
        for(var s:signs)for(var d:s.dots){
            int col=s==hot?GOLD:MINT;
            if(d==s.dots.getFirst()||s==hot){
                line(g,d.x,d.y,s.x,s.y,2.4f,0xdd112d39);
                line(g,d.x,d.y,s.x,s.y,1,col);
            }
            circle(g,d.x,d.y,2,DARK);circle(g,d.x,d.y,1,col);
        }
        for(var s:signs){
            int ink=s==hot?GOLD:MINT;
            if(s.grouped()){
                BookArt.plate(g,s.x-13,s.y-8,27,17,ink);
                icon(g,s.up?16:17,s.x-10,s.y-4,DARK);
                center(g,Minecraft.getInstance().font,s.dots.size()<=99?""+s.dots.size():"+",s.x+6,s.y-3,DARK);
            }else{
                BookArt.stud(g,s.x,s.y,s==hot?8:7);
                icon(g,s.up?16:17,s.x-4,s.y-4,DARK);
            }
        }
    }
    boolean pick(FolioScreen ui,double x,double y){
        var s=hit(x,y);if(s==null)return false;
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
            ui.here=null;ui.tell("Выбери стрелку перехода",false);
        }else{
            var at=s.dots.getFirst().to;
            c.level=at.getY();c.center(at.getX()+.5,at.getZ()+.5);
            ui.here=at;
        }
        signs.clear();
        return true;
    }
}
