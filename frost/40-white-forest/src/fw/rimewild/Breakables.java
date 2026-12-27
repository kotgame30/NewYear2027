package fw.rimewild;

import net.minecraft.network.syncher.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

final class Breakables {
    final Denizen m;
    final String[] plugs;
    final Gem[] parts;
    final float max;
    final float[] left=new float[3];
    int reset;
    Breakables(Denizen owner){
        m=owner;plugs=switch(m.kin){
            case WHITEHART -> new String[]{"rackL","rackR"};
            case PUPIL -> new String[]{"source0","source1","source2"};
            case WINDFALL -> new String[]{"core"};
            default -> new String[0];
        };
        max=switch(m.kin){case WHITEHART->18;case PUPIL->11;default->6;};
        parts=new Gem[plugs.length];java.util.Arrays.fill(left,max);
    }
    void clean(){for(Gem g:parts)if(g!=null)g.discard();}
    boolean exposed(int n){
        if(!m.isAlive()||m.copy()||m.isRemoved()||m.vanished()||m.asleep()||m.lost(n))return false;
        if(m.on("phase")&&m.age()>=7&&m.age()<24)return false;
        if(m.on("ritual")&&m.age()<(12+n*10))return false;
        return m.kin!=Kin.WINDFALL||m.life>=reset;
    }
    void follow(){
        if(parts.length==0)return;
        m.pose(0);
        for(int i=0;i<parts.length;i++){
            Gem g=parts[i];
            if(!exposed(i)){
                if(g!=null)g.discard();parts[i]=null;continue;
            }
            Vec3 v=m.rig.world(plugs[i],m.position(),m.yaw(0));
            if(g==null||g.isRemoved()){
                g=Rimewild.GEM.get().create(m.level());
                g.bind(m,i,v);parts[i]=g;
                if(!m.realm().addFreshEntity(g)){parts[i]=null;continue;}
            }
            g.snap(v);
        }
    }
    boolean hit(int n,DamageSource source,float dmg){
        if(!(source.getEntity() instanceof Player p)||p.isSpectator()||dmg<=0||!exposed(n))return false;
        Vec3 at=m.at(plugs[n]), from=source.getSourcePosition();
        if(from==null||from.distanceToSqr(at)<.1)from=p.getEyePosition();
        if(!Combat.clear(m,from,at))return false;
        if(m.kin==Kin.WINDFALL && Combat.front(m,from,-.18))return false;
        float multiplier=m.on("snag")?2.45f:1;
        left[n]-=dmg*multiplier;
        if(left[n]>0){
            Rimewild.sound(m,m.kin==Kin.WHITEHART?"rack":"hurt",at,.6f);
            Flake.PRISM.emit(m.realm(),at,6,.12,.038);m.brain.notice(p);return true;
        }
        m.brain.notice(p);
        Flake.SHARD.emit(m.realm(),at,17,.15,.13);
        if(m.kin==Kin.WINDFALL){
            reset=m.life+66;left[0]=max;
            m.hurt(source,Math.max(14,dmg*1.72f));
            if(m.isAlive())m.play("core");
        }else{
            m.getEntityData().set(Denizen.LOST,m.loss()|(1<<n));
            m.play(m.kin==Kin.PUPIL?"lost":"shed");
            if(m.kin==Kin.PUPIL && n==1)m.brain.clearMirrors();
        }
        if(parts[n]!=null){parts[n].discard();parts[n]=null;}
        return true;
    }
}

/** A target bound to a true animated socket. The visible mesh is on its owner. */
final class Gem extends Entity {
    static final EntityDataAccessor<Integer> OWNER=SynchedEntityData.defineId(Gem.class,EntityDataSerializers.INT);
    static final EntityDataAccessor<Integer> SLOT=SynchedEntityData.defineId(Gem.class,EntityDataSerializers.INT);
    Denizen owner;int index;long next;
    Gem(EntityType<? extends Gem> type,Level level){
        super(type,level);noPhysics=true;setNoGravity(true);
    }
    void bind(Denizen m,int i,Vec3 v){
        owner=m;index=i;entityData.set(OWNER,m.getId());entityData.set(SLOT,i);
        snap(v);setOldPosAndRot();
    }
    void snap(Vec3 v){setPos(v.x,v.y-.32,v.z);}
    @Override public boolean isPickable(){return !isRemoved();}
    @Override public boolean isAttackable(){return true;}
    @Override public boolean canBeHitByProjectile(){return !isRemoved();}
    @Override public boolean hurt(DamageSource s,float amount){
        if(level().isClientSide||owner==null||isRemoved()||level().getGameTime()<next)return false;
        if(!owner.breaks.hit(index,s,amount))return false;
        next=level().getGameTime()+5;return true;
    }
    @Override public void tick(){
        super.tick();
        if(level().isClientSide()){
            if(level().getEntity(entityData.get(OWNER)) instanceof Denizen m){
                int n=entityData.get(SLOT);
                if(n>=0 && n<m.breaks.plugs.length)snap(m.at(m.breaks.plugs[n]));
            }
        }else if(owner==null||!owner.breaks.exposed(index)||owner.level()!=level()||owner.breaks.parts[index]!=this)discard();
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){b.define(OWNER,0);b.define(SLOT,0);}
    @Override protected void addAdditionalSaveData(CompoundTag t){}
    @Override protected void readAdditionalSaveData(CompoundTag t){}
}
