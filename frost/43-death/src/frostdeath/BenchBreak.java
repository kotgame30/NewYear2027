package frostdeath;

import net.minecraft.world.phys.Vec3;
import static frostdeath.Blocking.*;
import static java.lang.Math.*;

/** Positions of the physical sixth bottle. Its owner is either the case,
 * the mechanic's hand or the desk. No item or persistent inventory exists. */
final class BenchBreak {
    private BenchBreak(){}
    static final Vec3 CARRIER=new Vec3(.738,1.039,-.150);
    static Vec3 cradle(int i){
        return CARRIER.add((i%3-1)*.102,.013,(i/3-.5)*.102);
    }
    static final Vec3 CASE=cradle(0);
    static final Vec3 GLASS=new Vec3(.533,1.040,-.333);
    static final Vec3 KEYS=new Vec3(.821,1.04,-.405);
    static final Vec3 CAP=new Vec3(.039,1.041,-.454);
    static final int CATCH=26,OPEN=50,DOWN=128;
    static Vec3 chair(double amount){return new Vec3(-3.158+amount*.238,0,-2.871+amount*.29);}
    static double yaw(double amount){return 9-22*amount;}
    static double seat(Scene scene,double age){
        if(scene==Scene.TUCK)return Math.max(0,34-age);
        if(scene==Scene.PUSH_IN)return 81+1.3*age;
        return scene==Scene.SEAT?age:-1;
    }
    static boolean active(Scene scene){
        return scene==Scene.DRINK||finishing(scene);
    }
    static boolean finishing(Scene scene){return scene==Scene.SHELVE||scene==Scene.RETURN_GLASS;}
    static final double SPEED=50./Scene.RETURN_GLASS.duration;
    static double phase(Scene scene,double age){
        return switch(scene){
            case DRINK -> age;
            case RETURN_GLASS -> OPEN-SPEED*age;
            case SHELVE -> OPEN+SPEED*age;
            default -> -1;
        };
    }
    static double elapsed(Path path,long tick){return phase(path.task(),tick-path.time()-path.travel());}
    static boolean occupied(Path path,long tick){
        double v=elapsed(path,tick);return v>=CATCH&&v<DOWN;
    }
    static Path interrupt(Path path,long tick){
        if(path.task()==Scene.SEAT){
            double t=tick-path.time()-path.travel();
            if(t>0&&t<34)return new Path(Scene.TUCK,tick-(34-(long)t),TABLE,(float)Scene.TUCK.yaw);
            if(t>=34&&t<109){
                double rewind=max(0,t-81);
                return new Path(Scene.PUSH_IN,tick-round(rewind/1.3),TABLE,(float)Scene.PUSH_IN.yaw);
            }
        }
        double v=elapsed(path,tick);
        if(path.task()!=Scene.DRINK||v<=0||v>=150)return null;
        Scene end=v<OPEN?Scene.RETURN_GLASS:Scene.SHELVE;
        double q=v<OPEN?OPEN-v:v-OPEN;
        return new Path(end,tick-round(q/SPEED),end.at,(float)end.yaw);
    }
}
