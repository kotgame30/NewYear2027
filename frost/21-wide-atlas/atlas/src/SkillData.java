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
        final Map<String,Integer> arcana=new HashMap<>();
        final Map<String,Integer> stealth=new HashMap<>();
        final Map<String,Integer> survival=new HashMap<>();
        final Map<String,Integer> defense=new HashMap<>();
        final int[] firearms=new int[FirearmSkills.FEEL-FirearmSkills.AIM+1];
        int firearmSpent;
        // New specialisation nodes share the existing wallet. Pre-R11 roots stay in their original ledgers.
        final Map<String,Integer> special=new HashMap<>();
        int specialSpent;
        final int[] archery=new int[ArcherySkills.RAIN-ArcherySkills.DRAW+1];
        int archerySpent;
        int seen, legacySpent, alchemySpent, meleeSpent, arcanaSpent, stealthSpent, survivalSpent, defenseSpent;
        int spent(){int sum=0;for(int n:levels)sum+=n*(n+1)/2;return sum;}
        int points(int lucky){
            return Math.max(0,Integer.bitCount(seen&((1<<Sites.values().length)-1))+quests.size()+lucky+legacySpent-spent()-alchemySpent-meleeSpent-arcanaSpent-stealthSpent-survivalSpent-defenseSpent-firearmSpent-archerySpent-specialSpent);
        }
    }
    static SkillData of(ServerPlayer p){return p.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY,KEY);}
    PlayerSkills player(ServerPlayer p){return users.computeIfAbsent(p.getUUID(),u->new PlayerSkills());}
    static boolean active(ServerPlayer p){return p!=null&&!p.isFakePlayer()&&!p.hasDisconnected()&&p.level().dimension()==Level.OVERWORLD&&p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&p.isAlive()&&p.level().getWorldBorder().isWithinBounds(p.blockPosition())&&!groundwork.SkillBridge.paused(p);}
    void discover(ServerPlayer p){
        if(!active(p))return;
        var s=player(p);
        int n=AtlasMod.data(p).page(p.getUUID()).seen&((1<<Sites.values().length)-1);
        if((s.seen|n)!=s.seen){s.seen|=n;setDirty();SkillPackets.send(p,0);}
    }
    // Store one entry per awarded point, guarding the entire quest with its stable ID.
    boolean recordQuest(PlayerSkills skills,QuestDef quest){
        if(quest.points()==0)return false;
        boolean changed=skills.quests.add(quest.id());
        if(quest.points()==2)changed|=skills.quests.add(quest.id()+"#2");
        if(changed)setDirty();
        return changed;
    }
    boolean buy(ServerPlayer p,int id,int expected){
        if(!active(p)||id<0||id>=Skill.ALL.length)return false;
        if(id==Skill.SCOUT)return false; // Existing map progress survives. No purchases from an obsolete page.
        if(id==Skill.FREEZE||id==Skill.FALL)return SurvivalSkills.learn(p,id==Skill.FREEZE?SurvivalSkills.COLD:SurvivalSkills.FALL,expected);
        PlayerSkills s=player(p);
        if(s.levels[id]!=expected||effective(s,id)!=expected||expected>=Skill.ALL[id].max()||s.points(groundwork.SkillBridge.luckyPoints(p))<expected+1)return false;
        s.levels[id]++;setDirty();return true;
    }
    private static int effective(PlayerSkills s,int id){
        // Old purchases and their new atlas aliases describe the same trait.
        int fresh=switch(id){
            case Skill.FREEZE->SurvivalSkills.rank(s,SurvivalSkills.COLD);
            case Skill.FALL->SurvivalSkills.rank(s,SurvivalSkills.FALL);
            default->0;
        };
        return Math.max(s.levels[id],Math.min(fresh,Skill.ALL[id].max()));
    }
    static int level(ServerPlayer p,int id){return active(p)?effective(of(p).player(p),id):0;}
    static boolean retired(String key){
        return key.startsWith("fw.cartography.")||key.startsWith("fw.commerce.");
    }
    // Only three prerequisite nodes in these two branches ever charged the server wallet.
    // Preview-only ranks carry no debit. Keep the independently earned legacy map radius.
    private static int removePurchase(PlayerSkills s,String key,int from,int... prices){
        Integer to=s.arcana.remove(key);
        if(to==null)return 0;
        int refund=0;
        for(int i=from;i<Math.min(to,prices.length);i++)refund+=prices[i];
        return refund;
    }
    private static boolean retireBranches(PlayerSkills s){
        int count=s.arcana.size();
        int refund=removePurchase(s,"fw.cartography.survey",s.levels[Skill.SCOUT],1,1,2)
            +removePurchase(s,"fw.commerce.appraise",0,1,1)
            +removePurchase(s,"fw.commerce.craft",0,2,2);
        s.arcana.keySet().removeIf(SkillData::retired);
        // Discharge the old balance once. Never add quest awards or a second refund
        // on the next load, even for an incomplete saved record.
        s.arcanaSpent=Math.max(0,s.arcanaSpent-refund);
        return count!=s.arcana.size();
    }
    static SkillData load(CompoundTag root,HolderLookup.Provider lookup){
        var db=new SkillData();for(Tag t:root.getList("users",Tag.TAG_COMPOUND)){
            var e=(CompoundTag)t;if(!e.hasUUID("id"))continue;var s=new PlayerSkills();
            var arr=e.getIntArray("levels");for(int i=0;i<Math.min(arr.length,s.levels.length);i++)s.levels[i]=Math.clamp(arr[i],0,Skill.ALL[i].max());
            s.seen=e.getInt("seen")&((1<<Sites.values().length)-1);
            for(Tag q:e.getList("quests",Tag.TAG_STRING))s.quests.add(q.getAsString());
            // Keep bought ranks in old previews, but do not carry over unspent exploration points.
            s.legacySpent=e.contains("legacySpent",Tag.TAG_INT)
                ?Math.clamp(e.getInt("legacySpent"),0,s.spent())
                :Math.max(0,s.spent()-Integer.bitCount(s.seen));
            s.stealthSpent=Math.max(0,e.getInt("stealthSpent"));
            var stealth=e.getCompound("stealth");
            for(String key:stealth.getAllKeys())if(stealth.getInt(key)>0)s.stealth.put(key,Math.min(3,stealth.getInt(key)));
            s.arcanaSpent=Math.max(0,e.getInt("arcanaSpent"));
            var ranks=e.getCompound("arcana");
            for(String key:ranks.getAllKeys())if(ranks.getInt(key)>0)s.arcana.put(key,Math.min(3,ranks.getInt(key)));
            s.survivalSpent=Math.max(0,e.getInt("survivalSpent"));
            var survival=e.getCompound("survival");
            for(String key:survival.getAllKeys())if(survival.getInt(key)>0)s.survival.put(key,Math.min(3,survival.getInt(key)));
            FirearmSkills.restore(s,e.getCompound("firearms"));
            ArcherySkills.restore(s,e.getCompound("archery"));
            s.specialSpent=Math.max(0,e.getInt("specialSpent"));
            var spec=e.getCompound("specRanks");
            for(String key:spec.getAllKeys())if(key.startsWith("fw.spec.")&&spec.getInt(key)>0)s.special.put(key,Math.min(3,spec.getInt(key)));
            s.defenseSpent=Math.max(0,e.getInt("defenseSpent"));
            var defense=e.getCompound("defense");
            for(String key:defense.getAllKeys())if(DefenseSkills.index(key)>=0&&defense.getInt(key)>0)s.defense.put(key,Math.min(3,defense.getInt(key)));
            SurvivalSkills.migrate(s);
            if(DefenseSkills.migrate(s))db.setDirty();
            if(retireBranches(s))db.setDirty();
            s.meleeSpent=Math.max(0,e.getInt("meleeSpent"));s.alchemySpent=Math.max(0,e.getInt("alchemySpent"));db.users.put(e.getUUID("id"),s);
        }return db;
    }
    @Override public CompoundTag save(CompoundTag root,HolderLookup.Provider lookup){
        var entries=new ListTag();users.forEach((u,s)->{var e=new CompoundTag();e.putUUID("id",u);e.putIntArray("levels",s.levels.clone());
            var q=new ListTag();s.quests.forEach(id->q.add(StringTag.valueOf(id)));e.put("quests",q);
            var stealth=new CompoundTag();s.stealth.forEach(stealth::putInt);e.put("stealth",stealth);e.putInt("stealthSpent",s.stealthSpent);
            var survival=new CompoundTag();s.survival.forEach(survival::putInt);e.put("survival",survival);e.putInt("survivalSpent",s.survivalSpent);
            e.put("firearms",FirearmSkills.save(s));
            if(s.archerySpent>0)e.put("archery",ArcherySkills.save(s));
            if(!s.special.isEmpty()){
                var spec=new CompoundTag();s.special.forEach(spec::putInt);e.put("specRanks",spec);
                e.putInt("specialSpent",s.specialSpent);
            }
            var defense=new CompoundTag();s.defense.forEach(defense::putInt);e.put("defense",defense);e.putInt("defenseSpent",s.defenseSpent);
            var ranks=new CompoundTag();s.arcana.forEach(ranks::putInt);e.put("arcana",ranks);e.putInt("arcanaSpent",s.arcanaSpent);
            e.putInt("meleeSpent",s.meleeSpent);e.putInt("alchemySpent",s.alchemySpent);e.putInt("seen",s.seen);e.putInt("legacySpent",s.legacySpent);entries.add(e);});
        root.put("users",entries);return root;
    }
}
