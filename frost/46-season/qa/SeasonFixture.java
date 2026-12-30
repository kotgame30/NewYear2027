package northatlas;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.*;
public final class SeasonFixture{
    public static void blank(ServerPlayer p)throws Exception{
        var users=SkillData.class.getDeclaredField("users");users.setAccessible(true);
        ((java.util.Map<?,?>)users.get(SkillData.of(p))).remove(p.getUUID());SkillData.of(p).setDirty();
    }
    public static void discover(ServerPlayer p,int mask){var db=SkillData.of(p);db.player(p).seen=mask;db.setDirty();}
    public static boolean record(ServerPlayer p,int i){var db=SkillData.of(p);return db.recordQuest(db.player(p),QuestDef.ALL[i]);}
    public static void fund(ServerPlayer p,int value){Season.data(p).putInt("carried",value);Season.dirty(p);}
    public static boolean reload(ServerPlayer p){
        var db=SkillData.of(p);var s=db.player(p);var src=db.save(new CompoundTag(),p.registryAccess());
        var after=SkillData.load(src,p.registryAccess());var r=after.player(p);
        return s.season.equals(r.season)&&s.debit()==r.debit()&&r.points(5000)==s.points(0)&&s.quests.equals(r.quests)&&s.seen==r.seen;
    }
    public static boolean r12(ServerPlayer p,int day,int expected){
        var db=SkillData.of(p);var src=db.save(new CompoundTag(),p.registryAccess());
        src.putInt("seasonDay",day);src.putLong("seasonStart",Long.MAX_VALUE-12);src.putString("seasonZone","Asia/Yekaterinburg");
        for(var t:src.getList("users",10)){
            var e=(CompoundTag)t;
            if(e.getUUID("id").equals(p.getUUID()))e.getCompound("season").putInt("lastLimit",12);
        }
        var migrated=SkillData.load(src,p.registryAccess());
        var s=migrated.player(p);var dst=migrated.save(new CompoundTag(),p.registryAccess());
        return !dst.contains("seasonDay")&&!dst.contains("seasonZone")&&!dst.contains("seasonStart")
            &&s.points(0)==expected&&s.debit()==db.player(p).debit()&&s.seen==db.player(p).seen
            &&s.quests.equals(db.player(p).quests)&&SkillData.load(dst,p.registryAccess()).player(p).points(0)==expected;
    }
    public static void npcQuest(ServerPlayer p,int i)throws Exception{
        var data=QuestLedger.of(p).page(p);
        var finish=QuestSystem.class.getDeclaredMethod(System.getProperty("fw.case").equals("campaign")?"finish":"deliver",ServerPlayer.class,QuestLedger.Page.class,int.class);finish.setAccessible(true);
        var state=QuestSystem.class.getDeclaredMethod("state",ServerPlayer.class,QuestLedger.Page.class,int.class);state.setAccessible(true);
        data.phase[i]=1;
        if((int)state.invoke(null,p,data,i)==QuestPackets.READY)throw new AssertionError("free hand-in");
        Item[][] pairs={{Items.SPRUCE_SAPLING,Items.SNOWBALL},{Items.LANTERN,Items.CHAIN},{Items.SWEET_BERRIES,Items.GLASS_BOTTLE},{Items.SPRUCE_FENCE,Items.COPPER_INGOT}};
        for(var item:pairs[i-10])p.getInventory().add(new ItemStack(item));
        if((int)state.invoke(null,p,data,i)!=QuestPackets.READY)throw new AssertionError("no ready");
        if(!(boolean)finish.invoke(null,p,data,i))throw new AssertionError("hand-in failed");
        if(!p.getInventory().isEmpty())throw new AssertionError("not consumed");
        if(System.getProperty("fw.case").equals("campaign")){
            if(!(boolean)finish.invoke(null,p,data,i))throw new AssertionError("idempotency");
        }else if(!record(p,i)||record(p,i))throw new AssertionError("idempotency");
        data.phase[i]=2;QuestLedger.of(p).setDirty();
    }
    public static boolean legacyAliases(ServerPlayer p){
        var db=SkillData.of(p);var s=db.player(p);s.season.remove("v1");s.levels[Skill.SCOUT]=2;s.levels[Skill.FALL]=3;s.levels[Skill.FREEZE]=1;
        s.legacySpent=2;db.setDirty();return true;
    }
    public static boolean scoutOnly(ServerPlayer p){
        var s=SkillData.of(p).player(p);
        return s.levels[Skill.SCOUT]==2&&s.levels[Skill.FALL]==0&&s.levels[Skill.FREEZE]==0;
    }
    public static void old(ServerPlayer p){
        var db=SkillData.of(p);var s=db.player(p);s.quests.add("qa-r11-720");s.quests.add("variety#2");s.quests.add("expedition/theatre");
        s.survival.put(SurvivalSkills.key(0),1);s.survival.put(SurvivalSkills.key(1),1);s.survival.put(SurvivalSkills.key(2),3);s.survivalSpent=9;
        s.season.remove("v1");db.setDirty();
    }
}
