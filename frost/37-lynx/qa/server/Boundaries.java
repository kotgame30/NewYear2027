package lynx.qa;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.ThrownEnderpearl;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

/** Exercise the registered event listeners on a private server without an
 * actual blast, block edits outside the keep, or manual changes to progress. */
final class Boundaries {
    static void run(FjordTest r)throws Exception{
        var w=r.w;var a=r.player(29);
        var bus=NeoForge.EVENT_BUS;
        var gate=new BlockPos(3830,152,-171);
        r.load(3830,-171,1);
        r.load(3860,-16,1);
        r.load(4019,-164,1);
        var f=r.flags();
        var spot=Vec3.atCenterOf(gate);
        var hit=new BlockHitResult(spot,Direction.SOUTH,gate,false);
        r.move(a,3830.5,152,-159.5);
        var m=bus.post(new PlayerInteractEvent.RightClickBlock(a,InteractionHand.MAIN_HAND,gate,hit));
        r.check(m.isCanceled()&&!f.containsKey("signal"),"remote signal use ignored");
        r.move(a,3830.5,152,-167.5);
        var side=bus.post(new PlayerInteractEvent.RightClickBlock(a,InteractionHand.OFF_HAND,gate,hit));
        r.check(side.isCanceled()&&!f.containsKey("signal"),"off hand cannot activate a second time");
        for(var item:List.of(Items.WATER_BUCKET,Items.LAVA_BUCKET,Items.FLINT_AND_STEEL,Items.OAK_BOAT,Items.MINECART,
                Items.TNT,Items.ARMOR_STAND,Items.CHORUS_FRUIT,Items.ENDER_PEARL,Items.FIRE_CHARGE)){
            a.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(item));
            r.check(bus.post(new PlayerInteractEvent.RightClickItem(a,InteractionHand.MAIN_HAND)).isCanceled(),
                    "protected item "+item);
        }
        a.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.SHIELD));
        r.check(!bus.post(new PlayerInteractEvent.RightClickItem(a,InteractionHand.MAIN_HAND)).isCanceled(),"shield remains usable inside");
        var first=new BlockPos(3860,117,-16);var next=first.south();
        var explosion=new Explosion(w,a,3860,117,-16,3,false,Explosion.BlockInteraction.DESTROY);
        explosion.getToBlow().addAll(List.of(gate,first,next));
        var blocks=bus.post(new ExplosionEvent.Detonate(w,explosion,new ArrayList<>())).getAffectedBlocks();
        r.check(blocks.equals(List.of(next)),"blast stops precisely at the south boundary");
        r.check(bus.post(new EntityTeleportEvent.ChorusFruit(a,3860,117,6)).isCanceled(),"chorus inside is refused");
        r.move(a,3860.5,117,-13.5);
        a.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.OAK_BOAT));
        r.check(!bus.post(new PlayerInteractEvent.RightClickItem(a,InteractionHand.MAIN_HAND)).isCanceled(),"outside items remain usable");
        var pearl=new ThrownEnderpearl(w,a);
        r.check(bus.post(new EntityTeleportEvent.EnderPearl(a,3860.5,117,-16.5,pearl,5,hit)).isCanceled(),"pearl cannot land inside");
        r.check(!bus.post(new EntityTeleportEvent.ChorusFruit(a,3860,117,-9)).isCanceled(),"outside teleport remains usable");
        a.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
        r.click(a,4017,74,-165,4019,75,-166);
        r.check(!f.containsKey("dl_echo")&&!f.containsKey("dl_calm"),"D1 cannot be charged early");
        r.click(a,3830,152,-168,3830,152,-171);
        r.check(f.containsKey("signal"),"real contact still lights tower");
        r.done();
    }
}
