package fw.aware;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.ClipContext;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

import static fw.aware.SteelPaint.*;
import static java.lang.Math.*;
import static northatlas.ArcherySkills.*;

@EventBusSubscriber(modid="frosteye",value=Dist.CLIENT)
public final class BowSight {
    static boolean obscured(Vec3 a,Vec3 b,double t){
        if(Haze.clouds.isEmpty())return false;
        Vec3 line=b.subtract(a);
        double length=max(.001,line.lengthSqr());
        for(var e:Haze.clouds.entrySet()){
            double u=t-e.getValue().start();
            if(u>e.getValue().duration()||u<0)continue;
            Vec3 d=e.getKey().subtract(a);
            double f=sat(line.dot(d)/length);
            double size=2.9*ease(u/5)*ease((e.getValue().duration()-u)/8);
            if(d.subtract(line.scale(f)).lengthSqr()<size*size)return true;
        }
        return false;
    }
    static void guide(SteelPaint b,float dt,double t){
        var m=Minecraft.getInstance();var p=m.player;
        int rank=BowView.rank(ARC);
        if(rank==0||m.options.hideGui||m.screen!=null||p==null||p.isSpectator()||p!=m.getCameraEntity()
            ||!p.isUsingItem()||!Archery.bow(p.getUseItem())||p.getTicksUsingItem()<20)return;
        Vec3 eye=p.getEyePosition(dt);
        double range=rank==1?8:14;
        int mode=BowView.mode,hue=BowRig.light(mode);
        double power=.9*ease((p.getTicksUsingItem()-19+dt)/3.);
        var stop=BowArc.trace(p,eye,p.getViewVector(dt),range,(x,y,total)->{
            double length=x.distanceTo(y);
            if(length<.0001||obscured(eye,y,t))return;
            double gap=.55;
            for(double d=(t*.068-total)%gap-gap;d<length;d+=gap){
                double a=max(0,d),c=min(length,d+.33);
                if(c<a+.001)continue;
                double u=total+a;
                double intensity=power*ease((u-.31)/.85)*(.63+.36*ease(u/5))*(1-.5*ease((u-range+2)/2));
                Vec3 from=x.lerp(y,a/length),to=x.lerp(y,c/length);
                double w=.00135*max(1.15,b.eye.distanceTo(from));
                b.line(from,to,w*1.78,w*2.8,INK,.34*intensity,.78*intensity);
                b.line(from,to,w*.57,w*1.42,hue,.53*intensity,.96*intensity);
            }
        });
        if(obscured(eye,stop.at(),t)||stop.distance()<.6)return;
        if(stop.wall()!=null||stop.target()){
            var at=stop.at().add(eye.subtract(stop.at()).normalize().scale(.024));
            double r=max(.008,.0038*b.eye.distanceTo(at))*(.93+.09*sin(t*.4));
            b.star(at,r*1.3,INK,.91*power,PI*.25);
            b.star(at,r,hue,power,PI*.25);
        }
        if(mode!=WIRE||BowView.remaining!=1||stop.wall()==null)return;
        // Only the owner sees this preview. A series of short stitches
        // distinguishes the proposed span from a taut, live tripwire.
        var wall=stop.wall();
        Vec3 normal=Vec3.atLowerCornerOf(wall.getDirection().getNormal());
        Vec3 end=stop.at().add(normal.scale(.095));
        for(var c:BowView.cues)if(c.signal().kind()==BowSignal.FIRST){
            Vec3 start=c.signal().at(),axis=end.subtract(start);
            double d=axis.length();if(d<.62||d>8.0001||obscured(start,end,t))return;
            Vec3 v=axis.normalize();
            if(!wall.getDirection().getAxis().isHorizontal()||v.dot(c.signal().other())<.2||v.dot(normal)>-.2
                    ||!p.level().getBlockState(wall.getBlockPos()).isFaceSturdy(p.level(),wall.getBlockPos(),wall.getDirection()))return;
            if(p.level().clip(new ClipContext(start,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()!=net.minecraft.world.phys.HitResult.Type.MISS)return;
            for(double i=(t*.034)%.33;i<d;i+=.33){
                Vec3 a=start.add(v.scale(i)),z=start.add(v.scale(min(i+.19,d)));
                b.line(a,z,.012,.012,INK,.38,.42);b.line(a,z,.004,.009,GOLD,.54,.93);
            }
            return;
        }
    }
    static void pip(GuiGraphics g,int x,int y,int c,boolean on){
        g.fill(x-1,y-2,x+2,y+3,0xba152539);g.fill(x-2,y-1,x+3,y+2,0xba152539);
        g.fill(x-1,y,x+2,y+1,tint(c,on?.97:.5));
        g.fill(x,y-1,x+1,y+2,tint(c,on?.97:.5));
        g.fill(x,y,x+1,y+1,on?0xffffffff:0xff152539);
    }
    @SubscribeEvent public static void hud(RenderGuiEvent.Post event){
        var mc=Minecraft.getInstance();var p=mc.player;
        if(BowView.ranks==0||p==null||p.isSpectator()||mc.options.hideGui||mc.screen!=null||!mc.options.getCameraType().isFirstPerson())return;
        int mode=BowView.mode;
        boolean draw=p.isUsingItem()&&Archery.bow(p.getUseItem());
        if(!draw&&mode==0)return;
        var g=event.getGuiGraphics();
        int x=g.guiWidth()/2,y=g.guiHeight()/2;
        double charge=draw?sat((p.getTicksUsingItem()+mc.getTimer().getGameTimeDeltaPartialTick(false))/20.):0;
        int hue=BowRig.light(mode);
        if(draw){
            int d=(int)round(9+7*(1-ease(charge)));
            for(int s:new int[]{-1,1}){
                int dx=x+s*d;
                double a=.73*ease(charge/.22);
                g.fill(dx-1,y-3,dx+2,y+4,tint(INK,a*.69));
                g.fill(dx,y-2,dx+1,y+3,tint(charge>=1?hue:IVORY,a));
                int edge=dx+s;
                g.fill(edge,y-3,edge+1,y-1,tint(hue,a));
                g.fill(edge,y+2,edge+1,y+4,tint(hue,a));
            }
        }
        if(mode==0)return;
        int count=mode==WIRE?2:mode==RAPID?3:max(BowView.remaining,1);
        for(int i=0;i<count;i++)pip(g,x+3*(2*i-count+1),y+15,hue,i<BowView.remaining);
    }
}
