package frostdeath;

import java.util.*;
import java.util.stream.Stream;

/** Rolling window keyed by the original attacker and victim, including already settled records.
 * A hit, an ally and a later handoff can neither restart nor waive the restriction. */
final class Pursuit {
    private Pursuit(){}
    static int factor(Ledger store,UUID attacker,UUID victim,long now,Rules rules){
        if(attacker==null||attacker.equals(victim))return 100;
        long from=now-rules.repeatWindow();
        long n=Stream.concat(store.closed().stream(),store.all().stream()).filter(l->
            l.owner.equals(victim)&&attacker.equals(Dispatch.uid(l,"winner"))&&l.policy.contains("killed")
            &&l.policy.getLong("killed")>from&&l.policy.getLong("killed")<=now).limit(2).count();
        return n==0?100:n==1?rules.secondKill():rules.furtherKill();
    }
}
