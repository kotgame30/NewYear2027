package fw.stitch;

import java.util.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.sounds.*;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import fw.stitch.StitchSync.Cue;
import static fw.stitch.StitchSync.CONTACT;

@EventBusSubscriber(modid="stitch",value=Dist.CLIENT)
public final class StitchVisual {
    private static Level scene;
    private static final boolean TRACE=Boolean.getBoolean("stitch.trace");
    private static final Map<Integer,ThreadFx> loops=new LinkedHashMap<>();
    private static final Map<Integer,ThreadFx> moves=new HashMap<>();
    private static final class ThreadFx {
        final Cue cue;
        boolean sounded,rendered,loopDrawn,hudDrawn;
        ThreadFx(Cue cue){this.cue=cue;}
        long contact(){return cue.start()+CONTACT;}
    }
    private static void ensure(Level sceneNow){
        if(scene!=sceneNow){loops.clear();moves.clear();scene=sceneNow;}
    }
    @SubscribeEvent public static void leave(ClientPlayerNetworkEvent.LoggingOut e){ensure(null);}
    static void cue(Cue cue){
        ensure(Minecraft.getInstance().level);
        if(scene==null)return;
        if(TRACE)System.out.println("STITCH VISUAL kind="+cue.kind()+" owner="+cue.owner()+" target="+cue.target()+" start="+cue.start()+" contact="+(cue.start()+CONTACT)+" local="+scene.getGameTime());
        ThreadFx last=loops.get(cue.target());
        if(cue.typeId()==0){
            if(last!=null&&last.cue.owner()==cue.owner()){
                loops.remove(cue.target());
                moves.remove(cue.owner(),last);
            }
            return;
        }
        ThreadFx fx=new ThreadFx(cue);
        loops.put(cue.target(),fx); moves.put(cue.owner(),fx);
    }
    record Motion(String clip,double t,ThreadFx fx){}
    private static final Motion STILL=new Motion("swing",0,null);
    static Motion motion(LivingEntity who,float partial){
        if(who==null)return STILL;
        var active=moves.get(who.getId());
        if(active!=null&&scene==who.level()){
            double elapsed=scene.getGameTime()-active.cue.start()+partial;
            if(elapsed<8)return new Motion(active.cue.kind(),Math.max(0,elapsed),active);
        }
        float swing=who.getAttackAnim(partial);
        return swing<=0?STILL:new Motion("swing",8.0*swing,null);
    }
    static void drawn(LivingEntity carrier,Motion gesture,ItemDisplayContext view){
        var fx=gesture.fx();
        if(!TRACE||carrier==null||fx==null||fx.rendered||gesture.t()<CONTACT)return;
        fx.rendered=true;
        System.out.printf(Locale.ROOT,"STITCH BLADE kind=%s start=%d local=%d t=%.3f view=%s%n",gesture.clip(),fx.cue.start(),scene.getGameTime(),gesture.t(),view);
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post e){
        Minecraft mc=Minecraft.getInstance();
        ensure(mc.level);
        if(scene==null||mc.player==null||loops.isEmpty()&&moves.isEmpty())return;
        long tick=scene.getGameTime();
        moves.values().removeIf(f->tick-f.cue.start()>=8);
        var it=loops.values().iterator();
        while(it.hasNext()){
            var f=it.next();var c=f.cue;boolean cut=c.typeId()==2;
            if(tick>=(cut?f.contact()+21:c.expiry())){it.remove();continue;}
            if(!f.sounded&&tick>=f.contact()){
                f.sounded=true;
                var t=scene.getEntity(c.target());
                if(t!=null){
                    mc.level.playLocalSound(t.getX(),t.getY(.55),t.getZ(),cut?SoundEvents.SHEEP_SHEAR:SoundEvents.TRIPWIRE_ATTACH,
                        SoundSource.PLAYERS,.95f,cut?1.06f:1.55f,false);
                    if(cut)mc.level.playLocalSound(t.getX(),t.getY(.55),t.getZ(),SoundEvents.TRIPWIRE_DETACH,SoundSource.PLAYERS,.72f,1.43f,false);
                }
                if(TRACE)System.out.println("STITCH CONTACT kind="+c.kind()+" owner="+c.owner()+" target="+c.target()+" start="+c.start()+" contact="+f.contact()+" local="+tick+" sound="+(t!=null));
            }
        }
    }

    @SubscribeEvent public static void hud(RenderGuiEvent.Post e){
        var mc=Minecraft.getInstance();var p=mc.player;
        if(p==null||mc.level==null||mc.options.hideGui)return;
        boolean held=p.getMainHandItem().is(Stitch.item());
        long now=mc.level.getGameTime();
        String label=null;int color=0xfffbe0ab;
        double fraction=held?p.getAttackStrengthScale(.5f):0;
        if(held)label=fraction>=.99?"Ударь  ·  затем сбоку за 4 с":"Заряди удар";
        for(var fx:loops.values()){
            Cue c=fx.cue;
            if(now<fx.contact()||c.target()!=p.getId()&&c.owner()!=p.getId())continue;
            boolean victim=c.target()==p.getId();
            if(c.typeId()==2){
                label=victim?"Петля разорвана":"Срез   +3 до брони";fraction=0;color=0xffffe283;
            }else{
                int deci=(int)((c.expiry()-now+1)/2);
                label=(victim?"Петля на тебе  ·  повернись лицом":fraction>=.99?"Бей сбоку":"Заряди и зайди сбоку")+"  ·  "+(deci/10)+","+(deci%10)+" с";
                if(victim)fraction=(c.expiry()-now)/(double)StitchRules.WINDOW;
                color=0xffffda65;
            }
            if(TRACE&&!fx.hudDrawn){fx.hudDrawn=true;System.out.println("STITCH HUD kind="+c.kind()+" target="+c.target()+" victim="+victim+" text="+label);}
            if(victim)break;
        }
        if(label==null)return;
        var g=e.getGuiGraphics();
        int center=g.guiWidth()/2,half=mc.font.width(label)/2+9;
        // Leave the action bar clear for the lantern's attack warnings.
        int y=g.guiHeight()-70;
        if(p.getMainHandItem().is(Stitch.item()))y=g.guiHeight()>=230?g.guiHeight()-94:32;
        g.fill(center-half,y-4,center+half,y+13,0xc2211322);
        g.fill(center-half,y-4,center-half+2,y+13,0xffd69a54);
        if(fraction>0)g.fill(center-half+2,y+12,center-half+2+(int)((half*2-2)*fraction),y+13,0xffefb64c);
        g.drawCenteredString(mc.font,label,center,y,color);
    }

    @SubscribeEvent public static void world(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES||loops.isEmpty())return;
        Minecraft mc=Minecraft.getInstance();
        if(mc.level!=scene||scene==null||mc.player==null)return;
        var eye=e.getCamera().getPosition();
        var buffers=mc.renderBuffers().bufferSource();var type=RenderType.debugQuads();
        var ps=e.getPoseStack();
        float partial=e.getPartialTick().getGameTimeDeltaPartialTick(false);
        var out=buffers.getBuffer(type);long tick=scene.getGameTime();
        for(var fx:loops.values()){
            var c=fx.cue;
            var target=scene.getEntity(c.target());
            if(!(target instanceof LivingEntity t)||!t.isAlive()||t.isInvisibleTo(mc.player))continue;
            double since=tick-fx.contact()+partial;
            boolean cut=c.typeId()==2;
            if(!cut&&(since<0||tick>=c.expiry())||cut&&since>=7)continue;
            Vec3 delta=t.getPosition(partial).subtract(eye);
            if(delta.lengthSqr()>48*48)continue;
            boolean self=t==mc.player&&mc.options.getCameraType().isFirstPerson();
            ps.pushPose();
            try{
                ps.translate(delta.x,delta.y+t.getBbHeight()*(self?.755:.57),delta.z);
                double radius=t.getBbWidth()*.70+.115;
                if(self)radius=Math.max(radius,.83);
                double tear=cut?Math.max(0,since)/7:0;
                double pulse=cut?0:Math.max(0,1-since*.25);
                // Gold core and amber outline. Two halves split cleanly, no particle entities.
                double spin=(!cut?since:0)*.032;
                for(int i=0;i<48;i++){
                    int half=i<24?-1:1;
                    double a=i*Math.PI/24, b=(i+1)*Math.PI/24;
                    double drift=tear*half*(-.48);
                    double r=radius+.08*pulse+.19*tear;
                    double x1=Math.cos(a)*r,z1=Math.sin(a)*r+drift,x2=Math.cos(b)*r,z2=Math.sin(b)*r+drift;
                    double y1=.062*Math.sin(a*2+spin)-tear*tear*.32,y2=.062*Math.sin(b*2+spin)-tear*tear*.32;
                    double w=(.022+.012*pulse+(i%12==1?.018:0))*(1-tear)*(self?.40:1);
                    // The wearer sees the inner face. Lift the core towards the camera from that side.
                    double core=self?.995:1.004;
                    ribbon(ps.last(),out,x1,y1,z1,x2,y2,z2,w,0xffb86213);
                    ribbon(ps.last(),out,x1*core,y1+.001,z1*core,x2*core,y2+.001,z2*core,w*.55,0xffffed83);
                }
                if(TRACE&&!fx.loopDrawn&&since>=0){fx.loopDrawn=true;
                    System.out.println("STITCH LOOP kind="+c.kind()+" start="+c.start()+" local="+tick+" self="+self);}
            }finally{ps.popPose();}
        }
        buffers.endBatch(type);
    }
    private static void ribbon(PoseStack.Pose root,VertexConsumer out,double ax,double ay,double az,double bx,double by,double bz,double width,int color){
        var m=root.pose();
        out.addVertex(m,(float)ax,(float)(ay-width),(float)az).setColor(color);
        out.addVertex(m,(float)bx,(float)(by-width),(float)bz).setColor(color);
        out.addVertex(m,(float)bx,(float)(by+width),(float)bz).setColor(color);
        out.addVertex(m,(float)ax,(float)(ay+width),(float)az).setColor(color);
    }
}
