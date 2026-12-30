package northatlas;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;

/** Persistent Survival branch. The index is used for the current book only. */
public final class SurvivalSkills {
    private SurvivalSkills() {}
    public static final int COLD=0, RATION=1, ENDURANCE=2, SNOW=3, FALL=4, REPAIR=5, REST=6, AID=7, PORTER=8, COUNT=9;
    private static final String[] KEYS={"fw.survival.freeze","fw.survival.ration","fw.survival.endurance",
        "fw.survival.soft_step","fw.survival.fall","fw.survival.repair","fw.survival.rest",
        "fw.survival.first_aid","fw.survival.porter"};
    private static final int[][] COSTS={SeasonRates.costs(0),SeasonRates.costs(1),SeasonRates.costs(2),SeasonRates.costs(3),SeasonRates.costs(4),SeasonRates.costs(5),SeasonRates.costs(6),SeasonRates.costs(7),SeasonRates.costs(8)};
    public static boolean managed(int id){return id>=0&&id<COUNT;}
    public static String key(int id){return KEYS[id];}
    public static int index(String key){
        if(!key.startsWith("fw.survival."))return -1;
        for(int i=0;i<COUNT;i++)if(KEYS[i].equals(key))return i;
        return -1;
    }
    static int legacy(SkillData.PlayerSkills s,int id){
        return switch(id){case COLD->s.levels[Skill.FREEZE];case FALL->s.levels[Skill.FALL];default->0;};
    }
    static int rank(SkillData.PlayerSkills s,int id){
        if(!managed(id))return 0;
        return Math.max(legacy(s,id),Math.clamp(s.survival.getOrDefault(KEYS[id],0),0,COSTS[id].length));
    }
    public static int owned(ServerPlayer p,int id){return rank(SkillData.of(p).player(p),id);}
    public static int packed(ServerPlayer p){
        if(!SkillData.active(p))return 0;
        var s=SkillData.of(p).player(p);
        int bits=0;for(int i=0;i<COUNT;i++)bits|=rank(s,i)<<(i*2);
        return bits;
    }
    public static int level(ServerPlayer p,int id){return SkillData.active(p)?owned(p,id):0;}
    /** Visible ranks include legacy progress. Amounts actually debited remain in separate ledgers. */
    public static int invested(int[] ranks){
        int value=0;
        for(int i=0;i<COUNT;i++)for(int j=0;j<Math.min(COSTS[i].length,ranks[i]);j++)value+=COSTS[i][j];
        return value;
    }
    static boolean ready(SkillData.PlayerSkills s,int id){
        return switch(id){
            case COLD,RATION,FALL,PORTER -> true;
            case ENDURANCE -> rank(s,RATION)>0||rank(s,FALL)>0;
            case SNOW -> rank(s,COLD)>0;
            case REPAIR -> rank(s,PORTER)>0;
            case REST -> rank(s,RATION)>0&&(rank(s,ENDURANCE)>0||rank(s,AID)>0);
            case AID -> rank(s,RATION)>0||rank(s,PORTER)>0;
            default -> false;
        };
    }
    public static boolean learn(ServerPlayer p,int id,int expected){
        if(!managed(id)||expected<0||expected>=COSTS[id].length||!p.getServer().isSameThread()||!SkillData.active(p))return false;
        var db=SkillData.of(p);var s=db.player(p);
        if(rank(s,id)!=expected||!ready(s,id))return false;
        int price=COSTS[id][expected];
        if(s.points(groundwork.SkillBridge.luckyPoints(p))<price)return false;
        s.survival.put(KEYS[id],expected+1);s.survivalSpent+=price;
        db.setDirty();SkillPackets.send(p,0);return true;
    }
    /** Round to the nearest whole level. Truncating 20% always lost the entire
     * first rank on a normal three- or four-material repair. */
    public static int discount(int levels,int rank){
        return rank<=0||levels<=1||levels>=40?0:Math.min(levels-1,(levels*Math.min(rank,2)+2)/5);
    }
    /** Quote against the original vanilla price. The extra durability must never
     * lower the material count enough to sneak a 40-level operation past the cap. */
    public static boolean repairEligible(ItemStack in, ItemStack material, String name){
        if(in.isEmpty()||!in.isDamaged()||material.isEmpty()||material.is(in.getItem())||material.is(Items.ENCHANTED_BOOK)
            ||!BuiltInRegistries.ITEM.getKey(in.getItem()).getNamespace().equals("minecraft")
            ||!in.getItem().isValidRepairItem(in,material))return false;
        if(name==null||net.minecraft.util.StringUtil.isBlank(name)){
            if(in.has(DataComponents.CUSTOM_NAME))return false;
        }else if(!name.equals(in.getHoverName().getString()))return false;
        int per=in.getMaxDamage()/4;
        if(per<=0)return false;
        int units=Math.min(material.getCount(),Math.ceilDiv(in.getDamageValue(),per));
        return (long)in.getOrDefault(DataComponents.REPAIR_COST,0)+material.getOrDefault(DataComponents.REPAIR_COST,0)+units<40;
    }
    // Before R5 four survival nodes were temporarily charged to Arcana. Move only that
    // part of the debit. A legacy FREEZE level was paid for by the old tree already.
    static void migrate(SkillData.PlayerSkills s){
        for(int i:new int[]{COLD,SNOW,REPAIR,PORTER}){
            Integer old=s.arcana.remove(KEYS[i]);if(old==null)continue;
            int to=Math.clamp(old,0,COSTS[i].length),from=rank(s,i);
            if(to<=from)continue;
            int sum=0;for(int j=from;j<to;j++)sum+=COSTS[i][j];
            int transfer=Math.min(sum,s.arcanaSpent);
            s.arcanaSpent-=transfer;s.survivalSpent+=transfer;s.survival.put(KEYS[i],to);
        }
    }
}
