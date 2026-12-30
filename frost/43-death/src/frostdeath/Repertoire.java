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
    static final String SIGNATURE="garage_v1";
    private static final String IDS="""
        adapt RETHINK 2424 S - -
        ask GREETING 1894 S - -
        brave LONG_VALOR 26534 L valor -
        can DEAL 1369 S - -
        care CARE 1314 S valor -
        cargo BAG 1764 S - -
        change RETURN 1894 S - -
        check INTERCEPT 1834 S - -
        cold WINTER 1661 R - -
        common RARE_DEAL 1914 S - -
        complete LAST 1554 S - -
        continue OLD_JOB 1894 S - -
        convince CONFIRM 1264 S - -
        cop NOISY_STORY 15244 L - -
        corona PUB 1819 R - -
        daddy RARE 1344 R - -
        deal DEAL 1714 S - -
        dig REJECT 1694 S - -
        done FINISH 1494 S - -
        doubt DOUBT 2474 S - -
        dress BARE_GROUP 1634 R - -
        driver CAR 2774 R - -
        ended PAST 1314 S - -
        engine MOTOR_LONG 6534 L - -
        enjoy BID 1714 S - -
        eyes QUIET_STORY 28624 L - -
        family SOLO_STORY 6634 L heart,keyring,shift -
        father LONG_SHIFT 35904 L shift -
        fine DONE 1294 S - -
        fix BAD 1854 S - -
        friend TEAM 1934 S - -
        fun LONG_TASK 1554 S - -
        heart CROWD_STORY 10644 L family,keyring,shift -
        hello GREETING 1589 S - -
        help LOW_CASH 1714 S - -
        hide RETURN 1594 S - -
        hold MOTOR 3014 S - -
        horse RIDE 2824 R - -
        idle IDLE 1734 S - -
        job LOW_CASH 2074 S - -
        keyring LONG_KEYS 32547 L family,heart,keys,shift keys,heart
        keys LONG_KEYS 19404 L keyring -
        last STOP 2554 S - -
        lecture CROWD_STORY 9764 L - -
        lesson BAD 3954 S - -
        lock SEALED 1644 S - -
        look CAR 1734 R - -
        method START 1554 S - -
        model CAR 3874 R - -
        money COINS 2834 S toast,table -
        necessary LOST 1894 S - -
        nostalgia OFTEN 1794 S shift -
        offer LOW_CASH 1914 S - -
        ok DEAL 1104 S - -
        option START 1794 S - -
        order MISTAKE 1374 S - -
        plan STEP 1834 S - -
        prayer DUSK 6364 L table -
        quarter NIGHT_STORY 10494 L - -
        race CAR_STORY 12524 L - -
        read CHOICE 4364 S - -
        relatives MISTAKE 2044 R - -
        relay MOTOR 2194 S - -
        repeat MISTAKE 1814 S - -
        return LEAVE 1957 S - -
        ride RIDE_AGAIN 1454 R - -
        risk REJECT 1704 S - -
        guest SUPPER 3691 S table -
        room MERGE 4034 R toast,table -
        salute STOOD 1494 S - -
        settle LOW 1184 S - -
        shift LONG_SHIFT 49231 L family,father,heart,keyring,nostalgia nostalgia,father,family
        shock MANY 1834 S - -
        shoot ARMED 2214 R valor -
        smile RARE_HELP 2324 R - -
        start START 1254 S - -
        stash SEALED 2044 S - -
        stay COOL 1754 S - -
        style BARE 1784 R - -
        surely DONE 1454 S - -
        table SUPPER 32648 L toast,prayer,guest,money,room guest,prayer,toast
        toast DUSK 18744 L money,room,table -
        tool MOTOR 1424 S - -
        valor LONG_VALOR 33811 L brave,shoot,care shoot,brave,care
        visit RETURNING 1654 S - -
        wait HOLD 2714 S - -
        waiting FIVE 4292 S - -
        watch START 1084 S - -
        weak REFUSE 2374 S - -
        where IDLE 1174 S - -
        why HERD 1854 S - -
        winter STORM 7924 L - -
        wish BID 1314 S - -
        worth TOUGH 1414 S - -
        yes DEAL 1054 S - -
        yours CLAIM 1194 S - -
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
                if(line.id.equals("cargo")||line.id.equals("care")||line.id.equals("cop"))score+=4;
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
