package fw.theatre;

import java.util.*;
import net.minecraft.world.entity.LivingEntity;
import static fw.theatre.Pilot.*;

/** Optional QA-only reaction time after the first observed warning. The
 * walking route, equipment, attack cooldown, damage and regeneration are
 * unchanged. This is a fixed input delay, not artificial network latency. */
final class Response {
    static final int lag=run.contains("lag5")?5:run.contains("lag7")?7:0;
    private static final Map<String,Window> observed=new HashMap<>();
    private static final class Window {
        int start,last=-100,phase=-1;
        boolean acted;
    }
    private static final Map<String,int[]> counts=new TreeMap<>();
    private static boolean ready(String key,String kind,int frame){
        if(lag==0)return true;
        var state=observed.computeIfAbsent(key,q->new Window());
        var meter=counts.computeIfAbsent(kind,q->new int[2]);
        if(state.last+1<t||frame<state.phase){
            state.start=t;state.acted=false;meter[0]++;
        }
        state.phase=frame;state.last=t;
        if(t-state.start<lag)return false;
        if(!state.acted){state.acted=true;meter[1]++;}
        return true;
    }
    static boolean signal(LivingEntity a){
        if(lag==0)return true;
        int age;String type;
        if(a instanceof Ragling m){age=m.clipAge();type=m.activeClip();}
        else if(a instanceof StageMob m){age=m.clipAge();type=m.activeClip();}
        else if(a instanceof Threader m){age=m.clipAge();type=m.activeClip();}
        else if(a instanceof Performer m && m.impact()>0){age=m.age();type="elite"+m.part();}
        else return false;
        if(!(a instanceof Performer)&&!Set.of("claw","pounce","string_line","curtain_snap","sound_cone").contains(type))return false;
        return ready("actor"+a.getId()+"/"+type,type,age);
    }
    static boolean bird(Fight f){
        var b=f.ai.boss();
        return b.warning() && ready("boss/"+b.clip(),b.clip(),b.age());
    }
    static boolean cutting(Fight f,int i){
        var d=f.ai.doll(i);
        return d.canCut()&&ready("knot"+i,"knot"+i,0);
    }
    static boolean warning(Fight f,int i){
        var d=f.ai.doll(i);
        return d.warning()&&ready("doll"+i,"doll"+i,d.age());
    }
    static boolean punish(Fight f){
        return f.low()&&ready("low","low",0);
    }
    static void report(){
        if(lag==0)return;
        counts.forEach((role,n)->log("response "+role+" delay="+lag+" cues="+n[0]+" visible="+n[1]));
    }
}
