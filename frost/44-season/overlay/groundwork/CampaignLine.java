package groundwork;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import static groundwork.RotationClock.Due;

/** Server thread. One immutable request id. Only the market handles order items, service and payment. */
public final class CampaignLine {
    public static final int API=1;
    public enum Status { ACTIVE, READY, DEFERRED, CLOSED }
    public interface Orders {
        boolean available(MinecraftServer server);
        Status signal(MinecraftServer server,long batch,boolean open);
    }
    public interface Exclusions {boolean protectedAt(ServerLevel world,BlockPos feet,int radius);}
    public interface Weather {
        boolean unsafe(ServerLevel world,Vec3 at);
        default Vec3 wind(ServerLevel world,BlockPos at){return Vec3.ZERO;}
        default boolean snowing(ServerLevel world,Vec3 at){return false;}
    }
    Vec3 flow(BlockPos spot){return weather.wind(world(),spot);}
    static Vec3 drift(ServerLevel w,BlockPos site){
        var a=current;
        if(a==null||a.world()!=w||!w.canSeeSky(site.above()))return Vec3.ZERO;
        try{
            if(!a.weather.snowing(w,Vec3.atCenterOf(site)))return Vec3.ZERO;
            var wind=a.flow(site);
            if(wind==null||!ScatterRules.directed(wind.x,wind.z))return Vec3.ZERO;
            return new Vec3(wind.x,0,wind.z).normalize();
        }catch(RuntimeException|LinkageError absent){return Vec3.ZERO;}
    }
    private static CampaignLine current;
    private static CampaignLine line(MinecraftServer server){
        if(current==null||current.mod.server!=server||!server.isSameThread())throw new IllegalStateException("R01");
        return current;
    }
    public static void registerOrders(MinecraftServer server,Orders service){
        CampaignLine l=line(server);
        if(l.orders!=null&&l.orders!=service)throw new IllegalStateException("R02");
        l.orders=Objects.requireNonNull(service);
    }
    public static void watch(MinecraftServer server,BooleanSupplier reserved,Weather weather,Exclusions guard){
        CampaignLine a=line(server);
        a.reserved=Objects.requireNonNull(reserved);
        a.weather=Objects.requireNonNull(weather);
        a.exclusions=Objects.requireNonNull(guard);
    }
    static boolean supported(MinecraftServer server){return current!=null&&current.mod.server==server;}
    static boolean blockPlacement(ServerLevel world,BlockPos where){
        return supported(world.getServer())&&current.exclusions.protectedAt(world,where,6);
    }
    static boolean permitsEffect(ServerLevel world,BlockPos pos){
        var a=current;
        return a!=null&&a.world()==world&&a.mod.ready()&&!a.mod.arena.active()&&
            !a.mod.arena.trust.protectedNow()&&!a.reserved.getAsBoolean()&&
            !Groundwork.protects(world,pos)&&!a.exclusions.protectedAt(world,pos,6);
    }
    public static boolean occupied(MinecraftServer server){
        var a=line(server);
        return a.active()||a.mod.winter.active()||a.mod.arena.active()||a.mod.arena.inviting()||
            a.mod.arena.trust.protectedNow()||a.quiet>0;
    }
    record Venue(String label,BlockPos west,BlockPos east,BlockPos center){
        BlockPos at(int k){return k==0?west:k==1?east:center;}
        boolean valid(){
            double a=west.distSqr(east),b=west.distSqr(center),c=east.distSqr(center);
            return label.length()<=50&&!label.isBlank()&&a>=28*28&&b>=20*20&&c>=20*20&&
                a<=180*180&&b<=100*100&&c<=100*100;
        }
    }
    private static final String KEY="fwLine";
    private final Integrated mod;
    private final Random rng=new Random();
    private final SignalScene signals;
    private final List<Venue> routes=new ArrayList<>();
    private boolean ready;
    private BooleanSupplier reserved=()->true;
    private Exclusions exclusions=(world,pos,r)->true;
    private Weather weather=(world,pos)->true;
    private Orders orders;
    private RotationClock clock;
    private RotationClock.Rules rules;
    private Due kind=Due.NONE;
    private UUID session,prior;
    private long batch;
    private boolean announced,hoist;
    private Venue venue;
    private int remaining,lead,spent,quiet,route=-1;
    private final UUID[] paid=new UUID[3];
    private boolean held,serviceError;
    CampaignLine(Integrated mod){this.mod=mod;signals=new SignalScene(this);}
    boolean enabled(){return ready;}
    boolean active(){return kind!=Due.NONE;}
    int age(){return spent-lead;}
    int elapsed(){return spent;}
    void record(){if(kind==Due.SIGNAL)save();}
    boolean approach(int side){return !weather.unsafe(world(),at(side));}
    ServerLevel world(){return mod.server.overworld();}
    private boolean warning(){
        if(!serviceError)System.err.println("FROST ROTATION SERVICE CHECK");
        serviceError=true;
        return false;
    }
    private boolean freePath(BlockPos end){
        var from=Vec3.atCenterOf(world().getSharedSpawnPos());
        var to=Vec3.atCenterOf(end);
        // A fixed number of samples misses entire snow cells on long approaches.
        int steps=Math.clamp((int)Math.ceil(from.subtract(to).horizontalDistance()/80),6,96);
        for(int i=0;i<=steps;i++)if(weather.unsafe(world(),from.lerp(to,i/(double)steps)))return false;
        return true;
    }
    boolean allowed(Venue v){
        if(v==null||!v.valid())return false;
        for(int k=0;k<3;k++){
            var p=v.at(k);
            if(!world().getWorldBorder().isWithinBounds(p)||world().isOutsideBuildHeight(p)||Groundwork.protects(world(),p)
              ||exclusions.protectedAt(world(),p,28))return false;
        }
        return true;
    }
    boolean appropriate(){
        try{
            if(!ready||mod.arena.party!=null||mod.arena.active()||mod.arena.inviting()||
                mod.arena.trust.protectedNow()||reserved.getAsBoolean()||!mod.server.tickRateManager().runsNormally()
                ||world().isThundering())return false;
            if(kind!=Due.SIGNAL)
                for(var p:mod.server.getPlayerList().getPlayers())if(live(p)&&weather.unsafe(world(),p.position()))return false;
            return true;
        }catch(RuntimeException|LinkageError bad){return warning();}
    }
    private static int bounded(int v,int max)throws IOException{
        if(v<0||v>max)throw new IOException("Event time");
        return v;
    }
    void load()throws IOException{
        if(mod.arena.party!=null||!ModList.get().isLoaded("frostseason")||Boolean.getBoolean("frost.season.off"))return;
        Path root=mod.server.getServerDirectory().resolve("config");
        Path config=root.resolve("fw-encounters.properties");
        var p=new Properties();
        if(Files.exists(config)){
            if(!Files.isRegularFile(config,LinkOption.NOFOLLOW_LINKS)||Files.size(config)>16384)throw new IOException("Event settings");
            try(var in=Files.newBufferedReader(config,StandardCharsets.UTF_8)){p.load(in);}
        }
        rules=RotationClock.Rules.parse(p);
        clock=new RotationClock(rules,rng);
        routes.addAll(Venues.read(root,world()));
        var s=mod.store.view().getCompound(KEY);
        if(!s.isEmpty()){
            if(s.getInt("version")!=1)throw new IOException("Event format");
            clock.apply(s.getInt("major"),s.getInt("minor"),s.getInt("sequence"),s.getInt("small"));
            quiet=bounded(s.getInt("quiet"),3600);
            batch=s.getLong("batch");
            if(batch<0)throw new IOException("Event serial");
            route=s.getInt("route");
            if(s.hasUUID("prior"))prior=s.getUUID("prior");
            kind=Due.valueOf(s.getString("active"));
            if(active()){
                session=s.getUUID("id");lead=bounded(s.getInt("lead"),420);
                spent=bounded(s.getInt("spent"),3600);remaining=bounded(s.getInt("left"),3600);
                if(kind==Due.SIGNAL){
                    venue=Venues.decode(s.getString("venue"));
                    signals.read(s);
                    if(!routes.contains(venue))remaining=0;
                }else if(kind!=Due.REQUEST || batch==0)throw new IOException("Event state");
                else {
                    announced=s.getBoolean("announced");
                    hoist=s.getBoolean("hoist");
                    held=true;
                }
                Set<UUID> distinct=new HashSet<>();
                for(int i=0;i<3;i++)if(s.hasUUID("paid"+i)){
                    paid[i]=s.getUUID("paid"+i);
                    if(!distinct.add(paid[i]))throw new IOException("Duplicate event record");
                }
            }
        }
        ready=true;
        current=this;
        System.out.println("FROST ROTATION READY");
    }
    void write(CompoundTag root){
        if(!ready)return;
        var s=new CompoundTag();
        s.putInt("version",1);
        s.putInt("major",clock.major);s.putInt("minor",clock.minor);
        s.putInt("sequence",clock.sequence);s.putInt("small",clock.small);
        s.putLong("batch",batch);
        if(kind==Due.REQUEST){s.putBoolean("announced",announced);s.putBoolean("hoist",hoist);}
        s.putInt("route",route);s.putInt("quiet",quiet);s.putString("active",kind.name());
        if(prior!=null)s.putUUID("prior",prior);
        if(active()){
            s.putUUID("id",session);s.putInt("lead",lead);s.putInt("spent",spent);s.putInt("left",remaining);
            if(venue!=null){s.putString("venue",Venues.encode(venue));signals.write(s);}
            for(int i=0;i<3;i++)if(paid[i]!=null)s.putUUID("paid"+i,paid[i]);
        }
        root.put(KEY,s);
    }
    private boolean commit(CompoundTag update){
        write(update);
        try{mod.store.commit(update);return true;}
        catch(IOException failure){mod.fail(failure);return false;}
    }
    private void save(){commit(mod.store.edit());}
    void shutdown(){signals.clear();if(current==this)current=null;}
    private boolean orderReady(){
        try{return orders!=null&&batch<Long.MAX_VALUE&&orders.available(mod.server);}
        catch(LinkageError|RuntimeException bad){return warning();}
    }
    private int choose(){
        if(routes.isEmpty())return -1;
        int offset=route<0?rng.nextInt(routes.size()):(route+1)%routes.size();
        for(int k=0;k<routes.size();k++){
            int i=(offset+k)%routes.size();
            Venue v=routes.get(i);
            if(allowed(v)&&freePath(v.center)&&freePath(v.west)&&freePath(v.east))return i;
        }
        return -1;
    }
    private void announce(String text){
        for(var p:mod.server.getPlayerList().getPlayers())if(live(p))p.sendSystemMessage(Component.literal(text));
    }
    private String invitation(){
        if(kind==Due.REQUEST)return hoist?"Срочный заказ собран. У Бобра доступен дополнительный рейс.":"Срочный заказ у мастерской. Условия и расчёт у Бобра.";
        return "Сигнальный груз  ·  "+venue.label()+"\n"+
            (age()<0?"Скоро выгрузка. ":"Разгрузка началась. ")+
            "Два тюка и центральный ящик. Одна доля на человека. У тюка можно прогреть ломик, но дым выдаст место. Направление — /frost trail";
    }
    private boolean updateOrder(){
        if(orders==null){finish(false);return false;}
        try{
            Status status=orders.signal(mod.server,batch,true);
            if(status==Status.CLOSED){finish(false);return false;}
            if(status==Status.DEFERRED){held=true;return false;}
            boolean change=!announced||!hoist&&status==Status.READY;
            held=false;
            announced=true;
            hoist|=status==Status.READY;
            if(change){
                save();
                if(mod.ready())announce(invitation());
            }
            return mod.ready();
        }catch(LinkageError|RuntimeException bad){held=true;return warning();}
    }
    int start(Due type){
        if(!ready||!appropriate()||mod.winter.active()||active()||!mod.ready()||
            mod.winter.disabled()||mod.winter.online()<Math.max(2,mod.settings.winter().minimum()))return 0;
        if(type==Due.REQUEST&&!orderReady()){System.out.println("FROST ROTATION ORDER UNAVAILABLE");return 0;}
        if(type==Due.SIGNAL){
            int i=choose();if(i<0){System.out.println("FROST ROTATION NO VENUE");return 0;}
            route=i;venue=routes.get(i);
        }else if(type!=Due.REQUEST)return 0;
        Arrays.fill(paid,null);
        signals.reset();kind=type;session=UUID.randomUUID();
        lead=type==Due.SIGNAL?rules.lead():0;
        remaining=lead+rules.duration();spent=0;held=false;
        if(type==Due.REQUEST){batch++;announced=hoist=false;held=true;}
        clock.accepted(type);
        save();
        if(!mod.ready())return 0;
        if(type==Due.REQUEST)updateOrder();
        else announce(invitation());
        if(active())System.out.println("FROST ROTATION START "+kind.name());
        return active()?1:0;
    }
    void finish(boolean success){
        if(!active())return;
        if(kind==Due.REQUEST&&orders!=null){
            // Persist closing intent first. Recovery must never send a new open for this batch.
            if(remaining>0){remaining=0;held=true;save();}
            if(!mod.ready())return;
            try{
                if(orders.signal(mod.server,batch,false)!=Status.CLOSED){held=true;return;}
            }catch(LinkageError|RuntimeException bad){held=true;warning();return;}
        }
        signals.reset();
        kind=Due.NONE;session=null;venue=null;held=false;
        Arrays.fill(paid,null);
        quiet=480;
        save();
        if(success)announce("Встреча закончилась. До следующего раза!");
        System.out.println("FROST ROTATION END");
    }
    boolean live(ServerPlayer p){
        return p!=null && p.level()==world() && !p.hasDisconnected() && !p.isRemoved() && p.isAlive() &&
            Integrated.survival(p) && Integrated.questAvailable(p) &&
            mod.server.getPlayerList().getPlayer(p.getUUID())==p && !(p instanceof net.neoforged.neoforge.common.util.FakePlayer);
    }
    boolean here(ServerPlayer p,int slot){
        return live(p) && kind==Due.SIGNAL && !held && remaining>0 && slot>=0 && slot<3 &&
            paid[slot]==null && p.distanceToSqr(Vec3.atCenterOf(venue.at(slot)))<=3.3*3.3;
    }
    boolean can(ServerPlayer p,int slot){
        if(!here(p,slot))return false;
        int taken=0;boolean done=false;
        for(int i=0;i<3;i++){
            if(paid[i]!=null)taken|=1<<i;
            if(p.getUUID().equals(paid[i]))done=true;
        }
        return RotationClock.signalAllowed(slot,taken,done,p.getUUID().equals(prior),age());
    }
    boolean unclaimed(int slot){return paid[slot]==null;}
    Vec3 at(int i){return Vec3.atCenterOf(venue.at(i));}
    BlockPos block(int i){return venue.at(i);}
    boolean complete(ServerPlayer p,int slot){
        if(!can(p,slot)||!appropriate()||!allowed(venue)||!freePath(venue.at(slot)))return false;
        UUID actor=p.getUUID();
        var next=mod.store.edit();
        String key="signal-"+session+"-"+slot;
        if(next.getCompound("grants").contains(key))return false;
        mod.stats.add(next,actor,WinterStats.Score.EVENTS,1);
        mod.grant(next,key,actor,slot==2?3:1);
        paid[slot]=actor;
        if(slot==2)prior=actor;
        if(!commit(next))return false;
        p.displayClientMessage(Component.literal(slot==2?"Ящик вскрыт. Забирай груз!":"Тюк у тебя."),true);
        return true;
    }
    int hint(ServerPlayer p){
        if(!active()||!live(p)||held||!appropriate())return 0;
        p.sendSystemMessage(Component.literal(invitation()));
        if(kind==Due.SIGNAL)signals.track(p);
        return 1;
    }
    void endTrack(ServerPlayer p){signals.forget(p);}
    void welcome(ServerPlayer p){if(active()&&!held&&live(p)&&appropriate())p.sendSystemMessage(Component.literal(invitation()));}
    void status(){
        if(!ready)return;
        System.out.println("FROST ROTATION "+(held?"PAUSED ":active()?"ACTIVE ":"IDLE ")+kind.name()+
            " automatic="+(rules.auto()&&mod.settings.winter().interval()>0&&!mod.winter.disabled()));
    }
    boolean forbidden(BlockPos at){return enabled() && (Groundwork.protects(world(),at)||exclusions.protectedAt(world(),at,28));}
    boolean pauseLegacy(BlockPos venue){return enabled()&&(!appropriate()||!freePath(venue));}
    void tick(){
        if(!ready||!mod.ready())return;
        if(!mod.server.tickRateManager().runsNormally()||mod.arena.active()||mod.winter.disabled()||mod.server.getPlayerCount()==0){
            if(active()){held=true;signals.clear();}
            return;
        }
        if(kind==Due.REQUEST&&remaining==0){
            if(mod.server.getTickCount()%20==0)finish(false);
            return;
        }
        if(kind==Due.SIGNAL&&remaining>0){
            if(!reserved.getAsBoolean()){
                if(held)signals.embers(mod.server.getTickCount());
                else signals.tick();
            }else if(held)signals.clear();
        }
        if(mod.server.getTickCount()%20!=0)return;
        int count=mod.winter.online();
        if(count==0){if(active()){held=true;signals.clear();}return;}
        if(quiet>0)quiet--;
        boolean free=appropriate();
        if(active()||mod.winter.active()){
            if(mod.settings.winter().interval()>0)clock.advance(true,false,false,false);
        }
        if(active()){
            if(remaining<=0){finish(true);return;}
            if(kind==Due.SIGNAL){
                if((paid[0]!=null&&paid[1]!=null&&paid[2]!=null)||!allowed(venue)){finish(true);return;}
                if(!free||!freePath(venue.center)||!freePath(venue.west)||!freePath(venue.east)){
                    if(!held){held=true;signals.clear();announce("Сигнал погас. Разгрузка приостановлена.");save();}
                    if(!reserved.getAsBoolean())signals.retreat();
                    return;
                }
                if(held){held=false;announce(invitation());}
            }else{
                if(!free){held=true;return;}
                if(!updateOrder())return;
            }
            spent++;remaining--;
            if(remaining<=0){finish(true);return;}
            if(kind==Due.SIGNAL&&(age()==0||age()==45))announce(age()==0?"Можно забирать тюки. Встань рядом и присядь у узла.":
                "Главный ящик открыт для взлома. Удерживай приседание рядом с крышкой.");
            if(spent%15==0)save();
            return;
        }
        if(mod.winter.active()||mod.settings.winter().interval()==0)return;
        var due=clock.advance(true,count>=Math.max(2,mod.settings.winter().minimum()),free&&quiet==0,orderReady());
        if(due==Due.SMALL){
            int ok=mod.winter.start(clock.small%2==0?WinterEvents.Kind.LIGHTS:WinterEvents.Kind.RUSH);
            if(ok==1)clock.accepted(due);else clock.skip(due);
            save();
        }else if(due!=Due.NONE){
            if(start(due)==0){clock.skip(due);save();}
        }else if(mod.server.getTickCount()%600==0)save();
    }
}
