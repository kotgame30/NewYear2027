package fw.wander;

import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.EventHooks;

/** One cast per missile. Swept collision, no pickup, no block interaction. */
public final class Comet extends Projectile {
    public static final int STAR=0,ICE=1,BLADE=2;
    static final EntityDataAccessor<Integer> FORM=SynchedEntityData.defineId(Comet.class,EntityDataSerializers.INT);
    Comet(EntityType<? extends Comet> type,Level w){super(type,w);setNoGravity(true);}
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){b.define(FORM,STAR);}
    public int form(){return entityData.get(FORM);}
    static void fire(Walker m,Vec3 origin,Vec3 target,int type,float speed,float spread){
        var bolt=Wanderers.BOLT.get().create(m.level());
        if(bolt==null)return;
        bolt.setOwner(m);bolt.setPos(origin);bolt.entityData.set(FORM,type);
        Vec3 v=target.subtract(origin).normalize().yRot((float)Math.toRadians(spread));
        bolt.shoot(v.x,v.y,v.z,speed,0);
        m.level().addFreshEntity(bolt);
    }
    @Override public boolean mayInteract(Level w,net.minecraft.core.BlockPos pos){return false;}
    @Override public boolean mayBreak(Level w){return false;}
    @Override public void tick(){
        super.tick();
        var end=position().add(getDeltaMovement());
        if(level() instanceof ServerLevel w){
            if(tickCount>(form()==ICE?17:form()==BLADE?16:31)||!(getOwner() instanceof Walker m)||
                !m.isAlive()||m.retired()||groundwork.Integrated.freezes(w)||
                !Frontier.loaded(w,net.minecraft.core.BlockPos.containing(end),0)){
                discard();return;
            }
            var hit=ProjectileUtil.getHitResultOnMoveVector(this,x->x instanceof ServerPlayer p&&m.valid(p));
            if(hit.getType()!=HitResult.Type.MISS&&!EventHooks.onProjectileImpact(this,hit)){
                if(hit instanceof EntityHitResult e&&e.getEntity() instanceof ServerPlayer p)m.fight.impact(this,p);
                Trails.burst(w,hit.getLocation(),m.kind.color,13,.27);
                discard();return;
            }
        }else Trails.tracer(this);
        setPos(end);
    }
}
