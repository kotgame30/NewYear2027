package frostwar.table;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class ShelterTest {
    private static final List<String> NAMES = List.of("А", "Б", "В", "Г", "Д", "Е");

    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }

    private static Shelter atVote(long seed) {
        Shelter r = new Shelter(NAMES, seed);
        for (int i = 0; i < 6; i++) r.advance();
        check(r.view(0).heading().contains("Выбор вахты"));
        return r;
    }

    private static void cast(Shelter r, int seat, int mask) {
        for (int i = 0; i < 6; i++) if ((mask & (1 << i)) != 0)
            check(r.choose(seat, "vote_" + i));
    }

    private static void checkPrivacy(Shelter r) {
        String common = r.view(0).publicText();
        for (int i = 0; i < 6; i++) {
            Round.View v = r.view(i);
            check(v.publicText().equals(common));
            check(v.options().size() <= 8);
            for (Round.Option op : v.options()) check(op.key().matches("[a-z0-9_]{1,28}"));
        }
    }

    private static void scenarios() {
        Set<String> conditions = new HashSet<>();
        for (int seed = 0; seed < 100; seed++) {
            int wins = 0, union = 0, intersection = 63;
            for (int team = 0; team < 64; team++) if (Integer.bitCount(team) == 3) {
                Shelter r = atVote(seed);
                conditions.add(r.view(0).publicText().split("\n")[1]);
                cast(r, 0, team);
                check(!r.finished());
                r.advance();
                check(r.finished() && r.seconds() == 0);
                if (r.view(0).publicText().contains("Победители")) {
                    union |= team;
                    intersection &= team;
                    wins++;
                }
            }
            check(wins == 6 && union == 63 && intersection == 0);
        }
        check(conditions.size() == 6);
    }

    private static void ties() {
        Shelter r = atVote(3);
        cast(r, 0, 7);
        cast(r, 1, 11);
        r.advance();
        check(r.view(0).options().size() == 2 && !r.choose(0, "vote_0"));
        cast(r, 2, 8);
        r.advance();
        check(r.finished() && r.view(0).publicText().startsWith("Избраны А, Б, Г."));
        r = new Shelter(NAMES, 5);
        r.advance();
        r.advance();
        cast(r, 0, 56);
        for (int i = 0; i < 4; i++) r.advance();
        cast(r, 0, 7);
        cast(r, 1, 56);
        r.advance();
        check(!r.finished() && r.view(0).options().size() == 6);
        cast(r, 0, 7);
        cast(r, 1, 56);
        r.advance();
        check(r.finished() && r.view(0).publicText().startsWith("Избраны Г, Д, Е."));
    }

    public static void main(String[] args) {
        Shelter r = new Shelter(NAMES, 97);
        check(!r.choose(0, "radio") && !r.choose(-1, null));
        int duration = 0;
        for (int i = 0; i < 7; i++) {
            checkPrivacy(r);
            duration += r.seconds();
            Round.View before = r.view(1);
            if (i == 1 || i == 4) {
                check(!r.choose(0, "vote_3") && !r.choose(0, "radio ") && !r.choose(6, "radio"));
                check(r.choose(0, "filter") && r.choose(0, "generator"));
            }
            if (i == 2 || i == 5) check(before.publicText().contains("(генератор)"));
            if (i == 5) cast(r, 0, 2);
            if (i == 6) {
                check(before.publicText().contains("Б (0)") && before.publicText().contains(" + "));
                cast(r, 0, 7);
                check(!r.choose(0, "vote_4"));
                check(r.choose(0, "vote_2")); // Incomplete ballot is ignored.
            }
            check(before.equals(r.view(1)));
            checkPrivacy(r);
            r.advance();
        }
        check(duration >= 720 && duration <= 1200 && r.finished());
        check(r.view(0).publicText().contains("не избрана"));
        Round.View end = r.view(0);
        r.advance();
        check(r.view(0).equals(end) && !r.choose(0, "vote_0"));
        ties();
        scenarios();
        System.out.println("ShelterTest OK");
    }
}
