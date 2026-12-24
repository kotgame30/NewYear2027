package frostbases;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.VanillaGameEvent;

/** A physical, vanilla picture-frame pull. The frame carries neither a key nor custom NBT.
 * Observe a successful rotation by the actual actor. Never simulate entity interaction,
 * cancel vanilla behaviour, poll entities, issue access rights, or force a chunk load. */
final class FrameLatch {
    record Setting(UUID id, int angle, ResourceLocation item) {
        void write(CompoundTag t) {
            t.putUUID("pull",id);
            t.putInt("angle",angle);
            t.putString("picture",item.toString());
        }
        static Setting read(CompoundTag t) {
            var key=ResourceLocation.tryParse(t.getString("picture"));
            return t.hasUUID("pull") && key!=null ? new Setting(t.getUUID("pull"), t.getInt("angle")&7,key) : null;
        }
    }
    private record Setup(BlockPos door,UUID lock,long until) {}
    private record Turn(UUID frame,int expected,long tick) {}
    private final Map<UUID,DoorControl> byFrame=new HashMap<>();
    private final Map<ServerPlayer,Setup> setup=new WeakHashMap<>();
    private final Map<ServerPlayer,Turn> turns=new WeakHashMap<>();

    void index(DoorControl d) {
        if (d!=null && d.pull!=null) byFrame.putIfAbsent(d.pull.id(),d);
    }
    void remove(DoorControl d) {
        if (d!=null && d.pull!=null) byFrame.remove(d.pull.id(),d);
    }
    void arm(DoorControl d,ServerPlayer p) {
        if (!d.owner(p) || !d.live() || d.isOpen()) return;
        setup.put(p,new Setup(d.node.getBlockPos(),d.identity(),p.serverLevel().getGameTime()+400));
        PhysicalPanel.hint(p,"turn_frame");
    }
    void before(ServerPlayer p,ItemFrame f) {
        turns.remove(p);
        if (f.getItem().isEmpty() || f.isRemoved()) return;
        if (!byFrame.containsKey(f.getUUID()) && !setup.containsKey(p)) return;
        turns.put(p,new Turn(f.getUUID(),(f.getRotation()+1)&7,p.serverLevel().getGameTime()));
    }
    void changed(ServerPlayer p,VanillaGameEvent event) {
        if (turns.isEmpty()) return;
        var turn=turns.get(p);
        var w=p.serverLevel();
        if (turn==null || turn.tick()!=w.getGameTime() || !(w.getEntity(turn.frame()) instanceof ItemFrame f) ||
            f.isRemoved() || f.position().distanceToSqr(event.getEventPosition())>.01 || f.getRotation()!=turn.expected()) return;
        turns.remove(p);
        if (f.getItem().isEmpty() || !p.getAbilities().mayBuild || !p.containerMenu.getCarried().isEmpty() ||
            !p.canInteractWithEntity(f,.1) || !p.hasLineOfSight(f)) return;
        var choice=setup.get(p);
        if (choice!=null && choice.until()<w.getGameTime()) { setup.remove(p); choice=null; }
        var item=BuiltInRegistries.ITEM.getKey(f.getItem().getItem());
        if (choice!=null && p.getMainHandItem().is(Items.FEATHER)) {
            var n=GateBlock.root(w,choice.door());
            if (n==null || n.type()!=PowerType.SECRET || !choice.lock().equals(n.access.identity()) ||
                    !n.access.owner(p) || !ready(p,n.access,f) || byFrame.getOrDefault(f.getUUID(),n.access)!=n.access) {
                PhysicalPanel.hint(p,"frame_range");
                return;
            }
            setup.remove(p);
            n.access.setPull(new Setting(f.getUUID(),turn.expected(),item));
            PhysicalPanel.hint(p,"frame_set");
            return;
        }
        var d=byFrame.get(f.getUUID());
        if (d==null || d.pull==null || d.pull.angle()!=turn.expected() || !d.pull.item().equals(item) ||
            !ready(p,d,f) || !d.invited(p)) return;
        d.set(true,false);
    }
    private boolean ready(ServerPlayer p,DoorControl d,ItemFrame f) {
        if (!d.live() || d.isOpen() || !d.present(p) || d.inside(p)) return false;
        var pos=d.node.getBlockPos();
        var support=f.blockPosition().relative(f.getDirection().getOpposite());
        var w=p.serverLevel();
        var store=ShelterService.forLevel(w).store;
        var base=store.at(pos);
        return pos.distToCenterSqr(f.position())<=16 && w.hasChunkAt(support) && w.hasChunkAt(f.blockPosition()) &&
            base==store.at(support) && base==store.at(f.blockPosition()) && !RaidPolicy.held(w,support) &&
            !RaidPolicy.held(w,f.blockPosition());
    }
}
