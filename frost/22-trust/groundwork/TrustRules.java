package groundwork;

import java.util.*;

/** Server rules, also exercised without a running client by TrustCheck. */
final class TrustRules {
    static final int MUTUAL=1, TAKES=2, DECEIVED=3, NEITHER=4;
    static final int CLOCK=60*20, READ=7*20, HOLD=4*20, RECOVER=60*20;
    static final int FIRST=34*20, LAST=55*20;
    // The timer is shared. Only the server knows the latch. A lost connection never chooses.
    static int latch(Random rng){return FIRST+rng.nextInt(LAST-FIRST+1);}
    static boolean canBegin(int elapsed,int latch){return elapsed>=0 && elapsed<latch && elapsed<=CLOCK-HOLD;}
    static boolean canFinish(int elapsed,int latch){return elapsed>=HOLD && elapsed<=latch && elapsed<CLOCK;}
    static int tier(int elapsed){return elapsed>=43*20?2:elapsed>=24*20?1:0;}
    static int choice(int completed,int latch){return canFinish(completed,latch)?2:1;}
    static int reveal(Plan p){return Math.clamp(p.gap(),15,40)*20;}
    static final String DEFAULTS="""
        # Параметры фиксируются в момент старта. Время в игровых секундах.
        # Общее окно выдачи после результата. Значения старых миров ограничены 15–40 с.
        exit.seconds=20
        protection.seconds=300
        # В каждой строке три разных варианта. Во второй строке те же предметы, больше штук.
        trust=bread:4,torch:10,copper_ingot:4
        betray=bread:5,torch:14,copper_ingot:5
        """;
    record Supply(String id,int count) {}
    record Plan(int gap,int shield,List<Supply> trust,List<Supply> betray) {}
    static final Map<String,Integer> LIMITS=Map.of("bread",16,"torch",48,"iron_ingot",4,
        "leather",8,"oak_log",16,"baked_potato",16,"string",8,"coal",12,"copper_ingot",12);
    private static int bounded(String raw,int low,int high) {
        int n=Integer.parseInt(raw.strip());
        if(n<low||n>high)throw new IllegalArgumentException(raw);
        return n;
    }
    private static List<Supply> options(String line) {
        var items=new ArrayList<Supply>();
        var seen=new HashSet<String>();
        for(String row:line.split(",",-1)) {
            var a=row.strip().split(":",-1);
            if(a.length!=2||!LIMITS.containsKey(a[0])||!seen.add(a[0])) throw new IllegalArgumentException(row);
            items.add(new Supply(a[0],bounded(a[1],1,LIMITS.get(a[0]))));
        }
        if(items.size()!=3)throw new IllegalArgumentException(line);
        return List.copyOf(items);
    }
    static Plan parse(String text) {
        Properties p=new Properties();
        try { p.load(new java.io.StringReader(text)); }
        catch(java.io.IOException e){throw new IllegalArgumentException(e);}
        if(!p.stringPropertyNames().equals(Set.of("exit.seconds","protection.seconds","trust","betray")))
            throw new IllegalArgumentException("Expected exit.seconds, protection.seconds, trust, betray");
        var good=options(p.getProperty("trust"));
        var rich=options(p.getProperty("betray"));
        for(int i=0;i<3;i++)if(!good.get(i).id.equals(rich.get(i).id)||good.get(i).count>=rich.get(i).count)
            throw new IllegalArgumentException("Mismatched or non-increasing supplies");
        return new Plan(bounded(p.getProperty("exit.seconds"),3,120),
            bounded(p.getProperty("protection.seconds"),1,3600),good,rich);
    }
    static int outcome(int self,int partner) {
        if(self<1||self>2||partner<1||partner>2)return 0;
        return self==1?(partner==1?MUTUAL:DECEIVED):(partner==1?TAKES:NEITHER);
    }
    static boolean bonus(int result) {return result==MUTUAL||result==TAKES||result==DECEIVED;}
    static Supply supply(Plan plan,int result,int tier,int index){
        if(!bonus(result)||tier<0||tier>2||index<0||index>=3)throw new IllegalArgumentException();
        Supply original=plan.trust.get(index);
        String id=original.id();
        // Keep legacy two-line configs readable. No metal for a first weapon.
        if(id.equals("iron_ingot"))id="copper_ingot";
        int cap=switch(id){case "torch"->16;case "coal","oak_log"->6;default->5;};
        int peak=Math.max(3,Math.min(cap,plan.betray.get(index).count));
        int steady=Math.clamp(original.count,2,peak-1);
        int amount=switch(result){
            case MUTUAL -> steady;
            case DECEIVED -> 1;
            default -> tier==2?peak:tier==1?steady:Math.max(2,steady/2);
        };
        return new Supply(id,amount);
    }
    static boolean accept(int result,int packet) {
        return bonus(result)?packet>=21&&packet<=23:result==NEITHER&&packet==20;
    }
}
