package fw.aware;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.*;
import net.minecraft.client.player.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import static fw.aware.NorthArms.*;
import static fw.aware.IronDance.*;

/** World-space grip points in the hand camera. Every contact is transformed with the same rigid frame as its weapon. */
@EventBusSubscriber(modid="frosteye",value=Dist.CLIENT)
public final class WinterHands {
    static final float DEG=Mth.DEG_TO_RAD;
    static float ease(float v){v=Mth.clamp(v,0,1);return v*v*(3-2*v);}
    static float ramp(float p,float a,float b){return ease((p-a)/(b-a));}
    static float bump(float t,float a,float b,float c){return t<=b?ramp(t,a,b):1-ramp(t,b,c);}
    static boolean longHaft(int i){return i==6||i==8||i==15||i==16||i==18||i==19;}
    public static boolean customStrike(){
        Minecraft m=Minecraft.getInstance();
        if(m==null||m.player==null)return false;
        if(!m.options.getCameraType().isFirstPerson())return false;
        if((Object)m instanceof net.bettercombat.api.MinecraftClient_BetterCombat bc){
            var hand=bc.getCurrentAttackHand();
            if(hand!=null)return hand.itemStack().getItem() instanceof Blade;
        }
        return m.player.getMainHandItem().getItem() instanceof Blade;
    }
    static net.bettercombat.api.AttackHand previous;
    static float position=1,change=.05f;
    static int tick;
    static AbstractClientPlayer latest;
    // A stack of spare arrows uses the same bow arm in vanilla. The arrow on the shelf
    // represents that stack during a draw. Never draw the spare across the opposite arm.
    public static boolean archerHand(AbstractClientPlayer p){
        return p.getMainHandItem().getItem() instanceof BowItem && id(p.getMainHandItem())==20
            && p.getOffhandItem().getItem() instanceof ArrowItem;
    }
    // With a real second item, keep the bow on the wrist selected by its inventory slot.
    // The string hand alone releases its other item during the draw. No stack is moved.
    static boolean cradle(AbstractClientPlayer p,boolean off){
        return !off&&(p.getOffhandItem().isEmpty()||archerHand(p));
    }
    static boolean pulling(AbstractClientPlayer p,boolean off){
        return p.isUsingItem()&&off==(p.getUsedItemHand()==InteractionHand.OFF_HAND)&&id(p.getUseItem())==20;
    }
    public static boolean hideSpare(AbstractClientPlayer p,boolean off){
        return off&&archerHand(p)||pulling(p,!off);
    }
    @SubscribeEvent(priority=EventPriority.HIGH)
    public static void hands(RenderHandEvent e){
        Minecraft mc=Minecraft.getInstance();var p=mc.player;
        if(p==null||e.isCanceled()||!(mc.getCameraEntity()==p))return;
        boolean off=e.getHand()==InteractionHand.OFF_HAND;
        if(hideSpare(p,off)){e.setCanceled(true);return;}
        float since=p.tickCount+e.getPartialTick()-lastDraw;
        if(!p.isUsingItem()&&p==latest&&bowActor==p.getId()&&bowSide==(off?1:-1)&&since>=0&&since<5.4f
                &&id(off?p.getMainHandItem():p.getOffhandItem())==20){
            e.setCanceled(true);return;
        }
        ItemStack s=e.getItemStack();int i=id(s);
        if(i==0||plan(i).gun())return;
        int side=off?-1:1;
        boolean free=p.getItemInHand(off?InteractionHand.MAIN_HAND:InteractionHand.OFF_HAND).isEmpty()||!off&&i==20&&archerHand(p);
        // Vanilla decides which hands to show for a drawn crossbow, a map or an occupied offhand.
        var r=new Rig(p,s,i,side,off,free,e);
        r.render();
        e.setCanceled(true);
    }
    // Position of the most recent draw. On release the arrow vanishes immediately, the
    // drawing fingers open and continue backwards, then both hands lower into the carry pose.
    static int bowActor=-1,bowSide;
    static float lastDraw=-100,force;
    static final class Rig{
        final LocalPlayer player;
        final ItemStack stack;
        final PoseStack pose;final MultiBufferSource source;
        final int i,side,value,extra,light;
        final boolean off,free,drawn,loaded,awake;
        final float t,dt,sway,use,pull,drop;
        final float gear;
        float phase=1;
        String move="";
        float wind,reach,travel,arc,kick;
        final Vector3f joint=new Vector3f();
        final Quaternionf basis=new Quaternionf();
        float scale;
        Rig(LocalPlayer p,ItemStack s,int raw,int lr,boolean secondary,boolean spare,RenderHandEvent e){
            i=raw;player=p;stack=s;side=lr;off=secondary;free=spare;
            pose=e.getPoseStack();source=e.getMultiBufferSource();light=e.getPackedLight();
            dt=e.getPartialTick();t=clock();
            var d=AuroraArms.status(p.getId(),primary(i));
            value=d==null?0:d.value();
            var n=info(s);
            extra=i==14?n.getInt("stone0")|(n.getInt("stone1")<<4):d==null?0:i==5?d.flags():d.extra();
            awake=n.getBoolean("awake");
            use=AuroraArms.gesture(p.getId(),primary(i));
            drawn=p.isUsingItem()&&p.getUsedItemHand()==e.getHand()&&p.getUseItem().getItem()==s.getItem();
            loaded=i==7&&CrossbowItem.isCharged(s);
            float progress=loaded?1:!drawn?0:Mth.clamp((p.getTicksUsingItem()+dt)/(i==5?5f:i==7?CrossbowItem.getChargeDuration(s,p):20f),0,1);
            pull=i==20?Mth.lerp(.46f,progress,ease(progress)):progress;
            sway=wave(t*.083f+side*.6f);
            gear=Math.min(1,e.getEquipProgress());
            attack(e);
            // The vanilla equip timer also drops during cooldown. It should not pull a swinging blade out of the palm.
            drop=phase<1?.035f*gear:s.getItem() instanceof Blade?.62f*ramp(gear,.28f,.99f):gear;
        }
        void attack(RenderHandEvent e){
            Object game=Minecraft.getInstance();
            if(player!=latest){previous=null;position=1;tick=-1;bowActor=-1;lastDraw=-100;latest=player;}
            float contact=.43f;
            if(game instanceof net.bettercombat.api.MinecraftClient_BetterCombat bc&&bc.isWeaponSwingInProgress()){
                float x=bc.getSwingProgress();
                if(player.tickCount!=tick){
                    tick=player.tickCount;
                    if(x<position-.005f){previous=null;change=.055f;}
                    else if(x>position&&x-position<=.42f)change=x-position;
                    position=x;
                }
                var attack=bc.getCurrentAttackHand();
                if(attack!=null)previous=attack;
                if(previous!=null&&previous.isOffHand()==off&&id(previous.itemStack())==i){
                    String a=previous.attack().animation();
                    move=a==null?"right":a.substring(a.lastIndexOf('_')+1);
                    contact=Mth.clamp((float)previous.upswingRate(),.18f,.78f);
                    phase=Mth.clamp(x+change*dt,0,1);
                }
            }else{
                previous=null;position=1;
                float swing=e.getSwingProgress();
                if(swing>0&&swing<1){
                    phase=swing;
                    move=switch(i){case 4,8->"stab";case 6,9,14,15,19->"slam";case 12,22->"left";default->"right";};
                }
            }
            if(phase>=1)return;
            float v=phase<contact?.49f*phase/contact:.49f+.51f*(phase-contact)/(1-contact);
            wind=bump(v,0,.32f,.52f);
            reach=bump(v,.315f,.50f,.76f);
            travel=bump(v,.39f,.64f,1);
            arc=travel-wind*.57f;
            kick=bump(v,.45f,.53f,.68f)*.36f;
        }
        void align(float x,float y,float z,float pitch,float roll,float yaw,float size,float pivot){
            basis.identity().rotateZ(roll*DEG).rotateX(pitch*DEG).rotateY(yaw*DEG);
            scale=size;
            joint.set(0,-pivot*size,0).rotate(basis).add(x,y,z);
        }
        Vector3f point(float x,float y,float z){return new Vector3f(x*scale,y*scale,z*scale).rotate(basis).add(joint);}
        Vector3f axis(){return basis.transformPositiveY(new Vector3f());}
        int accent(){return i==22?0xffc15e:plan(i).color();}
        void grip(int lr,float pos,float amount){
            Mitten.hand(player,pose,source,light,lr,point(0,pos,0),axis(),"hold",amount,accent());
        }
        void item(){
            pose.pushPose();
            pose.translate(joint.x,joint.y,joint.z);pose.mulPose(basis);
            pose.scale(scale,scale,scale);
            if(i==12)reflection(pose,source,t,use,player,OverlayTexture.NO_OVERLAY);
            mesh(i,pose,ItemRenderer.getFoilBufferDirect(source,CUT,true,stack.hasFoil()),light,
                OverlayTexture.NO_OVERLAY,t,awake,value,extra,pull,use,loaded||i==20&&drawn,false);
            pose.popPose();
        }
        void render(){
            pose.pushPose();
            // Use one physical frame for all asymmetrical implements, including the offhand.
            if(player.getMainArm()==HumanoidArm.LEFT)pose.scale(-1,1,1);
            var view=Minecraft.getInstance().getWindow();
            float narrow=Mth.clamp((1.72f-(float)view.getWidth()/Math.max(1,view.getHeight()))*.33f,0,.295f);
            if(i!=20){
                pose.translate(0,-.39f*narrow,-narrow);
                HandView.shift(pose,side);
            }
            // The hand camera already includes vanilla walking, turning and hurt tilt.
            pose.translate(.0038f*wave(t*.058f),.005f*sway-.34f*drop-.032f,.078f*drop-.037f);
            turn(pose,9*drop,0,-6*side*drop);
            switch(i){
                case 5->shield();
                case 7->crossbow();
                case 20->bow(narrow);
                case 17->sun();
                case 16->{if(value==1){wolf(side);if(free)wolf(-side);}else heavy();}
                case 6,8,15,18,19->heavy();
                default->light();
            }
            pose.popPose();
        }
        void light(){
            boolean twin=i==11||i==22;
            float size=switch(i){case 1,9->.0321f;case 3,13->.0275f;case 4->.0281f;case 11,22->.0296f;
                case 12->.0331f;case 14->.0265f;default->.031f;};
            float pitch=switch(i){case 1->-30;case 3->-42;case 4->-48;case 9->-27;case 11->-36;case 22->-45;
                case 12->-54;case 13->-25;case 14->-31;default->-30;};
            float roll=switch(i){case 1->-3;case 3->-9;case 4->1;case 9->-7;case 11->-3;case 22->-17;
                case 12->1;case 13->-12;case 14->-10;default->-4;};
            float yaw=switch(i){case 1->21;case 4->-58;case 9->23;case 11->-51;case 22->-61;case 12->-49;
                case 13->27;case 14->-54;default->21;};
            float x=twin?.438f:i==14?.413f:.421f;
            float y=i==22?-.295f:i==11?-.255f:i==14?-.268f:-.263f;
            float z=i==22?-.681f:twin?-.716f:-.709f;
            if(move.equals("stab")||move.equals("pierce")){
                x+=wind*.035f-reach*.235f-travel*.088f;
                y+=wind*.054f+reach*.158f+travel*.039f;
                z+=wind*.09f-reach*.32f-travel*.085f;
                pitch+=wind*18+reach*(-80-pitch)-travel*13;
                roll+=wind*21-reach*9;
                yaw+=reach*48;
            }else if(move.equals("high")||move.equals("slam")){
                x-=.17f*reach+.07f*travel;
                y+=wind*.348f+reach*.154f-travel*.066f;
                z+=wind*.06f-reach*.26f;
                pitch+=wind*48-64*reach-83*travel;roll+=15*reach;
            }else{
                float s=move.equals("left")?-1:1;
                x+=arc*(-.232f*s)+wind*(s<0?-.456f:0)-reach*.19f;
                y+=(move.equals("lift")?-.105f*wind+.1f*reach+.19f*travel:.11f*wind+.18f*reach-.034f*travel);
                z+=wind*.03f-.231f*reach-.098f*travel;
                pitch+=wind*22-(move.equals("lift")?84:48)*reach-(move.equals("lift")?8:33)*travel;
                roll+=s*(64*arc+20*reach);yaw+=s*(48*reach+25*travel);
            }
            x-=use*.094f;y+=use*.083f;z-=use*.08f;
            pitch+=7*use+1.6f*sway;roll+=use*13+1.26f*wave(t*.071f);
            float pivot=i==14?-2.33f:i==1?-.3f:i==11||i==22?-.6f:i==9?.16f:-.17f;
            align(side*x,y,z,pitch,roll*side,yaw*side,size,pivot);
            grip(side,pivot,i==12||i==1?.0326f:.031f);
            item();
        }
        void heavy(){
            boolean spear=i==8,scythe=i==18,lance=i==15,sword=i==19,club=i==16&&value==3;
            float size=club?.0273f:sword?.0271f:i==6?.0276f:scythe?.0278f:spear?.026f:.027f;
            float grip=spear?-3.2f:sword?2f:club?2.54f:lance?5.8f:scythe?4.1f:i==6?4.63f:3.85f;
            float support=spear?6.54f:sword?-3.2f:club?-3.12f:-3.41f;
            float pitch=spear?-54:lance?-39:scythe?-30:sword?-28:i==6?-31:-32;
            float roll=spear?30:lance?-48:scythe?-36:sword?-38:i==6?-35:-38;
            float yaw=scythe?108:i==16?-46:spear?6:i==6?-43:-54;
            float x=spear?.518f:sword||club?.394f:lance?.429f:scythe?.537f:.431f;
            float y=spear?-.28f:sword||club?-.245f:scythe?-.223f:lance?-.192f:-.207f;
            float z=spear?-.701f:sword?-.809f:scythe?-.842f:-.859f;
            if(move.equals("stab")||move.equals("pierce")){
                x-=.13f*reach+.055f*travel;
                y+=.095f*reach+.017f*wind;
                z-=.31f*reach-.065f*wind+.068f*travel;
                pitch+=wind*13+reach*(-81-pitch)-travel*10;roll+=reach*(53-roll)*.53f;
            }else if(move.equals("slam")||move.equals("high")){
                x+=wind*.036f-reach*.155f-travel*.11f;
                y+=wind*.293f+reach*.117f-.14f*travel;
                z+=wind*.092f-reach*.296f;
                pitch+=wind*56-55*reach-64*travel;
                roll+=21*reach;
            }else{
                float s=move.equals("left")?-1:1;
                x+=s*(-.27f*arc)-.23f*reach+(s<0?-.44f*wind:0);
                y+=wind*.084f+reach*.073f-travel*.04f;
                z+=wind*.051f-.18f*reach;
                pitch+=wind*32-44*reach-26*travel;
                roll+=s*(71*arc+28*reach);yaw+=s*31*reach;
            }
            x-=use*.118f;y+=use*(spear?.103f:.131f);z-=.198f*use;
            pitch-=use*(i==6||lance?47:spear?22:14);
            roll+=use*14+1.6f*sway;
            align(side*x,y,z,pitch,roll*side,yaw*side,size,grip);
            grip(side,grip,club?.032f:i==6?.031f:.029f);
            if(free)grip(-side,support,club?.032f:.029f);
            item();
        }
        void shield(){
            float b=ease(pull),size=.0288f;
            float x=(.494f-b*.153f-.096f*use)*side,y=-.333f+.099f*b+.042f*use,z=-.747f-.091f*b-.21f*use;
            align(x,y,z,-12+8*b,side*(13-11*b),side*(133+27*b),size,0);
            joint.add(new Vector3f(0,0,3.31f*scale).rotate(basis));
            Mitten.hand(player,pose,source,light,side,point(0,0,-3.31f),axis(),"hold",.033f,accent());
            item();
        }
        void crossbow(){
            float draw=drawn&&!loaded?pull:0,b=loaded?1:0;
            float hand=side;
            align(hand*(.392f-.154f*b+.039f*draw),-.252f+.022f*b-.014f*draw,-.715f-.067f*b,
                -84-5*b+draw*23,hand*(4-4*b+draw*8),0,.0305f,0);
            basis.premul(new Quaternionf().rotateY(hand*(16-6*b+draw*9)*DEG));
            Mitten.hand(player,pose,source,light,side,point(0,-.12f,-2.62f),basis.transformPositiveZ(new Vector3f()),"point",.034f,accent());
            if(free){
                float catchUp=bump(draw,0,.24f,1);
                Vector3f hold=point(0,7.61f,-2.38f);
                if(drawn)hold.lerp(point(-1.9f*side,4.87f-4.1f*draw,2.24f),Math.min(1,catchUp*1.55f));
                Mitten.hand(player,pose,source,light,-side,hold,new Vector3f(.056f,1,-.28f),drawn?"pinch":"hold",.032f,accent());
            }
            item();
        }
        void bow(float narrow){
            float now=player.tickCount+dt;
            if(drawn){
                bowActor=player.getId();bowSide=side;lastDraw=now;force=pull;
            }
            float elapsed=now-lastDraw;
            boolean release=!drawn&&bowActor==player.getId()&&bowSide==side&&elapsed>=0&&elapsed<8;
            float b=release?force*(1-ramp(elapsed,.9f,8)):pull;
            float lift=ease(b*1.22f);
            float snap=release?force*bump(elapsed,0,1.04f,4.2f):0;
            if(!off&&!cradle(player,false))pose.scale(-1,1,1);
            // Keep the nock, arrow shelf and point in one plane through the whole draw.
            // At full draw the shaft runs from the shooter's cheek to just under the reticle.
            float depth=HandView.depth()+narrow,aim=1-lift;
            pose.translate(-.41f*depth*aim,-.41f*depth*aim,-depth*(1-.63f*lift));
            float x=-.437f+.354f*lift;
            float y=-.276f+.149f*lift+.007f*snap;
            float z=-.755f-.214f*b-.019f*snap;
            float pitch=-4.5f+16*lift-1.6f*snap;
            float yaw=125-29.4f*lift;
            float roll=3.5f*aim+2.5f*lift;
            align(x,y,z,pitch,roll,yaw,.0315f,ConstellationRig.HANDLE);
            Mitten.hand(player,pose,source,light,-1,point(0,ConstellationRig.HANDLE,0),axis(),"hold",
                .031f,accent(),new Vector3f(-.74f,-.604f,-.11f));
            if(drawn||release&&elapsed<5.4f){
                var pos=point(ConstellationRig.nock(release?force:pull),ConstellationRig.REST,ConstellationRig.SHELF);
                if(release){
                    float follow=ramp(elapsed,0,5.4f);
                    pos.add(.063f*snap+.32f*follow,-.019f*snap-.81f*follow,.042f*snap+.049f*follow);
                }
                Mitten.hand(player,pose,source,light,1,pos,axis(),release?"loose":"draw",.0258f,accent(),
                    new Vector3f(.97f,-.475f,-.094f));
            }
            item();
        }
        void wolf(int lr){
            float strike=lr==side?reach:0;
            align(lr*(.409f-.137f*strike-.044f*use),-.249f+.044f*use+.135f*strike,
                -.701f-.22f*strike-.083f*use,-52-22*strike,lr*(8-14*use),lr*-9,.0302f,0);
            Mitten.hand(player,pose,source,light,lr,point(0,-1.61f,0),axis(),"claw",.038f,accent());
            item();
        }
        void sun(){
            var open=new Vector3f(side*(.478f-.16f*use-.19f*reach),-.308f+.079f*use+.106f*reach,-.763f-.21f*use-.18f*reach);
            Mitten.hand(player,pose,source,light,side,open,new Vector3f(0,1,0),"open",.031f,accent());
            align(open.x,-.226f+.102f*use+.095f*reach+wave(t*.14f)*.013f,open.z-.023f,-6+12*use,side*(4*sway),side*-24,.0261f,0);
            item();
        }
    }
}
