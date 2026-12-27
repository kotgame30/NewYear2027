package qa.skills;
import java.util.*;
import static qa.skills.Probe.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.Entity;
import net.minecraft.server.level.*;

/** Pick a supported two-high standing cell. A real outline ray must reach the intended control. */
final class Reach {
    static final String SNOW="fw.snowroot.Snowroot", RITUAL="fw.snowroot.Ritual",
        TRACE="trace.Trace",PLAY="fw.theatre.SnowPlay";
    record Pose(Vec3 feet,BlockHitResult ray,float yaw,float pitch){}
    static List<BlockPos> targets(String key)throws Exception{
        List<BlockPos> out=new ArrayList<>();
        if(key.startsWith("lock")){
            var m=(Map<?,?>)field(SNOW,"click");
            m.forEach((v,k)->{if(key.equals(k))out.add(BlockPos.of((Long)v));});
        }else if(key.startsWith("light")){
            Object btn=((Map<?,?>)field(PLAY,"controls")).get(key);
            if(btn==null)return out;
            for(var e:((Map<?,?>)field(PLAY,"buttons")).entrySet())
                if(btn.equals(e.getValue()))out.add((BlockPos)e.getKey());
        }else if(key.equals("vent"))out.add(new BlockPos(2111,104,-2827));
        else if(key.equals("drain"))out.add(new BlockPos(2096,105,-2827));
        else{
            var m=(Map<?,?>)field(field(TRACE,"live"),"targets");
            for(var e:m.entrySet())if(field(e.getValue(),"key").equals(key))out.add((BlockPos)e.getKey());
        }
        Collections.sort(out);return out;
    }
    static boolean valve(String key){return key.equals("fan")||key.equals("heat");}
    static Vec3 aim(String key){return key.equals("fan")?new Vec3(2257.6,147.5,-2840.02):new Vec3(2127.5,104.1,-2847.5);}
    static Pose forPanel(ServerPlayer p,String key){
        var w=p.serverLevel();var v=aim(key);
        for(int r:new int[]{2,3,1})for(int dy:new int[]{-1,-2,0,-3})
        for(int dx=-r;dx<=r;dx++)for(int dz=r;dz>=-r;dz--){
            if(Math.max(Math.abs(dx),Math.abs(dz))!=r)continue;
            var foot=BlockPos.containing(v.add(dx,dy,dz));
            w.getChunkAt(foot);
            var pos=foot.getBottomCenter();
            var box=p.getType().getDimensions().makeBoundingBox(pos).deflate(.005);
            if(!w.noCollision(p,box)||w.noCollision(p,box.move(0,-.11,0)))continue;
            var eye=pos.add(0,1.62,0);
            Vec3 delta=v.subtract(eye);
            double half=key.equals("heat")?1:.4;
            if(delta.length()>2.95+half)continue;
            var hit=w.clip(new ClipContext(eye,v,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
            if(hit.getLocation().distanceTo(eye)<delta.length()-half-.08)continue;
            return new Pose(pos,hit,(float)-Math.toDegrees(Math.atan2(delta.x,delta.z)),(float)-Math.toDegrees(Math.atan2(delta.y,delta.horizontalDistance())));
        }
        throw new IllegalStateException("No standing tile "+key);
    }
    static Pose find(ServerPlayer p,String key)throws Exception{
        if(valve(key))return forPanel(p,key);
        var w=p.serverLevel();var sites=targets(key);
        if(sites.isEmpty())return null;
        if(key.equals("vent")||key.equals("drain")){
            w.getChunkAt(new BlockPos(2112,104,-2827));w.getChunkAt(new BlockPos(2095,104,-2827));
        }
        var directions=List.of(new double[]{.5,.5,.5},new double[]{.3,.5,.5},new double[]{.5,.5,.3},new double[]{.5,.3,.5},new double[]{.5,.7,.5});
        var old=p.position();
        try{
            for(var at:sites){
                w.getChunkAt(at);
                var state=w.getBlockState(at);
                if(state.isAir()||((key.equals("signal")||key.equals("handle"))&&!state.is(Blocks.BARRIER)))continue;
                for(int r:new int[]{2,3,1,4})for(int y:new int[]{-1,0,-2,1})for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++){
                    if(Math.max(Math.abs(x),Math.abs(z))!=r)continue;
                    var base=at.offset(x,y,z);
                    var feet=base.getBottomCenter();
                    var box=p.getType().getDimensions().makeBoundingBox(feet).deflate(.005);
                    if(!w.noCollision(p,box)||w.noCollision(p,box.move(0,-.11,0)))continue;
                    p.setPos(feet);
                    if(!p.canInteractWithBlock(at,0))continue;
                    var eyes=p.getEyePosition();
                    for(var xyz:directions){
                        Vec3 v=Vec3.atLowerCornerOf(at).add(xyz[0],xyz[1],xyz[2]).subtract(eyes);
                        var ray=w.clip(new ClipContext(eyes,eyes.add(v.normalize().scale(4.5)),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
                        if(ray.getType()!=HitResult.Type.BLOCK||!ray.getBlockPos().equals(at))continue;
                        return new Pose(feet,ray,(float)-Math.toDegrees(Math.atan2(v.x,v.z)),(float)-Math.toDegrees(Math.atan2(v.y,v.horizontalDistance())));
                    }
                }
            }
        }finally{p.setPos(old);}
        return null;
    }
    static boolean active(ServerPlayer p,String key)throws Exception{
        if(valve(key))return (int)call("fw.ll.Nocturne","get",new Class[]{ServerLevel.class,String.class,String.class},
            p.serverLevel(),"llglass",key.equals("fan")?"vent":"heat")==1;
        if(key.startsWith("lock")){
            Object state=call(RITUAL,"state",new Class[]{ServerLevel.class},p.serverLevel());
            return (boolean)call(state,"on",new Class[]{String.class},key);
        }
        if(key.equals("vent")||key.equals("drain"))return (int)call("fw.ll.Nocturne","get",
             new Class[]{ServerLevel.class,String.class,String.class},p.serverLevel(),"llglass","drain")==1;
        if(key.startsWith("light"))return (boolean)call(PLAY,"done",new Class[]{String.class},key);
        return ((Map<?,?>)field(field(field(TRACE,"live"),"progress"),"flags")).containsKey(key);
    }
}
