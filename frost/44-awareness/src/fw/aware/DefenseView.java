package fw.aware;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.event.level.LevelEvent;
import static java.lang.Math.*;
import static fw.aware.SteelPaint.*;
import static northatlas.DefenseSkills.*;

/** Client-only choreography driven by accepted server actions. An effect may
 * outlive the gesture that started it, but never changes gameplay or aiming. */
@EventBusSubscriber(modid="frosteye",value=Dist.CLIENT)
public final class DefenseView {
    record Move(int id,double start,double end){
        double age(){return SteelHud.clock()-start;}
    }
    record Cue(Steel fx,double start,int seed){}
    static final Map<Integer,Move> hands=new HashMap<>(),wards=new HashMap<>(),spikes=new HashMap<>(),calls=new HashMap<>();
    static final ArrayDeque<Cue> cues=new ArrayDeque<>();
    static int span(int id){return switch(id){case HORN->20;case REPULSE->12;case NULLIFY->13;case SPINES->15;default->9;};}
    static void receive(Steel f){
        var mc=Minecraft.getInstance();
        if(mc.level==null||mc.player==null)return;
        int id=f.skill(),n=f.owner(),v=f.variant();double now=SteelHud.clock();
        if(id==HORN&&v<=-3){
            if(v==-3)calls.remove(n);
            else calls.put(n,new Move(id,now,now+Math.min(100,-3-v)));
            return;
        }
        if(v==0){
            if(id==NULLIFY)wards.remove(n);if(id==SPINES)spikes.remove(n);
            hands.computeIfPresent(n,(k,a)->a.id==id?null:a);return;
        }
        if(mc.player.distanceToSqr(f.at())>48*48)return;
        if(v>0&&Defense.active(id)){
            hands.put(n,new Move(id,now,now+span(id)));
            if(id==NULLIFY||id==SPINES)(id==NULLIFY?wards:spikes).put(n,new Move(id,now,now+Defense.duration(id,v)));
            if(id==HORN||id==REPULSE)return;
        }
        if(v<0&&id==NULLIFY)wards.remove(n);
        if(id==BOOK&&mc.player.getId()==n)SteelView.restored=(long)now;
        while(cues.size()>=64)cues.removeFirst();
        cues.add(new Cue(f,now,n*191+id*173+(int)(now*5+f.at().z*43)));
    }
    static void clear(){hands.clear();wards.clear();spikes.clear();calls.clear();cues.clear();}
    static boolean expired(Map.Entry<Integer,Move> entry,double t){
        if(t>entry.getValue().end||t<entry.getValue().start-2)return true;
        var level=Minecraft.getInstance().level;
        return level==null||!(level.getEntity(entry.getKey()) instanceof Player who)||!who.isAlive();
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post e){
        var mc=Minecraft.getInstance();
        if(mc.level==null||mc.player==null){clear();return;}
        double now=SteelHud.clock();
        hands.entrySet().removeIf(x->expired(x,now));
        wards.entrySet().removeIf(x->expired(x,now));
        spikes.entrySet().removeIf(x->expired(x,now));
        calls.entrySet().removeIf(x->now>=x.getValue().end||now<x.getValue().start-2||
            !(mc.level.getEntity(x.getKey()) instanceof Mob mob)||!mob.isAlive());
        cues.removeIf(x->now-x.start>32||now<x.start-2);
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload e){if(e.getLevel().isClientSide())clear();}
    static double beat(double t,double a,double b,double c,double d){
        return ease((t-a)/(b-a))*(1-ease((t-c)/(d-c)));
    }
    static double weight(Move a){
        double t=a.age();
        return switch(a.id){
            case REPULSE->beat(t,-.31,2,6,11.6);
            case SPINES->beat(t,-.28,4,9,14.7);
            case NULLIFY->beat(t,-.36,2.4,6.6,12.7);
            case HORN->beat(t,-.12,5.4,13.2,19.5);
            default->0;
        };
    }
    static double thorn(Move m,double now){
        return m==null?0:ease((now-m.start-1.6)/4)*(1-ease((now-m.end+6)/6));
    }
    static boolean canShow(LivingEntity x){return x instanceof Player&&x.isAlive()&&!x.isInvisible()&&!x.isSleeping()&&!x.isFallFlying()&&!x.isSwimming();}
    // The blocking arm continues to render the real shield. Only the free
    // arm exchanges its carried item for the horn or gauntlet.
    static int performing(LivingEntity x){
        int main=x.getMainArm()==HumanoidArm.RIGHT?1:-1;
        return x.isBlocking()&&x.getUsedItemHand()==InteractionHand.MAIN_HAND?-main:main;
    }
    public static boolean stash(LivingEntity x,HumanoidArm side){
        if(!canShow(x)||!x.isBlocking())return false;
        Move a=hands.get(x.getId());
        return a!=null&&weight(a)>.21&&performing(x)==(side==HumanoidArm.RIGHT?1:-1);
    }
    static void arm(ModelPart part,double x,double y,double z,double s){
        part.xRot+=(x-part.xRot)*s;part.yRot+=(y-part.yRot)*s;part.zRot+=(z-part.zRot)*s;
    }
    public static void pose(PlayerModel<?> model,LivingEntity entity,float walk){
        Move m=hands.get(entity.getId());if(m==null||!canShow(entity))return;
        double t=m.age(),w=weight(m);
        if(w<=.001)return;
        int main=performing(entity);
        double press=0,turn=0,stance=0;
        double hit=beat(t,1.3,3.8,4.3,9.3),coil=beat(t,-.3,1.6,1.8,3.6);
        for(int side:new int[]{1,-1}){
            boolean leading=side==main;
            if(entity.isBlocking()&&!leading)continue;
            var arm=side==1?model.rightArm:model.leftArm;
            switch(m.id){
                case REPULSE->{
                    arm(arm,-1.16-.46*hit+.21*coil,side*(-.32+.54*hit),side*(.21-.15*hit),w);
                    turn=main*(.11*coil-.125*hit);press=.23*hit-.11*coil;stance=.38*hit;
                }
                case HORN->{
                    double breath=.026*sin(1.09*t);
                    arm(arm,leading?-1.98+breath:-1.64+.5*breath,side*(leading?(entity.isBlocking()?-.136:-.43):-.69),side*(leading?.19:.06),w);
                    turn=-main*.12;press=-.09;stance=.135;
                }
                case NULLIFY->{
                    double flare=beat(t,2.3,4.1,5,11);
                    arm(arm,leading?-1.64-.24*flare:-1.33,side*(-.55+.79*flare),side*(.25+.085*flare),w);
                    turn=main*.25*(1-1.8*flare);stance=.27*flare;press=-.075+.16*flare;
                }
                case SPINES->{
                    double split=beat(t,3.3,6.2,7.5,13.5);
                    arm(arm,(leading?-1.64:-1.34)+.24*split,side*(-.89+1.40*split),side*(.18+.31*split),w);
                    turn=main*.09;stance=.12+.19*split;press=.13-.235*split;
                }
            }
        }
        model.body.yRot+=turn*w;model.body.xRot+=press*w;
        model.head.xRot-=(press*.62+(m.id==HORN?.21:0))*w;
        float braced=(float)(w*stance*main*(entity.onGround()?1-sat(walk*1.35):0));
        model.rightLeg.xRot-=braced;model.leftLeg.xRot+=braced;
        model.rightLeg.zRot-=abs(braced)*.36f;model.leftLeg.zRot+=abs(braced)*.36f;
        model.rightPants.copyFrom(model.rightLeg);model.leftPants.copyFrom(model.leftLeg);
        model.hat.copyFrom(model.head);model.jacket.copyFrom(model.body);
        model.rightSleeve.copyFrom(model.rightArm);model.leftSleeve.copyFrom(model.leftArm);
    }
    /** Runs in the held-item layer, after the current player pose has been evaluated. */
    public static boolean layer(PoseStack pose,MultiBufferSource src,int light,LivingEntity x){
        if(!canShow(x))return false;
        int n=x.getId();Move gesture=hands.get(n),spike=spikes.get(n);
        if(gesture==null&&spike==null)return false;
        var mc=Minecraft.getInstance();if(mc.player==x&&mc.options.getCameraType().isFirstPerson())return false;
        if(!(x instanceof AbstractClientPlayer client)||!(mc.getEntityRenderDispatcher().getRenderer(client) instanceof PlayerRenderer render))return false;
        var m=render.getModel();double now=SteelHud.clock(),w=gesture==null?0:weight(gesture);
        int id=gesture!=null&&w>.04?gesture.id:spike==null?0:SPINES;
        int h=performing(x);
        double growth=thorn(spike,now);
        if(id==HORN&&w>.04){
            pose.pushPose();pose.scale(-1,-1,1);
            Vec3 grip=PourView.joint(h==1?m.rightArm:m.leftArm,h).add(h*.018,.047,-.078);
            new DefenseGear(pose,src,light).horn(grip,new Vec3(h*(x.isBlocking()?.759:.53),.08,-.85),Y,.94*w,h,now);
            pose.popPose();
        }
        if(id!=0&&id!=HORN){
            for(var side:HumanoidArm.values()){
                if(x.isBlocking()&&h!=(side==HumanoidArm.RIGHT?1:-1))continue;
                pose.pushPose();
                var part=side==HumanoidArm.RIGHT?m.rightArm:m.leftArm;part.translateAndRotate(pose);
                int s=side==HumanoidArm.RIGHT?1:-1;
                var center=new Vec3(-s*.057,.661,0);
                double scale=1.03*(id==SPINES?min(1,w+growth):w);
                if(scale>.04)new DefenseGear(pose,src,light).bracer(center,Y,new Vec3(-s*.69,0,-.725),scale,id,growth,now);
                pose.popPose();
            }
        }
        return w>.21&&!x.isBlocking();
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void first(RenderHandEvent e){
        var mc=Minecraft.getInstance();var p=mc.player;
        if(p==null||!canShow(p)||!mc.options.getCameraType().isFirstPerson())return;
        Move a=hands.get(p.getId());if(a==null)return;
        double age=a.age(),w=weight(a);
        if(p.isBlocking()&&p.getUsedItemHand()==e.getHand())return;
        if(w<.12||age<.52){
            e.getPoseStack().translate(0,-.46*sat(w/.12),0);return;
        }
        if(!(mc.getEntityRenderDispatcher().getRenderer(p) instanceof PlayerRenderer renderer))return;
        e.setCanceled(true);
        var hand=p.isBlocking()&&p.getUsedItemHand()==InteractionHand.MAIN_HAND?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND;
        if(e.getHand()!=hand)return;
        double now=SteelHud.clock(),grow=thorn(spikes.get(p.getId()),now);
        int main=p.getMainArm()==HumanoidArm.RIGHT?1:-1;
        var pose=e.getPoseStack();var src=e.getMultiBufferSource();int light=e.getPackedLight();
        double coast=-.71*(1-w),bob=.005*sin(now*.34);
        for(int k=0;k<2;k++){
            if(p.isBlocking()&&(p.getUsedItemHand()==InteractionHand.MAIN_HAND)==(k==0))continue;
            int side=k==0?main:-main;double t=age-k*.42;
            double x=.36,y=-.29,z=-.64,reach=.65;
            switch(a.id){
                case HORN->{
                    // Brace the throat with the other palm. The bell tilts up
                    // with the breath, then they lower together, clear of the HUD.
                    boolean bell=k==0||p.isBlocking();
                    double inhale=beat(age,3.8,6.6,8.5,15);
                    x=bell?.237+.048*(1-w):.012;
                    y=(bell?-.173:-.215)+.01*inhale;
                    z=bell?-.619+.028*inhale:-.474+.025*inhale;
                    reach=bell?.54:.95;
                }
                case REPULSE->{
                    double hit=beat(t,1.3,3.75,4.2,9.4),pull=beat(t,-.15,1.54,1.78,3.69);
                    x=.3+.113*hit-.09*pull;y=-.305+.085*hit-.023*pull;
                    z=-.695-.401*hit+.12*pull;reach=.62-.21*hit;
                }
                case NULLIFY->{
                    double sweep=beat(t,1.7,4.15,5.5,11.5);
                    x=.235+.216*sweep;y=(k==0?-.25:-.319)+.112*sweep;
                    z=-.71-.123*sweep;reach=.8-.3*sweep;
                }
                case SPINES->{
                    double split=beat(t,3.4,6.05,8.6,13);
                    x=.098+.34*split;y=(k==0?-.182:-.317)+.048*split;
                    z=-.699-.094*split;reach=.89-.38*split;
                }
            }
            Vec3 grip=new Vec3(side*x,y+coast+bob,z);
            PourView.arm(pose,src,light,renderer.getModel(),p.getSkin().texture(),grip,side,.717,reach);
            var mesh=new DefenseGear(pose,src,light);
            if(a.id==HORN){
                if(k==0||p.isBlocking()){
                    double breath=beat(age,3.8,6.6,8.5,15);
                    var bell=grip.add(side*.003,.019,-.044);
                    Vec3 tube=new Vec3(side*(.854-.06*breath),-.169+.122*breath-.54*(1-w),-.788);
                    mesh.horn(bell,tube,Y,.94,side,now);
                    mesh.mouthpiece(bell,tube,Y,.94);
                }
            }else{
                var axis=new Vec3(-side*reach,.67,-.79).normalize();
                mesh.bracer(grip.add(axis.scale(.025)),axis,new Vec3(-side*.62,1,.1),.821,a.id,grow,t);
            }
        }
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES||cues.isEmpty()&&wards.isEmpty()&&spikes.isEmpty()&&calls.isEmpty())return;
        var mc=Minecraft.getInstance();if(mc.level==null||mc.player==null)return;
        float dt=e.getPartialTick().getGameTimeDeltaPartialTick(false);
        var paint=new SteelPaint(e);
        var scene=new DefenseTrails(paint,mc.level,dt,mc.level.getGameTime()+(double)dt);
        for(var pair:calls.entrySet())scene.call(pair.getKey(),pair.getValue());
        for(var pair:wards.entrySet())scene.ward(pair.getKey(),pair.getValue());
        for(var pair:spikes.entrySet())scene.plate(pair.getKey(),pair.getValue());
        for(Cue fx:cues)scene.draw(fx);
        paint.finish(e);
    }
    @SubscribeEvent public static void hud(RenderGuiEvent.Post event){
        var mc=Minecraft.getInstance();var p=mc.player;
        if(mc.options.hideGui||mc.screen!=null||p==null||p!=mc.getCameraEntity()||!p.isAlive()||p.isSpectator())return;
        var g=event.getGuiGraphics();double now=SteelHud.clock();
        int n=p.getId(),x=g.guiWidth()/2,y=g.guiHeight()/2;
        for(int i=0;i<2;i++){
            Move m=i==0?wards.get(n):spikes.get(n);if(m==null)continue;
            double remaining=sat((m.end-now)/(m.end-m.start));
            if(remaining<=0)continue;
            int side=i==0?-1:1,bright=i==0?0xcf9cff:0xffae80;
            // Small, empty-centred tick marks; aim, cooldown icons and the
            // existing stealth eye retain their original positions.
            for(int j=0;j<5;j++){
                double a=(.82-.41*j);int sx=x+side*(int)round(21*cos(a)),sy=y+(int)round(21*sin(a));
                double f=sat(5*remaining-j);double fade=ease((now-m.start)/3)*ease((m.end-now)/4);
                g.fill(sx-2,sy-1,sx+2,sy+1,tint(INK,.74*fade));
                if(f>.01){
                    g.fill(sx-1,sy-1,sx+1,sy+1,tint(bright,f*fade));
                    g.fill(sx-1,sy-1,sx,sy,tint(IVORY,f*fade));
                }
            }
        }
        for(var it=cues.descendingIterator();it.hasNext();){
            var c=it.next();var f=c.fx;
            double t=now-c.start;
            if(f.owner()!=n||t<0||t>21||f.variant()<0&&f.skill()!=NULLIFY||Defense.active(f.skill())&&f.variant()>0)continue;
            int k=f.skill();boolean rear=k==REAR,reborn=k==BOOK;
            int col=DefenseTrails.tone(k);double a=beat(t,-.3,1.8,3,11.8);
            // One small crest at a time, away from the crosshair. The icon
            // identifies the resistance even without distinguishing its color.
            if(!rear&&k!=NULLIFY){
                double fade=beat(t,-.2,2.1,reborn?13:7,reborn?21:15);
                if(fade<.03)break;
                int base=g.guiHeight()-70;
                int cx=x+(reborn?76:-76),cy=base+(int)round(5*(1-out(t/6))-4*ease((t-9)/10));
                int radius=7;
                g.fill(cx-radius+2,cy-radius,cx+radius-1,cy+radius+1,tint(INK,.78*fade));
                g.fill(cx-radius,cy-radius+2,cx+radius+1,cy+radius-1,tint(INK,.8*fade));
                g.setColor(1,1,1,(float)fade);
                SkillBook.icon(g,k,cx,cy,14);g.setColor(1,1,1,1);
                int reach=(int)round(4+10*out(t/7));
                for(int sign:new int[]{-1,1}){
                    int near=cx+sign*7;
                    g.fill(near,cy-3,near+1,cy+4,tint(col,.72*fade));
                    g.fill(near+sign*2,cy,near+sign*reach,cy+1,tint(col,.46*a));
                    SteelHud.spark(g,near+sign*reach,cy,col,a*.91);
                }
                break;
            }
            int sy=y+(rear?23:16)+(int)round(5*(1-out(t/7))+4*ease((t-4)/8));
            // No red vignette, text or camera jerk. Two small mirrored strokes
            // tell the defender which passive just caught a blow.
            for(int s:new int[]{-1,1})for(int j=0;j<5;j++){
                int sx=x+s*(j*2+3),yy=sy-(rear?j:j/3);
                g.fill(sx-1,yy-1,sx+2,yy+1,tint(INK,.49*a));
                g.fill(sx-1,yy-1,sx+1,yy,tint(col,a*(1-.09*j)));
            }
            SteelHud.spark(g,x,sy-1,col,a*.8);break;
        }
    }
}
