package frostbases;

import io.netty.buffer.ByteBuf;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * A temporary setting on the installer's own wrench. No components on the
 * stack (including its public hand rendering), pass data or radio addresses.
 * A disconnected player, a dropped wrench and a different plot cannot inherit it.
 */
public final class LineKey {
    private static final int TICKS=20*90;
    private static final WeakHashMap<ServerPlayer,Job> jobs=new WeakHashMap<>();
    private static final WeakHashMap<ServerPlayer,Integer> quiet=new WeakHashMap<>();
    private static int sequence;
    private record Job(ItemStack hand,int seq,int until,int line,String label,BlockPos from,java.util.UUID plot,
                       net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension) {}
    public record Note(int seq,String label) implements CustomPacketPayload {
        static final Type<Note> TYPE=new Type<>(FrostBases.key("wrench_note"));
        static final StreamCodec<ByteBuf,Note> CODEC=StreamCodec.composite(
            ByteBufCodecs.VAR_INT,Note::seq,ByteBufCodecs.stringUtf8(32),Note::label,Note::new);
        public Type<Note> type(){return TYPE;}
    }
    /** The caller can request a click. Only the server determines the two values copied. */
    public record Tap(int seq,boolean clear,BlockPos aimed) implements CustomPacketPayload {
        static final Type<Tap> TYPE=new Type<>(FrostBases.key("wrench_tap"));
        static final StreamCodec<ByteBuf,Tap> CODEC=StreamCodec.composite(
            ByteBufCodecs.VAR_INT,Tap::seq,ByteBufCodecs.BOOL,Tap::clear,BlockPos.STREAM_CODEC,Tap::aimed,Tap::new);
        public Type<Tap> type(){return TYPE;}
    }
    private static Note note;
    public static Note note(){return note;}
    public static void leave(){note=null;}
    static void register(RegisterPayloadHandlersEvent e){
        e.registrar("b14_10").playToClient(Note.TYPE,Note.CODEC,(r,ctx)->note=r.seq==0?null:r);
        e.registrar("b14_10").playToServer(Tap.TYPE,Tap.CODEC,(r,ctx)->{
            if(ctx.player() instanceof ServerPlayer p)tap(p,r);
        });
    }
    public static boolean supported(PowerType t){
        return SettingDial.size(t,SettingDial.LINE)>0 && !t.extension() && t!=PowerType.VIEWER;
    }
    private static boolean target(ServerPlayer p,Station f){
        return f!=null && supported(f.type) && f.owner(p) && f.n.livePort() &&
            !f.sabotaged() && !f.service().reserved(f.at) && p.serverLevel().mayInteract(p,f.at) &&
            p.mayBuild() && p.isAlive() && !p.isSpectator();
    }
    private static java.util.UUID plot(Station f){
        var b=f.service().store.at(f.at);
        return b==null?null:b.id();
    }
    static boolean take(ServerPlayer p,Station f){
        if(!Part.SPANNER.is(p.getMainHandItem()) || !target(p,f))return false;
        int n=++sequence;
        if(n==0)n=++sequence;
        String label=SettingDial.labelable(f.type)?f.label:"";
        jobs.put(p,new Job(p.getMainHandItem(),n,p.tickCount+TICKS,f.channel,label,f.at.immutable(),plot(f),p.level().dimension()));
        p.closeContainer();
        PacketDistributor.sendToPlayer(p,new Note(n,f.line()));
        ShelterService.hint(p,"На ключе "+f.line()+" · ПКМ по прибору · Shift + ПКМ отменяет");
        return true;
    }
    private static void end(ServerPlayer p,boolean clicked){
        if(jobs.remove(p)==null)return;
        if(clicked)quiet.put(p,p.tickCount+2);
        PacketDistributor.sendToPlayer(p,new Note(0,""));
    }
    private static boolean current(ServerPlayer p,Job j){
        return p.getMainHandItem()==j.hand && Part.SPANNER.is(j.hand) && !YardPractice.raiding(p) &&
            p.isAlive() && !p.isSpectator() && p.tickCount<j.until && p.level().dimension()==j.dimension;
    }
    @SubscribeEvent public void tick(PlayerTickEvent.Post e){
        if(e.getEntity() instanceof ServerPlayer p && !jobs.isEmpty()){
            var j=jobs.get(p);
            if(j!=null && !current(p,j))end(p,false);
        }
    }
    /** Interlock for ordinary hand packets already in flight, including the off hand. */
    static boolean blocks(ServerPlayer p){
        if(quiet.getOrDefault(p,-1)>=p.tickCount)return true;
        Job j=jobs.get(p);
        if(j==null || !Part.SPANNER.is(p.getMainHandItem()))return false;
        if(p.isShiftKeyDown() || !current(p,j))end(p,true);
        return true;
    }
    private static void tap(ServerPlayer p,Tap r){
        Job j=jobs.get(p);
        if(j==null || r.seq!=j.seq || p.containerMenu!=p.inventoryMenu || !p.containerMenu.getCarried().isEmpty())return;
        if(!current(p,j) || r.clear || p.isShiftKeyDown()){
            end(p,true);ShelterService.hint(p,"Ключ свободен");return;
        }
        var world=p.serverLevel();
        if(quiet.getOrDefault(p,-1)>=p.tickCount)return;
        quiet.put(p,p.tickCount+2);
        if(!(p.pick(Math.min(Rules.REACH.get(),p.blockInteractionRange()),1,false) instanceof BlockHitResult hit) ||
           hit.getType()!=HitResult.Type.BLOCK || !hit.getBlockPos().equals(r.aimed) || !world.hasChunkAt(r.aimed)){
            ShelterService.hint(p,"Наведи ключ на корпус прибора");return;
        }
        var n=ControlFace.root(world,r.aimed);
        var f=n==null?null:n.station;
        if(!target(p,f) || !j.from.closerThan(f.at,24.01) || !java.util.Objects.equals(j.plot,plot(f))){
            ShelterService.hint(p,"Нужен свой прибор рядом и на том же участке");return;
        }
        // Validate the entire change before touching either control. Re-check the
        // live source without loading another chunk or requiring it in reach.
        var a=world.hasChunkAt(j.from)?ControlFace.root(world,j.from):null;
        var source=a==null?null:a.station;
        if(source==null || !a.livePort() || !YardPractice.owns(p,a.owner()) || source.sabotaged() ||
            !supported(source.type) || !java.util.Objects.equals(j.plot,plot(source)) ||
            source.channel!=j.line || !source.label.equals(j.label)){
            end(p,true);ShelterService.hint(p,"Настройка у источника изменилась. Сними её снова.");return;
        }
        if(!j.label.isEmpty() && !SettingDial.labelable(f.type)){
            ShelterService.hint(p,"На этом приборе нет таблички зоны");return;
        }
        if(f.sluice!=null && f.sluice.busy() || f.combat!=null && f.enabled || f.guest!=null && f.guestEnd>f.clock()){
            ShelterService.hint(p,f.guest!=null && f.guestEnd>f.clock()?
                "Сначала отзови допуск на приборе":"Сначала останови прибор");return;
        }
        boolean name=!j.label.isBlank() && !j.label.equals(f.label);
        if(f.channel==j.line && !name){ShelterService.hint(p,"Уже настроено · "+f.line());return;}
        f.changeChannel(j.line);
        if(name)f.rename(j.label);else n.sound(EquipmentSeries.Signal.CONTACT);
        ShelterService.hint(p,"Подключено · "+f.line()+"   /   Shift + ПКМ освободит ключ");
    }
}
