package d03;

import java.util.Locale;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;

/** Read-only server telemetry. A prize stack must not be counted as negative consumption. */
final class Measures {
    int a0=-1,s0=-1;
    volatile int apples,steaks,blocked,hits;
    volatile float lost;
    void read(ServerPlayer p){
        int a=p.getStats().getValue(Stats.ITEM_USED.get(Items.GOLDEN_APPLE));
        int s=p.getStats().getValue(Stats.ITEM_USED.get(Items.COOKED_BEEF));
        if(a0<0){a0=a;s0=s;}
        apples=a-a0;steaks=s-s0;
    }
    void hit(LivingDamageEvent.Post e){
        if(!(e.getEntity() instanceof ServerPlayer p)||p instanceof Partner.Scout)return;
        if(e.getNewDamage()<=0)return;
        var source=e.getSource().getEntity();
        hits++;lost+=e.getNewDamage();
        System.out.printf(Locale.US,"D03 HURT tick=%d src=%s raw=%.3f net=%.3f%n",p.level().getGameTime(),
            source==null?e.getSource().getMsgId():BuiltInRegistries.ENTITY_TYPE.getKey(source.getType()),e.getOriginalDamage(),e.getNewDamage());
    }
    void block(LivingShieldBlockEvent e){
        if(e.getEntity() instanceof ServerPlayer&&!(e.getEntity() instanceof Partner.Scout)&&e.getBlocked()&&e.getBlockedDamage()>0)blocked++;
    }
    String results(){
        return String.format(Locale.US," usedApples=%d usedSteaks=%d blocks=%d hits=%d damage=%.3f",apples,steaks,blocked,hits,lost);
    }
}
