package fw.beast;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.phys.*;

/**
 * Add a motion goal to the original mob. The vanilla entity, tick, equipment,
 * conversion, mob cap, combat tracker and death path stay intact. These goals
 * lose control when the encounter ends. Vanilla float goals keep their JUMP flag.
 */
final class Hunt extends Goal {
    private static final Set<Mob> installed = Collections.newSetFromMap(new WeakHashMap<>());
    static void tick(ServerLevel level, Mob mob, String kind, CompoundTag state) {
        if (!installed.add(mob)) return;
        Hunt goal = new Hunt(level,mob,kind,state);
        mob.goalSelector.addGoal(-3,goal);
        if (kind.equals("blizzard")) {
            // EndermanLookForPlayerGoal also teleports independently of navigation.
            // Suppress that path while the mask is visible to an observer.
            mob.targetSelector.addGoal(-3,new Goal() {
                { setFlags(EnumSet.of(Flag.TARGET)); }
                @Override public boolean canUse(){return goal.active() && goal.player()!=null;}
                @Override public boolean canContinueToUse(){return canUse();}
            });
        }
    }

    final ServerLevel level;
    final Mob mob;
    final String kind;
    final CompoundTag data;
    final double range;
    final HuntPatrol patrol;
    final HuntPack pack;
    final HuntBear bear;
    private int nextScan;
    private int playerId = -1;
    private boolean frozen,awake;
    private int nextAttack, strikeAt, recover, lastScan, blinkAt, intended;

    Hunt(ServerLevel l,Mob m,String k,CompoundTag state) {
        level=l; mob=m; kind=k; data=state;
        range=switch (k) {
            case "keeper" -> 28;
            case "blizzard" -> 37;
            case "soldier" -> 23;
            case "mimic" -> 13;
            case "bear" -> 16;
            default -> 19;
        };
        patrol=k.equals("soldier")||k.equals("keeper")?new HuntPatrol(this):null;
        pack=k.equals("rimewolf")?new HuntPack(this):null;
        bear=k.equals("bear")?new HuntBear(this):null;
        setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));
    }
    private boolean active() {
        return mob.isAlive() && !mob.isNoAi() && !mob.isPassenger() &&
               kind.equals(Bestiary.kind(mob)) && mob.level()==level;
    }
    boolean canNotice(ServerPlayer p){
        return Bestiary.valid(p) && !mob.isAlliedTo(p) && (!p.isInvisible() || mob.distanceToSqr(p)<4);
    }
    ServerPlayer player(){
        if (mob.tickCount >= nextScan) {
            nextScan=mob.tickCount+5;
            double best=range*range;
            ServerPlayer target=null;
            for(ServerPlayer p:level.players()){
                double d=mob.distanceToSqr(p);
                if(d<=best&&canNotice(p)){target=p;best=d;}
            }
            playerId=target==null?-1:target.getId();
            return target;
        }
        return playerId!=-1 && level.getEntity(playerId) instanceof ServerPlayer p &&
                canNotice(p) && mob.distanceToSqr(p)<=range*range ? p : null;
    }
    @Override public boolean requiresUpdateEveryTick(){return true;}
    @Override public boolean canUse(){
        if(!active() || bear!=null&&mob.isBaby())return false;
        // A snowman fighting a golem must still be able to defend itself.
        if (kind.equals("snowman") && mob.getTarget()!=null &&
            !(mob.getTarget() instanceof ServerPlayer)) return false;
        if(patrol!=null || kind.equals("mimic") || kind.equals("snowman"))return true;
        return player()!=null;
    }
    @Override public boolean canContinueToUse(){return canUse();}
    @Override public void start(){
        halt();
        if (patrol!=null)patrol.start();
    }
    @Override public void stop(){
        halt();
        if(mob.isAlive())Bestiary.stop(mob);
        if(mob instanceof Creeper c && !c.isIgnited())c.setSwellDir(-1);
        frozen=awake=false;
        strikeAt=blinkAt=recover=0;
        if(pack!=null)pack.reset();
        if(bear!=null)bear.reset();
    }
    @Override public void tick(){
        if(!active())return;
        ServerPlayer target=player();
        if(patrol!=null)patrol.tick(target);
        else if(kind.equals("mimic"))mimic((Creeper)mob,target);
        else if(kind.equals("snowman"))snowman(target);
        else if(target!=null){
            if (pack!=null)pack.tick(target);
            else if (bear!=null)bear.tick(target);
            else if (kind.equals("blizzard"))blizzard(target);
        }
    }
    void halt(){
        mob.getNavigation().stop();
        mob.setZza(0);
        mob.setXxa(0);
    }
    void face(LivingEntity p){
        mob.getLookControl().setLookAt(p,40,35);
        mob.lookAt(p,28,30);
    }
    void move(Vec3 destination,double speed){
        if(level.hasChunkAt(BlockPos.containing(destination)))
            mob.getNavigation().moveTo(destination.x,destination.y,destination.z,speed);
    }
    void play(String clip,int ticks){Bestiary.play(mob,clip,ticks);}
    void loop(String clip,int ticks){if(!clip.equals(Bestiary.clip(mob)))play(clip,ticks);}
    void sound(SoundEvent cue,float volume,float pitch){
        Voices.cue(mob,cue,volume,pitch);
    }
    void fx(ParticleOptions type,Vec3 at,int count,double spread,double speed){
        level.sendParticles(type,at.x,at.y,at.z,count,spread,spread*.64,spread,speed);
    }
    boolean hit(LivingEntity p,double range){
        if(!p.isAlive() || p instanceof ServerPlayer sp&&!Bestiary.valid(sp) ||
           mob.distanceToSqr(p)>range*range || !mob.hasLineOfSight(p))return false;
        return mob.doHurtTarget(p);
    }
    private boolean watched(){
        for(ServerPlayer p:level.players()){
            if(p.distanceToSqr(mob)>range*range||!canNotice(p))continue;
            Vec3 from=p.getEyePosition(), gaze=p.getViewVector(1);
            Vec3 delta=mob.getEyePosition().subtract(from);
            double distance=delta.length();
            // Count a close-up view of the torso as well as a direct look at the mask.
            double minDot=distance<3?.824:.949;
            if((gaze.dot(delta.normalize())>minDot ||
                gaze.dot(mob.getBoundingBox().getCenter().subtract(from).normalize())>minDot) &&
                p.hasLineOfSight(mob))return true;
        }
        return false;
    }
    private void snowman(ServerPlayer p){
        int now=mob.tickCount;
        if(p==null || !mob.hasLineOfSight(p)&&mob.getTarget()!=p){
            halt();strikeAt=0;
            if(!frozen && awake)play("freeze",22);
            awake=false;frozen=true;
            return;
        }
        face(p);
        if(watched()){
            halt();
            if(!frozen){
                play(awake?"freeze":"wave",awake?22:48);
                fx(ParticleTypes.SNOWFLAKE,mob.getEyePosition(),6,.29,.014);
            }
            strikeAt=0;awake=false;frozen=true;
            return;
        }
        if(!awake){
            frozen=false;awake=true;recover=now+12;
            sound(SoundEvents.SNOW_BREAK,.83f,.73f);
            fx(ParticleTypes.SNOWFLAKE,mob.position().add(0,.61,0),10,.31,.043);
            play("wake",12);
        }
        if(strikeAt>0 && now>=strikeAt){
            strikeAt=0;
            if(p.getId()==intended&&hit(p,2.25))sound(SoundEvents.POWDER_SNOW_BREAK,.94f,.7f);
        }
        if(now<recover){halt();return;}
        if(now>=nextAttack && mob.distanceToSqr(p)<3.57 && mob.hasLineOfSight(p)){
            halt(); play("attack",24);intended=p.getId();
            strikeAt=now+13;recover=now+24;nextAttack=now+32;
        }else{
            if(now%7==0||mob.getNavigation().isDone()&&now%3==0)move(p.position(),1.38);
            loop("chase",16);
            if(now%8==0)fx(ParticleTypes.SNOWFLAKE,mob.position().add(0,.16,0),3,.25,.016);
        }
    }
    private void mimic(Creeper c,ServerPlayer p){
        int now=c.tickCount;
        boolean clear=p!=null&&c.hasLineOfSight(p);
        double d2=p==null?Double.MAX_VALUE:c.distanceToSqr(p);
        boolean armed=c.isIgnited()||c.getSwelling(0)>.005f||c.getSwellDir()>0;
        if(armed || clear&&d2<9 && awake&&now>=recover){
            awake=true;
            boolean charge=c.isIgnited()||clear&&d2<(armed?49:9);
            c.setSwellDir(charge?1:-1);
            halt();
            if(charge){
                if(!"fuse".equals(Bestiary.clip(c)))play("fuse",Math.max(3,30-Math.round(30*c.getSwelling(0))));
                if(now%3==0)fx(ParticleTypes.SMALL_FLAME,c.position().add(0,1.22,0),2,.15,.017);
            }else if("fuse".equals(Bestiary.clip(c)))play("hide",18);
            return;
        }
        if(!clear||d2>100){
            halt();
            if(awake){play("hide",36);recover=now+36;awake=false;}
            if(now>=recover){
                if(now>=lastScan&&p!=null&&clear){
                    play("tease",54);lastScan=now+135;recover=now+54;
                }else loop("gift",40);
            }
            return;
        }
        if(!awake){
            if(d2>25 && c.hurtTime==0){
                halt();
                if(now>=lastScan){play("tease",54);lastScan=now+143;recover=now+54;}
                else if(now>=recover)loop("gift",40);
                return;
            }
            awake=true;play("wake",20);recover=now+20;
            sound(SoundEvents.CHEST_OPEN,.66f,1.44f);
            fx(ParticleTypes.WAX_OFF,c.getBoundingBox().getCenter(),8,.24,.04);
        }
        face(p);
        if(now<recover){halt();return;}
        if(now%6==0)move(p.position(),1.08);
        loop("prowl",32);
    }
    private void blizzard(ServerPlayer p){
        int now=mob.tickCount;
        // Wilds places the encounter at 26–36 blocks. Hold the full entrance
        // pose before reacting, even if a player turns to face it immediately.
        if("appear".equals(Bestiary.clip(mob))){halt();return;}
        boolean visible=mob.hasLineOfSight(p);
        if(visible)face(p);
        if(watched()){
            halt();
            if(!frozen){
                play("watch",56);
                fx(ParticleTypes.SNOWFLAKE,mob.getEyePosition(),8,.32,.018);
            }
            frozen=true;strikeAt=blinkAt=0;recover=0;
            return;
        }
        frozen=false;
        if(strikeAt>0 && now>=strikeAt){
            strikeAt=0;
            if(p.getId()==intended)hit(p,2.95);
        }
        if(blinkAt>0 && now>=blinkAt){
            blinkAt=0;
            if(p.getId()==intended && visible && mob.distanceToSqr(p)>22)blink(p);
        }
        if(now<recover){halt();return;}
        double d2=mob.distanceToSqr(p);
        if(visible&&d2<6.56&&now>=nextAttack){
            intended=p.getId();
            play("slash",28);strikeAt=now+13;recover=now+28;nextAttack=now+37;halt();
        }else if(visible&&d2>36 && now>=lastScan && mob.onGround()){
            intended=p.getId();
            halt();play("blink",36);blinkAt=now+17;recover=now+36;lastScan=now+86;
            sound(SoundEvents.POWDER_SNOW_BREAK,.9f,.51f);
            fx(ParticleTypes.SNOWFLAKE,mob.getBoundingBox().getCenter(),27,.63,.079);
        }else{
            if(now%9==0)move(p.position(),.98);
            loop("walk",48);
        }
    }
    private void blink(ServerPlayer p){
        Vec3 to=p.position().subtract(mob.position()).multiply(1,0,1);
        if(to.length()<4.5)return;
        Vec3 end=mob.position().add(to.normalize().scale(Math.min(4.5,to.length()-2.35)));
        for(int dy:new int[]{0,1,-1}){
            BlockPos foot=BlockPos.containing(end.x,mob.getY()+.1+dy,end.z);
            if(!level.hasChunkAt(foot)||Bestiary.protectedAt(level,foot) ||
                !level.getBlockState(foot.below()).isFaceSturdy(level,foot.below(),net.minecraft.core.Direction.UP))continue;
            Vec3 dst=new Vec3(end.x,foot.getY(),end.z);
            for(int i=0;i<9;i++){
                BlockPos through=BlockPos.containing(mob.position().lerp(dst,i/9.0));
                if(!level.hasChunkAt(through)||Bestiary.protectedAt(level,through))return;
            }
            AABB path=mob.getBoundingBox().expandTowards(dst.subtract(mob.position()));
            if(!level.noCollision(mob,path)||level.containsAnyLiquid(path))continue;
            // Validate the swept area before the standard living-entity move.
            if(mob.randomTeleport(dst.x,dst.y,dst.z,false)){
                fx(ParticleTypes.SNOWFLAKE,mob.getBoundingBox().getCenter(),32,.61,.087);
                sound(SoundEvents.ENDERMAN_TELEPORT,.71f,.65f);
            }
            return;
        }
    }
}
