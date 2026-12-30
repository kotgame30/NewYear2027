package fw.aware;

import com.tacz.guns.api.*;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.event.common.*;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.config.common.AmmoConfig;
import com.tacz.guns.entity.shooter.ShooterDataHolder;
import com.tacz.guns.resource.pojo.data.gun.InaccuracyType;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import northatlas.AtlasPoints;
import static fw.aware.Chapters.*;
import static fw.aware.Mastery.now;

@EventBusSubscriber(modid="frosteye")
public final class GunMaster {
    static final Set<String> rifles=Set.of("sks_tactical","kar98");
    static final Set<String> assault=Set.of("uzi","hk_mp5a5","db_long","m870","m1014","m4a1","ak47");
    static final class State{
        ItemStack stack;
        ResourceLocation model,optic;
        int cell,ammo,feedRank,feedAt,priorSignal=-1,measureTicks,standTicks,heldTicks;
        boolean brace,rest,steady,gold,flash;
        Vec3 prev,origin,breach,heading,position;
        long charge,advancing,suppress,until,began,saved,remember,prepared,feeding,ref;
        double distance,measuring,slope;
        LivingEntity crosshair;
        final Map<Integer,Integer> passes=new HashMap<>();
    }
    static final Map<ServerPlayer,State> records=new IdentityHashMap<>();
    static final Map<LivingEntity,Long> shaken=new IdentityHashMap<>();
    static State state(ServerPlayer p){return records.computeIfAbsent(p,a->new State());}
    static void forget(ServerPlayer p){records.remove(p);shaken.remove(p);}
    static boolean rushing(ServerPlayer p){var s=records.get(p);return s!=null&&s.breach!=null;}
    static boolean shortGun(ResourceLocation gun){return gun!=null&&assault.contains(gun.getPath());}
    static boolean rifle(ResourceLocation gun){return gun!=null&&rifles.contains(gun.getPath());}
    static ResourceLocation optic(ItemStack stack){
        if(stack.getItem() instanceof IGun item){
            ResourceLocation id=item.getAttachmentId(stack,AttachmentType.SCOPE);
            if(id!=null&&!DefaultAssets.isEmptyAttachmentId(id)&&!com.tacz.guns.util.VirtualOemAttachment.isBuiltinAttachment(id))return id;
        }
        return null;
    }
    static boolean ads(ShooterDataHolder h){return h.isAiming&&h.aimingProgress>.98f&&!h.reloadStateType.isReloading()&&!h.isBolting;}
    static boolean cast(ServerPlayer p,int id,int side){
        ItemStack stack=p.getMainHandItem();var gun=Firearms.model(stack);
        if(id==BREATH?!rifle(gun)||optic(stack)==null:!shortGun(gun))
            return Mastery.reject(p,id==BREATH?"Нужна оптика на СКС или Kar98k":"Возьмите автомат, ПП или дробовик");
        var op=IGunOperator.fromLivingEntity(p);var h=op.getDataHolder();State s=state(p);
        if(h.reloadStateType.isReloading()||h.isBolting||op.getSynDrawCoolDown()>0||s.stack!=stack||s.cell!=p.getInventory().selected)
            return Mastery.reject(p,"Завершите смену оружия или перезарядку");
        long t=now(p);
        if(id==BREATH){
            if(!ads(h)||!Firearms.supported(p)||!s.steady||Firearms.rounds(stack)==0)return Mastery.reject(p,"Замрите и посмотрите в прицел");
            s.began=t;s.until=t+(rankOf(p,BREATH)==1?60:80);s.origin=p.position();s.flash=false;s.rest=s.brace;s.heldTicks=0;
            ChapterFX.local(p,BREATH,ChapterFX.STANCE,(int)(s.until-t),rankOf(p,BREATH));
            p.playNotifySound(SoundEvents.PLAYER_BREATH,SoundSource.PLAYERS,.38f,.84f);return true;
        }
        if(id==BREACH){
            if(!Firearms.supported(p)||p.getPersistentData().getLong("fwSharedDashUntil")>t)return Mastery.reject(p,"Нужна опора и готовый рывок");
            s.heading=Steel.face(p);
            if(!open(p,p.position().add(s.heading.scale(.2))))return Mastery.reject(p,"Путь закрыт");
            s.breach=p.position();s.charge=t;
            p.getPersistentData().putLong("fwSharedDashUntil",t+20);
            ChapterFX.send(p,id,ChapterFX.STEP,p,8,1,s.breach,s.breach.add(s.heading.scale(3)));return true;
        }
        if(Firearms.rounds(stack)<=0)return Mastery.reject(p,"Оружие разряжено");
        if(id==PRESSURE){
            s.passes.clear();s.suppress=t+40;
            ChapterFX.local(p,id,ChapterFX.STANCE,40,1);return true;
        }
        if(id==ADVANCE){
            Vec3 delta=s.prev==null?Vec3.ZERO:p.position().subtract(s.prev);
            if(!Firearms.supported(p)||delta.dot(Steel.face(p))<-.012)return Mastery.reject(p,"Двигайтесь вперёд по земле");
            s.advancing=t+80;ChapterFX.at(p,id,ChapterFX.STANCE,p.position(),80,1);return true;
        }
        return false;
    }
    static boolean open(ServerPlayer p,Vec3 at){
        var floor=Aim.floor(p,at,.5,.5);
        return floor!=null&&Aim.permitted(p,net.minecraft.core.BlockPos.containing(floor))&&
            !Aim.door(p,floor)&&Aim.dry(p,floor,p.getBbWidth(),p.getBbHeight());
    }
    static void breach(ServerPlayer p,State s,long t){
        if(t-s.charge>9||p.isPassenger()||p.isInWaterOrBubble()||p.position().distanceToSqr(s.breach)>9.31){s.breach=null;return;}
        var pos=p.position();
        double target=3*Math.sin(Math.min(1,(t-s.charge)/8.)*Math.PI*.5);
        double total=target-pos.subtract(s.breach).dot(s.heading);
        if(total<.001)return;
        if(total>1.1){s.breach=null;return;}
        int n=(int)Math.ceil(total/.12);
        for(int i=1;i<=n;i++){
            Vec3 at=p.position().add(s.heading.scale(total*i/n));
            if(!open(p,at)){s.breach=null;break;}
            var projected=p.getBoundingBox().move(at.subtract(p.position())).inflate(.08,0,.08);
            var bodies=p.level().getEntitiesOfClass(LivingEntity.class,projected,x->x!=p&&x.isPickable()&&x.isAlive()&&!x.isSpectator());
            if(!bodies.isEmpty()){
                var x=bodies.getFirst();s.breach=null;
                boolean stopped=x.isBlocking()&&x.getLookAngle().dot(s.heading)<-.25;
                if(!stopped&&!Crush.fixed(x)&&Melee.valid(p,x)&&DefenseTargets.enemy(p,x)){
                    double limit=0;
                    for(int step=1;step<=10;step++){
                        if(!p.level().noCollision(x,x.getBoundingBox().move(s.heading.scale(.15*step))))break;
                        limit=.15*step;
                    }
                    if(limit>0)x.knockback(.39*limit,-s.heading.x,-s.heading.z);
                }
                ChapterFX.hit(p,BREACH,x);break;
            }
            pos=Aim.floor(p,at,.5,.5);
        }
        if(pos!=null&&pos.distanceToSqr(p.position())>.0001){
            p.connection.teleport(pos.x,pos.y,pos.z,p.getYRot(),p.getXRot());p.setDeltaMovement(Vec3.ZERO);p.hurtMarked=true;
        }
        if(t-s.charge>=8)s.breach=null;
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void shooting(GunShootEvent e){
        if(e.getShooter() instanceof ServerPlayer p&&Mastery.busy(p))e.setCanceled(true);
    }
    static void cartridge(ServerPlayer p,Firearms.Shot shot,ResourceLocation id,ShooterDataHolder h){
        var s=state(p);long t=now(p);
        shot.origin=p.getEyePosition();shot.gun=id;shot.suppress=t<s.suppress&&shortGun(id);
        if(s.gold&&s.until>t&&s.stack==p.getMainHandItem()&&s.crosshair!=null&&ads(h)&&s.brace&&
           Objects.equals(s.optic,optic(s.stack))&&s.origin.distanceToSqr(p.position())<=.0016&&s.remember>t&&
           Loadout.get(p,3)==PRECISION&&Mastery.afford(p,PRECISION)){
            shot.precision=s.crosshair.getUUID();Mastery.pay(p,PRECISION);
            ChapterFX.local(p,PRECISION,ChapterFX.SWING,9,1);
        }
        Trials11.trigger(p,shot);resetAim(p,s,false);
    }
    static boolean suppressed(LivingEntity x){return shaken.getOrDefault(x,0L)>x.level().getGameTime();}
    static float pattern(ServerPlayer p,State s,ShooterDataHolder h,float raw){
        float base=suppressed(p)?raw*1.2f:raw;
        if(s.stack!=p.getMainHandItem())return base;
        if(s.until>now(p)&&ads(h)&&s.origin.distanceToSqr(p.position())<=.0016)
            return base*(rankOf(p,BREATH)==2?.20f:.40f);
        if(!shortGun(s.model)||!has(p,STRIDE)||!Firearms.hip(h)||!Firearms.supported(p)||p.isSprinting()||
            s.prev==null||InaccuracyType.getInaccuracyType(p)!=InaccuracyType.MOVE)return base;
        var delta=p.position().subtract(s.prev);
        if(delta.horizontalDistanceSqr()<.0001)delta=s.position==null?Vec3.ZERO:s.prev.subtract(s.position);
        if(Math.abs(delta.dot(Steel.face(p).cross(new Vec3(0,1,0))))<.018)return base;
        var cache=IGunOperator.fromLivingEntity(p).getCacheProperty();if(cache==null)return base;
        var curve=cache.getCache(GunProperties.INACCURACY);if(curve==null)return base;
        float stand=curve.getOrDefault(InaccuracyType.STAND,base),move=curve.getOrDefault(InaccuracyType.MOVE,base);
        return move>stand&&move>0?base*(1-.35f*(move-stand)/move):base;
    }
    public static void fly(Projectile shot,Firearms.Shot group){
        if(group==null||!group.suppress||group.origin==null||!(shot.getOwner() instanceof ServerPlayer p)||shot.level()!=p.level()||shot.isRemoved())return;
        var s=records.get(p);if(s==null||now(p)>s.suppress||s.suppress-group.tick>40||!AtlasPoints.canUse(p))return;
        var from=shot.position();
        if(group.origin.distanceToSqr(from)>169)return;
        var to=from.add(shot.getDeltaMovement());
        var hit=p.level().clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,shot));
        Vec3 end=hit.getLocation();var path=end.subtract(from);
        if(path.lengthSqr()<.00001)return;
        for(var x:p.level().getEntitiesOfClass(LivingEntity.class,new AABB(from,end).inflate(1.02))){
            if(group.passed.contains(x.getId())||x==p||group.origin.distanceToSqr(x.getEyePosition())>144||
                !(x instanceof ServerPlayer||x instanceof RangedAttackMob)||!DefenseTargets.enemy(p,x)||DefenseTargets.boss(x))continue;
            Vec3 c=x.getBoundingBox().getCenter();double d=Math.clamp(c.subtract(from).dot(path)/path.lengthSqr(),0,1);
            Vec3 pass=from.lerp(end,d);
            if(x.getBoundingBox().distanceToSqr(pass)>.66||!Melee.clear(p,pass,c)||!Melee.clear(p,group.origin,c))continue;
            group.passed.add(x.getId());
            int n=s.passes.merge(x.getId(),1,Integer::sum);
            if(n!=3)continue;
            shaken.put(x,now(p)+40);ChapterFX.send(p,PRESSURE,ChapterFX.THREAT,x,40,1,pass,c);
            if(x instanceof ServerPlayer q)ChapterFX.local(q,PRESSURE,ChapterFX.HINT,40,-1);
        }
    }
    @SubscribeEvent public static void arrow(EntityJoinLevelEvent e){
        if(e.getLevel().isClientSide()||!(e.getEntity() instanceof AbstractArrow ar)||!(ar.getOwner() instanceof Mob mob)||!suppressed(mob))return;
        var v=ar.getDeltaMovement();double width=.006*v.length();
        var r=mob.getRandom();ar.setDeltaMovement(v.add(r.nextGaussian()*width,r.nextGaussian()*width,r.nextGaussian()*width));
    }
    @SubscribeEvent public static void clean(ServerTickEvent.Post e){shaken.entrySet().removeIf(x->!x.getKey().isAlive()||x.getKey().level().getGameTime()>=x.getValue());}
    @SubscribeEvent public static void stop(ServerStoppedEvent e){shaken.clear();}
    @SubscribeEvent(priority=EventPriority.HIGH) public static void bump(LivingIncomingDamageEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p))return;
        State s=records.get(p);if(s==null||s.advancing<=now(p)||s.stack!=p.getMainHandItem()||!has(p,ADVANCE))return;
        var source=e.getSource();var direct=source.getDirectEntity();
        if(!(source.getEntity() instanceof LivingEntity a)||a==p||direct==null||
            !(direct instanceof Projectile||direct==a&&(source.is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK)||
               source.is(net.minecraft.world.damagesource.DamageTypes.MOB_ATTACK))))return;
        Vec3 dir=direct instanceof Projectile&&direct.getDeltaMovement().lengthSqr()>.0001?direct.getDeltaMovement().scale(-1):a.position().subtract(p.position());
        if(dir.multiply(1,0,1).normalize().dot(Steel.face(p))<.5)return;
        e.setAmount(e.getAmount()*.82f);ChapterFX.hit(p,ADVANCE,a);
    }
    @SubscribeEvent public static void harm(LivingDamageEvent.Post e){
        if(e.getNewDamage()<=0)return;
        if(e.getEntity() instanceof ServerPlayer q){State s=records.get(q);if(s!=null&&s.until>now(q))resetAim(q,s,false);}
        if(!(e.getSource().getDirectEntity() instanceof Firearms.Flight b)||!(e.getSource().getEntity() instanceof ServerPlayer p))return;
        Firearms.Shot shot=b.frosteye$group();if(shot==null||shot.origin==null)return;
        Trials11.impact(p,shot,e.getEntity());
    }
    @SubscribeEvent(priority=EventPriority.LOW) public static void kill(LivingDeathEvent e){
        if(!(e.getSource().getDirectEntity() instanceof Firearms.Flight b)||!(e.getSource().getEntity() instanceof ServerPlayer p)||
           !AtlasPoints.canUse(p)||!has(p,RELOAD)||e.getEntity()==p||p.isAlliedTo(e.getEntity())||!Melee.opponent(e.getEntity()))return;
        Firearms.Shot shot=b.frosteye$group();var s=records.get(p);
        if(shot==null||shot.origin==null||s==null||s.stack!=p.getMainHandItem()||!shortGun(shot.gun)||!shot.gun.equals(s.model)||
            e.getEntity().getBoundingBox().distanceToSqr(shot.origin)>36)return;
        s.prepared=now(p)+60;ChapterFX.local(p,RELOAD,ChapterFX.HINT,60,rankOf(p,RELOAD));
    }
    static void startFeed(ServerPlayer p,ItemStack gun){
        State s=records.get(p);if(s==null)return;
        s.feedRank=0;s.saved=0;s.feedAt=0;
        if(now(p)>=s.prepared||s.stack!=p.getMainHandItem()||!Objects.equals(s.model,Firearms.model(gun)))return;
        s.feedRank=rankOf(p,RELOAD);s.ammo=Firearms.rounds(gun);s.prepared=0;s.feeding=now(p)+200;
        ChapterFX.at(p,RELOAD,ChapterFX.WEAPON,p.position(),200,s.feedRank);
    }
    static boolean firstShell(State s){return s.model!=null&&(s.model.getPath().equals("m870")||s.model.getPath().equals("m1014"));}
    static float feed(ServerPlayer p){
        var s=records.get(p);
        if(s==null||s.feedRank==0||s.feeding<=now(p)||s.stack!=p.getMainHandItem()||s.feedAt!=0)return 1;
        return s.feedRank==2?.75f:.85f;
    }
    // When a shell is inserted, freeze the gained time. Removing the multiplier alone
    // would rewind the script and could duplicate a shell or delay the next one.
    static long clock(ServerPlayer p,ItemStack stack,long elapsed,float normal){
        var s=records.get(p);
        if(s==null||s.feedRank<=0||s.feeding<=now(p)||s.stack!=p.getMainHandItem())return Math.round(elapsed/(double)normal);
        if(s.feedAt==0&&firstShell(s)&&Firearms.rounds(stack)>s.ammo){
            s.feedAt=1;ChapterFX.at(p,RELOAD,ChapterFX.WEAPON,p.position(),1,0);
        }
        if(s.feedAt==0)s.saved=Math.round(elapsed/(double)normal*(1/(s.feedRank==2?.75:.85)-1));
        return Math.round(elapsed/(double)normal)+s.saved;
    }
    @SubscribeEvent(priority=EventPriority.LOW) public static void damage(EntityHurtByGunEvent.Pre e){
        if(!(e.getBullet() instanceof Firearms.Flight bullet)||!(e.getAttacker() instanceof ServerPlayer p)||!(e.getHurtEntity() instanceof LivingEntity x))return;
        var shot=bullet.frosteye$group();
        if(shot==null||shot.precision==null||!shot.precision.equals(x.getUUID())||shot.origin==null||
            x.getBoundingBox().getCenter().distanceToSqr(shot.origin)<576||!DefenseTargets.enemy(p,x))return;
        shot.precision=null;
        float scale=e.isHeadShot()?e.getHeadshotMultiplier():1;
        if(scale>0)e.setBaseAmount(e.getBaseAmount()+2/scale);
        ChapterFX.hit(p,PRECISION,x);
    }
    static void resetAim(ServerPlayer p,State s,boolean released){
        if(s.until>0){
            if(released&&s.rest&&now(p)-s.began>=20&&now(p)<s.until&&has(p,FOCUS)&&s.origin.distanceToSqr(p.position())<=.0016&&s.stack==p.getMainHandItem()){
                var d=Alchemy.state(p);String key="cd."+Chapters.key(BREATH);
                d.putLong(key,Math.max(now(p),d.getLong(key)-80));Melee.energy(p,Melee.energy(p)+8);Melee.state(p).clockChanged=true;
                ChapterFX.local(p,FOCUS,ChapterFX.HINT,18,8);
            }
            ChapterFX.at(p,BREATH,ChapterFX.END,p.position(),1,0);
        }
        s.until=0;s.brace=s.rest=s.gold=false;s.standTicks=s.heldTicks=0;s.crosshair=null;
    }
    static boolean support(ServerPlayer p){
        if(!p.isShiftKeyDown()||!Firearms.supported(p))return false;
        Vec3 eye=p.getEyePosition(),base=p.position().add(0,Math.min(.94,p.getEyeHeight()-.23),0),front=Steel.face(p).scale(1.08);
        var hit=p.level().clip(new ClipContext(base,base.add(front),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        return hit.getType()==HitResult.Type.BLOCK&&Melee.clear(p,eye,eye.add(front));
    }
    record Measure(double distance,LivingEntity target){}
    static Measure trace(ServerPlayer p){
        Vec3 eye=p.getEyePosition(),v=p.getLookAngle(),to=eye.add(v.scale(64));
        var stop=p.level().clip(new ClipContext(eye,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        double max=stop.getLocation().distanceTo(eye);
        boolean has=stop.getType()==HitResult.Type.BLOCK;
        for(var b:Smoke.banks.values()){
            if(b.level()!=p.level()||now(p)-b.start()>=b.duration())continue;
            Vec3 d=b.center().subtract(eye);double depth=v.dot(d),a=9-(d.lengthSqr()-depth*depth);
            if(a>0&&depth+Math.sqrt(a)>=0&&depth-Math.sqrt(a)<=max)return new Measure(0,null);
        }
        LivingEntity found=null;
        for(var x:p.level().getEntitiesOfClass(LivingEntity.class,new AABB(eye,stop.getLocation()).inflate(.4))){
            if(x==p||!x.isPickable()||!x.isAlive()||x.isSpectator()||x.isInvisibleTo(p)||x instanceof ServerPlayer q&&Cloak.active.containsKey(q))continue;
            var point=x.getBoundingBox().clip(eye,to);
            if(point.isPresent()&&point.get().distanceTo(eye)<max){max=point.get().distanceTo(eye);found=x;has=true;}
        }
        return new Measure(has?max:0,found);
    }
    static double slope(ServerPlayer p,ResourceLocation gun,double distance){
        var data=TimelessAPI.getCommonGunIndex(gun);var prop=IGunOperator.fromLivingEntity(p).getCacheProperty();
        if(data.isEmpty()||prop==null||distance<=0)return 0;
        var bullet=data.get().getGunData().getBulletData();
        double speed=prop.getCache(GunProperties.AMMO_SPEED)*AmmoConfig.GLOBAL_BULLET_SPEED_MODIFIER.get()/20.;
        double g=bullet.getGravity(),drag=1-Math.clamp(bullet.getFriction(),0f,.99f),lost=0,vy=0,d=distance;
        for(int i=0;i<100&&d>0&&speed>.0001;i++){
            double part=Math.min(1,d/speed);lost+=vy*part;d-=speed*part;speed*=drag;vy=drag*vy+g;
        }
        return Math.max(0,lost*p.getLookAngle().horizontalDistance()/distance);
    }
    static void scope(ServerPlayer p,State s,long t,ShooterDataHolder hand){
        boolean aiming=ads(hand);
        if(s.until>0&&(!aiming||t>=s.until||s.origin.distanceToSqr(p.position())>.0016||!s.steady||!has(p,BREATH)))
            resetAim(p,s,!hand.isAiming&&!hand.isBolting&&!hand.reloadStateType.isReloading()&&s.steady);
        boolean nest=s.steady&&support(p)&&has(p,NEST);
        s.standTicks=nest?s.standTicks+1:0;s.brace=s.standTicks>=24;
        if(!s.brace)s.rest=false;
        if(s.until>t&&t>=s.began+30+(s.rest?20:0)&&!s.flash){
            s.flash=true;ChapterFX.at(p,BREATH,ChapterFX.LIGHT,p.getEyePosition(),(int)(s.until-t),1);
        }
        if(aiming&&has(p,RANGE)){
            var aim=trace(p);double d=aim.distance;
            if(d>0&&Math.abs(d-s.measuring)<.85)s.measureTicks++;else s.measureTicks=d>0?1:0;
            s.measuring=d;
            if(s.measureTicks>=10){
                s.distance=d;s.remember=t+60;
                int r=rankOf(p,ARC);s.slope=r>0&&d<=(r==1?40:64)?slope(p,s.model,d):0;
            }
            var x=aim.target;
            boolean good=s.until>t&&s.brace&&x!=null&&d>=24&&Melee.valid(p,x)&&Loadout.get(p,3)==PRECISION&&Mastery.afford(p,PRECISION);
            s.heldTicks=good?(s.crosshair==x?s.heldTicks+1:1):0;s.crosshair=x;
            s.gold=s.heldTicks>=24&&s.remember>t;
        }else {s.measureTicks=s.heldTicks=0;s.gold=false;}
        int range=aiming&&s.remember>t?(int)Math.round(s.distance*10):0;
        // A near target may be reached in the first simulation step. Its
        // physical drop is zero. Keep a centred tick distinct from "not measured".
        int rank=rankOf(p,ARC);
        boolean mark=range>0&&s.until>t&&rank>0&&s.distance<=(rank==1?40:64);
        int drop=mark?(int)Math.clamp(Math.round(s.slope*100000),0,65535):0;
        int packed=range|(s.brace?1024:0)|(s.gold?2048:0)|(s.until>t?4096:0)|(drop<<13)|(mark?1<<29:0);
        if(s.priorSignal!=packed||packed!=0&&t%15==0){
            ChapterFX.local(p,RANGE,ChapterFX.SCOPE,22,packed);s.priorSignal=packed;
        }
    }
    static void tick(ServerPlayer p,long t){
        var stack=p.getMainHandItem();var gun=Firearms.model(stack);
        var s=records.get(p);
        if(s==null&&gun==null)return;
        if(s==null)s=state(p);
        var scope=rifle(gun)?optic(stack):null;
        if(s.stack!=stack||!Objects.equals(gun,s.model)||!Objects.equals(scope,s.optic)||s.cell!=p.getInventory().selected){
            resetAim(p,s,false);s.remember=0;s.measureTicks=0;s.prepared=0;s.feedRank=0;s.suppress=0;
            s.stack=stack;s.model=gun;s.optic=scope;s.cell=p.getInventory().selected;s.position=s.prev=null;
            s.breach=null;s.advancing=0;
            ChapterFX.local(p,ADVANCE,ChapterFX.END,1,0);ChapterFX.local(p,RANGE,ChapterFX.SCOPE,1,0);
        }
        if(gun==null){records.remove(p);return;}
        var h=IGunOperator.fromLivingEntity(p).getDataHolder();
        Vec3 v=s.prev==null?Vec3.ZERO:p.position().subtract(s.prev);
        s.steady=Firearms.supported(p)&&v.lengthSqr()<.0016&&!p.isSprinting();
        if(s.advancing>0&&(s.advancing<=t||!has(p,ADVANCE)||v.dot(Steel.face(p))<-.009||!Firearms.supported(p))){
            s.advancing=0;ChapterFX.at(p,ADVANCE,ChapterFX.END,p.position(),1,0);
        }
        if(s.feedRank>0&&(t>=s.feeding||!h.reloadStateType.isReloading())){
            s.feedRank=0;ChapterFX.at(p,RELOAD,ChapterFX.WEAPON,p.position(),1,0);
        }
        if(s.breach!=null)breach(p,s,t);
        if(scope!=null&&has(p,BREATH))scope(p,s,t,h);
        s.position=s.prev;s.prev=p.position();
    }
}
