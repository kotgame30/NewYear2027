package northatlas;

import net.minecraft.server.level.ServerPlayer;

/** Personal defense. The server keeps this ledger separate from the resettable magic tree. */
public final class DefenseSkills {
    private DefenseSkills(){}
    public static final int SKIN=106, SHOT=107, HEAT=108, SPELL=109, BLOOD=110, NULLIFY=111,
        BLAST=112, SPINES=113, REPULSE=114, HORN=115, REAR=116, BOOK=144;
    private static final String[] KEYS={"defense.skin","defense.crossfire","defense.heat","defense.spellward",
        "defense.blood","defense.nullify","defense.blast","defense.spines","defense.repulse",
        "defense.challenge","defense.rear_guard","fw.secret.uncommon.unyielding"};
    private static final int[][] COSTS={{1,1,2},{1,1},{1,2},{1,2},{2,2},{3,3},{2,2},{3,3},{2},{2,3},{1,2},{3,3}};
    public static boolean managed(int id){return (id>=SKIN&&id<=REAR)||id==BOOK;}
    private static int offset(int id){return id==BOOK?11:id-SKIN;}
    public static String key(int id){return managed(id)?KEYS[offset(id)]:"";}
    static int index(String key){
        if(!key.startsWith("defense.")&&!key.equals(KEYS[11]))return -1;
        for(int i=0;i<KEYS.length;i++)if(KEYS[i].equals(key))return i==11?BOOK:SKIN+i;
        return -1;
    }
    static int rank(SkillData.PlayerSkills s,int id){
        return managed(id)?Math.clamp(s.defense.getOrDefault(key(id),0),0,COSTS[offset(id)].length):0;
    }
    public static int owned(ServerPlayer p,int id){return rank(SkillData.of(p).player(p),id);}
    public static int level(ServerPlayer p,int id){return SkillData.active(p)?owned(p,id):0;}
    public static void read(ServerPlayer p,int[] ranks){
        var s=SkillData.of(p).player(p);
        for(int id=SKIN;id<=REAR;id++)ranks[id]=rank(s,id);
        ranks[BOOK]=rank(s,BOOK);
    }
    public static int invested(int[] ranks){
        int sum=0;
        for(int id=SKIN;id<=REAR;id++){
            int[] cost=COSTS[offset(id)];
            for(int j=0;j<Math.min(cost.length,ranks[id]);j++)sum+=cost[j];
        }
        return sum;
    }
    private static boolean ready(SkillData.PlayerSkills s,int id,int expected){
        return switch(id){
            case SKIN,SHOT -> true;
            case HEAT,REPULSE -> rank(s,SKIN)>0;
            case SPELL,REAR -> rank(s,SHOT)>0;
            case BLOOD -> rank(s,SPELL)>0;
            case NULLIFY -> rank(s,BLOOD)>0;
            case BLAST -> rank(s,HEAT)>0;
            case SPINES -> rank(s,BLAST)>0&&rank(s,HORN)>0;
            case HORN -> rank(s,REPULSE)>0&&rank(s,REAR)>0;
            case BOOK -> rank(s,SKIN)>0&&rank(s,SHOT)>0&&rank(s,REPULSE)>0&&(expected==0||rank(s,HORN)>0);
            default -> false;
        };
    }
    /** The book flag and the cross-branch total are supplied by the server's Codex, never a packet. */
    public static boolean learn(ServerPlayer p,int id,int expected,boolean bookRead,int invested){
        if(!managed(id)||expected<0||expected>=COSTS[offset(id)].length||!p.getServer().isSameThread()||!SkillData.active(p))return false;
        if(id==BOOK&&(!bookRead||invested<SeasonRates.gate(BOOK)))return false;
        var db=SkillData.of(p);var s=db.player(p);
        if(rank(s,id)!=expected||!ready(s,id,expected))return false;
        int cost=COSTS[offset(id)][expected];
        if(s.points(groundwork.SkillBridge.luckyPoints(p))<cost)return false;
        s.defense.put(key(id),expected+1);s.defenseSpent+=cost;
        db.setDirty();SkillPackets.send(p,0);return true;
    }
    // R6 only sold two ranks as cross-branch prerequisites. Transfer those debits exactly once.
    static boolean migrate(SkillData.PlayerSkills s){
        boolean changed=false;
        for(int id=SKIN;id<=SHOT;id++){
            Integer old=s.arcana.remove(id==SKIN?"defense.armor":"defense.stance");
            if(old==null)continue;
            changed=true;int[] costs=COSTS[offset(id)];
            int to=Math.clamp(old,0,costs.length),from=rank(s,id);
            if(to<=from)continue;
            int debit=0;for(int i=from;i<to;i++)debit+=costs[i];
            int transfer=Math.min(debit,s.arcanaSpent);
            s.arcanaSpent-=transfer;s.defenseSpent+=transfer;s.defense.put(key(id),to);
        }
        return changed;
    }
}
