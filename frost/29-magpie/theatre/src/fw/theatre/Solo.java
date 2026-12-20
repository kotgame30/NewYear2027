package fw.theatre;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Independent boss adapter. The template and controller used in the final duet are untouched. */
final class Solo implements Duel.Board {
    private final RoomFights.Room room;
    private final Performer actor;
    private final int index;
    private final String label;
    private final ServerBossEvent bar;
    private final SoloBrain doll;
    private final List<Duel.Target> targets=new ArrayList<>(4);
    private final Map<Integer,Vec3> previous=new HashMap<>();
    private boolean missed,paused;
    private String last="";
    private double stride;

    Solo(RoomFights.Slot slot,Performer actor){
        this.actor=actor;
        this.room=slot.room;
        index=actor.part();
        label=slot.part.type().name;
        bar=new ServerBossEvent(Component.literal(label),BossEvent.BossBarColor.YELLOW,BossEvent.BossBarOverlay.PROGRESS);
        doll=new SoloBrain(index,actor.getX()-room.origin.x,actor.getZ()-room.origin.z,actor.facing());
    }
    void clear(){
        bar.removeAllPlayers();
        previous.clear();
        targets.clear();
    }
    void defeat(){
        actor.state(actor.position(),actor.facing(),"cut",0,8,-1,0,0,Vec3.ZERO);
        actor.cue(0,0,0,0);
        Theatre.sound(actor.position(),SoundEvents.CHAIN_BREAK,.88f);
    }
    void pause(){
        if(paused)return;
        clear();
        doll.pause();
        last=""; missed=false; stride=0;
        actor.state(actor.position(),actor.facing(),"idle",0,0,-1,0,0,Vec3.ZERO);
        paused=true;
    }
    private boolean vacant(double x,double z,double r){
        if(!room.plan.fits(x,z,r))return false;
        Vec3 at=room.origin.add(x,0,z);
        return actor.level().noCollision(new AABB(at.x-r,at.y+.002,at.z-r,at.x+r,at.y+actor.getBbHeight(),at.z+r));
    }
    public boolean clear(double x,double z){
        return room.supported(x+room.origin.x,z+room.origin.z) && vacant(x,z,actor.getBbWidth()*.5+.02);
    }
    public boolean visible(double x,double z){return vacant(x,z,.075);}

    void step(ServerLevel level,List<ServerPlayer> players){
        for(var p:List.copyOf(bar.getPlayers()))if(!players.contains(p)||!actor.hasLineOfSight(p)){
            bar.removePlayer(p);
            previous.remove(p.getId());
        }
        targets.clear();
        for(ServerPlayer p:players){
            if(!actor.hasLineOfSight(p))continue;
            if(!bar.getPlayers().contains(p))bar.addPlayer(p);
            Vec3 pos=p.position(),old=previous.put(p.getId(),pos);
            targets.add(new Duel.Target(p.getId(),pos.x-room.origin.x,pos.z-room.origin.z,
                old==null?0:pos.x-old.x,old==null?0:pos.z-old.z));
        }
        if(targets.isEmpty()){pause();return;}
        paused=false;
        List<Duel.Hit> hits=doll.tick(targets,this);
        var point=room.origin.add(doll.x(),0,doll.z());
        var zone=room.origin.add(doll.zoneX(),0,doll.zoneZ());
        if(!last.equals(doll.clip())){
            last=doll.clip();
            stride=0;
            missed=false;
            if(doll.attacking())Theatre.sound(point,SoundEvents.TRIPWIRE_CLICK_ON,index==0?1.35f:.73f);
            if(last.equals("tug"))Theatre.sound(point,SoundEvents.CHAIN_PLACE,1.4f);
        }
        int age=doll.age();
        if(last.equals("walk")){
            stride+=point.distanceTo(actor.position())*(index==0?18/2.95:32/3.75);
            age=(int)Math.round(stride);
        }
        boolean contact=doll.attacking() && age==doll.impactTick();
        if(contact){
            missed=index==0 && hits.isEmpty();
            Theatre.sound(zone,index==0?SoundEvents.PLAYER_ATTACK_SWEEP:SoundEvents.IRON_GOLEM_ATTACK,index==0?1.2f:.64f);
            level.sendParticles(ParticleTypes.CRIT,zone.x,zone.y+.15,zone.z,16,.47,.12,.47,.14);
        }
        int flags=(doll.warning()?2:0) | (doll.attacking() && age>=doll.impactTick() && age<doll.impactTick()+3?4:0)
            | (missed?StageCues.MISSED:0);
        actor.state(point,doll.yaw(),doll.clip(),age,flags,-1,doll.impactTick(),doll.targetId(),zone);
        actor.cue(doll.impactTick(),doll.radius(),0,0);
        bar.setProgress(Math.clamp(actor.getHealth()/actor.getMaxHealth(),0f,1f));
        for(var h:hits)for(var player:players)if(h.targetId()==player.getId()&&room.contains(player)&&actor.hasLineOfSight(player)){
            boolean applied=player.hurt(actor.damageSources().mobAttack(actor),h.damage());
            Theatre.LOG.info("SNOW_ROOM contact={} frame={} raw={} applied={}",room.id,age,h.damage(),applied);
        }
    }
}
