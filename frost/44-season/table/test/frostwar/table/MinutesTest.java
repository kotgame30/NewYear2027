package frostwar.table;

import java.util.*;
import java.util.stream.IntStream;

/** Public claims must work without any information about the holder's secret role. */
public final class MinutesTest {
    private static final List<String> NAMES = List.of("Red", "Lake", "Dusk", "Snow", "Birch", "Sky");
    private static List<String> keys(Mafia game, int i) {
        return game.view(i).options().stream().map(Round.Option::key).toList();
    }
    private static void ok(boolean b) { if (!b) throw new AssertionError(); }
    private static int role(Mafia game, String title) {
        return IntStream.range(0,6).filter(i -> game.view(i).privateText().startsWith("Вы — " + title + "."))
            .findFirst().orElseThrow();
    }
    private static String common(Mafia game) {
        var text = game.view(0).log();
        ok(text.length() <= 16384);
        for (int i = 1; i < 6; i++) ok(game.view(i).log().equals(text));
        return text;
    }
    private static void contradictions(int seed) {
        var m = new Mafia(NAMES, seed);
        int k = role(m,"мафия"), s = role(m,"сыщик"), d = role(m,"врач");
        ok(m.choose(s, "p" + k));
        ok(common(m).isBlank() && !m.choose(k, "say_doctor"));
        ok(m.choose(s, "pass"));
        m.advance();
        int seconds = m.seconds();
        for (int i = 0; i < 6; i++) {
            ok(keys(m,i).equals(List.of("say_doctor","say_detective","doubt","trust")));
            ok(!m.choose(i,"say_" + i));
        }
        ok(m.choose(s,"say_detective") && m.choose(k,"say_detective"));
        ok(!m.choose(k,"say_doctor") && !m.choose(s,"say_detective"));
        String before = common(m);
        ok(before.contains(NAMES.get(k) + "   «Я сыщик»") && before.contains(NAMES.get(s) + "   «Я сыщик»"));
        ok(!before.contains(" → "));
        ok(m.choose(d,"trust") && !m.choose(d,"say_" + d) && m.choose(d,"say_back"));
        ok(m.choose(s,"doubt") && m.choose(k,"trust"));
        ok(common(m).equals(before));
        ok(m.choose(k,"say_" + d) && m.choose(s,"say_" + d));
        ok(!m.choose(k,"doubt") && !m.choose(s,"say_doctor"));
        String spoken = common(m);
        ok(spoken.endsWith(before) && spoken.contains("Ручаюсь за " + NAMES.get(d)));
        ok(spoken.contains("Сомневаюсь в " + NAMES.get(d)));
        ok(m.seconds() == seconds && !m.choose(d, "p" + k));
        m.advance();
        for (int i = 0; i < 6; i++) {
            ok(m.choose(i, "p"+((i+1)%6)));
            ok(m.choose(i, "pass"));
        }
        ok(common(m).equals(spoken));
        m.advance();
        String finalVote = common(m);
        ok(finalVote.endsWith(spoken) && finalVote.contains("ИТОГ  ·  Суд") && !finalVote.contains(" → " + NAMES.get(k)));
        ok(m.choose(k,"p"+s) && m.choose(s,"p"+k) && m.choose(d,"p"+s));
        ok(common(m).equals(finalVote));
        m.advance();
        ok(common(m).equals(finalVote));
        ok(!m.view(s).privateText().equals(m.view(k).privateText()));
        m.advance();
        ok(m.choose(k,"say_doctor") && m.choose(d,"say_doctor"));
        ok(common(m).endsWith(finalVote) && common(m).contains("День 2"));
        m.advance();
        for (int i = 0; i < 6; i++) if (i != d) ok(m.choose(i,"p"+d));
        m.advance();
        String result = common(m);
        ok(m.choose(d,"p"+k) && !m.choose(d,"trust"));
        m.advance();
        m.advance();
        ok(common(m).endsWith(result));
        for (String key : List.of("say_detective","say_doctor","doubt","trust","say_"+k))
            ok(!m.choose(d,key));
        ok(keys(m,d).isEmpty() && !common(m).contains("прогноз"));
    }
    private static void longestGame() {
        var names = IntStream.range(0,6).mapToObj(i->"Я".repeat(31)+i).toList();
        var game = new Mafia(names, 187);
        String previous="";
        for (int day = 1; day <= 5; day++) {
            for(int i=0;i<6;i++) ok(game.choose(i,"p"+((i+1)%6)));
            game.advance();
            for(int i=0;i<6;i++){
                ok(game.choose(i,"say_detective"));
                ok(game.choose(i,"doubt"));
                ok(game.choose(i,"say_"+((i+1)%6)));
            }
            game.advance();
            for(int turn=0;turn<2;turn++){
                for(int i=0;i<6;i++) ok(game.choose(i,"p"+((i+1)%6)));
                game.advance();
            }
            String now=common(game);
            ok(now.endsWith(previous) && now.contains("День " + day + "   ИТОГ  ·  Второй тур"));
            previous=now;
            if(day<5) game.advance();
        }
        ok(game.finished() && common(game).contains("День 1"));
    }
    private static void frames() {
        var guests=IntStream.range(0,6).mapToObj(i->new Table.Guest(new UUID(12,i),NAMES.get(i))).toList();
        var online=new HashSet<UUID>();
        for(var g:guests) online.add(g.id());
        var table=new Table(Table.Game.MAFIA,guests,13);
        UUID a=guests.get(0).id(), b=guests.get(1).id();
        int ticks=20*table.frame(a).orElseThrow().secondsLeft();
        for(int i=0;i<ticks;i++) table.tick(online);
        var x=table.frame(a).orElseThrow();
        var y=table.frame(b);
        ok(table.choose(a,x.token(),x.phase(),x.revision(),"say_doctor"));
        ok(!table.choose(a,x.token(),x.phase(),x.revision(),"say_detective"));
        ok(table.frame(b).equals(y));
        online.remove(b);
        table.tick(online);
        var stopped=table.frame(a).orElseThrow();
        ok(stopped.state()==Table.State.WAITING && stopped.view().options().isEmpty());
        ok(stopped.view().log().contains("Я врач"));
        online.add(b);
        table.tick(online);
        ok(table.frame(b).orElseThrow().view().log().equals(stopped.view().log()));
        ok(table.frame(b).orElseThrow().revision()==y.orElseThrow().revision()+1);
    }
    public static void main(String[] args) {
        for(int seed=0;seed<256;seed++) contradictions(seed);
        longestGame();
        frames();
        System.out.println("OK 256 declaration games, hidden drafts, ghost isolation, 5 days, reconnect");
    }
}
