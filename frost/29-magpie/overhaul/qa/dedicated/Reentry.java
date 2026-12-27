package fw.theatre;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import static fw.theatre.SnowPlay.at;
import static fw.theatre.Pilot.*;

/** Targeted save/load and dropout scenarios, separate from the uninterrupted route tests. */
final class Reentry {
    private static int checkpoint;
    private static Vec3 saved;
    private static Bot witness;
    private static void test(boolean ok,String name){if(!ok)throw new IllegalStateException(name+" t="+t+" p="+p.position());log("verified "+name);}
    private static void go(BlockPos b){p.stopUsingItem();p.teleportTo(b.getX()+.5,b.getY(),b.getZ()+.5);stop();p.fallDistance=0;}
    private static boolean near(BlockPos a){return p.position().distanceToSqr(Vec3.atBottomCenterOf(a))<.35;}
    private static boolean hole(BlockPos a){return w.getBlockState(a).isAir();}
    private static int peg(){
        for(int i=0;i<7;i++){
            var s=w.getBlockState(at(40,10,4+i));
            if(s.is(Blocks.SEA_LANTERN)||s.is(Blocks.OCHRE_FROGLIGHT))return i;
        }
        throw new IllegalStateException("Missing marker");
    }
    private static void freeze(){
        w.getServer().tickRateManager().setFrozen(true);
        exit(true,"intermission");
    }
    static void step()throws Exception{
        if(run.startsWith("intermission")){
            if(t==45){
                for(String gate:List.of("jump","light1","light2","lights","masks"))SnowPlay.complete(gate);
                go(at(42,6,7));
            }
            if(t==56){
                test(peg()==6&&use(at(40,7,5))&&peg()==4,"start from opposite side");
                go(at(27,3,57));
            }
            if(t==74)test(use(at(26,4,55)),"turn lift");
            if(t==114){
                test(p.getY()<2&&p.getY()>-10,"save while moving");
                log("mid-ride position="+p.position());
                freeze();
            }
            return;
        }
        if(run.startsWith("returning")){
            if(run.contains("dial"))MotionTrace.step();
            if(t==45){
                test(SnowPlay.done("masks")&&!SnowPlay.done("guard")&&peg()==4,"puzzle and gates survived restart");
                go(at(42,6,7));
            }
            if(t==51)test(use(at(40,7,5))&&peg()==2,"negative step");
            if(t==61){
                test(use(at(40,7,9))&&peg()==3&&hole(at(40,6,7)),"open on third step");
                go(at(27,3,57));
            }
            if(t==78){
                test(hole(at(26,3,57))&&!hole(at(26,-18,57))&&w.getBlockState(at(24,2,57)).is(Blocks.WAXED_CUT_COPPER),"parked above");
                test(use(at(26,4,55)),"descend");
            }
            if(t==116){
                // The second visitor remains on the landing so that the shaft ticks during the disconnect.
                witness=spawn(1,at(29,3,57));
                saved=p.position();
                test(saved.y<2&&saved.y> -17,"disconnect between stops");
                w.removePlayerImmediately(p,Entity.RemovalReason.DISCARDED);
            }
            if(t==226){
                p=spawn(0,BlockPos.containing(saved));
                p.teleportTo(saved.x,saved.y,saved.z);
            }
            if(t==232){
                log("reconnect witness="+witness.isAlive()+" plate="+w.getBlockState(at(24,2,57))+" low="+w.getBlockState(at(26,-18,57))+" rejoined="+p.position());
                w.removePlayerImmediately(witness,Entity.RemovalReason.DISCARDED);
                test(p.getY()>=2.95&&p.getX()>at(26,3,57).getX(),"offline rider sent to safe landing");
                test(!hole(at(26,3,57))&&hole(at(26,-18,57)),"arrived with empty deck");
                go(at(27,-18,57));
            }
            if(t==246)test(use(at(26,-17,55)),"ascend");
            if(t==385){
                test(p.getY()>2.95&&hole(at(26,3,57))&&!hole(at(26,-18,57)),"back upstairs");
                // Jump into a real void beside the walk. The last room is a valid fallback.
                go(at(48,7,3));
            }
            if(t==410){
                test(p.isAlive()&&p.getY()>=2.8&&Math.abs(p.getX()-at(48,7,3).getX())>2,"fall rescue");
                SnowPlay.complete("guard");go(at(62,-18,39));
            }
            if(t==419)test(use(at(62,-17,42))&&!SnowPlay.done("rest"),"cannot save rest during fight");
            if(t>419&&checkpoint==0){
                if(t>1500)throw new IllegalStateException("rest not cleared");
                if(fight())return;
                if(!SnowPlay.done(CastTable.clearKey("rest")))return;
                if(!approach(Vec3.atBottomCenterOf(at(62,-18,39)),.41,false))return;
                stop();
                test(use(at(62,-17,42))&&SnowPlay.done("rest"),"save rest");
                checkpoint=t;
            }
            if(checkpoint>0){
                int age=t-checkpoint;
                if(age==12)go(at(65,-18,21));
                if(age==20)test(use(at(65,-17,18))&&near(at(0,68,-2)),"back to ticket office");
                if(age==25)go(at(1,68,0));
                if(age==36){
                    test(use(at(4,69,1))&&near(at(65,-18,38)),"return via checkpoint");
                    witness=spawn(1,at(0,68,-2));
                }
                if(age==44)go(at(65,-18,21));
                if(age==55){
                    var center=at(0,68,-2);
                    test(use(at(65,-17,18))&&!near(center)&&p.position().distanceToSqr(Vec3.atBottomCenterOf(center))<=8.2
                            &&!p.getBoundingBox().intersects(witness.getBoundingBox()),"occupied arrival has a separate landing");
                    w.removePlayerImmediately(witness,Entity.RemovalReason.DISCARDED);
                    exit(true,"rejoin");
                }
            }
            return;
        }
        if(run.startsWith("aftershow")){
            if(t==45){
                test(SnowPlay.done("victory")&&SnowPlay.done("rest")&&SnowPlay.allowed(),"victory and checkpoint persisted");
                int round=run.startsWith("aftershowsecond")?2:1;
                test(fw.trials.Returns.round(w,fw.trials.Dungeon.THEATRE)==round,"no early repeat, round "+round);
                go(Theatre.SITE);
            }
            if(t==180){
                test(Theatre.fight==null&&SnowPlay.done("victory")&&hole(at(117,-31,64)),"no second boss or exit lock");
                exit(true,"reload");
            }
        }
        if(t>600)exit(false,"recovery timeout");
    }
}
