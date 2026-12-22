package privateatlas;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import static privateatlas.Folio.*;
import static privateatlas.Transfers.check;

/** The cursor is local to the visible leg. Distance alone never selects a
 * subsequent occurrence of the same point or a different floor. */
final class Guide {
    Trail leg;
    int cursor,dir;
    private int lastCue=-1,away;
    void begin(Route route,boolean reverse,int start){
        leg=route.sealed()?route.course().leg(route.stage()):route.course();
        dir=reverse&&!route.sealed()?-1:1;
        cursor=route.sealed()?0:start>=0?Math.min(leg.last(),start):dir<0?leg.last():0;
        lastCue=-1;away=0;
    }
    void adjust(int delta,boolean sealed){
        check(leg!=null&&leg.size()>0,"Сначала выбери путь");
        check(!sealed||delta<0,"Войди в отмеченное место, чтобы открыть печать");
        int stride=dir*Integer.signum(delta);
        if((delta==2||delta== -2)&&!sealed){
            var stop=stride>0?leg.signs.higherKey(cursor):leg.signs.lowerKey(cursor);
            cursor=stop==null?(stride>0?leg.last():0):stop;
        }else cursor=Math.clamp(cursor+stride,0,leg.last());
        lastCue=-1;
    }
    private boolean at(ServerPlayer p,int i){
        var b=leg.point(i);
        double dx=p.getX()-b.getX()-.5,dz=p.getZ()-b.getZ()-.5;
        double dy=p.getY()-b.getY();
        double radius=i==0||i==leg.last()||leg.signs.containsKey(i)?.93:1.13;
        return dx*dx+dz*dz<=radius*radius&&dy>-.85&&dy<(!p.onGround()&&!p.isInWater()?1.8:1.0);
    }
    /** Allow a few more steps on a straight after a real deviation, e.g. a
     * sprint on half slabs. Never skip an instruction, turn, gap or junction. */
    private boolean catchesUp(ServerPlayer p){
        var root=leg.point(cursor);
        for(int step=1;step<=(away>=14?10:2);step++){
            int j=cursor+dir*step,old=j-dir;
            if(j<0||j>=leg.size()||leg.signs.containsKey(old)||old==0||old==leg.last())return false;
            if(leg.steps.get(Math.max(old,j)).uncertain())return false;
            var a=leg.point(old-dir);var b=leg.point(old);var c=leg.point(j);
            if(b.getX()-a.getX()!=c.getX()-b.getX()||b.getZ()-a.getZ()!=c.getZ()-b.getZ()
                ||Math.abs(root.getY()-c.getY())>1)return false;
            if(at(p,j)){cursor=j;return true;}
        }
        return false;
    }
    record Result(boolean moved,boolean done,Trail.Sign sign){}
    private static final Result WAIT=new Result(false,false,null);
    Result advance(ServerPlayer p){
        if(!at(p,cursor)&&!catchesUp(p)){away=Math.min(20,away+1);return WAIT;}
        away=0;
        var sign=cursor==lastCue?null:leg.signs.get(cursor);lastCue=cursor;
        int next=cursor+dir;
        if(next<0||next>=leg.size())return new Result(true,true,sign);
        cursor=next;return new Result(true,false,sign);
    }
    static int nextBend(Trail path,int cursor,int dir){
        int end=dir<0?0:path.last();
        for(int i=cursor;i!=end&&Math.abs(i-cursor)<12;i+=dir){
            if(path.signs.containsKey(i)||path.steps.get(Math.max(i,i+dir)).uncertain())return i;
            if(i==0||i==path.last())continue;
            var a=path.point(i-dir);var b=path.point(i);var c=path.point(i+dir);
            if(c.getX()-b.getX()!=b.getX()-a.getX()||c.getZ()-b.getZ()!=b.getZ()-a.getZ())return i;
        }
        return Math.clamp(cursor+12*dir,0,path.last());
    }
    static String turn(Trail path,int i,int dir){
        if(i==0||i==path.last())return i==(dir<0?0:path.last())?"Конец пути":"К началу";
        var a=path.point(i-dir);var b=path.point(i);var c=path.point(i+dir);
        int cross=(b.getX()-a.getX())*(c.getZ()-b.getZ())-(b.getZ()-a.getZ())*(c.getX()-b.getX());
        if(cross==0&&a.getX()==c.getX()&&a.getZ()==c.getZ()&&!a.equals(b))return "Обратно";
        return cross>0?"Направо":cross<0?"Налево":"Прямо";
    }
}
