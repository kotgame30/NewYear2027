package frostdeath;

import frostdeath.compat.SpawnWindow;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** A single short return to safety. No armour bonus follows the player to a fight or into a raid.
 * Campaign Recovery and FrostBases also read these two grace fields. Neither kit nor cooldown is changed.
 */
final class Exposure {
    private Exposure(){}
    private static final String ZONE="frost_death_recovery";
    private static final String KIT="lucky_shield", BASE="frostbases_snow_grace";
    static void respawn(ServerPlayer p,Rules rules){
        var mark=new CompoundTag();
        mark.putLong("origin",p.blockPosition().asLong());
        mark.putLong("until",p.level().getGameTime()+rules.shelterTicks());
        mark.putInt("radius",rules.shelterRadius());
        p.getPersistentData().put(ZONE,mark);
        p.displayClientMessage(Component.literal("У точки возрождения защита от боя и мороза ещё "+rules.shelterTicks()/20+
            " с. Атака, взлом или чужая добыча снимают защиту."),true);
    }
    static boolean inside(ServerPlayer p){
        var data=p.getPersistentData();
        if(!data.contains(ZONE))return false;
        var mark=data.getCompound(ZONE);
        int radius=mark.getInt("radius");
        boolean protectedHere=p.level()==p.server.overworld()&&mark.getLong("until")>p.level().getGameTime()&&
            p.position().distanceToSqr(BlockPos.of(mark.getLong("origin")).getBottomCenter())<=(double)radius*radius;
        if(!protectedHere)clear(p);
        return protectedHere;
    }
    private static void clear(ServerPlayer p){
        var data=p.getPersistentData();
        data.remove(ZONE);data.remove(KIT);data.remove(BASE);
    }
    static void commit(ServerPlayer p){
        if(!Campaign.present(p))return;
        boolean announced=p.getPersistentData().contains(ZONE);
        clear(p);
        if(p instanceof SpawnWindow window)window.frostdeath$setSpawnWindow(0);
        if(announced)p.displayClientMessage(Component.literal("Защита после возрождения снята."),true);
    }
    static void impact(LivingIncomingDamageEvent event){
        if(!(event.getEntity() instanceof ServerPlayer p)||!Campaign.present(p))return;
        var source=event.getSource();
        var attacker=source.getEntity();
        if(attacker==null&&Incident.cold(source)&&inside(p)){
            event.setCanceled(true);return;
        }
        if(attacker==p)return;
        if(attacker instanceof ServerPlayer other)commit(other);
        else if(Incident.gunner(p,source)==null)return;
        if(inside(p))event.setCanceled(true);
    }
    static void fired(Projectile shot){
        if(shot.getOwner() instanceof ServerPlayer shooter&&shooter.getPersistentData().contains(ZONE))
            commit(shooter);
    }
}
