package groundwork;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import java.util.UUID;
import static groundwork.SignalRound.*;
import static groundwork.SignalRound.Result.WAIT;
import static groundwork.SignalRound.Result.TIMEOUT;

public final class SignalCheck {
    private static final Candidate A = new Candidate(new UUID(0,2),Zone.CENTRE);
    private static final Candidate B = new Candidate(new UUID(0,3),Zone.RING);
    private static final Candidate C = new Candidate(new UUID(0,1),Zone.CENTRE);
    private static final Candidate D = new Candidate(new UUID(0,4),Zone.RING);

    private static void waitTicks(SignalRound game,int n,Candidate... players) {
        for(int i=0;i<n;i++) assert game.step(List.of(players))==WAIT;
    }

    private static void weights(String[] args) throws Exception {
        Properties p=new Properties();
        // Install 0.8.7 over a pre-existing, complete 0.8.6 configuration.
        for (String file:args) try(var reader=Files.newBufferedReader(Path.of(file))) { p.load(reader); }
        var table=LuckyTable.load(p,id->64);
        assert table.rows().size()==11;
        for(int tier=0;tier<3;tier++) for(boolean wild:List.of(false,true))
            for(boolean sky:List.of(false,true)) for(boolean capped:List.of(false,true)) {
                int expected=tier==1?8:6;
                int total=100+expected-(capped?new int[]{2,1,4}[tier]:0);
                int hits=0;
                for(int i=0;i<total;i++) {
                    int ticket=i;
                    var row=table.pick(tier,wild,sky,id->capped?6:0,bound->{assert bound==total;return ticket;});
                    if(row.effect()==LuckyTable.Effect.SIGNAL) {
                        assert row.id().equals("signal") && row.items().isEmpty() && !row.bonus();
                        hits++;
                    }
                }
                assert hits==expected;
            }
        p.setProperty("lucky.outcome.signal","off");
        assert LuckyTable.load(p,id->64).rows().size()==10;
    }

    public static void main(String[] args) throws Exception {
        if(!SignalCheck.class.desiredAssertionStatus())throw new AssertionError("Need -ea");
        weights(args);
        assert zone(4,3)==Zone.CENTRE && zone(4.01,0)==Zone.OUTSIDE;
        assert zone(15.99,0)==Zone.OUTSIDE && zone(16,-3)==Zone.RING;
        assert zone(64,0)==Zone.RING && zone(64.01,0)==Zone.OUTSIDE && zone(22,-3.01)==Zone.OUTSIDE;

        // Test every possible response delay, including the solo/pair tie.
        for(int delay=0;delay<=SOLO;delay++) {
            var game=new SignalRound();
            int end=Math.min(delay+PAIR,SOLO);
            for(int t=1;t<=end;t++) {
                var result=game.step(t<=delay?List.of(A):List.of(A,B));
                assert result==(t<end?WAIT:delay+PAIR<=SOLO?Result.PAIR:Result.SOLO);
            }
            try { game.step(List.of(A,B)); throw new AssertionError("duplicate resolution"); }
            catch(IllegalStateException expected) {}
        }

        var game=new SignalRound();
        waitTicks(game,PAIR-1,A,B);
        waitTicks(game,1,C,B);
        assert game.pair()==1 && game.solo()==1;
        waitTicks(game,1,C,D);
        assert game.pair()==1 && game.solo()==2;
        waitTicks(game,1,D);
        assert game.pair()==0 && game.solo()==0;
        waitTicks(game,1,A,D);
        waitTicks(game,PAIR-2,A,C,B,D);
        assert game.caller().equals(A.id()) && game.answer().equals(D.id());
        assert game.step(List.of(A,C,D))==Result.PAIR;
        var timeout=new SignalRound();
        waitTicks(timeout,TIME-1,B,D);
        assert timeout.step(List.of(A,B))==TIMEOUT;
        var last=new SignalRound();
        waitTicks(last,TIME-PAIR);
        waitTicks(last,PAIR-1,C,A,D,B);
        assert last.caller().equals(C.id()) && last.answer().equals(B.id());
        assert last.step(List.of(A,C,B,D))==Result.PAIR;
        System.out.println("FROST SIGNAL RULES PASS old settings, 24 weight tables, opt-out, boundaries, 81 timing cases, turnover, ties and timeout");
    }
}
