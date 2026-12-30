package fw.aware;

import static fw.aware.NorthArms.*;
import static fw.aware.Chapters.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.util.Mth;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import northatlas.AtlasPoints;

/** Weapon state belongs to a verified forge identity. Equipment never supplies the target or hit result. */
@EventBusSubscriber(modid="frosteye")
public final class Signatures {
    static final int IMPACT=3,CHARGE=4,CAST=5,FIELD_FX=6,END=7,TRACE=8,REPEAT=9,ALERT=10,ALTER=11,TRAIL=12;
    static final Map<ServerPlayer,State> records=new IdentityHashMap<>();
    static final class State{
        final ServerPlayer p;
        final ServerLevel level;
        int main;long tap=-1,lastHit=-1,raised=-1,full=-1,lastBlock=-1;
        final int[] count=new int[22],aux=new int[22];
        final long[] until=new long[22],last=new long[22];
        final ForgeWire.Display[] updates=new ForgeWire.Display[22];
        final List<Event> queue=new ArrayList<>();
        Vec3 travelled,launch;
        double steps;
        LivingEntity partner;int twin;
        long hidden=-1,armed=-1,solution2,open;
        Eidolon doubleBody;
        boolean rageSpeed;
        int sequence;
        final SteelShot.AimState sights=new SteelShot.AimState();
        final ForgeLore.Field field=new ForgeLore.Field();
        State(ServerPlayer p){this.p=p;this.level=p.serverLevel();Arrays.fill(last,-1);}
        void clear(){
            if(doubleBody!=null)doubleBody.discard();
            if(rageSpeed)ForgeMelee.speed(p,false);
            SteelShot.clear(p,sights);
        }
        void later(int ticks,Runnable step){
            if(queue.size()<56)queue.add(new Event(now(p)+ticks,step));
        }
        void update(){
            long t=now(p);
            for(int j=queue.size()-1;j>=0;j--)if(queue.get(j).at<=t)queue.remove(j).action.run();
            ForgeMelee.step(this,t);
            SteelShot.step(this,t);
            ForgeLore.step(this,t);
        }
    }
    record Event(long at,Runnable action){}
    static State state(ServerPlayer p){
        var s=records.get(p);
        if(s==null||s.level!=p.level()){
            if(s!=null)s.clear();
            records.put(p,s=new State(p));
        }
        return s;
    }
    static void invalidate(ServerPlayer p){
        var r=records.remove(p);if(r!=null)r.clear();
    }
    static long now(ServerPlayer p){return p.level().getGameTime();}
    static int cooldown(ServerPlayer p,int i){return (int)Math.clamp(ledger(p).getLong("ready."+plan(i).key())-now(p),0L,72000L);}
    static void delay(ServerPlayer p,int i,int ticks){ledger(p).putLong("ready."+plan(i).key(),now(p)+ticks);}
    static boolean reject(ServerPlayer p,String text){Cloak.msg(p,text);return false;}
    // Damage.Post can follow the lethal hit. Honor an earned charge even when the target is no longer alive.
    static boolean struck(ServerPlayer p,LivingEntity x){
        if(x==null||x==p||x.level()!=p.level()||x.isSpectator()||Aim.allied(p,x)||
           x instanceof OwnableEntity pet&&pet.getOwner()==p)return false;
        if(x.isAlive())return Aim.enemy(p,x);
        return Melee.opponent(x)&&!(x instanceof Eidolon)&&
            (!(x instanceof ServerPlayer v)||!v.isCreative()&&p.canHarmPlayer(v)&&p.getServer().isPvpAllowed());
    }
    static boolean user(ServerPlayer p){return p.isAlive()&&!p.isSpectator()&&!p.isRemoved()&&AtlasPoints.canUse(p);}
    static void chime(ServerPlayer p,SoundEvent e,float pitch){
        p.level().playSound(null,p.blockPosition(),e,SoundSource.PLAYERS,.58f,pitch);
    }
    static void scene(ServerPlayer p,Entity x,int i,int act,int data,int ticks,Vec3 a,Vec3 b){
        ForgeWire.fx(p,x,i,act,data,ticks,a,b);
    }
    static void mark(ServerPlayer p,LivingEntity x,int i,int act,int data){
        scene(p,x,i,act,data,act==CAST?18:12,Omen.middle(p),Omen.middle(x));
    }
    static void full(ServerPlayer p,int i,int value){
        mark(p,p,i,CHARGE,value);chime(p,SoundEvents.AMETHYST_BLOCK_CHIME,1.14f+Math.min(5,value)*.105f);
    }
    static void heal(ServerPlayer p,float hp){if(p.getHealth()>0&&p.getHealth()<p.getMaxHealth())p.heal(hp);}
    static void protection(ServerPlayer p,int time){
        var old=p.getEffect(MobEffects.ABSORPTION);
        if(old==null||old.getAmplifier()<=0&&old.getDuration()<time){
            p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION,time,0,false,true,true));
            p.setAbsorptionAmount(Math.max(p.getAbsorptionAmount(),4));
        }
    }
    static void speed(ServerPlayer p,int time){
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,time,0,false,true,true));
    }
    static void slow(ServerPlayer p,LivingEntity x,int ticks){
        if(Aim.enemy(p,x)&&!Crush.fixed(x))x.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,ticks,0),p);
    }
    static void stagger(ServerPlayer p,LivingEntity foe,int ticks){
        if(!Aim.enemy(p,foe)||!foe.isBlocking())return;
        if(foe instanceof Player x)x.getCooldowns().addCooldown(foe.getUseItem().getItem(),ticks);
        foe.stopUsingItem();foe.level().broadcastEntityEvent(foe,(byte)30);
    }
    static Vec3 face(ServerPlayer p){
        var f=p.getLookAngle().multiply(1,0,1);
        return f.lengthSqr()<.0001?Vec3.directionFromRotation(0,p.getYRot()):f.normalize();
    }
    static boolean room(ServerPlayer p,Vec3 v){
        return v!=null&&Aim.permitted(p,BlockPos.containing(v))&&!Aim.door(p,v)&&!Aim.door(p,v.add(0,1,0));
    }
    static Vec3 line(ServerPlayer p,Vec3 a,Vec3 b){
        var h=p.level().clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        return h.getType()==HitResult.Type.MISS?b:h.getLocation().add(a.subtract(b).normalize().scale(.12));
    }
    static Vec3 ground(ServerPlayer p,double range){
        var x=Aim.pick(p,range,false,.16);
        if(x!=null&&room(p,x.position()))return x.position();
        var a=p.getEyePosition();var b=a.add(p.getLookAngle().scale(range));
        var h=p.level().clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        if(h.getType()==HitResult.Type.MISS||h.getDirection()!=net.minecraft.core.Direction.UP)return null;
        var at=h.getLocation().add(0,.033,0);
        return room(p,at)&&Aim.dry(p,at,.31,.33)?at:null;
    }
    static Vec3 end(ServerPlayer p,double max){
        Vec3 here=p.position(),step=face(p);double y=here.y;
        for(double r=.4;r<=max+.01;r+=.4){
            Vec3 at=p.position().add(step.scale(r));
            Vec3 n=Aim.floor(p,new Vec3(at.x,y,at.z),.56,.84);
            if(!room(p,n)||!Aim.dry(p,n,.3,.88)||!Melee.clear(p,here.add(0,.59,0),n.add(0,.59,0)))break;
            here=n;y=n.y;
        }
        return here;
    }
    static List<LivingEntity> sweep(ServerPlayer p,Vec3 from,Vec3 to,double radius,int limit){
        var box=new AABB(from,to).inflate(radius+.75,1.38,radius+.75);
        var all=p.level().getEntitiesOfClass(LivingEntity.class,box,x->Aim.enemy(p,x)&&
            (x.getBoundingBox().inflate(radius,.67,radius).clip(from,to).isPresent()||
             x.getBoundingBox().inflate(radius,.67,radius).contains(from))&&Aim.clearTo(p,from,x));
        all.sort(Comparator.comparingDouble(x->x.distanceToSqr(from)));
        return all.subList(0,Math.min(limit,all.size()));
    }
    static void shove(ServerPlayer p,LivingEntity x,Vec3 dir,double force,double up){
        if(!Aim.enemy(p,x)||Crush.fixed(x)||dir.horizontalDistanceSqr()<.00001)return;
        double strength=force*(1-Mth.clamp(x.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE),0,1));
        var v=dir.multiply(1,0,1).normalize().scale(strength);
        x.push(v.x,strength>0?up:0,v.z);x.hurtMarked=true;
    }
    static float harm(ServerPlayer p,LivingEntity x,double amount){
        if(!Aim.enemy(p,x)||!user(p)||amount<=0)return 0;
        // A separate spell impulse must not erase the victim's existing ordinary hit immunity.
        int grace=x.invulnerableTime;float before=x.getHealth()+x.getAbsorptionAmount();
        boolean ok;
        try{
            x.invulnerableTime=0;
            ok=x.hurt(p.damageSources().indirectMagic(p,p),(float)amount);
        }finally{x.invulnerableTime=grace;}
        return ok?Math.max(0,before-x.getHealth()-x.getAbsorptionAmount()):0;
    }
    static void action(ServerPlayer p,int slot,boolean alternate){
        if(!user(p)||p.isSleeping()||p.containerMenu!=p.inventoryMenu)return;
        int i=primary(slot);
        if(i<1||i>21)return;
        ItemStack held=i==5?shield(p):p.getMainHandItem();
        if(i==5?held.isEmpty():wield(p)!=i)return;
        var s=state(p);long t=now(p);
        if(s.tap>t)return;s.tap=t+4;
        if(Magic.busy(p)||Mastery.busy(p)||Stealth.occupied(p)||Melee.state(p).busy()||p.isUsingItem()&&i!=5&&i!=21&&i!=10)
            {reject(p,"Заверши текущий приём");return;}
        boolean repeat=i==15&&s.field.ridge!=null||i==17&&s.field.sun!=null;
        if(!repeat&&cooldown(p,i)>0){reject(p,"Повтор через "+((cooldown(p,i)+19)/20)+" с");return;}
        boolean plus=empowered(p,held);
        boolean success=switch(i){
            case 2,7,10,20,21->SteelShot.action(s,i,plus,alternate);
            case 15,16,17,18,19->ForgeLore.action(s,i,plus,alternate);
            default->ForgeMelee.action(s,i,plus,alternate);
        };
        if(success){
            if(!plan(i).gun()&&i!=5&&i!=20&&!p.isUsingItem())p.swing(InteractionHand.MAIN_HAND,true);
            if(i!=2&&i!=14){Cloak.stop(p);NightGear.combat(p,65);}
        }
    }
    static int value(State s,int i){
        var p=s.p;
        return switch(i){
            case 6->Blades11.meter(p).rage;
            case 9->{var a=Oaths.of(p);yield a.glow>now(p)?a.sparks:0;}
            case 16,19->ForgeLore.value(s,i);
            default->s.count[i];
        };
    }
    static void sync(State s,int i,boolean force){
        var p=s.p;
        int flags=(empowered(p,i==5?shield(p):p.getMainHandItem())?1:0)|
            (i==5&&Oaths.of(p).keep>now(p)?2:0)|(i==11&&twins(p)?2:0);
        var data=new ForgeWire.Display(p.getId(),i,value(s,i),s.aux[i],flags,cooldown(p,i),
            (int)Math.clamp(s.until[i]-now(p),0L,24000L));
        var old=s.updates[i];
        if(!force&&old!=null&&old.value()==data.value()&&old.extra()==data.extra()&&old.flags()==flags&&
            (old.waitTicks()+4)/5==(data.waitTicks()+4)/5&&(old.side()+4)/5==(data.side()+4)/5)return;
        s.updates[i]=data;
        if(p.connection!=null){
            if(old==null||force||old.value()!=data.value()||old.extra()!=data.extra()||old.flags()!=flags)
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,data);
            else ForgeWire.send(p,data);
        }
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post e){
        if(!(e.getEntity() instanceof ServerPlayer p))return;
        State s=records.get(p);
        int i=wield(p);boolean guard=i!=5&&!shield(p).isEmpty();
        if(s==null&&i==0&&!guard)return;
        if(!user(p)){if(s!=null)invalidate(p);return;}
        s=state(p);int last=s.main;s.main=i;
        s.update();
        if(i>0)sync(s,i,i!=last||p.tickCount%60==0);
        if(guard)sync(s,5,p.tickCount%20==0);
    }
    @SubscribeEvent public static void end(PlayerEvent.PlayerLoggedOutEvent e){if(e.getEntity() instanceof ServerPlayer p)invalidate(p);}
    @SubscribeEvent public static void move(PlayerEvent.PlayerChangedDimensionEvent e){if(e.getEntity() instanceof ServerPlayer p)invalidate(p);}
    @SubscribeEvent public static void death(LivingDeathEvent e){if(e.getEntity() instanceof ServerPlayer p)invalidate(p);}
    @SubscribeEvent public static void stop(net.neoforged.neoforge.event.server.ServerStoppedEvent e){records.clear();}
}
