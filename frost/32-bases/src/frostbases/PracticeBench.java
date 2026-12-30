package frostbases;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.fml.ModList;

/**
 * Narrow bridge for the separately shipped private field. No network or command
 * endpoint, no forged ownership, no inventory grant, never available over LAN.
 * All block layouts, kits, UI, movement and targets live in the optional module.
 */
public final class PracticeBench {
    private PracticeBench(){}
    private static final BlockPos HUB=new BlockPos(144,61,0);
    private static final BlockPos SAFE=new BlockPos(149,61,0);
    private static final boolean STREET=Boolean.getBoolean("frostbases.street16")
        && Boolean.getBoolean("frostbases.yard") && Boolean.getBoolean("frostbases.field15");
    private static boolean eligible(ServerPlayer p){
        if(!Boolean.getBoolean("frostbases.field15") || !ModList.get().isLoaded("frostbases_field")
            || p==null || !p.serverLevel().getServer().isSameThread() || !YardPractice.privateYard(p)
            || p.serverLevel().getServer().getPlayerCount()!=1 || !p.getTags().contains("field15")
            || !p.getTags().contains("field14") || p.containerMenu!=p.inventoryMenu
            || !p.containerMenu.getCarried().isEmpty())return false;
        var s=ShelterService.forLevel(p.level());
        return s!=null && s.player(p) && s.store!=null && !s.store.locked();
    }
    private static Base base(ServerPlayer p){
        if(!eligible(p))return null;
        var s=ShelterService.forLevel(p.level());
        var b=s.store.at(HUB);
        if(b==null || !b.origin().equals(HUB) || b.detached() || !b.owner().equals(p.getUUID()) ||
            b.radius()!=24 || !s.online(b) || b.vault()==null || !b.vault().pos().equals(SAFE))return null;
        return b;
    }
    public static UUID shelter(ServerPlayer p){
        var b=base(p);
        return b==null?null:b.id();
    }
    /**
     * Private firing ranges along the street. Only a defence's eligibility
     * lookup can see these cells. They never enter BaseStore, the build ledger,
     * access rights, anchors, offline protection, or a save. Always prefer a
     * real claim, including a detached one. No arbitrary coordinates or UUIDs
     * can be requested by a client.
     */
    private static final int COURSE_COUNT=20,APPROACH=3;
    public static final int STREET_MAX=49*APPROACH+24;
    public static final int STREET_MIN=-49*(COURSE_COUNT-1)-24;
    private static final class Courses {
        final Base source;
        final Base[] cells=new Base[COURSE_COUNT+APPROACH];
        Courses(Base b){
            source=b;cells[0]=b;
            for(int i=1;i<cells.length;i++)
                cells[i]=new Base(b.id(),b.owner(),b.core(),HUB.offset(0,0,49*(i<COURSE_COUNT?-i:i-COURSE_COUNT+1)),24,b.height(),
                    b.disabled(),null,java.util.List.of(),b.revision(),false,b.switchedOff(),false);
        }
    }
    private static Courses rooms;
    private static boolean street(ServerPlayer p){
        return STREET && p!=null && p.getTags().contains("street16") && p.getTags().contains("field15")
            && p.getTags().contains("field14") && YardPractice.privateYard(p)
            && p.serverLevel().getServer().getPlayerCount()==1 && ModList.get().isLoaded("frostbases_field");
    }
    static Base range(Station source,BlockPos pos){
        var service=source.service();
        var actual=service.store.at(pos);
        if(actual!=null || !STREET || Math.abs(pos.getZ())<=24 || pos.getZ()<STREET_MIN ||
            pos.getZ()>STREET_MAX || source.n.owner()==null || Math.abs(source.at.getZ())<=24)return actual;
        var b=service.store.at(HUB);
        if(b==null || b.detached() || !b.origin().equals(HUB) || b.radius()!=24 ||
            !b.owner().equals(source.n.owner()) || !service.online(b) ||
            !street(service.world().getServer().getPlayerList().getPlayer(b.owner())))return null;
        int n=pos.getZ()<0?(24-pos.getZ())/49:COURSE_COUNT-1+(24+pos.getZ())/49;
        if(rooms==null || rooms.source!=b)rooms=new Courses(b);
        var cell=rooms.cells[n];
        return cell.contains(source.at) && cell.contains(pos) && service.store.at(source.at)==null?cell:null;
    }
    public static boolean enterCourse(ServerPlayer p,boolean guest,boolean reset){
        if(!street(p) || base(p)==null)return false;
        var s=ShelterService.forLevel(p.level());
        if(reset || !guest)trials.remove(p);
        if(reset || guest!=YardPractice.raiding(p))s.vaults.interrupt(p.getUUID(),false);
        s.yard.course(p,guest);
        if(reset){
            p.getPersistentData().remove("frostbases_snow_grace");
            CombatSafety.freshRun(p);
            Finder.repeat(p);
        }
        return guest==YardPractice.raiding(p);
    }
    private static PowerNode demoPart(ServerPlayer p,BlockPos at){
        if(!street(p) || base(p)==null || !p.level().hasChunkAt(at) || p.distanceToSqr(at.getCenter())>32*32 ||
            at.getX()<121 || at.getX()>167 || at.getZ()<STREET_MIN || at.getZ()>STREET_MAX ||
            !(p.level().getBlockEntity(at) instanceof PowerNode n) || !p.getUUID().equals(n.owner()))return null;
        return n;
    }
    // The counter only accepts its own test shovel, in the designated
    // single-player lesson. Never identify someone else's tagged item.
    private static boolean sampleAtCounter(ServerPlayer p,net.minecraft.world.item.ItemStack sample){
        return street(p) && base(p)!=null && p.getX()>=138 && p.getX()<=168 &&
            Math.abs(p.getZ()+746.5)<=10.5 && sample.is(net.minecraft.world.item.Items.IRON_SHOVEL) && sample.getCount()==1;
    }
    public static boolean liveSchoolSample(ServerPlayer p,net.minecraft.world.item.ItemStack sample){
        return sampleAtCounter(p,sample) && Marks.schoolSignal(p,sample);
    }
    public static boolean fitSchoolSample(ServerPlayer p,net.minecraft.world.item.ItemStack sample,
                                           net.minecraft.world.item.ItemStack clip){
        return sampleAtCounter(p,sample) && sample.getComponentsPatch().isEmpty() && Marks.newKit(clip) &&
            Marks.schoolClip(p,sample,clip);
    }
    // A rebuild deliberately suppresses block drops. Take the actual
    // contents once, before the block is replaced. No inventory traversal
    // or authority over any vault, world container or player-held item.
    public static void unloadBench(ServerPlayer p,PowerNode n,
            java.util.function.BiConsumer<Integer,net.minecraft.world.item.ItemStack> take){
        if(!street(p) || n==null || n.isRemoved() || n.getLevel()!=p.serverLevel() ||
                base(p)==null || !p.getUUID().equals(n.owner()))return;
        var pos=n.getBlockPos();
        if(pos.getX()<121 || pos.getX()>167 || pos.getZ()<STREET_MIN || pos.getZ()>STREET_MAX ||
                !p.serverLevel().hasChunkAt(pos) || p.serverLevel().getBlockEntity(pos)!=n)return;
        if(n.type()==PowerType.VIEWER){
            var sheet=n.station.tray.withdraw();
            if(!sheet.isEmpty())take.accept(-1,sheet);
        }else if(n.type()==PowerType.CHARGER || n.type()==PowerType.FABRICATOR){
            var bins=n.plant.slots;
            for(int i=0;i<bins.getContainerSize();i++){
                var stack=bins.removeItemNoUpdate(i);
                if(!stack.isEmpty())take.accept(i,stack);
            }
            n.persist();
        }
    }

    public static boolean alarmDemo(ServerPlayer p,BlockPos at){
        var n=demoPart(p,at);
        if(n==null || n.type()!=PowerType.HORN || !n.livePort() || n.station.group==null)return false;
        var desk=n.station.group.desk(n.station);
        if(desk==null || !desk.live || desk.jam || !n.station.live || n.station.jam || desk.mode==3)return false;
        if(desk.lit){desk.hush();return true;}
        desk.alarmUntil=n.getLevel().getGameTime()+20L*desk.alarmSeconds();
        desk.severity=1;desk.log("Вызов со стенда");
        return true;
    }
    // One observer for the single visitor in a private lesson. Nothing
    // stored on an item, exposed to the LAN, or inferred from a sound.
    // The field only sees a result and a count, never positions or identity.
    public enum Result { NONE, MISSED, BRACED, PUSHED, FALLEN, PAINTED, CLOSED, LIFTED, HURT, SLOWED }
    public static final class Trial {
        private final PowerType type;
        private final BlockPos station;
        private Result result=Result.NONE;
        private DyeTrail.Wet ink;
        private Trial(PowerNode n){type=n.type();station=n.getBlockPos().immutable();}
        public Result result(){return result;}
        public int prints(){return ink==null?0:ink.laid;}
        public boolean washed(){return ink!=null && ink.cleaned;}
    }
    private static final java.util.Map<ServerPlayer,Trial> trials=new java.util.WeakHashMap<>();
    public static Trial observeTrap(ServerPlayer p,BlockPos at){
        var n=demoPart(p,at);
        if(n==null || !YardPractice.raiding(p) || !(n.type().trap() || n.type().guard()))return null;
        var test=new Trial(n);
        trials.put(p,test);
        return test;
    }
    static void scored(Station f,ServerPlayer p,Result result){
        if(!STREET || p==null)return;
        var t=trials.get(p);
        if(t==null || t.type!=f.type || !street(p) || !YardPractice.raiding(p) ||
            !p.getUUID().equals(f.n.owner()) || p.level()!=f.level() ||
            // Pair of grilles or leaves, and the three neighbouring snares.
            Math.abs(f.at.getZ()-t.station.getZ())>4 || Math.abs(f.at.getX()-t.station.getX())>10 ||
            (f.at.getX()<139)!=(t.station.getX()<139))return;
        if(result==Result.MISSED && t.result!=Result.NONE || t.result==Result.LIFTED)return;
        t.result=result;
        if(result==Result.PAINTED)t.ink=DyeTrail.impression(p);
    }
    public static Run observe(ServerPlayer p,BlockPos at){
        return observe(p,at,p);
    }
    public static Run observe(ServerPlayer p,BlockPos at,LivingEntity target){
        var n=demoPart(p,at);
        if(n==null || !n.type().turret() || n.station.combat==null || target==null ||
            target.level()!=p.level() || !target.isAlive() || target!=p && (
            !target.getTags().contains("street16_target") || target.distanceToSqr(at.getCenter())>24*24 ||
            !n.station.combat.monsters() || range(n.station,target.blockPosition())!=range(n.station,at)))return null;
        return new Run(n.station.combat.measure(target));
    }
    // The regular field can inspect a census, but cannot load or arm a
    // cartridge. Only the separately launched, disposable drill permits it.
    static boolean previewSeal(ServerPlayer p){
        return Boolean.getBoolean("frostbases.field15") && ModList.get().isLoaded("frostbases_field")
            && p!=null && p.getTags().contains("field15") && p.getTags().contains("frostbases_playground")
            && !p.serverLevel().getServer().isDedicatedServer() &&
            (!Boolean.getBoolean("frostbases.sealCopy") || !YardPractice.privateYard(p));
    }
    public static void installedSeal(ServerPlayer p){
        var b=base(p);
        int z=street(p)?-3:-7;
        if(b==null || !(p.level().getBlockEntity(HUB.offset(-17,0,z)) instanceof PowerNode n)
           || n.type()!=PowerType.LAST_SEAL || !p.getUUID().equals(n.owner()))return;
        // Only this prebuilt bay. No arbitrary claim request, blueprint
        // parameter, coordinate or replacement of protected inventory.
        var w=p.serverLevel();
        for(int x=-23;x<=-13;x++)for(int y=0;y<4;y++)for(int dz=z-1;dz<=z+3;dz++){
            var pos=HUB.offset(x,y,dz);
            if(!w.hasChunkAt(pos) || !b.contains(pos) || b.anchor(pos))continue;
            if(w.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.BRICKS)
                || w.getBlockEntity(pos) instanceof PowerNode unit && p.getUUID().equals(unit.owner()) &&
                    switch(unit.type()){
                        case BATTERY,HORN,PATROL,LAMP,LAST_SEAL,SHREDDER -> true;
                        default -> false;
                    })
                BuildLedger.record(w,b,pos,java.util.concurrent.ThreadLocalRandom.current().nextLong(1,Long.MAX_VALUE),false);
        }
    }
    /** A fresh visit at the spillway starts the installed dry-side plant.
     * Same pressure, seal survey, reservoir and energy checks as its rising
     * redstone edge. No valve override or water created by the field code. */
    public static void primeSpillway(ServerPlayer p){
        var n=part(p,16,61,-4,PowerType.SLUICE);
        if(n!=null && n.station.sluice!=null && !n.station.sluice.busy())
            n.station.sluice.review(null,true);
    }
    public static boolean visitor(ServerPlayer p){
        // A live display can be read while its menu is open. Mutating
        // operations still require the empty hand cursor in eligible().
        return p!=null && p.getTags().contains("field15") && YardPractice.raiding(p);
    }
    public static boolean role(ServerPlayer p,boolean guest,boolean repeat){
        if(base(p)==null)return false;
        var service=ShelterService.forLevel(p.level());
        p.stopUsingItem();
        FieldTools.stop(p);
        service.vaults.interrupt(p.getUUID(),false);
        Protection.forget(p);
        if(repeat)Finder.repeat(p);
        service.yard.reset(p);
        if(guest)YardPractice.flip(p);
        return YardPractice.raiding(p)==guest;
    }
    public static void finish(ServerPlayer p,EquipmentSeries series){
        var b=base(p);
        if(b==null)return;
        for(var pos:new BlockPos[]{HUB,SAFE}){
            if(p.level().getBlockEntity(pos) instanceof Node n && b.matches(n))n.exhibit(series);
        }
    }
    private static PowerNode part(ServerPlayer p,int x,int y,int z,PowerType kind){
        var pos=HUB.offset(x,y-61,z);
        var b=base(p);
        if(b==null || !b.contains(pos) || !p.level().hasChunkAt(pos))return null;
        return p.level().getBlockEntity(pos) instanceof PowerNode n && n.type()==kind &&
            p.getUUID().equals(n.owner()) && !n.isRemoved()?n:null;
    }
    /** Both switches use the ordinary mechanisms. A cut battery prevents
     * transmission whereas a muted horn does not. No direct sound emission. */
    public static boolean power(ServerPlayer p,boolean horn,boolean on){
        var n=horn?part(p,-13,62,5,PowerType.HORN):part(p,-23,61,6,PowerType.BATTERY);
        if(n==null)return false;
        if(horn){if(n.station.enabled!=on)n.station.toggle();}
        else if(n.enabled()!=on)n.toggle(0);
        return true;
    }
    public static int guard(ServerPlayer p,boolean request){
        var n=part(p,-16,62,6,PowerType.PATROL);
        var horn=part(p,-13,62,5,PowerType.HORN);
        var cell=part(p,-23,61,6,PowerType.BATTERY);
        var radio=part(p,-12,62,5,PowerType.DISPATCH);
        var beam=part(p,-15,62,5,PowerType.BEAM);
        if(n==null || cell==null || horn==null || beam==null || radio==null)return 0;
        var desk=n.station;
        var t=p.level().getGameTime();
        boolean ok=desk.live && !desk.jam && desk.group!=null && desk.mode!=3 && n.livePort();
        if(request && ok && !desk.lit && n.active){
            desk.alarmUntil=t+Rules.ALARM_HOLD.get()*20L;
            desk.severity=1;
            desk.log("Вызов с поста");
        }
        boolean ready=beam.station.live && !beam.station.jam && !beam.station.fault() && beam.station.linked(desk);
        // Share the actual reachable segment only with this local companion.
        // The post's test call must never look like a crossed beam.
        int distance=ready && beam.front()==net.minecraft.core.Direction.NORTH?Sensors.reflector(beam.station):0;
        return (cell.enabled()?1:0) | (horn.station.enabled?2:0) | (ok?4:0) | (desk.lit?8:0)
            | (horn.station.live && horn.station.linked(desk) && horn.station.mode!=1?16:0)
            | (radio.station.live && radio.station.linked(desk)?32:0)
            | (ready?64:0) | (horn.station.lit?128:0)
            | (beam.station.lit?256:0) | (distance<<9);
    }
    public static final class Run {
        private final Combat.Bench log;
        private Run(Combat.Bench log){this.log=log;}
        public long seen(){return log.seen;}
        public int shots(){return log.shots;}
        public int blanks(){return log.blanks;}
        public int hits(){return log.hits;}
        public float loss(){return log.loss;}
    }
    public static Run measure(ServerPlayer p,LivingEntity target){
        var b=base(p);
        var pos=HUB.offset(12,0,17);
        if(b==null || !p.level().hasChunkAt(pos) || !(p.level().getBlockEntity(pos) instanceof PowerNode n)
            || !n.type().turret() || !p.getUUID().equals(n.owner()))return null;
        var g=n.station.combat;
        if(target==null){g.measure(null);return null;}
        if(target.level()!=p.level() || !b.contains(target.blockPosition()) ||
            target!=p && !target.getTags().contains("field15_target"))return null;
        return new Run(g.measure(target));
    }
}
