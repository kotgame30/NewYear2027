package frostbases;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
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
 * any actuator or lift an ACL. Posts only transmit while loaded and powered. There is no remote activation. */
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
                f.previous=open;notifyOwner(f);
            }
            f.previous=open;attached=true;
        }
        private void jam(long now){
            if(ticks%4!=0 && ticks!=1)return;
            int[] targets={0};
            f.n.grid.local(f.at,range(),128,n->{
                if(targets[0]>=Rules.HAZE_TARGETS.get() || !(n.type().camera() || n.type()==WATCH || n.type()==SENTRY || n.type()==DISPATCH || n.station!=null && n.station.wireless()) || !n.station.live ||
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
        if(f.type!=DISPATCH || f.n.owner()==null || f.n.grid==null)return;
        f.n.grid.registerTransmitter(f);
        var guard=f.group.desk(f);
        int level=0;
        if(guard!=null && guard.live && guard.mode!=3) {
            level=guard.lit?guard.severity:guard.damaged?3:guard.testUntil>t?4:0;
        } else if(guard==null)level=Math.min(2,SignalLine.hits(f));
        if(level>0 && level!=f.lastReading){
            f.callZone=level<=2?origin(guard!=null?guard:f):"";
            f.started=t;f.severity=level;f.until=t+20L*Rules.RADIO_MEMORY.get();
            f.n.sound(CONTACT);
            notifyOwner(f);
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

    /** Ordinary search sees nearby emissions. The longer links sample the
     * terrain only at the two terminals, not all the chunks in between.
     * Solid cover and wool reduce reach. Unloaded endpoints stay silent. */
    static double path(ServerLevel w,Vec3 from,Vec3 to,int reach){
        double distance=from.distanceTo(to);
        if(distance>reach)return Double.MAX_VALUE;
        if(distance<=28)return loss(w,from,to,reach);
        Vec3 slope=to.subtract(from).normalize();
        double result=distance;
        for(int p=0;p<2;p++){
            Vec3 start=p==0?from:to;
            var last=BlockPos.containing(start);
            for(int j=1;j<=12;j++){
                var spot=BlockPos.containing(start.add(slope.scale(p==0?j:-j)));
                if(spot.equals(last))continue;
                // Crossing the edge of a simulated island does not require
                // the server to open the intervening terrain.
                if(!w.hasChunkAt(spot) || !w.shouldTickBlocksAt(ChunkPos.asLong(spot)))break;
                var state=w.getBlockState(spot);
                if(state.is(net.minecraft.tags.BlockTags.WOOL))result+=Math.max(4,reach*.085);
                else if(state.isSolidRender(w,spot))result+=Math.max(2.5,reach*.015);
                last=spot;
            }
        }
        return result;
    }
    static boolean jammed(ServerLevel w,BlockPos at){
        var grid=PowerGrid.existing(w);
        if(grid==null)return false;
        int range=Rules.HAZE_RADIUS.get();
        boolean[] hit={false};
        grid.local(at,range,96,n->{
            if(hit[0] || n.type()!=MOTH || !n.station.enabled || n.station.mode!=0 || !n.station.lit || !n.livePort())return;
            if(loss(w,Vec3.atCenterOf(at),Vec3.atCenterOf(n.getBlockPos()),range)<=range)hit[0]=true;
        });
        return hit[0];
    }
    static int range(int band,boolean antenna,boolean mast){
        if(band==0)return Rules.SCAN_RANGE.get()+(antenna?8:0);
        if(band>1)return antenna?Math.max(Rules.TAG_RANGE.get(),Rules.TAG_LONG.get()):Rules.TAG_RANGE.get();
        int plain=Rules.RADIO_RANGE.get();
        int handheld=antenna?Rules.RADIO_CHOICE.get():plain;
        if(!mast)return Math.max(plain,handheld);
        return Math.max(Math.max(plain,handheld),Rules.RADIO_MAST.get()*(antenna?2:1));
    }
    private static String origin(Station line){
        for(var src:line.group.detectors){
            if(!src.live || !src.lit || src.fault() || !line.linked(src))continue;
            return !src.label.isBlank()?src.label:switch(src.type){
                case TRIP->"дверь";case BEAM->"луч";case WATCH->"движение";case GEOPHONE->"удар";
                default->"датчик";
            };
        }
        return "";
    }
    private static String event(Station f){
        String source=f.callZone.isBlank() || f.callZone.equalsIgnoreCase(f.zone())?"":" · "+f.callZone;
        return switch(f.severity) {
            case 1->"сигнал"+source;case 2->"два сигнала"+source;case 3->"обрыв";case 4->"учения";default->"дежурство";};
    }
    private static String report(Station f,long age){
        if(f.type==MOTH)return "Контакт · "+(f.previous?"открыто":"закрыто")+(f.lit?" · "+age+" с":"");
        return f.zone()+" · "+event(f)+(age>0 && f.severity>0?" · "+age+" с":"");
    }

    /** A manually paid reading. No location, player ID, camera frame, configuration or remote controls.
     * Only the selected transmitter's own neighbours and an unmixed supply may be reported. */
    private record Signal(Station site,double score,int bars){}
    static CompoundTag bulletin(ServerPlayer player,boolean antenna){
        var w=player.serverLevel();
        var result=new CompoundTag();
        result.putInt("dispatch",0);
        if(jammed(w,player.blockPosition())){result.putBoolean("blocked",true);return result;}
        var grid=PowerGrid.existing(w);
        if(grid==null || !grid.current())return result;
        List<Signal> heard=new ArrayList<>(7);
        grid.receive(player.getUUID(),f->{
            if(f.type!=DISPATCH || f.group==null || f.n.circuit==null || f.n.circuit.oversize)return;
            int range=range(1,antenna,f.n.mast());
            double d=distance(player,f,range);
            if(d>range)return;
            long age=Math.max(0,w.getGameTime()-f.started);
            var candidate=new Signal(f,(f.severity==0?0:f.lit?4:2)+1-d/range+1./(1+age),bars(d/range));
            int i=0;
            while(i<heard.size() && candidate.score<=heard.get(i).score)i++;
            if(i<6)heard.add(i,candidate);
            if(heard.size()>6)heard.removeLast();
        });
        result.putInt("dispatch",heard.size());
        for(int i=0;i<heard.size();i++)result.put("desk"+i,summary(heard.get(i),w.getGameTime()));
        return result;
    }
    private static CompoundTag summary(Signal signal,long now){
        var f=signal.site;
        var row=new CompoundTag();
        row.putString("zone",f.zone());
        row.putInt("number",LocalRadio.plate(f.serial));
        row.putInt("bars",signal.bars);
        row.putInt("alarm",f.severity);
        row.putBoolean("active",f.lit);
        if(f.severity>0)row.putLong("since",Math.max(0,(now-f.started)/20));
        var desk=f.group.desk(f);
        row.putString("event",f.severity>0?event(f):
            desk!=null && (!desk.live || desk.jam)?"пульт без связи":
            desk!=null && desk.mode==3?"обслуживание":"нет тревог");
        int sensors=0,ready=0,lenses=0,images=0;
        long shortest=Long.MAX_VALUE;
        for(var peer:f.group.posts){
            if(!f.linked(peer))continue;
            boolean usable=peer.live && !peer.fault();
            if(peer.type.detector()){sensors++;if(usable)ready++;}
            if(peer.type.camera()){lenses++;if(usable)images++;}
            if(!usable || !peer.type.portable() || !peer.n.fittings.backup)continue;
            long seconds=peer.n.fittings.stored()/(20L*Math.max(1,peer.cost()));
            if(seconds>=shortest)continue;
            shortest=seconds;
            row.putString("unit",peer.zone());
            row.putLong("cell",seconds);
        }
        row.putInt("sensors",desk!=null && desk.live?Math.max(desk.expected,sensors):sensors);
        row.putInt("ready",ready);
        row.putInt("lenses",lenses);
        row.putInt("images",images);
        var c=f.n.circuit;
        if(c.readable(f.n)){
            row.putBoolean("supply",true);
            row.putBoolean("low",c.shortfall>0);
            if(c.standbyDraw>0)row.putInt("emergency",c.standbyLeft/(20*c.standbyDraw));
            if(c.capacity>0){
                row.putInt("reserve",(int)(c.stored*100L/c.capacity));
                row.putInt("balance",c.balance);
                if(c.balance<0)row.putLong("seconds",c.stored/(-20L*c.balance));
            }
        }
        return row;
    }
    private static double distance(ServerPlayer p,Station f,int range){
        if(!f.n.livePort() || f.service().reserved(f.at) || f.jam || !f.enabled ||
            f.type==DISPATCH && !f.live || f.type==MOTH && (f.damaged || f.mode!=2) ||
            !YardPractice.owns(p,f.n.owner()) || !p.blockPosition().closerThan(f.at,range+2.0))return Double.MAX_VALUE;
        return jammed(f.level(),f.at)?Double.MAX_VALUE:path(f.level(),p.getEyePosition(),Vec3.atCenterOf(f.at),range);
    }
    // Push only a change actually heard by a charged receiver in the owner's
    // belt. Neither a chunk ticket nor an out-of-range mailbox is created.
    private static void notifyOwner(Station f){
        var p=f.level().getServer().getPlayerList().getPlayer(f.n.owner());
        if(p==null || !f.service().player(p) || p.level()!=f.level() || jammed(f.level(),p.blockPosition()))return;
        for(int i=0;i<9;i++){
            ItemStack rx=p.getInventory().getItem(i);
            if(!(rx.getItem() instanceof Finder) || !Finder.watch(rx))continue;
            int range=range(1,Finder.antenna(rx),f.n.mast());
            double d=distance(p,f,range);
            if(d<=range && Finder.alert(p,rx,report(f,0),bars(d/range)))break;
        }
    }

    private static FieldPing mail(ServerPlayer p,boolean antenna,PowerGrid grid){
        Peak peak=new Peak();
        if(grid!=null)grid.receive(p.getUUID(),f->{
            boolean mast=f.type==DISPATCH && f.n.mast();
            int range=range(1,antenna,mast);
            double distance=distance(p,f,range);
            if(distance>range)return;
            long age=f.started<0?0:Math.max(0,(f.level().getGameTime()-f.started)/20);
            boolean active=f.type==MOTH?f.lit:f.severity>0;
            double signal=1-distance/(range+.4)+(active?2+1d/(age+1):0);
            if(signal<=peak.score)return;
            peak.score=signal;peak.signal=report(f,age);peak.bands=bars(distance/range);
        });
        return new FieldPing("ПОСТ",peak.score>0?peak.signal:"Нет связи",-1,peak.bands);
    }
    static FieldPing listen(ServerPlayer p,int band,boolean antenna){
        var w=p.serverLevel();
        var grid=PowerGrid.existing(w);
        if(jammed(w,p.blockPosition()))return new FieldPing("ПОМЕХА","Шум в приёмнике",-1,0);
        if(band==1)return mail(p,antenna,grid);
        if(band>=2)return Marks.listen(p,band-2,range(band,antenna,false));
        var peak=new Peak();
        int range=range(0,antenna,false);
        if(grid!=null)grid.local(p.blockPosition(),range,192,n->{
            var f=n.station;
            if(n.type()==CABLE || n.type()==CALL || n.type()==LAMP || n.type()==SECRET ||
                n.type().mechanical() && n.type()!=MOTH || n.type()==HATCH || n.type()==METER)return;
            if(!n.livePort() || ShelterService.forLevel(w).reserved(n.getBlockPos()) || f!=null && !f.live ||
                f==null && n.face()!=PowerNode.Face.LIVE && n.face()!=PowerNode.Face.LOW)return;
            Vec3 to=Vec3.atCenterOf(n.getBlockPos());
            var d=to.subtract(p.getEyePosition());
            double axis=p.getLookAngle().dot(d.normalize());
            if(axis<.48 && d.lengthSqr()>6)return;
            double weight=.68+.32*Math.max(0,axis);
            double distance=loss(w,p.getEyePosition(),to,range)/weight;
            if(distance>range)return;
            double signal=1-distance/(range+.4);
            if(signal<=peak.score)return;
            peak.score=signal;peak.signal=kind(n);peak.bands=bars(distance/range);peak.sector=bearing(p,to);
        });
        return new FieldPing("ПОИСК",peak.score>0?peak.signal:"Тихо",peak.sector,peak.bands);
    }
}
