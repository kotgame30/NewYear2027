package fw.aware;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import static northatlas.ArcherySkills.*;
import static fw.aware.BowSignal.*;

@EventBusSubscriber(modid="frosteye",value=Dist.CLIENT)
public final class BowView {
    static int ranks,mode,remaining;
    record Cue(BowSignal signal,double start,double life){}
    static final List<Cue> cues=new ArrayList<>();
    private static final Map<Integer,BowSignal> shafts=new HashMap<>();
    public static boolean traced(int id){return shafts.containsKey(id);}
    static BowSignal tracer(int id){return shafts.get(id);}
    static void retire(Cue c){
        if(c.signal.kind()==NOTCH)shafts.remove(c.signal.actor(),c.signal);
    }
    static int rank(int id){return decode(ranks,id);}
    static double clock(){return SteelHud.clock();}
    static void receive(BowSignal s){
        if(s.kind()==STATE){ranks=s.actor();mode=s.mode();remaining=s.value();return;}
        if(s.kind()==DRAWING||s.kind()==SALUTE||s.kind()==LOOSE||s.kind()==PREPARE){
            BowHands.notice(s,clock());if(s.kind()!=SALUTE)return;
        }
        if(s.kind()==FIRST||s.kind()==STRING||s.kind()==CUT||s.kind()==CAUGHT)
            cues.removeIf(c->(c.signal.kind()==FIRST||c.signal.kind()==STRING)&&c.signal.actor()==s.actor());
        if(s.kind()==STRING&&s.value()<=0)return;
        int length=switch(s.kind()){
            case FIRST,STRING,SHADOW,BLOOD,WEATHER,PINNED->s.value();
            case NOTCH->s.mode()==RAIN?15:55;
            case WHISTLE->35;case SALUTE->26;default->15;
        };
        if(cues.size()>=384){
            // Preserve persistent anchors under load. A harmless glint or an old footprint can expire.
            int k=0;
            while(k<cues.size()&&(cues.get(k).signal.kind()==STRING||cues.get(k).signal.kind()==FIRST))k++;
            retire(cues.remove(k==cues.size()?0:k));
        }
        if(s.kind()==NOTCH)shafts.put(s.actor(),s);
        cues.add(new Cue(s,clock(),length));
    }
    @SubscribeEvent public static void leave(LevelEvent.Unload e){
        if(e.getLevel().isClientSide()){ranks=mode=remaining=0;cues.clear();shafts.clear();BowTrails.rims.clear();BowHands.clear();}
    }
    @SubscribeEvent public static void using(LivingEntityUseItemEvent.Tick e){
        if(ranks!=0&&e.getEntity().level().isClientSide&&e.getEntity()==Minecraft.getInstance().player&&Archery.bow(e.getItem()))
            Archery.accelerate(e,ranks,mode);
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post e){
        if(Minecraft.getInstance().level==null)return;
        double now=clock();BowHands.expire(now);cues.removeIf(c->{
            if(now-c.start<=c.life&&now>=c.start-5)return false;
            retire(c);return true;
        });
    }
}
