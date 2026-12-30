package fw.aware;

import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

@EventBusSubscriber(modid="frosteye",value=Dist.CLIENT)
public final class Indicator {
    static final Map<Integer,Sight> eyes=new LinkedHashMap<>();
    static final SoundEvent cue=SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("frosteye","detected"));
    static long sounded=-100;
    static final class Sight{
        long start,last;
        int state;
        float angle,from,priorLane,lane;
        double movedAt=-1;
        float bearing(float elapsed){
            return from+Mth.wrapDegrees(angle-from)*ease(elapsed/2.5f);
        }
        float laneAt(int target,double t){
            if(movedAt<0){priorLane=lane=target;movedAt=t;}
            float value=Mth.lerp(ease((float)((t-movedAt)/3)),priorLane,lane);
            if(lane!=target){priorLane=value;lane=target;movedAt=t;}
            return value;
        }
    }
    static void update(Awareness.Eye e,long t){
        Sight s=eyes.get(e.mob());
        boolean fresh=s==null||e.stage()==0&&(s.state!=0||e.ticks()==0);
        if(fresh){s=new Sight();eyes.put(e.mob(),s);}
        s.from=fresh?e.bearing():s.bearing(t-s.last);
        s.angle=e.bearing();
        s.start=t-e.ticks();s.last=t;s.state=e.stage();
    }
    static void receive(Awareness.Eye e){
        Minecraft mc=Minecraft.getInstance();if(mc.level==null)return;
        long t=mc.level.getGameTime();
        if(mc.player==null||!mc.player.isAlive()||mc.player.isSpectator())return;
        update(e,t);
        if(e.stage()==1&&t-sounded>=8){sounded=t;mc.getSoundManager().play(SimpleSoundInstance.forUI(cue,1,.62f));}
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload e){if(e.getLevel().isClientSide()){eyes.clear();sounded=-100;}}
    static float ease(float x){x=Mth.clamp(x,0,1);return x*x*(3-2*x);}
    static int tint(int c,float a){return (Mth.clamp(Math.round(a*255),1,255)<<24)|(c&0xffffff);}
    @SubscribeEvent public static void draw(RenderGuiEvent.Post event){
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null||mc.player==null||eyes.isEmpty())return;
        float sub=mc.getTimer().getGameTimeDeltaPartialTick(false);
        long now=mc.level.getGameTime();
        if(mc.player.isSpectator()||!mc.player.isAlive()){eyes.clear();return;}
        if(!mc.options.hideGui)drawEyes(event.getGuiGraphics(),now,sub,mc.gameRenderer.getMainCamera().getYRot());
        else expire(now);
    }
    static void expire(long now){
        eyes.values().removeIf(s->now-s.last>(s.state==0?12:s.state==1?13:6));
    }
    static final Comparator<Sight> ORDER=Comparator.<Sight>comparingInt(s->-s.state).thenComparingLong(s->s.start);
    static void drawEyes(GuiGraphics g,long now,float sub,float yaw){
        expire(now);
        List<Sight> sorted=new ArrayList<>(eyes.values());
        if(sorted.size()>1)sorted.sort(ORDER);
        int n=0;
        float[] bearings=new float[4];
        int[] lanes=new int[4];
        for(Sight s:sorted){
            if(n>=4)break;
            float elapsed=now-s.last+sub;
            // Do not advance the eye to orange/red after the player has already escaped.
            float age=(s.state<0?s.last-s.start:now-s.start+sub);
            float progress=s.state==1?1:ease(age/Awareness.TIME);
            float fade=s.state==1?1-ease((elapsed-5)/8):
                ease(age/3)*(s.state<0?1-ease(elapsed/6):1-ease((elapsed-8)/4));
            if(fade<.018)continue;
            float bearing=s.bearing(elapsed);
            int taken=0;
            for(int j=0;j<n;j++)if(Math.abs(Mth.wrapDegrees(bearings[j]-bearing))<47) taken|=1<<lanes[j];
            int lane=Integer.numberOfTrailingZeros(~taken);
            bearings[n]=bearing;lanes[n++]=lane;
            double a=Math.toRadians(bearing-yaw);
            float burst=s.state==1?1-ease(elapsed/6):0;
            double radius=33+s.laneAt(lane,now+(double)sub)*19+burst*4;
            double x=g.guiWidth()/2+Math.sin(a)*radius,y=g.guiHeight()/2-Math.cos(a)*radius;
            g.pose().pushPose();g.pose().translate(x,y,0);
            float size=.85f+.15f*fade+.18f*burst;g.pose().scale(size,size,1);
            int color=progress<.6f?Mth.lerpInt(progress/.6f,242,90):Mth.lerpInt((progress-.6f)/.4f,90,54);
            int amber=progress<.6f?Mth.lerpInt(progress/.6f,249,199):Mth.lerpInt((progress-.6f)/.4f,199,62);
            int rim=tint(0xff0000|(amber<<8)|color,fade),shadow=tint(0x0d1024,fade*.9f);
            float open=(.12f+.88f*progress)*(s.state<0?fade:1);
            for(int i=-11;i<=11;i++){
                int h=Math.round(6*open*(1-i*i/121f));
                g.fill(i,-h-1,i+1,h+3,shadow);
                g.fill(i,-h,i+1,-h+1,rim);g.fill(i,h,i+1,h+1,rim);
                if(h>=2&&Math.abs(i)<=4){
                    int r=Math.min(h-1,(int)Math.round(Math.sqrt(17-i*i)));
                    g.fill(i,-r,i+1,r+1,rim);
                    if(Math.abs(i)<=1)g.fill(i,-r+1,i+1,r,shadow);
                }
            }
            if(open>.45f)g.fill(-2,-2,0,0,tint(0xffffff,fade));
            if(progress>.7f&&s.state>=0)for(int k=-1;k<=1;k+=2)g.fill(k*13-1,0,k*13+1,1,rim);
            if(burst>0)for(int k=-1;k<=1;k+=2)g.fill(0,k*9-1,1,k*9+2,tint(0xffe6bb,burst));
            g.pose().popPose();
        }
    }
}
