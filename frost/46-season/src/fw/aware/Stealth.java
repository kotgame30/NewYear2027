package fw.aware;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import northatlas.AtlasPoints;

/** Server rules. UI indices are transient. Only stable Atlas keys and paid ranks are saved. */
@EventBusSubscriber(modid="frosteye")
final class Stealth {
    record Skill(String key, String tag, int[] prices, int[][] needs) {}
    static final Skill[] skills={
        new Skill("stealth.steps","fw_steps",northatlas.SeasonRates.costs(76),new int[][]{}), // 76
        new Skill("stealth.crouch","fw_crouch",northatlas.SeasonRates.costs(77),new int[][]{}), // 77
        new Skill("stealth.trace","fw_trace",northatlas.SeasonRates.costs(78),new int[][]{}), // 78
        new Skill("stealth.survey","fw_stealth_survey",northatlas.SeasonRates.costs(79),new int[][]{}), // 79
        new Skill("stealth.decoy","fw_decoy",northatlas.SeasonRates.costs(80),new int[][]{{78,1}}), // 80
        new Skill("stealth.shadowHit","fw_shadow",northatlas.SeasonRates.costs(81),new int[][]{{76,1}}), // 81
        new Skill("stealth.weakSpot","fw_pierce",northatlas.SeasonRates.costs(82),new int[][]{{77,1}}), // 82
        new Skill("stealth.cloak","fw_cloak",northatlas.SeasonRates.costs(83),new int[][]{{76,2},{77,1}}), // 83
        new Skill("stealth.smoke","fw_smoke",northatlas.SeasonRates.costs(84),new int[][]{{79,1}}), // 84
        new Skill("stealth.jump","fw_dash",northatlas.SeasonRates.costs(85),new int[][]{{77,1}}), // 85
        new Skill("stealth.throw","fw_throw",northatlas.SeasonRates.costs(86),new int[][]{{76,1}}), // 86
        new Skill("stealth.rush","fw_rush",northatlas.SeasonRates.costs(87),new int[][]{{85,2},{81,2}}), // 87
        new Skill("stealth.device","fw_mark",northatlas.SeasonRates.costs(88),new int[][]{{79,1},{80,1}}), // 88
        new Skill("stealth.recover","fw_recover",northatlas.SeasonRates.costs(89),new int[][]{{78,2},{77,1}}), // 89
        new Skill("stealth.spot","fw_spot",northatlas.SeasonRates.costs(90),new int[][]{{79,1}}), // 90
    };

    // Avoid allocating tag names on every ordinary mob scan and player tick.
    private static final String[][] TAGS=new String[skills.length][];
    static {
        for(int i=0;i<skills.length;i++){
            var skill=skills[i];
            TAGS[i]=new String[skill.prices.length];
            for(int j=0;j<TAGS[i].length;j++)
                TAGS[i][j]=(i+76==79||i+76==87)?skill.tag:skill.tag+(j+1);
        }
    }
    static boolean managed(int id){return id>=76 && id<76+skills.length;}
    static String paidKey(int id){return skills[id-76].key;}
    static int paid(ServerPlayer p,int id){
        if(!managed(id))return 0;
        var skill=skills[id-76];
        return Math.clamp(AtlasPoints.stealth(p,skill.key),0,skill.prices.length);
    }
    // Old operator commands remain useful on the test stand. They never spend,
    // unlock prerequisites, or count towards a specialization's investment.
    static int override(ServerPlayer p,int id){
        var tags=p.getTags();
        if(tags.isEmpty())return 0;
        var names=TAGS[id-76];
        for(int i=names.length;i>0;i--)if(tags.contains(names[i-1]))return i;
        return 0;
    }
    static int rank(ServerPlayer p,int id){
        return managed(id)?Math.max(paid(p,id),override(p,id)):0;
    }
    // Bindings and purchases persist while the campaign is paused. Only effects are gated.
    static int effect(ServerPlayer p,int id){
        int admin=override(p,id);
        int owned=paid(p,id);
        return owned>admin&&AtlasPoints.canUse(p)?owned:admin;
    }
    static int[] read(ServerPlayer p){
        int[] ranks=new int[skills.length];
        for(int i=0;i<ranks.length;i++)ranks[i]=rank(p,i+76);
        return ranks;
    }
    static boolean learn(ServerPlayer p,int id,int expected){
        if(!managed(id)||expected<0||!AtlasPoints.canUse(p))return false;
        var s=skills[id-76];
        if(expected>=s.prices.length||paid(p,id)!=expected||rank(p,id)!=expected)return false;
        for(var req:s.needs)if(paid(p,req[0])<req[1])return false;
        if(!AtlasPoints.chargeStealth(p,s.key,expected,s.prices[expected]))return false;
        if(expected==0)for(String recipe:recipes(id)){
            p.serverLevel().getRecipeManager().byKey(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("frosteye",recipe))
                .ifPresent(h->p.awardRecipes(java.util.List.of(h)));
        }
        if(id==77)Crouch.apply(p);
        if(id==80||id==90)fw.tracks.Tracks.syncSkills(p);
        Melee.state(p).clockChanged=true;
        return true;
    }
    static java.util.List<String> recipes(int id){
        return switch(id){
            case 82->java.util.List.of("dagger","short_sword");
            case 86->java.util.List.of("throwing_knife");
            default->java.util.List.of();
        };
    }
    static void link(){
        fw.tracks.Tracks.onRead(Tracker11::read);
        fw.tracks.Tracks.bind((p,key)->switch(key){
            case "tracks"->AtlasPoints.canUse(p)?Math.max(effect(p,90),Chapters.has(p,Chapters.AGE)||Trials11.active(p,13)!=null?1:0):0;
            case "trace"->effect(p,78);
            case "decoy"->effect(p,80);
            case "spot"->effect(p,90);
            default->0;
        });
    }
    static void inspect(ServerPlayer p){
        if(rank(p,90)==0||!AtlasPoints.canUse(p))return;
        p.closeContainer();
        fw.tracks.Tracks.inspect(p);
    }

    static boolean target(ServerPlayer p,LivingEntity t){
        if(t instanceof net.minecraft.world.entity.Mob mob){
            var id=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
            if(id.getNamespace().equals("rimewild")&&id.getPath().equals("snowhare"))return false;
        }
        return p.level()==t.level()&&t.isAlive()&&!t.isRemoved()&&t.isAttackable()
            &&!t.isInvulnerable()&&!Aim.allied(p,t)&&Reactions.hostile(p,t);
    }
    static boolean visible(ServerPlayer p,LivingEntity t){
        return target(p,t)&&!t.isInvisibleTo(p)&&p.hasLineOfSight(t)&&!Smoke.blocked(p,t)
            &&!(t instanceof ServerPlayer q&&Cloak.active.containsKey(q));
    }
    static boolean occupied(ServerPlayer p){
        return Knife.pending.containsKey(p)||Rush.runs.containsKey(p);
    }
    static boolean ready(ServerPlayer p,int id){
        if(id<83||id>88)return true;
        if(p.containerMenu!=p.inventoryMenu||p.isSleeping()||p.isRemoved()||p.isSpectator()||!p.isAlive()
            ||(!AtlasPoints.canUse(p)&&override(p,id)==0))return false;
        var m=Melee.active.get(p);
        if(occupied(p)||Mastery.busy(p)||Magic.busy(p)||m!=null&&(m.busy()||m.stepEnd>Melee.now(p))
            ||p.isUsingItem()||p.getPersistentData().getLong("fwMeleeLock")>Melee.now(p)){
            Cloak.msg(p,"Завершите текущий приём");return false;
        }
        return true;
    }
    // Old optional hotkeys use exactly the same assigned-slot path.
    static int assigned(ServerPlayer p,int skill){
        if(p.containerMenu!=p.inventoryMenu)return -1;
        for(int i=0;i<3;i++)if(Loadout.get(p,i)==skill)return i;
        Cloak.msg(p,rank(p,skill)>0?"Перетащите навык в активную ячейку":"Навык не изучен");
        return -1;
    }
    static boolean quick(ServerPlayer p,int skill,int forward,int left){
        int slot=assigned(p,skill);if(slot<0)return false;
        new Loadout.Request(-1,slot,forward,left).handle(p);return true;
    }
    static void clear(ServerPlayer p){
        Knife.pending.remove(p);Rush.runs.remove(p);Shadow.states.remove(p);Pierce.cancel(p);
    }
    @SubscribeEvent public static void leave(PlayerEvent.PlayerLoggedOutEvent e){
        if(e.getEntity() instanceof ServerPlayer p)clear(p);
    }
    @SubscribeEvent public static void change(PlayerEvent.PlayerChangedDimensionEvent e){
        if(e.getEntity() instanceof ServerPlayer p)clear(p);
    }
    @SubscribeEvent public static void clone(PlayerEvent.Clone e){
        if(!(e.getOriginal() instanceof ServerPlayer old)||!(e.getEntity() instanceof ServerPlayer p))return;
        clear(old);
        var src=old.getPersistentData();var dst=p.getPersistentData();
        for(String key:COOLDOWNS)if(src.contains(key))dst.putLong(key,src.getLong(key));
        if(src.contains("fwVeilSpan"))dst.putInt("fwVeilSpan",src.getInt("fwVeilSpan"));
    }
    // First eight entries follow the stealth slot order, 81–88.
    static final String[] COOLDOWNS={"fwShadowUntil","fwPierceUntil","fwVeilUntil","fwSmokeUntil",
        "fwDashUntil","fwThrowUntil","fwRushUntil","fwMarkUntil","fwSharedDashUntil","fwStealthAfterMelee","fwDecoyUntil","fwLookUntil"};
}
