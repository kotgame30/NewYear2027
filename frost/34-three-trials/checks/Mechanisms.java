package trace;
import java.util.*;

public final class Mechanisms {
    private static Set<Integer> reachable(int start, int[] moves, boolean pressure){
        Set<Integer> seen=new HashSet<>();
        ArrayDeque<Integer> q=new ArrayDeque<>();q.add(start);
        while(!q.isEmpty()){
            int i=q.remove();
            if(!seen.add(i)||i==(pressure?7:0))continue;
            for(int m:moves){
                int j=pressure?Headworks.rotate(i,m):Counterpoise.step(i,m);
                assert pressure?j>=0&&j<=7:j>=-3&&j<=3;
                q.add(j);
            }
        }
        return seen;
    }
    public static void main(String[] args){
        for(int i=0;i<8;i++){
            assert reachable(i,new int[]{-1,0,1},true).contains(7);
            for(int m=-1;m<=1;m++)assert Headworks.rotate(Headworks.rotate(i,m),m)==i;
        }
        assert !reachable(5,new int[]{-1,1},true).contains(7);
        int p=5;
        for(int m:new int[]{0,-1,1})p=Headworks.rotate(p,m);
        assert p==7;
        for(int i=-3;i<=3;i++)assert reachable(i,new int[]{-1,1},false).contains(0);
        int h=-1;
        for(int m:new int[]{-1,1,-1})h=Counterpoise.step(h,m);
        assert h==0&&Counterpoise.step(3,-1)==3&&Counterpoise.step(-1,1)==-1;
        var tiles=new HashSet<>();
        for(int i=0;i<6;i++){
            var at=Thaw.tile(i);
            assert tiles.add(at);
            if(i!=0)assert at.distManhattan(Thaw.tile(i-1))==3;
        }
    }
}
