package fw.aware;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import static java.lang.Math.*;
import static fw.aware.SteelPaint.*;
import static northatlas.ArcherySkills.*;
import static fw.aware.BowSignal.*;

/** Pose follows use time, not an independent looping attack clip. Coiled
 * shoulders, counter-rotation and the bowstring all share the release frame. */
@EventBusSubscriber(modid="frosteye",value=Dist.CLIENT)
public final class BowHands {
    private static final Map<Integer,Motion> motion=new HashMap<>();
    static void clear(){motion.clear();}
    static void expire(double t){motion.values().removeIf(m->t-m.changed>1400);}
    static void notice(BowSignal signal,double time){
        var m=motion.computeIfAbsent(signal.actor(),k->new Motion());m.changed=time;
        int n=signal.value();
        m.hand=(n&1)==0?InteractionHand.MAIN_HAND:InteractionHand.OFF_HAND;
        m.mode=signal.mode();
        switch(signal.kind()){
            case DRAWING->{m.speed=(n>>>1)&3;m.fan=n>>>4;m.begin=time;m.release=m.salute=-100;}
            case PREPARE->{m.prime=time;}
            case LOOSE->{
                // Local release is predicted at mouse-up. A delayed acknowledgement
                // must not play the same recoil again.
                var self=Minecraft.getInstance().player;
                if(self==null||signal.actor()!=self.getId()||time-m.anticipated>8){
                    m.release=time;m.pull=(n&2)!=0?1:Math.max(.15,m.latest);
                }
                m.salute=-100;
            }
            case SALUTE->{m.salute=time;m.begin=m.release=-100;}
        }
    }
    static final class Motion {
        int mode,fan,speed;
        double changed,begin=-100,release=-100,prime=-100,salute=-100;
        double anticipated=-100,latest,pull;
        InteractionHand hand=InteractionHand.MAIN_HAND;
    }
    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOWEST)
    public static void predicted(net.neoforged.neoforge.event.entity.player.ArrowLooseEvent e){
        var p=e.getEntity();
        if(!p.level().isClientSide||p!=Minecraft.getInstance().player||BowView.ranks==0||
           !e.getBow().is(Items.BOW)||!e.hasAmmo()||BowItem.getPowerForTime(e.getCharge())<.1f)return;
        if(BowView.mode==PIERCE&&e.getCharge()<20){e.setCanceled(true);return;}
        var m=motion.computeIfAbsent(p.getId(),k->new Motion());
        m.mode=BowView.mode;m.hand=p.getUsedItemHand();
        m.changed=m.release=m.anticipated=BowView.clock();
        m.pull=ease(e.getCharge()/20.);m.salute=-100;
    }
    // Remove only the FoV contribution of our speed bonus. This retains
    // vanilla draw zoom, accessibility settings and other movement effects.
    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.HIGHEST)
    public static void fov(net.neoforged.neoforge.client.event.ComputeFovModifierEvent e){
        var p=e.getPlayer();
        var speed=p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        if(speed==null)return;
        var mod=speed.getModifier(Archery.FOOTING);
        double base=p.getAbilities().getWalkingSpeed();
        if(mod==null||base<=0)return;
        double ratio=speed.getValue()/base;
        double scale=Minecraft.getInstance().options.fovEffectScale().get();
        double gain=(ratio-ratio/(1+mod.amount()))/(1+ratio);
        e.setNewFovModifier((float)(e.getNewFovModifier()-e.getFovModifier()*gain*scale));
    }
    private record Pose(int side,int mode,int count,boolean arrow,double lift,double stretch,
                        double kick,double shake,double sky,double settle,double t){}
    private static double window(double x,double a,double b,double c,double d){
        return ease((x-a)/(b-a))*(1-ease((x-c)/(d-c)));
    }
    static Pose sample(LivingEntity x,InteractionHand hand,boolean first){
        if(!DefenseView.canShow(x)||!(x instanceof AbstractClientPlayer p))return null;
        var held=p.getItemInHand(hand);
        // Keep custom resource models on third-party bows intact.
        if(!held.is(Items.BOW)||held.has(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA))return null;
        var mc=Minecraft.getInstance();var m=motion.get(x.getId());
        boolean local=p==mc.player;
        if(local?BowView.ranks==0:m==null)return null;
        double t=BowView.clock();
        if(m==null||m.hand!=hand)m=new Motion();
        double rain=t-m.salute,elapsed=t-m.begin,after=t-m.release;
        boolean raising=rain>=0&&rain<20;
        boolean pulling=p.isUsingItem()&&p.getUsedItemHand()==hand&&Archery.bow(p.getUseItem());
        if(!local&&m.begin>m.release&&elapsed>=0&&elapsed<3)pulling=true;
        boolean letting=!pulling&&after>=0&&after<10;
        if(!first&&!pulling&&!raising&&!letting)return null;
        if(!raising&&!letting&&p.isUsingItem()&&!pulling)return null;
        double dt=mc.getTimer().getGameTimeDeltaPartialTick(false);
        double charge=max(0,p.getTicksUsingItem()+dt-.5);
        if(!local&&elapsed>=0&&elapsed<90&&pulling)charge=max(charge,elapsed*(m.mode==RAPID?2:1)*(1+(m.speed==3?.2:m.speed==2?.15:m.speed==1?.08:0)));
        int mode=raising?RAIN:letting?m.mode:local?BowView.mode:m.mode;
        double kick=0,pull=0,sky=0,shake=0,lift=0,settle=0;
        boolean arrow=false;
        if(raising){
            sky=window(rain,0,8.7,10.5,20);lift=window(rain,-.2,4,12,20);
            pull=window(rain,.2,8.85,8.9,10.4);after=rain-9;arrow=rain<9;
        }else if(pulling){
            lift=ease(charge/5.75);
            pull=ease(charge/20.);
            m.latest=pull;arrow=charge>1.3;
        }else if(letting){
            lift=min(1,.52+2*m.pull)*(1-ease((after-2)/8));
            pull=m.pull*(1-ease(after/1.36));
        }
        if((letting||raising)&&after>=0){
            kick=sin(min(PI,after*.88))*exp(-after*.4);
            shake=sin(after*4.75)*exp(-after*.64);
            settle=window(after,.5,2.4,3.8,9);
        }
        int side=(p.getMainArm()==HumanoidArm.RIGHT?1:-1)*(hand==InteractionHand.MAIN_HAND?1:-1);
        int count=mode==FAN?(local?max(1,BowView.remaining):max(1,m.fan)):1;
        return new Pose(side,mode,count,arrow,lift,pull,kick,shake,sky,settle,t);
    }
    static void drawArrows(BowRig rig,Pose a,boolean spectral){
        if(!a.arrow)return;
        rig.arrow(0,BowRig.light(a.mode),1,spectral);
        int side=a.count/2;
        for(int i=-side;i<=side;i++)if(i!=0){
            double fan=toRadians(i*8)*(.65+.35*a.stretch);
            rig.arrow(fan,0xe68c36,.74,spectral);
        }
    }
    @SubscribeEvent public static void first(RenderHandEvent e){
        var mc=Minecraft.getInstance();var p=mc.player;
        if(p==null||!mc.options.getCameraType().isFirstPerson()||BowView.ranks==0||p.isScoping())return;
        var h=e.getHand();
        if(h==InteractionHand.OFF_HAND&&p.getMainHandItem().is(Items.BOW)){
            var m=motion.get(p.getId());
            if(m!=null&&(BowView.clock()-m.salute<18||BowView.clock()-m.release<7)){e.setCanceled(true);return;}
        }
        if(!e.getItemStack().is(Items.BOW))return;
        var a=sample(p,h,true);
        if(a==null||!(mc.getEntityRenderDispatcher().getRenderer(p) instanceof PlayerRenderer renderer))return;
        e.setCanceled(true);
        var pose=e.getPoseStack();var src=e.getMultiBufferSource();int light=e.getPackedLight();
        double side=a.side,t=a.t,v=a.lift,sky=a.sky,draw=a.stretch;
        double bob=(.006+.004*(1-v))*sin(.182*t);
        double ready=a.mode!=0?.021*(1-v):0;
        double yaw=side*(.29-.204*v+.074*a.settle);
        double pitch=.06+.017*v+.945*sky+.069*a.kick-.064*a.settle;
        double roll=side*(.43-.255*v+.125*a.settle-.072*a.kick+.028*sin(t*.11)*(1-v));
        double swing=sin(PI*sqrt(max(0,e.getSwingProgress())))*(1-v);
        var grip=new Vec3(side*(.416-.248*v-.038*draw+.084*a.settle-.044*sky-.18*swing),
                -.394+.169*v+.026*draw+bob+.29*sky+.027*a.kick+.09*swing+ready-.41*e.getEquipProgress()*(1-v)*(1-a.settle),
                -.726-.167*v-.127*draw+.048*a.kick-.228*swing);
        var axis=new Vec3(-sin(yaw)*cos(pitch),sin(pitch),-cos(yaw)*cos(pitch));
        var up=new Vec3(-sin(roll),cos(roll),0);
        var rig=new BowRig(null,grip,axis,up,a.side,1,draw,a.shake,t,a.mode);
        var nock=rig.nock;
        // A release lets go of the string. The fingers recoil towards
        // the cheek while the string, independently, jumps forward.
        double loose=a.arrow?0:Math.min(1,1.9*a.kick+1.32*a.settle);
        Vec3 contact=nock.add(axis.scale(-.425*loose)).add(-side*(.018*loose+.11*a.settle),
                -.59*(1-v)-.18*a.settle,.022*loose);
        var hold=new BowGlove(grip.add(.067*side,-.013,.002),a.side,1.01,new Vec3(side*.93,-.62,.92));
        var hook=new BowGlove(contact.add(-.061*side,-.017,.008),-a.side,.653,new Vec3(-side*.91,-.76,.49));
        hold.sleeve(pose,src,light,renderer.getModel(),p.getSkin().texture());
        if(v>.01)hook.sleeve(pose,src,light,renderer.getModel(),p.getSkin().texture());
        var gear=new DefenseGear(pose,src,light);
        rig=new BowRig(gear,grip,axis,up,a.side,1,draw,a.shake,t,a.mode);
        int gem=BowRig.light(a.mode);
        hold.hold(rig,gear,gem);
        if(v>.01)hook.hook(rig,gear,loose,gem);
        rig.build(e.getItemStack().isEnchanted(),a.mode!=0||a.stretch>.95);
        drawArrows(rig,a,
                p.getProjectile(e.getItemStack()).is(Items.SPECTRAL_ARROW));
    }
    public static boolean missile(net.minecraft.world.entity.projectile.AbstractArrow a,float dt,
                                  PoseStack pose,MultiBufferSource src,int light){
        if((a.getType()!=EntityType.ARROW&&a.getType()!=EntityType.SPECTRAL_ARROW)||ArrowFlight.access(a).frosteye$lodged())return false;
        BowSignal sample=BowView.tracer(a.getId());
        if(sample==null||a.getDeltaMovement().lengthSqr()<.005)return false;
        var mc=Minecraft.getInstance();
        if(a.isInvisibleTo(mc.player))return false;
        Vec3 at=a.getPosition(dt);
        double d=at.distanceTo(mc.gameRenderer.getMainCamera().getPosition());
        // The bow already draws the nock against our face on release. The world
        // mesh fades in ahead of it, so its rear fins never cross the lens.
        double travel=at.distanceTo(sample.at());
        double size=ease((d-.58)/.89);
        if(sample.mode()!=RAIN&&travel<.13)return true;
        if(size<.01)return true;
        Vec3 dir=a.getDeltaMovement().normalize();
        Vec3 side=side(dir),up=side.cross(dir);
        double roll=(a.tickCount+dt)*.23+sample.value()*.21;
        int code=sample.mode(),accent=BowRig.light(code);
        var rig=new BowRig(new DefenseGear(pose,src,light),dir,
                up.scale(cos(roll)).add(side.scale(sin(roll))),size*(code==RAIN?1.31:1.04),code);
        // The entity starts at eye height. Bridge the first half block
        // from the actual shelf, without changing collision or launch physics.
        if(code!=RAIN&&travel<1.38&&a.getOwner() instanceof AbstractClientPlayer owner){
            int s=owner.getMainArm()==HumanoidArm.RIGHT?1:-1;
            var hold=motion.get(owner.getId());
            if(hold!=null&&hold.hand==InteractionHand.OFF_HAND)s=-s;
            var start=dir.scale(.526).add(side.scale(s*.283)).add(0,-.077,0).scale(1-ease(travel/1.38));
            pose.pushPose();pose.translate(start.x,start.y,start.z);
            rig.arrow(0,accent,1.15,a.getType()==EntityType.SPECTRAL_ARROW);
            pose.popPose();
        }else rig.arrow(0,accent,code==RAIN?1.6:1.15,a.getType()==EntityType.SPECTRAL_ARROW);
        return true;
    }
    static Pose activePose(LivingEntity x){
        if(!(x instanceof AbstractClientPlayer player))return null;
        var m=motion.get(player.getId());
        var hand=x.isUsingItem()?x.getUsedItemHand():m!=null?m.hand:InteractionHand.MAIN_HAND;
        return sample(x,hand,false);
    }
    static float lerp(float a,double b,double w){return (float)(a+(b-a)*w);}
    static BowRig carried(PlayerModel<?> model,Pose a,DefenseGear gear){
        int s=a.side;
        var arm=s==1?model.rightArm:model.leftArm;
        Vec3 grip=PourView.joint(arm,s).add(0,.026,-.07);
        double yaw=(model.head.yRot-.036*s)*a.lift+s*.095*(1-a.lift);
        double pitch=(model.head.xRot-.55*a.sky-.146*a.kick+.09*a.settle)*a.lift+
                (1-a.lift)*(.93+.38*(arm.xRot+.32));
        Vec3 axis=new Vec3(sin(yaw)*cos(pitch),-sin(pitch),-cos(yaw)*cos(pitch));
        Vec3 top=new Vec3(sin(yaw)*sin(pitch),cos(pitch),-cos(yaw)*sin(pitch));
        Vec3 up=top.add(axis.cross(top).scale(-s*(.23-.13*a.lift)));
        return new BowRig(gear,grip,axis,up,s,1.14,a.stretch,a.shake,a.t,a.mode,.235);
    }
    public static void pose(PlayerModel<?> model,LivingEntity entity,float walk){
        Pose a=activePose(entity);if(a==null)return;
        double blend=a.lift;int s=a.side;
        var grip=s==1?model.rightArm:model.leftArm;
        var draw=s==1?model.leftArm:model.rightArm;
        double tension=a.stretch;
        double pitch=model.head.xRot-1.10*a.sky;
        double yaw=model.head.yRot;
        // The base renderer sets BOW_AND_ARROW instantly on the first frame.
        // Recover the walk pose for the start and end of the actual draw.
        float baseline=entity.isCrouching()?.36f:0;
        var front=s==1?model.rightLeg:model.leftLeg;
        var back=s==1?model.leftLeg:model.rightLeg;
        float startGrip=baseline-.32f-.42f*front.xRot;
        float startDraw=baseline-.64f*back.xRot;
        grip.xRot=lerp(startGrip,-1.47+pitch-.11*tension-.23*a.kick+.2*a.settle,blend);
        grip.yRot=lerp(0,yaw+s*(.105-.048*tension),blend);
        grip.zRot=lerp(s*.08f,s*(-.09+.075*tension+.12*a.settle),blend);
        // The player has rigid, short arms. Offset both clavicles as the
        // chest turns to keep the drawing wrist in front of the coat.
        model.body.yRot+=s*(.17+.115*tension-.062*a.kick)*blend;
        grip.z-=(float)((.57+1.05*tension)*blend);
        draw.z-=(float)((1.43+1.32*tension)*blend);
        model.head.xRot-=(float)(.63*a.sky);
        // Use the *same* nock as the mesh. Solve the direction from the
        // inside shoulder to the string, including a small outward release.
        BowRig rig=carried(model,a,null);
        double loose=a.arrow?0:Math.min(1,2.1*a.kick+1.23*a.settle);
        Vec3 goal=rig.nock.add(-s*(.033+.139*a.settle),-.071-.16*a.settle,.165*loose);
        draw.x-=s*1.03f*blend;
        var toward=goal.subtract(-draw.x/16.,-draw.y/16.,draw.z/16.).normalize();
        double change=ease(blend*1.35);
        draw.xRot=lerp(startDraw,-acos(max(-1,min(1,-toward.y))),change);
        draw.yRot=lerp(0,atan2(toward.x,-toward.z),change);
        draw.zRot=lerp(-s*.08f,0,change);
        double brace=blend*(1-sat(walk*1.6))*(entity.onGround()?1:0);
        model.rightLeg.xRot-=s*.175*brace;model.leftLeg.xRot+=s*.175*brace;
        model.rightLeg.zRot-=.071*brace;model.leftLeg.zRot+=.071*brace;
        model.jacket.copyFrom(model.body);model.hat.copyFrom(model.head);
        model.rightPants.copyFrom(model.rightLeg);model.leftPants.copyFrom(model.leftLeg);
        model.rightSleeve.copyFrom(model.rightArm);model.leftSleeve.copyFrom(model.leftArm);
    }
    // Two narrow cuffs over the player's skin. Derive their axes from the
    // animated vanilla arm, so they move with the skin even on a lefty model.
    static void bracer(DefenseGear g,net.minecraft.client.model.geom.ModelPart arm,int s,int accent,boolean grip){
        var q=new org.joml.Quaternionf().rotationZYX(arm.zRot,arm.yRot,arm.xRot);
        var dir=q.transform(new org.joml.Vector3f(0,1,0));
        var across=q.transform(new org.joml.Vector3f(-s,0,0));
        Vec3 along=new Vec3(-dir.x,-dir.y,dir.z);
        Vec3 edge=new Vec3(-across.x,-across.y,across.z);
        Vec3 normal=along.cross(edge);
        Vec3 centre=new Vec3(-arm.x/16.,-arm.y/16.,arm.z/16.).add(edge.scale(.053));
        double r=.153;
        g.band(centre,along,edge,normal,.344,.362,.137,r,0x71412c);
        g.band(centre,along,edge,normal,.362,.384,r,r,0xefbc68);
        g.band(centre,along,edge,normal,.384,.458,r,r-.002,grip?0x195348:0x493333);
        g.band(centre,along,edge,normal,.458,.478,r-.002,r,0xa86c3b);
        g.band(centre,along,edge,normal,.478,.60,r,r-.004,0x352737);
        g.band(centre,along,edge,normal,.60,.616,r-.004,.133,0x5d3c36);
        var pin=centre.add(along.scale(.42)).add(edge.scale(r));
        g.stud(pin,normal,along,edge,.045,0xdb9242);
        g.stud(pin.add(edge.scale(.013)),normal,along,edge,.029,accent);
    }
    private static boolean carry(PoseStack pose,MultiBufferSource src,int light,LivingEntity x,Pose a){
        var mc=Minecraft.getInstance();
        if(x==mc.player&&mc.options.getCameraType().isFirstPerson())return false;
        if(a==null||!(x instanceof AbstractClientPlayer client)
            ||!(mc.getEntityRenderDispatcher().getRenderer(client) instanceof PlayerRenderer render))return false;
        var hand=a.side==(x.getMainArm()==HumanoidArm.RIGHT?1:-1)?InteractionHand.MAIN_HAND:InteractionHand.OFF_HAND;
        var stack=x.getItemInHand(hand);
        pose.pushPose();pose.scale(-1,-1,1);
        var gear=new DefenseGear(pose,src,light);
        var model=render.getModel();
        var rig=carried(model,a,gear);
        if(x.getItemBySlot(EquipmentSlot.CHEST).isEmpty()){
            int dye=BowRig.light(a.mode);
            bracer(gear,a.side==1?model.rightArm:model.leftArm,a.side,dye,true);
            if(a.lift>0||!x.getItemInHand(hand==InteractionHand.MAIN_HAND?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND).is(Items.BOW))
                bracer(gear,a.side==1?model.leftArm:model.rightArm,-a.side,dye,false);
        }
        rig.build(stack.isEnchanted(),a.mode!=0||a.stretch>.96);
        drawArrows(rig,a,a.arrow&&x.getProjectile(stack).is(Items.SPECTRAL_ARROW));
        pose.popPose();return true;
    }
    public static boolean idle(LivingEntity x,ItemStack stack,HumanoidArm arm,PoseStack pose,MultiBufferSource src,int light){
        if(!stack.is(Items.BOW))return false;
        var hand=x.getMainArm()==arm?InteractionHand.MAIN_HAND:InteractionHand.OFF_HAND;
        return carry(pose,src,light,x,sample(x,hand,true));
    }
    public static boolean layer(PoseStack pose,MultiBufferSource src,int light,LivingEntity x){
        return carry(pose,src,light,x,activePose(x));
    }
}
