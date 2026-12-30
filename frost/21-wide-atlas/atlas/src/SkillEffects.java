package northatlas;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.ArrowLooseEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.BreakSpeed;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import weather2.ServerTickHandler;
import weather2.weathersystem.storm.WeatherObjectParticleStorm;

public final class SkillEffects {
    private static final String SPAWNER="frost_skill_spawner";
    private static final WeakHashMap<ServerPlayer,State> PROGRESS=new WeakHashMap<>();
    private static final class State{
        int fireStreak,frozenPrev,frozenBank,rest,wxTicks;
        boolean inFire;
        long combat=-1000,warm=-1,warn=-1,stormId=-1;
        double stormDistance=Double.NaN;
        Vec3 stormPos;
    }
    private static State state(ServerPlayer p){return PROGRESS.computeIfAbsent(p,k->new State());}
    static void install(){
        groundwork.SkillBridge.bonus=(p,id)->bonus(p,id);
        groundwork.SkillBridge.luckyAwarded=p->{
            SkillPackets.send(p,0);
            p.sendSystemMessage(Component.literal("+1 очко навыков из лаки-блока"));
        };
        var bus=NeoForge.EVENT_BUS;
        bus.addListener(SkillEffects::playerTick);
        bus.addListener(EventPriority.LOW,SkillEffects::landing);
        bus.addListener(SkillEffects::damage);
        bus.addListener(SkillEffects::bow);
        bus.addListener(SkillEffects::wood);
        bus.addListener(SkillEffects::food);
        bus.addListener(SkillEffects::spawn);
        bus.addListener(SkillEffects::xp);
    }
    public static int bonus(ServerPlayer p,int id){return Skill.value(id,SkillData.level(p,id));}
    public static int level(ServerPlayer p,int id){return SkillData.level(p,id);}
    public static int localLevel(Player p,int id){return p instanceof ServerPlayer sp?level(sp,id):p.level().isClientSide&&p.isLocalPlayer()?SkillPackets.levels[id]:0;}
    private static void landing(LivingDamageEvent.Pre e){
        if(e.getEntity() instanceof ServerPlayer p && e.getSource().is(DamageTypes.FALL)){
            int v=bonus(p,Skill.FALL);if(v>0)e.setNewDamage(e.getNewDamage()*(100-v)/100f);
        }
    }
    private static void damage(LivingDamageEvent.Post e){
        if(e.getNewDamage()<=0)return;
        if(e.getEntity() instanceof ServerPlayer p)combat(p);
        if(e.getSource().getEntity() instanceof ServerPlayer p)combat(p);
    }
    private static void combat(ServerPlayer p){var s=state(p);s.combat=p.serverLevel().getGameTime();s.warm=-1;s.rest=0;}
    private static void bow(ArrowLooseEvent e){
        if(e.getBow().is(Items.BOW)&&e.getEntity() instanceof ServerPlayer p&&e.getCharge()>0){
            int v=bonus(p,Skill.BOW);if(v>0)e.setCharge(Math.round(e.getCharge()*(100+v)/100f));
        }
    }
    private static void wood(BreakSpeed e){
        if(e.getState().is(BlockTags.LOGS)&&e.getEntity().getMainHandItem().getItem() instanceof AxeItem){
            int n=localLevel(e.getEntity(),Skill.WOOD);
            if(n>0)e.setNewSpeed(e.getNewSpeed()*(100+Skill.value(Skill.WOOD,n))/100f);
        }
    }
    private static void food(LivingEntityUseItemEvent.Start e){
        if(!(e.getEntity() instanceof ServerPlayer p)||bonus(p,Skill.EAT)==0||!e.getItem().has(DataComponents.FOOD)
             ||e.getItem().is(Items.GOLDEN_APPLE)||e.getItem().is(Items.ENCHANTED_GOLDEN_APPLE)
             ||e.getItem().getUseAnimation()!=UseAnim.EAT)return;
        if(p.serverLevel().getGameTime()-state(p).combat>=200)e.setDuration(Math.max(1,(int)Math.ceil(e.getDuration()/1.25)));
    }
    private static void spawn(FinalizeSpawnEvent e){
        var why=e.getSpawnType();
        if(why==MobSpawnType.SPAWNER||why.name().contains("SPAWNER"))e.getEntity().getPersistentData().putBoolean(SPAWNER,true);
    }
    private static void xp(LivingExperienceDropEvent e){
        if(!(e.getAttackingPlayer() instanceof ServerPlayer p)||!(e.getEntity() instanceof Mob mob)
            ||mob.getPersistentData().getBoolean(SPAWNER)||mob.getLastDamageSource()==null
            ||mob.getLastDamageSource().getEntity()!=p||e.getDroppedExperience()<=0)return;
        int v=bonus(p,Skill.XP);if(v<=0)return;
        double extra=e.getDroppedExperience()*v/100.0;
        int grant=(int)extra+(p.getRandom().nextDouble()<extra-(int)extra?1:0);
        e.setDroppedExperience(e.getDroppedExperience()+grant);
    }
    public static float sprintExhaustion(Player player,float vanilla){
        if(player instanceof ServerPlayer p&&p.isSprinting()&&!p.isInWater()&&!p.isPassenger()){
            if(p.getPersistentData().getLong("fwPursuit")>p.serverLevel().getGameTime())vanilla*=.6f;
            int v=SurvivalSkills.level(p,SurvivalSkills.RATION)*10;
            if(state(p).warm>p.serverLevel().getGameTime())v=Math.max(v,bonus(p,Skill.WINTER));
            if(v>0)return vanilla*(100-v)/100f;
        }
        return vanilla;
    }
    public static int toolDamage(int amount,ItemStack stack,ServerPlayer p){
        // Vanilla also calls hurtAndBreak without a player for automated item use.
        if(p==null||amount<=0||amount>64||!(stack.getItem() instanceof PickaxeItem||stack.getItem() instanceof ShovelItem||stack.getItem() instanceof HoeItem))return amount;
        int v=bonus(p,Skill.TOOLS);
        if(v<=0)return amount;
        int out=0;for(int i=0;i<amount;i++)if(p.getRandom().nextInt(100)>=v)out++;
        return out;
    }
    private static void playerTick(PlayerTickEvent.Post e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!SkillData.active(p))return;
        var s=state(p);long now=p.serverLevel().getGameTime();
        int cold=p.getTicksFrozen();int v=bonus(p,Skill.FREEZE);
        if(v>0&&p.isInPowderSnow&&cold>s.frozenPrev){
            s.frozenBank+=v*(cold-s.frozenPrev);
            if(s.frozenBank>=100){p.setTicksFrozen(Math.max(s.frozenPrev,cold-s.frozenBank/100));s.frozenBank%=100;}
        }else if(!p.isInPowderSnow)s.frozenBank=0;
        s.frozenPrev=p.getTicksFrozen();
        boolean touching=p.isInLava()||p.getInBlockState().is(BlockTags.FIRE)||p.serverLevel().getBlockState(p.blockPosition()).is(BlockTags.FIRE);
        if(!touching&&s.inFire&&p.getRemainingFireTicks()>0){v=bonus(p,Skill.FIRE);if(v>0)p.setRemainingFireTicks(Math.max(1,p.getRemainingFireTicks()*(100-v)/100));}
        s.inFire=touching;
        if(p.tickCount%20==0){
            if(bonus(p,Skill.WINTER)>0&&p.getDeltaMovement().horizontalDistanceSqr()<0.02&&now-s.combat>=200&&warmPlace(p)){
                if(s.rest<10&&++s.rest==10){s.warm=now+6000;p.displayClientMessage(Component.literal("Зимовщик: согрелся на 5 минут"),true);}
            }else s.rest=0;
        }
        if(p.tickCount%40==0&&bonus(p,Skill.STORM)>0)storm(p,s,now);
    }
    private static boolean warmPlace(ServerPlayer p){
        if(p.isPassenger()&&p.distanceToSqr(1659.5,65,-1567.5)<16)return true;
        BlockPos at=p.blockPosition();for(BlockPos q:BlockPos.betweenClosed(at.offset(-3,-1,-3),at.offset(3,1,3))){
            BlockState b=p.serverLevel().getBlockState(q);
            if(b.is(BlockTags.CAMPFIRES)&&b.hasProperty(CampfireBlock.LIT)&&b.getValue(CampfireBlock.LIT)&&p.distanceToSqr(Vec3.atCenterOf(q))<=10)return true;
        }
        return false;
    }
    private static void storm(ServerPlayer p,State s,long now){
        var m=ServerTickHandler.getWeatherManagerFor(p.level()); if(m==null)return;
        WeatherObjectParticleStorm best=null;double dist=Double.POSITIVE_INFINITY;
        for(var o:m.getStormObjects())if(o instanceof WeatherObjectParticleStorm v&&!v.isDead&&v.pos!=null&&v.getType()==WeatherObjectParticleStorm.StormType.SNOWSTORM){
            double d=Math.hypot(v.pos.x-p.getX(),v.pos.z-p.getZ());if(d<dist){dist=d;best=v;}
        }
        if(best==null||dist>best.getSize()+320){s.stormPos=null;s.stormDistance=Double.NaN;return;}
        Vec3 pos=best.pos;double prior=Double.NaN;
        if(s.stormPos!=null&&s.stormPos.distanceToSqr(pos)<14400)
            prior=Math.hypot(s.stormPos.x-p.getX(),s.stormPos.z-p.getZ());
        if(s.warn<now&&prior>dist+0.35&&dist>Math.max(20,best.getSize()/2.0)){
            double dx=pos.x-p.getX(),dz=pos.z-p.getZ();
            String where=Math.abs(dx)>Math.abs(dz)?(dx>0?"с востока":"с запада"):(dz>0?"с юга":"с севера");
            p.displayClientMessage(Component.literal("Чутьё на метель: метель приближается "+where),true);s.warn=now+1200;
        }
        s.stormPos=pos;s.stormDistance=dist;
    }
}
