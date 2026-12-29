package frostdeath;

import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import static frostdeath.Blocking.*;

/** Viewer-local, no interactions or persistent game data. The ordinary actor can keep
 * working for other customers. Leaving blends back via the aisle, never through the desk. */
final class DirectionView {
    private static Wire.Stage active;
    private static Object world;
    private static Path leadIn,bridge;
    private static Pose held,last;
    private static int actor=-1;
    private static boolean returning;
    private static double face=Double.NaN;
    private static void clear(){
        actor=-1;active=null;world=null;leadIn=bridge=null;held=last=null;
        returning=false;face=Double.NaN;
    }
    static void poll(Minecraft game){
        if(game.level!=world||game.player==null){
            if(world!=null)clear();
            return;
        }
        if(active!=null&&game.level.getGameTime()>=active.start()+active.length())end();
        if(active==null&&returning&&game.level.getEntity(actor)==null)clear();
    }
    private static void end(){active=null;returning=last!=null;bridge=null;face=Double.NaN;}
    static void receive(Wire.Stage v){
        var level=Minecraft.getInstance().level;
        if(level==null)return;
        if(world!=level)clear();
        if(v.root()<0){
            if(active!=null&&active.key().equals(v.key()))end();
            return;
        }
        if(active!=null&&active.key().equals(v.key())&&actor==v.root())return;
        if(v.start()+v.length()<=level.getGameTime())return;
        if(actor!=v.root())clear();
        world=level;active=v;actor=v.root();returning=false;bridge=null;
        var origin=new Vec3(v.x(),0,v.z());
        float angle=v.yaw();long time=v.start();
        if(last!=null&&level.getGameTime()-time<5){
            origin=last.feet();angle=(float)last.yaw();
        }
        held=new Pose(origin,angle,0,0,0);
        var task=v.action()==GarageDirection.Action.RESUME.ordinal()?Scene.ADJUST:Scene.WAIT;
        leadIn=new Path(task,time,origin,angle);
        face=Double.NaN;
    }
    static boolean applies(BayProp prop){return prop.getId()==actor&&prop.level()==world&&(active!=null||returning);}
    static double look(BayProp prop){return applies(prop)?face:Double.NaN;}
    private static Vec3 point(int slot){
        return switch(GarageDirection.Facing.values()[slot]){
            case BENCH->new Vec3(-4,1.3,0);
            case COUNTER->new Vec3(.06,1.2,.04);
            case MOTOR->ENGINE;
            case ENTRANCE->new Vec3(.5,1.68,6.1);
        };
    }
    // Camera-dependent calculation is cosmetic only. Reusing the current path avoids a
    // second transform/animation on a render pass that did not receive any signal.
    static Path apply(BayProp prop,Path live,double now){
        if(!applies(prop))return live;
        if(active!=null&&now>=active.start()+active.length())end();
        if(active!=null){
            var action=GarageDirection.Action.values()[active.action()];
            double age=Math.max(0,now-leadIn.time());
            if(action==GarageDirection.Action.PAUSE||action==GarageDirection.Action.LOOK){
                double yaw=held.yaw();
                if(action==GarageDirection.Action.LOOK){
                    var dx=point(active.facing()).subtract(held.feet());
                    face=Math.toDegrees(Math.atan2(dx.x,dx.z));
                    yaw=turn(yaw,face,ease(2,17,age)*.72);
                }
                last=new Pose(held.feet(),yaw,0,0,age);
            }else{
                last=leadIn.sample(now);
                if(action==GarageDirection.Action.STEP_AWAY&&last.age()>=0){
                    var dx=point(active.facing()).subtract(last.feet());
                    face=Math.toDegrees(Math.atan2(dx.x,dx.z));
                }
            }
            return leadIn;
        }
        if(!returning||last==null)return live;
        if(bridge==null||bridge.task()!=live.task())
            bridge=new Path(live.task(),(long)now,last.feet(),(float)last.yaw());
        last=bridge.sample(now);
        if(last.age()>=3&&live.sample(now).feet().distanceToSqr(last.feet())<.012){clear();return live;}
        return bridge;
    }
    static Pose pose(BayProp prop,Path path,double time){
        return applies(prop)&&last!=null?last:path.sample(time);
    }
}
