package frostwar.table;

import java.util.*;

public final class TableTest {
    private static final List<Table.Guest> people = new ArrayList<>();
    private static final Set<UUID> all = new HashSet<>();
    private static final UUID outsider = new UUID(6,123);
    private static void ok(boolean b) { if (!b) throw new AssertionError(); }
    private static UUID id(int i) {return people.get(i).id();}
    private static void advance(Table t, Set<UUID> present, int ticks) {
        for(int i=0;i<ticks;i++) t.tick(present);
    }
    private static void reject(List<Table.Guest> bad) {
        try { new Table(Table.Game.MAFIA,bad); throw new AssertionError(); }
        catch(IllegalArgumentException expected) {}
    }
    private static void play(Table.Game game, int seed) {
        var t = new Table(game,people,seed);
        var r = new Random(seed ^ 392563L);
        ok(!t.takeReturn() && t.frame(outsider).isEmpty());
        int count=0;
        while(t.state()==Table.State.PLAY) {
            var f=t.frame(id(0)).orElseThrow();
            ok(f.phase()==count++ && count<30 && f.secondsLeft()>0);
            for (int i=0;i<6;i++) {
                var a=t.frame(id(i)).orElseThrow();
                ok(a.view().publicText().equals(f.view().publicText()));
                ok(a.view().heading().equals(f.view().heading()));
                ok(!t.choose(id(i),a.token(),a.phase(),a.revision(),"invented"));
                var list=a.view().options();
                if (list.isEmpty() || seed%10==0) continue;
                String key=list.get(r.nextInt(list.size())).key();
                ok(!t.choose(outsider,a.token(),a.phase(),a.revision(),key));
                ok(!t.choose(id(i),outsider,a.phase(),a.revision(),key));
                ok(!t.choose(id(i),a.token(),a.phase()-1,a.revision(),key));
                var other=t.frame(id((i+1)%6));
                ok(t.choose(id(i),a.token(),a.phase(),a.revision(),key));
                ok(!t.choose(id(i),a.token(),a.phase(),a.revision(),key));
                ok(other.equals(t.frame(id((i+1)%6))));
                if (game==Table.Game.SHELTER && key.startsWith("vote_")) {
                    for (int j=1;j<=2;j++) {
                        var v=t.frame(id(i)).orElseThrow();
                        t.choose(id(i),v.token(),v.phase(),v.revision(),"vote_"+(i+j)%6);
                    }
                }
            }
            advance(t,all,20*f.secondsLeft()-1);
            ok(t.frame(id(0)).orElseThrow().phase()==f.phase());
            t.tick(all);
        }
        ok(t.state()==Table.State.RESULTS && !t.takeReturn());
        ok(t.frame(id(0)).orElseThrow().view().options().isEmpty());
        advance(t,Set.of(),400);
        ok(t.state()==Table.State.RETURN && t.takeReturn() && !t.takeReturn());
        ok(t.frame(id(0)).isEmpty());
    }
    public static void main(String[] args) {
        for (int i=0;i<6;i++) {
            var guest=new Table.Guest(new UUID(9,i),"Игрок_"+i);
            people.add(guest);
            all.add(guest.id());
        }
        reject(people.subList(1,6));
        var dup = new ArrayList<>(people);
        dup.set(0,new Table.Guest(id(1),"another"));
        reject(dup);
        dup.set(0,new Table.Guest(outsider,"игрок_1"));
        reject(dup);
        var t=new Table(Table.Game.MAFIA,people);
        var five=new HashSet<>(all);
        five.remove(id(5)); five.add(outsider);
        var before=t.frame(id(0)).orElseThrow();
        advance(t,five,800);
        var paused=t.frame(id(0)).orElseThrow();
        ok(paused.state()==Table.State.WAITING && paused.view().options().isEmpty());
        ok(paused.secondsLeft()==before.secondsLeft() && paused.reconnectLeft()==50);
        t.tick(all);
        ok(t.state()==Table.State.PLAY && !t.choose(id(0),before.token(),0,0,"p1"));
        advance(t,five,1000);
        ok(t.state()==Table.State.ABORT && t.takeReturn());
        t.abort();
        ok(!t.takeReturn());
        for (var game:Table.Game.values()) for(int seed=0;seed<128;seed++) play(game,seed);
        System.out.println("TableTest OK (256 server clock simulations + reconnect and timeout)");
    }
}
