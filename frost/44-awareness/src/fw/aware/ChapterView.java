package fw.aware;

import net.minecraft.client.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;

import static fw.aware.Chapters.*;
import static fw.aware.ChapterFX.*;

/** Interpolate server cues on the client clock. One timed entry per continuous action,
 * separate entries for impacts. We never infer a successful hit from a mouse press. */
@EventBusSubscriber(modid="frosteye",value=Dist.CLIENT)
public final class ChapterView {
    static final class Cue {
        ChapterFX f;
        final double born;
        double until;
        int broken,cracked;
        final int seed;
        Cue(ChapterFX f,double now){
            this.f=f;born=now;until=now+f.duration();
            seed=f.actor()*157+f.skill()*41+(int)now*167;
        }
        double age(double t){return Math.max(0,t-born);}
        double u(double t){return SteelPaint.sat(age(t)/Math.max(1,until-born));}
        double a(double t,double rise,double fall){return SteelPaint.ease(age(t)/rise)*SteelPaint.ease((until-t)/fall);}
    }
    static final ArrayList<Cue> cues=new ArrayList<>(96);
    static int keys,listen;static long sent;static boolean atBench;
    static float lens;
    static int tone(int id){
        var b=owner(id);
        return b==null?0xffe6aa:switch(b.number()){
            case 1->0x91ffc1;case 2,14->0xffbf68;case 3->0x7ceaff;case 4->0xccf665;
            case 5->0x9edbff;case 6->0xff7850;case 7->0xe5edb6;case 8->0xffd883;case 9->0xffe589;
            case 10->0xffb378;case 11->0x96edff;case 12->0xc5acff;case 13->0x93d6ff;
            case 15->0xb2f6ff;case 16->0x80fadd;case 17->0xffc64e;case 18->0xdfadff;
            case 19->0xc5ffca;case 20->0x7fffe8;case 21->0xfbd990;default->0xffe6aa;
        };
    }
    static int low(int id){
        var b=owner(id);
        return b==null?0x345983:switch(b.number()){
            case 1,4,19->0x137964;case 2,8,14->0xa6521c;case 5,7,13,15->0x2172ae;
            case 6->0xb21d25;case 9->0xbd6c14;case 10,17->0xca3519;case 16,20->0x167f98;
            case 12,18->0x6a2bb5;case 21->0xb46a32;default->0x4156b6;
        };
    }
    static boolean same(ChapterFX a,ChapterFX b){
        if(a.skill()!=b.skill())return false;
        int id=a.skill();
        if(id==CANVAS&&a.phase()==CAMP)return a.from().distanceToSqr(b.from())<.05;
        if(a.actor()!=b.actor())return false;
        if(a.phase()==TRACK||(id==WATCH||id==FEATHER)&&a.phase()==MARKER||id==POT&&a.phase()==CAMP)return a.from().distanceToSqr(b.from())<.018;
        if(a.phase()==SIGHT||id==BANNER&&a.phase()==GUARD)return a.target()==b.target();
        return true;
    }
    static void receive(ChapterFX f){
        var mc=Minecraft.getInstance();var p=mc.player;
        if(mc.level==null||p==null)return;
        int id=f.skill(),k=f.phase();
        if(k==INPUT){listen=f.value()&63;sent=-1;return;}
        if(node(id)==null)return;
        double t=SteelHud.clock();
        if(k==END){
            cues.removeIf(c->same(c.f,f)&&c.f.phase()!=HIT&&c.f.phase()!=BREAK&&
                !(c.f.phase()==GUARD&&(id==AEGIS||id==KEEP))&&
                !(c.f.phase()==LINK&&c.f.duration()<=28)&&!(id==CANVAS&&c.f.phase()==CAMP&&f.duration()<=1));
            if(f.duration()<=1)return;
        }
        if(id==CITADEL&&(k==HIT||k==BREAK)){
            for(var c:cues)if(c.f.skill()==id&&c.f.actor()==f.actor()&&c.f.phase()==PLACE&&c.f.from().distanceToSqr(f.from())<.1){
                if(k==BREAK)c.broken|=1<<f.value();else c.cracked|=1<<f.value();
            }
        }
        if(k==SCOPE||k==STANCE||k==GAUGE||k==CAMP||k==WEAPON||k==SIGHT||k==TRACK||
           k==MARKER||k==SKY&&id==SIGNAL||k==HINT||k==LINK&&id==TETHER||id==GRAVE&&k==PLACE||k==SWING&&id==SPIRAL){
            for(int i=cues.size()-1;i>=0;i--){
                var c=cues.get(i);
                if(c.f.phase()!=k||!same(c.f,f))continue;
                if((k==SCOPE||k==CAMP||k==TRACK||k==MARKER||k==SKY||k==SIGHT||k==LINK||k==GAUGE&&f.value()==c.f.value())&&
                   (k!=SCOPE||f.value()!=0)&&f.duration()>0){
                    c.f=f;c.until=t+f.duration();return;
                }
                cues.remove(i);
            }
            if(f.duration()==0||f.value()==0&&(k==SCOPE||k==GAUGE||id==RELOAD&&k==WEAPON))return;
        }
        if(k==CAMP&&id==CANVAS)cues.removeIf(c->c.f.skill()==CANVAS&&c.f.phase()==BUILD&&c.f.from().distanceToSqr(f.from())<.08);
        if(k==PLACE&&id==CITADEL)cues.removeIf(c->c.f.skill()==CITADEL&&c.f.phase()==BUILD&&c.f.actor()==f.actor());
        if(cues.size()>=256){
            int victim=0;
            for(int i=1;i<cues.size();i++)if(cues.get(i).until<cues.get(victim).until)victim=i;
            cues.remove(victim);
        }
        cues.add(new Cue(f,t));
    }
    static Cue find(int actor,int id,int phase){
        for(int i=cues.size()-1;i>=0;i--){
            var c=cues.get(i);var f=c.f;
            if(f.actor()==actor&&f.skill()==id&&f.phase()==phase)return c;
        }
        return null;
    }
    static float feed(LivingEntity x){
        if(x==null)return 1;
        var c=find(x.getId(),RELOAD,WEAPON);
        return c==null?1:c.f.value()==2?.75f:.85f;
    }
    static boolean live(int id){
        var x=Minecraft.getInstance().player;
        return x!=null&&find(x.getId(),id,STANCE)!=null;
    }
    private static int clockWait;
    static void clear(){clockWait=0;cues.clear();listen=keys=0;sent=-1;atBench=false;lens=0;}
    @SubscribeEvent public static void unload(LevelEvent.Unload e){if(e.getLevel().isClientSide())clear();}
    @SubscribeEvent public static void tick(ClientTickEvent.Post e){
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null||mc.player==null){clear();return;}
        if(mc.isPaused())return;
        long t=mc.level.getGameTime();
        cues.removeIf(c->c.until<=t||c.born>t+2);
        if(!mc.player.isAlive()){keys=0;return;}
        if(clockWait<6&&mc.getOverlay()==null&&mc.screen==null&&++clockWait==6)
            PacketDistributor.sendToServer(new Loadout.Request(-5,0,0,0));
        boolean shop=mc.screen instanceof com.tacz.guns.client.gui.GunRefitScreen;
        if(shop!=atBench){
            atBench=shop;PacketDistributor.sendToServer(new Loadout.Request(-3,38,0,0));
        }
        if(listen==0){keys=0;return;}
        int m=0;
        if(mc.screen==null&&mc.isWindowActive()){
            var o=mc.options;
            if(o.keyJump.isDown())m|=1;
            if(o.keyUse.isDown())m|=2;
            if(o.keyDown.isDown())m|=32;
            for(int i=0;i<3;i++)if(SlotKeys.keys[i].isDown())m|=4<<i;
            m&=listen;
        }
        if(keys!=m||m!=0&&(sent<0||t-sent>=3)){
            sent=t;keys=m;
            PacketDistributor.sendToServer(new Loadout.Request(-2,m,0,0));
        }
    }
    @SubscribeEvent public static void paint(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES||cues.isEmpty())return;
        var mc=Minecraft.getInstance();ClientLevel level=mc.level;if(level==null||mc.player==null)return;
        float dt=e.getPartialTick().getGameTimeDeltaPartialTick(false);
        lens=Math.abs(e.getProjectionMatrix().m11());
        var b=new SteelPaint(e);
        var materials=new SteelPaint(e,true);
        var scene=new ChapterPaint(b,materials,level,dt,level.getGameTime()+(double)dt,mc.getCameraEntity(),mc.options.getCameraType().isFirstPerson());
        for(var c:cues)scene.draw(c);
        materials.finish(e,true);b.finish(e);
    }
    @SubscribeEvent public static void hud(RenderGuiEvent.Post event){
        var mc=Minecraft.getInstance();
        if(cues.isEmpty()||mc.options.hideGui||mc.screen!=null||mc.player==null||!mc.player.isAlive()||mc.getCameraEntity()!=mc.player)return;
        ChapterHud.render(event.getGuiGraphics(),mc.player.getId(),SteelHud.clock());
    }
}
