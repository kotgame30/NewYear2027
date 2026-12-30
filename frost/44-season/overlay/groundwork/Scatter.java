package groundwork;
import net.minecraft.world.entity.EquipmentSlot;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import org.joml.Vector3f;
import static groundwork.ScatterRules.*;

/** A short-lived moving hazard. No mobs, terrain edits, loot, markers or remote damage. */
final class Scatter {
    private static DustParticleOptions color(float r,float g,float b,float size){
        return new DustParticleOptions(new Vector3f(r,g,b),size);
    }
    private static final DustParticleOptions ICE=color(.05f,.75f,1,1.3f),SPARK=color(1,.48f,.12f,1.25f),
        BEAM=color(1,.96f,.67f,1.8f);
    private final BlockPos entry;
    private final Vec3 center,drift;
    private final UUID user;
    private final boolean ring,red;
    private int age=0,last=-1;
    private Vec3 bow,aim;
    private final double startAngle;
    Scatter(BlockPos tile,UUID id,boolean snow,int tier,ServerLevel world){
        entry=tile;center=Vec3.atCenterOf(tile);user=id;ring=snow;red=tier==2;
        drift=ring?CampaignLine.drift(world,tile):Vec3.ZERO;
        startAngle=world.random.nextDouble()*2*Math.PI;
        world.playSound(null,tile,ring?SoundEvents.POWDER_SNOW_BREAK:SoundEvents.CHAIN_BREAK,SoundSource.BLOCKS,1,.65f);
    }
    private static void spot(ServerLevel w,ParticleOptions type,Vec3 v){
        w.sendParticles(type,v.x,v.y,v.z,1,.018,.018,.018,0);
    }
    static boolean clear(ServerLevel w,ServerPlayer p,Vec3 from,Vec3 to){
        BlockPos a=BlockPos.containing(from),b=BlockPos.containing(to);
        for(int x=Math.min(a.getX(),b.getX())>>4;x<=Math.max(a.getX(),b.getX())>>4;x++)
            for(int z=Math.min(a.getZ(),b.getZ())>>4;z<=Math.max(a.getZ(),b.getZ())>>4;z++)
                if(!w.getChunkSource().hasChunk(x,z))return false;
        return w.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()==HitResult.Type.MISS;
    }
    private void hit(ServerLevel w,ServerPlayer p,Vec3 source){
        if(!clear(w,p,source,p.getBoundingBox().getCenter()))return;
        boolean boots=ThermalKit.boots(p);
        float amount=footing(damage(ring,red,age,p.getHealth()),ring,boots);
        if(amount<.1f)return;
        // A position-aware, blockable hit that uses normal armour, shields, deaths and recovery.
        var holder=w.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DamageTypes.FALLING_BLOCK);
        p.hurt(new DamageSource(holder,source),amount);
    }
    private void pulse(ServerLevel w,ServerPlayer p){
        int n=age-WARN,phase=n/50;
        double radius=n<0?1+age*.012:edge(age);
        if(n<0&&age%12==1||n>=0&&n%50==0)
            w.playSound(null,entry,SoundEvents.GLASS_BREAK,SoundSource.BLOCKS,.95f,.6f+.1f*(age/32));
        if(age%2==0){
            int count=(int)Math.clamp(radius*4,20,60);
            double off=age*.08;
            for(int i=0;i<count;i++){
                double a=off+2*Math.PI*i/count;
                Vec3 v=center.add(radius*Math.cos(a),-.08,radius*Math.sin(a));
                if(!gap(v.x-center.x,v.z-center.z,drift.x,drift.z))
                    spot(w,i%3==0?ParticleTypes.SNOWFLAKE:ICE,v);
            }
        }
        if(age%4==0&&directed(drift.x,drift.z)){
            double towards=Math.atan2(drift.z,drift.x),reach=Math.max(1.2,radius);
            for(int side=-1;side<=1;side+=2){
                double a=towards+side*HALF_GAP;
                for(int k=0;k<3;k++){
                    double d=reach+.28*k;
                    spot(w,BEAM,center.add(Math.cos(a)*d,.04+.18*k,Math.sin(a)*d));
                }
            }
        }
        Vec3 delta=p.position().subtract(center);
        double h=delta.horizontalDistance();
        if(n>=0 && last!=phase && cross(age,h)){
            last=phase;
            if(delta.y<=.39 && delta.y>=-1.6 && !gap(delta.x,delta.z,drift.x,drift.z)){
                Vec3 from=center.add(0,Math.max(0,delta.y+.45),0);
                if(h<.2)from=center.add(.35,.25,0);
                hit(w,p,from);
            }
        }
    }
    private void follow(ServerLevel w,ServerPlayer p){
        int clock=Math.floorMod(age-WARN,STEP);
        if(age<WARN-LOCK||clock>0&&clock<STEP-LOCK){
            double theta=startAngle+age*.061;
            bow=center.add(Math.cos(theta)*1.35,1.25+.32*Math.sin(theta*2),Math.sin(theta)*1.35);
            if(!clear(w,p,center,bow))bow=center.add(0,.35,0);
        }
        if(bow==null)return;
        if(snap(age)) {
            aim=p.getBoundingBox().getCenter();
            w.playSound(null,BlockPos.containing(bow),SoundEvents.CROSSBOW_LOADING_END.value(),SoundSource.BLOCKS,.98f,.7f);
        }
        if(age%2==0)w.sendParticles(SPARK,bow.x,bow.y,bow.z,6,.12,.12,.12,.02);
        if(aim==null)return;
        Vec3 ray=aim.subtract(bow);
        int pieces=Math.max(9,(int)Math.ceil(ray.length()*1.5));
        boolean fire=fire(age);
        if(fire||age%3==0)for(int j=0;j<=pieces;j++)spot(w,fire?BEAM:SPARK,bow.add(ray.scale((double)j/pieces)));
        if(fire){
            w.playSound(null,BlockPos.containing(bow),SoundEvents.TRIDENT_HIT_GROUND,SoundSource.BLOCKS,1.1f,1.2f);
            Vec3 v=p.getBoundingBox().getCenter().subtract(bow);
            if(blast(v.x,v.y,v.z,ray.x,ray.y,ray.z))hit(w,p,bow);
            aim=null;
        }
    }
    boolean update(ServerLevel w){
        var p=w.getServer().getPlayerList().getPlayer(user);
        if(age>=limit(ring,red)||p==null||p.serverLevel()!=w||!p.isAlive()||p.hasDisconnected()||
            !Integrated.questAvailable(p)||!Integrated.survival(p)||p.distanceToSqr(center)>REACH*REACH||
            !w.getChunkSource().hasChunk(entry.getX()>>4,entry.getZ()>>4)||
            !CampaignLine.permitsEffect(w,p.blockPosition())||!CampaignLine.permitsEffect(w,entry))return true;
        if(ring)pulse(w,p);else follow(w,p);
        age++;
        return false;
    }
}
