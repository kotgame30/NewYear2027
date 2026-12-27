package fw.theatre;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.InteractionHand;
import static fw.theatre.Pilot.*;
import static fw.theatre.SnowPlay.at;

/** Independent Survival player #2, sharing only the leader's itinerary, objective flags and lift calls. */
final class Duet {
    private static Bot partner;
    private static int trail,stalled,melee,knot,entered,attempts;
    private static Vec3 prev=Vec3.ZERO;
    private static boolean exited;
    static void start(BlockPos start)throws Exception{
        if(!run.startsWith("party"))return;
        partner=spawn(1,start.west());
        log("partner "+partner.getId()+" "+partner.gameMode.getGameModeForPlayer()+" "+partner.position());
    }
    static boolean waitForPartner(){
        if(partner==null)return false;
        if(t%500==0)log("partner idx="+trail+" hp="+partner.getHealth()+" pos="+partner.position()+" swings="+melee+" knots="+knot);
        if(ride>0||Theatre.fight!=null&&!Theatre.fight.ending())return false;
        if(current().id().equals("out")&&SnowPlay.done("victory"))return !exited;
        if(task.equals("lift"))return partner.position().distanceToSqr(Vec3.atBottomCenterOf(at(24,3,56)))>.069;
        return idx-trail>4;
    }
    static boolean ready(){
        return partner==null || exited&&entered>0&&attempts>0&&knot>0&&trail>=route.size()-1;
    }
    static int prefer(){return p==partner?1:0;}
    static void cut(){if(p==partner)knot++;}
    static void tick(){
        if(partner==null||ended)return;
        var lead=p;
        p=partner;
        var where=previous;int parked=stuck,start=attacks;
        previous=prev;stuck=stalled;
        try{
            if(!p.isAlive()){death++;exit(false,"partner died "+p.position());return;}
            if(p.invulnerableTime>0)--p.invulnerableTime;
            p.doTick();w.getChunkSource().move(p);
            if(t<45||exited){stop();return;}
            if(Theatre.inHall(p))entered++;
            if(ride>0){stop();trail=idx+1;return;}
            if(Theatre.fight!=null&&Theatre.inHall(p)&&!Theatre.fight.ending()){
                // Follow the centre stair through the seats before joining combat.
                if(p.getY()<=-30.7&&p.getZ()<=Theatre.ORIGIN.z+13.8){
                    // Do not wait, unguarded, for the first visitor to cross the exact centre cell.
                    // A second player can already reach knots from the front of the stage.
                    trail=idx;
                    if(finalBattle()){attempts+=attacks-start;return;}
                }else{
                    var f=Theatre.fight;
                    if(evade(f))return;
                    for(int i=0;i<2;i++)if(f.ai.doll(i).warning()&&f.ai.doll(i).impactTick()-f.ai.doll(i).age()<10){
                        guard(f.doll[i]);stop();return;
                    }
                }
            }
            if(fight())return;
            if(p.getInventory().selected==1){
                if(p.isUsingItem())return;
                p.getInventory().selected=0;food++;
            }
            p.stopUsingItem();
            if((p.getFoodData().getFoodLevel()<=15||p.getFoodData().getFoodLevel()<20&&p.getHealth()<17)&&!p.getInventory().getItem(1).isEmpty()){
                stop();p.getInventory().selected=1;p.startUsingItem(InteractionHand.MAIN_HAND);return;
            }
            if(task.equals("lift")){
                if(approach(Vec3.atBottomCenterOf(at(24,3,56)),.22,false))stop();
                return;
            }
            if(current().id().equals("out")&&SnowPlay.done("victory")&&idx-trail<=1){
                if(!approach(Vec3.atBottomCenterOf(at(120,-31,64)),.45,false))return;
                int save=commandAt;
                stop();use(at(122,-30,66));commandAt=save;
                if(p.getY()>66){
                    trail=idx;exited=true;
                    log("partner exit idx="+trail+" t="+t+" hall="+entered+" swings="+melee+" bossSwings="+attempts+" cutAttempts="+knot+" hp="+p.getHealth());
                }
                return;
            }
            while(trail<idx){
                var pos=Vec3.atBottomCenterOf(route.get(trail).pos());
                if(!approach(pos,.55,false))return;
                trail++;
            }
            if(p.position().distanceToSqr(lead.position())>4.0){
                if(!approach(lead.position(),1.37,false))return;
            }
            stop();
        }finally{
            melee+=attacks-start;prev=previous;stalled=stuck;
            previous=where;stuck=parked;p=lead;
        }
    }
}
