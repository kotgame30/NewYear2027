package fw.lynxlab;

import java.util.ArrayList;
import java.util.Random;

/** One booking stream per target, independent of how often the AI retries. */
public final class BeatsSmoke {
    public static void main(String[] args){
        var a=new WatchOrder.Beats();
        var b=new WatchOrder.Beats();
        assert a.book(3,21);
        assert !a.book(4,20);
        assert !a.book(4,9);
        assert a.book(4,8);
        assert b.book(4,20);
        assert a.book(15,21);
        assert !a.book(25,2);
        assert a.book(48,1);
        var random=new Random(3194);
        int booked=0;
        for(int i=0;i<48;i++){
            var model=new ArrayList<Long>();
            var beats=new WatchOrder.Beats();
            for(long t=1000;t<3100;t++){
                final long now=t;
                model.removeIf(hit->hit<=now-12);
                for(int actor=0;actor<3;actor++){
                    int lead=1+random.nextInt(67);
                    boolean expected=model.stream().allMatch(hit->Math.abs(hit-now-lead)>=12);
                    boolean actual=beats.book(now,lead);
                    assert expected==actual;
                    if(actual){model.add(now+lead);booked++;}
                }
            }
        }
        assert LeadPatrol.ahead(.01,-.01,0,1);
        assert LeadPatrol.ahead(0,2,0,1);
        assert LeadPatrol.ahead(-1,1,0,1);
        assert !LeadPatrol.ahead(1,0,0,1);
        assert !LeadPatrol.ahead(0,-2,0,1);
        assert !LeadPatrol.ahead(1,.27,0,1);
        assert LeadPatrol.ahead(1,.32,0,1);
        System.out.println("PASS: "+booked+" spaced impacts, two targets and shield flank");
    }
}
