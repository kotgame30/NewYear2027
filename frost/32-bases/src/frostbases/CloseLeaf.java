package frostbases;

import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** A moved panel may be in front of air or someone else's block. Do not send a fake
 * vanilla hit against either one. This request can only close one already-open gate.
 * The point is local to the root, never an authorization or an arbitrary use packet. */
public record CloseLeaf(BlockPos root,long opened,float progress,float x,float y,float z)
        implements CustomPacketPayload {
    private static final Type<CloseLeaf> TYPE = new Type<>(FrostBases.key("close_leaf"));
    private static final StreamCodec<io.netty.buffer.ByteBuf,CloseLeaf> CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC,CloseLeaf::root,ByteBufCodecs.VAR_LONG,CloseLeaf::opened,
        ByteBufCodecs.FLOAT,CloseLeaf::progress,ByteBufCodecs.FLOAT,CloseLeaf::x,
        ByteBufCodecs.FLOAT,CloseLeaf::y,ByteBufCodecs.FLOAT,CloseLeaf::z,CloseLeaf::new);
    @Override public Type<CloseLeaf> type() { return TYPE; }
    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE,CODEC,(value,context)->{
            if (context.player() instanceof ServerPlayer player) value.apply(player);
        });
    }
    public static boolean accepts(Player p) {
        var item=p.getMainHandItem();
        return p.isAlive() && !p.isSpectator() && !p.isUsingItem() && !p.isShiftKeyDown() &&
            !(item.getItem() instanceof FieldTools) && p.containerMenu==p.inventoryMenu &&
            p.containerMenu.getCarried().isEmpty();
    }
    public static CloseLeaf from(GateTravel.Hit hit) {
        var n=hit.node();
        Vec3 pos=hit.point().subtract(Vec3.atLowerCornerOf(n.getBlockPos()));
        return new CloseLeaf(n.getBlockPos(),n.openingTick(),hit.progress(),(float)pos.x,(float)pos.y,(float)pos.z);
    }
    private void apply(ServerPlayer p) {
        if (!accepts(p) || !(progress>=0 && progress<=1 && Math.abs(x)<4 && Math.abs(y)<3 && Math.abs(z)<4)) return;
        var level=p.serverLevel();
        var service=ShelterService.forLevel(level);
        Vec3 eye=p.getEyePosition(),target=Vec3.atLowerCornerOf(root).add(x,y,z),delta=target.subtract(eye);
        double reach=Math.min(Rules.REACH.get(),p.blockInteractionRange()+.25);
        if (service==null || !service.player(p) || delta.lengthSqr()>reach*reach ||
                !level.getWorldBorder().isWithinBounds(root) || !level.hasChunkAt(root) ||
                !(level.getBlockEntity(root) instanceof PowerNode n) || !n.type().door() ||
                !n.access.isOpen() || n.access.closing() || opened!=n.openingTick() ||
                !n.access.live() || !n.access.invited(p)) return;
        // Allow network delay while a leaf moves. A parked door cannot be used at
        // a former position. A late click cannot re-open it or affect a new cycle.
        long elapsed=level.getGameTime()-opened;
        double flight=progress*GateBlock.duration(n.type());
        if (elapsed<0 || flight>elapsed+4 || progress<.999f && elapsed>flight+12) return;
        var hit=GateTravel.trace(n,progress,eye,target.add(delta.normalize().scale(.12)));
        if (hit==null || hit.point().distanceToSqr(target)>.033) return;
        var stop=level.clip(new ClipContext(eye,hit.point(),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
        if (stop.getType()==HitResult.Type.BLOCK && GateBlock.root(level,stop.getBlockPos())!=n &&
            eye.distanceTo(stop.getLocation())+.015<hit.distance()) return;
        if (ProjectileUtil.getEntityHitResult(p,eye,hit.point(),new AABB(eye,hit.point()).inflate(.25),
            e->e.isPickable() && !e.isSpectator(),hit.distance()*hit.distance())!=null) return;
        n.access.set(false,false);
    }
}
