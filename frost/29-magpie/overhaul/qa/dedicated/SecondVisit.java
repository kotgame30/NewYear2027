package fw.theatre;

import java.util.UUID;
import net.minecraft.world.entity.Entity;
import static fw.theatre.Pilot.*;
import static fw.theatre.SnowPlay.at;

/** Rejoin after a fatal fight in front of the western balcony. Use the same
 * Survival UUID, with a new test kit, at the beginning of the forest path.
 * As with all dedicated checks this simulates a reconnect, not the client's
 * death screen, inventory restoration, camp or walk from world spawn. */
final class SecondVisit {
    private static int first,fallen;
    private static UUID visitor;
    private static boolean back;
    private static boolean staged;
    private static void must(boolean ok,String label){
        if(!ok)throw new IllegalStateException(label);
    }
    private static void progress(){
        for(String flag:new String[]{"jump","light1","light2","lights","cast.low","cast.duo"})
            must(SnowPlay.done(flag),flag);
        for(String flag:new String[]{"cast.west","masks","guard","rest","victory"})
            must(!SnowPlay.done(flag),"too early "+flag);
    }
    static boolean step()throws Exception{
        if(back)return false;
        if(first==0){
            if(!visited.contains("low")||p.distanceToSqr(at(64,32,65).getCenter())>1.3)return false;
            progress();
            first=t;visitor=p.getUUID();
            log("revisit wait at west t="+t+" p="+p.position());
        }
        if(fallen==0){
            if(!p.isAlive()){
                must(t-first>3,"death before staging");
                progress();
                fallen=t;death++;
                log("revisit slain t="+t+" p="+p.position()+" hits="+hits+" stops="+visited.size());
                w.removePlayerImmediately(p,Entity.RemovalReason.DISCARDED);
                return true;
            }
            must(t-first<600,"no response at entrance");
            p.stopUsingItem();p.doTick();w.getChunkSource().move(p);
            if(!staged)staged=!w.getEntitiesOfClass(RoomActor.class,p.getBoundingBox().inflate(18,3,18),a->
                a.isAlive()&&a.slot!=null&&a.slot.room.id.equals("west")&&a.slot.room.contains(p)&&p.hasLineOfSight(a)).isEmpty();
            if(t==first||t%60==0)log("revisit entrance t="+t+" p="+p.position()+" staged="+staged);
            if(!staged)approach(at(64,32,69).getBottomCenter(),.1,false);
            else stop();
            return true;
        }
        if(t-fallen<240)return true;
        progress();
        var start=at(0,71,-21);
        must(w.getEntity(visitor)==null,"previous entity still loaded");
        w.getChunk(start);
        p=spawn(0,start);
        must(p.isAlive()&&p.getUUID().equals(visitor)&&w.getEntity(visitor)==p,"wrong visitor");
        visited.clear();last=t;idx=0;task="";commandAt=0;stuck=0;
        previous=p.position();
        back=true;
        log("revisit returned after "+(t-fallen)+" ticks, same UUID, new QA gear, p="+p.position());
        return true;
    }
}
