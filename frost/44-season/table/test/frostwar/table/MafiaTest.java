package frostwar.table;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public final class MafiaTest {
    private static final List<String> NAMES = List.of("Ali", "Bo", "Cris", "Dan", "Eva", "Fox");

    private static void check(boolean b) {
        if (!b) throw new AssertionError();
    }

    private static Mafia table() { return new Mafia(NAMES, 324L); }

    private static int role(Mafia m, String name) {
        for (int i = 0; i < 6; i++)
            if (m.view(i).privateText().startsWith("Вы — " + name + ".")) return i;
        throw new AssertionError(name);
    }

    private static void pick(Mafia m, int from, int to) {
        check(m.choose(from, "p" + to));
    }

    private static void court(Mafia m) {
        m.advance();
        m.advance();
        check(m.view(0).heading().contains("Суд"));
    }

    private static void privacyAndWin() {
        Mafia m = table();
        int k = role(m, "мафия"), d = role(m, "врач"), c = role(m, "сыщик");
        check(d != c && c != k && d != k);
        check(!m.choose(-1, "pass") && !m.choose(6, "pass") && !m.choose(d, null));
        check(!m.choose(c, "p" + c) && !m.choose(d, "p7"));
        var before = m.view(k);
        pick(m, d, k);
        pick(m, d, c);
        check(m.view(k).equals(before));
        m.advance();
        check(m.view(k).publicText().contains(NAMES.get(d) + " → " + NAMES.get(c)));
        check(!m.choose(d, "p" + c));
        m.advance();
        for (int i = 0; i < 6; i++) if (i != k) pick(m, i, k);
        check(!m.finished());
        m.advance();
        check(m.finished() && m.view(k).publicText().contains("Город победил"));
        var end = m.view(d);
        m.advance();
        check(m.seconds() == 0 && m.view(d).equals(end) && !m.choose(d, "pass"));
    }

    private static void tieAndProtection() {
        Mafia m = table();
        int k = role(m, "мафия"), d = role(m, "врач"), c = role(m, "сыщик");
        court(m);
        pick(m, k, d);
        pick(m, d, k);
        m.advance();
        check(m.view(k).heading().contains("Второй тур"));
        check(!m.choose(k, "p" + c));
        pick(m, k, d);
        pick(m, d, k);
        m.advance();
        for (int night = 1; night <= 3; night++) {
            check(m.view(k).heading().contains("Ночь"));
            var before = m.view(d);
            pick(m, k, d);
            pick(m, c, k);
            check(m.view(d).equals(before));
            if (night < 3) pick(m, d, d);
            else check(m.view(d).options().isEmpty());
            m.advance();
            check(m.view(c).privateText().contains("Среди них мафия"));
            check(!m.view(k).publicText().contains("Среди них мафия"));
            if (night < 3) {
                check(m.view(d).publicText().contains("без жертв"));
                court(m);
                m.advance();
            }
        }
        check(m.view(d).privateText().contains("выбыли"));
    }

    private static void ghosts() {
        Mafia m = table();
        int d = role(m, "врач"), c = role(m, "сыщик"), k = role(m, "мафия");
        court(m);
        for (int i = 0; i < 6; i++) if (i != d) pick(m, i, d);
        m.advance();
        pick(m, d, c); // A dead doctor's prediction must never protect the target.
        pick(m, k, c);
        m.advance();
        check(m.view(c).privateText().contains("выбыли"));
        court(m);
        check(!m.choose(d, "p" + k));
        pick(m, c, k); // A first prediction during a ballot is not a vote.
        m.advance();
        check(m.view(k).heading().contains("Ночь"));
        check(!m.view(k).publicText().contains(NAMES.get(c) + " →"));
        for (int i = 0; i < 6 && !m.finished(); i++) {
            if (i == d || i == c || i == k) continue;
            pick(m, k, i);
            m.advance();
            if (!m.finished()) { court(m); m.advance(); }
        }
        check(m.finished() && m.view(k).publicText().contains("двое"));
        check(m.view(c).privateText().contains("Верно"));
    }

    private static void boundedGames() {
        Random random = new Random(11);
        for (long seed = 0; seed < 100; seed++) {
            Mafia m = new Mafia(NAMES, seed);
            var original = new ArrayList<Round.View>();
            for (int i = 0; i < 6; i++) original.add(m.view(i));
            check(new Mafia(NAMES, seed).view(0).equals(original.get(0)));
            for (int phase = 0; !m.finished(); phase++) {
                check(phase < 24 && m.seconds() > 0);
                String board = m.view(0).publicText();
                for (int i = 0; i < 6; i++) {
                    var v = m.view(i);
                    check(v.publicText().equals(board) && v.options().size() <= 8);
                    for (var option : v.options()) check(option.key().matches("[a-z0-9_]{1,28}"));
                    if (seed != 0 && !v.options().isEmpty())
                        check(m.choose(i, v.options().get(random.nextInt(v.options().size())).key()));
                }
                check(m.view(0).publicText().equals(board));
                m.advance();
            }
            if (seed == 0) check(m.view(0).publicText().contains("Пять судов"));
        }
    }

    public static void main(String[] args) {
        privacyAndWin();
        tieAndProtection();
        ghosts();
        boundedGames();
        System.out.println("MafiaTest OK");
    }
}
