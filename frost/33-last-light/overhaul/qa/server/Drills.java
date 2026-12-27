package bench;

import java.lang.reflect.*;
import java.util.*;
import net.minecraft.server.level.*;
import net.minecraft.world.phys.*;
import fw.ll.Actor;

/** Isolated server-only collision probes. The number of held ticks and the attack frames
 * are staged. Hit detection, shield callbacks and glass break/restore run in the actual mod. */
final class Drills {
    static Method method(Class<?> cls,String name,Class<?>... params)throws Exception{
        var m=cls.getDeclaredMethod(name,params);m.setAccessible(true);return m;
    }
    static Class<?> combat()throws Exception{return Class.forName("fw.ll.Combat");}
    static void action(Actor a,String clip)throws Exception{method(Actor.class,"begin",String.class).invoke(a,clip);}
    static String clip(Actor a)throws Exception{return (String)method(Actor.class,"clip").invoke(a);}
    static void shield(GlassBench b)throws Exception{
        var a=(Actor)b.w.getEntity(GlassBench.boss);
        var p=(GlassBench.Defender)b.players.getFirst();
        p.moveTo(a.getX()+2.3,a.getY(),a.getZ(),90,0);
        p.setInvulnerable(false);p.vulnerable=true;
        // FakePlayer.tick() is empty. Spawn invulnerability otherwise never counts down.
        var immunity=ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");immunity.setAccessible(true);
        System.out.println("BENCH fake spawn protection ticks="+immunity.getInt(p));
        immunity.setInt(p,0);
        b.check((boolean)method(Actor.class,"target",ServerPlayer.class).invoke(a,p),"defender is in the encounter");
        var hit=method(combat(),"hit",Actor.class,ServerPlayer.class,float.class);
        p.guard(7);
        b.check(p.isBlocking()&&p.getTicksUsingItem()==7,"native shield raised for 7 ticks");
        action(a,"sweep");
        float hp=p.getHealth();
        hit.invoke(null,a,p,10f);
        b.check(((Set<?>)GlassBench.field(a,"guarded")).contains(p.getUUID()),"W11 shield event registered swing");
        b.check((boolean)GlassBench.field(a,"riposte"),"timed parry opened");
        p.stopUsingItem();p.invulnerableTime=0;
        b.check(!(boolean)hit.invoke(null,a,p,10f)&&p.getHealth()==hp,"no backfill hit from blocked arc after shield lowered");
        p.vulnerable=false;p.setInvulnerable(true);
    }
    static void after(GlassBench b)throws Exception{
        var a=(Actor)b.w.getEntity(GlassBench.boss);
        b.check(clip(a).equals("stagger"),"boss entered stagger on next tick");
        var p=(GlassBench.Defender)b.players.getFirst();
        p.guard(7);
        action(a,"reverse");a.blockedBy(p);
        b.check(!(boolean)GlassBench.field(a,"riposte"),"parry cooldown suppresses second stagger");
        p.stopUsingItem();
    }
    static Vec3 point(Actor a,String name)throws Exception{
        Field f=Actor.class.getDeclaredField(name);f.setAccessible(true);
        var get=method(Actor.class,"point",net.minecraft.network.syncher.EntityDataAccessor.class);
        return (Vec3)get.invoke(a,f.get(null));
    }
    static void panes(GlassBench b)throws Exception{
        var a=(Actor)b.w.getEntity(GlassBench.boss);
        var old=Actor.class.getDeclaredField("oldFrame");old.setAccessible(true);
        var victim=Actor.class.getDeclaredField("victim");victim.setAccessible(true);victim.set(a,null);
        var face=method(Actor.class,"face",Vec3.class);
        var advance=method(combat(),"bossMotion",Actor.class,ServerLevel.class,String.class,float.class);
        for(int i=0;i<3;i++){
            Vec3 n=(Vec3)method(combat(),"across",int.class).invoke(null,i);
            Vec3 base=(Vec3)method(combat(),"plane",int.class).invoke(null,i);
            var side=new Vec3(n.z,0,-n.x);
            var origin=base.add(n.scale(7)).add(side.scale(1)).add(0,2,0);
            var end=base.add(n.scale(8)).add(side.scale(-1)).add(0,1.3,0);
            var reflect=method(combat(),"reflect",int.class,Vec3.class,Vec3.class);
            b.check(reflect.invoke(null,i,origin,end)==null,"no reflection from plinth "+i);
            origin=origin.add(0,1.8,0);
            Vec3 point=(Vec3)reflect.invoke(null,i,origin,end);
            b.check(point!=null,"reflection on silvered surface "+i);
            Vec3 normal=(Vec3)method(combat(),"normal",int.class).invoke(null,i);
            Vec3 incident=point.subtract(origin).normalize();
            var reflected=incident.subtract(normal.scale(2*normal.dot(incident)));
            b.check(reflected.distanceTo(end.subtract(point).normalize())<1.e-6,"equal-angle reflection pane "+i);
            boolean cracked=false;
            for(double d=6.5;d>=2.6&&!cracked;d-=.25){
                Vec3 pos=base.add(n.scale(d));
                a.moveTo(pos.x,65,pos.z,0,0);
                if(!b.w.noCollision(a))continue;
                face.invoke(a,base);
                action(a,"ram");
                // Match the exact client start (feet, including the wire float rounding) and locked yaw.
                var preview=method(Class.forName("fw.ll.Silver"),"preview",int.class,Vec3.class,Vec3.class);
                var dir=(Vec3)method(combat(),"dir",float.class).invoke(null,method(Actor.class,"angle").invoke(a));
                var predicted=(Vec3)preview.invoke(null,i,point(a,"ORIGIN"),dir);
                boolean solid=predicted!=null&&b.w.getBlockState(net.minecraft.core.BlockPos.containing(predicted)).is(net.minecraft.world.level.block.Blocks.BARRIER);
                float rate=(float)method(Class.forName("fw.ll.Hunt"),"rate",Actor.class).invoke(null,a);
                for(int t=1;t<=Math.ceil(40/rate);t++){
                    float f=t*rate;
                    old.setFloat(a,(t-1)*rate);advance.invoke(null,a,b.w,"ram",f);
                    if(clip(a).equals("breach")){
                        System.out.println("BENCH FRAME pane="+i+" gap="+d+" frame="+f);
                        Vec3 impact=point(a,"IMPACT");
                        System.out.println("BENCH GLINT "+i+" preview="+predicted+" contact="+impact+" solid="+solid);
                        b.check(predicted!=null&&predicted.distanceTo(impact)<.002,"glint follows the locked blade on pane "+i);
                        b.check(solid,"pane present before impact "+i);
                        b.check(b.w.getBlockState(net.minecraft.core.BlockPos.containing(predicted)).isAir(),"pane clears the predicted cell "+i);
                        cracked=true;break;
                    }
                }
            }
            b.check(cracked&&b.value("llglass","silver"+i)==1,"ram struck glass and exposed core "+i);
        }
    }
}
