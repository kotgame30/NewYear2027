package fw.aware;

import com.tacz.guns.api.event.common.GunShootEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;

@EventBusSubscriber(modid="frosteye")
public final class SmithSeal {
    static boolean blocked(ServerPlayer p,ItemStack s){
        int i=NorthArms.id(s);return i>0&&!NorthArms.usable(p,s,i);
    }
    static boolean invalid(ServerPlayer p){
        if(blocked(p,p.getMainHandItem()))return true;
        return p.getOffhandItem().getItem() instanceof NorthArms.Blade&&blocked(p,p.getOffhandItem());
    }
    static void warn(ServerPlayer p){
        for(var h:java.util.List.of(p.getMainHandItem(),p.getOffhandItem())){
            int i=NorthArms.id(h);
            if(i>0&&NorthArms.stamped(p,h,i)&&NorthArms.training(p,i)==0){
                var a=NorthArms.plan(i);
                Cloak.msg(p,"Оружие спит. Изучи "+a.need()+" навыка • "+a.book().name());return;
            }
        }
        Cloak.msg(p,"Чужое или погасшее клеймо. Своё оружие можно выковать у кузнечного стола.");
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void hit(AttackEntityEvent e){
        if(e.getEntity() instanceof ServerPlayer p&&invalid(p)){e.setCanceled(true);warn(p);}
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void use(PlayerInteractEvent.RightClickItem e){
        if(e.getEntity() instanceof ServerPlayer p&&blocked(p,e.getItemStack())){e.setCanceled(true);warn(p);}
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void draw(LivingEntityUseItemEvent.Start e){
        if(e.getEntity() instanceof ServerPlayer p&&blocked(p,e.getItem()))e.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void fire(GunShootEvent e){
        if(e.getShooter() instanceof ServerPlayer p&&blocked(p,e.getGunItemStack())){e.setCanceled(true);warn(p);}
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void melee(LivingIncomingDamageEvent e){
        if(e.getSource().getDirectEntity() instanceof ServerPlayer p&&
           e.getSource().is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK)&&invalid(p))e.setCanceled(true);
    }
}
