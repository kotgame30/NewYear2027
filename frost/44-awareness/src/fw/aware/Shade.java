package fw.aware;

import fw.tracks.Tracks;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import static fw.aware.Mastery.now;
import static fw.aware.Chapters.*;

@EventBusSubscriber(modid="frosteye")
final class Shade {
    static final class State {
        long until,began,lastJump=-100;
        int veil,duration,mode;
        double takeoff;
        Eidolon copy;
        Vec3 origin,to;
        boolean caught;
    }
    static final Map<ServerPlayer,State> records=new IdentityHashMap<>();
    static State state(ServerPlayer p){return records.computeIfAbsent(p,a->new State());}
    static boolean moving(ServerPlayer p){State s=records.get(p);return s!=null&&s.to!=null;}
    static boolean dark(ServerPlayer p,Vec3 at){
        var b=BlockPos.containing(at.add(0,.35,0));
        return p.level().hasChunkAt(b)&&p.level().getMaxLocalRawBrightness(b)<=7;
    }
    static int merge(ServerPlayer p,int normal){
        State s=state(p);s.veil=0;
        if(!has(p,GLOOM)||!dark(p,p.position()))return normal;
        s.veil=1;s.until=now(p)+normal;
        ChapterFX.at(p,GLOOM,ChapterFX.AURA,p.position(),normal+40,1);
        return normal+40;
    }
    static int depth(ServerPlayer p){var s=records.get(p);return s==null?0:s.veil;}
    static void stop(ServerPlayer p){var s=records.get(p);if(s!=null)s.veil=0;}
    static void forget(ServerPlayer p){
        var s=records.remove(p);
        if(s!=null){if(s.copy!=null)s.copy.discard();if(s.veil>0)Cloak.stop(p);}
    }
    static boolean lure(Mob mob,ServerPlayer p){
        var s=records.get(p);return s!=null&&s.copy!=null&&s.copy.lure(mob);
    }
    static boolean cast(ServerPlayer p,int id){
        State s=state(p);
        if(id==COPY){
            if(!p.onGround()||p.isPassenger()||!Aim.permitted(p,p.blockPosition()))return Mastery.reject(p,"Встаньте на открытый участок земли");
            if(s.copy!=null)s.copy.discard();
            s.copy=Eidolon.make(Magic.of(p),COPY,p.position(),80,null);
            if(s.copy==null)return false;
            Vec3 v=p.position().subtract(p.xo,p.yo,p.zo).multiply(1,0,1);
            s.copy.course=v.lengthSqr()>.002?v.normalize():Steel.face(p);
            for(EquipmentSlot slot:new EquipmentSlot[]{EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET}){
                var equipped=p.getItemBySlot(slot);if(!(equipped.getItem() instanceof ArmorItem))continue;
                // Don't copy container contents, NBT, enchantments or quest ids onto a hit target.
                var appearance=new ItemStack(equipped.getItem());
                if(equipped.has(DataComponents.TRIM))appearance.set(DataComponents.TRIM,equipped.get(DataComponents.TRIM));
                if(equipped.has(DataComponents.DYED_COLOR))appearance.set(DataComponents.DYED_COLOR,equipped.get(DataComponents.DYED_COLOR));
                s.copy.setItemSlot(slot,appearance);s.copy.setDropChance(slot,0f);
            }
            return true;
        }
        if(!dark(p,p.position()))return Mastery.reject(p,"Войдите в тень");
        if(id==VANISH){
            if(s.copy==null||!s.copy.isAlive()||s.copy.remaining()<=0)return Mastery.reject(p,"Сначала выпустите двойника");
            ChapterFX.at(p,COPY,ChapterFX.BREAK,s.copy.position(),14,0);s.copy.discard();s.copy=null;
            s.veil=2;s.until=now(p)+60;Cloak.active.put(p,s.until);Cloak.signal(p,60);return true;
        }
        if(!p.onGround()||p.isPassenger()||p.isFallFlying()||p.getPersistentData().getLong("fwSharedDashUntil")>now(p))
            return Mastery.reject(p,"Нужна опора и готовый рывок");
        var eye=p.getEyePosition();
        var trace=p.level().clip(new ClipContext(eye,eye.add(p.getLookAngle().scale(6.6)),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        Vec3 at=trace.getLocation().add(0,.01,0);
        if(trace.getType()!=HitResult.Type.BLOCK||trace.getDirection()!=Direction.UP||at.distanceToSqr(p.position())>36||
            at.distanceToSqr(p.position())<.64||!dark(p,at)||!Aim.corridor(p,at)||Smoke.blocked(p.serverLevel(),eye,at))
            return Mastery.reject(p,"Выберите свободную площадку в тени в пределах 6 блоков");
        Shadow.cancel(p);begin(p,s,id,at,Math.max(4,(int)Math.ceil(p.position().distanceTo(at)*1.62)));return true;
    }
    static void begin(ServerPlayer p,State s,int id,Vec3 at,int ticks){
        s.mode=id;s.origin=p.position();s.to=at;s.duration=ticks;s.began=now(p);
        p.getPersistentData().putLong("fwSharedDashUntil",now(p)+20);
        ChapterFX.send(p,id,ChapterFX.STEP,p,ticks,0,p.position(),at);
    }
    @SubscribeEvent public static void leap(LivingEvent.LivingJumpEvent e){
        if(e.getEntity() instanceof ServerPlayer p&&northatlas.AtlasPoints.canUse(p)&&has(p,GRIP)){
            var s=state(p);s.lastJump=now(p);s.takeoff=p.getY();s.caught=false;
        }
    }
    static Vec3 path(State s,double d){
        if(s.mode!=GRIP)return s.origin.lerp(s.to,d*d*(3-2*d));
        double t=Math.min(1,d/.66),f=Math.clamp((d-.65)/.35,0,1);
        Vec3 up=new Vec3(s.origin.x,s.to.y+.08,s.origin.z);
        return d<.66?s.origin.lerp(up,1-(1-t)*(1-t)):up.lerp(s.to,f*f*(3-2*f));
    }
    static boolean open(ServerPlayer p,Vec3 at){
        return Aim.permitted(p,BlockPos.containing(at))&&!Aim.door(p,at)&&Aim.dry(p,at,p.getBbWidth(),p.getBbHeight());
    }
    static void grip(ServerPlayer p,State s,long t){
        if(t-s.lastJump>13||s.caught||p.onGround()||p.isInWaterOrBubble()||p.isFallFlying()||p.isPassenger()||
            !p.getMainHandItem().isEmpty()&&!p.getOffhandItem().isEmpty()||
            p.getY()<s.takeoff+.44||!Mastery.held(p,1)||!Mastery.free(p)||!Mastery.afford(p,GRIP)||
            Magic.busy(p)||Melee.state(p).busy()||Stealth.occupied(p)||p.getPersistentData().getLong("fwSharedDashUntil")>t)return;
        int rank=rankOf(p,GRIP);if(rank==0)return;
        Direction dir=p.getDirection();var edge=p.position().add(Vec3.atLowerCornerOf(dir.getNormal()).scale(.71));
        for(int i=2;i<=1+rank;i++){
            var lip=BlockPos.containing(edge.x,s.takeoff+i-.18,edge.z);
            if(!Aim.permitted(p,lip)||!Aim.permitted(p,p.blockPosition())||!Aim.permitted(p,lip.below()))continue;
            var block=p.level().getBlockState(lip);
            if(!block.isCollisionShapeFullBlock(p.level(),lip)||block.is(BlockTags.ICE)||block.is(Blocks.MAGMA_BLOCK)||block.is(Blocks.BARRIER)
                ||!p.level().getBlockState(lip.below()).isCollisionShapeFullBlock(p.level(),lip.below()))continue;
            var at=Vec3.atBottomCenterOf(lip.above()).add(0,.014,0);
            if(p.position().subtract(at).horizontalDistance()>1.33||!open(p,at))continue;
            State probe=new State();probe.mode=GRIP;probe.origin=p.position();probe.to=at;
            for(int n=1;n<=20;n++)if(!open(p,path(probe,n/20.)))return;
            s.caught=true;begin(p,s,GRIP,at,9+i*2);Mastery.pay(p,GRIP);Mastery.sound(p,GRIP);return;
        }
    }
    static void tick(ServerPlayer p,long t){
        State s=records.get(p);if(s==null)return;
        if(s.copy!=null&&!s.copy.isAlive())s.copy=null;
        if(s.veil>0&&Cloak.active.containsKey(p)&&!dark(p,p.position())){
            int v=s.veil;s.veil=0;
            if(v==2||s.until<=t)Cloak.stop(p);
            else {Cloak.active.put(p,s.until);Cloak.signal(p,(int)(s.until-t));}
        }
        if(s.to==null){grip(p,s,t);return;}
        double u=Math.clamp((double)(t-s.began)/s.duration,0,1);
        Vec3 target=path(s,u),from=p.position();
        boolean valid=!p.isPassenger()&&!p.isFallFlying()&&from.distanceToSqr(target)<2.25&&open(p,s.to)&&
            Aim.floor(p,s.to,.12,.18)!=null;
        if(s.mode==CROSSING&&(!dark(p,s.to)||Aim.floor(p,target,.68,.68)==null))valid=false;
        for(int i=1;i<=5&&valid;i++)valid=open(p,from.lerp(target,.2*i));
        if(!valid){s.to=null;ChapterFX.at(p,s.mode,ChapterFX.END,p.position(),1,0);return;}
        p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;
        p.connection.teleport(target.x,target.y,target.z,p.getYRot(),p.getXRot());p.hurtMarked=true;
        if(u>=1){s.to=null;s.lastJump=-100;}
    }
    static void run(Eidolon e){
        if(e.course==null||e.remaining()<=0){e.discard();return;}
        ServerPlayer p=e.m.p;
        e.face(e.position().add(e.course));
        if(e.tickCount%7==0)e.divert();
        var step=e.course.scale(.229);
        Vec3 next=e.position().add(step);
        var floor=Aim.floor(p,next,.44,.94);
        if(floor==null||!Aim.permitted(p,BlockPos.containing(floor))||Aim.door(p,floor)||
           !e.level().noCollision(e,e.getBoundingBox().move(step))){e.setDeltaMovement(0,e.getDeltaMovement().y,0);return;}
        e.setDeltaMovement(step.x,e.getDeltaMovement().y,step.z);
        if(e.tickCount%4==0&&e.onGround()){
            boolean left=(e.tickCount/4&1)==0;
            Tracks.stamp(p.serverLevel(),e.position().add(e.course.cross(new Vec3(0,1,0)).scale(left?.13:-.13)),e.course,e.getUUID(),left,true,220);
        }
    }
}
