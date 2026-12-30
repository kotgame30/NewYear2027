package groundwork;

import java.util.Arrays;
import java.util.List;
import java.util.Random;
import static groundwork.TrustRules.*;

/** Pure server rules. Does not simulate inventories, sockets or the world journal. */
public final class TrustCheck {
    private static void invalid(Runnable attempt) {
        try {
            attempt.run();
            throw new AssertionError("Invalid input accepted");
        } catch (IllegalArgumentException expected) {}
    }

    private static void choices() {
        // The numeric results are also part of the client/server contract.
        int[][] pair = {{1,3},{2,4}};
        for(int self=-1;self<=3;self++)for(int other=-1;other<=3;other++){
            int expected=self>=1&&self<=2&&other>=1&&other<=2?pair[self-1][other-1]:0;
            assert outcome(self,other)==expected;
        }
        for(int state=-1;state<=5;state++)for(int packet=-2;packet<=255;packet++){
            assert accept(state,packet)==(state==4?packet==20:state>=1&&state<=3&&packet>=21&&packet<=23);
        }
        var plan=parse(DEFAULTS);
        for(int i=0;i<3;i++){
            int pairSize=supply(plan,MUTUAL,0,i).count(), small=supply(plan,DECEIVED,0,i).count();
            int soon=supply(plan,TAKES,0,i).count(), late=supply(plan,TAKES,2,i).count();
            assert soon>small && soon<pairSize && late>pairSize && late<pairSize*2;
            assert small>0; // Staying is strictly better when the other handle is turned.
            assert !supply(plan,MUTUAL,0,i).id().contains("iron");
        }
        var rng=new Random(50112);
        for(int i=0;i<1000;i++){
            int end=latch(rng);
            assert end>=FIRST&&end<=LAST;
            assert !canBegin(-1,end)&&!canBegin(end,end)&&!canFinish(CLOCK-1,end);
            assert !canFinish(HOLD-1,end)&&canFinish(HOLD,end);
            assert tier(HOLD)==0&&tier(LAST)==2;
            assert !canFinish(end+1,end)&&canFinish(end,end);
        }
        int success=0;
        for(int shut=FIRST;shut<=LAST;shut++){
            if(canFinish(43*20,shut))success++;
            assert !canFinish(59*20,shut);
            for(int mask=0;mask<64;mask++){
                for(int seat=0;seat<6;seat++){
                    int self=choice((mask&(1<<seat))!=0?HOLD:0,shut);
                    int partner=choice((mask&(1<<(seat^1)))!=0?HOLD:0,shut);
                    assert outcome(self,partner)==pair[(mask>>seat)&1][(mask>>(seat^1))&1];
                }
            }
        }
        assert success>0&&success<LAST-FIRST+1;
    }

    private static void settings() {
        var defaults = parse(DEFAULTS);
        assert defaults.gap()==20 && defaults.shield()==300;
        assert defaults.trust().equals(List.of(new Supply("bread",4),new Supply("torch",10),new Supply("copper_ingot",4)));
        assert defaults.betray().equals(List.of(new Supply("bread",5),new Supply("torch",14),new Supply("copper_ingot",5)));
        String low = """
            exit.seconds=3
            protection.seconds=1
            trust=leather:1, oak_log:1, coal:1
            betray=leather:8, oak_log:16, coal:12
            """;
        assert parse(low).trust().get(0).count()==1;
        var high = parse(low.replace("exit.seconds=3","exit.seconds=120")
            .replace("protection.seconds=1","protection.seconds=3600"));
        assert high.gap()==120 && high.shield()==3600;
        for (String bad : List.of("2","121","-1","3.5","", "2147483648"))
            invalid(() -> parse(low.replace("exit.seconds=3","exit.seconds="+bad)));
        for (String bad : List.of("0","3601","-1","none"))
            invalid(() -> parse(low.replace("protection.seconds=1","protection.seconds="+bad)));
        invalid(() -> parse(low+"unknown=1\n"));
        invalid(() -> parse(low.replace("exit.seconds=3","")));
        invalid(() -> parse(low.replace("leather","diamond")));
        invalid(() -> parse(low.replace("leather","coal")));
        invalid(() -> parse(low.replace("leather:1","leather:0")));
        invalid(() -> parse(low.replace("leather:1","leather:8")));
        invalid(() -> parse(low.replace("leather:8","leather:9")));
        invalid(() -> parse(low.replace("leather:8","string:8")));
        invalid(() -> parse(low.replace("leather:1","leather:1:2")));
        invalid(() -> parse(low.replace("coal:12","coal:12,")));
        invalid(() -> parse(low.replace(", coal:1\n","\n")));
        invalid(() -> parse(low.replace("coal:12","coal:12,string:4")));
    }

    public static void main(String[] args) {
        if (!TrustCheck.class.desiredAssertionStatus()) throw new AssertionError("Need -ea");
        choices();
        settings();
        System.out.println("FROST TRUST RULES PASS 64 combinations, four outcomes, 421 latches, timing, packets and settings");
    }
}
