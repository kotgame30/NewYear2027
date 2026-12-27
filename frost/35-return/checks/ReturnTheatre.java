package fw.theatre;

import fw.trials.Rotation;
import java.util.*;

public class ReturnTheatre {
    public static void main(String[] args){
        Set<String> all=new HashSet<>();
        for(int run=1;run<=6;run++){
            String s=Rotation.score(run);
            assert all.add(s)&&s.length()==3;
            assert s.contains("0")&&s.contains("1")&&s.contains("2");
            int step=0;
            for(int i=0;i<3;i++){
                int key=s.charAt(i)-'0';
                for(int wrong=0;wrong<3;wrong++)
                    if(wrong!=key)assert Rotation.phrase(run,step,wrong)<=step;
                assert (step=Rotation.phrase(run,step,key))==i+1;
            }
            assert Rotation.phrase(run,3,0)==3;
        }
        for(int n=1;n<=2;n++){
            Set<Integer> cycles=new HashSet<>();
            for(int r=1;r<=4;r++){
                int c=LightCue.cycle(n,r);
                assert cycles.add(c);
                int[] counts=new int[5];
                for(int i=0;i<c;i++){
                    int step=LightCue.step(n,i,r);counts[step]++;
                    assert LightCue.step(n,i+c,r)==step;
                    assert LightCue.accepts(n,i,r)==(step==3);
                }
                assert counts[0]>0&&counts[0]==counts[1]&&counts[1]==counts[2];
                assert counts[3]==(n==1?22:18)&&counts[4]==12;
            }
        }
        int count=0,changed=0;
        for(CastTable cue:CastTable.load()){
            assert RoomFights.variation(cue,1).equals(cue);
            var marked=RoomFights.variation(cue,2);
            assert marked.key().equals(cue.key())&&marked.marks().size()==cue.marks().size();
            for(int i=0;i<cue.marks().size();i++){
                var a=cue.marks().get(i);var b=marked.marks().get(i);count++;
                assert a.delay()==b.delay()&&a.x()==b.x()&&a.z()==b.z();
                if(a.type()!=b.type()){
                    assert Set.of(a.type(),b.type()).equals(Set.of(RoomPlan.Type.RAG,RoomPlan.Type.THREAD));
                    changed++;
                }
            }
        }
        assert count==190&&changed>0;
        System.out.println("W11 theatre posts="+count+" changed="+changed);
    }
}
