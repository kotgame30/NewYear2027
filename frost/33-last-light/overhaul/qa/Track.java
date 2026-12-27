package d03;

import java.lang.reflect.Method;
import net.minecraft.client.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.minecraft.world.entity.*;
import net.neoforged.neoforge.client.event.ViewportEvent;
import static java.lang.Math.*;

/**
 * An optional camera in the disposable demo client. Only adjusts the rendering
 * camera after player setup. Movement, combat, hit picks and the server still use the
 * real first-person eye and player yaw. Camera keys never enter the two game mods.
 */
final class Track {
    final GlassQA q;
    final Method position,rotation;
    record Lens(String name,Vec3 at,Vec3 aim,double fov,boolean test){}
    String last="";
    double time=-1,fov;
    Vec3 at,aim;

    Track(GlassQA qa)throws Exception{
        q=qa;
        position=Camera.class.getDeclaredMethod("setPosition",Vec3.class);
        rotation=Camera.class.getDeclaredMethod("setRotation",float.class,float.class,float.class);
        position.setAccessible(true);rotation.setAccessible(true);
    }
    void enable(){
        q.m.options.hideGui=true;
        q.m.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        q.m.options.bobView().set(false);
    }
    Vec3 pos(double x,double y,double z){return new Vec3(x,y,z);}
    Lens key(String id,double x,double y,double z,double X,double Y,double Z,double f){
        return new Lens(id,pos(x,y,z),pos(X,Y,Z),f,false);
    }
    Lens select(Walk w,Vec3 feet,float alpha,double now){
        Vec3 chest=feet.add(0,1.14,0);
        String chapter=w.leg<w.names.size()?w.names.get(w.leg):"arrival";
        double x=feet.x,y=feet.y,z=feet.z,t=(w.age-w.stageTick+alpha)/20;
        if(chapter.equals("stairs")){
            return new Lens("stairs",feet.add(2.44,2.4,4.32),feet.add(0,1.53,-1.34),61,true);
        }
        if(chapter.equals("atrium")){
            if(z> -2802)return key("door",2162.9,144.1,-2793.1,2168.5,142,-2787.25,61);
            return new Lens("atrium",feet.add(-1.06,2.75,5.12),feet.add(0,1.28,-2.16),62,true);
        }
        if(y>149&&z> -2820&&chapter.startsWith("petal")){
            if(x<2161)return key("west",2158.23,153.04,-2819.16,2154.6,151.05,-2815.5,52);
            if(x>2176)return key("east",2179.85,153.13,-2819.76,2182.42,150.88,-2815.64,52);
            return key("rose",2165.53,153.15,-2817.02,2168.48,150.95,-2812.594,52);
        }
        if(y>144&&x>2245&&z< -2831.5){
            if(x>2253)return key("vent",2258.55,148.38,-2833.97,2256.12,147.44,-2839.08,60);
            return key("pot",2253.15,148.42,-2834.83,2247.71,147.01,-2836.50,53);
        }
        if(x>2190&&x<2199&&y>139&&abs(z+2831.5)<2)return key("cage",2190.9,143.22,-2832.36,2195.32,142.26,-2831.33,63);
        if(y>134&&y<139&&x>2213){
            if(z> -2820)return new Lens("channel",feet.add(1.34,2.96,5.17),feet.add(.13,1.02,-1.11),63,true);
            return new Lens("beds",feet.add(-2.01,2.65,4.07),chest,60,true);
        }
        if(y>100&&y<112){
            if(x<2131&&x>2117&&z< -2838.32)
                return key("hearth",2125.45,105.49,-2838.31,2124.04,105.49,-2847.01,54);
            if(x<2116&&x>2103&&z> -2831.5)return key("drive",2106.42,105.47,-2829.61,2110.7,104.13,-2826.54,57);
            if(x<=2103&&z> -2831.5)return key("valve",2102.26,105.41,-2827.89,2097,104.55,-2826.59,49);
            if(x>2201&&x<2214&&abs(z+2829.5)<5)return key("glasskeeper",2212.58,105.61,-2824.7,2206.14,104.25,-2829.7,53);
            if(x>2227&&x<2244){
                if(z> -2827)return key("mirror1",2232.35,105.45,-2816.48,2234.5,104.49,-2822,54);
                return key("mirror2",2241.05,107.06,-2827.02,2234.68,105.56,-2831.58,52);
            }
            if(x>2244&&x<2258)return key("roseGate",2242.08,105.33,-2830.94,2249.68,104.72,-2831.61,61);
        }
        if(y<90&&x>2200&&z> -2798.5)return new Lens("arcade",feet.add(-5.3,1.87,.91),feet.add(.32,1.24,0),58,true);
        if(y<91&&z< -2823&&x>=2195&&x<2205.75)
            return key("crossing",2203.95,67.1,-2831.49,2189,67.77,-2831.56,51);
        if(y<95&&x<2195&&chapter.equals("boss")){
            LivingEntity target=null;
            for(var entity:q.m.level.entitiesForRendering()){
                if(entity instanceof LivingEntity a&&GlassQA.id(a).equals("fwnocturne:glazier")){target=a;break;}
            }
            Vec3 b=target==null?pos(2168.5,67.2,-2831.5):target.getPosition(alpha).add(0,2.1,0);
            Vec3 centre=chest.lerp(b,.55);
            double distance=chest.distanceTo(b);
            double r=min(12.74,5.83+.47*distance);
            double a=1.28-.043*t;
            Vec3 location=centre.add(r*cos(a),1.48+.92*cos(.32*t),r*sin(a));
            Vec3 anchor=centre.add(0,.18,0);
            return new Lens("fight",location,anchor,52.4,true);
        }
        if(y<95&&x<2197&&chapter.equals("escape")){
            return new Lens("escape",feet.add(2,2.61,-4.33),feet.add(0,1.39,1.4),64,true);
        }
        Vec3 offset=y>115?pos(-2.64,1.31,3.8):pos(1.5,1.38,4.35);
        return new Lens("follow"+(int)(y/22),chest.add(offset),chest,62,true);
    }
    void frame(ViewportEvent.ComputeFov e){
        if(!e.usedConfiguredFov()||q.m==null||q.m.player==null||!Vignette.active&&q.tactics==null&&(q.walk==null||q.walk.started==0)||q.finished)return;
        var cam=e.getCamera();
        float partial=(float)e.getPartialTick();
        double now=q.m.level.getGameTime()+partial;
        Vec3 player=q.m.player.getPosition(partial);
        Lens key=Vignette.active?Vignette.view(q):q.tactics==null?select(q.walk,player,partial,now):q.tactics.camera(now);
        if(key==null)return;
        double dt=now-time;
        if(!last.equals(key.name)||dt>5||dt<0||at.distanceToSqr(key.at)>16*16){
            last=key.name;at=key.at;aim=key.aim;fov=key.fov;
            System.out.printf(java.util.Locale.US,"D03 TRACK %s age=%d%n",last,q.age);
        }else if(Vignette.active){
            at=key.at;aim=key.aim;fov=key.fov;
        }else{
            double s=1-exp(-max(0,dt)*(last.equals("fight")?.185:.29));
            at=at.lerp(key.at,s);aim=aim.lerp(key.aim,s*1.14);fov+=(key.fov-fov)*s;
        }
        time=now;
        Vec3 shot=at;
        if(key.test){
            Vec3 start=player.add(0,1.48,0);
            var hit=q.m.level.clip(new ClipContext(start,shot,ClipContext.Block.VISUAL,ClipContext.Fluid.NONE,q.m.player));
            if(hit.getType()==HitResult.Type.BLOCK)shot=hit.getLocation().add(start.subtract(shot).normalize().scale(.287));
        }
        Vec3 d=aim.subtract(shot);
        try{
            position.invoke(cam,shot);
            rotation.invoke(cam,(float)toDegrees(atan2(-d.x,d.z)),(float)toDegrees(-atan2(d.y,d.horizontalDistance())),0f);
            e.setFOV(fov);
        }catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
    }
}
