package groundwork;

import java.util.*;

/** Server rules, also exercised without a running client by TrustCheck. */
final class TrustRules {
    static final int MUTUAL=1, TAKES=2, DECEIVED=3, NEITHER=4;
    static final String DEFAULTS="""
        # Параметры фиксируются в момент старта. Время в игровых секундах.
        exit.seconds=12
        protection.seconds=300
        # В каждой строке три разных варианта. Во второй строке те же предметы, больше штук.
        trust=bread:6,torch:12,iron_ingot:2
        betray=bread:10,torch:24,iron_ingot:3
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
    static boolean bonus(int result) {return result==MUTUAL||result==TAKES;}
    static int priority(int result) {return result==TAKES?0:result==MUTUAL?1:2;}
    static int[] order(int[] results,Random random) {
        var slots=new ArrayList<Integer>();
        for(int i=0;i<results.length;i++){
            if(results[i]<1||results[i]>4)throw new IllegalArgumentException("Unresolved pair");
            slots.add(i);
        }
        Collections.shuffle(slots,random);
        slots.sort(Comparator.comparingInt(i->priority(results[i])));
        return slots.stream().mapToInt(Integer::intValue).toArray();
    }
    static boolean confirm(int choice,int packet) {
        return (choice==1||choice==2)&&packet==choice+10;
    }
    static boolean accept(int result,int packet) {
        return bonus(result)?packet>=21&&packet<=23:(result==DECEIVED||result==NEITHER)&&packet==20;
    }
}
