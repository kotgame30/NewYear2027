package frostbases;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.VoxelShape;
import static frostbases.PowerType.*;
import static frostbases.EquipmentSeries.Signal.*;

/** One end of a physical line. Only the appearance of the instrument is public.
 * Attribution, history, rights and wiring never travel in a chunk's update tag. */
final class Station {
    final PowerNode n;
    final Radio.Coil coil;
    final Logic logic;
    final Guard guard;
    final Still still;
    final Sluice sluice;
    final AirUnit air;
    final Combat combat;
    final PhotoTray tray;
    final Ambush trap;
    final Hydraulics water;
    final Escape escape;
    final NoticeBoard board;
    long staticUntil,sealActive,calledAt=-1;
    boolean sealPaused;
    private long sabotageUntil,sabotageReady;
    boolean sabotaged(){return sabotageUntil>0 && service()!=null && sabotageUntil>clock();}
    private boolean sabotageKind(){return type.sabotageable();}
    /** The local, explicitly tagged demonstration may rehearse on one's own
     * equipment. Never on a published LAN world or a dedicated server. */
    boolean practice(ServerPlayer p){
        var server=p.serverLevel().getServer();
        return p.getTags().contains("frostbases_playground") && !server.isDedicatedServer() &&
            !server.isPublished() && server.isSingleplayerOwner(p.getGameProfile()) && owner(p) &&
            n.livePort() && !p.isCreative() && p.containerMenu.getCarried().isEmpty();
    }
    private boolean bypassActor(ServerPlayer p){return n.maySabotage(p) || practice(p);}
    /** The tool touches the physical pilot; the private menu carries only
     * an isolated timing exercise and no device configuration or network data. */
    boolean sabotage(ServerPlayer p,ItemStack held,BlockHitResult hit){
        if(!sabotageKind() || p.isShiftKeyDown() || hit==null ||
            (combat!=null ? !combat.terminal(p,hit) : air==null ? ControlFace.pick(n,p.getEyePosition(),hit)==null : !air.terminal(p,hit)) || !bypassActor(p))return false;
        if(!SabotageMenu.tool(held) || held!=p.getMainHandItem()){
            hint(p,"Нужен модуль «Перемычка» · наведи на выключатель.");return true;
        }
        if(!enabled || !live || sabotaged() || air!=null && air.overridden() || clock()<sabotageReady){
            hint(p,"Контакты заблокированы · повтор позже.");return true;
        }
        if(PhysicalPanel.repeating(n,p,72))return true;
        held.consume(1,p);p.getInventory().setChanged();p.inventoryMenu.broadcastChanges();
        if(!practice(p)){
            RaidSeal.breach(p);
            Combat.tamper(p,at);
        }
        sabotageReady=clock()+900;n.persist();n.sound(LINK);
        SabotageMenu.open(this,p);
        return true;
    }
    boolean sabotagePresent(ServerPlayer p){
        return sabotageKind() && enabled && live && !sabotaged() && (air==null || (!air.overridden() && air.reachable(p))) && (combat==null || combat.behind(p)) && bypassActor(p);
    }
    void completeSabotage(ServerPlayer p){
        if(!sabotagePresent(p))return;
        if(air!=null){air.override(p);return;}
        if(combat!=null)combat.override();
        sabotageUntil=clock()+320;
        SignalLine.report(this,"Ручное отключение прибора");
        stop();n.persist();n.sound(OFF);
        hint(p,"Обход удался · прибор отключён на 16 секунд.");
    }
    void failedSabotage(ServerPlayer p){
        if(!sabotagePresent(p))return;
        SignalLine.report(this,"Ошибка обхода прибора");
        n.sound(LINE_FAULT);hint(p,"Срыв контакта · прибор работает.");
    }
    final PowerType type;
    final BlockPos at;
    BlockPos contactDoor;
    UUID serial=UUID.randomUUID();
    boolean enabled=true, live, lit, damaged, jam, previous, cassette;
    int channel, mode, dial, output, charge, angle, pitch, delay=2;
    String label="";
    UUID guest;
    String guestName="";
    long guestEnd;
    GuestRole guestRole=GuestRole.VIEW;
    final SupplyService supply=new SupplyService(this);
    long until, lastRing, ringingUntil, serviceEnd, alarmUntil, testUntil;
    // Only the chosen duration is persistent. No stale loop after a
    // restart, severed lead, muted post or chunk unload.
    int alarmSpan,strokeCount;
    boolean acknowledged,normalTail;
    long hornDeadline;
    Station alarmClock(){
        if(type==HORN && group!=null && !wireless()){
            var d=group.desk(this);
            if(d!=null && !d.wireless() && wired(d))return d;
        }
        return this;
    }
    int alarmSeconds(){
        int v=alarmClock().alarmSpan;
        return v>0?v:Rules.ALARM_HOLD.get();
    }
    long alarmLeft(){
        var e=alarmClock();
        return Math.max(0,Math.max(e.alarmUntil,alarmUntil)-level().getGameTime());
    }
    void hush(){
        if(type==PATROL){reset();log("Тревога снята");}
        else if(type==HORN && severity!=5 && lit){
            acknowledged=true;
            lastRing=0;
        }else return;
        n.sound(type==PATROL && mode!=2?WATCH_CLEAR:OFF);finish();
    }
    long nextProbe,nextChime,probeUntil;
    String probeText="";
    boolean cam,tipped;
    long lastStatus, started=-1, nextSample;
    Sensors.Sweep sweep;
    Sensors.BeamPath beamPath;
    long crossedAt=Long.MIN_VALUE;
    boolean beamOccupied;
    int drive,direction=1;
    long nextTurn;
    int faultTicks, expected, severity, lastReading;
    String message="",callZone="";
    SignalLine.Group group;
    final LocalRadio radio;
    final LineContinuity continuity;
    int subscribers;
    boolean wireless(){return radio!=null && radio.fitted();}
    final ArrayDeque<Entry> journal=new ArrayDeque<>();
    record Entry(long time,String text) {}
    // One mechanical tell per installed housing. It survives loss of power
    // but never travels in a salvaged kit or through a shared signal line.
    private long markEnd;
    private boolean severed;
    void leaveMark(boolean cut){
        markEnd=service().store.until(3600);
        severed=cut;
        n.persist();
    }
    String mark(){
        if(markEnd==0)return "";
        long left=markEnd-clock();
        if(left<=0 || left>3600)return "";
        return switch(type){
            case SNARE -> severed?"Срез нити":"Петля затянута";
            case SENTRY -> "Снег у сопла";
            case VIEWER -> "Обрывок у лотка";
            default -> "";
        };
    }
    static final String[] ZONES={"Вход","Двор","Мастерская","Тамбур","Гараж","Склад","Подвал","Крыша"};

    Station(PowerNode node) {
        n=node;type=n.type();at=n.getBlockPos();
        radio=type.portable()?new LocalRadio(this):null;
        continuity=type==PATROL?new LineContinuity():null;
        board=type==NOTICES?new NoticeBoard(this):null;
        escape=type==ESCAPE?new Escape(this):null;
        still=type==DIFFUSER?new Still(this):null;
        air=type.air()?new AirUnit(this):null;
        trap=type.trap()?new Ambush(this):null;
        combat=type.turret()?new Combat(this):null;
        tray=type==VIEWER?new PhotoTray(this):null;
        if(type==BLOWER)enabled=false;
        water=type.hydraulic()?new Hydraulics(this):null;
        sluice=type==SLUICE?new Sluice(this):null;
        if(still!=null)enabled=false;
        guard=type.guard()?new Guard(this):null;
        if(guard!=null){enabled=false;guard.clear();}
        logic=type==SEQUENCER?new Logic(this):null;
        coil=type==MOTH?new Radio.Coil(this):null;
        if(coil!=null)enabled=false;
        if(type==BEAM)mode=1; // intrusion by default; all other modes also ignore the installer
        if(type.camera()){angle=4;pitch=2;}
    }
    static VoxelShape shape(PowerType t,Direction face) {
        if(t.turret())return Combat.shape(t,face);
        if(t.hydraulic() || t.camera() || t==HORN)return MachineOutline.of(t,face);
        if(t.air())return Block.box(0,0,0,16,16,16);
        if(t==SNARE)return Block.box(1,0,1,15,2.2,15);
        double edge=t==MOTH?4:t==TRIP?3:t==BEAM?4:1;
        double depth=switch(t) { case LENS,PERISCOPE -> 14; case NOTICES -> 4; case MOTH -> 5; case TRIP -> 5; case BEAM,GEOPHONE -> 7; case BELL,WATCH -> 9; case HORN -> 12; default -> 15; };
        double bottom=t.wall()?edge:0;
        return switch(face) {
            case NORTH -> Block.box(edge,bottom,16-depth,16-edge,16-edge,16);
            case SOUTH -> Block.box(edge,bottom,0,16-edge,16-edge,depth);
            case WEST -> Block.box(16-depth,bottom,edge,16,16-edge,16-edge);
            default -> Block.box(0,bottom,edge,depth,16-edge,16-edge);
        };
    }
    ServerLevel level(){return (ServerLevel)n.getLevel();}
    ShelterService service(){return ShelterService.forLevel(n.getLevel());}
    long clock(){return service().store.now;}
    String zone(){return label.isBlank()?ZONES[channel]:label;}
    boolean owner(ServerPlayer p) {return n.permitted(p);}
    enum Access { NONE, VIEW, OWNER }
    // A snapshot for one synchronous read. Never store it on a desk
    // or a menu. Writing and using an item still require fresh checks.
    Access reading(ServerPlayer p){
        if(board!=null)return board.nearby(p)?Access.VIEW:Access.NONE;
        if(owner(p))return Access.OWNER;
        return guestRole==GuestRole.VIEW && invited(p)?Access.VIEW:Access.NONE;
    }
    boolean canRead(ServerPlayer p){return reading(p)!=Access.NONE;}
    void revoke(){
        supply.cancel();
        if(combat!=null && guestRole==GuestRole.PASS)combat.revoked();
        guest=null;guestName="";guestEnd=0;guestRole=GuestRole.VIEW;
    }
    void revokeOrder(){
        if(guestRole!=GuestRole.VIEW && guestRole!=GuestRole.PASS)revoke();
    }
    boolean invited(ServerPlayer p){
        return type!=LAST_SEAL && guest!=null && guest.equals(p.getUUID()) && service()!=null && service().player(p)
            && guestEnd>clock() && n.livePort() && !service().reserved(at) && n.inReach(p)
            && n.owner()!=null && level().getServer().getPlayerList().getPlayer(n.owner())!=null;
    }
    boolean here(BlockPos pos) {
        return level().hasChunkAt(pos) && level().shouldTickBlocksAt(net.minecraft.world.level.ChunkPos.asLong(pos));
    }
    boolean linked(Station other) {
        if(other==null || group==null || group!=other.group || !n.active || !other.n.active ||
            n.circuit==null || n.circuit.oversize || channel!=other.channel || n.owner()==null || !n.owner().equals(other.n.owner()))return false;
        if(wireless() || other.wireless())return LocalRadio.linked(this,other);
        return wired(other);
    }
    boolean wired(Station other){
        int limit=Rules.LINK.get();
        return n.circuit!=null && n.circuit==other.n.circuit && (limit==0 || at.closerThan(other.at,limit+.01));
    }
    int cost() {
        if(sabotaged())return 0;
        if(!enabled)return still!=null && still.connected()?type.operatingDraw(false):0;
        if(air!=null)return air.demand();
        if(combat!=null)return combat.cost();
        if(trap!=null)return trap.cost();
        if(type==DISPATCH)return type.operatingDraw(lit)+(n.mast()?Rules.MAST_FE.get():0);
        return (wireless()?Rules.LOCAL_FE.get():0)+type.operatingDraw(switch(type){
            case SLUICE -> sluice.pumping();
            case BOOSTER -> water.running();
            case LAST_SEAL -> sealActive>clock();
            case SENTRY -> started>=0;
            default -> lit;
        });
    }
    void power(boolean supplied) {
        boolean next=!sabotaged() && (enabled || still!=null && still.connected()) && supplied && n.owner()!=null;
        if(guard!=null)guard.supplied(supplied);
        if(live && !next) {
            if(type!=VIEWER && enabled && !type.mechanical() && (guard==null || !guard.shortOfPower()) && n.grid!=null && n.grid.outage(at))n.sound(BLACK_OUT);
            stop();
        }
        if(type==RAILGUN && enabled && (!supplied || sabotaged()))combat.discharge();
        live=next;
        jam=live && staticUntil>level().getGameTime();
    }
    void stop() {
        live=lit=jam=previous=damaged=false;
        calledAt=-1;
        severity=faultTicks=0;
        until=alarmUntil=testUntil=0;
        if(type==HORN || type==PATROL){lastRing=ringingUntil=hornDeadline=0;acknowledged=normalTail=false;strokeCount=0;}
        started=-1;lastReading=0;callZone="";contactDoor=null;
        output(0);
        if(logic!=null)logic.clear();
        if(guard!=null)guard.clear();
        if(combat!=null)combat.clear();
        if(trap!=null)trap.stop();
        if(tray!=null)tray.stop();
        if(continuity!=null)continuity.reset();
        if(still!=null)still.idle();
        if(air!=null)air.idle();
        if(sluice!=null)sluice.suspend();
        if(escape!=null)escape.idle();
        nextSample=nextTurn=0;sweep=null;
        crossedAt=Long.MIN_VALUE;beamOccupied=false;
        publish(trap!=null?trap.dial():combat==null?0:combat.dial());
    }
    boolean busy(){return lit;}
    boolean fault(){return jam || damaged || guard!=null && guard.shortOfPower();}
    int gauge(){return live?(lit?10:1):0;}
    void output(int value) {
        if(!type.sourceSignal() || value==output) return;
        output=value;
        if(n.getLevel() instanceof ServerLevel w && !n.isRemoved() && w.hasChunkAt(at))
            w.scheduleTick(at,n.getBlockState().getBlock(),1);
    }
    boolean input() {
        for(Direction d:PowerGrid.SIDES) {
            BlockPos p=at.relative(d);
            if(!here(p) || RaidPolicy.frozen(level(),p)) continue;
            var state=level().getBlockState(p);
            // Do not feed a wired desk's output back into its own horn.
            // A physical lever or an independent redstone circuit still works.
            if(type==HORN && group!=null && state.getBlock() instanceof PowerBlock &&
                level().getBlockEntity(p) instanceof PowerNode node && node.station!=null &&
                node.station.group==group && (node.type()==PATROL || node.type().detector()))continue;
            if(state.getSignal(level(),p,d)>0) return true;
        }
        return false;
    }
    void finish() {
        if(markEnd!=0 && markEnd<=clock()){markEnd=0;severed=false;n.persist();}
        if(combat!=null){publish(combat.dial());return;}
        if(trap!=null){publish(trap.dial());return;}
        boolean indicated=type==TRIP && mode==3 ? output!=0 : lit;
        int next=(enabled && !sabotaged()?1:0) | (live?2:0) | (indicated?4:0) | (fault()?8:0) | channel<<4 | (mode&15)<<7 |
            (severity&7)<<11 | (angle&31)<<14 |
            (still==null?(pitch&15)<<19:still.gauge()) | Math.min(sluice==null?63:128,charge)<<23;
        if(air!=null)next=air.dial(next);
        if(type==HORN){
            next&=~(PowerNode.HORN_BEAT|PowerNode.HORN_DECAY);
            if(!lit && normalTail)next|=PowerNode.HORN_DECAY;
            if(acknowledged)next|=1<<22;
            if(lit && !acknowledged && mode!=1 &&
               (severity==4 || severity==5 || level().getGameTime()<ringingUntil))next|=PowerNode.HORN_BEAT;
        }
        if(type==LAST_SEAL){
            if(cassette)next|=1<<22;
            if(sealPaused && lit && severity==2)next|=PowerNode.SEAL_PAUSED;
        }
        if(type==BELL && cam)next|=1<<22 | (tipped?1<<23:0);
        if(type==TRIP && contactDoor!=null && contactDoor.getY()<at.getY())next|=1<<22;
        if(tray!=null)next|=tray.dial();
        if(sluice!=null && sluice.flowing())next|=PowerNode.FLOWING;
        if(type.portable()){
            if(wireless()){next|=1<<26;if(radio.ready())next|=1<<27;}
            if(!n.fittings.pack.isEmpty()){
                next|=1<<28;
                if(n.fittings.backup)next|=1<<29;
                if(n.fittings.stored()<Rules.PACK.get()/10)next|=1<<30;
            }
        }
        publish(next);
    }
    private void publish(int next){
        if(next==dial)return;
        dial=next;
        if(n.isRemoved() || !(n.getLevel() instanceof ServerLevel w) ||
            w.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4)==null)return;
        var state=n.getBlockState();
        level().sendBlockUpdated(at,state,state,Block.UPDATE_CLIENTS);
    }
    void log(String text) {
        if(type==PATROL && (!live || jam))return;
        long now=clock();
        if(!journal.isEmpty() && journal.peekFirst().text.equals(text) && now-journal.peekFirst().time<80) return;
        journal.addFirst(new Entry(now,text));
        while(journal.size()>10)journal.removeLast();
        n.persist();
    }
    void trim(){
        long min=clock()-1200L*Rules.LOG.get();
        while(!journal.isEmpty() && journal.peekLast().time<min)journal.removeLast();
    }
    void changeChannel(int c) {
        if(c==channel)return;
        supply.withdrawn();
        if(combat!=null || trap!=null)enabled=false;
        if(still!=null)still.closePort();
        revoke();
        if(type==VIEWER && live)n.sound(TUNER);
        channel=c; expected=0; group=null; calledAt=-1;
        stop();
        if(n.grid!=null)n.grid.dirty();
        n.persist();
    }
    boolean switchBy(ServerPlayer p){
        if(air!=null)return air.switchBy(p);
        if(sabotaged()){
            sabotageUntil=0;n.persist();n.sound(ON);hint(p,"Работа восстановлена.");
            return true;
        }
        if(combat!=null && !enabled && !combat.arm(p))return false;
        if(trap!=null && !enabled && !trap.arm(p))return false;
        if(!enabled && guard!=null && !guard.arm(p))return false;
        if(!enabled && still!=null && !still.readyToArm(p))return false;
        if(!enabled && still!=null)still.firstArm();
        toggle();
        return true;
    }
    void toggle() {
        supply.withdrawn();
        revokeOrder();
        enabled=!enabled;
        if(!enabled){if(still!=null)still.closePort();stop();}
        n.persist();
        if(type!=VIEWER)n.sound(!enabled?OFF:guard!=null || still!=null?TRIP_READY:ON);
        else if(enabled)n.sound(CONTACT);
    }
    String[] choices() {return choices(type);}
    static String[] choices(PowerType type) {
        if(type.turret())return Combat.choices(type);
        if(type.trap())return Ambush.choices(type);
        return switch(type) {
            case ESCAPE -> new String[]{"Ручной","Тревога","Два сигнала","Промывка"};
            case DIFFUSER,SLUICE -> new String[]{"Ручной","Редстоун","Тревога","Два сигнала"};
            case BLOWER -> new String[]{"Вытяжка","Подача","Тревога","Редстоун"};
            case DAMPER -> new String[]{"Открыта","Закрыта"};
            case GRILLE -> new String[]{"Заперта","Открыта"};
            case SNARE,SENTRY -> new String[]{"Чудовища","Два сигнала","Нарушители","Манекен"};
            case SEQUENCER -> Logic.MODES;
            case MOTH -> new String[]{"Помеха","Приманка","Контакт"};
            case DISPATCH -> new String[]{"В эфире"};
            case VIEWER -> new String[]{"Монитор"};
            case LENS -> new String[]{"Широкий угол"};
            case PERISCOPE -> new String[]{"Обычный","Сумерки","Увеличение"};
            case TRIP -> new String[]{"Открытие","Закрытие","Оба края","Пока открыто"};
            case BEAM -> new String[]{"Кроме своих","Нарушители","Выдержка","Транспорт"};
            case WATCH -> new String[]{"Чужой шаг","Чужие живые","Присутствие"};
            case GEOPHONE -> new String[]{"Слом блока","Строительство","Шаги и удар"};
            case PATROL -> new String[]{"Дежурный","Дома · два","Тихий","Сервис 60 с"};
            case HORN -> new String[]{"Сирена","Только свет","Два сигнала"};
            case BELL -> new String[]{"Три удара","Тихий удар"};
            default -> new String[]{"Основной"};
        };
    }
    private boolean sideSignal(Direction side){
        var atPin=at.relative(side);
        if(!here(atPin) || RaidPolicy.held(level(),atPin) || service().reserved(atPin))return false;
        // A direct dust, lever or repeater contact, not quasi-connectivity.
        return level().getBlockState(atPin).getSignal(level(),atPin,side)>0;
    }
    void drive(){
        if(type!=PERISCOPE)return;
        drive=(drive+1)%3;nextTurn=0;
        n.sound(CONTACT);n.persist();
    }
    // A real motor with physical stops. It can watch a predetermined sector or
    // follow a pair of dry contacts. It never searches for players or their homes.
    void advance(long t){
        if(drive==0 || jam || t<nextTurn)return;
        if(drive==1){
            if(angle==0)direction=1;
            if(angle==8)direction=-1;
            angle+=direction;
            nextTurn=t+Rules.CAMERA_STEP.get()*(angle==0 || angle==8?2:1);
        } else {
            var side=n.front().getClockWise();
            boolean right=sideSignal(side),left=sideSignal(side.getOpposite());
            int aim=left==right?4:right?8:0;
            angle+=Integer.compare(aim,angle);
            nextTurn=t+4;
        }
    }
    void turn(int by) {
        if(type!=PERISCOPE)return;
        drive=0;angle=Math.floorMod(angle+by,9);
        n.persist();n.sound(ROTOR);
    }
    void tilt(){pitch=(pitch+1)%5;n.persist();n.sound(CONTACT);}
    void mode(int value) {
        if(air!=null){air.configure(value);return;}
        if(still!=null)still.configured=true;
        supply.withdrawn();
        revokeOrder();
        mode=Math.floorMod(value,choices().length);
        previous=false;
        started=-1;
        if(logic!=null)logic.clear();
        if(type==TRIP || type==BEAM || type==WATCH)reset();
        if(type==HORN){acknowledged=normalTail=false;lastRing=0;strokeCount=0;}
        if(escape!=null)escape.idle();
        if(still!=null)still.closePort();
        if(sluice!=null)sluice.suspend();
        if(trap!=null || guard!=null || still!=null || combat!=null){enabled=false;stop();}
        if(type==PATROL){
            if(mode==3) serviceEnd=service().store.until(1200);
            reset();
        }
        n.persist();n.sound(CONTACT);
    }
    void reset() {
        if(continuity!=null)continuity.reset();
        lit=false;severity=0;alarmUntil=0;until=0;
        if(type==PATROL)testUntil=0;
        if(type==BEAM || type==WATCH){sweep=null;beamOccupied=false;crossedAt=Long.MIN_VALUE;}
        output(0);
    }
    String status() {
        if(air!=null)return air.status();
        if(n.unsupported())return "Нет опоры · установи крепление";
        if(sabotaged())return "Ручное отключение · "+((sabotageUntil-clock()+19)/20)+" с";
        if(combat!=null)return combat.status();
        if(trap!=null)return trap.status();
        if(coil!=null)return coil.status();
        if(sluice!=null)return sluice.status();
        if(water!=null)return water.status();
        if(type==TRIP && probeUntil>clock())return probeText;
        if(type==BELL && cam && live)return tipped?"Кольцо опустилось. Потяни его, чтобы взвести пружину.":"Кулачок на оси · ложные шаги";
        if(!enabled && still!=null && still.connected())return live?"Заправка · без взвода":"Нужен ток для подачи";
        if(!enabled)return "Выключено";
        if(guard!=null && guard.shortOfPower())return guard.shortage();
        if(!live)return "Нет тока · проверь контакты";
        if(jam)return "Помеха";
        if(wireless() && !radio.ready())return "Нет связи · проверь радиомодуль";
        if(type==DISPATCH && subscribers>0 && severity==0)return "В эфире · узлов "+subscribers;
        if(damaged)return message.isEmpty()?"Обрыв линии":message;
        if(escape!=null)return escape.status();
        if(still!=null)return still.status();
        if(guard!=null)return guard.status();
        if(logic!=null)return logic.status();
        if(type==TRIP && mode==3)return output==0?"Закрыто · выход 0":"Открыто · выход 15";
        if(type==TRIP && !lit && contactDoor!=null)return contactDoor.getY()<at.getY()?"Над дверью":"Напротив створки";
        if(type.camera() && live)return (int)Optics.yaw(this)+"°  /  "+(int)Optics.tilt(this)+"°";
        if(type==PATROL && mode==3)return "Сервис · "+Math.max(0,(serviceEnd-clock()+19)/20)+" с";
        if(severity==5)return "Покинь убежище!";
        if(severity==4)return "Учебный сигнал";
        if(lit && (type==HORN || type==PATROL)){
            long left=(alarmLeft()+19)/20;
            return (acknowledged || type==HORN && mode==1 || type==PATROL && mode==2?"Тихо":"Тревога")+
                (left>0?" · "+left+" с":"");
        }
        if(severity==3)return "Неисправность";
        if(severity==2)return "Подтверждено";
        return lit?"Сигнал":"Дежурство";
    }
    void strike(long t){
        if(type!=BELL || !live || t<lastRing)return;
        if(cam){
            // A slipped ring holds the mechanical cam out of mesh after a hand pull.
            if(tipped)return;
            until=t+39;lastRing=t+140;n.knock();return;
        }
        until=t+(mode==0?22:6);
        lastRing=t+(mode==0?42:22);
        n.ringBell(mode!=0);
    }
    void hint(ServerPlayer p,String text){ShelterService.hint(p,text);}
    boolean cuttable(ServerPlayer p,ItemStack shears){
        var s=service();
        return Part.CUTTERS.is(shears) && s!=null && s.player(p) && !s.protectedPlayer(p) && !s.reserved(at) &&
            p.containerMenu.getCarried().isEmpty() && n.inReach(p) && n.livePort();
    }
    void cut(ServerPlayer p,ItemStack shears){
        PowerGrid.cut(level(),at,p);
        shears.hurtAndBreak(1,p,shears==p.getMainHandItem()?net.minecraft.world.entity.EquipmentSlot.MAINHAND:net.minecraft.world.entity.EquipmentSlot.OFFHAND);
        n.sound(SPLIT);n.persist();
    }
    void use(ServerPlayer p,ItemStack held,BlockHitResult hit) {
        if(supply.tryUse(p,held,hit))return;
        if(markEnd!=0 && PhysicalPanel.selector(held) && !p.isShiftKeyDown() &&
            held==p.getMainHandItem() && p.containerMenu==p.inventoryMenu &&
            p.inventoryMenu.getCarried().isEmpty() && owner(p) && !mark().isEmpty()){
            hint(p,mark()+" · след убран при осмотре");
            markEnd=0;severed=false;n.persist();n.sound(CONTACT);return;
        }
        if(type==BELL && BellCam.use(this,p,held,hit))return;
        if(combat!=null){combat.use(p,held,hit);return;}
        if(trap!=null){trap.use(p,held,hit);return;}
        if(tray!=null && tray.take(p,held,hit))return;
        if(air!=null){
            if((!owner(p) || SabotageMenu.tool(held) && practice(p)) && SabotageMenu.tool(held) && sabotage(p,held,hit))return;
            air.use(p,held,hit);return;
        }
        if(sluice!=null && Part.CUTTERS.is(held)){sluice.relief(p,held,hit);return;}
        if(still!=null && Part.CUTTERS.is(held) && still.interrupt(p,held))return;
        if((coil!=null || type==SNARE) && Part.CUTTERS.is(held)){
            if(!cuttable(p,held))return;
            if(!enabled){hint(p,"Модуль уже снят с дежурства");return;}
            if(coil!=null){coil.expire();n.sound(OFF);}
            else {
                if(charge>0 && n.maySabotage(p))leaveMark(true);
                charge=Math.max(0,charge-1);toggle();
            }
            cut(p,held);
            hint(p,type==SNARE?"Петля разрезана":"Обмотка разомкнута");return;
        }
        if(!p.containerMenu.getCarried().isEmpty()){hint(p,"Пульт закрыт");return;}
        if((!owner(p) || SabotageMenu.tool(held) && practice(p)) && sabotage(p,held,hit))return;
        if(!canRead(p)){hint(p,"Пульт закрыт");return;}
        if(PhysicalPanel.repeating(n,p,61))return;
        if(board!=null){StationMenu.open(this,p);return;}
        if(type==LAST_SEAL){LastSeal.use(this,p,held);return;}
        if(coil!=null){
            if(!owner(p))return;
            if(held.isEmpty() && !p.isShiftKeyDown())coil.modeOrStop(p);
            else {hint(p,status()+" · пустая рука меняет режим");
                if(PhysicalPanel.selector(held))Sensors.ring(this,p,coil.range());}
            return;
        }
        if(!owner(p) || p.isShiftKeyDown()){StationMenu.open(this,p);return;}
        if(type==BELL && held.isEmpty() && hit!=null && hit.getDirection()==n.front() &&
            ControlFace.project(at,n.front(),p.getEyePosition(),hit.getLocation(),9.1-(n.lined()?type.insetShift():0)).disc(8,9.83,5.08)){
            if(!live)hint(p,status());
            else strike(level().getGameTime());
            return;
        }
        if(escape!=null){
            if(ControlFace.canFlush(mode,held)){
                if(enabled && hit!=null && ControlFace.pick(n,p.getEyePosition(),hit)!=null)escape.pull(p);
                else StationMenu.open(this,p);
                return;
            }
            if(PhysicalPanel.selector(held)){hint(p,escape.display()+" · "+choices()[mode]);return;}
        }
        if(water!=null && water.bucket(p,held))return;
        if(water!=null && held.is(Items.SNOW_BLOCK)){hint(p,"Растопи снег в подогретом смесителе");return;}
        if(type.extension()){StationMenu.open(this,p);return;}
        if(still!=null && still.pour(p,held))return;
        if(guard!=null && guard.refill(p,held))return;
        if(guard!=null && charge==0 && !enabled && held.isEmpty()){SupplyMenu.open(this,p);return;}
        if(held.is(Items.NAME_TAG) && held.has(DataComponents.CUSTOM_NAME)){
            rename(clean(held.getHoverName().getString(),18));hint(p,"Зона · "+zone());return;
        }
        if(PhysicalPanel.selector(held)){
            if(sluice!=null){sluice.review(p,false);return;}
            if(still!=null){
                still.survey(p);hint(p,still.stock()+" · "+still.guidance().split("\\.")[0]);return;
            }
            if(guard!=null){
                guard.survey(p);hint(p,status()+" · "+guard.stock()+" · "+choices()[mode]);return;
            }
            if(type.detector())Sensors.survey(this,p);
            hint(p,line()+"  ·  "+status()+"  ·  "+cost()+" FE/т");return;
        }
        if(sluice!=null){
            var wheel=held.isEmpty() && hit!=null?ControlFace.pick(n,p.getEyePosition(),hit):null;
            if(wheel==null || sluice.draining() || wheel.button()==ControlFace.RETURN && !sluice.canReturn())
                StationMenu.open(this,p);
            else sluice.wheel(p,hit);
            return;
        }
        if(!held.isEmpty()){StationMenu.open(this,p);return;}
        if(still!=null){
            var knob=hit==null?null:ControlFace.pick(n,p.getEyePosition(),hit);
            if(knob==null){StationMenu.open(this,p);return;}
            if(knob.button()==ControlFace.FILL){still.tap(p);return;}
            if(still.press(p))return;
        }
        // The small illuminated key is the instant action. Opening the
        // housing on the way past must not silence an alarm, unpair a
        // sensor, trip an interlock or reset a live redstone latch.
        if(type==SNARE || ControlFace.pilot(type) && (hit==null || ControlFace.pick(n,p.getEyePosition(),hit)==null)){
            StationMenu.open(this,p);return;
        }
        if(logic!=null && (lit || started>=0) && (mode==Logic.LATCHED || mode==Logic.TIMER || mode==Logic.HOLD || logic.passage())){
            logic.reset();hint(p,"Память сброшена");return;
        }
        if(type==VIEWER){StationMenu.open(this,p);return;}
        if(type==PERISCOPE && live){turn(1);hint(p,"Поворот · "+(int)Optics.yaw(this)+"°");return;}
        if(type==HORN && lit){
            if(severity!=5 && !acknowledged && mode!=1)hush();
            else StationMenu.open(this,p);
            return;
        }
        if(type==PATROL) {
            if(lit && enabled){hush();return;}
            StationMenu.open(this,p);return;
        }
        if(!switchBy(p))return;
        if(still!=null && enabled){hint(p,charge<=0?"Заправь колбу":mode==0?"На взводе · правое колесо начнёт выпуск":"Клапан готов · "+choices()[mode]+" · на хозяина не сработает");return;}
        if(guard!=null){hint(p,(enabled?"На взводе · "+choices()[mode]:"Снято")+" · "+guard.stock());return;}
        hint(p,line()+"  ·  "+(enabled?"Включено":"Выключено"));
    }
    void rename(String next){
        if(label.equals(next))return;
        calledAt=-1;label=next;n.persist();n.sound(CONTACT);
    }
    String line(){return (channel+1)+" · "+zone();}
    static String clean(String value,int limit) {
        String s=value.replaceAll("[^\\p{L}\\p{N} _.,!+?()/#=—–-]","").strip();
        int end=Math.min(limit,s.length());
        if(end>0 && Character.isHighSurrogate(s.charAt(end-1)))end--;
        return s.substring(0,end);
    }
    // Only the spent-for material moves with a salvaged kit. Never copy a post:
    // no owner, settings, bindings, security journal, target or remote permission.
    void pack(ItemStack kit){
        if(type==BELL && cam){BellCam.pack(this,kit);return;}
        if(combat!=null){combat.pack(kit);return;}
        if(trap!=null){trap.pack(kit);return;}
        if(air!=null){air.pack(kit);return;}
        if(this.water!=null){
            int water=this.water.stored();
            if(water>0)net.minecraft.world.item.component.CustomData.update(DataComponents.CUSTOM_DATA,kit,t->t.putInt("tank",water));
            return;
        }
        if(guard==null && still==null)return;
        var bag=new CompoundTag();
        if(guard!=null){
            guard.save(bag);
            bag.remove("bound");
        }else{
            still.save(bag,n.getLevel().registryAccess());
            bag.remove("pipe");
        }
        if(charge==0 && !bag.contains("measure"))return;
        bag.putInt("stock",charge);
        net.minecraft.world.item.component.CustomData.update(DataComponents.CUSTOM_DATA,kit,t->t.put("supply",bag));
    }
    void unpack(ItemStack kit){
        if(type==BELL){BellCam.unpack(this,kit);return;}
        if(combat!=null){combat.unpack(kit);return;}
        if(trap!=null){trap.unpack(kit);return;}
        if(air!=null){air.unpack(kit);return;}
        if(water!=null){
            var fill=kit.get(DataComponents.CUSTOM_DATA);
            if(fill!=null)water.restore(fill.copyTag().getInt("tank"));
            return;
        }
        if(guard==null && still==null)return;
        var data=kit.get(DataComponents.CUSTOM_DATA);
        if(data==null)return;
        var bag=data.copyTag().getCompound("supply");
        bag.remove("pipe");bag.remove("bound");
        charge=Math.clamp(bag.getInt("stock"),0,64);
        enabled=false;
        if(guard!=null)guard.load(bag);
        else still.load(bag,n.getLevel().registryAccess());
        n.persist();
    }
    void save(CompoundTag root) {
        var t=new CompoundTag();root.put("post",t);
        t.putUUID("serial",serial);t.putBoolean("on",enabled);
        if(sabotageUntil>0)t.putLong("manualStop",sabotageUntil);
        if(sabotageReady>0)t.putLong("manualReady",sabotageReady);
        t.putInt("line",channel);t.putInt("mode",mode);t.putInt("t",delay);
        if(alarmSpan>0 && (type==HORN || type==PATROL))t.putInt("alarmSeconds",alarmSpan);
        if(type==PERISCOPE)t.putInt("drive",drive);
        t.putInt("angle",angle);t.putInt("pitch",pitch);t.putInt("stock",charge);
        if(type==LAST_SEAL && cassette)t.putBoolean("cassette",true);
        if(type==BELL && cam){t.putBoolean("striker",true);t.putBoolean("looseRing",tipped);}
        if(board!=null)board.save(t);
        if(escape!=null)escape.save(t);
        if(water!=null)water.save(t);
        if(sluice!=null)sluice.save(t);
        if(guard!=null)guard.save(t);
        if(trap!=null)trap.save(t);
        if(markEnd!=0){
            t.putLong("markEnd",markEnd);
            if(severed)t.putBoolean("cutThread",true);
        }
        if(combat!=null)combat.save(t);
        if(tray!=null)tray.save(t);
        if(air!=null)air.save(t);
        if(coil!=null)t.putInt("prepaid",coil.ticks);
        t.putInt("wires",expected);t.putLong("back",serviceEnd);
        if(!label.isEmpty())t.putString("zone",label);
        if(guest!=null && guestRole!=GuestRole.REPAIR){
            t.putUUID("permit",guest);t.putString("permitName",guestName);t.putLong("until",guestEnd);
            if(guestRole!=GuestRole.VIEW)t.putString("delivery",guestRole.name());
        }
        var list=new ListTag();
        for(Entry e:journal){var tag=new CompoundTag();tag.putLong("time",e.time);tag.putString("line",e.text);list.add(tag);}
        t.put("log",list);
    }
    void load(CompoundTag root) {
        if(!root.contains("post"))return;
        var t=root.getCompound("post");
        if(t.hasUUID("serial"))serial=t.getUUID("serial");
        enabled=t.getBoolean("on");channel=t.getInt("line")&7;
        sabotageUntil=t.getLong("manualStop");sabotageReady=t.getLong("manualReady");
        mode=Math.floorMod(t.getInt("mode"),choices().length);
        alarmSpan=t.contains("alarmSeconds")?Math.clamp(t.getInt("alarmSeconds"),3,90):0;
        if(type==PERISCOPE)drive=Math.clamp(t.getInt("drive"),0,2);
        delay=Math.clamp(t.getInt("t"),1,15);angle=Math.clamp(t.contains("angle")?t.getInt("angle"):type.camera()?4:0,0,8);pitch=Math.clamp(t.contains("pitch")?t.getInt("pitch"):type.camera()?2:0,0,4);
        charge=Math.clamp(t.getInt("stock"),0,64);expected=Math.clamp(t.getInt("wires"),0,512);
        cassette=type==LAST_SEAL && t.getBoolean("cassette");
        cam=type==BELL && t.getBoolean("striker");tipped=cam && t.getBoolean("looseRing");
        if(board!=null)board.load(t);
        if(escape!=null)escape.load(t);
        if(water!=null)water.load(t);
        if(sluice!=null)sluice.load(t);
        if(guard!=null)guard.load(t);
        if(trap!=null)trap.load(t);
        markEnd=guard!=null || tray!=null?t.getLong("markEnd"):0;
        severed=type==SNARE && t.getBoolean("cutThread");
        if(air!=null)air.load(t);
        if(coil!=null){
            coil.ticks=Math.clamp(t.getInt("prepaid"),0,coil.duration()*20);
            charge=(coil.ticks+19)/20;enabled=enabled && charge>0;
        }
        serviceEnd=t.getLong("back");label=clean(t.getString("zone"),18);
        revoke();
        if(t.hasUUID("permit")){
            // Missing role denotes an older read permit. An invalid delivery must
            // never turn into a read permit or friend exemption after a reload.
            var role=t.contains("delivery")?GuestRole.read(t.getString("delivery")):GuestRole.VIEW;
            if(role!=null && role!=GuestRole.REPAIR){
                guest=t.getUUID("permit");guestName=clean(t.getString("permitName"),16);
                guestEnd=t.getLong("until");guestRole=role;
            }
        }
        var list=t.getList("log",Tag.TAG_COMPOUND);journal.clear();
        for(int i=0;i<Math.min(10,list.size());i++) {
            var r=list.getCompound(i);journal.addLast(new Entry(r.getLong("time"),clean(r.getString("line"),48)));
        }
        if(combat!=null)combat.load(t);
        if(tray!=null)tray.load(t);
    }
}
