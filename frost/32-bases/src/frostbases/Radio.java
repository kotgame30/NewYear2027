package frostbases;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.*;
import static frostbases.PowerType.*;
import static frostbases.EquipmentSeries.Signal.*;

/** The only wireless links. A prepaid field coil cannot enter a wired group, control
 * any actuator or lift an ACL. Only loaded terminals already indexed by PowerGrid exist. */
final class Radio {
    private Radio(){}
    static final class Coil {
        final Station f;
        int ticks;
        boolean attached;
        Coil(Station station){f=station;}
        void expire(){
            ticks=0;
            f.charge=0;
            f.enabled=false;
            f.stop();
            f.n.persist();
        }
        int price(){return f.mode==0?Rules.HAZE_PRICE.get():f.mode==1?Rules.LURE_PRICE.get():Rules.BUG_PRICE.get();}
        int range(){return f.mode==0?Rules.HAZE_RADIUS.get():f.mode==1?Rules.VIEW_RANGE.get():1;}
        int duration(){return f.mode==0?Rules.HAZE_SECONDS.get():f.mode==1?Rules.LURE_SECONDS.get():Rules.BUG_SECONDS.get();}
        boolean attachable() {
            var rear=f.at.relative(f.n.front().getOpposite());
            if(!f.here(rear) || RaidPolicy.held(f.level(),rear) || f.service().reserved(rear))return false;
            var block=f.level().getBlockState(rear).getBlock();
            return block instanceof DoorBlock || block instanceof TrapDoorBlock || block instanceof FenceGateBlock ||
                block instanceof GateBlock || block instanceof GateLeaf;
        }
        void modeOrStop(ServerPlayer p) {
            if(f.enabled) {
                expire();f.n.sound(OFF);f.hint(p,"Цепь разомкнута · заряд сброшен");return;
            }
            f.mode(f.mode+1);
            f.hint(p,status()+" · приложите приёмник");
        }
        String status(){
            if(!f.enabled)return f.choices()[f.mode]+" · "+price()+" FE";
            return f.damaged?"Нет контакта":f.choices()[f.mode]+" · "+f.charge+" с";
        }
        void arm(ServerPlayer p,ItemStack kit){
            if(!f.owner(p) || f.n.grid==null || !f.n.livePort() || f.service().reserved(f.at))return;
            if(f.enabled){f.hint(p,status());return;}
            if(f.mode==2 && !attachable()){f.hint(p,"Поставьте на дверь или люк");return;}
            if(f.n.grid.occupied(f)){f.hint(p,"Уже работает один модуль");return;}
            if(!Finder.spend(kit,price())){f.hint(p,"Нужно "+price()+" FE в приёмнике");return;}
            f.charge=duration();ticks=f.charge*20;attached=false;
            f.enabled=true;f.n.persist();f.n.sound(LINK);
            f.hint(p,status());
        }
        void step(long now) {
            if(!f.enabled)return;
            if(!f.n.active || !f.n.livePort() || f.n.owner()==null || f.level().getPlayerByUUID(f.n.owner())==null ||
                    f.service().reserved(f.at) || ticks<=0 || f.n.grid.occupied(f)) {
                expire();return;
            }
            if(f.mode==0)jam(now);
            else if(f.mode==1 && ticks%100==0)lure(now);
            else if(f.mode==2 && ticks%4==0)contact(now);
            if(ticks%20==0){
                f.charge=(ticks+19)/20;
                if(f.mode==0 && ticks%80==0) f.n.sound(INTERFERENCE);
                if(Rules.PARTICLES.get()>0 && (f.mode!=2 || f.lit)){
                    var v=Sensors.origin(f);
                    f.level().sendParticles(f.mode==1?ParticleTypes.WAX_OFF:ParticleTypes.ELECTRIC_SPARK,
                        v.x,v.y,v.z,3,.08,.08,.08,.025);
                }
            }
            f.lit=f.mode==0 || f.until>now;
            // Each active tick is billed. A paused or unloaded chunk never catches up.
            ticks--;f.n.persist();
        }
        private void contact(long now){
            f.damaged=!attachable();
            if(f.damaged){f.started=-1;attached=false;f.until=0;return;}
            boolean open=f.level().getBlockState(f.at.relative(f.n.front().getOpposite())).getValue(BlockStateProperties.OPEN);
            if(attached && open!=f.previous) {
                f.started=now;
                f.until=now+120;
                f.n.sound(CONTACT);
            }
            f.previous=open;attached=true;
        }
        private void jam(long now){
            if(ticks%4!=0 && ticks!=1)return;
            int[] targets={0};
            f.n.grid.local(f.at,range(),128,n->{
                if(targets[0]>=Rules.HAZE_TARGETS.get() || !(n.type().camera() || n.type()==WATCH || n.type()==SENTRY) || !n.station.live ||
                    !n.livePort() || f.service().reserved(n.getBlockPos()))return;
                if(loss(f.level(),Sensors.origin(f),Vec3.atCenterOf(n.getBlockPos()),range())>=range()+.5)return;
                n.station.staticUntil=now+5;
                targets[0]++;
            });
        }
        private void lure(long now){
            f.n.sound(LATCH);
            f.until=now+26;
            f.level().gameEvent((net.minecraft.world.entity.Entity)null,net.minecraft.world.level.gameevent.GameEvent.HIT_GROUND,f.at);
            // Real object in the detection cone, not a forged entity. Never supplies a weapon target.
            var target=Sensors.origin(f);
            f.n.grid.local(f.at,range(),128,n->{
                if(n.type()!=WATCH || !n.livePort() || !n.station.live || n.station.jam ||
                    f.service().reserved(n.getBlockPos()))return;
                var w=n.station;
                var delta=target.subtract(Sensors.origin(w));
                if(delta.normalize().dot(Sensors.front(w))>.73 && Sensors.clear(w,Sensors.origin(w),target))
                    Sensors.pulse(w,now,"Движение в секторе");
            });
        }
    }

    /** Active transmitter, state kept only while this terminal is powered. */
    static void send(Station f,long t){
        if(f.type!=DISPATCH)return;
        var guard=f.group.desk(f);
        int level=0;
        if(guard!=null && guard.live && guard.mode!=3) {
            level=guard.lit?guard.severity:guard.damaged?3:guard.testUntil>t?4:0;
        } else if(guard==null)level=Math.min(2,SignalLine.hits(f));
        if(level>0 && level!=f.lastReading){
            f.started=t;f.severity=level;f.until=t+20L*Rules.RADIO_MEMORY.get();
            f.n.sound(CONTACT);
        }
        f.lastReading=level;f.lit=level>0;
        if(!f.lit && f.until<=t){f.severity=0;f.started=-1;}
    }
    static double loss(ServerLevel w,Vec3 from,Vec3 to,int reach){
        double range=from.distanceTo(to),d=range;
        int n=(int)Math.ceil(range*1.6);
        BlockPos old=BlockPos.containing(from),end=BlockPos.containing(to);
        for(int i=1;i<n;i++){
            var hit=BlockPos.containing(from.lerp(to,i/(double)n));
            if(hit.equals(old) || hit.equals(end))continue;
            if(!w.hasChunkAt(hit) || !w.shouldTickBlocksAt(ChunkPos.asLong(hit)))return Double.MAX_VALUE;
            var state=w.getBlockState(hit);
            if(state.is(net.minecraft.tags.BlockTags.WOOL))d+=3.5;
            else if(state.isSolidRender(w,hit))d+=2.25;
            old=hit;
            if(d>reach+.5)break;
        }
        return d;
    }
    static int bearing(ServerPlayer p,Vec3 to) {
        var d=to.subtract(p.getEyePosition());
        if(d.horizontalDistanceSqr()<2.25)return 8;
        double angle=Math.toDegrees(Math.atan2(-d.x,d.z))-p.getYRot();
        return Math.floorMod((int)Math.round(angle/45),8);
    }
    static int bars(double fraction){return Math.clamp(1+(int)((1-fraction)*4),1,4);}
    private static String kind(PowerNode n){
        if(n.type()==MOTH)return n.station.mode==0?"Помеха":"Датчик";
        if(n.type()==DISPATCH)return "Передатчик";
        if(n.type().camera())return "Оптика";
        if(n.type().detector())return "Датчик";
        if(n.type().station())return "Автоматика";
        if(n.type().electric())return "Привод";
        return "Питание";
    }
    private static final class Peak {
        double score;
        int sector=8,bands;
        String signal="";
    }
    static FieldPing listen(ServerPlayer p,boolean mail){
        var w=p.serverLevel();
        var grid=PowerGrid.existing(w);
        var peak=new Peak();
        int range=mail?Rules.RADIO_RANGE.get():Rules.SCAN_RANGE.get();
        if(grid!=null)grid.local(p.blockPosition(),range,mail?448:192,n->{
            var f=n.station;
            if(mail) {
                if(n.type()!=DISPATCH && !(n.type()==MOTH && f.mode==2) || !p.getUUID().equals(n.owner()))return;
            } else if(n.type()==CABLE || n.type()==CALL || n.type()==LAMP || n.type()==SECRET ||
                n.type().mechanical() && n.type()!=MOTH || n.type()==HATCH || n.type()==METER)return;
            if(!n.livePort() || ShelterService.forLevel(w).reserved(n.getBlockPos()) || f!=null && !f.live ||
                f==null && n.face()!=PowerNode.Face.LIVE && n.face()!=PowerNode.Face.LOW)return;
            Vec3 to=Vec3.atCenterOf(n.getBlockPos());
            var d=to.subtract(p.getEyePosition());
            double weight=1;
            if(!mail){
                double axis=p.getLookAngle().dot(d.normalize());
                if(axis<.48 && d.lengthSqr()>6)return;
                weight=.68+.32*Math.max(0,axis);
            }
            double distance=loss(w,p.getEyePosition(),to,range)/weight;
            if(distance>range)return;
            double signal=1-distance/(range+.4);
            String what;
            if(mail){
                long age=f.started<0?0:Math.max(0,(w.getGameTime()-f.started)/20);
                if(n.type()==MOTH) {
                    if(f.damaged)return;
                    what="Контакт · "+(f.previous?"открыто":"закрыто")+(f.lit?" · "+age+" с":"");
                    if(f.lit)signal+=2;
                } else {
                    what=f.zone()+" · "+switch(f.severity) {
                        case 1->"сигнал";case 2->"два сигнала";case 3->"обрыв";case 4->"учения";default->"дежурство";};
                    if(f.severity>0){what+=" · "+age+" с";signal+=2+1d/(age+1);}
                }
            } else what=kind(n);
            if(signal<=peak.score)return;
            peak.score=signal;peak.signal=what;peak.bands=bars(distance/range);peak.sector=mail?-1:bearing(p,to);
        });
        String title=mail?"ПОСТ":"ПОИСК";
        return new FieldPing(title,peak.score>0?peak.signal:mail?"Нет связи":"Тихо",peak.sector,peak.bands);
    }
}
