package bench;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.entity.projectile.ThrownEnderpearl;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.level.*;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Native NeoForge protection events. The explosion is never executed in the world. */
final class Bounds {
    static void run(GlassBench b){
        var p=b.players.getFirst();
        var w=b.w;
        var gate=new BlockPos(2168,140,-2783);
        var glass=new BlockPos(2168,140,-2824);
        var step=new BlockPos(2168,104,-2726);
        var outside=new BlockPos(2183,72,-2676);
        var center=new BlockPos(2180,65,-2832);
        b.load(2183,-2676,1);
        p.setPos(2168.5,141,-2784.5);
        var face=new BlockHitResult(Vec3.atCenterOf(gate).add(0,.5,0),Direction.UP,gate,false);
        var hand=InteractionHand.MAIN_HAND;
        var bus=NeoForge.EVENT_BUS;
        for(var item:List.of(Items.WATER_BUCKET,Items.LAVA_BUCKET,Items.BUCKET,Items.FLINT_AND_STEEL,Items.FIRE_CHARGE,Items.ARMOR_STAND,Items.ITEM_FRAME)){
            p.setItemInHand(hand,new ItemStack(item));
            var event=new PlayerInteractEvent.RightClickBlock(p,hand,gate,face);
            bus.post(event);
            b.check(event.isCanceled(),"entry rejects "+item);
        }
        p.setItemInHand(hand,new ItemStack(Items.STONE));
        for(var pos:List.of(gate.above(),glass.above(),step.above(),center,outside)){
            var place=new BlockEvent.EntityPlaceEvent(BlockSnapshot.create(w.dimension(),w,pos),w.getBlockState(pos.below()),p);
            bus.post(place);
            b.check(place.isCanceled()!=pos.equals(outside),"scoped placement "+pos);
        }
        var original=w.getBlockState(gate.above());
        b.check(original.isAir(),"entry target starts empty");
        p.gameMode.useItemOn(p,w,p.getItemInHand(hand),hand,face);
        b.check(w.getBlockState(gate.above())==original,"direct server place left floor clear");
        var boom=new Explosion(w,p,2168.5,140,-2824.5,3f,false,Explosion.BlockInteraction.DESTROY);
        boom.getToBlow().addAll(List.of(gate,glass,step,center,outside));
        bus.post(new ExplosionEvent.Detonate(w,boom,new ArrayList<>()));
        b.check(boom.getToBlow().equals(List.of(outside)),"blast excludes glass, approach, gate, arena only");
        for(boolean inbound:new boolean[]{false,true}){
            var origin=inbound?outside:gate;
            var target=Vec3.atCenterOf(inbound?center:outside);
            p.setPos(origin.getX()+.5,origin.getY()+1,origin.getZ()+.5);
            var pearl=new ThrownEnderpearl(w,p);
            var impact=new BlockHitResult(target,Direction.UP,BlockPos.containing(target),false);
            var teleport=new EntityTeleportEvent.EnderPearl(p,target.x,target.y,target.z,pearl,5,impact);
            bus.post(teleport);
            b.check(teleport.isCanceled(),"pearl boundary inbound="+inbound);
            var chorus=new EntityTeleportEvent.ChorusFruit(p,target.x,target.y,target.z);
            bus.post(chorus);
            b.check(chorus.isCanceled(),"chorus boundary inbound="+inbound);
        }
        var ordinary=new EntityTeleportEvent.ChorusFruit(p,2186.5,73,-2676.5);
        bus.post(ordinary);
        b.check(!ordinary.isCanceled(),"ordinary terrain remains outside protection");
        b.stores();
    }
}
