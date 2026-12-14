package groundwork;

import java.util.*;
import java.util.function.ToIntFunction;

public final class LuckyTableTest {
    private static final String P = "lucky.outcome.";
    private static final String BASE = "1,1,1|any|none|-|0-0|0|no";
    private static int size(String id) { return id.equals("sample:part") ? 16 : 0; }

    private static void invalid(String row) {
        Properties p = new Properties();
        p.setProperty(P + "default", BASE);
        p.setProperty(P + "bad", row);
        try {
            LuckyTable.load(p, LuckyTableTest::size);
            throw new AssertionError("Unexpectedly accepted " + row);
        } catch (IllegalArgumentException ex) {
            assert ex.getMessage().contains(P + "bad");
        }
    }

    private static Map<String,Integer> counts(LuckyTable table, int tier, boolean wild, boolean sky,
                                              int used, int expectedTotal) {
        Map<String,Integer> counts = new TreeMap<>();
        ToIntFunction<String> history = key -> key.equals("rare") ? used : 0;
        for (int i = 0; i < expectedTotal; i++) {
            int ticket = i;
            var row = table.pick(tier, wild, sky, history, bound -> {
                assert bound == expectedTotal : bound;
                return ticket;
            });
            counts.merge(row.id(), 1, Integer::sum);
        }
        return counts;
    }

    public static void main(String[] args) throws Exception {
        if (!LuckyTableTest.class.desiredAssertionStatus()) throw new AssertionError("Run with -ea");
        Properties p = new Properties();
        p.setProperty(P + "default", BASE);
        p.setProperty(P + "rare", "1,3,0|wild|echo|sample:part|2-16|2|yes");
        p.setProperty(P + "dry", "0,0,5|covered|steps|-|0-0|0|no");
        p.setProperty(P + "rain", "1,0,0|sky|frost|-|0-0|0|no");
        p.setProperty(P + "home", "0,1,0|original|choir|-|0-0|0|no");
        p.setProperty(P + "removed", "off");
        var table = LuckyTable.load(p, LuckyTableTest::size);
        assert table.rows().size() == 5;
        assert counts(table,0,true,true,0,3).equals(Map.of("default",1,"rare",1,"rain",1));
        assert counts(table,1,false,true,0,2).equals(Map.of("default",1,"home",1));
        assert counts(table,1,true,true,1,4).equals(Map.of("default",1,"rare",3));
        assert counts(table,1,true,true,2,1).equals(Map.of("default",1));
        assert counts(table,2,true,false,0,6).equals(Map.of("default",1,"dry",5));
        assert counts(table,2,true,true,0,1).equals(Map.of("default",1));
        var rare = table.rows().stream().filter(r -> r.id().equals("rare")).findFirst().orElseThrow();
        assert rare.bonus() && rare.min()==2 && rare.max()==16 && rare.effect()==LuckyTable.Effect.ECHO;
        assert rare.items().equals(List.of("sample:part"));
        for (String invalid : List.of("random", "-1,1,1", "1,2", "10001,0,0"))
            invalid(BASE.replace("1,1,1",invalid));
        invalid(BASE.replace("any","typo"));
        invalid(BASE.replace("none","unknown"));
        invalid(BASE.replace("0-0","1-1"));
        invalid(BASE.replace("|no","|maybe"));
        invalid("1,1,1|any|none|absent:part|1-1|0|yes");
        invalid("1,1,1|any|none|sample:part|2-1|0|yes");
        invalid("1,1,1|any|none|sample:part|1-17|0|yes");
        for (String broken : List.of("off", BASE.replace("any","wild"), BASE.replace("1,1,1","1,0,1"),
                                     BASE.replace("|0|no","|1|no"))) {
            p.setProperty(P + "default",broken);
            try {
                LuckyTable.load(p, LuckyTableTest::size);
                throw new AssertionError("Missing fallback accepted");
            } catch (IllegalArgumentException expected) {
                assert expected.getMessage().contains("Missing unlimited");
            }
        }
        System.out.println("LUCKY TABLE PASS weights, locations, cap, fallback, ids, stack limits and invalid rows");
    }
}
