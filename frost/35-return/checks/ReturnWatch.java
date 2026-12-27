package trace;

import fw.trials.Rotation;
import java.util.*;
import net.minecraft.core.BlockPos;

public class ReturnWatch {
    public static void main(String[] args){
        Set<BlockPos> starts=new HashSet<>();
        for(int run=1;run<=4;run++){
            Set<Integer> pipes=new HashSet<>(),brakes=new HashSet<>();
            pipes.add(Rotation.pressure(run));brakes.add(Rotation.offset(run));
            assert !pipes.contains(7)&&!brakes.contains(0);
            for(int t=0;t<6;t++){
                for(int state:List.copyOf(pipes))
                    for(int i=-1;i<=1;i++)pipes.add(Headworks.rotate(state,i));
                for(int state:List.copyOf(brakes))
                    for(int side:new int[]{-1,1})brakes.add(Counterpoise.step(state,side));
            }
            assert pipes.contains(7)&&brakes.contains(0);
            assert starts.add(Thaw.tile(0,run));
            var center=Thaw.tile(5,1);
            Set<BlockPos> distinct=new HashSet<>();
            for(int i=0;i<6;i++){
                var pos=Thaw.tile(i,run);
                assert distinct.add(pos)&&pos.getY()==center.getY();
                assert Math.abs(pos.getX()-center.getX())<=3&&Math.abs(pos.getZ()-center.getZ())<=3;
                if(i!=0)assert pos.distManhattan(Thaw.tile(i-1,run))==3;
                assert pos.equals(center)==(i==5);
            }
        }
    }
}
