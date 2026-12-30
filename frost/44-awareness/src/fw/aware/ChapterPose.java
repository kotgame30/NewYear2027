package fw.aware;

import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import static java.lang.Math.*;
import static fw.aware.Chapters.*;
import static fw.aware.ChapterFX.*;
import static fw.aware.SteelPaint.*;

/** Pose additives applied after base locomotion, weapon handling and Better Combat.
 * Direction comes from dominant hand; the mask excludes actual gun ADS and screen camera. */
@EventBusSubscriber(modid="frosteye",value=Dist.CLIENT)
public final class ChapterPose {
    static final class Motion {
        float main,off,in,out,twist,lean,wide,bend,hands,brace,drive,roll,yaw,down;
        boolean present;
        void apply(ChapterView.Cue c,double time,boolean moving){
            var f=c.f;int id=f.skill();int phase=f.phase();
            double age=c.age(time),u=c.u(time);
            float a=(float)c.a(time,min(f.duration()*.32,4),min(f.duration()*.34,5));
            if(a<.003)return;
            if(phase==SWING&&(id==SPIRAL||id==RIPOSTE)){
                boolean left=f.value()<0;
                if(id==SPIRAL&&left)age+=19-f.duration()-8;
                double hit=id==RIPOSTE?4:6;
                float back=(float)(ease(age/(hit-1.6))*(1-ease((age-hit+2)/2.1)));
                float cross=(float)(ease((age-hit+1.6)/2.4)*(1-ease((age-hit-.6)/3.3)));
                float drag=(float)(ease((age-hit)/1.62)*(1-ease((age-hit-1)/3.47)));
                float m=.86f*a+1.21f*back+.49f*cross;
                float side=.88f*back-1.16f*cross-.26f*drag;
                if(left){off+=m;out+=side;main+=.66f*a;in-=.34f*a;}
                else{main+=m;in+=side;off+=.72f*a;out-=.26f*a;}
                twist+=(left?-1:1)*(.49f*back-.52f*cross-.13f*drag);
                lean+=.08f*a+.22f*cross;wide+=.17f*a;
                drive+=.23f*cross-.12f*back;yaw+=side*31*(left?-1:1);roll+=(left?-1:1)*(29*back-37*cross);
            }else if(phase==GUARD&&id==CROSS){
                brace+=a;lean+=.166f*a;wide+=.17f*a;
                main+=1.38f*a;off+=1.39f*a;in-=.65f*a;out-=.67f*a;
            }else if(phase==AURA&&id==RESCUE){
                bend+=.54f*a;wide+=.12f*a;lean+=.72f*a;down+=a;roll+=4*a;
            }else if(phase==STEP&&(id==DANCE||id==BREACH||id==CROSSING||id==IMPULSE||id==VANISH)){
                float q=(float)(a*sin(u*PI));
                lean+=(id==IMPULSE?-.18f:.34f)*q;
                wide+=.23f*q;twist+=(id==DANCE?.31f:-.18f)*q;
                roll+=(id==DANCE?8:-6)*q;drive-=.159f*q;
            }else if(phase==LINK&&(id==WRAP||id==RESCUE)){
                float pulse=(float)sin(age*.91);
                hands+=a;lean+=.27f*a;bend+=.18f*a;
                main+=(1.08f+.16f*pulse)*a;off+=(1.02f-.132f*pulse)*a;
                in-=.41f*a;out-=.33f*a;roll+=16*pulse*a;drive+=a*(.11+.066*pulse);
            }else if(phase==BUILD&&id==HONE){
                float stroke=(float)sin(age*PI/8);
                hands+=a;main+=(1.04f+.167f*stroke)*a;off+=(.82f+.096f*stroke)*a;
                in-=.41f*a;out-=.34f*a;lean+=a*(.21f+.044f*stroke);bend+=.085f*a;
                drive+=a*(.16f+.095f*stroke);yaw+=11*a;roll+=a*(8*stroke-22);
            }else if(phase==BUILD&&id==HALLMARK){
                float work=(float)Handwork.beat(age);
                float settle=(float)sin(PI*(age-9)/12);
                hands+=a;lean+=a*(.11f+.078f*work);bend+=a*(.064f+.036f*work);
                main+=a*(1.145f+.069f*work);off+=a*(1.66f-.69f*work);
                in-=.19f*a;out-=a*(.08f+.25f*work);twist+=a*(.097f-.135f*work+.028f*settle);
                wide+=.146f*a;
            }else if(phase==BUILD&&(id==SATCHEL||id==STONE||id==BUFFER||id==MIRROR||id==TEMPER)){
                float pulse=(float)sin(age*.25);
                hands+=a;lean+=.17f*a;bend+=.13f*a;drive+=a*(.16f+.04f*pulse);
                main+=(1.04f+.138f*pulse)*a;off+=(1.08f-.143f*pulse)*a;in-=.36f*a;out-=.32f*a;
                twist+=.058f*pulse*a;roll+=(6+12*pulse)*a;yaw+=7*a;
            }else if(phase==BUILD&&(id==CANVAS||id==SALVAGE||id==RIVET||id==SETTING||id==ZERO||id==MASTERWORK)){
                float cycle=(float)(age%12/12);
                float load=(float)(ease(cycle/.62)*(1-ease((cycle-.62)/.29)));
                hands+=a;main+=(.74f+.74f*load)*a;in-=.29f*a;off+=.83f*a;out-=.33f*a;
                drive+=.09f*a*(1-load);roll+=7*a*load;lean+=.27f*a;bend+=.14f*a;
            }else if(phase==BUILD&&(id==DAWN||id==CITADEL||id==SPLINTER||id==HORN||id==LANCE||id==OSSUARY)){
                float q=(float)ease((u-.4)/.48);
                hands+=a;main+=(.96f+.94f*q)*a;off+=(1.26f+.75f*q)*a;
                in+=a*(-.38f+.88f*q);out+=a*(-.35f+.81f*q);
                lean+=a*(.086f-.21f*q);drive+=(.24f*q-.11f)*a;wide+=.14f*a;
            }else if(phase==STANCE&&(id==KEEP||id==AEGIS)){
                lean+=.083f*a;wide+=.17f*a;bend+=.23f*a;
            }else if(phase==CAST&&(id==FIELD||id==CONSECRATE||id==VOW||id==COPY)){
                main+=a*(.79+.72*sin(PI*u));in+=.32f*a;hands+=.52f*a;
                twist-=.21f*a;lean+=.122f*a;drive+=.136f*a;roll+=12*a;
            }else return;
            present=true;
        }
    }
    static Motion motion(LivingEntity x){
        if(ChapterView.cues.isEmpty()||!(x instanceof Player)||x.isPassenger()||x.isSwimming()||x.isFallFlying()||x.isSleeping()||!x.isAlive())return null;
        Motion m=null;double t=SteelHud.clock();
        for(var c:ChapterView.cues){
            if(c.f.actor()!=x.getId())continue;
            if(m==null)m=new Motion();
            m.apply(c,t,x.getDeltaMovement().horizontalDistanceSqr()>.005);
        }
        return m!=null&&m.present?m:null;
    }
    public static void model(PlayerModel<?> p,LivingEntity x,float step){
        var m=motion(x);if(m==null)return;
        int sign=x.getMainArm()==HumanoidArm.RIGHT?1:-1;
        var a=sign==1?p.rightArm:p.leftArm;var b=sign==1?p.leftArm:p.rightArm;
        p.body.yRot+=sign*m.twist;p.body.xRot+=m.lean;
        p.head.xRot+=.49f*m.down;
        float plant=1-.62f*Math.clamp(step,0,1);
        p.rightLeg.zRot+=plant*m.wide;p.leftLeg.zRot-=plant*m.wide;
        p.rightLeg.xRot-=m.bend;p.leftLeg.xRot+=m.bend*.89f;
        p.body.y+=m.down*3.1f;p.head.y+=m.down*4.4f;a.y+=m.down*3.8f;b.y+=m.down*3.8f;
        a.xRot-=m.main;b.xRot-=m.off;
        a.yRot+=sign*(-m.in+m.twist);b.yRot+=sign*(m.out+m.twist);
        a.zRot+=sign*(.39f*m.brace+.17f*m.hands);
        b.zRot-=sign*(.47f*m.brace+.14f*m.hands);
        p.hat.copyFrom(p.head);p.rightSleeve.copyFrom(p.rightArm);p.leftSleeve.copyFrom(p.leftArm);
        p.rightPants.copyFrom(p.rightLeg);p.leftPants.copyFrom(p.leftLeg);p.jacket.copyFrom(p.body);
    }
    @SubscribeEvent public static void hand(RenderHandEvent e){
        var p=Minecraft.getInstance().player;if(p==null||Handwork.first(e))return;
        Motion m=motion(p);if(m==null)return;
        boolean main=e.getHand()==InteractionHand.MAIN_HAND;
        int sign=(p.getMainArm()==HumanoidArm.RIGHT)==main?1:-1;
        var v=e.getPoseStack();
        float lift=main?m.main:m.off,reach=main?m.in:m.out;
        v.translate(sign*(-.19*m.hands-.24*m.brace+.19*reach),.082*lift-.153*m.down+.024*m.lean,-m.drive);
        v.mulPose(Axis.YP.rotationDegrees((main?1:-1)*m.yaw*.66f));
        v.mulPose(Axis.XP.rotationDegrees(-lift*11+9*m.down));
        v.mulPose(Axis.ZP.rotationDegrees(sign*(m.roll*.7f+27*m.brace+13*m.hands)));
    }
}
