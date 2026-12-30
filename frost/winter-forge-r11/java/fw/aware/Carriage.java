package fw.aware;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.*;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import static fw.aware.NorthArms.*;
import static fw.aware.WinterHands.*;

/**
 * Work in the same frame as the rendered player. A model may have slim arms, a rotated torso,
 * a custom arm pose or an item animation. Capture both wrists before vanilla inserts the tool,
 * then express them in the final item coordinate system. Never stretch a weapon between frames.
 */
public final class Carriage {
    record Frame(AbstractClientPlayer actor,ItemStack item,HumanoidArm arm,Matrix4f body,Vector3f main,Vector3f other){}
    private static Frame current; // the item hand layer is synchronous on the render thread
    private static Vector3f wrist(PlayerModel<?> model,HumanoidArm arm,PoseStack pose,boolean forward){
        pose.pushPose();
        model.translateToHand(arm,pose);
        var v=new Vector3f(arm==HumanoidArm.RIGHT?-.053f:.053f,forward?.565f:.503f,-.024f).mulPosition(pose.last().pose());
        pose.popPose();
        return v;
    }
    public static void begin(AbstractClientPlayer p,ItemStack s,HumanoidArm arm,PoseStack pose,PlayerModel<?> m){
        current=null;
        if(s.isEmpty())return;
        int i=id(s);
        if(i==0||plan(i).gun())return;
        boolean off=arm!=p.getMainArm(),draw=i==20&&pulling(p,off),support=draw&&cradle(p,off);
        current=new Frame(p,s,arm,new Matrix4f(pose.last().pose()),
                wrist(m,arm,pose,draw&&!support),wrist(m,arm.getOpposite(),pose,support));
    }
    public static void end(ItemStack item){current=null;}
    static AbstractClientPlayer actor(ItemStack item){return current!=null&&current.item==item?current.actor:null;}
    static void set(ModelPart arm,float pitch,float yaw,float roll){
        arm.setRotation(pitch*DEG,yaw*DEG,roll*DEG);
    }
    static final float LEN2=.503f*.503f+.024f*.024f+.053f*.053f;
    static Vector3f pivot(ModelPart a,int side,boolean slim){
        return new Vector3f(a.x+(slim?side*.5f:0),a.y,a.z).div(16);
    }
    static void alignArm(ModelPart a,int d,Vector3f v){alignArm(a,d,v,.503f);}
    static void alignArm(ModelPart a,int d,Vector3f v,float len){
        double r=Math.hypot(len,.024);
        double x=Math.atan2(.024,len)-Math.acos(Mth.clamp(v.y/r,-1,1));
        double y=Math.atan2(-.053*d,-len*Math.sin(x)+.024*Math.cos(x))-Math.atan2(v.x,-v.z);
        a.setRotation((float)x,(float)y,0);
    }
    static float rangedPull(AbstractClientPlayer p,int i,float t,ItemStack s){
        if(i==7&&CrossbowItem.isCharged(s))return 1;
        if(!p.isUsingItem()||p.getUseItem().getItem()!=s.getItem())return 0;
        float rate=(p.getTicksUsingItem()+t%1)/(i==7?CrossbowItem.getChargeDuration(s,p):20f);
        return Mth.clamp(rate,0,1);
    }
    static Quaternionf target(AbstractClientPlayer p,int i,float pull,int d,boolean using,boolean loaded){
        float turn=Mth.clamp(Mth.wrapDegrees(p.getYHeadRot()-p.yBodyRot),-54,54);
        float tilt=Mth.clamp(p.getXRot(),-72,72);
        boolean bow=i==20;
        float angle=bow?(using?1:.15f):(loaded?1:.56f);
        float cant=bow?d*(using?0:8):0;
        return new Quaternionf().rotateY(-turn*angle*DEG)
            .rotateX((tilt*angle+(bow?0:loaded?0:using?-12:15))*DEG)
            .rotateZ(cant*DEG).rotateY(bow?90*DEG:0).rotateX(bow?180*DEG:-90*DEG);
    }
    static void shoulder(ModelPart arm,Vector3f off,int side,boolean slim){
        arm.x=off.x*16-(slim?side*.5f:0);arm.z=off.z*16;
    }
    // A Minecraft arm is rigid. Keep the rear shoulder outside the ribcage and the
    // drawing hand next to the cheek. Rotate both of them with the shooter's aim.
    static void archery(PlayerModel<?> m,int d,float pull,float look,Quaternionf q,boolean slim){
        var a=d>0?m.leftArm:m.rightArm;
        var b=d>0?m.rightArm:m.leftArm;
        float tension=ease(pull),k=ConstellationRig.PUBLIC_SCALE;
        m.body.yRot=d*(.22f+.768f*tension)-look;
        m.jacket.copyFrom(m.body);
        var pivot=new Vector3f(d*(.268f-.124f*tension),a.y/16f,-.136f-.142f*tension).rotateY(-look);
        shoulder(a,pivot,-d,slim);
        var lead=new Vector3f(1,.123f-.035f*pull,d*(.804f-.286f*tension)).rotate(q)
            .normalize(Mth.sqrt(LEN2+.565f*.565f-.503f*.503f));
        alignArm(a,-d,lead,.565f);
        var target=new Vector3f(ConstellationRig.nock(pull)*k,(ConstellationRig.REST-ConstellationRig.HANDLE)*k,d*ConstellationRig.SHELF*k)
            .rotate(q).add(lead).add(pivot).rotateY(look);
        // Keep a full-width wrist even with the narrow player skin.
        float x=-d*(.308f-.033f*tension),y=b.y/16f;
        float dx=target.x-x,dy=target.y-y;
        float z=target.z+Mth.sqrt(Math.max(.003f,LEN2-dx*dx-dy*dy));
        var back=new Vector3f(x,y,Mth.clamp(z,-.045f,.292f)).rotateY(-look);
        shoulder(b,back,d,slim);
        alignArm(b,d,target.rotateY(-look).sub(back).normalize(Mth.sqrt(LEN2)));
    }
    // Crossbow. Intersect the two spheres of reach to place the support wrist under the stock.
    static void ranged(AbstractClientPlayer p,PlayerModel<?> m,int i,int d,float t,boolean using,ItemStack s){
        boolean bow=i==20,loaded=!bow&&CrossbowItem.isCharged(s);
        float pull=rangedPull(p,i,t,s);
        boolean slim=p.getSkin().model()==net.minecraft.client.resources.PlayerSkin.Model.SLIM;
        var q=target(p,i,pull,d,using,loaded);
        float twist=Mth.clamp(Mth.wrapDegrees(p.getYHeadRot()-p.yBodyRot),-54,54)*DEG;
        if(bow){archery(m,d,pull,twist,q,slim);return;}
        Vector3f gap=new Vector3f(0,.302f,.01f);
        if(using&&!loaded){
            float draw=Math.min(1,bump(pull,0,.24f,1)*1.57f);
            gap.lerp(new Vector3f(-.055f*d,(3.83f-3.63f*pull)*.039f,.189f),draw);
        }
        var front=new Vector3f(0,1,0).rotate(q);
        gap.rotate(q);
        float turn=d*(float)Math.asin(Mth.clamp(-gap.z/.62f,-.89f,.89f))-twist*.42f;
        m.body.yRot=turn;m.jacket.copyFrom(m.body);
        m.rightArm.x=-5*Mth.cos(turn);m.rightArm.z=5*Mth.sin(turn);
        m.leftArm.x=-m.rightArm.x;m.leftArm.z=-m.rightArm.z;
        int main=d;
        ModelPart a=main>0?m.rightArm:m.leftArm,b=main>0?m.leftArm:m.rightArm;
        var c=pivot(a,main,slim);var other=pivot(b,-main,slim);
        var chord=new Vector3f(other).sub(c).sub(gap);
        float dist=chord.length();
        if(dist<.0001f||dist*dist>=LEN2*4)return;
        var n=new Vector3f(chord).div(dist);
        front.y+=loaded?.114f:.293f;
        front.fma(-n.dot(front),n);
        if(front.lengthSquared()<1e-4)return;
        var firstOffset=front.normalize(Mth.sqrt(LEN2-.25f*dist*dist)).fma(.5f,chord);
        var secondOffset=new Vector3f(firstOffset).sub(chord);
        alignArm(a, main,firstOffset);
        alignArm(b,-main,secondOffset);
    }
    public static void adjust(AbstractClientPlayer p,PlayerModel<?> m,float t,float yaw,float pitch){
        if(p.isSwimming()||p.isFallFlying()||p.isSleeping()||p.isAutoSpinAttack()||p.isSpectator())return;
        ItemStack s=p.getMainHandItem();
        int i=id(s);
        // The rear wrist establishes the optical axis, whichever inventory slot holds the bow.
        boolean offDraw=pulling(p,true),mainDraw=pulling(p,false);
        if(mainDraw||offDraw){
            var held=offDraw?p.getOffhandItem():s;
            int rear=p.getMainArm()==HumanoidArm.RIGHT?1:-1;
            if(mainDraw&&!cradle(p,false))rear=-rear;
            ranged(p,m,20,rear,t,true,held);
            m.rightSleeve.copyFrom(m.rightArm);m.leftSleeve.copyFrom(m.leftArm);
            return;
        }
        if(i!=5&&i!=7&&i!=16&&i!=17&&i!=20)return;
        boolean right=p.getMainArm()==HumanoidArm.RIGHT,free=p.getOffhandItem().isEmpty()||i==20&&archerHand(p);
        int d=right?1:-1;float drift=1.44f*Mth.sin(t*.09f);
        boolean using=p.isUsingItem()&&p.getUsedItemHand()==InteractionHand.MAIN_HAND;
        if(p.isUsingItem()&&!using)return;
        float reach=using?p.getTicksUsingItem()+t%1:0;
        var a=right?m.rightArm:m.leftArm;
        var b=right?m.leftArm:m.rightArm;
        float tilt=Mth.clamp(pitch,-58,58),pan=Mth.clamp(yaw,-54,54);
        if(free&&i==7)ranged(p,m,i,d,t,using,s);
        else if(i==7){
            boolean loaded=CrossbowItem.isCharged(s);
            float pull=using?Mth.clamp(reach/CrossbowItem.getChargeDuration(s,p),0,1):loaded?1:0;
            float aim=loaded?1:0;
            set(a,-46-12*pull-8*aim+drift+tilt*.53f,(-43+3*aim)*d+pan*.69f,-5*d);

        }else if(i==20){
            set(a,-29+drift+tilt*.33f,-9*d,-6*d);
            if(free){set(a,drift+2,0,-4*d);set(b,-34+drift+tilt*.18f,d*8,d*6);}
        }else if(i==5){
            float block=ease(reach/5);
            set(a,-37-38*block+drift+tilt*(.13f+.62f*block),d*(7-38*block)+pan*.68f*block,d*(6-10*block));
        }else if(i==17&&m.attackTime<=0){
            set(a,-63+drift+tilt*.29f-22*AuroraArms.gesture(p.getId(),17),d*-8+pan*.42f,d*5);
        }else if(i==16){
            var st=AuroraArms.status(p.getId(),16);
            if(st==null||st.value()!=1||!free||m.attackTime>0)return;
            set(a,-54+drift+tilt*.25f,d*-9,d*-6);
            set(b,-39+tilt*.22f-drift,d*6,d*6);
        }else return;
        m.rightSleeve.copyFrom(m.rightArm);m.leftSleeve.copyFrom(m.leftArm);
    }
    static Quaternionf across(Vector3f y,Vector3f x,Vector3f backup){
        y.normalize();
        Vector3f z=new Vector3f(x).cross(y);
        if(z.lengthSquared()<.001f)z.set(backup).cross(y);
        if(z.lengthSquared()<.0001f)return new Quaternionf().rotationTo(new Vector3f(0,1,0),y);
        z.normalize();x.set(y).cross(z).normalize();
        return Mitten.axes(x,y,z);
    }
    static Vector3f dir(Matrix4f frame,float x,float y,float z){return new Vector3f(x,y,z).mulDirection(frame).normalize();}
    static boolean place(ItemStack stack,int i,int value,PoseStack pose,int side,float pull,float use,float t){
        Frame frame=current;
        if(frame==null||frame.item()!=stack)return false;
        int d=frame.arm==HumanoidArm.RIGHT?1:-1;
        var actor=frame.actor;
        boolean free=(frame.arm==actor.getMainArm()?actor.getOffhandItem():actor.getMainHandItem()).isEmpty()||i==20&&archerHand(actor);
        Matrix4f inv=new Matrix4f(pose.last().pose()).invert();
        if(!inv.isFinite())return false;
        var root=inv.mul(frame.body,new Matrix4f());
        Vector3f h=new Vector3f(frame.main).mulPosition(inv);
        Vector3f towards=new Vector3f(frame.other).mulPosition(inv).sub(h);
        float dist=towards.length();
        var up=dir(root,0,-1,0);
        var ahead=dir(root,0,0,-1);
        var outside=dir(root,-1,0,0);
        float k=switch(i){
            case 5->.041f;case 7->.039f;case 8,15->.041f;case 17->.033f;case 18->.0395f;
            case 19->.042f;case 20->ConstellationRig.PUBLIC_SCALE;case 1,11,12,22->.045f;
            default->.0425f;
        };
        float x=0,y=switch(i){case 11,22->-.62f;case 1->-.31f;case 14->-2.27f;default->0;},z=0;
        Quaternionf orient=new Quaternionf();
        float look=Mth.clamp(actor.getXRot(),-61,61)*DEG;
        if(i==5){
            Vector3f n=dir(root,-d*(.88f-.63f*pull),.18f+Mth.sin(look)*pull,-.44f-.68f*pull);
            var tilt=new Vector3f(up).fma(.085f*d,outside);
            orient=Mitten.forearm(n,tilt);z=-3.31f;
        }else if(i==7||i==20){
            boolean bow=i==20;
            if(bow){
                if(cradle(actor,frame.arm!=actor.getMainArm()))h.add(towards);
                else d=-d;
            }
            var q=target(actor,i,pull,d,actor.isUsingItem()&&actor.getUseItem().getItem()==stack.getItem(),
                !bow&&CrossbowItem.isCharged(stack));
            var rotation=new Quaternionf().setFromUnnormalized(root);
            orient=rotation.mul(q);
            y=bow?ConstellationRig.HANDLE:-.12f;z=bow?0:-2.62f;
        }else if(i==17){
            orient=across(up,new Vector3f(outside).fma(.23f*d,ahead),ahead);
            h.fma(.114f+.01f*Mth.sin(t*.111f),up).fma(.062f,ahead);
        }else if(i==16&&value==1){
            y=-1.52f;
        }else if(longHaft(i)&&free&&dist>.065f){
            boolean back=i==8;
            Vector3f shaft=towards.normalize().mul(back?1:-1);
            Vector3f edge=switch(i){
                case 8,16->new Vector3f(outside).fma(-.18f*d,ahead);
                case 15->new Vector3f(ahead).negate().fma(.18f*d,outside);
                case 18->new Vector3f(ahead).fma(.31f*d,outside);
                default->new Vector3f(ahead).fma(-.15f*d,outside);
            };
            orient=across(shaft,edge,up);
            float separation=dist/k;
            y=switch(i){
                case 8->-3.42f;
                case 19->Math.min(3.54f,.5f*separation-.42f);
                case 6->Math.min(5.2f,.15f+.44f*separation);
                case 16->value==3?Math.min(3.52f,-.43f+.5f*separation):Math.min(7.5f,.79f+.46f*separation);
                case 15,18->Math.min(7.7f,.28f+.47f*separation);
                default->0;
            };
        }else{
            // Preserve the wrist rotation supplied by Better Combat for a one-handed stroke.
            orient.rotateX((i==4||i==12?-19:i==9||i==14?-2:-8)*DEG)
                .rotateY(d*(i==11||i==22?-74:i==1?-59:-86)*DEG).rotateZ(d*(4-4*use)*DEG);
            if(longHaft(i))y=i==8?0:i==19?1.46f:3.74f;
        }
        pose.translate(h.x,h.y,h.z);pose.mulPose(orient);pose.scale(k,k,i==20?d*k:k);pose.translate(-x,-y,-z);
        return true;
    }
}
