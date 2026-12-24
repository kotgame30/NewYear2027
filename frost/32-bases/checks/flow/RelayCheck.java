package frostbases;

import java.util.*;
import shelterchecks.TrackCheck;

/** Verifies the two difficulties from visible tracks alone, without inspecting the generator's route. */
public final class RelayCheck {
    public static void main(String[] args) {
        Random random=new Random(12232027L);
        int fewest=99, most=0;
        for (int i=0;i<5000;i++) {
            long seed=random.nextLong();
            var plain=new Relay(new Random(seed),false,0);
            var heavy=new Relay(new Random(seed),true,0);
            var trained=new Relay(new Random(seed),true,99);
            if (plain.moves-heavy.moves!=3 || trained.moves-heavy.moves!=5 || plain.connected() ||
                    !Arrays.equals(plain.cells,heavy.cells)) throw new AssertionError("initial state "+i);
            int before=heavy.moves;
            if (heavy.turn(-1) || heavy.turn(12) || heavy.moves!=before) throw new AssertionError("bounds");
            var clicks=new TrackCheck().play(n->heavy.cells[n],heavy.moves);
            fewest=Math.min(fewest,clicks.size());
            most=Math.max(most,clicks.size());
            for (int k:clicks) if (heavy.turn(k)) break;
            if (!heavy.connected() || heavy.moves<0 || heavy.turns+heavy.moves!=before)
                throw new AssertionError("could not finish "+i);
        }
        System.out.println("PASS: 5000 powered and armoured lock pairs, clockwise routes "+fewest+".."+most);
    }
}
