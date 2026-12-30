package northatlas;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;

/** Durable Atlas keys. Neither the order of the tabs nor a held weapon owns progress. */
public final class ArcherySkills {
    private ArcherySkills() {}
    public static final int DRAW=159, ARC=160, MARK=161, PIERCE=162,
            STEP=163, POINT_BLANK=164, RAPID=165, FAN=166,
            TRAIL=167, LURE=168, PIN=169, WIRE=170, RAIN=171;
    private static final String[] KEYS={"draw","arc","mark","pierce","step","point_blank","rapid","fan",
            "trail","lure","pin","tripwire"};
    private static final int[][] COSTS={{1,1,2},{1,2},{2,3},{4},{1,1,2},{1,2},{3},{3,3},
            {1,2},{1,2},{2,3},{5},{3,3}};
    public static boolean managed(int id){return id>=DRAW&&id<=RAIN;}
    public static String key(int id){
        return id==RAIN?"fw.secret.epic.northern_archer":managed(id)?"fw.archery."+KEYS[id-DRAW]:"";
    }
    static int limit(int id){return COSTS[id-DRAW].length;}
    private static int rank(SkillData.PlayerSkills s,int id){return managed(id)?s.archery[id-DRAW]:0;}
    public static int owned(ServerPlayer p,int id){return rank(SkillData.of(p).player(p),id);}
    public static int mask(ServerPlayer p){
        var s=SkillData.of(p).player(p);
        int bits=0;
        for(int i=0;i<s.archery.length;i++)bits|=s.archery[i]<<(i*2);
        return bits;
    }
    public static int decode(int mask,int id){return managed(id)?(mask>>>((id-DRAW)*2))&3:0;}
    public static void read(ServerPlayer p,int[] out){
        System.arraycopy(SkillData.of(p).player(p).archery,0,out,DRAW,RAIN-DRAW+1);
    }
    public static int invested(int[] all){
        int n=0;
        for(int i=DRAW;i<RAIN;i++)for(int k=0;k<all[i];k++)n+=COSTS[i-DRAW][k];
        return n;
    }
    public static boolean learn(ServerPlayer p,int id,int expected,boolean known,int ordinary){
        if(!managed(id)||expected<0||expected>=limit(id)||!p.getServer().isSameThread()||!SkillData.active(p))return false;
        var db=SkillData.of(p);var s=db.player(p);
        if(rank(s,id)!=expected)return false;
        if(id==RAIN){
            if(!known||ordinary<SeasonRates.gate(RAIN)||rank(s,ARC)<2||rank(s,FAN)<1||expected>0&&rank(s,PIERCE)<1)return false;
        }else if((id-DRAW)%4!=0&&rank(s,id-1)<1)return false;
        int cost=COSTS[id-DRAW][expected];
        if(s.points(groundwork.SkillBridge.luckyPoints(p))<cost)return false;
        s.archery[id-DRAW]++;
        s.archerySpent+=cost;
        db.setDirty();
        SkillPackets.send(p,0);
        return true;
    }
    static void restore(SkillData.PlayerSkills s,CompoundTag tags){
        s.archerySpent=0;
        for(int i=DRAW;i<=RAIN;i++){
            int n=Math.clamp(tags.getInt(key(i)),0,limit(i));
            s.archery[i-DRAW]=n;
            for(int k=0;k<n;k++)s.archerySpent+=COSTS[i-DRAW][k];
        }
    }
    static CompoundTag save(SkillData.PlayerSkills s){
        var tags=new CompoundTag();
        for(int i=DRAW;i<=RAIN;i++)if(rank(s,i)>0)tags.putInt(key(i),rank(s,i));
        return tags;
    }
}
