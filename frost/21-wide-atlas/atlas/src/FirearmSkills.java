package northatlas;

import net.minecraft.server.level.ServerPlayer;

/** The twelve TaCZ skills are saved with the Atlas wallet, never on a gun. */
public final class FirearmSkills {
    private FirearmSkills(){}
    public static final int AIM=28, RELOAD=29, FIT=30, STANCE=31, SWAP=32, RANGE=33,
        CHECK=34, STEP=35, VOLLEY=36, PICKUP=37, REFIT=38, FEEL=39;
    private static final String[] KEYS={"stability","reload","maintenance","support","swap","focus_mark",
        "stop_mark","reposition","salvo","identify","armorer","profile"};
    private static final int[][] COSTS={{1,1,2},{1,1,2},{2,2},{2,2},{2,2},{2,2},{3,3},{2,2},{5},{1},{2},{3,3}};
    public static boolean managed(int id){return id>=AIM&&id<=FEEL;}
    public static String key(int id){return managed(id)?"fw.ranged."+KEYS[id-AIM]:"";}
    static int limit(int id){return COSTS[id-AIM].length;}
    static int rank(SkillData.PlayerSkills s,int id){return managed(id)?s.firearms[id-AIM]:0;}
    public static int owned(ServerPlayer p,int id){return rank(SkillData.of(p).player(p),id);}
    public static int mask(ServerPlayer p){
        var s=SkillData.of(p).player(p); int result=0;
        for(int i=0;i<s.firearms.length;i++)result|=s.firearms[i]<<(2*i);
        return result;
    }
    public static int decode(int mask,int id){return managed(id)?mask>>>((id-AIM)*2)&3:0;}
    public static void read(ServerPlayer p,int[] out){
        var s=SkillData.of(p).player(p);
        System.arraycopy(s.firearms,0,out,AIM,s.firearms.length);
    }
    public static int invested(int[] all){
        int sum=0;
        for(int id=AIM;id<=FEEL;id++)
            for(int j=0;j<Math.min(all[id],limit(id));j++)sum+=COSTS[id-AIM][j];
        return sum;
    }
    private static boolean ready(SkillData.PlayerSkills s,int id){
        return switch(id){
            case AIM,RELOAD,PICKUP -> true;
            case FIT -> rank(s,REFIT)>0;
            case STANCE -> rank(s,AIM)>0;
            case SWAP -> rank(s,RELOAD)>0||rank(s,PICKUP)>0;
            case RANGE -> rank(s,AIM)>0||rank(s,RELOAD)>0;
            case CHECK -> rank(s,STANCE)>0||rank(s,RANGE)>0;
            case STEP -> rank(s,SWAP)>0;
            case VOLLEY -> rank(s,FEEL)>0&&rank(s,STEP)>0;
            case REFIT -> rank(s,PICKUP)>0;
            case FEEL -> rank(s,RANGE)>0;
            default -> false;
        };
    }
    public static boolean learn(ServerPlayer p,int id,int expected){
        if(!managed(id)||expected<0||expected>=limit(id)||!p.getServer().isSameThread()||!SkillData.active(p))return false;
        var db=SkillData.of(p);var s=db.player(p);
        if(rank(s,id)!=expected||!ready(s,id))return false;
        int cost=COSTS[id-AIM][expected];
        if(s.points(groundwork.SkillBridge.luckyPoints(p))<cost)return false;
        s.firearms[id-AIM]++;
        s.firearmSpent+=cost;
        db.setDirty();
        SkillPackets.send(p,0);
        return true;
    }
    static void restore(SkillData.PlayerSkills s,net.minecraft.nbt.CompoundTag ranks){
        s.firearmSpent=0;
        for(int id=AIM;id<=FEEL;id++){
            int n=Math.clamp(ranks.getInt(key(id)),0,limit(id));
            s.firearms[id-AIM]=n;
            for(int k=0;k<n;k++)s.firearmSpent+=COSTS[id-AIM][k];
        }
    }
    static net.minecraft.nbt.CompoundTag save(SkillData.PlayerSkills s){
        var ranks=new net.minecraft.nbt.CompoundTag();
        for(int id=AIM;id<=FEEL;id++)if(rank(s,id)>0)ranks.putInt(key(id),rank(s,id));
        return ranks;
    }
}
