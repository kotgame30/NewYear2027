package frostdeath;

import java.util.*;

/** The mod contains cue IDs and timing only. Audio, captions and the mouth track
 * come exclusively from the independently installed local pack. */
final class Repertoire {
    record Line(String id,String when,int ms,boolean story,Set<String> excludes,Set<String> parts) {
        int ticks(){return (ms+49)/50;}
        boolean dinner(){return when.equals("SUPPER");}
        boolean clashes(String other){
            var v=INDEX.get(other);
            return id.equals(other)||excludes.contains(other)||parts.contains(other)||
                v!=null&&(v.excludes.contains(id)||v.parts.contains(id)||!Collections.disjoint(parts,v.parts));
        }
    }
    private static Set<String> words(String s){return s.equals("-")?Set.of():Set.of(s.split(","));}
    static final Map<String,Line> INDEX=new LinkedHashMap<>();
    static final Map<String,List<Line>> CHOICES=new LinkedHashMap<>();
    static final Set<String> DEFAULT_RESERVE=new TreeSet<>();
    static final String SIGNATURE="workshop_public_1";
    private static final String IDS="""
        rethink_1 RETHINK 2400 S - -
        greeting_1 GREETING 1900 S - -
        long_valor_1 LONG_VALOR 26500 L long_valor_2 -
        deal_1 DEAL 1400 S - -
        care_1 CARE 1300 S long_valor_2 -
        bag_1 BAG 1800 S - -
        return_1 RETURN 1900 S - -
        intercept_1 INTERCEPT 1800 S - -
        winter_1 WINTER 1700 R - -
        rare_deal_1 RARE_DEAL 1900 S - -
        last_1 LAST 1600 S - -
        old_job_1 OLD_JOB 1900 S - -
        confirm_1 CONFIRM 1300 S - -
        noisy_story_1 NOISY_STORY 15200 L - -
        pub_1 PUB 1800 R - -
        rare_1 RARE 1300 R - -
        deal_2 DEAL 1700 S - -
        reject_1 REJECT 1700 S - -
        finish_1 FINISH 1500 S - -
        doubt_1 DOUBT 2500 S - -
        bare_group_1 BARE_GROUP 1600 R - -
        car_1 CAR 2800 R - -
        past_1 PAST 1300 S - -
        motor_long_1 MOTOR_LONG 6500 L - -
        bid_1 BID 1700 S - -
        quiet_story_1 QUIET_STORY 28600 L - -
        solo_story_1 SOLO_STORY 6600 L crowd_story_1,long_keys_1,long_shift_2 -
        long_shift_1 LONG_SHIFT 35900 L long_shift_2 -
        done_1 DONE 1300 S - -
        bad_1 BAD 1900 S - -
        team_1 TEAM 1900 S - -
        long_task_1 LONG_TASK 1600 S - -
        crowd_story_1 CROWD_STORY 10600 L solo_story_1,long_keys_1,long_shift_2 -
        hello GREETING 1600 S - -
        low_cash_1 LOW_CASH 1700 S - -
        return_2 RETURN 1600 S - -
        motor_1 MOTOR 3000 S - -
        ride_1 RIDE 2800 R - -
        idle_1 IDLE 1700 S - -
        low_cash_2 LOW_CASH 2100 S - -
        long_keys_1 LONG_KEYS 32500 L solo_story_1,crowd_story_1,long_keys_2,long_shift_2 long_keys_2,crowd_story_1
        long_keys_2 LONG_KEYS 19400 L long_keys_1 -
        stop_1 STOP 2600 S - -
        crowd_story_2 CROWD_STORY 9800 L - -
        bad_2 BAD 4000 S - -
        sealed_1 SEALED 1600 S - -
        car_2 CAR 1700 R - -
        start_1 START 1600 S - -
        car_3 CAR 3900 R - -
        coins_1 COINS 2800 S dusk_2,table -
        lost_1 LOST 1900 S - -
        often_1 OFTEN 1800 S long_shift_2 -
        low_cash_3 LOW_CASH 1900 S - -
        deal_3 DEAL 1100 S - -
        start_2 START 1800 S - -
        mistake_1 MISTAKE 1400 S - -
        step_1 STEP 1800 S - -
        dusk_1 DUSK 6400 L table -
        night_story_1 NIGHT_STORY 10500 L - -
        car_story_1 CAR_STORY 12500 L - -
        choice_1 CHOICE 4400 S - -
        mistake_2 MISTAKE 2000 R - -
        motor_2 MOTOR 2200 S - -
        mistake_3 MISTAKE 1800 S - -
        leave_1 LEAVE 2000 S - -
        ride_again_1 RIDE_AGAIN 1500 R - -
        reject_2 REJECT 1700 S - -
        guest SUPPER 3700 S table -
        merge_1 MERGE 4000 R dusk_2,table -
        stood_1 STOOD 1500 S - -
        low_1 LOW 1200 S - -
        long_shift_2 LONG_SHIFT 49200 L solo_story_1,long_shift_1,crowd_story_1,long_keys_1,often_1 often_1,long_shift_1,solo_story_1
        many_1 MANY 1800 S - -
        armed_1 ARMED 2200 R long_valor_2 -
        rare_help_1 RARE_HELP 2300 R - -
        start_3 START 1300 S - -
        sealed_2 SEALED 2000 S - -
        cool_1 COOL 1800 S - -
        bare_1 BARE 1800 R - -
        done_2 DONE 1500 S - -
        table SUPPER 32600 L dusk_2,dusk_1,guest,coins_1,merge_1 guest,dusk_1,dusk_2
        dusk_2 DUSK 18700 L coins_1,merge_1,table -
        motor_3 MOTOR 1400 S - -
        long_valor_2 LONG_VALOR 33800 L long_valor_1,armed_1,care_1 armed_1,long_valor_1,care_1
        returning_1 RETURNING 1700 S - -
        hold_1 HOLD 2700 S - -
        five_1 FIVE 4300 S - -
        start_4 START 1100 S - -
        refuse_1 REFUSE 2400 S - -
        idle_2 IDLE 1200 S - -
        herd_1 HERD 1900 S - -
        storm_1 STORM 7900 L - -
        bid_2 BID 1300 S - -
        tough_1 TOUGH 1400 S - -
        deal_4 DEAL 1100 S - -
        claim_1 CLAIM 1200 S - -
        """;
    static {
        for(String row:IDS.lines().toList()){
            String[] v=row.split(" ");
            var l=new Line(v[0],v[1],Integer.parseInt(v[2]),v[3].equals("L"),words(v[4]),words(v[5]));
            INDEX.put(l.id,l);
            if(l.when.equals("RESERVE"))DEFAULT_RESERVE.add(l.id);
            else CHOICES.computeIfAbsent(l.when,key->new ArrayList<>()).add(l);
        }
    }
    static final long REST=240, SHIFT=36_000;
    static final class Heard {
        final ArrayDeque<String> recent=new ArrayDeque<>();
        final Set<String> stories=new HashSet<>();
        final Map<String,Integer> counts=new TreeMap<>();
        long cooldown;
        boolean allows(Line line){
            if(recent.stream().anyMatch(line::clashes)||stories.contains(line.id))return false;
            if(line.story||line.dinner())for(var other:counts.keySet())if(line.clashes(other))return false;
            return true;
        }
        void remember(Line line,long now){
            cooldown=now+line.ticks()+REST;
            if(recent.size()>=24)recent.removeFirst();
            recent.addLast(line.id);
            counts.merge(line.id,1,Integer::sum);
            if(line.story||line.dinner()){
                stories.add(line.id);
                stories.addAll(line.excludes);
                stories.addAll(line.parts);
                // Old data or a one-sided conflict must also exclude its inverse.
                for(Line v:INDEX.values())if(v.clashes(line.id))stories.add(v.id);
            }
        }
        int count(Line l){return counts.getOrDefault(l.id,0);}
    }
    enum Supper { TABLE, GUEST, OFF }
    final Map<UUID,Heard> audience=new HashMap<>();
    final Heard room=new Heard();
    final Set<String> reserve=new HashSet<>(DEFAULT_RESERVE);
    final Set<UUID> settled=new HashSet<>();
    final Set<UUID> muted=new HashSet<>();
    UUID guest;
    Supper supper=Supper.GUEST;
    long nextStory;
    boolean dinner;
    Heard personal(UUID id){return audience.computeIfAbsent(id,k->new Heard());}
    boolean blocked(Line l){
        if(reserve.contains(l.id)||!Collections.disjoint(l.parts,reserve))return true;
        for(var id:reserve){
            var sound=INDEX.get(id);
            if(sound!=null&&(!Collections.disjoint(sound.parts,l.parts)||sound.parts.contains(l.id)))return true;
        }
        return false;
    }
    boolean dinnerEligible(Line l,Collection<UUID> targets){
        if(!l.dinner()){
            if(!dinner&&guest!=null&&supper==Supper.TABLE&&INDEX.get("table").clashes(l.id))return false;
            return true;
        }
        return !dinner&&guest!=null&&targets.size()>=6&&targets.contains(guest)&&
            (supper==Supper.TABLE&&l.id.equals("table")||supper==Supper.GUEST&&l.id.equals("guest"));
    }
    /** A single selection for everyone in earshot. A listener is counted on acknowledgement. */
    Line choose(Collection<UUID> group,long now,Random dice,String... triggers){
        if(now<room.cooldown||group.isEmpty())return null;
        for(String trigger:triggers){
            Line best=null;
            int value=Integer.MAX_VALUE;
            next:for(var line:CHOICES.getOrDefault(trigger,List.of())){
                if(blocked(line)||!dinnerEligible(line,group)||line.story&&now<nextStory)continue;
                if(room.recent.stream().anyMatch(line::clashes))continue;
                int score=room.count(line)*25+dice.nextInt(8);
                if(line.id.equals("bag_1")||line.id.equals("care_1")||line.id.equals("noisy_story_1"))score+=4;
                // Prefer a complete cut over its excerpt when both fit the allotted shift.
                if(!line.parts.isEmpty())score-=10;
                for(UUID id:group){
                    var history=personal(id);
                    if(muted.contains(id)||history.cooldown>now||!history.allows(line))continue next;
                    score+=history.count(line)*80;
                }
                if(score<value){value=score;best=line;}
            }
            if(best!=null)return best;
        }
        return null;
    }
    void broadcast(Line line,long start){
        room.remember(line,start);
        if(line.story)nextStory=start+SHIFT;
        if(line.dinner())dinner=true;
    }
}
