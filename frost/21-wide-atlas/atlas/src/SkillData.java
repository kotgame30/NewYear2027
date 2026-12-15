package northatlas;
import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
final class SkillData extends SavedData{
    private static final String KEY="frostwar_northern_skills_v1";
    private static final Factory<SkillData> FACTORY=new Factory<>(SkillData::new,SkillData::load);
    private final Map<UUID,PlayerSkills> users=new HashMap<>();
    static final class PlayerSkills{
        final int[] levels=new int[Skill.ALL.length];
        final Set<String> quests=new HashSet<>();
        int seen, legacySpent;
        int spent(){int sum=0;for(int n:levels)sum+=n*(n+1)/2;return sum;}
        int points(int lucky){
            return Math.max(0,Integer.bitCount(seen&31)+quests.size()+lucky+legacySpent-spent());
        }
    }
    static SkillData of(ServerPlayer p){return p.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY,KEY);}
    PlayerSkills player(ServerPlayer p){return users.computeIfAbsent(p.getUUID(),u->new PlayerSkills());}
    static boolean active(ServerPlayer p){return p.level().dimension()==Level.OVERWORLD&&p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&p.isAlive()&&p.level().getWorldBorder().isWithinBounds(p.blockPosition())&&!groundwork.SkillBridge.paused(p);}
    void discover(ServerPlayer p){
        if(!active(p))return;
        var s=player(p);
        int n=AtlasMod.data(p).page(p.getUUID()).seen&31;
        if((s.seen|n)!=s.seen){s.seen|=n;setDirty();SkillPackets.send(p,0);}
    }
    // Call once a real quest is completed; recording the ID makes retries safe.
    static boolean awardQuest(ServerPlayer p,String id){
        if(id==null||id.isBlank()||!active(p))return false;
        var db=of(p);
        if(!db.player(p).quests.add(id))return false;
        db.setDirty();SkillPackets.send(p,0);
        p.sendSystemMessage(net.minecraft.network.chat.Component.literal("+1 очко навыков за квест"));
        return true;
    }
    boolean buy(ServerPlayer p,int id,int expected){
        if(id<0||id>=Skill.ALL.length)return false;
        PlayerSkills s=player(p);
        if(s.levels[id]!=expected||expected>=Skill.ALL[id].max()||s.points(groundwork.SkillBridge.luckyPoints(p))<expected+1)return false;
        s.levels[id]++;setDirty();return true;
    }
    static int level(ServerPlayer p,int id){return active(p)?of(p).player(p).levels[id]:0;}
    static SkillData load(CompoundTag root,HolderLookup.Provider lookup){
        var db=new SkillData();for(Tag t:root.getList("users",Tag.TAG_COMPOUND)){
            var e=(CompoundTag)t;if(!e.hasUUID("id"))continue;var s=new PlayerSkills();
            var arr=e.getIntArray("levels");for(int i=0;i<Math.min(arr.length,s.levels.length);i++)s.levels[i]=Math.clamp(arr[i],0,Skill.ALL[i].max());
            s.seen=e.getInt("seen")&31;
            for(Tag q:e.getList("quests",Tag.TAG_STRING))s.quests.add(q.getAsString());
            // Keep bought ranks in old previews, but do not carry over unspent exploration points.
            s.legacySpent=e.contains("legacySpent",Tag.TAG_INT)
                ?Math.clamp(e.getInt("legacySpent"),0,s.spent())
                :Math.max(0,s.spent()-Integer.bitCount(s.seen));
            db.users.put(e.getUUID("id"),s);
        }return db;
    }
    @Override public CompoundTag save(CompoundTag root,HolderLookup.Provider lookup){
        var entries=new ListTag();users.forEach((u,s)->{var e=new CompoundTag();e.putUUID("id",u);e.putIntArray("levels",s.levels);
            var q=new ListTag();s.quests.forEach(id->q.add(StringTag.valueOf(id)));e.put("quests",q);
            e.putInt("seen",s.seen);e.putInt("legacySpent",s.legacySpent);entries.add(e);});
        root.put("users",entries);return root;
    }
}
