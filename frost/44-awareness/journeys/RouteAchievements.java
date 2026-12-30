package fw.trials;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.scores.ScoreHolder;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Read-only view of the existing run controllers. No quest, loot or cooldown writes.
 * A gate being open is insufficient: each explorer must also visit the room. */
@EventBusSubscriber(modid="frosttrials")
public final class RouteAchievements {
    private static final Dungeon[] sites=Dungeon.values();
    static int stage(String hint){
        return switch(hint){
            case "II · Ложи","Склад казарм" -> 1;
            case "III · Костюмерная","Насосная" -> 2;
            case "IV · Механик","Ворот в овраге" -> 3;
            case "V · Сцена","Двор Рыси" -> 4;
            default -> 0;
        };
    }
    private static boolean near(ServerPlayer p,int x,int y,int z,int r,int dy){
        double u=p.getX()-x-.5,v=p.getZ()-z-.5;
        return u*u+v*v<=r*r&&Math.abs(p.getY()-y)<=dy;
    }
    private static boolean lit(ServerPlayer p,String key){
        var b=p.getScoreboard();var obj=b.getObjective("llglass");
        if(obj==null)return false;
        var val=b.getPlayerScoreInfo(ScoreHolder.forNameOnly(key),obj);
        return val!=null&&val.value()==1;
    }
    static int marks(ServerPlayer p,Dungeon d,int step){
        return switch(d){
            case THEATRE -> (near(p,-429,68,-3308,10,5)?1:0)|
                (step>=1&&near(p,-374,47,-3379,13,6)?2:0)|
                (step>=2&&near(p,-348,31,-3342,12,5)?4:0)|
                (step>=3&&near(p,-376,16,-3365,12,5)?8:0)|
                (step>=4&&near(p,-384,-18,-3346,15,7)?16:0)|
                (step>=4&&near(p,-326,-31,-3372,18,8)?32:0);
            case LYNX -> (near(p,3856,124,-64,10,5)?1:0)|
                (step>=1&&near(p,3830,152,-171,13,9)?2:0)|
                (step>=2&&near(p,3997,144,-198,11,6)?4:0)|
                (step>=3&&near(p,3934,77,-167,12,7)?8:0)|
                (step>=4&&near(p,4136,83,-190,13,8)?16:0)|
                (step>=4&&near(p,4105,72,-84,22,6)?32:0);
            case GLASS -> (near(p,2168,141,-2783,12,7)?1:0)|
                (near(p,2255,147,-2840,10,6)&&lit(p,"vent")?2:0)|
                (near(p,2127,103,-2848,10,6)&&lit(p,"heat")?4:0)|
                (near(p,2095,104,-2827,6,4)&&lit(p,"drain")?8:0)|
                (near(p,2258,103,-2832,9,5)&&lit(p,"solved")?16:0)|
                (near(p,2168,65,-2832,30,12)&&p.getTags().contains("aurora_arena")&&lit(p,"solved")?32:0);
        };
    }
    static void award(ServerPlayer p,Dungeon d,int bits){
        var keys=RouteKeys.KEYS[d.ordinal()];
        for(int i=0;i<keys.length;i++)if((bits&(1<<i))!=0){
            var a=p.getServer().getAdvancements().get(keys[i]);
            if(a!=null&&!p.getAdvancements().getOrStartProgress(a).isDone())p.getAdvancements().award(a,"visit");
        }
    }
    @SubscribeEvent public static void visit(PlayerTickEvent.Post e){
        if(!(e.getEntity() instanceof ServerPlayer p)||p.tickCount%5!=0||p.isFakePlayer()||p.connection==null||
            p.gameMode.getGameModeForPlayer()!=GameType.SURVIVAL||!p.isAlive()||!Returns.active(p.serverLevel()))return;
        var loop=Returns.current();
        for(var d:sites){
            var site=loop.sites.get(d);var history=loop.data.entries.get(d);
            if(site==null||history==null)continue;
            int bits=0;
            if(p.tickCount%20==0){
                var me=history.pages.get(p.getUUID());
                if(me!=null&&me.clears>0)bits=64;
            }
            if(loop.online(d)&&!p.getAbilities().flying&&!p.isFallFlying()&&!p.isPassenger()&&
               (site.inside(p.blockPosition())||near(p,d.x,d.y,d.z,12,7))){
                bits|=marks(p,d,d==Dungeon.GLASS?0:stage(site.hint(p.serverLevel())));
            }
            if(bits!=0)award(p,d,bits);
        }
    }
}
