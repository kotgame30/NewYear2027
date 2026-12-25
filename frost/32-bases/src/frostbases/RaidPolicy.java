package frostbases;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.properties.ChestType;

/** Stable server contract for machinery and skills. No query returns owner IDs or a map of bases. */
public final class RaidPolicy {
    public enum Action { READ_CONTROLLER, DEPOSIT, WITHDRAW, CONFIGURE, BREACH }

    private RaidPolicy() {}

    /** Check source AND destination each time. Anchored devices never ride a moving structure. */
    public static boolean canMove(Level world, BlockPos from, BlockPos to) {
        return !held(world, from) && !held(world, to) && !machine(world, from) && !machine(world, to);
    }
    static boolean machine(Level world, BlockPos pos) {
        if (!world.hasChunkAt(pos)) return false;
        var block = world.getBlockState(pos).getBlock();
        return block instanceof PowerBlock || block instanceof PowerFoot || block instanceof GateLeaf || block instanceof Fort.Armour;
    }
    /** True only where an ordinary interaction would be frozen. Does not consult FE or core health. */
    public static boolean frozen(Level world, BlockPos pos) {
        ShelterService s = ShelterService.forLevel(world);
        if (s == null) return false;
        Base b = s.store.at(pos);
        return b != null && !s.online(b);
    }
    public static boolean held(Level world, BlockPos pos) {
        ShelterService s = ShelterService.forLevel(world);
        if (s == null) return false;
        Base b = s.store.at(pos);
        return b != null && (b.anchor(pos) || !s.online(b));
    }

    /** Includes the far half of a double chest across a boundary. No chunk loading. */
    /** Hoppers may reach the two restricted factory handlers only. Never
     * relax the general machine boundary for drops, portable storage,
     * contraption assembly, breaking, other faces or adjacent containers. */
    public static boolean blockedHopperFace(Level world,BlockPos pos,Direction face){
        if(!closedInventory(world,pos))return false;
        if(face.getAxis()!=Direction.Axis.Y || !(world instanceof ServerLevel w) ||
            !w.getServer().isSameThread() || !w.hasChunkAt(pos) || held(w,pos))return true;
        return !(w.getBlockEntity(pos) instanceof PowerNode n && n.type()==PowerType.FABRICATOR
            && n.plant.automate && n.plant.open());
    }
    public static boolean closedInventory(Level world, BlockPos pos) {
        if (!(world instanceof ServerLevel w) || ShelterService.forLevel(world) == null) return false;
        if (!w.getServer().isSameThread() || !w.hasChunkAt(pos) || held(w, pos)) return true;
        var state = w.getBlockState(pos);
        if (state.getBlock() instanceof Equipment || state.getBlock() instanceof Assembly ||
            state.getBlock() instanceof PowerBlock || state.getBlock() instanceof PowerFoot || state.getBlock() instanceof GateLeaf) return true;
        return state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE &&
            held(w, pos.relative(ChestBlock.getConnectedDirection(state)));
    }

    /** UI/adapters may ask, but this grants no transferable permit. Re-check on commit. */
    public static boolean permits(ServerPlayer player, BlockPos pos, Action action) {
        ServerLevel w = player.serverLevel();
        ShelterService s = ShelterService.forLevel(w);
        if (s == null || !w.getServer().isSameThread() || !w.hasChunkAt(pos) ) return false;
        Node n = Assembly.resolve(w, pos);
        if (n == null) return false;
        return allows(s, player, n, s.store.at(pos), action);
    }

    static boolean allows(ShelterService s, ServerPlayer p, Node n, Base b, Action action) {
        if (b == null || !s.live(p, n, b) || !b.matches(n) || !s.online(b)) return false;
        UUID who = p.getUUID();
        if (b.detached()) return !n.core() && b.owner().equals(who) && action == Action.WITHDRAW;
        return switch (action) {
            case CONFIGURE -> n.core() && !b.disabled() && !b.switchedOff() && who.equals(b.owner());
            case READ_CONTROLLER -> n.core() && !b.disabled() && !b.switchedOff() && b.permit(who, n.id(), Base.Access.STATUS, s.store.now);
            case DEPOSIT -> !n.core() && b.permit(who, n.id(), Base.Access.DEPOSIT, s.store.now);
            case WITHDRAW -> !n.core() && b.permit(who, n.id(), Base.Access.WITHDRAW, s.store.now);
            case BREACH -> !n.core() && !who.equals(b.owner()) && !p.isCreative() &&
                !b.permit(who, n.id(), Base.Access.WITHDRAW, s.store.now) && b.vault().budget(s.store.now) > 0;
        };
    }
}
