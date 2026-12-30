package frostdeath;

import static frostdeath.Blocking.*;
import static java.lang.Math.*;

/** The instant a new visitor interrupts, gameplay may proceed. The visual
 * mechanic finishes the small physical contact instead of snapping shut. */
record PitStop(int catchAt,int up,int down,int latch,int stroke1,int stroke2,int stroke3){
    static final PitStop TUNE=new PitStop(7,33,192,218,57,78,107);
    static final PitStop ADJUST=new PitStop(6,23,126,148,37,60,93);
    static final PitStop STOW=new PitStop(-1,0,14,32,-1,-1,-1);
    static PitStop of(Scene s){
        return switch(s){case ADJUST,LOWER_FAST,PACK_FAST->ADJUST;case TUNE,LOWER_SLOW,PACK_SLOW->TUNE;case STOW->STOW;default->null;};
    }
    double open(double t){return hold(catchAt,up,down,latch,t);}
    double tool(double t){
        if(this==STOW)return 1-ease(0,10,t);
        return this==TUNE?hold(29,49,139,160,t):hold(12,31,108,124,t);
    }
    double carry(double t){
        if(this==STOW)return 1-ease(9,16,t);
        return this==TUNE?hold(8,24,164,179,t):hold(0,12,126,142,t);
    }
    double edge(double t){
        if(this==STOW)return hold(4,14,32,41,t);
        return this==TUNE?hold(0,7,33,45,t)+hold(180,192,218,231,t):hold(0,6,23,33,t)+hold(112,126,148,157,t);
    }
    double brace(double t){
        if(this==STOW)return 1-ease(5,14,t);
        return this==TUNE?hold(27,44,147,168,t):hold(14,32,104,121,t);
    }
    double swivel(double t){
        if(this==STOW)return -24;
        return -24 + 49*(hold(stroke1-6,stroke1,stroke1+3,stroke1+12,t)+
            hold(stroke2-6,stroke2,stroke2+3,stroke2+12,t)+hold(stroke3-6,stroke3,stroke3+4,stroke3+12,t));
    }
    // Turn the actual current motion back towards neutral. A universal
    // "fully open" pose puts a wrench into an empty hand and jumps the elbow.
    static boolean finishing(Scene scene){
        return switch(scene){
            case STOW,LOWER_SLOW,LOWER_FAST,PACK_SLOW,PACK_FAST -> true;
            default -> false;
        };
    }
    static double phase(Scene scene,double age){
        return switch(scene){
            case LOWER_SLOW,LOWER_FAST -> clamp(scene.duration-age,0.,scene.duration);
            case PACK_SLOW -> min(Scene.TUNE.duration,Scene.TUNE.duration-1.5*(scene.duration-age));
            case PACK_FAST -> min(Scene.ADJUST.duration,Scene.ADJUST.duration-1.5*(scene.duration-age));
            default -> age;
        };
    }
    static Path interrupt(Path current,long now){
        var run=of(current.task());
        if(run==null||finishing(current.task()))return null;
        long age=now-current.time()-current.travel();
        if(age<=0||age>=current.task().duration)return null;
        Scene end;
        long offset;
        if(age<=(run==TUNE?49:31)){
            end=run==TUNE?Scene.LOWER_SLOW:Scene.LOWER_FAST;
            offset=end.duration-age;
        }else if(age>=(run==TUNE?139:108)){
            end=run==TUNE?Scene.PACK_SLOW:Scene.PACK_FAST;
            offset=end.duration-round((current.task().duration-age)/1.5);
        }else{
            // The socket is seated. Remove it along its own axis first.
            end=Scene.STOW;offset=0;
        }
        return new Path(end,now-offset,MECHANIC,(float)end.yaw);
    }
}
