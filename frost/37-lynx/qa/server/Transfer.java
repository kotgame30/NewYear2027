package lynx.qa;

import java.util.*;
import net.minecraft.world.entity.PathfinderMob;

/** Mixed-version checkpoint test. All progress comes from W11 interactions.
 * Use synthetic, non-lethal attrition on all five types including both prospective officers to distinguish saved
 * bodies from any accidental replacement. No player inventory edits. */
final class Transfer {
    private static final Set<String> SITES=Set.of("guard13","guard14","guard15","guard26","guard27","guard28","guard29");
    private static Map<String,PathfinderMob> posts(FjordTest test){
        var result=new TreeMap<String,PathfinderMob>();
        for(var e:test.w.getAllEntities()){
            if(!(e instanceof PathfinderMob m)||!e.isAlive())continue;
            String id=m.getPersistentData().getString("spot");
            if(!SITES.contains(id))continue;
            if(result.put(id,m)!=null)throw new AssertionError("extra "+id);
        }
        test.check(result.keySet().equals(SITES),"seven existing patrols "+result.keySet());
        return result;
    }
    static void tick(FjordTest r)throws Exception{
        int t=r.tick-10;
        boolean old=r.mode.equals("handover");
        boolean again=r.mode.equals("restored");
        var party=r.party;
        if(t==0){
            r.load(4001,-195,1);r.load(3935,-159,1);r.load(3966,-159,1);
        }
        if(old&&t<=105)party.play();
        if(t==118&&old){
            for(var row:posts(r).entrySet()){
                var m=row.getValue();
                float amount=row.getKey().equals("guard26")?11.0f:3.0f;
                r.check(m.hurt(m.damageSources().generic(),amount)&&m.isAlive(),"nonlethal fixture hit");
            }
        }
        if(t==145){
            var state=new TreeMap<>(r.flags());
            r.check(state.keySet().containsAll(Set.of("signal","upgate","handle","sluice","sluicegate","basin_cache_v1")),
                "W11 partial checkpoint retained");
            r.check(!state.containsKey("weight")&&!state.containsKey("arena")&&state.getOrDefault("dl_echo",0)==(again?1:0)&&!state.containsKey("dl_calm"),
                "no free new gate or puzzle");
            r.check(state.containsKey("dl_works_3")!=old&&state.containsKey("dl_works_exit_1")!=old,"expected map edition");
            if(!old)r.roof(false);
            for(var row:state.entrySet())r.say("HANDOFF flag "+row.getKey()+" "+row.getValue());
            for(var row:posts(r).entrySet()){
                var m=row.getValue();
                boolean officer=m.getPersistentData().getBoolean("dlOfficer");
                r.say("HANDOFF mob "+row.getKey()+" "+m.getUUID()+" "+m.getHealth()+" "+m.getMaxHealth()+" "+officer);
                boolean leader=!old&&Set.of("guard14","guard27").contains(row.getKey());
                r.check(m.getHealth()>0&&m.getHealth()<m.getMaxHealth()&&officer==leader,"injured post "+row.getKey());
            }
            if(old||again){party.close();r.done();return;}
            party.press(party.a,4017,74,-165,4019,75,-166);
            r.check(r.flags().getOrDefault("dl_echo",0)==1,"optional control available on migrated checkpoint");
            party.close();r.done();
        }
    }
}
