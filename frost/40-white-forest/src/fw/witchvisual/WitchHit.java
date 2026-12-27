package fw.witchvisual;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import java.util.*;
import static fw.witchvisual.WitchSpellGeometry.*;
import com.mojang.logging.LogUtils;

/** Per-cast authoritative collisions; independent tracked needles use this cast ledger.
 * Each authored flight segment is swept against the nearest block or player. */
public final class WitchHit {
    private static final ResourceKey<DamageType> MELEE=key("ice_melee"), PROJECTILE=key("ice_projectile"), GROUND=key("ice_ground");
    private static ResourceKey<DamageType> key(String name){return ResourceKey.create(Registries.DAMAGE_TYPE,ResourceLocation.fromNamespaceAndPath(WitchMod.ID,name));}
    private final WitchMob witch;private final WitchBrain.Spell spell;private final WitchAttackLayout layout;private final int phase;
    private final Set<UUID> once=new HashSet<>();private final Map<UUID,Integer> fanHits=new HashMap<>();private final Set<UUID> fog=new HashSet<>();
    private final Set<WitchNeedle> needles=new HashSet<>(); private int spent,launched,last=-1;private boolean logged;
    public WitchHit(WitchMob witch,WitchBrain.Spell spell){this.witch=witch;this.spell=spell;phase=witch.phase();layout=new WitchAttackLayout(spell.clip,witch.castOrigin(),witch.lockedPoint(),witch.lockedYaw(),0);}
    static boolean eligible(ServerPlayer p){return p.isAlive()&&!p.isSpectator()&&!p.isCreative();}
    private ServerLevel level(){return (ServerLevel)witch.level();}
    private boolean clear(Vec3 a,Vec3 b){return level().clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,witch)).getType()==HitResult.Type.MISS;}
    private Vec3 chest(ServerPlayer p){return p.position().add(0,Math.min(1.15,p.getBbHeight()*.7),0);}
    private boolean seen(Vec3 origin,ServerPlayer p){return clear(origin.add(0,1.5,0),chest(p));}
    private boolean damage(ServerPlayer p,float hp,ResourceKey<DamageType> type,int tick){return damage(p,hp,type,tick,null);} private boolean damage(ServerPlayer p,float hp,ResourceKey<DamageType> type,int tick,WitchNeedle projectile){
        if(!eligible(p)||witch.isReflection()||witch.actorRole()>=2||!witch.isAlive())return false;
        DamageSource source=new DamageSource(level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(type),projectile==null?witch:projectile,witch);
        boolean blocked=p.isDamageSourceBlocked(source);float before=p.getHealth();
        boolean applied=p.hurt(source,hp);
        if(blocked){
            Vec3 guard=p.position().add(0,p.getBbHeight()*.59,0)
                .add(p.getViewVector(1).multiply(1,0,1).normalize().scale(.74));
            WitchContact.Mark.GUARD.at(level(),guard);
        } else if(applied&&projectile==null&&type==MELEE){
            Vec3 normal=witch.position().subtract(p.position()).multiply(1,0,1).normalize();
            WitchContact.Mark.SNAP.at(level(),chest(p).add(normal.scale(.32)));
        }
        if(Boolean.getBoolean("fw.witch.hitqa"))System.out.println("WITCH_HIT spell="+spell+" frame="+tick+" hp="+hp+" before="+before+" after="+p.getHealth()+" shield="+blocked+" applied="+applied);
        return applied&&!blocked;
    }
    private static double nearRadius(Vec3 center,AABB b){double x=WitchAttackLayout.clamp(center.x,b.minX,b.maxX)-center.x,z=WitchAttackLayout.clamp(center.z,b.minZ,b.maxZ)-center.z;return Math.hypot(x,z);}
    private static double farRadius(Vec3 c,AABB b){return Math.hypot(Math.max(Math.abs(b.minX-c.x),Math.abs(b.maxX-c.x)),Math.max(Math.abs(b.minZ-c.z),Math.abs(b.maxZ-c.z)));}
    public static boolean radial(Vec3 center,AABB b,double inner,double outer,double below,double above){
        return b.minY<=center.y+above&&b.maxY>=center.y-below&&nearRadius(center,b)<=outer&&farRadius(center,b)>=inner;
    }
    public static boolean sweep(Vec3 center,float yaw,AABB b,int n){
        return sweep(center,yaw,b,n,false);
    }
    public static boolean sweep(Vec3 center,float yaw,AABB b,int n,boolean dash){
        if(n<0||n>=SWEEP_TICKS||!radial(center,b,0,REACH,.15,2.7))return false;
        Vec3 d=b.getCenter().subtract(center);double angle=Math.toDegrees(Math.atan2(d.x,d.z))+yaw;
        angle=((angle+180)%360+360)%360-180;
        double margin=Math.toDegrees(Math.asin(Math.min(1,.32/Math.max(.32,d.horizontalDistance()))));
        return d.horizontalDistance()<.5||angle+margin>=sweepLo(n,dash)&&angle-margin<=sweepHi(n,dash);
    }
    private void melee(int tick){
        int n=tick-spell.commitTick;if(n<0||n>=SWEEP_TICKS)return;
        Vec3 center=spell==WitchBrain.Spell.DASH?witch.position():layout.origin;
        for(ServerPlayer p:level().players()){
            if(!eligible(p)||once.contains(p.getUUID())||!sweep(center,layout.yaw,p.getBoundingBox(),n,spell==WitchBrain.Spell.DASH)||!seen(center,p))continue;
            once.add(p.getUUID());damage(p,WitchBalance.attack(spell,phase),MELEE,tick);
        }
    }
    private void roots(int tick){
        if(tick!=ROOTS)return;
        Vec3 center=layout.world(layout.aim);
        if(!WitchTerrain.linked(level(),layout.origin,center))return;
        for(ServerPlayer p:level().players()){
            if(!eligible(p)||once.contains(p.getUUID())||nearRadius(center,p.getBoundingBox())>ROOTS_RADIUS||!seen(layout.origin,p))continue;
            double floor=WitchTerrain.connected(level(),center,p.getX(),p.getZ());
            if(!Double.isFinite(floor)||p.getY()<floor-.15||p.getY()>floor+1.1)continue;
            once.add(p.getUUID());if(damage(p,WitchBalance.attack(spell,phase),GROUND,tick))p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN,40,1),witch);
        }
    }
    private void abyss(int tick){
        if(tick<ABYSS||tick>ABYSS_END)return;
        double r=abyssRadius(tick),previous=abyssRadius(tick-1);
        for(ServerPlayer p:level().players()){
            if(!eligible(p)||once.contains(p.getUUID())||nearRadius(layout.origin,p.getBoundingBox())>Math.min(ABYSS_RADIUS,r+ABYSS_MARGIN)||farRadius(layout.origin,p.getBoundingBox())<Math.max(0,previous-ABYSS_MARGIN))continue;
            double floor=WitchTerrain.connected(level(),layout.origin,p.getX(),p.getZ());
            if(!Double.isFinite(floor)||p.getY()>floor+.58||p.getY()<floor-.16)continue;
            once.add(p.getUUID());if(damage(p,WitchBalance.attack(spell,phase),GROUND,tick))p.knockback(.55,layout.origin.x-p.getX(),layout.origin.z-p.getZ());
        }
    }
    private void silence(int tick){
        fog.clear();if(tick<SILENCE||tick>=SILENCE_END)return;Vec3 center=layout.world(layout.aim);
        for(ServerPlayer p:level().players()){
            if(!eligible(p)||nearRadius(center,p.getBoundingBox())>FOG_RADIUS)continue;
            double floor=WitchTerrain.connected(level(),center,p.getX(),p.getZ());
            if(Double.isFinite(floor)&&p.getY()>=floor-.5&&p.getY()<=floor+2.5)fog.add(p.getUUID());
        }
    }
    int fogCount(){return fog.size();}
    boolean contains(ServerPlayer p){return fog.contains(p.getUUID());}
    void cancel(){for(WitchNeedle p:needles)p.discard();needles.clear();}
    private void stop(int index){spent|=1<<index;witch.setSpentProjectiles(spent);}
    void cancelCrystal(int i){if(spell!=WitchBrain.Spell.CRYSTALS)return;for(WitchNeedle p:needles)if(p.clip()==17&&p.index()==i)p.discard();stop(5+i);}
    void projectileEnded(WitchNeedle p){stop(p.clip()==17?5+p.index():p.index());}
    void projectileHit(WitchNeedle p,ServerPlayer victim,int tick){
        if(!needles.contains(p)||witch.currentHit()!=this||!witch.isAlive()||witch.isReflection()||witch.actorRole()>=2)return;
        if(p.clip()==17)damage(victim,WitchBalance.attack(spell,phase),PROJECTILE,tick,p);
        else{UUID id=victim.getUUID();int count=fanHits.getOrDefault(id,0);if(count<2){fanHits.put(id,count+1);damage(victim,WitchBalance.attack(spell,phase),PROJECTILE,tick,p);}}
    }
    private void launch(int tick,int index,boolean crystal)throws Exception{
        int start=WitchSpellGeometry.launch(crystal,index),bit=crystal?5+index:index;
        if(tick!=start||((spent|launched)&(1<<bit))!=0)return;
        if(crystal&&((witch.destroyedMask()&(1<<index))!=0||(!witch.isReflection()&&(witch.crystal(index)==null||!witch.crystal(index).active())))){stop(bit);return;}
        WitchNeedle needle=WitchMod.NEEDLE.get().create(level());
        if(needle==null){stop(bit);return;}
        needle.start(witch,this,layout,phase,index,witch.castStartTick());
        if(!needle.clearLaunch()||!level().addFreshEntity(needle)){stop(bit);return;}
        // One crack per actual fan, one per surviving crystal. No sound from a blocked muzzle.
        if(crystal||launched==0)WitchFoley.launched(witch,tick,needle.position());
        needles.add(needle);launched|=1<<bit;witch.setLaunchedProjectiles(launched);
        if(Boolean.getBoolean("fw.witch.hitqa")||Boolean.getBoolean("fw.witch.terrainqa"))System.out.println("WITCH_NEEDLE_LAUNCH clip="+spell.clip+" shot="+index+" id="+needle.getId()+" frame="+tick);
    }
    public void tick(int frame){
        if(logged||frame<=last||(!witch.isReflection()&&witch.actorRole()>=2)||!witch.isAlive())return;
        // Only ticks belonging to this live cast. Never replay a cast after loading a save.
        last=frame;
        // Copies launch only cosmetic needles; never enter a damage, fog, slow or knockback branch.
        if(witch.isReflection()&&spell!=WitchBrain.Spell.FAN&&spell!=WitchBrain.Spell.CRYSTALS)return;
        try{
            switch(spell){
                case SLASH,DASH -> melee(frame);
                case FAN -> {for(int i=0;i<5;i++)launch(frame,i,false);}
                case ROOTS -> roots(frame);
                case ABYSS -> abyss(frame);
                case SILENCE -> silence(frame);
                case CRYSTALS -> {for(int i=0;i<3;i++)launch(frame,i,true);}
                case REFLECTION -> {} // Existing visual doubles never damage or apply an effect.
            }
        }catch(Exception e){if(!logged){logged=true;LogUtils.getLogger().error("Frost Witch hit test failed; cast stopped safely",e);}cancel();spent=255;witch.setSpentProjectiles(spent);}
    }
}
