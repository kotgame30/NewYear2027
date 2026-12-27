package fw.ll;

import fw.trials.Rotation;
import java.util.*;

public class ReturnGlass {
    public static void main(String[] args){
        Set<Integer> speeds=new HashSet<>(),starts=new HashSet<>();
        for(int run=1;run<=4;run++){
            int t=SteamLine.travel(run);
            assert speeds.add(t);
            int last=0,window=0;
            for(int left=t+140;left>0;left--){
                int stage=SteamLine.stage(left,run);
                assert stage>=last&&stage<=last+1;
                last=stage;
                if(SteamLine.receive(left)){
                    window++;
                    assert last==7;
                }
            }
            assert window==140&&!SteamLine.receive(0)&&SteamLine.stage(0,run)==0;
            int a=Rotation.lens(run,1),b=Rotation.lens(run,2);
            assert starts.add(4*a+b);
            // The rear pivot rolls the near holder back one position.
            // No initial preset is solved. Up to three turns per pivot suffice.
            int far=Math.floorMod(3-b,4),near=Math.floorMod(2-a+far,4);
            assert far+near>0&&far+near<=6;
            assert (b+far)%4==3&&Math.floorMod(a+near-far,4)==2;
        }
    }
}
