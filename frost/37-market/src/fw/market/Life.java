package fw.market;

import java.util.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/** Small social and weather cues. Touching a car is never a combat offence. */
final class Life {
    private final Foma f;
    private static final String NOTES="fomaCarNotes";
    private long nextWeather,manual,remarkUntil,nextOffer;
    private boolean storm,night;
    private final Map<UUID,Integer> leaning=new HashMap<>();
    private final Map<UUID,Long> cooldown=new HashMap<>();
    Life(Foma f){this.f=f;}
    void manualLights(){manual=Ledger.now()+1200;}
    private static final class LocalWeather {
        static boolean whiteout(ServerLevel w,Vec3 at){
            var manager=weather2.ServerTickHandler.getWeatherManagerFor(w);
            if(manager==null)return false;
            var storm=manager.getClosestParticleStormByIntensity(at,
                weather2.weathersystem.storm.WeatherObjectParticleStorm.StormType.SNOWSTORM);
            return storm!=null&&storm.getIntensity()>.18&&storm.pos.subtract(at).horizontalDistance()<=storm.getSize()+6;
        }
    }
    boolean snowstorm(ServerLevel w){
        if(Ledger.now()>=nextWeather){
            nextWeather=Ledger.now()+42;
            night=w.isNight();
            storm=w.isThundering();
            if(!storm&&ModList.get().isLoaded("weather2")){
                try{storm=LocalWeather.whiteout(w,f.local(0,0,0));}
                catch(LinkageError|RuntimeException unsupported){storm=w.isRaining();}
            }
            f.rideState(8,storm);
        }
        return storm;
    }
    boolean cold(){return storm||night&&f.level().isRaining();}
    boolean dark(){return night;}
    void tick(ServerLevel w,List<ServerPlayer> here){
        long now=Ledger.now();
        snowstorm(w);
        var car=Gelik.cabin(f);
        if(car==null)return;
        if(now>manual&&!Gelik.occupied(f))car.headlights(night||storm||w.isRaining()||f.engine());
        if(now%4!=0)return;
        if(storm&&now>=nextOffer&&!f.guard.unsafe()&&!Journey.leaving()&&f.rideOffered()
            &&!f.trunk.busy()&&!Gelik.occupied(f)&&!f.voice.speaking()){
            nextOffer=now+16;
            if(Gelik.invitePassenger(f,false))nextOffer=now+650;
        }
        for(var p:here){
            if(p.isPassenger()||f.dispute.banned(p))continue;
            var v=f.relative(p.position());
            // Only sustained movement directly into the body counts. Walking past is fine.
            boolean shoulder=Math.abs(v.y)<.8&&Math.abs(v.x)<1.32&&Math.abs(v.z)<2.57&&p.isSprinting()
                &&p.getLookAngle().dot(f.local(0,1,0).subtract(p.getEyePosition()).normalize())>.63;
            if(!shoulder){leaning.remove(p.getUUID());continue;}
            if(leaning.merge(p.getUUID(),4,Integer::sum)==16)record(p,"push");
        }
    }
    boolean restricted(ServerPlayer p){
        var r=Ledger.data().getCompound(NOTES).getCompound(p.getStringUUID());
        return r.getLong("quiet")>Ledger.now();
    }
    int patience(ServerPlayer p){
        var r=Ledger.data().getCompound(NOTES).getCompound(p.getStringUUID());
        return r.getLong("end")>Ledger.now()&&r.getInt("count")>=3?-1:0;
    }
    void record(ServerPlayer p,String event){
        long now=Ledger.now();
        if(f.dispute.down||f.travelling()||f.dispute.banned(p)||p.distanceToSqr(f.local(0,0,0))>49)return;
        if(!Set.of("push","driver","honk").contains(event))return;
        if(now<cooldown.getOrDefault(p.getUUID(),0L))return;
        cooldown.put(p.getUUID(),now+32);
        var notes=Ledger.data().getCompound(NOTES);
        var r=notes.getCompound(p.getStringUUID());
        int count=r.getLong("end")<=now?0:r.getInt("count");
        count+=event.equals("push")?2:1;
        r.putLong("end",now+1800);r.putInt("count",count);
        boolean limit=count>=(f.voice.regular(p)?7:5);
        if(limit)r.putLong("quiet",now+600);
        notes.put(p.getStringUUID(),r);Ledger.data().put(NOTES,notes);
        if(event.equals("push")||limit){
            f.routine.notice(p);f.routine.scold();
            if(now>=remarkUntil){
                remarkUntil=now+50;
                if(!event.equals("push"))f.voice.react(f,p,"driver");
            }
            if(limit)Gelik.eject(f,p);
        }
    }
}
