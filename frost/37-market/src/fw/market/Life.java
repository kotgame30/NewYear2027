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
    private boolean storm,night,weatherWarning;
    private final Map<UUID,Integer> leaning=new HashMap<>();
    private final Map<UUID,Long> cooldown=new HashMap<>();
    Life(Foma f){this.f=f;}
    void manualLights(){manual=Ledger.now()+1200;}
    private static final class LocalWeather {
        static boolean whiteout(ServerLevel w,Vec3 at,boolean alreadyInside){
            var manager=weather2.ServerTickHandler.getWeatherManagerFor(w);
            if(manager==null)return false;
            // 2.8.7's "by intensity" method returns the nearest 3D centre.
            // A fading cell there may conceal a second, wider snow front.
            for(var object:manager.getStormObjects()){
                if(!(object instanceof weather2.weathersystem.storm.WeatherObjectParticleStorm cell)
                    ||cell.isDead||cell.getType()!=weather2.weathersystem.storm.WeatherObjectParticleStorm.StormType.SNOWSTORM)continue;
                double intensity=cell.getIntensity();
                if(intensity>(alreadyInside?.14:.18)&&cell.pos.subtract(at).horizontalDistance()<=cell.getSize()+(alreadyInside?9:6))
                    return true;
            }
            return false;
        }
    }
    static boolean atFront(ServerLevel w,Vec3 at){
        if(!ModList.get().isLoaded("weather2"))return false;
        try{return LocalWeather.whiteout(w,at,false);}
        catch(LinkageError|RuntimeException unavailable){return false;}
    }
    boolean snowstorm(ServerLevel w){
        if(Ledger.now()>=nextWeather){
            nextWeather=Ledger.now()+42;
            night=w.isNight();
            boolean was=storm;
            storm=false;
            if(ModList.get().isLoaded("weather2")){
                try{storm=LocalWeather.whiteout(w,f.local(0,0,0),was);}
                catch(LinkageError|RuntimeException unsupported){
                    if(!weatherWarning){
                        weatherWarning=true;
                        com.mojang.logging.LogUtils.getLogger().warn("FrostMarket: local Weather2 reading unavailable. Skipping invitations.",unsupported);
                    }
                }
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
    static boolean restricted(ServerPlayer p){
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
