package fw.lynx;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/** Keep night visitors from piling onto a telegraphed boss attack. A monster
 * can still defend itself. No spawning, despawning, invulnerability, movement
 * overrides, saved tags or equipment changes. The patrols are a separate AI. */
final class Court {
    private static final AABB AREA=new AABB(Arena.X-27,Arena.Y-2,Arena.Z-22,
                                           Arena.X+28,Arena.Y+9,Arena.Z+23);
    private Court(){}

    private static boolean quiet(Monster m){
        return m.getType().getCategory()==MobCategory.MONSTER && !(m instanceof NeutralMob)
            && !m.isNoAi() && !m.hasCustomName() && !m.isPassenger() && !m.isVehicle()
            && m.getLastHurtByMob()==null && m.isAlive() && Watch.reserved(m.blockPosition());
    }
    private static boolean lit(ServerLevel level){
        var boss=Watch.active;
        return boss!=null&&boss.level()==level&&boss.isAlive()&&!boss.isRemoved()
            && Watch.journal!=null&&!Watch.journal.finished();
    }

    static void register(){net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(Court::target);}
    private static void target(LivingChangeTargetEvent e){
        if(Watch.active==null || !(e.getNewAboutToBeSetTarget() instanceof ServerPlayer player)
            || !(e.getEntity() instanceof Monster m) || player.level()!=m.level())return;
        if(lit(player.serverLevel())&&Watch.eligible(player)&&quiet(m))e.setCanceled(true);
    }

    static void clearLane(ServerLevel world,boolean opening){
        long now=world.getGameTime();
        if(!opening&&now%5!=0)return;
        if(!lit(world)||world.players().stream().noneMatch(Watch::eligible))return;
        for(var m:world.getEntitiesOfClass(Monster.class,AREA,Court::quiet)){
            // Includes an existing target from just before entry through E1.
            if(m.getTarget() instanceof ServerPlayer p&&Watch.eligible(p)){
                m.setTarget(null);
                m.getNavigation().stop();
            }
            if(m.getTarget()!=null||(!opening&&now%40!=0))continue;
            double x=m.getX()-(Arena.X+.5),z=m.getZ()-(Arena.Z+.5);
            // Walk out of the attack lane to the nearest side of the court.
            // Use each creature's own pathfinder, including its collision rules.
            if(Math.abs(x)>=18||Math.abs(z)>=15)continue;
            if(18-Math.abs(x)<15-Math.abs(z))x=Math.copySign(19,x);
            else z=Math.copySign(16,z);
            m.getNavigation().moveTo(Arena.X+.5+x,Arena.Y,Arena.Z+.5+z,.92);
        }
    }
}
