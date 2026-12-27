package lynx.qa;

import java.util.*;
import net.minecraft.client.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.GameType;

/** Render the two editions against the same floor and light. These client-
 * side inspection models never enter a save, combat AI or campaign progress. */
final class Cast {
    int t,index;
    LivingEntity model;
    final Carried hand=new Carried();
    final String[] kinds={"snow_hound","watchman","ice","moth","toad","lamplighter","watchman_chief","toad_chief"};
    @SuppressWarnings("unchecked")
    static <T> boolean field(Entity e,String k,T val){
        try{
            var f=e.getClass().getDeclaredField(k);f.setAccessible(true);
            e.getEntityData().set((EntityDataAccessor<T>)f.get(null),val);return true;
        }catch(NoSuchFieldException known){return false;}
        catch(Exception ex){throw new IllegalStateException(ex);}
    }
    void tick(Minecraft m){
        var srv=m.getSingleplayerServer();
        if(t++==0){
            m.options.hideGui=true;
            srv.execute(()->{
                var a=srv.getPlayerList().getPlayers().getFirst();
                a.setGameMode(GameType.SPECTATOR);
                srv.overworld().setDayTime(11120);
                a.teleportTo(srv.overworld(),4105.5,72.11,-80.75,180,4);
            });
        }
        if(t<115||m.screen!=null)return;
        if(index==kinds.length){hand.report();System.out.println("LYS DONE");m.stop();return;}
        String name=kinds[index];String base=name.replace("_chief","");
        int frame=(t-115)%60;boolean boss=base.equals("lamplighter");
        if(frame==0){
            String key=(boss?"frostlynx:":"frostlynxlab:")+base;
            model=(LivingEntity)BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(key)).create(m.level);
            if(name.endsWith("_chief")&&!field(model,"LEAD",true)){index=kinds.length;return;}
            model.setId(-8150-index);
            model.moveTo(4105.5,72,-84.5,0,0);
            model.setNoGravity(true);
            model.setYBodyRot(0);model.setYHeadRot(0);
            if(base.equals("moth"))field(model,"CLIP","hover");
            m.level.addEntity(model);
        }
        if(model==null)return;
        float yaw=frame<25?0:frame<46?56:101;
        if(boss)field(model,"FACING",yaw);
        if(name.equals("watchman_chief")){
            if(frame==32){field(model,"CLIP","ward");field(model,"FRAME",33f);}
            if(frame==45){field(model,"CLIP","idle");field(model,"FRAME",-1f);}
        }
        model.setYRot(yaw);model.setYHeadRot(yaw);model.setYBodyRot(yaw);
        double radius=boss?3.81:base.equals("watchman")?2.86:base.equals("moth")?3.37:2.47;
        double height=boss?1.57:base.equals("watchman")?1.19:base.equals("moth")?1.18:.934;
        m.player.setPos(4105.5,72.13+height-m.player.getEyeHeight(),-84.5+radius);
        m.player.setYRot(180);m.player.setXRot(4);
        if(frame==20||frame==42||frame==58)Survey.frame(m,"cast-"+name+"-"+frame);
        if(frame==59){m.level.removeEntity(model.getId(),Entity.RemovalReason.DISCARDED);model=null;index++;}
    }
}
