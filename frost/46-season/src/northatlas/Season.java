package northatlas;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;

/** Everything in this ledger belongs to the world, not to an item, team, client or incarnation. */
public final class Season {
    private Season(){}
    public static final int[] HONORS={2,5,8,11,15,19,24,30};
    public static final int[] LUCKY={3,10,25};
    public static final String[] SOURCES={"Старт","Знакомства","Сюжетные задания","Поручения","Места","Первые победы","Вторые победы","Достижения","Бой","Ремесло","Лаки-блоки","Тайны"};
    public static final int[] MAX={3,6,12,8,8,16,4,8,5,5,3,2};
    public static final int TOTAL=Arrays.stream(MAX).sum();
    public static final String[] BOSS={"Рысь","Сорока","Стекольщик","Морозная ведьма"};
    public static final int ARRIVAL=26;
    public record Landmark(String name,int x,int y,int z){
        public double distance2(double px,double pz){
            double dx=x+.5-px,dz=z+.5-pz;
            return dx*dx+dz*dz;
        }
        public boolean near(double px,double pz){return distance2(px,pz)<=ARRIVAL*ARRIVAL;}
        public int distance(double px,double pz){return (int)Math.round(Math.sqrt(distance2(px,pz)));}
        public int octant(double px,double pz){
            return Math.floorMod((int)Math.round(Math.atan2(x+.5-px,pz-z-.5)*4/Math.PI),8);
        }
    }
    public static final Landmark[] SITES={
        new Landmark("Излучина подо льдом",1608,63,-952),
        new Landmark("Северный перевал",1896,124,-3656),
        new Landmark("Таёжное седло",424,97,-2872),
        new Landmark("Голубые торосы",-200,79,-1976),
        new Landmark("Ледовое поле",1032,63,-904),
        new Landmark("Южная круча",1224,94,360),
        new Landmark("Каменная пустошь",3032,86,-472),
        new Landmark("Каштановая высота",3208,111,-1656)};
    public static final int[] STORY={0,2,4,6,7,9}, SIDE={1,3,5,8,10,11,12,13};
    public static final int[] QUEST=Arrays.stream(QuestDef.ALL).mapToInt(QuestDef::points).toArray();
    public static String quest(int i){return QuestDef.ALL[i].name();}
    public static String giver(int i){return QuestDef.npcName(QuestDef.ALL[i].npc());}
    public static String npc(int i){return QuestDef.npcName(i);}
    static int thresholds(int n,int[] marks){int r=0;for(int k:marks)if(n>=k)r++;return r;}
    static int quests(SkillData.PlayerSkills s){
        int r=0;
        for(int i=0;i<QUEST.length;i++)if(s.quests.contains(QuestDef.ALL[i].id()))r|=1<<i;
        return r;
    }
    private static int points(int mask,int[] ids){
        int n=0;for(int i:ids)if((mask&(1<<i))!=0)n+=QUEST[i];return n;
    }
    private static int raw(SkillData.PlayerSkills s,int[] out){
        CompoundTag n=s.season;
        int q=quests(s), cleared=n.getInt("first")&15;
        int sum=0;
        for(int i=0;i<MAX.length;i++){
            int v=switch(i){
                case 0->3;
                case 1->Integer.bitCount(s.seen&63);
                case 2->points(q,STORY);
                case 3->points(q,SIDE);
                case 4->Integer.bitCount(n.getInt("sites")&255);
                case 5->4*Integer.bitCount(cleared);
                case 6->Integer.bitCount(n.getInt("second")&cleared);
                case 7->thresholds(n.getInt("honors"),HONORS);
                case 8->Integer.bitCount(n.getInt("combat")&31);
                case 9->Integer.bitCount(n.getInt("craft")&31);
                case 10->Math.max(n.getInt("legacyLucky"),thresholds(n.getInt("lucky"),LUCKY));
                default->Integer.bitCount(n.getInt("hidden")&3);
            };
            v=Math.clamp(v,0,MAX[i]);sum+=v;if(out!=null)out[12+i]=v;
        }
        return sum;
    }
    static int earned(SkillData.PlayerSkills s){
        return Math.max(raw(s,null),Math.clamp(s.season.getInt("carried"),0,TOTAL));
    }
    static int balance(SkillData.PlayerSkills s){return Math.max(0,earned(s)-s.debit());}
    public static CompoundTag data(ServerPlayer p){return SkillData.of(p).player(p).season;}
    public static void dirty(ServerPlayer p){SkillData.of(p).setDirty();}
    public static void sync(ServerPlayer p){dirty(p);SkillPackets.send(p,0);}
    static void lucky(ServerPlayer p){
        if(!SkillData.active(p))return;
        var n=data(p);int before=n.getInt("lucky");if(before>=25)return;
        n.putInt("lucky",before+1);dirty(p);
    }
    // Keep R12 offsets for existing menus. Entries 0, 1 and 5 are unused.
    public static final int EARNED=2,SPENT=3,FREE=4,SEEN=6,QUESTS=7,FIRST=8,SECOND=9,SITES_MASK=10,HIDDEN=11,
        ACH=24,KILLS=25,TYPES=26,DEEP=27,BREWS=28,ARMOR=29,FOODS=30,BATTLE=31,CRAFT=32,BLOCKS=33,CARRY=34,
        LOCK=35,COOL=36,MINOR=37,MAJOR=38,PENDING=39,OPEN=40,NONCE=41,CHOICE=42,ALLOWED=43,BINDINGS=44,REFUND=45,LEN=46;
    public static int[] snapshot(ServerPlayer p){
        var s=SkillData.of(p).player(p);var n=s.season;
        int[] a=new int[LEN];
        int base=raw(s,a);
        a[EARNED]=earned(s);a[CARRY]=a[EARNED]-base;a[SPENT]=s.debit();
        a[FREE]=balance(s);
        a[SEEN]=s.seen&63;a[QUESTS]=quests(s);a[FIRST]=n.getInt("first");a[SECOND]=n.getInt("second");
        a[SITES_MASK]=n.getInt("sites");a[HIDDEN]=n.getInt("hidden");a[ACH]=n.getInt("honors");
        a[KILLS]=n.getInt("kills");a[TYPES]=n.getCompound("types").size();a[DEEP]=n.getInt("deep");
        a[BREWS]=n.getCompound("potions").size();a[ARMOR]=n.getInt("armor");a[FOODS]=n.getCompound("foods").size();
        a[BATTLE]=n.getInt("combat");a[CRAFT]=n.getInt("craft");a[BLOCKS]=n.getInt("lucky");
        a[PENDING]=a[FIRST]==15&&!n.getBoolean("great")?1:0;
        return a;
    }
    public static void notifyChanges(ServerPlayer p){
        var s=SkillData.of(p).player(p);
        int e=earned(s);
        if(s.announced==e)return;
        var n=s.season;
        boolean known=n.contains("lastAward");
        int prev=known?n.getInt("lastAward"):e;
        int fresh=Math.max(0,e-prev);
        int[] current=new int[24],last=n.getIntArray("lastSources");raw(s,current);
        String tail="   §bСвободно "+balance(s);
        if(!known){
            p.sendSystemMessage(Component.literal("§6✦ §fСезонный путь"+tail+
                "§7\nНажмите на очки в разделе «Навыки», чтобы выбрать цель."));
        }else if(fresh>0){
            int changed=0,which=0;
            for(int i=0;i<MAX.length;i++)if(current[12+i]>(last.length==MAX.length?last[i]:0)){changed++;which=i;}
            String source=changed==1?SOURCES[which]:"Сезонный путь";
            p.sendSystemMessage(Component.literal("§6✦ +"+fresh+" §f· "+source+tail));
        }else if(n.contains("lastLimit")&&prev>n.getInt("lastLimit")){
            // Old points are already in the ledger. Do not credit them a second time.
            p.sendSystemMessage(Component.literal("§6✦ §fВсе заработанные очки доступны"+tail));
        }
        n.remove("lastLimit");
        n.putInt("lastAward",e);n.putIntArray("lastSources",Arrays.copyOfRange(current,12,24));
        s.announced=e;dirty(p);SkillPackets.send(p,0);
    }
    // Clear only the ranks being revoked. Preserve unlocks, research, legacy map & other ledgers.
    public static void apply(ServerPlayer p,int[] ranks,String[] keys,boolean migrate){
        var db=SkillData.of(p);var s=db.player(p);var n=s.season;
        int old=Math.max(0,s.debit());
        int[] buckets=new int[13];
        for(int i=0;i<SeasonRates.SIZE;i++){
            var row=SeasonRates.get(i);if(row==null)continue;
            int r=Math.clamp(ranks[i],0,row.prices().length);
            int b=row.group();
            if(b>=140)b=switch(i){case 143->6;case 144->7;case 171->11;case 152,153,154,155,156,157,158->3;default->12;};
            int price=row.value(r);
            switch(b){
                case 0->{
                    if(i==0||i==4){
                        int ix=i==0?Skill.FREEZE:Skill.FALL;
                        if(r==0)s.levels[ix]=0;
                    }
                    set(s.survival,SurvivalSkills.key(i),r);
                }
                case 2->s.firearms[i-FirearmSkills.AIM]=r;
                case 3->set(s.arcana,keys[i],r);
                case 4->set(s.stealth,keys[i],r);
                case 7->set(s.defense,DefenseSkills.key(i),r);
                case 11->s.archery[i-ArcherySkills.DRAW]=r;
                case 12->set(s.special,keys[i],r);
            }
            buckets[b]+=Math.max(0,price);
        }
        // Old independent traits (e.g. map radius) survive, outside the seasonal budget.
        // Fall and Freeze are already represented at the new price in survivalSpent.
        int aliases=SeasonRates.value(0,s.levels[Skill.FREEZE])+SeasonRates.value(4,s.levels[Skill.FALL]);
        s.legacySpent=s.spent();
        s.survivalSpent=buckets[0];s.meleeSpent=buckets[1];s.firearmSpent=buckets[2];s.arcanaSpent=buckets[3];
        s.stealthSpent=buckets[4];s.alchemySpent=buckets[6];s.defenseSpent=buckets[7];s.archerySpent=buckets[11];s.specialSpent=buckets[12];
        if(migrate&&!n.getBoolean("v1")){
            n.putBoolean("v1",true);
            int first=n.getInt("first");
            if(s.quests.contains("expedition/watch"))first|=1;
            if(s.quests.contains("expedition/theatre"))first|=2;
            if(s.quests.contains("expedition/glass"))first|=4;
            if(first!=0)n.putInt("first",first);
            n.putInt("legacyLucky",Math.clamp(groundwork.SkillBridge.luckyPoints(p),0,3));
            if(old>0||aliases>0)n.putInt("carried",Math.min(TOTAL,Math.max(old,s.debit())));
        }
        db.setDirty();
    }
    private static void set(Map<String,Integer> map,String key,int r){
        if(key==null||key.isEmpty())throw new IllegalArgumentException("Unregistered seasonal skill");
        if(r==0)map.remove(key);else map.put(key,r);
    }
}
