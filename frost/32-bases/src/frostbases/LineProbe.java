package frostbases;

import java.util.*;
import java.util.function.BiConsumer;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEventPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import static frostbases.PowerType.*;

/** Short owner-initiated continuity test. Send a bounded snapshot of each inspected
 * component only to that player. There is no permanent listener on individual cables. */
public final class LineProbe {
    private static final int CUE=148, LOAD=150, LINKS=151, DETAIL=152;
    private static final Map<ServerPlayer,Long> NEXT=new WeakHashMap<>();
    private static BiConsumer<PowerNode,Integer> receive=(n,data)->{}, read=(n,data)->{},
        links=(n,data)->{}, detail=(n,data)->{};
    private record Step(PowerNode node,int depth) {}
    private record Fault(Direction face,Stop reason) {}
    private record Sample(Step step,Fault fault,Reading status) {}

    /** The circuit-wide deficit is distinct from a measured point at its actual
     * limit. A loaded run is not necessarily overloaded. */
    public enum Reading {
        PRIVATE("Свои контакты · без показаний"), COLD("Нет тока"), READY("Линия под напряжением"),
        FLOW("Ток проходит"), SHORT("На линии не хватает мощности"),
        LIMIT("Достигнут предел этого участка"), STARVED("На прибор не хватило мощности"),
        RESERVE("Питание из резерва ядра"), OFF("Прибор выключен"), EMPTY("Запас исчерпан"),
        FUEL("Нет топлива"), IDLE("Нет нагрузки");
        public final String hint;
        Reading(String hint){this.hint=hint;}
    }
    public enum Stop {
        NONE(""), COLLAR("Соедини муфту кусачками"), SWITCH("Включи рычаг на щитке"),
        PORT("У прибора здесь нет гнезда"), MISSING("Не хватает одного провода");
        public final String hint;
        Stop(String hint){this.hint=hint;}
    }

    public static boolean selector(net.minecraft.world.item.ItemStack stack){return PhysicalPanel.selector(stack);}
    public static boolean supports(PowerType type) { return type==CABLE || type==DISTRIBUTOR || type==METER; }
    public static void onDisplay(BiConsumer<PowerNode,Integer> listener, BiConsumer<PowerNode,Integer> reading,
                                 BiConsumer<PowerNode,Integer> contacts) {
        onDisplay(listener,reading,contacts,(n,data)->{});
    }
    public static void onDisplay(BiConsumer<PowerNode,Integer> listener, BiConsumer<PowerNode,Integer> reading,
                                 BiConsumer<PowerNode,Integer> contacts, BiConsumer<PowerNode,Integer> status) {
        receive=listener;read=reading;links=contacts;detail=status;
    }
    static boolean event(BlockEntity n,int id,int data) {
        if ((id!=CUE && id!=LOAD && id!=LINKS && id!=DETAIL) || !(n instanceof PowerNode node) ||
            n.getLevel()==null || !n.getLevel().isClientSide) return false;
        (id==CUE?receive:id==LOAD?read:id==LINKS?links:detail).accept(node,data);
        return true;
    }

    /** Only ordinary solid cladding is a projection screen. A door leaf can
     * look like full masonry without having an inventory or its own BE. */
    public static boolean cover(BlockState state){
        return !state.hasBlockEntity() && (state.getBlock() instanceof Fort.Armour ||
            BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace().equals("minecraft") &&
            !state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN));
    }
    private static Reading reading(PowerNode n,boolean metered){
        if(!metered)return Reading.PRIVATE;
        var grid=n.circuit;
        int load=n.point.through;
        if(n.status()==PowerNode.State.OFF)return Reading.OFF;
        if(n.status()==PowerNode.State.EMPTY)return Reading.EMPTY;
        if(n.status()==PowerNode.State.NO_FUEL)return Reading.FUEL;
        if((n.type()==CABLE || n.type()==DISTRIBUTOR) && load>=Rules.LINE.get())return Reading.LIMIT;
        if(grid.shortfall>0){
            if((n.type().source() || n.type().storage()) && n.type().output()>0 &&
                n.bank.output()>=n.type().output())return Reading.LIMIT;
            if(n.status()==PowerNode.State.INSUFFICIENT && !supports(n.type()))return Reading.STARVED;
            if(supports(n.type()) && n.face()!=PowerNode.Face.DARK)return Reading.SHORT;
        }
        if(grid.standbyDraw>0 && supports(n.type()))return Reading.RESERVE;
        if(load>0)return Reading.FLOW;
        if(n.face()==PowerNode.Face.DARK)return Reading.COLD;
        return supports(n.type())?Reading.READY:Reading.IDLE;
    }
    private static boolean allowed(PowerNode n,ServerPlayer p){
        return n!=null && n.active && !n.type().access() && n.type()!=LAST_SEAL &&
            p.getUUID().equals(n.owner()) && n.livePort();
    }
    private static void send(ServerPlayer p,PowerNode n,int event,int value){
        p.connection.send(new ClientboundBlockEventPacket(n.getBlockPos(),n.getBlockState().getBlock(),event,value));
    }
    static void start(PowerNode root,ServerPlayer p) {
        if(!supports(root.type()) || !selector(p.getMainHandItem()) || p.isShiftKeyDown() ||
            !p.containerMenu.getCarried().isEmpty() || !root.permitted(p) || !allowed(root,p) ||
            root.grid==null || !root.grid.current() || root.circuit==null || root.circuit.oversize) {
            PhysicalPanel.hint(p,"denied");
            return;
        }
        var level=p.serverLevel();
        var service=ShelterService.forLevel(level);
        if(service==null || service.reserved(root.getBlockPos()))return;
        long now=level.getGameTime();
        if(now<NEXT.getOrDefault(p,0L))return;
        NEXT.put(p,now+45);
        var zone=service.store.at(root.getBlockPos());
        var queue=new ArrayDeque<Step>();
        var seen=new HashSet<BlockPos>();
        var snapshot=new LinkedHashMap<BlockPos,Sample>();
        queue.add(new Step(root,0));
        seen.add(root.getBlockPos());
        boolean metered=root.circuit.privateReading(root);
        Fault first=null;
        while(!queue.isEmpty()){
            var step=queue.remove();
            var n=step.node();
            var pos=n.getBlockPos();
            Fault gap=null;
            for(var side:PowerGrid.SIDES){
                if(!n.socket(side))continue;
                var at=pos.relative(side);
                if(!level.hasChunkAt(at) || service.reserved(at) || service.store.at(at)!=zone ||
                    at.distToCenterSqr(p.position())>16*16)continue;
                // Only suggest one missing block between two aligned ends of
                // the same player's line. Never traverse the missing section.
                if(n.type()==CABLE && Integer.bitCount(n.physical())<=1 && level.isEmptyBlock(at) &&
                    !n.insulated(side) && (n.physical()==0 || (n.physical() & 1<<side.getOpposite().ordinal())!=0)){
                    var beyond=at.relative(side);
                    if(gap==null && !seen.contains(beyond) && level.hasChunkAt(beyond) &&
                        !service.reserved(beyond) && service.store.at(beyond)==zone &&
                        beyond.distToCenterSqr(p.position())<=16*16 && level.getBlockEntity(beyond) instanceof PowerNode end &&
                        allowed(end,p) && end.socket(side.getOpposite()) && !end.insulated(side.getOpposite()) &&
                        end.circuit!=root.circuit)gap=new Fault(side,Stop.MISSING);
                    continue;
                }
                if(!(level.getBlockEntity(at) instanceof PowerNode next) || !allowed(next,p))continue;
                if(!next.socket(side.getOpposite())){
                    if(gap==null && n.type()==CABLE && next.circuit!=root.circuit &&
                        Integer.bitCount(n.physical())<=1 && next.type()!=MOTH && next.type()!=NOTICES &&
                        next.type()!=CALL && next.type()!=CISTERN && !next.type().airway())gap=new Fault(side,Stop.PORT);
                    continue;
                }
                if(n.insulated(side) || next.insulated(side.getOpposite())){
                    if(gap==null)gap=new Fault(side,Stop.COLLAR);
                    continue;
                }
                if(!n.conducts(side) || !next.conducts(side.getOpposite())){
                    if(gap==null)gap=new Fault(side,Stop.SWITCH);
                    continue;
                }
                if(step.depth()>=15 || seen.size()>=48 || seen.contains(at) ||
                    !n.point.links().contains(next.point) || next.circuit!=root.circuit)continue;
                seen.add(at);
                queue.add(new Step(next,step.depth()+1));
            }
            if(first==null)first=gap;
            snapshot.put(pos,new Sample(step,gap,reading(n,metered)));
        }

        // Derive BOTH ends from the final authorised set. A one-way contact
        // bit must not disclose a neighbour beyond a cap, door or foreign wire.
        for(var sample:snapshot.values()){
            var n=sample.step.node;
            var gap=sample.fault;
            var why=gap==null?Stop.NONE:gap.reason;
            int kind=gap==null?(metered && n.point.through>0?1:0):
                (why==Stop.MISSING?8:2)+gap.face.ordinal();
            int mask=0;
            for(var side:PowerGrid.SIDES){
                var peer=snapshot.get(n.getBlockPos().relative(side));
                if(peer!=null && n.point.links().contains(peer.step.node.point))mask|=1<<side.ordinal();
            }
            send(p,n,CUE,(kind<<4)|sample.step.depth);
            if(metered)send(p,n,LOAD,Math.min(254,n.point.through));
            send(p,n,LINKS,mask);
            send(p,n,DETAIL,(why.ordinal()<<4)|sample.status.ordinal());
        }
        p.playNotifySound(SoundEvents.NOTE_BLOCK_CHIME.value(),SoundSource.BLOCKS,.38f,first==null?1.45f:.72f);
        String message;
        if(first!=null)message="Красный крест · "+first.reason.hint;
        else if(!metered)message="Свои контакты · без общих показаний";
        else if(root.circuit.shortfall>0)message="Не хватает "+root.circuit.shortfall+" FE/т · проверь оранжевые отметки";
        else if(root.face()==PowerNode.Face.DARK && root.circuit.consumed==0)message="Линия · "+root.diagnosis();
        else message="Мультиметр · "+root.point.through+" FE/т · замер на 5 с";
        p.displayClientMessage(Component.literal(message),true);
    }
}
