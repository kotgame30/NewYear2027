package fw.beast;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** An ornament is a single, marked throwable. A real block/entity impact
 * stops its flight; fuse and damage are server-side, even if its owner dies. */
final class DepthWitch extends Depth.Attack<Witch> {
    private static final String MARK="frostbestiary.ornament";
    private static final String BORN="frostbestiary.launch";
    private static final String FUSE="frostbestiary.strike";
    DepthWitch(Witch actor){super(actor,"witch");}
    @Override public boolean canUse(){
        if(!ready() || actor.isDrinkingPotion() || actor.isInWater())return false;
        // Leave the raid-specific vanilla assistance goal alone.
        if(actor.getTarget()!=null && !(actor.getTarget() instanceof ServerPlayer))return false;
        return (victim=target(13.5))!=null;
    }
    @Override public void tick(){
        int t=age++;
        if(t<=33 && (!valid(victim,17) || !actor.hasLineOfSight(victim))){
            rest=actor.tickCount+9;
            Bestiary.stop(actor);
            finished=true;
            return;
        }
        if(t<=33)face();
        if(t==0){
            play("aim",21);
            Depth.sound(actor,SoundEvents.FIRECHARGE_USE,.56f,1.56f);
        }
        if(t==21)play("throw",34);
        // Model release = .357 of the throw.
        if(t==33)launch();
        if(t==55)play("draw",26);
        if(t==81){
            rest=actor.tickCount+13;
            finished=true;
        }
    }

    private void launch(){
        Snowball toy=new Snowball(world(),actor);
        toy.addTag(MARK);
        toy.getPersistentData().putLong(BORN,world().getGameTime());
        toy.setItem(new ItemStack(Items.FIRE_CHARGE));
        Vec3 aim=victim.position().add(0,.29,0).subtract(toy.position());
        // Drag is .99 and gravity .03. Choose a duration first, then solve
        // the discrete flight equations. The target can sidestep after launch.
        int n=(int)Math.round(13+aim.horizontalDistance()*.94);
        double stride=(1-Math.pow(.99,n))/.01;
        toy.setDeltaMovement(aim.add(0,3*(n-stride),0).scale(1/stride));
        if(world().addFreshEntity(toy))Depth.sound(actor,SoundEvents.WITCH_THROW,.87f,1.24f);
    }

    static void impact(ProjectileImpactEvent event){
        if(!(event.getProjectile() instanceof Snowball toy) || !toy.getTags().contains(MARK)
                || !(toy.level() instanceof ServerLevel level))return;
        event.setCanceled(true);
        var tag=toy.getPersistentData();
        if(tag.contains(FUSE))return;
        Vec3 contact=event.getRayTraceResult().getLocation().subtract(toy.getDeltaMovement().normalize().scale(.077));
        toy.setPos(contact);
        toy.setNoGravity(true);
        toy.setDeltaMovement(Vec3.ZERO);
        toy.hurtMarked=true;
        tag.putLong(FUSE,level.getGameTime()+14);
        Depth.sound(toy,SoundEvents.GLASS_HIT,.9f,1.49f);
    }

    static void flight(EntityTickEvent.Pre event){
        if(!(event.getEntity() instanceof Snowball toy) || !toy.getTags().contains(MARK)
                || !(toy.level() instanceof ServerLevel level))return;
        long now=level.getGameTime();
        var tag=toy.getPersistentData();
        if(!tag.contains(BORN) || now-tag.getLong(BORN)>88){
            toy.discard();
            return;
        }
        Vec3 c=toy.position();
        if(!tag.contains(FUSE)){
            level.sendParticles(ParticleTypes.FLAME,c.x,c.y+.093,c.z,1,.055,.05,.055,.003);
            return;
        }
        long left=tag.getLong(FUSE)-now;
        if(left>0){
            // Freeze only this marked projectile. The fuse always uses world time.
            event.setCanceled(true);
            level.sendParticles(ParticleTypes.FIREWORK,c.x,c.y+.139,c.z,3,.064,.061,.064,.031);
            if(left==13 || left==6)Depth.ring(level,c.add(0,.075,0),2.6,ParticleTypes.FLAME,12);
            return;
        }
        if(left==0)detonate(level,toy,c);
        toy.discard();
    }

    private static void detonate(ServerLevel level,Snowball toy,Vec3 c){
        Depth.sound(toy,SoundEvents.FIREWORK_ROCKET_BLAST,1.25f,1.37f);
        level.sendParticles(ParticleTypes.EXPLOSION,c.x,c.y,c.z,1,.04,.04,.04,0);
        level.sendParticles(ParticleTypes.FIREWORK,c.x,c.y,c.z,24,.24,.21,.24,.122);
        level.sendParticles(ParticleTypes.WITCH,c.x,c.y,c.z,10,.45,.22,.45,.088);
        // Deliberately never call Level.explode, edit blocks or burn dropped items.
        for(ServerPlayer p:level.getEntitiesOfClass(ServerPlayer.class,toy.getBoundingBox().inflate(2.65))){
            if(!Bestiary.valid(p))continue;
            Vec3 hit=p.getBoundingBox().getCenter();
            double d=hit.distanceTo(c);
            if(d>2.65 || !Depth.clear(level,toy,c,hit))continue;
            if(p.hurt(level.damageSources().explosion(toy,toy.getOwner()),(float)(6.25-1.42*d))){
                p.knockback(.34,c.x-p.getX(),c.z-p.getZ());
                p.hurtMarked=true;
            }
        }
    }
}
