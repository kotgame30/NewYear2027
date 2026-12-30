package frostbases;

import java.util.function.BiConsumer;
import net.minecraft.network.protocol.game.ClientboundBlockEventPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

/** Transient mechanical index. Pointer positions and the empty-case stroke
 * are only shown to people with a close view of the face of the vault. */
public final class LockTravel {
    private static final int CUE=170;
    public static final int STEPS=12;
    private static final int EMPTY_STROKE=CUE+STEPS+1;
    private static BiConsumer<Node,Integer> display=(node,step)->{};

    public static void onDisplay(BiConsumer<Node,Integer> listener) { display=listener; }

    static void send(ShelterService service,Node n,int step) {
        show(service,n,CUE+Math.clamp(step,0,STEPS));
    }

    /** Test the loose installation. Never call VaultActions or advertise
     * an OPEN node. The fixed springs move even before the lock is bound. */
    static void test(ShelterService service,ServerPlayer p,Node n,Base expected){
        if(n.core() || !service.live(p,n,expected) || !YardPractice.owns(p,n.installer()) ||
                !p.mayBuild() || !p.containerMenu.getCarried().isEmpty() ||
                n.display()!=Node.Display.NORMAL || expected!=null && (expected.detached() ||
                expected.vault()!=null || !expected.owner().equals(p.getUUID()) ||
                expected.disabled() || expected.switchedOff()))return;
        for(var pos:Assembly.cells(n)){
            if(!service.mayWire(p,pos) || service.store.at(pos)!=expected)return;
        }
        var front=Vec3.atLowerCornerOf(n.facing().getNormal());
        if(p.getEyePosition().subtract(Vec3.atCenterOf(n.getBlockPos())).dot(front)<.35){
            ShelterService.hint(p,"Подойди к сейфу со стороны маховика.");
            return;
        }
        if(!n.tryStroke())return;
        show(service,n,EMPTY_STROKE);
        ShelterService.signal(n,EquipmentSeries.Signal.LATCH);
        ShelterService.hint(p,expected==null?"Пробный ход. Для хранения поставь сейф в границах своего дома.":
            "Пробный ход. Для хранения выбери «Закрепить сейф».");
    }

    private static void show(ShelterService service,Node n,int event){
        if (n.isRemoved() || !(n.getLevel() instanceof ServerLevel level) || n.core() ||
                !level.hasChunkAt(n.getBlockPos()) || level.getBlockEntity(n.getBlockPos())!=n) return;
        var front=Vec3.atLowerCornerOf(n.facing().getNormal());
        var centre=Vec3.atCenterOf(n.getBlockPos());
        var packet=new ClientboundBlockEventPacket(n.getBlockPos(),n.getBlockState().getBlock(),
                event,0);
        for (var player:level.players()) {
            var eye=player.getEyePosition();
            if (eye.distanceToSqr(centre)>64 || eye.subtract(centre).dot(front)<.35 ||
                    !service.near(player,n)) continue;
            player.connection.send(packet);
        }
    }

    static boolean event(BlockEntity be,int id) {
        if (id<CUE || id>EMPTY_STROKE || !(be instanceof Node n) || n.isRemoved() ||
                n.core() || n.getLevel()==null || !n.getLevel().isClientSide) return false;
        if(id==EMPTY_STROKE)n.tryStroke();
        else {
            // The very same visibility-filtered event moves the wheel and clicks one tooth.
            // No public sound packet, no feedback for a guess or an animation reset.
            if(id>CUE)n.getLevel().playLocalSound(n.getBlockPos(),DeviceSound.event(n.series(),
                EquipmentSeries.Signal.SAFE_DIAL),net.minecraft.sounds.SoundSource.BLOCKS,.56f,1f,false);
            display.accept(n,id-CUE);
        }
        return true;
    }

    private LockTravel() {}
}
