package fw.witchvisual;

import java.util.Random;

/** Pure server-side decision policy; no damage or projectile creation. */
public final class WitchBrain {
    public enum Spell {
        SLASH(10,36,45,62,11), FAN(11,40,80,105,17),
        ROOTS(12,72,125,160,40), DASH(13,56,140,185,34),
        REFLECTION(14,168,280,350,20), ABYSS(15,58,160,210,18),
        SILENCE(16,117,250,320,16), CRYSTALS(17,67,150,200,17);
        public final int clip, duration, minCooldown,maxCooldown,commitTick;
        Spell(int c,int d,int lo,int hi,int hit){clip=c;duration=d;minCooldown=lo;maxCooldown=hi;commitTick=hit;}
        public boolean phaseTwo(){return this==SILENCE||this==CRYSTALS;}
    }
    /** Snapshot at decision time only. Never retarget a committed spell. */
    public record Tactics(boolean targetFloor,boolean wavePath,boolean closeGroup,
                          boolean clustered,boolean blocking,boolean copy,boolean meleeHeight,boolean inMist) {
        public Tactics(boolean floor,boolean path,boolean close,boolean cluster,boolean shield,boolean copy,boolean reach) {
            this(floor,path,close,cluster,shield,copy,reach,false);
        }
        static final Tactics SOLO=new Tactics(true,true,false,false,false,false,true);
    }
    public record Context(double distance, boolean visible, double stillness, boolean pressured,
                          boolean dashSafe, int phase, int destroyedMask, boolean fanClear,Tactics tactics) {
        public Context(double d,boolean v,double st,boolean p,boolean ds,int ph,int mask){
            this(d,v,st,p,ds,ph,mask,true,Tactics.SOLO);
        }
        public Context(double d,boolean v,double st,boolean p,boolean ds,int ph,int mask,boolean fan){
            this(d,v,st,p,ds,ph,mask,fan,Tactics.SOLO);
        }
    }
    private static final Spell[] BOOK=Spell.values();
    private final long[] ready=new long[Spell.values().length];
    private Spell last,previous,third,fourth,fifth; private int repeated;
    public boolean ready(Spell s,long now){return now>=ready[s.ordinal()] && !(s==last&&repeated>=2);}
    public long readyAt(Spell s){return ready[s.ordinal()];}
    public void used(Spell s,long now,Random r) {
        used(s,now,r,1);
    }
    public void used(Spell s,long now,Random r,int phase){int lo=WitchBalance.cooldown(s.minCooldown,phase),hi=WitchBalance.cooldown(s.maxCooldown,phase);
        ready[s.ordinal()]=now+lo+r.nextInt(hi-lo+1);
        repeated=last==s?repeated+1:1;
        fifth=fourth;fourth=third;third=previous;previous=last;last=s;
    }
    public static double targetScore(double d,boolean old,boolean visible,long unseenTicks,boolean recentAttack){if(d>26*26||(!old&&(d>22*22||!visible))||(old&&!visible&&unseenTicks>80))return Double.POSITIVE_INFINITY;return d+(visible?0:100)+(old?-24:0)+(recentAttack?-90:0);}
    /** Ease off one player after two consecutive casts when there is a second viable threat.
     * Nearby attackers retain priority over a player who is far away or behind cover. */
    public static double focusScore(double score,boolean visible,int consecutive){
        return score+(visible&&consecutive>=2?Math.min(135,45*(consecutive-1)):0);
    }
    public static double weight(Spell s,Context c) {
        if(!c.visible||c.distance>18||c.distance<0||!Double.isFinite(c.distance)||(s.phaseTwo()&&c.phase<2))return 0;
        double d=c.distance;
        Tactics t=c.tactics;
        double still=Math.max(0,Math.min(1,c.stillness));
        return switch(s){
            case SLASH -> t.meleeHeight&&d<=3.30?(c.phase==2?38:26)*(t.blocking?.58:1):0;
            case FAN -> d>=4&&c.fanClear?(d>=9?14:8)*(t.clustered?1.5:1)*(t.blocking?.58:1)*(t.inMist?1.65:1):0;
            case ROOTS -> t.targetFloor&&t.wavePath&&d>=1.8&&d<=10?
                (d<=3.30?(c.phase==2?14:8):4)+still*12+(t.blocking?11:0)+(t.clustered?7:0)+(t.inMist?9:0):0;
            // 6.7 blocks of displacement + 3 blocks of reach. Never schedule an intentional whiff.
            case DASH -> c.dashSafe&&d>=8.25&&d<=9.95?(c.pressured?16:10):0;
            case REFLECTION -> !t.copy?(d>12?2:d<=3.30?5:c.pressured?12:5):0;
            case ABYSS -> t.wavePath&&d<=7?(d<=3.30?(c.phase==2?18:13):c.pressured?11:6)
                +(t.closeGroup?20:0)+(t.blocking?7:0):0;
            case SILENCE -> t.targetFloor&&d>=2.2&&d<=14?7+still*6+(t.clustered?8:0):0;
            // The first outbound crystal starts at most 1.34 blocks forward.
            // Even a close attack retains all 17 warning ticks and the original flight.
            case CRYSTALS -> d>=2.2&&d<=18&&(c.destroyedMask&7)!=7?13+(d>10?5:0)+(t.inMist?6:0):0;
        };
    }
    private double followUp(Spell s,Context c){
        if(last==null)return 1;
        if(s==last)return .018;
        // A B C A B -> prefer a different ending even if C would normally
        // counter pressure. Preserve C as a fallback if the terrain rules it in alone.
        if(s==third&&fifth==previous&&fourth==last&&fifth!=null)return .012;
        // Suppress A-B-A loops only by relative weight. A legal fallback is never lost.
        if(s==previous)return .25;
        // Don't chain long, non-damaging setup spells when a direct attack is available.
        if(last==Spell.REFLECTION||last==Spell.SILENCE){
            if(s==Spell.SILENCE||s==Spell.REFLECTION)return .08;
            if(s==Spell.FAN||s==Spell.CRYSTALS)return 1.65;
        }
        if(last==Spell.DASH&&s==Spell.ABYSS)return 1.8;
        if(last==Spell.ABYSS&&s==Spell.FAN)return 1.75;
        if(last==Spell.SLASH&&s==Spell.ROOTS)return c.phase==2?2.1:1.55;
        if(last==Spell.ROOTS&&s==Spell.DASH)return 1.8;
        if(last==Spell.FAN&&s==Spell.ROOTS)return 1.4;
        return 1;
    }
    public Spell choose(Context c,long now,Random rng) {
        return choose(c,now,rng,true);
    }
    Spell choose(Context c,long now,Random rng,boolean allowSplit) {
        // Weight a close counter without guaranteeing every third cast is a swipe.
        boolean rush=c.pressured&&last!=Spell.SLASH&&previous!=Spell.SLASH
                &&!c.tactics.blocking&&!c.tactics.closeGroup;
        if(rush&&last==null&&ready(Spell.SLASH,now)&&weight(Spell.SLASH,c)>0)return Spell.SLASH;
        double total=0;
        Spell fallback=null;
        double[] scores=new double[BOOK.length];
        for(Spell s:BOOK){
            if(!ready(s,now)||!allowSplit&&s==Spell.REFLECTION)continue;
            double w=weight(s,c)*followUp(s,c);
            if(rush&&s==Spell.SLASH)w*=1.55;
            if(w>0){scores[s.ordinal()]=w;total+=w;fallback=s;}
        }
        if(fallback==null)return null;
        double pick=rng.nextDouble()*total;
        for(Spell s:BOOK)if((pick-=scores[s.ordinal()])<0)return s;
        return fallback;
    }
    /** Give the newly exposed crystals a readable introduction. A shield or a
     * clustered group invites stationary fog, with a full post-cast response window.
     * Never override close defence, terrain, cooldowns or shattered crystals. */
    Spell introduction(Context c,long now){
        if(c.phase!=2||c.tactics.copy||c.distance<2.2||c.distance>14)return null;
        boolean defend=c.tactics.blocking||c.tactics.clustered;
        boolean canFog=ready(Spell.SILENCE,now)&&weight(Spell.SILENCE,c)>0;
        boolean canShoot=ready(Spell.CRYSTALS,now)&&weight(Spell.CRYSTALS,c)>0;
        if(canFog&&(defend||!canShoot))return Spell.SILENCE;
        return canShoot?Spell.CRYSTALS:null;
    }
    /** Interleave ranged attacks with a committed approach. Stop early at
     * a useful distance, time out if the path is blocked or the target kites. */
    static int approachWindow(double distance,double elevation,boolean first){
        if(distance<=10.5)return 0;
        if(Math.abs(elevation)>1.5)return first?146:52;
        if(first)return distance>15.5?45:0;
        return distance>12?34:0;
    }
    public static int recovery(int phase){return WitchBalance.recovery(phase);}
    public long[] cooldowns(){return ready.clone();}
    public int lastOrdinal(){return last==null?-1:last.ordinal();}
    public int previousOrdinal(){return previous==null?-1:previous.ordinal();}
    public int repeats(){return repeated;}
    public void restore(long[] saved,int ordinal,int count){restore(saved,ordinal,count,-1);}
    public void restore(long[] saved,int ordinal,int count,int before){
        reset();
        System.arraycopy(saved,0,ready,0,Math.min(saved.length,ready.length));
        if(ordinal>=0&&ordinal<BOOK.length){
            last=BOOK[ordinal];
            repeated=Math.max(0,Math.min(2,count));
            if(before>=0&&before<BOOK.length)previous=BOOK[before];
        }
    }
    int[] prior(){return new int[]{ordinal(third),ordinal(fourth),ordinal(fifth)};}
    private static int ordinal(Spell s){return s==null?-1:s.ordinal();}
    private static Spell prior(int[] saved,int index){
        return saved.length>index&&saved[index]>=0&&saved[index]<BOOK.length?BOOK[saved[index]]:null;
    }
    void restorePrior(int[] saved){third=prior(saved,0);fourth=prior(saved,1);fifth=prior(saved,2);}
    public void reset(){java.util.Arrays.fill(ready,0);last=previous=third=fourth=fifth=null;repeated=0;}
}
