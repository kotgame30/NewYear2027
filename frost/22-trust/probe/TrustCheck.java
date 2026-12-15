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
        int[] rank = {-1,1,0,2,2};
        for (int self=-1; self<=3; self++) for (int other=-1; other<=3; other++) {
            int expected = self>=1 && self<=2 && other>=1 && other<=2 ? pair[self-1][other-1] : 0;
            assert outcome(self,other)==expected;
        }
        for (int state=-1; state<=5; state++) {
            assert bonus(state)==(state==1 || state==2);
            if (state>=1 && state<=4) assert priority(state)==rank[state];
            for (int packet=-2; packet<=255; packet++) {
                boolean seal = (state==1 && packet==11) || (state==2 && packet==12);
                boolean pick = switch (state) {
                    case 1,2 -> packet==21 || packet==22 || packet==23;
                    case 3,4 -> packet==20;
                    default -> false;
                };
                assert confirm(state,packet)==seal;
                assert accept(state,packet)==pick;
            }
        }
        invalid(() -> order(new int[]{1,0},new Random(1)));
        invalid(() -> order(new int[]{1,5},new Random(1)));

        // Adjacent seats form pairs. A bit represents a betrayal by that seat.
        var rng = new Random(20270101);
        for (int mask=0; mask<64; mask++) {
            int[] results = new int[6];
            for (int seat=0; seat<6; seat++) {
                int self = (mask >> seat) & 1;
                int partner = (mask >> (seat ^ 1)) & 1;
                results[seat] = outcome(1+self,1+partner);
                assert results[seat]==pair[self][partner];
            }
            int[] original = results.clone();
            int[] positions = new int[6];
            for (int run=0; run<128; run++) {
                int[] queue = order(results,rng);
                assert Arrays.equals(results,original) && queue.length==6;
                int seen = 0, last = -1;
                for (int i=0; i<queue.length; i++) {
                    int seat = queue[i];
                    assert seat>=0 && seat<6 && (seen & (1<<seat))==0;
                    seen |= 1<<seat;
                    int current = rank[results[seat]];
                    assert current>=last : "Lower priority released first";
                    last = current;
                    positions[seat] |= 1<<i;
                }
                assert seen==63;
            }
            // Every tied seat must be able to reach every position in its group.
            for (int seat=0; seat<6; seat++) {
                int tied = 0;
                for (int result : results) if (rank[result]==rank[results[seat]]) tied++;
                assert Integer.bitCount(positions[seat])==tied : "Fixed tie order, mask "+mask;
            }
        }
    }

    private static void settings() {
        var defaults = parse(DEFAULTS);
        assert defaults.gap()==12 && defaults.shield()==300;
        assert defaults.trust().equals(List.of(new Supply("bread",6),new Supply("torch",12),new Supply("iron_ingot",2)));
        assert defaults.betray().equals(List.of(new Supply("bread",10),new Supply("torch",24),new Supply("iron_ingot",3)));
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
        System.out.println("FROST TRUST RULES PASS 64 combinations, four outcomes, 8192 queues, ties, packets and settings");
    }
}
