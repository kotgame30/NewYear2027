package fw.aware;

import io.netty.buffer.ByteBuf;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import static net.minecraft.commands.Commands.*;
import static com.mojang.brigadier.arguments.BoolArgumentType.*;

@Mod("frosteye")
public final class Awareness {
    public static final String TAG="fw_stealth_survey";
    static final int TIME=30;
    static final Map<Mob,Watch> watches=new HashMap<>();
    static final Map<Mob,Long> alert=new WeakHashMap<>();
    static final Map<Player,Long> fighting=new WeakHashMap<>();
    static final class Watch {
        final ServerPlayer p; final long start; final boolean vanilla;
        long seen;
        Watch(ServerPlayer p,long now,boolean vanilla){this.p=p;this.start=this.seen=now;this.vanilla=vanilla;}
    }
    record Eye(int mob,int stage,int ticks,float bearing) implements CustomPacketPayload {
        static final Type<Eye> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("frosteye","notice"));
        public Type<Eye> type(){return TYPE;}
        static final StreamCodec<ByteBuf,Eye> CODEC=new StreamCodec<>(){
            public void encode(ByteBuf b,Eye e){b.writeInt(e.mob).writeByte(e.stage).writeByte(e.ticks).writeFloat(e.bearing);}
            public Eye decode(ByteBuf b){return new Eye(b.readInt(),b.readByte(),b.readUnsignedByte(),b.readFloat());}
        };
    }
    public Awareness(IEventBus bus){
        SeasonProgress.init();NorthArms.init(bus);NightRelics.init(bus);Stealth.link();Supplies.init();Eidolon.init(bus);FrostArc.EFFECTS.register(bus);Alchemy.init();Knife.TYPES.register(bus);Pierce.ITEMS.register(bus);
        if(net.neoforged.fml.ModList.get().isLoaded("tacz"))GunHook.register();
        bus.addListener(Awareness::register);
        NeoForge.EVENT_BUS.addListener(Awareness::change);
        NeoForge.EVENT_BUS.addListener(Awareness::tick);
        NeoForge.EVENT_BUS.addListener(Awareness::hurt);
        NeoForge.EVENT_BUS.addListener(Awareness::commands);
        NeoForge.EVENT_BUS.addListener(Awareness::stop);
    }
    static void register(RegisterPayloadHandlersEvent e){
        e.registrar("17").playToClient(ChapterFX.TYPE,ChapterFX.CODEC,(m,c)->c.enqueueWork(()->ChapterView.receive(m)));
        e.registrar("16").playToClient(BowSignal.TYPE,BowSignal.CODEC,(m,c)->c.enqueueWork(()->BowView.receive(m)));
        e.registrar("15").playToClient(Firearms.Signal.TYPE,Firearms.Signal.CODEC,(m,c)->c.enqueueWork(()->FirearmView.receive(m)));
        e.registrar("10").playToClient(Omen.TYPE,Omen.CODEC,(m,c)->c.enqueueWork(()->SpellView.receive(m)));
        e.registrar("12").playToClient(SteelTimers.TYPE,SteelTimers.CODEC,(m,c)->c.enqueueWork(()->SteelHud.update(m)));
        e.registrar("9").playToClient(Steel.TYPE,Steel.CODEC,(m,c)->c.enqueueWork(()->SteelView.receive(m)));
        e.registrar("8").playToClient(Crush.Frame.TYPE,Crush.Frame.CODEC,(m,c)->c.enqueueWork(()->CrushView.receive(m)));
        e.registrar("8").playToClient(FrostArc.Frame.TYPE,FrostArc.Frame.CODEC,(m,c)->c.enqueueWork(()->FrostArcView.receive(m)));
        e.registrar("13").playToClient(Trail.Snapshot.TYPE,Trail.Snapshot.CODEC,(m,c)->c.enqueueWork(()->m.receive(c.player())));
        e.registrar("16").playToServer(Loadout.Request.TYPE,Loadout.Request.CODEC,(m,c)->c.enqueueWork(()->m.handle((ServerPlayer)c.player())));
        e.registrar("8").playToClient(Reactions.Burst.TYPE,Reactions.Burst.CODEC,(m,c)->c.enqueueWork(()->FlaskView.receive(m)));
        e.registrar("11").playToClient(Vitals.Values.TYPE,Vitals.Values.CODEC,(m,c)->c.enqueueWork(()->VitalsView.receive(m)));
        e.registrar("8").playToClient(Smoke.Puff.TYPE,Smoke.Puff.CODEC,(m,c)->c.enqueueWork(()->Haze.receive(m)));
        e.registrar("8").playToClient(Cloak.Veil.TYPE,Cloak.Veil.CODEC,(m,c)->c.enqueueWork(()->VeilView.receive(m)));
        e.registrar("8").playToServer(Cloak.Break.TYPE,StreamCodec.unit(new Cloak.Break()),(m,c)->c.enqueueWork(()->Cloak.stop((ServerPlayer)c.player())));
        e.registrar("8").playToServer(Cloak.Cast.TYPE,StreamCodec.unit(new Cloak.Cast()),(m,c)->c.enqueueWork(()->Stealth.quick((ServerPlayer)c.player(),83,0,0)));
        e.registrar("8").playToClient(Shadow.Fx.TYPE,Shadow.Fx.CODEC,(m,c)->c.enqueueWork(()->ShadowView.receive(m)));
        e.registrar("8").playToServer(Dash.Request.TYPE,Dash.Request.CODEC,(m,c)->c.enqueueWork(()->Stealth.quick((ServerPlayer)c.player(),85,m.forward(),m.left())));
        e.registrar("8").playToClient(Dash.Run.TYPE,Dash.Run.CODEC,(m,c)->c.enqueueWork(()->StepView.receive(m)));
        e.registrar("8").playToServer(Mark.Request.TYPE,StreamCodec.unit(new Mark.Request()),(m,c)->c.enqueueWork(()->Stealth.quick((ServerPlayer)c.player(),88,0,0)));
        e.registrar("8").playToServer(Rush.Request.TYPE,StreamCodec.unit(new Rush.Request()),(m,c)->c.enqueueWork(()->Stealth.quick((ServerPlayer)c.player(),87,0,0)));
        e.registrar("8").playToServer(Knife.Request.TYPE,StreamCodec.unit(new Knife.Request()),(m,c)->c.enqueueWork(()->Stealth.quick((ServerPlayer)c.player(),86,0,0)));
        e.registrar("8").playToClient(Eye.TYPE,Eye.CODEC,(m,c)->c.enqueueWork(()->Indicator.receive(m)));
    }
    static void commands(RegisterCommandsEvent e){
        var rank=com.mojang.brigadier.arguments.IntegerArgumentType.integer(0,3);
        e.getDispatcher().register(literal("froststealth").requires(s->s.hasPermission(2)).then(argument("rank",rank).executes(c->{
            ServerPlayer p=c.getSource().getPlayerOrException();
            int r=com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"rank");
            for(int i=1;i<=3;i++)p.removeTag("fw_steps"+i);
            if(r>0)p.addTag("fw_steps"+r);
            p.displayClientMessage(Component.literal("Незаметность · "+(r==0?"выключено":"−"+r*10+"%")),false);return 1;
        })));
        e.getDispatcher().register(literal("frosteye").requires(s->s.hasPermission(2)).then(argument("enabled",bool()).executes(c->{
            ServerPlayer p=c.getSource().getPlayerOrException();boolean on=getBool(c,"enabled");
            if(on)p.addTag(TAG);else p.removeTag(TAG);
            p.displayClientMessage(Component.literal("На грани раскрытия · "+(on?"включено":"выключено")),false);return 1;
        })));
    }
    static void stop(ServerStoppedEvent e){watches.clear();alert.clear();fighting.clear();}
    static long now(Entity m){return m.level().getGameTime();}
    static void hurt(LivingDamageEvent.Post e){
        var from=e.getSource().getEntity();var to=e.getEntity();
        if(to.level().isClientSide||from==null||e.getNewDamage()<=0)return;
        long end=now(to)+200;
        if(from instanceof ServerPlayer p)fighting.put(p,end);
        if(to instanceof ServerPlayer p)fighting.put(p,end);
        if(to instanceof Mob m)alert.put(m,end);
        if(from instanceof Mob m)alert.put(m,end);
    }
    static boolean visible(Mob m,ServerPlayer p){
        return !Smoke.blocked(m,p)&&m.level().clip(new ClipContext(m.getEyePosition(),p.getEyePosition(),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,m)).getType()==HitResult.Type.MISS;
    }
    static boolean eligible(ServerPlayer p,long t){
        return p.isShiftKeyDown()&&!p.isCreative()&&!p.isSpectator()&&p.isAlive()&&fighting.getOrDefault(p,0L)<=t&&Stealth.effect(p,79)>0;
    }
    static void send(Mob m,Watch w,int stage){
        var p=w.p;if(p.isRemoved()||p.level()!=m.level())return;
        float dir=(float)Math.toDegrees(Math.atan2(p.getX()-m.getX(),m.getZ()-p.getZ()));
        PacketDistributor.sendToPlayer(p,new Eye(m.getId(),stage,(int)Math.min(TIME,now(m)-w.start),dir));
    }
    public static boolean lured(Mob m,Player candidate){
        if(!(candidate instanceof ServerPlayer p))return false;
        var book=Magic.active.get(p);
        return Shade.lure(m,p)||book!=null&&book.image!=null&&book.image.lure(m);
    }
    public static boolean delay(Mob m,Player candidate,boolean vanilla){
        if(!(candidate instanceof ServerPlayer p)||m.level()!=p.level()||!m.isAlive())return false;
        long t=now(m);Watch w=watches.get(m);
        if(Smoke.blocked(m,p)){
            if(w!=null&&w.p==p){watches.remove(m);send(m,w,-1);}
            return true;
        }
        if(w!=null&&w.p!=p){
            // A second crouched player gets their own warning after the first breaks sight.
            // Repeated target scans must not extend or steal a still-valid warning.
            boolean stealthy=eligible(p,t);
            if(stealthy&&!w.p.isRemoved()&&w.p.level()==m.level()&&eligible(w.p,t)&&visible(m,w.p))return true;
            watches.remove(m);send(m,w,-1);w=null;
            if(!stealthy){alert.put(m,t+200);return false;}
        }
        if(w==null){
            if(!eligible(p,t)||m.getTarget()!=null||alert.getOrDefault(m,0L)>t)return false;
            if(!visible(m,p))return true;
            w=new Watch(p,t,vanilla);watches.put(m,w);send(m,w,0);
        }
        w.seen=t;
        if(!visible(m,p)){watches.remove(m);send(m,w,-1);return true;}
        if(t-w.start<TIME&&eligible(p,t)&&alert.getOrDefault(m,0L)<=t)return true;
        watches.remove(m);send(m,w,1);alert.put(m,t+200);return false;
    }
    // Never use smoke to reset threat or affect a boss encounter. Markers,
    // small ambient creatures and scripted helpers aren't ordinary combatants.
    public static boolean obscured(Mob m,ServerPlayer p){
        if(Smoke.banks.isEmpty()||!Smoke.blocked(m,p))return false;
        var id=BuiltInRegistries.ENTITY_TYPE.getKey(m.getType());
        return switch(id.getNamespace()){
            case "frosttheatre"->!id.getPath().equals("magpie");
            case "frostlynxlab"->true;
            case "fwnocturne"->!id.getPath().equals("glazier");
            case "rimewild"->!Set.of("snowhare","whitehart","pupil").contains(id.getPath());
            default->ordinary(m);
        };
    }
    public static boolean ordinary(Mob m){
        if(!(m instanceof Enemy))return false;
        var id=BuiltInRegistries.ENTITY_TYPE.getKey(m.getType());
        return id.getNamespace().equals("minecraft")&&!Set.of("ender_dragon","wither","warden","elder_guardian").contains(id.getPath());
    }
    public static double factor(Mob m,Entity target){
        if(!(target instanceof ServerPlayer p)||m.getTarget()!=null)return 1;
        if(Cloak.active.containsKey(p)&&alert.getOrDefault(m,0L)<=now(m))return .5;
        if(!p.isShiftKeyDown())return 1;
        int rank=Stealth.effect(p,76);
        if(rank==0||alert.getOrDefault(m,0L)>now(m)||fighting.getOrDefault(p,0L)>now(m))return 1;
        return (10-rank)/10.0;
    }
    public static boolean within(Mob m,Entity p,double range){
        double f=factor(m,p);
        return m.distanceToSqr(p)<=range*range*f*f;
    }
    static void change(LivingChangeTargetEvent e){
        if(!(e.getEntity() instanceof Mob m)||!(m instanceof Enemy)||!(e.getNewAboutToBeSetTarget() instanceof ServerPlayer p))return;
        var id=BuiltInRegistries.ENTITY_TYPE.getKey(m.getType());
        if(!id.getNamespace().equals("minecraft")||Set.of("ender_dragon","wither","warden","elder_guardian").contains(id.getPath()))return;

        if(m.getTarget()!=p&&delay(m,p,true))e.setCanceled(true);
    }
    static void tick(ServerTickEvent.Post e){
        if(watches.isEmpty())return;
        for(var m:List.copyOf(watches.keySet())){
            var w=watches.get(m);if(w==null)continue;
            var p=w.p;long t=now(m);
            if(!m.isAlive()||m.isRemoved()||m.isNoAi()||!p.isAlive()||p.isRemoved()||p.isCreative()||p.isSpectator()||p.level()!=m.level()
              ||m.getTarget()!=null&&m.getTarget()!=p||(!w.vanilla&&t-w.seen>7)
              ||(w.vanilla&&(!m.canAttack(p)||!within(m,p,Math.max(2/factor(m,p),p.getVisibilityPercent(m)*m.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.FOLLOW_RANGE)))||m.distanceTo(p)>m.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.FOLLOW_RANGE)))||!visible(m,p)){
                watches.remove(m);send(m,w,-1);continue;
            }
            if(w.vanilla&&(t-w.start>=TIME||!eligible(p,t)||alert.getOrDefault(m,0L)>t)){
                watches.remove(m);alert.put(m,t+200);m.setTarget(p);send(m,w,m.getTarget()==p?1:-1);
            }else if((t-w.start)%5==0)send(m,w,0);
        }
    }
}
